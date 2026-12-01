package circolareplus.design

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import kotlin.math.sin
import kotlin.math.cos

private val ACA_NEURAL_COLORS = listOf(Color(0xFF7088FF), Color(0xFFAF79E8), Color(0xFF59CEBB))

/** Small living light source; the symbol itself stays legible and still. */
@Composable
internal fun AcaNeuralMark(thinking: Boolean, modifier: Modifier = Modifier) {
    if (AppTheme.isNothing) { NothingMatrixLoader(modifier.size(42.dp), AppTheme.TextDark); return }
    val animate = thinking && !AppTheme.reduceMotion
    val phase = if (animate) {
        rememberInfiniteTransition(label = "aca neural mark").animateFloat(
            0f, 6.2831855f, infiniteRepeatable(tween(2400, easing = LinearEasing)), label = "aca neural orbit"
        )
    } else null
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val angle = phase?.value ?: 0f
            val r = size.minDimension * .55f
            ACA_NEURAL_COLORS.forEachIndexed { index, color ->
                val a = angle + index * 2.0944f
                val center = Offset(size.width * (.5f + .13f * cos(a)), size.height * (.5f + .13f * sin(a)))
                drawCircle(
                    Brush.radialGradient(listOf(color.copy(alpha = .55f), color.copy(alpha = 0f)), center = center, radius = r),
                    radius = r,
                    center = center
                )
            }
        }
        AilaAssistantMark(modifier = Modifier.fillMaxSize(.58f))
    }
}
