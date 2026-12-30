package circolareplus.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.border
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import circolareplus.design.AilaEmptyState
import circolareplus.design.AilaAssistantBadge
import circolareplus.design.AilaDot
import circolareplus.design.AilaCard
import circolareplus.design.ailaFieldColors
import circolareplus.design.ailaAppear
import circolareplus.design.AppIcons
import circolareplus.design.AppTheme
import circolareplus.domain.model.Circular
import circolareplus.domain.model.CircularAiClassification
import circolareplus.domain.model.CircularRelevanceBadge

@Composable
fun CircularsScreen(
    circulars: List<Circular>,
    classifications: Map<Int, CircularAiClassification>,
    onSelectCircular: (Circular) -> Unit,
    /** Numeri delle circolari la cui analisi e' in corso adesso (anche se non si e' nel dettaglio). */
    analyzingNumbers: List<Int> = emptyList(),
    /** Circolare aperta accanto alla lista (tablet e iPad): la sua card e' evidenziata. */
    selectedNumber: Int? = null,
    aiEnabled: Boolean = circolareplus.ai.AcaPolicyState.preferences.let { it.aiEnabled && "CIRCULARS" in it.services }
) {
    var selectedFilter by remember { mutableStateOf<CircularRelevanceBadge?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.BackgroundLight)
            .padding(horizontal = if(AppTheme.isNothing) 20.dp else AppTheme.Space16)
            .padding(top = if(AppTheme.isNothing) 16.dp else AppTheme.Space4)
    ) {
        if(AppTheme.isNothing) {
            circolareplus.design.NothingContentLead("Circolari", "Documenti della scuola, ordinati dal più recente.", circolareplus.design.NothingSymbol.DOCUMENT)
            Spacer(Modifier.height(16.dp))
        }
        // Niente titolo ne' riga "Aggiornato da Spaggiari": l'intestazione la da' gia' il selettore
        // Circolari/Bacheca in cima, e lo spazio serve per leggere.

        val relevanceFilterOptions = remember { listOf<CircularRelevanceBadge?>(null, CircularRelevanceBadge.RELEVANT, CircularRelevanceBadge.POTENTIAL, CircularRelevanceBadge.NOT_RELEVANT) }
        val filterLabels = remember { listOf("Tutte", "Per te", "Possibili", "Altre") }
        val filterDots = remember(AppTheme.BadgeRelevantGreen, AppTheme.BadgePotentialYellow, AppTheme.BadgeNotRelevantGray) {
            listOf(null, AppTheme.BadgeRelevantGreen, AppTheme.BadgePotentialYellow, AppTheme.BadgeNotRelevantGray)
        }
        if(aiEnabled) circolareplus.design.AilaFilterBar(
            labels=filterLabels,
            selectedIndex=relevanceFilterOptions.indexOf(selectedFilter),
            onSelect={selectedFilter=relevanceFilterOptions[it]},
            dots=filterDots
        )

        Spacer(modifier = Modifier.height(AppTheme.Space16))

        val analyzingSet = remember(analyzingNumbers) { analyzingNumbers.toHashSet() }
        val filteredCirculars = remember(circulars, selectedFilter, aiEnabled, classifications, classifications.size) {
            if (!aiEnabled || selectedFilter == null) circulars
            else circulars.filter { circ -> classifications[circ.number]?.badge == selectedFilter }
        }
        val pending = remember(circulars, aiEnabled, analyzingSet) {
            if (!aiEnabled || analyzingSet.isEmpty()) emptyList()
            else circulars.filter { circ -> circ.number in analyzingSet }
                .sortedByDescending { it.number }
        }

        // Cambiando filtro si torna in cima: la lista tiene la posizione per chiave,
        // quindi tornando a "Tutte" restava in alto la prima circolare del filtro precedente
        // invece dell'ultima uscita.
        val listState = androidx.compose.foundation.lazy.rememberLazyListState()
        LaunchedEffect(selectedFilter) { listState.scrollToItem(0) }

        LazyColumn(
            state = listState,
            verticalArrangement = Arrangement.spacedBy(AppTheme.Space12),
            contentPadding = PaddingValues(bottom = AppTheme.Space24 + circolareplus.design.LocalBottomBarPadding.current),
            modifier = Modifier.fillMaxSize()
        ) {
            val pendingCount = pending.size
            if (pendingCount > 0) item(key = "analysis-disclosure", contentType = "disclosure") {
                circolareplus.design.CircularAnalysisDisclosure(pending)
            }
            if (filteredCirculars.isEmpty() && pendingCount == 0) {
                item(key = "empty", contentType = "empty") {
                    AilaEmptyState(
                        title = if (circulars.isEmpty()) "Nessuna circolare" else "Nessun risultato",
                        message = when {
                            circulars.isEmpty() ->
                                "Non è ancora arrivata nessuna circolare dalla scuola."
                            else ->
                                "Nessuna circolare in questa categoria. Prova a togliere il filtro."
                        },
                        icon = { AppIcons.Document(modifier = Modifier.size(30.dp), color = AppTheme.PrimaryBlue) }
                    )
                }
            }
            // La chiave e' il numero: quando arriva una circolare nuova le altre restano dove
            // sono invece di essere ridisegnate per posizione (e di perdere lo stato).
            itemsIndexed(filteredCirculars, key = { _, circ -> circ.number }, contentType = { _, _ -> "circular" }) { index, circ ->
                val classification = if (aiEnabled) classifications[circ.number] else null
                CircularListItem(
                    circular = circ,
                    aiEnabled = aiEnabled,
                    classification = classification,
                    isAnalyzing = circ.number in analyzingSet,
                    onClick = { onSelectCircular(circ) },
                    modifier = Modifier.then(
                        if (circ.number == selectedNumber) Modifier.border(
                            2.dp,
                            AppTheme.PrimaryBlue,
                            CIRCULAR_SELECTED_SHAPE
                        ) else Modifier
                    )
                )
            }
        }
    }
}

@Composable
fun CircularListItem(
    circular: Circular,
    classification: CircularAiClassification?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isAnalyzing: Boolean = false,
    aiEnabled: Boolean = true
) {
    if(AppTheme.isNothing) {
        Column(modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(AppTheme.CardSurface)
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("N. ${circular.number}", Modifier.weight(1f), style = circolareplus.design.nothingDisplayStyle(24,32), color = AppTheme.TextDark)
                Text(circular.publishDate, style = MaterialTheme.typography.labelSmall, color = AppTheme.TextMuted)
            }
            Text(circular.title, style = MaterialTheme.typography.titleMedium, color = AppTheme.TextDark)
            if(aiEnabled) Text(when {
                isAnalyzing -> "ANALISI IN CORSO"
                classification?.badge == CircularRelevanceBadge.RELEVANT -> "PER TE"
                classification?.badge == CircularRelevanceBadge.POTENTIAL -> "POTENZIALE INTERESSE"
                classification?.badge == CircularRelevanceBadge.NOT_RELEVANT -> "NON SEMBRA RIGUARDARTI"
                else -> "DA CLASSIFICARE"
            }, style = MaterialTheme.typography.labelSmall, color = AppTheme.TextMuted)
            classification?.personalSummary?.let { summary ->
                Box(Modifier.fillMaxWidth().height(1.dp).background(AppTheme.Hairline))
                Text("IN BREVE / AILA", style = MaterialTheme.typography.labelSmall, color = AppTheme.TextMuted)
                Text(summary, style = MaterialTheme.typography.bodyMedium, color = AppTheme.TextDark,
                    maxLines = 3, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Apri documento", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = AppTheme.TextDark)
                AppIcons.ChevronRight(Modifier.size(18.dp), AppTheme.TextDark)
            }
        }
        return
    }
    // Pallino con la tinta, testo con l'inchiostro leggibile (vedi AppTheme.Badge*Ink).
    val (badgeColor, badgeInk, badgeText) = when (classification?.badge) {
        CircularRelevanceBadge.RELEVANT -> Triple(AppTheme.BadgeRelevantGreen, AppTheme.BadgeRelevantInk, "Ti riguarda")
        CircularRelevanceBadge.POTENTIAL -> Triple(AppTheme.BadgePotentialYellow, AppTheme.BadgePotentialInk, "Potenziale interesse")
        CircularRelevanceBadge.NOT_RELEVANT -> Triple(AppTheme.BadgeNotRelevantGray, AppTheme.BadgeNotRelevantInk, "Non sembra riguardarti")
        null -> if (isAnalyzing) {
            Triple(AppTheme.PrimaryBlue, AppTheme.PrimaryBlue, "Analisi in corso\u2026")
        } else {
            Triple(AppTheme.TextFaint, AppTheme.TextMuted, "Da classificare")
        }
    }

    AilaCard(onClick = onClick, modifier = modifier, transformKey = "circular:${circular.number}") {
        Column(modifier = Modifier.padding(AppTheme.Space16)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (aiEnabled) Row(verticalAlignment = Alignment.CenterVertically) {
                    if (classification == null && isAnalyzing) {
                        SmoothAnalysisSpinner(
                            color = badgeColor,
                            modifier = Modifier.size(12.dp)
                        )
                    } else {
                        AilaDot(color = badgeColor)
                    }
                    // Pallino ed etichetta con lo stesso stacco della legenda dei sondaggi.
                    Spacer(modifier = Modifier.width(AppTheme.Space8))
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelMedium,
                        color = badgeInk
                    )
                }
                Text(
                    text = circular.publishDate,
                    style = MaterialTheme.typography.bodySmall,
                    color = AppTheme.TextMuted
                )
            }

            Spacer(modifier = Modifier.height(AppTheme.Space8))

            Text(
                text = "Circolare n. ${circular.number} \u2014 ${circular.title}",
                style = MaterialTheme.typography.titleMedium,
                color = AppTheme.TextDark
            )

            if (classification?.personalSummary != null) {
                Spacer(modifier = Modifier.height(AppTheme.Space8))
                val summaryContent: @Composable () -> Unit = {
                    Column(modifier = Modifier.padding(AppTheme.Space12)) {
                        AilaAssistantBadge(text = "In breve · AILA")
                        Spacer(modifier = Modifier.height(AppTheme.Space8))
                        Text(
                            text = classification.personalSummary,
                            maxLines = 3,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodyMedium,
                            color = AppTheme.TextMuted
                        )
                        Spacer(Modifier.height(8.dp))
                        Text("Apri la circolare per leggere tutto",style=MaterialTheme.typography.labelSmall,color=AppTheme.PrimaryBlue)
                    }
                }
                if (AppTheme.isGlass) {
                    // Liquid Glass: niente vetro dentro al vetro (veniva un pannello grigio con
                    // bordi lucidi). Solo un incavo appena piu' scuro/chiaro, senza bordo ne' riflesso.
                    // Velo scritto qui: nessun token ha un incavo nero in scuro e bianco in chiaro.
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(AppTheme.SmallElementRadius + 4.dp))
                            .background(if (AppTheme.isDarkMode) Color(0x1F000000) else Color(0x33FFFFFF))
                    ) { summaryContent() }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(AppTheme.SmallElementRadius + 4.dp))
                            .background(AppTheme.TintSlate)
                    ) { summaryContent() }
                }
            }
        }
    }
}


private val CIRCULAR_SELECTED_SHAPE = RoundedCornerShape(AppTheme.CardCornerRadius)

/**
 * Indicatore compatto a rotazione lineare: evita la cadenza a scatti percepibile
 * con il CircularProgressIndicator indeterminato nelle dimensioni molto piccole.
 */
@Composable
private fun SmoothAnalysisSpinner(
    color: Color,
    modifier: Modifier = Modifier
) {
    if (AppTheme.reduceMotion || AppTheme.liteEffects) {
        AilaDot(color = color, modifier = modifier)
        return
    }
    val transition = rememberInfiniteTransition(label = "analysis-spinner")
    val startAngle = transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "analysis-spinner-angle"
    )

    Spacer(
        modifier = modifier.drawWithCache {
            val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
            onDrawBehind {
                drawArc(
                    color = color,
                    startAngle = startAngle.value,
                    sweepAngle = 270f,
                    useCenter = false,
                    style = stroke
                )
            }
        }
    )
}
