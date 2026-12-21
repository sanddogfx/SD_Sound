package com.sanddogfx.sdsound

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import androidx.compose.ui.test.center
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.down
import androidx.compose.ui.test.up
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sanddogfx.sdsound.core.Settings
import com.sanddogfx.sdsound.core.ThemeMode
import com.sanddogfx.sdsound.ui.AppScaffold
import com.sanddogfx.sdsound.ui.SdTheme
import com.sanddogfx.sdsound.ui.SettingsScreen
import com.sanddogfx.sdsound.ui.Tab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Presses real controls and compares pixels before and while the finger is down.
 * The press ripple must be visible at 10 and 30 %, absent at 0, by day and night, with the LCD shadow on.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "ru-w411dp-h891dp-xxhdpi")
class RippleTest {
    @get:Rule val compose = createComposeRule()

    /** Pixels that differ between the idle screen and the screen with a finger resting on [node] (ripple settled). */
    private fun changed(node: SemanticsNodeInteraction, name: String): Int {
        val root = compose.onRoot()
        root.captureRoboImage("build/screenshots/ripple_${name}_before.png")
        val before = root.captureToImage().asAndroidBitmap()
        node.performTouchInput { down(center) }
        root.captureRoboImage("build/screenshots/ripple_${name}_during.png") // waits until the ripple has finished moving
        val during = root.captureToImage().asAndroidBitmap()
        var n = 0
        for (y in 0 until before.height) for (x in 0 until before.width) if (before.getPixel(x, y) != during.getPixel(x, y)) n++
        node.performTouchInput { up() }
        return n
    }

    private fun themed(press: Int, night: Boolean, shadow: Int, content: @Composable () -> Unit) =
        compose.setContent { SdTheme(night, shadow = shadow, press = press) { content() } }

    @Composable private fun plain() = Box(Modifier.size(200.dp, 80.dp).testTag("t").clickable { })
    @Composable private fun listRow() = LazyColumn { items(5) { Box(Modifier.fillMaxWidth().height(60.dp).testTag("t$it").clickable { }) } }

    @Test fun plain_press10() { themed(10, false, 0) { plain() }; assertTrue(changed(compose.onNodeWithTag("t"), "plain_press10") > 1000) }
    @Test fun plain_press30() { themed(30, false, 0) { plain() }; assertTrue(changed(compose.onNodeWithTag("t"), "plain_press30") > 1000) }
    @Test fun plain_press0() { themed(0, false, 0) { plain() }; assertEquals(0, changed(compose.onNodeWithTag("t"), "plain_press0")) }
    @Test fun plain_night() { themed(10, true, 0) { plain() }; assertTrue(changed(compose.onNodeWithTag("t"), "plain_night") > 1000) }
    @Test fun plain_shadow() { themed(10, false, 15) { plain() }; assertTrue(changed(compose.onNodeWithTag("t"), "plain_shadow") > 1000) }
    @Test fun list_row() { themed(10, false, 0) { listRow() }; assertTrue(changed(compose.onNodeWithTag("t1"), "list_row") > 1000) }
    @Test fun tab_bar() {
        themed(10, false, 15) { AppScaffold(Tab.PLAYER, PlayerUiState()) { } }
        val tabs = compose.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
        assertTrue(changed(tabs[2], "tab_bar") > 300)
    }
    @Test fun settings_row() {
        themed(10, false, 15) { SettingsScreen(Settings(theme = ThemeMode.SYSTEM), com.sanddogfx.sdsound.UpdateState.UpToDate, "0.1.1") }
        assertTrue(changed(compose.onAllNodes(isToggleable())[0], "settings_row") > 300)
    }
}
