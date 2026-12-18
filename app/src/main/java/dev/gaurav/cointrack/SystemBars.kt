package dev.gaurav.cointrack

import android.os.Build
import android.view.View
import android.view.Window
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.tappableElement
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.core.graphics.drawable.toDrawable
import androidx.core.view.WindowCompat

// The Android 15 AOSP image keeps three-button navigation icons in the device theme
// even when the app requests the opposite color. Only protect that particular case.
internal data class ButtonBar(val left: Int, val right: Int, val bottom: Int, val color: Color)

internal fun Palette.buttonBar(api: Int, systemNight: Boolean, left: Int, right: Int, bottom: Int): ButtonBar? =
    if (api == 35 && night != systemNight && (left > 0 || right > 0 || bottom > 0)) {
        ButtonBar(left, right, bottom, faint)
    } else null

@Composable
internal fun navigationButtonBar(): ButtonBar? {
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val nav = WindowInsets.navigationBars
    val taps = WindowInsets.tappableElement
    return colors.buttonBar(
        Build.VERSION.SDK_INT, isSystemInDarkTheme(),
        left = minOf(nav.getLeft(density, direction), taps.getLeft(density, direction)),
        right = minOf(nav.getRight(density, direction), taps.getRight(density, direction)),
        bottom = minOf(nav.getBottom(density), taps.getBottom(density))
    )
}

// Paint the reserved pixels in window coordinates. A draggable sheet's own bounds
// move with the sheet and can be narrower than the screen on larger devices.
@Composable
private fun NavigationBackdrop(view: View, bar: ButtonBar) {
    DisposableEffect(view, bar) {
        fun strip(size: Int) = if (size > 0) bar.color.toArgb().toDrawable() else null
        val left = strip(bar.left)
        val right = strip(bar.right)
        val bottom = strip(bar.bottom)
        val strips = listOfNotNull(left, right, bottom)
        fun layout() {
            val w = view.width
            val h = view.height
            left?.setBounds(0, 0, bar.left, h)
            right?.setBounds(w - bar.right, 0, w, h)
            bottom?.setBounds(0, h - bar.bottom, w, h)
        }
        val listener = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> layout() }
        layout()
        strips.forEach(view.overlay::add)
        view.addOnLayoutChangeListener(listener)
        onDispose {
            view.removeOnLayoutChangeListener(listener)
            strips.forEach(view.overlay::remove)
        }
    }
}

@Composable
internal fun SystemBarIcons(window: Window, bar: ButtonBar?) {
    val night = colors.night
    if (bar != null) NavigationBackdrop(window.decorView, bar)
    SideEffect {
        if (Build.VERSION.SDK_INT == 35 && window.isNavigationBarContrastEnforced) {
            window.isNavigationBarContrastEnforced = false
        }
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !night
            isAppearanceLightNavigationBars = if (bar == null) !night else night
        }
    }
}
