package com.scorely.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.scorely.app.data.Team
import kotlin.math.abs

/** Generated badge used when a real crest isn't available (demo data or failed load). */
@Composable
fun Crest(name: String, size: Dp) {
    val hue = (abs(name.hashCode()) % 360).toFloat()
    val c1 = Color.hsv(hue, 0.6f, 0.78f)
    val c2 = Color.hsv((hue + 30f) % 360f, 0.7f, 0.45f)
    val parts = name.split(' ', '-').filter { it.isNotBlank() }
    val initials = (if (parts.size >= 2) "${parts[0][0]}${parts[1][0]}" else name.take(3)).uppercase()
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.verticalGradient(listOf(c1, c2)))
            .border(1.5.dp, Color.White.copy(alpha = 0.25f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(initials, color = Color.White, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.34f).sp)
    }
}

@Composable
fun TeamLogo(team: Team, size: Dp = 28.dp) {
    if (team.logo == null) {
        Crest(team.name, size)
    } else {
        SubcomposeAsyncImage(
            model = team.logo,
            contentDescription = team.name,
            modifier = Modifier.size(size),
            loading = { Crest(team.name, size) },
            error = { Crest(team.name, size) },
        )
    }
}

@Composable
fun LeagueLogo(url: String?, size: Dp = 22.dp) {
    val fallback: @Composable () -> Unit = {
        Box(
            Modifier.size(size).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) { Glyph(GlyphKind.TROPHY, MaterialTheme.colorScheme.onSecondaryContainer, size * 0.62f) }
    }
    if (url == null) {
        fallback()
    } else {
        SubcomposeAsyncImage(
            model = url,
            contentDescription = null,
            modifier = Modifier.size(size),
            loading = { fallback() },
            error = { fallback() },
        )
    }
}
