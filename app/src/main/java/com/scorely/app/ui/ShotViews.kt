package com.scorely.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.scorely.app.data.MatchDetail
import com.scorely.app.data.Shot
import com.scorely.app.data.ShotOutcome
import com.scorely.app.data.Side
import kotlin.math.hypot

/** Position of a shot on the vertical half-pitch canvas. */
private fun shotOffset(s: Shot, w: Float, h: Float) =
    Offset(s.y * w, ((1f - s.x) * 2f).coerceIn(0f, 1f) * h)

fun placementLabel(s: Shot): String {
    val gy = s.goalY
    val gz = s.goalZ
    if (s.outcome == ShotOutcome.BLOCKED || gy == null || gz == null) return "Blocked before reaching the goal"
    if (gz > 1.02f) return if (gy < 0f) "Over the bar, wide left" else if (gy > 1f) "Over the bar, wide right" else "Over the bar"
    if (gy < -0.02f) return "Wide of the left post"
    if (gy > 1.02f) return "Wide of the right post"
    val h = when {
        gy < 0.33f -> "left"
        gy > 0.67f -> "right"
        else -> "centre"
    }
    val v = when {
        gz < 0.33f -> "low"
        gz > 0.67f -> "top"
        else -> "middle"
    }
    val base = when {
        s.outcome == ShotOutcome.POST -> "Off the post / crossbar"
        v == "middle" && h == "centre" -> "Straight down the middle"
        v == "middle" -> "Middle $h"
        h == "centre" -> "$v centre".replaceFirstChar { it.uppercase() }
        else -> "$v $h corner".replaceFirstChar { it.uppercase() }
    }
    return base
}

/** Goal as seen by the shooter, with the ball drawn where the shot ended up. */
@Composable
fun GoalMouth(shot: Shot, modifier: Modifier = Modifier) {
    val gy = shot.goalY
    val gz = shot.goalZ
    Canvas(
        modifier
            .aspectRatio(2.6f)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF1B2A3F)),
    ) {
        val w = size.width
        val h = size.height
        val left = w * 0.2f
        val right = w * 0.8f
        val fw = right - left
        val fh = fw / 7.32f * 2.44f
        val top = h * 0.2f
        val bottom = top + fh
        drawRect(Color(0xFF2E7D32), Offset(0f, bottom), androidx.compose.ui.geometry.Size(w, h - bottom))
        val netColor = Color.White.copy(alpha = 0.14f)
        for (i in 1 until 14) drawLine(netColor, Offset(left + fw / 14 * i, top), Offset(left + fw / 14 * i, bottom), 1.dp.toPx())
        for (i in 1 until 6) drawLine(netColor, Offset(left, top + fh / 6 * i), Offset(right, top + fh / 6 * i), 1.dp.toPx())
        val post = 3.dp.toPx()
        drawLine(Color.White, Offset(left, bottom), Offset(left, top), post)
        drawLine(Color.White, Offset(right, bottom), Offset(right, top), post)
        drawLine(Color.White, Offset(left, top), Offset(right, top), post)
        if (gy != null && gz != null) {
            val c = Offset(left + gy * fw, bottom - gz * fh)
            val col = outcomeColor(shot.outcome)
            drawCircle(col.copy(alpha = 0.3f), 14.dp.toPx(), c)
            drawCircle(Color.White, 8.dp.toPx(), c)
            drawCircle(col, 5.dp.toPx(), c)
        }
    }
}

/** Where on the pitch the shot was taken from, with a dashed line to the goal. */
@Composable
fun ShotLocationMini(shot: Shot, modifier: Modifier = Modifier) {
    Canvas(
        modifier
            .fillMaxWidth()
            .aspectRatio(68f / 52.5f)
            .clip(RoundedCornerShape(10.dp)),
    ) {
        drawHalfPitchVertical()
        val o = shotOffset(shot, size.width, size.height)
        drawLine(
            Color.White.copy(alpha = 0.85f), o, Offset(size.width / 2, 0f), 2.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f)),
        )
        val col = outcomeColor(shot.outcome)
        drawCircle(Color.White, 10.dp.toPx(), o)
        drawCircle(col, 7.dp.toPx(), o)
    }
}

@Composable
fun ShotDetailCard(shot: Shot, team: String) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("${shot.player} · ${shot.minute}'", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        val xg = shot.xg?.let { " · xG " + String.format("%.2f", it) }.orEmpty()
        Text(
            "$team · ${outcomeLabel(shot.outcome)} · ${shot.situation}$xg",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text("Shot from", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        ShotLocationMini(shot)
        Text("Placement", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (shot.goalY != null && shot.goalZ != null) GoalMouth(shot, Modifier.fillMaxWidth())
        Text(placementLabel(shot), fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun ShotMapTab(d: MatchDetail) {
    var side by remember { mutableStateOf(Side.HOME) }
    var selectedId by remember { mutableStateOf<Int?>(null) }
    val m = d.match
    val shots = d.shots.filter { it.side == side }
    val selected = shots.firstOrNull { it.id == selectedId }
    val teamName = if (side == Side.HOME) m.home.name else m.away.name

    Column(
        Modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (!d.hasShotData) {
            PitchHint(
                "Your data provider doesn't include shot locations. Switch to demo data in Settings to see the " +
                    "shot map, or plug a shot-tracking provider into the app (see README).",
            )
            return@Column
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = side == Side.HOME, onClick = { side = Side.HOME; selectedId = null }, label = { Text(m.home.name) })
            FilterChip(selected = side == Side.AWAY, onClick = { side = Side.AWAY; selectedId = null }, label = { Text(m.away.name) })
        }
        val onTarget = shots.count { it.outcome == ShotOutcome.GOAL || it.outcome == ShotOutcome.SAVED }
        val xg = shots.sumOf { (it.xg ?: 0f).toDouble() }
        Text(
            "Shots ${shots.size} · On target $onTarget · xG ${String.format("%.2f", xg)}",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Canvas(
            Modifier
                .fillMaxWidth()
                .aspectRatio(68f / 52.5f)
                .clip(RoundedCornerShape(16.dp))
                .pointerInput(shots) {
                    detectTapGestures { tap ->
                        val w = size.width.toFloat()
                        val h = size.height.toFloat()
                        val best = shots.minByOrNull {
                            val o = shotOffset(it, w, h)
                            hypot(o.x - tap.x, o.y - tap.y)
                        }
                        selectedId = best?.takeIf {
                            val o = shotOffset(it, w, h)
                            hypot(o.x - tap.x, o.y - tap.y) <= 44.dp.toPx()
                        }?.id
                    }
                },
        ) {
            drawHalfPitchVertical()
            shots.forEach { s ->
                val o = shotOffset(s, size.width, size.height)
                val r = (5f + (s.xg ?: 0.05f) * 14f).dp.toPx()
                val col = outcomeColor(s.outcome)
                if (s.id == selectedId) drawCircle(Color.White, r + 5.dp.toPx(), o, style = Stroke(2.dp.toPx()))
                drawCircle(col.copy(alpha = 0.9f), r, o)
                drawCircle(Color.White, r, o, style = Stroke(1.5.dp.toPx()))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ShotOutcome.entries.forEach {
                Text("● ${outcomeLabel(it).substringBefore(' ')}", color = outcomeColor(it), style = MaterialTheme.typography.labelSmall)
            }
        }
        if (selected != null) ShotDetailCard(selected, teamName)
        else PitchHint("Tap a shot to see where it was taken from and where it ended up. Bigger dots = higher xG.")
    }
}
