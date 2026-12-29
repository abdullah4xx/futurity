package com.example

import android.content.Intent
import android.graphics.Bitmap
import android.os.SystemClock
import android.util.Log
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.core.localization.AppLanguage
import com.example.data.model.AppThemeStyle
import com.example.data.model.DeliveryStatus
import com.example.ui.components.HomeTourPreferences
import com.example.ui.components.SettingsTourPreferences
import com.example.ui.components.VaultTourPreferences
import com.example.ui.state.AppRoute
import com.example.ui.state.FutureMeViewModel
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream

/**
 * Shoots the sealed capsule card and an opened one in both themes, at the size a phone really
 * draws them, so the mark on the wavy line can be judged as it is and not zoomed.
 *
 * Debug/instrumentation only: the account is supplied out of band through instrumentation args.
 */
@RunWith(AndroidJUnit4::class)
class FuturitySealStillsTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private lateinit var scenario: ActivityScenario<MainActivity>

    private val arguments = InstrumentationRegistry.getArguments()
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var viewModel: FutureMeViewModel
    private lateinit var shotDir: File
    private val createdIds = mutableListOf<String>()

    private fun label(): String = arguments.getString("label") ?: "seal"

    @Before
    fun prepare() {
        HomeTourPreferences.markSeen(context)
        VaultTourPreferences.markSeen(context)
        SettingsTourPreferences.markSeen(context)
        shotDir = File(context.getExternalFilesDir(null), "shots").apply { mkdirs() }
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra(MainActivity.EXTRA_SKIP_SPLASH, true)
        scenario = ActivityScenario.launch(intent)
    }

    private fun vm(): FutureMeViewModel {
        if (!::viewModel.isInitialized) {
            scenario.onActivity { activity ->
                viewModel = ViewModelProvider(activity)[FutureMeViewModel::class.java]
            }
        }
        return viewModel
    }

    private fun idle(millis: Long = 900L) {
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        SystemClock.sleep(millis)
    }

    private fun waitForTag(tag: String, timeoutMs: Long = 20000L): Boolean {
        val deadline = SystemClock.uptimeMillis() + timeoutMs
        while (SystemClock.uptimeMillis() < deadline) {
            val found = runCatching {
                compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
            }.getOrDefault(false)
            if (found) return true
            SystemClock.sleep(300L)
        }
        return false
    }

    private fun awaitUntil(timeoutMs: Long, predicate: () -> Boolean): Boolean {
        val deadline = SystemClock.uptimeMillis() + timeoutMs
        while (SystemClock.uptimeMillis() < deadline) {
            if (predicate()) return true
            SystemClock.sleep(400L)
        }
        return predicate()
    }

    private fun shot(name: String) {
        Log.i("SealStills", "SHOT $name")
        idle(600L)
        val bitmap: Bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
        val file = File(shotDir, "${label()}-$name.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        bitmap.recycle()
    }

    /** A live app never reports idle, so the compose clock is driven by hand for gestures. */
    private fun tap(tag: String) {
        runCatching {
            compose.mainClock.autoAdvance = false
            compose.onNodeWithTag(tag).performClick()
        }
        compose.mainClock.autoAdvance = true
        idle(1200L)
    }

    private fun scratch(tag: String) {
        repeat(22) { i ->
            runCatching {
                compose.mainClock.autoAdvance = false
                compose.onNodeWithTag(tag).performTouchInput {
                    val y = height * (0.06f + 0.042f * i)
                    swipe(
                        start = Offset(width * 0.06f, y),
                        end = Offset(width * 0.94f, y),
                        durationMillis = 90L
                    )
                }
            }
            compose.mainClock.autoAdvance = true
            SystemClock.sleep(110L)
        }
    }

    private fun theme(style: AppThemeStyle) {
        scenario.onActivity { vm().setThemeStyle(style) }
        idle(2200L)
    }

    @Test(timeout = 900000)
    fun sealAndOpenedCard() {
        val username = arguments.getString("futurityUsername")
        val password = arguments.getString("futurityPassword")
        assumeTrue("An explicit live test account is required", !username.isNullOrBlank() && !password.isNullOrBlank())

        val model = vm()
        scenario.onActivity { viewModel.signIn(username!!, password!!) }
        awaitUntil(90000) { model.uiState.value.activeAccount != null }
        idle(2500L)
        // Animations off: endless ambient motion keeps the compose clock busy and screenshots stall.
        scenario.onActivity {
            model.setReducedMotion(true)
            model.setGoldenRainEnabled(false)
            model.updateLanguage(AppLanguage.AR)
            model.setThemeStyle(AppThemeStyle.BLACK_GOLD)
        }
        idle(2000L)

        val now = System.currentTimeMillis()
        var sealedId: String? = null
        var openId: String? = null
        scenario.onActivity {
            sealedId = model.saveTextMessage(
                existingId = null,
                title = "",
                content = "لنفسي بعد سنة: أتمنى أكون خلصت حاجة أحبها ولسه بضحك بنفس الطريقة.",
                deliveryAtMillis = now + 1000L * 60L * 60L * 24L * 40L,
                recipientId = null,
                recipientName = null,
                asDraft = false
            )?.id
            openId = model.saveTextMessage(
                existingId = null,
                title = "",
                content = "ده كان يوم طويل، بس حسيت إني عملت حاجة صح. افتكرت الحاجة دي دلوقتي وقلت أسجلها.",
                deliveryAtMillis = System.currentTimeMillis() + 55000L,
                recipientId = null,
                recipientName = null,
                asDraft = false
            )?.id
        }
        sealedId?.let { createdIds.add(it) }
        openId?.let { createdIds.add(it) }
        awaitUntil(60000) { model.uiState.value.messages.size >= 2 }
        idle(2000L)

        val sealed = sealedId
        val open = openId
        assertTrue("the sealed capsule was not saved", sealed != null)
        assertTrue("the capsule that should open was not saved", open != null)

        // 1. The sealed card, dark then light.
        scenario.onActivity { model.navigateTo(AppRoute.Vault) }
        waitForTag("vault_card_$sealed", 30000L)
        idle(2600L)
        shot("sealed-black-gold")
        theme(AppThemeStyle.WHITE_GOLD)
        shot("sealed-white-gold")
        theme(AppThemeStyle.BLACK_GOLD)

        // 2. The same list once the short capsule is delivered and its foil is scratched off.
        awaitUntil(180000) {
            model.uiState.value.messages.any { it.id == open && it.status == DeliveryStatus.DELIVERED }
        }
        idle(2500L)
        val foil = "vault_gold_foil_$open"
        if (waitForTag(foil, 20000L)) {
            scratch(foil)
        }
        if (!waitForTag("vault_revealed_text_$open", 6000L)) {
            // A reveal can move the capsule into the archive; open the archive and look there.
            tap("vault_archived_button")
            waitForTag("vault_revealed_text_$open", 8000L)
        }
        idle(1500L)
        shot("open-black-gold")
        theme(AppThemeStyle.WHITE_GOLD)
        shot("open-white-gold")
        theme(AppThemeStyle.BLACK_GOLD)

        // Leave nothing behind on the account.
        scenario.onActivity { model.signIn(username!!, password!!) }
        awaitUntil(60000) { model.uiState.value.activeAccount != null }
        idle(1500L)
        createdIds.forEach { id ->
            runCatching { scenario.onActivity { model.deleteMessage(id, "") } }
        }
        idle(1000L)
        assertTrue(shotDir.listFiles()?.isNotEmpty() == true)
    }
}
