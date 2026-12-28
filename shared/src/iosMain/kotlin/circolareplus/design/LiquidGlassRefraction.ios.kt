package circolareplus.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder

@Composable
actual fun Modifier.liquidGlassRefraction(
    shape: Shape,
    cornerRadius: Dp,
    rimWidth: Dp,
    refraction: Dp,
    chromatic: Dp,
    specular: Float
): Modifier {
    val builder = remember {
        runCatching {
            RuntimeShaderBuilder(RuntimeEffect.makeForShader(LIQUID_GLASS_REFRACTION_SHADER))
        }.getOrNull()
    } ?: return this
    val darkFlag = if (AppTheme.isDarkMode) 1f else 0f

    return this.graphicsLayer {
        this.shape = shape
        clip = true
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) {
            renderEffect = null
            return@graphicsLayer
        }
        renderEffect = runCatching {
            builder.uniform("uSize", w, h)
            builder.uniform("uCornerRadius", cornerRadius.toPx())
            builder.uniform("uRimWidth", rimWidth.toPx())
            builder.uniform("uRefraction", refraction.toPx())
            builder.uniform("uChromatic", chromatic.toPx())
            builder.uniform("uSpecular", specular)
            builder.uniform("uDark", darkFlag)
            ImageFilter.makeRuntimeShader(builder, "content", null).asComposeRenderEffect()
        }.getOrNull()
    }
}
