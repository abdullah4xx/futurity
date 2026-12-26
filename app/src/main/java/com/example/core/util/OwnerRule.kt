package com.example.core.util

/**
 * Who counts as the owner, in one place.
 *
 * This is the same rule as `worker/src/owner.js`: one named account, matched
 * exactly. The owner's Futurity account is `abdullahf1f5bb`. A prefix rule used
 * to decide this, which meant any invited person could sign up as "abdullah2"
 * and hold the admin panel; an exact name is the permission boundary.
 *
 * Both sides pin the name in their tests (app/src/test/java/com/example/OwnerRuleTest.kt
 * and worker/test/admin.test.mjs), so the panel and the server cannot drift apart
 * without a test failing.
 *
 * Renaming the account to something else hides this panel and makes every admin
 * call answer 401 at the same moment. The fix is this constant and the one in
 * worker/src/owner.js.
 */
object OwnerRule {
    const val OWNER_USERNAME: String = "abdullahf1f5bb"

    fun isOwner(username: String?): Boolean {
        if (username == null) return false
        return username.trim().lowercase() == OWNER_USERNAME
    }
}
