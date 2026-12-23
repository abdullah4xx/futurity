package com.example.core.util

/**
 * Who counts as the owner, in one place.
 *
 * This is the same rule as `worker/src/owner.js`: the lowercased username starts
 * with "abdullah". The owner's Futurity account is `abdullahf1f5bb`, so an exact
 * name list cannot match it, and the server would answer 401 to every admin call
 * while the panel was on screen. Both sides carry the same case table in their
 * tests (app/src/test/java/com/example/OwnerRuleTest.kt and
 * worker/test/admin.test.mjs), so the panel and the server cannot drift apart
 * without a test failing.
 *
 * Renaming the account to something that does not start with "abdullah" hides
 * this panel and makes every admin call answer 401 at the same moment. The fix
 * is this constant and the one in worker/src/owner.js.
 */
object OwnerRule {
    const val OWNER_USERNAME_PREFIX: String = "abdullah"

    fun isOwner(username: String?): Boolean {
        if (username == null) return false
        return username.trim().lowercase().startsWith(OWNER_USERNAME_PREFIX)
    }
}
