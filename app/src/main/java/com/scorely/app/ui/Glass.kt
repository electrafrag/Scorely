package com.scorely.app.ui

import androidx.compose.animation.core.Spring
import kotlinx.coroutines.launch
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.scorely.app.data.Sport
import kotlinx.coroutines.delay

/** True when the system animation scale is 0 (reduced motion). */
val LocalReduceMotion = staticCompositionLocalOf { false }

// ------------------------------------------------------------------ surfaces

/**
 * Liquid-glass surface: translucent body so the animated backdrop shows through, a soft top sheen,
 * a light rim around the whole edge, and a fade-and-rise entrance. Pair with clip(shape) of the same shape.
 */
@Composable
fun Modifier.glassBg(shape: Shape = RoundedCornerShape(24.dp)): Modifier {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val reduce = LocalReduceMotion.current
    var shown by remember { mutableStateOf(reduce) }
    LaunchedEffect(Unit) { shown = true }
    val a by animateFloatAsState(if (shown) 1f else 0f, if (reduce) tween(0) else tween(420), label = "appear")
    return this
        .graphicsLayer {
            alpha = a
            translationY = (1f - a) * 18.dp.toPx()
        }
        .drawBehind {
            val outline = shape.createOutline(size, layoutDirection, this)
            val body = if (dark) listOf(Color.White.copy(alpha = 0.13f), Color.White.copy(alpha = 0.05f))
            else listOf(Color.White.copy(alpha = 0.8f), Color.White.copy(alpha = 0.58f))
            drawOutline(outline, Brush.verticalGradient(body))
            drawOutline(
                outline,
                Brush.verticalGradient(listOf(Color.White.copy(alpha = if (dark) 0.16f else 0.5f), Color.Transparent), endY = size.height * 0.55f),
            )
            val rim = Brush.linearGradient(
                listOf(Color.White.copy(alpha = if (dark) 0.6f else 1f), Color.White.copy(alpha = 0.05f), Color.White.copy(alpha = if (dark) 0.28f else 0.8f)),
                start = Offset.Zero, end = Offset(size.width, size.height),
            )
            drawOutline(outline, rim, style = Stroke(1.2.dp.toPx()))
        }
}

// ------------------------------------------------------------------ interaction

/** Clickable with a springy squish and a liquid ripple that spreads from the touch point. */
fun Modifier.pressClickable(enabled: Boolean = true, onClick: () -> Unit): Modifier = composed {
    val reduce = LocalReduceMotion.current
    val scope = rememberCoroutineScope()
    val ripple = remember { Animatable(1f) }
    var touch by remember { mutableStateOf(Offset.Zero) }
    var pressed by remember { mutableStateOf(false) }
    val current by rememberUpdatedState(onClick)
    val s by animateFloatAsState(
        if (pressed && enabled && !reduce) 0.96f else 1f,
        spring(dampingRatio = 0.55f, stiffness = 600f), label = "press",
    )
    this
        .graphicsLayer { scaleX = s; scaleY = s }
        .drawWithContent {
            drawContent()
            val r = ripple.value
            if (r < 1f) {
                val radius = maxOf(1f, r * size.maxDimension * 1.1f)
                drawCircle(
                    Brush.radialGradient(listOf(Color.White.copy(alpha = 0.26f * (1f - r)), Color.Transparent), center = touch, radius = radius),
                    radius = radius, center = touch,
                )
            }
        }
        .pointerInput(enabled) {
            if (enabled) {
                detectTapGestures(
                    onPress = { off ->
                        touch = off
                        pressed = true
                        if (!reduce) scope.launch { ripple.snapTo(0f); ripple.animateTo(1f, tween(620)) }
                        tryAwaitRelease()
                        pressed = false
                    },
                    onTap = { current() },
                )
            }
        }
        .semantics {
            role = Role.Button
            if (enabled) onClick { current(); true }
        }
}

/** Fade and rise into place, delayed by position so groups appear one after another. */
@Composable
fun Modifier.staggerIn(index: Int): Modifier {
    val reduce = LocalReduceMotion.current
    var shown by remember { mutableStateOf(reduce) }
    LaunchedEffect(Unit) {
        delay(index.coerceIn(0, 7) * 50L)
        shown = true
    }
    val a by animateFloatAsState(if (shown) 1f else 0f, if (reduce) tween(0) else tween(420), label = "stagger")
    return this.graphicsLayer {
        alpha = a
        translationY = (1f - a) * 22.dp.toPx()
    }
}

// ------------------------------------------------------------------ icons (one consistent 24px outline set)

enum class GlyphKind { BACK, ARROW, CHEVRON, CHECK, CLOSE, STAR, BELL, DROP, TROPHY, BALL, BASKETBALL, VOLLEYBALL, FLAG, WHEEL, PIN, SWAP, CARD }

@Composable
fun Glyph(kind: GlyphKind, tint: Color = MaterialTheme.colorScheme.onSurface, size: Dp = 22.dp, filled: Boolean = false) {
    Canvas(Modifier.size(size)) {
        scale(this.size.width / 24f, Offset.Zero) {
            val stroke = Stroke(1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            fun line(x1: Float, y1: Float, x2: Float, y2: Float) =
                drawLine(tint, Offset(x1, y1), Offset(x2, y2), 1.8f, StrokeCap.Round)
            fun poly(vararg p: Float, close: Boolean = false, fill: Boolean = false) {
                val path = Path().apply {
                    moveTo(p[0], p[1])
                    var i = 2
                    while (i < p.size) { lineTo(p[i], p[i + 1]); i += 2 }
                    if (close) close()
                }
                drawPath(path, tint, style = if (fill) Fill else stroke)
            }
            when (kind) {
                GlyphKind.BACK -> { line(19f, 12f, 5f, 12f); poly(11f, 6f, 5f, 12f, 11f, 18f) }
                GlyphKind.ARROW -> { line(5f, 12f, 19f, 12f); poly(13f, 6f, 19f, 12f, 13f, 18f) }
                GlyphKind.CHEVRON -> poly(9f, 5f, 16f, 12f, 9f, 19f)
                GlyphKind.CHECK -> poly(5f, 12.5f, 10f, 17.5f, 19f, 7f)
                GlyphKind.CLOSE -> { line(6f, 6f, 18f, 18f); line(18f, 6f, 6f, 18f) }
                GlyphKind.STAR -> poly(
                    12f, 3.5f, 14.6f, 9.1f, 20.7f, 9.8f, 16.2f, 13.9f, 17.4f, 20f, 12f, 17f,
                    6.6f, 20f, 7.8f, 13.9f, 3.3f, 9.8f, 9.4f, 9.1f, close = true, fill = filled,
                )
                GlyphKind.BELL -> {
                    val p = Path().apply {
                        moveTo(5f, 17f); cubicTo(7f, 15f, 7f, 13f, 7f, 10f); cubicTo(7f, 7.5f, 9f, 6f, 12f, 6f)
                        cubicTo(15f, 6f, 17f, 7.5f, 17f, 10f); cubicTo(17f, 13f, 17f, 15f, 19f, 17f); close()
                    }
                    drawPath(p, tint, style = if (filled) Fill else stroke)
                    line(10f, 20f, 14f, 20f)
                }
                GlyphKind.DROP -> {
                    val p = Path().apply {
                        moveTo(12f, 3.5f); cubicTo(12f, 3.5f, 5.5f, 10f, 5.5f, 14.5f); cubicTo(5.5f, 18f, 8.4f, 20.5f, 12f, 20.5f)
                        cubicTo(15.6f, 20.5f, 18.5f, 18f, 18.5f, 14.5f); cubicTo(18.5f, 10f, 12f, 3.5f, 12f, 3.5f); close()
                    }
                    drawPath(p, tint, style = if (filled) Fill else stroke)
                }
                GlyphKind.TROPHY -> {
                    val cup = Path().apply {
                        moveTo(8f, 4f); lineTo(16f, 4f); lineTo(16f, 10f); cubicTo(16f, 12.5f, 14.2f, 14f, 12f, 14f)
                        cubicTo(9.8f, 14f, 8f, 12.5f, 8f, 10f); close()
                    }
                    drawPath(cup, tint, style = stroke)
                    val l = Path().apply { moveTo(8f, 6f); lineTo(5f, 6f); lineTo(5f, 8f); cubicTo(5f, 9.5f, 6.2f, 10.5f, 8f, 10.5f) }
                    val r = Path().apply { moveTo(16f, 6f); lineTo(19f, 6f); lineTo(19f, 8f); cubicTo(19f, 9.5f, 17.8f, 10.5f, 16f, 10.5f) }
                    drawPath(l, tint, style = stroke); drawPath(r, tint, style = stroke)
                    line(12f, 14f, 12f, 18f); line(8.5f, 20f, 15.5f, 20f)
                }
                GlyphKind.BALL -> {
                    drawCircle(tint, 9f, Offset(12f, 12f), style = stroke)
                    poly(12f, 9f, 14.9f, 11.1f, 13.8f, 14.5f, 10.2f, 14.5f, 9.1f, 11.1f, close = true, fill = filled)
                    line(12f, 9f, 12f, 3.2f); line(14.9f, 11.1f, 20.4f, 9.3f); line(13.8f, 14.5f, 17.2f, 19.2f)
                    line(10.2f, 14.5f, 6.8f, 19.2f); line(9.1f, 11.1f, 3.6f, 9.3f)
                }
                GlyphKind.BASKETBALL -> {
                    drawCircle(tint, 9f, Offset(12f, 12f), style = stroke)
                    line(12f, 3f, 12f, 21f); line(3f, 12f, 21f, 12f)
                    val a = Path().apply { moveTo(5.6f, 5.6f); cubicTo(9f, 9f, 9f, 15f, 5.6f, 18.4f) }
                    val b = Path().apply { moveTo(18.4f, 5.6f); cubicTo(15f, 9f, 15f, 15f, 18.4f, 18.4f) }
                    drawPath(a, tint, style = stroke); drawPath(b, tint, style = stroke)
                }
                GlyphKind.VOLLEYBALL -> {
                    drawCircle(tint, 9f, Offset(12f, 12f), style = stroke)
                    val a = Path().apply { moveTo(12f, 3.1f); cubicTo(7f, 7f, 7.5f, 13f, 11f, 17.5f) }
                    val b = Path().apply { moveTo(3.6f, 9.5f); cubicTo(9f, 9f, 15f, 11f, 19.6f, 17f) }
                    val c = Path().apply { moveTo(20.4f, 9.5f); cubicTo(15f, 10f, 12f, 14f, 11.5f, 20.9f) }
                    drawPath(a, tint, style = stroke); drawPath(b, tint, style = stroke); drawPath(c, tint, style = stroke)
                }
                GlyphKind.FLAG -> {
                    line(6f, 3f, 6f, 21f)
                    poly(6f, 4f, 19f, 4f, 16f, 8.5f, 19f, 13f, 6f, 13f, close = true, fill = filled)
                }
                GlyphKind.WHEEL -> {
                    drawCircle(tint, 8.5f, Offset(12f, 12f), style = stroke)
                    drawCircle(tint, 2.4f, Offset(12f, 12f), style = stroke)
                    line(12f, 3.5f, 12f, 9.6f); line(12f, 14.4f, 12f, 20.5f); line(3.5f, 12f, 9.6f, 12f); line(14.4f, 12f, 20.5f, 12f)
                }
                GlyphKind.PIN -> {
                    val p = Path().apply {
                        moveTo(12f, 21f); cubicTo(8f, 17f, 5f, 13.8f, 5f, 10f); cubicTo(5f, 6f, 8f, 3f, 12f, 3f)
                        cubicTo(16f, 3f, 19f, 6f, 19f, 10f); cubicTo(19f, 13.8f, 16f, 17f, 12f, 21f); close()
                    }
                    drawPath(p, tint, style = stroke)
                    drawCircle(tint, 2.6f, Offset(12f, 10f), style = stroke)
                }
                GlyphKind.SWAP -> {
                    line(4f, 8f, 20f, 8f); poly(16f, 4f, 20f, 8f, 16f, 12f)
                    line(20f, 16f, 4f, 16f); poly(8f, 12f, 4f, 16f, 8f, 20f)
                }
                GlyphKind.CARD -> {
                    drawRoundRect(tint, Offset(7f, 4f), Size(10f, 16f), androidx.compose.ui.geometry.CornerRadius(2f, 2f))
                }
            }
        }
    }
}

@Composable
fun SportGlyph(sport: Sport, tint: Color = MaterialTheme.colorScheme.onSurface, size: Dp = 20.dp) {
    Glyph(
        when (sport) {
            Sport.FOOTBALL -> GlyphKind.BALL
            Sport.BASKETBALL -> GlyphKind.BASKETBALL
            Sport.VOLLEYBALL -> GlyphKind.VOLLEYBALL
            Sport.F1 -> GlyphKind.FLAG
            Sport.MOTOGP -> GlyphKind.WHEEL
        },
        tint, size,
    )
}
