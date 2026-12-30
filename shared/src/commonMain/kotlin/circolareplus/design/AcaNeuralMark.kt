package circolareplus.design

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.cos
import kotlin.math.sin

private val AcaNeuralBrushes = listOf(
    Color(0xFF7088FF),
    Color(0xFFAF79E8),
    Color(0xFF59CEBB)
).map { color ->
    Brush.radialGradient(
        colors = listOf(color.copy(alpha = 0.55f), color.copy(alpha = 0f)),
        center = Offset.Zero,
        radius = 1f
    )
}

/** Small living light source; the symbol itself stays legible and still. */
@Composable
internal fun AcaNeuralMark(thinking: Boolean, modifier: Modifier = Modifier) {
    if (AppTheme.isNothing) { NothingMatrixLoader(modifier.size(42.dp), AppTheme.TextDark); return }
    val animate = thinking && !AppTheme.reduceMotion && !AppTheme.liteEffects
    val phase = if (animate) {
        rememberInfiniteTransition(label = "aca neural mark").animateFloat(
            0f, 6.2831855f, infiniteRepeatable(tween(2400, easing = LinearEasing)), label = "aca neural orbit"
        )
    } else null
    Box(modifier, contentAlignment = Alignment.Center) {
        Spacer(
            Modifier
                .fillMaxSize()
                .drawWithCache {
                    val r = size.minDimension * 0.55f
                    onDrawBehind {
                        val angle = phase?.value ?: 0f
                        AcaNeuralBrushes.forEachIndexed { index, brush ->
                            val a = angle + index * 2.0944f
                            val cx = size.width * (0.5f + 0.13f * cos(a))
                            val cy = size.height * (0.5f + 0.13f * sin(a))
                            withTransform({ translate(cx, cy); scale(r, r, pivot = Offset.Zero) }) {
                                drawCircle(brush = brush, radius = 1f, center = Offset.Zero)
                            }
                        }
                    }
                }
        )
        AilaAssistantMark(modifier = Modifier.fillMaxSize(0.58f))
    }
}
