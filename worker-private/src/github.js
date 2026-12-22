// The only module that talks to the GitHub API, and the only one that knows the
// token. Four functions out: readBlob, fileSha, commitChanges, isBlocked.

import { fromBase64, toBase64, sleep } from "./http.js";

const API = "https://api.github.com";

const repo = (env) => `/repos/${env.GITHUB_OWNER}/${env.GITHUB_REPO}`;
const branch = (env) => env.GITHUB_BRANCH || "main";

const hex = (buf) => [...new Uint8Array(buf)].map((b) => b.toString(16).padStart(2, "0")).join("");

// The git blob sha of a byte string: sha1("blob " + length + "\0" + content).
export async function blobSha(bytes) {
  const view = bytes instanceof Uint8Array ? bytes : new TextEncoder().encode(bytes);
  const header = new TextEncoder().encode(`blob ${view.length}\u0000`);
  const all = new Uint8Array(header.length + view.length);
  all.set(header, 0);
  all.set(view, header.length);
  return hex(await crypto.subtle.digest("SHA-1", all));
}

async function raw(env, method, path, body) {
  const headers = {
    Authorization: `Bearer ${env.GITHUB_TOKEN}`,
    Accept: "application/vnd.github+json",
    "X-GitHub-Api-Version": "2022-11-28",
    "User-Agent": "futureme-worker",
  };
  if (body !== undefined) headers["Content-Type"] = "application/json";
  let res;
  try {
    res = await fetch(API + path, {
      method,
      headers,
      body: body === undefined ? undefined : JSON.stringify(body),
    });
  } catch (e) {
    return { ok: false, status: 0, network: true };
  }
  const text = await res.text();
  let parsed = null;
  if (text) {
    try {
      parsed = JSON.parse(text);
    } catch (e) {
      parsed = null;
    }
  }
  return {
    ok: res.ok,
    status: res.status,
    body: parsed,
    text,
    remaining: res.headers.get("x-ratelimit-remaining"),
    reset: res.headers.get("x-ratelimit-reset"),
    retryAfter: res.headers.get("retry-after"),
  };
}

// One wrapper: adds the headers, honours the primary rate limit, retries a
// secondary limit once, and retries 5xx and network errors three times.
async function gh(env, method, path, body) {
  let attempt = 0;
  let secondaryTried = false;
  for (;;) {
    attempt += 1;
    const res = await raw(env, method, path, body);
    if (res.ok) return res;

    if (res.status === 403 && res.remaining === "0") {
      const reset = Number(res.reset || 0) * 1000;
      await setBlocked(env, reset > Date.now() ? reset : Date.now() + 60000);
      return res;
    }
    if (res.status === 403 && !secondaryTried && (res.retryAfter || /secondary rate limit/i.test(res.text || ""))) {
      secondaryTried = true;
      const wait = Math.min(Number(res.retryAfter || 1) || 1, 60) * 1000;
      await sleep(wait);
      continue;
    }
    if ((res.status >= 500 || res.status === 0) && attempt < 3) {
      await sleep([100, 300, 900][attempt - 1] + Math.floor(Math.random() * 100));
      continue;
    }
    return res;
  }
}

export async function isBlocked(env) {
  try {
    const row = await env.DB.prepare("SELECT blocked_until FROM storage_state WHERE key = 'github'").first();
    if (!row) return false;
    return Number(row.blocked_until || 0) > Date.now();
  } catch (e) {
    return false;
  }
}

async function setBlocked(env, until) {
  try {
    await env.DB.prepare(
      `INSERT INTO storage_state (key, blocked_until, last_error, updated_at) VALUES ('github', ?, ?, ?)
       ON CONFLICT(key) DO UPDATE SET blocked_until = excluded.blocked_until,
                                      last_error = excluded.last_error,
                                      updated_at = excluded.updated_at`
    ).bind(until, "rate limited", Date.now()).run();
  } catch (e) {
    // the check that matters already answered
  }
}

export async function recordError(env, message) {
  try {
    await env.DB.prepare(
      `INSERT INTO storage_state (key, blocked_until, last_error, updated_at) VALUES ('github', 0, ?, ?)
       ON CONFLICT(key) DO UPDATE SET last_error = excluded.last_error, updated_at = excluded.updated_at`
    ).bind(String(message || "").slice(0, 300), Date.now()).run();
  } catch (e) {
    // ignore
  }
}

export function blockedRetryAfter(env) {
  return 60;
}

// ---- the four functions the rest of the worker uses ---------------------

export async function readBlob(env, sha) {
  const res = await gh(env, "GET", `${repo(env)}/git/blobs/${sha}`);
  if (!res.ok) return { ok: false, fail: mapFailure(res, "blob-read") };
  const content = res.body && res.body.content;
  if (!content) return { ok: false, fail: { code: "storage_unavailable", status: 502 } };
  return { ok: true, bytes: fromBase64(content.replace(/\n/g, "")) };
}

// The blob sha of a file at `path`, or null when it does not exist.
export async function fileSha(env, path) {
  const res = await gh(env, "GET", `${repo(env)}/contents/${path}?ref=${branch(env)}`);
  if (res.status === 404) return { ok: true, sha: null };
  if (!res.ok) return { ok: false, fail: mapFailure(res, "contents") };
  return { ok: true, sha: (res.body && res.body.sha) || null };
}

export async function headSha(env) {
  const res = await gh(env, "GET", `${repo(env)}/git/ref/heads/${branch(env)}`);
  if (!res.ok) return { ok: false, fail: mapFailure(res, "head") };
  return { ok: true, sha: res.body.object.sha };
}

export async function commitChanges(env, files, message, attempt = 1) {
  if (!env.GITHUB_TOKEN) return { ok: false, fail: { code: "storage_misconfigured", status: 500 } };
  if (await isBlocked(env)) return { ok: false, fail: { code: "storage_busy", status: 503, retryAfter: blockedRetryAfter(env) } };

  const head = await headSha(env);
  if (!head.ok) return { ok: false, fail: head.fail };

  const tree = [];
  for (const f of files) {
    if (f.delete) {
      tree.push({ path: f.path, mode: "100644", type: "blob", sha: null });
      continue;
    }
    const bytes = f.content instanceof Uint8Array ? f.content : new TextEncoder().encode(f.content);
    const blob = await gh(env, "POST", `${repo(env)}/git/blobs`, { content: toBase64(bytes), encoding: "base64" });
    if (!blob.ok) return { ok: false, fail: mapFailure(blob, "blob") };
    tree.push({ path: f.path, mode: "100644", type: "blob", sha: blob.body.sha });
  }

  const newTree = await gh(env, "POST", `${repo(env)}/git/trees`, { base_tree: head.sha, tree });
  if (!newTree.ok) return { ok: false, fail: mapFailure(newTree, "tree") };

  const commit = await gh(env, "POST", `${repo(env)}/git/commits`, {
    message,
    tree: newTree.body.sha,
    parents: [head.sha],
  });
  if (!commit.ok) return { ok: false, fail: mapFailure(commit, "commit") };

  const moved = await gh(env, "PATCH", `${repo(env)}/git/refs/heads/${branch(env)}`, {
    sha: commit.body.sha,
    force: false,
  });

  if (moved.status === 422 && attempt < 3) {
    // Someone else moved the branch between the head read and the ref update.
    await sleep([100, 300, 900][attempt - 1] + Math.floor(Math.random() * 100));
    return commitChanges(env, files, message, attempt + 1);
  }
  if (!moved.ok) return { ok: false, fail: mapFailure(moved, "ref") };

  return { ok: true, commitSha: commit.body.sha, shas: tree.map((t) => ({ path: t.path, sha: t.sha })) };
}

function mapFailure(res, step) {
  if (res.status === 401) return { code: "storage_misconfigured", status: 500 };
  if (res.status === 403 && res.remaining === "0") {
    const reset = Number(res.reset || 0) * 1000;
    const wait = reset > Date.now() ? Math.ceil((reset - Date.now()) / 1000) : 60;
    return { code: "storage_busy", status: 503, retryAfter: wait };
  }
  if (res.status === 403) {
    return { code: "storage_busy", status: 503, retryAfter: Math.min(Number(res.retryAfter || 60) || 60, 60) };
  }
  if (res.status === 404 && step === "head") return { code: "storage_misconfigured", status: 500 };
  if (res.status === 404) return { code: "storage_unavailable", status: 502 };
  if (res.status === 422 && step !== "ref") return { code: "storage_rejected", status: 502 };
  return { code: "storage_unavailable", status: 502 };
}
