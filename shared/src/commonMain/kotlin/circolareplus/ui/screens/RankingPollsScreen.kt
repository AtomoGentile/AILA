package circolareplus.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import circolareplus.design.*
import androidx.compose.ui.zIndex
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import circolareplus.data.remote.dto.RankingPollDto
import circolareplus.data.remote.dto.RankingPollResultDto
import circolareplus.design.AilaCard
import circolareplus.design.AilaDuration
import circolareplus.design.AilaConfirmDialog
import circolareplus.design.AilaEmptyState
import circolareplus.design.AilaPrimaryButton
import circolareplus.design.AilaSecondaryButton
import circolareplus.design.AppIcons
import circolareplus.design.AppTheme
import circolareplus.design.ailaAppear
import circolareplus.design.ailaMoveSpec

/**
 * Sondaggi a ordinamento: invece di votare un'opzione sola, ognuno mette in ordine tutte le
 * opzioni (es. "dove andiamo in gita?"). La classe ottiene una classifica a punti: con N opzioni
 * la prima di ogni classifica vale N-1 punti, l'ultima 0 (metodo Borda).
 *
 * I risultati si vedono solo dopo aver inviato la propria classifica o a sondaggio chiuso:
 * vederli prima spingerebbe a mettersi dietro alla maggioranza. Non c'è nessun calcolo da far
 * partire: il server li ricalcola a ogni lettura.
 *
 * L'ordine si cambia trascinando la maniglia a sinistra di ogni opzione (o tenendo premuta la
 * riga), oppure con le frecce su/giù, che restano per chi preferisce i tocchi singoli. La
 * maniglia prende il trascinamento subito, quindi non si confonde con lo scorrimento della lista.
 *
 * [showingHistory]: la stessa schermata mostra i sondaggi aperti o, nello Storico, quelli chiusi.
 */
@Composable
fun RankingPollsScreen(
    polls: List<RankingPollDto>,
    showingHistory: Boolean = false,
    totalStudents: Int,
    isRepresentative: Boolean,
    submittingPollId: String?,
    onSubmitRanking: (pollId: String, optionIds: List<String>) -> Unit,
    onClosePoll: (String) -> Unit,
    onDeletePoll: (String) -> Unit,
    onCreatePoll: () -> Unit
) {
    var pendingDeleteId by remember { mutableStateOf<String?>(null) }
    var pendingCloseId by remember { mutableStateOf<String?>(null) }

    pendingDeleteId?.let { id ->
        AilaConfirmDialog(
            title = "Eliminare il sondaggio?",
            message = "Le classifiche inviate andranno perse. L'azione non può essere annullata.",
            onDismiss = { pendingDeleteId = null },
            onConfirm = {
                pendingDeleteId = null
                onDeletePoll(id)
            }
        )
    }
    pendingCloseId?.let { id ->
        AilaConfirmDialog(
            title = "Chiudere il sondaggio?",
            message = "Nessuno potrà più inviare o cambiare la propria classifica, e i risultati diventano visibili a tutti.",
            onDismiss = { pendingCloseId = null },
            onConfirm = {
                pendingCloseId = null
                onClosePoll(id)
            },
            confirmLabel = "Chiudi",
            isDestructive = false
        )
    }

    if(polls.isEmpty()) {
        SectionEmptyCard(
            title=if(showingHistory) "Nessuna classifica" else "Nessun sondaggio aperto",
            description=if(showingHistory) "Le classifiche si vedono dopo la chiusura del voto." else if(isRepresentative) "Tocca + per aprire un sondaggio." else "Le classifiche passate sono nello storico.",
            modifier=Modifier.padding(16.dp),
            icon={AppIcons.Poll(Modifier.size(28.dp),MaterialTheme.colorScheme.onSecondaryContainer)}
        )
        return
    }

    // Su tablet e iPad larghi i sondaggi vanno su due colonne (vedi AilaAdaptiveCardList).
    circolareplus.design.AilaAdaptiveCardList(
        items = polls,
        key = { poll -> poll.id },
        modifier = Modifier.fillMaxSize().background(AppTheme.BackgroundLight),
        contentPadding = PaddingValues(
            start = if(AppTheme.isNothing)20.dp else AppTheme.Space16,
            end = if(AppTheme.isNothing)20.dp else AppTheme.Space16,
            top = AppTheme.Space16,
            bottom = AppTheme.Space16 + circolareplus.design.LocalBottomBarPadding.current
        )
    ) { index, poll ->
        RankingPollCard(
            poll = poll,
            totalStudents = poll.totalStudents ?: totalStudents,
            isRepresentative = isRepresentative,
            isSubmitting = submittingPollId == poll.id,
            onSubmit = { order -> onSubmitRanking(poll.id, order) },
            onClose = { pendingCloseId = poll.id },
            onDelete = { pendingDeleteId = poll.id },
            modifier = Modifier.ailaAppear(index)
        )
    }
}

@Composable
private fun RankingPollCard(
    poll: RankingPollDto,
    totalStudents: Int,
    isRepresentative: Boolean,
    isSubmitting: Boolean,
    onSubmit: (List<String>) -> Unit,
    onClose: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val labels = remember(poll.options) { poll.options.associate { it.id to it.label } }
    // Ordine di partenza: la propria classifica se c'è, altrimenti l'ordine del Rappresentante.
    // Ripartono da capo quando dal server arriva una classifica nuova (dopo l'invio).
    var draft by remember(poll.id, poll.myRanking) {
        mutableStateOf(poll.myRanking ?: poll.options.map { it.id })
    }
    var isEditing by remember(poll.id, poll.myRanking) { mutableStateOf(poll.myRanking == null) }
    val canEdit = !poll.isClosed && isEditing && poll.isTarget

    if(AppTheme.isNothing) {
        var manage by remember {mutableStateOf(false)}
        Column(modifier.fillMaxWidth().padding(vertical=8.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text(poll.question,Modifier.weight(1f),style=MaterialTheme.typography.titleLarge,color=AppTheme.TextDark)
                if(isRepresentative) Box {
                    AilaIconButton("Gestisci classifica",{manage=true}) {AppIcons.Sliders(Modifier.size(18.dp),it)}
                    AilaDropdownMenu(manage,{manage=false}) {
                        if(!poll.isClosed) AilaDropdownMenuItem({Text("Chiudi sondaggio")},{manage=false;onClose()})
                        AilaDropdownMenuItem({Text("Elimina sondaggio")},{manage=false;onDelete()})
                    }
                }
            }
            Text((if(poll.isClosed) "CHIUSO" else if(poll.myRanking!=null) "CLASSIFICA INVIATA" else "APERTO")+" · ${poll.voterCount}"+(if(totalStudents>0)" / $totalStudents risposte" else " risposte"),style=MaterialTheme.typography.labelSmall,color=AppTheme.TextMuted)
            if(!poll.isTarget) Text("Questo sondaggio non è rivolto a te.",style=MaterialTheme.typography.bodyMedium,color=AppTheme.TextMuted)
            if(canEdit) {
                Text("Metti in cima la tua prima scelta. Trascina le righe o usa le frecce.",style=MaterialTheme.typography.bodyMedium,color=AppTheme.TextMuted)
                DraggableRankingList(draft,labels,!isSubmitting,{draft=it})
                AilaPrimaryButton(if(isSubmitting)"Invio…" else "Invia la mia classifica",{onSubmit(draft)},enabled=!isSubmitting,fillMaxWidth=true)
                if(poll.myRanking!=null) AilaTextButton({draft=poll.myRanking ?: draft;isEditing=false}) {Text("Annulla modifiche")}
            } else {
                poll.results?.let {RankingResults(it,poll.maxPoints,poll.myRanking?.firstOrNull())}
                    ?: Text("Risultati non disponibili.",style=MaterialTheme.typography.bodyMedium,color=AppTheme.TextMuted)
                if(!poll.isClosed && poll.myRanking!=null && poll.isTarget) AilaSecondaryButton("Modifica la mia classifica",{isEditing=true},modifier=Modifier.fillMaxWidth())
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(AppTheme.Hairline))
        }
        return
    }

    AilaCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .padding(AppTheme.Space16)
                .then(
                    if (AppTheme.isNothing || AppTheme.liteEffects || AppTheme.reduceMotion) Modifier
                    else Modifier.animateContentSize()
                )
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Text(
                    text = poll.question,
                    style = MaterialTheme.typography.titleSmall,
                    color = AppTheme.TextDark,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(AppTheme.Space8))
                StatusChip(isClosed = poll.isClosed)
            }
            Spacer(modifier = Modifier.height(AppTheme.Space4))
            Text(
                text = when {
                    totalStudents > 0 && poll.voterCount >= totalStudents -> "Hanno risposto tutti"
                    totalStudents > 0 -> "${poll.voterCount} di $totalStudents hanno risposto"
                    poll.voterCount == 1 -> "1 risposta"
                    else -> "${poll.voterCount} risposte"
                },
                style = MaterialTheme.typography.bodySmall,
                color = AppTheme.TextMuted
            )
            if (poll.audienceUserIds != null) {
                Text(
                    text = if (poll.isTarget) "Rivolto solo ad alcune persone, tra cui tu"
                    else "Rivolto solo ad alcune persone: non puoi rispondere",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Normal,
                    color = AppTheme.TextFaint
                )
            }

            Spacer(modifier = Modifier.height(AppTheme.Space12))

            if (canEdit) {
                Text(
                    text = "Trascina le opzioni (o usa le frecce): in cima quella che preferisci.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppTheme.TextMuted
                )
                Spacer(modifier = Modifier.height(AppTheme.Space8))
                DraggableRankingList(
                    order = draft,
                    labels = labels,
                    enabled = !isSubmitting,
                    onOrderChange = { draft = it }
                )
                Spacer(modifier = Modifier.height(AppTheme.Space12))
                Row(horizontalArrangement = Arrangement.spacedBy(AppTheme.Space8)) {
                    if (poll.myRanking != null) {
                        AilaSecondaryButton(
                            text = "Annulla",
                            onClick = {
                                draft = poll.myRanking ?: draft
                                isEditing = false
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    AilaPrimaryButton(
                        // Accanto ad "Annulla" c'è metà larghezza: il testo lungo veniva tagliato
                        // ("Invia la mia").
                        text = when {
                            isSubmitting -> "Invio…"
                            poll.myRanking != null -> "Invia"
                            else -> "Invia la mia classifica"
                        },
                        onClick = { onSubmit(draft) },
                        enabled = !isSubmitting,
                        fillMaxWidth = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                val results = poll.results
                if (results != null) {
                    RankingResults(results = results, maxPoints = poll.maxPoints, myFirstId = poll.myRanking?.firstOrNull())
                } else {
                    // Il server manda sempre i risultati a chi ha risposto o a sondaggio chiuso:
                    // qui si arriva solo in casi limite, e lo si dice invece di lasciare la card vuota.
                    Text(text = "Risultati non disponibili.", style = MaterialTheme.typography.bodySmall, color = AppTheme.TextMuted)
                }
                if (!poll.isClosed && poll.myRanking != null) {
                    Spacer(modifier = Modifier.height(AppTheme.Space12))
                    AilaSecondaryButton(
                        text = "Cambia la mia classifica",
                        onClick = { isEditing = true },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (isRepresentative) {
                Spacer(modifier = Modifier.height(AppTheme.Space12))
                Text(
                    text = if (poll.isClosed) "Elimina: cancella il sondaggio e la sua classifica."
                    else "Chiudi: nessuno può più rispondere, la classifica diventa definitiva e passa nello Storico. " +
                        "Elimina: cancella il sondaggio con tutte le risposte.",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Normal,
                    color = AppTheme.TextFaint
                )
                Spacer(modifier = Modifier.height(AppTheme.Space8))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(AppTheme.Space8, Alignment.End)
                ) {
                    if (!poll.isClosed) {
                        AilaSecondaryButton(
                            text = "Chiudi",
                            onClick = onClose,
                            compact = true,
                            icon = { tint -> AppIcons.Lock(modifier = Modifier.size(13.dp), color = tint) }
                        )
                    }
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
}

@Composable
private fun StatusChip(isClosed: Boolean) {
    Text(
        text = if (isClosed) "Chiuso" else "Aperto",
        style = MaterialTheme.typography.labelSmall,
        color = if (isClosed) AppTheme.TintSlateInk else AppTheme.TintGreenInk,
        modifier = Modifier
            .clip(CircleShape)
            .background(if (isClosed) AppTheme.TintSlate else AppTheme.TintGreen)
            .padding(horizontal = AppTheme.Space8, vertical = AppTheme.Space4)
    )
}

/**
 * La propria classifica in compilazione, riordinabile col trascinamento.
 *
 * Mentre si trascina, la riga segue il dito (translationY) e scambia posto con la vicina appena
 * la supera per metà: l'ordine si aggiorna subito, quindi le posizioni 1, 2, 3 restano sempre
 * vere. Le frecce restano per chi preferisce i tocchi singoli (e per l'accessibilità).
 */
@Composable
private fun DraggableRankingList(
    order: List<String>,
    labels: Map<String, String>,
    enabled: Boolean,
    onOrderChange: (List<String>) -> Unit
) {
    // Fra una riga e l'altra lo stesso stacco delle altre liste; il calcolo dello scambio sotto
    // legge questo stesso valore, quindi resta coerente.
    val spacing = AppTheme.Space8
    val spacingPx = with(LocalDensity.current) { spacing.toPx() }
    var draggedId by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableStateOf(0f) }
    val rowHeights = remember { mutableStateMapOf<String, Int>() }
    // Il callback del gesto è creato una volta: legge sempre l'ordine più recente da qui.
    val currentOrder by rememberUpdatedState(order)
    val currentOnChange by rememberUpdatedState(onOrderChange)

    fun onDrag(id: String, delta: Float) {
        dragOffset += delta
        val list = currentOrder
        val index = list.indexOf(id)
        if (index < 0) return
        if (dragOffset > 0 && index < list.lastIndex) {
            val next = list[index + 1]
            val threshold = ((rowHeights[next] ?: 0) + spacingPx) / 2f
            if (dragOffset > threshold) {
                currentOnChange(list.swapped(index, index + 1))
                dragOffset -= (rowHeights[next] ?: 0) + spacingPx
            }
        } else if (dragOffset < 0 && index > 0) {
            val prev = list[index - 1]
            val threshold = ((rowHeights[prev] ?: 0) + spacingPx) / 2f
            if (-dragOffset > threshold) {
                currentOnChange(list.swapped(index, index - 1))
                dragOffset += (rowHeights[prev] ?: 0) + spacingPx
            }
        }
    }

    fun endDrag() {
        draggedId = null
        dragOffset = 0f
    }

    val rowShape = remember(AppTheme.SmallElementRadius) { RoundedCornerShape(AppTheme.SmallElementRadius) }
    Column(verticalArrangement = Arrangement.spacedBy(spacing)) {
        order.forEachIndexed { index, optionId ->
            key(optionId) {
                val isDragged = draggedId == optionId
                val dragModifier = if (enabled) {
                    Modifier.pointerInput(optionId) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { draggedId = optionId; dragOffset = 0f },
                            onDragEnd = { endDrag() },
                            onDragCancel = { endDrag() },
                            onDrag = { change, amount -> change.consume(); onDrag(optionId, amount.y) }
                        )
                    }
                } else Modifier
                val handleModifier = if (enabled) {
                    Modifier.pointerInput(optionId) {
                        detectDragGestures(
                            onDragStart = { draggedId = optionId; dragOffset = 0f },
                            onDragEnd = { endDrag() },
                            onDragCancel = { endDrag() },
                            onDrag = { change, amount -> change.consume(); onDrag(optionId, amount.y) }
                        )
                    }
                } else Modifier
                RankingDraftRow(
                    position = index + 1,
                    label = labels[optionId] ?: "",
                    canMoveUp = index > 0 && enabled,
                    canMoveDown = index < order.lastIndex && enabled,
                    onMoveUp = { onOrderChange(order.swapped(index, index - 1)) },
                    onMoveDown = { onOrderChange(order.swapped(index, index + 1)) },
                    isDragged = isDragged,
                    rowShape = rowShape,
                    handleModifier = handleModifier,
                    modifier = Modifier
                        .onSizeChanged { rowHeights[optionId] = it.height }
                        .zIndex(if (isDragged) 1f else 0f)
                        .graphicsLayer {
                            if (isDragged) {
                                translationY = dragOffset
                                scaleX = if(AppTheme.isNothing)1f else 1.02f
                                scaleY = if(AppTheme.isNothing)1f else 1.02f
                                shadowElevation = if(AppTheme.isNothing)0f else 8.dp.toPx()
                                shape = rowShape
                                clip = true
                            }
                        }
                        .then(dragModifier)
                )
            }
        }
    }
}

/** Una riga della propria classifica in compilazione: maniglia, posizione, opzione, frecce su/giù. */
@Composable
private fun RankingDraftRow(
    position: Int,
    label: String,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    isDragged: Boolean = false,
    rowShape: RoundedCornerShape = RoundedCornerShape(AppTheme.SmallElementRadius),
    handleModifier: Modifier = Modifier,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(rowShape)
            .background(if(AppTheme.isNothing) {if(isDragged)AppTheme.TrackFill else AppTheme.CardSurface} else if (isDragged) AppTheme.TintBlue else AppTheme.TintSlate)
            .padding(end = AppTheme.Space4, top = AppTheme.Space4, bottom = AppTheme.Space4),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Maniglia: tre righe orizzontali, area di tocco generosa.
        Box(
            modifier = Modifier
                .size(width = 36.dp, height = 40.dp)
                .then(handleModifier),
            contentAlignment = Alignment.Center
        ) {
            DragHandleIcon(color = if (isDragged) AppTheme.PrimaryBlue else AppTheme.TextFaint)
        }
        PositionBadge(position = position, highlighted = position == 1)
        Spacer(modifier = Modifier.width(AppTheme.Space12))
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = AppTheme.TextDark,
            modifier = Modifier.weight(1f)
        )
        MoveButton(up = true, enabled = canMoveUp, onClick = onMoveUp)
        MoveButton(up = false, enabled = canMoveDown, onClick = onMoveDown)
    }
}

@Composable
private fun MoveButton(up: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(if(AppTheme.isNothing)44.dp else 40.dp)
            .semantics {contentDescription=if(up)"Sposta su" else "Sposta giù"}
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        AppIcons.ChevronRight(
            modifier = Modifier.size(20.dp).rotate(if (up) -90f else 90f),
            color = if (enabled) AppTheme.TextDark else AppTheme.FieldOutline
        )
    }
}

@Composable
private fun PositionBadge(position: Int, highlighted: Boolean) {
    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(if (highlighted) AppTheme.PrimaryBlue else AppTheme.SurfaceWhite),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "$position",
            style = MaterialTheme.typography.labelMedium,
            color = if (highlighted) Color.White else AppTheme.TextDark
        )
    }
}

/** Classifica della classe: posizione, opzione, barra proporzionale ai punti. */
@Composable
private fun RankingResults(results: List<RankingPollResultDto>, maxPoints: Int, myFirstId: String?) {
    // A pari punti (e pari primi posti) la posizione è la stessa: precalcolo O(N).
    val positions = remember(results) {
        val firstIndexByScore = HashMap<Pair<Int, Int>, Int>(results.size)
        IntArray(results.size) { index ->
            val r = results[index]
            val first = firstIndexByScore.getOrPut(r.points to r.firstPlaces) { index }
            first + 1
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(AppTheme.Space8)) {
        results.forEachIndexed { index, result ->
            val position = positions[index]
            val fraction = if (maxPoints > 0) (result.points.toFloat() / maxPoints).coerceIn(0f, 1f) else 0f
            val barColor = if (position == 1) AppTheme.PrimaryBlue else AppTheme.TextFaint
            val barProgressState = if (AppTheme.reduceMotion || AppTheme.liteEffects) {
                rememberUpdatedState(fraction)
            } else {
                animateFloatAsState(
                    targetValue = fraction,
                    animationSpec = ailaMoveSpec(AilaDuration.Slow),
                    label = "rankingResultBar"
                )
            }
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PositionBadge(position = position, highlighted = position == 1 && result.points > 0)
                    Spacer(modifier = Modifier.width(AppTheme.Space8))
                    Text(
                        text = result.label,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (index == 0) FontWeight.Bold else FontWeight.Normal,
                        color = AppTheme.TextDark,
                        modifier = Modifier.weight(1f)
                    )
                    if (result.optionId == myFirstId) {
                        AppIcons.Star(modifier = Modifier.size(13.dp), color = AppTheme.TintAmberInk)
                        Spacer(modifier = Modifier.width(AppTheme.Space4))
                    }
                    Text(
                        text = if (result.points == 1) "1 pt" else "${result.points} pt",
                        style = MaterialTheme.typography.labelMedium,
                        color = AppTheme.TextMuted
                    )
                }
                Spacer(modifier = Modifier.height(AppTheme.Space4))
                Box(
                    modifier = Modifier
                        .padding(start = 34.dp)
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(AppTheme.TintSlate)
                        .drawBehind {
                            val p = barProgressState.value
                            if (p > 0f) {
                                drawRoundRect(
                                    color = barColor,
                                    size = Size(size.width * p, size.height),
                                    cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                                )
                            }
                        }
                )
            }
        }
        if (myFirstId != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIcons.Star(modifier = Modifier.size(11.dp), color = AppTheme.TintAmberInk)
                Spacer(modifier = Modifier.width(AppTheme.Space4))
                Text(text = "il tuo primo posto", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Normal, color = AppTheme.TextFaint)
            }
        }
    }
}

@Composable
private fun DragHandleIcon(color: Color) {
    Canvas(modifier = Modifier.size(width = 16.dp, height = 12.dp)) {
        val stroke = 2.dp.toPx()
        for (i in 0..2) {
            val y = stroke / 2 + i * (size.height - stroke) / 2f
            drawLine(
                color = color,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = stroke,
                cap = StrokeCap.Round
            )
        }
    }
}

private fun List<String>.swapped(i: Int, j: Int): List<String> =
    toMutableList().also { list ->
        val tmp = list[i]
        list[i] = list[j]
        list[j] = tmp
    }
