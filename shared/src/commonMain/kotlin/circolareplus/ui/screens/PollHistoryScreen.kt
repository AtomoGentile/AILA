package circolareplus.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import circolareplus.data.remote.dto.PollAssignmentDto
import circolareplus.data.remote.dto.PollSummaryDto
import circolareplus.data.remote.dto.PollCalendarSyncPreviewDto
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import circolareplus.design.AilaCard
import circolareplus.design.AilaDuration
import circolareplus.design.AilaIconTile
import circolareplus.design.AppIcons
import circolareplus.design.AppTheme
import circolareplus.design.ailaAppear
import circolareplus.design.ailaFadeSpec
import circolareplus.design.ailaMoveSpec
import circolareplus.design.ailaPressable
import circolareplus.util.formatDayMonth
import circolareplus.util.weekdayName

/** Risultati pubblicati, confronto delle revisioni, sincronizzazione del calendario ed export PDF.
 * Il rappresentante gestisce revisioni e calendario; il PDF segue i permessi dello storico.
 */
@Composable
fun PollHistoryScreen(
    polls: List<PollSummaryDto>,
    /** Solo il Rappresentante elimina i sondaggi e porta le date sul calendario; il resto della classe legge. */
    canManage: Boolean = true,
    expandedPollId: String?,
    isLoadingResults: Boolean,
    resultsError: String?,
    assignments: List<PollAssignmentDto>,
    onToggleResults: (String) -> Unit,
    onDelete: (String) -> Unit,
    loadCalendarSync: (suspend (String) -> PollCalendarSyncPreviewDto)? = null,
    syncCalendar: (suspend (String, PollCalendarSyncPreviewDto, List<String>) -> Unit)? = null,
    exportPdf: (suspend (String) -> Unit)? = null,
    publishRevision: (suspend (String, circolareplus.data.remote.dto.PollAssignmentPreviewDto) -> Unit)? = null,
    restoreRevision: (suspend (String, circolareplus.data.remote.dto.PollAssignmentPreviewDto) -> Unit)? = null,
    loadAssignmentPreview: (suspend (String, String?) -> circolareplus.data.remote.dto.PollAssignmentPreviewDto)? = null
) {
    var pendingDeleteId by remember { mutableStateOf<String?>(null) }
    var previewPoll by remember { mutableStateOf<PollSummaryDto?>(null) }
    var calendarPoll by remember { mutableStateOf<PollSummaryDto?>(null) }
    var exportingPollId by remember { mutableStateOf<String?>(null) }
    var exportError by remember { mutableStateOf<Pair<String, String>?>(null) }
    val scope = rememberCoroutineScope()
    calendarPoll?.let { poll ->
        if (canManage && loadCalendarSync != null && syncCalendar != null) PollCalendarSyncDialog(
            subject = poll.subject, loadPreview = { loadCalendarSync(poll.id) },
            synchronize = { data, ids -> syncCalendar(poll.id, data, ids) }, onDismiss = { calendarPoll = null })
    }
    previewPoll?.let { poll ->
        if (canManage && loadAssignmentPreview != null) PollAssignmentPreviewDialog(
            pollId = poll.id,
            subject = poll.subject,
            loadPreview = { basis -> loadAssignmentPreview(poll.id, basis) },
            publishRevision = publishRevision?.let { action -> { data -> action(poll.id, data) } },
            restoreRevision = restoreRevision?.let { action -> { data -> action(poll.id, data) } },
            onDismiss = { previewPoll = null }
        )
    }

    if (pendingDeleteId != null) {
        circolareplus.design.AilaConfirmDialog(
            title = "Eliminare il sondaggio?",
            message = "Voti e risultati collegati andranno persi. L'azione non può essere annullata.",
            onDismiss = { pendingDeleteId = null },
            onConfirm = {
                onDelete(pendingDeleteId!!)
                pendingDeleteId = null
            }
        )
    }

    val horizontalPadding = if (AppTheme.isNothing) 20.dp else AppTheme.Space16
    Column(modifier = Modifier.fillMaxSize().background(AppTheme.BackgroundLight)) {
        // isCalculated implica già che il sondaggio è stato chiuso/calcolato (automaticamente
        // o tramite pulsante "Calcola risultati" con force=true), indipendentemente da quanti
        // studenti avessero effettivamente inviato: usare submittedCount == totalStudents qui
        // escludeva i sondaggi chiusi in anticipo, che restavano bloccati (né attivi né in storico).
        val completedPolls = polls.filter { it.isCalculated && it.totalStudents > 0 }
        AnimatedContent(
            targetState = completedPolls.isEmpty(),
            transitionSpec = {
                if (AppTheme.reduceMotion) fadeIn(ailaFadeSpec(AilaDuration.Quick)) togetherWith fadeOut(ailaFadeSpec(AilaDuration.Quick))
                else (fadeIn(ailaFadeSpec(AilaDuration.Quick)) + slideInVertically(ailaMoveSpec(AilaDuration.Quick)) { it / 24 }) togetherWith
                    fadeOut(ailaFadeSpec(AilaDuration.Quick))
            },
            label = "pollHistoryEmptyState",
            modifier = Modifier.fillMaxSize()
        ) { isEmpty ->
        if (isEmpty) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                SectionEmptyCard(
                    title = "Nessuno storico",
                    description = "Qui trovi i sondaggi di cui sono stati calcolati i risultati.",
                    modifier = Modifier.padding(horizontal = horizontalPadding, vertical = AppTheme.Space16),
                    icon = { AppIcons.Check(modifier = Modifier.size(30.dp), color = AppTheme.PrimaryBlue) }
                )
            }
        } else {
            circolareplus.design.AilaAdaptiveCardList(
                items = completedPolls,
                key = { poll -> poll.id },
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = horizontalPadding,
                    end = horizontalPadding,
                    top = AppTheme.Space16,
                    bottom = AppTheme.Space16 + circolareplus.design.LocalBottomBarPadding.current
                )
            ) { index, poll ->
                val isExpanded = expandedPollId == poll.id
                AilaCard(modifier = Modifier.ailaAppear(index)) {
                    Column(
                        modifier = Modifier
                            .padding(AppTheme.Space16)
                            .animateContentSize(ailaMoveSpec(AilaDuration.Quick))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                AilaIconTile(tint = AppTheme.TintBlue, size = 44.dp) {
                                    AppIcons.Check(modifier = Modifier.size(20.dp), color = AppTheme.TintBlueInk)
                                }
                                Spacer(modifier = Modifier.width(AppTheme.Space12))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        poll.subject,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = AppTheme.TextDark,
                                        maxLines = 1
                                    )
                                    Spacer(modifier = Modifier.height(AppTheme.Space4))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        StatusPill(
                                            text = if (poll.isPublished) "Pubblicato" else "Non pubblicato",
                                            tint = if (poll.isPublished) AppTheme.TintGreen else AppTheme.TintSlate,
                                            ink = if (poll.isPublished) AppTheme.TintGreenInk else AppTheme.TextFaint
                                        )
                                        Spacer(modifier = Modifier.width(AppTheme.Space8))
                                        StatusPill(
                                            text = "${poll.totalStudents} student${if (poll.totalStudents == 1) "e" else "i"}",
                                            tint = AppTheme.TintSlate,
                                            ink = AppTheme.TintSlateInk
                                        )
                                    }
                                }
                            }
                            // 44dp e un nome: a 36dp senza descrizione era un cestino muto e
                            // difficile da centrare. Il nome dice anche quale sondaggio si elimina.
                            if (canManage) circolareplus.design.AilaIconControl(
                                onClick = { pendingDeleteId = poll.id },
                                modifier = Modifier
                                    .size(44.dp)
                                    .semantics { contentDescription = "Elimina sondaggio ${poll.subject}" }
                            ) {
                                AppIcons.Trash(modifier = Modifier.size(16.dp), color = AppTheme.TintRedInk)
                            }
                        }

                        if (poll.calculationAlgorithm == "legacy") {
                            Spacer(Modifier.height(AppTheme.Space8))
                            Text("Calendario calcolato prima dell’aggiornamento. Confronta per vedere cosa cambierebbe.",
                                color = AppTheme.TextMuted, style = MaterialTheme.typography.bodySmall)
                        }
                        Spacer(modifier = Modifier.height(AppTheme.Space12))
                        val chevronRotation by animateFloatAsState(
                            targetValue = if (isExpanded) 90f else 0f,
                            animationSpec = ailaMoveSpec(AilaDuration.Quick),
                            label = "pollHistoryChevron"
                        )
                        circolareplus.design.AilaTextButton(
                            onClick = { onToggleResults(poll.id) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (isExpanded) "Chiudi risultati" else "Vedi risultati")
                            Spacer(modifier = Modifier.width(AppTheme.Space4))
                            AppIcons.ChevronRight(
                                modifier = Modifier.size(14.dp).graphicsLayer { rotationZ = chevronRotation },
                                color = AppTheme.PrimaryBlue
                            )
                        }

                        if (canManage && loadAssignmentPreview != null) {
                            circolareplus.design.AilaSecondaryButton(
                                text = "Confronta calendario",
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { previewPoll = poll }
                            )
                            Spacer(Modifier.height(AppTheme.Space8))
                        }

                        if (canManage && loadCalendarSync != null && syncCalendar != null) {
                            circolareplus.design.AilaSecondaryButton(text = "Aggiorna date nel calendario",
                                modifier = Modifier.fillMaxWidth(), onClick = { calendarPoll = poll })
                            Spacer(Modifier.height(AppTheme.Space8))
                        }
                        if (exportPdf != null) {
                            circolareplus.design.AilaPrimaryButton(text = if (exportingPollId == poll.id) "Generazione PDF…" else "Esporta PDF date e studenti",
                                modifier = Modifier.fillMaxWidth(), enabled = exportingPollId == null,
                                onClick = {
                                    exportingPollId = poll.id
                                    exportError = null
                                    scope.launch {
                                        try { exportPdf(poll.id)
                                        } catch (e: CancellationException) { throw e
                                        } catch (e: Exception) { exportError = poll.id to (e.message ?: "Impossibile esportare il PDF.")
                                        } finally { exportingPollId = null }
                                    }
                                })
                            if (exportError?.first == poll.id) Text(exportError!!.second, color = AppTheme.TintRedInk, style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.height(AppTheme.Space8))
                        }

                        AnimatedVisibility(
                            visible = isExpanded,
                            enter = if (AppTheme.reduceMotion) fadeIn(ailaFadeSpec(AilaDuration.Quick))
                                else expandVertically(ailaMoveSpec(AilaDuration.Standard)) + fadeIn(ailaFadeSpec(AilaDuration.Quick)),
                            exit = if (AppTheme.reduceMotion) fadeOut(ailaFadeSpec(AilaDuration.Quick))
                                else shrinkVertically(ailaMoveSpec(AilaDuration.Quick)) + fadeOut(ailaFadeSpec(AilaDuration.Quick))
                        ) {
                            Column {
                                Spacer(modifier = Modifier.height(AppTheme.Space4))
                                HorizontalDivider(color = AppTheme.Hairline)
                                Spacer(modifier = Modifier.height(AppTheme.Space12))
                                val resultsPhase = when {
                                    isLoadingResults -> "loading"
                                    resultsError != null -> "error"
                                    assignments.isEmpty() -> "empty"
                                    else -> "ready"
                                }
                                AnimatedContent(
                                    targetState = resultsPhase,
                                    transitionSpec = {
                                        if (AppTheme.reduceMotion) fadeIn(ailaFadeSpec(AilaDuration.Quick)) togetherWith fadeOut(ailaFadeSpec(AilaDuration.Quick))
                                        else (fadeIn(ailaFadeSpec(AilaDuration.Quick)) + slideInVertically(ailaMoveSpec(AilaDuration.Quick)) { it / 16 }) togetherWith
                                            fadeOut(ailaFadeSpec(AilaDuration.Quick))
                                    },
                                    label = "pollHistoryResultsPhase"
                                ) { phase ->
                                    when (phase) {
                                        "loading" -> Text(
                                            "Calcolo risultati…",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = AppTheme.TextFaint
                                        )
                                        "error" -> Text(
                                            resultsError.orEmpty(),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = AppTheme.TintRedInk
                                        )
                                        "empty" -> Text(
                                            "Nessuna assegnazione (nessun voto ricevuto ancora).",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = AppTheme.TextFaint
                                        )
                                        else -> Column(verticalArrangement = Arrangement.spacedBy(AppTheme.Space8)) {
                                            assignments.forEachIndexed { rowIndex, a ->
                                                Box(modifier = Modifier.ailaAppear(rowIndex)) {
                                                    AssignmentRow(a)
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
    }
}

/** Pillola di stato compatta ("Pubblicato", "12 studenti"): sostituisce il singolo badge fisso. */
@Composable
private fun StatusPill(text: String, tint: Color, ink: Color) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = ink,
        modifier = Modifier
            // ButtonCornerRadius e' gia' una capsula (100dp): stessa forma dei pulsanti.
            .clip(RoundedCornerShape(AppTheme.ButtonCornerRadius))
            .background(tint)
            .padding(horizontal = AppTheme.Space8, vertical = AppTheme.Space4)
    )
}

/** Riga di un'assegnazione: iniziali dello studente, nome e data leggibile invece dell'ISO grezzo. */
@Composable
private fun AssignmentRow(assignment: PollAssignmentDto) {
    val name = assignment.studentName ?: assignment.studentId
    val initials = name.trim().split(" ").mapNotNull { it.firstOrNull()?.uppercaseChar() }.take(2).joinToString("")
    val dateLabel = assignment.slotDate?.let { iso ->
        val weekday = weekdayName(iso).take(3)
        val dayMonth = formatDayMonth(iso)
        if (weekday.isNotEmpty() && dayMonth.isNotEmpty()) "$weekday $dayMonth" else iso
    } ?: ""

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(28.dp).clip(CircleShape).background(AppTheme.TintViolet),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initials.ifEmpty { "?" },
                style = MaterialTheme.typography.labelSmall,
                color = AppTheme.TintVioletInk
            )
        }
        Spacer(modifier = Modifier.width(AppTheme.Space8))
        Text(
            text = name,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = AppTheme.TextDark,
            modifier = Modifier.weight(1f),
            maxLines = 1
        )
        if (dateLabel.isNotEmpty()) {
            StatusPill(text = dateLabel, tint = AppTheme.TintSlate, ink = AppTheme.TintSlateInk)
        }
    }
}
