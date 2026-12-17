package io.github.antonldev.opennoise.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import io.github.antonldev.opennoise.model.EraFilter
import io.github.antonldev.opennoise.model.Genre
import io.github.antonldev.opennoise.platform.isIosPlatform

@Composable
internal fun TopSearchAndEraOverlay(
    genreCount: Int,
    searchQuery: String,
    searchResults: List<Genre>,
    historyGenres: List<Genre>,
    showHistory: Boolean,
    showEraStrip: Boolean,
    selectedEra: EraFilter,
    palette: ScreenPalette,
    hazeState: HazeState?,
    onQueryChange: (String) -> Unit,
    onClearQuery: () -> Unit,
    onToggleHistory: () -> Unit,
    onSelectGenreFromTop: (Genre) -> Unit,
    onSelectEra: (EraFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp)) {
        val searchSurfaceContent: @Composable () -> Unit = {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onQueryChange,
                placeholder = { Text("Search $genreCount genres...", color = palette.secondaryText, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingIcon = { Icon(if (isIosPlatform) Icons.Outlined.Search else Icons.Rounded.Search, "Search", tint = palette.secondaryText) },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = onClearQuery) { Icon(Icons.Rounded.Close, "Clear search", tint = palette.secondaryText) }
                        }
                        IconButton(onClick = onToggleHistory) {
                            Icon(
                                imageVector = if (isIosPlatform) Icons.Outlined.History else Icons.Rounded.History,
                                contentDescription = "History",
                                tint = if (showHistory) palette.primaryText else palette.secondaryText,
                            )
                        }
                    }
                },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = palette.primaryText, unfocusedTextColor = palette.primaryText, focusedBorderColor = Color.Transparent, unfocusedBorderColor = Color.Transparent),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (isIosPlatform) {
            CupertinoGlassSurface(isDark = palette.isDark, shape = RoundedCornerShape(14.dp)) {
                searchSurfaceContent()
            }
        } else {
            HudGlassSurface(
                isDark = palette.isDark,
                shape = RoundedCornerShape(28.dp),
                fallbackColor = palette.surfaceElevated,
                hazeState = hazeState,
                fallbackBorder = BorderStroke(1.dp, palette.dividerColor),
                fallbackTonalElevation = 8.dp,
                fallbackShadowElevation = 6.dp,
                tintAlpha = if (palette.isDark) 0.46f else 0.60f,
                content = searchSurfaceContent,
            )
        }
        TopGenreDropdown(genres = searchResults, palette = palette, hazeState = hazeState, onSelect = onSelectGenreFromTop)
        HistoryPillsStrip(
            visible = showHistory && searchResults.isEmpty(),
            genres = historyGenres,
            palette = palette,
            hazeState = hazeState,
            onSelect = onSelectGenreFromTop,
        )
        EraSelectorStrip(showEraStrip, selectedEra, palette, hazeState, onSelectEra)
    }
}

@Composable
private fun TopGenreDropdown(
    genres: List<Genre>,
    palette: ScreenPalette,
    hazeState: HazeState?,
    onSelect: (Genre) -> Unit,
) {
    AnimatedVisibility(visible = genres.isNotEmpty()) {
        HudGlassSurface(
            isDark = palette.isDark,
            shape = RoundedCornerShape(16.dp),
            fallbackColor = palette.surfaceElevated,
            hazeState = hazeState,
            fallbackBorder = BorderStroke(1.dp, palette.dividerColor),
            fallbackTonalElevation = 8.dp,
            fallbackShadowElevation = 6.dp,
            tintAlpha = if (palette.isDark) 0.64f else 0.74f,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(max = 260.dp),
        ) {
            LazyColumn {
                items(genres, key = { it.name }) { genre ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { onSelect(genre) }.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(Color(genre.colorArgb)))
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(genre.name, color = Color(genre.colorArgb), style = MaterialTheme.typography.bodyLarge)
                    }
                    HorizontalDivider(color = palette.dividerColor)
                }
            }
        }
    }
}

@Composable
private fun HistoryPillsStrip(
    visible: Boolean,
    genres: List<Genre>,
    palette: ScreenPalette,
    hazeState: HazeState?,
    onSelect: (Genre) -> Unit,
) {
    AnimatedVisibility(visible = visible) {
        HudGlassSurface(
            isDark = palette.isDark,
            shape = RoundedCornerShape(50),
            fallbackColor = palette.surfaceElevated,
            hazeState = hazeState,
            fallbackBorder = BorderStroke(1.dp, palette.dividerColor),
            fallbackTonalElevation = 6.dp,
            fallbackShadowElevation = 6.dp,
            tintAlpha = if (palette.isDark) 0.48f else 0.62f,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        ) {
            if (genres.isEmpty()) {
                Text(
                    text = "No recently played genres yet",
                    color = palette.secondaryText,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                )
            } else {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    items(genres, key = { it.name }) { genre ->
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color(genre.colorArgb).copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, Color(genre.colorArgb).copy(alpha = 0.55f)),
                            modifier = Modifier.clickable { onSelect(genre) },
                        ) {
                            Text(
                                text = genre.name,
                                color = Color(genre.colorArgb),
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EraSelectorStrip(
    visible: Boolean,
    selectedEra: EraFilter,
    palette: ScreenPalette,
    hazeState: HazeState?,
    onSelectEra: (EraFilter) -> Unit,
) {
    AnimatedVisibility(visible = visible) {
        HudGlassSurface(
            isDark = palette.isDark,
            shape = RoundedCornerShape(14.dp),
            fallbackColor = palette.surfaceElevated,
            hazeState = hazeState,
            fallbackBorder = BorderStroke(1.dp, palette.dividerColor),
            fallbackTonalElevation = 6.dp,
            fallbackShadowElevation = 6.dp,
            tintAlpha = if (palette.isDark) 0.48f else 0.62f,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        ) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
                items(EraFilter.entries) { era ->
                    FilterChip(selected = selectedEra == era, onClick = { onSelectEra(era) }, label = { Text(era.label) })
                }
            }
        }
    }
}
