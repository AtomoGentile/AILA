package circolareplus.ai

import circolareplus.ai.assistant.emitAssistantStatus
import circolareplus.ai.assistant.emitAssistantThoughtDelta
import circolareplus.ai.assistant.emitAssistantThoughtReset
import circolareplus.domain.model.CircularAiClassification
import circolareplus.domain.model.CircularRelevanceBadge
import circolareplus.domain.model.ExtractedDeadline
import circolareplus.platform.currentTimeMillis
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpRequestRetry
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.HttpTimeoutConfig
import io.ktor.client.plugins.retry
import io.ktor.client.plugins.timeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.preparePost
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.serialization.kotlinx.json.json
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.utils.io.readUTF8Line
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

// ---------------------------------------------------------------------------
// Google AI Studio (Gemini API) — DTO minimi per l'endpoint generateContent
// ---------------------------------------------------------------------------

@Serializable
private data class GeminiPart(val text: String? = null, val inlineData: GeminiInlineData? = null)

@Serializable
private data class GeminiInlineData(val mimeType: String, val data: String)

@Serializable
private data class GeminiContent(val parts: List<GeminiPart>)

@Serializable
private data class GeminiGenerationConfig(
    val temperature: Double = 0.2,
    val responseMimeType: String = "application/json",
    val thinkingConfig: GeminiThinkingConfig? = null
)

@Serializable
private data class GeminiRequest(
    val contents: List<GeminiContent>,
    val generationConfig: GeminiGenerationConfig = GeminiGenerationConfig()
)

/**
 * La chiave cosi' come va mandata a Google: senza spazi o a capo, e solo la prima se nel campo
 * ne sono finite due. Due chiavi incollate una dopo l'altra, separate da un a capo, facevano
 * fallire ogni chiamata: l'a capo non e' ammesso in un header HTTP (IllegalHeaderValueException),
 * e prima, quando la chiave viaggiava anche nell'URL, Google rispondeva 404 con corpo "{}".
 */
fun cleanGeminiApiKey(raw: String): String =
    raw.split(Regex("\\s+")).firstOrNull { it.isNotEmpty() }.orEmpty()

/**
 * Motore di classificazione AI client-side per l'app dello studente.
 *
 * Usa l'API Key personale dell'utente (Google AI Studio — https://aistudio.google.com/apikey),
 * scelta perché offre un piano gratuito senza carta di credito richiesta, a differenza di
 * OpenAI/Anthropic. La chiamata parte DAL DISPOSITIVO dello studente con la SUA chiave: nessun
 * testo della circolare o riassunto passa mai dal server di AILA (privacy by design,
 * vedi Specifica Tecnica Master v3.0 sez. 7 e Riepilogo Moduli v1.2 sez. 1.3).
 *
 * Se la chiave non è impostata, o la chiamata fallisce (rete assente, quota esaurita, chiave
 * non valida), si ricade su una classificazione euristica locale a parole chiave: l'app resta
 * utilizzabile anche senza configurare nulla.
 */
class ClientSideAiClassifier(
    userApiKey: String,
    private val model: String = DEFAULT_MODEL,
    private val httpClient: HttpClient = GeminiHttp.client,
    private val assistantModel: String = "",
    private val assistantReasoning: String? = null
) : AiClassifier {
    companion object {
        /**
         * Modello predefinito: l'alias "flash più recente" invece di un numero di versione.
         * **Era `gemini-2.0-flash`, che Google ha messo in dismissione**: è la causa più probabile
         * del "riassunto AI non funziona" — la chiamata tornava con un errore di modello non
         * trovato e l'app ricadeva silenziosamente sull'euristica a parole chiave.
         *
         * Con l'alias il problema non si ripresenta al prossimo giro di versioni: punta sempre al
         * flash corrente. Elenco: https://ai.google.dev/gemini-api/docs/models
         */
        const val DEFAULT_MODEL = "gemini-4-hydrogen"

        /**
         * Scaletta di ripiego, provata in ordine se il modello predefinito viene rifiutato.
         *
         * Solo alias `-latest`, per scelta: puntano sempre al modello corrente della famiglia.
         * I nomi con la versione invecchiano — i `gemini-2.5-*` che stavano qui rispondono
         * ormai 404 "no longer available to new users" — e per lo stesso motivo non c'e' piu'
         * la ricerca automatica nell'elenco di Google, che sceglieva proprio gemini-2.5-flash.
         */
        private val MODEL_LADDER = listOf(
            "gemini-4-hydrogen",
            "gemini-flash-lite-latest",
            "gemini-pro-latest"
        )

        private const val API_BASE = "https://generativelanguage.googleapis.com/v1beta/models"

        /**
         * Quanti caratteri di PDF mandare a Gemini nel prompt.
         *
         * Prima il testo passava per intero, qualunque fosse la lunghezza: una circolare con
         * allegati o tabelle poteva arrivare a decine di migliaia di caratteri, superando la
         * quota di token-al-minuto del piano gratuito e tornando 429 molto piu' spesso del
         * necessario. Il modello locale tronca molto meno (vedi
         * [CircularClassificationPrompt.MAX_PDF_CHARS]) perche' deve anche essere veloce su CPU;
         * Gemini non ha quel vincolo di velocita', quindi il tetto qui e' molto piu' alto — solo
         * abbastanza basso da restare sotto la quota anche per un PDF lungo. Alzato da 12.000: da
         * quando il testo include anche gli allegati PDF (vedi [truncatePdfTextForAi], che divide
         * questo budget fra documento principale e allegati), 12.000 bastava a malapena per la
         * sola circolare principale e non lasciava nulla agli allegati.
         */
        private const val MAX_PDF_CHARS = 24_000

        /**
         * Quanto puo' essere lungo, in caratteri, un prompt dell'assistente verso Gemini.
         *
         * La finestra del modello e' molto piu' grande: il limite qui non e' tecnico ma di
         * quota. Sul piano gratuito la quota e' al minuto, e una chat e' fatta di domande
         * una dietro l'altra — con un contesto da centomila caratteri bastano due o tre
         * domande per esaurirla e ritrovarsi con i 429 al posto delle risposte.
         */
        private const val MAX_PROMPT_CHARS = 60_000

        /**
         * Modello che ha funzionato in questa sessione: una volta trovato, le circolari successive
         * lo usano subito senza rifare tutta la scaletta. Sta nel companion perché
         * `AppContainer.newAiClassifier()` costruisce una nuova istanza a ogni classificazione.
         */
        private var resolvedModel: String? = null

        /**
         * Modelli che hanno appena risposto 503 o non hanno risposto in tempo, con l'istante fino
         * a cui vanno messi in fondo alla fila. Senza, ogni domanda in chat ripartiva da
         * gemini-4-hydrogen e ripagava lo stesso fallimento prima di arrivare al modello che
         * risponde.
         */
        private val busyUntil = mutableMapOf<String, Long>()
        private const val BUSY_COOLDOWN_MS = 3 * 60_000L
    }

    /** I candidati in ordine, con quelli sovraccarichi da poco spostati in fondo. */
    private fun orderedCandidates(): List<String> {
        val all = buildList {
            resolvedModel?.let { add(it) }
            add(model)
            addAll(MODEL_LADDER)
        }.distinct()
        val now = currentTimeMillis()
        val (busy, ready) = all.partition { (busyUntil[it] ?: 0L) > now }
        return ready + busy
    }

    /** La chiave ripulita: vedi [cleanGeminiApiKey]. */
    private val userApiKey = cleanGeminiApiKey(userApiKey)

    private fun markBusy(modelName: String) {
        busyUntil[modelName] = currentTimeMillis() + BUSY_COOLDOWN_MS
        if (resolvedModel == modelName) resolvedModel = null
    }

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun classifyCircularText(
        circularNumber: Int,
        circularTitle: String,
        pdfText: String,
        studentContext: String
    ): CircularAiClassification {
        if (userApiKey.isBlank()) {
            return fallbackHeuristicClassification(circularNumber, circularTitle, pdfText, failureReason = null)
        }

        // Prima un fallimento qui (rete, chiave rifiutata, risposta malformata...) veniva
        // silenziosamente inghiottito e sostituito dal fallback euristico, che mostrava SEMPRE lo
        // stesso messaggio generico "Nessuna API Key AI configurata..." — falso quando la chiave
        // C'ERA ma la chiamata falliva per un altro motivo, e impossibile da diagnosticare da
        // remoto perché il motivo reale del fallimento non arrivava mai da nessuna parte. Ora il
        // motivo esatto (codice HTTP, corpo della risposta, o l'eccezione) finisce nel riassunto
        // mostrato in app, cosi il fallback si distingue da un vero funzionamento e il problema è
        // descrivibile con precisione invece di un generico "non funziona".
        return try {
            val result = callGemini(circularNumber, circularTitle, pdfText, studentContext)
            when (result) {
                is GeminiCallResult.Success -> result.classification
                is GeminiCallResult.Failure -> fallbackHeuristicClassification(
                    circularNumber, circularTitle, pdfText, failureReason = result.reason
                )
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            // Timeout dell'anticipo all'avvio o tasto Stop: non e' un errore di Google. Va
            // rilanciata, altrimenti il ripiego euristico verrebbe salvato come analisi definitiva.
            throw e
        } catch (e: Exception) {
            fallbackHeuristicClassification(
                circularNumber, circularTitle, pdfText,
                failureReason = "eccezione ${e::class.simpleName}: ${e.message ?: "nessun dettaglio"}"
            )
        }
    }

    private sealed class GeminiCallResult {
        data class Success(val classification: CircularAiClassification) : GeminiCallResult()
        data class Failure(val reason: String) : GeminiCallResult()
    }

    private suspend fun callGemini(
        circularNumber: Int,
        circularTitle: String,
        pdfText: String,
        studentContext: String
    ): GeminiCallResult {
        val truncatedText = truncatePdfTextForAi(pdfText, MAX_PDF_CHARS)
        val prompt = """
            Sei AILA Assistant, l'assistente scolastico dell'app "AILA".
            Analizza il seguente testo estratto da una circolare scolastica ufficiale per determinare se e quanto riguarda il seguente studente: "$studentContext".

            CIRCOLARE N. $circularNumber: $circularTitle
            TESTO DOCUMENTO:
            $truncatedText

            Rispondi rigorosamente in formato JSON con questa struttura, senza testo aggiuntivo:
            {
              "badge": "RELEVANT" | "POTENTIAL" | "NOT_RELEVANT",
              "summary": "5-6 righe in italiano",
              "deadlines": [
                {
                  "title": "Titolo scadenza",
                  "dueDate": "YYYY-MM-DD",
                  "time": "HH:MM oppure null",
                  "category": "PAGAMENTO" | "USCITA_DIDATTICA" | "AVVISO"
                }
              ]
            }

            Regole sui badge:
            - RELEVANT (Ti riguarda): indicazioni dirette e vincolanti, uscite o pagamenti per la classe o l'intero istituto.
            - POTENTIAL (Potenziale interesse): corsi facoltativi pomeridiani, borse di studio, gare, open day.
            - NOT_RELEVANT (Non sembra riguardarti): circolari riservate ad altre classi specifiche, docenti o personale ATA.

            Regole su "summary": deve avere 5-6 righe, non una o due frasi. Riporta sempre, se
            presenti nel testo: il destinatario esatto, tutte le date citate (giorno e mese),
            nomi di persone o enti coinvolti (relatori, associazioni, uffici), e l'obiettivo
            concreto della circolare (cosa deve fare lo studente, entro quando, con quali
            modalita'). Non generalizzare se il documento contiene questi dettagli: riportali
            per esteso invece di ometterli.
        """.trimIndent()

        // Si prova il modello risolto in precedenza, poi quello configurato, poi la scaletta.
        // Un modello non disponibile (404, 503) fa passare al successivo invece di dichiarare
        // fallita l'intera classificazione.
        val candidates = buildList {
            resolvedModel?.let { add(it) }
            add(model)
            addAll(MODEL_LADDER)
        }.distinct()

        // Tutti i fallimenti, non solo l'ultimo: l'ultimo modello provato nascondeva il motivo
        // vero per cui i primi non andavano.
        val failures = mutableListOf<String>()
        for (candidate in candidates) {
            val response = postGenerate(candidate, prompt)
            if (response.status.isSuccess()) {
                resolvedModel = candidate
                return parseGeminiResponse(circularNumber, response.bodyAsText(), candidate)
            }
            val body = try { response.bodyAsText() } catch (e: Exception) { "" }
            failures += describeFailure(candidate, response.status.value, body)
            // Chiave non valida, quota esaurita, rete: inutile provare altri modelli.
            if (!isModelUnavailable(response.status.value, body)) {
                return GeminiCallResult.Failure(failures.joinToString("; "))
            }
        }

        return GeminiCallResult.Failure(failures.joinToString("; ").ifEmpty { "nessun modello disponibile" })
    }

    /** Una riga per modello fallito: codice e l'inizio del messaggio di Google, senza JSON. */
    private fun describeFailure(modelName: String, statusCode: Int, body: String): String {
        val googleMessage: String? = try {
            json.parseToJsonElement(body).jsonObject["error"]?.jsonObject
                ?.get("message")?.jsonPrimitive?.contentOrNull
        } catch (e: Exception) {
            null
        }
        val message = googleMessage ?: body
        return "HTTP $statusCode con $modelName: ${message.trim().take(140)}"
    }

    /** Implementazione di [AiClassifier.parseEventPrompt]: genera una bozza di evento dal testo. */
    override suspend fun parseEventPrompt(userPrompt: String): EventDraft {
        return try {
            val prompt = EventGenerationPrompt.buildUserPrompt(userPrompt)
            val candidates = buildList {
                resolvedModel?.let { add(it) }
                add(model)
                addAll(MODEL_LADDER)
            }.distinct()

            for (candidate in candidates) {
                val response = postGenerate(candidate, prompt)
                if (response.status.isSuccess()) {
                    resolvedModel = candidate
                    // Il testo generato sta dentro la busta di Google (candidates[0].content.
                    // parts[].text): passare a extractJsonObject il corpo intero leggeva la busta
                    // al posto dell'evento, e la bozza usciva sempre vuota anche con Gemini che
                    // rispondeva. Le parti "thought" (ragionamento) si saltano.
                    val body = geminiGeneratedText(response.bodyAsText())
                    val jsonString = EventGenerationPrompt.extractJsonObject(body)
                    if (jsonString != null) {
                        EventGenerationPrompt.parse(jsonString)?.let { return it }
                    }
                }
                if (!isModelUnavailable(response.status.value, "")) break
            }

            EventDraft("", "", "ALTRO", null, null, null)
        } catch (e: Exception) {
            EventDraft("", "", "ALTRO", null, null, null)
        }
    }

    /**
     * Implementazione di [AiClassifier.generateAnswer]: una generateContent secca, con la stessa
     * scaletta di modelli usata dalla classificazione.
     *
     * Qui non c'e' nessun ripiego: se Google rifiuta la chiave, la quota e' finita o la rete non
     * c'e', torna [AiTextResult.Failure] con la risposta letterale del server. L'assistente
     * mostra quel motivo in chat invece di una frase generica — e' l'unico modo per capire da
     * fuori perche' una domanda non ha ottenuto risposta.
     */
    override suspend fun generateAnswer(prompt: AiPromptBuilder): AiTextResult {
        if (userApiKey.isBlank()) {
            return AiTextResult.Failure(
                "Nessuna chiave Google AI Studio configurata: aprila dalle Impostazioni, " +
                    "oppure scarica un modello per l'AI locale."
            )
        }

        val built = prompt.build(MAX_PROMPT_CHARS)
        val text = built.systemPrompt + "\n\n" + built.userPrompt
        val candidates = if (assistantModel.isBlank()) orderedCandidates() else listOf(assistantModel)

        // Tutti i fallimenti in ordine: mostrare solo l'ultimo (es. il 404 di un modello di
        // ripiego) nascondeva perche' i primi modelli non avevano risposto.
        val failures = mutableListOf<String>()
        fun failure(): AiTextResult.Failure =
            AiTextResult.Failure(failures.joinToString("\n").ifEmpty { "nessun modello disponibile" })

        for (candidate in candidates) {
            emitAssistantStatus("Chiedo a $candidate…")
            val result = try {
                executeChatRequest(candidate, text)
            } catch (e: kotlinx.coroutines.CancellationException) {
                // Chat chiusa o stop dell'utente: non e' un fallimento di Google.
                throw e
            } catch (e: Exception) {
                if (e is HttpRequestTimeoutException || e::class.simpleName.orEmpty().contains("Timeout")) {
                    markBusy(candidate)
                    failures += "$candidate non ha risposto in tempo"
                    continue
                }
                return AiTextResult.Failure(
                    "non sono riuscito a raggiungere Google: ${e::class.simpleName}: " +
                        "${e.message ?: "nessun dettaglio"}"
                )
            }
            when (result) {
                is ChatAttemptOutcome.Success -> {
                    if (assistantModel.isBlank()) resolvedModel = candidate
                    busyUntil.remove(candidate)
                    return AiTextResult.Success(result.answer, "Google Gemini (${result.model})")
                }
                is ChatAttemptOutcome.FatalFailure -> return AiTextResult.Failure(result.message)
                is ChatAttemptOutcome.HttpFailure -> {
                    failures += describeFailure(candidate, result.code, result.body)
                    // In chat anche il 429 fa passare al modello dopo: nel piano gratuito la quota e' per
                    // modello, e flash-lite ha la sua anche quando quella di flash e' finita.
                    if (result.code != 429 && !isModelUnavailable(result.code, result.body)) return failure()
                    markBusy(candidate)
                    if (candidates.size > 1) emitAssistantStatus("$candidate non disponibile, provo il successivo…")
                }
            }
        }
        return failure()
    }

    private sealed class ChatAttemptOutcome {
        data class Success(val answer: String, val model: String) : ChatAttemptOutcome()
        data class HttpFailure(val code: Int, val body: String) : ChatAttemptOutcome()
        data class FatalFailure(val message: String) : ChatAttemptOutcome()
    }

    private suspend fun executeChatRequest(modelName: String, prompt: String): ChatAttemptOutcome {
        val thinking = assistantReasoning?.takeIf { modelName == assistantModel }
            ?.let { GeminiThinkingConfig(thinkingLevel = it.uppercase(), includeThoughts = true) }
        val url = "$API_BASE/$modelName:streamGenerateContent?alt=sse"
        val statement = httpClient.preparePost(url) {
            timeout {
                requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
                socketTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
            }
            retry { noRetry() }
            header("x-goog-api-key", userApiKey)
            contentType(ContentType.Application.Json)
            setBody(
                GeminiRequest(
                    contents = listOf(GeminiContent(parts = listOf(GeminiPart(prompt)))),
                    generationConfig = if (thinking == null) {
                        GeminiGenerationConfig()
                    } else {
                        GeminiGenerationConfig(thinkingConfig = thinking)
                    }
                )
            )
        }
        return statement.execute { response ->
            if (!response.status.isSuccess()) {
                val body = try { response.bodyAsText() } catch (_: Exception) { "" }
                return@execute ChatAttemptOutcome.HttpFailure(response.status.value, body)
            }
            val contentType = response.headers["Content-Type"].orEmpty().lowercase()
            if (contentType.contains("text/event-stream")) {
                parseGeminiSseStream(response, modelName)
            } else {
                parseGeminiJsonChat(response.bodyAsText(), modelName)
            }
        }
    }

    private suspend fun parseGeminiJsonChat(raw: String, fallbackModel: String): ChatAttemptOutcome {
        val root = try {
            json.parseToJsonElement(raw).jsonObject.also {
                requireCompletedGeneration(it, CompatibleAiFormat.GOOGLE)
            }
        } catch (e: Exception) {
            return ChatAttemptOutcome.FatalFailure(e.message ?: "Google ha interrotto la risposta.")
        }
        val parts = root["candidates"]?.jsonArray?.firstOrNull()
            ?.jsonObject?.get("content")?.jsonObject?.get("parts")?.jsonArray
        val thoughtText = StringBuilder()
        val answerText = StringBuilder()
        parts?.forEach { part ->
            val obj = part as? JsonObject ?: return@forEach
            val text = obj["text"]?.jsonPrimitive?.contentOrNull ?: return@forEach
            val isThought = obj["thought"]?.jsonPrimitive?.let {
                it.booleanOrNull == true || it.contentOrNull == "true"
            } == true
            if (isThought) thoughtText.append(text) else answerText.append(text)
        }
        if (thoughtText.isNotEmpty()) {
            emitAssistantThoughtReset()
            emitAssistantThoughtDelta(thoughtText.toString())
        }
        val answer = answerText.toString().takeIf { it.isNotBlank() }
            ?: return ChatAttemptOutcome.FatalFailure("Google ha risposto senza contenuto utilizzabile.")
        val actualModel = root["modelVersion"]?.jsonPrimitive?.contentOrNull ?: fallbackModel
        return ChatAttemptOutcome.Success(answer, actualModel)
    }

    private suspend fun parseGeminiSseStream(response: HttpResponse, fallbackModel: String): ChatAttemptOutcome {
        emitAssistantThoughtReset()
        val channel = response.bodyAsChannel()
        val answerText = StringBuilder()
        var actualModel = fallbackModel
        var lastRoot: JsonObject? = null
        var sawThought = false
        var announcedWriting = false
        while (true) {
            val line = channel.readUTF8Line() ?: break
            val trimmed = line.trim()
            if (!trimmed.startsWith("data:")) continue
            val payload = trimmed.removePrefix("data:").trim()
            if (payload.isEmpty() || payload == "[DONE]") continue
            val chunk = try {
                json.parseToJsonElement(payload).jsonObject
            } catch (_: Exception) {
                continue
            }
            lastRoot = chunk
            chunk["modelVersion"]?.jsonPrimitive?.contentOrNull?.let { actualModel = it }
            val parts = chunk["candidates"]?.jsonArray?.firstOrNull()
                ?.jsonObject?.get("content")?.jsonObject?.get("parts")?.jsonArray
            parts?.forEach { part ->
                val obj = part as? JsonObject ?: return@forEach
                val text = obj["text"]?.jsonPrimitive?.contentOrNull ?: return@forEach
                val isThought = obj["thought"]?.jsonPrimitive?.let {
                    it.booleanOrNull == true || it.contentOrNull == "true"
                } == true
                if (isThought) {
                    if (!sawThought) {
                        sawThought = true
                        emitAssistantStatus("Sta ragionando ($actualModel)…")
                    }
                    emitAssistantThoughtDelta(text)
                } else {
                    if (!announcedWriting && text.isNotBlank()) {
                        announcedWriting = true
                        emitAssistantStatus("Scrivo la risposta…")
                    }
                    answerText.append(text)
                }
            }
        }
        val finalRoot = lastRoot
            ?: return ChatAttemptOutcome.FatalFailure("Google ha risposto senza contenuto utilizzabile.")
        try {
            requireCompletedGeneration(finalRoot, CompatibleAiFormat.GOOGLE)
        } catch (e: Exception) {
            return ChatAttemptOutcome.FatalFailure(e.message ?: "Google ha interrotto la risposta.")
        }
        val answer = answerText.toString().takeIf { it.isNotBlank() }
            ?: return ChatAttemptOutcome.FatalFailure("Google ha risposto senza contenuto utilizzabile.")
        return ChatAttemptOutcome.Success(answer, actualModel)
    }

    /**
     * Prova la chiave con una chiamata minima e racconta com'è andata, per esteso.
     *
     * Serve al pulsante "Prova la chiave" delle Impostazioni. Nasce da un problema concreto: se
     * l'analisi AI non funzionava, l'app ricadeva in silenzio sull'euristica a parole chiave e
     * l'unico sintomo era un riassunto scadente. Non c'era modo di sapere se la colpa fosse
     * della chiave, della quota, del modello ritirato o della rete — e Simone non poteva
     * verificarlo. Qui la risposta di Google viene riportata così com'è.
     */
    /** Implementazione di [AiClassifier.testConfiguration]: qui coincide con [testKey]. */
    override suspend fun testConfiguration(): String = testKey()

    suspend fun testKey(): String {
        if (userApiKey.isBlank()) {
            return "Nessuna chiave inserita."
        }

        val candidates = buildList {
            resolvedModel?.let { add(it) }
            add(model)
            addAll(MODEL_LADDER)
        }.distinct()

        var lastFailure: String? = null
        for (candidate in candidates) {
            val response = try {
                postGenerate(candidate, "Rispondi solo con: ok")
            } catch (e: Exception) {
                return "Non sono riuscito a raggiungere Google: ${e::class.simpleName}: " +
                    "${e.message ?: "nessun dettaglio"}. Controlla la connessione."
            }
            if (response.status.isSuccess()) {
                resolvedModel = candidate
                return "Chiave valida. Modello in uso: $candidate."
            }
            val body = try { response.bodyAsText() } catch (e: Exception) { "" }
            lastFailure = "HTTP ${response.status.value} ($candidate): ${body.take(240)}"
            if (!isModelUnavailable(response.status.value, body)) {
                // Chiave sbagliata, quota esaurita, API non abilitata: provare altri modelli
                // non cambierebbe nulla, meglio riportare subito cosa ha detto Google.
                return "La chiave è stata rifiutata. Risposta di Google: $lastFailure"
            }
        }

        return "Nessun modello utilizzabile con questa chiave. Ultimo errore: " +
            "${lastFailure ?: "sconosciuto"}"
    }

    internal suspend fun transcribeImage(mime: String, bytes: ByteArray, instruction: String): String {
        check(userApiKey.isNotBlank()) { "Configura la chiave Google AI Studio nelle impostazioni AI." }
        val response = httpClient.post("$API_BASE/gemini-flash-lite-latest:generateContent") {
            retry { noRetry() }
            header("x-goog-api-key", userApiKey)
            contentType(ContentType.Application.Json)
            setBody(GeminiRequest(
                contents = listOf(GeminiContent(listOf(
                    GeminiPart(text = instruction),
                    GeminiPart(inlineData = GeminiInlineData(mime, kotlin.io.encoding.Base64.encode(bytes)))
                ))),
                generationConfig = GeminiGenerationConfig(responseMimeType = "text/plain")
            ))
        }
        check(response.status.isSuccess()) { "Google AI Studio non ha letto l’immagine (HTTP ${response.status.value})." }
        val raw = response.bodyAsText()
        val reason = json.parseToJsonElement(raw).jsonObject["candidates"]?.jsonArray?.firstOrNull()
            ?.jsonObject?.get("finishReason")?.jsonPrimitive?.contentOrNull
        check(reason == "STOP") { "Google AI Studio non ha completato la lettura dell’immagine." }
        return geminiGeneratedText(raw)
    }

    /** Una singola chiamata generateContent al modello indicato. */
    private suspend fun postGenerate(
        modelName: String,
        prompt: String,
        thinking: GeminiThinkingConfig? = null,
        timeoutMs: Long? = null,
        allowRetries: Boolean = true
    ): HttpResponse =
        httpClient.post("$API_BASE/$modelName:generateContent") {
            timeoutMs?.let { ms -> timeout { requestTimeoutMillis = ms; socketTimeoutMillis = ms } }
            // In chat niente ritentativi automatici: un 429 aspettava fino a 20 s prima di
            // riprovare lo stesso modello, da solo oltre l'attesa accettabile per una risposta.
            if (!allowRetries) retry { noRetry() }
            // Chiave solo in header, la forma documentata da Google e quella che usa la versione
            // web. Mandarla anche come ?key= non aggiungeva nulla e raddoppiava le credenziali
            // della richiesta: da escludere come causa dei 404 con corpo "{}" su modelli che
            // l'elenco di Google da' per disponibili.
            header("x-goog-api-key", userApiKey)
            contentType(ContentType.Application.Json)
            setBody(
                GeminiRequest(
                    contents = listOf(GeminiContent(parts = listOf(GeminiPart(prompt)))),
                    generationConfig = if (thinking == null) {
                        GeminiGenerationConfig()
                    } else {
                        GeminiGenerationConfig(thinkingConfig = thinking)
                    }
                )
            )
        }

    /**
     * `true` quando vale la pena provare il modello successivo della scaletta, `false` quando
     * cambiare modello non cambierebbe niente (chiave sbagliata, quota finita, rete assente).
     *
     * Copre due casi diversi che portano alla stessa decisione. Il primo e' il modello ritirato,
     * che risponde 404. Il secondo e' il **sovraccarico temporaneo**: Google risponde 503
     * `UNAVAILABLE` — "This model is currently experiencing high demand" — e prima di questa
     * modifica l'app si fermava li', perche' 503 non e' 404. Ma un sovraccarico riguarda *quel*
     * modello, non la chiave: `gemini-flash-lite-latest` gira su una capacita' diversa e
     * risponde mentre `gemini-4-hydrogen` e' pieno. Fermarsi al primo 503 significava dire
     * "non sono riuscito a rispondere" avendo in tasca quattro alternative non provate.
     */
    private fun isModelUnavailable(statusCode: Int, body: String): Boolean {
        if (statusCode == 404 || statusCode == 503) return true
        val lower = body.lowercase()
        return lower.contains("not found") ||
            lower.contains("is not supported") ||
            lower.contains("does not exist") ||
            lower.contains("has been deprecated") ||
            lower.contains("unavailable") ||
            lower.contains("overloaded") ||
            lower.contains("high demand")
    }

    /** Il testo generato da una risposta generateContent, senza le parti di ragionamento. */
    private fun geminiGeneratedText(raw: String): String {
        val root = try {
            json.parseToJsonElement(raw).jsonObject
        } catch (e: Exception) {
            return raw
        }
        val parts = root["candidates"]?.jsonArray?.getOrNull(0)
            ?.jsonObject?.get("content")?.jsonObject
            ?.get("parts")?.jsonArray ?: return ""
        return parts.mapNotNull { part ->
            val obj = part as? JsonObject ?: return@mapNotNull null
            if (obj["thought"]?.jsonPrimitive?.contentOrNull == "true") return@mapNotNull null
            obj["text"]?.jsonPrimitive?.contentOrNull
        }.joinToString("")
    }

    /** Estrae badge, riassunto e scadenze dalla risposta di Gemini. */
    private fun parseGeminiResponse(circularNumber: Int, raw: String, modelUsed: String): GeminiCallResult {
        val root = try {
            json.parseToJsonElement(raw).jsonObject
        } catch (e: Exception) {
            return GeminiCallResult.Failure("risposta non JSON valida da Google AI Studio: ${raw.take(200)}")
        }
        val text = root["candidates"]?.jsonArray?.getOrNull(0)
            ?.jsonObject?.get("content")?.jsonObject
            ?.get("parts")?.jsonArray?.getOrNull(0)
            ?.jsonObject?.get("text")?.jsonPrimitive?.content
            ?: return GeminiCallResult.Failure("risposta di Google AI Studio senza contenuto utilizzabile: ${raw.take(200)}")

        val parsed = try {
            json.parseToJsonElement(text).jsonObject
        } catch (e: Exception) {
            return GeminiCallResult.Failure("il modello non ha risposto in JSON come richiesto: ${text.take(200)}")
        }
        // Come nel prompt locale (vedi CircularClassificationPrompt.parse): un badge che non e'
        // uno dei tre valori validi non va sostituito in silenzio con POTENTIAL. Sarebbe mostrare
        // in app una classificazione che Gemini non ha mai dato, indistinguibile da una vera.
        // Meglio dichiarare la risposta malformata: il chiamante mostra il fallback con il
        // motivo, invece di un giudizio inventato.
        val rawBadge = parsed["badge"]?.jsonPrimitive?.content
        val badge = rawBadge?.let {
            try {
                CircularRelevanceBadge.valueOf(it)
            } catch (e: Exception) {
                null
            }
        } ?: return GeminiCallResult.Failure(
            "Google AI Studio ha risposto con un badge non valido (\"${rawBadge ?: "assente"}\"): ${text.take(200)}"
        )

        val summary = parsed["summary"]?.jsonPrimitive?.content
            ?: "Analisi AI disponibile senza riassunto dettagliato."

        val deadlines = parsed["deadlines"]?.jsonArray.orEmpty().mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val title = obj["title"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val dueDate = obj["dueDate"]?.jsonPrimitive?.content ?: return@mapNotNull null
            ExtractedDeadline(
                title = title,
                dueDate = dueDate,
                time = obj["time"]?.jsonPrimitive?.contentOrNull,
                category = obj["category"]?.jsonPrimitive?.content ?: "AVVISO"
            )
        }

        return GeminiCallResult.Success(
            CircularAiClassification(
                circularNumber = circularNumber,
                badge = badge,
                personalSummary = summary,
                detectedDeadlines = deadlines,
                modelLabel = "Google Gemini ($modelUsed)"
            )
        )
    }

    /**
     * Ripiego a parole chiave, ora condiviso con [LocalAiClassifier] tramite
     * [HeuristicClassification]. La copia che stava qui aveva regole sbagliate — marcava come
     * "solo per docenti" qualunque circolare citasse il Consiglio di Istituto, studenti compresi.
     */
    private fun fallbackHeuristicClassification(
        circularNumber: Int,
        title: String,
        text: String,
        failureReason: String?
    ): CircularAiClassification = HeuristicClassification.classify(
        circularNumber = circularNumber,
        title = title,
        text = text,
        failureReason = failureReason,
        notConfiguredMessage = "Nessuna API Key AI configurata: aprila dalle Impostazioni, " +
            "oppure scarica un modello per l'AI locale."
    )
}

/**
 * Un solo client HTTP per tutte le chiamate a Gemini. Prima ogni classificatore (uno per analisi,
 * uno per domanda all'assistente) ne creava uno nuovo e non lo chiudeva mai: niente riuso delle
 * connessioni (una stretta di mano TLS a ogni chiamata) e risorse del motore HTTP che si
 * accumulavano (thread e pool di OkHttp su Android, NSURLSession su iOS).
 */
internal object GeminiHttp {
    val client: HttpClient by lazy {
        HttpClient {
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
            // Senza questo blocco valgono i tempi di default del motore HTTP di Android (OkHttp):
            // dieci secondi di lettura. Una generateContent con il testo di una circolare intera ne
            // impiega regolarmente di piu', e la chiamata moriva con
            // "SocketTimeoutException: Socket timeout has expired" — che l'app riportava
            // correttamente come fallimento, ma il fallimento non c'entrava con la chiave o con la
            // quota: era l'app a riattaccare troppo presto. ApiClient un blocco simile ce l'aveva
            // gia', questo client era rimasto indietro.
            install(HttpTimeout) {
                requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
                socketTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
                connectTimeoutMillis = 20_000
            }
            // Un 429 (quota esaurita al minuto) su un PDF lungo era un fallimento immediato: nessun
            // tentativo, dritti al fallback (locale o euristico). La quota di Google si libera in
            // pochi secondi, quindi vale la pena aspettare e riprovare prima di arrendersi — la
            // stessa cosa che ApiClient fa gia' per gli errori 5xx verso il backend proprio.
            install(HttpRequestRetry) {
                maxRetries = 3
                // 503 escluso: e' "modello sovraccarico", e ritentare lo stesso modello tre volte con
                // attese crescenti costava 15-20 secondi prima di passare a gemini-flash-lite-latest,
                // che di solito risponde subito. Il 503 lo gestisce la scaletta dei modelli.
                retryIf { _, response ->
                    val code = response.status.value
                    code == 429 || (code in 500..599 && code != 503)
                }
                exponentialDelay(base = 2.0, maxDelayMs = 20_000)
            }
        }
    }
}
