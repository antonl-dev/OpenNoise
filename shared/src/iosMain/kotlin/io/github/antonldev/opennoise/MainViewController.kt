package io.github.antonldev.opennoise

import androidx.compose.ui.window.ComposeUIViewController
import io.github.antonldev.opennoise.ui.OpenNoiseApp
import platform.UIKit.UIViewController

/**
 * iOS entry point hosting the shared Compose Multiplatform UI.
 */
fun MainViewController(): UIViewController = ComposeUIViewController {
    OpenNoiseApp()
}
