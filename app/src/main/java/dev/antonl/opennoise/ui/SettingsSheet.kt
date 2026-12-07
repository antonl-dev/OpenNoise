package dev.antonl.opennoise.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.antonl.opennoise.model.AppSettings
import dev.antonl.opennoise.model.MusicClient
import dev.antonl.opennoise.model.PreviewSource
import dev.antonl.opennoise.model.ThemeMode

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsSheet(
    settings: AppSettings,
    sheetBg: Color,
    primaryText: Color,
    secondaryText: Color,
    dividerColor: Color,
    onDismiss: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onAutoPlayChange: (Boolean) -> Unit,
    onPreviewSourceChange: (PreviewSource) -> Unit,
    onShowDotsChange: (Boolean) -> Unit,
    onLargeLabelsChange: (Boolean) -> Unit,
    visibleClients: List<MusicClient>,
    onToggleClient: (MusicClient) -> Unit,
    onResetClientsAuto: () -> Unit,
    onOpenGitHub: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = sheetBg,
        contentColor = primaryText,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .padding(bottom = 16.dp),
        ) {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )

            Column {
                Text(
                    text = "Theme",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { onThemeModeChange(mode) },
                            label = { Text(mode.label) },
                        )
                    }
                }
            }

            SettingsToggleRow(
                title = "Auto-play preview on tap",
                subtitle = "Start playing 30s clips immediately when selecting a genre",
                checked = settings.autoPlayOnTap,
                secondaryText = secondaryText,
                onCheckedChange = onAutoPlayChange,
            )

            Column {
                Text(
                    text = "Preview audio source",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    PreviewSource.entries.forEach { source ->
                        FilterChip(
                            selected = settings.previewSource == source,
                            onClick = { onPreviewSourceChange(source) },
                            label = { Text(source.label) },
                        )
                    }
                }
            }

            SettingsToggleRow(
                title = "Show background dots",
                subtitle = "Display subtle dots for zoomed-out genres",
                checked = settings.showBackgroundDots,
                secondaryText = secondaryText,
                onCheckedChange = onShowDotsChange,
            )

            SettingsToggleRow(
                title = "Larger genre tags",
                subtitle = "Easier-to-tap labels on the map",
                checked = settings.largeLabels,
                secondaryText = secondaryText,
                onCheckedChange = onLargeLabelsChange,
            )

            Column {
                Text(
                    text = "Music app buttons",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    FilterChip(
                        selected = settings.customClients == null,
                        onClick = onResetClientsAuto,
                        label = { Text("Auto (Installed)") },
                    )
                    MusicClient.entries.forEach { client ->
                        FilterChip(
                            selected = client in visibleClients && settings.customClients != null,
                            onClick = { onToggleClient(client) },
                            label = { Text(client.label) },
                        )
                    }
                }
            }

            HorizontalDivider(color = dividerColor)

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "OpenNoise v0.4.0 • GPL-3.0",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = "Inspired by Every Noise at Once. Genre coordinates from EveryNoise-Watch.",
                    style = MaterialTheme.typography.bodySmall,
                    color = secondaryText,
                )
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedButton(onClick = onOpenGitHub) {
                    Text("View Source on GitHub")
                }
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    secondaryText: Color,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = secondaryText,
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
