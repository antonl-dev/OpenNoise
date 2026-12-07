package dev.antonl.opennoise

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import dev.antonl.opennoise.ui.OpenNoiseScreen
import dev.antonl.opennoise.ui.OpenNoiseViewModel

/**
 * Entry point for OpenNoise.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                val vm: OpenNoiseViewModel = viewModel()
                OpenNoiseScreen(viewModel = vm)
            }
        }
    }
}
