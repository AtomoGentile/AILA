package circolareplus.design

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.sin

private val AcaBlue = Color(0xFF668BFF)
private val AcaViolet = Color(0xFFA27AF7)
private val AcaTeal = Color(0xFF49CFA7)
private val AcaRose = Color(0xFFDE8BAF)
private val AcaPeach = Color(0xFFF2AD83)

private fun acaCloudBrush(color: Color): Brush = Brush.radialGradient(
    0f to color,
    0.23f to color.copy(alpha = 0.74f),
    0.52f to color.copy(alpha = 0.28f),
    0.78f to color.copy(alpha = 0.055f),
    1f to color.copy(alpha = 0f),
    center = Offset.Zero,
    radius = 1f
)

private val AcaBlueBrush = acaCloudBrush(AcaBlue)
private val AcaVioletBrush = acaCloudBrush(AcaViolet)
private val AcaTealBrush = acaCloudBrush(AcaTeal)
private val AcaRoseBrush = acaCloudBrush(AcaRose)
private val AcaPeachBrush = acaCloudBrush(AcaPeach)

/** Diffuse light follows the edges, with broader clouds around the lower corners. */
@Composable fun AilaAcaIndicator(active: Boolean) {
    if (AppTheme.isNothing) {
        if (active) androidx.compose.foundation.Canvas(androidx.compose.ui.Modifier.fillMaxSize()) {
            drawRect(AppTheme.PrimaryBlue.copy(alpha = .55f), style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
        }
        return
    }
    val reduced = AppTheme.reduceMotion || AppTheme.liteEffects
    val opacity = animateFloatAsState(
        if (active) 1f else 0f,
        tween(if (reduced) 80 else if (active) 360 else 1400, easing = LinearOutSlowInEasing),
        label = "aca ambient light"
    )
    val hasOpacity by remember { derivedStateOf { opacity.value > 0f } }
    if (!active && !hasOpacity) return
    val travel = if (reduced) null else rememberInfiniteTransition(label = "aca light").animateFloat(
        0f, 1f, infiniteRepeatable(tween(4200, easing = LinearEasing)), label = "aca drift"
    )
    val radius = maxOf(circolareplus.platform.displayCornerRadius(), 28.dp)
    val clipShape = remember(radius) { androidx.compose.foundation.shape.RoundedCornerShape(radius) }
    Canvas(
        Modifier
            .fillMaxSize()
            .clip(clipShape)
            .semantics { contentDescription = "ACA attiva · bordo luminoso" }
    ) {
        val phase = (travel?.value ?: 0f) * 6.2831855f
        fun wave(offset: Float) = (sin(phase + offset) + 1f) * 0.5f
        val gain = opacity.value * if (reduced) 1f else 0.90f + 0.10f * wave(1f)
        val width = size.width
        val height = size.height
        // Pre-cached unit radial gradients create a soft falloff without per-frame brush allocations.
        fun cloud(x: Float, y: Float, rx: Float, ry: Float, brush: Brush, strength: Float) {
            val alpha = (strength * gain).coerceIn(0f, 1f)
            if (alpha <= 0f) return
            withTransform({ translate(x, y); scale(rx, ry, pivot = Offset.Zero) }) {
                drawCircle(brush = brush, radius = 1f, center = Offset.Zero, alpha = alpha)
            }
        }
        val side = minOf(70.dp.toPx(), width * 0.18f)
        cloud(-side * 0.16f, height * (0.12f + 0.70f * wave(0f)), side, height * 0.36f, if (wave(2f) > 0.5f) AcaVioletBrush else AcaBlueBrush, 0.68f)
        cloud(width + side * 0.13f, height * (0.12f + 0.70f * wave(2.5f)), side, height * 0.36f, if (wave(1f) > 0.5f) AcaTealBrush else AcaBlueBrush, 0.74f)
        val lower = minOf(160.dp.toPx(), width * 0.40f)
        cloud(-lower * 0.12f, height - 30.dp.toPx() - 85.dp.toPx() * wave(1f), lower, lower * 1.65f, AcaVioletBrush, 0.82f)
        cloud(width + lower * 0.10f, height - 34.dp.toPx() - 90.dp.toPx() * wave(3f), lower, lower * 1.55f, if (wave(3f) > 0.5f) AcaVioletBrush else AcaBlueBrush, 0.76f)
        cloud(-10.dp.toPx(), height + 8.dp.toPx(), lower * 0.63f, lower * 0.95f, if (wave(4f) > 0.5f) AcaRoseBrush else AcaPeachBrush, 0.72f)
        cloud(width * (0.15f + 0.70f * wave(4f)), height + 22.dp.toPx(), width * 0.70f, 95.dp.toPx(), if (wave(5f) > 0.5f) AcaBlueBrush else AcaVioletBrush, 0.54f)
        cloud(width * (0.08f + 0.84f * wave(3f)), -15.dp.toPx(), width * 0.50f, 52.dp.toPx(), AcaBlueBrush, 0.32f)
        cloud(width * (0.08f + 0.84f * wave(0f)), -12.dp.toPx(), width * 0.38f, 46.dp.toPx(), AcaTealBrush, 0.30f)
    }
}
