package circolareplus.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import circolareplus.algorithms.DeskAssignment
import circolareplus.algorithms.SeatMapOptimizer
import circolareplus.design.AilaCard
import circolareplus.design.AilaPrimaryButton
import circolareplus.design.AilaSecondaryButton
import circolareplus.design.AppIcons
import circolareplus.design.AppTheme
import circolareplus.design.ailaGlassSurface
import circolareplus.design.ailaDeskLabel
import circolareplus.design.ailaDeskBadge
import circolareplus.domain.model.SocialPreferenceScore
import circolareplus.domain.model.User

private val DeskShape16 = RoundedCornerShape(16.dp)

/** Riferimento a un posto selezionato nell'editor: indice del banco + indice del posto (0=A,
 * 1=B, 2=C — quest'ultimo solo per i banchi da trio). */
private data class EditableSeatRef(val deskIndex: Int, val seatIndex: Int)

/** Bordo di un banco nella griglia, in coordinate schermo: serve a individuare il banco sotto
 * il dito durante un trascinamento (long-press) fra banchi. */
internal data class DeskBounds(val position: Offset, val size: androidx.compose.ui.unit.IntSize) {
    val center: Offset
        get() = Offset(position.x + size.width / 2f, position.y + size.height / 2f)
    fun contains(point: Offset): Boolean = point.x in position.x..(position.x + size.width) &&
        point.y in position.y..(position.y + size.height)
}

/**
 * Editor manuale della disposizione scelta dal Rappresentante: tap-to-swap (si seleziona un posto,
 * poi un secondo per scambiarli) con ricalcolo live del punteggio passato da fuori, pulsante di
 * ripristino alla proposta originale dell'algoritmo e pulsante di pubblicazione finale.
 *
 * Oltre al tap-to-swap dei posti, ogni banco si trascina dalla testata: touch con pressione
 * prolungata, mouse appena inizia il movimento. Sul touch si può anche toccare una testata e poi
 * quella di destinazione. Un banco si sposta su un altro banco — anche uno vuoto — e al rilascio si
 * chiama [onSwapDesks].
 */
@Composable
fun SeatMapEditorScreen(
    assignments: List<DeskAssignment>,
    studentsMap: Map<String, User>,
    socialPreferences: Map<Pair<String, String>, SocialPreferenceScore>,
    breakdown: SeatMapOptimizer.ScoreBreakdown,
    satisfaction: SeatMapOptimizer.VoteSatisfaction?,
    isPublishing: Boolean,
    onSwapSeats: (deskIndex1: Int, seatIndex1: Int, deskIndex2: Int, seatIndex2: Int) -> Unit,
    // Drag & drop di banchi interi (long-press): indice di partenza e banco su cui e' stato
    // lasciato. Pari-passo con onSwapSeats ma a grana diversa (posto / banco): il MainAppShell fa
    // editingSeatMapProposal = SeatMapOptimizer.swapDesks(...).
    onSwapDesks: (deskIndexFrom: Int, deskIndexTo: Int) -> Unit = { _, _ -> },
    onRestore: () -> Unit,
    onPublish: () -> Unit,
    // Modalità scelta per QUESTA generazione (coppia o trio), come in SeatMapProposalsScreen:
    // dedurla dai dati (nessun banco con un terzo occupante -> "coppie") faceva sparire il terzo
    // posto anche in modalità trio quando la classe è piccola o i trii vengono spezzati dai vincoli.
    seatsPerDesk: Int = SeatMapOptimizer.SEATS_PER_DESK_PAIR,
    rotationWarning: String? = null
) {
    var selectedSeat by remember { mutableStateOf<EditableSeatRef?>(null) }
    var selectedDeskForMove by remember { mutableStateOf<Int?>(null) }
    var perspective by remember { mutableStateOf(circolareplus.platform.SeatMapPerspective.STUDENT) }
    val (deskColumns, deskCells) = remember(assignments, perspective) { deskGridCells(assignments, perspective) }
    val gridState = rememberLazyGridState()
    val density = LocalDensity.current
    var screenOrigin by remember { mutableStateOf(Offset.Zero) }
    var gridBounds by remember { mutableStateOf<DeskBounds?>(null) }
    var dragStartPointer by remember { mutableStateOf(Offset.Zero) }
    val dragPointerState = remember { mutableStateOf(Offset.Zero) }
    var dragSourceBounds by remember { mutableStateOf<DeskBounds?>(null) }

    // --- Stato del drag&drop dei banchi --------------------------------------------------
    // Banco in trascinamento e banco evidenziato come bersaglio: gli indici sono deskIndex
    // (posizione nella lista assignments), la stessa unita' di onSwapSeats/onSwapDesks.
    var draggingDeskIndex by remember { mutableStateOf<Int?>(null) }
    var hoveredDeskIndex by remember { mutableStateOf<Int?>(null) }
    // Bordo di ogni banco visibile, aggiornato a ogni layout (scroll compreso): HashMap semplice
    // evita ricomposizioni della griglia a ogni aggiornamento di onGloballyPositioned.
    val deskBounds = remember { HashMap<Int, DeskBounds>() }
    val forbiddenDeskIndices = remember(assignments, socialPreferences) {
        buildSet {
            assignments.forEachIndexed { deskIndex, desk ->
                val a = desk.studentAId
                val b = desk.studentBId
                val c = desk.studentCId
                val forbidden = (a != null && b != null && SeatMapOptimizer.isForbiddenPair(a, b, socialPreferences)) ||
                    (a != null && c != null && SeatMapOptimizer.isForbiddenPair(a, c, socialPreferences)) ||
                    (b != null && c != null && SeatMapOptimizer.isForbiddenPair(b, c, socialPreferences))
                if (forbidden) add(deskIndex)
            }
        }
    }
    val rowsWithThirdSeat = remember(assignments) {
        buildSet {
            assignments.forEach { desk ->
                if (desk.hasThirdSeat) add(desk.row)
            }
        }
    }

    fun endDeskDrag() {
        val from = draggingDeskIndex
        val target = hoveredDeskIndex
        draggingDeskIndex = null
        hoveredDeskIndex = null
        selectedDeskForMove = null
        if (from != null && target != null && target != from) {
            onSwapDesks(from, target)
            // Lo scambio ha spostato banchi INTERI: la selezione precedente potrebbe puntare a un
            // banco ormai spostato, la si azzera.
            selectedSeat = null
        }
    }

    // --- Presa di trascinamento dei banchi ------------------------------------------------
    fun startGripDrag(from: Int, pointer: Offset) {
        selectedDeskForMove = null
        selectedSeat = null
        if (draggingDeskIndex == null) {
            dragStartPointer = pointer
            dragPointerState.value = pointer
            dragSourceBounds = deskBounds[from]
            draggingDeskIndex = from
            hoveredDeskIndex = null
        }
    }

    // Bersaglio dinamico: stesso helper del ramo long-press, il puntatore arriva pero' gia' in
    // coordinate root (posizione della presa + offset locale dell'evento).
    fun dragGripFrom(deskIndex: Int, pointerInRoot: Offset) {
        if (draggingDeskIndex == deskIndex) {
            dragPointerState.value = pointerInRoot
            hoveredDeskIndex = deskIndexUnderPointerForItems(
                pointerInRoot = pointerInRoot,
                deskBounds = deskBounds,
                visibleItems = gridState.layoutInfo.visibleItemsInfo,
                cells = deskCells,
                tolerance = with(density) { 12.dp.toPx() },
                viewport = gridBounds
            )
        }
    }

    fun endGripDrag(deskIndex: Int) {
        if (draggingDeskIndex == deskIndex) endDeskDrag()
    }

    fun tapDeskGrip(deskIndex: Int) {
        val source = selectedDeskForMove
        if (source == null) {
            selectedDeskForMove = deskIndex
            selectedSeat = null
        } else {
            selectedDeskForMove = null
            if (source != deskIndex) {
                onSwapDesks(source, deskIndex)
                selectedSeat = null
            }
        }
    }

    fun cancelDeskDrag() {
        draggingDeskIndex = null
        hoveredDeskIndex = null
        selectedDeskForMove = null
    }

    LaunchedEffect(draggingDeskIndex) {
        val from = draggingDeskIndex ?: return@LaunchedEffect
        val edgePx = with(density) { 48.dp.toPx() }
        val maxStepPx = with(density) { 12.dp.toPx() }
        while (draggingDeskIndex == from) {
            withFrameNanos { }
            if (draggingDeskIndex != from) break
            val bounds = gridBounds
            if (bounds != null) {
                val pointer = dragPointerState.value
                val y = pointer.y - bounds.position.y
                val speed = when {
                    y < edgePx -> -((edgePx - y) / edgePx).coerceIn(0f, 1f)
                    y > bounds.size.height - edgePx -> ((y - bounds.size.height + edgePx) / edgePx).coerceIn(0f, 1f)
                    else -> 0f
                }
                if (speed != 0f) {
                    gridState.scrollBy(speed * maxStepPx)
                    dragGripFrom(from, pointer)
                }
            }
        }
    }

    // Uno scambio può cambiare la composizione dei banchi: se la selezione punta a un indice
    // ormai fuori range, la si azzera invece di lasciarla puntare a un posto inesistente. Stessa
    // ragione per il drag in corso: se la lista cambia a trascinamento avviato, si resetta.
    LaunchedEffect(assignments) {
        val seat = selectedSeat
        if (seat != null && seat.deskIndex >= assignments.size) {
            selectedSeat = null
        }
        cancelDeskDrag()
    }

    Box(modifier = Modifier.fillMaxSize().onGloballyPositioned { screenOrigin = it.positionInRoot() }) {
    Column(modifier = Modifier.fillMaxSize().background(AppTheme.BackgroundLight)) {
        AilaCard(
            containerColor = if (AppTheme.isGlass) AppTheme.CardSurface else AppTheme.SurfaceWhite,
            modifier = Modifier.fillMaxWidth().padding(AppTheme.Space16)
        ) {
            Column(modifier = Modifier.padding(AppTheme.Space12)) {
                Text(
                    text = satisfactionLabel(satisfaction, assignments),
                    style = MaterialTheme.typography.labelLarge,
                    color = AppTheme.TextDark
                )
                Spacer(modifier = Modifier.height(AppTheme.Space8))
                Row(horizontalArrangement = Arrangement.spacedBy(AppTheme.Space8)) {
                    StatChip("Sociale", breakdown.social.toInt(), Modifier.weight(1f))
                    StatChip("Didattica", breakdown.didactic.toInt(), Modifier.weight(1f))
                    StatChip("Disciplina", breakdown.discipline.toInt(), Modifier.weight(1f))
                }
                Text(
                    text = when {
                        selectedDeskForMove != null -> "Banco selezionato: tocca la presa del banco di destinazione."
                        selectedSeat == null -> "Tocca un nome per selezionarlo, poi un secondo per scambiarli."
                        else -> "Ora tocca un secondo nome per completare lo scambio."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Normal,
                    color = AppTheme.TextMuted,
                    modifier = Modifier.padding(top = AppTheme.Space8)
                )
                Text(
                    // Una superficie ampia si trascina con la pressione prolungata; la presa
                    // resta anche un'alternativa accessibile a due tocchi.
                    text = "Tieni premuto un banco e trascinalo; su computer basta trascinarlo. " +
                        "Oppure tocca la presa ⠿ del banco e poi quella di destinazione.",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Normal,
                    color = AppTheme.TextMuted,
                    modifier = Modifier.padding(top = 2.dp)
                )
                Spacer(modifier = Modifier.height(AppTheme.Space12))
                AilaSecondaryButton(
                    text = "Ripristina Proposta Algoritmo",
                    onClick = {
                        selectedSeat = null
                        onRestore()
                    },
                    compact = true,
                    modifier = Modifier.fillMaxWidth()
                )
                rotationWarning?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = AppTheme.PollDarkRed,
                        modifier = Modifier.padding(top = AppTheme.Space8))
                }
                Spacer(modifier = Modifier.height(AppTheme.Space8))
                circolareplus.design.AilaSegmentedTabs(
                    labels = listOf("Vista studenti", "Vista prof"),
                    selectedIndex = if (perspective == circolareplus.platform.SeatMapPerspective.TEACHER) 1 else 0,
                    onSelect = { index ->
                        perspective = if (index == 1) circolareplus.platform.SeatMapPerspective.TEACHER
                        else circolareplus.platform.SeatMapPerspective.STUDENT
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(AppTheme.Space8))
                AilaPrimaryButton(
                    text = "Pubblica questa disposizione",
                    onClick = onPublish,
                    fillMaxWidth = true,
                    enabled = !isPublishing && rotationWarning == null
                )
            }
        }

        val boardIndicator: @Composable () -> Unit = {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = AppTheme.Space16, vertical = AppTheme.Space4),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppTheme.Space8)
            ) {
                HorizontalDivider(Modifier.weight(1f), color = AppTheme.Hairline)
                Text(
                    if (perspective == circolareplus.platform.SeatMapPerspective.TEACHER) "Lavagna e cattedra · Vista prof" else "Lavagna e cattedra",
                    style = MaterialTheme.typography.labelSmall,
                    color = AppTheme.TextMuted
                )
                HorizontalDivider(Modifier.weight(1f), color = AppTheme.Hairline)
            }
        }
        if (perspective == circolareplus.platform.SeatMapPerspective.STUDENT) boardIndicator()

        LazyVerticalGrid(
            state = gridState,
            userScrollEnabled = draggingDeskIndex == null,
            columns = GridCells.Fixed(deskColumns),
            horizontalArrangement = Arrangement.spacedBy(AppTheme.Space12),
            verticalArrangement = Arrangement.spacedBy(AppTheme.Space12),
            contentPadding = PaddingValues(
                start = AppTheme.Space16,
                end = AppTheme.Space16,
                bottom = AppTheme.Space32
            ),
            modifier = Modifier.weight(1f).fillMaxWidth()
                .onGloballyPositioned { gridBounds = DeskBounds(it.positionInRoot(), it.size) }
                .seatMapDragInput(
                    origin = { gridBounds?.position ?: screenOrigin },
                    deskAt = { point -> deskIndexUnderPointerForItems(point, deskBounds,
                        gridState.layoutInfo.visibleItemsInfo, deskCells, 0f) },
                    onStart = { index, point -> startGripDrag(index, point) },
                    onDrag = { index, point -> dragGripFrom(index, point) },
                    onEnd = { index -> endGripDrag(index) },
                    onCancel = { cancelDeskDrag() }
                )
        ) {
            items(count = deskCells.size, key = { "cell_$it" }) { cellIndex ->
                val cell = deskCells[cellIndex]
                if (cell == null) {
                    Spacer(modifier = Modifier)
                    return@items
                }
                val deskIndex = cell.index
                val desk = cell.value
                // Banco senza occupanti (v1.1.6): slot "ghost" — visivamente distinto e trascinabile
                // come un banco pieno, cosi' lo spazio vuoto della griglia si puo' spostare a mano.
                val isVacant = desk.isVacantDesk
                val isDragged = draggingDeskIndex == deskIndex
                val isHovered = hoveredDeskIndex == deskIndex && draggingDeskIndex != null
                val sA = desk.studentAId?.let { studentsMap[it] }
                val sB = desk.studentBId?.let { studentsMap[it] }
                val sC = desk.studentCId?.let { studentsMap[it] }
                val isForbidden = deskIndex in forbiddenDeskIndices

                val glass = AppTheme.isGlass
                val deskShape = if (glass && AppTheme.SmallElementRadius != 14.dp) {
                    RoundedCornerShape(AppTheme.SmallElementRadius + 2.dp)
                } else {
                    DeskShape16
                }
                // Layout observer: aggiorna il bordo del banco (serve sopra, per bersaglio/dito).
                val boundsModifier = Modifier.onGloballyPositioned { coords ->
                    deskBounds[deskIndex] = DeskBounds(coords.positionInRoot(), coords.size)
                }
                val dragVisualModifier = when {
                    // Card "sollevata" (v1.1.6): sopra le altre card (zIndex) e con ombra, oltre
                    // a scala/trasparenza come prima (pattern di RankingPollsScreen).
                    isDragged -> Modifier.zIndex(1f).graphicsLayer {
                        alpha = 0.35f
                        scaleX = 1f; scaleY = 1f
                        shadowElevation = 8.dp.toPx()
                        shape = deskShape
                        clip = true
                    }
                    isHovered -> Modifier.border(2.dp, AppTheme.PrimaryBlue, deskShape)
                    else -> Modifier
                }

                // Liquid Glass: banco di vetro; se la coppia e' vietata, vetro rosso col bordo pieno.
                Card(
                    shape = deskShape,
                    // Material: card tonale piena; coppia vietata = "error container".
                    colors = CardDefaults.cardColors(
                        containerColor = when {
                            glass -> androidx.compose.ui.graphics.Color.Transparent
                            isForbidden -> AppTheme.TintRed
                            else -> AppTheme.DeskFloor
                        }
                    ),
                    border = if (isVacant) androidx.compose.foundation.BorderStroke(1.dp, AppTheme.TextMuted.copy(alpha = 0.4f)) else null,
                    elevation = CardDefaults.cardElevation(defaultElevation = AppTheme.CardElevation),
                    modifier = (if (glass) Modifier
                        .ailaGlassSurface(deskShape, tint = if (isForbidden) AppTheme.TintRed.copy(alpha = 0.6f) else null)
                        .then(if (isForbidden) Modifier.border(2.dp, AppTheme.PollDarkRed, deskShape) else Modifier)
                    else Modifier)
                        .then(boundsModifier)
                        .then(dragVisualModifier)
                ) {
                    Column(
                        modifier = Modifier.padding(AppTheme.Space8),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Titolo centrato sulla card; l'intera testata resta una presa ampia,
                        // mentre l'icona di trascinamento rimane allineata a destra.
                        Box(modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = "F${desk.row + 1} · C${desk.column + 1}",
                                style = MaterialTheme.typography.ailaDeskLabel,
                                color = AppTheme.TextMuted,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                maxLines = 1,
                                modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 36.dp)
                            )
                            DeskGripHandle(
                                modifier = Modifier.matchParentSize(),
                                onTap = { tapDeskGrip(deskIndex) },
                                selected = selectedDeskForMove == deskIndex
                            )
                        }
                        if (isForbidden) {
                            Text(
                                text = "Coppia vietata",
                                style = MaterialTheme.typography.ailaDeskBadge,
                                color = AppTheme.PollDarkRed
                            )
                        }
                        Spacer(modifier = Modifier.height(AppTheme.Space4))
                        // Lo slot libero usa la stessa testata, gli stessi posti e le stesse
                        // spaziature dei banchi occupati. Nessuna altezza fissa, anche con font grandi.
                        val seatCount = if (isVacant) {
                            if (desk.row in rowsWithThirdSeat) 3 else 2
                        } else if (desk.hasThirdSeat) 3 else 2
                        Box(contentAlignment = Alignment.Center) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = if (isVacant) Modifier.alpha(0f).clearAndSetSemantics {} else Modifier
                            ) {
                                repeat(seatCount) { seatIndex ->
                                    val studentName = when (seatIndex) {
                                        0 -> sA?.firstName
                                        1 -> sB?.firstName
                                        else -> sC?.firstName
                                    }
                                    if (seatIndex > 0) HorizontalDivider(
                                        modifier = Modifier.padding(vertical = 2.dp), color = AppTheme.Hairline
                                    )
                                    SeatSlotLabel(
                                        name = studentName,
                                        isSelected = selectedSeat == EditableSeatRef(deskIndex, seatIndex),
                                        enabled = !isVacant,
                                        onClick = {
                                            if (draggingDeskIndex == null) {
                                                selectedSeat = handleSeatTap(
                                                    tapped = EditableSeatRef(deskIndex, seatIndex),
                                                    current = selectedSeat,
                                                    onSwap = onSwapSeats
                                                )
                                            }
                                        }
                                    )
                                }
                            }
                            if (isVacant) Text(
                                text = "Libero",
                                style = MaterialTheme.typography.labelMedium,
                                color = AppTheme.TextMuted,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
        if (perspective == circolareplus.platform.SeatMapPerspective.TEACHER) boardIndicator()
    }
    val source = draggingDeskIndex?.let { assignments.getOrNull(it) }
    val bounds = dragSourceBounds
    if (source != null && bounds != null) {
        val baseOffsetX = bounds.position.x - screenOrigin.x - dragStartPointer.x
        val baseOffsetY = bounds.position.y - screenOrigin.y - dragStartPointer.y
        Box(modifier = Modifier.width(with(density) { bounds.size.width.toDp() }).zIndex(10f)
            .graphicsLayer {
                val pointer = dragPointerState.value
                translationX = baseOffsetX + pointer.x
                translationY = baseOffsetY + pointer.y
                alpha = 0.95f
                shadowElevation = 10.dp.toPx()
            }) {
            if (source.isVacantDesk) VacantDeskSlot(source,
                modifier = Modifier.fillMaxWidth().height(with(density) { bounds.size.height.toDp() }))
            else SeatMapDeskCard(source, studentsMap, showThirdSeat = source.hasThirdSeat)
        }
    }
    }
}

/**
 * Gestisce il tap su un posto: se non c'era nulla di selezionato, seleziona; se il tap ricade
 * sullo stesso posto già selezionato, deseleziona; altrimenti scambia i due posti e azzera la
 * selezione.
 */
private fun handleSeatTap(
    tapped: EditableSeatRef,
    current: EditableSeatRef?,
    onSwap: (Int, Int, Int, Int) -> Unit
): EditableSeatRef? {
    return when {
        current == null -> tapped
        current == tapped -> null
        else -> {
            onSwap(current.deskIndex, current.seatIndex, tapped.deskIndex, tapped.seatIndex)
            null
        }
    }
}

/**
 * Banco bersaglio di un trascinamento in corso: fra i banchi ATTUALMENTE VISIBILI (i loro indici
 * di cella arrivano da gridState.layoutInfo.visibleItemsInfo), quello il cui centro registrato in
 * coordinate schermo e' piu' vicino al puntatore — pattern "cella piu' vicina al pointer": non
 * serve calcolare a mano i bounds di LazyVerticalGrid (col padding il calcolo e' fragile) e la
 * dito che sfiora il bordo fra due banchi ottiene comunque un bersaglio stabile.
 * Banchi fuori schermo (bordi stanti o ignoti) non sono bersagli.
 */
internal fun deskIndexUnderPointer(
    pointerInRoot: Offset,
    deskBounds: Map<Int, DeskBounds>,
    visibleCellIndexes: List<Int>,
    cells: List<DeskCell>,
    tolerance: Float,
    viewport: DeskBounds? = null
): Int? {
    if (viewport != null && !viewport.contains(pointerInRoot)) return null
    var bestDistance = Float.POSITIVE_INFINITY
    var bestDeskIndex: Int? = null
    for (cellIndex in visibleCellIndexes) {
        val deskIndex = cells.getOrNull(cellIndex)?.index ?: continue
        val bounds = deskBounds[deskIndex] ?: continue
        if (pointerInRoot.x in (bounds.position.x - tolerance)..(bounds.position.x + bounds.size.width + tolerance) &&
            pointerInRoot.y in (bounds.position.y - tolerance)..(bounds.position.y + bounds.size.height + tolerance)) {
            val distance = (bounds.center - pointerInRoot).getDistanceSquared()
            if (distance < bestDistance) {
                bestDistance = distance
                bestDeskIndex = deskIndex
            }
        }
    }
    return bestDeskIndex
}

private fun deskIndexUnderPointerForItems(
    pointerInRoot: Offset,
    deskBounds: Map<Int, DeskBounds>,
    visibleItems: List<androidx.compose.foundation.lazy.grid.LazyGridItemInfo>,
    cells: List<DeskCell>,
    tolerance: Float,
    viewport: DeskBounds? = null
): Int? {
    if (viewport != null && !viewport.contains(pointerInRoot)) return null
    var bestDistance = Float.POSITIVE_INFINITY
    var bestDeskIndex: Int? = null
    for (i in visibleItems.indices) {
        val cellIndex = visibleItems[i].index
        val deskIndex = cells.getOrNull(cellIndex)?.index ?: continue
        val bounds = deskBounds[deskIndex] ?: continue
        if (pointerInRoot.x in (bounds.position.x - tolerance)..(bounds.position.x + bounds.size.width + tolerance) &&
            pointerInRoot.y in (bounds.position.y - tolerance)..(bounds.position.y + bounds.size.height + tolerance)) {
            val distance = (bounds.center - pointerInRoot).getDistanceSquared()
            if (distance < bestDistance) {
                bestDistance = distance
                bestDeskIndex = deskIndex
            }
        }
    }
    return bestDeskIndex
}

@Composable
private fun SeatSlotLabel(name: String?, isSelected: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    Text(
        text = name ?: "Vuoto",
        maxLines = 1,
        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
        color = if (isSelected) AppTheme.PrimaryBlue else AppTheme.TextDark,
        modifier = Modifier
            .clickable(enabled = enabled, onClick = onClick)
            // L'altezza di prima (28dp), che veniva dall'interlinea di 24sp ereditata da Material:
            // nel banco non c'e' posto per 44, ma sotto i 28 il nome diventava difficile da toccare.
            .heightIn(min = 28.dp)
            .wrapContentHeight()
            .then(
                if (isSelected) Modifier.border(1.dp, AppTheme.PrimaryBlue, RoundedCornerShape(4.dp)) else Modifier
            )
            .padding(horizontal = 4.dp, vertical = 2.dp)
    )
}

/** Gesto sulla superficie del banco: press-and-drag touch, drag immediato con mouse. */
private fun Modifier.seatMapDragInput(
    origin: () -> Offset,
    deskAt: (Offset) -> Int?,
    onStart: (Int, Offset) -> Unit,
    onDrag: (Int, Offset) -> Unit,
    onEnd: (Int) -> Unit,
    onCancel: () -> Unit
): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val downInRoot = origin() + down.position
        val deskIndex = deskAt(downInRoot) ?: return@awaitEachGesture
        var active = false
        var ended = false
        try {
            val recognized = if (down.type == PointerType.Mouse) {
                awaitTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
            } else {
                awaitLongPressOrCancellation(down.id)
            }
            if (recognized != null) {
                active = true
                onStart(deskIndex, downInRoot)
                onDrag(deskIndex, origin() + recognized.position)
                ended = drag(recognized.id) { change ->
                    change.consume()
                    onDrag(deskIndex, origin() + change.position)
                }
                currentEvent.changes.filter { !it.pressed }.forEach { it.consume() }
            }
        } finally {
            if (active) {
                if (ended) onEnd(deskIndex) else onCancel()
            }
        }
    }
}

/** Presa visiva e di selezione: la superficie intera del banco gestisce il trascinamento. */
@Composable
private fun DeskGripHandle(
    modifier: Modifier = Modifier,
    onTap: () -> Unit,
    selected: Boolean
) {
    Box(
        modifier = modifier
            .fillMaxSize(),
        contentAlignment = Alignment.CenterEnd
    ) {
        Box(
            modifier = Modifier
                .padding(end = AppTheme.Space4)
                .size(40.dp)
                .clip(CircleShape)
                .background(if (selected) AppTheme.PrimaryBlue.copy(alpha = 0.14f) else androidx.compose.ui.graphics.Color.Transparent)
                .clickable(onClick = onTap)
                .semantics { contentDescription = "Seleziona il banco per spostarlo" },
            contentAlignment = Alignment.Center
        ) {
            AppIcons.Grip(
                modifier = Modifier.size(16.dp),
                color = if (selected) AppTheme.PrimaryBlue else AppTheme.TextMuted
            )
        }
    }
}
