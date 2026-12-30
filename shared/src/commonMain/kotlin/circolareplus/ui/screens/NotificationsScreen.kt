package circolareplus.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import circolareplus.design.AilaEmptyState
import circolareplus.design.AilaCard
import circolareplus.design.AilaDot
import circolareplus.design.AilaIconTile
import circolareplus.design.AppIcons
import circolareplus.design.AppTheme
import circolareplus.domain.model.NotificationLogEntry

/**
 * Storico locale delle notifiche ricevute (mai sul server, si autoelimina dopo qualche giorno
 * — vedi [circolareplus.data.local.LocalSettingsManager]). Prima d'ora la campanella in Home
 * portava semplicemente al Profilo: non esisteva alcuna schermata che mostrasse le notifiche
 * effettivamente ricevute.
 */
@Composable
fun NotificationsScreen(
    notifications: List<NotificationLogEntry> = emptyList(),
    onNotificationClick: (NotificationLogEntry) -> Unit = {}
) {
    // Le notifiche con una categoria riconosciuta (circolari, bacheca, mappa posti, sondaggi...)
    // portano dritte alla schermata giusta tramite onNotificationClick. Il dialog di dettaglio
    // resta solo per quelle senza categoria (es. una push generica): lì non c'è una destinazione
    // certa, quindi si mostra almeno il testo per intero.
    var selectedForDetail by remember { mutableStateOf<NotificationLogEntry?>(null) }
    selectedForDetail?.let { entry ->
        NotificationDetailDialog(entry = entry, onDismiss = { selectedForDetail = null })
    }

    if (notifications.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            AilaEmptyState(
                title = "Nessuna notifica recente",
                message = "Le notifiche vengono eliminate automaticamente dopo qualche giorno.",
                icon = { AppIcons.Bell(modifier = Modifier.size(30.dp), color = AppTheme.PrimaryBlue) }
            )
        }
        return
    }

    circolareplus.design.AilaAdaptiveCardList(
        items = notifications,
        key = { it.id },
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = AppTheme.Space16, vertical = AppTheme.Space12),
        spacing = AppTheme.Space8
    ) { _, entry ->
        NotificationCard(
            entry = entry,
            onClick = {
                if (entry.category.isBlank()) selectedForDetail = entry
                else onNotificationClick(entry)
            }
        )
    }
}

/** Tinta, colore icona e disegno della categoria, per riconoscere il tipo di notifica a colpo d'occhio. */
private data class CategoryVisual(val tint: Color, val ink: Color, val icon: @Composable (Color) -> Unit)

private val IconDocument: @Composable (Color) -> Unit = { AppIcons.Document(modifier = Modifier.size(19.dp), color = it) }
private val IconBulb: @Composable (Color) -> Unit = { AppIcons.Bulb(modifier = Modifier.size(19.dp), color = it) }
private val IconChair: @Composable (Color) -> Unit = { AppIcons.Chair(modifier = Modifier.size(19.dp), color = it) }
private val IconPencil: @Composable (Color) -> Unit = { AppIcons.Pencil(modifier = Modifier.size(19.dp), color = it) }
private val IconCalendar: @Composable (Color) -> Unit = { AppIcons.Calendar(modifier = Modifier.size(19.dp), color = it) }
private val IconBus: @Composable (Color) -> Unit = { AppIcons.Bus(modifier = Modifier.size(19.dp), color = it) }
private val IconProfile: @Composable (Color) -> Unit = { AppIcons.Profile(modifier = Modifier.size(19.dp), color = it) }
private val IconBell: @Composable (Color) -> Unit = { AppIcons.Bell(modifier = Modifier.size(19.dp), color = it) }

private fun categoryVisual(
    category: String,
    tintBlue: Color,
    tintBlueInk: Color,
    secondary: Color,
    onSecondary: Color,
    tertiary: Color,
    onTertiary: Color,
    tintSlate: Color,
    tintSlateInk: Color
): CategoryVisual = when (category) {
    NotificationKind.CIRCULARS.key -> CategoryVisual(tintBlue, tintBlueInk, IconDocument)
    NotificationKind.BOARD.key -> CategoryVisual(secondary, onSecondary, IconBulb)
    NotificationKind.SEATMAP.key, NOTIFICATION_CATEGORY_SEATMAP_PREFERENCES -> CategoryVisual(tertiary, onTertiary, IconChair)
    NotificationKind.POLLS.key, NOTIFICATION_CATEGORY_RANKING_POLLS -> CategoryVisual(tertiary, onTertiary, IconPencil)
    NotificationKind.CALENDAR.key -> CategoryVisual(tertiary, onTertiary, IconCalendar)
    NotificationKind.BUREAUCRACY.key -> CategoryVisual(tintBlue, tintBlueInk, IconDocument)
    NotificationKind.TRIP.key -> CategoryVisual(tertiary, onTertiary, IconBus)
    // Profilo: richiesta e esito del cambio nome (NOTIFICATION_CATEGORY_PROFILE, in MainAppShell).
    "profile" -> CategoryVisual(tintSlate, tintSlateInk, IconProfile)
    else -> CategoryVisual(tintSlate, tintSlateInk, IconBell)
}

@Composable
private fun NotificationCard(entry: NotificationLogEntry, onClick: () -> Unit) {
    // Prima il titolo usava un colore scuro fisso (0xFF0F172A): in tema scuro si confondeva quasi
    // del tutto con lo sfondo della card, rendendolo illeggibile. Ora tutti i testi seguono
    // AppTheme, che si adatta al tema, e la card resta sempre bianca — il non letto si vede dal
    // pallino in alto a destra invece che da uno sfondo blu acceso su tutta la riga.
    val tintBlue = AppTheme.TintBlue
    val tintBlueInk = AppTheme.TintBlueInk
    val secondary = AppTheme.SecondaryContainer
    val onSecondary = AppTheme.OnSecondaryContainer
    val tertiary = AppTheme.TertiaryContainer
    val onTertiary = AppTheme.OnTertiaryContainer
    val tintSlate = AppTheme.TintSlate
    val tintSlateInk = AppTheme.TintSlateInk
    val visual = remember(entry.category, tintBlue, tintBlueInk, secondary, onSecondary, tertiary, onTertiary, tintSlate, tintSlateInk) {
        categoryVisual(entry.category, tintBlue, tintBlueInk, secondary, onSecondary, tertiary, onTertiary, tintSlate, tintSlateInk)
    }
    val timeLabel = remember(entry.receivedAtMillis) { relativeTimeLabel(entry.receivedAtMillis) }

    AilaCard(onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(AppTheme.Space12),
            verticalAlignment = Alignment.Top
        ) {
            AilaIconTile(tint = visual.tint, size = 40.dp) { visual.icon(visual.ink) }
            Spacer(modifier = Modifier.width(AppTheme.Space12))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (entry.read) FontWeight.SemiBold else FontWeight.Bold,
                    color = AppTheme.TextDark,
                    maxLines = 2
                )
                if (entry.body.isNotBlank()) {
                    Spacer(modifier = Modifier.height(AppTheme.Space4))
                    Text(
                        text = entry.body,
                        style = MaterialTheme.typography.bodyMedium,
                        color = AppTheme.TextMuted,
                        maxLines = 2
                    )
                }
                Spacer(modifier = Modifier.height(AppTheme.Space4))
                Text(text = timeLabel, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Normal, color = AppTheme.TextFaint)
            }
            if (!entry.read) {
                Spacer(modifier = Modifier.width(AppTheme.Space8))
                AilaDot(color = AppTheme.PrimaryBlue, size = 8.dp, modifier = Modifier.padding(top = AppTheme.Space4))
            }
        }
    }
}

/**
 * Dettaglio di una notifica senza categoria riconosciuta: titolo, testo per intero e quando è
 * arrivata. Quelle con categoria portano invece direttamente alla schermata giusta.
 */
@Composable
private fun NotificationDetailDialog(entry: NotificationLogEntry, onDismiss: () -> Unit) {
    circolareplus.design.AilaAlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            circolareplus.design.AilaTextButton(onClick = onDismiss) {
                Text("Chiudi", fontWeight = FontWeight.Bold, color = AppTheme.PrimaryBlue)
            }
        },
        icon = {
            AilaIconTile(tint = AppTheme.TintBlue) {
                AppIcons.Bell(modifier = Modifier.size(21.dp), color = AppTheme.TintBlueInk)
            }
        },
        title = {
            Text(
                text = entry.title,
                style = MaterialTheme.typography.titleLarge,
                color = AppTheme.TextDark
            )
        },
        text = {
            Column {
                if (entry.body.isNotBlank()) {
                    Text(
                        text = entry.body,
                        style = MaterialTheme.typography.bodyLarge,
                        color = AppTheme.TextMuted
                    )
                    Spacer(modifier = Modifier.height(AppTheme.Space12))
                }
                Text(
                    text = "Ricevuta ${relativeTimeLabel(entry.receivedAtMillis).lowercase()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppTheme.TextFaint
                )
            }
        },
        containerColor = AppTheme.SurfaceWhite,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(AppTheme.CardCornerRadius)
    )
}

/** Etichetta relativa semplice ("adesso", "X min fa", "X h fa", "X g fa") senza dipendenze da librerie data/ora esterne. */
private fun relativeTimeLabel(receivedAtMillis: Long): String {
    val diffMillis = (circolareplus.platform.currentTimeMillis() - receivedAtMillis).coerceAtLeast(0)
    val minutes = diffMillis / (60 * 1000)
    val hours = minutes / 60
    val days = hours / 24
    return when {
        minutes < 1 -> "Adesso"
        minutes < 60 -> "$minutes min fa"
        hours < 24 -> "$hours h fa"
        else -> "$days g fa"
    }
}
