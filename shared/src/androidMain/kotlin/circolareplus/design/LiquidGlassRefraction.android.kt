package circolareplus.design

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp

@Composable
actual fun Modifier.liquidGlassRefraction(
    shape: Shape,
    cornerRadius: Dp,
    rimWidth: Dp,
    refraction: Dp,
    chromatic: Dp,
    specular: Float
): Modifier {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return this
    return liquidGlassRefractionApi33(
        shape = shape,
        cornerRadius = cornerRadius,
        rimWidth = rimWidth,
        refraction = refraction,
        chromatic = chromatic,
        specular = specular
    )
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun Modifier.liquidGlassRefractionApi33(
    shape: Shape,
    cornerRadius: Dp,
    rimWidth: Dp,
    refraction: Dp,
    chromatic: Dp,
    specular: Float
): Modifier {
    val shader = remember {
        runCatching { RuntimeShader(LIQUID_GLASS_REFRACTION_SHADER) }.getOrNull()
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
            shader.setFloatUniform("uSize", w, h)
            shader.setFloatUniform("uCornerRadius", cornerRadius.toPx())
            shader.setFloatUniform("uRimWidth", rimWidth.toPx())
            shader.setFloatUniform("uRefraction", refraction.toPx())
            shader.setFloatUniform("uChromatic", chromatic.toPx())
            shader.setFloatUniform("uSpecular", specular)
            shader.setFloatUniform("uDark", darkFlag)
            RenderEffect.createRuntimeShaderEffect(shader, "content").asComposeRenderEffect()
        }.getOrNull()
    }
}
