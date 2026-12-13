package com.deven.jarvis.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.deven.jarvis.data.CheckStatus
import com.deven.jarvis.data.RiskLevel

object Neon {
    val Bg = Color(0xFF05070D)
    val Panel = Color(0xFF0B1020)
    val Cyan = Color(0xFF00F0FF)
    val Magenta = Color(0xFFFF2BD6)
    val Green = Color(0xFF39FF14)
    val Amber = Color(0xFFFFB800)
    val Red = Color(0xFFFF3B5C)
    val Text = Color(0xFFE6F1FF)
    val Dim = Color(0xFF7A8AA8)
}

fun levelColor(level: RiskLevel): Color = when (level) {
    RiskLevel.SAIN -> Neon.Green
    RiskLevel.SURVEILLER -> Neon.Cyan
    RiskLevel.SUSPECT -> Neon.Amber
    RiskLevel.DANGER -> Neon.Red
}

fun statusColor(status: CheckStatus): Color = when (status) {
    CheckStatus.OK -> Neon.Green
    CheckStatus.WARN -> Neon.Amber
    CheckStatus.BAD -> Neon.Red
    CheckStatus.INFO -> Neon.Cyan
}

fun scoreColor(score: Int): Color = when {
    score >= 80 -> Neon.Green
    score >= 55 -> Neon.Cyan
    score >= 30 -> Neon.Amber
    else -> Neon.Red
}

private val Mono = FontFamily.Monospace

private val HudTypography = Typography(
    headlineLarge = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 30.sp),
    headlineMedium = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 24.sp),
    titleLarge = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 20.sp),
    titleMedium = TextStyle(fontFamily = Mono, fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
    bodyLarge = TextStyle(fontSize = 15.sp),
    bodyMedium = TextStyle(fontSize = 14.sp),
    bodySmall = TextStyle(fontSize = 12.sp),
    labelLarge = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Medium, fontSize = 13.sp),
    labelMedium = TextStyle(fontFamily = Mono, fontSize = 11.sp),
    labelSmall = TextStyle(fontFamily = Mono, fontSize = 10.sp)
)

@Composable
fun JarvisTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Neon.Cyan,
            onPrimary = Color.Black,
            secondary = Neon.Magenta,
            background = Neon.Bg,
            onBackground = Neon.Text,
            surface = Neon.Panel,
            onSurface = Neon.Text,
            surfaceVariant = Neon.Panel,
            onSurfaceVariant = Neon.Dim,
            outline = Neon.Dim
        ),
        typography = HudTypography,
        content = content
    )
}
