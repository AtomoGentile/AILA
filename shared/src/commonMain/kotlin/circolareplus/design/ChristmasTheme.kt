package circolareplus.design

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import circolareplus.util.CivilDate
import circolareplus.util.today
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Periodo natalizio: dal 1° dicembre al 6 gennaio (Epifania) inclusi.
 * Il tema natalizio si attiva automaticamente quando lo stile grafico è impostato su [UiStyle.AUTO].
 */
fun isChristmasSeason(date: CivilDate = today()): Boolean =
    date.month == 12 || (date.month == 1 && date.day <= 6)

/** Colori dedicati al tema natalizio (rosso intenso, verde pino, oro caldo, neve). */
object ChristmasPalette {
    val RedLight = Color(0xFFC41E3A)
    val RedDark = Color(0xFFFF5C6C)
    val RedContainerLight = Color(0xFFFFD9DE)
    val RedContainerDark = Color(0xFF6B1626)
    val OnRedContainerLight = Color(0xFF420410)
    val OnRedContainerDark = Color(0xFFFFD9DE)
    val RedDeepLight = Color(0xFF8C1226)
    val RedDeepDark = Color(0xFF5A0C1A)

    val PineLight = Color(0xFF1F6F43)
    val PineDark = Color(0xFF4ADE80)
    val PineContainerLight = Color(0xFFCFF3DC)
    val PineContainerDark = Color(0xFF18452C)
    val OnPineContainerLight = Color(0xFF042613)
    val OnPineContainerDark = Color(0xFFCFF3DC)

    val GoldLight = Color(0xFFC88A04)
    val GoldDark = Color(0xFFFCD34D)
    val GoldContainerLight = Color(0xFFFFEFC2)
    val GoldContainerDark = Color(0xFF4E3806)
    val OnGoldContainerLight = Color(0xFF2B1C00)
    val OnGoldContainerDark = Color(0xFFFFEFC2)

    val BackgroundLight = Color(0xFFFCE8EB)
    val BackgroundDark = Color(0xFF1C0A0E)
    val SurfaceDark = Color(0xFF281116)
    val CardLight = Color(0xFFF9DADE)
    val CardDark = Color(0xFF2A1218)
    val TrackLight = Color(0xFFF2C6CD)
    val TrackDark = Color(0xFF3A1A22)
    val DeskLight = Color(0xFFF5CFD5)
    val DeskDark = Color(0xFF31151C)
    val HighestLight = Color(0xFFEEC0C8)
    val HighestDark = Color(0xFF401D26)
    val GlassBaseLight = Color(0xFFF8DCE0)
    val GlassBaseDark = Color(0xFF140407)

    val SnowLight = Color(0xFFFFFFFF)
    val SnowSoft = Color(0xFFFDF2F4)
    val FairyGold = Color(0xFFFFD966)
    val FairyRed = Color(0xFFFF4D5A)
    val FairyGreen = Color(0xFF38D47C)
    val WireColor = Color(0xFF1D4D32)
}

private data class SnowflakeSpec(
    val xSeed: Float,
    val ySeed: Float,
    val radiusDp: Float,
    val speedFactor: Float,
    val swayAmp: Float,
    val swayFreq: Float,
    val alpha: Float,
    val isCrystal: Boolean
)

/** Genera fiocchi di neve deterministici per una resa uniforme su tutte le piattaforme. */
private fun buildSnowflakes(count: Int): List<SnowflakeSpec> = List(count) { i ->
    val f = i.toFloat()
    val x = ((f * 0.618034f) % 1f)
    val y = ((f * 0.381966f + 0.13f) % 1f)
    val size = 1.8f + ((i * 37) % 100) / 100f * 3.4f
    val speed = 0.55f + ((i * 53) % 100) / 100f * 0.85f
    val swayAmp = 0.012f + ((i * 29) % 100) / 100f * 0.025f
    val swayFreq = 1f + (i % 3) * 0.5f
    val alpha = 0.35f + ((i * 41) % 100) / 100f * 0.5f
    SnowflakeSpec(
        xSeed = x,
        ySeed = y,
        radiusDp = size,
        speedFactor = speed,
        swayAmp = swayAmp,
        swayFreq = swayFreq,
        alpha = alpha,
        isCrystal = i % 5 == 0 && size >= 3.4f
    )
}

/**
 * Pioggia leggera di fiocchi di neve decorativi sopra l'intera app.
 * Non intercetta i tocchi e rispetta [AppTheme.reduceMotion] e [AppTheme.liteEffects].
 */
@Composable
fun ChristmasSnowfallOverlay(modifier: Modifier = Modifier) {
    val staticMode = AppTheme.reduceMotion || AppTheme.liteEffects
    val count = if (staticMode) 22 else 36
    val flakes = remember(count) { buildSnowflakes(count) }
    val dark = AppTheme.isDarkMode

    val progress: Float = if (staticMode) {
        0.18f
    } else {
        val transition = rememberInfiniteTransition(label = "christmasSnowfall")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 16_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "snowfallProgress"
        )
        value
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val snowBase = if (dark) ChristmasPalette.SnowLight else ChristmasPalette.SnowSoft
        flakes.forEachIndexed { idx, flake ->
            val rawY = (flake.ySeed + progress * flake.speedFactor) % 1f
            val y = rawY * (h + 40f) - 20f
            val angle = (progress * 2f * PI.toFloat() * flake.swayFreq) + idx * 0.7f
            val x = (flake.xSeed + sin(angle) * flake.swayAmp) * w
            val radius = flake.radiusDp.dp.toPx()
            val alpha = if (dark) flake.alpha * 0.78f else flake.alpha * 0.92f
            val color = snowBase.copy(alpha = alpha)

            if (flake.isCrystal) {
                drawSnowCrystal(center = Offset(x, y), radius = radius * 1.35f, color = color)
            } else {
                // Leggero alone per far risaltare i fiocchi anche su card chiare.
                if (!dark) {
                    drawCircle(
                        color = ChristmasPalette.RedLight.copy(alpha = alpha * 0.10f),
                        radius = radius * 1.45f,
                        center = Offset(x, y)
                    )
                }
                drawCircle(color = color, radius = radius, center = Offset(x, y))
            }
        }
    }
}

private fun DrawScope.drawSnowCrystal(center: Offset, radius: Float, color: Color) {
    val stroke = (radius * 0.24f).coerceAtLeast(1f)
    for (i in 0 until 6) {
        val angle = (i * 60.0) * (PI / 180.0)
        val dx = cos(angle).toFloat() * radius
        val dy = sin(angle).toFloat() * radius
        drawLine(
            color = color,
            start = Offset(center.x - dx, center.y - dy),
            end = Offset(center.x + dx, center.y + dy),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
    }
}

/**
 * Ghirlanda luminosa di luci natalizie lungo il bordo superiore del pannello Home.
 */
@Composable
fun ChristmasGarlandDecoration(modifier: Modifier = Modifier) {
    val staticMode = AppTheme.reduceMotion || AppTheme.liteEffects
    val twinkle: Float = if (staticMode) {
        0.5f
    } else {
        val transition = rememberInfiniteTransition(label = "christmasLights")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2_800, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "lightsTwinkle"
        )
        value
    }

    Canvas(modifier = modifier.fillMaxWidth().height(26.dp)) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        // Filo verde pino ondulato a festone.
        val wirePath = Path()
        val sag = h * 0.58f
        wirePath.moveTo(0f, h * 0.16f)
        val segments = 3
        val segW = w / segments
        for (i in 0 until segments) {
            val startX = i * segW
            wirePath.quadraticTo(
                startX + segW * 0.5f, sag,
                startX + segW, h * 0.16f
            )
        }
        drawPath(
            path = wirePath,
            color = ChristmasPalette.WireColor.copy(alpha = 0.85f),
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        )

        // Lampadine colorate (oro, rosso, verde) con alone morbido.
        val bulbs = 12
        val colors = listOf(ChristmasPalette.FairyGold, ChristmasPalette.FairyRed, ChristmasPalette.FairyGreen)
        for (i in 1 until bulbs) {
            val t = i.toFloat() / bulbs.toFloat()
            val x = w * t
            val localT = (t * segments) % 1f
            val y = h * 0.16f + (sag - h * 0.16f) * (2f * localT * (1f - localT)) * 1.15f
            val bulbColor = colors[i % colors.size]
            val pulse = if (i % 2 == 0) 0.65f + 0.35f * twinkle else 0.65f + 0.35f * (1f - twinkle)

            // Alone luminoso
            drawCircle(
                color = bulbColor.copy(alpha = 0.28f * pulse),
                radius = 7.5.dp.toPx(),
                center = Offset(x, y + 3.dp.toPx())
            )
            // Corpo lampadina
            drawCircle(
                color = bulbColor.copy(alpha = 0.95f),
                radius = 3.2.dp.toPx(),
                center = Offset(x, y + 3.dp.toPx())
            )
            // Piccolo attacco
            drawCircle(
                color = ChristmasPalette.WireColor,
                radius = 1.4.dp.toPx(),
                center = Offset(x, y)
            )
        }
    }
}

/** Piccolo alberello di Natale vettoriale decorato, da mostrare vicino al saluto nella Home. */
@Composable
fun ChristmasMiniTreeIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f

        // Tronco
        drawLine(
            color = Color(0xFF7A4E2D),
            start = Offset(cx, h * 0.78f),
            end = Offset(cx, h * 0.95f),
            strokeWidth = (w * 0.14f).coerceAtLeast(1.5f),
            cap = StrokeCap.Round
        )

        // Chioma a tre livelli
        val pine = Color(0xFF1E7E46)
        val tier1 = Path().apply {
            moveTo(cx, h * 0.12f)
            lineTo(cx - w * 0.22f, h * 0.40f)
            lineTo(cx + w * 0.22f, h * 0.40f)
            close()
        }
        val tier2 = Path().apply {
            moveTo(cx, h * 0.29f)
            lineTo(cx - w * 0.32f, h * 0.61f)
            lineTo(cx + w * 0.32f, h * 0.61f)
            close()
        }
        val tier3 = Path().apply {
            moveTo(cx, h * 0.48f)
            lineTo(cx - w * 0.42f, h * 0.80f)
            lineTo(cx + w * 0.42f, h * 0.80f)
            close()
        }
        drawPath(tier3, pine)
        drawPath(tier2, Color(0xFF238E50))
        drawPath(tier1, Color(0xFF2AA05B))

        // Palline natalizie
        drawCircle(ChristmasPalette.FairyRed, radius = w * 0.065f, center = Offset(cx - w * 0.12f, h * 0.52f))
        drawCircle(ChristmasPalette.FairyGold, radius = w * 0.065f, center = Offset(cx + w * 0.14f, h * 0.68f))
        drawCircle(Color.White, radius = w * 0.055f, center = Offset(cx - w * 0.18f, h * 0.72f))

        // Stella in cima
        drawCircle(ChristmasPalette.FairyGold, radius = w * 0.095f, center = Offset(cx, h * 0.12f))
    }
}
