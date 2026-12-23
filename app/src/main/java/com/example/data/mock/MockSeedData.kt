package com.example.data.mock

import com.example.core.util.DateUtils
import com.example.data.model.AccountStatus
import com.example.data.model.CapsuleMessage
import com.example.data.model.DeliveryStatus
import com.example.data.model.MessageType
import com.example.data.model.UserAccount
import com.example.data.model.VoiceRecordingMeta

/**
 * Realistic, emotionally grounded local demonstration data.
 * Each family member has strictly isolated personal capsules and voice notes.
 */
object MockSeedData {
    fun defaultAccounts(): List<UserAccount> = listOf(
        UserAccount(
            id = "usr_abdullah",
            username = "abdullah",
            displayName = "Abdullah",
            displayNameAr = "عبدالله",
            relation = "Account Owner",
            relationAr = "صاحب الحساب",
            status = AccountStatus.ACTIVE,
            demoPassword = "futureme"
        ),
        UserAccount(
            id = "usr_layla",
            username = "layla",
            displayName = "Layla",
            displayNameAr = "ليلى",
            relation = "Sister",
            relationAr = "أخت",
            status = AccountStatus.ACTIVE,
            demoPassword = "futureme"
        ),
        UserAccount(
            id = "usr_omar",
            username = "omar",
            displayName = "Omar",
            displayNameAr = "عمر",
            relation = "Brother",
            relationAr = "أخ",
            status = AccountStatus.ACTIVE,
            demoPassword = "futureme"
        )
    )

    private val waveformA = listOf(
        0.22f, 0.38f, 0.61f, 0.45f, 0.78f, 0.92f, 0.54f, 0.35f, 0.68f, 0.84f,
        0.41f, 0.29f, 0.58f, 0.72f, 0.89f, 0.63f, 0.44f, 0.75f, 0.52f, 0.31f,
        0.47f, 0.66f, 0.39f, 0.25f, 0.54f, 0.71f, 0.48f, 0.28f
    )

    private val waveformB = listOf(
        0.18f, 0.32f, 0.49f, 0.74f, 0.62f, 0.44f, 0.83f, 0.95f, 0.69f, 0.41f,
        0.55f, 0.79f, 0.46f, 0.33f, 0.60f, 0.88f, 0.72f, 0.50f, 0.38f, 0.64f,
        0.81f, 0.53f, 0.34f, 0.27f, 0.48f, 0.62f, 0.36f, 0.21f
    )

    fun defaultMessages(nowMillis: Long = System.currentTimeMillis()): List<CapsuleMessage> = listOf(
        // Abdullah's private archive
        CapsuleMessage(
            id = "msg_a1",
            ownerId = "usr_abdullah",
            title = "Quiet gratitude for this winter",
            content = "I hope when you open this next year, you still make time for slow mornings before the city wakes up. Remember how peaceful it felt to start fresh with clarity and patience.",
            type = MessageType.TEXT,
            createdAtMillis = DateUtils.addDays(-12, nowMillis),
            deliveryAtMillis = DateUtils.addDays(42, nowMillis),
            status = DeliveryStatus.UPCOMING,
            recipientId = "usr_abdullah",
            isMemory = true
        ),
        CapsuleMessage(
            id = "msg_a2",
            ownerId = "usr_abdullah",
            title = "To the person I am becoming",
            content = "Don't measure this year only by milestones. Measure it by the kindness you stayed committed to, the calls you answered without rushing, and the courage you showed in quiet moments.",
            type = MessageType.TEXT,
            createdAtMillis = DateUtils.addDays(-28, nowMillis),
            deliveryAtMillis = DateUtils.addDays(120, nowMillis),
            status = DeliveryStatus.UPCOMING,
            recipientId = "usr_abdullah",
            isMemory = false
        ),
        CapsuleMessage(
            id = "msg_a3",
            ownerId = "usr_abdullah",
            title = "A note after finishing the big project",
            content = "If you're hearing this, you made it through the season you once worried about. Breathe deeply, smile at how far you walked, and celebrate the quiet victory.",
            type = MessageType.VOICE,
            createdAtMillis = DateUtils.addDays(-40, nowMillis),
            deliveryAtMillis = DateUtils.addDays(18, nowMillis),
            status = DeliveryStatus.UPCOMING,
            recipientId = "usr_abdullah",
            isMemory = true,
            voiceMeta = VoiceRecordingMeta(
                recordingId = "rec_a3",
                durationSeconds = 94,
                isSimulated = true,
                waveformPeaks = waveformA
            )
        ),
        CapsuleMessage(
            id = "msg_a4",
            ownerId = "usr_abdullah",
            title = "رسالة إلى نفسي بعد عام",
            content = "أتمنى أن تكون ما زلت تحتفظ بهدوئك وصدقك مع نفسك، وأن تكون قد اقتربت أكثر من الأحلام التي كتبتها في هذه الليلة الساكنة.",
            type = MessageType.TEXT,
            createdAtMillis = DateUtils.addDays(-185, nowMillis),
            deliveryAtMillis = DateUtils.addDays(-14, nowMillis),
            status = DeliveryStatus.DELIVERED,
            recipientId = "usr_abdullah",
            isMemory = true
        ),
        CapsuleMessage(
            id = "msg_a5",
            ownerId = "usr_abdullah",
            title = "Evening rain by the window",
            content = "A short voice memory recorded while rain tapped quietly against the glass. Keep noticing small ordinary beauty—it is rarely small when you look back.",
            type = MessageType.VOICE,
            createdAtMillis = DateUtils.addDays(-95, nowMillis),
            deliveryAtMillis = DateUtils.addDays(-5, nowMillis),
            status = DeliveryStatus.DELIVERED,
            recipientId = "usr_abdullah",
            isMemory = true,
            voiceMeta = VoiceRecordingMeta(
                recordingId = "rec_a5",
                durationSeconds = 62,
                isSimulated = true,
                waveformPeaks = waveformB
            )
        ),
        CapsuleMessage(
            id = "msg_a6",
            ownerId = "usr_abdullah",
            title = "Lessons worth carrying forward",
            content = "Three promises I want to finish writing tonight:\n1. Protect unhurried evenings.\n2. Write letters before special days fade.\n3. Speak gently to my future self.",
            type = MessageType.TEXT,
            createdAtMillis = DateUtils.addDays(-2, nowMillis),
            deliveryAtMillis = DateUtils.addDays(90, nowMillis),
            status = DeliveryStatus.DRAFT,
            recipientId = "usr_abdullah",
            isMemory = false
        ),
        CapsuleMessage(
            id = "msg_a7",
            ownerId = "usr_abdullah",
            title = "For Layla on her next milestone",
            content = "Thank you for always bringing calm warmth to our family table. I sealed this early so you know how deeply proud I am of every step you take.",
            type = MessageType.TEXT,
            createdAtMillis = DateUtils.addDays(-10, nowMillis),
            deliveryAtMillis = DateUtils.addDays(210, nowMillis),
            status = DeliveryStatus.UPCOMING,
            recipientId = "usr_layla",
            recipientName = "Layla",
            isMemory = true
        ),

        // Layla's strictly isolated private archive
        CapsuleMessage(
            id = "msg_l1",
            ownerId = "usr_layla",
            title = "Spring garden notes",
            content = "Today the jasmine finally bloomed along the balcony. Next year, pause by the door and remember the peace you felt reading beneath it.",
            type = MessageType.TEXT,
            createdAtMillis = DateUtils.addDays(-15, nowMillis),
            deliveryAtMillis = DateUtils.addDays(75, nowMillis),
            status = DeliveryStatus.UPCOMING,
            recipientId = "usr_layla",
            isMemory = true
        ),
        CapsuleMessage(
            id = "msg_l2",
            ownerId = "usr_layla",
            title = "Words from graduation week",
            content = "You stood taller than you thought you could. Remember how proud everyone looked—and remember that quiet certainty inside yourself.",
            type = MessageType.TEXT,
            createdAtMillis = DateUtils.addDays(-200, nowMillis),
            deliveryAtMillis = DateUtils.addDays(-20, nowMillis),
            status = DeliveryStatus.DELIVERED,
            recipientId = "usr_layla",
            isMemory = true
        ),
        CapsuleMessage(
            id = "msg_l3",
            ownerId = "usr_layla",
            title = "Birthday wish draft",
            content = "Starting a note for next autumn—still collecting small moments I want to remember before sealing it.",
            type = MessageType.TEXT,
            createdAtMillis = DateUtils.addDays(-3, nowMillis),
            deliveryAtMillis = DateUtils.addDays(150, nowMillis),
            status = DeliveryStatus.DRAFT,
            recipientId = "usr_layla",
            isMemory = false
        ),

        // Omar's strictly isolated private archive
        CapsuleMessage(
            id = "msg_o1",
            ownerId = "usr_omar",
            title = "Before the first marathon",
            content = "No matter what the finish time says, remember why you laced up on cold mornings. Stay steady, stay curious, keep moving.",
            type = MessageType.VOICE,
            createdAtMillis = DateUtils.addDays(-8, nowMillis),
            deliveryAtMillis = DateUtils.addDays(30, nowMillis),
            status = DeliveryStatus.UPCOMING,
            recipientId = "usr_omar",
            isMemory = true,
            voiceMeta = VoiceRecordingMeta(
                recordingId = "rec_o1",
                durationSeconds = 48,
                isSimulated = true,
                waveformPeaks = waveformA
            )
        ),
        CapsuleMessage(
            id = "msg_o2",
            ownerId = "usr_omar",
            title = "Notes from the coast",
            content = "The horizon at dusk looked painted in brushed gold. I wrote this so I never forget how light everything felt that evening.",
            type = MessageType.TEXT,
            createdAtMillis = DateUtils.addDays(-120, nowMillis),
            deliveryAtMillis = DateUtils.addDays(-8, nowMillis),
            status = DeliveryStatus.DELIVERED,
            recipientId = "usr_omar",
            isMemory = true
        )
    )
}
