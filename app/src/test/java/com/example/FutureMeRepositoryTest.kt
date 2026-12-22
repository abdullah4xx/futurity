package com.example

import com.example.core.localization.AppLanguage
import com.example.core.localization.stringsFor
import com.example.core.util.DateUtils
import com.example.data.mock.InMemoryKeyValueStore
import com.example.data.mock.LocalMockDataStore
import com.example.data.model.AppPreferences
import com.example.data.model.CapsuleMessage
import com.example.data.model.DeliveryStatus
import com.example.data.model.MessageType
import com.example.data.model.RainIntensity
import com.example.data.model.StatsRange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FutureMeRepositoryTest {

    @Test
    fun signIn_validAndInvalidCredentials() {
        val store = LocalMockDataStore(InMemoryKeyValueStore())
        assertNull(store.getActiveAccount())

        val invalid = store.signIn("abdullah", "wrong")
        assertTrue(invalid.isFailure)

        val valid = store.signIn("abdullah", "futureme")
        assertTrue(valid.isSuccess)
        assertEquals("usr_abdullah", store.getActiveAccount()?.id)

        store.signOut()
        assertNull(store.getActiveAccount())
    }

    @Test
    fun accountIsolation_neverMixesPrivateMessages() {
        val store = LocalMockDataStore(InMemoryKeyValueStore())
        val abdullahMsgs = store.getMessagesForOwner("usr_abdullah")
        val laylaMsgs = store.getMessagesForOwner("usr_layla")
        val omarMsgs = store.getMessagesForOwner("usr_omar")

        assertTrue(abdullahMsgs.isNotEmpty())
        assertTrue(laylaMsgs.isNotEmpty())
        assertTrue(omarMsgs.isNotEmpty())
        assertTrue(abdullahMsgs.all { it.ownerId == "usr_abdullah" })
        assertTrue(laylaMsgs.all { it.ownerId == "usr_layla" })
        assertTrue(omarMsgs.all { it.ownerId == "usr_omar" })

        val idsA = abdullahMsgs.map { it.id }.toSet()
        val idsL = laylaMsgs.map { it.id }.toSet()
        assertTrue(idsA.intersect(idsL).isEmpty())
    }

    @Test
    fun familyMembers_addUpdateDeactivateAndDuplicateCheck() {
        val store = LocalMockDataStore(InMemoryKeyValueStore())
        val added = store.addMember("Nora", "nora", "Sister", "futureme")
        assertTrue(added.isSuccess)

        val duplicate = store.addMember("Nora 2", "nora", "Cousin", "futureme")
        assertTrue(duplicate.isFailure)

        val member = added.getOrThrow()
        store.setMemberActive(member.id, false)
        assertTrue(store.signIn("nora", "futureme").isFailure)

        store.setMemberActive(member.id, true)
        assertTrue(store.signIn("nora", "futureme").isSuccess)
    }

    @Test
    fun messages_saveEditDeleteAndStatistics() {
        val now = 1_766_000_000_000L
        val store = LocalMockDataStore(InMemoryKeyValueStore(), clock = { now })
        val initialCount = store.getMessagesForOwner("usr_layla").size

        val created = CapsuleMessage(
            id = "test_msg_1",
            ownerId = "usr_layla",
            title = "Draft letter",
            content = "Hello future Layla",
            type = MessageType.TEXT,
            createdAtMillis = now,
            deliveryAtMillis = DateUtils.addDays(40, now),
            status = DeliveryStatus.DRAFT,
            isMemory = false
        )
        store.saveMessage(created)
        assertEquals(initialCount + 1, store.getMessagesForOwner("usr_layla").size)

        // Delete with wrong owner must not remove Layla's message
        assertFalse(store.deleteMessage("usr_abdullah", "test_msg_1"))
        assertTrue(store.deleteMessage("usr_layla", "test_msg_1"))
        assertEquals(initialCount, store.getMessagesForOwner("usr_layla").size)

        val stats = store.computeStatistics("usr_abdullah", StatsRange.ALL_TIME, now)
        assertEquals(store.getMessagesForOwner("usr_abdullah").size, stats.totalMessages)
        assertEquals(6, stats.monthlyActivity.size)
        assertTrue(stats.voiceRecordings > 0)
    }

    @Test
    fun preferencesAndLocalization_persistCorrectly() {
        val kv = InMemoryKeyValueStore()
        val store = LocalMockDataStore(kv)
        val prefs = AppPreferences(
            language = AppLanguage.AR,
            goldenRainEnabled = false,
            rainIntensity = RainIntensity.EXPRESSIVE,
            reducedMotion = true,
            hasCompletedOnboarding = true,
            useSystemFont = true
        )
        store.savePreferences(prefs)

        val reloaded = LocalMockDataStore(kv).loadPreferences()
        assertEquals(AppLanguage.AR, reloaded.language)
        assertFalse(reloaded.goldenRainEnabled)
        assertEquals(RainIntensity.EXPRESSIVE, reloaded.rainIntensity)
        assertTrue(reloaded.reducedMotion)
        assertTrue(reloaded.hasCompletedOnboarding)
        assertTrue(reloaded.useSystemFont)

        val ar = stringsFor(AppLanguage.AR)
        val en = stringsFor(AppLanguage.EN)
        assertTrue(ar.language.isRtl)
        assertFalse(en.language.isRtl)
        assertEquals(12, ar.months.size)
        assertEquals(7, en.weekdaysShort.size)
        assertNotNull(DateUtils.formatDuration(94))
        assertEquals("01:34", DateUtils.formatDuration(94))
    }
}
