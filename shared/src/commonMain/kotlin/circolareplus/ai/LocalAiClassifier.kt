package circolareplus.ai

import circolareplus.domain.model.CircularAiClassification

/**
 * Classificatore che gira **interamente sul telefono**, con il modello scaricato dalle
 * Impostazioni. Nessuna chiamata di rete, nessuna API key, nessun testo di circolare che esce dal
 * dispositivo — la stessa privacy-by-design di [ClientSideAiClassifier], ma senza dipendere né
 * dalla connessione né dalla quota gratuita di Google.
 *
 * Il prezzo è il tempo: una circolare richiede da qualche secondo con l'accelerazione GPU a
 * parecchie decine di secondi su CPU, contro il secondo scarso di Gemini.
 */
class LocalAiClassifier(
    private val model: LocalAiModel?,
    private val modelPath: String?,
    private val llm: LocalLlm,
    /**
     * Ragionamento (`<think>`) per le risposte dell'assistente. Vale solo per [generateAnswer]:
     * classificazione delle circolari e bozza degli eventi restano sempre a ragionamento spento,
     * perche' li' serve un JSON e basta e il tempo e' gia' tanto.
     */
    private val enableThinking: Boolean = false,
    /**
     * Pausa di AICore dopo un errore che riprovare subito non risolve (vedi [AiCoreCooldown]):
     * qui si registrano esiti e fallimenti del modello AICore, la decisione di saltarlo la prende
     * [planAiRoute] alla richiesta successiva.
     */
    private val aiCoreCooldown: AiCoreCooldown? = null,
    /**
     * Perche' [model] e' `null` quando non e' "nessun modello installato": oggi solo AICore in
     * pausa senza un modello LiteRT-LM su cui ripiegare.
     */
    private val noModelReason: String? = null
) : AiClassifier {

    private companion object {
        /**
         * Oltre questo, la classificazione si dichiara fallita invece di restare appesa.
         *
         * Serve un tetto perche' senza non ce n'e' nessuno: la chiamata al motore nativo non si
         * interrompe a comando e una circolare puo' andare avanti per minuti senza che niente lo
         * dica. Meglio un messaggio che suggerisce un modello piu' piccolo che una rotellina che
         * gira per sempre.
         */
        const val GENERATION_TIMEOUT_MILLIS = 90_000L

        /** Lo stesso, molto piu' corto, per la prova dalle Impostazioni. */
        const val TEST_TIMEOUT_MILLIS = 45_000L

        /**
         * Con il ragionamento acceso il modello scrive prima molti token di pensiero e poi la
         * risposta: il tetto ai token e il timeout si allargano di conseguenza, altrimenti il
         * pensiero si mangerebbe tutto il budget e non resterebbe niente per la risposta.
         */
        const val THINKING_TOKEN_MULTIPLIER = 3
        const val THINKING_TIMEOUT_MILLIS = 300_000L

        /** Testo di PDF dell'ultimo tentativo, solo se il motore dice che il prompt e' troppo lungo. */
        const val SHRUNK_PDF_CHARS = 2_500

        /** Modelli che hanno bisogno del prompt compatto (scoperto in questa sessione). */
        val compactPromptModels = mutableSetOf<String>()
    }

    override suspend fun classifyCircularText(
        circularNumber: Int,
        circularTitle: String,
        pdfText: String,
        studentContext: String
    ): CircularAiClassification {
        val path = modelPath
        if (model == null || path == null) {
            return heuristicFallback(
                circularNumber, circularTitle, pdfText,
                noModelReason ?: "nessun modello locale installato"
            )
        }

        // Se il modello rifiuta il prompt (troppo lungo, o risposta vuota come AICore quando non
        // digerisce il testo) si riprova una volta con meno PDF: la stessa idea del mezzo budget
        // in generateAnswer. Un tentativo solo, ogni giro e' un'altra generazione.
        var pdfLimit = CircularClassificationPrompt.MAX_PDF_CHARS
        // AICore risponde vuoto al prompt completo e funziona con quello compatto: una volta
        // scoperto, si parte direttamente da li' invece di sprecare ogni volta una generazione.
        val startedCompact = model.id in compactPromptModels
        var compact = startedCompact
        var raw: String? = null
        var failure: Exception? = null
        for (attempt in 0..2) {
            try {
                raw = llm.generate(
                    modelPath = path,
                    preferGpu = model.preferGpu,
                    maxOutputTokens = model.maxOutputTokens,
                    timeoutMillis = GENERATION_TIMEOUT_MILLIS,
                    // Appena il JSON e' completo si smette: tutto quello che il modello scrive
                    // dopo verrebbe comunque scartato da extractJsonObject, quindi aspettarlo e'
                    // tempo regalato.
                    stopWhen = { partial ->
                        CircularClassificationPrompt.extractJsonObject(partial) != null
                    },
                    systemPrompt = CircularClassificationPrompt.SYSTEM_PROMPT,
                    userPrompt = if (!compact) {
                        CircularClassificationPrompt.buildUserPrompt(
                            circularNumber = circularNumber,
                            circularTitle = circularTitle,
                            pdfText = pdfText,
                            studentContext = studentContext,
                            // Un modello non addestrato al tool calling, se gli si chiede anche
                            // di produrre azioni per il calendario, tende a perdere il filo e a
                            // rovinare pure il riassunto: a TinyLlama si chiede soltanto di
                            // classificare.
                            askForCalendarActions = model.supportsActions,
                            maxPdfChars = pdfLimit
                        )
                    } else {
                        CircularClassificationPrompt.buildCompactUserPrompt(
                            circularNumber = circularNumber,
                            circularTitle = circularTitle,
                            pdfText = pdfText,
                            askForCalendarActions = model.supportsActions,
                            maxPdfChars = pdfLimit
                        )
                    }
                )
                failure = null
                if (compact && !startedCompact) compactPromptModels += model.id
                break
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                failure = e
                val message = e.message.orEmpty()
                if (attempt == 2 || !isPromptTooLong(message)) break
                when {
                    // Risposta vuota: la lunghezza non c'entra (finish=STOP), cambia la FORMA del
                    // prompt e si tiene tutto il testo — un tetto piu' basso qui faceva analizzare
                    // le circolari con meno della meta' del documento senza che servisse.
                    isEmptyAnswer(message) && !compact -> compact = true
                    // Il compatto con tutto il testo e' fallito, o il motore ha detto "troppo
                    // lungo": ora si accorcia davvero.
                    else -> {
                        compact = true
                        pdfLimit = SHRUNK_PDF_CHARS
                    }
                }
            }
        }
        noteOutcome(model, failure)
        failure?.let { e ->
            return heuristicFallback(
                circularNumber, circularTitle, pdfText,
                "${model.displayName} non ha risposto: " +
                    (e.message ?: e::class.simpleName ?: "nessun dettaglio")
            )
        }
        val answer = raw.orEmpty()

        val jsonText = CircularClassificationPrompt.extractJsonObject(answer)
            ?: return heuristicFallback(
                circularNumber, circularTitle, pdfText,
                "${model.displayName} non ha risposto in JSON: ${answer.take(120)}"
            )

        val parsed = CircularClassificationPrompt.parse(circularNumber, jsonText, sourceText = pdfText)
            ?: return heuristicFallback(
                circularNumber, circularTitle, pdfText,
                "JSON di ${model.displayName} incompleto: ${jsonText.take(120)}"
            )
        return parsed.copy(modelLabel = "AI locale (${model.displayName})")
    }

    override suspend fun parseEventPrompt(userPrompt: String): EventDraft {
        val path = modelPath
        if (model == null || path == null) {
            return EventDraft("", "", "ALTRO", null, null, null)
        }

        // Prompt completo, poi compatto: AICore risponde vuoto (o "troppo lungo") al primo e
        // funziona con il secondo. Una volta scoperto, il modello parte subito dal compatto.
        var compact = model.id in compactPromptModels
        for (attempt in 0..1) {
            try {
                val raw = llm.generate(
                    modelPath = path,
                    preferGpu = model.preferGpu,
                    maxOutputTokens = model.maxOutputTokens,
                    timeoutMillis = GENERATION_TIMEOUT_MILLIS,
                    stopWhen = { partial ->
                        EventGenerationPrompt.extractJsonObject(partial) != null
                    },
                    systemPrompt = EventGenerationPrompt.SYSTEM_PROMPT,
                    userPrompt = if (compact) {
                        EventGenerationPrompt.buildCompactUserPrompt(userPrompt)
                    } else {
                        EventGenerationPrompt.buildUserPrompt(userPrompt)
                    }
                )
                noteOutcome(model, null)
                val draft = EventGenerationPrompt.extractJsonObject(raw)
                    ?.let { EventGenerationPrompt.parse(it) }
                if (draft != null) {
                    if (compact) compactPromptModels += model.id
                    return draft
                }
                // Risposta leggibile ma non un evento valido: un secondo giro con il prompt
                // compatto puo' bastare, se non lo si e' gia' usato.
                if (compact) break
                compact = true
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                noteOutcome(model, e)
                if (compact || !isPromptTooLong(e.message.orEmpty())) break
                compact = true
            }
        }
        return EventDraft("", "", "ALTRO", null, null, null)
    }

    /**
     * Implementazione di [AiClassifier.generateAnswer].
     *
     * Il prompt viene costruito sulla misura di **questo** modello
     * ([LocalAiModel.maxPromptChars]) e non su quella del cloud: e' il punto di tutta
     * l'interfaccia [AiPromptBuilder]: prima arrivava qui il prompt dimensionato per Gemini e la
     * generazione moriva sul nascere con "Input token ids are too long".
     *
     * La stima in caratteri resta una stima, pero'. Se il motore la respinge lo stesso, invece
     * di arrendersi si ricostruisce il prompt con meta' dello spazio e si riprova una volta
     * sola: e' il caso di una domanda che casca su un contesto fitto di date e numeri, dove i
     * token per carattere saltano fuori molto piu' alti della media. Un tentativo, non un ciclo:
     * ogni giro e' un'altra generazione su CPU, e a quel punto tanto vale dire che non ce l'ha
     * fatta.
     */
    override suspend fun generateAnswer(prompt: AiPromptBuilder): AiTextResult {
        val unavailable = onDeviceAiUnavailableReason()
        if (unavailable != null) return AiTextResult.Failure(unavailable)
        val path = modelPath
        if (model == null || path == null) {
            return AiTextResult.Failure(
                noModelReason ?: "Nessun modello di AI locale installato: scaricalo dalle Impostazioni."
            )
        }

        val firstAttempt = runGeneration(prompt, model, path, model.maxPromptChars)
        if (firstAttempt is AiTextResult.Success) return firstAttempt

        val reason = (firstAttempt as AiTextResult.Failure).reason
        if (!isPromptTooLong(reason)) return firstAttempt

        return runGeneration(prompt, model, path, model.maxPromptChars / 2)
    }

    /** Una singola generazione con un prompt costruito su [maxPromptChars]. */
    private suspend fun runGeneration(
        prompt: AiPromptBuilder,
        model: LocalAiModel,
        modelPath: String,
        maxPromptChars: Int
    ): AiTextResult {
        val built = prompt.build(maxPromptChars)
        // Un modello senza modalita' di ragionamento (Phi) la ignora a prescindere
        // dall'interruttore: acceso, gli si darebbe temperatura piu' alta e tetto ai token
        // triplicato per un ragionamento che non sa fare, ed e' il caso delle ripetizioni.
        val thinking = enableThinking && model.supportsThinking
        circolareplus.ai.assistant.emitAssistantStatus(
            if (thinking) "Ragiono in locale (${model.displayName})…" else "Elaboro in locale (${model.displayName})…"
        )
        return try {
            val raw = llm.generate(
                modelPath = modelPath,
                preferGpu = model.preferGpu,
                maxOutputTokens = if (thinking) {
                    model.maxOutputTokens * THINKING_TOKEN_MULTIPLIER
                } else {
                    model.maxOutputTokens
                },
                timeoutMillis = 0L,
                enableThinking = thinking,
                assistantAnswer = true,
                // Appena la risposta JSON e' completa si smette: il resto sarebbe scartato.
                stopWhen = { partial ->
                    circolareplus.ai.assistant.AssistantPrompt.isCompleteAnswer(partial)
                },
                // Gemma 4 ragiona solo se il system prompt comincia con `<|think|>`: e' il suo
                // interruttore, oltre al flag passato al motore. Senza il token, con
                // l'interruttore acceso, Gemma continuerebbe a rispondere subito.
                systemPrompt = if (thinking && model.id.startsWith("gemma")) {
                    "<|think|>\n" + built.systemPrompt
                } else {
                    built.systemPrompt
                },
                userPrompt = built.userPrompt
            )
            noteOutcome(model, null)
            if (raw.isBlank()) {
                AiTextResult.Failure("${model.displayName} non ha prodotto nessuna risposta.")
            } else {
                AiTextResult.Success(raw, "AI locale (${model.displayName})")
            }
        } catch (e: Exception) {
            noteOutcome(model, e)
            AiTextResult.Failure(
                "${model.displayName} non e' riuscito a rispondere: " +
                    HeuristicClassification.shortenReason(
                        "${e::class.simpleName}: ${e.message ?: "nessun dettaglio"}"
                    )
            )
        }
    }

    /**
     * Riporta a [aiCoreCooldown] l'esito di una generazione di AICore. Gli altri modelli non
     * contano: la pausa serve solo a non ripassare da Gemini Nano quando il sistema lo blocca.
     */
    private fun noteOutcome(model: LocalAiModel, failure: Exception?) {
        val cooldown = aiCoreCooldown ?: return
        if (model.id != AICORE_MODEL_ID) return
        // Lo Stop dell'utente non dice niente sullo stato di Gemini Nano.
        if (failure is kotlinx.coroutines.CancellationException) return
        if (failure == null) {
            cooldown.recordSuccess()
        } else {
            cooldown.recordFailure(failure.message ?: failure::class.simpleName.orEmpty())
        }
    }

    /** `true` per la risposta vuota di AICore (`finish=STOP`, nessun testo). */
    private fun isEmptyAnswer(reason: String): Boolean = AiCoreStatusMapper.isEmptyAnswer(reason)

    /** Riconosce il fallimento "prompt troppo lungo" del motore nativo dal testo dell'errore. */
    private fun isPromptTooLong(reason: String): Boolean {
        val lower = reason.lowercase()
        return lower.contains("token ids are too long") ||
            lower.contains("maximum number of tokens") ||
            lower.contains("exceeding") ||
            // AICore: "error code N-REQUEST_TOO_LARGE".
            lower.contains("request_too_large") ||
            // AICore che non digerisce il prompt risponde "" invece di lanciare (AiCoreEngine).
            lower.contains("testo vuoto")
    }

    override suspend fun testConfiguration(): String {
        val unavailable = onDeviceAiUnavailableReason()
        if (unavailable != null) return unavailable
        if (model == null) return noModelReason ?: "Nessun modello locale selezionato."
        val path = modelPath
            ?: return "${model.displayName} non è ancora stato scaricato."

        return try {
            val answer = llm.generate(
                modelPath = path,
                preferGpu = model.preferGpu,
                maxOutputTokens = model.maxOutputTokens,
                timeoutMillis = TEST_TIMEOUT_MILLIS,
                stopWhen = { partial -> partial.length >= 8 },
                systemPrompt = "Rispondi con una sola parola.",
                userPrompt = "Scrivi soltanto: ok"
            )
            // La prova dalle Impostazioni e' anche il modo per togliere a mano la pausa di AICore.
            noteOutcome(model, null)
            "${model.displayName} funziona su ${llm.backendLabel()}. Risposta di prova: \"${answer.trim().take(60)}\""
        } catch (e: Exception) {
            noteOutcome(model, e)
            // Accorciato: l'errore del motore nativo porta con sé il trace del codice C++ e i
            // byte grezzi di uno StatusList protobuf, che riempivano mezza schermata delle
            // Impostazioni senza dire niente di piu' della prima riga.
            "${model.displayName} non è riuscito a partire — " +
                HeuristicClassification.shortenReason(
                    "${e::class.simpleName}: ${e.message ?: "nessun dettaglio"}"
                )
        }
    }

    /**
     * Ripiego a parole chiave, condiviso con [ClientSideAiClassifier] tramite
     * [HeuristicClassification].
     */
    private fun heuristicFallback(
        circularNumber: Int,
        title: String,
        text: String,
        failureReason: String
    ): CircularAiClassification = HeuristicClassification.classify(
        circularNumber = circularNumber,
        title = title,
        text = text,
        failureReason = failureReason,
        notConfiguredMessage = "Nessun modello di AI locale installato: scaricalo dalle Impostazioni."
    )
}
