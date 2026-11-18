package com.dextral.habits.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

/** Animated circular progress ring with optional centre label. */
@Composable
fun CompletionRing(progress: Float, color: Color, size: Dp, stroke: Dp = 8.dp, label: String? = null, modifier: Modifier = Modifier) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), tween(600, easing = FastOutSlowInEasing), label = "ring")
    val track = MaterialTheme.colorScheme.surfaceVariant
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val s = stroke.toPx()
            val inset = s / 2
            val arc = Size(this.size.width - s, this.size.height - s)
            drawArc(track, 0f, 360f, false, Offset(inset, inset), arc, style = Stroke(s))
            if (p > 0f) drawArc(color, -90f, 360f * p, false, Offset(inset, inset), arc, style = Stroke(s, cap = StrokeCap.Round))
        }
        if (label != null) Text(label, style = MaterialTheme.typography.titleMedium)
    }
}

/** A cup that fills with a gently moving water surface. */
@Composable
fun WaterCup(fill: Float, modifier: Modifier = Modifier, water: Color = Color(0xFF42A5F5)) {
    val level by animateFloatAsState(fill.coerceIn(0f, 1f), tween(900, easing = FastOutSlowInEasing), label = "cup")
    val wave by androidx.compose.animation.core.rememberInfiniteTransition(label = "wave").animateFloat(
        0f, (2 * PI).toFloat(),
        androidx.compose.animation.core.infiniteRepeatable(tween(2400, easing = androidx.compose.animation.core.LinearEasing)),
        label = "phase",
    )
    val outline = MaterialTheme.colorScheme.outline
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val topInset = w * 0.08f
        // Tapered cup outline: wider at top.
        val cup = Path().apply {
            moveTo(topInset, 0f); lineTo(w - topInset, 0f); lineTo(w * 0.8f, h); lineTo(w * 0.2f, h); close()
        }
        clipPath(cup) {
            val surfaceY = h * (1f - level)
            if (level > 0f) {
                val amp = if (level >= 1f) 0f else h * 0.015f
                val path = Path().apply {
                    moveTo(0f, h); lineTo(0f, surfaceY)
                    var x = 0f
                    while (x <= w) {
                        lineTo(x, surfaceY + amp * sin(wave + x / w * 2 * PI.toFloat()))
                        x += 4f
                    }
                    lineTo(w, h); close()
                }
                drawPath(path, water.copy(alpha = 0.85f))
            }
        }
        drawPath(cup, outline, style = Stroke(width = 4f))
        drawRoundRect(outline.copy(alpha = 0f), Offset.Zero, Size(0f, 0f), CornerRadius.Zero)
    }
}
