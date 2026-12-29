package circolareplus.ai.assistant

import kotlinx.serialization.Serializable
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.coroutineContext

/** Lunghezza massima di un singolo segmento di CoT e della sintesi complessiva. */
internal const val MAX_REASONING_SEGMENT_CHARS = 12_000
internal const val MAX_REASONING_SUMMARY_CHARS = 24_000
private const val MAX_TRACE_ENTRIES = 64

@Serializable
enum class AssistantTraceKind { STEP, THOUGHT }

@Serializable
data class AssistantTraceEntry(
    val kind: AssistantTraceKind,
    val title: String = "",
    val detail: String = ""
)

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
 * Ripulisce il testo di ragionamento mantenendolo leggibile:
 * niente muri di righe vuote e taglio pulito solo oltre [maxChars].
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
 * Raccoglie in ordine cronologico **tutti** i passaggi e i segmenti di CoT emessi durante
 * un turno dell'assistente (compresi giri multipli, verifiche e pianificazione azioni).
 *
 * Un nuovo [addStatus] chiude il segmento di pensiero corrente così che la chiamata successiva
 * crei un proprio blocco senza mai sovrascrivere o cancellare quelli precedenti.
 */
internal class AssistantTraceBuffer {
    private val _entries = mutableListOf<AssistantTraceEntry>()
    private var activeThoughtIndex: Int? = null
    private val activeThought = StringBuilder()

    val entries: List<AssistantTraceEntry> get() = _entries.toList()

    val steps: List<String>
        get() = _entries.filter { it.kind == AssistantTraceKind.STEP }.map { it.title }

    val stepCount: Int
        get() = _entries.count { it.kind == AssistantTraceKind.STEP }

    val reasoning: String
        get() = compactReasoningText(
            _entries
                .filter { it.kind == AssistantTraceKind.THOUGHT }
                .map { it.detail }
                .filter { it.isNotBlank() }
                .joinToString("\n\n")
        )

    fun addStatus(status: String) {
        val clean = status.trim()
        if (clean.isEmpty()) return
        // Sigilla il segmento di pensiero precedente: il prossimo giro del modello avrà il suo.
        activeThoughtIndex = null
        activeThought.clear()
        val last = _entries.lastOrNull()
        if (last?.kind == AssistantTraceKind.STEP && last.title == clean) return
        _entries += AssistantTraceEntry(AssistantTraceKind.STEP, title = clean)
        trimIfNeeded()
    }

    fun appendThought(delta: String) {
        if (delta.isEmpty()) return
        val existingIndex = activeThoughtIndex
        if (existingIndex == null || existingIndex !in _entries.indices) {
            activeThought.clear()
            activeThought.append(delta)
            val entry = AssistantTraceEntry(
                AssistantTraceKind.THOUGHT,
                detail = compactReasoningText(activeThought.toString(), MAX_REASONING_SEGMENT_CHARS)
            )
            _entries += entry
            activeThoughtIndex = _entries.lastIndex
            trimIfNeeded()
        } else {
            activeThought.append(delta)
            val compacted = compactReasoningText(activeThought.toString(), MAX_REASONING_SEGMENT_CHARS)
            if (activeThought.length > MAX_REASONING_SEGMENT_CHARS + 2_000) {
                activeThought.clear()
                activeThought.append(compacted)
            }
            _entries[existingIndex] = _entries[existingIndex].copy(detail = compacted)
        }
    }

    /**
     * Reimposta **solo** il segmento di pensiero ancora aperto (es. aggiornamento incrementale
     * dello streaming locale), preservando tutti i passaggi e i blocchi di pensiero già conclusi.
     */
    fun resetThought() {
        val idx = activeThoughtIndex
        if (idx != null && idx in _entries.indices) {
            _entries.removeAt(idx)
        }
        activeThoughtIndex = null
        activeThought.clear()
    }

    private fun trimIfNeeded() {
        while (_entries.size > MAX_TRACE_ENTRIES) {
            _entries.removeAt(0)
            activeThoughtIndex = activeThoughtIndex?.let { if (it > 0) it - 1 else null }
        }
    }

    fun buildSummary(): String = _entries.joinToString("\n\n") { entry ->
        when (entry.kind) {
            AssistantTraceKind.STEP -> "• ${entry.title}"
            AssistantTraceKind.THOUGHT -> entry.detail
        }
    }.trim().let { compactReasoningText(it, MAX_REASONING_SUMMARY_CHARS) }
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
