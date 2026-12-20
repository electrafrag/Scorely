package com.scorely.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import com.scorely.app.data.ShotOutcome

val HomeColor = Color(0xFF3B82F6)
val AwayColor = Color(0xFFF97316)
val LiveRed = Color(0xFFEF4444)

private val Dark = darkColorScheme(
    primary = Color(0xFF3B82F6),
    onPrimary = Color.White,
    background = Color(0xFF0B1020),
    onBackground = Color(0xFFE6EAF2),
    surface = Color(0xF51A2030),
    onSurface = Color(0xFFF4F6FC),
    surfaceVariant = Color(0xF02A354B),
    onSurfaceVariant = Color(0xFF9AA6BD),
    secondaryContainer = Color(0xFF24365A),
    onSecondaryContainer = Color(0xFFE6EAF2),
)

private val Light = lightColorScheme(
    primary = Color(0xFF2563EB),
    onPrimary = Color.White,
    background = Color(0xFFF4F5F8),
    onBackground = Color(0xFF14171C),
    surface = Color(0xFAFFFFFF),
    onSurface = Color(0xFF14171C),
    surfaceVariant = Color(0xFFE6E9F0),
    onSurfaceVariant = Color(0xFF5B6475),
    secondaryContainer = Color(0xFFD9E2F7),
    onSecondaryContainer = Color(0xFF14171C),
)

val AppBackgroundDark = Color(0xFF0B0D12)
val AppBackgroundLight = Color(0xFFF4F5F8)

@Composable
fun ScorelyTheme(dark: Boolean = true, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) Dark else Light, typography = ScoredTypography, content = content)
}

fun outcomeColor(o: ShotOutcome) = when (o) {
    ShotOutcome.GOAL -> Color(0xFF22C55E)
    ShotOutcome.SAVED -> Color(0xFF3B82F6)
    ShotOutcome.POST -> Color(0xFFF59E0B)
    ShotOutcome.MISSED -> Color(0xFFEF4444)
    ShotOutcome.BLOCKED -> Color(0xFF9CA3AF)
}

fun outcomeLabel(o: ShotOutcome) = when (o) {
    ShotOutcome.GOAL -> "Goal"
    ShotOutcome.SAVED -> "Saved"
    ShotOutcome.POST -> "Hit the woodwork"
    ShotOutcome.MISSED -> "Off target"
    ShotOutcome.BLOCKED -> "Blocked"
}

private val base = androidx.compose.material3.Typography()
val ScoredTypography = base.copy(
    headlineMedium = base.headlineMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, letterSpacing = (-0.5).sp),
    headlineSmall = base.headlineSmall.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, letterSpacing = (-0.3).sp),
    titleLarge = base.titleLarge.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, letterSpacing = (-0.3).sp),
    titleMedium = base.titleMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, letterSpacing = (-0.1).sp),
    titleSmall = base.titleSmall.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
    labelSmall = base.labelSmall.copy(letterSpacing = 0.2.sp),
)
