package circolareplus.ui.screens

import circolareplus.ai.AiProvider
import circolareplus.ai.CompatibleAiFormat
import circolareplus.ai.providerName

import circolareplus.domain.model.isStudyRelevantFor

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.ui.draw.rotate
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import circolareplus.data.remote.dto.AilaBriefKind
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.layout
import dev.chrisbanes.haze.hazeEffect
import circolareplus.design.acaHoldToOpen
import circolareplus.design.ailaGlassBackdrop
import dev.chrisbanes.haze.hazeSource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import circolareplus.algorithms.DeskAssignment
import circolareplus.algorithms.InterrogationVoteType
import circolareplus.algorithms.OptimizerWeights
import circolareplus.algorithms.SeatMapHistoryRecord
import circolareplus.algorithms.SeatMapOptimizer
import circolareplus.algorithms.SeatMapProposal
import circolareplus.algorithms.SeatMapRotationPolicy
import circolareplus.domain.model.RepresentativeRating
import circolareplus.data.AppContainer
import circolareplus.data.remote.ConnectivityState
import circolareplus.data.remote.dto.PollDetailDto
import circolareplus.data.remote.dto.CreatePollSlotRequestDto
import circolareplus.data.remote.dto.RatingEntryDto
import circolareplus.data.remote.dto.ContentAttachmentDto
import circolareplus.data.repository.CircularsRepository
import circolareplus.data.repository.SessionRestore
import circolareplus.design.ailaNoTouchWhile
import circolareplus.design.AppIcons
import circolareplus.design.AppTheme
import circolareplus.design.appImePadding
import circolareplus.design.appSafeDrawingPadding
import circolareplus.design.appContentWidth
import circolareplus.design.MaxFormWidth
// Estensione (non richiamabile per nome qualificato come le altre composable di
// circolareplus.design usate in questo file): va importata per poterla usare come Modifier.ailaPressable(...).
import circolareplus.design.ailaPressable
import circolareplus.design.ailaSpatialSpring
import circolareplus.design.AilaDuration
import circolareplus.design.ailaFadeSpec
import circolareplus.design.ailaMoveSpec
import circolareplus.design.ailaPushTransition
import circolareplus.design.ailaTabTransition
import circolareplus.design.ailaContainerReveal
import circolareplus.design.ailaExplodeOut
import circolareplus.design.animateContainerClose
import circolareplus.design.animateContainerOpen
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import circolareplus.design.ailaMorphClip
import circolareplus.design.ailaSheetReveal
import circolareplus.design.GlassBase
import circolareplus.design.GlassEdge
import circolareplus.design.ailaGlassSurface
import circolareplus.design.GlassPageFrame
import circolareplus.design.GlassPageMotion
import circolareplus.design.LocalGlassPageMotion
import circolareplus.design.glassPageMotion
import androidx.compose.animation.core.animateFloat
import circolareplus.design.ailaSelectionPop
import circolareplus.design.ailaUnlock
import circolareplus.domain.model.CalendarEvent
import circolareplus.domain.model.CalendarEventCategory
import circolareplus.domain.model.Circular
import circolareplus.domain.model.CircularAiClassification
import circolareplus.ai.allows
import circolareplus.ai.ATTACHMENT_TEXT_MARKER
import circolareplus.ai.assistant.AssistantAttachedFile
import circolareplus.ai.assistant.AssistantAttachedSource
import circolareplus.ai.assistant.AssistantAuthor
import circolareplus.ai.assistant.AssistantActionStatus
import circolareplus.ai.assistant.AssistantAgentPhase
import circolareplus.ai.assistant.confirmableAction
import circolareplus.ai.assistant.AssistantConversation
import circolareplus.ai.assistant.AssistantDynamicKnowledge
import circolareplus.ai.assistant.AssistantKnowledge
import circolareplus.ai.assistant.AssistantMessage
import circolareplus.ai.assistant.AssistantMode
import circolareplus.ai.assistant.AssistantSourceKind
import circolareplus.ai.assistant.AssistantTraceBuffer
import circolareplus.ai.assistant.AssistantTraceSink
import circolareplus.ai.EventDraft
import circolareplus.ai.HeuristicClassification
import circolareplus.ai.AnalysisActivity
import circolareplus.ai.tier
import circolareplus.ai.CircularClassificationPrompt
import circolareplus.ai.cleanPdfTextForAi
import circolareplus.domain.model.Proposal
import circolareplus.domain.model.SocialPreferenceScore
import circolareplus.domain.model.SeatMapDummy
import circolareplus.domain.model.asUser
import circolareplus.domain.model.StudentProfile
import circolareplus.domain.model.UnlockRequest
import circolareplus.domain.model.User
import circolareplus.domain.model.UserRole
import circolareplus.platform.currentTimeMillis
import circolareplus.platform.IncomingContent
import circolareplus.platform.rememberContentPicker
import circolareplus.push.currentPushPlatform
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.roundToInt

private class BlurEffectCache(
    var radius: Float = 0f,
    var effect: androidx.compose.ui.graphics.BlurEffect? = null
)

private var shellWarmUpCompleted = false

// Bottom bar riorganizzata secondo il nuovo IA di AILA: Circolari e Bacheca non sono più tab
// separate, ma vivono dentro "Classe" (con un selettore interno); Mappa Posti diventa una tab
// vera e propria invece di un flusso aperto solo dalla Home; "Profilo" diventa "Altro".
/**
 * Le tab della barra in basso, nell'ordine in cui compaiono: Home al centro, due sezioni per lato.
 * "Altro" (profilo e impostazioni) non e' piu' una tab: si apre dall'avatar nelle intestazioni, e
 * il suo posto l'hanno preso i Sondaggi, che prima stavano solo fra le scorciatoie della Home.
 */
enum class MainTab(val title: String) {
    CALENDAR("Calendario"),
    CLASS("Classe"),
    HOME("Home"),
    POLLS("Sondaggi"),
    SEATMAP("Mappa posti")
}

/** Sezioni della pagina Classe, con navigazione condivisa. */
enum class ClassSection(val title: String) {
    CIRCULARS("Circolari"),
    BOARD("Bacheca"),
    PERE("Pere")
}

/**
 * Categoria di [circolareplus.domain.model.NotificationLogEntry] più specifica di
 * [NotificationKind.SEATMAP]: dice a NotificationsScreen di portare direttamente alla votazione
 * preferenze invece che alla sola mappa dei posti.
 */
const val NOTIFICATION_CATEGORY_SEATMAP_PREFERENCES = "seatmap_preferences"

/**
 * Categoria più specifica di [NotificationKind.POLLS] per i sondaggi a ordinamento: apre la
 * schermata Sondaggi direttamente sulla sezione "Ordinamento". Segue l'interruttore Sondaggi.
 */
const val NOTIFICATION_CATEGORY_RANKING_POLLS = "ranking_polls"

/**
 * Tocchi dedicati al Profilo: la richiesta di cambio nome porta chi decide alla schermata con
 * l'elenco da approvare, l'esito torna a chi l'aveva chiesta.
 */
const val NOTIFICATION_CATEGORY_PROFILE = "profile"

@OptIn(ExperimentalLayoutApi::class, androidx.compose.animation.ExperimentalAnimationApi::class)
@Composable
fun MainAppShell(
    initialUser: User? = null,
    initialProfile: StudentProfile? = null
) {
    androidx.compose.runtime.LaunchedEffect(Unit) {
        circolareplus.design.NothingExperience.restore(AppContainer.settings.nothingExperienceJson) {
            AppContainer.settings.nothingExperienceJson = it
        }
    }
    var currentUser by remember { mutableStateOf<User?>(initialUser) }
    var currentProfile by remember { mutableStateOf<StudentProfile?>(initialProfile) }
    val aiPolicy = circolareplus.ai.AcaPolicyState.preferences
    LaunchedEffect(currentUser?.id) {
        circolareplus.ai.AcaPolicyState.preferences = AppContainer.settings.cachedAiPreferences
        if (currentUser != null) try { AppContainer.acaRepository.preferences() }
        catch (e: CancellationException) { throw e } catch (_: Exception) {}
    }

    // Sessione rifiutata dal server mentre l'app e' aperta (password cambiata altrove, account
    // eliminato): si chiude quella locale e si torna al login.
    LaunchedEffect(circolareplus.data.remote.SessionEvents.expired) {
        if (circolareplus.data.remote.SessionEvents.expired) {
            circolareplus.data.remote.SessionEvents.expired = false
            if (currentUser != null && AppContainer.settings.authToken.isNotBlank()) {
                AppContainer.authRepository.logout()
                currentUser = null
                currentProfile = null
            }
        }
    }

    // All'avvio, se non ci sono già uno user/profile forniti dall'esterno, prova a ripristinare
    // la sessione da un token salvato localmente (persistenza login tra un avvio e l'altro).
    var isRestoringSession by remember { mutableStateOf(currentUser == null && AppContainer.authRepository.hasStoredSession()) }

    // L'app è partita senza rete ma con una sessione valida: si entra con l'ultimo profilo
    // salvato e lo si dice, invece di far finta che sia tutto normale (o, come prima, invece di
    // buttare fuori dall'account).
    var startedOffline by remember { mutableStateOf(false) }
    var offlineBannerDismissed by remember { mutableStateOf(false) }

    // Sessione valida ma nessun profilo in cache: non si può entrare, però il token resta.
    // Prima questo caso finiva schiacciato sul login con le credenziali già cancellate.
    var offlineWithoutCache by remember { mutableStateOf(false) }
    var restoreAttempt by remember { mutableStateOf(0) }

    // Onboarding: dichiarato qui insieme agli altri remember, prima di qualunque return
    // anticipato, perché i remember di Compose sono posizionali e metterlo più in basso lo
    // renderebbe condizionale.
    var hasSeenOnboarding by remember { mutableStateOf(AppContainer.settings.hasSeenOnboarding) }

    // Dichiarati qui (invece che più sotto, dove servono davvero) perché lo schermo di
    // caricamento qui sotto prova ad anticipare la classificazione AI delle circolari più recenti
    // mentre comunque aspetta il giro di rete del ripristino sessione — così, se ci riesce in
    // tempo, l'utente trova già pronte le analisi appena entra invece di aspettarle una per una
    // aprendo ciascuna circolare.
    var circulars by remember { mutableStateOf<List<Circular>>(emptyList()) }
    var isCircularsLoading by remember { mutableStateOf(false) }
    var circularsError by remember { mutableStateOf<String?>(null) }
    // Contatore di ricarica: serve al pulsante "Riprova" del nuovo stato d'errore, che prima
    // non esisteva (l'errore era solo una riga di testo rosso, senza modo di ritentare).
    var circularsRefreshTrigger by remember { mutableStateOf(0) }
    // Le analisi gia' fatte si rileggono dal telefono: a ogni avvio la lista le mostra subito
    // invece di ripartire vuota (vedi LocalSettingsManager.readClassificationCache).
    val classifications = remember {
        mutableStateMapOf<Int, CircularAiClassification>().apply {
            putAll(AppContainer.settings.readClassificationCache())
        }
    }
    // Circolari attualmente in fase di classificazione (splash, sfondo, o apertura manuale):
    // evita che due punti diversi del codice scarichino/classifichino la stessa circolare in
    // parallelo, sprecando chiamate AI e banda per lo stesso risultato.
    // E' uno stato osservabile (non un insieme qualunque) perche' la lista delle circolari
    // mostra "Analisi in corso" per ognuna: l'analisi non dipende piu' dalla schermata di
    // dettaglio, quindi deve restare visibile anche dopo esserne usciti.
    val inFlightClassification = remember { mutableStateListOf<Int>() }
    // Sul telefono gira una sola analisi alla volta: due in parallelo si rubano CPU/NPU e
    // memoria e finiscono entrambe piu' tardi. Le altre aspettano qui il loro turno.
    val localAnalysisGate = remember { Mutex() }
    val queuedClassification = remember { mutableStateListOf<Int>() }
    var runningLocalClassification by remember { mutableStateOf<Int?>(null) }
    // Analisi in corso con Gemini (dal telefono, con la chiave personale): non passano dalla coda.
    val cloudClassification = remember { mutableStateListOf<Int>() }
    // Livello (vedi [circolareplus.ai.tier]) che l'analisi in corso produrra': un riassunto di
    // livello uguale o superiore arrivato dal server la rende inutile e la ferma.
    val inFlightTier = remember { mutableMapOf<Int, Int>() }
    val analysisJobs = remember { mutableMapOf<Int, Job>() }
    val analysisTitles = remember { mutableMapOf<Int, String>() }
    val assistantBackgroundTasks = remember { mutableStateMapOf<String, String>() }
    val assistantJobs = remember { mutableMapOf<String, Job>() }
    val assistantTraceStatus = remember { mutableStateMapOf<String, String>() }
    val assistantTraceSteps = remember { mutableStateMapOf<String, List<String>>() }
    val assistantTraceReasoning = remember { mutableStateMapOf<String, String>() }
    val assistantTraceEntries = remember { mutableStateMapOf<String, List<circolareplus.ai.assistant.AssistantTraceEntry>>() }
    // Lo stato letto dalla notifica di Android (servizio in primo piano con il tasto Stop).
    fun publishAnalysisActivity() {
        val running = runningLocalClassification ?: cloudClassification.firstOrNull()
        AnalysisActivity.update(
            AnalysisActivity.State(
                running = running,
                runningTitle = running?.let { analysisTitles[it] } ?: "",
                onDevice = running != null && running == runningLocalClassification,
                queued = queuedClassification.toList(),
                assistantTasks = assistantBackgroundTasks.toMap()
            )
        )
    }

    LaunchedEffect(aiPolicy.aiEnabled, aiPolicy.services) {
        if (!aiPolicy.aiEnabled || "CIRCULARS" !in aiPolicy.services) {
            analysisJobs.values.toList().forEach { it.cancel() }
            analysisJobs.clear()
            publishAnalysisActivity()
        }
    }

    // Fermate a mano: non ripartono da sole riaprendo la circolare, solo col tasto "Analizza".
    val stoppedByUser = remember { mutableStateListOf<Int>() }
    // Circolari troppo lunghe per l'AI del telefono (ne leggerebbe solo l'inizio) che il server
    // riassumera' con Gemini: si aspetta lui invece di produrre un riassunto parziale.
    val awaitingServer = remember { mutableStateListOf<Int>() }
    // Da quando si aspetta il server per ciascuna circolare: l'attesa ha un tetto (vedi
    // SERVER_WAIT_MILLIS) perche' il server puo' non farcela (quota Gemini, rete) senza mai
    // arrendersi del tutto.
    val awaitingServerSince = remember { mutableMapOf<Int, Long>() }
    // Due giri di cron del server (ogni 15 minuti) piu' un margine.
    val SERVER_WAIT_MILLIS = 30 * 60_000L
    // Cosa fa il server per conto suo (ultima lettura di /analyses), vedi AnalysesSync.
    var serverSyncInfo by remember { mutableStateOf<CircularsRepository.AnalysesSync?>(null) }
    // Classe dell'utente ("4 CSA"), letta alla prima analisi fatta sul telefono: il contesto
    // dell'AI era fisso sulla 4^CSA e le altre classi ricevevano un'analisi pensata per lei.
    var myClassLabel by remember { mutableStateOf<String?>(null) }

    fun storeClassification(classification: CircularAiClassification) {
        classifications[classification.circularNumber] = classification
        AppContainer.settings.saveClassification(classification)
    }

    /**
     * Mostra un'analisi arrivata dal server se vale almeno quanto quella che c'e', e ferma
     * l'analisi in corso su questo telefono se ormai e' inutile: un riassunto fatto da un
     * compagno o dal server compare subito invece di aspettare che finisca la propria.
     * Un'analisi con Gemini si ferma solo per un altro riassunto di Gemini, mai per uno locale.
     */
    fun adoptServerAnalysis(incoming: CircularAiClassification) {
        val number = incoming.circularNumber
        val current = classifications[number]
        if (current != null && current.tier > incoming.tier) return
        if (current != incoming) storeClassification(incoming)
        awaitingServer -= number
        val runningTier = inFlightTier[number] ?: return
        if (incoming.tier >= runningTier) analysisJobs[number]?.cancel()
    }

    suspend fun fetchServerAnalysisOrNull(number: Int): CircularAiClassification? = try {
        AppContainer.circularsRepository.getCachedAnalysis(number)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null // Server irraggiungibile: si procede con l'analisi come prima.
    }

    // Download del PDF (con gli allegati), classificazione, e condivisione del risultato.
    suspend fun classifyAndShare(
        circular: Circular,
        allowLocalFallback: Boolean,
        /** Con l'AI del telefono: una circolare lunga si lascia al server, se la riassumera' lui. */
        waitForServerIfLong: Boolean = false,
        /**
         * Circolare appena uscita: il server la riassume con Gemini nel giro di qualche minuto,
         * quindi si aspetta lui (fino a SERVER_WAIT_MILLIS) invece di rifarla subito sul telefono
         * con i suoi limiti — e col rischio di salvare un'analisi parziale o interrotta.
         */
        waitForFreshServer: Boolean = false
    ) {
        if (!AppContainer.settings.cachedAiPreferences.let { it.aiEnabled && "CIRCULARS" in it.services }) return
        if (waitForFreshServer && serverSyncInfo?.serverWillSummarize(circular.number) == true) {
            val since = awaitingServerSince.getOrPut(circular.number) { currentTimeMillis() }
            if (currentTimeMillis() - since < SERVER_WAIT_MILLIS) {
                if (circular.number !in awaitingServer) awaitingServer += circular.number
                return
            }
        }
        val pdfBytes = AppContainer.circularsRepository.downloadPdfBytes(circular.r2PdfKey)
        var pdfText = AppContainer.pdfTextExtractor.extractText(pdfBytes)

        // Gli allegati PDF (colonna "Allegati" di Spaggiari) entrano nello stesso testo
        // analizzato dall'AI: un'informativa pubblicata come allegato invece che nel corpo
        // della circolare non deve passare inosservata al riassunto/classificazione. Un
        // allegato che non si scarica o non si legge viene saltato senza far fallire
        // l'intera analisi — meglio un riassunto senza quell'allegato che nessun riassunto.
        for (attachment in circular.attachments) {
            val pdfKey = attachment.pdfKey ?: continue
            try {
                val attBytes = AppContainer.circularsRepository.downloadPdfBytes(pdfKey)
                val attText = AppContainer.pdfTextExtractor.extractText(attBytes)
                if (attText.isNotBlank()) {
                    pdfText += "$ATTACHMENT_TEXT_MARKER${attachment.label} ---\n\n$attText"
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Ignorato di proposito: vedi commento sopra.
            }
        }

        // Il modello sul telefono legge al massimo CircularClassificationPrompt.MAX_PDF_CHARS
        // caratteri (2-3 pagine): di una circolare da 30 pagine riassumerebbe solo l'inizio, dopo
        // minuti di calcolo, e il riassunto verrebbe comunque sostituito da quello del server.
        if (
            waitForServerIfLong &&
            cleanPdfTextForAi(pdfText).length > CircularClassificationPrompt.MAX_PDF_CHARS &&
            serverSyncInfo?.serverWillSummarize(circular.number) == true
        ) {
            if (circular.number !in awaitingServer) awaitingServer += circular.number
            return
        }

        if (myClassLabel == null) {
            myClassLabel = try {
                AppContainer.preferencesRepository.getClassConfig().classLabel
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
        }
        val classLabel = myClassLabel?.let { circolareplus.util.compactClassLabels(it.replace(Regex("^(\\d)\\s+"), "$1^")) }
        val result = AppContainer.newAiClassifier(
            allowLocalFallback = allowLocalFallback,
            pdfTextLength = pdfText.length
        ).classifyCircularText(
            circularNumber = circular.number,
            circularTitle = circular.title,
            pdfText = pdfText,
            studentContext = if (classLabel.isNullOrBlank()) "Studente di scuola superiore"
            else "Studente di scuola superiore, classe $classLabel"
        )
        // Nel frattempo potrebbe essere arrivato un riassunto migliore dal server: non si
        // sostituisce con uno peggiore.
        val current = classifications[circular.number]
        if (current == null || current.tier <= result.tier) storeClassification(result)

        // Il ripiego euristico e' un messaggio d'errore, non un riassunto: resta su questo
        // telefono e non si condivide (il server lo rifiuterebbe comunque).
        if (result.isFallback) return

        // Si condivide il risultato con tutti gli altri utenti: il server tiene quello di
        // livello piu' alto e, se ne ha gia' uno migliore, lo restituisce e si mostra quello.
        // Un fallimento nel salvataggio non deve rompere la classificazione gia' ottenuta.
        try {
            AppContainer.circularsRepository.saveAnalysis(result)?.let { better -> adoptServerAnalysis(better) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Ignorato di proposito: vedi commento sopra.
        }
    }

    // Un solo posto che sa come classificare una circolare, usato sia dall'anticipo durante il
    // caricamento, sia dal ciclo in background mentre si è dentro l'app, sia dall'apertura
    // manuale di una circolare — prima questa logica era duplicata in più punti.
    suspend fun classifyCircularIfNeeded(
        circular: Circular,
        forceReanalyze: Boolean = false,
        allowLocalFallback: Boolean = true
    ) {
        val policy = AppContainer.settings.cachedAiPreferences
        if (!policy.aiEnabled || "CIRCULARS" !in policy.services) return
        val number = circular.number
        if ((classifications.containsKey(number) && !forceReanalyze) || number in inFlightClassification) return
        inFlightClassification += number
        analysisTitles[number] = circular.title
        val onDevice = AppContainer.isUsingLocalAiFirst()
        try {
            // Prima di rifare l'analisi sul telefono si controlla se qualcuno l'ha già mandata al
            // server: la cache è condivisa fra tutti gli utenti (stesso numero circolare, stesso
            // contesto studente di default), quindi non ha senso spendere quota/tempo AI per un
            // risultato che esiste già. "Rianalizza" salta questo controllo di proposito: serve
            // proprio a rifare un'analisi giudicata scadente.
            if (!forceReanalyze) {
                fetchServerAnalysisOrNull(number)?.let { cached ->
                    storeClassification(cached)
                    return
                }
            }

            if (onDevice) {
                inFlightTier[number] = 1
                queuedClassification += number
                publishAnalysisActivity()
                localAnalysisGate.withLock {
                    queuedClassification -= number
                    // Mentre era in coda un compagno o il server potrebbero averla gia' fatta.
                    if (!forceReanalyze) {
                        fetchServerAnalysisOrNull(number)?.let { cached ->
                            storeClassification(cached)
                            return
                        }
                    }
                    runningLocalClassification = number
                    publishAnalysisActivity()
                    try {
                        // "Analizza"/"Rianalizza" (forceReanalyze) e' una richiesta esplicita:
                        // si analizza sul telefono anche una circolare lunga.
                        classifyAndShare(
                            circular, allowLocalFallback,
                            waitForServerIfLong = !forceReanalyze,
                            waitForFreshServer = !forceReanalyze
                        )
                    } finally {
                        runningLocalClassification = null
                    }
                }
            } else {
                inFlightTier[number] = 2
                cloudClassification += number
                publishAnalysisActivity()
                classifyAndShare(circular, allowLocalFallback, waitForFreshServer = !forceReanalyze)
            }
        } catch (e: CancellationException) {
            // Va sempre rilanciata: è così che funzionano la cancellazione strutturata, il
            // timeout dell'anticipo durante il caricamento (withTimeoutOrNull più sotto) e il
            // tasto Stop. Inghiottirla qui romperebbe tutti e tre i meccanismi.
            throw e
        } catch (e: Exception) {
            // Fallimento prima ancora di arrivare a un classificatore (download del PDF o
            // estrazione testo falliti): passa dalla stessa euristica di riserva usata dai
            // classificatori, invece di una CircularAiClassification costruita a mano con
            // isFallback di default a false — altrimenti questo errore si mimetizzava da vera
            // classificazione POTENTIAL, esattamente il problema descritto nel punto 1.
            if (!classifications.containsKey(number)) {
                classifications[number] = HeuristicClassification.classify(
                    circularNumber = number,
                    title = circular.title,
                    text = "",
                    failureReason = "impossibile analizzare il PDF: ${e::class.simpleName}: ${e.message ?: "nessun dettaglio"}",
                    notConfiguredMessage = "Analisi di AILA Assistant non disponibile."
                )
            }
        } finally {
            inFlightClassification -= number
            queuedClassification -= number
            cloudClassification -= number
            inFlightTier.remove(number)
            publishAnalysisActivity()
        }
    }

    /**
     * Avvia l'analisi di una circolare fuori dalla schermata, cosi' prosegue anche uscendo dal
     * dettaglio o mettendo l'app in background (su Android la tiene viva il servizio in primo
     * piano, vedi AnalysisForegroundService). Il Job resta qui per il tasto Stop.
     */
    fun launchClassification(
        circular: Circular,
        forceReanalyze: Boolean = false,
        allowLocalFallback: Boolean = true
    ): Job {
        analysisJobs[circular.number]?.takeIf { it.isActive }?.let { return it }
        stoppedByUser -= circular.number
        if (forceReanalyze) awaitingServer -= circular.number
        val job = AnalysisActivity.scope.launch {
            if (AppContainer.settings.cachedAiPreferences.let { it.aiEnabled && "CIRCULARS" in it.services })
                classifyCircularIfNeeded(circular, forceReanalyze, allowLocalFallback)
        }
        analysisJobs[circular.number] = job
        job.invokeOnCompletion { if (analysisJobs[circular.number] === job) analysisJobs.remove(circular.number) }
        return job
    }

    fun stopClassification(number: Int) {
        stoppedByUser += number
        analysisJobs[number]?.cancel()
    }

    // --- Stato Notifiche (storico locale, mai sul server) -------------------------------------
    var notificationLog by remember { mutableStateOf(AppContainer.settings.listNotifications()) }
    val unreadCategories = notificationLog.filterNot { it.read }.mapTo(mutableSetOf()) { it.category }
    val notificationRevision by AppContainer.settings.notificationRevision.collectAsState()
    LaunchedEffect(currentUser?.id, notificationRevision, circolareplus.platform.AppForeground.isForeground) {
        notificationLog = AppContainer.settings.listNotifications()
    }

    /**
     * Confronta quello che è appena arrivato dal server con l'ultima cosa vista e, se c'è
     * qualcosa di nuovo, scrive una notifica nello storico locale (quello della campanella).
     *
     * Perché serve: il push FCM copre solo i casi in cui il server manda davvero un messaggio, e
     * non è configurato finché non esiste il progetto Firebase. Senza questo, aprire l'app e
     * trovare una circolare nuova non lasciava alcuna traccia: la campanella restava vuota e
     * l'unico modo di accorgersene era guardare l'elenco.
     *
     * Al primo avvio non si notifica nulla: si prende solo nota del punto di partenza, altrimenti
     * la campanella si riempirebbe di avvisi per roba che era già lì da settimane.
     *
     * I filtri per categoria delle Impostazioni valgono anche qui: una categoria spenta aggiorna
     * comunque il segnalibro (così riaccendendola non arriva un arretrato di notifiche vecchie)
     * ma non scrive nulla.
     */
    fun noteNovelties(
        freshCirculars: List<Circular>? = null,
        freshProposals: List<Proposal>? = null,
        freshSeatMap: List<DeskAssignment>? = null,
        freshPreferencesOpen: Boolean? = null
    ) {
        val settings = AppContainer.settings
        var wroteSomething = false

        if (freshCirculars != null && freshCirculars.isNotEmpty()) {
            val readyCirculars = freshCirculars.filter { it.summaryReady }
            if (readyCirculars.isEmpty()) return
            val newest = readyCirculars.maxOf { it.number }
            val lastSeen = settings.lastSeenCircularNumber
            if (lastSeen == 0) {
                settings.lastSeenCircularNumber = newest
            } else if (newest > lastSeen) {
                if (settings.isNotificationKindEnabled(NotificationKind.CIRCULARS.key)) {
                    // Il push FCM scrive gia' la sua voce ("Circolare n. N: titolo"): senza questo
                    // controllo la stessa circolare compariva due volte in campanella, e con il
                    // rinfresco dinamico (che rilegge la lista appena arriva il push) quasi sempre.
                    val alreadyLogged = settings.listNotifications()
                        .filter { it.category == NotificationKind.CIRCULARS.key }
                    readyCirculars
                        .filter { it.number > lastSeen && it.notificationEligible }
                        .sortedBy { it.number }
                        .forEach { circular ->
                            val duplicate = alreadyLogged.any {
                                it.title == "Circolare n. ${circular.number}" ||
                                    it.body.startsWith("Circolare n. ${circular.number}:")
                            }
                            if (!duplicate) {
                                settings.addNotification("Circolare n. ${circular.number}", circular.title, NotificationKind.CIRCULARS.key)
                            }
                        }
                    wroteSomething = true
                }
                settings.lastSeenCircularNumber = newest
            }
        }

        if (freshProposals != null && freshProposals.isNotEmpty()) {
            // Le proposte non hanno un numero progressivo: si usa l'id della più recente come
            // segnalibro, e si notificano quelle che nell'elenco stanno prima di esso.
            val ordered = freshProposals.sortedByDescending { it.createdAt }
            val newestId = ordered.first().id
            val lastSeenId = settings.lastSeenProposalId
            if (lastSeenId.isBlank()) {
                settings.lastSeenProposalId = newestId
            } else if (newestId != lastSeenId) {
                if (settings.isNotificationKindEnabled(NotificationKind.BOARD.key)) {
                    val markerIndex = ordered.indexOfFirst { it.id == lastSeenId }
                    // Segnalibro non più nell'elenco (proposta cancellata): si notifica solo la
                    // più recente, invece di rovesciare in campanella tutta la bacheca.
                    val fresh = if (markerIndex >= 0) ordered.take(markerIndex) else ordered.take(1)
                    // A app aperta il push FCM scrive già la sua voce nella campanella (vedi
                    // CircolareMessagingService, dove il corpo è il solo titolo): senza questo
                    // controllo la stessa proposta compariva due volte, una per il push e una per
                    // questo confronto.
                    // Solo le voci recenti: un titolo uguale a quello di una proposta di settimane
                    // fa non deve far tacere una proposta nuova.
                    val recentCutoff = currentTimeMillis() - 10 * 60_000L
                    val alreadyLogged = settings.listNotifications()
                        .filter { it.category == NotificationKind.BOARD.key && it.receivedAtMillis >= recentCutoff }
                    fresh.reversed().forEach { proposal ->
                        if (alreadyLogged.any { it.body.trim() == proposal.title.trim() }) return@forEach
                        settings.addNotification(
                            "Nuova proposta in bacheca",
                            "${proposal.title} — ${if (proposal.isAnonymous) "Anonimo" else proposal.authorName}",
                            NotificationKind.BOARD.key
                        )
                    }
                    wroteSomething = true
                }
                settings.lastSeenProposalId = newestId
            }
        }

        if (freshSeatMap != null && freshSeatMap.isNotEmpty()) {
            // La mappa non ha id né data di pubblicazione nel modello del client: come
            // segnalibro si usa una firma della disposizione, cioè chi siede dove. Cambia
            // esattamente quando cambia la disposizione, che è la cosa da notificare.
            val signature = freshSeatMap
                .sortedWith(compareBy({ it.row }, { it.column }))
                .joinToString("|") { "${it.row},${it.column},${it.studentAId},${it.studentBId}" }
            val lastSeen = settings.lastSeenSeatMapSignature
            if (lastSeen.isBlank()) {
                settings.lastSeenSeatMapSignature = signature
            } else if (signature != lastSeen) {
                if (settings.isNotificationKindEnabled(NotificationKind.SEATMAP.key)) {
                    settings.addNotification(
                        "Nuova disposizione dei banchi",
                        "Il Rappresentante ha pubblicato una nuova mappa posti.",
                        NotificationKind.SEATMAP.key
                    )
                    wroteSomething = true
                }
                settings.lastSeenSeatMapSignature = signature
            }
        }

        if (freshPreferencesOpen != null) {
            val lastSeen = settings.lastSeenPreferencesOpen
            if (freshPreferencesOpen && !lastSeen) {
                // Notifichiamo solo quando si APRE, non quando si chiude (sarebbe rumore).
                if (settings.isNotificationKindEnabled(NotificationKind.SEATMAP.key)) {
                    settings.addNotification(
                        "Preferenze compagni di banco",
                        "Il Rappresentante ha aperto la votazione per i posti.",
                        NOTIFICATION_CATEGORY_SEATMAP_PREFERENCES
                    )
                    wroteSomething = true
                }
            }
            settings.lastSeenPreferencesOpen = freshPreferencesOpen
        }

        if (wroteSomething) {
            notificationLog = AppContainer.settings.listNotifications()
        }
    }

    LaunchedEffect(restoreAttempt) {
        if (isRestoringSession) {
            // Vedi SessionRestore: distinguere "sessione scaduta" da "non c'è rete" è ciò che
            // impedisce alla modalità aereo di far uscire dall'account.
            val outcome = AppContainer.authRepository.restoreSession()
            val restored = when (outcome) {
                is SessionRestore.Online -> outcome.user to outcome.profile
                is SessionRestore.Offline -> outcome.user to outcome.profile
                else -> null
            }
            startedOffline = outcome is SessionRestore.Offline
            offlineWithoutCache = outcome is SessionRestore.OfflineWithoutCache
            if (restored != null) {
                currentUser = restored.first
                currentProfile = restored.second
                // Calendario, bacheca, compagni e sondaggi partono adesso, insieme alle circolari
                // qui sotto, invece di aspettare la Home (vedi StartupPrefetch).
                if (outcome is SessionRestore.Online) StartupPrefetch.begin()

                // Budget di tempo volutamente breve: lo schermo di caricamento serve già a
                // coprire il giro di rete del ripristino sessione, ma non deve trasformarsi in
                // un'attesa lunga e fastidiosa solo per classificare circolari in anticipo. Se il
                // tempo scade prima di finire, si procede comunque: il ciclo in background (una
                // volta dentro l'app, vedi più sotto) continua da dove questo si è fermato.
                // Ridotto a 1500ms per evitare delay di 10+ secondi al boot su dispositivi lenti.
                // Con l'AI locale l'anticipazione si salta completamente: i modelli locali
                // sono troppo lenti (decine di secondi per circolare) e occuperebbero il motore
                // proprio mentre l'utente entra nell'app. In rete, il caricamento della lista è
                // prioritario e la classificazione aspetta.
                if (!AppContainer.isUsingLocalAiFirst()) {
                    withTimeoutOrNull(1500L) {
                        try {
                            val fetched = AppContainer.circularsRepository.listAllCirculars()
                            circulars = fetched
                            noteNovelties(freshCirculars = fetched)
                            // Le più recenti prima: sono quelle che l'utente vede subito in Home
                            // e apre più probabilmente per prime.
                            for (circular in fetched.sortedByDescending { it.number }) {
                                classifyCircularIfNeeded(circular)
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            // Nessuna connessione o elenco circolari non raggiungibile: si procede
                            // comunque, verranno ricaricate normalmente una volta dentro l'app.
                        }
                    }
                } else {
                    // Carica la lista senza classificare subito
                    try {
                        val fetched = AppContainer.circularsRepository.listAllCirculars()
                        circulars = fetched
                        noteNovelties(freshCirculars = fetched)
                    } catch (e: Exception) {
                        // Silenziosamente ignorato: il caricamento si ripeterà alla navigazione
                    }
                }
            }
            isRestoringSession = false
        }
    }

    // All'avvio a freddo il logo si costruisce (vedi AilaLoadingScreen): la schermata resta finché
    // l'intro non è finita, anche se la sessione si ripristina prima o non c'è niente da ripristinare.
    var introPending by remember { mutableStateOf(circolareplus.ui.screens.isAilaIntroPending()) }

    if (isRestoringSession || introPending) {
        // Prima: spinner generico su sfondo bianco. Ora nello stile della schermata
        // "Caricamento" del kit AILA (sfondo scuro sfumato, logo, testo).
        AilaLoadingScreen(onIntroFinished = { introPending = false })
        return
    }

    // Primo avvio in assoluto: le 3 schermate di presentazione del mockup, prima del login.
    // Chi ha già una sessione salvata non le vede (non passa di qui: currentUser è valorizzato).
    if (currentUser == null && !hasSeenOnboarding && circolareplus.ui.PendingDeepLink.passwordReset == null) {
        // L'ultimo passo dell'onboarding fa scegliere l'AI. Scrive nelle stesse impostazioni che
        // poi mostra la schermata Impostazioni (chiave, provider, modello): niente stato suo.
        // `remember` perché l'oggetto legge la RAM del telefono e ordina il catalogo modelli.
        val aiSetup = remember {
            val ramMb = circolareplus.ai.totalDeviceRamMb()
            OnboardingAiSetup(
                unavailableReason = circolareplus.ai.onDeviceAiUnavailableReason(),
                deviceRamMb = ramMb,
                localModels = circolareplus.ai.LocalAiCatalog.selectableFor(ramMb),
                isModelInstalled = { model -> AppContainer.localModelStore.isInstalled(model) },
                testApiKey = { key ->
                    // Come in Impostazioni: si prova la chiave digitata, non quella salvata.
                    circolareplus.ai.PolicyAiClassifier(circolareplus.ai.ClientSideAiClassifier(userApiKey = key), "EXTERNAL").testConfiguration()
                },
                saveApiKey = { key ->
                    AppContainer.settings.userAiApiKey = key
                    AppContainer.settings.aiProvider = circolareplus.ai.AiProvider.GOOGLE_AI_STUDIO.id
                },
                downloadModel = { model, onProgress ->
                    AppContainer.localModelStore.download(model, onProgress)
                },
                activateModel = { model ->
                    AppContainer.settings.localAiModelId = model.id
                    AppContainer.settings.aiProvider = circolareplus.ai.AiProvider.ON_DEVICE.id
                    // Il motore tiene in memoria l'ultimo modello caricato: si scarica per
                    // essere certi che la prima analisi usi quello appena scelto.
                    AppContainer.localLlm.unload()
                },
                cancelDownload = { model -> AppContainer.localModelStore.cancelDownload(model) }
            )
        }
        OnboardingScreen(
            onFinish = {
                AppContainer.settings.hasSeenOnboarding = true
                hasSeenOnboarding = true
            },
            aiSetup = aiSetup
        )
        return
    }

    // Sessione ancora valida ma nessuna copia locale del profilo e niente rete: prima si finiva
    // qui con il token appena cancellato, cioè con un logout mascherato da schermata di login.
    // Ora il token resta e si può semplicemente riprovare quando la rete torna.
    if (offlineWithoutCache && currentUser == null) {
        OfflineGateScreen(
            onRetry = {
                offlineWithoutCache = false
                isRestoringSession = true
                restoreAttempt++
            },
            onLogout = {
                AppContainer.authRepository.logout()
                offlineWithoutCache = false
            }
        )
        return
    }

    // Se l'utente non è autenticato, mostra la schermata di Login / Registrazione
    if (currentUser == null || currentProfile == null) {
        AuthScreen(
            onLoginSuccess = { user, profile ->
                currentUser = user
                currentProfile = profile
            }
        )
        return
    }

    val user = currentUser!!
    val profile = currentProfile!!
    val requiredPrivacyVersion = maxOf(
        circolareplus.PrivacyPolicy.CURRENT_VERSION,
        user.requiredPrivacyVersion ?: circolareplus.PrivacyPolicy.CURRENT_VERSION
    )
    if (user.privacyAcceptedVersion != requiredPrivacyVersion) {
        PrivacyConsentScreen(
            requiredVersion = requiredPrivacyVersion,
            previousVersion = user.privacyAcceptedVersion,
            onAccept = { version ->
                val accepted = AppContainer.authRepository.acceptPrivacyPolicy(version)
                currentUser = user.copy(privacyAcceptedVersion = accepted)
                AppContainer.analytics.configureSession(
                    isLoggedIn = true,
                    acceptedVersion = accepted,
                    requiredVersion = requiredPrivacyVersion,
                    analyticsEnabled = user.analyticsEnabled
                )
                AppContainer.analytics.trackAppOpen()
            },
            onLogout = {
                AppContainer.authRepository.logout()
                AppContainer.analytics.configureSession(false, null, requiredPrivacyVersion, false)
                currentUser = null
                currentProfile = null
            }
        )
        return
    }
    val isRepresentative = user.role == UserRole.REPRESENTATIVE
    // Chi firma lo svelamento di un autore anonimo: 2 Rappresentanti + 1 Guardia di Sicurezza. La
    // Guardia resta uno studente (la sceglie il Rappresentante dalla Scheda Classe), quindi non si
    // riconosce dal ruolo ma da quello che risponde il server (vedi il caricamento della bacheca).
    var isSecurityGuard by remember { mutableStateOf(false) }
    val canModerateIdentity = isRepresentative || isSecurityGuard
    val coroutineScope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current

    // Avvio senza rete: la striscia "Nessuna connessione" veniva decisa una volta sola e restava
    // anche dopo il ritorno della rete (lista e calendario si aggiornavano, la striscia no, e
    // bastava un timeout all'avvio su una rete lenta). Si riprova in silenzio finche' il server
    // risponde: allora la striscia sparisce e il profilo si aggiorna.
    LaunchedEffect(startedOffline) {
        while (startedOffline) {
            delay(8_000L)
            when (val outcome = AppContainer.authRepository.restoreSession()) {
                is SessionRestore.Online -> {
                    currentUser = outcome.user
                    currentProfile = outcome.profile
                    startedOffline = false
                }
                // Il server ha risposto che il token non vale piu' (restoreSession ha gia' fatto
                // il logout): si torna al login come a un avvio normale.
                is SessionRestore.SessionExpired, is SessionRestore.NoSession -> {
                    startedOffline = false
                    currentUser = null
                    currentProfile = null
                }
                else -> Unit // Ancora offline: si riprova al giro dopo.
            }
        }
    }

    // Rete caduta ad app gia' aperta (es. entrando a scuola): si comporta come un avvio offline,
    // cioe' striscia in cima e ricontrollo periodico finche' il server torna a rispondere. Le
    // schermate intanto mostrano le copie salvate (vedi ApiClient.get).
    // Un solo errore di rete non basta per dire "sei offline": rientrando nell'app da un'altra,
    // le prime richieste falliscono spesso perche' il sistema ha chiuso le connessioni mentre
    // l'app era in background, anche con la rete perfetta. Prima di mostrare la striscia si
    // riprova (con una pausa) a parlare davvero col server, e solo se fallisce ancora si e' offline.
    LaunchedEffect(ConnectivityState.isOffline) {
        if (!ConnectivityState.isOffline || startedOffline) return@LaunchedEffect
        repeat(2) { attempt ->
            delay(if (attempt == 0) 800L else 2_500L)
            when (val outcome = AppContainer.authRepository.restoreSession()) {
                is SessionRestore.Online -> {
                    currentUser = outcome.user
                    currentProfile = outcome.profile
                    return@LaunchedEffect
                }
                is SessionRestore.SessionExpired, is SessionRestore.NoSession -> {
                    currentUser = null
                    currentProfile = null
                    return@LaunchedEffect
                }
                else -> Unit
            }
        }
        startedOffline = true
    }

    // Download automatico per l'uso offline: con la rete, in sottofondo, si scarica tutta l'app
    // (anche le schermate mai aperte, i dettagli dei sondaggi, i commenti e i PDF delle circolari
    // recenti). Riparte al ritorno della rete e comunque non piu' di una volta ogni mezz'ora.
    // Si aspetta qualche secondo per non rubare banda al caricamento delle schermate.
    LaunchedEffect(user.id, ConnectivityState.isOffline) {
        if (ConnectivityState.isOffline) return@LaunchedEffect
        delay(5_000L)
        while (isActive) {
            circolareplus.platform.awaitForeground()
            circolareplus.data.OfflineSync.runIfDue()
            delay(10L * 60L * 1000L)
        }
    }

    // Registra il token push per questo dispositivo una volta per sessione (utente loggato).
    // Restituisce silenziosamente null finché Firebase non è configurato (vedi PushTokenProvider):
    // in quel caso la registrazione viene semplicemente saltata, senza errori visibili.
    LaunchedEffect(user.id) {
        val token = AppContainer.pushTokenProvider.getToken()
        if (token != null) {
            try {
                AppContainer.fcmRepository.registerToken(
                    token,
                    currentPushPlatform(),
                    mutedKinds = AppContainer.settings.mutedNotificationKinds,
                    systemNotifications = AppContainer.settings.isSystemNotificationsEnabled
                )
                // Topic FCM: una sola richiesta del server per notifica (piano Free di Cloudflare).
                AppContainer.fcmRepository.subscribeToTopics(token)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Non bloccante: l'app resta utilizzabile anche se la registrazione fallisce.
            }
        }
    }

    // Dopo un cambio negli interruttori delle notifiche: il server li applica ai messaggi iOS
    // (con l'app in background il banner lo mostra il sistema, non onPushReceived).
    fun syncPushPreferences() {
        // PWA: iscrizione Web Push e permesso del browser, nello stesso tocco (null su Android e iOS).
        circolareplus.push.PushPreferencesHook.onChangedByUser?.invoke()
        coroutineScope.launch {
            try {
                AppContainer.fcmRepository.syncPreferences(
                    mutedKinds = AppContainer.settings.mutedNotificationKinds,
                    systemNotifications = AppContainer.settings.isSystemNotificationsEnabled
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Si riprova da sola al prossimo avvio, che registra token e preferenze insieme.
            }
        }
    }

    var selectedTab by rememberSaveable { mutableStateOf(MainTab.HOME) }
    var timetableOverlayVisible by remember { mutableStateOf(false) }
    // Giorno da aprire nel calendario (evento toccato nella Home), consumato dal calendario.
    var calendarFocusDateIso by remember { mutableStateOf<String?>(null) }
    // I Sondaggi sono ora una tab: "essere nei sondaggi" vuol dire avere quella tab selezionata.
    val isInPollsScreen = selectedTab == MainTab.POLLS
    var isInProfileScreen by rememberSaveable { mutableStateOf(false) }
    var isInClassRosterScreen by rememberSaveable { mutableStateOf(false) }
    var showClassManagement by rememberSaveable { mutableStateOf(false) }
    var classDirectory by remember(user.id) { mutableStateOf<List<User>>(emptyList()) }
    fun openClassRoster() {
        showClassManagement = false
        isInClassRosterScreen = true
    }
    var isInNotificationsScreen by rememberSaveable { mutableStateOf(false) }
    var isInBureaucracy by rememberSaveable { mutableStateOf(false) }
    var initialPracticeId by rememberSaveable { mutableStateOf<String?>(null) }
    var practices by remember(currentUser?.id) { mutableStateOf(emptyList<circolareplus.data.remote.dto.BureaucracyPracticeDto>()) }
    var seenPractices by remember(currentUser?.id) { mutableStateOf(AppContainer.settings.seenBureaucracyPracticeIds) }
    var dismissedPractices by remember(currentUser?.id) { mutableStateOf(AppContainer.settings.dismissedBureaucracyPracticeIds) }
    LaunchedEffect(currentUser?.id, selectedTab, isInBureaucracy, circolareplus.platform.AppForeground.isForeground) {
        if (currentUser == null || selectedTab != MainTab.HOME || isInBureaucracy || !circolareplus.platform.AppForeground.isForeground) return@LaunchedEffect
        while (isActive) {
            try {
                practices = AppContainer.api.get<circolareplus.data.remote.dto.BureaucracyFeedDto>("/api/burocrazia", offlineCopy = false).practices
            } catch (e: CancellationException) { throw e } catch (_: Exception) {}
            delay(60_000)
        }
    }
    var isInGitaScreen by rememberSaveable { mutableStateOf(false) }
    var isInSettingsScreen by rememberSaveable { mutableStateOf(false) }
    var isInAiSettings by rememberSaveable { mutableStateOf(false) }
    // Schermata Privacy (informativa + toggle analytics anonime).
    var isInPrivacySettingsScreen by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(isInSettingsScreen) {
        if (!isInSettingsScreen) {
            isInAiSettings = false
            isInPrivacySettingsScreen = false
        }
    }
    var isInAcaHub by rememberSaveable { mutableStateOf(false) }
    var isInLocalFiles by rememberSaveable { mutableStateOf(false) }
    var filesOpenedFromSettings by rememberSaveable { mutableStateOf(false) }
    val localFilesRepository = AppContainer.localContents
    LaunchedEffect(currentUser?.id) {
        try { localFilesRepository.preferences() }
        catch (e: CancellationException) { throw e } catch (_: Exception) {}
    }
    val automaticallyDownloadFiles = localFilesRepository.automaticDownload && localFilesRepository.automaticOwner == currentUser?.id
    LaunchedEffect(currentUser?.id, automaticallyDownloadFiles) {
        if (automaticallyDownloadFiles) while (isActive) {
            if (circolareplus.platform.AppForeground.isForeground) {
                try { AppContainer.synchronizeLocalAttachments() }
                catch (e: CancellationException) { throw e } catch (_: Exception) {}
            }
            delay(60_000)
        }
    }

    var isInForum by rememberSaveable { mutableStateOf(false) }
    var initialForumThread by rememberSaveable { mutableStateOf<String?>(null) }
    var localContent by remember { mutableStateOf<circolareplus.platform.IncomingContent?>(null) }
    var remoteContent by remember { mutableStateOf<circolareplus.data.remote.dto.ContentAttachmentDto?>(null) }
    var contentActivity by remember { mutableStateOf<AssistantAgentPhase?>(null) }
    var acaExperience by remember { mutableStateOf(circolareplus.data.remote.dto.AcaExperienceDto()) }
    var briefItems by remember(currentUser?.id) { mutableStateOf<List<circolareplus.data.remote.dto.AilaBriefItemDto>>(emptyList()) }
    val unreadClassSections = remember(unreadCategories, briefItems) {
        buildSet {
            if ("circulars" in unreadCategories || briefItems.any { it.kind == AilaBriefKind.CIRCULAR }) add(ClassSection.CIRCULARS)
            if ("board" in unreadCategories) add(ClassSection.BOARD)
            if ("forum" in unreadCategories) add(ClassSection.PERE)
        }
    }
    val unreadTabs = remember(unreadClassSections, unreadCategories) {
        buildSet {
            if (unreadClassSections.isNotEmpty()) add(MainTab.CLASS)
            if ("calendar" in unreadCategories) add(MainTab.CALENDAR)
            if (unreadCategories.any { it == "polls" || it == NOTIFICATION_CATEGORY_RANKING_POLLS }) add(MainTab.POLLS)
            if (unreadCategories.any { it == "seatmap" || it == NOTIFICATION_CATEGORY_SEATMAP_PREFERENCES }) add(MainTab.SEATMAP)
        }
    }
    val unreadMenus = remember(unreadTabs, practices, seenPractices, unreadCategories) {
        buildSet {
            if (MainTab.CLASS in unreadTabs) add("class")
            if (practices.any { it.archivedAt == null && it.id !in seenPractices } || "bureaucracy" in unreadCategories) add("bureaucracy")
            if ("gita" in unreadCategories) add("gita")
            if (unreadCategories.isNotEmpty()) add("notifications")
        }
    }
    var briefError by remember(currentUser?.id) { mutableStateOf<String?>(null) }
    var briefLoading by remember { mutableStateOf(false) }
    var briefRefreshTrigger by remember { mutableStateOf(0) }
    LaunchedEffect(currentUser?.id) {
        try { acaExperience = AppContainer.acaRepository.experience() }
        catch (e: CancellationException) { throw e } catch (_: Exception) {}
    }
    LaunchedEffect(currentUser?.id, aiPolicy, selectedTab, circolareplus.platform.AppForeground.isForeground, briefRefreshTrigger) {
        if (!aiPolicy.aiEnabled || !aiPolicy.acaEnabled || !aiPolicy.nudgesEnabled || "NOW_NUDGE" !in aiPolicy.services) {
            briefItems = emptyList(); briefError = null; return@LaunchedEffect
        }
        if (selectedTab != MainTab.HOME || !circolareplus.platform.AppForeground.isForeground) return@LaunchedEffect
        while (isActive) {
            briefLoading = true
            try { briefItems = AppContainer.acaRepository.brief(); briefError = null }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { briefError = "Il brief non è aggiornato. Riprova." }
            finally { briefLoading = false }
            delay(60_000)
        }
    }
    val incomingContent = circolareplus.platform.IncomingContentInbox.pending
    LaunchedEffect(incomingContent) {
        if (incomingContent != null) {
            localContent = incomingContent; remoteContent = null
            circolareplus.platform.IncomingContentInbox.clear()
        }
    }

    // Diagnostica background (iOS), aperta dalle Impostazioni.
    var isInBackgroundDebugScreen by rememberSaveable { mutableStateOf(false) }
    var debugMenuUnlocked by remember { mutableStateOf(AppContainer.settings.isDebugMenuEnabled) }

    LaunchedEffect(user.id, user.privacyAcceptedVersion, user.requiredPrivacyVersion, user.analyticsEnabled) {
        AppContainer.analytics.configureSession(
            isLoggedIn = true,
            acceptedVersion = user.privacyAcceptedVersion,
            requiredVersion = requiredPrivacyVersion,
            analyticsEnabled = user.analyticsEnabled
        )
        AppContainer.analytics.trackAppOpen()
    }
    // Ricomposizione dopo il salvataggio della chiave: la schermata legge il valore da
    // LocalSettingsManager, che non è stato di Compose e da solo non farebbe ridisegnare nulla.
    var apiKeyRevision by remember { mutableStateOf(0) }
    var seatMapSettingsRevision by remember { mutableStateOf(0) }
    var subjectColorsRevision by remember { mutableStateOf(0) }
    var selectedCircularForDetail by remember { mutableStateOf<Circular?>(null) }
    // Su schermi larghi (iPad in orizzontale, tablet) la circolare si apre accanto alla lista,
    // nella tab Classe, invece che sopra a tutto: e' questa, non selectedCircularForDetail.
    var paneCircular by remember { mutableStateOf<Circular?>(null) }
    val lastDetailCircular = remember { arrayOf<Circular?>(null) }

    // --- Stato Scheda Classe (solo Rappresentante) ------------------------------------------
    var classRosterEntries by remember { mutableStateOf<List<RatingEntryDto>>(emptyList()) }
    var disciplinePairs by remember { mutableStateOf<List<circolareplus.data.remote.dto.DisciplinePairDto>>(emptyList()) }
    var isClassRosterLoading by remember { mutableStateOf(false) }
    var classRosterError by remember { mutableStateOf<String?>(null) }
    // "Riprova" della Scheda Classe: prima l'errore restava li' finche' non si usciva e rientrava.
    var classRosterRetry by remember { mutableStateOf(0) }
    // Errore di una singola azione (stepper/switch), separato dall'errore di caricamento iniziale:
    // prima entrambi finivano nella stessa variabile passata a LoadableContent, che sostituisce
    // TUTTO il contenuto con il messaggio di errore — un salvataggio fallito faceva sparire
    // l'intera Scheda Classe invece di segnalare solo quella riga, sembrando "non succede nulla".
    var classRosterActionError by remember { mutableStateOf<String?>(null) }

    // --- Stato Calendario --------------------------------------------------------------
    var calendarEvents by remember { mutableStateOf<List<CalendarEvent>>(emptyList()) }
    val homeBriefItems = remember(briefItems, practices, dismissedPractices) {
        circolareplus.ui.screens.mergeBureaucracyBrief(briefItems, practices, dismissedPractices)
    }
    var isCalendarLoading by remember { mutableStateOf(false) }
    var calendarLoadedOnce by remember(currentUser?.id) { mutableStateOf(false) }
    var calendarError by remember { mutableStateOf<String?>(null) }
    var calendarRefreshTrigger by remember { mutableStateOf(0) }
    var handledCalendarRefresh by remember { mutableStateOf(0) }
    var showAddEventDialog by remember { mutableStateOf(false) }
    // Chiede al foglio "Nuovo evento" di chiudersi con la sua animazione (poi lui chiama onDismiss):
    // togliendolo dalla composizione di colpo, come prima, spariva senza scendere.
    var addEventCloseRequested by remember { mutableStateOf(false) }
    // Eventi che si stanno eliminando: la card esce con un'animazione prima di sparire.
    var removingEventIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    // Con quale passo si apre il foglio "Nuovo evento" e quale data preselezionare: impostati da
    // dove si tocca "+" (menu generico dall'header, scorciatoia AILA, o "+" sul giorno scelto nella
    // griglia, che prima non permetteva di creare un evento per quel giorno specifico).
    var addEventInitialStep by remember { mutableStateOf(EventCreationStep.MENU) }
    var addEventInitialDateIso by remember { mutableStateOf<String?>(null) }
    var pendingDuplicateWarning by remember { mutableStateOf<String?>(null) }
    var pendingDuplicateRetry by remember { mutableStateOf<(() -> Unit)?>(null) }
    // Evento su cui si è toccato "vedi dettagli" dal calendario: prima onEventClick non faceva
    // nulla, quindi orario, note e destinatari specifici erano invisibili fuori dalla card
    // riassuntiva.
    var eventDetailToShow by remember { mutableStateOf<CalendarEvent?>(null) }
    var eventToEdit by remember { mutableStateOf<CalendarEvent?>(null) }
    var isSavingCalendarEvent by remember { mutableStateOf(false) }
    var calendarEditError by remember { mutableStateOf<String?>(null) }

    // --- Stato Bacheca ---------------------------------------------------------------------
    var proposals by remember { mutableStateOf<List<Proposal>>(emptyList()) }
    var isProposalsLoading by remember { mutableStateOf(false) }
    var proposalsError by remember { mutableStateOf<String?>(null) }
    var proposalsRefreshTrigger by remember { mutableStateOf(0) }
    var showAddProposalDialog by remember { mutableStateOf(false) }
    // Richieste di svelamento in attesa di firme: le carica solo chi le può firmare.
    var unlockRequests by remember { mutableStateOf<List<UnlockRequest>>(emptyList()) }

    // --- Stato tab "Classe" (Circolari + Bacheca unite in un'unica tab, con selettore interno) --
    var classSection by rememberSaveable { mutableStateOf(ClassSection.CIRCULARS) }
    var isClassSearchOpen by rememberSaveable(user.id) { mutableStateOf(false) }

    // --- Stato Ricerca globale --------------------------------------------------------------
    var isInSearchScreen by rememberSaveable { mutableStateOf(false) }

    // --- Stato AILA Assistant (il pulsante dell'assistente nella Ricerca) --------------------
    // La conversazione vive qui e non dentro la schermata di proposito: una risposta puo' durare
    // una decina di secondi fra chiamata al modello ed eventuale lettura di un PDF, e chi torna
    // indietro un attimo per controllare una circolare non deve perderla ne' doverla rifare.
    var isInAssistantScreen by rememberSaveable { mutableStateOf(false) }
    var acaOverlay by remember { mutableStateOf(false) }
    var acaOverlayStart by remember { mutableStateOf(0) }
    var acaChatOpening by remember { mutableStateOf(false) }
    var acaResponsePresented by remember { mutableStateOf(false) }
    LaunchedEffect(acaOverlay, acaOverlayStart) {
        if (acaOverlay) acaResponsePresented = false
    }
    LaunchedEffect(acaChatOpening) {
        if (acaChatOpening) {
            delay(700L)
            acaChatOpening = false
        }
    }
    var acaForumContext by remember{mutableStateOf("")}
    var acaDocumentContext by remember{mutableStateOf("")}
    var acaChatDraft by remember { mutableStateOf("") }
    var acaChatContext by remember { mutableStateOf("") }
    // La conversazione in corso ha un id suo, cosi' ogni salvataggio aggiorna la stessa voce
    // dello storico invece di aggiungerne una a ogni domanda.
    var assistantConversationId by rememberSaveable { mutableStateOf("c${currentTimeMillis()}") }
    val assistantAttachments = remember { mutableStateMapOf<String,List<AssistantAttachedFile>>() }
    val initialAssistantConversations = remember { AppContainer.settings.listAssistantConversations() }
    val assistantMessages = remember {
        mutableStateListOf<AssistantMessage>().also { list ->
            initialAssistantConversations
                .firstOrNull { it.id == assistantConversationId }
                ?.let { list.addAll(it.messages) }
        }
    }
    // Le conversazioni con una risposta in arrivo, per id. Non e' un booleano unico: chi apre una
    // "Nuova chat" mentre il modello sta ancora rispondendo deve vedere una chat pulita e libera,
    // mentre la risposta atterra nella conversazione da cui e' partita la domanda.
    val pendingAssistantConversations = remember { mutableStateListOf<String>() }
    val assistantAgentPhases = remember { mutableStateMapOf<String, AssistantAgentPhase>() }
    val isAssistantThinking = assistantConversationId in pendingAssistantConversations
    // I dati che non sono gia' in memoria (sondaggi, mappa, storico, valutazioni) si caricano
    // una volta sola per conversazione: sono le stesse rotte che le altre schermate chiamano
    // quando le apri, e rifarle a ogni domanda sarebbe traffico per dati che non cambiano
    // durante una chat.
    var assistantDynamic by remember { mutableStateOf<AssistantDynamicKnowledge?>(null) }
    // Materiale della Gita per l'assistente: letto una volta per sessione, poi riletto dopo ogni modifica.
    var assistantGitaTripId by remember { mutableStateOf<String?>(null) }
    var assistantGitaCacheTripId by remember { mutableStateOf<String?>(null) }
    var assistantGita by remember { mutableStateOf<List<circolareplus.domain.model.GitaSourceDoc>?>(null) }
    // Ultimo elenco della Gita: la schermata lo mostra subito all'apertura e al ritorno (dall'Assistant
    // o da un'altra schermata) e si aggiorna in silenzio, senza passare dal caricamento. Letto in
    // anticipo qui sotto; si azzera da solo al logout, come il resto dello stato della shell.
    var gitaFeedCache by remember { mutableStateOf<circolareplus.domain.model.GitaFeed?>(null) }
    LaunchedEffect(Unit) {
        if (gitaFeedCache == null) {
            try {
                gitaFeedCache = AppContainer.gitaRepository.feed()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Nessun problema: la schermata lo leggera' da sola e mostrera' l'errore, se c'e'.
            }
        }
    }
    // La chat aperta dalla Gita resta "solo materiale"; dalla Ricerca e' l'assistente generalista.
    var assistantMode by rememberSaveable { mutableStateOf(AssistantMode.GENERAL) }
    var assistantMessageCounter by remember { mutableStateOf(0) }
    // Ragionamento del modello locale: la scelta e' salvata nelle impostazioni, qui se ne tiene
    // una copia perche' l'interruttore deve muoversi al tocco.
    var assistantSelectionRevision by remember { mutableStateOf(0) }
    var assistantIncognito by rememberSaveable { mutableStateOf(false) }
    var assistantFinishedToast by remember { mutableStateOf<AssistantConversation?>(null) }
    var assistantConversations by remember {
        mutableStateOf(initialAssistantConversations)
    }
    var recentSearches by remember { mutableStateOf(AppContainer.settings.recentSearches) }

    // --- Stato Mappa Posti & Preferenze Sociali --------------------------------------------
    var classmates by remember { mutableStateOf<List<User>>(emptyList()) }
    var isClassmatesLoading by remember { mutableStateOf(false) }
    // Fantocci della Mappa Posti: studenti inventati dal Rappresentante, con nome e cognome,
    // che occupano un posto come tutti. Non sono utenti: non votano e non possono essere votati.
    var seatMapDummies by remember { mutableStateOf<List<circolareplus.domain.model.SeatMapDummy>>(emptyList()) }
    var isSavingSeatMapDummy by remember { mutableStateOf(false) }
    var seatMapAssignments by remember { mutableStateOf<List<DeskAssignment>>(emptyList()) }
    var isSeatMapLoading by remember { mutableStateOf(false) }
    // La mappa e' stata letta almeno una volta in questa sessione (anche se vuota).
    var seatMapLoadedOnce by remember { mutableStateOf(false) }
    var seatMapError by remember { mutableStateOf<String?>(null) }
    var seatMapRefreshTrigger by remember { mutableStateOf(0) }
    var isPreferencesOpen by remember { mutableStateOf(false) }
    // Quanti compagni hanno gia' votato le preferenze (null = non ancora caricato).
    var preferencesProgress by remember {
        mutableStateOf<circolareplus.data.remote.dto.PreferencesProgressDto?>(null)
    }
    var seatMapMode by rememberSaveable { mutableStateOf("MAP") } // "MAP" | "VOTE_PREFERENCES"
    val socialVotes = remember { mutableStateMapOf<String, SocialPreferenceScore>() }
    var proposalOptions by remember { mutableStateOf<List<SeatMapProposal>>(emptyList()) }
    var generatedSeatMapProposals by remember(currentUser?.id) { mutableStateOf<List<SeatMapProposal>>(emptyList()) }
    var hasCurrentSeatMapResult by remember(currentUser?.id) { mutableStateOf(false) }
    // Bozza delle proposte salvata sul telefono (v1.1.6): le tre mappe calcolate ma NON ancora
    // pubblicate non si perdono uscendo dall'app. In avvio si legge e basta (nessun cambio di
    // schermata a sorpresa): le proposte ripresentate quando il Rappresentante torna lì, usando
    // il solito tasto di generazione, che invece di ricalcolare ripristina (vedi onGenerateProposals).
    var savedSeatMapDraft by remember { mutableStateOf(AppContainer.settings.readSeatMapDraft()) }
    // Modalità richiesta per l'ultima generazione: serve alla schermata delle proposte per
    // etichettare correttamente "banchi da due/tre" anche quando nessun banco della disposizione
    // calcolata finisce per avere un terzo occupante (classe piccola, coppie vietate che spezzano
    // i trii), caso in cui dedurlo dai soli dati (studentCId != null) darebbe "banchi da due" pur
    // avendo l'utente scelto i trii.
    var lastRequestedSeatsPerDesk by remember { mutableStateOf(SeatMapOptimizer.SEATS_PER_DESK_PAIR) }
    // Slot banchi della griglia COMPLETA scelta per l'ultima generazione (v1.1.6, layout personal-
    // izzato: file x coppie, PRIMA che i banchi in surplus vengano tolti dal fondo dall'algoritmo).
    // L'editor passa la disposizione per SeatMapOptimizer.withVacantDesks con questi slot: se i
    // posti superano gli studenti (es. 22 studenti su 4 file da 3 coppie = 12 banchi) la proposta
    // e' corta di un banco e l'editor materializza il banco vuoto mancante, spostabile col
    // drag&drop secondo la scelta del Rappresentante. Vuoto = layout automatico (nessun surplus).
    var lastRequestedDeskSlots by remember { mutableStateOf<List<SeatMapOptimizer.DeskSlot>>(emptyList()) }
    var isGeneratingProposals by remember { mutableStateOf(false) }
    var seatMapSearchesCompleted by remember { mutableStateOf(0) }
    var stopSeatMapSearch by remember { mutableStateOf(false) }
    var seatMapSearchSummary by remember { mutableStateOf<String?>(null) }
    var seatMapActionError by remember { mutableStateOf<String?>(null) }
    var isExportingSeatMapPdf by remember { mutableStateOf(false) }
    // Disposizione in editing manuale (dopo aver scelto una delle 3 proposte) e copia originale
    // per il pulsante "Ripristina Proposta Algoritmo"; null quando l'editor non è aperto.
    var editingSeatMapProposal by remember { mutableStateOf<List<DeskAssignment>?>(null) }
    val lastEditorAssignments = remember { arrayOf<List<DeskAssignment>>(emptyList()) }
    var originalSeatMapProposal by remember { mutableStateOf<List<DeskAssignment>?>(null) }
    // Proposta scelta nell'editor (per id): serve a risincronizzare la bozza salvata quando il
    // Rappresentante modifica la sua disposizione (scambi di posti/banchi: la bozza segue, vedi
    // syncEditedDraft nel wiring dell'editor).
    var editingChosenProposalId by remember { mutableStateOf<String?>(null) }
    // Input dell'ultimo calcolo dell'ottimizzatore, tenuti in stato per poter ricalcolare live il
    // punteggio nell'editor manuale senza rifare le chiamate di rete (ratings/matrice/storico).
    var seatMapOptimizerProfiles by remember { mutableStateOf<Map<String, StudentProfile>>(emptyMap()) }
    var seatMapOptimizerRatings by remember { mutableStateOf<Map<String, RepresentativeRating>>(emptyMap()) }
    var seatMapOptimizerDisciplinePairs by remember { mutableStateOf<Set<Pair<String, String>>>(emptySet()) }
    var seatMapOptimizerSocialMap by remember { mutableStateOf<Map<Pair<String, String>, SocialPreferenceScore>>(emptyMap()) }
    var seatMapOptimizerHistory by remember { mutableStateOf<List<SeatMapHistoryRecord>>(emptyList()) }
    var seatMapOptimizerRotation by remember { mutableStateOf(SeatMapRotationPolicy()) }
    var seatMapOptimizerRowResets by remember { mutableStateOf<List<circolareplus.algorithms.SeatRowRotationReset>>(emptyList()) }
    var seatMapOptimizerWeights by remember { mutableStateOf(OptimizerWeights()) }
    var seatMapOptimizerIsSmallClass by remember { mutableStateOf(false) }
    var isInSeatMapSimulation by remember { mutableStateOf(false) }
    // Compagni veri + fantocci, per l'ottimizzatore e per la generazione: un fantoccio occupa un
    // posto come tutti. La votazione delle preferenze invece riceve solo `classmates`: un
    // fantoccio non vota e non può essere votato.
    val seatMapGenerationStudents = remember(classmates, seatMapDummies) {
        classmates + seatMapDummies.map { it.asUser() }
    }
    // Avviso NON d'errore della gestione della mappa (es. storico eliminato): stessa forma del
    // dialogo errori qui sotto.
    var seatMapInfoMessage by remember { mutableStateOf<String?>(null) }

    // Un solo punto per scrivere o togliere la bozza dal telefono (storage + stato).
    fun updateSeatMapDraft(draft: circolareplus.data.local.SeatMapProposalsDraft?) {
        savedSeatMapDraft = draft
        if (draft == null) AppContainer.settings.clearSeatMapDraft()
        else runCatching { AppContainer.settings.saveSeatMapDraft(draft) }
    }

    // La bozza ripristina gli input anche al bootstrap, prima che l'utente apra le proposte.
    fun restoreSeatMapDraft(draft: circolareplus.data.local.SeatMapProposalsDraft) {
        lastRequestedSeatsPerDesk = draft.seatsPerDesk
        lastRequestedDeskSlots = draft.requestedDeskSlots.orEmpty()
        seatMapOptimizerProfiles = draft.profiles
        seatMapOptimizerRatings = draft.ratings
        seatMapOptimizerDisciplinePairs = draft.disciplinePairs
        seatMapOptimizerSocialMap = draft.socialPreferences
        seatMapOptimizerHistory = draft.history
        seatMapOptimizerRotation = draft.rotation
        seatMapOptimizerRowResets = draft.rowResets
        seatMapOptimizerWeights = draft.weights
        seatMapOptimizerIsSmallClass = draft.isSmallClass
    }

    // Fine del flusso editor: pubblicare svuota proposte ed editing INSIEME, mentre il back
    // dall'editor le mantiene (torna alle proposte). Quando svaniscono insieme la bozza salvata
    // non vale piu': la mappa e' stata pubblicata e al prossimo rientro non va ripresentata
    // come "proposta non pubblicata".
    var proposalsWereInEditor by remember { mutableStateOf(false) }
    LaunchedEffect(editingSeatMapProposal, proposalOptions) {
        when {
            editingSeatMapProposal != null && proposalOptions.isNotEmpty() ->
                proposalsWereInEditor = true
            proposalsWereInEditor && editingSeatMapProposal == null && proposalOptions.isEmpty() -> {
                proposalsWereInEditor = false
                // Pubblicata: via la bozza.
                updateSeatMapDraft(null)
            }
        }
    }

    // Ogni modifica nell'editor (swap di posti) aggiorna la bozza salvata: uscendo a meta'
    // editing (senza pubblicare) la bozza riflette la disposizione attuale, non quella di
    // partenza dell'algoritmo. Le proposte non scelte restano quelle generate. Anche il
    // ritorno alla proposta originale ("Ripristina") riscrive la bozza, sempre: idempotente.
    LaunchedEffect(editingSeatMapProposal) {
        val editing = editingSeatMapProposal
        val draft = savedSeatMapDraft ?: return@LaunchedEffect
        val original = originalSeatMapProposal ?: return@LaunchedEffect
        if (editing != null) {
            val updated = draft.copy(
                proposals = draft.proposals.map { proposal ->
                    if (proposal.assignments == original) proposal.copy(assignments = editing) else proposal
                }
            )
            if (updated != draft) updateSeatMapDraft(updated)
        }
    }

    // Bootstrap: se c'e' una bozza, gli input dell'ottimizzatore e la modalita' richiesta tornano
    // gia' ora, cosi' l'editor ricalcola come prima appena si entra. La lettura della bozza avviene
    // in `savedSeatMapDraft` (stessa composizione); le proposte si ripresentano solo quando il
    // Rappresentante torna lì, con il solito tasto di generazione.
    LaunchedEffect(Unit) {
        savedSeatMapDraft?.let { draft -> restoreSeatMapDraft(draft) }
    }

    // --- Stato Sondaggi Interrogazioni ------------------------------------------------------
    var briefPollId by remember { mutableStateOf<String?>(null) }
    var briefRankingId by remember { mutableStateOf<String?>(null) }
    var briefProposalId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(selectedTab, classSection, isInForum) {
        if (!isInForum && (selectedTab != MainTab.CLASS || classSection != ClassSection.PERE)) initialForumThread = null
        if (selectedTab != MainTab.CLASS || classSection != ClassSection.BOARD) briefProposalId = null
        if (selectedTab != MainTab.POLLS) { briefPollId = null; briefRankingId = null }
    }
    var currentPoll by remember { mutableStateOf<PollDetailDto?>(null) }
    var isPollLoading by remember { mutableStateOf(false) }
    // Lo spinner a tutto schermo serve solo alla prima lettura: rientrando in una tab i dati gia'
    // letti restano a schermo e si aggiornano sotto, senza far "lampeggiare" la ricarica.
    var pollsLoadedOnce by remember { mutableStateOf(false) }
    var rankingLoadedOnce by remember { mutableStateOf(false) }
    var circularsLoadedOnce by remember { mutableStateOf(false) }
    var proposalsLoadedOnce by remember { mutableStateOf(false) }
    var pollError by remember { mutableStateOf<String?>(null) }
    var pollsRefreshTrigger by remember { mutableStateOf(0) }
    var showCreatePollDialog by remember { mutableStateOf(false) }
    var closeCreatePollRequested by remember { mutableStateOf(false) }
    var closeCreateRankingPollRequested by remember { mutableStateOf(false) }
    var closeAddProposalRequested by remember { mutableStateOf(false) }
    // Ricarica da fare quando il foglio di creazione e' sceso del tutto: partita subito, la lista
    // sotto si ricomponeva (spinner, card nuove) mentre il foglio ancora scendeva e l'animazione scattava.
    var refreshAfterSheetClose by remember { mutableStateOf<(() -> Unit)?>(null) }
    var isCreatingPoll by remember { mutableStateOf(false) }
    var showPollHistory by remember { mutableStateOf(false) }
    // 0 = sondaggi interrogazioni, 1 = sondaggi a ordinamento.
    var pollsSection by rememberSaveable { mutableStateOf(0) }
    var rankingPolls by remember { mutableStateOf<List<circolareplus.data.remote.dto.RankingPollDto>>(emptyList()) }
    var rankingTotalStudents by remember { mutableStateOf(0) }
    var isRankingLoading by remember { mutableStateOf(false) }
    var rankingError by remember { mutableStateOf<String?>(null) }
    var rankingRefreshTrigger by remember { mutableStateOf(0) }
    var submittingRankingPollId by remember { mutableStateOf<String?>(null) }
    var showCreateRankingPollDialog by remember { mutableStateOf(false) }
    var isCreatingRankingPoll by remember { mutableStateOf(false) }
    var allPolls by remember { mutableStateOf<List<circolareplus.data.remote.dto.PollSummaryDto>>(emptyList()) }
    var expandedResultsPollId by remember { mutableStateOf<String?>(null) }
    var isLoadingPollResults by remember { mutableStateOf(false) }
    var pollResultsError by remember { mutableStateOf<String?>(null) }

    // Avanzamento della compilazione lato classe (quanti hanno inviato, scadenza, se è scaduto).
    // Arriva dalla stessa risposta del dettaglio, letta con un secondo DTO.
    var pollProgress by remember { mutableStateOf<circolareplus.data.remote.dto.PollProgressDto?>(null) }
    var isSubmittingPoll by remember { mutableStateOf(false) }
    var pollAssignments by remember { mutableStateOf<List<circolareplus.data.remote.dto.PollAssignmentDto>>(emptyList()) }
    // Sondaggi per cui questo studente ha già premuto "Invia le mie scelte" (solo locale, vedi
    // LocalSettingsManager.isPollSubmitted).
    var submittedPollIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    // Stato del pulsante "Aggiungi tutte le date al calendario" nello Storico sondaggi.

    /**
     * Manda una domanda all'assistente globale e appende la risposta alla conversazione.
     *
     * Tutto il lavoro sta qui e non nella schermata: la schermata mostra i messaggi e basta,
     * cosi' uscire dalla chat non annulla la domanda in corso (vedi il commento sullo stato).
     *
     * La conoscenza passata all'assistente e' fatta di due pezzi: quella gia' in memoria in
     * questa schermata (circolari con le loro analisi, calendario, bacheca, compagni), che e' la
     * stessa che l'utente vede a video, e quella caricata a parte la prima volta
     * ([AppContainer.assistantKnowledgeLoader], filtrata per ruolo).
     */
    /**
     * Archivia la conversazione in corso sul dispositivo (mai sul server: vedi
     * [circolareplus.data.local.LocalSettingsManager.listAssistantConversations]).
     *
     * Si chiama a ogni messaggio, non all'uscita dalla schermata: l'app puo' essere chiusa dal
     * sistema mentre il modello sta ancora rispondendo, e la conversazione che si perderebbe e'
     * proprio quella che serviva.
     */
    fun saveAssistantConversation() {
        if (assistantIncognito) return
        val messages = assistantMessages.toList()
        // Niente domande dell'utente = nessuna conversazione da ricordare (es. si e' aperta la
        // chat, si e' letto il benvenuto e si e' usciti).
        if (messages.none { it.author == AssistantAuthor.USER }) return
        val now = currentTimeMillis()
        val existing = assistantConversations.firstOrNull { it.id == assistantConversationId }
        AppContainer.settings.saveAssistantConversation(
            AssistantConversation(
                id = assistantConversationId,
                title = existing?.title ?: AssistantConversation.titleFrom(messages),
                createdAtMillis = existing?.createdAtMillis ?: now,
                updatedAtMillis = now,
                messages = messages,
                pinned = existing?.pinned ?: false
            )
        )
        assistantConversations = AppContainer.settings.listAssistantConversations()
    }

    /**
     * Aggiunge [message] alla conversazione [conversationId], che puo' non essere piu' quella
     * aperta: se l'utente ha iniziato una nuova chat mentre il modello rispondeva, la risposta
     * va comunque nel filo da cui e' partita la domanda, aggiornandone la copia archiviata.
     */
    fun appendAssistantMessage(conversationId: String, message: AssistantMessage) {
        if (conversationId == assistantConversationId) {
            if (assistantMessages.none { it.id == message.id }) assistantMessages += message
            saveAssistantConversation()
            return
        }
        val stored = AppContainer.settings.listAssistantConversations()
            .firstOrNull { it.id == conversationId }
            // Cancellata nel frattempo dallo storico: la risposta non ha piu' dove andare.
            ?: return
        val updatedConversation = stored.copy(
            updatedAtMillis = currentTimeMillis(),
            messages = (stored.messages + message).distinctBy { it.id }
        )
        AppContainer.settings.saveAssistantConversation(updatedConversation)
        assistantConversations = AppContainer.settings.listAssistantConversations()
        if (message.author == AssistantAuthor.ASSISTANT && !message.isError) {
            assistantFinishedToast = updatedConversation
        }
    }

    fun updateAssistantMessage(conversationId: String, messageId: String, update: (AssistantMessage) -> AssistantMessage) {
        if (conversationId == assistantConversationId) {
            val index = assistantMessages.indexOfFirst { it.id == messageId }
            if (index >= 0) {
                assistantMessages[index] = update(assistantMessages[index])
                saveAssistantConversation()
            }
        } else {
            val stored = AppContainer.settings.listAssistantConversations().firstOrNull { it.id == conversationId } ?: return
            AppContainer.settings.saveAssistantConversation(stored.copy(
                updatedAtMillis = currentTimeMillis(),
                messages = stored.messages.map { if (it.id == messageId) update(it) else it }
            ))
            assistantConversations = AppContainer.settings.listAssistantConversations()
        }
    }

    fun applyAssistantOperation(conversationId: String, messageId: String, operation: circolareplus.data.remote.dto.AcaOperationDto) {
        val status = when (operation.status) {
            "PREVIEW" -> AssistantActionStatus.AWAITING_CONFIRMATION
            "COMPLETED" -> AssistantActionStatus.COMPLETED
            "PARTIAL" -> AssistantActionStatus.PARTIAL
            "CANCELLED" -> AssistantActionStatus.CANCELLED
            "EXPIRED" -> AssistantActionStatus.EXPIRED
            "RUNNING" -> AssistantActionStatus.RUNNING
            else -> AssistantActionStatus.ERROR
        }
        val executionEvidence = operation.results.joinToString("\n") {
            "strumento=${it.tool}; eventId=${it.eventId.orEmpty()}; stato=${it.status}"
        }
        updateAssistantMessage(conversationId, messageId) { it.copy(
            actionStatus = status,
            readContext = if (executionEvidence.isBlank()) it.readContext else "ESITO VERIFICATO DAL SERVER:\n$executionEvidence"
        ) }
        if (status == AssistantActionStatus.COMPLETED || status == AssistantActionStatus.PARTIAL) {
            appendAssistantMessage(conversationId, AssistantMessage(
                id = "operation-${operation.id}", author = AssistantAuthor.ASSISTANT,
                text = operation.text, isError = status == AssistantActionStatus.PARTIAL
            ))
            calendarRefreshTrigger++
        }
    }

    fun setAssistantBackgroundTask(taskId: String, label: String) {
        assistantBackgroundTasks[taskId] = label
        publishAnalysisActivity()
    }

    fun clearAssistantBackgroundTask(taskId: String) {
        assistantBackgroundTasks.remove(taskId)
        publishAnalysisActivity()
    }

    fun stopAssistantTask(taskId: String) {
        assistantJobs.remove(taskId)?.cancel()
        pendingAssistantConversations -= taskId
        assistantAgentPhases.remove(taskId)
        assistantTraceStatus.remove(taskId)
        assistantTraceSteps.remove(taskId)
        assistantTraceReasoning.remove(taskId)
        assistantTraceEntries.remove(taskId)
        clearAssistantBackgroundTask(taskId)
    }

    fun recoverAssistantAction(messageId: String) {
        val conversationId = assistantConversationId
        val userId = currentUser?.id ?: return
        val plan = assistantMessages.firstOrNull { it.id == messageId }?.actionPlan ?: return
        val operationId = plan.operationId ?: return
        val taskId = "recover-$operationId"
        setAssistantBackgroundTask(taskId, "Verifica operazione calendario…")
        AnalysisActivity.scope.launch {
            try {
                val operation = AppContainer.acaRepository.operation(operationId)
                if (currentUser?.id == userId) applyAssistantOperation(conversationId, messageId, operation)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { appendAssistantMessage(conversationId, AssistantMessage(id = "recover-${currentTimeMillis()}", author = AssistantAuthor.ASSISTANT, text = "Stato non disponibile. Nessuna nuova azione inviata: riprova la verifica.", isError = true)) }
            finally { clearAssistantBackgroundTask(taskId) }
        }
    }

    fun cancelAssistantAction(messageId: String, conversationId: String = assistantConversationId, originalPlan: circolareplus.ai.assistant.AssistantActionPlan? = null) {
        val plan = originalPlan ?: assistantMessages.firstOrNull { it.id == messageId }?.actionPlan
        updateAssistantMessage(conversationId, messageId) { it.copy(actionStatus = AssistantActionStatus.CANCELLED, awaitingActionInput = false) }
        plan?.operationId?.let { id ->
            val taskId = "cancel-$id"
            setAssistantBackgroundTask(taskId, "Annullamento azione calendario…")
            AnalysisActivity.scope.launch {
                try { AppContainer.acaRepository.cancel(id) } catch (e: CancellationException) { throw e } catch (_: Exception) {}
                finally { clearAssistantBackgroundTask(taskId) }
            }
        }
    }

    fun confirmAssistantAction(messageId: String) {
        val conversationId = assistantConversationId
        if (conversationId in pendingAssistantConversations) return
        val userAtConfirmation = currentUser ?: return
        val plan = assistantMessages.firstOrNull { it.id == messageId }?.confirmableAction(userAtConfirmation.id) ?: return
        val operationId = plan.operationId ?: return
        val digest = plan.digest ?: return
        updateAssistantMessage(conversationId, messageId) { it.copy(actionStatus = AssistantActionStatus.RUNNING) }
        pendingAssistantConversations += conversationId
        assistantAgentPhases[conversationId] = AssistantAgentPhase.EXECUTING
        assistantTraceStatus[conversationId] = "Salvo e verifico nel calendario…"
        setAssistantBackgroundTask(conversationId, "Salvo e verifico nel calendario…")
        val job = AnalysisActivity.scope.launch {
            try {
                val result = AppContainer.acaRepository.confirm(operationId, digest)
                if (currentUser?.id == userAtConfirmation.id) applyAssistantOperation(conversationId, messageId, result)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                if (currentUser?.id == userAtConfirmation.id) {
                    updateAssistantMessage(conversationId, messageId) { it.copy(actionStatus = AssistantActionStatus.ERROR) }
                    appendAssistantMessage(conversationId, AssistantMessage(
                        id = "operation-error-${currentTimeMillis()}", author = AssistantAuthor.ASSISTANT,
                        text = "Non è arrivato un esito verificato. Usa ‘Verifica esito’ per leggere lo stato dell’operazione prima di riprovare.", isError = true
                    ))
                }
            } finally {
                if (assistantJobs[conversationId] === coroutineContext[Job]) assistantJobs.remove(conversationId)
                pendingAssistantConversations -= conversationId
                assistantAgentPhases.remove(conversationId)
                assistantTraceStatus.remove(conversationId)
                assistantTraceSteps.remove(conversationId)
                assistantTraceReasoning.remove(conversationId)
                assistantTraceEntries.remove(conversationId)
                clearAssistantBackgroundTask(conversationId)
            }
        }
        assistantJobs[conversationId] = job
    }

    fun askAssistant(question: String, screenContext:String="") {
        val trimmed = question.trim()
        if (!circolareplus.ai.AcaPolicyState.preferences.aiEnabled || "CHAT" !in circolareplus.ai.AcaPolicyState.preferences.services) {
            acaOverlay=false; isInSettingsScreen = true; isInAiSettings = true; return
        }
        if (trimmed.isEmpty() || assistantConversationId in pendingAssistantConversations) return

        // La conversazione a cui appartiene questa domanda, fissata adesso: quando la risposta
        // arriva `assistantConversationId` potrebbe essere cambiato.
        val conversationId = assistantConversationId
        val requestedMode = assistantMode
        val userAtRequest = currentUser
        val history = assistantMessages.toList()
        val filesForTurn = assistantAttachments[conversationId].orEmpty()
        val sourceFiles = (history.flatMap{it.attachedFiles}+filesForTurn).distinctBy{it.localId}.takeLast(5)

        val correctingDates = requestedMode == AssistantMode.GENERAL &&
            circolareplus.ai.assistant.AssistantActionIntent.correctsMissingDates(trimmed, history)
        if (correctingDates) {
            history.filter { it.actionStatus == AssistantActionStatus.AWAITING_CONFIRMATION }
                .forEach { cancelAssistantAction(it.id, conversationId, it.actionPlan) }
        }
        assistantMessageCounter++
        assistantMessages += AssistantMessage(
            id = "q${currentTimeMillis()}-$assistantMessageCounter",
            author = AssistantAuthor.USER,
            text = trimmed,
            attachedFiles = filesForTurn
        )
        // La cronologia che vede il modello non deve contenere la domanda appena fatta: quella
        // gli arriva a parte, come domanda corrente.
        assistantAttachments.remove(conversationId)
        pendingAssistantConversations += conversationId
        val traceBuffer = AssistantTraceBuffer()
        val requestStartedAt = currentTimeMillis()
        val initialStatus = if (requestedMode == AssistantMode.GENERAL) "Leggo il contesto…" else "Preparo la risposta…"
        traceBuffer.addStatus(initialStatus)
        assistantTraceStatus[conversationId] = initialStatus
        assistantTraceSteps[conversationId] = traceBuffer.steps
        assistantTraceReasoning[conversationId] = ""
        assistantTraceEntries[conversationId] = traceBuffer.entries
        if (requestedMode == AssistantMode.GENERAL) {
            assistantAgentPhases[conversationId] = AssistantAgentPhase.READING
        }
        setAssistantBackgroundTask(conversationId, "AILA sta elaborando la risposta…")
        saveAssistantConversation()

        fun recordStatus(status: String) {
            AnalysisActivity.scope.launch(Dispatchers.Main) {
                if (conversationId !in pendingAssistantConversations) return@launch
                traceBuffer.addStatus(status)
                assistantTraceStatus[conversationId] = status
                assistantTraceSteps[conversationId] = traceBuffer.steps
                assistantTraceEntries[conversationId] = traceBuffer.entries
                setAssistantBackgroundTask(conversationId, status)
            }
        }

        val traceSink = AssistantTraceSink(
            onStatus = ::recordStatus,
            onThoughtDelta = { delta ->
                AnalysisActivity.scope.launch(Dispatchers.Main) {
                    if (conversationId !in pendingAssistantConversations) return@launch
                    traceBuffer.appendThought(delta)
                    assistantTraceReasoning[conversationId] = traceBuffer.reasoning
                    assistantTraceEntries[conversationId] = traceBuffer.entries
                }
            },
            onThoughtReset = {
                AnalysisActivity.scope.launch(Dispatchers.Main) {
                    if (conversationId !in pendingAssistantConversations) return@launch
                    traceBuffer.resetThought()
                    assistantTraceReasoning[conversationId] = traceBuffer.reasoning
                    assistantTraceEntries[conversationId] = traceBuffer.entries
                }
            }
        )

        val job = AnalysisActivity.scope.launch {
            try {
                if (sourceFiles.isNotEmpty()) {
                    recordStatus("Leggo gli allegati (${sourceFiles.size})…")
                }
                val attachedSources = sourceFiles.mapNotNull { reference ->
                    // Previous temporary originals can expire; they must not block every later turn.
                    val entry=AppContainer.localContents.entry(reference.localId)
                    if (entry == null && filesForTurn.none { it.localId == reference.localId }) {
                        if (!correctingDates || sourceFiles.any {
                                it.localId != reference.localId && it.name == reference.name &&
                                    AppContainer.localContents.entry(it.localId) != null
                            }) return@mapNotNull null
                        error("Riallega ${reference.name} per verificare tutte le date mancanti.")
                    }
                    val p=circolareplus.ai.AcaPolicyState.preferences
                    check(p.allows(reference.service)) {
                        "Il servizio per ${reference.name} è disattivato. Attivalo nelle impostazioni AI o apri una nuova chat senza allegati."
                    }
                    checkNotNull(entry) { "L’allegato temporaneo ${reference.name} non è più disponibile. Allegalo di nuovo per continuare." }
                    val text = AppContainer.localContents.text(entry)?.takeIf { it.isNotBlank() }
                        ?: if (reference.service == "IMAGES") {
                            val photo = AppContainer.localContents.read(entry)
                            val prepared = circolareplus.ai.prepareChatAttachment(photo)
                            val preparedEntry = checkNotNull(AppContainer.localContents.entry(prepared.localId))
                            checkNotNull(AppContainer.localContents.text(preparedEntry))
                        } else error("Non è disponibile un testo leggibile per ${reference.name}. Apri il file per estrarlo o trascriverlo.")
                    AssistantAttachedSource(reference,text)
                }
                val dynamic = assistantDynamic
                    ?: run {
                        recordStatus("Carico dati di classe…")
                        AppContainer.assistantKnowledgeLoader
                            .load(currentUser?.role ?: UserRole.STUDENT)
                            .also { assistantDynamic = it }
                    }

                // La bacheca si carica solo entrando in Classe (o dalla Home se vuota): se in chat
                // si chiede delle proposte prima che sia arrivata, la si legge adesso. Senza, il
                // modello leggeva "nessuna proposta" e rispondeva che non risulta niente.
                var boardUnavailable: String? = null
                val boardProposals = proposals.ifEmpty {
                    recordStatus("Carico le proposte della bacheca…")
                    try {
                        AppContainer.proposalsRepository.listProposals().also { proposals = it }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        boardUnavailable = "${circolareplus.ai.assistant.AssistantBoard.UNAVAILABLE_LABEL}: " +
                            "non caricata (${e.message ?: e::class.simpleName})"
                        emptyList()
                    }
                }

                // Il materiale della gita: una lettura per sessione. Se fallisce (rete) la chat
                // risponde senza, e lo dice la sezione "non caricata" del contesto.
                val gitaTripId = if (assistantMode == AssistantMode.GITA_ONLY) assistantGitaTripId else null
                val gita = assistantGita?.takeIf { assistantGitaCacheTripId == gitaTripId } ?: try {
                    if (assistantMode == AssistantMode.GITA_ONLY) recordStatus("Carico il materiale della gita…")
                    AppContainer.gitaRepository.forTrip(gitaTripId).sourceDocuments().also {
                        assistantGita = it
                        assistantGitaCacheTripId = gitaTripId
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    emptyList()
                }

                if (currentUser?.id != userAtRequest?.id) return@launch
                val calendarActionRequest = circolareplus.ai.assistant.AssistantActionIntent.matches(trimmed, history)
                var calendarWarning: String? = null
                if (requestedMode == AssistantMode.GENERAL) {
                    recordStatus("Aggiorno gli eventi dal calendario…")
                    try {
                        calendarEvents = AppContainer.calendarRepository.listEvents(requireFresh = true)
                    } catch (e: CancellationException) { throw e }
                    catch (e: circolareplus.data.remote.ApiException) {
                        if (e.statusCode == 401 || e.statusCode == 403) throw e
                        calendarWarning = "Calendario non aggiornato: lettura dal server non riuscita; dati locali potenzialmente incompleti."
                    } catch (_: Exception) {
                        calendarWarning = "Calendario non aggiornato: lettura dal server non riuscita; dati locali potenzialmente incompleti."
                    }
                    if (classmates.isEmpty()) {
                        try { classmates = AppContainer.usersRepository.listStudents() }
                        catch (e: CancellationException) { throw e }
                        catch (_: Exception) { /* Missing recipients must not block read-only answers. */ }
                    }
                    if (myClassLabel == null) {
                        try { myClassLabel = AppContainer.preferencesRepository.getClassConfig().classLabel }
                        catch (e: CancellationException) { throw e }
                        catch (_: Exception) { /* Unknown class: no timetable is assumed. */ }
                    }
                }
                // Mutations require a verified current snapshot; stale data may only support read answers.
                if (calendarActionRequest && calendarWarning != null) error(calendarWarning)
                val reply = withContext(traceSink) {
                    AppContainer.newAssistant().ask(
                        question = trimmed,
                        history = history,
                        mode = requestedMode,
                        onAgentPhase = { assistantAgentPhases[conversationId] = it },
                        knowledge = AssistantKnowledge(
                            todayIso = circolareplus.util.today().toIso(),
                            user = userAtRequest,
                            profile = currentProfile,
                            classLessonHours = circolareplus.data.ClassSchedule.lessonHours,
                            classLabel = myClassLabel,
                            calendarWarning = calendarWarning,
                            classmates = classmates,
                            circulars = circulars,
                            classifications = classifications.toMap(),
                            calendarEvents = calendarEvents,
                            proposals = boardProposals,
                            dynamic = boardUnavailable?.let { dynamic.copy(unavailable = dynamic.unavailable + it) } ?: dynamic,
                            gita = gita,
                            attachedSources = attachedSources,
                            screenContext = screenContext
                        )
                    )
                }

                if (currentUser?.id != userAtRequest?.id) return@launch

                val verifiedPlan = reply.actionPlan?.let { proposed ->
                    check(calendarWarning == null) { "Calendario non aggiornato: riprova prima di preparare modifiche." }
                    recordStatus("Verifico l'anteprima delle azioni sul server…")
                    val operation = AppContainer.acaRepository.preview(proposed)
                    operation.plan.copy(operationId = operation.id, digest = operation.digest, expiresAt = operation.expiresAt)
                }
                if (verifiedPlan != null) {
                    history.filter { it.actionStatus == AssistantActionStatus.AWAITING_CONFIRMATION }
                        .forEach { cancelAssistantAction(it.id, conversationId, it.actionPlan) }
                }
                val (savedEntries, savedReasoning) = withContext(Dispatchers.Main) {
                    val entries = reply.reasoningSteps.ifEmpty { traceBuffer.entries }
                    val summary = reply.reasoningSummary.ifBlank { traceBuffer.buildSummary() }
                    entries to summary
                }
                val elapsedSeconds = ((currentTimeMillis() - requestStartedAt) / 1000L).toInt().takeIf { it > 0 }
                assistantAgentPhases.remove(conversationId)
                delay(140)
                assistantMessageCounter++
                appendAssistantMessage(
                    conversationId,
                    AssistantMessage(
                        id = "a${currentTimeMillis()}-$assistantMessageCounter",
                        author = AssistantAuthor.ASSISTANT,
                        text = reply.text,
                        sources = reply.sources,
                        isError = reply.isError,
                        modelLabel = reply.modelLabel,
                        actionPlan = verifiedPlan,
                        actionStatus = if (verifiedPlan != null) AssistantActionStatus.AWAITING_CONFIRMATION else null,
                        awaitingActionInput = reply.awaitingActionInput,
                        readContext = circolareplus.ai.assistant.AssistantReadTools.boundedEvidence(reply.readContext),
                        reasoningSummary = savedReasoning,
                        reasoningSeconds = elapsedSeconds,
                        reasoningSteps = savedEntries
                    )
                )
                AnalysisActivity.notifyAssistantFinished(
                    conversationId = conversationId,
                    title = if (reply.isError) "AILA non è riuscito a rispondere" else "AILA ha risposto",
                    preview = reply.text.replace('\n', ' ').trim().take(180),
                    isError = reply.isError
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val messageText = "${e::class.simpleName}: ${e.message ?: "nessun dettaglio"}"
                assistantMessageCounter++
                appendAssistantMessage(
                    conversationId,
                    AssistantMessage(
                        id = "e${currentTimeMillis()}-$assistantMessageCounter",
                        author = AssistantAuthor.ASSISTANT,
                        text = messageText,
                        isError = true
                    )
                )
                AnalysisActivity.notifyAssistantFinished(
                    conversationId = conversationId,
                    title = "AILA non è riuscito a rispondere",
                    preview = messageText.take(180),
                    isError = true
                )
            } finally {
                if (assistantJobs[conversationId] === coroutineContext[Job]) assistantJobs.remove(conversationId)
                pendingAssistantConversations -= conversationId
                assistantAgentPhases.remove(conversationId)
                assistantTraceStatus.remove(conversationId)
                assistantTraceSteps.remove(conversationId)
                assistantTraceReasoning.remove(conversationId)
                assistantTraceEntries.remove(conversationId)
                clearAssistantBackgroundTask(conversationId)
            }
        }
        assistantJobs[conversationId] = job
    }

    fun reloadCalendar() { calendarRefreshTrigger++; briefRefreshTrigger++ }
    fun reloadProposals() { proposalsRefreshTrigger++ }

    // Destinazione comune per una notifica (categoria di NotificationKind, o
    // NOTIFICATION_CATEGORY_SEATMAP_PREFERENCES): usata sia dal tocco sulla campanella in-app
    // sia — tramite PendingDeepLink più sotto — dal tocco su una notifica di sistema (push),
    // così le due strade portano esattamente nello stesso posto invece di duplicare la logica.
    fun navigateForNotificationCategory(category: String) {
        isInNotificationsScreen = false
        isInSearchScreen = false
        isInAssistantScreen = false
        isInSettingsScreen = false
        isInPrivacySettingsScreen = false
        isInBackgroundDebugScreen = false
        isInClassRosterScreen = false
        isInProfileScreen = false
        isInBureaucracy = false
        isInGitaScreen = false
        when (category) {
            NotificationKind.CIRCULARS.key -> {
                classSection = ClassSection.CIRCULARS
                selectedTab = MainTab.CLASS
            }
            NotificationKind.FORUM.key -> {
                val targetThread = circolareplus.ui.PendingDeepLink.forumThreadId
                initialForumThread = targetThread
                circolareplus.ui.PendingDeepLink.forumThreadId = null
                classSection = ClassSection.PERE
                selectedTab = MainTab.CLASS
                if (targetThread != null) isInForum = true
            }
            NotificationKind.BOARD.key -> {
                classSection = ClassSection.BOARD
                selectedTab = MainTab.CLASS
            }
            NOTIFICATION_CATEGORY_SEATMAP_PREFERENCES, NotificationKind.SEATMAP.key -> {
                selectedTab = MainTab.SEATMAP
                seatMapMode = "MAP"
            }
            NotificationKind.POLLS.key -> {
                pollsSection = 0
                selectedTab = MainTab.POLLS
            }
            NOTIFICATION_CATEGORY_RANKING_POLLS -> {
                pollsSection = 1
                selectedTab = MainTab.POLLS
            }
            NotificationKind.CALENDAR.key -> {
                selectedTab = MainTab.CALENDAR
            }
            NotificationKind.BUREAUCRACY.key -> { initialPracticeId = null; isInBureaucracy = true }
            NotificationKind.TRIP.key -> { isInGitaScreen = true }
            NOTIFICATION_CATEGORY_PROFILE -> {
                isInProfileScreen = true
            }
            "assistant" -> {
                isInAssistantScreen = true
            }
            // Categoria sconosciuta/vuota (es. push generica senza tipo): nessuna destinazione
            // certa, si resta dove si è.
            else -> {}
        }
    }

    // Notifica di sistema toccata (push, non campanella in-app): PendingDeepLink viene scritta
    // dal codice nativo di piattaforma (Android: MainActivity; iOS: AppDelegate) sia all'avvio a
    // freddo sia ad app già in esecuzione in background. snapshotFlow, non un semplice
    // LaunchedEffect(valore), perché deve reagire anche quando il valore cambia mentre questa
    // composable è già attiva (app riportata in primo piano dal tocco), non solo alla prima
    // composizione.
    LaunchedEffect(Unit) {
        androidx.compose.runtime.snapshotFlow { circolareplus.ui.PendingDeepLink.category }
            .collect { category ->
                if (category != null) {
                    navigateForNotificationCategory(category)
                    circolareplus.ui.PendingDeepLink.category = null
                }
            }
    }

    LaunchedEffect(selectedTab, calendarRefreshTrigger) {
        // Carica il calendario solo se:
        // 1. È stato chiesto un refresh nuovo (calendarRefreshTrigger cambiato da quello già servito)
        // 2. Non abbiamo ancora dati e siamo in Calendario o in Home
        // Prima bastava `calendarRefreshTrigger > 0`: dopo il primo refresh, ogni ingresso nella tab
        // ricaricava tutto coprendo la griglia con lo spinner, da qui il "ritardo" nel comparire.
        val refreshRequested = calendarRefreshTrigger != handledCalendarRefresh
        val shouldLoadCalendar = (refreshRequested && (selectedTab == MainTab.CALENDAR || selectedTab == MainTab.HOME)) ||
            (calendarEvents.isEmpty() && !isCalendarLoading && (selectedTab == MainTab.CALENDAR || selectedTab == MainTab.HOME))
        if (shouldLoadCalendar) {
            handledCalendarRefresh = calendarRefreshTrigger
            // Lo spinner a tutto schermo solo al primo caricamento: con dati già presenti il
            // ricaricamento avviene in silenzio e la griglia resta visibile.
            val showSpinner = calendarEvents.isEmpty()
            if (showSpinner) isCalendarLoading = true
            calendarError = null
            try {
                calendarEvents = StartupPrefetch.take<List<CalendarEvent>>("calendar")
                    ?: AppContainer.calendarRepository.listEvents()
                calendarLoadedOnce = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (showSpinner) calendarError = "Impossibile caricare il calendario. Controlla la connessione."
            } finally {
                if (showSpinner) isCalendarLoading = false
            }
        }
        // Anche qui, non solo alla tab Mappa Posti: il dettaglio di un evento con destinatari
        // specifici deve poter mostrare i loro nomi anche se il rappresentante non ha ancora
        // aperto la Mappa Posti in questa sessione.
        if (selectedTab == MainTab.CALENDAR && classmates.isEmpty() && !isClassmatesLoading) {
            isClassmatesLoading = true
            try {
                classmates = StartupPrefetch.take<List<User>>("students")
                    ?: AppContainer.usersRepository.listStudents()
            } catch (e: Exception) {
                // Non bloccante: il calendario resta usabile, i nomi dei destinatari specifici
                // ripiegano su un placeholder finché il caricamento non riesce.
            } finally {
                isClassmatesLoading = false
            }
        }
    }

    LaunchedEffect(selectedTab, circularsRefreshTrigger) {
        if ((selectedTab == MainTab.CLASS || selectedTab == MainTab.HOME) && circulars.isEmpty() && !isCircularsLoading) {
            isCircularsLoading = true
            circularsError = null
            try {
                circulars = AppContainer.circularsRepository.listAllCirculars()
                circularsLoadedOnce = true
                noteNovelties(freshCirculars = circulars)
                // Nota: la classificazione AI (client-side, con la chiave personale dello
                // studente) richiede il testo estratto dal PDF della circolare. L'estrazione
                // testo PDF multipiattaforma è un modulo separato non ancora implementato:
                // finché non è pronto, le circolari restano visibili come "Da classificare"
                // invece di mostrare un'etichetta finta.
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                circularsError = "Impossibile caricare le circolari. Controlla la connessione."
            } finally {
                isCircularsLoading = false
            }
        }
    }

    LaunchedEffect(selectedTab, proposalsRefreshTrigger) {
        val shouldLoadProposals = selectedTab == MainTab.CLASS ||
            (selectedTab == MainTab.HOME && proposals.isEmpty() && !isProposalsLoading)
        if (shouldLoadProposals) {
            // Spinner solo alla prima lettura: le ricariche silenziose non devono far ricomporre l'intera shell.
            if (!proposalsLoadedOnce) isProposalsLoading = true
            proposalsError = null
            try {
                // Le due richieste sono indipendenti, e prima partivano in sequenza: il tempo di
                // rete di listUnlockRequests() si sommava a quello di listProposals() invece di
                // sovrapporsi, rallentando l'ingresso in bacheca di un'attesa che non serviva.
                coroutineScope {
                    val proposalsDeferred = async {
                        StartupPrefetch.take<List<Proposal>>("proposals")
                            ?: AppContainer.proposalsRepository.listProposals()
                    }
                    // Un errore qui non deve far sparire la bacheca: le richieste sono un di più. Lo
                    // chiedono tutti, perché è la risposta a dire se si è la Guardia della classe.
                    val unlockDeferred = async {
                        try {
                            AppContainer.proposalsRepository.listUnlockRequests()
                        } catch (e: Exception) {
                            null
                        }
                    }
                    proposals = proposalsDeferred.await()
                    proposalsLoadedOnce = true
                    noteNovelties(freshProposals = proposals)
                    val state = unlockDeferred.await()
                    if (state != null) {
                        isSecurityGuard = state.canSign && !isRepresentative
                        unlockRequests = state.requests
                    } else {
                        unlockRequests = emptyList()
                    }
                }
            } catch (e: Exception) {
                // Cambiando tab a caricamento in corso l'effetto viene annullato: non e' un errore
                // di rete, e scriverlo qui sporcherebbe lo stato del caricamento che riparte.
                if (e is CancellationException) throw e
                proposalsError = "Impossibile caricare la bacheca. Controlla la connessione."
            } finally {
                isProposalsLoading = false
            }
        }
    }

    // Le tre letture della Mappa Posti (compagni, mappa attuale, finestra preferenze) partono
    // insieme invece che una dopo l'altra: erano tre giri di rete in fila dietro lo spinner a
    // piena schermata, il secondo abbondante che si vedeva entrando nella tab.
    suspend fun loadSeatMapData(reportErrors: Boolean = true): Unit = coroutineScope {
        val classmatesDeferred = if (classmates.isEmpty()) {
            async {
                runCatching {
                    StartupPrefetch.take<List<User>>("students") ?: AppContainer.usersRepository.listStudents()
                }
            }
        } else {
            null
        }
        val mapDeferred = async { runCatching { AppContainer.seatMapRepository.getCurrentSeatMap() ?: emptyList() } }
        val configDeferred = async { runCatching { AppContainer.preferencesRepository.getConfig() } }
        // I fantocci servono a tutti (si leggono i loro nomi nella mappa pubblicata), non solo
        // al Rappresentante: l'informazione mancante non blocca la mappa, quindi gli errori
        // restano silenziosi.
        val dummiesDeferred = async { runCatching { AppContainer.seatMapRepository.listDummies() } }

        classmatesDeferred?.await()?.let { result ->
            result.onSuccess { classmates = it }
                .onFailure {
                    if (it is CancellationException) throw it
                    if (reportErrors) seatMapError = "Impossibile caricare l'elenco dei compagni."
                }
        }
        val map = mapDeferred.await()
        val config = configDeferred.await()
        dummiesDeferred.await().getOrNull()?.let { seatMapDummies = it }
        map.exceptionOrNull()?.let { if (it is CancellationException) throw it }
        config.exceptionOrNull()?.let { if (it is CancellationException) throw it }
        val freshMap = map.getOrNull()
        val freshConfig = config.getOrNull()
        if (reportErrors && (freshMap == null || freshConfig == null)) {
            seatMapError = "Impossibile caricare la mappa posti attuale."
        }
        if (freshMap != null) seatMapAssignments = freshMap
        if (freshConfig != null) isPreferencesOpen = freshConfig.preferencesOpen
        if (freshMap != null && freshConfig != null) {
            seatMapLoadedOnce = true
            noteNovelties(freshSeatMap = freshMap, freshPreferencesOpen = freshConfig.preferencesOpen)
        }
    }

    // Ingresso nella tab Mappa Posti: carica compagni, mappa attuale e stato finestra preferenze.
    // Prima era un flusso aperto solo dalla Home (isInSeatMapScreen); ora è una tab vera e
    // propria della bottom bar, quindi si aggancia direttamente al cambio di selectedTab.
    LaunchedEffect(selectedTab, seatMapRefreshTrigger) {
        if (selectedTab == MainTab.SEATMAP) {
            seatMapError = null
            // Lo spinner a piena schermata solo la prima volta in assoluto: dopo, la mappa gia'
            // in memoria resta a schermo e si aggiorna sotto. Prima valeva "mappa vuota", quindi
            // senza una mappa pubblicata lo spinner tornava a ogni ingresso nella tab.
            val showSpinner = !seatMapLoadedOnce
            if (showSpinner) isSeatMapLoading = true
            try {
                loadSeatMapData()
                if (!isPreferencesOpen) seatMapMode = "MAP"
            } finally {
                if (showSpinner) isSeatMapLoading = false
            }
        } else {
            seatMapMode = "MAP"
        }
    }

    // La mappa si legge anche in anticipo, pochi secondi dopo l'ingresso nell'app: cosi' la prima
    // apertura della tab la trova gia' pronta invece di aspettare la rete.
    LaunchedEffect(user.id) {
        delay(600L)
        if (!seatMapLoadedOnce) {
            try {
                loadSeatMapData(reportErrors = false)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Si riprova entrando nella tab.
            }
        }
    }

    // Avanzamento della votazione: finche' la finestra e' aperta e si e' sulla Mappa Posti si
    // rilegge ogni 20 secondi, cosi' il Rappresentante vede salire il conteggio senza dover
    // uscire e rientrare. Fuori dalla tab (o a finestra chiusa) il ciclo si ferma da solo.
    LaunchedEffect(selectedTab, isPreferencesOpen, seatMapMode) {
        if (selectedTab != MainTab.SEATMAP) return@LaunchedEffect
        if (!isPreferencesOpen && !isRepresentative) return@LaunchedEffect
        while (true) {
            circolareplus.platform.awaitForeground()
            try {
                preferencesProgress = AppContainer.preferencesRepository.progress()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Informazione accessoria: se non arriva, la mappa funziona lo stesso.
            }
            if (!isPreferencesOpen) break
            kotlinx.coroutines.delay(20_000L)
        }
    }

    // Ingresso nella votazione preferenze: precarica i voti già espressi dallo studente.
    LaunchedEffect(seatMapMode) {
        if (seatMapMode == "VOTE_PREFERENCES") {
            try {
                val myVotes = AppContainer.preferencesRepository.myVotes()
                socialVotes.clear()
                myVotes.votes.forEach { v ->
                    socialVotes[v.toStudentId] = SocialPreferenceScore.fromValue(v.score)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                seatMapActionError = "Impossibile caricare i tuoi voti precedenti."
            }
        }
    }

    // Apertura del dettaglio di una circolare non ancora classificata: la classifica subito
    // (con priorità sul ciclo in background qui sotto, che nel frattempo potrebbe già essere al
    // lavoro su di lei — classifyCircularIfNeeded evita il doppio lavoro).
    LaunchedEffect(selectedCircularForDetail ?: paneCircular) {
        val circular = selectedCircularForDetail ?: paneCircular
        if (circular != null && !classifications.containsKey(circular.number)) {
            // Fuori dallo scope di questo effetto: l'effetto viene cancellato appena si esce dal
            // dettaglio, e con lui l'analisi (minuti di lavoro sul telefono buttati). Cosi'
            // prosegue, e la lista mostra "Analisi in corso".
            // Fermata a mano: riparte solo col tasto "Analizza", non riaprendo la circolare.
            if (circular.number !in stoppedByUser && circular.number !in awaitingServer) {
                launchClassification(circular)
            }
        }
    }

    val openCircularNumber = (selectedCircularForDetail ?: paneCircular)?.number
    LaunchedEffect(user.id, openCircularNumber) {
        val number = openCircularNumber ?: return@LaunchedEffect
        val item = briefItems.firstOrNull {
            it.kind == circolareplus.data.remote.dto.AilaBriefKind.CIRCULAR && it.sourceId == number.toString()
        }
        try {
            AppContainer.acaRepository.markBriefCircularSeen(number)
        } catch (e: CancellationException) {
            throw e
        } catch (e: circolareplus.data.remote.ApiException) {
            // Le beta possono usare il Worker stabile durante il passaggio al nuovo endpoint.
            if (e.statusCode != 404 || item == null) return@LaunchedEffect
            try {
                AppContainer.acaRepository.dismissBrief(item, seen = true)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                return@LaunchedEffect
            }
        } catch (_: Exception) {
            return@LaunchedEffect
        }
        if (currentUser?.id == user.id) {
            briefItems = briefItems.filterNot { it.kind == circolareplus.data.remote.dto.AilaBriefKind.CIRCULAR && it.sourceId == number.toString() }
            briefRefreshTrigger++
        }
    }

    // Il dettaglio di una circolare deve sapere cosa c'e' gia' in calendario, altrimenti propone
    // come "da aggiungere" scadenze che ci sono gia' (evento doppio). Il calendario si caricava
    // solo aprendo la sua tab, e dopo un'aggiunta non si ricaricava se si era altrove: si rilegge
    // ad ogni apertura del dettaglio e ad ogni aggiunta (calendarRefreshTrigger).
    LaunchedEffect((selectedCircularForDetail ?: paneCircular)?.number, calendarRefreshTrigger) {
        if (selectedCircularForDetail != null || paneCircular != null) {
            try {
                calendarEvents = AppContainer.calendarRepository.listEvents()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Senza rete resta l'elenco che c'e': al peggio il tasto compare.
            }
        }
    }

    // I riassunti gia' pronte sul server (fatti da altri, da un altro telefono o dal server
    // stesso con Gemini) si scaricano tutti insieme con una sola richiesta, e poi solo quelli
    // cambiati dall'ultima volta. Prima si chiedeva circolare per circolare una volta sola:
    // chi era dentro l'app non vedeva il riassunto appena fatto da un compagno e continuava ad
    // analizzare il suo finche' non riapriva l'app. Ogni 60 secondi, ogni 15 mentre un'analisi
    // e' in corso su questo telefono (un riassunto arrivato la ferma, vedi adoptServerAnalysis).
    var serverAnalysesCursor by remember { mutableStateOf<String?>(null) }
    suspend fun syncServerAnalyses() {
        val sync = try {
            AppContainer.circularsRepository.getAnalysesSince(serverAnalysesCursor)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return // Rete assente o server vecchio senza questa rotta: si riprova al giro dopo.
        }
        serverAnalysesCursor = sync.cursor
        serverSyncInfo = sync.copy(analyses = emptyList())
        if (sync.analyses.isNotEmpty()) {
            // Applica tutto in memoria e persiste su disco in una singola scrittura off-Main
            // (prima si leggeva/decodificava/riordinava/riscriveva il JSON di 100 analisi per ogni elemento).
            val toPersist = mutableListOf<CircularAiClassification>()
            for (incoming in sync.analyses) {
                val number = incoming.circularNumber
                val current = classifications[number]
                if (current != null && current.tier > incoming.tier) continue
                if (current != incoming) {
                    classifications[number] = incoming
                    toPersist += incoming
                }
                awaitingServer -= number
                val runningTier = inFlightTier[number]
                if (runningTier != null && incoming.tier >= runningTier) {
                    analysisJobs[number]?.cancel()
                }
            }
            if (toPersist.isNotEmpty()) {
                withContext(Dispatchers.Default) {
                    AppContainer.settings.mergeClassifications(toPersist)
                }
            }
        }
        // Se il server ha smesso di provarci (o non ha piu' la chiave), le circolari lunghe in
        // attesa tornano all'AI del telefono: si possono analizzare col tasto "Analizza".
        val now = currentTimeMillis()
        val noLongerAwaited = awaitingServer.filter {
            !sync.serverWillSummarize(it) ||
                now - (awaitingServerSince[it] ?: now) >= SERVER_WAIT_MILLIS
        }
        if (noLongerAwaited.isNotEmpty()) awaitingServer.removeAll(noLongerAwaited)
    }
    LaunchedEffect(user.id) {
        // Giri da 15 secondi: la lettura vera parte ogni 4 giri, o a ogni giro se c'e'
        // un'analisi in corso (anche iniziata a meta' di un'attesa lunga).
        var ticksSinceSync = Int.MAX_VALUE
        while (isActive) {
            circolareplus.platform.awaitForeground()
            if (ticksSinceSync >= 4 || inFlightClassification.isNotEmpty()) {
                syncServerAnalyses()
                ticksSinceSync = 0
            }
            delay(15_000L)
            ticksSinceSync++
        }
    }
    LaunchedEffect(user.id) {
        circolareplus.push.DataRefreshEvents.requests.collect { syncServerAnalyses() }
    }
    // Il tasto Stop della notifica di Android.
    LaunchedEffect(user.id) {
        AnalysisActivity.stopRequests.collect { number -> stopClassification(number) }
    }
    LaunchedEffect(user.id) {
        AnalysisActivity.assistantStopRequests.collect { taskId -> stopAssistantTask(taskId) }
    }
    // Ore di lezione della classe (5 o 6): il calendario offre solo quelle.
    LaunchedEffect(user.id) {
        circolareplus.data.ClassSchedule.refresh()
        myClassLabel = try { AppContainer.preferencesRepository.getClassConfig().classLabel }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { null }
    }

    // Mentre si è dentro l'app, continua a classificare in background le circolari rimaste
    // indietro (quelle che l'anticipo durante il caricamento non ha fatto in tempo a coprire):
    // così, quando l'utente arriva ad aprirle, sono già pronte invece di dover aspettare lì per
    // lì. Una alla volta (non in parallelo) per non consumare la quota della chiave AI personale
    // più in fretta del necessario, con una pausa breve tra un tentativo e l'altro.
    LaunchedEffect(Unit) {
        // Quante volte di fila, in questo ciclo, il provider cloud ha fallito ed e' scattata
        // l'escalation al modello locale: e' quello che scalda il telefono anche con il
        // provider cloud selezionato (vedi il commento su ChainedAiClassifier.escalateToSecondary).
        // Oltre la soglia si smette di scaricare il lavoro sul locale per il resto del ciclo: le
        // circolari restanti prendono il fallback euristico, istantaneo, e l'utente puo' sempre
        // forzare l'analisi completa aprendo la singola circolare e premendo "Rianalizza".
        var consecutiveLocalFallbacks = 0
        while (isActive) {
            // Su iOS l'analisi prosegue con l'app in background (beginBackgroundTask): non si ferma.
            if (!circolareplus.platform.isIos()) circolareplus.platform.awaitForeground()
            val next = circulars.sortedByDescending { it.number }
                .firstOrNull {
                    it.number !in classifications && it.number !in inFlightClassification &&
                        it.number !in stoppedByUser
                }
            // Con l'AI locale questo ciclo non gira affatto, e non e' una prudenza: e' la
            // ragione principale per cui aprire una circolare sembrava non finire mai. Il motore
            // e' uno solo e le richieste sono in coda su un mutex, quindi la circolare appena
            // aperta finiva **dietro** a quella che il ciclo aveva gia' cominciato in sottofondo,
            // e doveva aspettare che quella finisse prima ancora di iniziare. Con una
            // generazione da decine di secondi, l'attesa vista dall'utente raddoppiava o peggio.
            //
            // In rete l'anticipo ha senso — un secondo a circolare, e trovarle gia' pronte e'
            // meglio. Sul telefono no: si classifica quello che si apre, quando lo si apre.
            if (!AppContainer.settings.cachedAiPreferences.let { it.aiEnabled && "CIRCULARS" in it.services } || AppContainer.isUsingLocalAiFirst()) {
                delay(3000L)
            } else if (next != null) {
                // Come Job a parte e non chiamata diretta: cosi' anche questa si ferma col tasto Stop.
                launchClassification(
                    next,
                    allowLocalFallback = consecutiveLocalFallbacks < 2
                ).join()
                val usedLocal = classifications[next.number]?.modelLabel?.startsWith("AI locale") == true
                consecutiveLocalFallbacks = if (usedLocal) consecutiveLocalFallbacks + 1 else 0
                // Sul web download, base64 e JSON di ogni circolare girano sullo stesso thread che
                // disegna: una dopo l'altra senza pausa tenevano la UI occupata per minuti dopo
                // l'avvio. Una pausa fra l'una e l'altra lascia passare i fotogrammi e i tocchi.
                if (AppTheme.liteEffects) delay(2500L)
            } else {
                delay(3000L)
            }
        }
    }

    // Circolari: rilettura dinamica dell'elenco.
    //
    // Prima l'elenco si caricava una volta sola (quando era vuoto) e una circolare nuova, anche
    // con la notifica gia' arrivata, restava invisibile finche' non si usciva e rientrava.
    // Ora si rilegge ogni minuto, subito quando arriva un push o l'app torna in primo piano
    // (DataRefreshEvents), e si aggiorna quello che si vede solo se e' davvero cambiato. La lista
    // usa il numero come chiave, quindi le voci gia' a schermo non saltano.
    suspend fun refreshCirculars() {
        if (isCircularsLoading) return
        try {
            val fresh = AppContainer.circularsRepository.listAllCirculars()
            if (fresh != circulars) circulars = fresh
            noteNovelties(freshCirculars = fresh)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Rete assente: si riprova al giro dopo.
        }
    }
    LaunchedEffect(user.id) {
        while (isActive) {
            delay(60_000L)
            circolareplus.platform.awaitForeground()
            refreshCirculars()
        }
    }
    LaunchedEffect(user.id) {
        circolareplus.push.DataRefreshEvents.requests.collect { refreshCirculars() }
    }

    // Controllo periodico delle novità mentre l'app è aperta.
    //
    // Senza, una novità si scopriva solo entrando nella sua sezione: la campanella restava vuota
    // per tutto il tempo in cui si stava, per dire, sul calendario. Il push FCM coprirebbe il
    // caso, ma vale solo quando il server manda davvero un messaggio e non è configurato finché
    // non esiste il progetto Firebase.
    //
    // Circolari escluse (le gestisce il rinfresco dinamico qui sopra). Le altre liste non si
    // aggiornano a schermo: questo giro si limita a rilevare e a scrivere in
    // campanella. Sovrascrivere quello che l'utente sta guardando mentre lo guarda è il tipo di
    // cosa che fa "saltare" una lista sotto il dito.
    LaunchedEffect(user.id) {
        while (isActive) {
            delay(5 * 60 * 1000L)
            circolareplus.platform.awaitForeground()
            try {
                noteNovelties(freshProposals = AppContainer.proposalsRepository.listProposals())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Idem.
            }
            try {
                noteNovelties(
                    freshSeatMap = AppContainer.seatMapRepository.getCurrentSeatMap(),
                    freshPreferencesOpen = AppContainer.preferencesRepository.getConfig().preferencesOpen
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Idem.
            }
        }
    }

    LaunchedEffect(isInPollsScreen, pollsRefreshTrigger, briefPollId) {
        if (isInPollsScreen) {
            if (!pollsLoadedOnce) isPollLoading = true
            pollError = null
            try {
                val polls = StartupPrefetch.take<List<circolareplus.data.remote.dto.PollSummaryDto>>("polls")
                    ?: AppContainer.pollsRepository.listPolls()
                allPolls = polls

                // Notifica per nuovo sondaggio pubblicato
                val publishedPolls = polls.filter { it.isPublished }
                val openPolls = publishedPolls.filterNot { it.isCalculated }
                if (publishedPolls.isNotEmpty()) {
                    val newest = publishedPolls.maxOf { it.createdAt }
                    val lastSeen = AppContainer.settings.lastSeenPollCreatedAt
                    if (lastSeen.isBlank()) {
                        AppContainer.settings.lastSeenPollCreatedAt = newest
                    } else {
                        val newPolls = publishedPolls.filter { it.createdAt > lastSeen }
                        if (newPolls.isNotEmpty()) {
                            newPolls.forEach { poll ->
                                if (AppContainer.settings.isNotificationKindEnabled(NotificationKind.POLLS.key)) {
                                    AppContainer.settings.addNotification("Nuovo sondaggio: ${poll.subject}", "Apertura prenotazioni", NotificationKind.POLLS.key)
                                }
                            }
                            AppContainer.settings.lastSeenPollCreatedAt = newest
                            notificationLog = AppContainer.settings.listNotifications()
                        }
                    }
                }

                val target = openPolls.firstOrNull { it.id == briefPollId } ?: openPolls.firstOrNull() ?: polls.firstOrNull { !it.isCalculated }
                if (target != null) {
                    val loaded = AppContainer.pollsRepository.getPollWithProgress(target.id)
                    currentPoll = loaded.detail
                    pollProgress = loaded.progress
                    AppContainer.settings.setPollSubmitted(target.id, loaded.progress.hasSubmitted)
                } else {
                    currentPoll = null
                    pollProgress = null
                }
                val savedSubmitted = AppContainer.settings.getSubmittedPollIds()
                submittedPollIds = polls.map { it.id }.filterTo(mutableSetOf()) { it in savedSubmitted }
                pollsLoadedOnce = true
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                pollError = "Impossibile caricare i sondaggi. Controlla la connessione."
            } finally {
                isPollLoading = false
            }
        }
    }

    // Push e rientro in primo piano aggiornano subito tramite DataRefreshEvents; il polling di
    // sicurezza gira ogni 10-12s solo sulla sezione effettivamente aperta (prima girava ogni 3s
    // su tutte le sezioni insieme, causando micro-freeze continui su dispositivi di fascia media).
    val livePollIntervalMs = if (AppTheme.liteEffects) 12_000L else 10_000L
    LaunchedEffect(isInPollsScreen, pollsSection, user.id) {
        if (!isInPollsScreen) return@LaunchedEffect
        while (isActive) {
            delay(livePollIntervalMs)
            circolareplus.platform.awaitForeground()
            if (pollsSection == 1) {
                rankingRefreshTrigger++
                continue
            }
            try {
                val polls = AppContainer.pollsRepository.listPolls()
                val target = polls.firstOrNull { it.id == briefPollId && it.isPublished && !it.isCalculated }
                    ?: polls.filter { it.isPublished }.firstOrNull { !it.isCalculated }
                    ?: polls.firstOrNull { !it.isCalculated }
                if (target?.id != currentPoll?.id) {
                    pollsRefreshTrigger++
                } else {
                    allPolls = polls
                    if (target != null) {
                        val loaded = AppContainer.pollsRepository.getPollWithProgress(target.id)
                        pollProgress = loaded.progress
                        val shape = { slots: List<circolareplus.data.remote.dto.PollSlotDto> ->
                            slots.map { Triple(it.id, it.slotDate, it.capacity) }
                        }
                        val local = currentPoll
                        if (local != null && shape(local.slots) != shape(loaded.detail.slots)) {
                            currentPoll = loaded.detail
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Rete assente: si riprova al giro dopo, senza mostrare errori per una lettura in sottofondo.
            }
        }
    }
    LaunchedEffect(selectedTab, classSection, user.id) {
        if (selectedTab != MainTab.CLASS || classSection != ClassSection.BOARD) return@LaunchedEffect
        while (isActive) {
            delay(livePollIntervalMs)
            circolareplus.platform.awaitForeground()
            proposalsRefreshTrigger++
        }
    }
    LaunchedEffect(user.id) {
        circolareplus.push.DataRefreshEvents.requests.collect {
            if (selectedTab == MainTab.POLLS) {
                pollsRefreshTrigger++
                rankingRefreshTrigger++
            }
            if (selectedTab == MainTab.CLASS) proposalsRefreshTrigger++
        }
    }

    LaunchedEffect(isInPollsScreen, rankingRefreshTrigger) {
        if (isInPollsScreen) {
            isRankingLoading = !rankingLoadedOnce
            rankingError = null
            try {
                val response = StartupPrefetch.take<circolareplus.data.remote.dto.RankingPollsListResponseDto>("rankingPolls")
                    ?: AppContainer.rankingPollsRepository.listPolls()
                rankingPolls = response.polls
                rankingTotalStudents = response.totalStudents
                rankingLoadedOnce = true
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                rankingError = "Impossibile caricare i sondaggi. Controlla la connessione."
            } finally {
                isRankingLoading = false
            }
        }
    }

    LaunchedEffect(expandedResultsPollId) {
        val pollId = expandedResultsPollId
        if (pollId != null) {
            isLoadingPollResults = true
            pollResultsError = null
            try {
                pollAssignments = AppContainer.pollsRepository.getAssignments(pollId).assignments
            } catch (e: Exception) {
                pollResultsError = "Impossibile calcolare i risultati: ${e.message}"
            } finally {
                isLoadingPollResults = false
            }
        }
    }

    LaunchedEffect(isInClassRosterScreen, showClassManagement, classRosterRetry, user.id, isRepresentative) {
        if (!isInClassRosterScreen) return@LaunchedEffect
        val managing = isRepresentative && showClassManagement
        if (!managing && classDirectory.isEmpty() && classmates.isNotEmpty()) {
            classDirectory = classmates
        }
        val hasCachedData = if (managing) classRosterEntries.isNotEmpty() else classDirectory.isNotEmpty()
        if (!hasCachedData) {
            isClassRosterLoading = true
            classRosterError = null
        }
        classRosterActionError = null
        try {
            if (managing) {
                coroutineScope {
                    val ratingsDeferred = async { AppContainer.ratingsRepository.listRatings() }
                    val pairsDeferred = async {
                        try {
                            AppContainer.ratingsRepository.listDisciplinePairs()
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            disciplinePairs
                        }
                    }
                    classRosterEntries = ratingsDeferred.await()
                    disciplinePairs = pairsDeferred.await()
                }
            } else {
                val loaded = StartupPrefetch.take<List<User>>("students")
                    ?: AppContainer.usersRepository.listStudents(offlineCopy = true)
                classDirectory = loaded
                if (classmates.isEmpty()) classmates = loaded
            }
            classRosterError = null
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            if (!hasCachedData) {
                classRosterError = "Impossibile caricare la scheda classe. Riprova."
            }
        } finally {
            isClassRosterLoading = false
        }
    }

    // Ingresso nella schermata Notifiche: ricarica lo storico (elimina quelle scadute) e,
    // uscendo, segna tutto come letto (così il pallino sulla campanella sparisce).
    var visitedNotifications by remember { mutableStateOf(false) }
    LaunchedEffect(isInNotificationsScreen) {
        if (isInNotificationsScreen) {
            visitedNotifications = true
            notificationLog = AppContainer.settings.listNotifications()
        } else if (visitedNotifications) {
            visitedNotifications = false
            AppContainer.settings.markAllNotificationsRead()
            notificationLog = AppContainer.settings.listNotifications()
        }
    }

    // Il foglio "Nuovo evento": in Glass e' il foglio di sistema (una finestra, si compone qui); in
    // Material e' un pannello dentro l'app che scende dall'alto (vedi in fondo, sopra le schermate).
    val addEventDialog: @Composable () -> Unit = {
    if (showAddEventDialog) {
        AddCalendarEventDialog(
            onDismiss = {
                showAddEventDialog = false
                addEventCloseRequested = false
                addEventInitialStep = EventCreationStep.MENU
                addEventInitialDateIso = null
            },
            closeRequested = addEventCloseRequested,
            initialStep = addEventInitialStep,
            initialDateIso = addEventInitialDateIso,
            classLabel = myClassLabel,
            onConfirm = { title, date, endDate, repeat, time, category, visibleToUserIds, notes, customSchedule ->
                fun create(force: Boolean) {
                    coroutineScope.launch {
                        try {
                            val response = AppContainer.calendarRepository.createEvent(
                                title = title,
                                eventDate = date,
                                startTime = time,
                                category = category,
                                visibleToUserIds = visibleToUserIds,
                                notes = notes,
                                force = force,
                                endDate = endDate,
                                repeat = repeat,
                                customSchedule = customSchedule
                            )
                            if (response.warning != null) {
                                // Lo stesso evento c'e' gia' quel giorno: si chiede se aggiungerlo
                                // comunque, senza chiudere il modulo (prima si perdeva cio' che si era scritto).
                                pendingDuplicateRetry = { create(force = true) }
                                pendingDuplicateWarning = response.warning
                            } else {
                                // Il foglio scende con la sua animazione (poi chiama onDismiss). Intanto il
                                // calendario va sul giorno del nuovo evento e l'evento c'e' gia': si
                                // inserisce subito, senza aspettare la rilettura, cosi' la sua card entra
                                // mentre il foglio finisce di scendere. La rilettura poi lo riallinea.
                                addEventCloseRequested = true
                                val newId = response.id
                                if (newId != null && calendarEvents.none { it.id == newId }) {
                                    calendarEvents = calendarEvents + CalendarEvent(
                                        id = newId,
                                        title = circolareplus.util.compactClassLabels(title),
                                        date = date,
                                        time = time,
                                        category = category,
                                        isForAll = visibleToUserIds == null,
                                        createdByUserId = user.id,
                                        visibleToUserIds = visibleToUserIds,
                                        notes = notes
                                    )
                                }
                                calendarFocusDateIso = date
                                reloadCalendar()
                            }
                        } catch (e: Exception) {
                            calendarError = "Impossibile creare l'evento: ${e.message}"
                        }
                    }
                }
                create(force = false)
            }
        )
    }
    }
    if (AppTheme.isGlass) addEventDialog()

    if (pendingDuplicateWarning != null) {
        // Il modulo resta aperto se si annulla: si puo' correggere titolo o data.
        circolareplus.design.AilaConfirmDialog(
            title = "Evento già presente",
            message = pendingDuplicateWarning ?: "",
            onDismiss = { pendingDuplicateWarning = null; pendingDuplicateRetry = null },
            onConfirm = {
                val retry = pendingDuplicateRetry
                pendingDuplicateWarning = null
                pendingDuplicateRetry = null
                retry?.invoke()
            },
            confirmLabel = "Aggiungi comunque",
            isDestructive = false
        )
    }

    // Eliminare un evento: la sua card esce chiudendosi (vedi removingEventIds in CalendarScreen),
    // poi parte la richiesta e la lista si aggiorna subito senza aspettare la rilettura. Se la
    // richiesta fallisce la card rientra e si dice perche'.
    fun deleteEventAnimated(event: CalendarEvent, startDelayMs: Long = 0L) {
        coroutineScope.launch {
            // Dal dettaglio: prima la pagina si richiude nella card, poi la card esce.
            if (startDelayMs > 0L) delay(startDelayMs)
            removingEventIds = removingEventIds + event.id
            delay(360L)
            try {
                AppContainer.calendarRepository.deleteEvent(event.id)
                calendarEvents = calendarEvents.filterNot { it.id == event.id }
                reloadCalendar()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                calendarError = "Impossibile eliminare l'evento: ${e.message}"
            } finally {
                removingEventIds = removingEventIds - event.id
            }
        }
    }

    // "Apri la circolare" dal dettaglio di un evento inserito da AILA Assistant: stessa apertura
    // della Ricerca (circolare sopra le tab, nella sezione Circolari della tab Classe).
    val openCircularFromEvent: (Int) -> Unit = { number ->
        circulars.firstOrNull { it.number == number }?.let { circular ->
            eventDetailToShow = null
            selectedCircularForDetail = circular
            classSection = ClassSection.CIRCULARS
            selectedTab = MainTab.CLASS
        }
    }

    // Material: il dettaglio e' una pagina (vedi EventDetailPage, in fondo al livello delle
    // schermate). Il foglio dal basso resta solo in Liquid Glass.
    eventDetailToShow?.takeIf { AppTheme.isGlass }?.let { event ->
        EventDetailDialog(
            event = event,
            classmates = classmates,
            currentUser = user,
            onOpenCircular = openCircularFromEvent,
            onDismiss = { eventDetailToShow = null },
            canEdit = event.isAiGenerated || event.createdByUserId == user.id || isRepresentative,
            onEdit = { calendarEditError = null; eventToEdit = event; eventDetailToShow = null },
            // Il foglio e' gia' sceso quando arriva qui (vedi EventDetailDialog): si toglie e
            // l'eliminazione parte con la card che esce dal calendario.
            onDelete = {
                eventDetailToShow = null
                deleteEventAnimated(event)
            }
        )
    }

    eventToEdit?.let { event ->
        EditCalendarEventDialog(
            event = event,
            isSaving = isSavingCalendarEvent,
            error = calendarEditError,
            onDismiss = { if (!isSavingCalendarEvent) eventToEdit = null },
            onSave = saveEvent@{ title, date, time, category, notes, isForAll, recipients ->
                if (isSavingCalendarEvent) return@saveEvent
                isSavingCalendarEvent = true
                calendarEditError = null
                coroutineScope.launch {
                    try {
                        AppContainer.calendarRepository.updateEvent(event.id, title, date, time, category, notes, isForAll, recipients)
                        calendarEvents = calendarEvents.map { current ->
                            if (current.id == event.id) current.copy(title = title, date = date, time = time, category = category, notes = notes, isForAll = isForAll, visibleToUserIds = recipients) else current
                        }
                        eventToEdit = null
                        reloadCalendar()
                    } catch (e: CancellationException) { throw e
                    } catch (e: Exception) {
                        calendarEditError = "Impossibile modificare l'evento: ${e.message}"
                    } finally { isSavingCalendarEvent = false }
                }
            }
        )
    }

    // Moduli di creazione (proposta, sondaggi). Glass: fogli di sistema (finestre), si compongono
    // qui. Material: pannelli DENTRO l'app che nascono dal pulsante (AilaOriginSheet), quindi vanno
    // composti in fondo, sopra tab e schermate, come "Nuovo evento": composti qui finivano DIETRO
    // le tab (lo Scaffold viene dopo) e non si vedevano.
    val creationDialogs: @Composable () -> Unit = {
    if (showAddProposalDialog) {
        AddProposalDialog(
            closeRequested = closeAddProposalRequested,
            onDismiss = {
                showAddProposalDialog = false
                closeAddProposalRequested = false
                refreshAfterSheetClose?.invoke()
                refreshAfterSheetClose = null
            },
            onConfirm = { title, description, category, isAnonymous, attachments ->
                coroutineScope.launch {
                    try {
                        AppContainer.proposalsRepository.createProposal(title, description, category, isAnonymous, attachments)
                        closeAddProposalRequested = true
                        refreshAfterSheetClose = { reloadProposals() }
                    } catch (e: Exception) {
                        proposalsError = "Impossibile pubblicare la proposta: ${e.message}"
                    }
                }
            }
        )
    }

    if (showCreateRankingPollDialog) {
        CreateRankingPollDialog(
            isSubmitting = isCreatingRankingPoll,
            closeRequested = closeCreateRankingPollRequested,
            onDismiss = {
                showCreateRankingPollDialog = false
                closeCreateRankingPollRequested = false
                refreshAfterSheetClose?.invoke()
                refreshAfterSheetClose = null
            },
            onConfirm = { question, options, audience ->
                coroutineScope.launch {
                    isCreatingRankingPoll = true
                    try {
                        AppContainer.rankingPollsRepository.createPoll(question, options, audience)
                        closeCreateRankingPollRequested = true
                        refreshAfterSheetClose = { rankingRefreshTrigger++ }
                    } catch (e: Exception) {
                        rankingError = "Impossibile creare il sondaggio: ${e.message}"
                        closeCreateRankingPollRequested = true
                    } finally {
                        isCreatingRankingPoll = false
                    }
                }
            }
        )
    }

    if (showCreatePollDialog) {
        CreatePollDialog(
            isSubmitting = isCreatingPoll,
            closeRequested = closeCreatePollRequested,
            onDismiss = {
                showCreatePollDialog = false
                closeCreatePollRequested = false
                refreshAfterSheetClose?.invoke()
                refreshAfterSheetClose = null
            },
            onConfirm = { subject, slots, audience ->
                coroutineScope.launch {
                    isCreatingPoll = true
                    try {
                        val created = AppContainer.pollsRepository.createPoll(subject, slots, audience)
                        val newId = created.id
                        if (newId != null) {
                            AppContainer.pollsRepository.publishPoll(newId)
                        }
                        closeCreatePollRequested = true
                        refreshAfterSheetClose = { pollsRefreshTrigger++ }
                    } catch (e: Exception) {
                        pollError = "Impossibile creare il sondaggio: ${e.message}"
                    } finally {
                        isCreatingPoll = false
                    }
                }
            }
        )
    }
    }
    if (AppTheme.isGlass) creationDialogs()

    // Controllo delle release su GitHub e finestra "Aggiornamento disponibile" (solo Android).
    circolareplus.update.AppUpdateHost()

    if (seatMapActionError != null) {
        circolareplus.design.AilaAlertDialog(
            onDismissRequest = { seatMapActionError = null },
            // Stessa superficie e forma dei dialoghi del design system (AilaConfirmDialog).
            containerColor = AppTheme.SurfaceWhite,
            shape = RoundedCornerShape(AppTheme.CardCornerRadius),
            title = { Text("Attenzione") },
            text = { Text(seatMapActionError ?: "") },
            confirmButton = {
                circolareplus.design.AilaTextButton(onClick = { seatMapActionError = null }) { Text("Ho capito") }
            }
        )
    }
    if (seatMapInfoMessage != null) {
        // Avviso buono della gestione della mappa (es. "storico eliminato"): stessa forma
        // del dialogo errori, senza il titolo d'allarme.
        circolareplus.design.AilaAlertDialog(
            onDismissRequest = { seatMapInfoMessage = null },
            containerColor = AppTheme.SurfaceWhite,
            shape = RoundedCornerShape(AppTheme.CardCornerRadius),
            title = { Text("Fatto") },
            text = { Text(seatMapInfoMessage ?: "") },
            confirmButton = {
                circolareplus.design.AilaTextButton(onClick = { seatMapInfoMessage = null }) { Text("Ho capito") }
            }
        )
    }

    // Push/pop "alla iOS" delle schermate a tutto schermo (Impostazioni, Sondaggi, Assistente,
    // ...): vivono in un livello SOPRA lo Scaffold, cosi' scorrono sopra anche la barra in basso
    // invece di farla sparire di colpo. La nuova entra da destra con una molla, le tab sotto
    // scivolano di un terzo a sinistra e si scuriscono; indietro l'inverso.
    // "Indietro" torna alla schermata da cui si e' arrivati, non all'inizio. Le schermate sopra
    // le tab (Ricerca, Assistant) restano aperte sotto quello che apri da loro, quando e' un livello
    // sopra (dettaglio circolare, elenco classe): chiuderlo le ritrova com'erano, con la domanda
    // scritta e la chat a meta'. Quando la destinazione e' una tab (Calendario, Bacheca...) le
    // schermate si chiudono, e ReturnPoint ricorda da dove si veniva: indietro dalla tab le riapre.
    var returnPoint by remember { mutableStateOf<ReturnPoint?>(null) }
    // Tessera della Ricerca toccata per andare a una tab: la Ricerca si chiude "esplodendo" dalla
    // tessera nella destinazione (vedi ailaExplodeOut). Si azzera quando la Ricerca si riapre.
    var explode by remember { mutableStateOf<ExplodeInfo?>(null) }
    fun openTabFromOverlay(target: MainTab, explodeColor: Color? = null, setup: () -> Unit = {}) {
        explode = if (explodeColor != null && isInSearchScreen && !AppTheme.isGlass) {
            circolareplus.design.AilaContainerTransform.takeFresh()?.let { ExplodeInfo(it, explodeColor) }
        } else null
        returnPoint = ReturnPoint(
            search = isInSearchScreen,
            assistant = isInAssistantScreen,
            fromTab = selectedTab,
            targetTab = target
        )
        isInAssistantScreen = false
        isInSearchScreen = false
        setup()
        selectedTab = target
    }
    // Se dalla tab di destinazione si passa a un'altra (tocco sulla barra), il ritorno non vale piu'.
    LaunchedEffect(selectedTab) {
        if (returnPoint?.targetTab != selectedTab) returnPoint = null
    }
    LaunchedEffect(isInSearchScreen) {
        if (isInSearchScreen) explode = null
    }
    LaunchedEffect(selectedTab, classSection, isInGitaScreen, isInForum, isInAssistantScreen, isInAcaHub) {
        val section = when {
            isInGitaScreen -> "gita"
            isInForum -> "forum"
            isInAssistantScreen || isInAcaHub -> "ai"
            selectedTab == MainTab.CALENDAR -> "calendario"
            selectedTab == MainTab.SEATMAP -> "mappa"
            selectedTab == MainTab.POLLS -> "sondaggi"
            selectedTab == MainTab.CLASS -> when (classSection) {
                ClassSection.CIRCULARS -> "circolari"
                ClassSection.BOARD -> "bacheca"
                ClassSection.PERE -> "forum"
            }
            else -> null
        }
        if (section != null) AppContainer.analytics.trackSection(section)
    }
    val shellRoute = when {
        isInSettingsScreen && isInPrivacySettingsScreen -> ShellRoute.PRIVACY
        isInSettingsScreen && isInBackgroundDebugScreen -> ShellRoute.BACKGROUND_DEBUG
        isInSettingsScreen -> ShellRoute.SETTINGS
        localContent != null || remoteContent != null -> ShellRoute.CONTENT
        isInLocalFiles -> ShellRoute.LOCAL_FILES
        isInForum -> ShellRoute.FORUM
        isInAcaHub -> ShellRoute.ASSISTANT
        isInClassRosterScreen -> ShellRoute.CLASS_ROSTER
        isInProfileScreen -> ShellRoute.PROFILE
        isInAssistantScreen -> ShellRoute.ASSISTANT
        isInSearchScreen -> ShellRoute.SEARCH
        isInNotificationsScreen -> ShellRoute.NOTIFICATIONS
        isInBureaucracy -> ShellRoute.BUREAUCRACY
        isInGitaScreen -> ShellRoute.GITA
        isInSeatMapSimulation && isRepresentative -> ShellRoute.SEATMAP_SIMULATION
        proposalOptions.isNotEmpty() && editingSeatMapProposal == null -> ShellRoute.SEATMAP_PROPOSALS
        editingSeatMapProposal != null -> ShellRoute.SEATMAP_EDITOR
        else -> ShellRoute.TABS
    }
    LaunchedEffect(shellRoute, selectedTab, classSection, unreadCategories) {
        val opened = when (shellRoute) {
            ShellRoute.BUREAUCRACY -> setOf("bureaucracy")
            ShellRoute.GITA -> setOf("gita")
            ShellRoute.PROFILE -> setOf(NOTIFICATION_CATEGORY_PROFILE)
            ShellRoute.TABS -> when (selectedTab) {
                MainTab.HOME -> emptySet()
                MainTab.CALENDAR -> setOf("calendar")
                MainTab.CLASS -> setOf(when (classSection) {
                    ClassSection.CIRCULARS -> "circulars"
                    ClassSection.BOARD -> "board"
                    ClassSection.PERE -> "forum"
                })
                MainTab.POLLS -> setOf("polls", NOTIFICATION_CATEGORY_RANKING_POLLS)
                MainTab.SEATMAP -> setOf("seatmap", NOTIFICATION_CATEGORY_SEATMAP_PREFERENCES)
            }
            else -> emptySet()
        }
        if (unreadCategories.any { it in opened }) {
            AppContainer.settings.markNotificationCategoriesRead(opened)
            notificationLog = AppContainer.settings.listNotifications()
        }
    }
    // Container transform (Material): a ogni cambio di schermata si annota da dove parte la
    // nuova (l'elemento appena toccato) o che si sta tornando indietro. Fatto qui, durante la
    // composizione e prima dell'AnimatedContent, cosi' la transizione lo trova gia' pronto.
    val previousShellRoute = remember { arrayOf(shellRoute) }
    // Container transform solo da elementi grandi (card, righe): da un avatar o un'icona di 44dp
    // la pagina che nasce da un puntino e ci rientra "lampeggia". Da li' si usa lo shared axis.
    // Eccezione: i pulsanti in alto a destra della Home (ricerca, notifiche, avatar), che hanno il
    // loro colore (buttonColor) e si aprono sempre alla Pixel, anche con l'interruttore spento.
    val minOriginWidthPx = with(androidx.compose.ui.platform.LocalDensity.current) { 120.dp.toPx() }
    fun largeOrigin(origin: circolareplus.design.AilaTransformOrigin?) =
        origin?.takeIf {
            it.buttonColor != null ||
                (circolareplus.design.AILA_CONTAINER_TRANSFORM_ENABLED && it.bounds.width >= minOriginWidthPx)
        }
    // Verso dell'ultima navigazione (avanti = si apre una schermata sopra): serve al push di
    // Liquid Glass, che anima da se' il contenuto (vedi glassSlide piu' sotto).
    val navForward = remember { arrayOf(true) }
    // Material: l'ultima navigazione fra le tab e una schermata sopra e' un container transform
    // (aperta o chiusa su un elemento). Allora le tab restano ferme e piene sotto la forma che si
    // allarga, invece di svanire: e' la pagina a nascere dal pulsante, non la Home a sparire.
    val shellContainer = remember { arrayOf(false) }
    // true quando la pagina aperta col container transform ha finito di allargarsi: solo allora
    // le tab sotto smettono di essere disegnate (vedi il graphicsLayer dello Scaffold).
    val shellRevealDone = remember { mutableStateOf(true) }
    if (previousShellRoute[0] != shellRoute) {
        val forward = shellRoute.depth > previousShellRoute[0].depth
        navForward[0] = forward
        if (forward) {
            circolareplus.design.AilaContainerTransform.assignFreshTo(shellRoute)
        } else {
            circolareplus.design.AilaContainerTransform.onBack()
        }
        val moving = if (forward) shellRoute else previousShellRoute[0]
        if (forward && previousShellRoute[0] == ShellRoute.TABS || !forward && shellRoute == ShellRoute.TABS) {
            shellContainer[0] = !AppTheme.isGlass &&
                largeOrigin(circolareplus.design.AilaContainerTransform.originOf(moving)) != null
            if (forward && shellContainer[0]) shellRevealDone.value = false
        }
        previousShellRoute[0] = shellRoute
    }
    // Posizione delle pagine mentre le si trascina col dito (es. 2.4 = fra la terza e la quarta),
    // null quando non si trascina. La barra in basso la segue fotogramma per fotogramma; si legge
    // solo dentro la barra, cosi' lo scorrimento non ricompone tutta la shell.
    val tabBarDrag = remember { mutableStateOf<Float?>(null) }
    val shellProgress = androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (shellRoute != ShellRoute.TABS) 1f else 0f,
        // In container transform la stessa curva della forma (molla aprendo, durata fissa
        // chiudendo): le tab spariscono sotto solo quando la pagina le copre del tutto.
        animationSpec = when {
            acaChatOpening -> androidx.compose.animation.core.tween(620, easing = MaterialEmphasizedDecelerate)
            !shellContainer[0] -> circolareplus.design.ailaNavigationSpring()
            navForward[0] -> circolareplus.design.ailaContainerFloatSpring()
            else -> circolareplus.design.ailaContainerCloseSpec()
        },
        label = "shellPush"
    )

    // Il dettaglio circolare entra "alla iOS" sopra le tab, invece di sostituirle di colpo:
    // scorre da destra con una molla mentre la schermata sotto scivola di un terzo a sinistra e
    // si scurisce; indietro il contrario. Le tab restano composte sotto, quindi al ritorno la
    // lista delle circolari e' ancora dove l'avevi lasciata.
    val detailProgress = androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (selectedCircularForDetail != null) 1f else 0f,
        animationSpec = circolareplus.design.ailaNavigationSpring(),
        label = "circularDetailPush"
    )
    // Durante l'uscita selectedCircularForDetail e' gia' null: si mostra l'ultima aperta.
    selectedCircularForDetail?.let { lastDetailCircular[0] = it }
    // Container transform del dettaglio (Material): all'apertura si prende l'elemento toccato.
    val detailOpen = selectedCircularForDetail != null
    val detailWasOpen = remember { arrayOf(false) }
    if (detailOpen && !detailWasOpen[0]) {
        circolareplus.design.AilaContainerTransform.assignFreshTo(DETAIL_TRANSFORM_KEY)
    }
    detailWasOpen[0] = detailOpen
    // Al ritorno ci si richiude sulla card della stessa circolare che si vede adesso (es. nella
    // lista delle Circolari, se era stata aperta dalla Home); se non c'e', sul punto di partenza.
    val detailOrigin = if (AppTheme.isGlass || !circolareplus.design.AILA_CONTAINER_TRANSFORM_ENABLED) null else {
        val stored = circolareplus.design.AilaContainerTransform.originOf(DETAIL_TRANSFORM_KEY)
        val number = (selectedCircularForDetail ?: lastDetailCircular[0])?.number
        if (stored != null && number != null && !detailOpen) {
            circolareplus.design.AilaContainerTransform.liveOf("circular:$number") ?: stored
        } else stored
    }
    // Dettaglio di un evento del calendario (Material): come per le circolari, la card toccata si
    // allarga nella pagina e ci si richiude tornando indietro (sulla stessa card, anche se nel
    // frattempo la lista e' scorsa). In Glass resta il foglio dal basso.
    val lastEventDetail = remember { arrayOf<CalendarEvent?>(null) }
    eventDetailToShow?.let { lastEventDetail[0] = it }
    val eventDetailOpen = eventDetailToShow != null
    val eventDetailWasOpen = remember { arrayOf(false) }
    if (eventDetailOpen && !eventDetailWasOpen[0]) {
        circolareplus.design.AilaContainerTransform.assignFreshTo(EVENT_DETAIL_KEY)
    }
    eventDetailWasOpen[0] = eventDetailOpen
    val eventDetailOrigin = if (AppTheme.isGlass) null else {
        val stored = circolareplus.design.AilaContainerTransform.originOf(EVENT_DETAIL_KEY)
        val id = (eventDetailToShow ?: lastEventDetail[0])?.id
        if (stored != null && id != null && !eventDetailOpen) {
            circolareplus.design.AilaContainerTransform.liveOf("event:$id") ?: stored
        } else stored
    }
    // Il dettaglio di una circolare, lo stesso sopra le tab (telefono) e nel pannello accanto
    // alla lista (schermi larghi, vedi paneCircular).
    val circularDetailContent: @Composable (Circular, () -> Unit) -> Unit = { circular, onClose ->
        CircularDetailScreen(
            circular = circular,
            aiEnabled = aiPolicy.aiEnabled && "CIRCULARS" in aiPolicy.services,
            classification = classifications[circular.number],
            isClassifying = circular.number in inFlightClassification,
            isQueued = circular.number in queuedClassification,
            isAwaitingServer = circular.number in awaitingServer,
            analysisOnDevice = circular.number !in cloudClassification,
            onStopAnalysis = { stopClassification(circular.number) },
            calendarEvents = calendarEvents,
            onBackClick = onClose,
            onDownloadPdfClick = {
                circular.downloadUrl?.let { uriHandler.openUri(it) }
            },
            // Allegati (colonna "Allegati" di Spaggiari): sia quelli in cache R2 sia i link
            // esterni si aprono allo stesso modo del PDF principale, nel browser di sistema —
            // niente anteprima inline per loro, solo per il documento principale.
            onOpenAttachmentClick = { attachment ->
                if (attachment.downloadUrl.isNotBlank()) {
                    uriHandler.openUri(attachment.downloadUrl)
                }
            },
            // Scaricare il PDF è già una cosa che l'app sa fare (serve alla classificazione AI):
            // qui gli stessi byte alimentano l'anteprima interna, senza una seconda strada.
            onLoadPdfBytes = {
                AppContainer.circularsRepository.downloadPdfBytes(circular.r2PdfKey)
            },
            // Allegati PDF (colonna "Allegati" di Spaggiari): stessa rotta del documento
            // principale, con la loro chiave R2 invece che quella della circolare.
            onLoadAttachmentPdfBytes = { attachment ->
                AppContainer.circularsRepository.downloadPdfBytes(
                    attachment.pdfKey ?: error("Allegato \"${attachment.label}\" senza chiave PDF")
                )
            },
            // La scadenza riconosciuta dall'AI diventa un evento vero. `isAiGenerated = true`
            // esiste gia' nell'API: serve a distinguere in calendario cosa ha proposto l'AI da
            // cosa ha inserito una persona.
            onCreateCalendarEvent = { deadline ->
                try {
                    val category = try {
                        circolareplus.domain.model.CalendarEventCategory.valueOf(deadline.category)
                    } catch (e: IllegalArgumentException) {
                        circolareplus.domain.model.CalendarEventCategory.ALTRO
                    }
                    val response = AppContainer.calendarRepository.createEvent(
                        title = deadline.title,
                        eventDate = deadline.dueDate,
                        startTime = deadline.time,
                        category = category,
                        isAiGenerated = true,
                        circularNumber = circular.number
                    )
                    when {
                        // La stessa scadenza e' gia' in calendario quel giorno: non si duplica.
                        response.warning != null ->
                            "\"${deadline.title}\" è già in calendario il ${deadline.dueDate}."
                        response.success -> {
                            // Senza questo, l'evento veniva creato sul server ma restava invisibile
                            // in Calendario/Home finché l'app non veniva riavviata: calendarEvents
                            // si ricarica solo quando calendarRefreshTrigger cambia (vedi sopra),
                            // e qui non veniva mai toccato.
                            reloadCalendar()
                            "Aggiunto al calendario."
                        }
                        else ->
                            "Il server non ha creato l'evento."
                    }
                } catch (e: Exception) {
                    "Non aggiunto: ${e.message ?: e::class.simpleName}"
                }
            },
            // Un riassunto di Gemini non si rifà con l'AI del telefono: il risultato sarebbe
            // peggiore e il server lo rifiuterebbe comunque.
            onReanalyze = if (
                classifications[circular.number]?.tier == 2 && AppContainer.isUsingLocalAiFirst()
            ) {
                null
            } else {
                {
                    // Il risultato vecchio resta visibile finché non arriva quello nuovo (o finché
                    // non si ferma l'analisi col tasto Stop).
                    launchClassification(circular, forceReanalyze = true)
                    Unit
                }
            }
        )
    }
    fun receiveAssistantAttachment(file:circolareplus.platform.IncomingContent,voice:Boolean){
        val target=assistantConversationId
        if(target in pendingAssistantConversations)return
        if(assistantAttachments[target].orEmpty().size >= 5) {
            appendAssistantMessage(target,AssistantMessage("attachment-limit-${currentTimeMillis()}",AssistantAuthor.ASSISTANT,"Puoi allegare al massimo 5 file per messaggio. Rimuovine uno prima di aggiungerne un altro.",isError=true))
            return
        }
        val statusLabel = if (file.mime.startsWith("audio/")) "Trascrivo l’audio…" else "Elaboro l’allegato…"
        pendingAssistantConversations+=target
        assistantTraceStatus[target] = statusLabel
        setAssistantBackgroundTask(target, statusLabel)
        val job = AnalysisActivity.scope.launch {
            var spoken:String?=null
            assistantAgentPhases[target]=if(file.mime.startsWith("audio/"))AssistantAgentPhase.TRANSCRIBING else AssistantAgentPhase.READING
            try{
                val attached = if (file.mime.startsWith("image/")) {
                    require(file.bytes.size <= 10 * 1024 * 1024) { "Scegli una foto fino a 10 MB." }
                    val entry = AppContainer.localContents.saveTemporary(file)
                    AssistantAttachedFile(entry.id, file.fileName, "IMAGES", generated = true)
                } else circolareplus.ai.prepareChatAttachment(file)
                assistantAttachments[target]=(assistantAttachments[target].orEmpty().filterNot{it.localId==attached.localId}+attached).takeLast(5)

                if(voice)AppContainer.localContents.entry(attached.localId)?.let{spoken=AppContainer.localContents.text(it)}
            }catch(e:CancellationException){throw e}catch(e:Exception){
                appendAssistantMessage(target,AssistantMessage("attachment-${currentTimeMillis()}",AssistantAuthor.ASSISTANT,e.message?:"Allegato non disponibile",isError=true))
            }finally{
                if (assistantJobs[target] === coroutineContext[Job]) assistantJobs.remove(target)
                pendingAssistantConversations.remove(target)
                assistantAgentPhases.remove(target)
                assistantTraceStatus.remove(target)
                assistantTraceSteps.remove(target)
                assistantTraceEntries.remove(target)
                assistantTraceReasoning.remove(target)
                clearAssistantBackgroundTask(target)
            }
            // Only a voice recorded as a user message is an instruction. Imported audio stays a source.
            if(voice&&assistantConversationId==target)spoken?.takeIf{it.isNotBlank()}?.let{askAssistant(it)}
        }
        assistantJobs[target] = job
    }
    // Material: fondo pieno dietro alle tab, perche' in "fade through" le tab stesse svaniscono.
    // Liquid Glass: con un menu dal basso aperto l'app dietro si sfoca, cosi' il foglio di vetro
    // trasparente resta leggibile (vedi AilaBottomSheet).
    // Sfocatura accesa di colpo, non animata: animarla voleva dire ricalcolare a ogni fotogramma
    // una sfocatura a tutto schermo mentre il foglio sale (poco reattivo). Il passaggio lo
    // ammorbidisce il velo del foglio, che si dissolve da se'. Letta solo nel livello grafico.
    val backdropBlurCache = remember { BlurEffectCache() }
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .acaHoldToOpen(
                enabled = aiPolicy.aiEnabled && aiPolicy.acaEnabled && aiPolicy.holdToOpen &&
                    shellRoute != ShellRoute.ASSISTANT && !acaOverlay && circolareplus.design.AilaSheetBackdrop.openSheets == 0 &&
                    circolareplus.design.AilaSheetBackdrop.openDialogs == 0,
                surfaceKey = listOf(shellRoute, selectedTab, selectedCircularForDetail?.number, eventDetailToShow)
            ) {
                assistantMode=AssistantMode.GENERAL
                acaOverlayStart=assistantMessages.size
                acaOverlay=true
            }
            .then(if (AppTheme.isGlass) Modifier else Modifier.background(AppTheme.BackgroundLight))
            .graphicsLayer {
                // Sul web la sfocatura a tutto schermo e' troppo pesante: resta il velo del foglio.
                val radius = if (AppTheme.isGlass && !AppTheme.liteEffects) {
                    when {
                        circolareplus.design.AilaSheetBackdrop.openDialogs > 0 -> circolareplus.design.AilaSheetBackdrop.dialogBlurRadius.toPx()
                        circolareplus.design.AilaSheetBackdrop.openSheets > 0 -> 20.dp.toPx()
                        else -> 0f
                    }
                } else 0f
                renderEffect = if (radius > 0.5f) {
                    if (backdropBlurCache.effect == null || backdropBlurCache.radius != radius) {
                        backdropBlurCache.radius = radius
                        backdropBlurCache.effect = androidx.compose.ui.graphics.BlurEffect(radius, radius, androidx.compose.ui.graphics.TileMode.Clamp)
                    }
                    backdropBlurCache.effect
                } else null
            }
    ) {
    // Tablet e iPad: barra delle tab a sinistra invece che in basso e, sugli schermi piu' larghi,
    // circolari aperte accanto alla lista e bacheca su due colonne (vedi PlatformInsets.kt).
    val useRail = maxWidth >= circolareplus.design.RailMinWidth && maxHeight >= circolareplus.design.RailMinHeight
    val twoPane = useRail && maxWidth >= circolareplus.design.TwoPaneMinWidth
    val useDesktopSidebar = useRail && maxWidth >= circolareplus.design.DesktopSidebarMinWidth
    val railInset = if (useDesktopSidebar) DesktopSidebarWidth else RailInset
    // Circolari e dettaglio affiancati: solo nella sezione Circolari della tab Classe.
    val circularsPane = twoPane && classSection == ClassSection.CIRCULARS && !isClassSearchOpen
    // Una visita alla sezione segna come viste le notifiche di sondaggi, posti, bacheca o pere presenti in quel momento.
    LaunchedEffect(selectedTab,classSection,shellRoute,isClassSearchOpen,user.id,circolareplus.platform.AppForeground.isForeground) {
        if(shellRoute != ShellRoute.TABS || isClassSearchOpen || !circolareplus.platform.AppForeground.isForeground) return@LaunchedEffect
        val kind=when {
            selectedTab == MainTab.POLLS -> circolareplus.data.remote.dto.AilaBriefKind.POLL
            selectedTab == MainTab.SEATMAP -> circolareplus.data.remote.dto.AilaBriefKind.SEATMAP
            selectedTab == MainTab.CLASS && classSection == ClassSection.PERE -> circolareplus.data.remote.dto.AilaBriefKind.FORUM
            selectedTab == MainTab.CLASS && classSection == ClassSection.BOARD -> circolareplus.data.remote.dto.AilaBriefKind.PROPOSAL
            else -> null
        } ?: return@LaunchedEffect
        val owner=user.id
        coroutineScope.launch {
            try {
                when (kind) {
                    circolareplus.data.remote.dto.AilaBriefKind.POLL -> AppContainer.acaRepository.markBriefPollsSeen()
                    circolareplus.data.remote.dto.AilaBriefKind.SEATMAP -> AppContainer.acaRepository.markBriefSeatMapsSeen()
                    circolareplus.data.remote.dto.AilaBriefKind.FORUM -> AppContainer.acaRepository.markBriefForumSeen()
                    circolareplus.data.remote.dto.AilaBriefKind.PROPOSAL -> AppContainer.acaRepository.markBriefBoardSeen()
                    else -> {}
                }
                if(currentUser?.id == owner) {
                    briefItems=briefItems.filterNot { it.kind == kind || (kind == circolareplus.data.remote.dto.AilaBriefKind.POLL && it.kind == circolareplus.data.remote.dto.AilaBriefKind.RANKING_POLL) }
                    briefRefreshTrigger++
                }
            } catch(e: CancellationException) { throw e }
            catch(_: Exception) { /* Retry at the next visit to the section. */ }
        }
    }
    // Ruotando l'iPad (o ridimensionando la finestra) la circolare aperta resta aperta: passa dal
    // pannello accanto alla lista alla schermata sopra le tab, e viceversa.
    LaunchedEffect(twoPane) {
        val inClassCirculars = shellRoute == ShellRoute.TABS &&
            selectedTab == MainTab.CLASS && classSection == ClassSection.CIRCULARS
        if (twoPane) {
            val open = selectedCircularForDetail
            if (open != null && inClassCirculars) {
                paneCircular = open
                selectedCircularForDetail = null
            }
        } else {
            val open = paneCircular
            if (open != null) {
                paneCircular = null
                if (inClassCirculars && selectedCircularForDetail == null) selectedCircularForDetail = open
            }
        }
    }
    // Apre una circolare dalla lista o dalla Home: accanto alla lista se c'e' posto, sopra le tab
    // altrimenti. Da Ricerca, Notifiche e Assistente resta sempre sopra (sono schermate intere).
    val openCircularInClass: (Circular?) -> Unit = { circular ->
        if (circular != null) AppContainer.analytics.trackAction("summary_read")
        if (twoPane) paneCircular = circular else selectedCircularForDetail = circular
    }
    // Le pagine dei pulsanti in alto (ricerca, notifiche, profilo) si compongono una volta,
    // nascoste, a app ferma: cosi' la prima apertura vera non paga il caricamento delle classi.
    if (!AppTheme.liteEffects && !shellWarmUpCompleted) {
        var warmUpDone by remember { mutableStateOf(false) }
        if (!warmUpDone) {
            LaunchedEffect(Unit) {
                delay(5_500L) // AilaWarmUp completes in ~5.1s (2500 + 4 * 650)
                shellWarmUpCompleted = true
                warmUpDone = true
            }
            circolareplus.design.AilaWarmUp(
                listOf<@Composable () -> Unit>(
                    {
                        // L'Assistant si apre dalla Ricerca e dal pulsante AILA: stessa cosa, pagina fredda.
                        AssistantChatScreen(
                            messages = emptyList(),
                            isThinking = false,
                            conversations = assistantConversations,
                            onSend = {},
                            onBackClick = {},
                            onClearChat = {},
                            onOpenConversation = {},
                            onDeleteConversation = {},
                            onOpenSource = {}
                        )
                    },
                    {
                        SearchScreen(
                            circulars = circulars,
                            calendarEvents = calendarEvents,
                            proposals = proposals,
                            recentSearches = recentSearches,
                            onBackClick = {}
                        )
                    },
                    {
                        Column(modifier = Modifier.fillMaxSize()) {
                            ScreenBackBar(title = "Profilo", onBackClick = {})
                            ProfileScreen(user = user, showHeader = false, profile = profile)
                        }
                    },
                    {
                        Column(modifier = Modifier.fillMaxSize()) {
                            ScreenBackBar(title = "Notifiche", onBackClick = {})
                            NotificationsScreen(notifications = notificationLog)
                        }
                    }
                )
            )
        }
    }
    Scaffold(
        modifier = Modifier
            .graphicsLayer {
                val covered = maxOf(shellProgress.value, detailProgress.value)
                translationX = -size.width * circolareplus.design.ailaUnderlayShift * covered
                if (!AppTheme.isGlass && shellContainer[0] && detailProgress.value == 0f) {
                    // Container transform: tab ferme e piene sotto la forma; nascoste solo a pagina
                    // aperta del tutto, cosi' non si disegnano inutilmente sotto di lei.
                    // Tornando alle tab la Home ricompare subito, sotto la pagina ancora intera: si
                    // disegna durante l'attesa iniziale della chiusura, non nel primo fotogramma in cui
                    // la forma si stringe.
                    alpha = if (shellRevealDone.value && shellRoute != ShellRoute.TABS) 0f else 1f
                } else if (!AppTheme.isGlass) {
                    val c = covered.coerceIn(0f, 1f)
                    if (AppTheme.liteEffects) {
                        // Evita il buffer FBO alpha su tutta la schermata su dispositivi lenti / PWA.
                        alpha = if (c >= 1f) 0f else 1f
                        val scale = 1f - 0.04f * c
                        scaleX = scale
                        scaleY = scale
                    } else {
                        // Material "fade through" anche per le tab: aprendo una schermata svaniscono,
                        // tornando (es. dalla lettura di una circolare) riemergono crescendo appena,
                        // invece di essere gia' li' ferme sotto la pagina che si chiude.
                        alpha = 1f - c
                        val scale = 1f - 0.06f * c
                        scaleX = scale
                        scaleY = scale
                    }
                }
            }
            .drawWithContent {
                drawContent()
                // Velo scuro sulla schermata che resta sotto, come nel push di iOS. Con velo a 0
                // (oggi sempre) non si legge nemmeno l'avanzamento: leggerlo nella fase di disegno
                // faceva ridisegnare da capo tutta la Home a ogni fotogramma dell'animazione di
                // apertura e chiusura di ricerca, notifiche e profilo, per disegnare un rettangolo
                // trasparente (micro-scatti).
                val dim = circolareplus.design.ailaUnderlayDim
                if (dim > 0f) {
                    val covered = maxOf(shellProgress.value, detailProgress.value)
                    if (covered > 0f) drawRect(Color.Black.copy(alpha = dim * covered))
                }
            }
            // Lo "sblocco" di iOS: all'ingresso nell'app tutto arriva un po' ingrandito e si
            // posa con un piccolo rimbalzo (una volta sola per avvio).
            .ailaUnlock(),
        // Lo spazio attorno alla pillola della barra ha lo stesso fondo delle schermate.
        containerColor = AppTheme.BackgroundLight,
        // Niente margine in basso: il contenuto arriva fino al fondo dello schermo e scorre sotto
        // la barra flottante, che sta sopra (vedi FloatingTabBar piu' giu').
        // In alto niente margine: la Home fa arrivare il suo pannello sotto la barra di stato (ora,
        // Wi-Fi), le altre tab e la striscia offline se lo aggiungono da se' (vedi sotto).
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
    ) { innerPadding ->
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                // Tastiera (vedi PlatformInsets.kt): l'altezza di innerPadding include
                // gia' la barra in basso, quindi la si scala prima di applicare il margine.
                .consumeWindowInsets(innerPadding)
                .appImePadding(),
            color = AppTheme.BackgroundLight
        ) {
            // Su tablet e iPad il contenuto resta una colonna centrata (vedi appContentWidth). Con
            // la barra laterale la colonna la centra ogni pagina da se', a destra della barra.
            Column(modifier = if (useRail) Modifier.fillMaxSize() else Modifier.fillMaxHeight().appContentWidth()) {
                // Striscia "sei offline": compare solo se l'avvio è avvenuto senza rete, e si
                // può chiudere. Prima, in quel caso, non compariva niente perché l'app aveva
                // già fatto uscire dall'account.
                val offlineBannerShown = startedOffline && !offlineBannerDismissed
                if (offlineBannerShown) Box(modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))) {
                    OfflineBanner(
                        onRetry = {
                            startedOffline = false
                            offlineBannerDismissed = false
                            isRestoringSession = true
                            restoreAttempt++
                        },
                        onDismiss = { offlineBannerDismissed = true }
                    )
                }
                // Il contenuto prende l'altezza che resta: senza weight, i figli con
                // fillMaxSize prenderebbero tutta l'altezza della Column e la striscia offline
                // spingerebbe la barra inferiore fuori dallo schermo.
                // Altezza occupata dalla barra flottante (pillola + margini + barra di sistema):
                // le schermate delle tab la lasciano libera in fondo alle liste.
                // Con la barra laterale in fondo resta solo la barra di sistema.
                // Durante la votazione delle preferenze la barra flottante sparisce (vedi sotto):
                // resta da liberare solo il piccolo inset della barra di sistema, cosi' il pulsante
                // "Salva preferenze" arriva dove finisce lo schermo.
                val isVotingSocial = selectedTab == MainTab.SEATMAP && seatMapMode == "VOTE_PREFERENCES"
                val bottomBarPadding = when {
                    isVotingSocial -> circolareplus.design.tabBarSystemInset()
                    useRail -> WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                    // 64 di pillola piu' il margine Space12 sopra e sotto (vedi FloatingTabBar): se
                    // cambia uno dei due va cambiato anche qui.
                    else -> (if(AppTheme.isNothing) 72.dp else 64.dp) + AppTheme.Space12 * 2 + circolareplus.design.tabBarSystemInset()
                }
                // Sorgente della sfocatura della barra (Liquid Glass): allocata solo in stile Glass.
                val hazeState = if (AppTheme.liteEffects || !AppTheme.isGlass) null else dev.chrisbanes.haze.rememberHazeState()
                Box(modifier = Modifier.weight(1f)) {
                val profileUnread = NOTIFICATION_CATEGORY_PROFILE in unreadCategories
                val profileEntry = remember(user.firstName, user.lastName, profileUnread) {
                    circolareplus.design.AilaProfileEntry(
                        initials = "${user.firstName.take(1)}${user.lastName.take(1)}".uppercase(),
                        hasUnread = profileUnread,
                        onClick = { isInProfileScreen = true }
                    )
                }
                androidx.compose.runtime.CompositionLocalProvider(
                    circolareplus.design.LocalBottomBarPadding provides bottomBarPadding,
                    circolareplus.design.LocalWideLayout provides twoPane,
                    circolareplus.design.LocalFloatingTabBarVisibility provides { visible ->
                        timetableOverlayVisible = !visible
                    }
                ) {
                    // Da qualunque tab diversa da Home, il back di sistema torna a Home invece di
                    // chiudere l'app subito — comportamento standard delle bottom bar Android. Da
                    // Home il back non viene intercettato: lì si comporta come sempre (chiude
                    // l'app), coerente con le altre app che usano una bottom bar. Caso speciale:
                    // dentro "Preferenze Sociali" (sotto-schermata di Mappa Posti) il back torna
                    // prima alla mappa, non subito a Home.
                    circolareplus.platform.PlatformBackHandler(enabled = selectedTab != MainTab.HOME || returnPoint != null) {
                        val ret = returnPoint
                        if (selectedTab == MainTab.POLLS && showPollHistory) {
                            showPollHistory = false
                        } else if (selectedTab == MainTab.SEATMAP && seatMapMode == "VOTE_PREFERENCES") {
                            seatMapMode = "MAP"
                        } else if (ret != null && selectedTab == ret.targetTab) {
                            // Si era arrivati dalla Ricerca o dall'Assistant: si torna li', com'erano.
                            returnPoint = null
                            selectedTab = ret.fromTab
                            isInSearchScreen = ret.search
                            isInAssistantScreen = ret.assistant
                        } else {
                            selectedTab = MainTab.HOME
                        }
                    }
                    // Le tab sono pagine affiancate: si passa dall'una all'altra anche scorrendo
                    // col dito a destra e sinistra (oltre che toccando la barra in basso).
                    val tabPager = androidx.compose.foundation.pager.rememberPagerState(
                        initialPage = MainTab.entries.indexOf(selectedTab)
                    ) { MainTab.entries.size }
                    // Sul tocco, il pager salta alla destinazione mentre è trasparente.
                    val tabFade = remember { androidx.compose.animation.core.Animatable(1f) }
                    var tabArrivalDirection by remember { mutableFloatStateOf(0f) }
                    val layoutSign = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f
                    val glassTabs = AppTheme.isGlass
                    val liteTabEffects = AppTheme.liteEffects
                    val reduceTabMotion = AppTheme.reduceMotion
                    val glassCardMotion = glassTabs && !reduceTabMotion && !liteTabEffects
                    val pagerTop = remember { mutableFloatStateOf(0f) }
                    var dragAnchorY by remember { mutableStateOf<Float?>(null) }
                    val tabExitDuration = if (liteTabEffects || reduceTabMotion) 60 else 85
                    val tabEnterDuration = when {
                        glassCardMotion -> 330
                        liteTabEffects -> 130
                        else -> 230
                    }
                    var confirmedTab by remember(tabPager) { mutableStateOf(selectedTab) }
                    // Il tocco sceglie la pagina anche se uno swipe si sta ancora assestando.
                    LaunchedEffect(selectedTab) {
                        val requestedTab = selectedTab
                        val target = MainTab.entries.indexOf(requestedTab)
                        val alreadyThere = !tabPager.isScrollInProgress &&
                            tabPager.currentPage == target && tabPager.currentPageOffsetFraction == 0f
                        if (alreadyThere) {
                            confirmedTab = requestedTab
                            // Un tocco rapido annullato a meta' non deve lasciare la pagina sbiadita.
                            if (tabFade.value < 1f) {
                                if (liteTabEffects) tabFade.snapTo(1f)
                                else tabFade.animateTo(1f, circolareplus.design.ailaFadeSpec(140))
                            }
                            tabArrivalDirection = 0f
                            return@LaunchedEffect
                        }
                        if (liteTabEffects) {
                            tabArrivalDirection = 0f
                            tabPager.scrollToPage(target)
                            if (tabFade.value != 1f) tabFade.snapTo(1f)
                            confirmedTab = requestedTab
                            return@LaunchedEffect
                        }
                        tabFade.animateTo(0f, circolareplus.design.ailaFadeSpec(tabExitDuration))
                        tabArrivalDirection = (target - tabPager.currentPage).compareTo(0).toFloat()
                        tabPager.scrollToPage(target)
                        confirmedTab = requestedTab
                        tabFade.animateTo(1f, circolareplus.design.ailaFadeSpec(tabEnterDuration))
                        tabArrivalDirection = 0f
                    }
                    // Un tocco cambia selectedTab prima del fade-out. In quell'intervallo il
                    // pager mostra ancora la vecchia pagina, quindi non può guidare la barra.
                    LaunchedEffect(tabPager) {
                        androidx.compose.runtime.snapshotFlow {
                            val page = tabPager.currentPage
                            val scrolling = tabPager.isScrollInProgress
                            val offset = tabPager.currentPageOffsetFraction
                            if (selectedTab == confirmedTab && tabFade.value == 1f) Triple(page, scrolling, offset)
                            else null
                        }.collect { position ->
                            if (position == null || selectedTab != confirmedTab || tabFade.value < 1f) {
                                tabBarDrag.value = null
                                return@collect
                            }
                            val (page, scrolling, offset) = position
                            tabBarDrag.value = if (scrolling) {
                                (page + offset).coerceIn(0f, (MainTab.entries.size - 1).toFloat())
                            } else {
                                val tab = MainTab.entries[page]
                                confirmedTab = tab
                                selectedTab = tab
                                dragAnchorY = null
                                null
                            }
                        }
                    }
                    androidx.compose.foundation.pager.HorizontalPager(
                        state = tabPager,
                        // 0 pagine pre-composte fuori schermo: quando si scorre in orizzontale Compose
                        // compone subito la pagina adiacente, ma a riposo evita di tenere vive 3 tab
                        // complete in parallelo (enorme risparmio su CPU/RAM di fascia media).
                        beyondViewportPageCount = 0,
                        // Su tablet e iPad si cambia tab dalla barra laterale: lo scorrimento
                        // orizzontale lo prendono le pagine (il PDF accanto alla lista, le card).
                        userScrollEnabled = !useRail && !(selectedTab == MainTab.POLLS && showPollHistory),
                        key = { it },
                        // Al rilascio la pagina si posa con la molla di navigazione: Pixel appena
                        // elastica, Glass morbida e senza rimbalzo come iOS (la sceglie lo stile).
                        // Con "Riduci movimento" si posa senza oscillare.
                        flingBehavior = androidx.compose.foundation.pager.PagerDefaults.flingBehavior(
                            state = tabPager,
                            snapAnimationSpec = circolareplus.design.ailaNavigationSpring()
                        ),
                        modifier = Modifier.fillMaxSize()
                            .then(if (glassCardMotion && !useRail) {
                                Modifier.onGloballyPositioned { pagerTop.floatValue = it.positionInRoot().y }
                                    .pointerInput(tabPager) {
                                        awaitEachGesture {
                                            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                            // Conserva l'origine anche mentre la pagina si assesta al rilascio.
                                            if (!tabPager.isScrollInProgress) {
                                                dragAnchorY = pagerTop.floatValue + down.position.y
                                            }
                                        }
                                    }
                            } else Modifier)
                            .then(
                                if (liteTabEffects) Modifier
                                else Modifier.graphicsLayer {
                                    alpha = tabFade.value
                                    val arrival = if (!reduceTabMotion) {
                                        (1f - alpha) * tabArrivalDirection
                                    } else 0f
                                    translationX = (if (glassTabs) 14.dp else 10.dp).toPx() * layoutSign * arrival
                                    val scale = if (glassTabs) 1f else 1f - 0.02f * kotlin.math.abs(arrival)
                                    scaleX = scale
                                    scaleY = scale
                                }
                            )
                            .then(
                            // Lo sfondo a macchie e' fermo sullo schermo: le pagine trasparenti ci
                            // scorrono sopra. Qui se ne ridisegna una copia identica, spostata al
                            // contrario delle tab che escono (cosi' resta ferma), solo perche' la
                            // barra in basso lo sfochi insieme al contenuto. (Su liteEffects hazeState
                            // e' gia' null, quindi non viene ridisegnato.)
                            if (AppTheme.isGlass && hazeState != null) Modifier.hazeSource(hazeState).ailaGlassBackdrop {
                                circolareplus.design.ailaUnderlayShift * maxOf(shellProgress.value, detailProgress.value)
                            } else Modifier
                        )
                    ) { page ->
                    val tab = MainTab.entries[page]
                    // La Home scorre come un blocco unico per tenere allineati saluto, Brief e card.
                    val glassMotion = if (glassCardMotion && tab != MainTab.HOME) {
                        val readFrame by rememberUpdatedState<() -> GlassPageFrame?>({
                            val fade = tabFade.value
                            val arrival = tabArrivalDirection
                            val offset = tabPager.currentPage - page + tabPager.currentPageOffsetFraction
                            val distance = kotlin.math.abs(offset)
                            when {
                                selectedTab == confirmedTab && tab == selectedTab && fade < 1f && arrival != 0f ->
                                    GlassPageFrame(fade, arrival, followsPager = false)
                                !useRail && fade == 1f && selectedTab == confirmedTab && distance > 0f && distance < 1f -> {
                                    val outgoing = tabPager.settledPage == page
                                    val direction = if (offset > 0f) 1f else -1f
                                    GlassPageFrame(
                                        progress = if (outgoing) distance else 1f - distance,
                                        direction = if (outgoing) direction else -direction,
                                        followsPager = true,
                                        dragAnchorY = dragAnchorY
                                    )
                                }
                                else -> null
                            }
                        })
                        remember(page) { GlassPageMotion { readFrame() } }
                    } else null
                    // Margine della barra di stato per ogni tab tranne la Home (che ci fa passare
                    // sotto il suo pannello) e salvo quando c'e' gia' la striscia offline in cima.
                    Box(modifier = Modifier.fillMaxSize().then(
                        // Durante lo swipe le card della pagina in uscita passano sopra la tab vicina.
                        if (glassCardMotion && !useRail && tabPager.settledPage == page) Modifier.zIndex(1f)
                        else Modifier
                    ).then(
                        if (glassMotion != null) Modifier.onGloballyPositioned(glassMotion::updateBounds) else Modifier
                    ).then(
                        // Il pager trasla gia' le pagine. Manteniamo solo una lieve scala:
                        // alpha < 1 sull'intera pagina richiede un buffer fuori schermo e
                        // compositing aggiuntivo per entrambe le pagine a ogni frame.
                        if (reduceTabMotion || glassCardMotion || liteTabEffects) Modifier
                        else Modifier.graphicsLayer {
                            val offset = (tabPager.currentPage - page) + tabPager.currentPageOffsetFraction
                            val d = kotlin.math.abs(offset).coerceIn(0f, 1f)
                            val scale = 1f - 0.04f * d
                            scaleX = scale
                            scaleY = scale
                        }
                    ).then(
                        if (tab != MainTab.HOME && !offlineBannerShown) Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
                        else Modifier
                    ).then(
                        // Barra laterale: la pagina parte alla sua destra, in una colonna centrata;
                        // la tab Classe con le circolari affiancate prende tutta la larghezza, e
                        // le altre, che su schermi larghi vanno su due colonne, arrivano fino a
                        // MaxWideContentWidth.
                        if (!useRail) Modifier
                        else Modifier.padding(start = railInset).then(
                            when {
                                tab == MainTab.CLASS && circularsPane -> Modifier
                                twoPane ->
                                    Modifier.appContentWidth(circolareplus.design.MaxWideContentWidth)
                                else -> Modifier.appContentWidth()
                            }
                        )
                    )) {
                    CompositionLocalProvider(LocalGlassPageMotion provides glassMotion) {
                    when (tab) {
                        MainTab.HOME -> {
                            val homeSubjectColorsEnabled = remember(subjectColorsRevision) { AppContainer.settings.subjectColorsEnabled }
                            val homeSubjectColorOverrides = remember(subjectColorsRevision) { AppContainer.settings.subjectColorOverrides }
                            HomeScreen(
                                subjectColorsRevision = subjectColorsRevision,
                                subjectColorsEnabled = homeSubjectColorsEnabled,
                                subjectColorOverrides = homeSubjectColorOverrides,
                                studentFirstName = user.firstName,
                                profileEntry = profileEntry,
                                experience = acaExperience,
                                aiEnabled = aiPolicy.aiEnabled && "CIRCULARS" in aiPolicy.services,
                                onOpenAca = { assistantMode=AssistantMode.GENERAL;isInAssistantScreen=true },
                                briefItems = homeBriefItems,
                                briefLoading = briefLoading,
                                briefError = briefError,
                                onRefreshBrief = { briefRefreshTrigger++ },
                                onDismissBrief = dismissBrief@{ item ->
                                    if (item.kind == AilaBriefKind.BUREAUCRACY) {
                                        dismissedPractices = dismissedPractices + item.revision
                                        AppContainer.settings.dismissedBureaucracyPracticeIds = dismissedPractices
                                        return@dismissBrief
                                    }
                                    val owner = currentUser?.id
                                    briefItems = briefItems.filterNot { it.id == item.id }
                                    coroutineScope.launch {
                                        if (owner != currentUser?.id) return@launch
                                        try { AppContainer.acaRepository.dismissBrief(item); briefRefreshTrigger++ }
                                        catch (e: CancellationException) { throw e }
                                        catch (_: Exception) {
                                            briefItems = (briefItems + item).distinctBy { it.id }
                                            briefError = "Non sono riuscito a nascondere la voce. Riprova."
                                        }
                                    }
                                },
                                onOpenBrief = { item ->
                                    val markAsSeen = item.kind in setOf(
                                        circolareplus.data.remote.dto.AilaBriefKind.POLL,
                                        circolareplus.data.remote.dto.AilaBriefKind.RANKING_POLL,
                                        circolareplus.data.remote.dto.AilaBriefKind.SEATMAP,
                                        circolareplus.data.remote.dto.AilaBriefKind.FORUM,
                                        circolareplus.data.remote.dto.AilaBriefKind.PROPOSAL
                                    )
                                    if (markAsSeen) {
                                        val owner = currentUser?.id
                                        briefItems = briefItems.filterNot { it.id == item.id }
                                        coroutineScope.launch {
                                            if (owner != currentUser?.id) return@launch
                                            try {
                                                AppContainer.acaRepository.dismissBrief(item, seen = true)
                                                briefRefreshTrigger++
                                            } catch (e: CancellationException) { throw e }
                                            catch (_: Exception) {
                                                briefItems = (briefItems + item).distinctBy { it.id }
                                                briefError = "Non sono riuscito ad aggiornare il Brief. Riprova."
                                            }
                                        }
                                    }
                                    when (item.kind) {
                                        AilaBriefKind.BUREAUCRACY -> {
                                            initialPracticeId = item.sourceId
                                            isInBureaucracy = true
                                        }
                                        circolareplus.data.remote.dto.AilaBriefKind.SEATMAP -> {
                                            seatMapMode = if (item.sourceId.startsWith("preferences:")) "VOTE_PREFERENCES" else "MAP"
                                            selectedTab = MainTab.SEATMAP
                                        }
                                        circolareplus.data.remote.dto.AilaBriefKind.EVENT -> { calendarFocusDateIso = item.date; selectedTab = MainTab.CALENDAR }
                                        circolareplus.data.remote.dto.AilaBriefKind.CIRCULAR -> {
                                            classSection = ClassSection.CIRCULARS; selectedTab = MainTab.CLASS
                                            item.sourceId.toIntOrNull()?.let { number ->
                                                coroutineScope.launch {
                                                    try { openCircularInClass(circulars.firstOrNull { it.number == number } ?: AppContainer.circularsRepository.getCircular(number)) }
                                                    catch (e: CancellationException) { throw e }
                                                    catch (_: Exception) { circularsError = "Circolare non disponibile. Aggiorna l’elenco." }
                                                }
                                            }
                                        }
                                        circolareplus.data.remote.dto.AilaBriefKind.FORUM -> { initialForumThread = item.sourceId; classSection = ClassSection.PERE; selectedTab = MainTab.CLASS; isInForum = true }
                                        circolareplus.data.remote.dto.AilaBriefKind.PROPOSAL -> { briefProposalId = item.sourceId; classSection = ClassSection.BOARD; selectedTab = MainTab.CLASS }
                                        circolareplus.data.remote.dto.AilaBriefKind.POLL -> { briefPollId = item.sourceId; showPollHistory = item.isResult; expandedResultsPollId = if(item.isResult) item.sourceId else null; pollsSection = 0; selectedTab = MainTab.POLLS }
                                        circolareplus.data.remote.dto.AilaBriefKind.RANKING_POLL -> { briefRankingId = item.sourceId; showPollHistory = item.isResult; pollsSection = 1; selectedTab = MainTab.POLLS }
                                    }
                                },
                                onPlanStudy = { prompt -> assistantMode=AssistantMode.GENERAL;acaOverlayStart=assistantMessages.size;acaOverlay=true;askAssistant(prompt) },
                                circulars = circulars,
                                calendarEvents = calendarEvents,
                                openProposalsCount = proposals.size,
                                onNavigateToCircularDetail = { number ->
                                    openCircularInClass(circulars.firstOrNull { it.number == number })
                                    classSection = ClassSection.CIRCULARS
                                    selectedTab = MainTab.CLASS
                                },
                                onNavigateToBoard = {
                                    classSection = ClassSection.BOARD
                                    selectedTab = MainTab.CLASS
                                },
                                onNavigateToPolls = { selectedTab = MainTab.POLLS },
                                onNavigateToCalendar = { selectedTab = MainTab.CALENDAR },
                                onEventClick = { event ->
                                    calendarFocusDateIso = event.date
                                    selectedTab = MainTab.CALENDAR
                                },
                                onNavigateToCirculars = {
                                    classSection = ClassSection.CIRCULARS
                                    selectedTab = MainTab.CLASS
                                },
                                onNavigateToClassRoster = { openClassRoster() },
                                onNavigateToNotifications = { isInNotificationsScreen = true },
                                unreadMenus = unreadMenus,
                                onNavigateToBureaucracy = { initialPracticeId = null; isInBureaucracy = true },
                                onNavigateToGita = { isInGitaScreen = true },
                                onNavigateToSearch = { isInSearchScreen = true },
                                isCircularsLoading = isCircularsLoading && !circularsLoadedOnce,
                                isEventsLoading = isCalendarLoading || (!calendarLoadedOnce && calendarError == null),
                                calendarUnavailable = !calendarLoadedOnce && calendarError != null,
                                homeVisible = selectedTab == MainTab.HOME
                            )
                        }
                        MainTab.CALENDAR -> {
                            val calSubjectColorsEnabled = remember(subjectColorsRevision) { AppContainer.settings.subjectColorsEnabled }
                            val calSubjectColorOverrides = remember(subjectColorsRevision) { AppContainer.settings.subjectColorOverrides }
                            val calDaySelectorColorsEnabled = remember(subjectColorsRevision) { AppContainer.settings.daySelectorColorsEnabled }
                            LoadableContent(
                                isLoading = isCalendarLoading,
                                error = calendarError,
                                onRetry = { reloadCalendar() }
                            ) {
                                CalendarScreen(
                                    events = calendarEvents,
                                    subjectColorsRevision = subjectColorsRevision,
                                    subjectColorsEnabled = calSubjectColorsEnabled,
                                    subjectColorOverrides = calSubjectColorOverrides,
                                    daySelectorColorsEnabled = calDaySelectorColorsEnabled,
                                    classLabel = myClassLabel,
                                    onAddEventClick = {
                                        addEventInitialStep = EventCreationStep.MENU
                                        addEventInitialDateIso = null
                                        showAddEventDialog = true
                                    },
                                    onAddEventForDayClick = { dateIso ->
                                        addEventInitialStep = EventCreationStep.MANUAL
                                        addEventInitialDateIso = dateIso
                                        showAddEventDialog = true
                                    },
                                    onEventClick = { event -> eventDetailToShow = event },
                                    focusDateIso = calendarFocusDateIso,
                                    onFocusConsumed = { calendarFocusDateIso = null },
                                    removingEventIds = removingEventIds
                                )
                            }
                        }
                        MainTab.SEATMAP -> {
                            Column(modifier = Modifier.fillMaxSize()) {
                                LoadableContent(
                                    // Il caricamento dei compagni avviato dal calendario non deve
                                    // coprire la mappa con lo spinner: ci pensa loadSeatMapData.
                                    isLoading = isSeatMapLoading,
                                    error = seatMapError,
                                    onRetry = { seatMapRefreshTrigger++ }
                                ) {
                                    // Mappa <-> voto delle preferenze: stessa transizione delle altre
                                    // schermate aperte "sopra" (push iOS in Glass, shared axis in
                                    // Material) invece dello stacco secco.
                                    androidx.compose.animation.AnimatedContent(
                                        targetState = seatMapMode == "VOTE_PREFERENCES",
                                        // Glass: dissolvenza (lo sfondo e' quello della tab, fermo);
                                        // due pagine col proprio sfondo che scorrono mostravano lo stacco.
                                        transitionSpec = { if (AppTheme.isGlass) ailaTabTransition() else ailaPushTransition(forward = targetState) },
                                        label = "seatMapMode",
                                        modifier = Modifier.fillMaxSize()
                                    ) { votingPreferences ->
                                    Box(modifier = Modifier.fillMaxSize().then(
                                        // Fondo pieno: durante lo scorrimento le due schermate non si sovrappongono.
                                        if (AppTheme.isGlass) Modifier else Modifier.background(AppTheme.BackgroundLight)
                                    )) {
                                    val memoizedStudentsMap = remember(classmates, user, seatMapDummies) {
                                        classmates.associateBy { it.id } + (user.id to user) +
                                            seatMapDummies.associateBy { it.id }.mapValues { it.value.asUser() }
                                    }
                                    if (votingPreferences) {
                                        val otherClassmates = remember(classmates, user.id) {
                                            classmates.filter { it.id != user.id }
                                        }
                                        SocialPreferencesVotingScreen(
                                            currentUserId = user.id,
                                            loadHistory = { AppContainer.seatMapRepository.getPublishedHistory() },
                                            studentsMap = memoizedStudentsMap,
                                            classmates = otherClassmates,
                                            currentVotes = socialVotes,
                                            onVoteChanged = { targetId, score ->
                                                // Aggiornamento ottimistico: la scelta si vede subito e la
                                                // richiesta parte in background. Prima il voto compariva solo
                                                // a risposta del server arrivata, e sembrava che l'app laggasse.
                                                val previousScore = socialVotes[targetId]
                                                socialVotes[targetId] = score
                                                coroutineScope.launch {
                                                    try {
                                                        AppContainer.preferencesRepository.vote(targetId, score)
                                                    } catch (e: CancellationException) {
                                                        throw e
                                                    } catch (e: Exception) {
                                                        if (previousScore == null) socialVotes.remove(targetId)
                                                        else socialVotes[targetId] = previousScore
                                                        seatMapActionError = "Voto non registrato: ${e.message}"
                                                    }
                                                }
                                            },
                                            onBack = { seatMapMode = "MAP" },
                                            onSubmitVotes = { seatMapMode = "MAP" }
                                        )
                                    } else {
                                        Column(modifier = Modifier.fillMaxSize()) {
                                            SeatMapScreen(
                                                currentUserId = user.id,
                                                isRepresentative = isRepresentative,
                                                assignments = seatMapAssignments,
                                                studentsMap = memoizedStudentsMap,
                                                isPreferencesOpen = isPreferencesOpen,
                                                onOpenPreferences = { seatMapMode = "VOTE_PREFERENCES" },
                                                loadPublishedHistory = { AppContainer.seatMapRepository.getPublishedHistory() },
                                                preferencesProgress = preferencesProgress,
                                                dummies = seatMapDummies,
                                                showDummiesMenu = run {
                                                    seatMapSettingsRevision
                                                    AppContainer.settings.isSeatMapDummiesMenuEnabled
                                                },
                                                isSavingDummy = isSavingSeatMapDummy,
                                                onAddDummy = { firstName, lastName ->
                                                    coroutineScope.launch {
                                                        isSavingSeatMapDummy = true
                                                        try {
                                                            val created = AppContainer.seatMapRepository.createDummy(firstName, lastName)
                                                            seatMapDummies = (seatMapDummies + created).sortedWith(
                                                                compareBy({ it.lastName }, { it.firstName })
                                                            )
                                                        } catch (e: CancellationException) {
                                                            throw e
                                                        } catch (e: Exception) {
                                                            seatMapActionError = "Impossibile creare il fantoccio: ${e.message}"
                                                        } finally {
                                                            isSavingSeatMapDummy = false
                                                        }
                                                    }
                                                },
                                                onDeleteDummy = { dummyId ->
                                                    coroutineScope.launch {
                                                        try {
                                                            AppContainer.seatMapRepository.deleteDummy(dummyId)
                                                            seatMapDummies = seatMapDummies.filterNot { it.id == dummyId }
                                                        } catch (e: CancellationException) {
                                                            throw e
                                                        } catch (e: Exception) {
                                                            seatMapActionError = "Impossibile eliminare il fantoccio: ${e.message}"
                                                        }
                                                    }
                                                },
                                                isExportingPdf = isExportingSeatMapPdf,
                                                isGeneratingProposals = isGeneratingProposals,
                                                generationCompleted = seatMapSearchesCompleted,
                                                onUseCurrentResult = if (isGeneratingProposals && hasCurrentSeatMapResult && !stopSeatMapSearch) {
                                                    { stopSeatMapSearch = true }
                                                } else null,
                                                generatedProposalsReady = generatedSeatMapProposals.isNotEmpty(),
                                                onShowGeneratedProposals = {
                                                    if (selectedTab == MainTab.SEATMAP && shellRoute == ShellRoute.TABS &&
                                                        generatedSeatMapProposals.isNotEmpty()) {
                                                        circolareplus.design.AilaContainerTransform.touchFresh()
                                                        proposalOptions = generatedSeatMapProposals
                                                        generatedSeatMapProposals = emptyList()
                                                    }
                                                },
                                                onExportPdfMode = { mode ->
                                                    coroutineScope.launch {
                                                        isExportingSeatMapPdf = true
                                                        try {
                                                            circolareplus.platform.exportSeatMapPdf(
                                                                assignments = seatMapAssignments,
                                                                studentsMap = memoizedStudentsMap,
                                                                mode = mode
                                                            )
                                                        } catch (e: Exception) {
                                                            seatMapActionError = "Impossibile generare il PDF: ${e.message}"
                                                        } finally {
                                                            isExportingSeatMapPdf = false
                                                        }
                                                    }
                                                },
                                                onTogglePreferencesWindow = { open ->
                                                    // Subito, senza aspettare il server: prima il
                                                    // tasto restava fermo per tutto l'invio delle
                                                    // notifiche alla classe. Se la richiesta fallisce
                                                    // si torna allo stato di prima.
                                                    val previous = isPreferencesOpen
                                                    isPreferencesOpen = open
                                                    coroutineScope.launch {
                                                        try {
                                                            isPreferencesOpen = AppContainer.preferencesRepository.setPreferencesOpen(open).preferencesOpen
                                                        } catch (e: CancellationException) {
                                                            throw e
                                                        } catch (e: Exception) {
                                                            isPreferencesOpen = previous
                                                            seatMapActionError = "Impossibile aggiornare la finestra preferenze: ${e.message}"
                                                        }
                                                    }
                                                },
                                                onDeletePublishedMap = { id ->
                                                    AppContainer.seatMapRepository.deletePublishedMap(id)
                                                },
                                                onClearPublishedHistory = {
                                                    AppContainer.seatMapRepository.resetHistory()
                                                },
                                                onPublishedHistoryChanged = { publishedMaps ->
                                                    // Il dialog passa solo pubblicazioni confermate dal server.
                                                    // Eliminando la corrente, la precedente torna visibile.
                                                    seatMapAssignments = publishedMaps.firstOrNull()?.assignments ?: emptyList()
                                                    seatMapOptimizerHistory = emptyList()
                                                    proposalOptions = emptyList()
                                                    generatedSeatMapProposals = emptyList()
                                                    updateSeatMapDraft(null)
                                                },
                                                loadRotationPolicy = { AppContainer.seatMapRepository.getOptimizerInput().rotation },
                                                onSaveRotationPolicy = { AppContainer.seatMapRepository.saveRotationPolicy(it) },
                                                loadRotationResetRequests = { AppContainer.seatMapRepository.listRotationResetRequests() },
                                                onRequestRotationReset = if (isRepresentative) {
                                                    { studentIds, reason ->
                                                        AppContainer.seatMapRepository.requestRotationReset(studentIds, reason)
                                                    }
                                                } else null,
                                                onApproveRotationReset = { requestId ->
                                                    val executed = AppContainer.seatMapRepository.approveRotationReset(requestId)
                                                    if (executed) {
                                                        updateSeatMapDraft(null)
                                                        proposalOptions = emptyList()
                                                        generatedSeatMapProposals = emptyList()
                                                    }
                                                    executed
                                                },
                                                onRejectRotationReset = { requestId ->
                                                    AppContainer.seatMapRepository.rejectRotationReset(requestId)
                                                },
                                                onOpenSimulation = if (isRepresentative) {
                                                    { isInSeatMapSimulation = true }
                                                } else null,
                                                onGenerateProposals = { weights, seatsPerDesk, rowSeats, customDeskSlots ->
                                                    coroutineScope.launch {
                                                        if (isGeneratingProposals || generatedSeatMapProposals.isNotEmpty()) return@launch
                                                        // Porta nel generatore con una bozza in sospeso (generate e
                                                        // non pubblicate, v1.1.6): invece di ricalcolare si ripristina
                                                        // la bozza, le proposte e gli input dell'ottimizzatore tornano
                                                        // com'erano. Per generare mappe nuove prima si usa "Riavvolgi".
                                                        val draft = savedSeatMapDraft
                                                        val requestedSlots = customDeskSlots ?: rowSeats.takeIf { it.isNotEmpty() }?.let {
                                                            SeatMapOptimizer.fullDeskSlots(it, seatsPerDesk)
                                                        }
                                                        val sameConfiguration = draft?.let {
                                                            it.weights == weights && it.seatsPerDesk == seatsPerDesk &&
                                                                it.requestedDeskSlots == requestedSlots
                                                        } == true
                                                        if (draft != null && draft.proposals.isNotEmpty() && sameConfiguration) {
                                                            isGeneratingProposals = true
                                                            try {
                                                                // Una bozza conserva gli input di calcolo, mai un'autorità
                                                                // sullo storico: un altro rappresentante può aver pubblicato.
                                                                val (publishedHistory, policy, _, publishedResets) = AppContainer.seatMapRepository.getOptimizerInput()
                                                                if (draft.history == publishedHistory && draft.rotation == policy && draft.rowResets == publishedResets) {
                                                                    restoreSeatMapDraft(draft)
                                                                    generatedSeatMapProposals = draft.proposals
                                                                    return@launch
                                                                }
                                                                // Una correzione retroattiva cambia gli input: si rigenerano le proposte.
                                                                updateSeatMapDraft(null)
                                                                proposalOptions = emptyList()
                                                            } catch (e: CancellationException) {
                                                                throw e
                                                            } catch (e: Exception) {
                                                                seatMapActionError = "Impossibile verificare lo storico delle mappe pubblicate: ${e.message}"
                                                                return@launch
                                                            } finally {
                                                                isGeneratingProposals = false
                                                            }
                                                        }
                                                        isGeneratingProposals = true
                                                        seatMapSearchesCompleted = 0
                                                        hasCurrentSeatMapResult = false
                                                        stopSeatMapSearch = false
                                                        lastRequestedSeatsPerDesk = seatsPerDesk
                                                        // Griglia COMPLETA scelta (v1.1.6, layout personalizzato):
                                                        // serve all'editor per materializzare i banchi vuoti in
                                                        // surplus con withVacantDesks. Layout automatico: vuoto.
                                                        lastRequestedDeskSlots = customDeskSlots ?: if (rowSeats.isEmpty()) emptyList()
                                                        else SeatMapOptimizer.fullDeskSlots(rowSeats, seatsPerDesk)
                                                        try {
                                                            val disciplinePairsDeferred = async {
                                                                // Un server senza la rotta nuova non deve impedire le proposte.
                                                                try {
                                                                    AppContainer.ratingsRepository.listDisciplinePairs()
                                                                        .map { it.studentA to it.studentB }
                                                                        .toSet()
                                                                } catch (e: CancellationException) {
                                                                    throw e
                                                                } catch (e: Exception) {
                                                                    emptySet()
                                                                }
                                                            }
                                                            val (ratings, matrix, optimizerInput) = coroutineScope {
                                                                val ratingsDeferred = async { AppContainer.ratingsRepository.listRatings() }
                                                                val matrixDeferred = async { AppContainer.preferencesRepository.matrixForAlgorithm().matrix }
                                                                val historyDeferred = async { AppContainer.seatMapRepository.getOptimizerInput() }
                                                                Triple(ratingsDeferred.await(), matrixDeferred.await(), historyDeferred.await())
                                                            }
                                                            val (history, rotation, _, rowResets) = optimizerInput
                                                            val disciplinePairs = disciplinePairsDeferred.await()
                                                            val ratingsMap = ratings.associate { rating ->
                                                                rating.studentId to circolareplus.domain.model.RepresentativeRating(
                                                                    studentId = rating.studentId,
                                                                    didactic = rating.didactic ?: 3,
                                                                    behavior = rating.behavior ?: 3
                                                                )
                                                            }
                                                            val profiles = ratings.associate { rating ->
                                                                rating.studentId to StudentProfile(
                                                                    userId = rating.studentId,
                                                                    heightCm = (rating.heightCm ?: 175).let { h -> (h / 5) * 5 }.coerceIn(140, 210),
                                                                    priorityPass = rating.priorityPass
                                                                )
                                                            }
                                                            val socialMap = matrix.associate { entry ->
                                                                (entry.from to entry.to) to SocialPreferenceScore.fromValue(entry.score)
                                                            }
                                                            // Tenuti in stato per il ricalcolo live nell'editor manuale (swap-by-tap),
                                                            // che riusa questi stessi input invece di rifare le chiamate di rete.
                                                            seatMapOptimizerProfiles = profiles
                                                            seatMapOptimizerRatings = ratingsMap
                                                            seatMapOptimizerDisciplinePairs = disciplinePairs
                                                            seatMapOptimizerSocialMap = socialMap
                                                            seatMapOptimizerHistory = history
                                                            seatMapOptimizerRotation = rotation
                                                            seatMapOptimizerRowResets = rowResets
                                                            seatMapOptimizerWeights = weights
                                                            seatMapOptimizerIsSmallClass = seatMapGenerationStudents.size < 22
                                                            var lastProgressMark = kotlin.time.TimeSource.Monotonic.markNow()
                                                            val computed = withContext(Dispatchers.Default) {
                                                                AppContainer.seatMapRepository.generateThreeProposals(
                                                                    students = seatMapGenerationStudents,
                                                                    profiles = profiles,
                                                                    ratings = ratingsMap,
                                                                    socialPreferences = socialMap,
                                                                    history = history,
                                                                    rotation = rotation,
                                                                    rowResets = rowResets,
                                                                    weights = weights,
                                                                    seatsPerDesk = seatsPerDesk,
                                                                    disciplinePairs = disciplinePairs,
                                                                    rowSeats = rowSeats,
                                                                    customDeskSlots = customDeskSlots,
                                                                    shouldStop = { stopSeatMapSearch },
                                                                    onBest = {
                                                                        withContext(Dispatchers.Main) { hasCurrentSeatMapResult = true }
                                                                    },
                                                                    onProgress = { completed, total ->
                                                                        if (completed == 0 || completed == total || lastProgressMark.elapsedNow().inWholeMilliseconds >= 50L) {
                                                                            lastProgressMark = kotlin.time.TimeSource.Monotonic.markNow()
                                                                            withContext(Dispatchers.Main) { seatMapSearchesCompleted = completed }
                                                                        }
                                                                    }
                                                                )
                                                            }
                                                            check(computed.isNotEmpty()) { "Nessuna disposizione disponibile." }
                                                            // Bozza salvata sul telefono (v1.1.6): se l'app viene chiusa
                                                            // senza pubblicare, rientrando il "Calcola" ripresenta le
                                                            // stesse tre mappe invece di ricalcolare. Il salvataggio
                                                            // non deve impedire il flusso: se proprio non si puo' scrivere,
                                                            // le proposte restano quelle di sempre (in memoria, volatile).
                                                            val retained = draft?.proposals.orEmpty().filter { proposal ->
                                                                proposal.id in draft?.retainedProposalIds.orEmpty() &&
                                                                    SeatMapOptimizer.rowRotationViolations(proposal.assignments, profiles, history, rotation, rowResets).isEmpty() &&
                                                                    SeatMapOptimizer.recentCompanionViolations(proposal.assignments, history, rotation.companionWaitMaps).isEmpty()
                                                            }
                                                            val draftData = circolareplus.data.local.SeatMapProposalsDraft(
                                                                requestedDeskSlots = requestedSlots,
                                                                retainedProposalIds = retained.mapTo(mutableSetOf()) { it.id },
                                                                proposals = (retained + computed)
                                                                    .sortedWith(circolareplus.algorithms.SeatMapRanking.bestFirst),
                                                                seatsPerDesk = seatsPerDesk,
                                                                profiles = profiles,
                                                                ratings = ratingsMap,
                                                                disciplinePairs = disciplinePairs,
                                                                socialPreferences = socialMap,
                                                                history = history,
                                                                rotation = rotation,
                                                                rowResets = rowResets,
                                                                weights = weights,
                                                                isSmallClass = seatMapOptimizerIsSmallClass
                                                            )
                                                            updateSeatMapDraft(draftData)
                                                            generatedSeatMapProposals = draftData.proposals
                                                        } catch (e: CancellationException) {
                                                            throw e
                                                        } catch (e: Exception) {
                                                            seatMapActionError = "Impossibile calcolare le proposte: ${e.message}"
                                                        } finally {
                                                            hasCurrentSeatMapResult = false
                                                            isGeneratingProposals = false
                                                        }
                                                    }
                                                }
                                            )
                                        }
                                    }
                                    }
                                    }
                                }
                            }
                        }
                        MainTab.CLASS -> {
                            // "Classe" unisce quello che prima erano le tab separate "Circolari" e
                            // "Bacheca" (design AILA): un selettore interno sostituisce le due tab.
                            // Schermi larghi: lista delle circolari a sinistra, circolare aperta a
                            // destra (come Mail su iPad).
                            Row(modifier = Modifier.fillMaxSize()) {
                            Column(
                                modifier = if (circularsPane) Modifier.fillMaxHeight().width(CircularsListPaneWidth)
                                else Modifier.fillMaxSize()
                            ) {
                                // Intestazione della tab: prima Circolari e Bacheca erano due chip
                                // identiche a quelle dei filtri di contenuto, quindi non si capiva
                                // che cambiavano schermata invece di filtrare la lista. Ora sono un
                                // selettore a segmenti su barra bianca, come nel mockup.
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(AppTheme.BackgroundLight)
                                ) {
                                    circolareplus.design.AilaScreenHeader(
                                        title = "Classe",
                                        action = {
                                            circolareplus.design.AilaIconButton(
                                                contentDescription = if (isClassSearchOpen) "Chiudi ricerca della classe" else "Cerca nella classe",
                                                onClick = { isClassSearchOpen = !isClassSearchOpen }
                                            ) { tint ->
                                                if (isClassSearchOpen) AppIcons.Close(Modifier.size(20.dp), tint)
                                                else AppIcons.Search(Modifier.size(20.dp), tint)
                                            }
                                        }
                                    )
                                    val classSectionLabels = remember { ClassSection.entries.map { it.title } }
                                    val unreadClassSectionIndices = remember(unreadClassSections) {
                                        unreadClassSections.mapTo(mutableSetOf()) { it.ordinal }
                                    }
                                    val classSegmentedTabs: @Composable () -> Unit = {
                                        circolareplus.design.AilaSegmentedTabs(
                                            labels = classSectionLabels,
                                            selectedIndex = classSection.ordinal,
                                            unreadIndices = unreadClassSectionIndices,
                                            onSelect = { classSection = ClassSection.entries[it] },
                                            modifier = Modifier.fillMaxWidth().padding(horizontal = if(AppTheme.isNothing) 20.dp else AppTheme.Space16).padding(bottom = AppTheme.Space12)
                                        )
                                    }
                                    if (AppTheme.liteEffects) {
                                        if (!isClassSearchOpen) classSegmentedTabs()
                                    } else {
                                        androidx.compose.animation.AnimatedVisibility(
                                            visible=!isClassSearchOpen,
                                            enter=androidx.compose.animation.expandVertically(circolareplus.design.ailaSpatialSpring()) + androidx.compose.animation.fadeIn(circolareplus.design.ailaFadeSpec(180)) + androidx.compose.animation.slideInVertically(initialOffsetY={-it/8}),
                                            exit=androidx.compose.animation.fadeOut(circolareplus.design.ailaFadeSpec(100)) + androidx.compose.animation.shrinkVertically(circolareplus.design.ailaSpatialSpring()) + androidx.compose.animation.slideOutVertically(targetOffsetY={-it})
                                        ) {
                                            classSegmentedTabs()
                                        }
                                    }
                                }
                                circolareplus.platform.PlatformBackHandler(enabled=isClassSearchOpen && selectedTab==MainTab.CLASS && shellRoute==ShellRoute.TABS) {isClassSearchOpen=false}
                                val classSearchPanelContent: @Composable () -> Unit = {
                                    ClassSearchPanel(onOpen={hit->
                                        isClassSearchOpen=false
                                        when(hit.kind) {
                                            "CIRCULAR" -> {
                                                classSection=ClassSection.CIRCULARS
                                                hit.id.toIntOrNull()?.let { number -> coroutineScope.launch {
                                                    try {openCircularInClass(circulars.firstOrNull {it.number==number} ?: AppContainer.circularsRepository.getCircular(number))}
                                                    catch(e: CancellationException) {throw e}
                                                    catch(_: Exception) {circularsError="Circolare non disponibile. Riprova."}
                                                } }
                                            }
                                            "BOARD" -> {briefProposalId=hit.id;classSection=ClassSection.BOARD;reloadProposals()}
                                            "FORUM" -> {initialForumThread=hit.id;classSection=ClassSection.PERE;isInForum=true}
                                        }
                                    })
                                }
                                if (AppTheme.liteEffects) {
                                    if (isClassSearchOpen) {
                                        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                                            classSearchPanelContent()
                                        }
                                    }
                                } else {
                                    androidx.compose.animation.AnimatedVisibility(
                                        visible=isClassSearchOpen,
                                        modifier=Modifier.fillMaxWidth().weight(1f),
                                        enter=androidx.compose.animation.expandVertically(circolareplus.design.ailaSpatialSpring()) + androidx.compose.animation.fadeIn(circolareplus.design.ailaFadeSpec(180)) + androidx.compose.animation.slideInVertically(initialOffsetY={-it/8}),
                                        exit=androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(if(AppTheme.reduceMotion) 0 else 180)) +
                                            androidx.compose.animation.shrinkVertically(
                                                animationSpec=androidx.compose.animation.core.tween(if(AppTheme.reduceMotion) 0 else 260, easing=androidx.compose.animation.core.LinearOutSlowInEasing),
                                                shrinkTowards=androidx.compose.ui.Alignment.Bottom
                                            ) +
                                            androidx.compose.animation.slideOutVertically(
                                                animationSpec=androidx.compose.animation.core.tween(if(AppTheme.reduceMotion) 0 else 260, easing=androidx.compose.animation.core.LinearOutSlowInEasing),
                                                targetOffsetY={-it}
                                            )
                                    ) {
                                        classSearchPanelContent()
                                    }
                                }
                                // Dissolvenza tra le due sezioni: prima il contenuto veniva
                                // sostituito di colpo, e con liste lunghe sembrava un salto.
                                val renderClassSection: @Composable (ClassSection) -> Unit = { section ->
                                when (section) {
                                    ClassSection.CIRCULARS -> {
                                        LoadableContent(
                                            isLoading = isCircularsLoading && !circularsLoadedOnce,
                                            error = circularsError,
                                            onRetry = { circularsRefreshTrigger++ }
                                        ) {
                                            val memoizedAnalyzingNumbers = remember(
                                                inFlightClassification.size,
                                                queuedClassification.size,
                                                awaitingServer.size
                                            ) {
                                                (inFlightClassification + queuedClassification + awaitingServer).distinct()
                                            }
                                            CircularsScreen(
                                                circulars = circulars,
                                                classifications = classifications,
                                                analyzingNumbers = memoizedAnalyzingNumbers,
                                                onSelectCircular = { openCircularInClass(it) },
                                                selectedNumber = if (circularsPane) paneCircular?.number else null
                                            )
                                        }
                                    }
                                    ClassSection.PERE -> {
                                        ForumScreen(
                                            inline = true,
                                            isActive = selectedTab == MainTab.CLASS && shellRoute == ShellRoute.TABS,
                                            isModerator = isRepresentative,
                                            canSignModeration = canModerateIdentity,
                                            initialThreadId = null,
                                            onOpenThread = { id ->
                                                initialForumThread = id
                                                isInForum = true
                                            },
                                            onBack = { initialForumThread = null; classSection = ClassSection.CIRCULARS },
                                            onContextChange = { acaForumContext = it },
                                            onOpenAttachment = { remoteContent = it; localContent = null },
                                            onPrepareCalendar = { text ->
                                                assistantMode = AssistantMode.GENERAL
                                                acaOverlayStart = assistantMessages.size
                                                acaOverlay = true
                                                askAssistant("Prepara gli eventi da confermare da questa fonte:\n$text")
                                            },
                                            onCalendarChanged = { reloadCalendar() },
                                            onActivity = { contentActivity = it }
                                        )
                                    }
                                    ClassSection.BOARD -> {
                                        // Lo spinner a tutto schermo solo al primo caricamento: prima ogni
                                        // ricarica (dopo un commento, un cambio di stato) smontava la
                                        // bacheca, e con lei i commenti aperti e il voto appena dato.
                                        LoadableContent(
                                            isLoading = isProposalsLoading && !proposalsLoadedOnce,
                                            error = proposalsError,
                                            onRetry = { reloadProposals() }
                                        ) {
                                            val orderedProposals = remember(proposals, briefProposalId) {
                                                if (briefProposalId == null) proposals
                                                else proposals.sortedByDescending { it.id == briefProposalId }
                                            }
                                            BoardScreen(
                                                proposals = orderedProposals,
                                                focusProposalId = briefProposalId,
                                                currentUserId = user.id,
                                                isRepresentative = isRepresentative,
                                                canModerateIdentity = canModerateIdentity,
                                                unlockRequests = unlockRequests,
                                                onVote = { proposalId, voteType ->
                                                    coroutineScope.launch {
                                                        try {
                                                            AppContainer.proposalsRepository.vote(proposalId, voteType)
                                                        } catch (e: Exception) {
                                                            proposalsError = "Voto non riuscito: ${e.message}"
                                                        }
                                                    }
                                                },
                                                onChangeStatus = { proposalId, status, outcome ->
                                                    coroutineScope.launch {
                                                        try {
                                                            AppContainer.proposalsRepository.changeStatus(proposalId, status, outcome)
                                                            reloadProposals()
                                                        } catch (e: Exception) {
                                                            proposalsError = "Impossibile cambiare stato: ${e.message}"
                                                        }
                                                    }
                                                },
                                                onEdit = { proposalId, newTitle, newDescription ->
                                                    coroutineScope.launch {
                                                        try {
                                                            AppContainer.proposalsRepository.updateProposal(
                                                                proposalId = proposalId,
                                                                title = newTitle,
                                                                description = newDescription
                                                            )
                                                            reloadProposals()
                                                        } catch (e: Exception) {
                                                            proposalsError = "Modifica non riuscita: ${e.message}"
                                                        }
                                                    }
                                                },
                                                onCreateProposalClick = { showAddProposalDialog = true },
                                                onOpenAttachment = { remoteContent = it; localContent = null },
                                                onLoadComments = { proposalId ->
                                                    AppContainer.proposalsRepository.listComments(proposalId)
                                                },
                                                onAddComment = { proposalId, content, isAnonymous ->
                                                    AppContainer.proposalsRepository.addComment(proposalId, content, isAnonymous)
                                                    reloadProposals()
                                                },
                                                onRequestUnlock = { proposalId, commentId, reason ->
                                                    // Niente try/catch: la finestra mostra l'errore e
                                                    // lascia riprovare senza perdere il testo del motivo.
                                                    AppContainer.proposalsRepository.requestUnlock(proposalId, reason, commentId)
                                                    reloadProposals()
                                                },
                                                onApproveUnlock = { requestId ->
                                                    coroutineScope.launch {
                                                        try {
                                                            AppContainer.proposalsRepository.approveUnlock(requestId)
                                                            reloadProposals()
                                                        } catch (e: Exception) {
                                                            proposalsError = "Approvazione non riuscita: ${e.message}"
                                                        }
                                                    }
                                                },
                                                onRejectUnlock = { requestId ->
                                                    coroutineScope.launch {
                                                        try {
                                                            AppContainer.proposalsRepository.rejectUnlock(requestId)
                                                            reloadProposals()
                                                        } catch (e: Exception) {
                                                            proposalsError = "Operazione non riuscita: ${e.message}"
                                                        }
                                                    }
                                                },
                                                onDelete = { proposalId ->
                                                    coroutineScope.launch {
                                                        try {
                                                            AppContainer.proposalsRepository.delete(proposalId)
                                                            reloadProposals()
                                                        } catch (e: Exception) {
                                                            proposalsError = "Impossibile eliminare la proposta: ${e.message}"
                                                        }
                                                    }
                                                }
                                            )
                                        }
                                    }
                                }
                                }
                                if (!isClassSearchOpen) {
                                    if (AppTheme.liteEffects || AppTheme.reduceMotion) {
                                        renderClassSection(classSection)
                                    } else {
                                        androidx.compose.animation.Crossfade(
                                            targetState = classSection,
                                            animationSpec = androidx.compose.animation.core.tween(
                                                durationMillis = if (AppTheme.isGlass) 140 else 200
                                            ),
                                            label = "classSection"
                                        ) { section ->
                                            renderClassSection(section)
                                        }
                                    }
                                }
                            }
                            if (circularsPane) {
                                CircularDetailPane(
                                    circular = paneCircular,
                                    modifier = Modifier.weight(1f).fillMaxHeight()
                                ) { circular ->
                                    // Il back di sistema chiude la circolare nel pannello prima di
                                    // tornare alla Home (vedi il back delle tab qui sopra).
                                    circolareplus.platform.PlatformBackHandler(enabled = selectedTab == MainTab.CLASS) { paneCircular = null }
                                    circularDetailContent(circular) { paneCircular = null }
                                }
                            }
                            }
                        }
                        MainTab.POLLS -> {
                            val onCreatePoll: (() -> Unit)? = if (isRepresentative) {
                                {
                                    if (pollsSection == 1) showCreateRankingPollDialog = true
                                    else showCreatePollDialog = true
                                }
                            } else null
                            val renderRankingPolls: @Composable (Boolean) -> Unit = { isHistory ->
                                LoadableContent(
                                    isLoading = isRankingLoading && !rankingLoadedOnce,
                                    error = rankingError,
                                    onRetry = { rankingRefreshTrigger++ }
                                ) {
                                    val visibleRankingPolls = remember(rankingPolls, isHistory, briefRankingId) {
                                        val filtered = rankingPolls.filter { it.isClosed == isHistory }
                                        if (briefRankingId == null) filtered
                                        else filtered.sortedByDescending { it.id == briefRankingId }
                                    }
                                    RankingPollsScreen(
                                        polls = visibleRankingPolls,
                                        showingHistory = isHistory,
                                        totalStudents = rankingTotalStudents,
                                        isRepresentative = isRepresentative,
                                        submittingPollId = submittingRankingPollId,
                                        onSubmitRanking = { pollId, optionIds ->
                                            if (submittingRankingPollId == null) {
                                                submittingRankingPollId = pollId
                                                coroutineScope.launch {
                                                    try {
                                                        AppContainer.rankingPollsRepository.submitRanking(pollId, optionIds)
                                                        // Si rilegge dal server: è lui a calcolare la classifica
                                                        // della classe, che ora diventa visibile.
                                                        rankingRefreshTrigger++
                                                    } catch (e: Exception) {
                                                        rankingError = "Invio non riuscito: ${e.message}"
                                                    } finally {
                                                        submittingRankingPollId = null
                                                    }
                                                }
                                            }
                                        },
                                        onClosePoll = { pollId ->
                                            coroutineScope.launch {
                                                try {
                                                    AppContainer.rankingPollsRepository.closePoll(pollId)
                                                    rankingRefreshTrigger++
                                                } catch (e: Exception) {
                                                    rankingError = "Impossibile chiudere il sondaggio: ${e.message}"
                                                }
                                            }
                                        },
                                        onDeletePoll = { pollId ->
                                            coroutineScope.launch {
                                                try {
                                                    AppContainer.rankingPollsRepository.deletePoll(pollId)
                                                    rankingPolls = rankingPolls.filterNot { it.id == pollId }
                                                } catch (e: Exception) {
                                                    rankingError = "Impossibile eliminare: ${e.message}"
                                                }
                                            }
                                        },
                                        onCreatePoll = { showCreateRankingPollDialog = true }
                                    )
                                }
                            }
                            Box(modifier = Modifier.fillMaxSize()) {
                            Column(modifier = Modifier.fillMaxSize().background(AppTheme.BackgroundLight)) {
                                circolareplus.ui.screens.PollNavigation(
                                    section = pollsSection,
                                    showingHistory = false,
                                    onSectionChange = { pollsSection = it },
                                    onHistoryChange = { showPollHistory = it },
                                    onCreate = onCreatePoll
                                )
                                androidx.compose.animation.AnimatedContent(
                                    targetState = pollsSection,
                                    transitionSpec = {
                                        if (AppTheme.reduceMotion) {
                                            fadeIn(ailaFadeSpec(AilaDuration.Quick)) togetherWith fadeOut(ailaFadeSpec(AilaDuration.Quick))
                                        } else {
                                            val dir = if (targetState > initialState) 1 else -1
                                            (fadeIn(ailaFadeSpec(AilaDuration.Quick)) +
                                                slideInHorizontally(ailaMoveSpec(AilaDuration.Quick)) { dir * it / 16 }) togetherWith
                                                (fadeOut(ailaFadeSpec(AilaDuration.Quick)) +
                                                    slideOutHorizontally(ailaMoveSpec(AilaDuration.Quick)) { -dir * it / 16 })
                                        }
                                    },
                                    label = "pollsSection",
                                    modifier = Modifier.weight(1f).fillMaxWidth().clipToBounds()
                                ) { section ->
                                if (section == 1) {
                                    renderRankingPolls(false)
                                } else {
                                LoadableContent(
                                    isLoading = isPollLoading && !pollsLoadedOnce,
                                    error = pollError,
                                    onRetry = { pollsRefreshTrigger++ }
                                ) {
                                    val poll = currentPoll
                                    if (poll == null) {
                                        // Tipo esplicito: un lambda scritto direttamente dentro un "if"
                                        // come argomento nullable è ambiguo da leggere (e da inferire).
                                        val createPollAction: (() -> Unit)? =
                                            if (isRepresentative) {
                                                { showCreatePollDialog = true }
                                            } else {
                                                null
                                            }
                                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                                            circolareplus.ui.screens.SectionEmptyCard(
                                                title="Nessun sondaggio aperto",
                                                description=if(isRepresentative) "Tocca + per aprire un sondaggio." else "Le assegnazioni passate sono nello storico.",
                                                modifier=Modifier.padding(16.dp),
                                                icon={AppIcons.Poll(Modifier.size(28.dp),MaterialTheme.colorScheme.onSecondaryContainer)}
                                            )
                                        }
                                    } else {
                                        val pollSlots = remember(poll) {
                                            poll.slots.map { s ->
                                                SlotUiItem(
                                                    slotId = s.id,
                                                    dateLabel = s.slotDate,
                                                    subject = poll.subject,
                                                    capacity = s.capacity,
                                                    isMandatory = s.teacherMandatory,
                                                    currentVote = s.myVote?.let { InterrogationVoteType.fromScore(it) }
                                                )
                                            }
                                        }
                                        PollsScreen(
                                            subjectName = poll.subject,
                                            slots = pollSlots,
                                            sacrificeBonus = poll.mySacrificeBonus,
                                            usesGlobalAssignment = poll.assignmentAlgorithmVersion == "global-score-v1",
                                            canVote = poll.isTarget,
                                            isRepresentative = isRepresentative,
                                            onClosePoll = {
                                                // "Chiudi" = calcola subito le date anche se manca
                                                // qualcuno (chi non ha votato vale come Giallo ovunque):
                                                // il sondaggio passa nello Storico con il risultato pronto.
                                                coroutineScope.launch {
                                                    try {
                                                        AppContainer.pollsRepository.runAssignments(poll.id, force = true)
                                                        pollsRefreshTrigger++
                                                    } catch (e: CancellationException) {
                                                        throw e
                                                    } catch (e: Exception) {
                                                        pollError = "Impossibile chiudere il sondaggio: ${e.message}"
                                                    }
                                                }
                                            },
                                            onDeletePoll = {
                                                coroutineScope.launch {
                                                    try {
                                                        AppContainer.pollsRepository.deletePoll(poll.id)
                                                        pollsRefreshTrigger++
                                                    } catch (e: CancellationException) {
                                                        throw e
                                                    } catch (e: Exception) {
                                                        pollError = "Impossibile eliminare: ${e.message}"
                                                    }
                                                }
                                            },
                                            onCastVote = { slotId, voteType ->
                                                // Aggiornamento ottimistico: la selezione cambia subito,
                                                // la richiesta parte in background.
                                                //
                                                // **Il "balbettio" dei pulsanti veniva da qui**: dopo ogni
                                                // voto si ricaricava l'intero sondaggio dal server e si
                                                // sovrascriveva lo stato locale. Cambiando scelta due o tre
                                                // volte di fila, le risposte arrivavano in ordine sparso e
                                                // ognuna riportava indietro la selezione a un valore
                                                // precedente, finché l'ultima non vinceva. Ora la ricarica
                                                // non si fa più: lo stato locale è già quello giusto, e il
                                                // server viene riletto solo se la chiamata fallisce.
                                                val previousPoll = currentPoll
                                                currentPoll = currentPoll?.copy(
                                                    slots = currentPoll!!.slots.map {
                                                        if (it.id == slotId) it.copy(myVote = voteType.score) else it
                                                    }
                                                )
                                                coroutineScope.launch {
                                                    try {
                                                        AppContainer.pollsRepository.voteSlot(poll.id, slotId, voteType.score)
                                                    } catch (e: Exception) {
                                                        currentPoll = previousPoll
                                                        pollError = "Voto non registrato: ${e.message}"
                                                    }
                                                }
                                            },
                                            isSubmitted = submittedPollIds.contains(poll.id),
                                            submittedCount = pollProgress?.submittedCount ?: 0,
                                            totalStudents = pollProgress?.totalStudents ?: 0,
                                            closesAtLabel = pollProgress?.closesAt
                                                ?.let { circolareplus.util.formatDayMonth(it) }
                                                ?.takeIf { it.isNotBlank() },
                                            isExpired = pollProgress?.isExpired == true,
                                            isSubmitting = isSubmittingPoll,
                                            onSubmit = {
                                                // L'invio adesso arriva al server: è così che il
                                                // Rappresentante vede chi ha finito e che l'algoritmo
                                                // può partire quando hanno inviato tutti. Prima era solo
                                                // un interruttore sul telefono di chi votava.
                                                if (!isSubmittingPoll) {
                                                    isSubmittingPoll = true
                                                    coroutineScope.launch {
                                                        try {
                                                            val result = AppContainer.pollsRepository.submitVotes(poll.id)
                                                            AppContainer.settings.setPollSubmitted(poll.id, true)
                                                            submittedPollIds = submittedPollIds + poll.id
                                                            pollProgress = pollProgress?.copy(
                                                                hasSubmitted = true,
                                                                submittedCount = result.submittedCount,
                                                                totalStudents = result.totalStudents
                                                            )
                                                            // Se questo era l'ultimo invio mancante, il server ha già
                                                            // chiuso il sondaggio e calcolato le assegnazioni (vedi
                                                            // POST /:id/submit in polls.ts), ma qui lo si saprebbe solo
                                                            // ricaricando: senza questo refresh `allPolls`/`currentPoll`
                                                            // restavano quelli di prima, isCalculated risultava ancora
                                                            // falso lato client e il sondaggio restava "aperto" finché
                                                            // non si usciva e rientrava dalla schermata.
                                                            if (result.totalStudents > 0 && result.submittedCount >= result.totalStudents) {
                                                                pollsRefreshTrigger++
                                                            }
                                                        } catch (e: Exception) {
                                                            pollError = "Invio non riuscito: ${e.message}"
                                                        } finally {
                                                            isSubmittingPoll = false
                                                        }
                                                    }
                                                }
                                            },
                                            onReopen = {
                                                coroutineScope.launch {
                                                    try {
                                                        AppContainer.pollsRepository.withdrawSubmission(poll.id)
                                                        AppContainer.settings.setPollSubmitted(poll.id, false)
                                                        submittedPollIds = submittedPollIds - poll.id
                                                        pollProgress = pollProgress?.copy(
                                                            hasSubmitted = false,
                                                            submittedCount = (pollProgress?.submittedCount ?: 1) - 1
                                                        )
                                                    } catch (e: Exception) {
                                                        pollError = "Non sono riuscito ad annullare l'invio: ${e.message}"
                                                    }
                                                }
                                            }
                                        )
                                    }
                                }
                                }
                                }
                            }
                            if (showPollHistory) {
                                val historyTransition = remember {
                                    androidx.compose.animation.core.MutableTransitionState(false).apply { targetState = true }
                                }
                                val closePollHistory: () -> Unit = { historyTransition.targetState = false }
                                LaunchedEffect(historyTransition.isIdle, historyTransition.currentState, historyTransition.targetState) {
                                    if (historyTransition.isIdle && !historyTransition.currentState && !historyTransition.targetState) {
                                        showPollHistory = false
                                    }
                                }
                                androidx.compose.ui.window.Dialog(
                                    onDismissRequest = closePollHistory,
                                    properties = androidx.compose.ui.window.DialogProperties(
                                        dismissOnClickOutside = false,
                                        usePlatformDefaultWidth = false
                                    )
                                ) {
                                    Box(Modifier.fillMaxSize()) {
                                        androidx.compose.animation.AnimatedVisibility(
                                            visibleState = historyTransition,
                                            modifier = Modifier.fillMaxSize(),
                                            enter = when {
                                                AppTheme.reduceMotion -> fadeIn(ailaFadeSpec())
                                                AppTheme.liteEffects -> androidx.compose.animation.slideInVertically(ailaMoveSpec(AilaDuration.Quick)) { it }
                                                else -> androidx.compose.animation.slideInVertically(ailaMoveSpec(AilaDuration.Standard)) { it } + fadeIn(ailaFadeSpec(AilaDuration.Quick))
                                            },
                                            exit = when {
                                                AppTheme.reduceMotion -> fadeOut(ailaFadeSpec(AilaDuration.Quick))
                                                AppTheme.liteEffects -> androidx.compose.animation.slideOutVertically(ailaMoveSpec(AilaDuration.Quick)) { it }
                                                else -> androidx.compose.animation.slideOutVertically(ailaMoveSpec(AilaDuration.Quick)) { it } + fadeOut(ailaFadeSpec(AilaDuration.Quick))
                                            }
                                        ) {
                                            androidx.compose.runtime.CompositionLocalProvider(
                                                circolareplus.design.LocalBottomBarPadding provides 0.dp,
                                                circolareplus.design.LocalGlassPageMotion provides null
                                            ) {
                                                val glass = AppTheme.isGlass
                                                Surface(
                                                    color = if (glass) AppTheme.GlassBase else AppTheme.FullScreenDialogSurface,
                                                    modifier = Modifier.fillMaxSize().semantics { paneTitle = "Storico sondaggi" }
                                                ) {
                                                    Column(
                                                        modifier = Modifier.fillMaxSize()
                                                            .then(if (glass) Modifier.ailaGlassBackdrop() else Modifier)
                                                            .appSafeDrawingPadding()
                                                    ) {
                                                        circolareplus.ui.screens.PollNavigation(
                                                            section = pollsSection,
                                                            showingHistory = true,
                                                            onSectionChange = { pollsSection = it },
                                                            onHistoryChange = { open ->
                                                                if (open) showPollHistory = true else closePollHistory()
                                                            },
                                                            onCreate = onCreatePoll
                                                        )
                                                        androidx.compose.animation.AnimatedContent(
                                                            targetState = pollsSection,
                                                            transitionSpec = {
                                                                if (AppTheme.reduceMotion) {
                                                                    fadeIn(ailaFadeSpec(AilaDuration.Quick)) togetherWith fadeOut(ailaFadeSpec(AilaDuration.Quick))
                                                                } else {
                                                                    val dir = if (targetState > initialState) 1 else -1
                                                                    (fadeIn(ailaFadeSpec(AilaDuration.Quick)) +
                                                                        slideInHorizontally(ailaMoveSpec(AilaDuration.Quick)) { dir * it / 16 }) togetherWith
                                                                        (fadeOut(ailaFadeSpec(AilaDuration.Quick)) +
                                                                            slideOutHorizontally(ailaMoveSpec(AilaDuration.Quick)) { -dir * it / 16 })
                                                                }
                                                            },
                                                            label = "pollHistorySection",
                                                            modifier = Modifier.weight(1f).fillMaxWidth().clipToBounds()
                                                        ) { section ->
                                                            if (section == 1) {
                                                                renderRankingPolls(true)
                                                            } else {
                                                                PollHistoryScreen(
                                                                    loadAssignmentPreview = { pollId, basis -> AppContainer.pollsRepository.previewAssignments(pollId, basis) },
                                                                    publishRevision = { pollId, data ->
                                                                        AppContainer.pollsRepository.publishRevision(pollId, data.basis, requireNotNull(data.revisionToken))
                                                                        expandedResultsPollId = null
                                                                        pollsRefreshTrigger++
                                                                        reloadCalendar()
                                                                    },
                                                                    restoreRevision = { pollId, data ->
                                                                        AppContainer.pollsRepository.restoreRevision(pollId, requireNotNull(data.activeRevisionId), requireNotNull(data.revisionToken))
                                                                        expandedResultsPollId = null
                                                                        pollsRefreshTrigger++
                                                                        reloadCalendar()
                                                                    },
                                                                    polls = allPolls,
                                                                    canManage = isRepresentative,
                                                                    expandedPollId = expandedResultsPollId,
                                                                    isLoadingResults = isLoadingPollResults,
                                                                    resultsError = pollResultsError,
                                                                    assignments = pollAssignments,
                                                                    onToggleResults = { pollId ->
                                                                        expandedResultsPollId = if (expandedResultsPollId == pollId) null else pollId
                                                                    },
                                                                    onDelete = { pollId ->
                                                                        coroutineScope.launch {
                                                                            try {
                                                                                AppContainer.pollsRepository.deletePoll(pollId)
                                                                                if (expandedResultsPollId == pollId) expandedResultsPollId = null
                                                                                pollsRefreshTrigger++
                                                                            } catch (e: Exception) {
                                                                                pollResultsError = "Impossibile eliminare: ${e.message}"
                                                                            }
                                                                        }
                                                                    },
                                                                    loadCalendarSync = { pollId -> AppContainer.pollsRepository.previewCalendarSync(pollId) },
                                                                    syncCalendar = { pollId, data, selectedIds ->
                                                                        AppContainer.pollsRepository.syncCalendar(pollId, data.syncToken, selectedIds)
                                                                        reloadCalendar()
                                                                    },
                                                                    exportPdf = { pollId -> AppContainer.pollsRepository.exportAssignmentsPdf(pollId) }
                                                                )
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
                    }
                }
                // Sempre presente: le schermate "sopra" le scorrono sopra e la coprono (vedi
                // shellRoute). Si nasconde quando c'e' la tastiera, per non galleggiarci sopra.
                // Tablet e iPad: barra laterale a sinistra, sempre visibile (la tastiera non la
                // copre).
                if (useDesktopSidebar) {
                    DesktopNavigationSidebar(
                        selectedTab = selectedTab,
                        unreadTabs = unreadTabs,
                        onSelect = { selectedTab = it },
                        modifier = Modifier.align(Alignment.CenterStart)
                    )
                } else if (useRail) {
                    FloatingTabRail(
                        selectedTab = selectedTab,
                        unreadTabs = unreadTabs,
                        onSelect = { selectedTab = it },
                        hazeState = hazeState,
                        modifier = Modifier.align(Alignment.CenterStart)
                    )
                }
                if (!useRail) FloatingTabBarImeOverlay(
                    hidden = isVotingSocial || timetableOverlayVisible || (selectedTab == MainTab.POLLS && showPollHistory),
                    selectedTab = selectedTab,
                    unreadTabs = unreadTabs,
                    onSelect = { selectedTab = it },
                    dragPosition = tabBarDrag,
                    hazeState = hazeState,
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
                }
            }
        }
    }
        // Livello delle schermate "sopra" le tab (vedi shellRoute): se il dettaglio circolare si
        // apre da qui (Ricerca, Notifiche) anche questo livello fa il passo indietro.
        Box(
            modifier = Modifier.fillMaxSize().graphicsLayer {
                translationX = -size.width * circolareplus.design.ailaUnderlayShift * detailProgress.value
            }
        ) {
            androidx.compose.animation.AnimatedContent(
                targetState = shellRoute,
                transitionSpec = {
                    val forward = targetState.depth > initialState.depth
                    // Material con un'origine: container transform, disegnato dalla schermata
                    // stessa (ailaContainerReveal). Qui solo chi sta sopra e quanto dura.
                    val containerKey = if (forward) targetState else initialState
                    // Liquid Glass: lo scorrimento lo fa la schermata stessa (glassSlide), con lo
                    // sfondo fermo; qui solo chi sta sopra.
                    if (AppTheme.isGlass || largeOrigin(circolareplus.design.AilaContainerTransform.originOf(containerKey)) != null) {
                        (androidx.compose.animation.EnterTransition.None togetherWith
                            androidx.compose.animation.ExitTransition.None).apply {
                            targetContentZIndex = if (forward) 1f else -1f
                        }
                    } else if (targetState == ShellRoute.TABS) {
                        // Ritorno alle tab: sono gia' composte sotto, nello Scaffold, e riemergono
                        // da sole (shellProgress); qui solo la pagina che si chiude e svanisce.
                        ailaPushTransition(forward = forward)
                    } else {
                        // Material fra schermate ("shared axis Z"): le pagine si animano da se'
                        // (pagePresence e pageBehind, piu' sotto), partendo dopo i loro primi due
                        // fotogrammi. Con la "fade through" della transizione l'animazione partiva
                        // insieme al primo fotogramma, che per una schermata pesante come
                        // Impostazioni dura quanto tutta l'animazione: non si vedeva niente.
                        // Qui solo chi sta sopra e quanto resta composta la pagina che esce.
                        // Indietro sopra resta quella che si chiude: prima la pagina che tornava
                        // finiva disegnata sopra di lei e il ritorno era un taglio secco.
                        (androidx.compose.animation.EnterTransition.None togetherWith
                            fadeOut(tween(durationMillis = 1, delayMillis = MATERIAL_PAGE_HOLD_MS))).apply {
                            targetContentZIndex = if (forward) 1f else -1f
                        }
                    }
                },
                label = "shellRoute",
                modifier = Modifier.fillMaxSize()
            ) { route ->
            // Avanzamento del container transform di questa schermata: 0 = chiusa nell'elemento
            // di partenza, 1 = a tutto schermo. Legato alla transizione, che aspetta la fine.
            val containerOrigin = if (AppTheme.isGlass || route == ShellRoute.TABS) null
                else largeOrigin(circolareplus.design.AilaContainerTransform.originOf(route))
            val containerProgress = transition.animateFloat(
                // Aprendo la molla, chiudendo la curva a durata fissa (vedi ailaContainerCloseSpec).
                // In chiusura questa animazione serve solo a tenere viva la pagina: il disegno lo
                // guida closeProgress, a passo limitato (vedi animateContainerClose).
                transitionSpec = {
                    if (targetState == androidx.compose.animation.EnterExitState.PostExit) circolareplus.design.ailaContainerKeepAliveSpec()
                    else circolareplus.design.ailaContainerFloatSpring()
                },
                label = "containerTransform"
            ) { state -> if (state == androidx.compose.animation.EnterExitState.Visible) 1f else 0f }
            // Si espande solo entrando "in avanti" e si richiude solo tornando indietro da lei;
            // negli altri casi (es. resta sotto mentre se ne apre un'altra) resta intera.
            val revealing = route == circolareplus.design.AilaContainerTransform.lastForwardKey ||
                shellRoute.depth < route.depth
            // Apertura: parte solo dopo i primi due fotogrammi della pagina nuova. La prima volta
            // che una schermata si apre, comporla e disegnarla richiede un fotogramma lungo; se la
            // molla fosse gia' partita, la forma salterebbe avanti (il lag della prima apertura).
            // Cosi' quel lavoro si fa con la forma ancora ferma sul pulsante.
            val openProgress = remember {
                androidx.compose.animation.core.Animatable(
                    if (containerOrigin != null && transition.currentState == androidx.compose.animation.EnterExitState.PreEnter) 0f else 1f
                )
            }
            val closingNow = transition.targetState == androidx.compose.animation.EnterExitState.PostExit
            val closeProgress = remember { androidx.compose.animation.core.Animatable(1f) }
            // Stato vero (non un flag): la lambda dell'avanzamento lo LEGGE, quindi quando passa a
            // true il livello grafico si invalida e comincia a leggere closeProgress. Con un flag
            // semplice la lambda non si iscriveva mai a closeProgress e la forma restava ferma.
            val closeDriven = remember { mutableStateOf(false) }
            val explodeInfo = explode
            val explodeActive = !AppTheme.isGlass && route == ShellRoute.SEARCH && closingNow && explodeInfo != null
            val explodeProgress = remember { androidx.compose.animation.core.Animatable(0f) }
            LaunchedEffect(explodeActive) {
                if (explodeActive) explodeProgress.animateContainerOpen()
            }
            LaunchedEffect(closingNow) {
                if (!closingNow || containerOrigin == null || explodeActive) return@LaunchedEffect
                // Parte da dove la forma e' adesso (anche a meta' apertura), senza salti.
                closeProgress.snapTo(openProgress.value)
                closeDriven.value = true
                closeProgress.animateContainerClose()
            }
            // Material fra due schermate ("shared axis Z", vedi il transitionSpec qui sopra).
            // pagePresence: 1 = c'e', 0 = piccola e trasparente (prima di entrare, dopo essersi
            // chiusa). pageBehind: 1 = c'e' un'altra pagina aperta sopra, e questa e' un po'
            // ingrandita dietro di lei. Ingrandita, non rimpicciolita: cosi' copre sempre tutto lo
            // schermo e non lascia intravedere la Home sotto (il "glitch" di prima).
            // Le tab (route TABS) e il ritorno alle tab restano alla transizione di prima.
            val materialPage = !AppTheme.isGlass && route != ShellRoute.TABS
            val enteringNow = transition.currentState == androidx.compose.animation.EnterExitState.PreEnter
            val pagePresence = remember {
                androidx.compose.animation.core.Animatable(
                    if (materialPage && containerOrigin == null && enteringNow && navForward[0]) 0f else 1f
                )
            }
            val pageBehind = remember {
                androidx.compose.animation.core.Animatable(if (materialPage && enteringNow && !navForward[0]) 1f else 0f)
            }
            val isTopPage = route == shellRoute
            LaunchedEffect(isTopPage) {
                if (!materialPage) return@LaunchedEffect
                if (!isTopPage && shellRoute == ShellRoute.TABS) return@LaunchedEffect
                if (isTopPage && pagePresence.value == 1f && pageBehind.value == 0f) return@LaunchedEffect
                // Dopo i primi due fotogrammi: quello della pagina nuova puo' durare quanto
                // tutta l'animazione e se la mangerebbe.
                androidx.compose.runtime.withFrameNanos { }
                androidx.compose.runtime.withFrameNanos { }
                when {
                    isTopPage -> coroutineScope {
                        val enterDuration = if (acaChatOpening && route == ShellRoute.ASSISTANT) 620 else MATERIAL_PAGE_ENTER_MS
                        launch { pagePresence.animateTo(1f, tween(enterDuration, easing = MaterialEmphasizedDecelerate)) }
                        launch { pageBehind.animateTo(0f, tween(enterDuration, easing = MaterialEmphasizedDecelerate)) }
                    }
                    // Se n'e' aperta un'altra sopra: questa si allontana appena, dietro di lei.
                    navForward[0] -> pageBehind.animateTo(1f, tween(MATERIAL_PAGE_ENTER_MS, easing = MaterialEmphasizedDecelerate))
                    // Si sta chiudendo: rimpicciolisce e svanisce sopra quella che torna.
                    else -> pagePresence.animateTo(0f, tween(MATERIAL_PAGE_EXIT_MS, easing = androidx.compose.animation.core.FastOutSlowInEasing))
                }
            }
            LaunchedEffect(Unit) {
                if (openProgress.value < 1f) {
                    // Parte quando la pagina nuova ha smesso di lavorare, e va a passo limitato:
                    // un fotogramma lungo non fa saltare la forma (vedi animateContainerOpen).
                    circolareplus.design.awaitCalmFrames()
                    openProgress.animateContainerOpen()
                    // Solo se la pagina e' ancora quella aperta (non si e' gia' tornati indietro).
                    if (transition.targetState == androidx.compose.animation.EnterExitState.Visible) shellRevealDone.value = true
                }
            }
            // Liquid Glass, push alla iOS: posizione del contenuto in frazioni di larghezza
            // (0 = al suo posto, 1 = fuori a destra, -1/3 = scivolato sotto quella nuova). Lo
            // sfondo a macchie invece resta fermo e allineato a quello sotto: prima scorreva
            // insieme alla pagina e per un attimo si vedeva lo sfondo "cambiare".
            val forwardNow = navForward[0]
            // Keep the entry origin stable when a back navigation changes the global direction.
            val enteredForward = remember { forwardNow }
            val glassSlide = if (AppTheme.isGlass && route != ShellRoute.TABS) transition.animateFloat(
                transitionSpec = {
                    if (acaChatOpening && targetState == androidx.compose.animation.EnterExitState.Visible && route == ShellRoute.ASSISTANT)
                        tween(620, easing = MaterialEmphasizedDecelerate)
                    else circolareplus.design.ailaNavigationSpring()
                },
                label = "glassPush"
            ) { state ->
                when (state) {
                    androidx.compose.animation.EnterExitState.Visible -> 0f
                    androidx.compose.animation.EnterExitState.PreEnter -> if (enteredForward) 1f else -circolareplus.design.ailaUnderlayShift
                    androidx.compose.animation.EnterExitState.PostExit -> if (forwardNow) -circolareplus.design.ailaUnderlayShift else 1f
                }
            } else null
            // Fondo pieno: durante il push la schermata sopra non deve lasciar intravedere
            // quella sotto.
            Box(
                modifier = if (route == ShellRoute.TABS) Modifier.fillMaxSize() else Modifier
                    // Pagina in uscita: non prende piu' i tocchi mentre si chiude.
                    .ailaNoTouchWhile(route != shellRoute)
                    .fillMaxSize()
                    .graphicsLayer {
                        val p = pagePresence.value
                        val b = pageBehind.value
                        if (p < 1f || b > 0f) {
                            // La dissolvenza finisce prima della crescita: la pagina e' gia' leggibile
                            // mentre si sta ancora posando.
                            alpha = (p / 0.6f).coerceIn(0f, 1f)
                            // Le durate e la curva restano tarate a mano (MATERIAL_PAGE_*), ma con
                            // "Riduci movimento" la pagina non cresce e non si allontana: solo la
                            // dissolvenza. pageBehind allora non cambia nulla a schermo.
                            if (!AppTheme.reduceMotion) {
                                val scale = (MATERIAL_PAGE_SMALL + (1f - MATERIAL_PAGE_SMALL) * p) *
                                    (1f + (MATERIAL_PAGE_BEHIND - 1f) * b)
                                scaleX = scale
                                scaleY = scale
                            }
                        }
                    }
                    .then(
                        if (explodeActive && explodeInfo != null) Modifier.ailaExplodeOut(
                            progress = { explodeProgress.value },
                            origin = explodeInfo.origin,
                            color = explodeInfo.color
                        ) else Modifier
                    )
                    .then(
                        if (containerOrigin != null) Modifier.ailaContainerReveal(
                            // Il minimo dei due: aprendo comanda openProgress (in ritardo di due
                            // fotogrammi), chiudendo la curva della transizione, senza salti se si
                            // torna indietro a meta' apertura.
                            progress = {
                                if (!revealing || explodeActive) 1f
                                else if (closingNow && closeDriven.value) closeProgress.value
                                else openProgress.value
                            },
                            origin = containerOrigin,
                            containerColor = AppTheme.CardSurface,
                            pageColor = AppTheme.BackgroundLight,
                            closing = { transition.targetState == androidx.compose.animation.EnterExitState.PostExit }
                        )
                            // La pagina in un suo livello: a ogni fotogramma si ridisegna solo la
                            // forma che cresce, il contenuto e' gia' pronto e si ricopia com'e'
                            // (niente scatti su schermate pesanti come Impostazioni).
                            .graphicsLayer {}
                        else Modifier
                    )
                    // Material: fondo pieno, copre le tab sotto. Liquid Glass: pagina trasparente
                    // che scorre sullo sfondo fermo dell'app, mentre quella di prima esce dall'altro
                    // lato (vedi glassSlide e ailaUnderlayShift).
                    .then(
                        when {
                            route == ShellRoute.ASSISTANT -> Modifier.background(assistantSurfacePalette().canvasBg)
                            AppTheme.isGlass -> Modifier
                            else -> Modifier.background(AppTheme.BackgroundLight)
                        }
                    )
                    .then(
                        if (glassSlide != null) Modifier.graphicsLayer {
                            val v = glassSlide.value
                            if (AppTheme.reduceMotion) {
                                // "Riduci movimento": niente scorrimento, la stessa corsa diventa una
                                // dissolvenza (0 = visibile; 1 o -ailaUnderlayShift = sparita).
                                val travel = if (v < 0f) circolareplus.design.ailaUnderlayShift else 1f
                                alpha = (1f - kotlin.math.abs(v) / travel).coerceIn(0f, 1f)
                            } else {
                                translationX = v * size.width
                            }
                        } else Modifier
                    )
                    .then(
                        if (route == ShellRoute.ASSISTANT) Modifier.appImePadding()
                        else Modifier.appSafeDrawingPadding()
                    )
                    // Prende i tocchi: sotto c'e' lo Scaffold con le tab, che non deve riceverli.
                    .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }
            ) {
            // Schermi larghi: le schermate con due colonne (Impostazioni, Profilo, Scheda classe,
            // Notifiche, Ricerca) arrivano a MaxWideContentWidth; l'Assistente resta una chat
            // a colonna singola.
            Box(modifier = Modifier.fillMaxHeight().then(
                if (twoPane && route != ShellRoute.ASSISTANT) Modifier.appContentWidth(circolareplus.design.MaxWideContentWidth)
                else Modifier.appContentWidth()
            )) {
            // Le schermate a pieno schermo (Profilo, Impostazioni, Notifiche, Ricerca, Scheda classe)
            // hanno un ramo a due colonne per i tablet, ma lo leggono da LocalWideLayout, che qui
            // non era impostato (lo e' solo dentro le tab): su un iPad restavano una colonna sola
            // stirata a tutta larghezza.
            androidx.compose.runtime.CompositionLocalProvider(circolareplus.design.LocalWideLayout provides twoPane) {
            when (route) {
                ShellRoute.LOCAL_FILES -> {
                    LocalFilesScreen(onBack = {
                        isInLocalFiles = false
                        if (filesOpenedFromSettings) { filesOpenedFromSettings = false; isInSettingsScreen = true }
                    }, onOpen = { localContent = it; remoteContent = null })
                }
                ShellRoute.ACA -> {
                    circolareplus.platform.PlatformBackHandler(enabled = route == shellRoute) { isInAcaHub = false }
                    AcaHubScreen(
                        onBack = { isInAcaHub = false },
                        onOpenAssistant = { isInAcaHub = false; isInAssistantScreen = true },
                        onOpenForum = { isInAcaHub = false; classSection = ClassSection.PERE; selectedTab = MainTab.CLASS },
                        onOpenContent = { localContent = it; remoteContent = null },
                        onStudyPlan = { isInAcaHub = false; isInAssistantScreen = true; askAssistant("Prepara un piano di studio basato sui miei impegni reali") },
                        onOpenLocalFiles = { filesOpenedFromSettings = false; isInLocalFiles = true },
                        onOpenAiSettings = { isInSettingsScreen = true; isInAiSettings = true }
                    )
                }
                ShellRoute.FORUM -> {
                    ForumScreen(
                        onContextChange = { acaForumContext = it },
                        isModerator = isRepresentative,
                        canSignModeration = canModerateIdentity,
                        initialThreadId = initialForumThread,
                        exitOnBackFromThread = initialForumThread != null,
                        onBack = { isInForum = false; initialForumThread = null },
                        onOpenAttachment = { remoteContent = it; localContent = null },
                        onOpenAca = { prompt ->
                            assistantMode = AssistantMode.GENERAL
                            acaOverlayStart = assistantMessages.size
                            acaResponsePresented = false
                            acaOverlay = true
                            if (!prompt.isNullOrBlank()) {
                                askAssistant(prompt, acaForumContext)
                            }
                        },
                        onPrepareCalendar = { text ->
                            assistantMode = AssistantMode.GENERAL
                            acaOverlayStart = assistantMessages.size
                            acaResponsePresented = false
                            acaOverlay = true
                            askAssistant("Prepara gli eventi da confermare da questa fonte:\n$text", acaForumContext)
                        },
                        onCalendarChanged = { reloadCalendar() },
                        onActivity = { contentActivity = it }
                    )
                }
                ShellRoute.CONTENT -> {
                    circolareplus.platform.PlatformBackHandler(enabled = route == shellRoute) { localContent = null; remoteContent = null }
                    ContentPreviewScreen(
                        onContextChange={acaDocumentContext=it},content=localContent,attachment=remoteContent,
                        onBack={localContent=null;remoteContent=null})
                }
                ShellRoute.PRIVACY -> {
                    circolareplus.platform.PlatformBackHandler(enabled = route == shellRoute) { isInPrivacySettingsScreen = false }
                    PrivacySettingsScreen(
                        acceptedVersion = user.privacyAcceptedVersion,
                        analyticsEnabled = user.analyticsEnabled,
                        onToggleAnalytics = { enabled ->
                            val updated = AppContainer.authRepository.setAnalyticsEnabled(enabled)
                            currentUser = user.copy(analyticsEnabled = updated)
                            AppContainer.analytics.setUserEnabled(updated)
                        },
                        onBackClick = { isInPrivacySettingsScreen = false }
                    )
                }
                ShellRoute.BACKGROUND_DEBUG -> {
                    circolareplus.platform.PlatformBackHandler(enabled = route == shellRoute) { isInBackgroundDebugScreen = false }
                    BackgroundDebugScreen(
                        isSupported = circolareplus.platform.isBackgroundRefreshSupported(),
                        readLog = { AppContainer.settings.backgroundLog },
                        onClearLog = { AppContainer.settings.clearBackgroundLog() },
                        onSimulate = { circolareplus.platform.simulateBackgroundWakeUp() },
                        readBookmark = { AppContainer.settings.bgLastCircularNumber },
                        onRewindBookmark = { circolareplus.platform.rewindBackgroundBookmark() },
                        onBackClick = { isInBackgroundDebugScreen = false }
                    )
                }
                ShellRoute.SETTINGS -> {
                    circolareplus.platform.PlatformBackHandler(enabled = route == shellRoute) { if (isInAiSettings) isInAiSettings = false else isInSettingsScreen = false }
                    SettingsScreen(
                        aiOnly = isInAiSettings,
                        onOpenLocalFiles = { filesOpenedFromSettings = true; isInSettingsScreen = false; isInLocalFiles = true },
                        onOpenAiSettings = { isInAiSettings = true },
                        isRepresentative = isRepresentative,
                        subjectColorsEnabled = run { subjectColorsRevision; AppContainer.settings.subjectColorsEnabled },
                        onSubjectColorsEnabledChange = { enabled ->
                            AppContainer.settings.subjectColorsEnabled = enabled
                            subjectColorsRevision++
                        },
                        daySelectorColorsEnabled = run { subjectColorsRevision; AppContainer.settings.daySelectorColorsEnabled },
                        onDaySelectorColorsEnabledChange = { enabled ->
                            AppContainer.settings.daySelectorColorsEnabled = enabled
                            subjectColorsRevision++
                        },
                        subjectColorOverrides = run { subjectColorsRevision; AppContainer.settings.subjectColorOverrides },
                        onSubjectColorChange = { key, color ->
                            val overrides = AppContainer.settings.subjectColorOverrides.toMutableMap()
                            if (color == null) overrides.remove(key) else overrides[key] = color
                            AppContainer.settings.subjectColorOverrides = overrides
                            subjectColorsRevision++
                        },
                        seatMapDummiesMenuEnabled = run {
                            seatMapSettingsRevision
                            AppContainer.settings.isSeatMapDummiesMenuEnabled
                        },
                        onSeatMapDummiesMenuChange = { enabled ->
                            AppContainer.settings.isSeatMapDummiesMenuEnabled = enabled
                            seatMapSettingsRevision++
                        },
                        // Numero della build e commit: dice quale APK e' davvero installato.
                        appVersion = circolareplus.platform.appVersionName(),
                        apiKey = run {
                            apiKeyRevision
                            AppContainer.settings.userAiApiKey
                        },
                        onSaveApiKey = { newKey ->
                            AppContainer.settings.userAiApiKey = newKey
                            apiKeyRevision++
                        },
                        onTestApiKey = { key ->
                            // Si costruisce un classificatore con la chiave appena digitata, non
                            // con quella salvata: così si può provare una chiave prima di salvarla.
                            circolareplus.ai.PolicyAiClassifier(circolareplus.ai.ClientSideAiClassifier(userApiKey = key), "EXTERNAL").testConfiguration()
                        },
                        isDarkMode = AppTheme.isDarkMode,
                        onDarkModeChange = { enabled ->
                            AppTheme.isDarkMode = enabled
                            AppContainer.settings.isDarkMode = enabled
                        },
                        uiStyle = AppTheme.uiStyle,
                        onUiStyleChange = { style ->
                            AppTheme.uiStyle = style
                            AppContainer.settings.uiStyleKey = style.key
                        },
                        secondaryAccent = AppTheme.secondaryAccent,
                        onSecondaryAccentChange = { AppTheme.secondaryAccent=it;AppContainer.settings.secondaryAccentKey=it.key },
                        tertiaryAccent = AppTheme.tertiaryAccent,
                        onTertiaryAccentChange = { AppTheme.tertiaryAccent=it;AppContainer.settings.tertiaryAccentKey=it.key },
                        accent = AppTheme.accent,
                        onAccentChange = { accent ->
                            AppTheme.accent = accent
                            AppContainer.settings.accentKey = accent.key
                        },
                        isNotificationKindEnabled = { kind ->
                            AppContainer.settings.isNotificationKindEnabled(kind.key) &&
                                (kind != NotificationKind.BOARD || currentProfile?.notificationBoardEnabled != false)
                        },
                        onNotificationKindChange = { kind, enabled ->
                            AppContainer.settings.setNotificationKindEnabled(kind.key, enabled)
                            if (kind == NotificationKind.BOARD) {
                                currentProfile = currentProfile?.copy(notificationBoardEnabled = enabled)
                                coroutineScope.launch {
                                    try { AppContainer.authRepository.toggleBoardNotifications(enabled) }
                                    catch (e: CancellationException) { throw e }
                                    catch (_: Exception) {}
                                }
                            }
                            syncPushPreferences()
                        },
                        systemNotificationsEnabled = AppContainer.settings.isSystemNotificationsEnabled,
                        onToggleSystemNotifications = { enabled ->
                            AppContainer.settings.isSystemNotificationsEnabled = enabled
                            syncPushPreferences()
                        },
                        localAiEnabled = run { apiKeyRevision; AppContainer.settings.isLocalAiEnabled },
                        onLocalAiEnabledChange = { enabled ->
                            AppContainer.settings.isLocalAiEnabled = enabled
                            apiKeyRevision++
                        },
                        aiProvider = AppContainer.settings.aiProvider,
                        onAiProviderChange = { provider ->
                            AppContainer.settings.aiProvider = provider
                            apiKeyRevision++
                        },
                        compatibleAiFormat = AppContainer.settings.compatibleAiFormat,
                        compatibleAiBaseUrl = run { apiKeyRevision; AppContainer.settings.compatibleAiBaseUrl },
                        compatibleAiModel = run { apiKeyRevision; AppContainer.settings.compatibleAiModel },
                        compatibleAiApiKey = run { apiKeyRevision; AppContainer.settings.compatibleAiApiKey },
                        onCompatibleAiFormatChange = { format ->
                            AppContainer.settings.compatibleAiFormat = format
                            AppContainer.settings.aiProvider = if (format == "GOOGLE") "GOOGLE_AI_STUDIO" else "COMPATIBLE_API"
                            apiKeyRevision++
                        },
                        onSaveCompatibleAiSettings = { format, baseUrl, model, key ->
                            AppContainer.settings.compatibleAiFormat = format
                            AppContainer.settings.aiProvider = if (format == "GOOGLE") "GOOGLE_AI_STUDIO" else "COMPATIBLE_API"
                            AppContainer.settings.compatibleAiBaseUrl = baseUrl
                            AppContainer.settings.compatibleAiModel = model
                            AppContainer.settings.compatibleAiApiKey = key
                            if (format == "GOOGLE") {
                                AppContainer.settings.userAiApiKey = key
                            }
                            apiKeyRevision++
                        },
                        onTestCompatibleAi = { format, baseUrl, model, key ->
                            if (format == "GOOGLE") {
                                circolareplus.ai.PolicyAiClassifier(circolareplus.ai.ClientSideAiClassifier(userApiKey = key), "EXTERNAL").testConfiguration()
                            } else {
                                circolareplus.ai.PolicyAiClassifier(circolareplus.ai.CompatibleApiAiClassifier(
                                    format = circolareplus.ai.CompatibleAiFormat.fromId(format),
                                    baseUrl = baseUrl, apiKey = key, model = model
                                ), "EXTERNAL").testConfiguration()
                            }
                        },
                        // Calcolati una volta sola: prima si rileggevano (memoria del telefono,
                        // AICore di sistema, catalogo) a ogni ridisegno delle Impostazioni, anche
                        // durante l'animazione d'ingresso e lo scorrimento: da qui lo stuttering.
                        localAiUnavailableReason = remember { circolareplus.ai.onDeviceAiUnavailableReason() },
                        showLocalAiSection = remember { circolareplus.ai.isOnDeviceAiOfferedHere() },
                        deviceRamMb = remember { circolareplus.ai.totalDeviceRamMb() },
                        localModels = remember {
                            circolareplus.ai.LocalAiCatalog.selectableFor(circolareplus.ai.totalDeviceRamMb())
                        },
                        selectedLocalModelId = remember(assistantSelectionRevision) { AppContainer.selectedLocalModel().id },
                        onSelectLocalModel = { model ->
                            AppContainer.settings.localAiModelId = model.id
                            // Il motore tiene in memoria il modello caricato in precedenza: se
                            // non lo si scarica, la prima classificazione dopo il cambio userebbe
                            // ancora quello vecchio.
                            AppContainer.localLlm.unload()
                            assistantSelectionRevision++
                            apiKeyRevision++
                        },
                        isLocalModelInstalled = { model ->
                            AppContainer.localModelStore.isInstalled(model)
                        },
                        downloadLocalModel = { model, onProgress ->
                            when (val result = AppContainer.localModelStore.download(model, onProgress)) {
                                is circolareplus.ai.ModelDownloadState.Installed ->
                                    "${model.displayName} è pronto. Le prossime circolari verranno " +
                                        "analizzate sul telefono, anche senza connessione."
                                is circolareplus.ai.ModelDownloadState.Failed -> result.reason
                                else -> "Download non completato."
                            }
                        },
                        onCancelLocalModelDownload = { model ->
                            AppContainer.localModelStore.cancelDownload(model)
                        },
                        onDeleteLocalModel = { model ->
                            AppContainer.localLlm.unload()
                            AppContainer.localModelStore.delete(model)
                        },
                        // Una volta sola all'apertura: scorre la cartella dei modelli sul disco, e
                        // prima lo faceva a ogni ridisegno delle Impostazioni (stuttering).
                        orphanModelBytes = remember { AppContainer.localModelStore.orphanBytes() },
                        onDeleteOrphanModels = { AppContainer.localModelStore.deleteOrphans() },
                        onTestLocalModel = {
                            val model = AppContainer.selectedLocalModel()
                            circolareplus.ai.PolicyAiClassifier(circolareplus.ai.LocalAiClassifier(
                                model = model, modelPath = AppContainer.localModelStore.installedPath(model),
                                llm = AppContainer.localLlm, aiCoreCooldown = AppContainer.aiCoreCooldown
                            ), "LOCAL").testConfiguration()
                        },
                        showDebugMenu = debugMenuUnlocked || circolareplus.platform.isDebugBuild(),
                        onUnlockDebugMenu = {
                            AppContainer.settings.isDebugMenuEnabled = true
                            debugMenuUnlocked = true
                        },
                        onOpenBackgroundDebug = { isInBackgroundDebugScreen = true },
                        onOpenPrivacySettings = { isInPrivacySettingsScreen = true },
                        onBackClick = { if (isInAiSettings) isInAiSettings = false else isInSettingsScreen = false }
                    )
                }
                ShellRoute.PROFILE -> {
                    circolareplus.platform.PlatformBackHandler(enabled = route == shellRoute) { isInProfileScreen = false }
                    Column(modifier = Modifier.fillMaxSize()) {
                        ScreenBackBar(title = "Profilo", onBackClick = { isInProfileScreen = false })
                        ProfileScreen(
                            user = user,
                            showHeader = false,
                            profile = profile,
                            userAiApiKey = run {
                                apiKeyRevision // dipendenza esplicita: rilegge dopo un salvataggio
                                AppContainer.settings.userAiApiKey
                            },
                            onOpenSettings = {
                                isInPrivacySettingsScreen = false
                                isInBackgroundDebugScreen = false
                                isInSettingsScreen = true
                            },
                            onLogoutClick = {
                                // Toglie il token push dal server (con la sessione ancora valida)
                                // e poi chiude quella locale, dati dell'account compresi.
                                AppContainer.authRepository.signOut(AppContainer.fcmRepository, currentPushPlatform())
                                assistantMessages.clear()
                                assistantConversations = emptyList()
                                // Analisi (della classe dell'account) e campanella restano in memoria
                                // oltre il login: chi entra dopo ricomincia dai propri.
                                classifications.clear()
                                notificationLog = emptyList()
                                isInProfileScreen = false
                                currentUser = null
                                currentProfile = null
                            },
                            onDeleteAccount = { password ->
                                try {
                                    AppContainer.authRepository.deleteAccount(password)
                                    // Il token push resta valido solo finche' esiste l'utente: il
                                    // server lo ha gia' cancellato a cascata, qui basta uscire.
                                    assistantMessages.clear()
                                    assistantConversations = emptyList()
                                    classifications.clear()
                                    notificationLog = emptyList()
                                    isInProfileScreen = false
                                    currentUser = null
                                    currentProfile = null
                                    null
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: circolareplus.data.remote.ApiException) {
                                    e.message ?: "Eliminazione non riuscita."
                                } catch (e: Exception) {
                                    "Impossibile eliminare l'account: controlla la connessione e riprova."
                                }
                            }
                        )
                    }
                }
                ShellRoute.CLASS_ROSTER -> {
                    circolareplus.platform.PlatformBackHandler(enabled = route == shellRoute) { isInClassRosterScreen = false }
                    Column(modifier = Modifier.fillMaxSize()) {
                        ScreenBackBar(title = "Classe", onBackClick = { isInClassRosterScreen = false })
                        if (isRepresentative) {
                            circolareplus.design.AilaSegmentedTabs(
                                labels = listOf("Elenco", "Gestione"),
                                selectedIndex = if (showClassManagement) 1 else 0,
                                onSelect = { showClassManagement = it == 1 },
                                modifier = Modifier.fillMaxWidth().padding(horizontal = AppTheme.Space16, vertical = AppTheme.Space8)
                            )
                        }
                        if (isRepresentative && showClassManagement && classRosterActionError != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = AppTheme.Space16, vertical = AppTheme.Space8)
                                    .clip(RoundedCornerShape(AppTheme.SmallElementRadius))
                                    .background(AppTheme.TintRed)
                                    .clickable { classRosterActionError = null }
                                    .padding(AppTheme.Space12),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    AppIcons.Warning(modifier = Modifier.size(15.dp), color = AppTheme.TintRedInk)
                                    Spacer(modifier = Modifier.width(AppTheme.Space8))
                                    Text(
                                        text = "$classRosterActionError",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = AppTheme.TintRedInk
                                    )
                                }
                                AppIcons.Close(modifier = Modifier.size(15.dp), color = AppTheme.TintRedInk)
                            }
                        }
                        LoadableContent(isLoading = isClassRosterLoading, error = classRosterError, onRetry = { classRosterRetry++ }) {
                            if (!isRepresentative || !showClassManagement) {
                                circolareplus.ui.screens.ClassDirectoryScreen(classDirectory)
                                return@LoadableContent
                            }
                            ClassRosterScreen(
                                entries = classRosterEntries,
                                currentUserId = user.id,
                                disciplinePairs = disciplinePairs,
                                onAddDisciplinePair = { studentA, studentB, duration ->
                                    coroutineScope.launch {
                                        try {
                                            AppContainer.ratingsRepository.addDisciplinePair(studentA, studentB, duration)
                                            disciplinePairs = AppContainer.ratingsRepository.listDisciplinePairs()
                                        } catch (e: CancellationException) {
                                            throw e
                                        } catch (e: Exception) {
                                            classRosterActionError = "Coppia non salvata: ${e.message}"
                                        }
                                    }
                                },
                                onUpdateDisciplinePair = { id, studentA, studentB, duration ->
                                    coroutineScope.launch {
                                        try {
                                            AppContainer.ratingsRepository.updateDisciplinePair(id, studentA, studentB, duration)
                                            disciplinePairs = AppContainer.ratingsRepository.listDisciplinePairs()
                                        } catch (e: CancellationException) {
                                            throw e
                                        } catch (e: Exception) {
                                            classRosterActionError = "Coppia non aggiornata: ${e.message}"
                                        }
                                    }
                                },
                                onRemoveDisciplinePair = { id ->
                                    val previous = disciplinePairs
                                    disciplinePairs = disciplinePairs.filter { it.id != id }
                                    coroutineScope.launch {
                                        try {
                                            AppContainer.ratingsRepository.removeDisciplinePair(id)
                                        } catch (e: CancellationException) {
                                            throw e
                                        } catch (e: Exception) {
                                            disciplinePairs = previous
                                            classRosterActionError = "Coppia non rimossa: ${e.message}"
                                        }
                                    }
                                },
                                onDidacticChange = { studentId, value ->
                                    val previous = classRosterEntries
                                    classRosterEntries = classRosterEntries.map {
                                        if (it.studentId == studentId) it.copy(didactic = value) else it
                                    }
                                    coroutineScope.launch {
                                        try {
                                            AppContainer.ratingsRepository.setRating(studentId, value, null)
                                        } catch (e: Exception) {
                                            classRosterEntries = previous
                                            classRosterActionError = "Valutazione non salvata: ${e.message}"
                                        }
                                    }
                                },
                                onBehaviorChange = { studentId, value ->
                                    val previous = classRosterEntries
                                    classRosterEntries = classRosterEntries.map {
                                        if (it.studentId == studentId) it.copy(behavior = value) else it
                                    }
                                    coroutineScope.launch {
                                        try {
                                            AppContainer.ratingsRepository.setRating(studentId, null, value)
                                        } catch (e: Exception) {
                                            classRosterEntries = previous
                                            classRosterActionError = "Valutazione non salvata: ${e.message}"
                                        }
                                    }
                                },
                                onSecurityGuardChange = { studentId, enabled ->
                                    val previous = classRosterEntries
                                    // Una sola Guardia per classe: sceglierne una toglie la precedente.
                                    classRosterEntries = classRosterEntries.map {
                                        it.copy(
                                            isSecurityGuard = if (it.studentId == studentId) enabled
                                            else if (enabled) false else it.isSecurityGuard
                                        )
                                    }
                                    coroutineScope.launch {
                                        try {
                                            AppContainer.proposalsRepository.setSecurityGuard(if (enabled) studentId else null)
                                        } catch (e: Exception) {
                                            classRosterEntries = previous
                                            classRosterActionError = "Guardia non salvata: ${e.message}"
                                        }
                                    }
                                },
                                onPriorityPassChange = { studentId, enabled ->
                                    val previous = classRosterEntries
                                    classRosterEntries = classRosterEntries.map {
                                        if (it.studentId == studentId) it.copy(priorityPass = enabled) else it
                                    }
                                    coroutineScope.launch {
                                        try {
                                            AppContainer.ratingsRepository.setPriorityPass(studentId, enabled)
                                        } catch (e: Exception) {
                                            classRosterEntries = previous
                                            classRosterActionError = "Priority Pass non salvato: ${e.message}"
                                        }
                                    }
                                },
                                onHeightChange = { studentId, heightCm ->
                                    val previous = classRosterEntries
                                    classRosterEntries = classRosterEntries.map {
                                        if (it.studentId == studentId) it.copy(heightCm = heightCm) else it
                                    }
                                    coroutineScope.launch {
                                        try {
                                            AppContainer.usersRepository.setStudentHeight(studentId, heightCm)
                                        } catch (e: CancellationException) {
                                            throw e
                                        } catch (e: Exception) {
                                            classRosterEntries = previous
                                            classRosterActionError = "Altezza non salvata: ${e.message}"
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
                ShellRoute.ASSISTANT -> {
                    // Indietro da una conversazione torna alla schermata iniziale dell'Assistant
                    // (marchio e ultime chat), non a quella da cui si e' arrivati: la conversazione
                    // e' gia' nello storico. Solo da li' si esce.
                    val assistantBack = {
                        acaChatDraft="";acaChatContext=""
                        if (assistantMessages.isNotEmpty()) {
                            assistantMessages.clear()
                            assistantConversationId = "c${currentTimeMillis()}"
                        } else {
                            isInAssistantScreen = false
                            isInAcaHub = false
                        }
                    }
                    circolareplus.platform.PlatformBackHandler(enabled = route == shellRoute) { assistantBack() }
                    val assistantSettings = AppContainer.settings
                    val currentAssistantProvider = remember(apiKeyRevision) {
                        AiProvider.fromId(assistantSettings.aiProvider)
                    }
                    val currentLocalModel = remember(apiKeyRevision, assistantSelectionRevision) { AppContainer.selectedLocalModel() }
                    val currentHasGoogleKey = remember(apiKeyRevision) { assistantSettings.userAiApiKey.isNotBlank() }
                    val compatibleFormat = remember(apiKeyRevision) { assistantSettings.compatibleAiFormat }
                    val configuredProviders = remember(apiKeyRevision) {
                        CompatibleAiFormat.entries.mapNotNull { format ->
                            val endpoint = assistantSettings.compatibleAiBaseUrlFor(format.id)
                            val hasKey = assistantSettings.compatibleAiApiKeyFor(format.id).isNotBlank()
                            if (hasKey && (format != CompatibleAiFormat.GOOGLE || endpoint.isNotBlank())) {
                                format.id to format.providerName(endpoint)
                            } else null
                        }.toMap()
                    }
                    val modelId = remember(currentAssistantProvider, apiKeyRevision, assistantSelectionRevision) {
                        AppContainer.assistantModelId(currentAssistantProvider)
                    }
                    val reasoning = remember(currentAssistantProvider, apiKeyRevision, assistantSelectionRevision) {
                        AppContainer.assistantReasoning(currentAssistantProvider)
                    }
                    val currentLocalInstalled = remember(apiKeyRevision, currentLocalModel) { AppContainer.localModelStore.isInstalled(currentLocalModel) }
                    androidx.compose.runtime.key(assistantConversationId) {
                    AssistantChatScreen(
                        messages = assistantMessages,
                        isThinking = isAssistantThinking,
                        conversations = assistantConversations,
                        initialDraft = acaChatDraft,
                        onSend = { question -> askAssistant(question, acaChatContext); acaChatDraft=""; acaChatContext="" },
                        onOpenFiles={filesOpenedFromSettings=false;isInLocalFiles=true;isInAssistantScreen=false},
                        onStudyPlan={askAssistant("Prepara un piano di ripasso solo per gli impegni destinati a me. Spiega come distribuire lo studio, senza creare eventi.")},
                        onOpenAiSettings={isInSettingsScreen=true;isInAiSettings=true},
                        onAttachContent = { receiveAssistantAttachment(it,false) },
                        onVoiceContent = { receiveAssistantAttachment(it,true) },
                        attachedFiles = assistantAttachments[assistantConversationId].orEmpty(),
                        onRemoveAttachedFile = { id -> assistantAttachments[assistantConversationId]=assistantAttachments[assistantConversationId].orEmpty().filterNot{it.localId==id} },
                        onOpenAttachedFile = { file -> coroutineScope.launch {
                            try{val entry=AppContainer.localContents.entry(file.localId)?:error("La copia locale è stata eliminata.")
                                val original=AppContainer.localContents.read(entry);circolareplus.platform.openContentFile(original.bytes,original.fileName,original.mime)
                            }catch(e:CancellationException){throw e}catch(e:Exception){
                                assistantMessageCounter++
                                appendAssistantMessage(assistantConversationId,AssistantMessage("file-${currentTimeMillis()}-$assistantMessageCounter",AssistantAuthor.ASSISTANT,e.message?:"File non disponibile",isError=true))
                            }
                        } },
                        onConfirmAction = { confirmAssistantAction(it) },
                        agentPhase = assistantAgentPhases[assistantConversationId],
                        thinkingStatus = assistantTraceStatus[assistantConversationId],
                        thinkingSteps = assistantTraceSteps[assistantConversationId].orEmpty(),
                        thinkingEntries = assistantTraceEntries[assistantConversationId].orEmpty(),
                        thinkingReasoning = assistantTraceReasoning[assistantConversationId].orEmpty(),
                        onStopThinking = { stopAssistantTask(assistantConversationId) },
                        onCancelAction = { cancelAssistantAction(it) },
                        onRecoverAction = { recoverAssistantAction(it) },
                        onBackClick = { assistantBack() },
                        onClearChat = {
                            assistantMessages.clear()
                            assistantConversationId = "c${currentTimeMillis()}"
                        },
                        onOpenConversation = { conversation ->
                            assistantIncognito = false
                            assistantMessages.clear()
                            assistantMessages.addAll(conversation.messages)
                            assistantConversationId = conversation.id
                        },
                        onDeleteConversation = { id ->
                            AppContainer.settings.deleteAssistantConversation(id)
                            assistantConversations = AppContainer.settings.listAssistantConversations()
                            if (id == assistantConversationId) {
                                assistantMessages.clear()
                                assistantConversationId = "c${currentTimeMillis()}"
                            }
                        },
                        activeConversationId = assistantConversationId,
                        isIncognito = assistantIncognito,
                        onIncognitoChange = { inc ->
                            assistantIncognito = inc
                        },
                        onTogglePinConversation = { id ->
                            val current = assistantConversations.firstOrNull { it.id == id }
                            if (current != null) {
                                AppContainer.settings.setAssistantConversationPinned(id, !current.pinned)
                                assistantConversations = AppContainer.settings.listAssistantConversations()
                            }
                        },
                        selectedAiProvider = currentAssistantProvider.id,
                        onSelectAiProvider = { providerId ->
                            if (providerId in configuredProviders) {
                                assistantSettings.compatibleAiFormat = providerId
                                assistantSettings.aiProvider = AiProvider.COMPATIBLE_API.id
                            } else {
                                assistantSettings.aiProvider = providerId
                            }
                            apiKeyRevision++
                        },
                        localModelLabel = currentLocalModel.displayName,
                        hasGoogleKey = currentHasGoogleKey,
                        compatibleProviders = configuredProviders,
                        selectedCompatibleFormat = compatibleFormat,
                        showLocalAi = circolareplus.ai.isOnDeviceAiOfferedHere(),
                        localModelInstalled = currentLocalInstalled,
                        selectedModelId = modelId,
                        selectedReasoning = reasoning,
                        binaryThinkingAvailable = currentAssistantProvider == AiProvider.AILA_CLOUD ||
                            (currentAssistantProvider == AiProvider.ON_DEVICE &&
                                currentLocalInstalled && currentLocalModel.supportsThinking),
                        providerConfigRevision = apiKeyRevision,
                        loadModels = AppContainer::assistantProviderModels,
                        onSelectModel = { id ->
                            when (currentAssistantProvider) {
                                AiProvider.GOOGLE_AI_STUDIO -> assistantSettings.assistantGoogleModel = id
                                AiProvider.COMPATIBLE_API -> assistantSettings.compatibleAiModel = id
                                AiProvider.ON_DEVICE -> {
                                    assistantSettings.localAiModelId = id
                                    AppContainer.localLlm.unload()
                                }
                                AiProvider.AILA_CLOUD -> Unit
                            }
                            assistantSelectionRevision++
                        },
                        onSelectReasoning = { value ->
                            assistantSettings.setAssistantReasoning(
                                AppContainer.assistantReasoningScope(currentAssistantProvider), modelId, value
                            )
                            assistantSelectionRevision++
                        },
                        userInitials = "${user.firstName.take(1)}${user.lastName.take(1)}".uppercase().ifBlank { "AI" },
                        userDisplayName = listOf(user.firstName, user.lastName).filter { it.isNotBlank() }.joinToString(" "),
                        finishedToastConversation = assistantFinishedToast,
                        onDismissFinishedToast = { assistantFinishedToast = null },
                        onOpenSource = { source ->
                            when (source.kind) {
                                AssistantSourceKind.CIRCULAR -> {
                                    val circular = circulars.firstOrNull { it.number == source.circularNumber }
                                    // Il dettaglio si apre sopra la chat, che resta com'e': indietro la ritrova.
                                    if (circular != null) selectedCircularForDetail = circular
                                    else openTabFromOverlay(MainTab.CLASS) { classSection = ClassSection.CIRCULARS }
                                }
                                AssistantSourceKind.CALENDAR -> openTabFromOverlay(MainTab.CALENDAR)
                                AssistantSourceKind.BOARD -> openTabFromOverlay(MainTab.CLASS) {
                                    classSection = ClassSection.BOARD
                                }
                                AssistantSourceKind.POLL -> openTabFromOverlay(MainTab.POLLS)
                                AssistantSourceKind.SEAT_MAP -> openTabFromOverlay(MainTab.SEATMAP)
                                // L'elenco classe e' un livello sopra la chat: indietro torna alla chat.
                                AssistantSourceKind.CLASS -> openClassRoster()
                                // Il materiale della gita si legge nella sezione Gita, sopra la chat.
                                AssistantSourceKind.GITA -> isInGitaScreen = true
                            }
                        }
                    )
                    }
                }
                ShellRoute.SEARCH -> {
                    circolareplus.platform.PlatformBackHandler(enabled = route == shellRoute) { isInSearchScreen = false }
                    SearchScreen(
                        circulars = circulars,
                        calendarEvents = calendarEvents,
                        proposals = proposals,
                        recentSearches = recentSearches,
                        onBackClick = { isInSearchScreen = false },
                        onSubmitQuery = { query ->
                            AppContainer.settings.rememberSearch(query)
                            recentSearches = AppContainer.settings.recentSearches
                        },
                        onOpenAssistant = { question ->
                            assistantMode = AssistantMode.GENERAL
                            isInAssistantScreen = true
                            // La domanda parte da sola: chi ha gia' scritto "gita a Milano" e ha
                            // premuto il pulsante AI la sua domanda l'ha gia' fatta, farla
                            // riscrivere in chat sarebbe un passaggio in piu' e basta.
                            if (question.isNotBlank()) askAssistant(question)
                        },
                        // Il dettaglio si apre sopra la Ricerca, che resta com'era (testo scritto,
                        // filtro, risultati): indietro la ritrova. Le tab invece si aprono sotto e
                        // "indietro" riapre la Ricerca (vedi openTabFromOverlay).
                        onOpenCircular = { circular -> selectedCircularForDetail = circular },
                        onOpenCirculars = { openTabFromOverlay(MainTab.CLASS, AppTheme.TintBlue) { classSection = ClassSection.CIRCULARS } },
                        onOpenCalendar = { openTabFromOverlay(MainTab.CALENDAR, AppTheme.TertiaryContainer) },
                        onOpenBoard = { openTabFromOverlay(MainTab.CLASS, AppTheme.SecondaryContainer) { classSection = ClassSection.BOARD } }
                    )
                }
                ShellRoute.BUREAUCRACY -> {
                    circolareplus.ui.screens.BureaucracyScreen(
                        api = AppContainer.api,
                        circularsRepository = AppContainer.circularsRepository,
                        onOpenCircular = { selectedCircularForDetail = it },
                        studentName = listOf(user.firstName, user.lastName).filter { it.isNotBlank() }.joinToString(" "),
                        active = route == shellRoute,
                        initialPracticeId = initialPracticeId,
                        onPracticesRead = { feed ->
                            practices = feed.practices
                            seenPractices = seenPractices + practices.map { it.id }
                            AppContainer.settings.seenBureaucracyPracticeIds = seenPractices
                        },
                        onBackClick = { isInBureaucracy = false; initialPracticeId = null }
                    )
                }
                ShellRoute.GITA -> {
                    circolareplus.platform.PlatformBackHandler(enabled = route == shellRoute) { isInGitaScreen = false }
                    circolareplus.ui.screens.GitaScreen(
                        repository = AppContainer.gitaRepository,
                        cachedFeed = gitaFeedCache,
                        onFeedLoaded = { gitaFeedCache = it },
                        onBackClick = { isInGitaScreen = false },
                        onOpenAssistant = { tripId ->
                            assistantGitaTripId = tripId
                            assistantGita = null
                            // La chat aperta dalla Gita risponde solo con il materiale della gita.
                            assistantMode = AssistantMode.GITA_ONLY
                            isInAssistantScreen = true
                        },
                        onMaterialChanged = { assistantGita = null }
                    )
                }
                ShellRoute.NOTIFICATIONS -> {
                    circolareplus.platform.PlatformBackHandler(enabled = route == shellRoute) { isInNotificationsScreen = false }
                    Column(modifier = Modifier.fillMaxSize()) {
                        ScreenBackBar(title = "Notifiche", onBackClick = { isInNotificationsScreen = false })
                        NotificationsScreen(
                            notifications = notificationLog,
                            onNotificationClick = { entry -> navigateForNotificationCategory(entry.category) }
                        )
                    }
                }
                ShellRoute.SEATMAP_SIMULATION -> {
                    circolareplus.platform.PlatformBackHandler(enabled = route == shellRoute) {
                        isInSeatMapSimulation = false
                    }
                    Column(modifier = Modifier.fillMaxSize()) {
                        ScreenBackBar(
                            title = "Simulazione rotazione",
                            onBackClick = { isInSeatMapSimulation = false }
                        )
                        circolareplus.ui.screens.SeatMapSimulationScreen(
                            loadSnapshot = {
                                val disciplinePairsDeferred = coroutineScope.async {
                                    try {
                                        AppContainer.ratingsRepository.listDisciplinePairs()
                                            .map { it.studentA to it.studentB }
                                            .toSet()
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (_: Exception) {
                                        emptySet()
                                    }
                                }
                                val (ratings, matrix, optimizerInput) = coroutineScope {
                                    val ratingsDeferred = async { AppContainer.ratingsRepository.listRatings() }
                                    val matrixDeferred = async { AppContainer.preferencesRepository.matrixForAlgorithm().matrix }
                                    val historyDeferred = async { AppContainer.seatMapRepository.getOptimizerInput() }
                                    Triple(ratingsDeferred.await(), matrixDeferred.await(), historyDeferred.await())
                                }
                                val ratingsMap = ratings.associate { rating ->
                                    rating.studentId to circolareplus.domain.model.RepresentativeRating(
                                        studentId = rating.studentId,
                                        didactic = rating.didactic ?: 3,
                                        behavior = rating.behavior ?: 3
                                    )
                                }
                                val profiles = ratings.associate { rating ->
                                    rating.studentId to StudentProfile(
                                        userId = rating.studentId,
                                        heightCm = (rating.heightCm ?: 175).let { h -> (h / 5) * 5 }.coerceIn(140, 210),
                                        priorityPass = rating.priorityPass
                                    )
                                }
                                val socialMap = matrix.associate { entry ->
                                    (entry.from to entry.to) to SocialPreferenceScore.fromValue(entry.score)
                                }
                                circolareplus.ui.screens.SeatMapSimulationSnapshot(
                                    students = seatMapGenerationStudents.toList(),
                                    profiles = profiles,
                                    ratings = ratingsMap,
                                    socialPreferences = socialMap,
                                    disciplinePairs = disciplinePairsDeferred.await(),
                                    history = optimizerInput.history,
                                    rowResets = optimizerInput.rowResets,
                                    rotation = optimizerInput.rotation,
                                    weights = seatMapOptimizerWeights,
                                    currentAssignments = seatMapAssignments.toList()
                                )
                            },
                            onBack = { isInSeatMapSimulation = false }
                        )
                    }
                }
                ShellRoute.SEATMAP_PROPOSALS -> {
                    // Le tre proposte restano tutte disponibili finche' non se ne sceglie una:
                    // l'anteprima con l'occhio non ne scarta nessuna. Il back le abbandona.
                    circolareplus.platform.PlatformBackHandler(enabled = route == shellRoute) { proposalOptions = emptyList() }
                    val proposalsStudentsMap = remember(classmates, user, seatMapDummies) {
                        classmates.associateBy { it.id } + (user.id to user) +
                            seatMapDummies.associateBy { it.id }.mapValues { it.value.asUser() }
                    }
                    Column(modifier = Modifier.fillMaxSize()) {
                        ScreenBackBar(
                            title = "Proposte",
                            onBackClick = { proposalOptions = emptyList() }
                        )
                        SeatMapProposalsScreen(
                            proposals = proposalOptions,
                            studentsMap = proposalsStudentsMap,
                            retainedProposalIds = savedSeatMapDraft?.retainedProposalIds.orEmpty(),
                            onToggleRetain = { proposal ->
                                savedSeatMapDraft?.let { draft ->
                                    val ids = draft.retainedProposalIds
                                    updateSeatMapDraft(draft.copy(retainedProposalIds =
                                        if (proposal.id in ids) ids - proposal.id else ids + proposal.id))
                                }
                            },
                            onRegenerate = {
                                savedSeatMapDraft?.let { draft ->
                                    coroutineScope.launch {
                                        isGeneratingProposals = true
                                        seatMapSearchesCompleted = 0
                                        stopSeatMapSearch = false
                                        try {
                                            val students = seatMapGenerationStudents.toList()
                                            val expectedIds = students.map { it.id }.toSet()
                                            val (latestHistory, rotation, _, latestRowResets) = AppContainer.seatMapRepository.getOptimizerInput()
                                            val retained = draft.proposals.filter { proposal ->
                                                proposal.id in draft.retainedProposalIds &&
                                                    SeatMapOptimizer.rowRotationViolations(proposal.assignments, draft.profiles, latestHistory, rotation, latestRowResets).isEmpty() &&
                                                    SeatMapOptimizer.recentCompanionViolations(proposal.assignments, latestHistory, rotation.companionWaitMaps).isEmpty()
                                            }
                                            val retainedIds = retained.mapTo(mutableSetOf()) { it.id }
                                            check(retained.all { proposal ->
                                                proposal.assignments.flatMap {
                                                    listOfNotNull(it.studentAId, it.studentBId, it.studentCId)
                                                }.toSet() == expectedIds
                                            }) { "La classe è cambiata: rimuovi le mappe conservate prima di rigenerare." }
                                            val slots = draft.requestedDeskSlots ?: draft.proposals.firstOrNull()?.assignments?.map {
                                                SeatMapOptimizer.DeskSlot(it.row, it.column, it.seats)
                                            }
                                            var lastCompletedSearches = 0
                                            var lastProgressMark = kotlin.time.TimeSource.Monotonic.markNow()
                                            val generated = withContext(Dispatchers.Default) {
                                                AppContainer.seatMapRepository.generateThreeProposals(
                                                    students = students, profiles = draft.profiles,
                                                    ratings = draft.ratings, socialPreferences = draft.socialPreferences,
                                                    history = latestHistory, rotation = rotation, rowResets = latestRowResets, weights = draft.weights,
                                                    seatsPerDesk = draft.seatsPerDesk,
                                                    disciplinePairs = draft.disciplinePairs, customDeskSlots = slots,
                                                    previousProposals = draft.proposals,
                                                    shouldStop = { stopSeatMapSearch },
                                                    onBest = { best ->
                                                        withContext(Dispatchers.Main) {
                                                            val kept = savedSeatMapDraft?.proposals.orEmpty()
                                                                .filter { it.id in retainedIds }
                                                            proposalOptions = (kept + best).distinctBy { it.id }
                                                                .sortedWith(circolareplus.algorithms.SeatMapRanking.bestFirst)
                                                        }
                                                    },
                                                    onProgress = { completed, total ->
                                                        lastCompletedSearches = completed
                                                        if (completed == 0 || completed == total || lastProgressMark.elapsedNow().inWholeMilliseconds >= 50L) {
                                                            lastProgressMark = kotlin.time.TimeSource.Monotonic.markNow()
                                                            withContext(Dispatchers.Main) { seatMapSearchesCompleted = completed }
                                                        }
                                                    }
                                                )
                                            }
                                            seatMapSearchesCompleted = lastCompletedSearches
                                            val ranking = circolareplus.algorithms.SeatMapRanking
                                            val oldBest = draft.proposals.minWithOrNull(ranking.bestFirst)
                                            val newBest = generated.minWithOrNull(ranking.bestFirst)
                                            seatMapSearchSummary = if (oldBest != null && newBest != null && latestHistory == draft.history && rotation == draft.rotation && latestRowResets == draft.rowResets) {
                                                when {
                                                    newBest.totalScore > oldBest.totalScore -> "Punteggio migliore: ${newBest.totalScore.toInt()} (+${(newBest.totalScore - oldBest.totalScore).toInt()})"
                                                    ranking.compare(newBest, oldBest) > 0 -> {
                                                        if (newBest.satisfaction?.uncomfortableStudents != oldBest.satisfaction?.uncomfortableStudents)
                                                            "Stesso punteggio · meno studenti a disagio."
                                                        else "Stesso punteggio · soddisfazione migliorata."
                                                    }
                                                    ranking.compare(newBest, oldBest) == 0 -> "${seatMapSearchesCompleted} ricerche · miglior risultato confermato."
                                                    else -> "Punteggio ricalcolato con i vincoli attuali: ${newBest.totalScore.toInt()}"
                                                }
                                            } else null
                                            fun layoutKey(proposal: SeatMapProposal) = proposal.assignments
                                                .sortedWith(compareBy({ it.row }, { it.column }))
                                                .map { Triple(it.row, it.column, it.seats to
                                                    listOfNotNull(it.studentAId, it.studentBId, it.studentCId).sorted()) }
                                            val retainedKeys = retained.map { layoutKey(it) }.toSet()
                                            val combined = (retained + generated.filter { layoutKey(it) !in retainedKeys })
                                                .sortedWith(circolareplus.algorithms.SeatMapRanking.bestFirst)
                                            proposalOptions = combined
                                            seatMapOptimizerHistory = latestHistory
                                            seatMapOptimizerRotation = rotation
                                            seatMapOptimizerRowResets = latestRowResets
                                            updateSeatMapDraft(draft.copy(proposals = combined, retainedProposalIds = retainedIds, history = latestHistory, rotation = rotation, rowResets = latestRowResets))
                                        } catch (e: Exception) {
                                            seatMapActionError = "Impossibile rigenerare: ${e.message}"
                                        } finally {
                                            isGeneratingProposals = false
                                        }
                                    }
                                }
                            },
                            seatsPerDesk = lastRequestedSeatsPerDesk,
                            isBusy = isGeneratingProposals,
                            generationCompleted = seatMapSearchesCompleted,
                            onUseCurrentResult = { stopSeatMapSearch = true },
                            generationSummary = seatMapSearchSummary,
                            // Riavvolgibile solo se c'e' una bozza salvata: le proposte vive di questa
                            // sessione non ancora salvata cambiano di nuovo al prossimo "Calcola".
                            canRewind = savedSeatMapDraft != null,
                            // Riavvolgi: le bozze spariscono sul telefono e in memoria, come se non
                            // fossero mai state create. Il prossimo "Calcola" riparte da zero.
                            onRewind = {
                                val draft = savedSeatMapDraft
                                val retained = draft?.proposals.orEmpty().filter { it.id in draft?.retainedProposalIds.orEmpty() }
                                updateSeatMapDraft(if (retained.isEmpty()) null else draft?.copy(proposals = retained))
                                proposalOptions = emptyList()
                                seatMapOptimizerProfiles = emptyMap()
                                seatMapOptimizerRatings = emptyMap()
                                seatMapOptimizerDisciplinePairs = emptySet()
                                seatMapOptimizerSocialMap = emptyMap()
                                seatMapOptimizerHistory = emptyList()
                                seatMapOptimizerRowResets = emptyList()
                                seatMapOptimizerWeights = OptimizerWeights()
                                seatMapOptimizerIsSmallClass = false
                            },
                            // Scegliere una proposta non la pubblica direttamente: apre l'editor
                            // manuale (swap-by-tap con ricalcolo live) da cui il Rappresentante
                            // pubblica quando e' pronto. Le proposte NON vengono scartate qui:
                            // il back dall'editor deve tornare a loro, non alla mappa iniziale.
                            onSelect = { chosen ->
                                originalSeatMapProposal = chosen.assignments
                                editingSeatMapProposal = chosen.assignments
                                editingChosenProposalId = chosen.id
                            }
                        )
                    }
                }
                ShellRoute.SEATMAP_EDITOR -> {
                    // Durante l'animazione di uscita dall'editor editingSeatMapProposal e' gia'
                    // null: si continua a mostrare l'ultima disposizione invece di andare in crash.
                    editingSeatMapProposal?.let { lastEditorAssignments[0] = it }
                    // Griglia COMPLETA (v1.1.6): la disposizione passa per withVacantDesks con gli
                    // slot scelti alla generazione, cosi' gia' al primo render l'editor vede anche
                    // i banchi vuoti negli spazi in surplus e TUTTI i banchi sono trascinabili
                    // (long-press): lo spazio libero va dove vuole il Rappresentante. Idempotente:
                    // le coordinate gia' coperte restano com'erano, si aggiunge solo cio' che manca;
                    // i banchi fuori dagli slot (coordinate non previste) si riappendono. Una bozza
                    // ripaterna da riavvolgimento non porta gli slot (non c'entrano col salvataggio):
                    // slot vuoti -> disposizioni identiche (nessun banco fantasma).
                    val currentAssignments = SeatMapOptimizer.withVacantDesks(
                        editingSeatMapProposal ?: lastEditorAssignments[0],
                        lastRequestedDeskSlots.ifEmpty {
                            val layout = editingSeatMapProposal ?: lastEditorAssignments[0]
                            val columns = (layout.maxOfOrNull { it.column } ?: 0) + 1
                            val rows = (layout.maxOfOrNull { it.row } ?: 0) + 1
                            (0 until rows).flatMap { row -> (0 until columns).map { column ->
                                SeatMapOptimizer.DeskSlot(row, column, 0)
                            } }
                        }
                    )
                    // La bozza in sospeso segue l'editing (v1.1.6): ogni scambio o ripristino aggiorna
                    // la proposta scelta DENTRO la bozza salvata, cosi' rientrando in app la si
                    // ritrova com'era. Si riusano gli helper della bozza (altro agente): copy+
                    // settings.saveSeatMapDraft; in scrittura fallita si resta con la bozza in memoria.
                    val syncEditedDraft: () -> Unit = saveEditedDraft@{
                        val proposalId = editingChosenProposalId ?: return@saveEditedDraft
                        val draft = savedSeatMapDraft ?: return@saveEditedDraft
                        val edited = editingSeatMapProposal ?: return@saveEditedDraft
                        val updated = draft.copy(
                            proposals = draft.proposals.map {
                                if (it.id == proposalId) it.copy(assignments = edited) else it
                            }
                        )
                        savedSeatMapDraft = updated
                        runCatching { AppContainer.settings.saveSeatMapDraft(updated) }
                    }
                    // Il back torna alla schermata precedente (le proposte), non alla mappa.
                    circolareplus.platform.PlatformBackHandler(enabled = route == shellRoute) {
                        editingSeatMapProposal = null
                        originalSeatMapProposal = null
                    }
                    LaunchedEffect(editingChosenProposalId, route == shellRoute) {
                        if (route != shellRoute) return@LaunchedEffect
                        try {
                            val (history, rotation, _, rowResets) = AppContainer.seatMapRepository.getOptimizerInput()
                            seatMapOptimizerHistory = history
                            seatMapOptimizerRotation = rotation
                            seatMapOptimizerRowResets = rowResets
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            // La pubblicazione rilegge le regole e verifica lo storico dal server.
                        }
                    }
                    val editorBreakdown = remember(
                        currentAssignments,
                        seatMapOptimizerProfiles,
                        seatMapOptimizerRatings,
                        seatMapOptimizerSocialMap,
                        seatMapOptimizerHistory,
                        seatMapOptimizerWeights,
                        seatMapOptimizerRotation,
                        seatMapOptimizerRowResets,
                        seatMapOptimizerIsSmallClass,
                        seatMapOptimizerDisciplinePairs
                    ) {
                        SeatMapOptimizer.scoreLayout(
                            assignments = currentAssignments,
                            profiles = seatMapOptimizerProfiles,
                            ratings = seatMapOptimizerRatings,
                            socialPreferences = seatMapOptimizerSocialMap,
                            history = SeatMapOptimizer.rotationScoringHistory(
                                seatMapOptimizerHistory, seatMapOptimizerProfiles,
                                currentAssignments.filter { it.seats > 0 }.mapTo(mutableSetOf()) { it.row },
                                seatMapOptimizerRotation, seatMapOptimizerRowResets
                            ),
                            weights = seatMapOptimizerWeights,
                            isSmallClass = seatMapOptimizerIsSmallClass,
                            disciplinePairs = seatMapOptimizerDisciplinePairs
                        )
                    }
                    val editorSatisfaction = remember(currentAssignments, seatMapOptimizerSocialMap) {
                        SeatMapOptimizer.voteSatisfaction(currentAssignments, seatMapOptimizerSocialMap)
                    }
                    val editorStudentsMap = remember(classmates, user, seatMapDummies) {
                        classmates.associateBy { it.id } + (user.id to user) +
                            seatMapDummies.associateBy { it.id }.mapValues { it.value.asUser() }
                    }

                    val rotationWarning = remember(currentAssignments, seatMapOptimizerProfiles, seatMapOptimizerHistory, seatMapOptimizerRotation, seatMapOptimizerRowResets) {
                        val rowViolations = SeatMapOptimizer.rowRotationViolations(
                            currentAssignments, seatMapOptimizerProfiles, seatMapOptimizerHistory, seatMapOptimizerRotation, seatMapOptimizerRowResets
                        )
                        val pairViolations = SeatMapOptimizer.recentCompanionViolations(
                            currentAssignments, seatMapOptimizerHistory, seatMapOptimizerRotation.companionWaitMaps
                        )
                        when {
                            rowViolations.isNotEmpty() -> "Rotazione delle file non rispettata: " +
                                rowViolations.joinToString(", ") { id ->
                                    editorStudentsMap[id]?.let { "${it.firstName} ${it.lastName}" } ?: id
                                }
                            pairViolations.isNotEmpty() -> "Alcune coppie non hanno ancora aspettato ${seatMapOptimizerRotation.companionWaitMaps} mappe pubblicate."
                            else -> null
                        }
                    }

                    Column(modifier = Modifier.fillMaxSize()) {
                        ScreenBackBar(
                            title = "Modifica disposizione",
                            onBackClick = {
                                editingSeatMapProposal = null
                                originalSeatMapProposal = null
                            }
                        )
                        SeatMapEditorScreen(
                            assignments = currentAssignments,
                            studentsMap = editorStudentsMap,
                            socialPreferences = seatMapOptimizerSocialMap,
                            breakdown = editorBreakdown,
                            satisfaction = editorSatisfaction,
                            seatsPerDesk = lastRequestedSeatsPerDesk,
                            rotationWarning = rotationWarning,
                            isPublishing = isGeneratingProposals,
                            onSwapSeats = { deskIndex1, seatIndex1, deskIndex2, seatIndex2 ->
                                editingSeatMapProposal = SeatMapOptimizer.swapSeats(
                                    currentAssignments,
                                    SeatMapOptimizer.SeatRef(deskIndex1, seatIndex1),
                                    SeatMapOptimizer.SeatRef(deskIndex2, seatIndex2)
                                )
                                syncEditedDraft()
                            },
                            // Drag & drop del banco INTERO (v1.1.6): la coppia (o il trio) trascinata
                            // col long-press si porta nel banco di arrivo (anche vuoto) e lo spazio
                            // libero va dove era. La bozza segue anche qui (vedi syncEditedDraft).
                            onSwapDesks = { deskIndexFrom, deskIndexTo ->
                                editingSeatMapProposal = SeatMapOptimizer.swapDesks(
                                    currentAssignments,
                                    deskIndexFrom,
                                    deskIndexTo
                                )
                                syncEditedDraft()
                            },
                            onRestore = {
                                editingSeatMapProposal = originalSeatMapProposal
                                syncEditedDraft()
                            },
                            onPublish = {
                                coroutineScope.launch {
                                    isGeneratingProposals = true
                                    try {
                                        AppContainer.seatMapRepository.publish(currentAssignments, seatMapOptimizerProfiles)
                                        seatMapAssignments = currentAssignments
                                        editingSeatMapProposal = null
                                        originalSeatMapProposal = null
                                        editingChosenProposalId = null
                                        // Pubblicata: la bozza in sospeso e' consumata (le bozze sono
                                        // "generate e NON pubblicate", vedi onGenerateProposals):
                                        // rientrando il "Calcola" ricomincia dal vivo. runCatching:
                                        // se lo storage non scrive, la pubblicazione resta conclusa.
                                        runCatching { AppContainer.settings.clearSeatMapDraft() }
                                        savedSeatMapDraft = null
                                        // Pubblicata: le proposte non servono più, si torna alla mappa.
                                        proposalOptions = emptyList()
                                    } catch (e: Exception) {
                                        seatMapActionError = "Pubblicazione non riuscita: ${e.message}"
                                    } finally {
                                        isGeneratingProposals = false
                                    }
                                }
                            }
                        )
                    }
                }
                // Le tab stanno sotto, nello Scaffold: qui niente (livello trasparente).
                ShellRoute.TABS -> {}
            }
            }
            }
            }
            }
        }
        androidx.compose.animation.AnimatedVisibility(
            visible = selectedCircularForDetail != null,
            // Glass: lo scorrimento lo fa il dettaglio stesso (detailGlassSlide), con lo sfondo fermo.
            enter = if (detailOrigin != null || AppTheme.isGlass) androidx.compose.animation.EnterTransition.None else circolareplus.design.ailaPushEnter(),
            exit = if (detailOrigin != null || AppTheme.isGlass) androidx.compose.animation.ExitTransition.None else circolareplus.design.ailaPushExit()
        ) {
        val circularForDetail = selectedCircularForDetail ?: lastDetailCircular[0]
        val detailGlassSlide = if (AppTheme.isGlass) transition.animateFloat(
            transitionSpec = { circolareplus.design.ailaNavigationSpring() },
            label = "detailGlassPush"
        ) { state -> if (state == androidx.compose.animation.EnterExitState.Visible) 0f else 1f } else null
        val detailProgressLocal = transition.animateFloat(
            transitionSpec = { circolareplus.design.ailaContainerFloatSpring() },
            label = "detailContainerTransform"
        ) { state -> if (state == androidx.compose.animation.EnterExitState.Visible) 1f else 0f }
        // Il dettaglio sta sopra le tab: questo livello "prende" i tocchi, altrimenti quelli
        // sulle zone senza pulsanti arriverebbero alla schermata sotto.
        if (circularForDetail != null) Box(
            modifier = Modifier
                .ailaNoTouchWhile(selectedCircularForDetail == null)
                .fillMaxSize()
                .then(
                    if (detailOrigin != null) Modifier.ailaContainerReveal(
                        progress = { detailProgressLocal.value },
                        origin = detailOrigin,
                        containerColor = AppTheme.CardSurface,
                        pageColor = AppTheme.BackgroundLight
                    ) else Modifier
                )
                .then(
                    if (detailGlassSlide != null) Modifier
                        .graphicsLayer { translationX = detailGlassSlide.value * size.width }
                    else Modifier
                )
                .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }
        ) {
        // Prima lo swipe/tasto indietro di sistema chiudeva l'app anche da qui: nessuna
        // schermata a schermo intero intercettava il back di sistema, solo la freccia disegnata
        // nella UI. Ora il back di sistema fa la stessa cosa della freccia.
        circolareplus.platform.PlatformBackHandler(enabled = selectedCircularForDetail != null) { selectedCircularForDetail = null }
        circularDetailContent(circularForDetail) { selectedCircularForDetail = null }
        }
        }
        // Nuovo evento (Material): il foglio scende dall'alto. Sopra le tab e i
        // dettagli; in Glass e' il foglio di sistema (vedi addEventDialog).
        if (!AppTheme.isGlass) addEventDialog()
        if (!AppTheme.isGlass) creationDialogs()
        // Dettaglio di un evento (Material): la card si allarga nella pagina e ci si richiude.
        androidx.compose.animation.AnimatedVisibility(
            visible = eventDetailToShow != null && !AppTheme.isGlass,
            enter = if (eventDetailOrigin != null) androidx.compose.animation.EnterTransition.None else circolareplus.design.ailaPushEnter(),
            exit = if (eventDetailOrigin != null) androidx.compose.animation.ExitTransition.None else circolareplus.design.ailaPushExit()
        ) {
            val eventForDetail = eventDetailToShow ?: lastEventDetail[0]
            val eventProgress = transition.animateFloat(
                transitionSpec = {
                    if (targetState == androidx.compose.animation.EnterExitState.PostExit) circolareplus.design.ailaContainerCloseSpec()
                    else circolareplus.design.ailaContainerFloatSpring()
                },
                label = "eventDetailContainer"
            ) { state -> if (state == androidx.compose.animation.EnterExitState.Visible) 1f else 0f }
            if (eventForDetail != null) Box(
                modifier = Modifier
                    .ailaNoTouchWhile(eventDetailToShow == null)
                    .fillMaxSize()
                    .then(
                        if (eventDetailOrigin != null) Modifier
                            .ailaContainerReveal(
                                progress = { eventProgress.value },
                                origin = eventDetailOrigin,
                                containerColor = AppTheme.CardSurface,
                                pageColor = AppTheme.BackgroundLight
                            )
                            .graphicsLayer {}
                        else Modifier
                    )
                    .background(AppTheme.BackgroundLight)
                    .appSafeDrawingPadding()
                    // Il dettaglio sta sopra le tab: prende i tocchi, altrimenti quelli sulle zone
                    // senza pulsanti arriverebbero al calendario sotto.
                    .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }
            ) {
                circolareplus.platform.PlatformBackHandler(enabled = eventDetailToShow != null) { eventDetailToShow = null }
                EventDetailPage(
                    event = eventForDetail,
                    classmates = classmates,
                    currentUser = user,
                    canEdit = eventForDetail.isAiGenerated || eventForDetail.createdByUserId == user.id || isRepresentative,
                    onEdit = { calendarEditError = null; eventToEdit = eventForDetail; eventDetailToShow = null },
                    onOpenCircular = openCircularFromEvent,
                    onBack = { eventDetailToShow = null },
                    // La pagina si richiude nella card e poi la card esce (vedi deleteEventAnimated).
                    onDelete = {
                        eventDetailToShow = null
                        deleteEventAnimated(eventForDetail, startDelayMs = 560L)
                    }
                )
            }
        }
        circolareplus.platform.IncomingContentInbox.error?.let { message ->
            circolareplus.design.AilaAlertDialog(
                onDismissRequest = { circolareplus.platform.IncomingContentInbox.clear() },
                title = { Text("Contenuto non disponibile") }, text = { Text(message) },
                confirmButton = { androidx.compose.material3.TextButton(onClick = { circolareplus.platform.IncomingContentInbox.clear() }) { Text("Chiudi") } }
            )
        }
        val activeCircularForAca = selectedCircularForDetail ?: paneCircular
        val activeCircularSummaryForAca = activeCircularForAca?.let { classifications[it.number]?.personalSummary }
        val acaPageContext = remember(
            shellRoute, selectedTab, classSection,
            activeCircularForAca?.number, activeCircularForAca?.title, activeCircularSummaryForAca,
            eventDetailToShow, acaForumContext, acaDocumentContext
        ) {
            ("Schermata: $shellRoute; sezione: $selectedTab / $classSection\n" +
                activeCircularForAca?.let { "Circolare ${it.number}: ${it.title}\n${activeCircularSummaryForAca.orEmpty()}" }.orEmpty() +
                eventDetailToShow?.toString().orEmpty() +
                when {
                    shellRoute == ShellRoute.FORUM || (shellRoute == ShellRoute.TABS && selectedTab == MainTab.CLASS && classSection == ClassSection.PERE) -> acaForumContext
                    shellRoute == ShellRoute.CONTENT -> acaDocumentContext
                    else -> ""
                }).take(12_000)
        }
        val acaHasDocument = shellRoute == ShellRoute.CONTENT || selectedCircularForDetail != null || paneCircular != null
        val acaAutoContext = acaHasDocument || shellRoute == ShellRoute.FORUM || (shellRoute == ShellRoute.TABS && selectedTab == MainTab.CLASS && classSection == ClassSection.PERE)
        val acaContextPermitted = circolareplus.ai.AcaPolicyState.preferences.let { p ->
            when {
                shellRoute == ShellRoute.CONTENT -> p.allows("DOCUMENTS") && p.attachmentConsent
                selectedCircularForDetail != null || paneCircular != null -> p.allows("CIRCULARS")
                shellRoute == ShellRoute.FORUM || (shellRoute == ShellRoute.TABS && selectedTab == MainTab.CLASS && classSection == ClassSection.PERE) -> p.allows("FORUM")
                else -> true
            }
        }
        if(acaOverlay) circolareplus.platform.PlatformBackHandler { acaOverlay = false }
        androidx.compose.animation.AnimatedVisibility(
            visible = acaOverlay,
            modifier = Modifier.fillMaxSize(),
            enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(if(AppTheme.reduceMotion) 90 else 380)) +
                if(AppTheme.reduceMotion) androidx.compose.animation.EnterTransition.None else androidx.compose.animation.slideInVertically(
                    animationSpec = androidx.compose.animation.core.tween(420, easing = androidx.compose.animation.core.LinearOutSlowInEasing), initialOffsetY = { -it / 28 }),
            exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(if(AppTheme.reduceMotion) 80 else if(acaChatOpening) 520 else 160)) +
                if(AppTheme.reduceMotion) androidx.compose.animation.ExitTransition.None else androidx.compose.animation.slideOutVertically(
                    animationSpec = androidx.compose.animation.core.tween(if(acaChatOpening) 520 else 160), targetOffsetY = { -it / 80 })
        ) {
        circolareplus.design.AcaContextOverlay(
            isInteractive=acaOverlay,
            thinking=isAssistantThinking,
            contextPreview=acaPageContext,
            providerLabel=if(AppContainer.settings.aiProvider==circolareplus.ai.AiProvider.COMPATIBLE_API.id)runCatching{io.ktor.http.Url(AppContainer.settings.compatibleAiBaseUrl).host}.getOrDefault("API personale")else circolareplus.ai.AiProvider.fromId(AppContainer.settings.aiProvider).label,
            action=assistantMessages.drop(acaOverlayStart).lastOrNull{it.author==AssistantAuthor.ASSISTANT},
            onConfirm={assistantMessages.drop(acaOverlayStart).lastOrNull{it.actionPlan!=null}?.let{confirmAssistantAction(it.id)}},
            onCancel={assistantMessages.drop(acaOverlayStart).lastOrNull{it.actionPlan!=null}?.let{cancelAssistantAction(it.id)}},
            answer=assistantMessages.drop(acaOverlayStart).lastOrNull{it.author==AssistantAuthor.ASSISTANT}?.text,
            onClose={acaOverlay=false},
            attachedFiles=assistantAttachments[assistantConversationId].orEmpty(),
            onAttachContent={receiveAssistantAttachment(it,false)},
            onRemoveAttachedFile={id->assistantAttachments[assistantConversationId]=assistantAttachments[assistantConversationId].orEmpty().filterNot{it.localId==id}},
            onAnswerPresented={acaResponsePresented=true},
            onOpenChat={draft,includeContext->
                acaChatOpening=true
                acaChatDraft=draft
                acaChatContext=if((includeContext || acaAutoContext) && acaContextPermitted)acaPageContext else ""
                acaOverlay=false;selectedCircularForDetail=null;paneCircular=null;eventDetailToShow=null
                isInSettingsScreen=false;isInPrivacySettingsScreen=false;isInBackgroundDebugScreen=false;isInProfileScreen=false;isInClassRosterScreen=false
                localContent=null;remoteContent=null;isInForum=false;isInAcaHub=false;isInLocalFiles=false
                assistantMode=AssistantMode.GENERAL;isInAssistantScreen=true
            },
            onSend={question,includeContext->
                acaOverlayStart=assistantMessages.size
                acaResponsePresented=false
                val useContext=includeContext || acaAutoContext
                if(!useContext || acaContextPermitted)askAssistant(question,if(useContext)acaPageContext else "")
                else appendAssistantMessage(assistantConversationId,AssistantMessage("context-${currentTimeMillis()}",AssistantAuthor.ASSISTANT,"Attiva il servizio e i consensi per questo contesto nelle impostazioni AI.",isError=true))
            }
        )
        }
        // Only the explicitly invoked contextual surface owns the perimeter.
        circolareplus.design.AilaAcaIndicator(
            active = acaOverlay && aiPolicy.aiEnabled && aiPolicy.acaEnabled && !acaResponsePresented
        )
    }
}

/**
 * Barra superiore con freccia indietro per le schermate a schermo intero fuori dalla bottom bar.
 * Ora è solo un rinvio ad [circolareplus.design.AilaBackBar]: prima ognuna di queste schermate
 * aveva una barra scritta a mano con altezze e spaziature leggermente diverse.
 */
@Composable
private fun ScreenBackBar(title: String, onBackClick: () -> Unit) {
    circolareplus.design.AilaBackBar(title = title, onBackClick = onBackClick)
}

/**
 * Overlay di caricamento/errore comune a tutte le tab con dati remoti. L'errore non è più una
 * riga di testo rosso al centro dello schermo (senza alcun modo di ritentare se non uscire e
 * rientrare dalla scheda) ma lo stato curato del mockup, con il pulsante "Riprova" quando la
 * schermata sa come ricaricarsi.
 */
@Composable
private fun LoadableContent(
    isLoading: Boolean,
    error: String?,
    onRetry: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    when {
        isLoading -> {
            // Lo stesso loader del resto dell'app (era lo spinner di Material, solo qui).
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                circolareplus.design.AilaMorphingLoader(size = 48.dp)
            }
        }
        error != null -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                circolareplus.design.AilaErrorState(message = error, onRetry = onRetry)
            }
        }
        else -> content()
    }
}

/** Converte epoch millis (UTC, mezzanotte) in "AAAA-MM-GG" senza dipendenze esterne (funziona
 * identica su Android/iOS): algoritmo civil_from_days di Howard Hinnant. */
private const val EVENT_DAY_MILLIS = 86_400_000L
/** Il backend accetta al massimo un anno; il modulo applica lo stesso limite prima del salvataggio. */
private const val EVENT_MAX_RANGE_DAYS = 365L

private fun epochMillisToIsoDate(millis: Long): String {
    val z = millis / 86_400_000L + 719468L
    val era = (if (z >= 0) z else z - 146096) / 146097
    val doe = z - era * 146097
    val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
    val y = yoe + era * 400
    val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
    val mp = (5 * doy + 2) / 153
    val d = doy - (153 * mp + 2) / 5 + 1
    val m = if (mp < 10) mp + 3 else mp - 9
    val year = if (m <= 2) y + 1 else y
    fun pad(n: Long, width: Int) = n.toString().padStart(width, '0')
    return "${pad(year, 4)}-${pad(m, 2)}-${pad(d, 2)}"
}

/** Ordine di visualizzazione delle categorie nel selettore "Tipo di evento". */
private val EVENT_CATEGORY_ORDER = listOf(
    CalendarEventCategory.VERIFICA,
    CalendarEventCategory.INTERROGAZIONE,
    CalendarEventCategory.PAGAMENTO,
    CalendarEventCategory.USCITA_DIDATTICA,
    CalendarEventCategory.ENTRATA,
    CalendarEventCategory.AVVISO,
    CalendarEventCategory.ALTRO
)

private fun eventCategoryLabel(category: CalendarEventCategory): String = when (category) {
    CalendarEventCategory.VERIFICA -> "Verifica"
    CalendarEventCategory.INTERROGAZIONE -> "Interrogazione"
    CalendarEventCategory.PAGAMENTO -> "Pagamento"
    CalendarEventCategory.USCITA_DIDATTICA -> "Uscita"
    CalendarEventCategory.ENTRATA -> "Entrata"
    CalendarEventCategory.AVVISO -> "Avviso"
    CalendarEventCategory.ALTRO -> "Altro"
}

@Composable
private fun eventCategoryIcon(category: CalendarEventCategory, modifier: Modifier, color: Color) {
    when (category) {
        CalendarEventCategory.VERIFICA -> AppIcons.Pencil(modifier, color)
        CalendarEventCategory.INTERROGAZIONE -> AppIcons.ChatBubble(modifier, color)
        CalendarEventCategory.PAGAMENTO -> AppIcons.Card(modifier, color)
        CalendarEventCategory.USCITA_DIDATTICA -> AppIcons.Bus(modifier, color)
        CalendarEventCategory.ENTRATA -> AppIcons.ArrowUp(modifier, color)
        CalendarEventCategory.AVVISO -> AppIcons.Warning(modifier, color)
        CalendarEventCategory.ALTRO -> AppIcons.Sparkle(modifier, color)
    }
}

/** Passi del foglio di creazione evento: menu di scelta, AILA Assistant, compilazione manuale. */
/**
 * Letture avviate mentre si vede ancora la schermata di caricamento (vedi il ripristino della
 * sessione in MainAppShell) e consumate dai caricamenti veri, che prima partivano solo dopo, quando
 * la Home era gia' composta, o addirittura solo entrando nella tab. Ogni voce si consuma una volta
 * sola e solo se e' fresca; se la lettura e' fallita o e' troppo vecchia, il chiamante fa la sua
 * lettura come prima. Nessun cambio di comportamento se non il tempo risparmiato.
 */
private object StartupPrefetch {
    private val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.Default)
    private class Entry(val deferred: kotlinx.coroutines.Deferred<Any?>, val startedAt: kotlin.time.TimeMark)
    private val pending = mutableMapOf<String, Entry>()
    private const val MAX_AGE_SECONDS = 60

    private fun <T> start(key: String, block: suspend () -> T) {
        pending[key] = Entry(scope.async { block() }, kotlin.time.TimeSource.Monotonic.markNow())
    }

    /** Fa partire in parallelo le letture che servono subito dopo l'ingresso. */
    fun begin() {
        start("calendar") { AppContainer.calendarRepository.listEvents() }
        start("proposals") { AppContainer.proposalsRepository.listProposals() }
        start("students") { AppContainer.usersRepository.listStudents() }
        start("polls") { AppContainer.pollsRepository.listPolls() }
        start("rankingPolls") { AppContainer.rankingPollsRepository.listPolls() }
    }

    /** Il risultato della lettura anticipata, o null se manca, e' fallita o e' troppo vecchia. */
    @Suppress("UNCHECKED_CAST")
    suspend fun <T> take(key: String): T? {
        val entry = pending.remove(key) ?: return null
        if (entry.startedAt.elapsedNow().inWholeSeconds >= MAX_AGE_SECONDS) return null
        return try {
            entry.deferred.await() as T?
        } catch (e: CancellationException) {
            // Annullata la mia coroutine: va propagato. Annullata la lettura: si rifa' da capo.
            if (!kotlinx.coroutines.currentCoroutineContext().isActive) throw e
            null
        } catch (e: Exception) {
            null
        }
    }
}

internal enum class EventCreationStep { MENU, ASSISTANT, MANUAL }

/** Bozza estratta dal testo libero scritto in AILA Assistant. */
private data class AiEventDraft(
    val title: String,
    val subject: String,
    val category: CalendarEventCategory,
    val dateMillis: Long?,
    val time: String?,
    val notes: String?,
    /** Ore di lezione (1-6) per i selettori "Da / A". */
    val fromHour: Int? = null,
    val toHour: Int? = null
)

private val AI_PROMPT_EXAMPLES = listOf(
    "Compito di inglese domani",
    "Interrogazione di storia lunedì alla 3ª ora",
    "Verifica di matematica venerdì alle 10",
    "Uscita didattica al museo giovedì",
    "Pagamento della quota della gita entro venerdì"
)

/**
 * Converte una data civile in millisecondi epoch (UTC, mezzanotte): l'inverso di
 * [circolareplus.util.civilFromEpochMillis], algoritmo days_from_civil di Howard Hinnant.
 */
private fun civilToEpochMillis(year: Int, month: Int, day: Int): Long {
    val y = if (month <= 2) year - 1 else year
    val era = (if (y >= 0) y else y - 399) / 400
    val yoe = y - era * 400
    val mp = (month + 9) % 12
    val doy = (153 * mp + 2) / 5 + day - 1
    val doe = yoe * 365L + yoe / 4 - yoe / 100 + doy
    val days = era * 146097L + doe - 719468L
    return days * 86_400_000L
}

/**
 * Interpretazione euristica del testo libero scritto in AILA Assistant: niente chiamata di
 * rete, solo pattern matching su parole chiave italiane (tipologia, materia, giorno, ora). Non è
 * un vero modello linguistico, ma basta a mostrare all'utente un evento già compilato da
 * rifinire prima di salvarlo, come nel mockup di riferimento.
 */
/**
 * Converte EventDraft (da AI) a AiEventDraft (formato UI).
 */
private fun aiEventDraftFromAi(draft: EventDraft): AiEventDraft {
    val category = try {
        CalendarEventCategory.valueOf(draft.category)
    } catch (e: Exception) {
        CalendarEventCategory.ALTRO
    }

    val dateMillis = draft.dateIso?.let { iso ->
        circolareplus.util.parseIsoDate(iso)?.let { civil ->
            civilToEpochMillis(civil.year, civil.month, civil.day)
        }
    }

    return AiEventDraft(
        title = draft.title,
        subject = draft.subject,
        category = category,
        dateMillis = dateMillis,
        time = draft.timeHm,
        notes = draft.notes,
        fromHour = draft.fromHour,
        toHour = draft.toHour
    )
}

private fun parseAiEventPrompt(raw: String): AiEventDraft {
    val text = raw.trim()
    val lower = text.lowercase()

    val category = when {
        Regex("\\b(verifica|compito in classe)\\b").containsMatchIn(lower) -> CalendarEventCategory.VERIFICA
        Regex("\\b(interrogazione|orale)\\b").containsMatchIn(lower) -> CalendarEventCategory.INTERROGAZIONE
        Regex("\\b(pagamento|quota|contributo|versamento)\\b").containsMatchIn(lower) -> CalendarEventCategory.PAGAMENTO
        Regex("\\b(uscita|gita|visita)\\b").containsMatchIn(lower) -> CalendarEventCategory.USCITA_DIDATTICA
        Regex("\\b(avviso|comunicazione|scadenza)\\b").containsMatchIn(lower) -> CalendarEventCategory.AVVISO
        else -> CalendarEventCategory.ALTRO
    }

    val subject = Regex("\\bdi ([a-zàèéìòù]+)").find(lower)
        ?.groupValues?.get(1)
        ?.replaceFirstChar { it.uppercase() }
        ?: ""

    val timeMatch = Regex("\\balle?\\s+(\\d{1,2})([:.](\\d{2}))?").find(lower)
    val time = timeMatch?.let { m ->
        val h = m.groupValues[1].padStart(2, '0')
        val min = m.groupValues[3].ifBlank { "00" }
        "$h:$min"
    }

    fun dateInDays(days: Int): Long {
        val civil = circolareplus.util.civilFromEpochMillis(currentTimeMillis() + days * 86_400_000L)
        return civilToEpochMillis(civil.year, civil.month, civil.day)
    }

    val today = circolareplus.util.today()
    val todayWeekday = circolareplus.util.weekdayOf(today)
    val weekdayNames = listOf(
        "lunedì" to 0, "martedì" to 1, "mercoledì" to 2, "giovedì" to 3,
        "venerdì" to 4, "sabato" to 5, "domenica" to 6
    )
    val dateMillis: Long? = when {
        lower.contains("dopodomani") -> dateInDays(2)
        lower.contains("domani") -> dateInDays(1)
        lower.contains("oggi") -> dateInDays(0)
        else -> weekdayNames.firstOrNull { (name, _) -> lower.contains(name) }?.let { (_, idx) ->
            val delta = ((idx - todayWeekday + 7) % 7).let { if (it == 0) 7 else it }
            dateInDays(delta)
        }
    }

    return AiEventDraft(
        title = text
            .replace(Regex("^(inserisci|aggiungi|segna|metti|crea)(mi)?\\s+(un|una|uno|il|la|lo|l')?\\s*", RegexOption.IGNORE_CASE), "")
            .ifBlank { text }
            .replaceFirstChar { it.uppercase() },
        subject = subject,
        category = category,
        dateMillis = dateMillis,
        time = time,
        notes = null
    )
}

/**
 * Foglio di creazione evento in stile Material 3: al posto del vecchio `AlertDialog` con tutti i
 * campi già in vista, si apre su un menu con due scelte rapide ("AILA Assistant" per compilazione
 * assistita, "Crea manualmente" per i campi classici), che è il pattern del mockup di riferimento.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun AddCalendarEventDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String, String, String, String?, CalendarEventCategory, List<String>?, String?, List<circolareplus.data.remote.dto.CustomEventDayDto>?) -> Unit,
    initialStep: EventCreationStep = EventCreationStep.MENU,
    initialDateIso: String? = null,
    classLabel: String? = null,
    /** true quando il chiamante vuole chiudere il foglio (evento creato): scende e poi chiama [onDismiss]. */
    closeRequested: Boolean = false
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var step by remember { mutableStateOf(initialStep) }

    var title by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    // Precompilata quando si tocca "+" su un giorno specifico della griglia: prima non c'era modo
    // di legare un nuovo evento a un giorno preciso, si doveva sempre riaprire il selettore data.
    // Non si creano eventi nel passato: oggi e' la prima data ammessa (a mezzanotte UTC, come i
    // millisecondi del selettore di data).
    val todayCivil = remember { circolareplus.util.today() }
    val todayMillis = remember { civilToEpochMillis(todayCivil.year, todayCivil.month, todayCivil.day) }
    var selectedDateMillis by remember {
        mutableStateOf(
            initialDateIso?.let { iso -> circolareplus.util.parseIsoDate(iso) }
                ?.let { civil -> civilToEpochMillis(civil.year, civil.month, civil.day) }
                ?.takeIf { it >= todayMillis }
        )
    }
    var selectedEndDateMillis by remember { mutableStateOf<Long?>(null) }
    // Anche una data arrivata dall'assistente (es. "la verifica di ieri") puo' essere passata.
    val isPastDate = selectedDateMillis?.let { it < todayMillis } == true
    var showDatePicker by remember { mutableStateOf(false) }
    var showEndDatePicker by remember { mutableStateOf(false) }
    var repeatFrequency by remember { mutableStateOf("NONE") }
    var showMultiDayOptions by remember { mutableStateOf(false) }
    var customWeekdays by remember { mutableStateOf(setOf<Int>()) }
    var customTimes by remember { mutableStateOf(mapOf<Int, Int?>()) }
    var expandedHourPicker by remember { mutableStateOf<String?>(null) }
    var fromHour by remember { mutableStateOf<Int?>(null) }
    var toHour by remember { mutableStateOf<Int?>(null) }
    var timetableSelection by remember { mutableStateOf<Pair<Long?, circolareplus.data.TimetableLesson>?>(null) }
    LaunchedEffect(selectedDateMillis, subject) {
        timetableSelection?.let { (date, lesson) ->
            if (date != selectedDateMillis || !subject.equals(lesson.subject, ignoreCase = true)) {
                if (fromHour == lesson.fromHour && toHour == lesson.toHour) { fromHour = null; toHour = null }
                timetableSelection = null
            }
        }
    }
    // Ore di lezione della classe: 5 (8-13) o 6 (8-14).
    val maxHours = remember(classLabel) {
        circolareplus.data.SchoolTimetable.maxHours(classLabel) ?: circolareplus.data.ClassSchedule.lessonHours
    }
    // Le ore di lezione scelte, scritte come le vede la classe: "3ª ora" o "Dalla 2ª alla 4ª ora".
    var aiClockTime by remember { mutableStateOf("") }
    val time = remember(fromHour, toHour, aiClockTime) { lessonHoursLabel(fromHour, toHour).ifBlank { aiClockTime } }
    var category by remember { mutableStateOf(CalendarEventCategory.VERIFICA) }
    var aiPrompt by remember { mutableStateOf("") }
    var aiFilled by remember { mutableStateOf(false) }
    var aiGenerationError by remember { mutableStateOf<String?>(null) }
    var isForAllClass by remember { mutableStateOf(true) }
    var selectedRecipientUserIds by remember { mutableStateOf<List<String>>(emptyList()) }
    // Elenco selezionabile per "Persone specifiche": prima non veniva caricato da nessuna parte,
    // la sezione mostrava solo la scritta "Seleziona fino a 5 persone" senza un solo nome sotto.
    // Si carica qui, non da `classmates` di MainAppShell, perché quello arriva popolato solo dopo
    // una visita alla tab Mappa Posti — un rappresentante che apre "Nuovo evento" per primo non lo
    // troverebbe mai valorizzato.
    var recipientCandidates by remember { mutableStateOf<List<User>>(emptyList()) }
    var isLoadingRecipients by remember { mutableStateOf(false) }
    var recipientsError by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(isForAllClass) {
        if (!isForAllClass && recipientCandidates.isEmpty() && !isLoadingRecipients) {
            isLoadingRecipients = true
            recipientsError = null
            try {
                recipientCandidates = AppContainer.usersRepository.listStudents()
            } catch (e: Exception) {
                recipientsError = "Impossibile caricare l'elenco della classe."
            } finally {
                isLoadingRecipients = false
            }
        }
    }
    var isGeneratingEvent by remember { mutableStateOf(false) }
    var eventGenerationJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    val scope = rememberCoroutineScope()
    // Material: il foglio nasce dal "+" toccato (come ricerca e notifiche nella Home) e ci rientra;
    // aperto da un testo (es. "+ Aggiungi" di un giorno) scende dal bordo alto. L'origine si prende
    // una volta sola, alla prima composizione, cioe' nel fotogramma del tocco. La chiusura la fa il
    // foglio stesso (hostClose), la si chiede da qui.
    val sheetOrigin = remember {
        if (AppTheme.isGlass) null else {
            circolareplus.design.AilaContainerTransform.assignFreshTo(ADD_EVENT_KEY)
            circolareplus.design.AilaContainerTransform.originOf(ADD_EVENT_KEY)
        }
    }
    val hostClose = remember { arrayOf<(() -> Unit)?>(null) }
    // Chiudere senza animazione toglieva il foglio di colpo (tasto X, evento creato): prima si
    // risale (Material) o scende (Glass), poi lo si toglie.
    fun closeAnimated() {
        if (AppTheme.isGlass) {
            scope.launch {
                sheetState.hide()
                onDismiss()
            }
        } else {
            (hostClose[0] ?: onDismiss)()
        }
    }
    LaunchedEffect(closeRequested) {
        if (closeRequested) closeAnimated()
    }

    val dateLabel = remember(selectedDateMillis) {
        selectedDateMillis?.let { millis ->
            val civil = circolareplus.util.parseIsoDate(epochMillisToIsoDate(millis))
            if (civil != null) {
                val weekday = circolareplus.util.ITALIAN_WEEKDAYS.getOrNull(circolareplus.util.weekdayOf(civil))?.take(3) ?: ""
                val month = circolareplus.util.ITALIAN_MONTHS.getOrNull(civil.month)?.lowercase() ?: ""
                "$weekday ${civil.day} $month ${civil.year}"
            } else "Scegli una data"
        } ?: "Scegli una data"
    }
    val endDateLabel = remember(selectedEndDateMillis, selectedDateMillis) {
        selectedEndDateMillis?.let { millis ->
            val civil = circolareplus.util.parseIsoDate(epochMillisToIsoDate(millis))
            if (civil != null) "${civil.day} ${circolareplus.util.ITALIAN_MONTHS.getOrNull(civil.month)?.lowercase().orEmpty()} ${civil.year}" else "Scegli la data finale"
        } ?: if (selectedDateMillis == null) "Scegli prima una data di inizio" else "Scegli la data finale"
    }

    val startDateMillis = selectedDateMillis
    val endDateMillis = selectedEndDateMillis
    val maxEndDateMillis = startDateMillis?.plus(EVENT_MAX_RANGE_DAYS * EVENT_DAY_MILLIS)
    val eventRangeDays = remember(startDateMillis, endDateMillis) {
        if (startDateMillis != null) {
            (((endDateMillis ?: startDateMillis) - startDateMillis) / EVENT_DAY_MILLIS)
                .toInt().coerceAtLeast(0) + 1
        } else 1
    }
    val eventOccurrenceCount = remember(repeatFrequency, eventRangeDays, startDateMillis, endDateMillis, customWeekdays) {
        when (repeatFrequency) {
            "DAILY" -> eventRangeDays
            "WEEKLY" -> (eventRangeDays - 1) / 7 + 1
            "CUSTOM" -> if (startDateMillis == null || endDateMillis == null) 0 else {
                val firstDay = (startDateMillis / EVENT_DAY_MILLIS).toInt()
                val lastDay = (endDateMillis / EVENT_DAY_MILLIS).toInt()
                (firstDay..lastDay).count { day ->
                    circolareplus.util.weekdayOf(circolareplus.util.civilFromEpochMillis(day.toLong() * EVENT_DAY_MILLIS)) in customWeekdays
                }
            }
            else -> eventRangeDays
        }
    }

    // submit estratto in funzione locale: il ramo iOS lo richiama anche dal "Fine" dell'intestazione,
    // il ramo Android solo dal pulsante in fondo — nessuna logica duplicata fra i due punti.
    fun submitManualEvent() {
        val firstOccurrenceMillis = selectedDateMillis?.let { start ->
            if (repeatFrequency == "CUSTOM") {
                (0 until eventRangeDays).firstOrNull { offset ->
                    circolareplus.util.weekdayOf(circolareplus.util.civilFromEpochMillis(start + offset * EVENT_DAY_MILLIS)) in customWeekdays
                }?.let { start + it * EVENT_DAY_MILLIS }
            } else start
        }
        val date = firstOccurrenceMillis?.let { epochMillisToIsoDate(it) }
        val occurrenceTime = if (repeatFrequency == "CUSTOM" && firstOccurrenceMillis != null) {
            val weekday = circolareplus.util.weekdayOf(circolareplus.util.civilFromEpochMillis(firstOccurrenceMillis))
            lessonHoursLabel(customTimes[weekday], customTimes[weekday])
        } else time
        if (title.isNotBlank() && date != null && !isPastDate) {
            val finalTitle = if (subject.isNotBlank()) "${subject.trim()}: ${title.trim()}" else title.trim()
            val visibleToUserIds = if (isForAllClass) null else selectedRecipientUserIds.ifEmpty { null }
            onConfirm(
                finalTitle,
                date,
                selectedEndDateMillis?.let { epochMillisToIsoDate(it) } ?: date,
                repeatFrequency,
                occurrenceTime.trim().ifBlank { null },
                category,
                visibleToUserIds,
                notes.trim().ifBlank { null },
                if (repeatFrequency == "CUSTOM") customWeekdays.sorted().map { day ->
                    circolareplus.data.remote.dto.CustomEventDayDto(day, lessonHoursLabel(customTimes[day], customTimes[day]).ifBlank { null })
                } else null
            )
        }
    }
    val canSubmitManualEvent = title.isNotBlank() && startDateMillis != null && !isPastDate &&
        (endDateMillis == null || (endDateMillis >= startDateMillis && endDateMillis <= startDateMillis + EVENT_MAX_RANGE_DAYS * EVENT_DAY_MILLIS)) &&
        ((repeatFrequency == "NONE" && !showMultiDayOptions) || selectedEndDateMillis != null) &&
        (repeatFrequency != "CUSTOM" || (eventOccurrenceCount > 0 && customWeekdays.all { customTimes[it] != null }))

    // Lo stesso calendario a griglia viene usato su Android, iOS e web; per la data finale
    // limita la scelta all'intervallo valido, invece di lasciare che il server rifiuti il form.
    if (showDatePicker || showEndDatePicker) {
        val pickingEndDate = showEndDatePicker
        val pickerInitialDate = if (pickingEndDate) selectedEndDateMillis ?: selectedDateMillis else selectedDateMillis
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = pickerInitialDate,
            // Nel selettore i giorni passati sono grigi e non si toccano.
            selectableDates = object : androidx.compose.material3.SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean = if (pickingEndDate) {
                    val start = selectedDateMillis
                    start != null && utcTimeMillis >= start && utcTimeMillis <= (maxEndDateMillis ?: start)
                } else {
                    utcTimeMillis >= todayMillis
                }

                override fun isSelectableYear(year: Int): Boolean {
                    val minYear = if (pickingEndDate) {
                        selectedDateMillis?.let { circolareplus.util.parseIsoDate(epochMillisToIsoDate(it))?.year } ?: todayCivil.year
                    } else todayCivil.year
                    val maxYear = if (pickingEndDate) {
                        maxEndDateMillis?.let { circolareplus.util.parseIsoDate(epochMillisToIsoDate(it))?.year } ?: minYear
                    } else Int.MAX_VALUE
                    return year in minYear..maxYear
                }
            }
        )
        circolareplus.design.AilaDatePickerDialog(
            state = datePickerState,
            onDismiss = { showDatePicker = false; showEndDatePicker = false },
            confirmLabel = "Scegli"
        ) {
            if (pickingEndDate) selectedEndDateMillis = datePickerState.selectedDateMillis
            else {
                selectedDateMillis = datePickerState.selectedDateMillis
                val end = selectedEndDateMillis
                val start = selectedDateMillis
                if (end != null && start != null &&
                    (end < start || end > start + EVENT_MAX_RANGE_DAYS * EVENT_DAY_MILLIS)
                ) selectedEndDateMillis = null
            }
            showDatePicker = false
            showEndDatePicker = false
        }
    }

    val sheetContent: @Composable ColumnScope.() -> Unit = {
        // Indietro (gesto o tasto) dentro un passo torna al menu con la stessa animazione della
        // freccia; dal menu chiude il foglio. Prima chiudeva sempre tutto.
        circolareplus.platform.PlatformBackHandler(enabled = step != EventCreationStep.MENU) {
            eventGenerationJob?.cancel()
            step = EventCreationStep.MENU
        }
        Column(
            modifier = Modifier.eventCreationSheetPadding()
        ) {
            // Intestazione Material: freccia indietro (fuori dal menu iniziale) + titolo + chiudi.
            // La freccia entra e esce, il titolo si dissolve da uno all'altro, e i pulsanti sono
            // tondi e si schiacciano al tocco come quelli del resto dell'app.
            EventSheetHeading(onClose = ::closeAnimated) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = step != EventCreationStep.MENU,
                    enter = androidx.compose.animation.fadeIn(circolareplus.design.ailaFadeSpec()) +
                        androidx.compose.animation.expandHorizontally(circolareplus.design.ailaMoveSpec()),
                    exit = androidx.compose.animation.fadeOut(circolareplus.design.ailaFadeSpec(circolareplus.design.AilaDuration.Quick)) +
                        androidx.compose.animation.shrinkHorizontally(circolareplus.design.ailaMoveSpec())
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        EventSheetRoundButton(onClick = { eventGenerationJob?.cancel(); step = EventCreationStep.MENU }) {
                            AppIcons.ChevronLeft(modifier = Modifier.size(16.dp), color = AppTheme.TextDark)
                        }
                        Spacer(modifier = Modifier.width(AppTheme.Space12))
                    }
                }
                androidx.compose.animation.AnimatedContent(
                    targetState = step,
                    modifier = Modifier.weight(1f),
                    transitionSpec = {
                        androidx.compose.animation.ContentTransform(
                            targetContentEnter = androidx.compose.animation.fadeIn(
                                circolareplus.design.ailaFadeSpec(180, delayMillis = 60)
                            ),
                            initialContentExit = androidx.compose.animation.fadeOut(
                                circolareplus.design.ailaFadeSpec(100)
                            )
                        )
                    },
                    label = "eventSheetTitle"
                ) { shownStep ->
                    Text(
                        text = when (shownStep) {
                            EventCreationStep.MENU -> "Nuovo evento"
                            EventCreationStep.ASSISTANT -> "AILA Assistant"
                            EventCreationStep.MANUAL -> "Dettagli evento"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        color = AppTheme.TextDark
                    )
                }
            }

            // Passi del foglio: "fade through" di Material. Il passo vecchio si dissolve del tutto
            // e solo dopo entra il nuovo (un filo piu' piccolo che si distende), mai insieme: prima
            // il nuovo cominciava mentre il vecchio spariva e per un momento si vedevano sovrapposti.
            // L'altezza del foglio segue con una molla, senza tagliare il contenuto.
            androidx.compose.animation.AnimatedContent(
                targetState = step,
                modifier = Modifier.weight(1f, fill = false).fillMaxWidth().verticalScroll(rememberScrollState()),
                transitionSpec = {
                    androidx.compose.animation.ContentTransform(
                        // Dissolvenze con ailaFadeSpec, la piccola crescita con ailaMoveSpec (con
                        // "Riduci movimento" non scala) e l'altezza con la molla di navigazione.
                        targetContentEnter = androidx.compose.animation.fadeIn(
                            circolareplus.design.ailaFadeSpec(190, delayMillis = 100)
                        ) + androidx.compose.animation.scaleIn(
                            circolareplus.design.ailaMoveSpec(190, delayMillis = 100),
                            initialScale = 0.94f
                        ),
                        initialContentExit = androidx.compose.animation.fadeOut(
                            circolareplus.design.ailaFadeSpec(90)
                        ),
                        sizeTransform = androidx.compose.animation.SizeTransform(clip = false) { _, _ ->
                            circolareplus.design.ailaNavigationSpring<androidx.compose.ui.unit.IntSize>()
                        }
                    )
                },
                label = "eventCreationStep"
            ) { shownStep ->
            // Colonna propria: AnimatedContent impila i figli come una Box, senza questa si sovrapporrebbero.
            Column(modifier = Modifier.fillMaxWidth()) {
            when (shownStep) {
                EventCreationStep.MENU -> AddEventMenuStep(
                    onSelectAssistant = { step = EventCreationStep.ASSISTANT },
                    onSelectManual = { step = EventCreationStep.MANUAL }
                )

                EventCreationStep.ASSISTANT -> AddEventAssistantStep(
                    aiPrompt = aiPrompt,
                    onAiPromptChange = { aiPrompt = it },
                    isGeneratingEvent = isGeneratingEvent,
                    aiGenerationError = aiGenerationError,
                    onGenerate = {
                        isGeneratingEvent = true
                        aiGenerationError = null
                        eventGenerationJob = scope.launch {
                            try {
                                val preferences = circolareplus.ai.AcaPolicyState.preferences
                                if (!preferences.allows("CALENDAR")) {
                                    aiGenerationError = "Attiva il servizio Calendario in Impostazioni → AI."
                                    return@launch
                                }
                                val prompt = selectedDateMillis?.let {
                                    "Giorno scelto nel calendario: ${epochMillisToIsoDate(it)}. Usa questo giorno se la richiesta non specifica una data.\n"
                                }.orEmpty() + aiPrompt
                                val draft = aiEventDraftFromAi(AppContainer.newAiClassifier().parseEventPrompt(prompt))
                                if (draft.title.isBlank()) {
                                    aiGenerationError = "Non riesco a compilare l’evento. Controlla il modello e i consensi in Impostazioni → AI, oppure riprova."
                                    return@launch
                                }
                                title = draft.title
                                subject = draft.subject
                                notes = draft.notes.orEmpty()
                                category = draft.category
                                selectedDateMillis = draft.dateMillis ?: selectedDateMillis
                                fromHour = draft.fromHour?.coerceIn(1, maxHours)
                                toHour = draft.toHour?.coerceIn(fromHour ?: 1, maxHours) ?: fromHour
                                aiClockTime = if (fromHour == null) draft.time.orEmpty() else ""
                                aiFilled = true
                                step = EventCreationStep.MANUAL
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                aiGenerationError = "Non riesco a compilare l’evento. Riprova."
                            } finally {
                                isGeneratingEvent = false
                            }
                        }
                    }
                )

                EventCreationStep.MANUAL -> AddEventManualStep(
                    classLabel = classLabel,
                    title = title,
                    onTitleChange = { title = it },
                    subject = subject,
                    onSubjectChange = { subject = it },
                    notes = notes,
                    onNotesChange = { notes = it },
                    selectedDateMillis = selectedDateMillis,
                    dateLabel = dateLabel,
                    isPastDate = isPastDate,
                    onPickDate = { showDatePicker = true },
                    selectedEndDateMillis = selectedEndDateMillis,
                    endDateLabel = endDateLabel,
                    onPickEndDate = { showEndDatePicker = true },
                    onClearEndDate = { selectedEndDateMillis = null },
                    repeatFrequency = repeatFrequency,
                    onRepeatFrequencyChange = { repeatFrequency = it },
                    showMultiDayOptions = showMultiDayOptions,
                    onShowMultiDayOptionsChange = { showMultiDayOptions = it },
                    customWeekdays = customWeekdays,
                    onCustomWeekdaysChange = { customWeekdays = it },
                    customTimes = customTimes,
                    onCustomTimesChange = { customTimes = it },
                    expandedHourPicker = expandedHourPicker,
                    onExpandedHourPickerChange = { expandedHourPicker = it },
                    fromHour = fromHour,
                    onFromHourChange = { fromHour = it },
                    toHour = toHour,
                    onToHourChange = { toHour = it },
                    timetableSelection = timetableSelection,
                    onTimetableSelectionChange = { timetableSelection = it },
                    maxHours = maxHours,
                    aiClockTime = aiClockTime,
                    onAiClockTimeChange = { aiClockTime = it },
                    category = category,
                    onCategoryChange = { category = it },
                    aiFilled = aiFilled,
                    eventRangeDays = eventRangeDays,
                    eventOccurrenceCount = eventOccurrenceCount,
                    isForAllClass = isForAllClass,
                    onIsForAllClassChange = { isForAllClass = it },
                    selectedRecipientUserIds = selectedRecipientUserIds,
                    onSelectedRecipientUserIdsChange = { selectedRecipientUserIds = it },
                    recipientCandidates = recipientCandidates,
                    isLoadingRecipients = isLoadingRecipients,
                    recipientsError = recipientsError
                )
            }
            }
            }
            if (step == EventCreationStep.MANUAL) {
                EventSheetSubmit(
                    text = "Aggiungi evento",
                    onClick = { submitManualEvent() },
                    enabled = canSubmitManualEvent
                )
            }
        }
    }
    if (AppTheme.isGlass) {
        circolareplus.design.AilaBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = sheetState,
            content = sheetContent
        )
    } else {
        circolareplus.design.AilaTopSheet(origin = sheetOrigin, onClosed = onDismiss) { requestClose ->
            hostClose[0] = requestClose
            androidx.compose.runtime.CompositionLocalProvider(
                circolareplus.design.LocalAilaSheetReveal provides false
            ) {
                sheetContent()
            }
        }
    }
}

@Composable
private fun ColumnScope.AddEventMenuStep(
    onSelectAssistant: () -> Unit,
    onSelectManual: () -> Unit
) {
    Text(
        text = "Come vuoi crearlo?",
        style = MaterialTheme.typography.bodyMedium,
        color = AppTheme.TextMuted,
        modifier = Modifier.ailaSheetReveal(0).padding(bottom = AppTheme.Space16)
    )
    // Le due card alla stessa altezza: quella con la descrizione piu' lunga decide, l'altra
    // si allunga (prima la seconda restava piu' bassa).
    Row(
        modifier = Modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(AppTheme.Space12)
    ) {
        EventCreationOptionCard(
            title = "AILA Assistant",
            subtitle = "Descrivi l’evento e controlla i campi compilati",
            highlighted = true,
            icon = { color ->
                circolareplus.design.AilaAssistantMark(
                    size = 20.dp,
                    brush = androidx.compose.ui.graphics.SolidColor(color)
                )
            },
            modifier = Modifier.weight(1f).fillMaxHeight().ailaSheetReveal(1),
            onClick = onSelectAssistant
        )
        EventCreationOptionCard(
            title = "Crea manualmente",
            subtitle = "Inserisci i dettagli da solo",
            highlighted = false,
            icon = { color -> AppIcons.Pencil(modifier = Modifier.size(20.dp), color = color) },
            modifier = Modifier.weight(1f).fillMaxHeight().ailaSheetReveal(2),
            onClick = onSelectManual
        )
    }
}

@Composable
private fun ColumnScope.AddEventAssistantStep(
    aiPrompt: String,
    onAiPromptChange: (String) -> Unit,
    isGeneratingEvent: Boolean,
    aiGenerationError: String?,
    onGenerate: () -> Unit
) {
    Text(
        text = "Descrivi l’evento. Compilerò i dettagli: potrai modificarli prima di aggiungerlo al calendario.",
        style = MaterialTheme.typography.bodyMedium,
        color = AppTheme.TextMuted,
        modifier = Modifier.ailaSheetReveal(0).padding(bottom = AppTheme.Space12)
    )
    OutlinedTextField(
        value = aiPrompt,
        onValueChange = onAiPromptChange,
        enabled = !isGeneratingEvent,
        placeholder = { Text("Es. Inserisci la verifica di matematica di venerdì alle 10") },
        minLines = 3,
        colors = circolareplus.design.ailaFieldColors(),
        shape = RoundedCornerShape(AppTheme.SmallElementRadius),
        modifier = Modifier.fillMaxWidth().ailaSheetReveal(1)
    )
    Spacer(modifier = Modifier.height(AppTheme.Space16))
    Text(
        text = "Esempi rapidi",
        style = MaterialTheme.typography.labelMedium,
        color = AppTheme.TextMuted,
        modifier = Modifier.ailaSheetReveal(2).padding(bottom = AppTheme.Space8)
    )
    Column(
        modifier = Modifier.ailaSheetReveal(3),
        verticalArrangement = Arrangement.spacedBy(AppTheme.Space8)
    ) {
        AI_PROMPT_EXAMPLES.forEach { example ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(AppTheme.SmallElementRadius))
                    .background(AppTheme.TintSlate)
                    .clickable { onAiPromptChange(example) }
                    .padding(horizontal = AppTheme.Space12, vertical = AppTheme.Space12),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppIcons.Sparkle(modifier = Modifier.size(13.dp), color = AppTheme.TintVioletInk)
                Spacer(modifier = Modifier.width(AppTheme.Space8))
                Text(text = "\"$example\"", style = MaterialTheme.typography.bodyMedium, color = AppTheme.TextDark)
            }
        }
    }
    Spacer(modifier = Modifier.height(AppTheme.Space20))
    circolareplus.design.AilaPrimaryButton(
        text = "Compila i dettagli",
        onClick = onGenerate,
        enabled = aiPrompt.isNotBlank() && !isGeneratingEvent,
        fillMaxWidth = true,
        icon = { color -> AppIcons.Sparkle(modifier = Modifier.size(14.dp), color = color) }
    )
    aiGenerationError?.let {
        Text(it, color = AppTheme.TintRedInk, style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = AppTheme.Space12))
    }
    if (isGeneratingEvent) {
        Spacer(modifier = Modifier.height(AppTheme.Space12))
        // Lo stesso segno dell'attesa nella chat dell'Assistant: l'onda del marchio
        // che si muove dice "sta lavorando" anche quando l'AI locale ci mette un minuto.
        circolareplus.design.AilaAssistantWave(
            active = true,
            size = 22.dp,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
        Spacer(modifier = Modifier.height(AppTheme.Space8))
        AssistantElapsedLabel()
    }
}

/** Isola il timer di attesa (1 Hz) così il tick ricompone solo questo testo. */
@Composable
private fun AssistantElapsedLabel() {
    // Solo per il messaggio "sto ancora elaborando" sotto al pulsante: sull'AI locale una
    // generazione può durare fino a 90 secondi (vedi GENERATION_TIMEOUT_MILLIS in
    // LocalAiClassifier), e senza un segnale che si muove il pulsante "Generando..." fermo per
    // decine di secondi sembra bloccato, non lento.
    var generatingElapsedSeconds by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(1000)
            generatingElapsedSeconds++
        }
    }
    Text(
        text = if (generatingElapsedSeconds < 5) {
            "Sto leggendo la richiesta..."
        } else {
            "Con l'AI locale può richiedere fino a un minuto ($generatingElapsedSeconds s) — resta in attesa, sta ancora lavorando."
        },
        style = MaterialTheme.typography.bodySmall,
        color = AppTheme.TextMuted,
        modifier = Modifier.fillMaxWidth(),
        textAlign = androidx.compose.ui.text.style.TextAlign.Center
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColumnScope.AddEventManualStep(
    classLabel: String?,
    title: String,
    onTitleChange: (String) -> Unit,
    subject: String,
    onSubjectChange: (String) -> Unit,
    notes: String,
    onNotesChange: (String) -> Unit,
    selectedDateMillis: Long?,
    dateLabel: String,
    isPastDate: Boolean,
    onPickDate: () -> Unit,
    selectedEndDateMillis: Long?,
    endDateLabel: String,
    onPickEndDate: () -> Unit,
    onClearEndDate: () -> Unit,
    repeatFrequency: String,
    onRepeatFrequencyChange: (String) -> Unit,
    showMultiDayOptions: Boolean,
    onShowMultiDayOptionsChange: (Boolean) -> Unit,
    customWeekdays: Set<Int>,
    onCustomWeekdaysChange: (Set<Int>) -> Unit,
    customTimes: Map<Int, Int?>,
    onCustomTimesChange: (Map<Int, Int?>) -> Unit,
    expandedHourPicker: String?,
    onExpandedHourPickerChange: (String?) -> Unit,
    fromHour: Int?,
    onFromHourChange: (Int?) -> Unit,
    toHour: Int?,
    onToHourChange: (Int?) -> Unit,
    timetableSelection: Pair<Long?, circolareplus.data.TimetableLesson>?,
    onTimetableSelectionChange: (Pair<Long?, circolareplus.data.TimetableLesson>?) -> Unit,
    maxHours: Int,
    aiClockTime: String,
    onAiClockTimeChange: (String) -> Unit,
    category: CalendarEventCategory,
    onCategoryChange: (CalendarEventCategory) -> Unit,
    aiFilled: Boolean,
    eventRangeDays: Int,
    eventOccurrenceCount: Int,
    isForAllClass: Boolean,
    onIsForAllClassChange: (Boolean) -> Unit,
    selectedRecipientUserIds: List<String>,
    onSelectedRecipientUserIdsChange: (List<String>) -> Unit,
    recipientCandidates: List<User>,
    isLoadingRecipients: Boolean,
    recipientsError: String?
) {
    val lessonsForDate = remember(classLabel, selectedDateMillis) {
        selectedDateMillis?.let { millis ->
            circolareplus.data.SchoolTimetable.lessons(classLabel, epochMillisToIsoDate(millis))
        }.orEmpty()
    }
    val categoryLabels = remember { EVENT_CATEGORY_ORDER.map { eventCategoryLabel(it) } }
    val durationOptions = remember {
        listOf(
            "NONE" to "Un solo giorno", "RANGE" to "Più giorni consecutivi",
            "DAILY" to "Ogni giorno", "WEEKLY" to "Ogni settimana", "CUSTOM" to "Personalizzata"
        )
    }
    val durationOptionLabels = remember(durationOptions) { durationOptions.map { it.second } }
    val sortedCustomWeekdays = remember(customWeekdays) { customWeekdays.sorted() }

    if (aiFilled) {
        circolareplus.design.AilaAssistantBadge(
            text = "Generato da AILA Assistant",
            modifier = Modifier.ailaSheetReveal(0).padding(bottom = AppTheme.Space12)
        )
    }
    EventFormTextField(
        value = title, onValueChange = onTitleChange,
        label = "Titolo", placeholder = "Es. Verifica di inglese",
        modifier = Modifier.fillMaxWidth().ailaSheetReveal(1)
    )
    Spacer(modifier = Modifier.height(AppTheme.Space16))
    EventFormValueRow(
        label = "Data",
        value = remember(dateLabel) { dateLabel.replaceFirstChar { it.uppercase() } },
        onClick = onPickDate,
        icon = { AppIcons.Calendar(Modifier.size(20.dp), color = AppTheme.PrimaryBlue) },
        modifier = Modifier.ailaSheetReveal(2)
    )
    Spacer(modifier = Modifier.height(AppTheme.Space16))
    EventSubjectAutocomplete(
        value = subject,
        onValueChange = onSubjectChange,
        lessons = lessonsForDate,
        selectedLesson = timetableSelection?.second?.takeIf { lesson ->
            timetableSelection.first == selectedDateMillis &&
                subject.equals(lesson.subject, ignoreCase = true) &&
                fromHour == lesson.fromHour && toHour == lesson.toHour
        },
        hasDate = selectedDateMillis != null,
        onSelect = { lesson ->
            onSubjectChange(lesson.subject.lowercase().replaceFirstChar { it.uppercase() })
            if (repeatFrequency != "CUSTOM") {
                onTimetableSelectionChange(selectedDateMillis to lesson)
                onFromHourChange(lesson.fromHour)
                onToHourChange(lesson.toHour)
                onAiClockTimeChange("")
            }
        },
        fillHours = repeatFrequency != "CUSTOM",
        modifier = Modifier.fillMaxWidth().ailaSheetReveal(3)
    )
    Spacer(modifier = Modifier.height(AppTheme.Space16))
    // Ore della classe, modificabili anche dopo il completamento dalla materia.
    if (repeatFrequency != "CUSTOM") {
        if (aiClockTime.isNotBlank() && fromHour == null) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Orario: $aiClockTime", Modifier.weight(1f), color = AppTheme.TextDark)
                circolareplus.design.AilaTextButton(onClick = { onAiClockTimeChange("") }) { Text("Rimuovi orario") }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().ailaSheetReveal(3),
            horizontalArrangement = Arrangement.spacedBy(AppTheme.Space12)
        ) {
            HourDropdown(
                label = "Da",
                value = fromHour,
                maxHour = maxHours,
                expanded = expandedHourPicker == "FROM",
                onToggle = { onExpandedHourPickerChange(if (expandedHourPicker == "FROM") null else "FROM") },
                onSelect = {
                    onFromHourChange(it)
                    if (toHour != null && toHour < it) onToHourChange(it)
                    onExpandedHourPickerChange(null)
                },
                modifier = Modifier.weight(1f)
            )
            HourDropdown(
                label = "A",
                value = toHour,
                minHour = fromHour ?: 1,
                maxHour = maxHours,
                expanded = expandedHourPicker == "TO",
                onToggle = { onExpandedHourPickerChange(if (expandedHourPicker == "TO") null else "TO") },
                onSelect = { onToHourChange(it); onExpandedHourPickerChange(null) },
                modifier = Modifier.weight(1f)
            )
        }
    }
    if (isPastDate) {
        Text(
            text = "Questa data è già passata: scegli oggi o un giorno futuro.",
            style = MaterialTheme.typography.bodySmall,
            color = AppTheme.TintRedInk,
            modifier = Modifier.padding(top = AppTheme.Space8)
        )
    }
    Spacer(modifier = Modifier.height(AppTheme.Space16))
    EventFormDropdown(
        label = "Tipo di evento",
        options = categoryLabels,
        selectedIndex = EVENT_CATEGORY_ORDER.indexOf(category),
        onSelect = { onCategoryChange(EVENT_CATEGORY_ORDER[it]) },
        modifier = Modifier.fillMaxWidth().ailaSheetReveal(4)
    )
    Spacer(modifier = Modifier.height(AppTheme.Space16))
    val durationMode = if (repeatFrequency == "NONE" &&
        (showMultiDayOptions || selectedEndDateMillis != null)) "RANGE" else repeatFrequency
    EventFormDropdown(
        label = "Durata e ripetizione",
        options = durationOptionLabels,
        selectedIndex = durationOptions.indexOfFirst { it.first == durationMode },
        onSelect = {
            val mode = durationOptions[it].first
            onShowMultiDayOptionsChange(mode == "RANGE")
            onRepeatFrequencyChange(if (mode == "RANGE") "NONE" else mode)
            if (mode == "NONE") onClearEndDate()
            onExpandedHourPickerChange(null)
        },
        modifier = Modifier.fillMaxWidth().ailaSheetReveal(4)
    )
    if (repeatFrequency == "CUSTOM") {
        Spacer(modifier = Modifier.height(AppTheme.Space12))
        Text("Giorni e orari", style = MaterialTheme.typography.labelMedium, color = AppTheme.TextMuted)
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(top = AppTheme.Space8),
            horizontalArrangement = Arrangement.spacedBy(AppTheme.Space8),
            verticalArrangement = Arrangement.spacedBy(AppTheme.Space8)
        ) {
            circolareplus.util.ITALIAN_WEEKDAYS.forEachIndexed { index, day ->
                circolareplus.design.AnimatedFilterChip(
                    label = day.take(3).replaceFirstChar { it.uppercase() },
                    isSelected = index in customWeekdays,
                    onClick = {
                        onCustomWeekdaysChange(if (index in customWeekdays) customWeekdays - index else customWeekdays + index)
                        if (index !in customWeekdays) onCustomTimesChange(customTimes + (index to null))
                    }
                )
            }
        }
        sortedCustomWeekdays.forEach { weekday ->
            Row(modifier = Modifier.fillMaxWidth().padding(top = AppTheme.Space8), verticalAlignment = Alignment.CenterVertically) {
                Text(circolareplus.util.ITALIAN_WEEKDAYS[weekday].replaceFirstChar { it.uppercase() }, modifier = Modifier.weight(1f), color = AppTheme.TextDark)
                HourDropdown(
                    label = "Ora",
                    modifier = Modifier.weight(1f),
                    value = customTimes[weekday],
                    maxHour = maxHours,
                    expanded = expandedHourPicker == "CUSTOM_$weekday",
                    onToggle = { onExpandedHourPickerChange(if (expandedHourPicker == "CUSTOM_$weekday") null else "CUSTOM_$weekday") },
                    onSelect = { onCustomTimesChange(customTimes + (weekday to it)); onExpandedHourPickerChange(null) }
                )
            }
        }
    }
    if (repeatFrequency != "NONE" || showMultiDayOptions || selectedEndDateMillis != null) {
        Spacer(modifier = Modifier.height(AppTheme.Space12))
        EventFormValueRow(
            label = if (repeatFrequency == "NONE") "Giorni consecutivi fino al" else "Ripeti fino al",
            value = endDateLabel,
            enabled = selectedDateMillis != null,
            onClick = onPickEndDate,
            icon = { AppIcons.Calendar(Modifier.size(20.dp), color = AppTheme.PrimaryBlue) }
        )
        Text(
            text = when {
                selectedDateMillis == null -> "Scegli la data dell'evento prima di impostare la fine."
                repeatFrequency == "NONE" && selectedEndDateMillis == null -> "Scegli una data finale per estendere l’evento."
                repeatFrequency == "NONE" -> "$eventRangeDays giorni consecutivi · massimo un anno."
                selectedEndDateMillis == null -> "Scegli quando terminare: massimo un anno dalla prima data."
                else -> "$eventOccurrenceCount ${if (eventOccurrenceCount == 1) "occorrenza" else "occorrenze"} · massimo un anno."
            },
            style = MaterialTheme.typography.bodySmall,
            color = AppTheme.TextMuted,
            modifier = Modifier.padding(start = AppTheme.Space12, top = AppTheme.Space8)
        )
    }
    Spacer(modifier = Modifier.height(AppTheme.Space16))
    EventFormTextField(
        value = notes, onValueChange = onNotesChange,
        label = "Note (facoltative)", placeholder = "Aggiungi una nota",
        singleLine = false,
        modifier = Modifier.fillMaxWidth().ailaSheetReveal(5)
    )
    Spacer(modifier = Modifier.height(AppTheme.Space16))
    val recipientOptions = remember { listOf("Tutta la classe", "Persone specifiche") }
    EventFormDropdown(
        label = "Destinatari",
        options = recipientOptions,
        selectedIndex = if (isForAllClass) 0 else 1,
        onSelect = {
            val allClass = it == 0
            onIsForAllClassChange(allClass)
            if (allClass) onSelectedRecipientUserIdsChange(emptyList())
        },
        modifier = Modifier.fillMaxWidth().ailaSheetReveal(6)
    )
    if (!isForAllClass) {
        Spacer(modifier = Modifier.height(AppTheme.Space12))
        Text(
            text = "Seleziona fino a 5 persone",
            style = MaterialTheme.typography.bodySmall,
            color = AppTheme.TextFaint
        )
        Spacer(modifier = Modifier.height(AppTheme.Space8))
        when {
            isLoadingRecipients -> Text(
                text = "Carico l'elenco della classe...",
                style = MaterialTheme.typography.bodySmall,
                color = AppTheme.TextMuted
            )
            recipientsError != null -> Text(
                text = recipientsError,
                style = MaterialTheme.typography.bodySmall,
                color = AppTheme.TintRedInk
            )
            recipientCandidates.isEmpty() -> Text(
                text = "Nessun compagno registrato ancora. Compariranno qui appena si iscrivono.",
                style = MaterialTheme.typography.bodySmall,
                color = AppTheme.TextMuted
            )
            else -> FlowRow(
                horizontalArrangement = Arrangement.spacedBy(AppTheme.Space8),
                verticalArrangement = Arrangement.spacedBy(AppTheme.Space8)
            ) {
                recipientCandidates.forEach { candidate ->
                    val isSelected = candidate.id in selectedRecipientUserIds
                    val atLimit = !isSelected && selectedRecipientUserIds.size >= 5
                    LightweightRecipientChip(
                        label = "${candidate.firstName} ${candidate.lastName}".trim(),
                        isSelected = isSelected,
                        onClick = {
                            onSelectedRecipientUserIdsChange(
                                when {
                                    isSelected -> selectedRecipientUserIds - candidate.id
                                    atLimit -> selectedRecipientUserIds
                                    else -> selectedRecipientUserIds + candidate.id
                                }
                            )
                        }
                    )
                }
            }
        }
    }
    Spacer(modifier = Modifier.height(AppTheme.Space24))
}

/** Pillola leggera senza animazioni per evitare decine di AnimatedFilterChip nel FlowRow destinatari. */
@Composable
private fun LightweightRecipientChip(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val bgColor = if (isSelected) AppTheme.PrimaryBlue else AppTheme.SurfaceWhite
    val borderColor = if (isSelected) AppTheme.PrimaryBlue else AppTheme.FieldOutline
    val textColor = if (isSelected) {
        if (AppTheme.isNothing) AppTheme.OnSelection else Color.White
    } else AppTheme.TextMuted
    val shape = RoundedCornerShape(AppTheme.SmallElementRadius)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(bgColor)
            .border(1.dp, borderColor, shape)
            .clickable(onClick = onClick)
            .heightIn(min = 36.dp)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
            color = textColor,
            maxLines = 1
        )
    }
}

/** "3ª ora" o "Dalla 2ª alla 4ª ora"; vuoto se non e' stata scelta nessuna ora. */
private fun lessonHoursLabel(from: Int?, to: Int?): String = when {
    from == null && to == null -> ""
    from == null -> "${to}ª ora"
    to == null || to == from -> "${from}ª ora"
    else -> "Dalla ${from}ª alla ${to}ª ora"
}

/** Menu a discesa "Da / A" per scegliere un'ora di lezione, da 1 fino a [maxHour] (5 o 6, come la classe). */
@Composable
private fun HourDropdown(
    label: String,
    value: Int?,
    onSelect: (Int) -> Unit,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    minHour: Int = 1,
    maxHour: Int = 6
) {
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    EventFormValueRow(
        label = label,
        value = value?.let { "${it}ª ora" } ?: "Non impostata",
        onClick = { focusManager.clearFocus(); onToggle() },
        modifier = modifier,
        icon = { AppIcons.ChevronRight(Modifier.size(18.dp).rotate(90f), color = AppTheme.TextMuted) }
    )
    if (expanded) {
        val hours = (minHour..maxHour).toList()
        circolareplus.ui.screens.EventFormOptionsSheet(
            label = if (label == "Da") "Ora iniziale" else if (label == "A") "Ora finale" else label,
            options = hours.map { "${it}ª ora" },
            selectedIndex = hours.indexOf(value),
            onDismiss = { if (expanded) onToggle() },
            onSelect = { onSelect(hours[it]) }
        )
    }
}

/** Pulsante tondo del foglio "Nuovo evento" (indietro, chiudi): si schiaccia al tocco come gli altri. */
@Composable
private fun EventSheetHeading(onClose: () -> Unit, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = AppTheme.Space16),
        verticalAlignment = Alignment.CenterVertically
    ) {
        content()
        EventSheetRoundButton(onClick = onClose, description = "Chiudi") {
            AppIcons.Close(modifier = Modifier.size(16.dp), color = AppTheme.TextMuted)
        }
    }
}

private fun Modifier.eventCreationSheetPadding(): Modifier =
    fillMaxWidth().appImePadding()
        .padding(horizontal = AppTheme.Space16)
        .padding(top = AppTheme.Space12, bottom = AppTheme.Space24)

@Composable
private fun EventSheetSubmit(text: String, onClick: () -> Unit, enabled: Boolean) {
    Spacer(Modifier.height(AppTheme.Space12))
    HorizontalDivider(color = AppTheme.FieldOutline, modifier = Modifier.padding(bottom = AppTheme.Space12))
    circolareplus.design.AilaPrimaryButton(text, onClick, enabled = enabled, fillMaxWidth = true)
}

@Composable
private fun EventSheetRoundButton(
    onClick: () -> Unit,
    description: String = "Indietro",
    enabled: Boolean = true,
    icon: @Composable () -> Unit
) {
    val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(36.dp)
            .ailaMorphClip(interactionSource, pressedPercent = 28)
            .background(AppTheme.TintSlate)
            .semantics { contentDescription = description }
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        icon()
    }
}

/**
 * Foglio di dettaglio di un evento del calendario, aperto toccando la sua card.
 *
 * Prima `onEventClick` non faceva nulla: l'unica informazione visibile era quella già nella card
 * riassuntiva (titolo, ora o "Tutto il giorno", categoria). Note, destinatari specifici e chi ha
 * creato l'evento non erano raggiungibili da nessun'altra schermata.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EventDetailDialog(
    event: CalendarEvent,
    classmates: List<User>,
    currentUser: User,
    canEdit: Boolean,
    onEdit: () -> Unit,
    onOpenCircular: (Int) -> Unit,
    onDismiss: () -> Unit,
    onDelete: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    // X ed elimina: il foglio scende con la sua animazione e solo dopo si agisce (prima spariva di
    // colpo). Scrim, trascinamento e indietro scendono gia' da soli.
    fun closeAnimated(after: () -> Unit) {
        scope.launch {
            sheetState.hide()
            after()
        }
    }

    // Eliminare un evento lo toglie dal calendario di tutti quelli che lo vedono e non si annulla:
    // prima partiva al primo tocco.
    var confirmDelete by remember { mutableStateOf(false) }
    if (confirmDelete) {
        circolareplus.design.AilaConfirmDialog(
            title = "Eliminare l'evento?",
            message = "\"${event.title}\" sparisce dal calendario di tutti quelli che lo vedono.",
            onDismiss = { confirmDelete = false },
            onConfirm = {
                confirmDelete = false
                closeAnimated(onDelete)
            },
            confirmLabel = "Elimina evento"
        )
    }

    val dateLabel = remember(event.date) {
        val civil = circolareplus.util.parseIsoDate(event.date)
        if (civil != null) {
            val weekday = circolareplus.util.ITALIAN_WEEKDAYS.getOrNull(circolareplus.util.weekdayOf(civil)) ?: ""
            val month = circolareplus.util.ITALIAN_MONTHS.getOrNull(civil.month)?.lowercase() ?: ""
            "$weekday ${civil.day} $month ${civil.year}"
        } else event.date
    }

    // Nomi dei destinatari specifici: risolti da `classmates` (compagni + rappresentante, caricati
    // altrove) più l'utente corrente, che da solo non basterebbe a coprire il caso in cui il
    // rappresentante includa se stesso fra i destinatari.
    val peopleById = remember(classmates, currentUser) {
        classmates.associateBy { it.id } + (currentUser.id to currentUser)
    }
    val recipientNames = remember(event.visibleToUserIds, peopleById) {
        event.visibleToUserIds?.map { id ->
            peopleById[id]?.let { "${it.firstName} ${it.lastName}".trim() } ?: "Utente rimosso"
        }
    }

    circolareplus.design.AilaBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .appImePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = AppTheme.Space20)
                .padding(bottom = AppTheme.Space32)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().ailaSheetReveal(0).padding(bottom = AppTheme.Space16),
                verticalAlignment = Alignment.CenterVertically
            ) {
                circolareplus.design.AilaIconTile(tint = eventCategoryTint(event.category)) {
                    eventCategoryIcon(event.category, Modifier.size(20.dp), eventCategoryInk(event.category))
                }
                Spacer(modifier = Modifier.width(AppTheme.Space12))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = event.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = AppTheme.TextDark
                    )
                    Text(
                        text = eventCategoryLabel(event.category),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppTheme.TextMuted
                    )
                }
                EventSheetRoundButton(onClick = { closeAnimated(onDismiss) }) {
                    AppIcons.Close(modifier = Modifier.size(16.dp), color = AppTheme.TextMuted)
                }
            }

            if (event.isAiGenerated) {
                circolareplus.design.AilaAssistantBadge(
                    text = "Inserito da AILA Assistant",
                    modifier = Modifier.ailaSheetReveal(1).padding(bottom = AppTheme.Space16)
                )
            }

            EventDetailRow(label = "Data", value = dateLabel, modifier = Modifier.ailaSheetReveal(2))
            EventDetailRow(label = "Ora", value = event.time ?: "Tutto il giorno", modifier = Modifier.ailaSheetReveal(3))
            EventDetailRow(
                modifier = Modifier.ailaSheetReveal(4),
                label = "Visibile a",
                value = if (event.isForAll || recipientNames == null) {
                    "Tutta la classe"
                } else if (recipientNames.isEmpty()) {
                    "Nessuno (controlla la selezione)"
                } else {
                    recipientNames.joinToString(", ")
                }
            )

            if (!event.notes.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(AppTheme.Space8))
                Text(
                    text = "Note",
                    style = MaterialTheme.typography.labelMedium,
                    color = AppTheme.TextMuted,
                    modifier = Modifier.ailaSheetReveal(5).padding(bottom = AppTheme.Space4)
                )
                Text(
                    text = event.notes,
                    style = MaterialTheme.typography.bodyLarge,
                    color = AppTheme.TextDark,
                    modifier = Modifier.ailaSheetReveal(5)
                )
            }

            event.circularNumber?.let { number ->
                Spacer(modifier = Modifier.height(AppTheme.Space16))
                circolareplus.design.AilaSecondaryButton(
                    text = "Apri la circolare n. $number",
                    onClick = { closeAnimated { onOpenCircular(number) } },
                    modifier = Modifier.fillMaxWidth().ailaSheetReveal(6)
                )
            }

            Spacer(modifier = Modifier.height(AppTheme.Space24))
            if (canEdit) {
                circolareplus.design.AilaSecondaryButton(
                    text = "Modifica evento",
                    onClick = { closeAnimated(onEdit) },
                    modifier = Modifier.fillMaxWidth().ailaSheetReveal(6)
                )
                Spacer(modifier = Modifier.height(AppTheme.Space12))
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .ailaSheetReveal(6)
                    .clip(RoundedCornerShape(AppTheme.ButtonCornerRadius))
                    .background(AppTheme.TintRed)
                    .clickable { confirmDelete = true }
                    .padding(vertical = AppTheme.Space16),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppIcons.Trash(modifier = Modifier.size(14.dp), color = AppTheme.TintRedInk)
                Spacer(modifier = Modifier.width(AppTheme.Space8))
                Text(
                    text = "Elimina evento",
                    style = MaterialTheme.typography.titleSmall,
                    color = AppTheme.TintRedInk
                )
            }
        }
    }
}

/**
 * Dettaglio di un evento come pagina intera (Material): stessa informazione del foglio, ma nasce
 * dalla card toccata e ci ritorna (container transform). Il foglio ([EventDetailDialog]) resta per
 * Liquid Glass.
 */
@Composable
private fun EventDetailPage(
    event: CalendarEvent,
    classmates: List<User>,
    currentUser: User,
    canEdit: Boolean,
    onEdit: () -> Unit,
    onOpenCircular: (Int) -> Unit,
    onBack: () -> Unit,
    onDelete: () -> Unit
) {

    // Eliminare un evento lo toglie dal calendario di tutti quelli che lo vedono e non si annulla:
    // prima partiva al primo tocco.
    var confirmDelete by remember { mutableStateOf(false) }
    if (confirmDelete) {
        circolareplus.design.AilaConfirmDialog(
            title = "Eliminare l'evento?",
            message = "\"${event.title}\" sparisce dal calendario di tutti quelli che lo vedono.",
            onDismiss = { confirmDelete = false },
            onConfirm = {
                confirmDelete = false
                onDelete()
            },
            confirmLabel = "Elimina evento"
        )
    }
    val dateLabel = remember(event.date) {
        val civil = circolareplus.util.parseIsoDate(event.date)
        if (civil != null) {
            val weekday = circolareplus.util.ITALIAN_WEEKDAYS.getOrNull(circolareplus.util.weekdayOf(civil)) ?: ""
            val month = circolareplus.util.ITALIAN_MONTHS.getOrNull(civil.month)?.lowercase() ?: ""
            "$weekday ${civil.day} $month ${civil.year}"
        } else event.date
    }
    val peopleById = remember(classmates, currentUser) {
        classmates.associateBy { it.id } + (currentUser.id to currentUser)
    }
    val recipientNames = remember(event.visibleToUserIds, peopleById) {
        event.visibleToUserIds?.map { id ->
            peopleById[id]?.let { "${it.firstName} ${it.lastName}".trim() } ?: "Utente rimosso"
        }
    }
    Column(modifier = Modifier.fillMaxSize()) {
        circolareplus.design.AilaBackBar(title = "Evento", onBackClick = onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = AppTheme.Space16)
                .padding(top = AppTheme.Space8, bottom = AppTheme.Space32)
        ) {
            circolareplus.design.AilaCard {
                Column(modifier = Modifier.padding(AppTheme.Space16)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = AppTheme.Space16),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        circolareplus.design.AilaIconTile(tint = eventCategoryTint(event.category)) {
                            eventCategoryIcon(event.category, Modifier.size(20.dp), eventCategoryInk(event.category))
                        }
                        Spacer(modifier = Modifier.width(AppTheme.Space12))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = event.title,
                                style = MaterialTheme.typography.titleLarge,
                                color = AppTheme.TextDark
                            )
                            Text(
                                text = eventCategoryLabel(event.category),
                                style = MaterialTheme.typography.bodySmall,
                                color = AppTheme.TextMuted
                            )
                        }
                    }
                    if (event.isAiGenerated) {
                        circolareplus.design.AilaAssistantBadge(
                            text = "Inserito da AILA Assistant",
                            modifier = Modifier.padding(bottom = AppTheme.Space16)
                        )
                    }
                    EventDetailRow(label = "Data", value = dateLabel)
                    EventDetailRow(label = "Ora", value = event.time ?: "Tutto il giorno")
                    EventDetailRow(
                        label = "Visibile a",
                        value = if (event.isForAll || recipientNames == null) {
                            "Tutta la classe"
                        } else if (recipientNames.isEmpty()) {
                            "Nessuno (controlla la selezione)"
                        } else {
                            recipientNames.joinToString(", ")
                        }
                    )
                    if (!event.notes.isNullOrBlank()) {
                        Text(
                            text = "Note",
                            style = MaterialTheme.typography.labelMedium,
                            color = AppTheme.TextMuted,
                            modifier = Modifier.padding(bottom = AppTheme.Space4)
                        )
                        Text(text = event.notes, style = MaterialTheme.typography.bodyLarge, color = AppTheme.TextDark)
                    }
                }
            }
            event.circularNumber?.let { number ->
                Spacer(modifier = Modifier.height(AppTheme.Space16))
                circolareplus.design.AilaSecondaryButton(
                    text = "Apri la circolare n. $number",
                    onClick = { onOpenCircular(number) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(modifier = Modifier.height(AppTheme.Space16))
            if (canEdit) {
                circolareplus.design.AilaSecondaryButton(
                    text = "Modifica evento",
                    onClick = onEdit,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(AppTheme.Space12))
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(AppTheme.ButtonCornerRadius))
                    .background(AppTheme.TintRed)
                    .clickable { confirmDelete = true }
                    .padding(vertical = AppTheme.Space16),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppIcons.Trash(modifier = Modifier.size(14.dp), color = AppTheme.TintRedInk)
                Spacer(modifier = Modifier.width(AppTheme.Space8))
                Text(
                    text = "Elimina evento",
                    style = MaterialTheme.typography.titleSmall,
                    color = AppTheme.TintRedInk
                )
            }
        }
    }
}

@Composable
private fun EditCalendarEventDialog(
    event: CalendarEvent,
    isSaving: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onSave: (String, String, String?, CalendarEventCategory, String?, Boolean, List<String>?) -> Unit
) {
    var title by remember(event.id) { mutableStateOf(event.title) }
    var date by remember(event.id) { mutableStateOf(event.date) }
    var time by remember(event.id) { mutableStateOf(event.time.orEmpty()) }
    var notes by remember(event.id) { mutableStateOf(event.notes.orEmpty()) }
    var category by remember(event.id) { mutableStateOf(event.category) }
    var categoryMenu by remember { mutableStateOf(false) }
    var forAll by remember(event.id) { mutableStateOf(event.isForAll && event.visibleToUserIds.isNullOrEmpty()) }
    var recipients by remember(event.id) { mutableStateOf(event.visibleToUserIds.orEmpty()) }
    var people by remember(event.id) { mutableStateOf<List<User>>(emptyList()) }
    var rosterError by remember(event.id) { mutableStateOf<String?>(null) }
    var loadingPeople by remember(event.id) { mutableStateOf(true) }
    LaunchedEffect(event.id) {
        try { people = AppContainer.usersRepository.listStudents() }
        catch(e: CancellationException) { throw e }
        catch(e: Exception) { rosterError = "Impossibile caricare i destinatari. Riapri la modifica per riprovare." }
        finally { loadingPeople = false }
    }
    circolareplus.design.AilaAlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = { Text("Modifica evento") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text("Titolo") }, singleLine = true, enabled = !isSaving)
                OutlinedTextField(date, { date = it }, label = { Text("Data (AAAA-MM-GG)") }, singleLine = true, enabled = !isSaving)
                OutlinedTextField(time, { time = it }, label = { Text("Ora o ora di lezione") }, singleLine = true, enabled = !isSaving)
                Box {
                    circolareplus.design.AilaOutlinedButton(enabled = !isSaving, onClick = { categoryMenu = true }) { Text(eventCategoryLabel(category)) }
                    circolareplus.design.AilaDropdownMenu(expanded = categoryMenu, onDismissRequest = { categoryMenu = false }) {
                        CalendarEventCategory.entries.forEach { option ->
                            circolareplus.design.AilaDropdownMenuItem(text = { Text(eventCategoryLabel(option)) }, onClick = { category = option; categoryMenu = false })
                        }
                    }
                }
                OutlinedTextField(notes, { notes = it }, label = { Text("Note") }, minLines = 2, enabled = !isSaving)
                Text("Destinatari", style = MaterialTheme.typography.labelLarge, color = AppTheme.TextMuted)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = forAll, onClick = { if(!isSaving) forAll = true }, label = { Text("Tutta la classe") }, enabled = !isSaving)
                    FilterChip(selected = !forAll, onClick = { if(!isSaving) forAll = false }, label = { Text("Persone specifiche") }, enabled = !isSaving)
                }
                if(!forAll) {
                    if(loadingPeople) Text("Carico i destinatari…", color = AppTheme.TextMuted)
                    rosterError?.let { Text(it, color = AppTheme.TintRedInk) }
                    people.forEach { person ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            circolareplus.design.AilaCheckbox(checked = person.id in recipients, enabled = !isSaving,
                                onCheckedChange = { checked -> recipients = if(checked) recipients + person.id else recipients - person.id })
                            Text("${person.firstName} ${person.lastName}", color = AppTheme.TextDark)
                        }
                    }
                    if(!loadingPeople && people.isEmpty() && rosterError == null) Text("Nessuno studente disponibile.")
                }
                error?.let { Text(it, color = AppTheme.TintRedInk) }
            }
        },
        confirmButton = {
            circolareplus.design.AilaTextButton(onClick = { onSave(title.trim(), date.trim(), time.trim().ifBlank { null }, category, notes.trim().ifBlank { null }, forAll, if(forAll) null else recipients) }, enabled = !isSaving && (forAll || (recipients.isNotEmpty() && !loadingPeople && rosterError == null)) && title.isNotBlank() && date.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))) { Text(if (isSaving) "Salvataggio…" else "Salva") }
        },
        dismissButton = { circolareplus.design.AilaTextButton(enabled = !isSaving, onClick = onDismiss) { Text("Annulla") } }
    )
}

@Composable
private fun EventDetailRow(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier.padding(bottom = AppTheme.Space12)) {
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = AppTheme.TextMuted)
        Spacer(modifier = Modifier.height(AppTheme.Space4))
        Text(text = value, style = MaterialTheme.typography.bodyLarge, color = AppTheme.TextDark)
    }
}

private fun eventCategoryTint(category: CalendarEventCategory): Color = when (category) {
    CalendarEventCategory.VERIFICA, CalendarEventCategory.INTERROGAZIONE -> AppTheme.TintBlue
    CalendarEventCategory.PAGAMENTO -> AppTheme.TintAmber
    CalendarEventCategory.USCITA_DIDATTICA, CalendarEventCategory.ENTRATA -> AppTheme.TintGreen
    CalendarEventCategory.AVVISO -> AppTheme.TintRed
    else -> AppTheme.TintSlate
}

private fun eventCategoryInk(category: CalendarEventCategory): Color = when (category) {
    CalendarEventCategory.VERIFICA, CalendarEventCategory.INTERROGAZIONE -> AppTheme.TintBlueInk
    CalendarEventCategory.PAGAMENTO -> AppTheme.TintAmberInk
    CalendarEventCategory.USCITA_DIDATTICA, CalendarEventCategory.ENTRATA -> AppTheme.TintGreenInk
    CalendarEventCategory.AVVISO -> AppTheme.TintRedInk
    else -> AppTheme.TintSlateInk
}

/**
 * Card di scelta rapida del foglio "Nuovo evento": "AILA Assistant" (riempimento sfumato) e
 * "Crea manualmente" (contorno), affiancate come nel mockup di riferimento.
 */
@Composable
private fun EventCreationOptionCard(
    title: String,
    subtitle: String,
    highlighted: Boolean,
    icon: @Composable (Color) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (AppTheme.isNothing) {
        val ink = if (highlighted) AppTheme.BackgroundLight else AppTheme.TextDark
        Column(modifier.clip(RoundedCornerShape(24.dp)).background(if(highlighted)AppTheme.TextDark else AppTheme.TrackFill)
            .clickable(role=Role.Button,onClick=onClick).padding(18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            circolareplus.design.NothingDotIcon(if(highlighted)circolareplus.design.NothingSymbol.CHAT else circolareplus.design.NothingSymbol.DOCUMENT,
                Modifier.size(42.dp),ink)
            Text(title,style=MaterialTheme.typography.titleMedium,color=ink)
            Text(subtitle,style=MaterialTheme.typography.bodySmall,color=ink.copy(alpha=.8f))
            Box(Modifier.size(32.dp).clip(CircleShape).background(AppTheme.PrimaryBlue),contentAlignment=Alignment.Center) {
                AppIcons.ChevronRight(Modifier.size(16.dp),if(AppTheme.isDarkMode)Color.Black else Color.White)
            }
        }
        return
    }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(AppTheme.CardCornerRadius))
            .then(
                // La card evidenziata e' piena del blu primario in tutti e due gli stili, come il
                // pulsante primario del passo dopo (in Glass era una velatura azzurra pallida,
                // di un colore diverso dal resto). Quella normale: vetro in Glass, bianca col
                // contorno in Material.
                if (highlighted) Modifier
                    .background(AppTheme.PrimaryGradient)
                    .then(
                        if (AppTheme.isGlass) Modifier.border(1.dp, AppTheme.GlassEdge, RoundedCornerShape(AppTheme.CardCornerRadius))
                        else Modifier
                    )
                else if (AppTheme.isGlass) Modifier.ailaGlassSurface(RoundedCornerShape(AppTheme.CardCornerRadius))
                else Modifier
                    .background(AppTheme.SurfaceWhite)
                    .border(1.dp, AppTheme.FieldOutline, RoundedCornerShape(AppTheme.CardCornerRadius))
            )
            .clickable(role=Role.Button,onClick=onClick)
            .padding(AppTheme.Space16)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(AppTheme.SmallElementRadius))
                .background(if (highlighted) Color.White.copy(alpha = 0.2f) else AppTheme.TintViolet),
            contentAlignment = Alignment.Center
        ) {
            icon(if (highlighted && AppTheme.isNothing) AppTheme.BackgroundLight else if (highlighted) Color.White else AppTheme.TintVioletInk)
        }
        Spacer(modifier = Modifier.height(AppTheme.Space12))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = if (highlighted && AppTheme.isNothing) AppTheme.BackgroundLight else if (highlighted) Color.White else AppTheme.TextDark
        )
        Spacer(modifier = Modifier.height(AppTheme.Space4))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            // Sulla card piena del primario: il testo secondario "su gradiente" del tema.
            color = if(highlighted && AppTheme.isNothing) AppTheme.BackgroundLight.copy(alpha=.8f) else if (highlighted) AppTheme.OnGradientSecondary else AppTheme.TextMuted
        )
    }
}

/** Bozza locale di uno slot data mentre il rappresentante compila il modulo di creazione. */
private data class PollSlotDraft(val dateMillis: Long, val capacity: Int)

/**
 * Creazione di un sondaggio interrogazioni (solo Rappresentante). `PollsRepository.createPoll()`
 * esisteva già, ma senza questo modulo non c'era alcun modo di popolarlo dall'app: gli studenti
 * vedevano sempre "Nessun sondaggio disponibile".
 */
/**
 * Chiusura animata dei fogli di creazione: X e chiusura a fine operazione ([closeRequested]) fanno
 * prima scendere il foglio e solo dopo lo tolgono (con `onDismiss` direttamente spariva di colpo).
 * Scrim, indietro e trascinamento scendono gia' da soli.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun rememberSheetCloseAnimated(
    sheetState: androidx.compose.material3.SheetState,
    onDismiss: () -> Unit,
    closeRequested: Boolean
): () -> Unit {
    val scope = rememberCoroutineScope()
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    // Una sola chiusura per volta: un doppio tocco sulla X o X + fine operazione insieme
    // lanciavano due hide() e due onDismiss.
    val closing = remember { booleanArrayOf(false) }
    val close: () -> Unit = {
        if (!closing[0]) {
            closing[0] = true
            scope.launch {
                // Prima la tastiera: chiusa insieme al foglio, il contenuto (che segue la tastiera)
                // saltava mentre scendeva.
                keyboard?.hide()
                focusManager.clearFocus(force = true)
                sheetState.hide()
                currentOnDismiss()
            }
        }
    }
    LaunchedEffect(closeRequested) {
        if (closeRequested) close()
    }
    return close
}

/**
 * Intestazione condivisa dei fogli di creazione (evento, sondaggio, proposta): titolo a sinistra,
 * chiudi a destra. Stessa struttura del foglio "Nuovo evento" del Calendario, perché prima
 * ognuna delle tre creazioni aveva un aspetto diverso — questa era ancora un `AlertDialog` con
 * campi Material di default, mentre il Calendario era già passato al foglio.
 */
@Composable
private fun CreationSheetHeader(title: String, onClose: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = AppTheme.Space16),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = AppTheme.TextDark,
            modifier = Modifier.weight(1f)
        )
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(AppTheme.SmallElementRadius))
                .background(AppTheme.TintSlate)
                .clickable { onClose() },
            contentAlignment = Alignment.Center
        ) {
            AppIcons.Close(modifier = Modifier.size(16.dp), color = AppTheme.TextMuted)
        }
    }
}

/**
 * Creazione di un sondaggio interrogazioni (solo Rappresentante). `PollsRepository.createPoll()`
 * esisteva già, ma senza questo modulo non c'era alcun modo di popolarlo dall'app: gli studenti
 * vedevano sempre "Nessun sondaggio disponibile".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreatePollDialog(
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String, List<CreatePollSlotRequestDto>, List<String>?) -> Unit,
    closeRequested: Boolean = false
) {
    var subject by remember { mutableStateOf("") }
    // null = tutta la classe; altrimenti solo chi deve essere interrogato.
    var audience by remember { mutableStateOf<List<String>?>(null) }
    val slots = remember { mutableStateListOf<PollSlotDraft>() }
    var showDatePicker by remember { mutableStateOf(false) }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState()
        circolareplus.design.AilaDatePickerDialog(
            state = datePickerState,
            onDismiss = { showDatePicker = false },
            confirmLabel = "Aggiungi"
        ) {
            datePickerState.selectedDateMillis?.let { millis ->
                slots.add(PollSlotDraft(dateMillis = millis, capacity = 3))
            }
            showDatePicker = false
        }
    }

    PollCreationSheet(
        title = "Nuovo sondaggio interrogazioni",
        isSubmitting = isSubmitting,
        canSubmit = subject.isNotBlank() && slots.isNotEmpty() && audience?.isEmpty() != true,
        onDismiss = onDismiss,
        closeRequested = closeRequested,
        faded = showDatePicker,
        onSubmit = {
            onConfirm(
                subject.trim(),
                slots.map { CreatePollSlotRequestDto(epochMillisToIsoDate(it.dateMillis), it.capacity) },
                audience
            )
        }
    ) {
        EventFormTextField(
            value = subject,
            onValueChange = { subject = it },
            label = "Materia",
            placeholder = "Es. Inglese"
        )
        EventFormValueRow(
            label = "Date delle interrogazioni",
            value = "Aggiungi una data",
            onClick = { showDatePicker = true },
            icon = { AppIcons.Calendar(Modifier.size(20.dp), color = AppTheme.PrimaryBlue) }
        )
        if (slots.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(AppTheme.Space8)) {
                slots.forEachIndexed { index, slot ->
                    PollSlotDraftRow(
                        slot = slot,
                        onCapacityChange = { slots[index] = slot.copy(capacity = it) },
                        onRemove = { slots.removeAt(index) }
                    )
                }
            }
        }
        PollAudienceSelector(selectedIds = audience, onSelectionChange = { audience = it })
    }
}

@Composable
private fun PollSlotDraftRow(
    slot: PollSlotDraft,
    onCapacityChange: (Int) -> Unit,
    onRemove: () -> Unit
) {
    val isoDate = epochMillisToIsoDate(slot.dateMillis)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AppTheme.PickerShape)
            .background(AppTheme.FieldSurface)
            .border(1.dp, AppTheme.FieldOutline, AppTheme.PickerShape)
            .heightIn(min = 56.dp)
            .padding(horizontal = AppTheme.Space12, vertical = AppTheme.Space8),
        horizontalArrangement = Arrangement.spacedBy(AppTheme.Space4),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "${circolareplus.util.formatItalianDateWithWeekday(isoDate)} ${isoDate.take(4)}",
            style = MaterialTheme.typography.bodyMedium,
            color = AppTheme.TextDark,
            modifier = Modifier.weight(1f)
        )
        EventSheetRoundButton(
            onClick = { onCapacityChange(slot.capacity - 1) },
            description = "Riduci il numero di posti",
            enabled = slot.capacity > 1
        ) {
            Text("−", style = MaterialTheme.typography.titleSmall, color = if (slot.capacity > 1) AppTheme.TextDark else AppTheme.TextFaint)
        }
        Text(
            text = "${slot.capacity}",
            style = MaterialTheme.typography.labelLarge,
            color = AppTheme.TextDark
        )
        EventSheetRoundButton(onClick = { onCapacityChange(slot.capacity + 1) }, description = "Aumenta il numero di posti") {
            AppIcons.Plus(Modifier.size(16.dp), color = AppTheme.TextDark)
        }
        EventSheetRoundButton(onClick = onRemove, description = "Rimuovi la data") {
            AppIcons.Trash(Modifier.size(16.dp), color = AppTheme.TintRedInk)
        }
    }
}

/** Sondaggio a ordinamento, con una domanda e da 2 a 10 opzioni. */
@Composable
private fun CreateRankingPollDialog(
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String, List<String>, List<String>?) -> Unit,
    closeRequested: Boolean = false
) {
    var question by remember { mutableStateOf("") }
    val options = remember { mutableStateListOf("", "") }
    var audience by remember { mutableStateOf<List<String>?>(null) }
    val filled = options.map { it.trim() }.filter { it.isNotEmpty() }
    val hasDuplicates = filled.map { it.lowercase() }.distinct().size != filled.size
    val canSubmit = question.isNotBlank() && filled.size >= 2 && !hasDuplicates && audience?.isEmpty() != true

    PollCreationSheet(
        title = "Nuovo sondaggio a ordinamento",
        isSubmitting = isSubmitting,
        canSubmit = canSubmit,
        onDismiss = onDismiss,
        closeRequested = closeRequested,
        onSubmit = { onConfirm(question.trim(), filled, audience) }
    ) {
        EventFormTextField(
            value = question,
            onValueChange = { question = it.take(200) },
            label = "Domanda",
            placeholder = "Es. Dove andiamo in gita?"
        )
        Column(verticalArrangement = Arrangement.spacedBy(AppTheme.Space8)) {
            options.forEachIndexed { index, option ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(AppTheme.Space8),
                    verticalAlignment = Alignment.Bottom
                ) {
                    EventFormTextField(
                        value = option,
                        onValueChange = { options[index] = it.take(80) },
                        label = "Opzione ${index + 1}",
                        placeholder = "Scrivi un’opzione",
                        modifier = Modifier.weight(1f)
                    )
                    if (options.size > 2) {
                        Box(Modifier.height(56.dp), contentAlignment = Alignment.Center) {
                            EventSheetRoundButton(
                                onClick = { options.removeAt(index) },
                                description = "Rimuovi opzione ${index + 1}"
                            ) {
                                AppIcons.Trash(Modifier.size(16.dp), color = AppTheme.TintRedInk)
                            }
                        }
                    }
                }
            }
            if (options.size < 10) {
                circolareplus.design.AilaSecondaryButton(
                    text = "Aggiungi opzione",
                    onClick = { options.add("") },
                    icon = { color -> AppIcons.Plus(Modifier.size(15.dp), color = color) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Text(
                text = if (hasDuplicates) "Usa opzioni diverse."
                else "Aggiungi da 2 a 10 opzioni.",
                style = MaterialTheme.typography.bodySmall,
                color = if (hasDuplicates) AppTheme.TintRedInk else AppTheme.TextMuted
            )
        }
        PollAudienceSelector(selectedIds = audience, onSelectionChange = { audience = it })
    }
}

@Composable
private fun PollCreationSheet(
    title: String,
    isSubmitting: Boolean,
    canSubmit: Boolean,
    onDismiss: () -> Unit,
    closeRequested: Boolean,
    onSubmit: () -> Unit,
    faded: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    circolareplus.design.AilaOriginSheet(
        originKey = "pollCreateSheet",
        onDismiss = onDismiss,
        closeRequested = closeRequested,
        faded = faded
    ) { closeAnimated ->
        Column(Modifier.eventCreationSheetPadding()) {
            EventSheetHeading(onClose = closeAnimated) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = AppTheme.TextDark,
                    modifier = Modifier.weight(1f)
                )
            }
            Column(
                modifier = Modifier.weight(1f, fill = false).fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(AppTheme.Space16),
                content = content
            )
            EventSheetSubmit(
                text = if (isSubmitting) "Creazione…" else "Crea e pubblica",
                onClick = onSubmit,
                enabled = !isSubmitting && canSubmit
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddProposalDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String, String, Boolean, List<String>) -> Unit,
    closeRequested: Boolean = false
) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var isAnonymous by remember { mutableStateOf(false) }
    var attachments by remember { mutableStateOf<List<ContentAttachmentDto>>(emptyList()) }
    var uploadError by remember { mutableStateOf<String?>(null) }
    var uploading by remember { mutableStateOf(false) }
    var recording by remember { mutableStateOf(false) }
    var submitted by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val uploadContent: (IncomingContent) -> Unit = { file: IncomingContent ->
        if (attachments.size >= 5) uploadError = "Puoi allegare al massimo 5 file."
        else scope.launch {
            uploading = true; uploadError = null
            try { attachments = attachments + AppContainer.acaRepository.upload(file, persistLocal = false) }
            catch (e: Exception) { uploadError = e.message ?: "Caricamento non riuscito" }
            finally { uploading = false }
        }
    }
    val pickAttachment = rememberContentPicker(onError = { uploadError = it }, onPicked = uploadContent)
    val voiceRecorder = circolareplus.platform.rememberVoiceRecorder(
        onRecording = { recording = it },
        onError = { uploadError = it },
        onRecorded = uploadContent
    )

    circolareplus.design.AilaOriginSheet(
        originKey = "proposalCreateSheet",
        onDismiss = {
            if (!submitted && attachments.isNotEmpty()) scope.launch {
                attachments.forEach { try { AppContainer.acaRepository.removeAttachment(it.id) } catch (_: Exception) {} }
            }
            onDismiss()
        },
        closeRequested = closeRequested,
        // Il "+" della Bacheca sta in basso a destra: il foglio sale dal fondo.
        fromBottom = true
    ) { closeAnimated ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .appImePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = AppTheme.Space20)
                .padding(bottom = AppTheme.Space32)
        ) {
            CreationSheetHeader(title = "Nuova proposta", onClose = closeAnimated)

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Titolo") },
                singleLine = true,
                colors = circolareplus.design.ailaFieldColors(),
                shape = RoundedCornerShape(AppTheme.SmallElementRadius),
                modifier = Modifier.fillMaxWidth().ailaSheetReveal(0)
            )
            Spacer(modifier = Modifier.height(AppTheme.Space12))
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Descrizione") },
                minLines = 3,
                colors = circolareplus.design.ailaFieldColors(),
                shape = RoundedCornerShape(AppTheme.SmallElementRadius),
                modifier = Modifier.fillMaxWidth().ailaSheetReveal(1)
            )
            Spacer(modifier = Modifier.height(AppTheme.Space8))
            if (recording) {
                circolareplus.ui.screens.VoiceRecordingPanel(
                    onStop = voiceRecorder.stop,
                    onCancel = voiceRecorder.cancel,
                    subtitle = "Il vocale verrà allegato alla proposta."
                )
            } else {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(AppTheme.Space8)) {
                    circolareplus.design.AilaOutlinedButton(
                        onClick = pickAttachment,
                        enabled = !uploading && attachments.size < 5,
                        modifier = Modifier.weight(1f)
                    ) { Text(if (uploading) "Caricamento…" else "Allega${if (attachments.isEmpty()) "" else " (${attachments.size}/5)"}") }
                    circolareplus.design.AilaOutlinedButton(
                        onClick = voiceRecorder.start,
                        enabled = !uploading && attachments.size < 5,
                        modifier = Modifier.weight(1f)
                    ) { Text("Vocale") }
                }
            }
            attachments.forEach { item ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(item.fileName, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = AppTheme.TextMuted, maxLines = 1)
                    circolareplus.design.AilaTextButton(onClick = { attachments = attachments.filterNot { it.id == item.id }; scope.launch { try { AppContainer.acaRepository.removeAttachment(item.id) } catch (_: Exception) {} } }, enabled = !uploading) { Text("Rimuovi") }
                }
            }
            uploadError?.let { Text(it, color = AppTheme.TintRedInk, style = MaterialTheme.typography.bodySmall) }
            Spacer(modifier = Modifier.height(AppTheme.Space12))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { isAnonymous = !isAnonymous }
                    .ailaSheetReveal(2)
            ) {
                Text("Pubblica in forma anonima", style = MaterialTheme.typography.bodyMedium, color = AppTheme.TextDark)
                circolareplus.design.AilaSwitch(
                    checked = isAnonymous,
                    onCheckedChange = { isAnonymous = it }
                )
            }

            Spacer(modifier = Modifier.height(AppTheme.Space24))

            Row(horizontalArrangement = Arrangement.spacedBy(AppTheme.Space12), modifier = Modifier.ailaSheetReveal(3)) {
                circolareplus.design.AilaSecondaryButton(
                    text = "Annulla",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                )
                circolareplus.design.AilaPrimaryButton(
                    text = "Pubblica",
                    onClick = {
                        if (title.isNotBlank() && description.isNotBlank()) {
                            submitted = true
                            onConfirm(title.trim(), description.trim(), "GENERALE", isAnonymous, attachments.map { it.id })
                        }
                    },
                    enabled = title.isNotBlank() && description.isNotBlank(),
                    fillMaxWidth = true,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/**
 * Striscia "nessuna connessione", mostrata sopra al contenuto quando l'app è partita senza rete.
 *
 * Esiste perché prima quel caso non aveva alcuna rappresentazione: il ripristino della sessione
 * falliva, l'app cancellava il token e l'utente si ritrovava alla schermata di login senza
 * capire perché. Ora la sessione resta e questa riga dice cosa sta succedendo, con il modo per
 * riprovare quando la rete torna.
 */
@Composable
private fun OfflineBanner(
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(AppTheme.TintAmber)
            .padding(horizontal = AppTheme.Space16, vertical = AppTheme.Space12),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIcons.Warning(modifier = Modifier.size(18.dp), color = AppTheme.TintAmberInk)
        Spacer(modifier = Modifier.width(AppTheme.Space12))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Sei offline",
                style = MaterialTheme.typography.labelLarge,
                color = AppTheme.TintAmberInk
            )
            Text(
                text = offlineDataAgeLabel(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Normal,
                color = AppTheme.TintAmberInk
            )
        }
        Spacer(modifier = Modifier.width(AppTheme.Space8))
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable { onRetry() }
                .padding(horizontal = AppTheme.Space12, vertical = AppTheme.Space8),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppIcons.Refresh(modifier = Modifier.size(14.dp), color = AppTheme.TintAmberInk)
            Spacer(modifier = Modifier.width(AppTheme.Space4))
            Text(
                text = "Riprova",
                style = MaterialTheme.typography.labelMedium,
                color = AppTheme.TintAmberInk
            )
        }
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable { onDismiss() }
                .semantics { contentDescription = "Chiudi" },
            contentAlignment = Alignment.Center
        ) {
            AppIcons.Close(modifier = Modifier.size(14.dp), color = AppTheme.TintAmberInk.copy(alpha = 0.75f))
        }
    }
}

/**
 * Schermata mostrata quando la sessione è ancora valida ma non c'è né rete né una copia locale
 * del profilo (caso raro: primo avvio dopo l'installazione senza connessione). Non è un login,
 * perché il token c'è ancora: è un'attesa con un pulsante per riprovare. Il logout resta a
 * disposizione, ma è una scelta esplicita e non più una conseguenza automatica dell'assenza di rete.
 */
@Composable
private fun OfflineGateScreen(
    onRetry: () -> Unit,
    onLogout: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.BackgroundLight)
            .appSafeDrawingPadding()
            .appContentWidth(MaxFormWidth),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.padding(AppTheme.Space32),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            circolareplus.design.AilaLogoTile(size = 64.dp, glow = true)
            Spacer(modifier = Modifier.height(AppTheme.Space24))
            Text(
                text = "Nessuna connessione",
                style = MaterialTheme.typography.titleLarge,
                color = AppTheme.TextDark
            )
            Spacer(modifier = Modifier.height(AppTheme.Space8))
            Text(
                text = "Non riesco a raggiungere il server e non ho ancora una copia del tuo " +
                    "profilo su questo dispositivo. Il tuo accesso è salvo: riprova appena torni online.",
                style = MaterialTheme.typography.bodyMedium,
                color = AppTheme.TextMuted,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            Spacer(modifier = Modifier.height(AppTheme.Space24))
            circolareplus.design.AilaPrimaryButton(
                text = "Riprova",
                onClick = onRetry,
                fillMaxWidth = true,
                icon = { tint -> AppIcons.Refresh(modifier = Modifier.size(15.dp), color = tint) }
            )
            Spacer(modifier = Modifier.height(AppTheme.Space12))
            circolareplus.design.AilaSecondaryButton(
                text = "Esci dall'account",
                onClick = onLogout,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}


/** Testo della striscia offline: da quanto sono i dati che si stanno guardando. */
private fun offlineDataAgeLabel(): String {
    val last = AppContainer.settings.lastOnlineSyncMillis
    if (last <= 0L) return "Stai consultando i dati salvati sul telefono. Voti e modifiche tornano con la rete."
    val minutes = ((circolareplus.platform.currentTimeMillis() - last).coerceAtLeast(0L)) / 60_000L
    val age = when {
        minutes < 1 -> "adesso"
        minutes < 60 -> "$minutes min fa"
        minutes < 60 * 24 -> "${minutes / 60} h fa"
        else -> "${minutes / (60 * 24)} g fa"
    }
    return "Dati salvati aggiornati $age. Puoi consultare tutto; voti e modifiche tornano con la rete."
}

/** Chiave dell'origine del container transform del dettaglio circolare. */
private const val DETAIL_TRANSFORM_KEY = "circularDetail"
private const val EVENT_DETAIL_KEY = "eventDetail"
private const val ADD_EVENT_KEY = "addEventSheet"

/**
 * Material fra due schermate a tutto schermo ("shared axis Z"): la nuova entra dissolvendosi e
 * crescendo da [MATERIAL_PAGE_SMALL], quella sotto si allontana ingrandendosi fino a
 * [MATERIAL_PAGE_BEHIND]; indietro l'inverso. Prima la nuova cresceva solo dal 94% in 240 ms e
 * quasi non si notava. [MATERIAL_PAGE_HOLD_MS] e' quanto resta composta la pagina che esce, piu'
 * dell'animazione anche se i primi fotogrammi sono lenti.
 */
private const val MATERIAL_PAGE_ENTER_MS = 260
private const val MATERIAL_PAGE_EXIT_MS = 190
private const val MATERIAL_PAGE_HOLD_MS = 900
private const val MATERIAL_PAGE_SMALL = 0.85f
private const val MATERIAL_PAGE_BEHIND = 1.08f

/** Curva "emphasized decelerate" di Material 3: parte decisa e si posa piano. */
private val MaterialEmphasizedDecelerate = androidx.compose.animation.core.CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

/** Da dove si e' arrivati a una tab aprendola da Ricerca o Assistant: serve a "indietro". */
/** Tessera da cui la Ricerca "esplode" verso una tab: dove e com'e' fatta, e il suo colore. */
private class ExplodeInfo(val origin: circolareplus.design.AilaTransformOrigin, val color: Color)

private class ReturnPoint(
    val search: Boolean,
    val assistant: Boolean,
    val fromTab: MainTab,
    val targetTab: MainTab
)

/** Le schermate a tutto schermo della shell; `depth` decide il verso del push/pop. */
private enum class ShellRoute(val depth: Int) {
    TABS(0),
    ACA(1),
    FORUM(2),
    CONTENT(3),
    LOCAL_FILES(2),
    PROFILE(1),
    SETTINGS(2),
    PRIVACY(3),
    BACKGROUND_DEBUG(3),
    CLASS_ROSTER(2),
    // Piu' profonda di SEARCH: si apre anche dalla Ricerca, e a parita' di profondita' l'apertura
    // sembrava un "indietro" (pagina che arriva da dietro invece che da davanti).
    ASSISTANT(2),
    SEARCH(1),
    NOTIFICATIONS(1),
    GITA(1),
    BUREAUCRACY(1),
    SEATMAP_SIMULATION(1),
    SEATMAP_PROPOSALS(1),
    SEATMAP_EDITOR(2)
}


/**
 * Barra delle tab "flottante": una pillola staccata dai bordi, con ombra morbida, al posto della
 * barra fissa a tutta larghezza. Le voci non selezionate mostrano solo l'icona; quella attiva si
 * allarga in una pillola blu con icona e nome. Cambiando tab la pillola si sposta con una molla
 * leggermente elastica: la voce nuova si allarga e mostra il nome, la vecchia si richiude.
 *
 * Solo icone per le voci spente perche' cinque etichette in una pillola stretta andavano
 * accorciate ("Calend.", "Mappa"); il nome della sezione in cui ci si trova resta sempre scritto.
 */
@Composable
private fun UnreadTabIcon(hasUnread: Boolean, icon: @Composable () -> Unit) {
    Box {
        icon()
        if (hasUnread) Box(Modifier.align(Alignment.TopEnd).offset(x = 3.dp, y = (-2).dp)
            .size(7.dp).background(AppTheme.PrimaryBlue, androidx.compose.foundation.shape.CircleShape))
    }
}

/**
 * Isola la lettura di `WindowInsets.ime` in un piccolo composable separato: in questo modo
 * l'animazione di apertura/chiusura della tastiera non ricompone mai l'intera MainAppShell
 * (e le schermate delle tab) a ogni singolo fotogramma.
 */
@Composable
private fun FloatingTabBarImeOverlay(
    hidden: Boolean,
    selectedTab: MainTab,
    unreadTabs: Set<MainTab>,
    onSelect: (MainTab) -> Unit,
    dragPosition: androidx.compose.runtime.State<Float?>,
    hazeState: dev.chrisbanes.haze.HazeState?,
    modifier: Modifier = Modifier
) {
    val imeVisible = WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current) > 0
    androidx.compose.animation.AnimatedVisibility(
        visible = !imeVisible && !hidden,
        modifier = modifier,
        enter = if (AppTheme.reduceMotion) androidx.compose.animation.fadeIn(circolareplus.design.ailaFadeSpec())
            else androidx.compose.animation.slideInVertically { it } + androidx.compose.animation.fadeIn(),
        exit = if (AppTheme.reduceMotion) androidx.compose.animation.fadeOut(circolareplus.design.ailaFadeSpec(circolareplus.design.AilaDuration.Quick))
            else androidx.compose.animation.slideOutVertically { it } + androidx.compose.animation.fadeOut()
    ) {
        FloatingTabBar(
            selectedTab = selectedTab,
            unreadTabs = unreadTabs,
            onSelect = onSelect,
            dragPosition = dragPosition,
            hazeState = hazeState
        )
    }
}

@Composable
private fun FloatingTabBar(
    selectedTab: MainTab,
    unreadTabs: Set<MainTab>,
    onSelect: (MainTab) -> Unit,
    /** Posizione delle pagine mentre si trascina (vedi tabBarDrag), null altrimenti. */
    dragPosition: androidx.compose.runtime.State<Float?>,
    hazeState: dev.chrisbanes.haze.HazeState? = null
) {
    if (AppTheme.isNothing) {
        Row(Modifier.fillMaxWidth().padding(bottom = circolareplus.design.tabBarSystemInset())
            .padding(horizontal = 16.dp, vertical = 12.dp).height(72.dp)
            .clip(RoundedCornerShape(28.dp)).background(AppTheme.SurfaceWhite)
            .border(1.dp, AppTheme.Hairline, RoundedCornerShape(28.dp)).padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            MainTab.entries.forEach { tab ->
                NothingTabItem(tab, tab == selectedTab, tab in unreadTabs, { onSelect(tab) }, Modifier.weight(1f))
            }
        }
        return
    }
    val shape = RoundedCornerShape(32.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = circolareplus.design.tabBarSystemInset())
            .padding(horizontal = AppTheme.Space16, vertical = AppTheme.Space12),
        contentAlignment = Alignment.Center
    ) {
        if (AppTheme.isGlass) {
            Row(
                modifier = Modifier
                    // Su tablet e iPad la pillola non si allunga per tutto lo schermo.
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .height(64.dp)
                    .tabBarSurface(shape, hazeState)
                    .padding(AppTheme.Space8),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassTabBarContent(
                    selectedTab = selectedTab,
                    unreadTabs = unreadTabs,
                    onSelect = onSelect,
                    dragPosition = dragPosition
                )
            }
        } else {
            val tabs = MainTab.entries
            val lite = AppTheme.liteEffects
            val settles = remember {
                tabs.map { tab -> androidx.compose.animation.core.Animatable(if (tab == selectedTab) 1f else 0f) }
            }
            val progressReaders = remember(dragPosition) {
                tabs.indices.map { index ->
                    val settle = settles[index]
                    val reader: () -> Float = {
                        dragPosition.value?.let { (1f - kotlin.math.abs(it - index)).coerceIn(0f, 1f) }
                            ?: settle.value
                    }
                    reader
                }
            }
            val isDragging by remember(dragPosition) { derivedStateOf { dragPosition.value != null } }
            val latestSelectedTab by rememberUpdatedState(selectedTab)
            androidx.compose.ui.layout.Layout(
                modifier = Modifier
                    // Su tablet e iPad la pillola non si allunga per tutto lo schermo.
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .height(64.dp)
                    .tabBarSurface(shape, hazeState)
                    .padding(AppTheme.Space8),
                content = {
                    tabs.forEachIndexed { index, tab ->
                        FloatingTabItem(
                            tab = tab,
                            hasUnread = tab in unreadTabs,
                            selected = tab == selectedTab,
                            isDragging = isDragging,
                            settle = settles[index],
                            dragPosition = dragPosition,
                            tabIndex = index,
                            readProgress = progressReaders[index],
                            onClick = { onSelect(tab) }
                        )
                    }
                }
            ) { measurables, constraints ->
                val count = measurables.size
                val totalWidth = constraints.maxWidth
                val totalHeight = constraints.maxHeight
                val selectedNow = latestSelectedTab
                val weights = FloatArray(count) { i ->
                    if (lite) {
                        if (tabs[i] == selectedNow) 2.8f else 1f
                    } else {
                        1f + 1.8f * progressReaders[i]().coerceAtLeast(0f)
                    }
                }
                var weightSum = 0f
                for (w in weights) weightSum += w
                val placeables = arrayOfNulls<androidx.compose.ui.layout.Placeable>(count)
                var used = 0
                for (i in 0 until count) {
                    val w = if (i == count - 1) {
                        (totalWidth - used).coerceAtLeast(0)
                    } else {
                        ((totalWidth * weights[i]) / weightSum + 0.5f).toInt().coerceIn(0, (totalWidth - used).coerceAtLeast(0))
                    }
                    used += w
                    placeables[i] = measurables[i].measure(
                        androidx.compose.ui.unit.Constraints.fixed(w, totalHeight)
                    )
                }
                layout(totalWidth, totalHeight) {
                    var x = 0
                    val isRtl = layoutDirection == LayoutDirection.Rtl
                    for (i in 0 until count) {
                        val p = placeables[i] ?: continue
                        val posX = if (isRtl) totalWidth - x - p.width else x
                        p.place(posX, 0)
                        x += p.width
                    }
                }
            }
        }
    }
}

/**
 * Fondo della barra delle tab, in basso (telefono) o laterale (tablet e iPad): vetro sfocato in
 * Liquid Glass, pillola piena con ombra in Material.
 */
@Composable
private fun Modifier.tabBarSurface(
    shape: androidx.compose.ui.graphics.Shape,
    hazeState: dev.chrisbanes.haze.HazeState?
): Modifier = this.then(
    if (AppTheme.isGlass) {
        // Liquid Glass: vetro traslucido (il contenuto che scorre sotto si
        // intravede), ombra appena accennata e un filo di luce sul bordo, piu'
        // chiaro in alto come un riflesso.
        Modifier
            .shadow(elevation = 10.dp, shape = shape, ambientColor = Color(0x1A1B2E7A), spotColor = Color(0x261B2E7A))
            .clip(shape)
            // Sfocatura vera di quello che scorre sotto (Haze), con un velo
            // bianco (o scuro) sopra: il "vetro smerigliato" di iOS.
            .then(
                if (hazeState != null) Modifier.hazeEffect(
                    state = hazeState,
                    style = dev.chrisbanes.haze.HazeStyle(
                        backgroundColor = AppTheme.GlassBase,
                        // Piu' trasparente: il contenuto sotto si vede sfocato
                        // ma riconoscibile, come la tab bar di iOS 26.
                        tint = dev.chrisbanes.haze.HazeTint(
                            if (AppTheme.isDarkMode) Color(0x14202430) else Color(0x14FFFFFF)
                        ),
                        // Sfocatura leggera: 12dp tiene il vetro satinato trasparente riducendo il carico GPU su fascia media.
                        blurRadius = 12.dp,
                        noiseFactor = 0f
                    )
                ) else Modifier.background(
                    // Senza sfocatura (PWA) il contenuto sotto si leggerebbe nitido: velo piu' fitto.
                    if (AppTheme.liteEffects) {
                        if (AppTheme.isDarkMode) Color(0xF5202430) else Color(0xFAFFFFFF)
                    } else {
                        if (AppTheme.isDarkMode) Color(0xA6202430) else Color(0xB8FFFFFF)
                    }
                )
            )
            // Bordo speculare come gli altri vetri (luce dall'alto a sinistra).
            .border(1.dp, AppTheme.GlassEdge, shape)
    } else {
        // Material Expressive: pillola piena "surface container", senza bordo,
        // con l'ombra bassa delle barre flottanti di M3. Il tono e' lo stesso di DeskFloor (il
        // "surface container" del tema), invece di una sua copia quasi uguale scritta qui.
        Modifier
            .shadow(elevation = 6.dp, shape = shape)
            .clip(shape)
            .background(AppTheme.DeskFloor)
    }
)

/** Spazio a sinistra occupato dalla barra laterale su tablet medi. */
private val RailInset = 104.dp

/** Larghezza della sidebar fissa su PC / schermi desktop (>= DesktopSidebarMinWidth). */
private val DesktopSidebarWidth = 224.dp

/**
 * Sidebar di navigazione fissa per PC / desktop: ancorata a tutta altezza a sinistra con marchio
 * in cima, voci orizzontali con icona ed etichetta chiara e separatore sottile dal contenuto.
 */
@Composable
private fun DesktopNavigationSidebar(
    selectedTab: MainTab,
    unreadTabs: Set<MainTab>,
    onSelect: (MainTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val desktopOrder = remember {
        listOf(MainTab.HOME, MainTab.CALENDAR, MainTab.CLASS, MainTab.POLLS, MainTab.SEATMAP)
    }
    Row(
        modifier = modifier
            .fillMaxHeight()
            .width(DesktopSidebarWidth)
            .background(if (AppTheme.isNothing) AppTheme.BackgroundLight else AppTheme.SurfaceWhite)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Bottom))
                .padding(horizontal = AppTheme.Space12, vertical = AppTheme.Space20),
            verticalArrangement = Arrangement.spacedBy(AppTheme.Space4)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AppTheme.Space8)
                    .padding(bottom = AppTheme.Space16),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppTheme.Space12)
            ) {
                circolareplus.design.AilaBrandMark(size = 36.dp)
                Text(
                    text = if (AppTheme.isNothing) "AILA / NOTHING" else "AILA",
                    style = if (AppTheme.isNothing) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = AppTheme.TextDark,
                    maxLines = 1
                )
            }
            HorizontalDivider(
                color = AppTheme.Hairline,
                modifier = Modifier.padding(horizontal = AppTheme.Space8).padding(bottom = AppTheme.Space12)
            )
            desktopOrder.forEach { tab ->
                val selected = tab == selectedTab
                val hasUnread = tab in unreadTabs
                val activeBg = when {
                    AppTheme.isNothing -> AppTheme.TextDark
                    AppTheme.isGlass -> AppTheme.GlassSelectionTint
                    else -> AppTheme.SelectionContainer
                }
                val ink = when {
                    selected && AppTheme.isNothing -> AppTheme.BackgroundLight
                    selected && AppTheme.isGlass -> AppTheme.PrimaryBlue
                    selected -> AppTheme.OnSelection
                    else -> AppTheme.TextMuted
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (selected) activeBg else Color.Transparent)
                        .clickable(onClick = { onSelect(tab) })
                        .semantics {
                            contentDescription = tab.title
                            role = Role.Tab
                            this.selected = selected
                            if (hasUnread) stateDescription = "Da leggere"
                        }
                        .padding(horizontal = AppTheme.Space12),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AppTheme.Space12)
                ) {
                    val iconModifier = Modifier.size(20.dp)
                    when (tab) {
                        MainTab.HOME -> AppIcons.Home(modifier = iconModifier, color = ink)
                        MainTab.CALENDAR -> AppIcons.Calendar(modifier = iconModifier, color = ink)
                        MainTab.CLASS -> AppIcons.Document(modifier = iconModifier, color = ink)
                        MainTab.SEATMAP -> AppIcons.Chair(modifier = iconModifier, color = ink)
                        MainTab.POLLS -> AppIcons.Poll(modifier = iconModifier, color = ink)
                    }
                    Text(
                        text = if (tab == MainTab.SEATMAP) "Mappa Posti" else tab.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = ink,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (hasUnread) {
                        Box(
                            Modifier
                                .size(7.dp)
                                .background(
                                    if (selected && AppTheme.isNothing) AppTheme.BackgroundLight else AppTheme.PrimaryBlue,
                                    androidx.compose.foundation.shape.CircleShape
                                )
                        )
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(1.dp)
                .background(AppTheme.Hairline)
        )
    }
}

/** Larghezza della lista delle circolari quando la circolare aperta le sta accanto. */
private val CircularsListPaneWidth = 400.dp

/**
 * La barra delle tab su tablet e iPad: una colonna di vetro (o pillola Material) staccata dal
 * bordo sinistro, con icona e nome per ogni voce, come la barra laterale di iPadOS e la
 * navigation rail di Material. Stesso fondo della barra in basso (vedi [tabBarSurface]).
 */
@Composable
private fun FloatingTabRail(
    selectedTab: MainTab,
    unreadTabs: Set<MainTab>,
    onSelect: (MainTab) -> Unit,
    hazeState: dev.chrisbanes.haze.HazeState?,
    modifier: Modifier = Modifier
) {
    if (AppTheme.isNothing) {
        Column(modifier.padding(start = 12.dp).width(80.dp).clip(RoundedCornerShape(28.dp))
            .background(AppTheme.SurfaceWhite).border(1.dp, AppTheme.Hairline, RoundedCornerShape(28.dp))
            .padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            MainTab.entries.forEach { tab -> NothingTabItem(tab, tab == selectedTab, tab in unreadTabs, { onSelect(tab) }) }
        }
        return
    }
    Column(
        modifier = modifier
            .padding(start = AppTheme.Space12)
            .width(80.dp)
            .tabBarSurface(RoundedCornerShape(36.dp), hazeState)
            // Stesso margine interno su tutti i lati, come la pillola della barra in basso.
            .padding(AppTheme.Space8),
        verticalArrangement = Arrangement.spacedBy(AppTheme.Space4),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        MainTab.entries.forEach { tab ->
            FloatingRailItem(tab = tab, selected = tab == selectedTab, hasUnread = tab in unreadTabs, onClick = { onSelect(tab) })
        }
    }
}

@Composable
private fun FloatingRailItem(tab: MainTab, selected: Boolean, hasUnread: Boolean, onClick: () -> Unit) {
    val progressState = if (AppTheme.liteEffects) null else androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        // Molla viva da selezione, senza rimbalzo con "Riduci movimento".
        animationSpec = circolareplus.design.ailaBouncySpring(),
        label = "railItem"
    )
    // Stessi colori delle voci della barra in basso (vedi FloatingTabItem).
    val activeInk = if (AppTheme.isGlass) AppTheme.PrimaryBlue else AppTheme.OnSelection
    val inactiveInk = if (AppTheme.isGlass) AppTheme.TextDark.copy(alpha = 0.75f) else AppTheme.TextMuted
    val ink = if (selected) activeInk else inactiveInk
    // Fondo della voce attiva: i token di selezione del tema, uguali nella barra in basso e in
    // quella laterale (prima la stessa logica era copiata a mano nelle due voci).
    val tint = if (AppTheme.isGlass) AppTheme.GlassSelectionTint else AppTheme.SelectionContainer
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .semantics {
                contentDescription = tab.title
                role = Role.Tab
                this.selected = selected
                if (hasUnread) stateDescription = "Da leggere"
            }
            .padding(vertical = AppTheme.Space8),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // L'indicatore della voce attiva sta dietro l'icona, come nella navigation rail di M3.
        Box(
            modifier = Modifier
                .size(width = 56.dp, height = 32.dp)
                .clip(RoundedCornerShape(16.dp))
                .drawBehind {
                    val a = progressState?.value?.coerceIn(0f, 1f) ?: if (selected) 1f else 0f
                    if (a > 0f) drawRect(tint, alpha = a)
                },
            contentAlignment = Alignment.Center
        ) {
            val iconModifier = Modifier.size(22.dp).ailaSelectionPop(selected)
            UnreadTabIcon(hasUnread) {
                when (tab) {
                    MainTab.HOME -> AppIcons.Home(modifier = iconModifier, color = ink)
                    MainTab.CALENDAR -> AppIcons.Calendar(modifier = iconModifier, color = ink)
                    MainTab.CLASS -> AppIcons.Document(modifier = iconModifier, color = ink)
                    MainTab.SEATMAP -> AppIcons.Chair(modifier = iconModifier, color = ink)
                    MainTab.POLLS -> AppIcons.Poll(modifier = iconModifier, color = ink)
                }
            }
        }
        Spacer(modifier = Modifier.height(AppTheme.Space4))
        Text(
            text = if (tab == MainTab.SEATMAP) "Posti" else tab.title,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = ink,
            maxLines = 1,
            softWrap = false,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
        )
    }
}

/**
 * Pannello a destra della lista delle circolari sugli schermi larghi: la circolare aperta, oppure
 * un invito a sceglierne una. Cambiando circolare la vecchia sfuma nella nuova.
 */
@Composable
private fun CircularDetailPane(
    circular: Circular?,
    modifier: Modifier = Modifier,
    content: @Composable (Circular) -> Unit
) {
    Row(modifier = modifier) {
        // Filo di separazione fra lista e circolare.
        Box(modifier = Modifier.fillMaxHeight().width(1.dp).background(AppTheme.Hairline))
        // Per numero: se la stessa circolare arriva aggiornata dal server non si ridisegna da capo
        // (il PDF gia' mostrato resterebbe da rifare).
        val latest = androidx.compose.runtime.rememberUpdatedState(circular)
        androidx.compose.animation.Crossfade(
            targetState = circular?.number,
            modifier = Modifier.weight(1f).fillMaxHeight(),
            label = "circularDetailPane"
        ) { number ->
            val shown = remember(number) { latest.value?.takeIf { it.number == number } }
            val current = latest.value?.takeIf { it.number == number } ?: shown
            if (current == null) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(AppTheme.Space24),
                    contentAlignment = Alignment.Center
                ) {
                    circolareplus.design.AilaEmptyState(
                        title = "Nessuna circolare aperta",
                        message = "Scegli una circolare dalla lista: la leggi qui, accanto alle altre."
                    )
                }
            } else {
                content(current)
            }
        }
    }
}

@Composable
private fun FloatingTabItem(
    tab: MainTab,
    hasUnread: Boolean,
    selected: Boolean,
    isDragging: Boolean,
    settle: androidx.compose.animation.core.Animatable<Float, androidx.compose.animation.core.AnimationVector1D>,
    dragPosition: androidx.compose.runtime.State<Float?>,
    tabIndex: Int,
    readProgress: () -> Float,
    onClick: () -> Unit
) {
    // Un solo valore guida larghezza, fondo, colore e nome della voce: 0 spenta, 1 attiva. Al
    // tocco va con la molla elastica (supera appena 1 e ci torna: il piccolo "rimbalzo" della
    // pillola); trascinando le pagine segue il dito ([dragPosition]) e al rilascio la molla
    // riparte esattamente da dove il dito l'aveva lasciata, senza salti.
    val lastDragRef = remember { floatArrayOf(-1f) }
    val latestSelected by rememberUpdatedState(selected)
    val latestLite by rememberUpdatedState(AppTheme.liteEffects)
    LaunchedEffect(dragPosition, tabIndex, settle) {
        androidx.compose.runtime.snapshotFlow {
            val d = dragPosition.value?.let { (1f - kotlin.math.abs(it - tabIndex)).coerceIn(0f, 1f) }
            if (d != null) lastDragRef[0] = d
            latestSelected to (d != null)
        }.collectLatest { (isSelected, following) ->
            if (following) return@collectLatest
            if (lastDragRef[0] >= 0f) {
                settle.snapTo(lastDragRef[0])
                lastDragRef[0] = -1f
            }
            val target = if (isSelected) 1f else 0f
            if (latestLite) {
                if (settle.value != target) settle.snapTo(target)
            } else {
                // Material: molla un filo piu' lenta e meno elastica di quella generale (ailaBouncySpring
                // invece di ailaSpatialSpring), perche' la pillola che rimbalzava attraversando la barra
                // risultava troppo vivace.
                settle.animateTo(
                    target,
                    if (AppTheme.isGlass) ailaSpatialSpring()
                    else circolareplus.design.ailaBouncySpring()
                )
            }
        }
    }
    val lite = AppTheme.liteEffects
    // Glass: la voce attiva e' una capsula di vetro grigio con icona e nome in blu, come la tab
    // bar di iOS 26. Expressive: l'indicatore "secondary container" di Material, pieno.
    val activeInk = if (AppTheme.isGlass) AppTheme.PrimaryBlue else AppTheme.OnSelection
    val inactiveInk = if (AppTheme.isGlass) AppTheme.TextFaint else AppTheme.TextMuted
    val iconColor = if (selected) activeInk else inactiveInk
    // Fondo della voce attiva: i token di selezione del tema, uguali nella barra in basso e in
    // quella laterale (prima la stessa logica era copiata a mano nelle due voci).
    val tint = if (AppTheme.isGlass) AppTheme.GlassSelectionTint else AppTheme.SelectionContainer
    Row(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(24.dp))
            .drawBehind {
                val a = if (lite) (if (selected) 1f else 0f) else readProgress().coerceIn(0f, 1f)
                if (a > 0f) drawRect(tint, alpha = a)
            }
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .semantics {
                contentDescription = tab.title
                role = Role.Tab
                this.selected = selected
                if (hasUnread) stateDescription = "Da leggere"
            }
            .padding(horizontal = AppTheme.Space12),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // L'icona toccata fa un piccolo "pop" elastico quando diventa attiva (trascinando no:
        // passando a meta' avanti e indietro rimbalzerebbe a ogni passaggio).
        val iconModifier = Modifier.size(22.dp).ailaSelectionPop(selected && !isDragging)
        UnreadTabIcon(hasUnread) {
            when (tab) {
                MainTab.HOME -> AppIcons.Home(modifier = iconModifier, color = iconColor)
                MainTab.CALENDAR -> AppIcons.Calendar(modifier = iconModifier, color = iconColor)
                MainTab.CLASS -> AppIcons.Document(modifier = iconModifier, color = iconColor)
                MainTab.SEATMAP -> AppIcons.Chair(modifier = iconModifier, color = iconColor)
                MainTab.POLLS -> AppIcons.Poll(modifier = iconModifier, color = iconColor)
            }
        }
        // Il nome si apre e si chiude con lo stesso valore della pillola (larghezza e dissolvenza),
        // invece di un'animazione sua che partiva solo quando la voce cambiava.
        if (lite) {
            if (selected) {
                Spacer(modifier = Modifier.width(AppTheme.Space8))
                Text(
                    text = tab.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = activeInk,
                    maxLines = 1,
                    softWrap = false,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clipToBounds()
                    .layout { measurable, constraints ->
                        val labelT = readProgress().coerceIn(0f, 1f)
                        if (labelT <= 0.001f) {
                            layout(0, 0) {}
                        } else {
                            val placeable = measurable.measure(constraints.copy(minWidth = 0))
                            val w = (placeable.width * labelT + 0.5f).toInt()
                            layout(w, placeable.height) { placeable.placeRelative(0, 0) }
                        }
                    }
                    .graphicsLayer {
                        val labelT = readProgress().coerceIn(0f, 1f)
                        alpha = ((labelT - 0.35f) / 0.65f).coerceIn(0f, 1f)
                    }
            ) {
                Spacer(modifier = Modifier.width(AppTheme.Space8))
                Text(
                    text = tab.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = activeInk,
                    maxLines = 1,
                    softWrap = false,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
            }
        }
    }
}


/**
 * Barra delle tab in Liquid Glass, come iOS 26: cinque voci uguali con icona e nome sotto, e una
 * "lente" di vetro dietro la voce attiva. Cambiando tab la lente si stira come una goccia fra le
 * due voci (il bordo davanti arriva prima, quello dietro lo segue) e si ricompatta, senza i
 * rimbalzi elastici di Material.
 */
@Composable
private fun RowScope.GlassTabBarContent(
    selectedTab: MainTab,
    unreadTabs: Set<MainTab>,
    onSelect: (MainTab) -> Unit,
    dragPosition: androidx.compose.runtime.State<Float?>
) {
    val tabs = MainTab.entries
    BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxHeight()) {
        val itemWidth = maxWidth / tabs.size
        val index = tabs.indexOf(selectedTab)
        val density = androidx.compose.ui.platform.LocalDensity.current
        val itemWidthPx = with(density) { itemWidth.toPx() }
        // Bordi della lente in "voci" (0 = inizio della prima). Al tocco si stirano con due molle
        // diverse; trascinando le pagine la lente segue il dito, compatta, e al rilascio le molle
        // ripartono da li'.
        val leftAnim = remember { androidx.compose.animation.core.Animatable(index.toFloat()) }
        val rightAnim = remember { androidx.compose.animation.core.Animatable(index + 1f) }
        val lastDragRef = remember { arrayOfNulls<Float>(1) }
        val latestIndex by rememberUpdatedState(index)
        val latestLite by rememberUpdatedState(AppTheme.liteEffects)
        val latestReduceMotion by rememberUpdatedState(AppTheme.reduceMotion)
        LaunchedEffect(dragPosition) {
            androidx.compose.runtime.snapshotFlow {
                val d = dragPosition.value
                if (d != null) lastDragRef[0] = d
                latestIndex to (d != null)
            }.collectLatest { (targetIndex, following) ->
                if (following) return@collectLatest
                lastDragRef[0]?.let { position ->
                    leftAnim.snapTo(position)
                    rightAnim.snapTo(position + 1f)
                    lastDragRef[0] = null
                }
                if (latestLite) {
                    leftAnim.snapTo(targetIndex.toFloat())
                    rightAnim.snapTo(targetIndex + 1f)
                    return@collectLatest
                }
                val movingRight = targetIndex + .5f >= (leftAnim.value + rightAnim.value) / 2f
                // Le due molle diverse sono la "goccia" che si stira: nel vocabolario di AilaMotion non
                // c'e' una coppia veloce/lenta, quindi restano tarate qui. Con "Riduci movimento" i
                // due bordi usano la stessa molla (quella di navigazione, senza oscillare): la lente
                // si sposta compatta, senza stirarsi.
                val fast = if (latestReduceMotion) circolareplus.design.ailaNavigationSpring<Float>()
                    else androidx.compose.animation.core.spring<Float>(dampingRatio = 1f, stiffness = 700f)
                val slow = if (latestReduceMotion) circolareplus.design.ailaNavigationSpring<Float>()
                    else androidx.compose.animation.core.spring<Float>(dampingRatio = 1f, stiffness = 260f)
                coroutineScope {
                    launch { leftAnim.animateTo(targetIndex.toFloat(), if (movingRight) slow else fast) }
                    rightAnim.animateTo(targetIndex + 1f, if (movingRight) fast else slow)
                }
            }
        }
        // La lente: vetro un po' piu' chiaro della barra, col suo bordo speculare.
        Box(
            modifier = Modifier
                .offset {
                    val lensLeft = dragPosition.value ?: leftAnim.value
                    androidx.compose.ui.unit.IntOffset((itemWidthPx * lensLeft).roundToInt(), 0)
                }
                .layout { measurable, constraints ->
                    val drag = dragPosition.value
                    val lensLeft = drag ?: leftAnim.value
                    val lensRight = drag?.plus(1f) ?: rightAnim.value
                    val w = (itemWidthPx * (lensRight - lensLeft)).roundToInt().coerceAtLeast(0)
                    val placeable = measurable.measure(
                        androidx.compose.ui.unit.Constraints.fixed(w, constraints.maxHeight)
                    )
                    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
                }
                .ailaGlassSurface(
                    RoundedCornerShape(percent = 50),
                    tint = if (AppTheme.isDarkMode) Color(0x1FFFFFFF) else Color(0x59FFFFFF)
                )
        )
        Row(modifier = Modifier.fillMaxSize()) {
            tabs.forEachIndexed { _, tab ->
                val selected = tab == selectedTab
                val ink = if (selected) AppTheme.PrimaryBlue else AppTheme.TextDark.copy(alpha = 0.75f)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                            indication = null
                        ) { onSelect(tab) }
                        .semantics {
                            contentDescription = tab.title
                            role = Role.Tab
                            this.selected = selected
                            if (tab in unreadTabs) stateDescription = "Da leggere"
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    val iconModifier = Modifier.size(22.dp)
                    UnreadTabIcon(tab in unreadTabs) {
                        when (tab) {
                            MainTab.HOME -> AppIcons.Home(modifier = iconModifier, color = ink)
                            MainTab.CALENDAR -> AppIcons.Calendar(modifier = iconModifier, color = ink)
                            MainTab.CLASS -> AppIcons.Document(modifier = iconModifier, color = ink)
                            MainTab.SEATMAP -> AppIcons.Chair(modifier = iconModifier, color = ink)
                            MainTab.POLLS -> AppIcons.Poll(modifier = iconModifier, color = ink)
                        }
                    }
                    Spacer(modifier = Modifier.height(AppTheme.Space4))
                    Text(
                        text = if (tab == MainTab.SEATMAP) "Posti" else tab.title,
                        // Eccezione alla scala: 10sp come le etichette della tab bar di iOS. Ogni
                        // scheda ha un quinto della barra e "Calendario" a 11sp, con il testo di
                        // sistema appena ingrandito, verrebbe tagliato.
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 12.sp),
                        fontWeight = FontWeight.Medium,
                        color = ink,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/** Fixed circular controls and a red recording dot, independent of Material's stretching tabs. */
@Composable
private fun NothingTabItem(tab: MainTab, selected: Boolean, hasUnread: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val ink by androidx.compose.animation.animateColorAsState(if (selected) AppTheme.BackgroundLight else AppTheme.TextMuted,
        animationSpec = androidx.compose.animation.core.tween(if(AppTheme.reduceMotion) 0 else 140), label = "nothingTabInk")
    val fill by androidx.compose.animation.animateColorAsState(if (selected) AppTheme.TextDark else Color.Transparent,
        animationSpec = androidx.compose.animation.core.tween(if(AppTheme.reduceMotion) 0 else 180), label = "nothingTabFill")
    Column(modifier.heightIn(min = 64.dp).clickable(onClick = onClick).semantics {
        contentDescription = tab.title
        role = Role.Tab
        this.selected = selected
        if (hasUnread) stateDescription = "Da leggere"
    }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.size(34.dp).clip(androidx.compose.foundation.shape.CircleShape)
            .background(fill), contentAlignment = Alignment.Center) {
            val symbol = when (tab) {
                MainTab.HOME -> circolareplus.design.NothingSymbol.HOME
                MainTab.CALENDAR -> circolareplus.design.NothingSymbol.CALENDAR
                MainTab.CLASS -> circolareplus.design.NothingSymbol.DOCUMENT
                MainTab.SEATMAP -> circolareplus.design.NothingSymbol.SEAT
                MainTab.POLLS -> circolareplus.design.NothingSymbol.POLL
            }
            UnreadTabIcon(hasUnread) { circolareplus.design.NothingDotIcon(symbol, Modifier.size(28.dp), ink) }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            if (selected) Box(Modifier.size(4.dp).background(AppTheme.PrimaryBlue, androidx.compose.foundation.shape.CircleShape))
            Text(when (tab) { MainTab.CALENDAR -> "Agenda"; MainTab.SEATMAP -> "Posti"; else -> tab.title },
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, lineHeight = 16.sp),
                color = AppTheme.TextDark, maxLines = 1)
        }
    }
}
