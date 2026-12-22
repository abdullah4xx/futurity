package com.example

import com.example.data.model.CapsuleMessage
import com.example.data.model.DeliveryStatus
import com.example.data.model.MessageType
import com.example.ui.screens.isLetterLocked
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultLetterStateTest {

    private val hour = 3_600_000L
    private val now = 1_800_000_000_000L

    private fun letter(
        deliveryAt: Long,
        status: DeliveryStatus,
        notSealed: Boolean = false
    ) = CapsuleMessage(
        id = "msg_1",
        ownerId = "usr_abdullah",
        title = "",
        content = "words",
        type = MessageType.TEXT,
        createdAtMillis = deliveryAt - hour,
        deliveryAtMillis = deliveryAt,
        status = status,
        notSealed = notSealed
    )

    @Test
    fun `a letter stays sealed only while it is still waiting for its date`() {
        assertTrue(isLetterLocked(letter(now + hour, DeliveryStatus.UPCOMING), now))
    }

    @Test
    fun `a letter whose date has passed opens even if the service never confirmed it`() {
        assertFalse(isLetterLocked(letter(now - hour, DeliveryStatus.UPCOMING), now))
    }

    @Test
    fun `a refused letter opens even when its date is still ahead`() {
        assertFalse(isLetterLocked(letter(now + hour, DeliveryStatus.UPCOMING, notSealed = true), now))
    }

    @Test
    fun `a delivered letter opens whatever its date`() {
        assertFalse(isLetterLocked(letter(now + hour, DeliveryStatus.DELIVERED), now))
        assertFalse(isLetterLocked(letter(now - hour, DeliveryStatus.DELIVERED), now))
    }
}
