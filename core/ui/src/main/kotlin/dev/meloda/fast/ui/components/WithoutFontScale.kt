package dev.meloda.fast.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

/**
 * Lays out [content] as if the system font scale were 1, so text sizes in sp
 * equal the same sizes in dp. Telegram behaves this way, and the screens that
 * follow its look use this wrapper.
 */
@Composable
fun WithoutFontScale(content: @Composable () -> Unit) {
    val systemDensity = LocalDensity.current

    CompositionLocalProvider(
        LocalDensity provides Density(density = systemDensity.density, fontScale = 1f),
        content = content
    )
}
