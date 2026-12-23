package com.example

import com.example.core.util.OwnerRule
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The app half of the owner rule. The same table is asserted for the worker in
 * worker/test/admin.test.mjs: if the two sides ever disagree, one of the two
 * suites fails.
 */
class OwnerRuleTest {

    @Test
    fun `the owner's own account names are accepted`() {
        val owners = listOf("abdullah", "Abdullah", "  abdullah  ", "abdullah4xx", "abdullahf1f5bb", "ABDULLAHF1F5BB")
        owners.forEach { name ->
            assertEquals(name, true, OwnerRule.isOwner(name))
        }
    }

    @Test
    fun `anything that only looks like the owner is refused`() {
        val others = listOf("abd", "notabdullah", "xabdullah", "someone", "", "   ")
        others.forEach { name ->
            assertEquals(name, false, OwnerRule.isOwner(name))
        }
        assertEquals(false, OwnerRule.isOwner(null))
    }

    @Test
    fun `the prefix is the one the worker uses`() {
        assertEquals("abdullah", OwnerRule.OWNER_USERNAME_PREFIX)
    }
}
