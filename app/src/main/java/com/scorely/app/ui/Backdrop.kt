package com.scorely.app.ui

import android.os.Build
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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
    private fun accent(c: Long): List<Color> {
        val a = Color(c)
        return listOf(a, Color(0xFF000000), a.copy(alpha = 1f).let { Color(it.red * 0.55f, it.green * 0.55f, it.blue * 0.55f) }, Color(0xFF050505))
    }

    val all = listOf(
        Palette("Violet", accent(0xFF7C3AED)),
        Palette("Blue", accent(0xFF2563EB)),
        Palette("Crimson", accent(0xFFDC2626)),
        Palette("Emerald", accent(0xFF059669)),
        Palette("Amber", accent(0xFFD97706)),
        Palette("Pink", accent(0xFFDB2777)),
    )
    val CUSTOM = all.size

    fun custom(hue: Float): List<Color> {
        val a = Color.hsv(hue % 360f, 0.85f, 0.85f)
        return listOf(a, Color.Black, Color.hsv(hue % 360f, 0.85f, 0.45f), Color(0xFF050505))
    }

    fun colors(index: Int, hue: Float): List<Color> = if (index in all.indices) all[index].colors else custom(hue)
}

/**
 * Apple Music-style background: a few huge, heavily blurred colour shapes drifting slowly.
 * All motion uses whole multiples of the phase so the loop has no visible jump.
 */
@Composable
fun AnimatedBackdrop(colorsIn: List<Color>, dark: Boolean = true, modifier: Modifier = Modifier) {
    val bg = if (dark) Color.Black else AppBackgroundLight
    val colors = if (dark) colorsIn else listOf(colorsIn[0], bg, colorsIn[2], bg)
    val t = rememberInfiniteTransition(label = "backdrop")
    val phase by t.animateFloat(
        0f, (2 * PI).toFloat(),
        infiniteRepeatable(tween(24_000, easing = LinearEasing), RepeatMode.Restart),
        label = "phase",
    )
    val c0 by animateColorAsState(colors[0], tween(1200), label = "c0")
    val c1 by animateColorAsState(colors[1], tween(1200), label = "c1")
    val c2 by animateColorAsState(colors[2], tween(1200), label = "c2")
    val c3 by animateColorAsState(colors[3], tween(1200), label = "c3")
    val soft = Build.VERSION.SDK_INT >= 31

    Box(modifier.fillMaxSize().background(bg)) {
        Canvas(Modifier.fillMaxSize().then(if (soft) Modifier.blur(80.dp) else Modifier)) {
            val w = size.width
            val h = size.height
            fun blob(color: Color, cx: Float, cy: Float, rx: Float, ry: Float) {
                if (soft) {
                    drawOval(color.copy(alpha = 0.9f), Offset(cx - rx, cy - ry), Size(rx * 2, ry * 2))
                } else {
                    val center = Offset(cx, cy)
                    drawCircle(
                        Brush.radialGradient(listOf(color.copy(alpha = 0.7f), Color.Transparent), center = center, radius = rx),
                        radius = rx,
                        center = center,
                    )
                }
            }
            blob(c0, w * (0.15f + 0.32f * sin(phase)), h * (0.18f + 0.14f * cos(phase)), w * 0.75f, h * 0.28f)
            blob(c1, w * (0.9f - 0.32f * sin(phase + 1f)), h * (0.42f + 0.14f * sin(phase * 2f)), w * 0.7f, h * 0.3f)
            blob(c2, w * (0.2f + 0.36f * cos(phase + 2f)), h * (0.75f + 0.12f * sin(phase)), w * 0.8f, h * 0.28f)
            blob(c3, w * (0.8f + 0.28f * sin(phase * 2f)), h * (1.0f + 0.08f * cos(phase)), w * 0.7f, h * 0.25f)
        }
        Box(Modifier.fillMaxSize().background(if (dark) Color.Black.copy(alpha = 0.3f) else Color.White.copy(alpha = 0.45f)))
    }
}

/** Compact sport selector. */
@Composable
fun SportChips(selected: Sport, onSelect: (Sport) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(Sport.entries) { s ->
            val sel = s == selected
            val fg = MaterialTheme.colorScheme.onBackground
            Row(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(fg.copy(alpha = if (sel) 0.2f else 0.08f))
                    .pressClickable { onSelect(s) }
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SportGlyph(s, fg, 18.dp)
                Spacer(Modifier.width(6.dp))
                Text(
                    s.label,
                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                    color = if (sel) fg else fg.copy(alpha = 0.75f),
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
            .clip(RoundedCornerShape(16.dp))
            .pressClickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        colors.forEach {
            Box(Modifier.size(26.dp).clip(CircleShape).background(it))
            Spacer(Modifier.width(4.dp))
        }
        Spacer(Modifier.width(8.dp))
        Text(name, Modifier.weight(1f), fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
        if (selected) Glyph(GlyphKind.CHECK, MaterialTheme.colorScheme.primary, 20.dp)
    }
}
