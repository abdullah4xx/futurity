package com.example

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToString
import com.example.core.localization.AppLanguage
import com.example.core.localization.EnglishStrings
import com.example.core.localization.LocalAppLanguage
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.LocalReducedMotion
import com.example.data.model.CapsuleMessage
import com.example.data.model.DeliveryStatus
import com.example.data.model.MessageType
import com.example.ui.screens.VaultScreen
import com.example.ui.theme.FutureMeTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Temporary: reports what the vault actually renders when it is opened on a capsule.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class VaultFocusDiagnosticTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun capsule(id: String, status: DeliveryStatus) = CapsuleMessage(
        id = id,
        ownerId = "owner",
        title = "Letter $id",
        content = "Content of $id",
        type = MessageType.TEXT,
        createdAtMillis = 1L,
        deliveryAtMillis = 2L,
        status = status
    )

    @Test
    fun diagnosticFocusedCapsule() {
        val messages = (1..12).map { capsule("msg-$it", DeliveryStatus.DELIVERED) }
        composeTestRule.setContent {
            FutureMeTheme(language = AppLanguage.EN, reducedMotion = true) {
                CompositionLocalProvider(
                    LocalAppLanguage provides AppLanguage.EN,
                    LocalAppStrings provides EnglishStrings,
                    LocalReducedMotion provides true
                ) {
                    VaultScreen(
                        messages = messages,
                        onBack = {},
                        onDeleteMessage = {},
                        initialFocusId = "msg-12"
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        val nodes = composeTestRule.onAllNodesWithTag("vault_card_msg-12").fetchSemanticsNodes()
        println("DIAG-COUNT=" + nodes.size)
        nodes.forEach { println("DIAG-BOUNDS=" + it.boundsInRoot) }
        println("DIAG-BEGIN")
        println(composeTestRule.onRoot().printToString())
        println("DIAG-END")
    }
}
