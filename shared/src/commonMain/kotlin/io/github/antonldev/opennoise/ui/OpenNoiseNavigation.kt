package io.github.antonldev.opennoise.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect
import io.github.antonldev.opennoise.model.EraFilter
import io.github.antonldev.opennoise.platform.isIosPlatform

internal enum class NavTab {
    MAP,
    ERA,
    FAVORITES,
    SETTINGS,
}

@Composable
internal fun OpenNoiseBottomBar(
    activeTab: NavTab,
    eraFilter: EraFilter,
    palette: ScreenPalette,
    hazeState: HazeState?,
    onSelectTab: (NavTab) -> Unit,
) {
    if (isIosPlatform) {
        CupertinoBottomBar(activeTab = activeTab, eraFilter = eraFilter, palette = palette, onSelectTab = onSelectTab)
        return
    }
    val navModifier = if (hazeState != null) {
        Modifier.hazeEffect(state = hazeState, style = hudHazeStyle(isDark = palette.isDark, tintAlpha = if (palette.isDark) 0.64f else 0.74f))
    } else {
        Modifier
    }
    NavigationBar(
        containerColor = if (hazeState != null) Color.Transparent else palette.navBg,
        contentColor = palette.primaryText,
        modifier = navModifier,
    ) {
        val itemColors = NavigationBarItemDefaults.colors(
            selectedIconColor = palette.primaryText,
            selectedTextColor = palette.primaryText,
            indicatorColor = if (palette.isDark) Color(0xFF232A38) else Color(0xFFE2E7F0),
            unselectedIconColor = palette.secondaryText,
            unselectedTextColor = palette.secondaryText,
        )
        NavigationBarItem(selected = activeTab == NavTab.MAP, onClick = { onSelectTab(NavTab.MAP) }, icon = { Icon(Icons.Rounded.Map, "Map") }, label = { Text("Map") }, colors = itemColors)
        NavigationBarItem(
            selected = activeTab == NavTab.ERA,
            onClick = { onSelectTab(if (activeTab == NavTab.ERA) NavTab.MAP else NavTab.ERA) },
            icon = { Icon(Icons.Rounded.HourglassBottom, "Era", tint = if (eraFilter != EraFilter.ALL) Color(0xFFFFB74D) else LocalContentColor.current) },
            label = { Text(if (eraFilter == EraFilter.ALL) "Era" else eraFilter.label) },
            colors = itemColors,
        )
        NavigationBarItem(selected = activeTab == NavTab.FAVORITES, onClick = { onSelectTab(if (activeTab == NavTab.FAVORITES) NavTab.MAP else NavTab.FAVORITES) }, icon = { Icon(Icons.Rounded.Favorite, "Favorites") }, label = { Text("Saved") }, colors = itemColors)
        NavigationBarItem(selected = activeTab == NavTab.SETTINGS, onClick = { onSelectTab(NavTab.SETTINGS) }, icon = { Icon(Icons.Rounded.Settings, "Settings") }, label = { Text("Settings") }, colors = itemColors)
    }
}

@Composable
private fun CupertinoBottomBar(
    activeTab: NavTab,
    eraFilter: EraFilter,
    palette: ScreenPalette,
    onSelectTab: (NavTab) -> Unit,
) {
    val activeBlue = if (palette.isDark) Color(0xFF0A84FF) else Color(0xFF007AFF)
    val barBg = if (palette.isDark) Color(0xD912141A) else Color(0xE6F7F7FA)
    val hairline = if (palette.isDark) Color(0x33FFFFFF) else Color(0x26000000)

    Surface(color = barBg) {
        Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding()) {
            Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(hairline))
            Row(
                modifier = Modifier.fillMaxWidth().height(52.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CupertinoTabItem(
                    label = "Map",
                    icon = if (activeTab == NavTab.MAP) Icons.Rounded.Map else Icons.Outlined.Map,
                    selected = activeTab == NavTab.MAP,
                    activeColor = activeBlue,
                    inactiveColor = palette.secondaryText,
                    onClick = { onSelectTab(NavTab.MAP) },
                    modifier = Modifier.weight(1f),
                )
                CupertinoTabItem(
                    label = if (eraFilter == EraFilter.ALL) "Era" else eraFilter.label,
                    icon = if (activeTab == NavTab.ERA) Icons.Rounded.HourglassBottom else Icons.Outlined.HourglassEmpty,
                    selected = activeTab == NavTab.ERA,
                    activeColor = if (eraFilter != EraFilter.ALL) Color(0xFFFF9F0A) else activeBlue,
                    inactiveColor = if (eraFilter != EraFilter.ALL) Color(0xFFFF9F0A) else palette.secondaryText,
                    onClick = { onSelectTab(if (activeTab == NavTab.ERA) NavTab.MAP else NavTab.ERA) },
                    modifier = Modifier.weight(1f),
                )
                CupertinoTabItem(
                    label = "Saved",
                    icon = if (activeTab == NavTab.FAVORITES) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                    selected = activeTab == NavTab.FAVORITES,
                    activeColor = activeBlue,
                    inactiveColor = palette.secondaryText,
                    onClick = { onSelectTab(if (activeTab == NavTab.FAVORITES) NavTab.MAP else NavTab.FAVORITES) },
                    modifier = Modifier.weight(1f),
                )
                CupertinoTabItem(
                    label = "Settings",
                    icon = if (activeTab == NavTab.SETTINGS) Icons.Rounded.Settings else Icons.Outlined.Settings,
                    selected = activeTab == NavTab.SETTINGS,
                    activeColor = activeBlue,
                    inactiveColor = palette.secondaryText,
                    onClick = { onSelectTab(NavTab.SETTINGS) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun CupertinoTabItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    activeColor: Color,
    inactiveColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tint = if (selected) activeColor else inactiveColor
    val interactionSource = remember { MutableInteractionSource() }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxHeight()
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            color = tint,
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
internal fun OpenNoiseNavRail(
    activeTab: NavTab,
    eraFilter: EraFilter,
    palette: ScreenPalette,
    onSelectTab: (NavTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = palette.surfaceElevated,
        border = BorderStroke(1.dp, palette.dividerColor),
        tonalElevation = 8.dp,
        shadowElevation = 8.dp,
        modifier = modifier,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 10.dp),
        ) {
            val itemColors = NavigationRailItemDefaults.colors(
                selectedIconColor = palette.primaryText,
                selectedTextColor = palette.primaryText,
                indicatorColor = if (palette.isDark) Color(0xFF232A38) else Color(0xFFE2E7F0),
                unselectedIconColor = palette.secondaryText,
                unselectedTextColor = palette.secondaryText,
            )
            NavigationRailItem(selected = activeTab == NavTab.MAP, onClick = { onSelectTab(NavTab.MAP) }, icon = { Icon(Icons.Rounded.Map, "Map") }, label = { Text("Map") }, colors = itemColors)
            NavigationRailItem(
                selected = activeTab == NavTab.ERA,
                onClick = { onSelectTab(if (activeTab == NavTab.ERA) NavTab.MAP else NavTab.ERA) },
                icon = { Icon(Icons.Rounded.HourglassBottom, "Era", tint = if (eraFilter != EraFilter.ALL) Color(0xFFFFB74D) else LocalContentColor.current) },
                label = { Text(if (eraFilter == EraFilter.ALL) "Era" else eraFilter.label) },
                colors = itemColors,
            )
            NavigationRailItem(selected = activeTab == NavTab.FAVORITES, onClick = { onSelectTab(if (activeTab == NavTab.FAVORITES) NavTab.MAP else NavTab.FAVORITES) }, icon = { Icon(Icons.Rounded.Favorite, "Favorites") }, label = { Text("Saved") }, colors = itemColors)
            NavigationRailItem(selected = activeTab == NavTab.SETTINGS, onClick = { onSelectTab(NavTab.SETTINGS) }, icon = { Icon(Icons.Rounded.Settings, "Settings") }, label = { Text("Settings") }, colors = itemColors)
        }
    }
}
