package circolareplus.platform

import circolareplus.algorithms.DeskAssignment
import circolareplus.domain.model.User
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Appiattisce gli assignment nella forma semplice attesa dal bridge Swift ([SeatMapPdfDesk]:
 * niente UIKit lato Kotlin) e delega a SeatMapPdfShareBridge.swift, sopra UIGraphicsPDFRenderer +
 * UIActivityViewController — stesso pattern di [circolareplus.push.PushTokenBridge].
 *
 * La data di generazione viene lasciata a Swift ("" qui): kotlinx.datetime non è garantita
 * disponibile su questo target, e Date() lato Swift è semplicissimo da formattare.
 *
 * L'anteprima dell'occupazione: l'elenco desks arriva completo (v1.1.6 include i banchi vuoti
 * della disposizione completa): qui i vuoti nascono con `names = []` (listOfNotNull di tre
 * occupanti null) e il bridge Swift li usa SOLO per il conteggio di righe/colonne, saltandone
 * il disegno — cosi' il PDF non mostra "Vuoto" ma i banchi occupati restano alle coordinate di
 * sempre, con un buco bianco al posto di quello libero.
 *
 * presentSeatMapPdf deve girare sul thread principale (UIActivityViewController lo richiede),
 * da qui il withContext(Dispatchers.Main). Ritorna un messaggio d'errore (o null se ok): vedi sotto.
 */
actual suspend fun exportSeatMapPdf(
    assignments: List<DeskAssignment>,
    studentsMap: Map<String, User>,
    mode: SeatMapPdfMode
) {
    val bridge = SeatMapPdfShareBridgeHolder.bridge
        ?: error("Esportazione PDF non disponibile su questo dispositivo")

    val desks = assignments
        .sortedWith(compareBy({ it.row }, { it.column }))
        .map { assignment ->
            val names = listOfNotNull(assignment.studentAId, assignment.studentBId, assignment.studentCId)
                .map { id -> studentsMap[id]?.let { "${it.firstName} ${it.lastName}" } ?: "Vuoto" }
            SeatMapPdfDesk(
                label = "F${assignment.row + 1} · C${assignment.column + 1}",
                row = assignment.row,
                column = assignment.column,
                names = names
            )
        }

    val includeStudent = mode == SeatMapPdfMode.STUDENT || mode == SeatMapPdfMode.BOTH
    val includeTeacher = mode == SeatMapPdfMode.TEACHER || mode == SeatMapPdfMode.BOTH
    val error = withContext(Dispatchers.Main) {
        bridge.presentSeatMapPdf(
            className = "",
            generatedOnLabel = "",
            desks = desks,
            includeStudentPage = includeStudent,
            includeTeacherPage = includeTeacher
        )
    }
    // Il bridge segnala il fallimento con un messaggio invece di lanciare (le eccezioni Kotlin non
    // attraversano Swift): qui diventa l'eccezione che MainAppShell mostra come "Impossibile
    // generare il PDF: ...", come per Android.
    if (error != null) throw IllegalStateException(error)
}
