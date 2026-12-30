package circolareplus.platform

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import org.jetbrains.skia.Image
import org.jetbrains.skia.Rect
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Surface
import kotlin.math.roundToInt

actual fun decodeImageBitmap(bytes: ByteArray): ImageBitmap? = runCatching {
    val image = Image.makeFromEncoded(bytes)
    try {
        image.toComposeImageBitmap()
    } finally {
        image.close()
    }
}.getOrNull()

actual fun decodeImageBitmap(bytes: ByteArray, maxDimensionPx: Int): ImageBitmap? = runCatching {
    val limit = maxDimensionPx.coerceAtLeast(1)
    val image = Image.makeFromEncoded(bytes)
    try {
        val w = image.width
        val h = image.height
        val longest = maxOf(w, h)
        if (w <= 0 || h <= 0) return null
        if (longest <= limit) return image.toComposeImageBitmap()
        val scale = limit.toFloat() / longest.toFloat()
        val tw = (w * scale).roundToInt().coerceAtLeast(1)
        val th = (h * scale).roundToInt().coerceAtLeast(1)
        val surface = Surface.makeRasterN32Premul(tw, th)
        try {
            surface.canvas.drawImageRect(
                image,
                Rect.makeWH(w.toFloat(), h.toFloat()),
                Rect.makeWH(tw.toFloat(), th.toFloat()),
                SamplingMode.LINEAR,
                null,
                true
            )
            val scaled = surface.makeImageSnapshot()
            try {
                scaled.toComposeImageBitmap()
            } finally {
                scaled.close()
            }
        } finally {
            surface.close()
        }
    } finally {
        image.close()
    }
}.getOrNull()
