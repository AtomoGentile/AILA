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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import circolareplus.design.*
import circolareplus.domain.model.PublishedSeatMap
import circolareplus.domain.model.User
import circolareplus.platform.localUtcOffsetMillis
import circolareplus.util.ITALIAN_MONTHS
import circolareplus.util.civilFromEpochMillis
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlin.time.Instant

private sealed interface HistoryViewState {
    data object Loading : HistoryViewState
    data class Error(val message: String) : HistoryViewState
    data object List : HistoryViewState
    data class Detail(val map: PublishedSeatMap) : HistoryViewState
}

/** Pubblicazioni condivise; soltanto i rappresentanti possono eliminarle. */
@Composable
fun SeatMapHistoryDialog(
    studentsMap: Map<String, User>,
    loadHistory: suspend () -> List<PublishedSeatMap>,
    canManage: Boolean,
    onDeleteMap: suspend (String) -> Unit,
    onClearHistory: suspend () -> Unit,
    onHistoryChanged: (List<PublishedSeatMap>) -> Unit,
    onDismiss: () -> Unit,
    onRequestManualReset: (() -> Unit)? = null
) {
    var editing by remember { mutableStateOf(false) }
    var creating by remember { mutableStateOf(false) }
    var relinkId by remember { mutableStateOf<String?>(null) }
    var history by remember { mutableStateOf<List<PublishedSeatMap>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var refresh by remember { mutableStateOf(0) }
    var selected by remember { mutableStateOf<PublishedSeatMap?>(null) }
    var pendingDelete by remember { mutableStateOf<PublishedSeatMap?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    var confirmManualReset by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var actionError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    val transition = remember { MutableTransitionState(false).apply { targetState = true } }
    val close = { if (!deleting) transition.targetState = false }
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    val setTabBarVisible by rememberUpdatedState(LocalFloatingTabBarVisibility.current)
    DisposableEffect(Unit) {
        setTabBarVisible(false)
        onDispose { setTabBarVisible(true) }
    }
    LaunchedEffect(transition.isIdle, transition.currentState, transition.targetState) {
        if (transition.isIdle && !transition.currentState && !transition.targetState) currentOnDismiss()
    }

    fun deletePublication(map: PublishedSeatMap?) {
        if (!canManage || deleting) return
        deleting = true
        actionError = null
        scope.launch {
            try {
                if (map == null) onClearHistory() else onDeleteMap(map.id)
                // Aggiorna subito dopo la conferma del server, anche se il ricaricamento
                // successivo fallisce: una pubblicazione eliminata non deve riapparire.
                history = if (map == null) emptyList() else history.filterNot { it.id == map.id }
                    .mapIndexed { index, entry -> entry.copy(mapIndex = index + 1) }
                selected = null
                onHistoryChanged(history)
                refresh++
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                actionError = "Eliminazione non riuscita: ${e.message}"
            } finally {
                deleting = false
            }
        }
    }
    LaunchedEffect(refresh) {
        loading = true
        error = null
        try {
            history = loadHistory()
            if (refresh > 0) onHistoryChanged(history)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = "Impossibile caricare lo storico. Controlla la connessione e riprova."
        } finally {
            loading = false
        }
    }
    val back: () -> Unit = { if (!deleting) { if (selected != null) selected = null else close() } }
    val viewState: HistoryViewState = when {
        loading -> HistoryViewState.Loading
        error != null -> HistoryViewState.Error(error.orEmpty())
        selected != null -> HistoryViewState.Detail(selected!!)
        else -> HistoryViewState.List
    }
    Dialog(
        onDismissRequest = back,
        properties = DialogProperties(dismissOnClickOutside = false, usePlatformDefaultWidth = false)
    ) {
        Box(Modifier.fillMaxSize()) {
            val lightMotion = AppTheme.reduceMotion || AppTheme.liteEffects
            AnimatedVisibility(
                visibleState = transition,
                modifier = Modifier.fillMaxSize(),
                enter = if (lightMotion) fadeIn(ailaFadeSpec())
                    else slideInVertically(ailaMoveSpec(AilaDuration.Standard)) { it } + fadeIn(ailaFadeSpec(AilaDuration.Quick)),
                exit = if (lightMotion) fadeOut(ailaFadeSpec(AilaDuration.Quick))
                    else slideOutVertically(ailaMoveSpec(AilaDuration.Quick)) { it } + fadeOut(ailaFadeSpec(AilaDuration.Quick))
            ) {
                val glass = AppTheme.isGlass
                Surface(
                    color = if (glass) AppTheme.GlassBase else AppTheme.FullScreenDialogSurface,
                    modifier = Modifier.fillMaxSize().semantics { paneTitle = "Storico mappe" }
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize()
                            .then(if (glass) Modifier.ailaGlassBackdrop() else Modifier)
                            .appSafeDrawingPadding()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(AppTheme.Space16),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(AppTheme.Space12)
                        ) {
                            AilaIconButton(contentDescription = "Indietro", enabled = !deleting, onClick = back) { tint ->
                                AppIcons.ChevronLeft(color = tint)
                            }
                            AnimatedContent(
                                targetState = selected != null,
                                transitionSpec = {
                                    fadeIn(ailaFadeSpec(AilaDuration.Quick)) togetherWith fadeOut(ailaFadeSpec(AilaDuration.Quick))
                                },
                                label = "historyHeaderTitle",
                                modifier = Modifier.weight(1f)
                            ) { showingDetail ->
                                Text(
                                    if (showingDetail) "Mappa pubblicata" else "Storico mappe",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = AppTheme.TextDark
                                )
                            }
                            if (canManage) circolareplus.design.AilaTextButton(onClick = { creating = true; editing = true }, enabled = !loading && !deleting) { Text("Aggiungi") }
                            AnimatedContent(
                                targetState = selected != null,
                                transitionSpec = {
                                    fadeIn(ailaFadeSpec(AilaDuration.Quick)) togetherWith fadeOut(ailaFadeSpec(AilaDuration.Quick))
                                },
                                label = "historyHeaderActions"
                            ) { showingDetail ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(AppTheme.Space8)
                                ) {
                                    if (showingDetail && canManage) circolareplus.design.AilaTextButton(
                                        onClick = { creating = false; editing = true },
                                        enabled = !deleting
                                    ) { Text("Modifica") }
                                    if (!showingDetail) AilaIconButton(
                                        contentDescription = "Aggiorna storico", enabled = !loading && !deleting,
                                        onClick = { refresh++ }
                                    ) { tint -> AppIcons.Refresh(color = tint) }
                                    if (showingDetail && canManage) AilaIconButton(
                                        contentDescription = "Elimina questa mappa", enabled = !loading && !deleting,
                                        onClick = { pendingDelete = selected }
                                    ) { tint -> AppIcons.Trash(color = tint) }
                                }
                            }
                        }
                        if (deleting) LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = AppTheme.PrimaryBlue)
                        actionError?.let { message ->
                            Text(message, color = AppTheme.TintRedInk,
                                modifier = Modifier.padding(horizontal = AppTheme.Space16, vertical = AppTheme.Space8))
                        }
                        AnimatedContent(
                            targetState = viewState,
                            contentKey = { state ->
                                when (state) {
                                    is HistoryViewState.Detail -> "detail-${state.map.id}"
                                    is HistoryViewState.Error -> "error"
                                    HistoryViewState.Loading -> "loading"
                                    HistoryViewState.List -> "list"
                                }
                            },
                            transitionSpec = {
                                val openingDetail = targetState is HistoryViewState.Detail && initialState !is HistoryViewState.Detail
                                val closingDetail = initialState is HistoryViewState.Detail && targetState !is HistoryViewState.Detail
                                when {
                                    openingDetail -> ailaPushTransition(forward = true)
                                    closingDetail -> ailaPushTransition(forward = false)
                                    else -> ailaTabTransition()
                                }
                            },
                            label = "seatMapHistoryBody",
                            modifier = Modifier.weight(1f).fillMaxWidth().clipToBounds()
                        ) { state ->
                            when (state) {
                                HistoryViewState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    circolareplus.design.AilaCircularProgress(color = AppTheme.PrimaryBlue)
                                }
                                is HistoryViewState.Error -> Column(
                                    Modifier.fillMaxSize().padding(AppTheme.Space24),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(AppTheme.Space16)
                                ) {
                                    Text(state.message, color = AppTheme.TextMuted)
                                    AilaPrimaryButton(text = "Riprova", onClick = { refresh++ })
                                }
                                is HistoryViewState.Detail -> {
                                    val entry = state.map
                                    var perspective by remember(entry.id) { mutableStateOf(circolareplus.platform.SeatMapPerspective.STUDENT) }
                                    val entryPubLabel = remember(entry.publishedAt) { publicationLabel(entry.publishedAt) }
                                    val (columns, cells) = remember(entry.id, perspective) { deskGridCells(entry.assignments, perspective) }
                                    Column(Modifier.fillMaxSize()) {
                                        Text(
                                            "Pubblicata il $entryPubLabel",
                                            modifier = Modifier.padding(horizontal = AppTheme.Space16, vertical = AppTheme.Space8),
                                            color = AppTheme.TextMuted, style = MaterialTheme.typography.bodyMedium
                                        )
                                        AilaSegmentedTabs(
                                            labels = listOf("Vista studenti", "Vista prof"),
                                            selectedIndex = if (perspective == circolareplus.platform.SeatMapPerspective.TEACHER) 1 else 0,
                                            onSelect = { index ->
                                                perspective = if (index == 1) circolareplus.platform.SeatMapPerspective.TEACHER
                                                else circolareplus.platform.SeatMapPerspective.STUDENT
                                            },
                                            modifier = Modifier.fillMaxWidth().padding(horizontal = AppTheme.Space16)
                                        )
                                        Column(Modifier.weight(1f).fillMaxWidth()) {
                                            val boardBanner: @Composable () -> Unit = {
                                                Surface(
                                                    color = AppTheme.TintBlue,
                                                    modifier = Modifier.fillMaxWidth().padding(horizontal = AppTheme.Space16, vertical = AppTheme.Space8)
                                                ) {
                                                    Text(
                                                        if (perspective == circolareplus.platform.SeatMapPerspective.TEACHER) "Lavagna e cattedra · Vista prof" else "Lavagna e cattedra",
                                                        modifier = Modifier.padding(AppTheme.Space12),
                                                        color = AppTheme.TintBlueInk,
                                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                                    )
                                                }
                                            }
                                            if (perspective == circolareplus.platform.SeatMapPerspective.STUDENT) boardBanner()
                                            LazyVerticalGrid(
                                                columns = GridCells.Fixed(columns),
                                                contentPadding = PaddingValues(AppTheme.Space16),
                                                horizontalArrangement = Arrangement.spacedBy(AppTheme.Space12),
                                                verticalArrangement = Arrangement.spacedBy(AppTheme.Space12),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                items(
                                                    count = cells.size,
                                                    key = { index ->
                                                        val cell = cells[index]
                                                        if (cell != null) "desk-${cell.value.row}-${cell.value.column}" else "empty-$index"
                                                    },
                                                    contentType = { index ->
                                                        val desk = cells[index]?.value
                                                        when {
                                                            desk == null -> "spacer"
                                                            desk.isVacantDesk -> "vacant"
                                                            else -> "desk"
                                                        }
                                                    }
                                                ) { index ->
                                                    val desk = cells[index]?.value
                                                    when {
                                                        desk == null -> Spacer(Modifier)
                                                        desk.isVacantDesk -> VacantDeskBlankSlot(desk)
                                                        else -> SeatMapDeskCard(desk, studentsMap, showThirdSeat = desk.hasThirdSeat)
                                                    }
                                                }
                                            }
                                            if (perspective == circolareplus.platform.SeatMapPerspective.TEACHER) boardBanner()
                                        }
                                    }
                                }
                                HistoryViewState.List -> {
                                    val orphanDeskMap = remember(history, studentsMap, canManage) {
                                        if (!canManage) emptyMap()
                                        else buildMap {
                                            for (map in history) {
                                                for (desk in map.assignments) {
                                                    val a = desk.studentAId
                                                    val b = desk.studentBId
                                                    val c = desk.studentCId
                                                    if (a != null && a !in studentsMap && a !in this) put(a, desk)
                                                    if (b != null && b !in studentsMap && b !in this) put(b, desk)
                                                    if (c != null && c !in studentsMap && c !in this) put(c, desk)
                                                }
                                            }
                                        }
                                    }
                                    val orphanIds = remember(orphanDeskMap) { orphanDeskMap.keys.toList() }
                                    val historyMeta = remember(history) {
                                        history.associate { map ->
                                            val label = publicationLabel(map.publishedAt)
                                            val occupied = map.assignments.sumOf {
                                                (if (it.studentAId != null) 1 else 0) +
                                                    (if (it.studentBId != null) 1 else 0) +
                                                    (if (it.studentCId != null) 1 else 0)
                                            }
                                            map.id to (label to occupied)
                                        }
                                    }
                                    LazyColumn(
                                        modifier = Modifier.fillMaxSize(),
                                        contentPadding = PaddingValues(AppTheme.Space16),
                                        verticalArrangement = Arrangement.spacedBy(AppTheme.Space12)
                                    ) {
                                        item(key = "history_note") {
                                            Text("Solo le mappe pubblicate contano per la rotazione. Le proposte e le modifiche non pubblicate sono escluse.",
                                                color = AppTheme.TextMuted, style = MaterialTheme.typography.bodyMedium)
                                        }
                                        if (history.isEmpty()) item(key = "history_empty") {
                                            Text("Nessuna mappa pubblicata nello storico.", color = AppTheme.TextMuted,
                                                modifier = Modifier.padding(vertical = AppTheme.Space24))
                                        }
                                        if (canManage) {
                                            items(orphanIds, key = { "orphan-$it" }) { oldId ->
                                                val desk = orphanDeskMap[oldId] ?: return@items
                                                AilaCard(modifier = Modifier.animateItem()) {
                                                    Column(Modifier.padding(AppTheme.Space12)) {
                                                        Text("Studente non più registrato · fila ${desk.row + 1}, banco ${desk.column + 1}", color = AppTheme.TextMuted)
                                                        circolareplus.design.AilaTextButton(onClick = { relinkId = oldId }) { Text("Collega allo studente registrato di nuovo") }
                                                    }
                                                }
                                            }
                                        }
                                        if (canManage && onRequestManualReset != null) item(key = "manual_reset") {
                                            AilaSecondaryButton(
                                                text = "Azzera rotazione file (reset manuale)",
                                                modifier = Modifier.fillMaxWidth().animateItem(),
                                                onClick = { if (!deleting) confirmManualReset = true }
                                            )
                                        }
                                        if (canManage && history.isNotEmpty()) item(key = "clear_history") {
                                            AilaDestructiveButton(
                                                text = if (deleting) "Eliminazione in corso…" else "Elimina storico mappe",
                                                modifier = Modifier.fillMaxWidth().animateItem(),
                                                onClick = { if (!deleting) confirmClear = true }
                                            )
                                        }
                                        itemsIndexed(history, key = { _, map -> map.id }) { index, map ->
                                            val meta = historyMeta[map.id]
                                            val pubLabel = meta?.first ?: publicationLabel(map.publishedAt)
                                            val occupied = meta?.second ?: 0
                                            AilaCard(
                                                modifier = Modifier.animateItem().ailaAppear(index),
                                                onClick = if (deleting) null else ({ selected = map })
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth().padding(AppTheme.Space16),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(AppTheme.Space12)
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(if (map.mapIndex == 1) "Mappa attuale" else "Mappa precedente ${map.mapIndex - 1}",
                                                            fontWeight = FontWeight.SemiBold, color = AppTheme.TextDark)
                                                        Text(pubLabel, color = AppTheme.TextMuted,
                                                            style = MaterialTheme.typography.bodySmall)
                                                        Text("$occupied studenti", color = AppTheme.TextMuted,
                                                            style = MaterialTheme.typography.bodySmall)
                                                    }
                                                    if (canManage) AilaIconButton(
                                                        contentDescription = "Elimina mappa del $pubLabel",
                                                        enabled = !deleting,
                                                        onClick = { pendingDelete = map }
                                                    ) { tint -> AppIcons.Trash(color = tint) }
                                                    AppIcons.ChevronRight(color = AppTheme.TextMuted)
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
        if (editing) HistoricalMapEditor(
            initial = if (creating) selected?.assignments ?: history.firstOrNull()?.assignments.orEmpty() else selected?.assignments.orEmpty(),
            studentsMap = studentsMap,
            isNew = creating,
            onDismiss = { editing = false },
            onSave = { layout, date ->
                circolareplus.data.AppContainer.seatMapRepository.saveHistoricalMap(if (creating) null else selected?.id, layout, date)
                editing = false
                selected = null
                refresh++
            }
        )
        relinkId?.let { previousId ->
            val relinkCandidates = remember(studentsMap) {
                studentsMap.values.filter { it.username.isNotBlank() }
            }
            circolareplus.design.AilaAlertDialog(onDismissRequest = { relinkId = null }, title = { Text("Collega account ricreato") },
                text = {
                    LazyColumn {
                        actionError?.let { message -> item(key = "relink_error") { Text(message, color = AppTheme.TintRedInk) } }
                        items(relinkCandidates, key = { it.id }) { student ->
                            circolareplus.design.AilaTextButton(enabled = !deleting, onClick = {
                                deleting = true
                                scope.launch {
                                    try {
                                        circolareplus.data.AppContainer.seatMapRepository.relinkStudent(previousId, student.id)
                                        relinkId = null
                                        selected = null
                                        refresh++
                                    } catch (e: CancellationException) { throw e
                                    } catch (e: Exception) { actionError = e.message
                                    } finally { deleting = false }
                                }
                            }) { Text("${student.firstName} ${student.lastName}") }
                        }
                    }
                }, confirmButton = { circolareplus.design.AilaTextButton(onClick = { relinkId = null }) { Text("Chiudi") } })
        }
        pendingDelete?.let { map ->
            val pendingPubLabel = remember(map.publishedAt) { publicationLabel(map.publishedAt) }
            AilaConfirmDialog(
                title = "Eliminare questa mappa?",
                message = "La pubblicazione del $pendingPubLabel non conterà più per la rotazione delle file. " +
                    (if (map.mapIndex == 1) "La mappa precedente, se presente, diventerà quella attuale. " else "") +
                    "L'azione non può essere annullata.",
                onDismiss = { pendingDelete = null },
                onConfirm = { pendingDelete = null; deletePublication(map) },
                confirmLabel = "Elimina"
            )
        }
        if (confirmManualReset && onRequestManualReset != null) AilaConfirmDialog(
            title = "Azzerare la rotazione delle file?",
            message = "Stai per aprire la richiesta di reset manuale del ciclo delle file per uno o più studenti. " +
                "Lo storico dei compagni di banco resterà invariato e il reset avrà effetto solo dopo le firme di 2 Rappresentanti e 1 Guardia di Sicurezza.",
            onDismiss = { confirmManualReset = false },
            onConfirm = {
                confirmManualReset = false
                onRequestManualReset()
            },
            confirmLabel = "Continua"
        )
        if (confirmClear) AilaConfirmDialog(
            title = "Eliminare lo storico?",
            message = "Tutte le mappe dell'archivio, compresa quella attualmente pubblicata, saranno eliminate. " +
                "L'algoritmo non terrà più conto delle disposizioni passate. L'azione non può essere annullata.",
            onDismiss = { confirmClear = false },
            onConfirm = { confirmClear = false; deletePublication(null) },
            confirmLabel = "Elimina"
        )
    }
}

/** D1 restituisce UTC senza suffisso: la data mostrata usa il fuso del dispositivo. */
@OptIn(kotlin.time.ExperimentalTime::class)
private fun publicationLabel(timestamp: String): String = runCatching {
    val normalized = if ('T' !in timestamp) timestamp.replace(' ', 'T') + "Z" else timestamp
    val millis = Instant.parse(normalized).toEpochMilliseconds()
    val localMillis = millis + localUtcOffsetMillis(millis)
    val date = civilFromEpochMillis(localMillis)
    val minutes = ((localMillis % 86_400_000L) / 60_000L).toInt()
    val time = "${(minutes / 60).toString().padStart(2, '0')}:${(minutes % 60).toString().padStart(2, '0')}"
    "${date.day} ${ITALIAN_MONTHS[date.month].lowercase()} ${date.year} · $time"
}.getOrElse { timestamp }
