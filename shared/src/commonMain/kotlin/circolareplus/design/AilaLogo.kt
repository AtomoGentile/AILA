package circolareplus.design

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Il marchio AILA disegnato a vettori: **AI + AULA**.
 *
 * In alto la scintilla, cioè l'AI, messa dove in classe sta la cattedra. Sotto ci sono due file di
 * banchi collegati come i nodi di una rete neurale: si legge sia come aula vista dall'alto sia come
 * rete. Ha preso il posto della vecchia "A" con il pallino, che non diceva niente di cosa fa l'app.
 *
 * **Due varianti.** Sotto [SmallMarkThreshold] la rete completa diventa un grumo di puntini (a 24dp
 * nell'intestazione delle schermate era illeggibile), quindi si passa alla variante piccola: la
 * scintilla e una sola fila di banchi, più grandi. Il cambio è automatico in base alla misura.
 *
 * **Una sola geometria.** Le stesse proporzioni, nel riquadro unitario 0..1, sono in
 * `design/logo/genera_icone.py`, che genera l'icona Android (adattiva e monocromatica), le icone iOS,
 * il logo della schermata di avvio e `aila_logo.png`. Se cambi i numeri qui, cambiali anche lì.
 *
 * **Perché non si usa il PNG.** `aila_logo.png` è un'immagine senza canale alpha: si porta dietro
 * il proprio fondo blu notte e a 24dp si impasta. Il segno vettoriale è nitido a ogni misura e ha lo
 * sfondo trasparente.
 */

/** Proporzioni del marchio nel riquadro unitario (0..1). */
private class AilaMarkGeometry(
    val sparkX: Float,
    val sparkY: Float,
    val sparkRx: Float,
    val sparkRy: Float,
    val halo: Float,
    /** Per ogni fila di banchi: y del centro e opacità. */
    val rows: List<Pair<Float, Float>>,
    val deskXs: List<Float>,
    val deskW: Float,
    val deskH: Float,
    val deskR: Float,
    val lineW: Float,
    val lineAlpha: Float
)

private val FullMark = AilaMarkGeometry(
    sparkX = 0.5f, sparkY = 0.1515f, sparkRx = 0.1212f, sparkRy = 0.1515f, halo = 0.2576f,
    rows = listOf(0.5455f to 1f, 0.9091f to 0.78f),
    deskXs = listOf(0.1818f, 0.5f, 0.8182f), deskW = 0.2424f, deskH = 0.1818f, deskR = 0.0606f,
    lineW = 0.0273f, lineAlpha = 0.42f
)

private val SmallMark = AilaMarkGeometry(
    sparkX = 0.5f, sparkY = 0.2f, sparkRx = 0.14f, sparkRy = 0.19f, halo = 0.30f,
    rows = listOf(0.78f to 1f),
    deskXs = listOf(0.17f, 0.5f, 0.83f), deskW = 0.26f, deskH = 0.2f, deskR = 0.065f,
    lineW = 0.04f, lineAlpha = 0.5f
)

/** Sotto questa misura del segno si usa la variante piccola. */
val SmallMarkThreshold: Dp = 32.dp

private val MarkDeskStart = Color(0xFF6FA8FF)
private val MarkDeskEnd = Color(0xFFA78BFA)
private val MarkLine = Color(0xFFB4C6FF)
private val MarkSparkBottom = Color(0xFFDCE5FF)
private val MarkHalo = Color(0xFFC9B8FF)

/** Scintilla a quattro punte: quattro bezier quadratiche con i fianchi rientranti. */
private fun markSparklePath(cx: Float, cy: Float, rx: Float, ry: Float): Path = Path().apply {
    val ix = rx * 0.17f
    val iy = ry * 0.17f
    moveTo(cx, cy - ry)
    quadraticBezierTo(cx + ix, cy - iy, cx + rx, cy)
    quadraticBezierTo(cx + ix, cy + iy, cx, cy + ry)
    quadraticBezierTo(cx - ix, cy + iy, cx - rx, cy)
    quadraticBezierTo(cx - ix, cy - iy, cx, cy - ry)
    close()
}

/**
 * Solo il segno, senza riquadro: sfondo trasparente, si appoggia su qualunque superficie.
 * Usato dentro [AilaLogoTile] e da solo dove serve il marchio in linea con del testo.
 *
 * @param brush riempimento dei banchi. Se `null` è il gradiente del brand, blu in basso a sinistra
 *   e viola in alto a destra; su fondi colorati si passa un `SolidColor(...)`.
 * @param simplified variante piccola (scintilla + una fila di banchi). Di default si attiva da sola
 *   sotto [SmallMarkThreshold].
 */
@Composable
fun AilaGlyph(
    size: Dp = 24.dp,
    modifier: Modifier = Modifier,
    brush: Brush? = null,
    sparkleColor: Color = Color.White,
    simplified: Boolean = size < SmallMarkThreshold
) {
    val g = if (simplified) SmallMark else FullMark
    Spacer(
        modifier = modifier
            .size(size)
            .drawWithCache {
                val s = this.size.width
                val deskBrush = brush ?: Brush.linearGradient(
                    listOf(MarkDeskStart, MarkDeskEnd),
                    start = Offset(0f, s),
                    end = Offset(s, 0f)
                )
                val lineColor = MarkLine.copy(alpha = g.lineAlpha)
                val lineStroke = g.lineW * s
                val spark = Offset(g.sparkX * s, g.sparkY * s)
                val rows = g.rows.map { (y, alpha) ->
                    g.deskXs.map { x -> Offset(x * s, y * s) } to alpha
                }
                val levels = listOf(listOf(spark)) + rows.map { it.first }
                val lines = buildList {
                    for (i in 0 until levels.size - 1) {
                        for (a in levels[i]) for (b in levels[i + 1]) {
                            add(a to b)
                        }
                    }
                }
                val deskW = g.deskW * s
                val deskH = g.deskH * s
                val deskSize = Size(deskW, deskH)
                val deskCorner = CornerRadius(g.deskR * s)
                val haloR = g.halo * s
                val haloTopLeft = Offset(spark.x - haloR, spark.y - haloR)
                val haloSize = Size(haloR * 2f, haloR * 2f)
                val haloBrush = Brush.radialGradient(
                    listOf(MarkHalo.copy(alpha = 0.55f), MarkHalo.copy(alpha = 0f)),
                    center = spark,
                    radius = haloR.coerceAtLeast(1f)
                )
                val sparkRx = g.sparkRx * s
                val sparkRy = g.sparkRy * s
                val sparklePath = markSparklePath(spark.x, spark.y, sparkRx, sparkRy)
                val sparkBrush = Brush.verticalGradient(
                    listOf(sparkleColor, MarkSparkBottom),
                    startY = spark.y - sparkRy,
                    endY = spark.y + sparkRy
                )
                onDrawBehind {
                    for ((a, b) in lines) {
                        drawLine(
                            color = lineColor,
                            start = a,
                            end = b,
                            strokeWidth = lineStroke,
                            cap = StrokeCap.Round
                        )
                    }
                    for ((centers, alpha) in rows) {
                        for (c in centers) {
                            drawRoundRect(
                                brush = deskBrush,
                                topLeft = Offset(c.x - deskW / 2f, c.y - deskH / 2f),
                                size = deskSize,
                                cornerRadius = deskCorner,
                                alpha = alpha
                            )
                        }
                    }
                    drawRect(
                        brush = haloBrush,
                        topLeft = haloTopLeft,
                        size = haloSize
                    )
                    drawPath(path = sparklePath, brush = sparkBrush)
                }
            }
    )
}

/** Quanto dura la costruzione animata del segno, in secondi: l'ultima a finire è la scintilla. */
const val AilaMarkBuildSeconds = 1.5f

/**
 * Il segno che si costruisce pezzo per pezzo, come nel video di presentazione: i banchi salgono al
 * loro posto, i collegamenti si tracciano dalla scintilla verso il basso, poi si accendono l'alone
 * e la scintilla, che entra ruotando. Usato all'avvio dell'app (vedi AilaLoadingScreen).
 *
 * [elapsed] sono i secondi dall'inizio della costruzione. Viene letto solo dentro il disegno:
 * mentre il tempo avanza il Canvas si ridisegna senza ricomporre. Da [AilaMarkBuildSeconds] in poi
 * il segno è identico a quello fermo di [AilaGlyph].
 */
@Composable
fun AilaGlyphBuilding(
    size: Dp,
    elapsed: () -> Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        drawAilaMark(FullMark, brush = null, sparkleColor = Color.White, build = elapsed())
    }
}

private fun easeOutCubic(p: Float): Float { val q = 1f - p; return 1f - q * q * q }
private fun easeInOutCubic(p: Float): Float =
    if (p < 0.5f) 4f * p * p * p else { val q = -2f * p + 2f; 1f - q * q * q / 2f }
/** Supera di poco l'arrivo e torna indietro: dà il piccolo "rimbalzo" ai banchi e alla scintilla. */
private fun easeOutBack(p: Float): Float { val q = p - 1f; return 1f + 2.70158f * q * q * q + 1.70158f * q * q }

/**
 * Disegna il segno. Con [build] `null` è fermo e completo; con un numero di secondi disegna lo
 * stato della costruzione animata in quell'istante (i tempi sono quelli del video).
 */
private fun DrawScope.drawAilaMark(g: AilaMarkGeometry, brush: Brush?, sparkleColor: Color, build: Float?) {
    val s = this.size.width
    fun px(u: Float) = u * s
    fun phase(start: Float, duration: Float): Float =
        if (build == null) 1f else ((build - start) / duration).coerceIn(0f, 1f)
    val deskBrush = brush ?: Brush.linearGradient(
        listOf(MarkDeskStart, MarkDeskEnd),
        start = Offset(0f, s),
        end = Offset(s, 0f)
    )
    val spark = Offset(px(g.sparkX), px(g.sparkY))
    val rows = g.rows.map { (y, _) -> g.deskXs.map { x -> Offset(px(x), px(y)) } }

    // 1. I collegamenti: dalla scintilla alla prima fila, poi da ogni banco a tutti quelli
    //    della fila successiva. Stanno sotto ai banchi, che ne coprono le estremità.
    //    Nella costruzione ognuno si traccia dal capo alto verso il basso, uno dopo l'altro.
    val lineColor = MarkLine.copy(alpha = g.lineAlpha)
    val levels = listOf(listOf(spark)) + rows
    var lineIndex = 0
    for (i in 0 until levels.size - 1) {
        for (a in levels[i]) for (b in levels[i + 1]) {
            val p = easeInOutCubic(phase(0.3f + lineIndex * 0.03f, 0.5f))
            lineIndex++
            if (p <= 0f) continue
            drawLine(
                color = lineColor,
                start = a,
                end = Offset(a.x + (b.x - a.x) * p, a.y + (b.y - a.y) * p),
                strokeWidth = px(g.lineW),
                cap = StrokeCap.Round
            )
        }
    }

    // 2. I banchi: le file più lontane dalla cattedra sfumano un poco. Nella costruzione salgono
    //    dal basso crescendo, uno alla volta, con un piccolo rimbalzo.
    val deskW = px(g.deskW)
    val deskH = px(g.deskH)
    val deskSize = Size(deskW, deskH)
    val deskCorner = CornerRadius(px(g.deskR))
    var deskIndex = 0
    g.rows.forEachIndexed { r, (_, alpha) ->
        for (c in rows[r]) {
            val p = easeOutBack(phase(deskIndex * 0.06f, 0.55f))
            deskIndex++
            if (p <= 0f) continue
            val grow = 0.3f + 0.7f * p
            withTransform({
                translate(top = (1f - p) * px(0.18f))
                scale(grow, grow, pivot = c)
            }) {
                drawRoundRect(
                    brush = deskBrush,
                    topLeft = Offset(c.x - deskW / 2f, c.y - deskH / 2f),
                    size = deskSize,
                    cornerRadius = deskCorner,
                    alpha = alpha * (p * 1.5f).coerceIn(0f, 1f)
                )
            }
        }
    }

    // 3. L'alone e la scintilla.
    val haloIn = easeOutCubic(phase(0.65f, 0.9f))
    if (haloIn > 0f) {
        val haloR = px(g.halo) * (0.2f + 0.8f * haloIn)
        drawRect(
            brush = Brush.radialGradient(
                listOf(MarkHalo.copy(alpha = 0.55f * haloIn), MarkHalo.copy(alpha = 0f)),
                center = spark,
                radius = haloR
            ),
            topLeft = Offset(spark.x - haloR, spark.y - haloR),
            size = Size(haloR * 2f, haloR * 2f)
        )
    }
    val sparkIn = easeOutBack(phase(0.75f, 0.75f))
    if (sparkIn > 0f) {
        withTransform({
            rotate(degrees = (1f - sparkIn) * -120f, pivot = spark)
            scale(sparkIn, sparkIn, pivot = spark)
        }) {
            drawPath(
                path = markSparklePath(spark.x, spark.y, px(g.sparkRx), px(g.sparkRy)),
                brush = Brush.verticalGradient(
                    listOf(sparkleColor, MarkSparkBottom),
                    startY = spark.y - px(g.sparkRy),
                    endY = spark.y + px(g.sparkRy)
                ),
                alpha = (sparkIn * 2f).coerceIn(0f, 1f)
            )
        }
    }
}

/**
 * I colori del marchio AILA Assistant, nell'ordine in cui si susseguono sulle quattro barre:
 * viola, blu, blu, verde acqua (#8B5CF6, #3B82F6, #14B8A6 della palette di brand).
 *
 * Non passano da [AppTheme] di proposito: un marchio che cambia colore col tema non e' piu' un
 * marchio. Dove il fondo non lo permette (badge minuscoli, superfici gia' colorate, header con
 * sfumatura) si passa un `SolidColor` al parametro `brush`, che e' la versione monocromatica
 * prevista dalle linee guida del logo.
 */
val AilaAssistantViolet get() = if (AppTheme.isNothing) AppTheme.TextDark else Color(0xFF8B5CF6)
val AilaAssistantBlue get() = if (AppTheme.isNothing) AppTheme.TextDark else Color(0xFF3B82F6)
val AilaAssistantTeal get() = if (AppTheme.isNothing) AppTheme.TextDark else Color(0xFF14B8A6)

private val AilaAssistantGradientBrush = Brush.linearGradient(
    listOf(Color(0xFF8B5CF6), Color(0xFF3B82F6), Color(0xFF3B82F6), Color(0xFF14B8A6))
)

val AilaAssistantBrush: Brush
    get() = if (AppTheme.isNothing) androidx.compose.ui.graphics.SolidColor(AppTheme.PrimaryBlue)
    else AilaAssistantGradientBrush

/** Altezze delle quattro barre in frazione del lato: e' questa sequenza a fare l'onda. */
private val AssistantBarHeights = floatArrayOf(0.50f, 0.92f, 0.34f, 0.64f)

/**
 * Marchio "AILA Assistant": l'onda vocale a quattro barre, ridisegnata a vettori dal logo di
 * brand (il foglio "AILA Assistant — sempre al tuo fianco").
 *
 * **Perche' non e' piu' la "A" con l'avatar.** L'assistente ha un marchio suo, distinto dal segno
 * dell'app: quattro barre arrotondate di altezza diversa, un'onda vocale stilizzata che dice
 * "ti ascolta e ti risponde" invece di ripetere il logo dell'app con un pallino sopra. Serve
 * proprio a distinguere a colpo d'occhio "questo l'ha fatto AILA Assistant" da "questa e' AILA".
 *
 * Come [AilaGlyph] e' geometria e non un'immagine: nitido a ogni misura, fondo trasparente.
 * Ogni barra e' una linea con i capi arrotondati, che da' esattamente la stessa pillola del logo originale.
 *
 * @param brush il riempimento delle barre. Il default e' [AilaAssistantBrush] (la variante a
 *   colori); su fondi colorati si passa `SolidColor(...)` per la monocromatica.
 */
@Composable
fun AilaAssistantMark(
    size: Dp = 24.dp,
    modifier: Modifier = Modifier,
    brush: Brush = AilaAssistantBrush
) {
    Canvas(modifier = modifier.size(size)) {
        drawAssistantBars(brush) { index -> AssistantBarHeights[index] }
    }
}

/**
 * Le quattro barre del marchio, con l'altezza di ciascuna (in frazione del lato) data da
 * [heightOf]. Una sola geometria per il marchio fermo e per l'onda animata, cosi' a riposo
 * [AilaAssistantWave] e' identica ad [AilaAssistantMark].
 */
private fun DrawScope.drawAssistantBars(brush: Brush, alpha: Float = 1f, heightOf: (Int) -> Float) {
    val w = size.width
    val h = size.height
    val barWidth = w * 0.15f
    val gap = w * 0.093f
    val bars = AssistantBarHeights.size
    // Il gruppo di barre sta al centro del riquadro: quello che resta diventa margine ai lati,
    // cosi' il marchio resta centrato qualunque sia la misura richiesta.
    val firstCenter = (w - (bars * barWidth + (bars - 1) * gap)) / 2f + barWidth / 2f
    val cy = h * 0.5f

    for (index in 0 until bars) {
        val cx = firstCenter + index * (barWidth + gap)
        // La linea e' piu' corta della barra di mezzo spessore per capo: con StrokeCap.Round
        // sono i capi tondi a completare l'altezza voluta. Mai negativa: una barra "a zero" e'
        // un puntino, non sparisce.
        val half = ((h * heightOf(index) - barWidth) / 2f).coerceAtLeast(0f)
        drawLine(
            brush = brush,
            start = Offset(cx, cy - half),
            end = Offset(cx, cy + half),
            strokeWidth = barWidth,
            cap = StrokeCap.Round,
            alpha = alpha
        )
    }
}

/** Periodo dell'onda mentre AILA Assistant lavora: lento abbastanza da non sembrare un allarme. */
private const val WAVE_PERIOD_MS = 1100L

/**
 * Il marchio di AILA Assistant che "parla": mentre [active] le barre salgono e scendono come
 * l'onda di una voce, e quando [active] torna falso l'onda si calma con una molla e si posa sulle
 * altezze del marchio fermo. Prende il posto dei tre puntini (Glass) e della forma che cambia
 * (Material) nell'attesa della risposta: il segno dell'assistente diventa anche il suo stato.
 *
 * L'onda segue l'orologio dei fotogrammi, che e' lo stesso per tutta l'app: l'indicatore di attesa
 * e l'icona della risposta che lo sostituisce sono due elementi diversi della lista, ma l'onda
 * prosegue dall'uno all'altro senza ripartire da capo.
 *
 * Tutto si legge nel disegno ([Canvas]), quindi l'animazione non ricompone niente.
 *
 * Con "Riduci movimento" le barre restano ferme alle altezze del marchio e, solo mentre
 * l'assistente lavora, pulsano piano in opacita'.
 *
 * @param intro all'ingresso le barre si alzano una dopo l'altra (schermata di benvenuto).
 */
@Composable
fun AilaAssistantWave(
    active: Boolean,
    size: Dp = 24.dp,
    modifier: Modifier = Modifier,
    brush: Brush = AilaAssistantBrush,
    intro: Boolean = false
) {
    val reduceMotion = AppTheme.reduceMotion
    // 1 = onda piena, 0 = marchio fermo. Se nasce gia' attiva parte dall'onda, senza rincorsa.
    val activity = remember { Animatable(if (active) 1f else 0f) }
    val clock = remember { mutableLongStateOf(0L) }
    LaunchedEffect(active) {
        if (!active && activity.value == 0f) return@LaunchedEffect
        // Modulo un multiplo del periodo: il conto resta piccolo (precisione dei float) e l'onda
        // non fa salti quando il modulo riparte.
        val ticker = launch {
            while (true) withFrameMillis { clock.longValue = it % (WAVE_PERIOD_MS * 1000L) }
        }
        // Si accende con la molla della navigazione (niente rimbalzo), si posa con quella "viva":
        // le barre oltrepassano di poco le altezze del marchio e ci tornano, come un respiro finale.
        activity.animateTo(
            if (active) 1f else 0f,
            if (active) ailaNavigationSpring() else ailaSpatialSpring()
        )
        if (!active) ticker.cancel()
    }

    val doIntro = intro && !reduceMotion
    val rises = remember { List(AssistantBarHeights.size) { Animatable(if (doIntro) 0f else 1f) } }
    if (doIntro) {
        LaunchedEffect(Unit) {
            rises.forEachIndexed { index, rise ->
                launch {
                    delay(90L + index * 70L)
                    rise.animateTo(1f, ailaSpatialSpring())
                }
            }
        }
    }

    Canvas(modifier = modifier.size(size)) {
        val act = activity.value
        val phase = clock.longValue.toFloat() / WAVE_PERIOD_MS * 2f * PI.toFloat()
        if (reduceMotion) {
            val pulse = 0.5f + 0.5f * cos(phase * 0.6f)
            drawAssistantBars(brush, alpha = 1f - act.coerceIn(0f, 1f) * 0.55f * pulse) { index ->
                AssistantBarHeights[index] * rises[index].value
            }
        } else {
            drawAssistantBars(brush) { index ->
                // Due sinusoidi sfasate per barra: con una sola l'onda sembrava un metronomo.
                val wave = 0.5f + 0.5f * (0.7f * sin(phase + index * 1.25f) + 0.3f * sin(2.1f * phase + index * 2.6f))
                val target = 0.26f + 0.68f * wave
                val rest = AssistantBarHeights[index]
                (rest + (target - rest) * act) * rises[index].value
            }
        }
    }
}

private val LogoTileGradient = Brush.linearGradient(
    listOf(
        Color(0xFF16204A),
        Color(0xFF1E2E6B),
        Color(0xFF3B2E86)
    )
)

private val LogoTileHighlight = Brush.radialGradient(
    colors = listOf(Color(0x33FFFFFF), Color(0x00FFFFFF)),
    center = Offset(0f, 0f),
    radius = 220f
)

private val LogoTileShape = RoundedCornerShape(percent = 27)

/**
 * Il marchio dentro il riquadro ad angoli tondi, cioè l'aspetto dell'icona dell'app.
 *
 * @param glow alone morbido dietro al riquadro: si usa dove il marchio è protagonista
 *   (caricamento, login), non nelle intestazioni, dove distrarrebbe.
 */
@Composable
fun AilaLogoTile(
    size: Dp = 56.dp,
    modifier: Modifier = Modifier,
    glow: Boolean = false
) {
    val tile: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .size(size)
                .clip(LogoTileShape)
                .background(LogoTileGradient),
            contentAlignment = Alignment.Center
        ) {
            // Riflesso in alto a sinistra: dà volume al riquadro, come nell'icona vera.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(LogoTileHighlight)
            )
            // Il marchio completo (due file di banchi) appena il riquadro e' abbastanza grande:
            // la soglia automatica guardava la misura del segno (62% del riquadro), quindi anche
            // un logo da 48dp usciva nella variante ridotta, che sembrava "tagliata".
            AilaGlyph(size = size * 0.62f, simplified = size < 40.dp)
        }
    }

    if (!glow) {
        Box(modifier = modifier) { tile() }
        return
    }

    val primary = AppTheme.PrimaryBlue
    val secondary = AppTheme.SecondaryIndigo
    val glowBrush = remember(primary, secondary) {
        Brush.radialGradient(
            listOf(
                primary.copy(alpha = 0.22f),
                secondary.copy(alpha = 0.10f),
                Color(0x00000000)
            )
        )
    }

    Box(modifier = modifier.size(size * 1.9f), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(size * 1.9f)
                .clip(CircleShape)
                .background(glowBrush)
        )
        tile()
    }
}
