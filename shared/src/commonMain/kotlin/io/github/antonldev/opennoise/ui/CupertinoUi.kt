package io.github.antonldev.opennoise.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

internal object CupertinoColors {
    val DarkGlass = Color(0xBD1C1C1E)
    val LightGlass = Color(0xDBFFFFFF)
    val DarkRim = Color(0x2BFFFFFF)
    val LightRim = Color(0x1A000000)
    val DarkGroupedCard = Color(0xFF1C1C1E)
    val LightGroupedCard = Color(0xFFFFFFFF)
    val DarkSegmentTrack = Color(0xFF2C2C2E)
    val LightSegmentTrack = Color(0xFFE5E5EA)
    val DarkSegmentThumb = Color(0xFF636366)
    val LightSegmentThumb = Color(0xFFFFFFFF)
    val ActiveBlueDark = Color(0xFF0A84FF)
    val ActiveBlueLight = Color(0xFF007AFF)
    val GreenSwitch = Color(0xFF34C759)
}

@Composable
internal fun CupertinoGlassSurface(
    isDark: Boolean,
    shape: Shape,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = shape,
        color = if (isDark) CupertinoColors.DarkGlass else CupertinoColors.LightGlass,
        border = BorderStroke(0.5.dp, if (isDark) CupertinoColors.DarkRim else CupertinoColors.LightRim),
        tonalElevation = 0.dp,
        shadowElevation = 6.dp,
        modifier = modifier,
        content = content,
    )
}

internal fun hudHazeStyle(
    isDark: Boolean,
    tintAlpha: Float = if (isDark) 0.46f else 0.60f,
): HazeStyle {
    val baseColor = if (isDark) Color(0xFF141820) else Color(0xFFFDFEFF)
    return HazeStyle(
        backgroundColor = baseColor,
        tint = HazeTint(baseColor.copy(alpha = tintAlpha)),
        blurRadius = 24.dp,
        noiseFactor = 0.08f,
    )
}

@Composable
internal fun HudGlassSurface(
    isDark: Boolean,
    shape: Shape,
    fallbackColor: Color,
    hazeState: HazeState?,
    modifier: Modifier = Modifier,
    fallbackBorder: BorderStroke? = null,
    fallbackTonalElevation: Dp = 4.dp,
    fallbackShadowElevation: Dp = 4.dp,
    tintAlpha: Float = if (isDark) 0.46f else 0.60f,
    content: @Composable () -> Unit,
) {
    if (hazeState != null) {
        val rimColor = if (isDark) CupertinoColors.DarkRim else CupertinoColors.LightRim
        val style = hudHazeStyle(isDark = isDark, tintAlpha = tintAlpha)
        Surface(
            shape = shape,
            color = Color.Transparent,
            border = BorderStroke(0.5.dp, rimColor),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            modifier = modifier
                .clip(shape)
                .hazeEffect(state = hazeState, style = style),
            content = content,
        )
    } else {
        Surface(
            shape = shape,
            color = fallbackColor,
            border = fallbackBorder,
            tonalElevation = fallbackTonalElevation,
            shadowElevation = fallbackShadowElevation,
            modifier = modifier,
            content = content,
        )
    }
}

@Composable
internal fun CupertinoSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val trackColor by animateColorAsState(if (checked) CupertinoColors.GreenSwitch else Color(0x52787880))
    val thumbOffset by animateDpAsState(if (checked) 22.dp else 2.dp)
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = Modifier
            .size(width = 51.dp, height = 31.dp)
            .clip(CircleShape)
            .background(trackColor)
            .clickable(interactionSource = interactionSource, indication = null) { onCheckedChange(!checked) },
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(27.dp)
                .clip(CircleShape)
                .background(Color.White),
        )
    }
}

@Composable
internal fun <T> CupertinoSegmentedControl(
    options: List<T>,
    selected: T,
    labelFor: (T) -> String,
    isDark: Boolean,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val trackColor = if (isDark) CupertinoColors.DarkSegmentTrack else CupertinoColors.LightSegmentTrack
    val thumbColor = if (isDark) CupertinoColors.DarkSegmentThumb else CupertinoColors.LightSegmentThumb
    val textColor = if (isDark) Color.White else Color(0xFF1C1C1E)
    val mutedColor = if (isDark) Color(0xFFAEAEB2) else Color(0xFF636366)

    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(trackColor)
            .padding(2.dp),
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            val interactionSource = remember { MutableInteractionSource() }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isSelected) thumbColor else Color.Transparent)
                    .clickable(interactionSource = interactionSource, indication = null) { onSelect(option) }
                    .padding(horizontal = 6.dp, vertical = 7.dp),
            ) {
                Text(
                    text = labelFor(option),
                    color = if (isSelected) textColor else mutedColor,
                    fontSize = 12.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun CupertinoGroupedCard(
    isDark: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isDark) CupertinoColors.DarkGroupedCard else CupertinoColors.LightGroupedCard,
        border = BorderStroke(0.5.dp, if (isDark) CupertinoColors.DarkRim else CupertinoColors.LightRim),
        tonalElevation = 0.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            content = content,
        )
    }
}
