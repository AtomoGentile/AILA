package circolareplus.ai.assistant

import circolareplus.ai.AnalysisActivity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AssistantTraceTest {

    @Test
    fun extractsOpenAndClosedThinkBlocks() {
        assertEquals(
            "Controllo la circolare n. 12",
            extractStreamingReasoning("<think>Controllo la circolare n. 12")
        )
        assertEquals(
            "Passo 1\nPasso 2",
            extractStreamingReasoning("<think>\nPasso 1\nPasso 2\n</think>{\"answer\":\"ok\"}")
        )
    }

    @Test
    fun extractsGemmaChannelThoughtBlocks() {
        assertEquals(
            "Sto verificando le date",
            extractStreamingReasoning("<|channel>thought\nSto verificando le date")
        )
        assertEquals(
            "Confronto orari",
            extractStreamingReasoning("<|channel>thought\nConfronto orari\n<channel|>{\"answer\":\"fatto\"}")
        )
    }

    @Test
    fun traceBufferDeduplicatesStatusAndPrefersReasoning() {
        val buffer = AssistantTraceBuffer()
        buffer.addStatus("Leggo le circolari…")
        buffer.addStatus("Leggo le circolari…")
        buffer.addStatus("Elaboro la richiesta…")
        assertEquals(listOf("Leggo le circolari…", "Elaboro la richiesta…"), buffer.steps)
        assertEquals("• Leggo le circolari…\n• Elaboro la richiesta…", buffer.buildSummary())

        buffer.appendThought("Prima verifico ")
        buffer.appendThought("le scadenze.")
        assertEquals("Prima verifico le scadenze.", buffer.buildSummary())
    }

    @Test
    fun compactReasoningKeepsTailWithinLimit() {
        val long = (1..200).joinToString(" ") { "parola$it" }
        val compacted = compactReasoningText(long, maxChars = 120)
        assertTrue(compacted.startsWith("…"))
        assertTrue(compacted.length <= 125)
    }

    @Test
    fun analysisActivityKeepsAliveForCloudAndAssistantTasks() {
        assertFalse(AnalysisActivity.State().needsKeepAlive)
        assertTrue(AnalysisActivity.State(running = 42, onDevice = false).needsKeepAlive)
        assertTrue(AnalysisActivity.State(assistantTasks = mapOf("c1" to "Elaboro la risposta…")).needsKeepAlive)

        val assistantState = AnalysisActivity.State(assistantTasks = mapOf("c1" to "Chiedo a gemini-4-hydrogen…"))
        assertEquals("AILA sta elaborando", assistantState.displayTitle)
        assertEquals("Chiedo a gemini-4-hydrogen…", assistantState.displayDetail)
    }

    @Test
    fun parsesMarkdownReasoningHeadingsAndFormatsDuration() {
        val blocks = parseReasoningBlocks(
            """
            **Evaluating Additional Physics Circular Events**

            Checking Circular No. 95 for Wednesday.

            **Verifying Dates**
            All dates match.
            """.trimIndent()
        )
        assertEquals(
            listOf(
                ReasoningBlock.Heading("Evaluating Additional Physics Circular Events"),
                ReasoningBlock.Body("Checking Circular No. 95 for Wednesday."),
                ReasoningBlock.Heading("Verifying Dates"),
                ReasoningBlock.Body("All dates match.")
            ),
            blocks
        )
        assertEquals("8s", formatReasoningDuration(8))
        assertEquals("1m 05s", formatReasoningDuration(65))
    }
}
