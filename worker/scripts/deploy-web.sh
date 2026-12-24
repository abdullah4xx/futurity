#!/usr/bin/env bash
# Deploy the Futurity vault page: futurity.abdullah684u.workers.dev
#
# The page in worker/web/ lives on the branch `web-app-parity`, which is main
# plus one commit. Deploying this worker straight from main puts the older page
# back on the live site, so every deploy of `futurity` goes through this script:
#
#   CLOUDFLARE_API_TOKEN=... worker/scripts/deploy-web.sh
#
# It fetches, rebases web-app-parity onto origin/main, runs the tests, pushes the
# branch, and deploys the public worker from it. A rebase conflict stops it
# before anything is pushed or deployed.
set -euo pipefail

BRANCH=web-app-parity
repo_root="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
cd "$repo_root"

: "${CLOUDFLARE_API_TOKEN:?set CLOUDFLARE_API_TOKEN before deploying}"

if ! git diff --quiet || ! git diff --cached --quiet; then
  echo "working tree has uncommitted changes; commit or stash them first" >&2
  exit 1
fi

# This clone may only track main, so fetch the branch ref by name: the lease on
# the push below needs a fresh origin/$BRANCH to compare against.
git fetch origin main
git fetch origin "+refs/heads/$BRANCH:refs/remotes/origin/$BRANCH"
if git show-ref --quiet "refs/heads/$BRANCH"; then
  git switch "$BRANCH"
else
  git switch --track -c "$BRANCH" "origin/$BRANCH"
fi

echo "== rebasing $BRANCH onto origin/main =="
git rebase origin/main

echo "== tests =="
(cd worker && npm test)

echo "== pushing $BRANCH =="
# Name the expected remote value: the local branch may still track origin/main
# from how it was first cut, and a bare lease would compare against that.
expected="$(git rev-parse "refs/remotes/origin/$BRANCH")"
git push --force-with-lease="refs/heads/$BRANCH:$expected" origin "HEAD:refs/heads/$BRANCH"

echo "== deploying the public worker from $(git rev-parse --short HEAD) =="
(cd worker && npx wrangler deploy)
