package com.github.kr328.clash.design.apple

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ApplePalette(
    val isDark: Boolean,
    val bg: Color,
    val glassTop: Color,
    val glassBottom: Color,
    val glassBorderTop: Color,
    val glassBorderBottom: Color,
    val dockTop: Color,
    val dockBottom: Color,
    val text: Color,
    val subtext: Color,
    val muted: Color,
    val divider: Color,
    val blue: Color,
    val blueEnd: Color,
    val blueSoft: Color,
    val green: Color,
    val greenSoft: Color,
    val orange: Color,
    val orangeSoft: Color,
    val red: Color,
    val redSoft: Color,
    val purple: Color,
    val segBg: Color,
    val segThumb: Color,
)

fun applePalette(isDark: Boolean): ApplePalette = if (isDark) {
    ApplePalette(
        isDark = true,
        bg = Color(0xFF040710),
        glassTop = Color(0xBD1E2434),
        glassBottom = Color(0xAD10141F),
        glassBorderTop = Color(0x3DFFFFFF),
        glassBorderBottom = Color(0x16FFFFFF),
        dockTop = Color(0xCF242A3A),
        dockBottom = Color(0xD6131724),
        text = Color(0xFFF5F7FA),
        subtext = Color(0xA6E2E8F0),
        muted = Color(0x1CFFFFFF),
        divider = Color(0x1EFFFFFF),
        blue = Color(0xFF0A84FF),
        blueEnd = Color(0xFF38BDF8),
        blueSoft = Color(0x380A84FF),
        green = Color(0xFF30D158),
        greenSoft = Color(0x2E30D158),
        orange = Color(0xFFFF9F0A),
        orangeSoft = Color(0x2EFF9F0A),
        red = Color(0xFFFF453A),
        redSoft = Color(0x2EFF453A),
        purple = Color(0xFFBF5AF2),
        segBg = Color(0x4D767680),
        segThumb = Color(0x36FFFFFF),
    )
} else {
    ApplePalette(
        isDark = false,
        bg = Color(0xFFE6EFFA),
        glassTop = Color(0xD9FFFFFF),
        glassBottom = Color(0xB8F5F9FF),
        glassBorderTop = Color(0xF5FFFFFF),
        glassBorderBottom = Color(0x55CBD5E1),
        dockTop = Color(0xE6FFFFFF),
        dockBottom = Color(0xCCF2F7FF),
        text = Color(0xFF111827),
        subtext = Color(0xA8334155),
        muted = Color(0x140F172A),
        divider = Color(0x160F172A),
        blue = Color(0xFF007AFF),
        blueEnd = Color(0xFF38BDF8),
        blueSoft = Color(0x24007AFF),
        green = Color(0xFF24A148),
        greenSoft = Color(0x2424A148),
        orange = Color(0xFFD97706),
        orangeSoft = Color(0x24D97706),
        red = Color(0xFFE11D48),
        redSoft = Color(0x24E11D48),
        purple = Color(0xFF9333EA),
        segBg = Color(0x160F172A),
        segThumb = Color(0xF2FFFFFF),
    )
}

@Composable
fun LiquidGlassSurface(
    palette: ApplePalette,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    highlightedBorder: Color? = null,
    tintOverlay: Color? = null,
    isDock: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val bgBrush = Brush.verticalGradient(
        colors = if (isDock) {
            listOf(palette.dockTop, palette.dockBottom)
        } else {
            listOf(palette.glassTop, palette.glassBottom)
        }
    )
    val borderBrush = if (highlightedBorder != null) {
        Brush.verticalGradient(listOf(highlightedBorder, highlightedBorder.copy(alpha = 0.72f)))
    } else {
        Brush.verticalGradient(listOf(palette.glassBorderTop, palette.glassBorderBottom))
    }

    Box(
        modifier = modifier
            .shadow(
                elevation = if (palette.isDark) 16.dp else 10.dp,
                shape = shape,
                ambientColor = if (palette.isDark) Color.Black else Color(0x330F172A),
                spotColor = if (palette.isDark) Color.Black else Color(0x290F172A),
            )
            .clip(shape)
            .background(bgBrush)
            .then(if (tintOverlay != null) Modifier.background(tintOverlay) else Modifier)
            .border(width = if (highlightedBorder != null) 1.25.dp else 1.dp, brush = borderBrush, shape = shape),
        content = content
    )
}

@Composable
fun AppleSwitch(
    checked: Boolean,
    palette: ApplePalette,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val trackColor by animateColorAsState(
        targetValue = if (checked) palette.green else palette.muted,
        label = "switchTrack"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 20.dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy),
        label = "switchThumb"
    )
    Box(
        modifier = modifier
            .width(46.dp)
            .height(26.dp)
            .clip(CircleShape)
            .background(trackColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onCheckedChange(!checked) }
            .padding(3.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(20.dp)
                .shadow(2.dp, CircleShape)
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}

fun formatSpeed(bytesPerSec: Long): String {
    val v = bytesPerSec.coerceAtLeast(0L)
    return when {
        v >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB/s", v / (1024f * 1024f))
        v >= 1024L -> String.format(Locale.US, "%.0f KB/s", v / 1024f)
        else -> "$v B/s"
    }
}

fun formatBytes(bytes: Long): String {
    val v = bytes.coerceAtLeast(0L)
    return when {
        v >= 1024L * 1024L * 1024L -> String.format(Locale.US, "%.2f GB", v / (1024.0 * 1024.0 * 1024.0))
        v >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", v / (1024.0 * 1024.0))
        v >= 1024L -> String.format(Locale.US, "%.0f KB", v / 1024.0)
        else -> "$v B"
    }
}

fun formatExpireDate(epochSeconds: Long): String {
    if (epochSeconds <= 0L) return ""
    val millis = if (epochSeconds < 10_000_000_000L) epochSeconds * 1000L else epochSeconds
    return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(millis))
}

fun formatElapsed(updatedAtMillis: Long): String {
    if (updatedAtMillis <= 0L) return ""
    val diffSec = ((System.currentTimeMillis() - updatedAtMillis) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60 -> "刚刚"
        diffSec < 3600 -> "${diffSec / 60} 分钟前"
        diffSec < 86400 -> "${diffSec / 3600} 小时前"
        else -> "${diffSec / 86400} 天前"
    }
}

fun delayColors(delayMs: Int, palette: ApplePalette): Pair<Color, Color> = when {
    delayMs !in 1..Short.MAX_VALUE -> palette.subtext to palette.muted
    delayMs < 120 -> palette.green to palette.greenSoft
    delayMs < 300 -> palette.orange to palette.orangeSoft
    else -> palette.red to palette.redSoft
}

fun delayLabel(delayMs: Int): String = when {
    delayMs in 1..Short.MAX_VALUE -> "${delayMs}ms"
    else -> ""
}
