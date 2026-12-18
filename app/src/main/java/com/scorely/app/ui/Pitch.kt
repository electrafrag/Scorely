package com.scorely.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.scorely.app.data.Match
import com.scorely.app.data.PitchKind
import com.scorely.app.data.PitchState
import com.scorely.app.data.Side

private val GrassA = Color(0xFF2E7D32)
private val GrassB = Color(0xFF338A37)
private val Chalk = Color.White.copy(alpha = 0.75f)

/** Full horizontal pitch, 105 x 68 m. */
fun DrawScope.drawFullPitch() {
    val w = size.width
    val h = size.height
    val stripes = 12
    for (i in 0 until stripes) {
        drawRect(if (i % 2 == 0) GrassA else GrassB, Offset(w / stripes * i, 0f), Size(w / stripes + 1f, h))
    }
    val sw = 2.dp.toPx()
    drawRect(Chalk, Offset.Zero, size, style = Stroke(sw))
    drawLine(Chalk, Offset(w / 2, 0f), Offset(w / 2, h), sw)
    drawCircle(Chalk, 9.15f / 105f * w, Offset(w / 2, h / 2), style = Stroke(sw))
    drawCircle(Chalk, sw * 1.2f, Offset(w / 2, h / 2))
    val bd = 16.5f / 105f * w
    val bh = 40.32f / 68f * h
    val sd = 5.5f / 105f * w
    val sh = 18.32f / 68f * h
    drawRect(Chalk, Offset(0f, (h - bh) / 2), Size(bd, bh), style = Stroke(sw))
    drawRect(Chalk, Offset(w - bd, (h - bh) / 2), Size(bd, bh), style = Stroke(sw))
    drawRect(Chalk, Offset(0f, (h - sh) / 2), Size(sd, sh), style = Stroke(sw))
    drawRect(Chalk, Offset(w - sd, (h - sh) / 2), Size(sd, sh), style = Stroke(sw))
    drawCircle(Chalk, sw * 1.2f, Offset(11f / 105f * w, h / 2))
    drawCircle(Chalk, sw * 1.2f, Offset(w - 11f / 105f * w, h / 2))
}

/** Attacking half, drawn vertically: goal line at the top, halfway line at the bottom. 68 x 52.5 m. */
fun DrawScope.drawHalfPitchVertical() {
    val w = size.width
    val h = size.height
    val stripes = 8
    for (i in 0 until stripes) {
        drawRect(if (i % 2 == 0) GrassA else GrassB, Offset(0f, h / stripes * i), Size(w, h / stripes + 1f))
    }
    val sw = 2.dp.toPx()
    drawRect(Chalk, Offset.Zero, size, style = Stroke(sw))
    val bw = 40.32f / 68f * w
    val bd = 16.5f / 52.5f * h
    val sw6 = 18.32f / 68f * w
    val sd = 5.5f / 52.5f * h
    drawRect(Chalk, Offset((w - bw) / 2, 0f), Size(bw, bd), style = Stroke(sw))
    drawRect(Chalk, Offset((w - sw6) / 2, 0f), Size(sw6, sd), style = Stroke(sw))
    val spotY = 11f / 52.5f * h
    drawCircle(Chalk, sw * 1.2f, Offset(w / 2, spotY))
    val r = 9.15f / 68f * w
    drawArc(Chalk, 37f, 106f, false, Offset(w / 2 - r, spotY - r), Size(2 * r, 2 * r), style = Stroke(sw))
    drawArc(Chalk, 180f, 180f, false, Offset(w / 2 - r, h - r), Size(2 * r, 2 * r), style = Stroke(sw))
    // goal mouth marker (7.32 m)
    val gw = 7.32f / 68f * w
    drawLine(Color.White, Offset(w / 2 - gw / 2, 0f), Offset(w / 2 + gw / 2, 0f), sw * 2.5f)
}

/** Sofascore-style live view: which team has the ball / attacking, and where on the pitch. */
@Composable
fun LivePitch(match: Match, state: PitchState) {
    val team = if (state.side == Side.HOME) match.home.name else match.away.name
    val color = if (state.side == Side.HOME) HomeColor else AwayColor
    val bx by animateFloatAsState(state.x, tween(900), label = "ballX")
    val ballY by animateFloatAsState(state.y, tween(900), label = "ballY")
    val strong = state.kind == PitchKind.GOAL || state.kind == PitchKind.PENALTY

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(team, fontWeight = FontWeight.Bold, color = color)
            Text("·", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                state.kind.label,
                fontWeight = FontWeight.Bold,
                color = if (strong) Color(0xFF22C55E) else MaterialTheme.colorScheme.onBackground,
            )
        }
        Canvas(
            Modifier
                .fillMaxWidth()
                .aspectRatio(105f / 68f)
                .clip(RoundedCornerShape(12.dp)),
        ) {
            drawFullPitch()
            val px = bx * size.width
            val py = ballY * size.height
            val goalX = if (state.side == Side.HOME) size.width else 0f
            val zone = Path().apply {
                moveTo(px, py)
                lineTo(goalX, size.height * 0.18f)
                lineTo(goalX, size.height * 0.82f)
                close()
            }
            drawPath(zone, color.copy(alpha = if (strong) 0.5f else 0.28f))
            drawCircle(color.copy(alpha = 0.35f), 16.dp.toPx(), Offset(px, py))
            drawCircle(Color.White, 9.dp.toPx(), Offset(px, py))
            drawCircle(color, 6.dp.toPx(), Offset(px, py))
        }
    }
}

@Composable
fun PitchHint(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 8.dp),
    )
}
