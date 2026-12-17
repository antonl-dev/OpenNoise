package io.github.antonldev.opennoise.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import io.github.antonldev.opennoise.model.Genre
import io.github.antonldev.opennoise.model.MusicClient
import io.github.antonldev.opennoise.platform.ClientIcon
import io.github.antonldev.opennoise.platform.isIosPlatform

@Composable
internal fun PlayerMoreMenu(
    isDark: Boolean,
    hazeState: HazeState?,
    hasNearby: Boolean,
    hasMultipleClients: Boolean,
    searchGenreLabel: String?,
    onShowNearby: () -> Unit,
    onSearchGenre: () -> Unit,
    onSwitchApp: () -> Unit,
    onClose: () -> Unit,
) {
    val menuContent: @Composable () -> Unit = {
        Column(modifier = Modifier.width(IntrinsicSize.Max).padding(vertical = 4.dp)) {
            if (hasNearby) {
                PlayerMoreMenuItem(label = "Nearby genres", onClick = onShowNearby)
            }
            if (searchGenreLabel != null) {
                PlayerMoreMenuItem(label = searchGenreLabel, onClick = onSearchGenre)
            }
            if (hasMultipleClients) {
                PlayerMoreMenuItem(label = "Switch music app", onClick = onSwitchApp)
            }
            PlayerMoreMenuItem(label = "Close player", onClick = onClose)
        }
    }

    if (isIosPlatform) {
        CupertinoGlassSurface(isDark = isDark, shape = RoundedCornerShape(14.dp), content = menuContent)
    } else {
        HudGlassSurface(
            isDark = isDark,
            shape = RoundedCornerShape(16.dp),
            fallbackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            hazeState = hazeState,
            fallbackTonalElevation = 8.dp,
            fallbackShadowElevation = 8.dp,
            tintAlpha = if (isDark) 0.52f else 0.66f,
            content = menuContent,
        )
    }
}

@Composable
private fun PlayerMoreMenuItem(label: String, onClick: () -> Unit) {
    Text(
        text = label,
        color = MaterialTheme.colorScheme.onSurface,
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun NearbyGenresDialog(
    genreName: String,
    nearbyGenres: List<Genre>,
    onDismiss: () -> Unit,
    onSelect: (Genre) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Near $genreName") },
        text = {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                nearbyGenres.forEach { neighbor ->
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, Color(neighbor.colorArgb).copy(alpha = 0.55f)),
                        modifier = Modifier.clickable { onSelect(neighbor) },
                    ) {
                        Text(
                            neighbor.name,
                            color = Color(neighbor.colorArgb),
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
internal fun MusicAppPickerDialog(
    clients: List<MusicClient>,
    hasInstalled: Boolean,
    onDismiss: () -> Unit,
    onPick: (MusicClient) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Open in app") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = if (hasInstalled) "Choose your default music app:" else "No music apps detected (opens in browser):",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
                clients.forEach { client ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onPick(client) }
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                    ) {
                        ClientIcon(client = client, modifier = Modifier.size(22.dp))
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(client.label, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
