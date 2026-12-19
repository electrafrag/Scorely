package com.scorely.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.scorely.app.data.ShotOutcome

val HomeColor = Color(0xFF3B82F6)
val AwayColor = Color(0xFFF97316)
val LiveRed = Color(0xFFEF4444)

private val Dark = darkColorScheme(
    primary = Color(0xFF3B82F6),
    onPrimary = Color.White,
    background = Color(0xFF0B1020),
    onBackground = Color(0xFFE6EAF2),
    surface = Color(0xFF111827).copy(alpha = 0.72f),
    onSurface = Color(0xFFE6EAF2),
    surfaceVariant = Color(0xFF1F2940).copy(alpha = 0.78f),
    onSurfaceVariant = Color(0xFF9AA6BD),
    secondaryContainer = Color(0xFF24365A),
    onSecondaryContainer = Color(0xFFE6EAF2),
)

@Composable
fun ScorelyTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Dark, content = content)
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
