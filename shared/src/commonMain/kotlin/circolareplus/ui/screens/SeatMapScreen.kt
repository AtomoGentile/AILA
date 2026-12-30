@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package circolareplus.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import circolareplus.algorithms.DeskAssignment
import circolareplus.algorithms.OptimizerWeights
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import circolareplus.algorithms.SeatMapRotationPolicy
import circolareplus.design.AilaPillTextField
import kotlinx.coroutines.CancellationException
import circolareplus.algorithms.SeatMapOptimizer
import circolareplus.design.AilaIconButton
import circolareplus.design.AilaCard
import circolareplus.design.AilaPrimaryButton
import circolareplus.design.AilaEmptyState
import circolareplus.design.AilaDot
import circolareplus.design.ailaAppear
import circolareplus.design.ailaFieldColors
import circolareplus.design.ailaPressable
import circolareplus.design.AilaScreenHeader
import circolareplus.design.AilaSegmentedTabs
import circolareplus.design.AilaTextButton
import circolareplus.design.nothingDisplayStyle
import circolareplus.design.AppIcons
import circolareplus.design.AppTheme
import circolareplus.design.GlassBase
import circolareplus.design.LocalFloatingTabBarVisibility
import circolareplus.design.ailaGlassBackdrop
import circolareplus.design.appSafeDrawingPadding
import circolareplus.domain.model.User
import circolareplus.domain.model.PublishedSeatMap
import circolareplus.platform.SeatMapPdfMode
import circolareplus.platform.SeatMapPerspective
import kotlinx.coroutines.launch

@Composable
fun SeatMapScreen(
    currentUserId: String,
    isRepresentative: Boolean,
    assignments: List<DeskAssignment>,
    studentsMap: Map<String, User>,
    isPreferencesOpen: Boolean,
    onOpenPreferences: (() -> Unit)? = null,
    /** Quanti hanno votato le preferenze; null finche' non e' stato caricato. */
    preferencesProgress: circolareplus.data.remote.dto.PreferencesProgressDto? = null,
    /** Fantocci della classe: studenti inventati che occupano un posto in mappa come tutti. */
    dummies: List<circolareplus.domain.model.SeatMapDummy> = emptyList(),
    showDummiesMenu: Boolean = true,
    /** True mentre il server crea o elimina un fantoccio: la gestione resta aperta ma non si ripreme. */
    isSavingDummy: Boolean = false,
    onAddDummy: (firstName: String, lastName: String) -> Unit = { _, _ -> },
    onDeleteDummy: (String) -> Unit = {},
    onTogglePreferencesWindow: (Boolean) -> Unit = {},
    onGenerateProposals: (OptimizerWeights, seatsPerDesk: Int, rowSeats: List<Int>, deskSlots: List<SeatMapOptimizer.DeskSlot>?) -> Unit = { _, _, _, _ -> },
    onDeletePublishedMap: suspend (String) -> Unit = {},
    onClearPublishedHistory: suspend () -> Unit = {},
    onPublishedHistoryChanged: (List<PublishedSeatMap>) -> Unit = {},
    isExportingPdf: Boolean = false,
    onExportPdf: () -> Unit = {},
    onExportPdfMode: ((SeatMapPdfMode) -> Unit)? = null,
    loadPublishedHistory: suspend () -> List<PublishedSeatMap> = { emptyList() },
    /** Proposte in calcolo: il pulsante mostra l'attesa e non si puo' ripremere. */
    isGeneratingProposals: Boolean = false,
    generationCompleted: Int = 0,
    onUseCurrentResult: (() -> Unit)? = null,
    generatedProposalsReady: Boolean = false,
    onShowGeneratedProposals: () -> Unit = {},
    loadRotationPolicy: suspend () -> SeatMapRotationPolicy = { SeatMapRotationPolicy() },
    onSaveRotationPolicy: suspend (SeatMapRotationPolicy) -> SeatMapRotationPolicy = { it },
    loadRotationResetRequests: (suspend () -> List<circolareplus.data.remote.dto.SeatRotationResetRequestDto>)? = null,
    onRequestRotationReset: (suspend (studentIds: List<String>, reason: String) -> Unit)? = null,
    onApproveRotationReset: (suspend (requestId: String) -> Boolean)? = null,
    onRejectRotationReset: (suspend (requestId: String) -> Unit)? = null,
    onOpenSimulation: (() -> Unit)? = null
) {
    var searchQuery by remember { mutableStateOf("") }
    var showHistory by remember { mutableStateOf(false) }
    var showManagement by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    var rotationResetRequests by remember { mutableStateOf<List<circolareplus.data.remote.dto.SeatRotationResetRequestDto>>(emptyList()) }
    var resetRequestsVersion by remember { mutableStateOf(0) }
    var perspective by remember { mutableStateOf(SeatMapPerspective.STUDENT) }
    LaunchedEffect(loadRotationResetRequests, resetRequestsVersion, showManagement) {
        val loader = loadRotationResetRequests ?: return@LaunchedEffect
        rotationResetRequests = runCatching { loader() }.getOrDefault(emptyList())
    }
    LaunchedEffect(showManagement, generatedProposalsReady) {
        if (generatedProposalsReady && !showManagement) onShowGeneratedProposals()
    }
    if (showResetDialog && onRequestRotationReset != null) {
        val sortedStudents = remember(studentsMap) {
            studentsMap.values.sortedWith(compareBy({ it.lastName.lowercase() }, { it.firstName.lowercase() }))
        }
        RotationResetRequestDialog(
            students = sortedStudents,
            onSubmit = { ids, reason ->
                onRequestRotationReset(ids, reason)
                resetRequestsVersion++
                showResetDialog = false
            },
            onDismiss = { showResetDialog = false }
        )
    }
    if (showHistory) SeatMapHistoryDialog(
        studentsMap = studentsMap,
        loadHistory = loadPublishedHistory,
        canManage = isRepresentative,
        onDeleteMap = onDeletePublishedMap,
        onClearHistory = onClearPublishedHistory,
        onHistoryChanged = onPublishedHistoryChanged,
        onDismiss = { showHistory = false },
        onRequestManualReset = if (isRepresentative && onRequestRotationReset != null) {
            {
                showHistory = false
                showResetDialog = true
            }
        } else null
    )
    if (showExportDialog && onExportPdfMode != null) {
        SeatMapPdfExportDialog(
            currentPerspective = perspective,
            onSelect = { mode ->
                showExportDialog = false
                onExportPdfMode(mode)
            },
            onDismiss = { showExportDialog = false }
        )
    }
    // Chi evidenziare nella mappa: "Il mio posto" o il compagno cercato. Prima il tasto era solo
    // un'icona di localizzazione (sembrava chiedere il GPS) e la ricerca non faceva nulla.
    var focusedStudentId by remember { mutableStateOf<String?>(null) }
    val gridState = rememberLazyGridState()
    val (deskColumns, deskCells) = remember(assignments, perspective) { deskGridCells(assignments, perspective) }
    val coroutineScope = rememberCoroutineScope()

    // Il compagno cercato: basta l'inizio del nome o del cognome (maiuscole indifferenti).
    val searchMatch: User? = remember(searchQuery, studentsMap, assignments) {
        val q = searchQuery.trim().lowercase()
        if (q.length < 2) null else {
            val seated = assignments.flatMap { listOfNotNull(it.studentAId, it.studentBId, it.studentCId) }.toSet()
            studentsMap.values
                .filter { it.id in seated }
                .firstOrNull { u ->
                    val full = "${u.firstName} ${u.lastName}".lowercase()
                    full.startsWith(q) || u.lastName.lowercase().startsWith(q) || full.contains(" $q")
                }
        }
    }
    val highlightedId = searchMatch?.id ?: focusedStudentId
    val highlightedDeskIndex = remember(highlightedId, assignments) {
        if (highlightedId == null) -1 else assignments.indexOfFirst {
            it.studentAId == highlightedId || it.studentBId == highlightedId || it.studentCId == highlightedId
        }
    }
    // L'indice assoluto del banco nella griglia tiene conto della barra cattedra (in fondo nella vista prof).
    fun scrollToDesk(deskIndex: Int) {
        if (deskIndex < 0 || AppTheme.isNothing) return
        coroutineScope.launch {
            val total = gridState.layoutInfo.totalItemsCount
            val trailingItems = if (perspective == SeatMapPerspective.TEACHER && assignments.isNotEmpty()) 1 else 0
            val cellIndex = deskCells.indexOfFirst { it?.index == deskIndex }.coerceAtLeast(0)
            val target = (total - trailingItems - deskCells.size + cellIndex).coerceAtLeast(0)
            gridState.animateScrollToItem(target)
        }
    }
    LaunchedEffect(searchMatch?.id) {
        if (searchMatch != null) scrollToDesk(highlightedDeskIndex)
    }

    // Pesi slider per Rappresentante (0.5x - 1.5x)
    var wSocial by remember { mutableStateOf(1.0f) }
    var wDiscipline by remember { mutableStateOf(1.0f) }
    var wDidactic by remember { mutableStateOf(1.0f) }
    // Banchi da coppia (2) o da trio (3): stesso algoritmo, vedi SeatMapOptimizer.optimize.
    var seatsPerDesk by remember { mutableStateOf(SeatMapOptimizer.SEATS_PER_DESK_PAIR) }
    // Disposizione dell'aula: automatica (3 banchi per fila) o personalizzata, con i posti di
    // ogni fila scelti dal Rappresentante (es. 8, 7, 7).
    val studentCount = studentsMap.size
    var customLayout by remember { mutableStateOf(false) }
    // La preferenza di capienza fa parte della chiave dello stato: se resta fuori,
    // Compose conserva gli slot creati in modalità coppia anche dopo aver selezionato "Trii".
    // In quel caso la schermata mostra la nuova preferenza ma il generatore riceve ancora slot
    // da 2 posti, quindi produce soltanto coppie.
    var customDeskSlots by remember(studentCount, seatsPerDesk) {
        mutableStateOf(SeatMapOptimizer.rectangularDeskSlots(defaultRowSeats(studentCount), seatsPerDesk))
    }
    var deskPositionsEdited by remember(studentCount, seatsPerDesk) { mutableStateOf(false) }
    // Una disposizione pubblicata usa banchi da trio se un banco ha capienza 3 (campo `seats`,
    // salvato nel JSON) o, per le mappe vecchie senza il campo, un terzo occupante.

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.BackgroundLight)
    ) {
        // Intestazione chiara comune (design AILA), con l'azione rapida a destra.
        AilaScreenHeader(
            title = "Mappa Posti",
            action = {
                Row(horizontalArrangement = Arrangement.spacedBy(AppTheme.Space8)) {
                    AilaIconButton(contentDescription = "Storico mappe pubblicate", onClick = { showHistory = true }) { tint ->
                        AppIcons.History(modifier = Modifier.size(19.dp), color = tint)
                    }
                    // Esporta la disposizione pubblicata in PDF (disegno del layout, non solo
                    // testo): utile a chiunque veda la mappa, non solo al Rappresentante.
                    if (assignments.isNotEmpty()) {
                        AilaIconButton(
                            contentDescription = if (isExportingPdf) "Sto generando il PDF" else "Esporta la mappa in PDF",
                            onClick = {
                                if (onExportPdfMode != null) showExportDialog = true else onExportPdf()
                            },
                            enabled = !isExportingPdf
                        ) { tint ->
                            AppIcons.Download(modifier = Modifier.size(19.dp), color = tint)
                        }
                    }
                }
            }
        )

        // Tutto dentro un'unica griglia scorrevole: prima intestazione, ricerca, pannello e
        // cattedra stavano in una Column fissa e solo i banchi scorrevano, quindi con il pannello
        // del rappresentante aperto il fondo della schermata veniva tagliato via.
        val searchBlock: @Composable () -> Unit = {

        // Ricerca compagno: evidenzia il suo banco e ci scorre sopra. "Il mio posto" sta dentro
        // la barra, a destra: prima era un pulsante grande su una riga a sé, che occupava spazio
        // e sembrava staccato dalla ricerca pur facendo la stessa cosa (evidenziare un banco).
        val isShowingMine = focusedStudentId == currentUserId && searchQuery.isEmpty()
        val onToggleMySeat: () -> Unit = {
            searchQuery = ""
            if (focusedStudentId == currentUserId) {
                focusedStudentId = null
            } else {
                focusedStudentId = currentUserId
                scrollToDesk(assignments.indexOfFirst {
                    it.studentAId == currentUserId || it.studentBId == currentUserId || it.studentCId == currentUserId
                })
            }
        }
        Column(modifier = Modifier.fillMaxWidth().padding(if(AppTheme.isNothing)20.dp else AppTheme.Space16)) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = {
                    searchQuery = it
                    if (it.isNotEmpty()) focusedStudentId = null
                },
                placeholder = { Text("Cerca un compagno...", style = MaterialTheme.typography.bodyMedium, maxLines = 1) },
                leadingIcon = { AppIcons.Search(modifier = Modifier.size(18.dp), color = AppTheme.TextMuted) },
                trailingIcon = {
                    // Mentre si scrive c'è la X per svuotare; a campo vuoto, "Il mio posto".
                    AnimatedContent(
                        targetState = searchQuery.isNotEmpty(),
                        // Prima il contenitore si ridimensionava (pillola larga -> X piccola)
                        // tagliando i due elementi a meta' della dissolvenza. Ora non si ritaglia,
                        // la misura segue una molla e i due si scambiano con scala + dissolvenza.
                        transitionSpec = {
                            (fadeIn(circolareplus.design.ailaFadeSpec(180, delayMillis = 60)) +
                                scaleIn(circolareplus.design.ailaSpatialSpring(), initialScale = 0.6f)) togetherWith
                                (fadeOut(circolareplus.design.ailaFadeSpec(90)) + scaleOut(circolareplus.design.ailaMoveSpec(120), targetScale = 0.6f)) using
                                androidx.compose.animation.SizeTransform(clip = false) { _, _ ->
                                    circolareplus.design.ailaSpatialSpring()
                                }
                        },
                        contentAlignment = Alignment.CenterEnd,
                        label = "searchTrailing"
                    ) { typing ->
                        when {
                            typing -> Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .ailaPressable(pressedScale = 0.88f) { searchQuery = "" },
                                contentAlignment = Alignment.Center
                            ) {
                                AppIcons.Close(modifier = Modifier.size(16.dp), color = AppTheme.TextMuted)
                            }
                            assignments.isNotEmpty() -> MySeatPill(
                                active = isShowingMine,
                                onClick = onToggleMySeat
                            )
                            else -> Spacer(modifier = Modifier.size(1.dp))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(AppTheme.CardCornerRadius),
                colors = ailaFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            val status = when {
                searchQuery.trim().length >= 2 && searchMatch == null -> "Nessun compagno trovato"
                highlightedId != null && highlightedDeskIndex < 0 -> "Nessun posto assegnato"
                highlightedId != null -> {
                    val d = assignments[highlightedDeskIndex]
                    val who = if (highlightedId == currentUserId) "Sei" else "${studentsMap[highlightedId]?.firstName ?: "Il compagno"} è"
                    "$who in fila ${d.row + 1}, colonna ${d.column + 1}"
                }
                else -> null
            }
            // Tiene l'ultimo testo mostrato: durante l'animazione d'uscita status e' gia' null, e
            // senza questo la riga si svuoterebbe prima di chiudersi.
            val lastStatus = remember { arrayOf("") }
            if (status != null) lastStatus[0] = status
            val found = !lastStatus[0].startsWith("Nessun")
            // L'esito compare e scompare con un'animazione invece di spingere di colpo la mappa.
            AnimatedVisibility(
                visible = status != null,
                // Si apre con la molla dello stile e il testo compare quando c'e' gia' spazio,
                // invece di sovrapporsi all'apertura.
                enter = expandVertically(circolareplus.design.ailaSpatialSpring()) +
                    fadeIn(circolareplus.design.ailaFadeSpec(200, delayMillis = 80)),
                exit = fadeOut(circolareplus.design.ailaFadeSpec(100)) + shrinkVertically(circolareplus.design.ailaSpatialSpring())
            ) {
                Row(
                    modifier = Modifier.padding(top = AppTheme.Space8),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppIcons.Locate(
                        modifier = Modifier.size(14.dp),
                        color = if (found) AppTheme.TintAmberInk else AppTheme.TextFaint
                    )
                    Spacer(modifier = Modifier.width(AppTheme.Space8))
                    // Cambiando compagno cercato il testo scorre al nuovo invece di cambiare di colpo.
                    AnimatedContent(
                        targetState = lastStatus[0],
                        transitionSpec = {
                            (fadeIn(circolareplus.design.ailaFadeSpec(180)) + slideInVertically(circolareplus.design.ailaSpatialSpring()) { it / 2 }) togetherWith
                                (fadeOut(circolareplus.design.ailaFadeSpec(100)) + slideOutVertically(circolareplus.design.ailaMoveSpec(140)) { -it / 2 })
                        },
                        label = "seatStatusText"
                    ) { text ->
                        Text(
                            text = text,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (!text.startsWith("Nessun")) AppTheme.TextDark else AppTheme.TextMuted
                        )
                    }
                }
            }
        }
        }
        val adminPanel: @Composable () -> Unit = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val windowColor by animateColorAsState(
                        targetValue = if (isPreferencesOpen) AppTheme.PollGreen else AppTheme.PollDarkRed,
                        animationSpec = circolareplus.design.ailaColorSpec(),
                        label = "prefWindowColor"
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        AilaDot(color = windowColor)
                        Spacer(modifier = Modifier.width(AppTheme.Space8))
                        AnimatedContent(
                            targetState = isPreferencesOpen,
                            transitionSpec = {
                                (fadeIn(circolareplus.design.ailaFadeSpec(200)) + slideInVertically(circolareplus.design.ailaMoveSpec(220)) { it / 2 }) togetherWith
                                    (fadeOut(circolareplus.design.ailaFadeSpec(120)) + slideOutVertically(circolareplus.design.ailaMoveSpec(160)) { -it / 2 })
                            },
                            label = "prefWindowLabel"
                        ) { open ->
                            Text(
                                text = if (open) "Preferenze: APERTE" else "Preferenze: CHIUSE",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = windowColor
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(AppTheme.Space8))
                    AilaPrimaryButton(
                        text = if (isPreferencesOpen) "Chiudi votazione" else "Apri votazione",
                        onClick = { onTogglePreferencesWindow(!isPreferencesOpen) },
                        compact = true
                    )
                }

                if (preferencesProgress != null && preferencesProgress.totalStudents > 0) {
                    Spacer(modifier = Modifier.height(AppTheme.Space8))
                    PreferencesProgressBlock(progress = preferencesProgress)
                }

                if (showDummiesMenu) {
                    Spacer(modifier = Modifier.height(AppTheme.Space12))
                    DummiesBlock(
                        dummies = dummies,
                        isSaving = isSavingDummy,
                        onAdd = onAddDummy,
                        onDelete = onDeleteDummy
                    )
                    Spacer(modifier = Modifier.height(AppTheme.Space12))
                }

                Spacer(Modifier.height(AppTheme.Space12))
                SeatMapRotationSettings(
                    load = loadRotationPolicy,
                    save = onSaveRotationPolicy,
                    generating = isGeneratingProposals
                )
                if (rotationResetRequests.isNotEmpty() && onApproveRotationReset != null && onRejectRotationReset != null) {
                    Spacer(Modifier.height(AppTheme.Space12))
                    RotationResetRequestsPanel(
                        requests = rotationResetRequests,
                        studentsMap = studentsMap,
                        onApprove = { id ->
                            onApproveRotationReset(id)
                            resetRequestsVersion++
                        },
                        onReject = { id ->
                            onRejectRotationReset(id)
                            resetRequestsVersion++
                        }
                    )
                }
                Spacer(Modifier.height(AppTheme.Space12))

                // Pesi dell'algoritmo. **C'era un solo slider per tre pesi**: quello del peso
                // sociale. Gli altri due comparivano nell'etichetta ma non erano regolabili in
                // nessun modo — restavano a 1.0x qualunque cosa si facesse. Ora ognuno ha il
                // suo cursore, e sotto c'è scritto cosa cambia.
                WeightSlider(
                    label = "Preferenze sociali",
                    help = "Quanto contano le simpatie e le antipatie dichiarate dai compagni",
                    value = wSocial,
                    onValueChange = { wSocial = it }
                )
                WeightSlider(
                    label = "Disciplina",
                    help = "Quanto pesa separare chi fa chiasso",
                    value = wDiscipline,
                    onValueChange = { wDiscipline = it }
                )
                WeightSlider(
                    label = "Didattica",
                    help = "Quanto pesa affiancare chi va bene a chi fa più fatica",
                    value = wDidactic,
                    onValueChange = { wDidactic = it }
                )

                Spacer(modifier = Modifier.height(AppTheme.Space8))

                // Banchi da coppia o da trio: stesso algoritmo (stesse funzioni di
                // punteggio, applicate a tutte le coppie del banco), cambia solo quante
                // persone ci mette insieme.
                Text(
                    text = if (customLayout) "Tipo di banco preferito" else "Posti per banco",
                    style = MaterialTheme.typography.labelLarge,
                    color = AppTheme.TextDark
                )
                Spacer(modifier = Modifier.height(AppTheme.Space4))
                // Selettore a pillole (connected button group in Material, segmented
                // control in Glass) invece di due riquadri separati.
                val seatOptions = listOf(SeatMapOptimizer.SEATS_PER_DESK_PAIR, SeatMapOptimizer.SEATS_PER_DESK_TRIO)
                AilaSegmentedTabs(
                    labels = listOf("Coppie (2)", "Trii (3)"),
                    selectedIndex = seatOptions.indexOf(seatsPerDesk).coerceAtLeast(0),
                    onSelect = { index -> seatsPerDesk = seatOptions[index] },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(AppTheme.Space12))

                // Disposizione dell'aula: automatica oppure scelta fila per fila.
                Text(
                    text = "Disposizione dell'aula",
                    style = MaterialTheme.typography.labelLarge,
                    color = AppTheme.TextDark
                )
                Spacer(modifier = Modifier.height(AppTheme.Space4))
                AilaSegmentedTabs(
                    labels = listOf("Automatica", "Personalizzata"),
                    selectedIndex = if (customLayout) 1 else 0,
                    onSelect = {
                        customLayout = it == 1
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                val layoutOk = !customLayout || (customDeskSlots.sumOf { it.seats } >= studentCount &&
                    customDeskSlots.groupBy { it.row }.values.all { row -> row.any { it.seats > 0 } })
                if (customLayout) {
                    Spacer(modifier = Modifier.height(AppTheme.Space8))
                    DeskPositionsEditor(
                        slots = customDeskSlots,
                        onChange = { customDeskSlots = it; deskPositionsEdited = true },
                        studentCount = studentCount,
                        preferredDeskSeats = seatsPerDesk
                    )
                }

                Spacer(modifier = Modifier.height(AppTheme.Space16))

                if (isGeneratingProposals) {
                    SeatMapGenerationProgress(generationCompleted)
                    onUseCurrentResult?.let { useResult ->
                        AilaTextButton(onClick = useResult) { Text("Usa questo risultato") }
                    }
                    Spacer(Modifier.height(AppTheme.Space12))
                }
                if (onOpenSimulation != null && !isGeneratingProposals) {
                    circolareplus.design.AilaSecondaryButton(
                        text = "Simula mesi futuri",
                        onClick = {
                            showManagement = false
                            onOpenSimulation()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(AppTheme.Space12))
                }
                AilaPrimaryButton(
                    text = if (isGeneratingProposals) "Ricerca in corso…" else "Cerca le migliori proposte",
                    enabled = !isGeneratingProposals && !generatedProposalsReady && layoutOk,
                    // Mentre calcola: la forma che cambia (Material) o i puntini (Glass),
                    // invece di un pulsante che non reagisce per qualche secondo.
                    icon = if (isGeneratingProposals) {
                        { _ ->
                            if (AppTheme.isGlass) {
                                androidx.compose.material3.CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = AppTheme.PrimaryBlue
                                )
                            } else {
                                circolareplus.design.AilaMorphingLoader(size = 18.dp, color = AppTheme.PrimaryBlue)
                            }
                        }
                    } else null,
                    onClick = {
                        onGenerateProposals(
                            OptimizerWeights(
                                wSocial = wSocial.toDouble(),
                                wDiscipline = wDiscipline.toDouble(),
                                wDidactic = wDidactic.toDouble()
                            ),
                            seatsPerDesk,
                            if (customLayout) customDeskSlots.groupBy { it.row }.entries.sortedBy { it.key }.map { entry -> entry.value.sumOf { it.seats } } else emptyList(),
                            if (customLayout) customDeskSlots else null
                        )
                    },
                    fillMaxWidth = true
                )
            }
        }
        if (isRepresentative && showManagement) {
            SeatMapManagementScreen(
                closeRequested = generatedProposalsReady,
                onClosed = { showManagement = false },
                content = adminPanel
            )
        }
        val voteAction = onOpenPreferences.takeIf { isPreferencesOpen }
        val searchOrVote: @Composable () -> Unit = {
            if (voteAction != null) {
                AilaPrimaryButton(
                    text = "Vota",
                    onClick = voteAction,
                    modifier = Modifier.padding(if (AppTheme.isNothing) 20.dp else AppTheme.Space16),
                    fillMaxWidth = true,
                    large = true
                )
            } else {
                searchBlock()
            }
        }
        val controlsPanel: @Composable () -> Unit = {
            AilaCard(modifier = Modifier.ailaAppear(0)) {
                searchOrVote()
                if (assignments.isNotEmpty()) {
                    AilaSegmentedTabs(
                        labels = listOf("Vista studenti", "Vista prof"),
                        selectedIndex = if (perspective == SeatMapPerspective.TEACHER) 1 else 0,
                        onSelect = { index ->
                            perspective = if (index == 1) SeatMapPerspective.TEACHER else SeatMapPerspective.STUDENT
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = AppTheme.Space16,
                                end = AppTheme.Space16,
                                bottom = if (isRepresentative) AppTheme.Space8 else AppTheme.Space16
                            )
                    )
                }
                if (isRepresentative) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = AppTheme.Space16),
                        horizontalArrangement = Arrangement.End
                    ) {
                        AilaTextButton(onClick = { showManagement = true }) { Text("Gestione") }
                    }
                }
            }
            if (rotationResetRequests.isNotEmpty() && onApproveRotationReset != null && onRejectRotationReset != null) {
                Spacer(Modifier.height(AppTheme.Space12))
                RotationResetRequestsPanel(
                    requests = rotationResetRequests,
                    studentsMap = studentsMap,
                    onApprove = { id ->
                        onApproveRotationReset(id)
                        resetRequestsVersion++
                    },
                    onReject = { id ->
                        onRejectRotationReset(id)
                        resetRequestsVersion++
                    }
                )
            }
        }
        if (AppTheme.isNothing) {
            NothingSeatMapContent(
                assignments = assignments,
                studentsMap = studentsMap,
                focusedStudentId = highlightedId,
                representative = isRepresentative,
                generating = isGeneratingProposals,
                onManage = { showManagement = true },
                controls = searchOrVote,
                perspective = perspective,
                onPerspectiveChange = { perspective = it },
                modifier = Modifier.weight(1f)
            )
        } else {
        // Tablet e iPad larghi: ricerca e pannello del Rappresentante in una colonna a sinistra,
        // la mappa dell'aula a destra, sempre in vista mentre si regolano i pesi o si cerca.
        val wide = circolareplus.design.LocalWideLayout.current
        Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
        if (wide) {
            Column(
                modifier = Modifier
                    .width(360.dp)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .padding(
                        start = AppTheme.Space16,
                        top = AppTheme.Space16,
                        bottom = AppTheme.Space32 + circolareplus.design.LocalBottomBarPadding.current
                    ),
                verticalArrangement = Arrangement.spacedBy(AppTheme.Space12)
            ) {
                controlsPanel()
            }
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(deskColumns),
            horizontalArrangement = Arrangement.spacedBy(AppTheme.Space12),
            verticalArrangement = Arrangement.spacedBy(AppTheme.Space12),
            contentPadding = PaddingValues(
                start = AppTheme.Space16,
                end = AppTheme.Space16,
                top = AppTheme.Space16,
                bottom = AppTheme.Space32 + circolareplus.design.LocalBottomBarPadding.current
            ),
            state = gridState,
            modifier = Modifier.weight(1f).fillMaxHeight()
        ) {
        fullRow {
            SectionFeatureCard(
                title="La tua aula",
                description = when {
                    voteAction != null -> "La votazione per i posti è aperta."
                    assignments.isEmpty() -> "Prima di assegnare i posti si raccolgono le preferenze."
                    else -> "Cerca un compagno o trova il tuo posto. Nell’intestazione trovi lo storico e l’esportazione."
                },
                badge=if(assignments.isNotEmpty()) "${assignments.size} banchi · disposizione pubblicata" else "In attesa della disposizione",
                icon={AppIcons.Chair(Modifier.size(24.dp),MaterialTheme.colorScheme.tertiary)}
            )
        }
        if (!wide) {
            fullRow { controlsPanel() }
        }

        val boardBanner: @Composable () -> Unit = {
            Box(
                modifier = Modifier
                    .ailaAppear(2)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(AppTheme.SmallElementRadius))
                    .communitySurface(RoundedCornerShape(AppTheme.SmallElementRadius), MaterialTheme.colorScheme.secondary)
                    .padding(vertical = AppTheme.Space16),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (perspective == SeatMapPerspective.TEACHER) "Lavagna e cattedra · Vista prof" else "Lavagna e cattedra",
                    style = MaterialTheme.typography.labelMedium,
                    color = AppTheme.TextDark
                )
            }
        }

        // Cattedra & Lavagna: in alto nella vista studenti, in fondo nella vista prof (ruotata di 180°).
        if (perspective == SeatMapPerspective.STUDENT || assignments.isEmpty()) {
            fullRow { boardBanner() }
        }

        // Banchi. Se non c'è ancora nessuna disposizione pubblicata la griglia restava
        // semplicemente vuota, senza spiegare perché: ora c'è uno stato vuoto esplicito.
        if (assignments.isEmpty()) {
            fullRow {
                SectionEmptyCard(
                    title="Nessuna mappa pubblicata",
                    description=if(isRepresentative) "Apri Gestione per raccogliere le preferenze o pubblicare i posti." else "Il rappresentante non ha ancora pubblicato i posti.",
                    icon={AppIcons.Chair(Modifier.size(28.dp),MaterialTheme.colorScheme.onSecondaryContainer)}
                )
            }
        }

            itemsIndexed(
                items = deskCells,
                key = { cellIndex, cell ->
                    if (cell != null) "desk-${cell.value.row}-${cell.value.column}" else "empty-$cellIndex"
                },
                contentType = { _, cell ->
                    when {
                        cell == null -> "spacer"
                        cell.value.isVacantDesk -> "vacant"
                        else -> "desk"
                    }
                }
            ) { _, cell ->
                if (cell != null) {
                    val desk = cell.value
                    if (desk.isVacantDesk) {
                        // v1.1.6: banco senza occupanti della disposizione completa — fuori
                        // dall'editor non si vede: resta solo un "buco bianco" nella griglia,
                        // che però mantiene le sue celle e non sposta le coppie vicine.
                        VacantDeskBlankSlot(desk = desk)
                    } else {
                        val isFocusedDesk = highlightedId != null && cell.index == highlightedDeskIndex
                        val focusedSeatIndex = if (isFocusedDesk) {
                            when {
                                desk.studentAId == highlightedId -> 0
                                desk.studentBId == highlightedId -> 1
                                desk.hasThirdSeat && desk.studentCId == highlightedId -> 2
                                else -> -1
                            }
                        } else -1
                        SeatMapDeskCard(
                            desk = desk,
                            studentsMap = studentsMap,
                            showThirdSeat = desk.hasThirdSeat,
                            canFocus = true,
                            isFocusedDesk = isFocusedDesk,
                            focusedSeatIndex = focusedSeatIndex
                        )
                    }
                } else {
                    Spacer(modifier = Modifier)
                }
            }

            if (perspective == SeatMapPerspective.TEACHER && assignments.isNotEmpty()) {
                fullRow { boardBanner() }
            }
        }
        }
        }
    }


}

/**
 * "Il mio posto", dentro la barra di ricerca della mappa: pillola che si accende (gradiente del
 * brand) quando il proprio banco e' evidenziato e si spegne al secondo tocco.
 */
@Composable
private fun SeatMapManagementScreen(
    closeRequested: Boolean,
    onClosed: () -> Unit,
    content: @Composable () -> Unit
) {
    val transition = remember { MutableTransitionState(false).apply { targetState = true } }
    val close = { transition.targetState = false }
    val currentOnClosed by rememberUpdatedState(onClosed)
    val setTabBarVisible by rememberUpdatedState(LocalFloatingTabBarVisibility.current)
    DisposableEffect(Unit) {
        setTabBarVisible(false)
        onDispose { setTabBarVisible(true) }
    }
    LaunchedEffect(closeRequested) {
        if (closeRequested) close()
    }
    LaunchedEffect(transition.isIdle, transition.currentState, transition.targetState) {
        if (transition.isIdle && !transition.currentState && !transition.targetState) currentOnClosed()
    }

    Dialog(onDismissRequest = close, properties = DialogProperties(
        dismissOnClickOutside = false, usePlatformDefaultWidth = false
    )) {
        Box(Modifier.fillMaxSize()) {
            AnimatedVisibility(
                visibleState = transition,
                modifier = Modifier.fillMaxSize(),
                enter = if (AppTheme.reduceMotion) fadeIn() else slideInVertically { it },
                exit = if (AppTheme.reduceMotion) fadeOut() else slideOutVertically { it }
            ) {
                val glass = AppTheme.isGlass
                Surface(
                    modifier = Modifier.fillMaxSize().semantics { paneTitle = "Gestione aula" },
                    color = if (glass) AppTheme.GlassBase else AppTheme.BackgroundLight
                ) {
                    Column(
                        Modifier.fillMaxSize()
                            .then(if (glass) Modifier.ailaGlassBackdrop() else Modifier)
                            .appSafeDrawingPadding()
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Gestione aula",
                                modifier = Modifier.weight(1f),
                                style = if (AppTheme.isNothing) nothingDisplayStyle(28, 38) else MaterialTheme.typography.titleLarge,
                                color = AppTheme.TextDark
                            )
                            AilaIconButton("Chiudi gestione aula", close) {
                                AppIcons.Close(Modifier.size(18.dp), it)
                            }
                        }
                        Column(
                            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                                .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(AppTheme.Space16)
                        ) {
                            content()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MySeatPill(active: Boolean, onClick: () -> Unit) {
    val ink by animateColorAsState(
        if (active && AppTheme.isNothing) AppTheme.BackgroundLight else if (active) Color.White else AppTheme.TintBlueInk, circolareplus.design.ailaColorSpec(), label = "mySeatInk"
    )
    val fill by animateFloatAsState(if (active) 1f else 0f, circolareplus.design.ailaMoveSpec(220), label = "mySeatFill")
    Row(
        modifier = Modifier
            .padding(end = AppTheme.Space8)
            .ailaPressable(pressedScale = 0.92f, onClick = onClick)
            .clip(RoundedCornerShape(50))
            .background(AppTheme.TintBlue)
            .drawBehind {
                // Il gradiente sfuma dentro sopra il fondo chiaro invece di scattare.
                drawRect(brush = AppTheme.PrimaryGradient, alpha = fill)
            }
            .semantics { contentDescription = if (active) "Nascondi il mio posto" else "Trova il mio posto" }
            .padding(horizontal = AppTheme.Space12, vertical = AppTheme.Space8),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIcons.Chair(modifier = Modifier.size(15.dp), color = ink)
        Spacer(modifier = Modifier.width(AppTheme.Space8))
        Text(text = "Il mio posto", style = MaterialTheme.typography.labelMedium, color = ink, maxLines = 1)
    }
}

/**
 * Chi ha gia' votato le preferenze e chi no, per il Rappresentante: una barra con il conteggio e,
 * finche' manca qualcuno, i nomi da sollecitare. Quando hanno votato tutti lo dice, e' il
 * momento di calcolare le proposte.
 */
@Composable
private fun PreferencesProgressBlock(progress: circolareplus.data.remote.dto.PreferencesProgressDto) {
    val total = progress.totalStudents
    val voted = progress.votedCount.coerceIn(0, total)
    val targetFraction = if (total == 0) 0f else voted.toFloat() / total
    // La barra si riempie invece di comparire gia' piena: si vede che il conteggio e' cambiato.
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { started = true }
    val fraction by animateFloatAsState(
        targetValue = if (started) targetFraction else 0f,
        animationSpec = circolareplus.design.ailaMoveSpec(600, easing = FastOutSlowInEasing),
        label = "prefProgress"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(AppTheme.SmallElementRadius))
            .background(
                when {
                    progress.allVoted -> AppTheme.TintGreen
                    AppTheme.isGlass -> AppTheme.FieldSurface
                    // Material: "surface container highest", pieno e senza bordo.
                    AppTheme.isDarkMode -> Color(0xFF2E3138)
                    else -> Color(0xFFE1E3EE)
                }
            )
            .then(
                if (AppTheme.isGlass || progress.allVoted) Modifier.border(
                    1.dp,
                    if (progress.allVoted) AppTheme.PollGreen else AppTheme.FieldOutline,
                    RoundedCornerShape(AppTheme.SmallElementRadius)
                ) else Modifier
            )
            .padding(AppTheme.Space12)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (progress.allVoted) "Hanno votato tutti" else "Hanno votato $voted su $total",
                style = MaterialTheme.typography.labelLarge,
                color = if (progress.allVoted) AppTheme.TintGreenInk else AppTheme.TextDark
            )
            Text(
                text = if (progress.allVoted) "$voted/$total" else "mancano ${total - voted}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (progress.allVoted) AppTheme.TintGreenInk else AppTheme.TextMuted
            )
        }
        Spacer(modifier = Modifier.height(AppTheme.Space8))
        circolareplus.design.AilaProgressBar(
            progress = fraction,
            color = if (progress.allVoted) AppTheme.PollGreen else AppTheme.PrimaryBlue
        )
        if (!progress.allVoted && progress.pending.isNotEmpty()) {
            Spacer(modifier = Modifier.height(AppTheme.Space8))
            Text(
                text = "Non hanno ancora votato: " +
                    progress.pending.joinToString(", ") { "${it.firstName} ${it.lastName.take(1)}." },
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Normal,
                color = AppTheme.TextMuted
            )
        }
    }
}

/**
 * Gestione dei fantocci nel pannello del Rappresentante: nome e cognome, tasto per aggiungere e
 * lista con l'eliminazione. Un fantoccio esiste solo per la Mappa Posti: non è un utente, quindi
 * non vota le preferenze sociali e non può essere votato.
 */
@Composable
private fun DummiesBlock(
    dummies: List<circolareplus.domain.model.SeatMapDummy>,
    isSaving: Boolean,
    onAdd: (String, String) -> Unit,
    onDelete: (String) -> Unit
) {
    var firstName by remember { mutableStateOf("") }
    var lastName by remember { mutableStateOf("") }
    val canAdd = firstName.isNotBlank() && lastName.isNotBlank() && !isSaving
    val blockShape = RoundedCornerShape(AppTheme.SmallElementRadius)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(blockShape)
            .background(AppTheme.DeskFloor.copy(alpha = 0.55f))
            .border(1.dp, AppTheme.Hairline, blockShape)
            .padding(AppTheme.Space12)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(36.dp).clip(CircleShape).background(AppTheme.TintBlue),
                contentAlignment = Alignment.Center
            ) {
                AppIcons.Chair(modifier = Modifier.size(18.dp), color = AppTheme.TintBlueInk)
            }
            Spacer(modifier = Modifier.width(AppTheme.Space12))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Fantocci", style = MaterialTheme.typography.labelLarge, color = AppTheme.TextDark)
                    Spacer(modifier = Modifier.width(AppTheme.Space8))
                    Text(
                        text = dummies.size.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = AppTheme.TintBlueInk,
                        modifier = Modifier.clip(CircleShape).background(AppTheme.TintBlue)
                            .padding(horizontal = AppTheme.Space8, vertical = AppTheme.Space4)
                    )
                }
                Text(
                    text = "Posti extra in mappa, esclusi dalle votazioni.",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Normal,
                    color = AppTheme.TextMuted
                )
            }
        }

        Spacer(modifier = Modifier.height(AppTheme.Space12))
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val stackFields = maxWidth < 500.dp
            val fields: @Composable ColumnScope.() -> Unit = {
                OutlinedTextField(
                    value = firstName,
                    onValueChange = { firstName = it },
                    placeholder = { Text("Nome", style = MaterialTheme.typography.bodyMedium, maxLines = 1) },
                    singleLine = true,
                    shape = RoundedCornerShape(AppTheme.SmallElementRadius),
                    colors = ailaFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = lastName,
                    onValueChange = { lastName = it },
                    placeholder = { Text("Cognome", style = MaterialTheme.typography.bodyMedium, maxLines = 1) },
                    singleLine = true,
                    shape = RoundedCornerShape(AppTheme.SmallElementRadius),
                    colors = ailaFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            val addDummy: () -> Unit = {
                if (canAdd) {
                    onAdd(firstName.trim(), lastName.trim())
                    firstName = ""
                    lastName = ""
                }
            }
            if (stackFields) {
                Column(verticalArrangement = Arrangement.spacedBy(AppTheme.Space8)) {
                    fields()
                    AilaPrimaryButton(
                        text = if (isSaving) "Aggiungo…" else "Aggiungi fantoccio",
                        onClick = addDummy,
                        enabled = canAdd,
                        fillMaxWidth = true
                    )
                }
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(AppTheme.Space8),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(AppTheme.Space8)
                    ) { fields() }
                    AilaPrimaryButton(
                        text = if (isSaving) "Aggiungo…" else "Aggiungi",
                        onClick = addDummy,
                        enabled = canAdd,
                        compact = true
                    )
                }
            }
        }

        if (dummies.isNotEmpty()) {
            Spacer(modifier = Modifier.height(AppTheme.Space12))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Presenti in mappa", style = MaterialTheme.typography.labelMedium, color = AppTheme.TextMuted)
                Text(dummies.size.toString(), style = MaterialTheme.typography.labelMedium, color = AppTheme.TextMuted)
            }
            Spacer(modifier = Modifier.height(AppTheme.Space8))
            Column(verticalArrangement = Arrangement.spacedBy(AppTheme.Space8)) {
                dummies.chunked(2).forEach { rowDummies ->
                    Row(horizontalArrangement = Arrangement.spacedBy(AppTheme.Space8), modifier = Modifier.fillMaxWidth()) {
                        rowDummies.forEach { dummy ->
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(AppTheme.SmallElementRadius))
                                    .background(AppTheme.TintBlue)
                                    .padding(start = AppTheme.Space12, end = AppTheme.Space4),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = dummy.fullName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AppTheme.TintBlueInk,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f).padding(vertical = AppTheme.Space8)
                                )
                                Box(
                                    modifier = Modifier
                                        .sizeIn(minWidth = 44.dp, minHeight = 44.dp)
                                        .clip(CircleShape)
                                        .clickable(enabled = !isSaving) { onDelete(dummy.id) }
                                        .semantics { contentDescription = "Elimina il fantoccio ${dummy.fullName}" },
                                    contentAlignment = Alignment.Center
                                ) {
                                    AppIcons.Trash(modifier = Modifier.size(13.dp), color = AppTheme.PollDarkRed)
                                }
                            }
                        }
                        if (rowDummies.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        } else {
            Spacer(modifier = Modifier.height(AppTheme.Space8))
            Text(
                text = "Aggiungi nomi fittizi per completare la disposizione dei posti.",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Normal,
                color = AppTheme.TextMuted
            )
        }
    }
}

/**
 * Un peso dell'algoritmo della mappa posti: nome, valore corrente e cursore da 0.5x a 1.5x.
 * Prima i tre pesi ne condividevano uno solo, quindi due su tre erano di fatto bloccati a 1.0x.
 */
@Composable
private fun WeightSlider(
    label: String,
    help: String,
    value: Float,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = label, style = MaterialTheme.typography.labelLarge, color = AppTheme.TextDark)
            Text(
                // Era `(value * 10).toInt() / 10f`: il troncamento faceva sparire i valori come
                // 1.2x e 1.4x, che in virgola mobile arrivano come 11.999998 e venivano tagliati
                // a 1.1x. Con l'arrotondamento il numero segue davvero il cursore.
                text = "${kotlin.math.round(value * 10) / 10f}x",
                style = MaterialTheme.typography.labelLarge,
                color = AppTheme.PrimaryBlue
            )
        }
        Text(text = help, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Normal, color = AppTheme.TextMuted)
        circolareplus.design.AilaSlider(
            value = value,
            onValueChange = onValueChange,
            valueRange = 0.5f..1.5f,
            steps = 9,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                activeTickColor = MaterialTheme.colorScheme.onPrimary.copy(alpha=.5f),
                inactiveTickColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha=.35f)
            )
        )
    }
}


/**
 * Riga a tutta larghezza dentro la griglia dei banchi: serve per intestazioni, pannello del
 * rappresentante e cattedra, che non sono celle da tre per riga.
 */
private fun androidx.compose.foundation.lazy.grid.LazyGridScope.fullRow(
    content: @Composable () -> Unit
) {
    item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) { content() }
}

/** File predefinite per [students] studenti: tre file, posti il piu' possibile uguali (22 -> 8, 7, 7). */
internal fun defaultRowSeats(students: Int): List<Int> {
    val n = students.coerceAtLeast(2)
    // Poche persone: meno file, cosi' non restano posti inutili e si siede insieme.
    val rows = when {
        n >= 6 -> 3
        n >= 4 -> 2
        else -> 1
    }
    val base = n / rows
    val extra = n % rows
    return List(rows) { if (it < extra) base + 1 else base }
}

/**
 * Editor della disposizione personalizzata: numero di file e posti di ognuna. Sotto, il conteggio
 * dei posti rispetto agli iscritti e come verranno formati i banchi di ogni fila (es. "3 + 2 + 2").
 */
@Composable
private fun DeskPositionsEditor(
    slots: List<SeatMapOptimizer.DeskSlot>,
    onChange: (List<SeatMapOptimizer.DeskSlot>) -> Unit,
    studentCount: Int,
    preferredDeskSeats: Int
) {
    val slotsByPos = remember(slots) { slots.associateBy { it.row to it.column } }
    val rows = remember(slots) { (slots.maxOfOrNull { it.row } ?: 0) + 1 }
    val columns = remember(slots) { (slots.maxOfOrNull { it.column } ?: 0) + 1 }
    val capacity = remember(slots) { slots.sumOf { it.seats } }
    Column(verticalArrangement = Arrangement.spacedBy(AppTheme.Space8)) {
        Stepper("File", rows, 1, 10, { onChange(SeatMapOptimizer.resizeDeskSlots(slots, it, columns, preferredDeskSeats)) })
        Stepper("Colonne", columns, 1, 8, { onChange(SeatMapOptimizer.resizeDeskSlots(slots, rows, it, preferredDeskSeats)) })
        Text("Tocca una posizione per scegliere: coppia, trio o spazio libero. Gli spazi restano dove li metti.",
            style = MaterialTheme.typography.bodySmall, color = AppTheme.TextMuted)
        Text("Lavagna e cattedra", style = MaterialTheme.typography.labelLarge, color = AppTheme.PrimaryBlue,
            modifier = Modifier.align(Alignment.CenterHorizontally))
        repeat(rows) { row ->
            Text("Fila ${row + 1}", style = MaterialTheme.typography.labelMedium, color = AppTheme.TextMuted)
            Row(horizontalArrangement = Arrangement.spacedBy(AppTheme.Space4)) {
                repeat(columns) { column ->
                    val slot = slotsByPos[row to column] ?: return@repeat
                    val label = when (slot.seats) { 2 -> "Coppia"; 3 -> "Trio"; else -> "Libero" }
                    Box(
                        modifier = Modifier.weight(1f).heightIn(min = 56.dp)
                            .clip(RoundedCornerShape(AppTheme.SmallElementRadius))
                            .background(if (slot.seats == 0) AppTheme.TintSlate else AppTheme.TintBlue)
                            .clickable {
                                val next = when (slot.seats) { 2 -> 3; 3 -> 0; else -> 2 }
                                onChange(slots.map { if (it.row == row && it.column == column) it.copy(seats = next) else it })
                            }
                            .semantics { contentDescription = "Fila ${row + 1}, colonna ${column + 1}: $label. Tocca per cambiare." }
                            .padding(AppTheme.Space4),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("C${column + 1}", style = MaterialTheme.typography.labelSmall, color = AppTheme.TextMuted)
                            Text(label, style = MaterialTheme.typography.labelSmall, color = AppTheme.TextDark)
                        }
                    }
                }
            }
        }
        val valid = remember(slots, capacity, studentCount) {
            capacity >= studentCount && slots.groupBy { it.row }.values.all { row -> row.any { it.seats > 0 } }
        }
        Text(
            when {
                capacity < studentCount -> "Posti: $capacity su $studentCount necessari (ne mancano ${studentCount - capacity})."
                !valid -> "Ogni fila deve contenere almeno un banco."
                else -> "Posti: $capacity per $studentCount studenti. Gli eventuali posti in più resteranno vuoti."
            },
            style = MaterialTheme.typography.labelMedium,
            color = if (valid) AppTheme.TintGreenInk else AppTheme.PollDarkRed
        )
    }
}

/** Riga "etichetta  [-] valore [+]" con un'annotazione facoltativa (come si dividono i banchi). */
@Composable
private fun Stepper(
    label: String,
    value: Int,
    min: Int,
    max: Int,
    onValueChange: (Int) -> Unit,
    suffix: String? = null
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium, color = AppTheme.TextDark)
            if (suffix != null) {
                Text(text = "banchi: $suffix", style = MaterialTheme.typography.labelSmall, color = AppTheme.TextMuted)
            }
        }
        StepperButton(text = "\u2212", description = "Meno $label", enabled = value > min) { onValueChange(value - 1) }
        Text(
            text = "$value",
            style = MaterialTheme.typography.titleSmall,
            color = AppTheme.TextDark,
            modifier = Modifier.widthIn(min = 32.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        StepperButton(text = "+", description = "Più $label", enabled = value < max) { onValueChange(value + 1) }
    }
}

@Composable
private fun StepperButton(text: String, description: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(if (enabled) AppTheme.TintBlue else AppTheme.TintSlate)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            color = if (enabled) AppTheme.TintBlueInk else AppTheme.TextFaint
        )
    }
}

@Composable
private fun SeatMapRotationSettings(
    load: suspend () -> SeatMapRotationPolicy,
    save: suspend (SeatMapRotationPolicy) -> SeatMapRotationPolicy,
    generating: Boolean
) {
    var saved by remember { mutableStateOf<SeatMapRotationPolicy?>(null) }
    var rows by remember { mutableStateOf("") }
    var pairs by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(retry) {
        try {
            val policy = load()
            saved = policy
            rows = policy.rowCycleMaps?.toString().orEmpty()
            pairs = policy.companionWaitMaps.toString()
            error = null
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            error = "Impossibile caricare le regole di rotazione."
        }
    }
    AilaCard {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Rotazione", style = MaterialTheme.typography.titleMedium, color = AppTheme.TextDark)
            error?.let { Text(it, color = AppTheme.TintRedInk) }
            val policy = saved
            if (policy == null) {
                if (error == null) Text("Caricamento regole…", color = AppTheme.TextMuted)
                else AilaTextButton({ retry++ }) { Text("Riprova") }
            } else {
                Text("Mappe per ciclo delle file", style = MaterialTheme.typography.labelLarge, color = AppTheme.TextDark)
                AilaPillTextField(
                    value = rows, onValueChange = { rows = it.filter(Char::isDigit).take(2) },
                    placeholder = "Automatico", modifier = Modifier.fillMaxWidth(),
                    singleLine = true, enabled = !saving && !generating, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                Text("File diverse che ogni studente deve completare prima del reset (vuoto = numero di file).",
                    color = AppTheme.TextMuted, style = MaterialTheme.typography.bodySmall)
                Text("Mappe da aspettare per le coppie", style = MaterialTheme.typography.labelLarge, color = AppTheme.TextDark)
                AilaPillTextField(
                    value = pairs, onValueChange = { pairs = it.filter(Char::isDigit).take(2) },
                    placeholder = "4", modifier = Modifier.fillMaxWidth(),
                    singleLine = true, enabled = !saving && !generating, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                val rowCount = rows.toIntOrNull()
                val pairCount = pairs.toIntOrNull()
                val updated = if ((rows.isEmpty() || (rowCount != null && rowCount in 1..30)) && pairCount != null && pairCount in 0..30) {
                    SeatMapRotationPolicy(rowCount, pairCount)
                } else null
                AilaPrimaryButton(
                    "Salva rotazione",
                    enabled = updated != null && updated != policy && !saving && !generating,
                    onClick = {
                        if (updated != null) scope.launch {
                            saving = true
                            error = null
                            try {
                                saved = save(updated)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                error = "Impossibile salvare le regole di rotazione."
                            } finally {
                                saving = false
                            }
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun RotationResetRequestsPanel(
    requests: List<circolareplus.data.remote.dto.SeatRotationResetRequestDto>,
    studentsMap: Map<String, User>,
    onApprove: suspend (String) -> Unit,
    onReject: suspend (String) -> Unit
) {
    if (requests.isEmpty()) return
    val scope = rememberCoroutineScope()
    var busyId by remember { mutableStateOf<String?>(null) }
    var actionError by remember { mutableStateOf<String?>(null) }

    AilaCard(containerColor = AppTheme.TintAmber) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(AppTheme.Space16),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Richieste di reset rotazione file (${requests.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = AppTheme.TintAmberInk
            )
            Text(
                text = "Servono le firme di 2 Rappresentanti e 1 Guardia di Sicurezza. Lo storico compagni resta invariato.",
                style = MaterialTheme.typography.bodySmall,
                color = AppTheme.TextMuted
            )
            actionError?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = AppTheme.TintRedInk)
            }
            requests.forEach { req ->
                val isBusy = busyId == req.id
                val studentNames = req.studentIds.joinToString(", ") { id ->
                    studentsMap[id]?.let { "${it.firstName} ${it.lastName}".trim() } ?: id
                }
                AilaCard {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Chiesta da ${req.requestedByName}",
                            style = MaterialTheme.typography.labelMedium,
                            color = AppTheme.PrimaryBlue
                        )
                        Text(
                            text = "Studenti: $studentNames",
                            style = MaterialTheme.typography.bodyMedium,
                            color = AppTheme.TextDark
                        )
                        if (req.reason.isNotBlank()) {
                            Text(
                                text = "Motivo: ${req.reason}",
                                style = MaterialTheme.typography.bodySmall,
                                color = AppTheme.TextMuted
                            )
                        }
                        Text(
                            text = "Firme: Rappresentanti ${req.repApprovals}/${req.repRequired} · Guardia ${req.guardApprovals}/${req.guardRequired}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AppTheme.TextDark,
                            fontWeight = FontWeight.Medium
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!req.myApproved) {
                                AilaPrimaryButton(
                                    text = if (isBusy) "Firma…" else "Firma e approva",
                                    onClick = {
                                        busyId = req.id
                                        actionError = null
                                        scope.launch {
                                            try {
                                                onApprove(req.id)
                                            } catch (e: CancellationException) {
                                                throw e
                                            } catch (e: Exception) {
                                                actionError = e.message ?: "Impossibile firmare la richiesta."
                                            } finally {
                                                busyId = null
                                            }
                                        }
                                    },
                                    enabled = !isBusy,
                                    compact = true
                                )
                            } else {
                                Text(
                                    text = "Hai già firmato",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AppTheme.TintGreenInk,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            AilaTextButton(
                                onClick = {
                                    busyId = req.id
                                    actionError = null
                                    scope.launch {
                                        try {
                                            onReject(req.id)
                                        } catch (e: CancellationException) {
                                            throw e
                                        } catch (e: Exception) {
                                            actionError = e.message ?: "Impossibile rifiutare la richiesta."
                                        } finally {
                                            busyId = null
                                        }
                                    }
                                },
                                enabled = !isBusy
                            ) {
                                Text("Rifiuta")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RotationResetRequestDialog(
    students: List<User>,
    onSubmit: suspend (studentIds: List<String>, reason: String) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var reason by remember { mutableStateOf("") }
    var submitting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    circolareplus.design.AilaAlertDialog(
        onDismissRequest = { if (!submitting) onDismiss() },
        title = {
            Text(
                text = "Reset manuale rotazione file",
                style = MaterialTheme.typography.titleLarge,
                color = AppTheme.TextDark
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Seleziona gli studenti di cui azzerare il ciclo delle file. Lo storico dei compagni di banco resta invariato. Servono le firme di 2 Rappresentanti e della Guardia di Sicurezza.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppTheme.TextMuted
                )
                error?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = AppTheme.TintRedInk)
                }
                AilaPillTextField(
                    value = reason,
                    onValueChange = { reason = it.take(500) },
                    placeholder = "Motivo (facoltativo)",
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    enabled = !submitting
                )
                students.forEach { student ->
                    val checked = student.id in selectedIds
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = !submitting) {
                                selectedIds = if (checked) selectedIds - student.id else selectedIds + student.id
                            }
                            .padding(vertical = 4.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { isChecked ->
                                if (!submitting) {
                                    selectedIds = if (isChecked) selectedIds + student.id else selectedIds - student.id
                                }
                            },
                            enabled = !submitting
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "${student.firstName} ${student.lastName}".trim(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = AppTheme.TextDark
                        )
                    }
                }
            }
        },
        confirmButton = {
            AilaPrimaryButton(
                text = if (submitting) "Invio…" else "Invia richiesta (${selectedIds.size})",
                enabled = selectedIds.isNotEmpty() && !submitting,
                onClick = {
                    scope.launch {
                        submitting = true
                        error = null
                        try {
                            onSubmit(selectedIds.toList(), reason.trim())
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            error = e.message ?: "Impossibile inviare la richiesta."
                        } finally {
                            submitting = false
                        }
                    }
                }
            )
        },
        dismissButton = {
            AilaTextButton(onClick = onDismiss, enabled = !submitting) {
                Text("Annulla")
            }
        }
    )
}

@Composable
private fun SeatMapPdfExportDialog(
    currentPerspective: SeatMapPerspective,
    onSelect: (SeatMapPdfMode) -> Unit,
    onDismiss: () -> Unit
) {
    circolareplus.design.AilaAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Esporta mappa in PDF",
                style = MaterialTheme.typography.titleLarge,
                color = AppTheme.TextDark
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(AppTheme.Space8)) {
                Text(
                    text = "Scegli il punto di vista del foglio da generare:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppTheme.TextMuted
                )
                val options = listOf(
                    Triple(
                        SeatMapPdfMode.STUDENT,
                        "Vista studenti",
                        "Lavagna e cattedra in alto (come in aula)"
                    ),
                    Triple(
                        SeatMapPdfMode.TEACHER,
                        "Vista prof (cattedra)",
                        "Invertita di 180°, lavagna e cattedra in basso"
                    ),
                    Triple(
                        SeatMapPdfMode.BOTH,
                        "Entrambe (2 pagine)",
                        "Pagina 1 studenti · Pagina 2 prof"
                    )
                )
                options.forEach { (mode, title, subtitle) ->
                    val highlighted = (mode == SeatMapPdfMode.STUDENT && currentPerspective == SeatMapPerspective.STUDENT) ||
                        (mode == SeatMapPdfMode.TEACHER && currentPerspective == SeatMapPerspective.TEACHER)
                    AilaCard(
                        onClick = { onSelect(mode) },
                        containerColor = if (highlighted) AppTheme.TintBlue else AppTheme.CardSurface
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = AppTheme.Space16, vertical = AppTheme.Space12),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (highlighted) AppTheme.TintBlueInk else AppTheme.TextDark
                            )
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = AppTheme.TextMuted
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            AilaTextButton(onClick = onDismiss) { Text("Annulla") }
        }
    )
}
