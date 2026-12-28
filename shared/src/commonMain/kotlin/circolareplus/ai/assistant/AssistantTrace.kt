package circolareplus.ai.assistant

import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.coroutineContext

/** Lunghezza massima della CoT / sintesi ragionamento mostrata o salvata con un messaggio. */
internal const val MAX_REASONING_SUMMARY_CHARS = 4_000

/**
 * Canale opzionale che trasporta lo stato breve e i frammenti di CoT (catena di pensiero)
 * dal provider fino alla UI senza cambiare la firma di [circolareplus.ai.AiClassifier]
 * né dei motori specifici di piattaforma.
 */
class AssistantTraceSink(
    val onStatus: (String) -> Unit = {},
    val onThoughtDelta: (String) -> Unit = {},
    val onThoughtReset: () -> Unit = {}
) : AbstractCoroutineContextElement(Key) {
    companion object Key : CoroutineContext.Key<AssistantTraceSink>
}

internal suspend fun emitAssistantStatus(status: String) {
    val clean = status.trim()
    if (clean.isNotEmpty()) {
        coroutineContext[AssistantTraceSink]?.onStatus?.invoke(clean)
    }
}

internal suspend fun emitAssistantThoughtDelta(text: String) {
    if (text.isNotEmpty()) {
        coroutineContext[AssistantTraceSink]?.onThoughtDelta?.invoke(text)
    }
}

internal suspend fun emitAssistantThoughtReset() {
    coroutineContext[AssistantTraceSink]?.onThoughtReset?.invoke()
}

/**
 * Estrae in tempo reale il testo di ragionamento eventualmente presente durante lo streaming:
 * - Qwen: `<think> ... </think>`
 * - Gemma 4: `<|channel>thought ... <channel|>`
 *
 * Funziona anche a tag ancora aperto (mentre il modello sta ragionando).
 */
internal fun extractStreamingReasoning(partial: String): String {
    if (partial.isEmpty()) return ""
    val parts = mutableListOf<String>()

    var idx = 0
    while (idx < partial.length) {
        val start = partial.indexOf("<think>", idx)
        if (start < 0) break
        val bodyStart = start + "<think>".length
        val end = partial.indexOf("</think>", bodyStart)
        val chunk = if (end < 0) partial.substring(bodyStart) else partial.substring(bodyStart, end)
        chunk.trim().takeIf { it.isNotEmpty() }?.let(parts::add)
        if (end < 0) break
        idx = end + "</think>".length
    }

    idx = 0
    while (idx < partial.length) {
        val start = partial.indexOf("<|channel>", idx)
        if (start < 0) break
        val bodyStart = start + "<|channel>".length
        val end = partial.indexOf("<channel|>", bodyStart)
        var chunk = if (end < 0) partial.substring(bodyStart) else partial.substring(bodyStart, end)
        if (chunk.startsWith("thought", ignoreCase = true)) {
            chunk = chunk.removePrefix("thought").removePrefix("THOUGHT")
        }
        chunk.trim().takeIf { it.isNotEmpty() }?.let(parts::add)
        if (end < 0) break
        idx = end + "<channel|>".length
    }

    return compactReasoningText(parts.joinToString("\n\n"))
}

/**
 * Ripulisce e mantiene breve il testo di ragionamento in stile Claude:
 * niente muri di righe vuote e solo gli ultimi [maxChars] caratteri se il modello è prolisso.
 */
internal fun compactReasoningText(raw: String, maxChars: Int = MAX_REASONING_SUMMARY_CHARS): String {
    if (raw.isBlank()) return ""
    val normalized = raw
        .replace("\r\n", "\n")
        .replace(Regex("\n{3,}"), "\n\n")
        .trim()
    if (normalized.length <= maxChars) return normalized
    val tail = normalized.takeLast(maxChars)
    val boundary = tail.indexOfAny(charArrayOf('\n', ' ')).takeIf { it in 1 until 80 } ?: 0
    return "…" + tail.substring(boundary).trimStart()
}

/**
 * Raccoglie gli stati e la CoT emessi durante un turno dell'assistente.
 * Thread-safe? No — da aggiornare dal chiamante/UI o tramite callback su dispatcher coerente.
 */
internal class AssistantTraceBuffer {
    private val _steps = mutableListOf<String>()
    private val thought = StringBuilder()

    val steps: List<String> get() = _steps.toList()
    val reasoning: String get() = compactReasoningText(thought.toString())

    fun addStatus(status: String) {
        val clean = status.trim()
        if (clean.isEmpty()) return
        if (_steps.lastOrNull() != clean) {
            _steps += clean
            if (_steps.size > 16) _steps.removeAt(0)
        }
    }

    fun appendThought(delta: String) {
        if (delta.isEmpty()) return
        thought.append(delta)
        if (thought.length > MAX_REASONING_SUMMARY_CHARS * 2) {
            val trimmed = compactReasoningText(thought.toString(), MAX_REASONING_SUMMARY_CHARS)
            thought.clear()
            thought.append(trimmed)
        }
    }

    fun resetThought() {
        thought.clear()
    }

    fun buildSummary(): String {
        val r = reasoning
        if (r.isNotBlank()) return r
        return _steps.joinToString("\n") { "• $it" }
    }
}

/**
 * Un blocco strutturato del ragionamento del modello (es. titolo di sezione `**...**`
 * oppure paragrafo di pensiero). Evita di mostrare gli asterischi Markdown grezzi nella UI.
 */
internal sealed class ReasoningBlock {
    data class Heading(val text: String) : ReasoningBlock()
    data class Body(val text: String) : ReasoningBlock()
}

internal fun parseReasoningBlocks(raw: String): List<ReasoningBlock> {
    if (raw.isBlank()) return emptyList()
    val result = mutableListOf<ReasoningBlock>()
    val headingRegex = Regex("""^\*\*(.+?)\*\*:?\s*$""")
    raw.replace("\r\n", "\n")
        .split(Regex("""\n{2,}"""))
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .forEach { paragraph ->
            val lines = paragraph.lines().map { it.trim() }.filter { it.isNotEmpty() }
            if (lines.isEmpty()) return@forEach
            val bodyBuffer = mutableListOf<String>()
            fun flushBody() {
                if (bodyBuffer.isNotEmpty()) {
                    result += ReasoningBlock.Body(bodyBuffer.joinToString("\n"))
                    bodyBuffer.clear()
                }
            }
            for (line in lines) {
                val match = headingRegex.matchEntire(line)
                if (match != null) {
                    flushBody()
                    result += ReasoningBlock.Heading(match.groupValues[1].trim())
                } else {
                    bodyBuffer += line
                }
            }
            flushBody()
        }
    return result
}

internal fun formatReasoningDuration(seconds: Int): String = when {
    seconds < 60 -> "${seconds}s"
    else -> "${seconds / 60}m ${(seconds % 60).toString().padStart(2, '0')}s"
}
