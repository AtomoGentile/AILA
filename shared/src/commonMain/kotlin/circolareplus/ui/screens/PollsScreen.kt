package circolareplus.ui.screens

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import circolareplus.algorithms.InterrogationVoteType
import circolareplus.design.AilaCard
import circolareplus.design.AilaBackBar
import circolareplus.design.AilaDuration
import circolareplus.design.AilaDot
import circolareplus.design.AilaEmptyState
import circolareplus.design.AilaFilterBar
import circolareplus.design.AilaIconButton
import circolareplus.design.AilaIconTile
import circolareplus.design.AilaPrimaryButton
import circolareplus.design.AilaScreenHeader
import circolareplus.design.AilaSecondaryButton
import circolareplus.design.AilaSegmentedTabs
import circolareplus.design.NothingContentLead
import circolareplus.design.NothingSymbol
import circolareplus.design.ailaAppear
import circolareplus.design.ailaBouncySpring
import circolareplus.design.ailaColorSpec
import circolareplus.design.ailaMoveSpec
import circolareplus.design.AppIcons
import circolareplus.design.AppTheme
import circolareplus.util.ITALIAN_MONTHS
import circolareplus.util.parseIsoDate
import circolareplus.util.weekdayName

@Composable
internal fun PollNavigation(
    section: Int,
    showingHistory: Boolean,
    onSectionChange: (Int) -> Unit,
    onHistoryChange: (Boolean) -> Unit,
    onCreate: (() -> Unit)?
) {
    val sections = listOf("Interrogazioni", "Ordinamento")
    val horizontalPadding = if (AppTheme.isNothing) 20.dp else AppTheme.Space16
    val createAction: (@Composable () -> Unit)? = onCreate?.let { create ->
        {
            AilaIconButton("Crea sondaggio", create, opensPage = true) { tint ->
                AppIcons.Plus(Modifier.size(18.dp), tint)
            }
        }
    }
    if (showingHistory) {
        AilaBackBar(
            title = "Sondaggi",
            onBackClick = { onHistoryChange(false) },
            backContentDescription = "Torna ai sondaggi in corso",
            action = createAction
        )
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = horizontalPadding)
                .padding(top = AppTheme.Space16),
            verticalArrangement = Arrangement.spacedBy(AppTheme.Space12)
        ) {
            val title = "Storico sondaggi"
            val description = "Consulta assegnazioni e classifiche."
            if (AppTheme.isNothing) {
                NothingContentLead(title, description, NothingSymbol.POLL)
            } else {
                SectionFeatureCard(title, description, icon = {
                    AppIcons.History(Modifier.size(24.dp), MaterialTheme.colorScheme.tertiary)
                })
            }
            AilaFilterBar(sections, section, onSectionChange)
        }
        return
    }

    AilaScreenHeader(
        title = "Sondaggi",
        action = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AilaIconButton(
                    contentDescription = "Apri storico sondaggi",
                    onClick = { onHistoryChange(true) }
                ) { tint ->
                    AppIcons.History(Modifier.size(18.dp), tint)
                }
                createAction?.invoke()
            }
        }
    )
    SectionFeatureCard(
        title = "Come si vota",
        description = if (section == 0) {
            "Indica in quali date puoi essere interrogato."
        } else {
            "Metti le opzioni in ordine, dalla tua preferita all’ultima."
        },
        modifier = Modifier
            .padding(horizontal = horizontalPadding)
            .padding(top = AppTheme.Space16, bottom = AppTheme.Space12),
        icon = {
            if (AppTheme.isNothing) {
                circolareplus.design.NothingDotIcon(NothingSymbol.POLL, Modifier.size(24.dp))
            } else {
                AppIcons.Poll(Modifier.size(24.dp), MaterialTheme.colorScheme.tertiary)
            }
        }
    )
    AilaSegmentedTabs(
        labels = sections,
        selectedIndex = section,
        onSelect = onSectionChange,
        modifier = Modifier.fillMaxWidth()
            .padding(horizontal = horizontalPadding)
            .padding(bottom = AppTheme.Space12)
    )
}

data class SlotUiItem(
    val slotId: String,
    val dateLabel: String,
    val subject: String,
    val capacity: Int,
    val isMandatory: Boolean = false,
    val currentVote: InterrogationVoteType? = null
)

/**
 * Unico limite rimasto: i rifiuti assoluti. "Ci sto" e "meglio di no" non hanno più un tetto —
 * con date numerose si finivano le opzioni prima delle date, e restavi bloccato senza poter dire
 * niente sulle ultime.
 */
private const val MAX_DARK_RED = 2

/**
 * Sondaggio interrogazioni.
 *
 * Cambiato dopo il primo giro di prove:
 * - le quattro scelte sono cerchi e non riquadri, e la card di una data occupa molto meno spazio;
 * - i punteggi (+50 / -300) non si vedono più: erano rumore, e sapere quanto "vale" un voto porta
 *   a giocare col punteggio invece che a dire quando si può davvero;
 * - resta un limite solo sui rifiuti assoluti;
 * - la data ISO accanto al riquadro giorno/mese è sostituita dal giorno della settimana, che è
 *   l'informazione che serve davvero per capire quando cade;
 * - in cima c'è la barra di avanzamento della compilazione, che resta visibile anche scorrendo;
 * - in fondo il tasto per inviare le proprie scelte.
 */
@Composable
fun PollsScreen(
    subjectName: String,
    slots: List<SlotUiItem>,
    sacrificeBonus: Int,
    usesGlobalAssignment: Boolean = false,
    onCastVote: (String, InterrogationVoteType) -> Unit,
    isSubmitted: Boolean = false,
    // Avanzamento della classe, non solo il proprio: l'invio ora arriva al server, quindi si
    // può sapere quanti compagni hanno finito. Prima "ho inviato" era un flag sul telefono e
    // nessuno poteva vedere a che punto fosse la classe.
    submittedCount: Int = 0,
    totalStudents: Int = 0,
    /** Scadenza già formattata per la lettura, es. "12 marzo". Null se non è stata impostata. */
    closesAtLabel: String? = null,
    isExpired: Boolean = false,
    isSubmitting: Boolean = false,
    onSubmit: () -> Unit = {},
    onReopen: () -> Unit = {},
    /** False se il sondaggio non è rivolto a chi guarda (solo il Rappresentante può vederlo così). */
    canVote: Boolean = true,
    isRepresentative: Boolean = false,
    onClosePoll: () -> Unit = {},
    onDeletePoll: () -> Unit = {}
) {
    var pendingAction by remember { mutableStateOf<String?>(null) }
    var showPollHelp by remember { mutableStateOf(false) }
    when (pendingAction) {
        "close" -> circolareplus.design.AilaConfirmDialog(
            title = "Chiudere il sondaggio?",
            message = "Le date vengono calcolate subito con le risposte arrivate: chi non ha ancora votato " +
                "conta come \"va bene tutto\". Il sondaggio passa nello Storico.",
            onDismiss = { pendingAction = null },
            onConfirm = {
                pendingAction = null
                onClosePoll()
            },
            confirmLabel = "Chiudi",
            isDestructive = false
        )
        "delete" -> circolareplus.design.AilaConfirmDialog(
            title = "Eliminare il sondaggio?",
            message = "Voti e risultati andranno persi. L'azione non può essere annullata.",
            onDismiss = { pendingAction = null },
            onConfirm = {
                pendingAction = null
                onDeletePoll()
            }
        )
    }
    if(AppTheme.isNothing) {
        NothingPollContent(subjectName,slots,sacrificeBonus,usesGlobalAssignment,isSubmitted,submittedCount,totalStudents,
            closesAtLabel,isExpired,isSubmitting,canVote,isRepresentative,onCastVote,onSubmit,onReopen,
            {pendingAction="close"},{pendingAction="delete"})
        return
    }
    val darkRedCount = remember(slots) { slots.count { it.currentVote == InterrogationVoteType.DARK_RED } }
    val votedCount = remember(slots) { slots.count { it.currentVote != null } }
    val progress = if (slots.isEmpty()) 0f else votedCount.toFloat() / slots.size

    Column(modifier = Modifier.fillMaxSize().background(AppTheme.BackgroundLight)) {
        // Barra di avanzamento fissa: non scorre con la lista, così sai sempre quante date
        // mancano senza dover tornare in cima.
        PollProgressHeader(
            subjectName = subjectName,
            votedCount = votedCount,
            total = slots.size,
            progress = progress,
            isSubmitted = isSubmitted,
            submittedCount = submittedCount,
            totalStudents = totalStudents,
            closesAtLabel = closesAtLabel,
            isExpired = isExpired
        )

        val managementCard: @Composable () -> Unit = {
            PollManagementCard(
                onClose = { pendingAction = "close" },
                onDelete = { pendingAction = "delete" }
            )
        }
        val notForYouCard: @Composable () -> Unit = {
            AilaCard(containerColor = AppTheme.TintSlate) {
                Text(
                    text = "Questo sondaggio non è rivolto a te: puoi seguirne l'avanzamento, ma non votare.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppTheme.TextMuted,
                    modifier = Modifier.padding(AppTheme.Space16)
                )
            }
        }
        val howItWorksCard: @Composable () -> Unit = {
            AilaCard(containerColor=androidx.compose.material3.MaterialTheme.colorScheme.secondaryContainer) {
                Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment=Alignment.CenterVertically) {
                        Text("Come scegliere le date",Modifier.weight(1f),style=MaterialTheme.typography.titleSmall,color=androidx.compose.material3.MaterialTheme.colorScheme.onSecondaryContainer)
                        circolareplus.design.AilaTextButton(onClick={showPollHelp=!showPollHelp}){Text(if(showPollHelp) "Chiudi" else "Dettagli")}
                    }
                    VoteLegend(darkRedLeft=MAX_DARK_RED-darkRedCount)
                    androidx.compose.animation.AnimatedVisibility(showPollHelp) {
                        Text((if(usesGlobalAssignment) "Le date vengono scelte considerando tutto il calendario. " else "")+
                            "Per ogni data indica quanto ti va bene. Chi accetta date rifiutate dagli altri guadagna un bonus per i sondaggi futuri. I «meglio di no» contano pieni fino al 40% delle date: oltre questa soglia, ognuno pesa meno e vale meno bonus.",
                            style=MaterialTheme.typography.bodyMedium,color=androidx.compose.material3.MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                }
            }
        }
        val bonusCard: @Composable () -> Unit = {
            AilaCard(containerColor = AppTheme.TintAmber, modifier = Modifier.ailaAppear(1)) {
                Row(
                    modifier = Modifier.padding(AppTheme.Space16),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Velo bianco costante sopra la card ambra: e' lo stesso di OnGradientSurface
                    // (18% invece del 20% scritto a mano, a occhio non si distingue).
                    AilaIconTile(tint = AppTheme.OnGradientSurface) {
                        AppIcons.Star(modifier = Modifier.size(20.dp), color = AppTheme.TintAmberInk)
                    }
                    Spacer(modifier = Modifier.width(AppTheme.Space12))
                    Column {
                        Text(
                            text = "Bonus sacrificio attivo",
                            style = MaterialTheme.typography.titleSmall,
                            color = AppTheme.TintAmberInk
                        )
                        Text(
                            text = "Hai accettato date che gli altri rifiutavano: il tuo \"ci sto\" pesa di più.",
                            style = MaterialTheme.typography.bodySmall,
                            color = AppTheme.TintAmberInk
                        )
                    }
                }
            }
        }
        val emptyState: @Composable () -> Unit = {
            AilaEmptyState(
                title = "Nessuna data proposta",
                message = "Il sondaggio è aperto ma non ci sono ancora date su cui votare.",
                icon = { AppIcons.Calendar(modifier = Modifier.size(30.dp), color = AppTheme.PrimaryBlue) }
            )
        }
        val listBottom = AppTheme.Space16 + circolareplus.design.LocalBottomBarPadding.current
        if (circolareplus.design.LocalWideLayout.current) {
            // Tablet e iPad larghi: spiegazione, bonus e gestione a sinistra, le date da votare
            // a destra; si vota senza far scorrere via la legenda dei colori.
            Row(
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(AppTheme.Space4)
            ) {
                Column(
                    modifier = Modifier
                        .weight(0.42f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(start = AppTheme.Space16, end = AppTheme.Space4, top = AppTheme.Space12, bottom = listBottom),
                    verticalArrangement = Arrangement.spacedBy(AppTheme.Space8)
                ) {
                    if (isRepresentative) managementCard()
                    if (!canVote) notForYouCard()
                    howItWorksCard()
                    if (sacrificeBonus > 0) bonusCard()
                }
                LazyColumn(
                    modifier = Modifier.weight(0.58f).fillMaxHeight(),
                    contentPadding = PaddingValues(
                        start = AppTheme.Space4,
                        end = AppTheme.Space16,
                        top = AppTheme.Space12,
                        bottom = listBottom
                    ),
                    verticalArrangement = Arrangement.spacedBy(AppTheme.Space8)
                ) {
                    if (slots.isEmpty()) {
                        item(key = "poll_empty", contentType = "empty") { emptyState() }
                    }
                    itemsIndexed(slots, key = { _, slot -> slot.slotId }, contentType = { _, _ -> "slot" }) { index, slot ->
                        SlotRowItem(
                            slot = slot,
                            darkRedLeft = MAX_DARK_RED - darkRedCount,
                            enabled = !isSubmitted && canVote,
                            onSelectVote = { voteType -> onCastVote(slot.slotId, voteType) },
                            modifier = Modifier.ailaAppear(index + 2)
                        )
                    }
                    // In fondo alla pagina, dopo l'ultima data (non una barra fissa sotto la lista).
                    if (canVote) item(key = "poll_submit", contentType = "submit") { PollSubmitBar(
                            isSubmitted = isSubmitted,
                            allVoted = slots.isNotEmpty() && votedCount == slots.size,
                            missing = slots.size - votedCount,
                            isExpired = isExpired,
                            isSubmitting = isSubmitting,
                            onSubmit = onSubmit,
                            onReopen = onReopen
                        ) }
                }
            }
        } else {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(
                start = AppTheme.Space16,
                end = AppTheme.Space16,
                top = AppTheme.Space12,
                bottom = listBottom
            ),
            verticalArrangement = Arrangement.spacedBy(AppTheme.Space8)
        ) {
            if (isRepresentative) {
                item(key = "poll_management", contentType = "management") { managementCard() }
            }
            if (!canVote) {
                item(key = "poll_not_for_you", contentType = "notice") { notForYouCard() }
            }
            item(key = "poll_help", contentType = "help") { howItWorksCard() }

            if (sacrificeBonus > 0) {
                item(key = "poll_bonus", contentType = "bonus") { bonusCard() }
            }

            if (slots.isEmpty()) {
                item(key = "poll_empty", contentType = "empty") { emptyState() }
            }

            itemsIndexed(slots, key = { _, slot -> slot.slotId }, contentType = { _, _ -> "slot" }) { index, slot ->
                SlotRowItem(
                    slot = slot,
                    darkRedLeft = MAX_DARK_RED - darkRedCount,
                    enabled = !isSubmitted && canVote,
                    onSelectVote = { voteType -> onCastVote(slot.slotId, voteType) },
                    modifier = Modifier.ailaAppear(index + 2)
                )
            }
            // In fondo alla pagina, dopo l'ultima data (non una barra fissa sotto la lista).
            if (canVote) item(key = "poll_submit", contentType = "submit") { PollSubmitBar(
                            isSubmitted = isSubmitted,
                            allVoted = slots.isNotEmpty() && votedCount == slots.size,
                            missing = slots.size - votedCount,
                            isExpired = isExpired,
                            isSubmitting = isSubmitting,
                            onSubmit = onSubmit,
                            onReopen = onReopen
                        ) }
        }
        }

    }
}

/** Intestazione fissa: materia, quante date hai votato e la barra che si riempie. */
@Composable
private fun PollProgressHeader(
    subjectName: String,
    votedCount: Int,
    total: Int,
    progress: Float,
    isSubmitted: Boolean,
    submittedCount: Int = 0,
    totalStudents: Int = 0,
    closesAtLabel: String? = null,
    isExpired: Boolean = false
) {
    if(AppTheme.isNothing) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            circolareplus.design.NothingContentLead(subjectName, if(isSubmitted) "Scelte inviate" else "Scegli le date che vanno bene per te.", circolareplus.design.NothingSymbol.POLL)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("$votedCount / $total", style = circolareplus.design.nothingDisplayStyle(28,38), color = AppTheme.TextDark)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    circolareplus.design.AilaProgressBar(progress)
                    Text(if(totalStudents > 0) "$submittedCount di $totalStudents compagni hanno inviato" else "Date valutate", style = MaterialTheme.typography.labelSmall, color = AppTheme.TextMuted)
                }
            }
            if(isExpired || closesAtLabel != null) Text(if(isExpired) "TEMPO SCADUTO" else "ENTRO IL $closesAtLabel", style = MaterialTheme.typography.labelSmall, color = AppTheme.TextMuted)
        }
        return
    }
    val targetProgress = progress.coerceIn(0f, 1f)
    val barColor = if (isSubmitted) AppTheme.PollGreen else AppTheme.PrimaryBlue
    val progressState = if (AppTheme.reduceMotion || AppTheme.liteEffects) {
        rememberUpdatedState(targetProgress)
    } else {
        animateFloatAsState(
            targetValue = targetProgress,
            animationSpec = ailaMoveSpec(AilaDuration.Slow),
            label = "pollProgress"
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal=AppTheme.Space16, vertical=AppTheme.Space8)
            .communitySurface(RoundedCornerShape(28.dp),MaterialTheme.colorScheme.secondary)
            .padding(horizontal = AppTheme.Space16, vertical = AppTheme.Space12)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = subjectName,
                style = MaterialTheme.typography.titleSmall,
                color = AppTheme.TextDark,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = if (isSubmitted) "Scelte inviate" else "$votedCount di $total",
                style = MaterialTheme.typography.labelMedium,
                color = if (isSubmitted) AppTheme.TintGreenInk else AppTheme.TextMuted
            )
        }

        Spacer(modifier = Modifier.height(AppTheme.Space8))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(CircleShape)
                .background(AppTheme.TintSlate)
                .drawBehind {
                    val p = progressState.value
                    if (p > 0f) {
                        drawRoundRect(
                            color = barColor,
                            size = Size(size.width * p, size.height),
                            cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                        )
                    }
                }
        )

        // Seconda riga: a che punto è la classe e quanto tempo resta. Serve a capire perché
        // l'algoritmo non è ancora partito senza doverlo chiedere al Rappresentante.
        if (totalStudents > 0 || closesAtLabel != null || isExpired) {
            Spacer(modifier = Modifier.height(AppTheme.Space8))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (totalStudents > 0) {
                    val everyoneDone = submittedCount >= totalStudents
                    Text(
                        text = if (everyoneDone) {
                            "Hanno inviato tutti"
                        } else {
                            "$submittedCount di $totalStudents compagni hanno inviato"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (everyoneDone) FontWeight.Bold else FontWeight.Normal,
                        color = if (everyoneDone) AppTheme.TintGreenInk else AppTheme.TextFaint,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }

                if (isExpired) {
                    Text(
                        text = "Tempo scaduto",
                        style = MaterialTheme.typography.labelSmall,
                        color = AppTheme.TintRedInk,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(AppTheme.TintRed)
                            .padding(horizontal = AppTheme.Space8, vertical = AppTheme.Space4)
                    )
                } else if (closesAtLabel != null) {
                    Text(
                        text = "Entro il $closesAtLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = AppTheme.TintAmberInk,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(AppTheme.TintAmber)
                            .padding(horizontal = AppTheme.Space8, vertical = AppTheme.Space4)
                    )
                }
            }
        }
    }
    HorizontalDivider(color = AppTheme.Hairline)
}

/** Legenda dei quattro colori: senza, i cerchi da soli non direbbero nulla. */
@Composable
private fun VoteLegend(darkRedLeft: Int) {
    Column {
        LegendRow(color = AppTheme.PollGreen, label = "Ci sto", note = "senza limiti")
        LegendRow(color = AppTheme.PollYellow, label = "Indifferente", note = "senza limiti")
        LegendRow(color = AppTheme.PollLightRed, label = "Meglio di no", note = "senza limiti")
        LegendRow(
            color = AppTheme.PollDarkRed,
            label = "Impossibile",
            note = if (darkRedLeft > 0) "te ne restano $darkRedLeft" else "esauriti"
        )
    }
}

@Composable
private fun LegendRow(color: Color, label: String, note: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = AppTheme.Space4),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AilaDot(color = color)
        Spacer(modifier = Modifier.width(AppTheme.Space8))
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = AppTheme.TextDark, modifier = Modifier.weight(1f))
        Text(text = note, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Normal, color = AppTheme.TextFaint)
    }
}

/**
 * Azioni del Rappresentante sul sondaggio in corso, con la spiegazione di cosa fanno: prima
 * "Chiudi" ed "Elimina" c'erano solo nei sondaggi a ordinamento e senza dire a cosa servissero.
 */
@Composable
private fun PollManagementCard(onClose: () -> Unit, onDelete: () -> Unit) {
    AilaCard(containerColor = AppTheme.TintSlate) {
        Column(modifier = Modifier.padding(AppTheme.Space16)) {
            Text(
                text = "Gestione del sondaggio",
                style = MaterialTheme.typography.titleSmall,
                color = AppTheme.TextDark
            )
            Spacer(modifier = Modifier.height(AppTheme.Space4))
            Text(
                text = "Chiudi: calcola subito le date anche se manca qualcuno e sposta il sondaggio nello Storico. " +
                    "Elimina: lo cancella con tutti i voti.",
                style = MaterialTheme.typography.bodySmall,
                color = AppTheme.TextMuted
            )
            Spacer(modifier = Modifier.height(AppTheme.Space12))
            Row(horizontalArrangement = Arrangement.spacedBy(AppTheme.Space8)) {
                AilaSecondaryButton(
                    text = "Chiudi",
                    onClick = onClose,
                    compact = true,
                    icon = { tint -> AppIcons.Lock(modifier = Modifier.size(13.dp), color = tint) }
                )
                AilaSecondaryButton(
                    text = "Elimina",
                    onClick = onDelete,
                    compact = true,
                    icon = { _ -> AppIcons.Trash(modifier = Modifier.size(13.dp), color = AppTheme.TintRedInk) }
                )
            }
        }
    }
}

/** Barra in fondo per inviare le proprie scelte. */
@Composable
private fun PollSubmitBar(
    isSubmitted: Boolean,
    allVoted: Boolean,
    missing: Int,
    isExpired: Boolean = false,
    isSubmitting: Boolean = false,
    onSubmit: () -> Unit,
    onReopen: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(AppTheme.CardCornerRadius))
            .background(AppTheme.SurfaceWhite)
            .padding(AppTheme.Space16),
        verticalAlignment = Alignment.CenterVertically
    ) {
        when {
            // A tempo scaduto non si invia e non si modifica più: si potrebbero altrimenti
            // cambiare le proprie scelte dopo aver visto il calendario che ne è uscito.
            isExpired -> {
                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    AppIcons.Lock(modifier = Modifier.size(17.dp), color = AppTheme.TextFaint)
                    Spacer(modifier = Modifier.width(AppTheme.Space8))
                    Text(
                        text = if (isSubmitted) "Scelte inviate. Il sondaggio è chiuso."
                        else "Il sondaggio è chiuso.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppTheme.TextMuted
                    )
                }
            }

            isSubmitted -> {
                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    AppIcons.Check(modifier = Modifier.size(18.dp), color = AppTheme.TintGreenInk)
                    Spacer(modifier = Modifier.width(AppTheme.Space8))
                    Text(
                        text = "Scelte inviate",
                        style = MaterialTheme.typography.labelLarge,
                        color = AppTheme.TintGreenInk
                    )
                }
                AilaSecondaryButton(text = "Modifica", onClick = onReopen)
            }

            else -> {
                Text(
                    text = if (allVoted) "Hai votato tutte le date"
                    else if (missing == 1) "Manca 1 data"
                    else "Mancano $missing date",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppTheme.TextMuted,
                    modifier = Modifier.weight(1f)
                )
                AilaPrimaryButton(
                    text = if (isSubmitting) "Invio…" else "Invia le mie scelte",
                    onClick = onSubmit,
                    enabled = allVoted && !isSubmitting
                )
            }
        }
    }
}

@Composable
fun SlotRowItem(
    slot: SlotUiItem,
    darkRedLeft: Int,
    enabled: Boolean,
    onSelectVote: (InterrogationVoteType) -> Unit,
    modifier: Modifier = Modifier
) {
    if(AppTheme.isNothing) {
        Column(modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(AppTheme.CardSurface).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            val date = remember(slot.dateLabel) { parseIsoDate(slot.dateLabel) }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                if(date != null) Text(date.day.toString().padStart(2,'0'), style = circolareplus.design.nothingDisplayStyle(32,42), color = AppTheme.TextDark)
                Column(Modifier.weight(1f)) {
                    Text(if(date != null) "${ITALIAN_MONTHS[date.month]} ${date.year}" else slot.dateLabel, style = MaterialTheme.typography.labelLarge, color = AppTheme.TextDark)
                    Text("${slot.capacity} ${if(slot.capacity == 1) "posto" else "posti"}${if(slot.isMandatory) " · data fissata" else ""}", style = MaterialTheme.typography.bodySmall, color = AppTheme.TextMuted)
                }
            }
            val choices = listOf(
                Triple(InterrogationVoteType.GREEN,"Ci sto",AppTheme.PollGreen),
                Triple(InterrogationVoteType.YELLOW,"Indifferente",AppTheme.PollYellow),
                Triple(InterrogationVoteType.LIGHT_RED,"Meglio di no",AppTheme.PollLightRed),
                Triple(InterrogationVoteType.DARK_RED,"Impossibile",AppTheme.PollDarkRed))
            choices.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { (vote,label,tint) ->
                        val chosen = slot.currentVote == vote
                        val canSelect = enabled && (vote != InterrogationVoteType.DARK_RED || chosen || darkRedLeft > 0)
                        Row(Modifier.weight(1f).heightIn(min=48.dp).clip(RoundedCornerShape(20.dp))
                            .background(if(chosen) AppTheme.TextDark else AppTheme.TrackFill)
                            .clickable(enabled=canSelect,role=androidx.compose.ui.semantics.Role.RadioButton) {onSelectVote(vote)}
                            .semantics { selected=chosen }.padding(12.dp), verticalAlignment=Alignment.CenterVertically,
                            horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.size(6.dp).background(if(canSelect)tint else AppTheme.TextMuted,CircleShape))
                            Text(label,Modifier.weight(1f),style=MaterialTheme.typography.labelMedium,color=if(!canSelect)AppTheme.TextMuted else if(chosen)AppTheme.BackgroundLight else AppTheme.TextDark)
                        }
                    }
                }
            }
        }
        return
    }
    AilaCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(AppTheme.Space12),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val parsed = remember(slot.dateLabel) { parseIsoDate(slot.dateLabel) }
            val weekdayLabel = remember(slot.dateLabel) { weekdayName(slot.dateLabel).ifBlank { slot.dateLabel } }
            AilaIconTile(tint = AppTheme.TintBlue, size = 44.dp) {
                if (parsed != null) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${parsed.day}",
                            style = MaterialTheme.typography.titleSmall,
                            color = AppTheme.TintBlueInk
                        )
                        Text(
                            text = ITALIAN_MONTHS.getOrElse(parsed.month) { "" }.take(3).uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = AppTheme.TintBlueInk
                        )
                    }
                } else {
                    AppIcons.Calendar(modifier = Modifier.size(20.dp), color = AppTheme.TintBlueInk)
                }
            }

            Spacer(modifier = Modifier.width(AppTheme.Space12))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        // Il giorno della settimana al posto della data ISO: il numero e il mese
                        // sono già nel riquadro qui a sinistra, ripeterli non aggiungeva nulla.
                        text = weekdayLabel,
                        style = MaterialTheme.typography.titleSmall,
                        color = AppTheme.TextDark
                    )
                    if (slot.isMandatory) {
                        Spacer(modifier = Modifier.width(AppTheme.Space8))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .background(AppTheme.TintAmber)
                                .padding(horizontal = AppTheme.Space8, vertical = AppTheme.Space4)
                        ) {
                            Text(
                                text = "Fissata",
                                style = MaterialTheme.typography.labelSmall,
                                color = AppTheme.TintAmberInk
                            )
                        }
                    }
                }
                Text(
                    text = if (slot.capacity == 1) "1 posto" else "${slot.capacity} posti",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppTheme.TextMuted
                )
            }

            Spacer(modifier = Modifier.width(AppTheme.Space8))

            Row(horizontalArrangement = Arrangement.spacedBy(AppTheme.Space8)) {
                val selected = slot.currentVote
                VoteCircle(
                    color = AppTheme.PollGreen,
                    isSelected = selected == InterrogationVoteType.GREEN,
                    enabled = enabled,
                    onClick = { onSelectVote(InterrogationVoteType.GREEN) }
                )
                VoteCircle(
                    color = AppTheme.PollYellow,
                    isSelected = selected == InterrogationVoteType.YELLOW,
                    enabled = enabled,
                    onClick = { onSelectVote(InterrogationVoteType.YELLOW) }
                )
                VoteCircle(
                    color = AppTheme.PollLightRed,
                    isSelected = selected == InterrogationVoteType.LIGHT_RED,
                    enabled = enabled,
                    onClick = { onSelectVote(InterrogationVoteType.LIGHT_RED) }
                )
                VoteCircle(
                    color = AppTheme.PollDarkRed,
                    isSelected = selected == InterrogationVoteType.DARK_RED,
                    enabled = enabled && (selected == InterrogationVoteType.DARK_RED || darkRedLeft > 0),
                    onClick = { onSelectVote(InterrogationVoteType.DARK_RED) }
                )
            }
        }
    }
}

/**
 * Un cerchio di voto. Selezionato: pieno col segno di spunta. Non selezionato: contorno del
 * proprio colore. Disabilitato: grigio.
 *
 * L'animazione è volutamente semplice — solo colore e scala del cerchio, senza rimbalzi
 * incrociati: la versione precedente animava quattro riquadri con molle a bassa rigidità e,
 * cambiando scelta due o tre volte di fila, le animazioni si accavallavano e sembrava che la
 * selezione "balbettasse" saltando da un'opzione all'altra.
 */
@Composable
private fun VoteCircle(
    color: Color,
    isSelected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val targetFill = when {
        isSelected -> color
        !enabled -> AppTheme.TintSlate
        else -> color.copy(alpha = 0.14f)
    }
    val lite = AppTheme.liteEffects || AppTheme.isNothing || AppTheme.reduceMotion
    val fill = if (lite) {
        targetFill
    } else {
        val animatedFill by animateColorAsState(
            targetValue = targetFill,
            animationSpec = ailaColorSpec(),
            label = "voteCircleFill"
        )
        animatedFill
    }

    val boxModifier = if (lite) {
        Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(fill)
            .border(
                width = if (isSelected) 0.dp else 1.5.dp,
                color = if (enabled) color.copy(alpha = 0.55f) else AppTheme.FieldOutline,
                shape = CircleShape
            )
            .clickable(enabled = enabled, onClick = onClick)
    } else {
        val interactionSource = remember { MutableInteractionSource() }
        val isPressed by interactionSource.collectIsPressedAsState()
        // La molla "giocosa" dei pallini che rispondono al dito: con "Riduci movimento" perde il
        // rimbalzo da sola, la molla scritta a mano non lo sapeva.
        val scale by animateFloatAsState(
            targetValue = if (isPressed && enabled) 0.88f else 1f,
            animationSpec = ailaBouncySpring(),
            label = "voteCircleScale"
        )
        Modifier
            .size(34.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(CircleShape)
            .background(fill)
            .border(
                width = if (isSelected) 0.dp else 1.5.dp,
                color = if (enabled) color.copy(alpha = 0.55f) else AppTheme.FieldOutline,
                shape = CircleShape
            )
            .clickable(enabled = enabled, interactionSource = interactionSource, indication = null, onClick = onClick)
    }

    Box(
        modifier = boxModifier,
        contentAlignment = Alignment.Center
    ) {
        if (isSelected) {
            AppIcons.Check(modifier = Modifier.size(17.dp), color = Color.White)
        }
    }
}
