package circolareplus.design

import kotlinx.coroutines.launch
import androidx.compose.ui.node.invalidateDraw

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Shapes
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import circolareplus.generated.resources.Res
import circolareplus.generated.resources.aila_dot
import org.jetbrains.compose.resources.Font
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.fillMaxSize

/**
 * Tema Material 3 dell'app.
 *
 * Perché serviva: finora l'app non impostava nessuno schema di colori, quindi tutti i componenti
 * standard di Material (interruttori, slider, campi di testo, indicatori di caricamento, pulsanti
 * dei dialoghi) uscivano nel **viola di default di Material 3** — si vede negli screenshot:
 * l'interruttore delle notifiche e lo slider dei pesi della mappa posti erano viola, mentre tutto
 * il resto dell'app è blu AILA. Le schermate erano state colorate a mano una per una, ma i
 * componenti di sistema no, perché il loro colore non lo decide la schermata: lo decide il tema.
 *
 * Da qui in avanti si imposta una volta sola qui e vale ovunque.
 */
internal fun ailaColorScheme() = if (AppTheme.isNothing) {
    val dark = AppTheme.isDarkMode
    val ink = AppTheme.TextDark
    val paper = AppTheme.BackgroundLight
    val panel = AppTheme.SurfaceWhite
    val neutral = AppTheme.TrackFill
    val base = if (dark) darkColorScheme() else lightColorScheme()
    base.copy(
        primary = ink, onPrimary = paper, primaryContainer = neutral, onPrimaryContainer = ink,
        inversePrimary = paper, secondary = ink, onSecondary = paper,
        secondaryContainer = neutral, onSecondaryContainer = ink,
        tertiary = ink, onTertiary = paper, tertiaryContainer = neutral, onTertiaryContainer = ink,
        background = paper, onBackground = ink, surface = panel, onSurface = ink,
        surfaceVariant = neutral, onSurfaceVariant = AppTheme.TextMuted,
        surfaceTint = Color.Transparent, outline = AppTheme.FieldOutline, outlineVariant = AppTheme.Hairline,
        inverseSurface = ink, inverseOnSurface = paper,
        surfaceDim = paper, surfaceBright = panel, surfaceContainerLowest = paper,
        surfaceContainerLow = panel, surfaceContainer = panel,
        surfaceContainerHigh = neutral, surfaceContainerHighest = neutral,
        error = AppTheme.PrimaryBlue, onError = if (dark) Color.Black else Color.White,
        errorContainer = AppTheme.TintRed, onErrorContainer = AppTheme.TintRedInk,
        scrim = Color.Black
    )
} else if (AppTheme.isDarkMode) darkColorScheme(
    primary = AppTheme.PrimaryBlue,
    onPrimary = AppTheme.OnPrimaryButton,
    primaryContainer = AppTheme.TintBlue,
    onPrimaryContainer = AppTheme.TintBlueInk,
    secondary = AppTheme.SecondaryIndigo,
    onSecondary = contrastingAccentInk(AppTheme.SecondaryIndigo),
    secondaryContainer = AppTheme.SecondaryContainer,
    onSecondaryContainer = AppTheme.OnSecondaryContainer,
    tertiary = AppTheme.AccentCyan,
    onTertiary = contrastingAccentInk(AppTheme.AccentCyan),
    tertiaryContainer = AppTheme.TertiaryContainer,
    onTertiaryContainer = AppTheme.OnTertiaryContainer,
    background = AppTheme.BackgroundLight,
    onBackground = AppTheme.TextDark,
    surface = AppTheme.SurfaceWhite,
    onSurface = AppTheme.TextDark,
    surfaceVariant = AppTheme.TintSlate,
    onSurfaceVariant = AppTheme.TextMuted,
    outline = AppTheme.FieldOutline,
    outlineVariant = AppTheme.FieldOutline,
    error = AppTheme.TintRedInk,
    onError = Color.White,
    errorContainer = AppTheme.TintRed,
    onErrorContainer = AppTheme.TintRedInk,
    surfaceTint = Color.Transparent
) else lightColorScheme(
    primary = AppTheme.PrimaryBlue,
    onPrimary = AppTheme.OnPrimaryButton,
    primaryContainer = AppTheme.TintBlue,
    onPrimaryContainer = AppTheme.TintBlueInk,

    secondary = AppTheme.SecondaryIndigo,
    onSecondary = contrastingAccentInk(AppTheme.SecondaryIndigo),
    secondaryContainer = AppTheme.SecondaryContainer,
    onSecondaryContainer = AppTheme.OnSecondaryContainer,

    tertiary = AppTheme.AccentCyan,
    onTertiary = contrastingAccentInk(AppTheme.AccentCyan),
    tertiaryContainer = AppTheme.TertiaryContainer,
    onTertiaryContainer = AppTheme.OnTertiaryContainer,

    background = AppTheme.BackgroundLight,
    onBackground = AppTheme.TextDark,
    surface = AppTheme.SurfaceWhite,
    onSurface = AppTheme.TextDark,
    surfaceVariant = AppTheme.TintSlate,
    onSurfaceVariant = AppTheme.TextMuted,

    outline = AppTheme.FieldOutline,
    outlineVariant = AppTheme.FieldOutline,

    error = AppTheme.TintRedInk,
    onError = Color.White,
    errorContainer = AppTheme.TintRed,
    onErrorContainer = AppTheme.TintRedInk,

    // Material tinge di blu le superfici in base all'elevazione. Le card AILA sono bianche con
    // un'ombra morbida, non bianche-azzurrate: qui l'effetto viene disattivato.
    surfaceTint = Color.Transparent
)

private fun ailaShapes() = Shapes(
    extraSmall = RoundedCornerShape(if(AppTheme.isNothing) 16.dp else 8.dp),
    small = RoundedCornerShape(AppTheme.SmallElementRadius),
    medium = RoundedCornerShape(AppTheme.ButtonCornerRadius),
    large = RoundedCornerShape(AppTheme.CardCornerRadius),
    extraLarge = RoundedCornerShape(AppTheme.CardCornerRadius + 8.dp)
)

/**
 * Scala tipografica di AILA.
 *
 * Perché serviva: ogni schermata scriveva `fontSize = N.sp` a mano (349 volte, 21 misure diverse)
 * e nessuna leggeva `MaterialTheme.typography`. In più, senza una scala propria, ogni `Text`
 * ereditava `bodyLarge` di Material: interlinea di 24sp anche sotto un testo da 11sp (righe più
 * alte del necessario e diverse da schermata a schermata) e spaziatura fra le lettere di 0.5sp,
 * tipica di Android ma estranea alla scala di iOS da cui vengono le misure.
 *
 * Le misure seguono iOS (28/20/17/15/13/12/11), che è quella già usata dai componenti condivisi.
 * Ogni misura ha due pesi: normale per il testo ("body") e grassetto per titoli ed etichette
 * ("title"/"label"). Interlinea fra 1,2 e 1,5 volte la misura: mai sotto, perché con la scala dei
 * caratteri di sistema le lettere con accenti e discendenti verrebbero tagliate.
 *
 * Tutte le misure sono in sp, quindi crescono con la dimensione del testo scelta nel sistema.
 */
private val AilaLineHeightStyle = LineHeightStyle(
    // Come la scala di default di Material: il testo resta centrato nella riga e lo spazio in più
    // non viene tolto sopra la prima riga, così il testo resta allineato com'era dentro chip,
    // pulsanti e righe.
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.None
)

private fun ailaTextStyle(size: Int, lineHeight: Int, weight: FontWeight) = TextStyle(
    fontFamily = FontFamily.Default,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    fontWeight = weight,
    letterSpacing = 0.sp,
    lineHeightStyle = AilaLineHeightStyle
)

private fun ailaTypography(): Typography {
    if (AppTheme.isNothing) return Typography(
        displayLarge = ailaTextStyle(56, 64, FontWeight.Normal),
        displayMedium = ailaTextStyle(44, 52, FontWeight.Normal),
        displaySmall = ailaTextStyle(34, 42, FontWeight.Normal),
        headlineLarge = ailaTextStyle(32, 40, FontWeight.Normal),
        headlineMedium = ailaTextStyle(28, 36, FontWeight.Normal),
        headlineSmall = ailaTextStyle(24, 32, FontWeight.Medium),
        titleLarge = ailaTextStyle(22, 30, FontWeight.Medium),
        titleMedium = ailaTextStyle(17, 24, FontWeight.Medium),
        titleSmall = ailaTextStyle(15, 22, FontWeight.Medium),
        bodyLarge = ailaTextStyle(15, 23, FontWeight.Normal),
        bodyMedium = ailaTextStyle(14, 21, FontWeight.Normal),
        bodySmall = ailaTextStyle(12, 18, FontWeight.Normal),
        labelLarge = ailaTextStyle(13, 19, FontWeight.Normal).copy(fontFamily = FontFamily.Monospace, letterSpacing = .2.sp),
        labelMedium = ailaTextStyle(12, 17, FontWeight.Medium).copy(fontFamily = FontFamily.Monospace),
        labelSmall = ailaTextStyle(11, 16, FontWeight.Normal).copy(fontFamily = FontFamily.Monospace)
    )
    val dot = FontFamily.Default
    return Typography(
    // Numeri grandi (voti, conteggi, codici): "large title" di iOS.
    displaySmall = ailaTextStyle(34, 41, if (AppTheme.isNothing) FontWeight.Normal else FontWeight.Bold).copy(fontFamily = dot),
    // Titolo della schermata (AilaScreenHeader). In Material/Expressive più sottile e un filo più
    // piccolo, come gli "headline" di Android; in Glass il grassetto del large title di iOS.
    headlineMedium = if (AppTheme.isNothing) ailaTextStyle(30, 36, FontWeight.Normal).copy(fontFamily = dot, letterSpacing = (-0.5).sp)
    else if (AppTheme.isGlass) ailaTextStyle(28, 34, FontWeight.Bold)
    else ailaTextStyle(26, 32, FontWeight.Medium),
    // Titoli di dialoghi, barre di navigazione e numeri medi.
    titleLarge = if(AppTheme.isNothing) ailaTextStyle(24, 30, FontWeight.Normal).copy(fontFamily = dot, letterSpacing = (-0.3).sp) else ailaTextStyle(20, 25, FontWeight.Bold),
    // Titoli di sezione, stati vuoti e d'errore.
    titleMedium = if(AppTheme.isNothing) ailaTextStyle(20, 26, FontWeight.Normal).copy(fontFamily = dot, letterSpacing = (-0.3).sp) else ailaTextStyle(17, 22, FontWeight.Bold),
    // Titolo di una riga o di una card, testo dei pulsanti grandi.
    titleSmall = ailaTextStyle(15, 20, FontWeight.Bold),
    // Testo lungo (messaggi dei dialoghi, circolari): interlinea più comoda per leggere.
    // È anche lo stile di partenza di ogni Text e dei campi di testo.
    bodyLarge = ailaTextStyle(15, 22, FontWeight.Normal),
    // Sottotitoli e descrizioni.
    bodyMedium = ailaTextStyle(13, 18, FontWeight.Normal),
    // Note, date, testo secondario.
    bodySmall = ailaTextStyle(12, 16, FontWeight.Normal),
    // Pulsanti, chip, schede: è lo stile che Material usa da sé per il testo dei pulsanti.
    labelLarge = ailaTextStyle(13, 18, FontWeight.Bold).let { if (AppTheme.isNothing) it.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Normal) else it },
    // Etichette piccole in grassetto (badge, metadati in evidenza).
    labelMedium = if(AppTheme.isNothing) ailaTextStyle(11, 15, FontWeight.Bold).copy(fontFamily = FontFamily.Monospace, letterSpacing = 0.3.sp) else ailaTextStyle(12, 16, FontWeight.Bold),
    // Il minimo leggibile: badge stretti, didascalie. Sotto gli 11sp solo le etichette dei banchi
    // nella mappa posti, dove lo spazio è fisso.
    labelSmall = ailaTextStyle(11, 14, FontWeight.Bold)
)
}

/**
 * Eccezione alla scala: etichette dentro i banchi della mappa posti ("F1C2", "Banco F1C2").
 * Il banco ha una larghezza fissa che dipende da quanti banchi ci sono per fila, quindi qui si
 * resta sotto il minimo di 11sp della scala. È un'eccezione con un nome, invece di `fontSize`
 * sparsi, così se un giorno i banchi si allargano basta cambiarla qui.
 */
val Typography.ailaDeskLabel: TextStyle
    get() = labelSmall.copy(fontSize = 10.sp, lineHeight = 12.sp)

/** Come [ailaDeskLabel], un gradino sotto: numero del posto e pastiglie ("TRIO", "Coppia vietata"). */
val Typography.ailaDeskBadge: TextStyle
    get() = labelSmall.copy(fontSize = 9.sp, lineHeight = 11.sp)

/**
 * Avvolge l'intera app. Va applicato nei punti d'ingresso di piattaforma (MainActivity su
 * Android, MainViewController su iOS) e non dentro le singole schermate, così vale anche per
 * login, caricamento e onboarding.
 */
@Composable
fun AilaTheme(content: @Composable () -> Unit) {
    // "Riduci movimento" del sistema, copiato nello stato globale che leggono le molle e le
    // transizioni di AilaMotion (non sono @Composable). In un SideEffect e non durante la
    // composizione: scrivere uno stato mentre si compone fa ricomporre di nuovo chi l'ha appena
    // letto. Le schermate che partono subito con un'animazione (caricamento) leggono il sistema
    // da sole per non perdere il primo fotogramma.
    val reduceMotion = circolareplus.platform.isReduceMotionEnabled()
    androidx.compose.runtime.SideEffect { AppTheme.reduceMotion = reduceMotion }
    val dark = AppTheme.isDarkMode
    val style = AppTheme.uiStyle
    val accent = AppTheme.accent
    val secondaryAccent = AppTheme.secondaryAccent
    val tertiaryAccent = AppTheme.tertiaryAccent
    val christmas = AppTheme.isChristmas
    val colorScheme = remember(dark, style, accent, secondaryAccent, tertiaryAccent, christmas) { ailaColorScheme() }
    val shapes = remember(dark, style, accent, secondaryAccent, tertiaryAccent, christmas) { ailaShapes() }
    val typography = remember(dark, style, accent, secondaryAccent, tertiaryAccent, christmas) { ailaTypography() }
    MaterialTheme(
        colorScheme = colorScheme,
        shapes = shapes,
        typography = typography
    ) {
        // Liquid Glass: lo sfondo a macchie di colore dietro a tutta l'app (vedi AilaGlass.kt).
        androidx.compose.foundation.layout.Box(
            modifier = androidx.compose.ui.Modifier
                .fillMaxSize()
                .then(if (AppTheme.isGlass) androidx.compose.ui.Modifier.ailaGlassBackdrop() else androidx.compose.ui.Modifier)
        ) {
            val glyph = circolareplus.platform.rememberNothingGlyph(connectLights = AppTheme.isNothing)
            val indication = if (AppTheme.isGlass || AppTheme.isNothing) AilaGlassHighlight
                else androidx.compose.foundation.LocalIndication.current
            androidx.compose.runtime.CompositionLocalProvider(
                circolareplus.platform.LocalNothingGlyph provides glyph,
                androidx.compose.foundation.LocalIndication provides indication
            ) {
                content()
                if (AppTheme.isChristmas) {
                    ChristmasSnowfallOverlay()
                }
            }
        }
    }
}

/**
 * Colori condivisi dei campi di testo: sfondo bianco pieno e bordo appena percettibile, come nel
 * mockup. Senza questo ogni campo usava lo stile di default di Material (bordo grigio scuro,
 * sfondo trasparente), che stonava con le card intorno.
 */
@Composable
fun ailaFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = AppTheme.FieldSurface,
    unfocusedContainerColor = AppTheme.FieldSurface,
    disabledContainerColor = AppTheme.TintSlate,
    focusedBorderColor = AppTheme.PrimaryBlue,
    unfocusedBorderColor = AppTheme.FieldOutline,
    focusedLabelColor = AppTheme.PrimaryBlue,
    unfocusedLabelColor = AppTheme.TextMuted,
    cursorColor = AppTheme.PrimaryBlue,
    focusedPlaceholderColor = AppTheme.TextFaint,
    unfocusedPlaceholderColor = AppTheme.TextFaint
)

/**
 * Liquid Glass: al tocco niente "onda" di Material (il ripple che si allarga dal dito, tipico di
 * Android), ma l'evidenziazione di iOS: un velo che si accende subito alla pressione e si spegne
 * con calma al rilascio. Vale per tutti i `clickable` che usano l'indicazione di default (righe
 * degli eventi, liste, card).
 */
internal object AilaGlassHighlight : androidx.compose.foundation.IndicationNodeFactory {
    override fun create(
        interactionSource: androidx.compose.foundation.interaction.InteractionSource
    ): androidx.compose.ui.node.DelegatableNode = GlassHighlightNode(interactionSource)

    override fun equals(other: Any?): Boolean = other === this
    override fun hashCode(): Int = 7
}

private class GlassHighlightNode(
    private val interactionSource: androidx.compose.foundation.interaction.InteractionSource
) : androidx.compose.ui.Modifier.Node(), androidx.compose.ui.node.DrawModifierNode {
    private val level = androidx.compose.animation.core.Animatable(0f)

    override fun onAttach() {
        coroutineScope.launch {
            var pressed = 0
            interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is androidx.compose.foundation.interaction.PressInteraction.Press -> pressed++
                    is androidx.compose.foundation.interaction.PressInteraction.Release -> pressed--
                    is androidx.compose.foundation.interaction.PressInteraction.Cancel -> pressed--
                }
                val target = if (pressed > 0) 1f else 0f
                launch {
                    level.animateTo(
                        target,
                        androidx.compose.animation.core.tween(if (target > 0f) 60 else 280)
                    ) { invalidateDraw() }
                }
            }
        }
    }

    override fun androidx.compose.ui.graphics.drawscope.ContentDrawScope.draw() {
        drawContent()
        val value = level.value
        if (value > 0f) {
            val base = if (AppTheme.isDarkMode) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.06f)
            drawRect(base.copy(alpha = base.alpha * value))
        }
    }
}
