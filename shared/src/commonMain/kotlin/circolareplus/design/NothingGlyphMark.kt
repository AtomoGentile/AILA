package circolareplus.design

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val GlyphOffColor = Color(0xFF414141)
private val GlyphOnColor = Color(0xFFF2F2EC)
private val GlyphGlowColor = Color.White.copy(alpha = 0.08f)

/** Rear-light silhouette: camera arc, broken coil, diagonal strip and charging stem. */
@Composable
fun NothingGlyphMark(
    modifier: Modifier = Modifier,
    size: Dp = 38.dp,
    active: Boolean = true,
    accent: Color = AppTheme.PrimaryBlue,
    progress: Float = 1f
) {
    Spacer(
        modifier
            .size(size)
            .semantics { contentDescription = "Glyph AILA" }
            .drawWithCache {
                val s = this.size.minDimension
                val ox = (this.size.width - s) / 2f
                val oy = (this.size.height - s) / 2f
                fun point(x: Float, y: Float) = Offset(ox + s * x, oy + s * y)
                val on = if (active) GlyphOnColor else GlyphOffColor
                val strokeWidth = (s * 0.037f).coerceAtLeast(1.2.dp.toPx())
                val baseStroke = Stroke(strokeWidth, cap = StrokeCap.Round)
                val glowStroke = Stroke(strokeWidth * 2.8f, cap = StrokeCap.Round)
                val clampedProgress = progress.coerceIn(0f, 1f)

                fun traceArc(cx: Float, cy: Float, r: Float, start: Float, sweep: Float, steps: Int, fraction: Float): Path =
                    Path().apply {
                        val end = (steps * fraction.coerceIn(0f, 1f)).toInt()
                        for (i in 0..end) {
                            val a = (start + sweep * i / steps) * PI.toFloat() / 180f
                            val p = point(cx + r * cos(a), cy + r * sin(a))
                            if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                        }
                    }

                val haloFull = traceArc(0.22f, 0.17f, 0.10f, 45f, 270f, 24, 1f)
                val coilFull = traceArc(0.50f, 0.49f, 0.25f, 48f, 264f, 44, 1f)
                val haloLit = if (active && clampedProgress > 0f) {
                    if (clampedProgress >= 1f) haloFull else traceArc(0.22f, 0.17f, 0.10f, 45f, 270f, 24, clampedProgress)
                } else null
                val coilLit = if (active && clampedProgress > 0f) {
                    if (clampedProgress >= 1f) coilFull else traceArc(0.50f, 0.49f, 0.25f, 48f, 264f, 44, clampedProgress)
                } else null

                val diagStart = point(0.74f, 0.17f)
                val diagEnd = point(0.85f, 0.28f)
                val diagLit = active && clampedProgress > 0.5f

                val stemStart = point(0.50f, 0.78f)
                val stemEnd = point(0.50f, 0.93f)
                val stemLit = active && clampedProgress > 0.15f

                val bottomDot = point(0.50f, 0.99f)
                val accentDot = point(0.77f, 0.085f)
                val bottomRadius = s * 0.023f
                val accentRadius = s * 0.018f

                onDrawBehind {
                    drawPath(haloFull, GlyphOffColor, style = baseStroke)
                    if (haloLit != null) {
                        drawPath(haloLit, GlyphGlowColor, style = glowStroke)
                        drawPath(haloLit, on, style = baseStroke)
                    }
                    drawPath(coilFull, GlyphOffColor, style = baseStroke)
                    if (coilLit != null) {
                        drawPath(coilLit, GlyphGlowColor, style = glowStroke)
                        drawPath(coilLit, on, style = baseStroke)
                    }
                    if (diagLit) drawLine(GlyphGlowColor, diagStart, diagEnd, strokeWidth * 2.8f, StrokeCap.Round)
                    drawLine(if (diagLit) on else GlyphOffColor, diagStart, diagEnd, strokeWidth, StrokeCap.Round)
                    if (stemLit) drawLine(GlyphGlowColor, stemStart, stemEnd, strokeWidth * 2.8f, StrokeCap.Round)
                    drawLine(if (stemLit) on else GlyphOffColor, stemStart, stemEnd, strokeWidth, StrokeCap.Round)
                    drawCircle(on, bottomRadius, bottomDot)
                    drawCircle(accent, accentRadius, accentDot)
                }
            }
    )
}
