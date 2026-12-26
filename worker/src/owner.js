// Who counts as the owner, in one place.
//
// The owner is one named account, matched exactly. A prefix rule ("starts with
// abdullah") handed the admin gate to anyone who signed up under a name that
// began with it, which is not a permission boundary. The name lives here and in
// app/src/main/java/com/example/core/util/OwnerRule.kt, and both sides pin it in
// their tests (worker/test/admin.test.mjs, app/src/test/java/com/example/OwnerRuleTest.kt)
// so the Settings panel and the server cannot drift apart.
//
// Renaming the account stops both sides recognising it at the same moment: the
// Settings panel disappears and every admin call answers 401 admin_unauthorized.
// The fix is this constant and the one in OwnerRule.kt. A deployment may also set
// OWNER_USERNAME as a Worker variable to move it without touching either file.

export const OWNER_USERNAME = "abdullahf1f5bb";

export function isOwnerUsername(username, owner = OWNER_USERNAME) {
  if (typeof username !== "string") return false;
  const wanted = String(owner || OWNER_USERNAME).trim().toLowerCase();
  if (!wanted) return false;
  return username.trim().toLowerCase() === wanted;
}
