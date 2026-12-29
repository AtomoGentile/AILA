package circolareplus.ai.assistant

import circolareplus.ai.withAttachmentServices

import circolareplus.ai.AiClassifier
import circolareplus.ai.AiTextResult
import circolareplus.ai.PdfTextExtractor
import circolareplus.data.repository.CircularsRepository
import circolareplus.domain.model.Circular
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.sync.withLock

/**
 * Assistant con letture iterative limitate: il modello può cercare eventi, confrontare attività
 * e approfondire circolari prima di rispondere. Gli esiti e le bozze accompagnano i turni successivi.
 * Le mutazioni passano sempre dal pianificatore validato e da una nuova anteprima confermabile;
 * questa classe non scrive eventi. Il limite dei giri evita cicli e chiamate senza fine.
 */
class AilaAssistant internal constructor(
    private val classifierFactory: () -> AiClassifier,
    private val downloadPdf: suspend (String) -> ByteArray,
    private val extractPdf: suspend (ByteArray) -> String,
    private val actionsEnabled: Boolean = false,
    private val effortLevelProvider: () -> Int = { 1 }
) {
    constructor(
        classifierFactory: () -> AiClassifier,
        circularsRepository: CircularsRepository,
        pdfTextExtractor: PdfTextExtractor,
        actionsEnabled: Boolean = false,
        effortLevelProvider: () -> Int = { 1 }
    ) : this(
        classifierFactory,
        circularsRepository::downloadPdfBytes,
        pdfTextExtractor::extractText,
        actionsEnabled,
        effortLevelProvider
    )

    companion object {
        /** Domande di esempio mostrate a chat vuota: servono a far capire cosa si puo' chiedere. */
        val SUGGESTED_QUESTIONS = listOf(
            "Cosa devo fare questa settimana?",
            "Ci sono pagamenti o scadenze in arrivo?",
            "Riassumimi le ultime circolari che mi riguardano",
            "Con chi sono seduto in aula e dov'e' il mio banco?",
            "Quali proposte della bacheca sono ancora aperte?"
        )

        /**
         * Testo letto da ogni PDF. Alto di proposito: nel prompt non entra tutto, ma solo i
         * passaggi che c'entrano con la domanda (vedi [PassageSelector]), e per sceglierli serve
         * il documento intero, anche di 30 pagine. Il tetto evita solo casi patologici.
         */
        private const val MAX_PDF_CHARS_PER_CIRCULAR = 150_000

        /** Tempo concesso ai PDF letti prima della domanda: il resto va al modello. */
        private const val PREFETCH_BUDGET_MS = 4_000L

        /** Circolari lette per intero prima di chiedere al modello: le piu' attinenti. */
        private const val PREFETCHED_CIRCULARS = 4

        /** Circolari portate al secondo giro da una ricerca dell'assistente nel testo integrale. */
        private const val MAX_SEARCHED_CIRCULARS = 4

        // The UI creates an assistant per turn. Keep complete documents across turns.
        private val textCache = linkedMapOf<Circular, String>()
        private val cacheMutex = kotlinx.coroutines.sync.Mutex()
    }

    /**
     * Risponde a [question] tenendo conto di [history] (la conversazione in corso) e di
     * [knowledge] (lo stato dell'app).
     *
     * Non lancia mai per un fallimento del modello: torna un [AssistantReply] con
     * `isError = true` e il motivo vero, che la chat mostra come messaggio di errore e non come
     * risposta. La cancellazione invece passa: e' cosi' che si ferma una domanda quando si esce
     * dalla schermata.
     */
    suspend fun ask(
        question: String,
        history: List<AssistantMessage>,
        knowledge: AssistantKnowledge,
        mode: AssistantMode = AssistantMode.GENERAL,
        onAgentPhase: (AssistantAgentPhase) -> Unit = {}
    ): AssistantReply {
        val missingDatesRequest = if (mode == AssistantMode.GENERAL) AssistantActionIntent.missingDatesRequest(question, history) else null
        if (mode == AssistantMode.GENERAL && !actionsEnabled && AssistantActionIntent.matches(question, history))
            return AssistantReply("Le azioni sul calendario sono disattivate. Puoi abilitarle in Impostazioni → AI → Azioni sul calendario.", modelLabel = "AILA")
        // The model can request reads or a validated action plan. Keyword intent is only a
        // fast disabled-feature notice, never the gate that decides what the model may do.
        // "Ciao", "grazie": niente dati e niente modello, vedi [AssistantGreeting].
        AssistantGreeting.answer(question)?.let { return it }
        // Le risposte pronte del codice rispondono sull'app intera: nella chat della Gita no,
        // li' l'unica fonte e' il materiale della gita e il modello la legge tutta.
        if (mode == AssistantMode.GENERAL && knowledge.attachedSources.isEmpty() && !AssistantActionIntent.matches(question, history)) {
            AssistantAgenda.examDates(knowledge, question)?.let { return it }
            AssistantMeetingComparison.answer(question, knowledge) { numbers ->
                fetchCircularTexts(numbers, knowledge.circulars, PREFETCH_BUDGET_MS)
            }?.let { return it }
        }
        val studyPlan = AssistantContext.normalize(question).let { "piano" in it && ("studio" in it || "ripasso" in it) }
        if (mode == AssistantMode.GENERAL && !studyPlan && knowledge.attachedSources.isEmpty() && history.isEmpty() && !AssistantActionIntent.matches(question, history) && knowledge.calendarWarning == null) {
            // Scadenze, pagamenti, "cosa ho questa settimana": l'elenco lo fa il codice, esatto e
            // subito. Il modello sul telefono lo ricopiava storpiato (vedi [AssistantAgenda]).
            AssistantAgenda.answer(knowledge, question)?.let { return it }
            // Stessa cosa per "quali proposte sono aperte?": vedi [AssistantBoard].
            AssistantBoard.answer(knowledge, question)?.let { return it }
            // "Puoi creare un sondaggio?": dove si fa nell'app, vedi [AssistantCapabilities].
            AssistantCapabilities.answer(knowledge, question)?.let { return it }
            // "Che cos'e' AILA?", "cosa sai fare?": la risposta la sa il codice, non il modello.
            AssistantAbout.answer(question, history)?.let { return it }
            // "Riassumimi le ultime circolari": i riassunti ci sono gia', vedi [AssistantDigest].
            AssistantDigest.answer(knowledge, question)?.let { return it }
        }

        val classifier = classifierFactory()
        val searchQuery = AssistantContext.searchQuery(question, history)
        var known = knowledge.copy(textHits = textHitsFor(question))
        val prefetchNumbers = AssistantContext.mostRelevantCirculars(known, searchQuery, PREFETCHED_CIRCULARS)
        if (prefetchNumbers.isNotEmpty()) {
            emitAssistantStatus("Leggo le circolari attinenti (${prefetchNumbers.joinToString { "n. $it" }})…")
        }
        var texts = fetchCircularTexts(prefetchNumbers, known.circulars, budgetMs = PREFETCH_BUDGET_MS)
        if (prefetchNumbers.isNotEmpty()) {
            emitAssistantStatus(
                if (texts.isNotEmpty()) "Caricate ${texts.size} circolari nel contesto"
                else "Nessun testo circolare disponibile per la lettura"
            )
        }
        val observations = mutableListOf<String>()
        val seenQueries = mutableSetOf<AssistantCalendarQuery>()
        val seenSearches = mutableSetOf<String>()
        val seenCirculars = texts.keys.toMutableSet()
        val studyOnly = studyPlan
        val sourceCalendarRequest = mode == AssistantMode.GENERAL && !studyOnly &&
            knowledge.attachedSources.isNotEmpty() && AssistantActionIntent.matches(question, history)
        val explicitCalendarRequest = missingDatesRequest != null || sourceCalendarRequest
        val effortLevel = effortLevelProvider().coerceIn(0, 3)
        // Su "Rapido" (0) salta il secondo giro di auto-verifica per dimezzare i tempi di risposta.
        var reviewAttempted = effortLevel == 0
        var readsAfterReview = false
        var reviewIncomplete = false
        var partialCandidate: AssistantReply? = null
        fun partialReply(parsed: AssistantPrompt.ParsedAnswer, modelLabel: String): AssistantReply = AssistantReply(
            parsed.answer + "\n\nNon ho completato la verifica di tutte le parti della richiesta: questa risposta può essere parziale.",
            sources = checkedSources(parsed, searchQuery, known), modelLabel = modelLabel, readContext = known.readContext
        )
        for (round in 0 until AssistantReadTools.MAX_ROUNDS) {
            val canRead = round < AssistantReadTools.MAX_ROUNDS - 1
            onAgentPhase(AssistantAgentPhase.WRITING)
            emitAssistantStatus(
                if (round == 0) "Elaboro la richiesta…"
                else "Aggiorno la risposta con i nuovi dati (giro ${round + 1})…"
            )
            var result = classifier.generateAnswer(
                AssistantPrompt.builderFor(known, history, question, texts, searchQuery, mode, canRead, effortLevel = effortLevel)
                    .withAttachmentServices(known.attachedSources.map { it.file.service }.toSet())
            )
            if (result is AiTextResult.Failure) return partialCandidate?.copy(readContext = known.readContext)
                ?: AssistantReply(result.reason, isError = true)
            result as AiTextResult.Success
            var parsed = AssistantPrompt.parse(result.text)
            // Retrieval supplies evidence, not proof that the answer covers the request.
            // Check the first terminal candidate once even when it follows a tool read.
            if (mode == AssistantMode.GENERAL && !reviewAttempted &&
                !explicitCalendarRequest && !parsed.incomplete && parsed.answer.isNotBlank() && parsed.actionRequest.isBlank() &&
                parsed.calendarQueries.isEmpty() && parsed.needsCircularText.isEmpty() && parsed.searches.isEmpty()) {
                reviewAttempted = true
                emitAssistantStatus("Verifico completezza e accuratezza della risposta…")
                val verifiedCandidate = AssistantReply(
                    parsed.answer,
                    sources = checkedSources(parsed, searchQuery, known),
                    modelLabel = result.modelLabel,
                    readContext = known.readContext
                )
                val candidate = partialReply(parsed, result.modelLabel)
                partialCandidate = candidate
                result = classifier.generateAnswer(
                    AssistantPrompt.builderFor(known, history, question, texts, searchQuery, mode, canRead, result.text, effortLevel = effortLevel)
                        .withAttachmentServices(known.attachedSources.map { it.file.service }.toSet())
                )
                if (result is AiTextResult.Failure) return candidate
                result as AiTextResult.Success
                parsed = AssistantPrompt.parse(result.text)
                if (parsed.incomplete) return candidate
                if (parsed.verified == false && parsed.actionRequest.isBlank() &&
                    parsed.calendarQueries.isEmpty() && parsed.needsCircularText.isEmpty() && parsed.searches.isEmpty()) {
                    reviewIncomplete = true
                    if (parsed.answer.isNotBlank()) partialCandidate = partialReply(parsed, result.modelLabel)
                    if (!canRead) return partialCandidate!!
                    observations += "La verifica precedente ha segnalato parti non completate. Recupera i dati mancanti con gli strumenti oppure rispondi con le informazioni disponibili e limiti espliciti. Non chiedere di ripetere la stessa domanda."
                    known = known.copy(readContext = AssistantReadTools.boundedEvidence(observations.joinToString("\n\n")))
                    continue
                }
                // Se la verifica conferma esplicitamente `verified=true` senza riscrivere `answer`,
                // la prima risposta è completa e va restituita senza avviso parziale.
                if (parsed.answer.isBlank() && parsed.actionRequest.isBlank() &&
                    parsed.calendarQueries.isEmpty() && parsed.needsCircularText.isEmpty() && parsed.searches.isEmpty()) {
                    return if (parsed.verified == true) verifiedCandidate else candidate
                }
            }
            if (parsed.incomplete) return partialCandidate?.copy(readContext = known.readContext) ?: AssistantReply(
                "La risposta è incompleta. Riprova: nessuna nuova azione è stata eseguita.", isError = true,
                modelLabel = result.modelLabel
            )
            val queries = if (mode == AssistantMode.GENERAL) parsed.calendarQueries.filter { seenQueries.add(it) } else emptyList()
            val requested = parsed.needsCircularText.filter { seenCirculars.add(it) }
            val searches = parsed.searches.filter { seenSearches.add(it) }
            val wantsMore = queries.isNotEmpty() || requested.isNotEmpty() || searches.isNotEmpty()
            val requestedReads = parsed.calendarQueries.isNotEmpty() || parsed.needsCircularText.isNotEmpty() || parsed.searches.isNotEmpty()
            if (mode == AssistantMode.GENERAL &&
                (explicitCalendarRequest && (!canRead || !wantsMore) || parsed.actionRequest.isNotBlank() && !requestedReads)) {
                if (!actionsEnabled) return AssistantReply(
                    "Le azioni sul calendario sono disattivate. Puoi abilitarle in Impostazioni → AI → Azioni sul calendario.", modelLabel = "AILA"
                )
                known.calendarWarning?.let { return AssistantReply(it, isError = true) }
                return planAction(question, history, known, onAgentPhase, parsed.actionRequest.ifBlank { question }, texts, missingDatesRequest)
            }
            if (!canRead || !wantsMore) {
                if (parsed.answer.isBlank() && partialCandidate != null) return partialCandidate.copy(readContext = known.readContext)
                val limitNotice = if (requestedReads || parsed.verified == false || reviewIncomplete && !readsAfterReview) "\n\nNon ho completato tutte le verifiche richieste: i risultati possono essere parziali." else ""
                return AssistantReply(
                    text = parsed.answer.ifBlank { "Non ho trovato informazioni sufficienti per completare la richiesta." } + limitNotice,
                    sources = checkedSources(parsed, searchQuery, known), modelLabel = result.modelLabel,
                    readContext = known.readContext
                )
            }
            onAgentPhase(AssistantAgentPhase.READING)
            if (queries.isNotEmpty()) emitAssistantStatus("Controllo gli eventi in calendario…")
            if (searches.isNotEmpty()) emitAssistantStatus("Cerco nelle circolari: ${searches.joinToString()}…")
            if (requested.isNotEmpty()) emitAssistantStatus("Apro le circolari ${requested.joinToString { "n. $it" }}…")
            if (reviewIncomplete) readsAfterReview = true
            queries.forEach { observations += AssistantReadTools.execute(it, known, studyOnly) }
            val searched = searchedTexts(searches, texts.keys)
            val fetched = fetchCircularTexts(requested, known.circulars, PREFETCH_BUDGET_MS)
            if (requested.any { it !in fetched }) observations += "Alcuni testi richiesti non sono stati caricati; non dedurre assenze dal testo mancante."
            texts = texts + searched + fetched
            known = known.copy(readContext = AssistantReadTools.boundedEvidence(observations.joinToString("\n\n")))
        }
        error("Unreachable assistant loop")
    }

    private suspend fun planAction(
        question: String,
        history: List<AssistantMessage>,
        knowledge: AssistantKnowledge,
        onAgentPhase: (AssistantAgentPhase) -> Unit,
        resolvedRequest: String,
        retrievedTexts: Map<Int, String>,
        missingDatesRequest: String?
    ): AssistantReply {
        val datesCorrection = missingDatesRequest != null
        if (!datesCorrection) AssistantAudienceEdit.plan(question, history, knowledge)?.let { plan ->
            if (AssistantActionPrompt.validate(plan, knowledge)) return actionReply(plan)
        }
        onAgentPhase(AssistantAgentPhase.READING)
        val searchQuery = AssistantContext.searchQuery(resolvedRequest, history)
        val planningRequest = buildString {
            appendLine(question)
            if (missingDatesRequest != null) appendLine("\nCorrezione delle date omesse: $missingDatesRequest")
            if (resolvedRequest != question) appendLine("\nRiferimenti ricostruiti dalla conversazione, da verificare sulla richiesta originale (che prevale):\n$resolvedRequest")
        }.trimEnd()
        val texts = retrievedTexts + fetchCircularTexts(
            AssistantContext.mostRelevantCirculars(knowledge, searchQuery, PREFETCHED_CIRCULARS)
                .filter { it !in retrievedTexts },
            knowledge.circulars, budgetMs = PREFETCH_BUDGET_MS
        )
        onAgentPhase(AssistantAgentPhase.PLANNING)
        emitAssistantStatus("Preparo le azioni sul calendario…")
        val classifier = classifierFactory()
        val services = knowledge.attachedSources.map { it.file.service }.toSet()
        val explicitDates = missingDatesRequest?.let {
            AssistantActionIntent.explicitlyNamedDates(it).ifEmpty { AssistantActionIntent.explicitlyNamedDates(question) }
        }.orEmpty()
        val coverageCheck = datesCorrection || knowledge.attachedSources.isNotEmpty() ||
            AssistantContext.normalize(planningRequest).contains(Regex("""\btutt[ei] (?:le date|gli eventi)\b"""))
        val previousDraft = if (datesCorrection) history.lastOrNull { it.actionPlan != null }
            ?.takeIf { it.actionStatus == AssistantActionStatus.AWAITING_CONFIRMATION ||
                it.actionStatus == AssistantActionStatus.CANCELLED && history.lastOrNull()?.awaitingActionInput == true }
            ?.actionPlan?.actions.orEmpty().filter { it.tool == "calendar.create" } else emptyList()
        var issue: String? = null
        repeat(2) { attempt ->
            if (attempt > 0) emitAssistantStatus("Correggo la bozza del calendario…")
            val request = if (issue == null) planningRequest else "$planningRequest\n\nEsito del controllo sulla bozza: $issue"
            val result = classifier.generateAnswer(
                AssistantActionPrompt.builderFor(knowledge, history, request, texts, searchQuery, repair = attempt > 0)
                    .withAttachmentServices(services)
            )
            if (result is AiTextResult.Failure) {
                return issue?.let(::actionClarification) ?: AssistantReply(result.reason, isError = true)
            }
            val plan = AssistantActionPrompt.parse((result as AiTextResult.Success).text, knowledge)
            if (plan == null || !AssistantActionPrompt.validate(plan, knowledge)) {
                issue = "Il piano generato non è valido. Controlla date, eventi e destinatari."
                return@repeat
            }
            if (plan.clarification.isNotBlank() && plan.actions.isEmpty()) return actionClarification(plan.clarification)
            if (plan.clarification.isNotBlank() && coverageCheck) {
                issue = plan.clarification
                return@repeat
            }
            if (plan.actions.isEmpty()) {
                if (!datesCorrection) return actionReply(plan)
                issue = "Verifica nel documento le date mancanti${explicitDates.takeIf { it.isNotEmpty() }?.joinToString(prefix = " (", postfix = ")").orEmpty()}."
                return@repeat
            }
            if (datesCorrection && (plan.actions.any { it.tool != "calendar.create" } ||
                    explicitDates.any { date -> plan.actions.none { it.date.endsWith(date) } } ||
                    explicitDates.isNotEmpty() && plan.actions.any { a -> explicitDates.none { a.date.endsWith(it) } })) {
                issue = "Prepara un’aggiunta per ciascuna delle date mancanti ${explicitDates.joinToString()}. Controlla i destinatari nella fonte."
                return@repeat
            }
            val combined = plan.actions + previousDraft.filterNot { original ->
                plan.actions.any { it.title == original.title && it.date == original.date && it.category == original.category }
            }
            if (combined.size > AssistantActionPrompt.MAX_ACTIONS) {
                return actionClarification("Le date superano il limite di dodici azioni. Quale intervallo vuoi preparare per primo?")
            }
            val candidate = plan.copy(actions = combined)
            if (coverageCheck) {
                emitAssistantStatus("Verifico copertura delle date nella bozza…")
                val checked = classifier.generateAnswer(
                    AssistantActionPrompt.builderFor(knowledge, history, planningRequest, texts, searchQuery, review = candidate)
                        .withAttachmentServices(services)
                )
                issue = when (checked) {
                    is AiTextResult.Failure -> "Non ho potuto verificare tutte le date. ${checked.reason}"
                    is AiTextResult.Success -> AssistantActionPrompt.reviewIssue(checked.text)
                }
                if (issue != null) return@repeat
            }
            emitAssistantStatus("Anteprima pronta (${candidate.actions.size} azioni)")
            return actionReply(candidate.copy(requestedByUserId = knowledge.user?.id))
        }
        return actionClarification(issue ?: "Quali date vuoi includere nel calendario?")
    }

    private fun actionClarification(text: String) =
        AssistantReply(text, modelLabel = "AILA ACA", awaitingActionInput = true)

    private fun actionReply(plan: AssistantActionPlan): AssistantReply = if (plan.actions.isEmpty()) {
        AssistantReply(plan.clarification.ifBlank { "Quali eventi vuoi creare o modificare e con quali dettagli?" },
            modelLabel = "AILA ACA", awaitingActionInput = true)
    } else {
        AssistantReply("Ho preparato queste azioni. Controlla eventi, date, orari e destinatari, poi conferma." +
            plan.clarification.takeIf { it.isNotBlank() }?.let { "\n$it" }.orEmpty(),
            modelLabel = "AILA ACA", actionPlan = plan,
            awaitingActionInput = plan.clarification.isNotBlank())
    }

    /**
     * Le fonti dichiarate dal modello, tolte quelle che non possono essere vere.
     *
     * Un modello piccolo copia gli esempi e cita circolari a caso anche per rispondere a un
     * "ciao": una fonte sbagliata e' peggio di nessuna, perche' manda a leggere il documento
     * sbagliato. Una circolare resta fra le fonti solo se esiste, e se e' citata esplicitamente nella domanda o nella risposta,
     * oppure e' fra le piu' attinenti alla domanda. La sola lettura non e' una citazione.
     */
    private fun checkedSources(
        parsed: AssistantPrompt.ParsedAnswer,
        question: String,
        knowledge: AssistantKnowledge
    ): List<AssistantSource> {
        if (AssistantContext.isSmallTalk(knowledge, question)) return emptyList()
        val byNumber = knowledge.circulars.associateBy { it.number }
        val plausible = AssistantContext.circularNumbersIn(question) +
            AssistantContext.mostRelevantCirculars(knowledge, question, limit = 6)
        return parsed.sources.mapNotNull { source ->
            if (source.kind == AssistantSourceKind.GITA) {
                // Una fonte Gita vale solo se il titolo esiste davvero nel materiale: la sua
                // etichetta si ricostruisce dai dati, come per le circolari.
                val doc = knowledge.gita.firstOrNull { source.label.contains(it.title, ignoreCase = true) }
                    ?: return@mapNotNull null
                return@mapNotNull AssistantSource(
                    AssistantSourceKind.GITA,
                    AssistantContext.gitaSourceLabel(doc, knowledge.todayIso)
                )
            }
            if (source.kind != AssistantSourceKind.CIRCULAR) return@mapNotNull source
            val number = source.circularNumber ?: return@mapNotNull null
            val circular = byNumber[number] ?: return@mapNotNull null
            val cited = number in plausible ||
                number in AssistantContext.circularNumbersIn(parsed.answer)
            if (!cited) return@mapNotNull null
            // L'etichetta si ricostruisce dai dati veri: il modello puo' dare solo il numero
            // (meno token da generare sul telefono) e non puo' storpiare o inventare il titolo.
            source.copy(label = circularLabel(circular))
        }.distinctBy { it.kind to (it.circularNumber ?: it.label) }
    }

    private fun circularLabel(circular: Circular) = "Circolare n. ${circular.number} — ${circular.title}"

    /**
     * Per ogni parola della domanda, in quali circolari compare nel testo integrale sul telefono.
     * Serve a [KeywordEvidence] per dire "non compare" solo quando il testo e' stato controllato.
     */
    private suspend fun textHitsFor(question: String): AssistantTextHits = AssistantTextHits(
        circularsWithText = CircularTextStore.count(),
        byTerm = KeywordEvidence.terms(question).associateWith { term ->
            CircularTextStore.search(listOf(term)).map { it.number }.toSet()
        }
    )

    /**
     * Il testo integrale delle circolari trovate con le [terms] scelte dal modello, escluse quelle
     * che il primo giro ha gia' letto. Al secondo giro [AssistantContext] ne ricava i passaggi
     * che servono alla domanda.
     */
    private suspend fun searchedTexts(terms: List<String>, exclude: Set<Int>): Map<Int, String> {
        if (terms.isEmpty()) return emptyMap()
        return CircularTextStore.search(terms)
            .map { it.number }
            .filter { it !in exclude }
            .take(MAX_SEARCHED_CIRCULARS)
            .mapNotNull { number -> CircularTextStore.text(number)?.takeIf { it.isNotBlank() }?.let { number to it } }
            .toMap()
    }

    /**
     * Scarica ed estrae il testo delle circolari indicate, allegati PDF compresi.
     *
     * Un allegato che non si scarica viene saltato senza far fallire la circolare, e una
     * circolare che non si legge viene saltata senza far fallire le altre: la stessa tolleranza
     * della classificazione, per lo stesso motivo — meglio una risposta basata su meno
     * documenti che nessuna risposta.
     */
    private suspend fun fetchCircularTexts(
        numbers: List<Int>,
        circulars: List<Circular>,
        budgetMs: Long
    ): Map<Int, String> {
        val result = mutableMapOf<Int, String>()
        val toDownload = numbers.mapNotNull { number ->
            val circular = circulars.firstOrNull { it.number == number } ?: return@mapNotNull null
            val cached = cacheMutex.withLock { textCache[circular] }
            if (cached != null) {
                result[number] = cached
                null
            } else {
                circular
            }
        }
        if (toDownload.isEmpty() || budgetMs <= 0) return result

        // In parallelo e con un tetto di tempo: prima si scaricavano uno dopo l'altro, e due PDF
        // con allegati su una rete lenta mangiavano da soli meta' dell'attesa. Allo scadere si
        // usa quello che e' arrivato; il resto lo chiede il modello, se gli serve davvero.
        //
        // "Quello che e' arrivato" e' il testo letto finora per circolare, aggiornato dopo il PDF
        // principale e dopo ogni allegato. Prima arrivava solo a lettura finita: se allo scadere del tempo
        // mancava ancora un allegato si perdeva anche il PDF principale gia' letto, e il modello
        // rispondeva dal solo riassunto (visto con la circolare 8 degli sportelli: stessa risposta
        // sbagliata sia da Gemini sia dal modello sul telefono).
        val downloaded = arrayOfNulls<String>(toDownload.size)
        val complete = BooleanArray(toDownload.size)
        coroutineScope {
            val jobs = toDownload.mapIndexed { index, circular ->
                launch {
                    complete[index] = downloadCircularText(circular) { text -> downloaded[index] = text }
                }
            }
            withTimeoutOrNull(budgetMs) { jobs.joinAll() }
            jobs.forEach { it.cancel() }
            jobs.joinAll()
        }
        toDownload.forEachIndexed { index, circular ->
            val text = downloaded[index] ?: return@forEachIndexed
            result[circular.number] = if (complete[index]) text else "$text\n[Testo parziale: uno o più documenti non sono stati letti integralmente.]"
            // In cache solo il testo completo: uno parziale lascerebbe fuori gli allegati per
            // sempre, anche dalle domande successive che avrebbero il tempo di leggerli.
            if (complete[index]) cacheMutex.withLock {
                textCache[circular] = text
                if (textCache.size > 32) textCache.remove(textCache.keys.first())
            }
        }
        return result
    }

    /**
     * Legge il PDF di una circolare e poi i suoi allegati, passando a [onText] il testo letto
     * finora dopo ogni documento. Una circolare che non si lascia leggere non chiama [onText].
     */
    private suspend fun downloadCircularText(circular: Circular, onText: (String) -> Unit): Boolean {
        var complete = true
        try {
            val bytes = downloadPdf(circular.r2PdfKey)
            var text = extractPdf(bytes)
            if (text.isNotBlank()) onText(text.take(MAX_PDF_CHARS_PER_CIRCULAR)) else complete = false

            for (attachment in circular.attachments) {
                val pdfKey = attachment.pdfKey ?: continue
                if (text.length >= MAX_PDF_CHARS_PER_CIRCULAR) break
                try {
                    val attachmentBytes = downloadPdf(pdfKey)
                    val attachmentText = extractPdf(attachmentBytes)
                    if (attachmentText.isNotBlank()) {
                        text += "\n\n--- Allegato: ${attachment.label} ---\n\n$attachmentText"
                        onText(text.take(MAX_PDF_CHARS_PER_CIRCULAR))
                    } else complete = false
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    complete = false
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            complete = false
        }
        return complete
    }

}
