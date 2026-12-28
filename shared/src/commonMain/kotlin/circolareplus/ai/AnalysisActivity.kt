package circolareplus.ai

import circolareplus.domain.model.CircularAiClassification
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Livello di qualita' di un'analisi, lo stesso che usa il server (migrazione 006): un'analisi
 * sostituisce quella che c'e' solo se ha un livello uguale o superiore.
 * 0 = ripiego euristico, 1 = AI locale, 2 = Google Gemini.
 */
val CircularAiClassification.tier: Int
    get() = when {
        isFallback -> 0
        modelLabel.startsWith("Google Gemini") -> 2
        else -> 1
    }

/**
 * Quali analisi di circolari sono in corso su questo telefono, visto da fuori della schermata.
 *
 * Serve a tenere viva l'analisi con l'app in background: su Android il servizio in primo piano
 * (la notifica "Analisi della circolare n. X" con il tasto Stop), su iOS il task di sistema con
 * la sua barra di avanzamento e il tasto per annullare (vedi `IosBackgroundWork`). L'analisi vive
 * nell'interfaccia condivisa, la parte di sistema nel codice di piattaforma, e questo e' il punto
 * dove si incontrano.
 */
object AnalysisActivity {

    /**
     * Dove girano le analisi: non nella schermata, cosi' non si fermano uscendo dal dettaglio
     * della circolare o chiudendo l'interfaccia. Un'analisi che fallisce non ferma le altre.
     */
    val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    data class State(
        /** Circolare in analisi adesso, `null` se nessuna. */
        val running: Int? = null,
        val runningTitle: String = "",
        /** `true` se l'analisi in corso usa il modello sul telefono (e quindi scalda e consuma). */
        val onDevice: Boolean = false,
        /** Circolari in attesa del loro turno. */
        val queued: List<Int> = emptyList(),
        /** Lavori dell'assistente / ACA / allegati in corso (id -> descrizione breve). */
        val assistantTasks: Map<String, String> = emptyMap()
    ) {
        val isIdle: Boolean get() = running == null && queued.isEmpty() && assistantTasks.isEmpty()

        /**
         * Se il sistema deve tenere viva l'app in background: qualunque analisi (cloud o locale),
         * coda, o operazione dell'assistente / ACA / allegato in corso.
         */
        val needsKeepAlive: Boolean
            get() = running != null || queued.isNotEmpty() || assistantTasks.isNotEmpty()

        /** Titolo della notifica (Android) o del task di sistema (iOS). */
        val displayTitle: String
            get() = when {
                assistantTasks.isNotEmpty() && running == null -> "AILA sta elaborando"
                running != null -> "Analisi della circolare n. $running"
                else -> "Analisi circolari in coda"
            }

        /** Riga sotto il titolo: stato corrente del lavoro in esecuzione. */
        val displayDetail: String
            get() = buildString {
                val activeAssistant = assistantTasks.values.lastOrNull().orEmpty()
                if (activeAssistant.isNotBlank() && running == null) {
                    append(activeAssistant)
                    if (assistantTasks.size > 1) {
                        append(" · ${assistantTasks.size} attività")
                    }
                    return@buildString
                }
                if (runningTitle.isNotBlank()) append(runningTitle)
                if (queued.isNotEmpty()) {
                    if (isNotEmpty()) append(" · ")
                    append(if (queued.size == 1) "1 in coda" else "${queued.size} in coda")
                }
                if (assistantTasks.isNotEmpty()) {
                    if (isNotEmpty()) append(" · ")
                    append(if (assistantTasks.size == 1) activeAssistant.ifBlank { "1 risposta in corso" } else "${assistantTasks.size} attività assistant")
                }
            }
    }

    data class AssistantCompletion(
        val conversationId: String,
        val title: String,
        val preview: String,
        val isError: Boolean
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private val _stopRequests = MutableSharedFlow<Int>(extraBufferCapacity = 32)
    /** Numeri di circolare di cui qualcuno (la notifica) ha chiesto lo stop. */
    val stopRequests: SharedFlow<Int> = _stopRequests.asSharedFlow()

    private val _assistantStopRequests = MutableSharedFlow<String>(extraBufferCapacity = 32)
    /** ID conversazione/task dell'assistente di cui è stato chiesto lo stop dalla notifica/sistema. */
    val assistantStopRequests: SharedFlow<String> = _assistantStopRequests.asSharedFlow()

    private val _assistantCompletions = MutableSharedFlow<AssistantCompletion>(extraBufferCapacity = 16)
    /** Esiti delle risposte completate (usati per notificare quando l'app è in background). */
    val assistantCompletions: SharedFlow<AssistantCompletion> = _assistantCompletions.asSharedFlow()

    fun update(state: State) {
        _state.value = state
    }

    fun requestStop(circularNumber: Int) {
        _stopRequests.tryEmit(circularNumber)
    }

    fun requestStopAssistant(taskId: String) {
        _assistantStopRequests.tryEmit(taskId)
    }

    fun notifyAssistantFinished(conversationId: String, title: String, preview: String, isError: Boolean) {
        _assistantCompletions.tryEmit(AssistantCompletion(conversationId, title, preview, isError))
    }

    /**
     * Ferma l'analisi in corso, tutta la coda e gli eventuali task dell'assistente attivi.
     */
    fun requestStopAll() {
        val current = _state.value
        (listOfNotNull(current.running) + current.queued).forEach { requestStop(it) }
        current.assistantTasks.keys.forEach { requestStopAssistant(it) }
    }
}
