package circolareplus.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import circolareplus.util.CivilDate
import circolareplus.util.today
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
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
    val SnowSoft = Color(0xFFFFF8FA)
    val SnowShadowLight = Color(0xFF9E2B3E)
    val FairyGold = Color(0xFFFFD966)
    val FairyRed = Color(0xFFFF4D5A)
    val FairyGreen = Color(0xFF38D47C)
    val WireColor = Color(0xFF1D4D32)
}

/**
 * Orologio condiviso per animazioni natalizie: cresce in modo continuo senza mai azzerarsi
 * (nessuno scatto di fine ciclo) e sopravvive anche al cambio pagina (es. ghirlanda in Home).
 */
private object ChristmasClock {
    val timeSeconds = mutableFloatStateOf(0f)
}

private enum class SnowflakeKind {
    /** Cristallo dendritico a 6 rami con doppia ramificazione laterale. */
    DENDRITIC,
    /** Stella a 6 punte con punte secondarie e chevron esterni. */
    STAR,
    /** Fiocco piumato morbido con 6 petali spessi. */
    FEATHER,
    /** Granello morbido lontano per profondità atmosferica. */
    DISTANT_SPECK
}

private class SnowflakeState(
    var xNorm: Float,
    var yNorm: Float,
    val radiusDp: Float,
    /** Velocità verticale in frazioni di schermo al secondo. */
    val speedY: Float,
    /** Deriva diagonale di base (vento costante da alto-sinistra verso basso-destra). */
    val windFactor: Float,
    val swayAmp: Float,
    val swayFreq: Float,
    val swayPhase: Float,
    var rotationRad: Float,
    val rotationSpeedRad: Float,
    val alpha: Float,
    val kind: SnowflakeKind
)

private fun hashFloat(seed: Int): Float {
    var x = seed * 747796405 + 2891336453.toInt()
    x = ((x ushr ((x ushr 28) + 4)) xor x) * 277803737
    x = (x ushr 22) xor x
    return ((x ushr 1) and 0x7FFFFFFF).toFloat() / 0x7FFFFFFF.toFloat()
}

/**
 * Crea fiocchi di neve distribuiti su 3 livelli di profondità (sfondo, piano medio, primo piano)
 * con velocità, rotazione e forma coerenti tra loro.
 */
private fun buildSnowflakes(count: Int): List<SnowflakeState> = List(count) { i ->
    val r1 = hashFloat(i * 13 + 1)
    val r2 = hashFloat(i * 17 + 7)
    val r3 = hashFloat(i * 23 + 19)
    val r4 = hashFloat(i * 29 + 31)
    val r5 = hashFloat(i * 37 + 43)

    // 0 = lontano (~20%), 1 = medio (~50%), 2 = primo piano (~30%)
    val layer = when {
        r3 < 0.20f -> 0
        r3 < 0.70f -> 1
        else -> 2
    }

    val kind = when (layer) {
        0 -> if (r4 < 0.65f) SnowflakeKind.DISTANT_SPECK else SnowflakeKind.FEATHER
        1 -> when {
            r4 < 0.45f -> SnowflakeKind.DENDRITIC
            r4 < 0.78f -> SnowflakeKind.STAR
            else -> SnowflakeKind.FEATHER
        }
        else -> when {
            r4 < 0.55f -> SnowflakeKind.DENDRITIC
            r4 < 0.85f -> SnowflakeKind.STAR
            else -> SnowflakeKind.FEATHER
        }
    }

    val radiusDp = when (layer) {
        0 -> 1.8f + r5 * 1.8f
        1 -> 3.8f + r5 * 2.8f
        else -> 6.0f + r5 * 3.4f
    }

    val speedY = when (layer) {
        0 -> 0.032f + r5 * 0.018f
        1 -> 0.055f + r5 * 0.028f
        else -> 0.082f + r5 * 0.036f
    }

    // Vento naturale inclinato dall'alto-sinistra verso il basso-destra (circa 14°-19° reali su schermo).
    val windFactor = when (layer) {
        0 -> 0.22f + r4 * 0.06f
        1 -> 0.26f + r4 * 0.07f
        else -> 0.30f + r4 * 0.08f
    }

    val alpha = when (layer) {
        0 -> 0.30f + r5 * 0.20f
        1 -> 0.56f + r5 * 0.24f
        else -> 0.74f + r5 * 0.22f
    }

    val rotDir = if (i % 2 == 0) 1f else -1f
    val rotSpeed = rotDir * (0.28f + r4 * 0.52f)

    SnowflakeState(
        xNorm = r1,
        yNorm = r2,
        radiusDp = radiusDp,
        speedY = speedY,
        windFactor = windFactor,
        swayAmp = 0.008f + r4 * 0.014f,
        swayFreq = 0.55f + r5 * 0.65f,
        swayPhase = r2 * 2f * PI.toFloat(),
        rotationRad = r1 * 2f * PI.toFloat(),
        rotationSpeedRad = rotSpeed,
        alpha = alpha,
        kind = kind
    )
}

private const val SNOWFLAKE_SPRITE_SIZE = 64
private const val SNOWFLAKE_SPRITE_CENTER = 32f
private const val SNOWFLAKE_SPRITE_RADIUS = 26f
private val SnowflakeSpriteSrcSize = IntSize(SNOWFLAKE_SPRITE_SIZE, SNOWFLAKE_SPRITE_SIZE)
private val SnowflakeSpriteDensity = Density(2f)

private data class SnowflakeSprites(
    val dendritic: ImageBitmap,
    val star: ImageBitmap,
    val feather: ImageBitmap
)

private fun renderSnowflakeSprite(
    color: Color,
    shadowColor: Color?,
    shadowOffset: Offset,
    drawCrystal: DrawScope.(center: Offset, radius: Float, rotationRad: Float, color: Color) -> Unit
): ImageBitmap {
    val bitmap = ImageBitmap(SNOWFLAKE_SPRITE_SIZE, SNOWFLAKE_SPRITE_SIZE)
    val center = Offset(SNOWFLAKE_SPRITE_CENTER, SNOWFLAKE_SPRITE_CENTER)
    CanvasDrawScope().draw(
        density = SnowflakeSpriteDensity,
        layoutDirection = LayoutDirection.Ltr,
        canvas = androidx.compose.ui.graphics.Canvas(bitmap),
        size = Size(SNOWFLAKE_SPRITE_SIZE.toFloat(), SNOWFLAKE_SPRITE_SIZE.toFloat())
    ) {
        if (shadowColor != null) {
            drawCrystal(center + shadowOffset, SNOWFLAKE_SPRITE_RADIUS, 0f, shadowColor)
        }
        drawCrystal(center, SNOWFLAKE_SPRITE_RADIUS, 0f, color)
    }
    return bitmap
}

private fun buildSnowflakeSprites(snowBase: Color, withShadow: Boolean): SnowflakeSprites {
    val shadowColor = if (withShadow) ChristmasPalette.SnowShadowLight.copy(alpha = 0.20f) else null
    val shadowOffset = Offset(1.6f, 2.0f)
    return SnowflakeSprites(
        dendritic = renderSnowflakeSprite(snowBase, shadowColor, shadowOffset) { c, r, rot, col ->
            drawDendriticSnowflake(c, r, rot, col)
        },
        star = renderSnowflakeSprite(snowBase, shadowColor, shadowOffset) { c, r, rot, col ->
            drawStarSnowflake(c, r, rot, col)
        },
        feather = renderSnowflakeSprite(snowBase, shadowColor, shadowOffset) { c, r, rot, col ->
            drawFeatherSnowflake(c, r, rot, col)
        }
    )
}

/**
 * Nevicata continua e realistica sopra l'intera app.
 *
 * - Usa integrazione continua del tempo reale (`dt` limitato a 50ms) dentro un singolo ciclo
 *   `withFrameNanos`: **nessuno scatto** di reset e **nessun salto** durante i cambi pagina.
 * - Pre-renderizza i 3 cristalli (`DENDRITIC`, `STAR`, `FEATHER`) in sprite `ImageBitmap` 64x64
 *   per un disegno ultra-veloce a 60/120fps con **zero ricomposizioni** per fotogramma.
 * - Montata su un `graphicsLayer` dedicato, non intercetta i tocchi e rispetta
 *   [AppTheme.reduceMotion] e [AppTheme.liteEffects].
 */
@Composable
fun ChristmasSnowfallOverlay(modifier: Modifier = Modifier) {
    val staticMode = AppTheme.reduceMotion
    val lite = AppTheme.liteEffects
    val count = when {
        staticMode -> 24
        lite -> 32
        else -> 62
    }
    val flakes = remember(count) { buildSnowflakes(count) }
    val dark = AppTheme.isDarkMode
    val density = LocalDensity.current
    val snowBase = if (dark) ChristmasPalette.SnowLight else ChristmasPalette.SnowSoft
    val sprites = remember(dark, lite, density) {
        buildSnowflakeSprites(snowBase = snowBase, withShadow = !dark && !lite)
    }
    val spritePaint = remember {
        Paint().apply {
            isAntiAlias = true
            filterQuality = FilterQuality.Low
        }
    }
    val speckPaint = remember(snowBase) {
        Paint().apply {
            isAntiAlias = true
            color = snowBase
        }
    }

    // Stato mutabile letto solo nella draw phase del Canvas per evitare ricomposizioni.
    val frameTick = remember { mutableFloatStateOf(0f) }
    val aspectRef = remember { floatArrayOf(1.8f) }

    if (!staticMode) {
        LaunchedEffect(flakes) {
            var lastNanos = 0L
            while (true) {
                withFrameNanos { frameNanos ->
                    val dt = if (lastNanos == 0L) {
                        0f
                    } else {
                        ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    }
                    lastNanos = frameNanos
                    if (dt > 0f) {
                        val t = ChristmasClock.timeSeconds.floatValue + dt
                        ChristmasClock.timeSeconds.floatValue = t
                        val aspect = aspectRef[0]
                        // Leggera raffica lenta per rendere la direzione naturale e viva.
                        val gust = 1f + 0.22f * sin(t * 0.28f)
                        for (i in flakes.indices) {
                            val f = flakes[i]
                            f.yNorm += f.speedY * dt
                            f.xNorm += (f.speedY * f.windFactor * aspect * gust) * dt
                            f.rotationRad += f.rotationSpeedRad * dt

                            // Rientro continuo e individuale oltre il bordo inferiore o laterale.
                            if (f.yNorm > 1.08f) {
                                f.yNorm -= 1.16f
                                f.xNorm = hashFloat((t * 1000f).toInt() + i * 31)
                            }
                            if (f.xNorm > 1.08f) {
                                f.xNorm -= 1.16f
                            } else if (f.xNorm < -0.08f) {
                                f.xNorm += 1.16f
                            }
                        }
                        frameTick.floatValue = t
                    }
                }
            }
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer()
    ) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        // Aggiorna l'aspect ratio reale per mantenere invariato l'angolo della nevicata.
        val aspectAdjust = (h / w).coerceIn(0.45f, 2.5f)
        aspectRef[0] = aspectAdjust

        // Lettura nello snapshot della fase di disegno: ridisegna il solo Canvas senza ricomporre l'albero UI.
        val t = frameTick.floatValue
        val radToDeg = 180f / PI.toFloat()

        drawIntoCanvas { canvas ->
            for (i in flakes.indices) {
                val f = flakes[i]
                val sway = if (staticMode) 0f else sin(t * f.swayFreq + f.swayPhase) * f.swayAmp
                val x = (f.xNorm + sway) * w
                val y = f.yNorm * h
                if (x < -40f || x > w + 40f || y < -40f || y > h + 40f) continue

                val radius = f.radiusDp.dp.toPx() * (if (f.kind == SnowflakeKind.DISTANT_SPECK) 1f else 0.95f + 0.05f * aspectAdjust)
                val alpha = if (dark) f.alpha * 0.85f else f.alpha * 0.95f

                if (f.kind == SnowflakeKind.DISTANT_SPECK) {
                    speckPaint.alpha = alpha
                    canvas.drawCircle(center = Offset(x, y), radius = radius, paint = speckPaint)
                } else {
                    val sprite = when (f.kind) {
                        SnowflakeKind.DENDRITIC -> sprites.dendritic
                        SnowflakeKind.STAR -> sprites.star
                        SnowflakeKind.FEATHER -> sprites.feather
                        SnowflakeKind.DISTANT_SPECK -> continue
                    }
                    val half = (radius * (SNOWFLAKE_SPRITE_CENTER / SNOWFLAKE_SPRITE_RADIUS)).roundToInt().coerceAtLeast(2)
                    val sizePx = half * 2
                    canvas.save()
                    canvas.translate(x, y)
                    canvas.rotate(f.rotationRad * radToDeg)
                    spritePaint.alpha = alpha
                    canvas.drawImageRect(
                        image = sprite,
                        srcOffset = IntOffset.Zero,
                        srcSize = SnowflakeSpriteSrcSize,
                        dstOffset = IntOffset(-half, -half),
                        dstSize = IntSize(sizePx, sizePx),
                        paint = spritePaint
                    )
                    canvas.restore()
                }
            }
        }
    }
}

/** Fiocco di neve dendritico classico a 6 rami con doppia coppia di ramificazioni a V e cuore centrale. */
private fun DrawScope.drawDendriticSnowflake(
    center: Offset,
    radius: Float,
    rotationRad: Float,
    color: Color
) {
    val mainStroke = (radius * 0.16f).coerceAtLeast(1.2.dp.toPx())
    val branchStroke = (radius * 0.12f).coerceAtLeast(1.0.dp.toPx())
    val armStep = (PI / 3.0).toFloat()
    val branchAngle = (PI / 3.6).toFloat() // ~50°

    for (i in 0 until 6) {
        val a = rotationRad + i * armStep
        val ca = cos(a)
        val sa = sin(a)

        // Ramo principale
        val tip = Offset(center.x + ca * radius, center.y + sa * radius)
        drawLine(color = color, start = center, end = tip, strokeWidth = mainStroke, cap = StrokeCap.Round)

        // Ramificazione interna (~46% del raggio)
        val innerOrigin = Offset(center.x + ca * radius * 0.46f, center.y + sa * radius * 0.46f)
        val innerLen = radius * 0.34f
        drawBranchPair(innerOrigin, a, branchAngle, innerLen, branchStroke, color)

        // Ramificazione esterna (~74% del raggio)
        val outerOrigin = Offset(center.x + ca * radius * 0.74f, center.y + sa * radius * 0.74f)
        val outerLen = radius * 0.24f
        drawBranchPair(outerOrigin, a, branchAngle, outerLen, branchStroke, color)
    }

    // Piccolo nucleo centrale compatto per dare spessore al fiocco
    drawCircle(color = color, radius = (radius * 0.16f).coerceAtLeast(1.2.dp.toPx()), center = center)
}

/** Cristallo stellare a 6 punte principali con 6 punte secondarie corte e chevron verso l'esterno. */
private fun DrawScope.drawStarSnowflake(
    center: Offset,
    radius: Float,
    rotationRad: Float,
    color: Color
) {
    val mainStroke = (radius * 0.17f).coerceAtLeast(1.2.dp.toPx())
    val branchStroke = (radius * 0.13f).coerceAtLeast(1.0.dp.toPx())
    val armStep = (PI / 3.0).toFloat()
    val halfStep = armStep * 0.5f
    val branchAngle = (PI / 3.4).toFloat()

    for (i in 0 until 6) {
        val a = rotationRad + i * armStep
        val ca = cos(a)
        val sa = sin(a)

        val tip = Offset(center.x + ca * radius, center.y + sa * radius)
        drawLine(color = color, start = center, end = tip, strokeWidth = mainStroke, cap = StrokeCap.Round)

        val chevOrigin = Offset(center.x + ca * radius * 0.58f, center.y + sa * radius * 0.58f)
        drawBranchPair(chevOrigin, a, branchAngle, radius * 0.28f, branchStroke, color)

        // Punta secondaria sfalsata
        val sa2 = a + halfStep
        val secTip = Offset(center.x + cos(sa2) * radius * 0.42f, center.y + sin(sa2) * radius * 0.42f)
        drawLine(color = color, start = center, end = secTip, strokeWidth = branchStroke, cap = StrokeCap.Round)
    }
    drawCircle(color = color, radius = (radius * 0.14f).coerceAtLeast(1.0.dp.toPx()), center = center)
}

/** Fiocco morbido piumato a 6 braccia spesse, molto leggibile anche a piccole dimensioni. */
private fun DrawScope.drawFeatherSnowflake(
    center: Offset,
    radius: Float,
    rotationRad: Float,
    color: Color
) {
    val stroke = (radius * 0.28f).coerceAtLeast(1.4.dp.toPx())
    val armStep = (PI / 3.0).toFloat()
    for (i in 0 until 6) {
        val a = rotationRad + i * armStep
        val end = Offset(center.x + cos(a) * radius * 0.88f, center.y + sin(a) * radius * 0.88f)
        drawLine(color = color, start = center, end = end, strokeWidth = stroke, cap = StrokeCap.Round)
    }
    drawCircle(color = color, radius = radius * 0.28f, center = center)
}

private fun DrawScope.drawBranchPair(
    origin: Offset,
    armAngle: Float,
    branchAngle: Float,
    length: Float,
    strokeWidth: Float,
    color: Color
) {
    val leftAngle = armAngle - branchAngle
    val rightAngle = armAngle + branchAngle
    drawLine(
        color = color,
        start = origin,
        end = Offset(origin.x + cos(leftAngle) * length, origin.y + sin(leftAngle) * length),
        strokeWidth = strokeWidth,
        cap = StrokeCap.Round
    )
    drawLine(
        color = color,
        start = origin,
        end = Offset(origin.x + cos(rightAngle) * length, origin.y + sin(rightAngle) * length),
        strokeWidth = strokeWidth,
        cap = StrokeCap.Round
    )
}

private val GarlandBulbColors = listOf(
    ChristmasPalette.FairyGold,
    ChristmasPalette.FairyRed,
    ChristmasPalette.FairyGreen
)

/**
 * Ghirlanda luminosa di luci natalizie lungo il bordo superiore del pannello Home.
 * Sincronizzata con [ChristmasClock] così non riparte da zero tornando nella Home.
 */
@Composable
fun ChristmasGarlandDecoration(modifier: Modifier = Modifier) {
    val staticMode = AppTheme.reduceMotion

    Spacer(
        modifier = modifier
            .fillMaxWidth()
            .height(26.dp)
            .drawWithCache {
                val w = size.width
                val h = size.height
                val segments = 3
                val sag = h * 0.58f
                val topY = h * 0.16f
                val wireStroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                val wireColor = ChristmasPalette.WireColor.copy(alpha = 0.85f)
                val haloRadius = 7.5.dp.toPx()
                val bulbRadius = 3.2.dp.toPx()
                val socketRadius = 1.4.dp.toPx()
                val bulbDrop = 3.dp.toPx()

                val wirePath = Path().apply {
                    if (w > 0f && h > 0f) {
                        moveTo(0f, topY)
                        val segW = w / segments
                        for (i in 0 until segments) {
                            val startX = i * segW
                            quadraticTo(
                                startX + segW * 0.5f, sag,
                                startX + segW, topY
                            )
                        }
                    }
                }
                val bulbs = 12
                val bulbSockets = Array(bulbs - 1) { idx ->
                    val i = idx + 1
                    val frac = i.toFloat() / bulbs.toFloat()
                    val x = w * frac
                    val localT = (frac * segments) % 1f
                    val y = topY + (sag - topY) * (2f * localT * (1f - localT)) * 1.15f
                    Offset(x, y)
                }

                onDrawBehind {
                    if (w <= 0f || h <= 0f) return@onDrawBehind
                    val t = if (staticMode) 0f else ChristmasClock.timeSeconds.floatValue
                    drawPath(path = wirePath, color = wireColor, style = wireStroke)
                    for (idx in bulbSockets.indices) {
                        val i = idx + 1
                        val socket = bulbSockets[idx]
                        val bulbCenter = Offset(socket.x, socket.y + bulbDrop)
                        val bulbColor = GarlandBulbColors[i % GarlandBulbColors.size]
                        val pulse = if (staticMode) 0.85f else 0.62f + 0.38f * (0.5f + 0.5f * sin(t * 2.1f + i * 1.3f))
                        drawCircle(
                            color = bulbColor.copy(alpha = 0.28f * pulse),
                            radius = haloRadius,
                            center = bulbCenter
                        )
                        drawCircle(
                            color = bulbColor.copy(alpha = 0.95f),
                            radius = bulbRadius,
                            center = bulbCenter
                        )
                        drawCircle(
                            color = ChristmasPalette.WireColor,
                            radius = socketRadius,
                            center = socket
                        )
                    }
                }
            }
    )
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
