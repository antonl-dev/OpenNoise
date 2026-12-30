package io.github.antonldev.opennoise.ui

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
import androidx.compose.material3.Button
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.antonldev.opennoise.data.UpdateState
import io.github.antonldev.opennoise.model.AppSettings
import io.github.antonldev.opennoise.model.MusicClient
import io.github.antonldev.opennoise.model.PerformanceMode
import io.github.antonldev.opennoise.model.PreviewSource
import io.github.antonldev.opennoise.platform.isIosPlatform
import io.github.antonldev.opennoise.model.StartupMode
import io.github.antonldev.opennoise.model.ThemeMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    settings: AppSettings,
    sheetBg: Color,
    primaryText: Color,
    secondaryText: Color,
    dividerColor: Color,
    onDismiss: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onStartupModeChange: (StartupMode) -> Unit,
    onAutoPlayChange: (Boolean) -> Unit,
    onPreviewSourceChange: (PreviewSource) -> Unit,
    onShowDotsChange: (Boolean) -> Unit,
    onLargeLabelsChange: (Boolean) -> Unit,
    isLowEndDetected: Boolean,
    onPerformanceModeChange: (PerformanceMode) -> Unit,
    onBlurHudChange: (Boolean) -> Unit,
    installedClients: List<MusicClient>,
    onSelectDefaultClient: (MusicClient?) -> Unit,
    currentVersion: String,
    updateState: UpdateState,
    onCheckForUpdates: () -> Unit,
    onOpenGitHub: () -> Unit,
    onOpenReleaseUrl: (String) -> Unit,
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
            Text("Settings", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            ThemeSelector(selected = settings.themeMode, onSelect = onThemeModeChange)
            StartupModeSelector(selected = settings.startupMode, onSelect = onStartupModeChange)
            SettingsToggleRow(
                title = "Auto-play preview on tap",
                subtitle = "Start playing 30s clips immediately when selecting a genre",
                checked = settings.autoPlayOnTap,
                secondaryText = secondaryText,
                onCheckedChange = onAutoPlayChange,
            )
            PreviewSourceSelector(selected = settings.previewSource, onSelect = onPreviewSourceChange)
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
            PerformanceModeSelector(
                selected = settings.performanceMode,
                isLowEndDetected = isLowEndDetected,
                secondaryText = secondaryText,
                onSelect = onPerformanceModeChange,
            )
            SettingsToggleRow(
                title = "Frosted glass HUD",
                subtitle = "Blur map behind controls (may reduce 3D framerate)",
                checked = settings.blurHud,
                secondaryText = secondaryText,
                onCheckedChange = onBlurHudChange,
            )
            DefaultMusicAppSelector(
                defaultClient = settings.defaultClient,
                installedClients = installedClients,
                onSelectDefaultClient = onSelectDefaultClient,
            )
            HorizontalDivider(color = dividerColor)
            AboutSection(
                currentVersion = currentVersion,
                updateState = updateState,
                secondaryText = secondaryText,
                onCheckForUpdates = onCheckForUpdates,
                onOpenGitHub = onOpenGitHub,
                onOpenReleaseUrl = onOpenReleaseUrl,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> SettingsOptionRow(
    options: List<T>,
    selected: T,
    labelFor: (T) -> String,
    onSelect: (T) -> Unit,
) {
    if (isIosPlatform) {
        val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
        CupertinoSegmentedControl(
            options = options,
            selected = selected,
            labelFor = labelFor,
            isDark = isDark,
            onSelect = onSelect,
        )
    } else {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            options.forEach { item ->
                FilterChip(selected = selected == item, onClick = { onSelect(item) }, label = { Text(labelFor(item)) })
            }
        }
    }
}

@Composable
private fun StartupModeSelector(selected: StartupMode, onSelect: (StartupMode) -> Unit) {
    Column {
        Text("On startup", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
        Spacer(modifier = Modifier.height(6.dp))
        SettingsOptionRow(StartupMode.entries, selected, { it.label }, onSelect)
    }
}

@Composable
private fun ThemeSelector(selected: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    Column {
        Text("Theme", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
        Spacer(modifier = Modifier.height(6.dp))
        SettingsOptionRow(ThemeMode.entries, selected, { it.label }, onSelect)
    }
}

@Composable
private fun PreviewSourceSelector(selected: PreviewSource, onSelect: (PreviewSource) -> Unit) {
    Column {
        Text("Preview audio source", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
        Spacer(modifier = Modifier.height(6.dp))
        SettingsOptionRow(PreviewSource.entries, selected, { it.label }, onSelect)
    }
}

@Composable
private fun PerformanceModeSelector(
    selected: PerformanceMode,
    isLowEndDetected: Boolean,
    secondaryText: Color,
    onSelect: (PerformanceMode) -> Unit,
) {
    Column {
        Text("Performance & animations", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
        Text(
            text = if (isLowEndDetected) "Auto detected a budget device (reduced animations)" else "Auto uses full animations on this device",
            style = MaterialTheme.typography.bodySmall,
            color = secondaryText,
        )
        Spacer(modifier = Modifier.height(6.dp))
        SettingsOptionRow(PerformanceMode.entries, selected, { it.label }, onSelect)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DefaultMusicAppSelector(
    defaultClient: MusicClient?,
    installedClients: List<MusicClient>,
    onSelectDefaultClient: (MusicClient?) -> Unit,
) {
    val options = installedClients.ifEmpty { MusicClient.entries }
    Column {
        Text("Default music app", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
        Spacer(modifier = Modifier.height(6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            FilterChip(
                selected = defaultClient == null,
                onClick = { onSelectDefaultClient(null) },
                label = { Text("Auto") },
            )
            options.forEach { client ->
                FilterChip(
                    selected = defaultClient == client,
                    onClick = { onSelectDefaultClient(client) },
                    label = { Text(client.label) },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AboutSection(
    currentVersion: String,
    updateState: UpdateState,
    secondaryText: Color,
    onCheckForUpdates: () -> Unit,
    onOpenGitHub: () -> Unit,
    onOpenReleaseUrl: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("OpenNoise v$currentVersion • GPL-3.0", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        Text(
            text = "Inspired by Every Noise at Once. Genre coordinates from EveryNoise-Watch.",
            style = MaterialTheme.typography.bodySmall,
            color = secondaryText,
        )
        Spacer(modifier = Modifier.height(2.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick = onOpenGitHub) { Text("View Source on GitHub") }
            OutlinedButton(onClick = onCheckForUpdates, enabled = updateState !is UpdateState.Checking) {
                Text(if (updateState is UpdateState.Checking) "Checking..." else "Check for Updates")
            }
        }
        when (updateState) {
            is UpdateState.UpToDate -> {
                Text(
                    text = "You're up to date (v${updateState.currentVersion}).",
                    style = MaterialTheme.typography.bodySmall,
                    color = secondaryText,
                )
            }
            is UpdateState.Available -> {
                Text(
                    text = "Update available: v${updateState.latestVersion}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium,
                )
                Button(onClick = { onOpenReleaseUrl(updateState.releaseUrl) }) {
                    Text("Download v${updateState.latestVersion}")
                }
            }
            is UpdateState.Error -> {
                Text(
                    text = "Couldn't check for updates. Check your connection.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            UpdateState.Idle, UpdateState.Checking -> Unit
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
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = secondaryText)
        }
        if (isIosPlatform) {
            CupertinoSwitch(checked = checked, onCheckedChange = onCheckedChange)
        } else {
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}
