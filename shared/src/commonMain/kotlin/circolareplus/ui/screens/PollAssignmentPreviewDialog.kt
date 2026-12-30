package circolareplus.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import circolareplus.data.remote.dto.PollAssignmentPreviewDto
import circolareplus.data.remote.dto.PollPreviewAssignmentDto
import circolareplus.design.*
import circolareplus.util.formatDayMonth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private sealed interface PollPreviewViewState {
    data object Loading : PollPreviewViewState
    data class Error(val message: String) : PollPreviewViewState
    data class Ready(val generation: PollAssignmentPreviewDto) : PollPreviewViewState
}

@Composable
internal fun PollAssignmentPreviewDialog(
    pollId: String,
    subject: String,
    loadPreview: suspend (String?) -> PollAssignmentPreviewDto,
    publishRevision: (suspend (PollAssignmentPreviewDto) -> Unit)? = null,
    restoreRevision: (suspend (PollAssignmentPreviewDto) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    var basis by remember(pollId) { mutableStateOf<String?>(null) }
    var preview by remember(pollId) { mutableStateOf<PollAssignmentPreviewDto?>(null) }
    var loading by remember(pollId) { mutableStateOf(true) }
    var error by remember(pollId) { mutableStateOf<String?>(null) }
    var refresh by remember(pollId) { mutableStateOf(0) }
    var onlyChanges by remember(pollId) { mutableStateOf(true) }
    val scope = rememberCoroutineScope()
    var busy by remember(pollId) { mutableStateOf(false) }
    var actionError by remember(pollId) { mutableStateOf<String?>(null) }
    var actionMessage by remember(pollId) { mutableStateOf<String?>(null) }
    var confirmation by remember(pollId) { mutableStateOf<PollAssignmentPreviewDto?>(null) }
    var restoring by remember(pollId) { mutableStateOf(false) }

    val transition = remember { MutableTransitionState(false).apply { targetState = true } }
    val close = { if (!busy) transition.targetState = false }
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    val setTabBarVisible by rememberUpdatedState(LocalFloatingTabBarVisibility.current)
    DisposableEffect(Unit) {
        setTabBarVisible(false)
        onDispose { setTabBarVisible(true) }
    }
    LaunchedEffect(transition.isIdle, transition.currentState, transition.targetState) {
        if (transition.isIdle && !transition.currentState && !transition.targetState) currentOnDismiss()
    }

    confirmation?.let { data ->
        circolareplus.design.AilaAlertDialog(
            onDismissRequest = { confirmation = null },
            title = { Text(if (restoring) "Ripristinare il calendario precedente?" else "Pubblicare il calendario rivisto?") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(AppTheme.Space12)) {
                Text(if (restoring) "Verranno ripristinati i posti e le date presenti prima della revisione. Il ripristino si ferma se nel frattempo sono cambiati dati, scambi o bonus."
                    else "${data.moved} studenti cambieranno data: ${data.improved} migliorerebbero e ${data.worsened} peggiorerebbero. Il nuovo calendario sarà visibile alla classe.")
                Text(if (data.bonusPolicy == "RECONCILE") "I bonus saranno riconciliati usando la fotografia iniziale, senza ripetere gli accrediti."
                    else "I saldi dei bonus attuali resteranno invariati: i dati storici disponibili non consentono una riconciliazione certa per questa modalità.")
                if (!restoring) Text("Gli scambi ancora in attesa saranno annullati. La versione precedente resterà disponibile per il ripristino.")
                val changedRows = remember(data, restoring) {
                    (if (restoring) data.restoreAssignments else data.assignments).filter { it.changed }
                }
                Column(Modifier.heightIn(max = 240.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(AppTheme.Space8)) {
                    changedRows.forEach { row ->
                        Text("${row.studentName}: ${formatDayMonth(row.beforeDate)} → ${formatDayMonth(row.afterDate)}")
                    }
                }
            } },
            confirmButton = { circolareplus.design.AilaTextButton(onClick = {
                confirmation = null
                busy = true
                actionError = null
                actionMessage = null
                scope.launch {
                    try {
                        if (restoring) restoreRevision?.invoke(data) else publishRevision?.invoke(data)
                        actionMessage = if (restoring) "Calendario precedente ripristinato." else "Calendario rivisto pubblicato."
                        refresh++
                    } catch (e: CancellationException) { throw e
                    } catch (e: Exception) { actionError = e.message ?: "Operazione non riuscita. Aggiorna e riprova."
                    } finally { busy = false }
                }
            }) { Text(if (restoring) "Ripristina" else "Pubblica") } },
            dismissButton = { circolareplus.design.AilaTextButton(onClick = { confirmation = null }) { Text("Annulla") } }
        )
    }
    LaunchedEffect(pollId, refresh) {
        loading = true
        error = null
        preview = null
        try { preview = loadPreview(null)
        } catch (e: CancellationException) { throw e
        } catch (e: Exception) { error = e.message ?: "Impossibile caricare il confronto. Riprova."
        } finally { loading = false }
    }
    val viewState: PollPreviewViewState = when {
        loading -> PollPreviewViewState.Loading
        error != null -> PollPreviewViewState.Error(error.orEmpty())
        preview != null -> PollPreviewViewState.Ready(preview!!)
        else -> PollPreviewViewState.Loading
    }
    Dialog(
        onDismissRequest = close,
        properties = DialogProperties(dismissOnClickOutside = false, usePlatformDefaultWidth = false)
    ) {
        Box(Modifier.fillMaxSize()) {
            AnimatedVisibility(
                visibleState = transition,
                modifier = Modifier.fillMaxSize(),
                enter = if (AppTheme.reduceMotion || AppTheme.liteEffects) fadeIn(ailaFadeSpec(AilaDuration.Quick))
                    else slideInVertically(ailaMoveSpec(AilaDuration.Standard)) { it } + fadeIn(ailaFadeSpec(AilaDuration.Quick)),
                exit = if (AppTheme.reduceMotion || AppTheme.liteEffects) fadeOut(ailaFadeSpec(AilaDuration.Quick))
                    else slideOutVertically(ailaMoveSpec(AilaDuration.Quick)) { it } + fadeOut(ailaFadeSpec(AilaDuration.Quick))
            ) {
                Surface(
                    color = if (AppTheme.isGlass) AppTheme.GlassBase else AppTheme.FullScreenDialogSurface,
                    modifier = Modifier.fillMaxSize().semantics { paneTitle = "Anteprima calendario" }
                ) {
                    Column(Modifier.fillMaxSize().appSafeDrawingPadding()) {
                        Row(Modifier.fillMaxWidth().padding(AppTheme.Space16), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(AppTheme.Space12)) {
                            AilaIconButton(contentDescription = "Chiudi anteprima", enabled = !busy, onClick = close) { tint -> AppIcons.ChevronLeft(color = tint) }
                            Column(Modifier.weight(1f)) {
                                Text("Anteprima calendario", style = MaterialTheme.typography.titleMedium, color = AppTheme.TextDark)
                                Text(subject, style = MaterialTheme.typography.bodySmall, color = AppTheme.TextMuted)
                            }
                            AilaIconButton(contentDescription = "Aggiorna confronto", enabled = !loading && !busy, onClick = { actionError = null; refresh++ }) { tint -> AppIcons.Refresh(color = tint) }
                        }
                        AnimatedContent(
                            targetState = viewState,
                            transitionSpec = {
                                if (AppTheme.reduceMotion || AppTheme.liteEffects) fadeIn(ailaFadeSpec(AilaDuration.Quick)) togetherWith fadeOut(ailaFadeSpec(AilaDuration.Quick))
                                else (fadeIn(ailaFadeSpec(AilaDuration.Quick)) + slideInVertically(ailaMoveSpec(AilaDuration.Quick)) { it / 24 }) togetherWith
                                    fadeOut(ailaFadeSpec(AilaDuration.Quick))
                            },
                            contentKey = { state ->
                                when (state) {
                                    PollPreviewViewState.Loading -> 0
                                    is PollPreviewViewState.Error -> 1
                                    is PollPreviewViewState.Ready -> 2
                                }
                            },
                            label = "pollPreviewState",
                            modifier = Modifier.weight(1f).fillMaxWidth()
                        ) { state ->
                            when (state) {
                                PollPreviewViewState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { circolareplus.design.AilaCircularProgress(color = AppTheme.PrimaryBlue) }
                                is PollPreviewViewState.Error -> Column(Modifier.fillMaxSize().padding(AppTheme.Space24), verticalArrangement = Arrangement.spacedBy(AppTheme.Space16)) {
                                    Text(state.message, color = AppTheme.TintRedInk)
                                    AilaPrimaryButton(text = "Riprova", onClick = { refresh++ })
                                }
                                is PollPreviewViewState.Ready -> {
                                    val generation = state.generation
                                    val data = remember(generation, basis) {
                                        (listOf(generation) + generation.comparisons).firstOrNull { it.basis == basis } ?: generation
                                    }
                                    val shown = remember(data, onlyChanges) {
                                        if (onlyChanges) data.assignments.filter { it.changed } else data.assignments
                                    }
                                    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(AppTheme.Space16), verticalArrangement = Arrangement.spacedBy(AppTheme.Space12)) {
                                        item(key = "preview-basis", contentType = "basis") {
                                            AilaCard(modifier = Modifier.animateItem()) {
                                                Column(Modifier.padding(AppTheme.Space16), verticalArrangement = Arrangement.spacedBy(AppTheme.Space8)) {
                                                    Text("Confronto prima della pubblicazione", color = AppTheme.TintBlueInk, fontWeight = FontWeight.SemiBold)
                                                    Text("Il confronto non cambia i dati finché non confermi la pubblicazione.", color = AppTheme.TextMuted)
                                                    Text(when (data.basis) {
                                                        "ORIGINAL" -> "Usa i voti e i bonus iniziali salvati al momento del calcolo."
                                                        "CURRENT_BONUSES" -> "Usa i bonus attuali, fissati quando generi questa anteprima."
                                                        else -> "Simulazione basata sui soli voti, senza bonus."
                                                    }, color = AppTheme.TextDark)
                                                    if (data.basis == "CURRENT_BONUSES") Text(
                                                        "I bonus restano fissi mentre guardi il confronto. Aggiorna genera una nuova simulazione con i valori di quel momento.",
                                                        color = AppTheme.TextMuted, style = MaterialTheme.typography.bodySmall)
                                                    if (!data.originalAvailable) Text(
                                                        "I bonus iniziali di questo vecchio calcolo non sono disponibili. I bonus attuali sono una simulazione, non una ricostruzione storica.",
                                                        color = AppTheme.TintAmberInk, style = MaterialTheme.typography.bodySmall)
                                                    if (data.historicalDataIncomplete) Text("Sono considerati soltanto gli studenti e i dati ancora presenti.", color = AppTheme.TintAmberInk)
                                                    if (data.acceptedSwaps > 0) Text("Il calendario attuale include ${data.acceptedSwaps} scambi accettati.", color = AppTheme.TextMuted)
                                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(AppTheme.Space8)) {
                                                        if (data.originalAvailable) FilterChip(enabled = !busy, selected = data.basis == "ORIGINAL", onClick = { basis = "ORIGINAL" }, label = { Text("Bonus iniziali") })
                                                        FilterChip(enabled = !busy, selected = data.basis == "CURRENT_BONUSES", onClick = { basis = "CURRENT_BONUSES" }, label = { Text("Bonus attuali") })
                                                        FilterChip(enabled = !busy, selected = data.basis == "VOTES_ONLY", onClick = { basis = "VOTES_ONLY" }, label = { Text("Solo voti") })
                                                    }
                                                }
                                            }
                                        }
                                        item(key = "preview-summary", contentType = "summary") {
                                            AilaCard(modifier = Modifier.animateItem()) {
                                                Column(Modifier.padding(AppTheme.Space16), verticalArrangement = Arrangement.spacedBy(AppTheme.Space8)) {
                                                    Text("Attuale → anteprima", style = MaterialTheme.typography.titleSmall, color = AppTheme.TextDark)
                                                    PreviewCount("Verdi", data.before.green, data.after.green)
                                                    PreviewCount("Gialli", data.before.yellow, data.after.yellow)
                                                    PreviewCount("Rossi chiari", data.before.redLight, data.after.redLight)
                                                    PreviewCount("Rossi scuri", data.before.redDark, data.after.redDark)
                                                    PreviewCount("Senza voto sulla data", data.before.missing, data.after.missing)
                                                    HorizontalDivider(color = AppTheme.Hairline)
                                                    Text("${data.moved} cambierebbero data · ${data.totalStudents - data.moved} resterebbero nella stessa data", color = AppTheme.TextDark)
                                                    Text("${data.improved} migliorerebbero · ${data.worsened} peggiorerebbero",
                                                        color = if (data.worsened > 0) AppTheme.TintRedInk else AppTheme.TintGreenInk)
                                                }
                                            }
                                        }
                                        item(key = "preview-actions", contentType = "actions") {
                                            Column(Modifier.animateItem(), verticalArrangement = Arrangement.spacedBy(AppTheme.Space8)) {
                                                actionMessage?.let { Text(it, color = AppTheme.TintGreenInk) }
                                                actionError?.let { Text(it, color = AppTheme.TintRedInk) }
                                                if (data.activeRevisionId != null && restoreRevision != null) {
                                                    Text("Questa revisione è pubblicata. Per pubblicare un confronto diverso, ripristina prima la versione precedente.", color = AppTheme.TextMuted)
                                                    if (data.canRestore && !busy && data.revisionToken != null) AilaSecondaryButton(
                                                        text = "Ripristina calendario precedente", modifier = Modifier.fillMaxWidth(),
                                                        onClick = { restoring = true; confirmation = data })
                                                    else Text(if (busy) "Operazione in corso…" else "Il ripristino automatico non è disponibile: dopo la pubblicazione sono cambiati dati o lo storico è incompleto.", color = AppTheme.TintAmberInk)
                                                } else if (data.canPublish && publishRevision != null && data.revisionToken != null) {
                                                    Text(if (data.bonusPolicy == "RECONCILE") "Pubblicando, i bonus saranno riconciliati con quelli iniziali."
                                                        else "Pubblicando, i saldi dei bonus attuali resteranno invariati.", color = AppTheme.TextMuted)
                                                    AilaPrimaryButton(text = if (busy) "Pubblicazione…" else "Pubblica calendario rivisto",
                                                        enabled = !busy && data.moved > 0, modifier = Modifier.fillMaxWidth(),
                                                        onClick = { restoring = false; confirmation = data })
                                                    if (data.moved == 0) Text("Nessuna data da modificare in questo confronto.", color = AppTheme.TextMuted)
                                                }
                                            }
                                        }
                                        item(key = "preview-filter", contentType = "filter") {
                                            Row(Modifier.fillMaxWidth().animateItem(), verticalAlignment = Alignment.CenterVertically) {
                                                Text(if (onlyChanges) "Date che cambierebbero" else "Tutti gli studenti", modifier = Modifier.weight(1f), color = AppTheme.TextDark)
                                                circolareplus.design.AilaTextButton(onClick = { onlyChanges = !onlyChanges }) { Text(if (onlyChanges) "Mostra tutti" else "Solo cambiamenti") }
                                            }
                                        }
                                        if (shown.isEmpty()) item(key = "preview-empty", contentType = "empty") {
                                            Text("Nessuna data cambierebbe con questa simulazione.", color = AppTheme.TextMuted, modifier = Modifier.animateItem())
                                        }
                                        itemsIndexed(shown, key = { _, it -> it.studentId }, contentType = { _, _ -> "student" }) { _, assignment ->
                                            Box(Modifier.animateItem()) {
                                                PreviewStudent(assignment)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewCount(label: String, before: Int, after: Int) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = AppTheme.TextMuted)
        Text("$before → $after", color = AppTheme.TextDark)
    }
}

private fun previewVoteLabel(vote: Int?) = when (vote) {
    50 -> "Verde"; 0 -> "Giallo · indifferente"; -60 -> "Rosso chiaro"; -300 -> "Rosso scuro"; else -> "Nessun voto espresso"
}

@Composable
private fun PreviewStudent(row: PollPreviewAssignmentDto) {
    AilaCard {
        Column(Modifier.padding(AppTheme.Space16), verticalArrangement = Arrangement.spacedBy(AppTheme.Space8)) {
            Text(row.studentName, style = MaterialTheme.typography.titleSmall, color = AppTheme.TextDark)
            Text("Bonus usato nel confronto: ${row.bonusUsed}", style = MaterialTheme.typography.bodySmall, color = AppTheme.TextMuted)
            Text("Attuale: ${formatDayMonth(row.beforeDate)} · ${previewVoteLabel(row.beforeVote)}", color = AppTheme.TextMuted)
            Text("Anteprima: ${formatDayMonth(row.afterDate)} · ${previewVoteLabel(row.afterVote)}", color = AppTheme.TextDark)
            Text(when (row.preferenceChange) { "IMPROVED" -> "Voto migliore sulla nuova data"; "WORSENED" -> "Voto peggiore sulla nuova data"; else -> "Punteggio equivalente" },
                color = when (row.preferenceChange) { "IMPROVED" -> AppTheme.TintGreenInk; "WORSENED" -> AppTheme.TintRedInk; else -> AppTheme.TextMuted },
                style = MaterialTheme.typography.bodySmall)
        }
    }
}
