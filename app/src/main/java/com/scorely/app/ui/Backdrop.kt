package com.scorely.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.scorely.app.data.Sport
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class Palette(val name: String, val colors: List<Color>)

object Palettes {
    val all = listOf(
        Palette("Aurora", listOf(Color(0xFF7C3AED), Color(0xFF06B6D4), Color(0xFF22C55E), Color(0xFF3B82F6))),
        Palette("Sunset", listOf(Color(0xFFF97316), Color(0xFFEC4899), Color(0xFFEF4444), Color(0xFFF59E0B))),
        Palette("Ocean", listOf(Color(0xFF0EA5E9), Color(0xFF2563EB), Color(0xFF14B8A6), Color(0xFF1E40AF))),
        Palette("Neon", listOf(Color(0xFFFF00E5), Color(0xFF00F0FF), Color(0xFF84CC16), Color(0xFF7000FF))),
        Palette("Forest", listOf(Color(0xFF16A34A), Color(0xFF065F46), Color(0xFF84CC16), Color(0xFF0F766E))),
        Palette("Mono", listOf(Color(0xFF64748B), Color(0xFF334155), Color(0xFF94A3B8), Color(0xFF475569))),
    )
    val CUSTOM = all.size

    fun custom(hue: Float): List<Color> = listOf(
        Color.hsv(hue % 360f, 0.75f, 0.9f),
        Color.hsv((hue + 40f) % 360f, 0.7f, 0.8f),
        Color.hsv((hue + 320f) % 360f, 0.7f, 0.85f),
        Color.hsv((hue + 180f) % 360f, 0.5f, 0.7f),
    )

    fun colors(index: Int, hue: Float): List<Color> = if (index in all.indices) all[index].colors else custom(hue)
}

/** Slowly drifting colour blobs, like Apple Music's now-playing background. */
@Composable
fun AnimatedBackdrop(colors: List<Color>, modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition(label = "backdrop")
    val phase by t.animateFloat(
        0f, (2 * PI).toFloat(),
        infiniteRepeatable(tween(26_000, easing = LinearEasing), RepeatMode.Restart),
        label = "phase",
    )
    val c0 by animateColorAsState(colors[0], tween(900), label = "c0")
    val c1 by animateColorAsState(colors[1], tween(900), label = "c1")
    val c2 by animateColorAsState(colors[2], tween(900), label = "c2")
    val c3 by animateColorAsState(colors[3], tween(900), label = "c3")

    Canvas(modifier.fillMaxSize().background(Color(0xFF080B12))) {
        val w = size.width
        val h = size.height
        val r = maxOf(w, h) * 0.8f
        fun blob(color: Color, cx: Float, cy: Float, rad: Float) {
            val center = Offset(cx, cy)
            drawCircle(
                Brush.radialGradient(listOf(color.copy(alpha = 0.6f), Color.Transparent), center = center, radius = rad),
                radius = rad,
                center = center,
            )
        }
        blob(c0, w * (0.25f + 0.2f * sin(phase)), h * (0.2f + 0.12f * cos(phase * 1.3f)), r)
        blob(c1, w * (0.8f + 0.15f * cos(phase * 0.8f)), h * (0.35f + 0.15f * sin(phase * 1.1f)), r * 0.9f)
        blob(c2, w * (0.3f + 0.2f * cos(phase * 1.2f)), h * (0.75f + 0.1f * sin(phase)), r * 0.9f)
        blob(c3, w * (0.75f + 0.15f * sin(phase * 0.9f)), h * (0.9f + 0.08f * cos(phase * 1.4f)), r * 0.8f)
        drawRect(Color.Black.copy(alpha = 0.38f))
    }
}

/** Instagram-stories-style sport selector. */
@Composable
fun StoriesRow(selected: Sport, ring: List<Color>, onSelect: (Sport) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        items(Sport.entries) { s ->
            val sel = s == selected
            Column(Modifier.clickable { onSelect(s) }, horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier
                        .size(66.dp)
                        .clip(CircleShape)
                        .background(
                            if (sel) Brush.sweepGradient(ring + ring.first())
                            else Brush.linearGradient(listOf(Color(0xFF64748B), Color(0xFF334155))),
                        )
                        .padding(3.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier.fillMaxSize().clip(CircleShape).background(Color(0xFF0B1020)),
                        contentAlignment = Alignment.Center,
                    ) { Text(s.icon, fontSize = 28.sp) }
                }
                Spacer(Modifier.size(4.dp))
                Text(
                    s.label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal,
                    color = if (sel) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun PaletteDialog(
    selected: Int,
    hue: Float,
    onSelect: (Int) -> Unit,
    onHue: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
        title = { Text("Background") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Palettes.all.forEachIndexed { i, p ->
                    PaletteRow(p.name, p.colors, i == selected) { onSelect(i) }
                }
                PaletteRow("Custom", Palettes.custom(hue), selected == Palettes.CUSTOM) { onSelect(Palettes.CUSTOM) }
                Slider(
                    value = hue,
                    onValueChange = onHue,
                    valueRange = 0f..360f,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
    )
}

@Composable
private fun PaletteRow(name: String, colors: List<Color>, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        colors.forEach {
            Box(Modifier.size(26.dp).clip(CircleShape).background(it))
            Spacer(Modifier.width(4.dp))
        }
        Spacer(Modifier.width(8.dp))
        Text(name, Modifier.weight(1f), fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
        if (selected) Text("✓", fontWeight = FontWeight.Bold)
    }
}
