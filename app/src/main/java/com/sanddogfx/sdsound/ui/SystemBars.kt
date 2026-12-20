package com.sanddogfx.sdsound.ui

import android.os.Build
import android.view.View
import android.view.Window
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.sanddogfx.sdsound.core.InkColors

/**
 * Android lets an app pick only dark or light icons for the clock, battery and the buttons at the
 * bottom, not a colour. Pick whichever reads better on the current paper: dark on light paper,
 * light on dark paper, whatever the hue, saturation and brightness.
 */
fun lightSystemBars(paperArgb: Int): Boolean =
    InkColors.contrast(paperArgb, 0xFF000000.toInt()) >= InkColors.contrast(paperArgb, 0xFFFFFFFF.toInt())

/** See-through system bars with icons that read on the paper, for the given window. */
fun applySystemBars(window: Window, view: View, light: Boolean) {
    @Suppress("DEPRECATION")
    window.statusBarColor = android.graphics.Color.TRANSPARENT
    @Suppress("DEPRECATION")
    window.navigationBarColor = android.graphics.Color.TRANSPARENT
    // No grey scrim behind Android's buttons.
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        window.isNavigationBarContrastEnforced = false
        window.isStatusBarContrastEnforced = false
    }
    WindowCompat.getInsetsController(window, view).apply {
        isAppearanceLightStatusBars = light
        isAppearanceLightNavigationBars = light
    }
}

/**
 * Call inside a dialog: while a dialog is open, Android takes the bar icons from the dialog's own
 * window, which otherwise keeps the system default and can show light buttons on light paper.
 */
@Composable
fun DialogSystemBars() {
    val view = LocalView.current
    val light = lightSystemBars(palette.paper.toArgb())
    SideEffect {
        var v: Any? = view
        while (v != null && v !is DialogWindowProvider) v = (v as? View)?.parent
        val window = (v as? DialogWindowProvider)?.window ?: return@SideEffect
        applySystemBars(window, view, light)
    }
}
