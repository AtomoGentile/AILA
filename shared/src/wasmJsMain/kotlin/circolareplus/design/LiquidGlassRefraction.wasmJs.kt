package circolareplus.design

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp

@Composable
actual fun Modifier.liquidGlassRefraction(
    shape: Shape,
    cornerRadius: Dp,
    rimWidth: Dp,
    refraction: Dp,
    chromatic: Dp,
    specular: Float
): Modifier = this
