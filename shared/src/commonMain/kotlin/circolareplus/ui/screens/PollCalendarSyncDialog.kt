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
import circolareplus.data.remote.dto.PollCalendarSyncPreviewDto
import circolareplus.design.*
import circolareplus.util.formatDayMonth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun PollCalendarSyncDialog(
    subject: String,
    loadPreview: suspend () -> PollCalendarSyncPreviewDto,
    synchronize: suspend (PollCalendarSyncPreviewDto, List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var preview by remember { mutableStateOf<PollCalendarSyncPreviewDto?>(null) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var refresh by remember { mutableStateOf(0) }
    var confirm by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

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

    LaunchedEffect(refresh) {
        loading = true
        preview = null
        error = null
        try {
            preview = loadPreview()
            selected = preview!!.previousEvents.filter { it.selectedByDefault }.map { it.id }.toSet()
        } catch (e: CancellationException) { throw e
        } catch (e: Exception) { error = e.message ?: "Impossibile leggere il calendario."
        } finally { loading = false }
    }
    if (confirm) preview?.let { data ->
        circolareplus.design.AilaAlertDialog(onDismissRequest = { confirm = false }, title = { Text("Aggiornare il calendario?") },
            text = { Text("Saranno aggiornate ${data.dates.size} date del sondaggio e sostituiti ${selected.size} vecchi eventi selezionati. Gli altri eventi resteranno nel calendario. Assegnazioni e bonus non cambiano.") },
            confirmButton = { circolareplus.design.AilaTextButton(onClick = {
                confirm = false
                busy = true
                error = null
                scope.launch {
                    try {
                        synchronize(data, selected.toList())
                        message = "Calendario aggiornato."
                        refresh++
                    } catch (e: CancellationException) { throw e
                    } catch (e: Exception) { error = e.message ?: "Aggiornamento non riuscito."
                    } finally { busy = false }
                }
            }) { Text("Aggiorna calendario") } },
            dismissButton = { circolareplus.design.AilaTextButton(onClick = { confirm = false }) { Text("Annulla") } })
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
                    modifier = Modifier.fillMaxSize().semantics { paneTitle = "Aggiorna calendario" }
                ) {
                    Column(Modifier.fillMaxSize().appSafeDrawingPadding()) {
                        Row(Modifier.fillMaxWidth().padding(AppTheme.Space16), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(AppTheme.Space12)) {
                            AilaIconButton(contentDescription = "Chiudi", enabled = !busy, onClick = close) { tint -> AppIcons.ChevronLeft(color = tint) }
                            Column(Modifier.weight(1f)) {
                                Text("Aggiorna calendario", style = MaterialTheme.typography.titleMedium, color = AppTheme.TextDark)
                                Text(subject, style = MaterialTheme.typography.bodySmall, color = AppTheme.TextMuted)
                            }
                            AilaIconButton(contentDescription = "Ricarica calendario", enabled = !loading && !busy, onClick = { message = null; refresh++ }) { tint -> AppIcons.Refresh(color = tint) }
                        }
                        AnimatedContent(
                            targetState = loading,
                            transitionSpec = {
                                if (AppTheme.reduceMotion || AppTheme.liteEffects) fadeIn(ailaFadeSpec(AilaDuration.Quick)) togetherWith fadeOut(ailaFadeSpec(AilaDuration.Quick))
                                else (fadeIn(ailaFadeSpec(AilaDuration.Quick)) + slideInVertically(ailaMoveSpec(AilaDuration.Quick)) { it / 24 }) togetherWith
                                    fadeOut(ailaFadeSpec(AilaDuration.Quick))
                            },
                            label = "pollCalendarSyncState",
                            modifier = Modifier.weight(1f).fillMaxWidth()
                        ) { isLoading ->
                            if (isLoading) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { circolareplus.design.AilaCircularProgress() }
                            } else {
                                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(AppTheme.Space16), verticalArrangement = Arrangement.spacedBy(AppTheme.Space12)) {
                                    item(key = "sync-header", contentType = "header") {
                                        Column(Modifier.animateItem()) {
                                            Text("Le date pubblicate del sondaggio aggiorneranno gli eventi già collegati. Seleziona anche le vecchie date da sostituire: quelle non selezionate resteranno presenti.", color = AppTheme.TextMuted)
                                            message?.let { Text(it, color = AppTheme.TintGreenInk) }
                                            error?.let { Text(it, color = AppTheme.TintRedInk) }
                                        }
                                    }
                                    preview?.let { data ->
                                        item(key = "sync-dates-title", contentType = "section_title") { Text("Date da riportare nel calendario", fontWeight = FontWeight.SemiBold, color = AppTheme.TextDark, modifier = Modifier.animateItem()) }
                                        itemsIndexed(data.dates, key = { idx, d -> "date-${d.date}-$idx" }, contentType = { _, _ -> "date" }) { _, date ->
                                            AilaCard(modifier = Modifier.animateItem()) {
                                                Column(Modifier.padding(AppTheme.Space16), verticalArrangement = Arrangement.spacedBy(AppTheme.Space8)) {
                                                    Text("${formatDayMonth(date.date)} ${date.date.take(4)}", fontWeight = FontWeight.SemiBold, color = AppTheme.TextDark)
                                                    Text(date.notes, color = AppTheme.TextMuted)
                                                }
                                            }
                                        }
                                        item(key = "sync-prev-title", contentType = "section_title") { Text("Vecchi eventi da sostituire (${selected.size})", fontWeight = FontWeight.SemiBold, color = AppTheme.TextDark, modifier = Modifier.animateItem()) }
                                        if (data.previousEvents.isEmpty()) item(key = "sync-prev-empty", contentType = "empty") {
                                            Text("Nessuna vecchia data da selezionare. Gli eventi collegati (${data.linkedCount}) saranno aggiornati senza duplicarli.", color = AppTheme.TextMuted, modifier = Modifier.animateItem())
                                        }
                                        itemsIndexed(data.previousEvents, key = { _, it -> it.id }, contentType = { _, _ -> "event" }) { _, event ->
                                            AilaCard(modifier = Modifier.animateItem()) {
                                                Row(Modifier.padding(AppTheme.Space12).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                                    circolareplus.design.AilaCheckbox(checked = event.id in selected, enabled = !busy,
                                                        onCheckedChange = { checked -> selected = if (checked) selected + event.id else selected - event.id })
                                                    Column(Modifier.weight(1f)) {
                                                        Text("${formatDayMonth(event.date)} ${event.date.take(4)}" + (event.startTime?.let { " · $it" } ?: ""), color = AppTheme.TextDark)
                                                        Text(event.notes ?: "Senza note", color = AppTheme.TextMuted, style = MaterialTheme.typography.bodySmall)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        AilaPrimaryButton(text = if (busy) "Aggiornamento…" else "Aggiorna calendario",
                            enabled = !loading && !busy && preview != null, modifier = Modifier.fillMaxWidth().padding(AppTheme.Space16),
                            onClick = { confirm = true })
                    }
                }
            }
        }
    }
}
