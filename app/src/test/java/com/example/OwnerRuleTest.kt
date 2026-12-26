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
    fun `the owner's own account name is accepted`() {
        val owners = listOf("abdullahf1f5bb", "AbdullahF1F5BB", "  abdullahf1f5bb  ")
        owners.forEach { name ->
            assertEquals(name, true, OwnerRule.isOwner(name))
        }
    }

    @Test
    fun `anything that only looks like the owner is refused`() {
        // A name that merely starts with his does not carry the admin panel.
        val others = listOf("abdullah", "abdullah2", "abdullah4xx", "abdullahf1f5b",
                "notabdullahf1f5bb", "someone", "", "   ")
        others.forEach { name ->
            assertEquals(name, false, OwnerRule.isOwner(name))
        }
        assertEquals(false, OwnerRule.isOwner(null))
    }

    @Test
    fun `the name is the one the worker uses`() {
        assertEquals("abdullahf1f5bb", OwnerRule.OWNER_USERNAME)
    }
}
