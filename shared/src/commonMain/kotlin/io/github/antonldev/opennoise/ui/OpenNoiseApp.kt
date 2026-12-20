package io.github.antonldev.opennoise.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import io.github.antonldev.opennoise.model.ThemeMode

/**
 * Shared root composable for OpenNoise across Android and iOS.
 */
@Composable
fun OpenNoiseApp(
    currentVersion: String = "0.9.4",
    onThemeChanged: ((Boolean) -> Unit)? = null,
) {
    val viewModel = remember { OpenNoiseViewModel(currentVersion = currentVersion) }
    val settings by viewModel.settings.collectAsState()
    val isDark = when (settings.themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    DisposableEffect(viewModel) {
        onDispose { viewModel.clear() }
    }

    LaunchedEffect(isDark) {
        onThemeChanged?.invoke(isDark)
    }

    MaterialTheme(
        colorScheme = if (isDark) darkColorScheme() else lightColorScheme(),
    ) {
        OpenNoiseScreen(viewModel = viewModel, isDark = isDark)
    }
}
