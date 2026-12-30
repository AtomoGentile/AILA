package circolareplus.ui.screens

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton

import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import circolareplus.design.AilaIconButton
import circolareplus.design.AilaBackBar
import circolareplus.design.AilaCard
import circolareplus.design.ailaTextTouchTarget
import circolareplus.design.AilaListRow
import circolareplus.design.AilaPrimaryButton
import circolareplus.design.AilaSectionTitle
import circolareplus.design.AilaSecondaryButton
import circolareplus.design.AilaSegmentedTabs
import circolareplus.design.AilaSwitch
import circolareplus.design.ailaAppear
import circolareplus.design.ailaFieldColors
import circolareplus.design.AppIcons
import circolareplus.design.AppTheme
import circolareplus.design.contrastingAccentInk
import circolareplus.design.NothingGlyphMark
import circolareplus.ai.LocalAiModel
import circolareplus.ai.deviceTierForRam
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Categorie di notifica che si possono spegnere una per una. */
enum class NotificationKind(val key: String, val label: String, val description: String) {
    CIRCULARS("circulars", "Circolari", "Quando la scuola pubblica una circolare nuova"),
    CALENDAR("calendar", "Calendario", "Nuove verifiche, scadenze e pagamenti"),
    BOARD("board", "Bacheca", "Nuove proposte della classe"),
    SEATMAP("seatmap", "Mappa posti", "Nuova disposizione o votazione aperta"),
    FORUM("forum", "Revisione tra pere", "Risposte e promemoria delle discussioni seguite"),
    POLLS("polls", "Sondaggi", "Nuovi sondaggi, interrogazioni e a ordinamento"),
    BUREAUCRACY("bureaucracy", "Burocrazia", "Nuove pratiche da consegnare"),
    TRIP("gita", "Gita", "Aggiornamenti e segnalazioni della gita"),
    PROFILE("profile", "Account", "Richieste ed esiti del cambio nome")
}

/**
 * Impostazioni.
 *
 * Prima non esistevano: la chiave AI stava in mezzo al profilo, le notifiche si potevano solo
 * accendere/spegnere in blocco per la bacheca, e non c'era alcun modo di cambiare tema.
 */
@Composable
fun SettingsScreen(
    apiKey: String,
    onSaveApiKey: (String) -> Unit,
    onTestApiKey: suspend (String) -> String,
    isDarkMode: Boolean,
    onDarkModeChange: (Boolean) -> Unit,
    uiStyle: circolareplus.design.UiStyle = circolareplus.design.UiStyle.AUTO,
    onUiStyleChange: (circolareplus.design.UiStyle) -> Unit = {},
    accent: circolareplus.design.AilaAccent = circolareplus.design.AilaAccent.Default,
    onAccentChange: (circolareplus.design.AilaAccent) -> Unit = {},
    secondaryAccent: circolareplus.design.AilaAccent = circolareplus.design.AilaAccent.VIOLET,
    onSecondaryAccentChange: (circolareplus.design.AilaAccent) -> Unit = {},
    tertiaryAccent: circolareplus.design.AilaAccent = circolareplus.design.AilaAccent.TEAL,
    onTertiaryAccentChange: (circolareplus.design.AilaAccent) -> Unit = {},
    isNotificationKindEnabled: (NotificationKind) -> Boolean,
    onNotificationKindChange: (NotificationKind, Boolean) -> Unit,
    systemNotificationsEnabled: Boolean = true,
    onToggleSystemNotifications: (Boolean) -> Unit = {},
    isRepresentative: Boolean = false,
    seatMapDummiesMenuEnabled: Boolean = true,
    onSeatMapDummiesMenuChange: (Boolean) -> Unit = {},
    aiProvider: String = "AILA_CLOUD",
    onAiProviderChange: (String) -> Unit = {},
    compatibleAiFormat: String = "OPENAI",
    compatibleAiBaseUrl: String = "",
    compatibleAiModel: String = "",
    compatibleAiApiKey: String = "",
    onSaveCompatibleAiSettings: (format: String, baseUrl: String, model: String, apiKey: String) -> Unit = { _, _, _, _ -> },
    onCompatibleAiFormatChange: (String) -> Unit = {},
    onTestCompatibleAi: suspend (format: String, baseUrl: String, model: String, apiKey: String) -> String = { _, _, _, _ -> "Non disponibile" },
    /** Frase da mostrare se l'AI locale non è utilizzabile qui (iPhone, emulatore non ARM). */
    localAiUnavailableReason: String? = null,
    localAiEnabled: Boolean = true,
    onLocalAiEnabledChange: (Boolean) -> Unit = {},
    /** false = sezione "AI locale" nascosta del tutto (vedi isOnDeviceAiOfferedHere). */
    showLocalAiSection: Boolean = true,
    /** RAM totale del telefono in MB, 0 se non rilevabile. */
    deviceRamMb: Int = 0,
    /** Modelli selezionabili, con il consigliato per questo telefono in prima posizione. */
    localModels: List<LocalAiModel> = emptyList(),
    selectedLocalModelId: String = "",
    onSelectLocalModel: (LocalAiModel) -> Unit = {},
    isLocalModelInstalled: (LocalAiModel) -> Boolean = { false },
    /**
     * Scarica il modello riportando l'avanzamento e restituisce un messaggio finale.
     *
     * È sospesa e gira nello scope di questa schermata: uscire dalle Impostazioni interrompe il
     * download. Non è una perdita — il pezzo già scaricato resta su disco e la volta dopo si
     * riparte da lì — ma va detto all'utente, ed è quello che fa la riga sotto al pulsante.
     */
    downloadLocalModel: suspend (LocalAiModel, (Long, Long) -> Unit) -> String = { _, _ -> "" },
    /** Ferma il download in corso (su Android anche il Worker che continua in background). */
    onCancelLocalModelDownload: (LocalAiModel) -> Unit = {},
    onDeleteLocalModel: (LocalAiModel) -> Unit = {},
    onTestLocalModel: suspend () -> String = { "Non disponibile" },
    /**
     * Byte occupati da modelli non piu' in catalogo, e come liberarli.
     *
     * Senza questo, chi aveva scaricato un modello poi rimosso — i build solo-GPU, tolti perche'
     * non si avviavano — si terrebbe qualche giga occupato da un file che nessuna schermata
     * mostra piu' e che quindi non potrebbe nemmeno cancellare dall'app.
     */
    orphanModelBytes: Long = 0L,
    onDeleteOrphanModels: () -> Long = { 0L },
    appVersion: String = "1.0",
    /** Voce "Diagnostica background": visibile in debug o dopo 7 tocchi su "Versione". */
    showDebugMenu: Boolean = false,
    onUnlockDebugMenu: () -> Unit = {},
    onOpenBackgroundDebug: () -> Unit = {},
    onOpenPrivacySettings: () -> Unit = {},
    onBackClick: () -> Unit,
    aiOnly: Boolean = false,
    onOpenLocalFiles: () -> Unit = {},
    onOpenAiSettings: () -> Unit = {},
    subjectColorsEnabled: Boolean = true,
    onSubjectColorsEnabledChange: (Boolean) -> Unit = {},
    daySelectorColorsEnabled: Boolean = true,
    onDaySelectorColorsEnabledChange: (Boolean) -> Unit = {},
    subjectColorOverrides: Map<String, String> = emptyMap(),
    onSubjectColorChange: (String, String?) -> Unit = { _, _ -> }
) {
    var apiKeyInput by remember(apiKey) { mutableStateOf(apiKey) }
    var apiKeyStatus by remember { mutableStateOf<String?>(null) }
    var isTesting by remember { mutableStateOf(false) }
    var selectedAiProvider by remember(aiProvider) { mutableStateOf(aiProvider) }
    var compatibleFormat by remember(compatibleAiFormat) { mutableStateOf(compatibleAiFormat) }
    var compatibleBaseUrl by remember(compatibleAiFormat, compatibleAiBaseUrl) { mutableStateOf(compatibleAiBaseUrl) }
    var compatibleModel by remember(compatibleAiFormat, compatibleAiModel) { mutableStateOf(compatibleAiModel) }
    var compatibleApiKey by remember(compatibleAiFormat, compatibleAiApiKey, apiKey) {
        mutableStateOf(if (compatibleAiFormat == "GOOGLE") compatibleAiApiKey.ifBlank { apiKey } else compatibleAiApiKey)
    }
    var compatibleStatus by remember { mutableStateOf<String?>(null) }
    var isTestingCompatible by remember { mutableStateOf(false) }
    var showAllModels by remember { mutableStateOf(false) }
    var isDownloading by remember { mutableStateOf(false) }
    var downloadedBytes by remember { mutableStateOf(0L) }
    var downloadTotalBytes by remember { mutableStateOf(0L) }
    var downloadStatus by remember { mutableStateOf<String?>(null) }
    var downloadJob by remember { mutableStateOf<Job?>(null) }
    var isTestingLocal by remember { mutableStateOf(false) }
    // Come per i filtri delle notifiche: "il modello è installato" è un file su disco, non stato
    // di Compose. Senza questo contatore la scheda continuerebbe a mostrare "Scarica" anche
    // dopo un download finito, finché non si esce e si rientra nella schermata.
    var modelsRevision by remember { mutableStateOf(0) }
    // "Installato?" letto una volta per modello e per revisione, non a ogni ridisegno: il
    // controllo tocca il disco e, per il modello di sistema, AICore — faceva scattare lo
    // scorrimento delle Impostazioni.
    val installedCache = remember(modelsRevision) { mutableMapOf<String, Boolean>() }
    fun isInstalledCached(model: LocalAiModel): Boolean =
        installedCache.getOrPut(model.id) { isLocalModelInstalled(model) }
    var selectedModelIdState by remember { mutableStateOf(selectedLocalModelId) }
    var orphansCleared by remember { mutableStateOf(false) }
    val activeModel = remember(selectedModelIdState, localModels) {
        localModels.firstOrNull { it.id == selectedModelIdState } ?: localModels.firstOrNull()
    }
    // I filtri delle notifiche stanno in LocalSettingsManager, che non è stato di Compose:
    // senza questo contatore gli interruttori non si muoverebbero al tocco, pur salvando.
    var notificationRevision by remember { mutableStateOf(0) }
    var versionTaps by remember { mutableStateOf(0) }
    var showBetaProgram by remember { mutableStateOf(false) }
    var showPwaBetaDialog by remember { mutableStateOf(false) }
    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
    if (showBetaProgram) {
        val enabled = circolareplus.update.AppUpdateManager.betaProgramEnabled
        circolareplus.design.AilaAlertDialog(onDismissRequest = { showBetaProgram = false },
            title = { Text("Programma beta") },
            text = { Text(if (enabled) "Ricevi le beta e le versioni stabili più recenti. Puoi tornare al canale stabile; la versione installata rimane fino a un aggiornamento più recente." else "Iscriviti per ricevere anche le versioni beta. Potrebbero contenere errori. L’installazione degli aggiornamenti richiede sempre la tua conferma.") },
            confirmButton = { circolareplus.design.AilaTextButton(onClick = {
                circolareplus.update.AppUpdateManager.setBetaProgram(!enabled)
                showBetaProgram = false
            }) { Text(if (enabled) "Esci dalla beta" else "Iscriviti alla beta") } },
            dismissButton = { circolareplus.design.AilaTextButton(onClick = { showBetaProgram = false }) { Text("Annulla") } })
    }
    if (showPwaBetaDialog) {
        circolareplus.design.AilaAlertDialog(
            onDismissRequest = { showPwaBetaDialog = false },
            title = { Text("Anteprima beta PWA") },
            text = { Text("Apri AILA sul canale beta in una pagina separata. L’indirizzo stabile resta disponibile; le beta possono contenere errori.") },
            confirmButton = {
                circolareplus.design.AilaTextButton(onClick = {
                    showPwaBetaDialog = false
                    uriHandler.openUri("https://beta.aila-scuola.pages.dev")
                }) { Text("Apri beta") }
            },
            dismissButton = {
                circolareplus.design.AilaTextButton(onClick = { showPwaBetaDialog = false }) { Text("Annulla") }
            }
        )
    }
    val scope = rememberCoroutineScope()

    Column(modifier = Modifier.fillMaxSize().background(AppTheme.BackgroundLight)) {
        AilaBackBar(title = if(aiOnly)"AI"else"Impostazioni", onBackClick = onBackClick)

        // Ogni sezione (titolo + card) e' un elemento: su tablet e iPad larghi le sezioni si
        // dispongono su due colonne (vedi AilaAdaptiveCardList), sul telefono una sotto l'altra.
        val sections = buildList<Pair<String, @Composable () -> Unit>> {
            if(!aiOnly){
            // --- Aspetto ------------------------------------------------------------------
            add("aspetto" to {
                Column {
                    AilaSectionTitle(text = "Aspetto", modifier = Modifier.ailaAppear(0))
                    Spacer(modifier = Modifier.height(AppTheme.Space12))
                    AilaCard(modifier = Modifier.ailaAppear(1)) {
                        Column(modifier = Modifier.padding(AppTheme.Space16)) {
                            Text(
                                text = "Tema",
                                style = MaterialTheme.typography.labelLarge,
                                color = AppTheme.TextDark
                            )
                            Spacer(modifier = Modifier.height(AppTheme.Space8))
                            AilaSegmentedTabs(
                                labels = listOf("Chiaro", "Scuro"),
                                selectedIndex = if (isDarkMode) 1 else 0,
                                onSelect = { index -> onDarkModeChange(index == 1) },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(AppTheme.Space16))
                            Text(
                                text = "Stile grafico",
                                style = MaterialTheme.typography.labelLarge,
                                color = AppTheme.TextDark
                            )
                            Spacer(modifier = Modifier.height(AppTheme.Space8))
                            val styles = circolareplus.design.UiStyle.entries
                            circolareplus.design.AilaFilterBar(
                                labels = styles.map { it.label },
                                selectedIndex = styles.indexOf(uiStyle),
                                onSelect = { index -> onUiStyleChange(styles[index]) },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(AppTheme.Space8))
                            Text(
                                text = when (uiStyle) {
                                    circolareplus.design.UiStyle.AUTO ->
                                        if (AppTheme.isChristmas) {
                                            "Tema natalizio attivo automaticamente (sfondo rosso, fiocchi di neve e decorazioni). Fuori dal periodo natalizio usa Liquid Glass su iPhone e iPad, Neural Expressive altrove."
                                        } else {
                                            "Liquid Glass su iPhone e iPad, Neural Expressive sulle altre piattaforme."
                                        }
                                    circolareplus.design.UiStyle.GLASS ->
                                        "Superfici di vetro traslucide e movimenti morbidi, come iOS."
                                    circolareplus.design.UiStyle.EXPRESSIVE ->
                                        "Colori pieni, forme che si deformano al tocco e movimenti vivaci, come Android."
                                    circolareplus.design.UiStyle.NOTHING ->
                                        "Superfici monocromatiche, testi leggibili, movimenti essenziali e Glyph a puntini per gli incastri in agenda."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = AppTheme.TextMuted
                            )
                            Spacer(modifier = Modifier.height(AppTheme.Space16))
                            Text(
                                text = "Effetti leggeri",
                                style = MaterialTheme.typography.labelLarge,
                                color = AppTheme.TextDark
                            )
                            Spacer(modifier = Modifier.height(AppTheme.Space8))
                            val liteOverride = AppTheme.liteEffectsOverride
                            val liteOptions = remember { listOf("Auto", "Attivi", "Disattivi") }
                            AilaSegmentedTabs(
                                labels = liteOptions,
                                selectedIndex = when (liteOverride) {
                                    null -> 0
                                    true -> 1
                                    false -> 2
                                },
                                onSelect = { index ->
                                    val next: Boolean? = when (index) {
                                        1 -> true
                                        2 -> false
                                        else -> null
                                    }
                                    circolareplus.data.AppContainer.settings.liteEffectsOverride = next
                                    AppTheme.liteEffectsOverride = next
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(AppTheme.Space8))
                            Text(
                                text = "Riduce sfocature, ombre e animazioni continue. In Auto si attiva su PWA e dispositivi base gamma.",
                                style = MaterialTheme.typography.bodySmall,
                                color = AppTheme.TextMuted
                            )
                            if (uiStyle == circolareplus.design.UiStyle.NOTHING) {
                                Spacer(modifier = Modifier.height(AppTheme.Space12))
                                circolareplus.design.NothingGlyphSettingsSection(Modifier.fillMaxWidth())
                            }
                            if (uiStyle != circolareplus.design.UiStyle.NOTHING) {
                                Spacer(Modifier.height(AppTheme.Space16))
                                Column(verticalArrangement = Arrangement.spacedBy(AppTheme.Space16)) {
                                    AccentPicker(
                                        label = "Primario",
                                        description = "Pulsanti principali e documenti PDF.",
                                        selected = accent,
                                        onSelect = onAccentChange
                                    )
                                    AccentPicker(
                                        label = "Secondario",
                                        description = "Istruzioni, circolari collegate e Bacheca.",
                                        selected = secondaryAccent,
                                        onSelect = onSecondaryAccentChange
                                    )
                                    AccentPicker(
                                        label = "Terziario",
                                        description = "Scadenze delle pratiche e dettagli del Calendario.",
                                        selected = tertiaryAccent,
                                        onSelect = onTertiaryAccentChange
                                    )
                                }
                            } else {
                                Spacer(Modifier.height(12.dp))
                                Text("Palette Nothing: bianco, nero e rosso. I colori personali tornano disponibili cambiando stile.",
                                    style = MaterialTheme.typography.bodySmall, color = AppTheme.TextMuted)
                            }

                        }
                    }
            
                }
            })
            add("subject-colors" to {
                Column {
                    AilaSectionTitle(text = "Colori materie")
                    Spacer(modifier = Modifier.height(AppTheme.Space12))
                    SubjectColorSettingsSection(
                        enabled = subjectColorsEnabled,
                        onEnabledChange = onSubjectColorsEnabledChange,
                        daySelectorEnabled = daySelectorColorsEnabled,
                        onDaySelectorEnabledChange = onDaySelectorColorsEnabledChange,
                        overrides = subjectColorOverrides,
                        onColorChange = onSubjectColorChange
                    )
                }
            })
            // --- Offline -----------------------------------------------------------------
            add("offline" to {
                Column {
                    AilaSectionTitle(text = "Uso offline")
                    Spacer(modifier = Modifier.height(AppTheme.Space12))
                    var offlineBytes by remember { mutableStateOf(0L) }
                    LaunchedEffect(Unit) {
                        offlineBytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                            circolareplus.platform.OfflineStore.totalBytes()
                        }
                    }
                    var syncProgress by remember { mutableStateOf<Float?>(null) }
                    var syncMessage by remember { mutableStateOf<String?>(null) }
                    var lastFullSync by remember { mutableStateOf(circolareplus.data.AppContainer.settings.lastFullOfflineSyncMillis) }
                    AilaCard {
                        Column(modifier = Modifier.padding(AppTheme.Space16)) {
                            Text(
                                text = "Dati salvati sul telefono",
                                style = MaterialTheme.typography.labelLarge,
                                color = AppTheme.TextDark
                            )
                            Spacer(modifier = Modifier.height(AppTheme.Space4))
                            Text(
                                text = "Senza rete puoi consultare circolari (con i PDF delle ultime), " +
                                    "calendario, sondaggi, bacheca e mappa posti come li hai visti l'ultima " +
                                    "volta. L'app si aggiorna da sola, anche chiusa: non devi ricordarti di niente. " +
                                    "Voti e modifiche richiedono la connessione.\n" +
                                    "Ultimo download completo: ${offlineAgeLabel(lastFullSync)} \u2022 " +
                                    "Spazio occupato: ${formatOfflineSize(offlineBytes)}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = AppTheme.TextMuted
                            )
                            Spacer(modifier = Modifier.height(AppTheme.Space12))
                            val progress = syncProgress
                            if (progress != null) {
                                circolareplus.design.AilaProgressBar(
                                    progress = progress,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(modifier = Modifier.height(AppTheme.Space8))
                            }
                            syncMessage?.let { message ->
                                Text(text = message, style = MaterialTheme.typography.bodySmall, color = AppTheme.TextMuted)
                                Spacer(modifier = Modifier.height(AppTheme.Space8))
                            }
                            AilaPrimaryButton(
                                text = if (progress != null) "Scarico\u2026 ${(progress * 100).toInt()}%" else "Aggiorna adesso",
                                onClick = {
                                    if (syncProgress == null) {
                                        syncProgress = 0f
                                        syncMessage = null
                                        scope.launch {
                                            val ok = circolareplus.data.OfflineSync.run { syncProgress = it }
                                            syncProgress = null
                                            offlineBytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                                                circolareplus.platform.OfflineStore.totalBytes()
                                            }
                                            lastFullSync = circolareplus.data.AppContainer.settings.lastFullOfflineSyncMillis
                                            syncMessage = when {
                                                ok -> "Fatto: l'app \u00e8 pronta per l'uso senza rete."
                                                circolareplus.data.remote.ConnectivityState.isOffline -> "Sei offline: riprova quando torni in rete."
                                                else -> "Un download \u00e8 gi\u00e0 in corso in sottofondo, riprova tra poco."
                                            }
                                        }
                                    }
                                },
                                fillMaxWidth = true,
                                enabled = syncProgress == null
                            )
                            Spacer(modifier = Modifier.height(AppTheme.Space8))
                            // Quante circolari (PDF e testo per la ricerca) tenere sul telefono. Si
                            // applica al prossimo aggiornamento: li' l'app scarica o libera i file.
                            var offlineLimit by remember {
                                mutableStateOf(circolareplus.data.AppContainer.settings.offlineCircularLimit)
                            }
                            AilaSecondaryButton(
                                text = "Circolari offline: " +
                                    (if (offlineLimit <= 0) "tutte" else offlineLimit.toString()) + " (tocca per cambiare)",
                                onClick = {
                                    val options = listOf(30, 60, 100, 0)
                                    val current = options.indexOf(offlineLimit).coerceAtLeast(0)
                                    offlineLimit = options[(current + 1) % options.size]
                                    circolareplus.data.AppContainer.settings.offlineCircularLimit = offlineLimit
                                },
                                compact = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(AppTheme.Space8))
                            LocalFilePreferencesControls(onOpenFiles = onOpenLocalFiles)
                            Spacer(modifier = Modifier.height(AppTheme.Space12))
                            var confirmClearOffline by remember { mutableStateOf(false) }
                            AilaSecondaryButton(
                                text = "Svuota dati offline",
                                onClick = { confirmClearOffline = true },
                                compact = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (confirmClearOffline) {
                                circolareplus.design.AilaConfirmDialog(
                                    title = "Svuotare i dati offline?",
                                    message = "Senza rete non vedrai circolari, calendario e bacheca finché non li scarichi di nuovo.",
                                    onDismiss = { confirmClearOffline = false },
                                    onConfirm = {
                                        confirmClearOffline = false
                                        scope.launch {
                                            offlineBytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                                                circolareplus.platform.OfflineStore.clear()
                                                circolareplus.platform.OfflineStore.totalBytes()
                                            }
                                            circolareplus.data.AppContainer.settings.lastFullOfflineSyncMillis = 0L
                                            lastFullSync = 0L
                                        }
                                    },
                                    confirmLabel = "Svuota"
                                )
                            }
                        }
                    }
            
                }
            })
            add("ai-link" to {
                Column {
                    AilaSectionTitle("AI")
                    Spacer(Modifier.height(AppTheme.Space12))
                    AilaCard(onClick=onOpenAiSettings){AilaListRow(title="AI",subtitle="Attivazione, ACA, provider, servizi e privacy",tint=AppTheme.TintBlue,
                        icon={AppIcons.Sparkle(Modifier.size(20.dp),AppTheme.PrimaryBlue)},onClick=onOpenAiSettings)}
                }
            })
            }
            if(!aiOnly){
            // --- Notifiche ----------------------------------------------------------------
            add("notifications" to {
                Column {
                    AilaSectionTitle(text = "Notifiche", modifier = Modifier.ailaAppear(2))
                    Spacer(modifier = Modifier.height(AppTheme.Space12))
                    AilaCard(modifier = Modifier.ailaAppear(3)) {
                        NotificationKind.entries.forEach { kind ->
                            AilaListRow(
                                title = kind.label,
                                subtitle = kind.description,
                                tint = AppTheme.TintBlue,
                                icon = { AppIcons.Bell(modifier = Modifier.size(19.dp), color = AppTheme.TintBlueInk) },
                                trailing = {
                                    AilaSwitch(
                                        checked = run {
                                            notificationRevision
                                            isNotificationKindEnabled(kind)
                                        },
                                        onCheckedChange = {
                                            onNotificationKindChange(kind, it)
                                            notificationRevision++
                                        }
                                    )
                                }
                            )
                            HorizontalDivider(color = AppTheme.Hairline, modifier = Modifier.padding(start = 72.dp))
                        }
                        AilaListRow(
                            title = "Notifiche di sistema",
                            subtitle = "Mostra notifiche nel pannello del dispositivo",
                            tint = AppTheme.TintBlue,
                            icon = { AppIcons.Bell(modifier = Modifier.size(19.dp), color = AppTheme.TintBlueInk) },
                            trailing = {
                                AilaSwitch(
                                    checked = systemNotificationsEnabled,
                                    onCheckedChange = { onToggleSystemNotifications(it) }
                                )
                            }
                        )
                        if (circolareplus.platform.LocalNothingGlyph.current.notificationSettingsAvailable) {
                            HorizontalDivider(color = AppTheme.Hairline, modifier = Modifier.padding(start = 16.dp))
                            circolareplus.design.NothingGlyphNotificationSettings(
                                modifier = Modifier.fillMaxWidth().padding(AppTheme.Space16)
                            )
                        }
                    }
            
                }
            })
            if (isRepresentative) add("seatmap-dummies" to {
                Column {
                    AilaSectionTitle(text = "Mappa posti", modifier = Modifier.ailaAppear(3))
                    Spacer(modifier = Modifier.height(AppTheme.Space12))
                    AilaCard {
                        AilaListRow(
                            title = "Gestione fantocci",
                            subtitle = "Mostra il menu per aggiungere o rimuovere fantocci nella Mappa Posti",
                            tint = AppTheme.TintBlue,
                            icon = { AppIcons.People(modifier = Modifier.size(19.dp), color = AppTheme.TintBlueInk) },
                            trailing = {
                                AilaSwitch(
                                    checked = seatMapDummiesMenuEnabled,
                                    onCheckedChange = onSeatMapDummiesMenuChange
                                )
                            }
                        )
                    }
                }
            })
            }
            if(aiOnly){
            add("ai-prefs" to { AiPreferencesControls() })
            // Il provider va scelto sempre qui, anche su dispositivi senza AI locale: prima
            // la scelta compariva solo nel riquadro AI locale (o in fondo alla schermata PWA).
            add("ai-provider" to {
                Column {
                    AilaSectionTitle(text = "Provider AI", modifier = Modifier.ailaAppear(4))
                    Spacer(modifier = Modifier.height(AppTheme.Space12))
                    AilaCard(modifier = Modifier.ailaAppear(5)) {
                        Column(modifier = Modifier.padding(AppTheme.Space16)) {
                            val localCanBeSelected = showLocalAiSection && localAiUnavailableReason == null
                            val providerLabels = buildList {
                                add("AILA")
                                add("API")
                                if (localCanBeSelected) add("Locale")
                            }
                            AilaSegmentedTabs(
                                labels = providerLabels,
                                selectedIndex = when (selectedAiProvider) {
                                    "GOOGLE_AI_STUDIO", "COMPATIBLE_API" -> 1
                                    "ON_DEVICE" -> if (localCanBeSelected) 2 else 0
                                    else -> 0
                                },
                                onSelect = { index ->
                                    selectedAiProvider = when (index) {
                                        1 -> if (compatibleFormat == "GOOGLE") "GOOGLE_AI_STUDIO" else "COMPATIBLE_API"
                                        2 -> "ON_DEVICE"
                                        else -> "AILA_CLOUD"
                                    }
                                    onAiProviderChange(selectedAiProvider)
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(AppTheme.Space8))
                            Text(
                                text = when (selectedAiProvider) {
                                    "AILA_CLOUD" -> "AILA è incluso: la chat usa il servizio dell'app, senza chiave personale."
                                    "COMPATIBLE_API" -> "Configura la chiave del provider nella sezione Chiavi AI."
                                    "ON_DEVICE" -> "L'AI locale gira su questo dispositivo."
                                    else -> "Google AI usa la chiave personale qui sotto."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Normal,
                                color = AppTheme.TextMuted
                            )
                        }
                    }
                }
            })

            // Una sola sezione "API" con selettore a tre opzioni (OpenAI, Anthropic, Google)
            add("ai-api" to {
                Column {
                    AilaSectionTitle(text = "API", modifier = Modifier.ailaAppear(4))
                    Spacer(modifier = Modifier.height(AppTheme.Space12))
                    AilaCard(modifier = Modifier.ailaAppear(5)) {
                        Column(modifier = Modifier.padding(AppTheme.Space16)) {
                            Text(
                                text = "Scegli il formato del tuo servizio. La chiave e le richieste restano su questo dispositivo.",
                                style = MaterialTheme.typography.bodySmall,
                                color = AppTheme.TextMuted
                            )
                            Spacer(modifier = Modifier.height(AppTheme.Space12))
                            Text("Formato API", style = MaterialTheme.typography.labelLarge, color = AppTheme.TextDark)
                            Spacer(modifier = Modifier.height(AppTheme.Space8))
                            val apiFormats = listOf("OpenAI", "Anthropic", "Google")
                            val selectedFormatIndex = when (compatibleFormat) {
                                "ANTHROPIC" -> 1
                                "GOOGLE" -> 2
                                else -> 0
                            }
                            AilaSegmentedTabs(
                                labels = apiFormats,
                                selectedIndex = selectedFormatIndex,
                                onSelect = { index ->
                                    compatibleFormat = when (index) {
                                        1 -> "ANTHROPIC"
                                        2 -> "GOOGLE"
                                        else -> "OPENAI"
                                    }
                                    compatibleStatus = null
                                    onCompatibleAiFormatChange(compatibleFormat)
                                    onAiProviderChange(if (compatibleFormat == "GOOGLE") "GOOGLE_AI_STUDIO" else "COMPATIBLE_API")
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(AppTheme.Space12))
                            val endpointPlaceholder = when (compatibleFormat) {
                                "ANTHROPIC" -> "https://api.anthropic.com/v1"
                                "GOOGLE" -> "https://generativelanguage.googleapis.com"
                                else -> "https://api.openai.com/v1"
                            }
                            if (compatibleFormat != "GOOGLE") {
                                OutlinedTextField(
                                    value = compatibleBaseUrl,
                                    onValueChange = { compatibleBaseUrl = it; compatibleStatus = null },
                                    label = { Text("Endpoint personalizzato (facoltativo)") },
                                    placeholder = { Text(endpointPlaceholder) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false),
                                    shape = RoundedCornerShape(AppTheme.SmallElementRadius + 2.dp),
                                    colors = ailaFieldColors(),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(modifier = Modifier.height(AppTheme.Space8))
                            } else {
                                Text(
                                    "Inserisci la chiave di Google AI Studio. Puoi scegliere il modello nel menu dell’Assistant.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppTheme.TextMuted
                                )
                                Spacer(modifier = Modifier.height(AppTheme.Space8))
                            }
                            val modelPlaceholder = when (compatibleFormat) {
                                "ANTHROPIC" -> "claude-3-5-sonnet-20241022"
                                "GOOGLE" -> "gemini-4-hydrogen"
                                else -> "gpt-4o-mini"
                            }
                            if (compatibleFormat != "GOOGLE") {
                                OutlinedTextField(
                                    value = compatibleModel,
                                    onValueChange = { compatibleModel = it; compatibleStatus = null },
                                    label = { Text("ID modello (selezionabile anche in chat)") },
                                    placeholder = { Text(modelPlaceholder) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false),
                                    shape = RoundedCornerShape(AppTheme.SmallElementRadius + 2.dp),
                                    colors = ailaFieldColors(),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(modifier = Modifier.height(AppTheme.Space8))
                            }
                            var isApiKeyVisible by remember { mutableStateOf(false) }
                            OutlinedTextField(
                                value = compatibleApiKey,
                                onValueChange = { compatibleApiKey = it; compatibleStatus = null },
                                label = { Text("Chiave API") },
                                singleLine = true,
                                visualTransformation = if (isApiKeyVisible) androidx.compose.ui.text.input.VisualTransformation.None else androidx.compose.ui.text.input.PasswordVisualTransformation(),
                                trailingIcon = {
                                    val iconLabel = if (isApiKeyVisible) "Nascondi chiave" else "Mostra chiave"
                                    AilaIconButton(
                                        contentDescription = iconLabel,
                                        onClick = { isApiKeyVisible = !isApiKeyVisible }
                                    ) { tint ->
                                        if (isApiKeyVisible) AppIcons.EyeOff(modifier = Modifier.size(19.dp), color = tint)
                                        else AppIcons.Eye(modifier = Modifier.size(19.dp), color = tint)
                                    }
                                },
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false),
                                shape = RoundedCornerShape(AppTheme.SmallElementRadius + 2.dp),
                                colors = ailaFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )
                            compatibleStatus?.let {
                                Spacer(modifier = Modifier.height(AppTheme.Space8))
                                Text(it, style = MaterialTheme.typography.bodySmall, color = AppTheme.TextMuted)
                            }
                            Spacer(modifier = Modifier.height(AppTheme.Space12))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(AppTheme.Space8),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AilaSecondaryButton(
                                    text = if (isTestingCompatible) "Provo…" else "Prova",
                                    onClick = {
                                        if (!isTestingCompatible) {
                                            isTestingCompatible = true
                                            scope.launch {
                                                compatibleStatus = onTestCompatibleAi(
                                                    compatibleFormat, compatibleBaseUrl.trim(),
                                                    compatibleModel.trim(), compatibleApiKey.trim()
                                                )
                                                isTestingCompatible = false
                                            }
                                        }
                                    }
                                )
                                Spacer(modifier = Modifier.weight(1f))
                                AilaPrimaryButton(
                                    text = "Salva",
                                    onClick = {
                                        onSaveCompatibleAiSettings(
                                            compatibleFormat,
                                            compatibleBaseUrl.trim(),
                                            compatibleModel.trim(),
                                            compatibleApiKey.trim()
                                        )
                                        if (compatibleFormat == "GOOGLE") {
                                            onSaveApiKey(compatibleApiKey.trim())
                                        }
                                        compatibleStatus = "Configurazione salvata su questo dispositivo."
                                    }
                                )
                            }
                        }
                    }
                }
            })
            // --- AI locale sul telefono -------------------------------------------------
            // Nascosta dove non potrà mai funzionare (iPhone con iOS < 26 o non idoneo).
            if (showLocalAiSection) add("ai-local" to {
                Column {
                    AilaSectionTitle(text = "AI locale (sul telefono)", modifier = Modifier.ailaAppear(6))
                    Spacer(modifier = Modifier.height(AppTheme.Space12))
                    AilaCard(modifier = Modifier.ailaAppear(7)) {
                        Column(modifier = Modifier.padding(AppTheme.Space16)) {
                            if (localAiUnavailableReason != null) {
                                // Su iPhone (e sugli emulatori non ARM) non c'è motore di inferenza:
                                // si dice perché, invece di mostrare un pulsante che non farebbe nulla.
                                Text(
                                    text = "Non disponibile su questo dispositivo",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = AppTheme.TextDark
                                )
                                Spacer(modifier = Modifier.height(AppTheme.Space8))
                                Text(
                                    text = localAiUnavailableReason,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppTheme.TextMuted
                                )
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Usa l'AI sul dispositivo", style = MaterialTheme.typography.labelLarge, color = AppTheme.TextDark)
                                        Text(
                                            "Consente l'AI locale come provider o come ripiego.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = AppTheme.TextMuted
                                        )
                                    }
                                    AilaSwitch(checked = localAiEnabled, onCheckedChange = onLocalAiEnabledChange)
                                }
                                Spacer(modifier = Modifier.height(AppTheme.Space12))
                                if (selectedAiProvider == "AILA_CLOUD") {
                                    Text(
                                        text = "La chat di AILA Assistant gira sul servizio incluso " +
                                            "dell'app (Gemma 4 26B A4B via il Worker di AILA): nessuna " +
                                            "chiave da configurare. La quota giornaliera la conta " +
                                            "Cloudflare e si rinnova a mezzanotte UTC; finita la " +
                                            "quota, la chat prova in automatico con la chiave qui " +
                                            "sotto o con l'AI locale.",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Normal,
                                        color = AppTheme.TextMuted
                                    )
                                    Spacer(modifier = Modifier.height(AppTheme.Space4))
                                }
                                if (selectedAiProvider == "ON_DEVICE") {
                                    Text(
                                        text = "L'AI sul telefono e' in beta: su molti telefoni e' " +
                                            "lenta. I riassunti delle circolari arrivano comunque " +
                                            "dal server appena pronti e fermano l'analisi sul telefono.",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Normal,
                                        color = AppTheme.TextMuted
                                    )
                                    Spacer(modifier = Modifier.height(AppTheme.Space4))
                                }
                                Text(
                                    text = if (localAiEnabled) "Se il provider principale non risponde, l'app può provare con l'AI locale."
                                        else "L'AI locale è disattivata; l'app userà solo provider cloud.",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Normal,
                                    color = AppTheme.TextFaint
                                )

                                Spacer(modifier = Modifier.height(AppTheme.Space16))
                                HorizontalDivider(color = AppTheme.Hairline)
                                Spacer(modifier = Modifier.height(AppTheme.Space16))

                                Text(
                                    text = "Modello",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = AppTheme.TextDark
                                )
                                // Memoria e fascia servono a scegliere fra modelli da scaricare: con
                                // i soli modelli di sistema (oggi iOS, solo Apple Intelligence) la riga
                                // non dice nulla di utile. Ricompare da sola quando MLX tornera' nel
                                // catalogo iOS (LocalAiModels.ios.kt).
                                if (localModels.any { !it.isSystemModel }) {
                                    Spacer(modifier = Modifier.height(AppTheme.Space4))
                                    Text(
                                        text = if (deviceRamMb > 0) {
                                            "Memoria rilevata: ${formatRam(deviceRamMb)} — fascia " +
                                                deviceTierForRam(deviceRamMb).label
                                        } else {
                                            "Memoria del dispositivo non rilevata."
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Normal,
                                        color = AppTheme.TextFaint
                                    )
                                }

                                Spacer(modifier = Modifier.height(AppTheme.Space12))

                                // Stesso elenco su entrambe le piattaforme. Su iOS il catalogo contiene solo
                                // Apple Intelligence (modello di sistema, nessun download), su Android i modelli
                                // scaricabili piu' AICore: la UI non deve distinguere, lo fa il catalogo.
                                // --- Android: elenco di modelli scaricabili ---
                                // Solo il modello scelto, con la possibilità di aprire l'elenco
                                // completo: mostrare cinque schede tutte insieme renderebbe la
                                // pagina illeggibile, e nella pratica si sceglie una volta sola.
                                modelsRevision // rilegge lo stato su disco dopo download/eliminazione
                                androidx.compose.animation.AnimatedContent(
                                    targetState = showAllModels,
                                    transitionSpec = {
                                        (androidx.compose.animation.fadeIn(circolareplus.design.ailaFadeSpec(220)) +
                                            androidx.compose.animation.expandVertically(circolareplus.design.ailaNavigationSpring()) +
                                            androidx.compose.animation.slideInVertically(circolareplus.design.ailaMoveSpec(220)) { it / 5 }) togetherWith
                                            (androidx.compose.animation.fadeOut(circolareplus.design.ailaFadeSpec(120)) +
                                                androidx.compose.animation.shrinkVertically(circolareplus.design.ailaNavigationSpring()) +
                                                androidx.compose.animation.slideOutVertically(circolareplus.design.ailaMoveSpec(160)) { -it / 6 }) using
                                            androidx.compose.animation.SizeTransform(clip = false)
                                    },
                                    label = "localModelList"
                                ) { expanded ->
                                    Column {
                                        (if (expanded) localModels else listOfNotNull(activeModel)).forEach { model ->
                                            LocalModelRow(
                                                model = model,
                                                isSelected = model.id == activeModel?.id,
                                                isInstalled = isInstalledCached(model),
                                                isRecommended = model.id == localModels.firstOrNull()?.id,
                                                fits = model.fitsComfortablyIn(deviceRamMb),
                                                supportsActions = model.supportsActions,
                                                onClick = {
                                                    if (model.id != activeModel?.id) {
                                                        selectedModelIdState = model.id
                                                        onSelectLocalModel(model)
                                                        downloadStatus = null
                                                        downloadedBytes = 0L
                                                        downloadTotalBytes = 0L
                                                    }
                                                    showAllModels = false
                                                }
                                            )
                                            Spacer(modifier = Modifier.height(AppTheme.Space8))
                                        }
                                    }
                                }

                                if (orphanModelBytes > 0 && !orphansCleared) {
                                    Spacer(modifier = Modifier.height(AppTheme.Space8))
                                    Text(
                                        text = "Ci sono ${formatBytes(orphanModelBytes)} di modelli " +
                                            "non piu' usati. Libera spazio",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = AppTheme.TintRedInk,
                                        modifier = Modifier
                                            .clickable {
                                                scope.launch {
                                                    val freed = withContext(Dispatchers.Default) { onDeleteOrphanModels() }
                                                    orphansCleared = true
                                                    downloadStatus = "Liberati ${formatBytes(freed)}."
                                                }
                                            }
                                            .ailaTextTouchTarget()
                                    )
                                }

                                if (localModels.size > 1) {
                                    Text(
                                        text = if (showAllModels) "Chiudi l'elenco" else "Scegli un altro modello",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = AppTheme.PrimaryBlue,
                                        modifier = Modifier
                                            .clickable { showAllModels = !showAllModels }
                                            .ailaTextTouchTarget()
                                    )
                                }

                                if (isDownloading) {
                                    Spacer(modifier = Modifier.height(AppTheme.Space12))
                                    DownloadProgressBar(
                                        downloadedBytes = downloadedBytes,
                                        totalBytes = downloadTotalBytes
                                    )
                                }

                                // Esito di "Prova il modello", download, eliminazione: prima su iOS era
                                // nascosto, quindi il tasto "Prova il modello" non mostrava mai nulla.
                                if (downloadStatus != null) {
                                    Spacer(modifier = Modifier.height(AppTheme.Space8))
                                    Text(
                                        text = downloadStatus!!,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = AppTheme.TextMuted
                                    )
                                }

                                Spacer(modifier = Modifier.height(AppTheme.Space12))

                                val installed = activeModel != null && isInstalledCached(activeModel)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(AppTheme.Space8),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (installed) {
                                        AilaSecondaryButton(
                                            text = if (isTestingLocal) "Provo…" else "Prova il modello",
                                            onClick = {
                                                if (!isTestingLocal) {
                                                    isTestingLocal = true
                                                    downloadStatus = null
                                                    scope.launch {
                                                        downloadStatus = onTestLocalModel()
                                                        isTestingLocal = false
                                                    }
                                                }
                                            }
                                        )
                                        Spacer(modifier = Modifier.weight(1f))
                                        // I modelli di sistema (Apple Intelligence, AICore) non sono file
                                        // dell'app: non c'e' niente da eliminare, e il pulsante dichiarava
                                        // "hai liberato 0 MB" senza fare nulla.
                                        if (activeModel?.isSystemModel != true) {
                                            // Riscaricarlo costa tempo e giga: si chiede prima.
                                            var confirmDeleteModel by remember { mutableStateOf(false) }
                                            AilaIconButton(
                                                contentDescription = "Elimina il modello dal telefono",
                                                onClick = { confirmDeleteModel = true }
                                            ) { tint -> AppIcons.Trash(modifier = Modifier.size(19.dp), color = tint) }
                                            if (confirmDeleteModel) {
                                                circolareplus.design.AilaConfirmDialog(
                                                    title = "Eliminare il modello?",
                                                    message = "Liberi ${activeModel?.readableSize ?: "spazio"}; per usare di nuovo l'AI sul telefono andrà riscaricato.",
                                                    onDismiss = { confirmDeleteModel = false },
                                                    onConfirm = {
                                                        confirmDeleteModel = false
                                                        activeModel?.let(onDeleteLocalModel)
                                                        downloadStatus = "Modello eliminato: hai liberato " +
                                                            "${activeModel?.readableSize ?: ""}."
                                                        modelsRevision++
                                                    }
                                                )
                                            }
                                        }
                                    } else if (isDownloading && activeModel != null) {
                                        // Il download va fermato da qui, non solo dalla notifica: chi
                                        // si accorge di essere sotto rete dati o di aver scelto il
                                        // modello sbagliato non deve aspettare qualche giga.
                                        Spacer(modifier = Modifier.weight(1f))
                                        AilaSecondaryButton(
                                            text = "Interrompi download",
                                            onClick = {
                                                downloadJob?.cancel()
                                                downloadJob = null
                                                onCancelLocalModelDownload(activeModel)
                                                isDownloading = false
                                                downloadStatus = "Download interrotto. Quello che era già " +
                                                    "arrivato resta: se riprovi riparte da lì."
                                                modelsRevision++
                                            }
                                        )
                                    } else {
                                        Spacer(modifier = Modifier.weight(1f))
                                        AilaPrimaryButton(
                                            text = when {
                                                activeModel == null -> "Scarica"
                                                activeModel.isSystemModel -> "Attiva"
                                                else -> "Scarica (${activeModel.readableSize})"
                                            },
                                            enabled = !isDownloading && activeModel != null,
                                            onClick = {
                                                val model = activeModel ?: return@AilaPrimaryButton
                                                if (isDownloading) return@AilaPrimaryButton
                                                isDownloading = true
                                                downloadStatus = null
                                                downloadedBytes = 0L
                                                downloadTotalBytes = model.approxSizeBytes
                                                downloadJob = scope.launch {
                                                    val message = downloadLocalModel(model) { done, total ->
                                                        downloadedBytes = done
                                                        downloadTotalBytes = total
                                                    }
                                                    // Interrotto a mano: il messaggio l'ha gia' scritto il
                                                    // pulsante, "Download annullato." dal Worker lo coprirebbe.
                                                    if (isDownloading) downloadStatus = message
                                                    isDownloading = false
                                                    downloadJob = null
                                                    modelsRevision++
                                                }
                                            }
                                        )
                                    }
                                }

                                if (!installed && activeModel?.isSystemModel != true) {
                                    Spacer(modifier = Modifier.height(AppTheme.Space8))
                                    Text(
                                        text = "Scarica con il Wi-Fi. Se il download si interrompe " +
                                            "riprende da dove era arrivato, non da capo.",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Normal,
                                        color = AppTheme.TextFaint
                                    )
                                }
                            }
                        }
                    }
            
                }
            })
            }
            if(!aiOnly){
            // --- Telegram & Firma iOS --------------------------------------------------------
            add("telegram-ios" to {
                var telegramStatus by remember { mutableStateOf<circolareplus.data.remote.dto.TelegramStatusDto?>(null) }
                var showLinkDialog by remember { mutableStateOf(false) }
                var generatedCodeInfo by remember { mutableStateOf<circolareplus.data.remote.dto.TelegramLinkCodeDto?>(null) }
                var linkCodeError by remember { mutableStateOf<String?>(null) }
                var isTelegramBusy by remember { mutableStateOf(false) }

                val scope = rememberCoroutineScope()

                LaunchedEffect(Unit) {
                    try {
                        circolareplus.data.AppContainer.usersRepository.syncIosSignatureExpiration()
                        telegramStatus = circolareplus.data.AppContainer.usersRepository.telegramStatus()
                    } catch (_: Exception) {}
                }

                Column {
                    AilaSectionTitle(text = "Promemoria Telegram (Firma iOS)", modifier = Modifier.ailaAppear(8))
                    Spacer(modifier = Modifier.height(AppTheme.Space12))
                    AilaCard(modifier = Modifier.ailaAppear(7)) {
                        val isIosPlatform = circolareplus.platform.isIos()
                        val firstLaunch = circolareplus.data.AppContainer.settings.iosFirstLaunchMillis
                        val sigInfo = remember(isIosPlatform, firstLaunch) {
                            if (isIosPlatform) {
                                circolareplus.platform.getIosSignatureExpirationInfo(firstLaunch)
                            } else null
                        }

                        if (sigInfo != null) {
                            val formattedDate = sigInfo.expiresAtIso.take(10)
                            val titleText = if (sigInfo.isEstimated) {
                                "Scadenza firma iOS (stimata)"
                            } else {
                                "Scadenza firma iOS (verificata)"
                            }
                            val subtitleText = if (sigInfo.isEstimated) {
                                "Scade il $formattedDate (stima di 7 giorni dall'installazione)"
                            } else {
                                "Scade il $formattedDate (da embedded.mobileprovision)"
                            }
                            AilaListRow(
                                title = titleText,
                                subtitle = subtitleText,
                                tint = if (sigInfo.isEstimated) AppTheme.TintAmber else AppTheme.TintGreen,
                                showChevron = false,
                                icon = {
                                    AppIcons.Calendar(
                                        modifier = Modifier.size(19.dp),
                                        color = if (sigInfo.isEstimated) AppTheme.TintAmberInk else AppTheme.TintGreenInk
                                    )
                                }
                            )
                            HorizontalDivider(color = AppTheme.Hairline, modifier = Modifier.padding(start = 72.dp))
                        }

                        val isLinked = telegramStatus?.linked == true && telegramStatus?.active == true
                        val statusSubtitle = if (isLinked) {
                            "Bot Telegram collegato: riceverai un avviso prima della scadenza"
                        } else {
                            "Ricevi una notifica su Telegram prima che scada la firma SideStore"
                        }

                        AilaListRow(
                            title = if (isLinked) "Telegram collegato" else "Collega Telegram",
                            subtitle = statusSubtitle,
                            tint = if (isLinked) AppTheme.TintGreen else AppTheme.TintBlue,
                            showChevron = false,
                            onClick = {
                                if (isTelegramBusy) return@AilaListRow
                                if (isLinked) {
                                    scope.launch {
                                        isTelegramBusy = true
                                        try {
                                            circolareplus.data.AppContainer.usersRepository.unlinkTelegram()
                                            telegramStatus = circolareplus.data.AppContainer.usersRepository.telegramStatus()
                                        } catch (_: Exception) {}
                                        finally { isTelegramBusy = false }
                                    }
                                } else {
                                    scope.launch {
                                        isTelegramBusy = true
                                        linkCodeError = null
                                        try {
                                            generatedCodeInfo = circolareplus.data.AppContainer.usersRepository.createTelegramLinkCode()
                                            showLinkDialog = true
                                        } catch (e: Exception) {
                                            linkCodeError = e.message ?: "Impossibile generare il codice"
                                        } finally { isTelegramBusy = false }
                                    }
                                }
                            },
                            icon = {
                                AppIcons.Bell(
                                    modifier = Modifier.size(19.dp),
                                    color = if (isLinked) AppTheme.TintGreenInk else AppTheme.TintBlueInk
                                )
                            }
                        )

                        if (linkCodeError != null) {
                            Text(
                                text = linkCodeError!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = AppTheme.TintRedInk,
                                modifier = Modifier.padding(AppTheme.Space16)
                            )
                        }
                    }

                    if (showLinkDialog && generatedCodeInfo != null) {
                        val code = generatedCodeInfo!!.code
                        circolareplus.design.AilaConfirmDialog(
                            title = "Codice Collegamento Telegram",
                            message = "Il tuo codice monouso e':\n\n$code\n\n" +
                                "1. Cerca il bot Telegram di AILA\n" +
                                "2. Invia la chat con /start $code oppure scrivi solo $code\n" +
                                "3. Il codice scade tra 15 minuti.",
                            confirmLabel = "Chiudi",
                            dismissLabel = "Aggiorna Stato",
                            isDestructive = false,
                            onConfirm = { showLinkDialog = false },
                            onDismiss = {
                                scope.launch {
                                    try {
                                        telegramStatus = circolareplus.data.AppContainer.usersRepository.telegramStatus()
                                    } catch (_: Exception) {}
                                }
                                showLinkDialog = false
                            }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(AppTheme.Space24))
            })
            // --- Info ----------------------------------------------------------------------
            add("info" to {
                Column {
                    AilaSectionTitle(text = "Informazioni", modifier = Modifier.ailaAppear(8))
                    Spacer(modifier = Modifier.height(AppTheme.Space12))
                    AilaCard(modifier = Modifier.ailaAppear(7)) {
                        AilaListRow(
                            title = "AILA",
                            subtitle = "Versione $appVersion",
                            tint = AppTheme.TintSlate,
                            showChevron = false,
                            // 7 tocchi sbloccano la diagnostica e il canale beta della piattaforma.
                            onClick = {
                                versionTaps++
                                if (versionTaps >= 7) {
                                    if (!showDebugMenu) onUnlockDebugMenu()
                                    when {
                                        circolareplus.platform.isWeb() -> showPwaBetaDialog = true
                                        circolareplus.platform.isAndroid() && circolareplus.platform.isInAppUpdateSupported() -> showBetaProgram = true
                                    }
                                    versionTaps = 0
                                }
                            },
                            icon = { AppIcons.Sparkle(modifier = Modifier.size(19.dp), color = AppTheme.TintSlateInk) }
                        )
                        // Solo Android: su iPhone/iPad gli aggiornamenti li porta SideStore.
                        if (circolareplus.platform.isInAppUpdateSupported()) {
                            val updateState = circolareplus.update.AppUpdateManager.state
                            val updateReady = updateState is circolareplus.update.UpdateState.Available ||
                                updateState is circolareplus.update.UpdateState.ReadyToInstall
                            AilaListRow(
                                title = "Aggiornamenti",
                                subtitle = circolareplus.update.AppUpdateManager.statusLabel(),
                                tint = if (updateReady) AppTheme.TintGreen else AppTheme.TintSlate,
                                showChevron = false,
                                onClick = { circolareplus.update.AppUpdateManager.onSettingsRowClick() },
                                icon = {
                                    AppIcons.Download(
                                        modifier = Modifier.size(19.dp),
                                        color = if (updateReady) AppTheme.TintGreenInk else AppTheme.TintSlateInk
                                    )
                                }
                            )
                        }
                        AilaListRow(
                            title = "Privacy",
                            subtitle = "Informativa e raccolta dati anonimi",
                            tint = AppTheme.TintSlate,
                            showChevron = true,
                            onClick = onOpenPrivacySettings,
                            icon = { AppIcons.Lock(modifier = Modifier.size(19.dp), color = AppTheme.TintSlateInk) }
                        )
                    }
            
                }
            })
        }
        }
        circolareplus.design.AilaAdaptiveCardList(
            items = sections,
            key = { it.first },
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = AppTheme.Space16,
                end = AppTheme.Space16,
                top = AppTheme.Space16,
                bottom = AppTheme.Space32
            )
        ) { _, section -> section.second() }
    }
}

/**
 * Una riga dell'elenco modelli: nome, peso, stato e — quando serve — l'avviso che su questo
 * telefono il modello rischia di non partire.
 *
 * L'avviso c'e' perche' il peso del file da solo inganna: un modello da 2 GB non gira su un
 * telefono da 4 GB, dove il sistema ne occupa gia' oltre la meta'. Scoprirlo dopo aver scaricato
 * qualche giga sotto la rete della scuola sarebbe la cosa peggiore che questa funzione possa
 * fare, quindi si dice prima. Resta un avviso e non un divieto: la stima puo' sbagliare, e la
 * scelta e' dell'utente.
 */
@Composable
private fun LocalModelRow(
    model: LocalAiModel,
    isSelected: Boolean,
    isInstalled: Boolean,
    isRecommended: Boolean,
    fits: Boolean,
    supportsActions: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(AppTheme.SmallElementRadius + 2.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (isSelected) AppTheme.TintBlue else AppTheme.SurfaceWhite)
            .border(1.dp, if (isSelected) AppTheme.PrimaryBlue else AppTheme.FieldOutline, shape)
            .clickable(onClick = onClick)
            .padding(AppTheme.Space12)
    ) {
        // Il nome e il tag stanno sulla stessa riga, il peso va sotto: con tutti e tre in fila
        // ("Android AICore (Gemini Nano)", "Incluso nel sistema", "Installato") la riga non stava
        // in larghezza, il tag veniva schiacciato e andava a capo una lettera per riga — una
        // colonna alta e verde che allargava la scheda di centinaia di pixel.
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = model.displayName,
                style = MaterialTheme.typography.labelLarge,
                color = AppTheme.TextDark,
                modifier = Modifier.weight(1f)
            )
            val tag = when {
                isInstalled -> "Installato"
                isRecommended -> "Consigliato"
                else -> null
            }
            if (tag != null) {
                Spacer(modifier = Modifier.width(AppTheme.Space8))
                Text(
                    text = tag,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    softWrap = false,
                    color = if (isInstalled) AppTheme.TintGreenInk else AppTheme.TintSlateInk,
                    modifier = Modifier
                        .clip(RoundedCornerShape(AppTheme.SmallElementRadius))
                        .background(if (isInstalled) AppTheme.TintGreen else AppTheme.TintSlate)
                        .padding(horizontal = AppTheme.Space8, vertical = AppTheme.Space4)
                )
            }
        }
        Text(
            text = model.readableSize,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Normal,
            color = AppTheme.TextMuted
        )
        Spacer(modifier = Modifier.height(AppTheme.Space4))
        Text(
            text = model.description,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Normal,
            color = AppTheme.TextMuted
        )
        Spacer(modifier = Modifier.height(AppTheme.Space4))
        // Un modello che non sa produrre azioni resta utile per il riassunto, ma non riempie il
        // calendario da solo: e' una differenza concreta e va detta prima di scaricarlo, non
        // dopo.
        Text(
            text = if (supportsActions) {
                "Sa proporre scadenze da aggiungere al calendario."
            } else {
                "Solo riassunti: non propone scadenze per il calendario."
            },
            style = MaterialTheme.typography.labelSmall,
            color = if (supportsActions) AppTheme.TintGreenInk else AppTheme.TextFaint
        )
        if (!fits) {
            Spacer(modifier = Modifier.height(AppTheme.Space4))
            Text(
                text = "Questo modello ha bisogno di circa ${model.recommendedRamMb / 1000} GB " +
                    "di memoria: su questo telefono potrebbe non riuscire a partire.",
                style = MaterialTheme.typography.labelSmall,
                color = AppTheme.TintRedInk
            )
        }
    }
}

/**
 * Barra di avanzamento del download, disegnata a mano invece di usare LinearProgressIndicator:
 * il resto della schermata usa le forme e i colori di AppTheme, e un indicatore Material vi
 * stonerebbe dentro.
 */
@Composable
private fun DownloadProgressBar(downloadedBytes: Long, totalBytes: Long) {
    val fraction = if (totalBytes > 0) {
        (downloadedBytes.toDouble() / totalBytes.toDouble()).toFloat().coerceIn(0f, 1f)
    } else {
        0f
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        circolareplus.design.AilaProgressBar(progress = fraction)
        Spacer(modifier = Modifier.height(AppTheme.Space4))
        Text(
            // Totale ancora ignoto (Gemini Nano di AICore, prima che il sistema avvii il
            // download): "0 MB di 0 MB" sembrava un blocco.
            text = if (totalBytes <= 0) "In attesa del sistema…" else "${formatBytes(downloadedBytes)} di ${formatBytes(totalBytes)} " +
                "(${(fraction * 100).toInt()}%)",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Normal,
            color = AppTheme.TextFaint
        )
    }
}

/** "1,4 GB" / "820 MB": la stessa forma usata nel catalogo dei modelli. */
private fun formatBytes(bytes: Long): String {
    val mb = bytes / 1_000_000
    return if (mb >= 1000) {
        val tenthsOfGb = mb / 100
        "${tenthsOfGb / 10},${tenthsOfGb % 10} GB"
    } else {
        "$mb MB"
    }
}

/** La RAM del telefono in GB con un decimale: "7,6 GB". */
private fun formatRam(totalRamMb: Int): String {
    val tenthsOfGb = totalRamMb * 10 / 1024
    return "${tenthsOfGb / 10},${tenthsOfGb % 10} GB"
}

/** I campioni vanno a capo sui display stretti e mantengono un'area di tocco di 44 dp. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccentPicker(
    label: String,
    description: String,
    selected: circolareplus.design.AilaAccent,
    onSelect: (circolareplus.design.AilaAccent) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(AppTheme.Space4)) {
        Text("Colore ${label.lowercase()}", style = MaterialTheme.typography.labelLarge, color = AppTheme.TextDark)
        Text(description, style = MaterialTheme.typography.bodySmall, color = AppTheme.TextMuted)
        Spacer(Modifier.height(AppTheme.Space4))
        FlowRow(
            modifier = Modifier.fillMaxWidth().selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(AppTheme.Space8),
            verticalArrangement = Arrangement.spacedBy(AppTheme.Space8)
        ) {
            circolareplus.design.AilaAccent.entries.forEach { option ->
                val isSelected = option == selected
                val swatch = androidx.compose.ui.graphics.Color(
                    if (AppTheme.isDarkMode) option.primaryDark else option.primaryLight
                )
                val targetRing = if (isSelected) 3.dp else 0.dp
                val ring = if (AppTheme.liteEffects || AppTheme.reduceMotion) targetRing
                else androidx.compose.animation.core.animateDpAsState(
                    targetValue = targetRing,
                    // Selezione che risponde al dito: molla giocosa del sistema (senza rimbalzo con
                    // "Riduci movimento"). Lo spessore dell'anello e lo stacco del pallino sotto sono
                    // geometria del selettore, non spaziatura: restano 3/6dp.
                    animationSpec = circolareplus.design.ailaBouncySpring(),
                    label = "accentRing"
                ).value
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .border(ring, swatch.copy(alpha = 0.45f), androidx.compose.foundation.shape.CircleShape)
                        .selectable(selected=isSelected,role=Role.RadioButton,onClick={onSelect(option)})
                        .semantics { contentDescription = "$label: ${option.label}" }
                        .padding(if (isSelected) 6.dp else 3.dp)
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .background(swatch),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        AppIcons.Check(modifier = Modifier.size(16.dp), color = contrastingAccentInk(swatch))
                    }
                }
            }
        }
    }
}

private fun formatOfflineSize(bytes: Long): String = when {
    bytes < 1024L * 1024L -> "${(bytes / 1024L).coerceAtLeast(if (bytes > 0) 1L else 0L)} KB"
    else -> {
        val tenths = bytes * 10L / (1024L * 1024L)
        "${tenths / 10},${tenths % 10} MB"
    }
}

private fun offlineAgeLabel(millis: Long): String {
    if (millis <= 0L) return "mai"
    val minutes = (circolareplus.platform.currentTimeMillis() - millis).coerceAtLeast(0L) / 60_000L
    return when {
        minutes < 1 -> "adesso"
        minutes < 60 -> "$minutes min fa"
        minutes < 60 * 24 -> "${minutes / 60} h fa"
        else -> "${minutes / (60 * 24)} g fa"
    }
}
