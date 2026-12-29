package com.example

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.os.SystemClock
import android.util.Log
import android.content.Intent
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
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
 * Walks the app on whatever emulator it is installed on and saves one still per screen in both
 * orientations, so the tablet layout and the phone layout can be compared side by side.
 *
 * Debug/instrumentation only: the account is supplied out of band through instrumentation args.
 */
@RunWith(AndroidJUnit4::class)
class FuturityTabletPassTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private lateinit var scenario: ActivityScenario<MainActivity>

    private val arguments = InstrumentationRegistry.getArguments()
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var viewModel: FutureMeViewModel
    private lateinit var shotDir: File
    private val createdIds = mutableListOf<String>()

    private fun label(): String = arguments.getString("label") ?: "device"

    private fun isTabletScreen(): Boolean =
        context.resources.configuration.smallestScreenWidthDp >= 600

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

    private fun device(): UiDevice = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())

    /** Large screens ignore an activity's orientation request, so turn the device instead. */
    private fun setLandscape() {
        device().setOrientationNatural()
        idle(2600L)
        dismissSystemDialog()
    }

    private fun setPortrait() {
        device().setOrientationLeft()
        idle(2600L)
        dismissSystemDialog()
    }

    /** The tablet launcher shows a one-time split-screen tip over the app; it would sit in every still. */
    private fun dismissSystemDialog() {
        val device = device()
        listOf("Got it", "Got it!", "OK", "تم").forEach { label ->
            val target = device.wait(Until.findObject(By.text(label)), 1200L)
            if (target != null) {
                target.click()
                idle(1200L)
            }
        }
    }

    /** The phone emulator sometimes raises a launcher ANR over the app; it would sit in every still. */
    private fun dismissAnr() {
        val device = device()
        listOf("Wait", "انتظار").forEach { label ->
            val target = device.wait(Until.findObject(By.text(label)), 700L)
            if (target != null) {
                target.click()
                idle(1200L)
            }
        }
    }

    private fun step(name: String) {
        Log.i("TabletPass", "STEP $name")
    }

    /**
     * Click without waiting for the Compose clock to settle: a live app with endless ambient
     * animation never reports idle on a large screen, and performClick would block there forever.
     */
    private fun tap(tag: String) {
        dismissAnr()
        runCatching {
            compose.mainClock.autoAdvance = false
            compose.onNodeWithTag(tag).performClick()
        }
        compose.mainClock.autoAdvance = true
        idle(1200L)
    }

    /** Scratches a capsule's gold foil off, the way a finger would, until the letter shows. */
    private fun scratchFoil(tag: String) {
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
        dismissAnr()
        Log.i("TabletPass", "SHOT $name")
        idle(500L)
        // Name each frame by the orientation it actually has: a tablet's natural orientation is
        // landscape and a phone's is portrait, so the requested rotation is not the answer.
        val isLandscape = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val base = name.removeSuffix("-landscape").removeSuffix("-portrait")
        val suffix = if (isLandscape) "landscape" else "portrait"
        val bitmap: Bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
        val file = File(shotDir, "${label()}-$base-$suffix.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        bitmap.recycle()
    }

    @Test(timeout = 900000)
    fun walkEveryScreen() {
        val username = arguments.getString("futurityUsername")
        val password = arguments.getString("futurityPassword")
        assumeTrue("An explicit live test account is required", !username.isNullOrBlank() && !password.isNullOrBlank())

        val model = vm()
        scenario.onActivity { activity ->
            viewModel = ViewModelProvider(activity)[FutureMeViewModel::class.java]
            viewModel.signIn(username!!, password!!)
        }
        awaitUntil(90000) { model.uiState.value.activeAccount != null }
        idle(2500L)
        // Animations off for the pass: an endless rain animation keeps the compose clock busy and
        // the framework never reports idle, which stalls waits and screenshots.
        scenario.onActivity {
            model.setReducedMotion(true)
            model.setGoldenRainEnabled(false)
        }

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

        // 1. Composer
        scenario.onActivity { model.navigateTo(AppRoute.Home) }
        waitForTag("home_hero_prompt")
        dismissSystemDialog()
        idle(2500L)
        shot("home-landscape")
        setPortrait()
        shot("home-portrait")
        setLandscape()

        step("vault")
        // 2. Vault list
        scenario.onActivity { model.navigateTo(AppRoute.Vault) }
        waitForTag("vault_tablet_split")
        idle(2600L)
        shot("vault-landscape")
        setPortrait()
        shot("vault-portrait")
        setLandscape()

        // The sealed card in the light theme too, so the mark is seen in both.
        scenario.onActivity { model.setThemeStyle(AppThemeStyle.WHITE_GOLD) }
        idle(2400L)
        shot("vault-light")
        scenario.onActivity { model.setThemeStyle(AppThemeStyle.BLACK_GOLD) }
        idle(2000L)

        // Open a sealed capsule: the card itself, the wavy line, and the mark that rides it.
        val sealedTile = "vault_tile_$sealedId"
        if (waitForTag(sealedTile, 10000L)) {
            tap(sealedTile)
            if (waitForTag("vault_card_$sealedId", 10000L)) {
                idle(2000L)
                shot("sealed-card")
                scenario.onActivity { model.setThemeStyle(AppThemeStyle.WHITE_GOLD) }
                idle(2400L)
                shot("sealed-card-light")
                scenario.onActivity { model.setThemeStyle(AppThemeStyle.BLACK_GOLD) }
                idle(2000L)
            }
            if (waitForTag("vault_reader_close", 4000L)) tap("vault_reader_close")
            idle(1200L)
        }

        step("capsule")
        // 3. Capsule open / read, once the short capsule is actually delivered
        val shortId = openId
        if (shortId != null) {
            awaitUntil(150000) {
                model.uiState.value.messages.any { it.id == shortId && it.status == DeliveryStatus.DELIVERED }
            }
            idle(2500L)
            runCatching {
                scenario.onActivity { model.navigateTo(AppRoute.Vault) }
                idle(1500L)
                // Tablet: pick the capsule in the list first. Phone: the card is already on screen.
                if (isTabletScreen()) tap("vault_tile_$shortId") else idle(400L)
                tap("vault_card_$shortId")
            }
            shot("capsule-open-landscape")
            setPortrait()
            shot("capsule-open-portrait")
            setLandscape()

            // Scratch the foil off the opened capsule and shoot the letter itself, both themes.
            val foil = "vault_gold_foil_$shortId"
            if (waitForTag(foil, 8000L)) scratchFoil(foil)
            if (waitForTag("vault_revealed_text_$shortId", 6000L)) {
                shot("capsule-revealed")
                scenario.onActivity { model.setThemeStyle(AppThemeStyle.WHITE_GOLD) }
                idle(2400L)
                shot("capsule-revealed-light")
                scenario.onActivity { model.setThemeStyle(AppThemeStyle.BLACK_GOLD) }
                idle(2000L)
            }
        }

        step("settings")
        // 4. Settings. Tablet: the snake wound across the width, plus its side panel.
        // Phone: the untouched constellation snake, opened the way a person opens it.
        val isTablet = context.resources.configuration.smallestScreenWidthDp >= 600
        scenario.onActivity { model.navigateTo(AppRoute.Settings) }
        if (isTablet) {
            waitForTag("settings_tablet_split")
            idle(2600L)
            // The snake on its own first, in both orientations, then the panel over it.
            shot("settings")
            setPortrait()
            shot("settings")
            setLandscape()
            tap("settings_tile_account")
            waitForTag("settings_tile_panel", 6000L)
            idle(1600L)
            shot("settings-open")
            setPortrait()
            shot("settings-open")
            setLandscape()
        } else {
            // The phone opens its constellation snake by itself; tapping the starburst would close it.
            waitForTag("settings_speed_dial_button")
            waitForTag("speed_dial_item_account", 8000L)
            idle(3000L)
            shot("settings")
            setPortrait()
            shot("settings")
            setLandscape()
        }

        step("cleanup")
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
