// Who counts as the owner, in one place.
//
// The owner's Futurity account is `abdullahf1f5bb` (the worked example in
// README.md is his own signup), so a list of exact names cannot match the real
// account and every admin call would answer 401. The rule is therefore the
// account name itself: the lowercased username starts with "abdullah".
//
// The app mirrors this rule in
// app/src/main/java/com/example/core/util/OwnerRule.kt with the same constant
// and the same normalisation, and both sides pin the same case table in their
// tests (worker/test/admin.test.mjs, app/src/test/java/com/example/OwnerRuleTest.kt).
//
// Renaming the account to something that no longer starts with "abdullah"
// stops both sides recognising it at the same moment: the Settings panel
// disappears and every admin call answers 401 admin_unauthorized. The fix is
// this constant and the one in OwnerRule.kt.

export const OWNER_USERNAME_PREFIX = "abdullah";

export function isOwnerUsername(username) {
  if (typeof username !== "string") return false;
  return username.trim().toLowerCase().startsWith(OWNER_USERNAME_PREFIX);
}
