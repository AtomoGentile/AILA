package circolareplus.data.remote.dto

import kotlinx.serialization.Serializable

/**
 * DTO aggiunti con il passaggio a multi-classe, con l'invio dei sondaggi e con la modifica
 * delle proposte.
 *
 * **Perché stanno qui e non nella cartella `dto/`.** Il ponte con cui scrivo sul computer di
 * Simone accetta al massimo sette cartelle sotto quella collegata, e
 * `shared/src/commonMain/kotlin/circolareplus/data/remote/dto/` ne conta otto: i file lì dentro
 * non riesco né a leggerli né a scriverli. Il `package` qui è comunque `...data.remote.dto`,
 * quindi per il compilatore e per chi importa non cambia nulla — Kotlin non richiede che il
 * percorso del file rispecchi il package. Se un giorno viene collegata dal desktop anche la
 * cartella `dto`, questo file può essere spostato lì dentro senza toccare una riga.
 *
 * Tutti i campi nuovi hanno un valore di default: un'app aggiornata contro un backend non ancora
 * aggiornato continua a funzionare invece di fallire la deserializzazione.
 */

// --- Classi ----------------------------------------------------------------------------------

@Serializable
data class ClassOptionDto(
    val id: String,
    val label: String,
    val studentCount: Int = 0
)

@Serializable
data class ClassesListResponseDto(
    val classes: List<ClassOptionDto> = emptyList()
)

/**
 * Registrazione con la classe. Sostituisce `RegisterRequestDto`, che non aveva `classLabel`
 * perché la classe era una sola e implicita nel server.
 */
@Serializable
data class RegisterWithClassRequestDto(
    val firstName: String,
    val lastName: String,
    val username: String,
    val password: String,
    val heightCm: Int,
    val representativeCode: String? = null,
    val classLabel: String,
    /** Codice della classe (lo vede il Rappresentante): serve per entrare in una classe che ha gia' iscritti. */
    val classCode: String? = null,
    /** Ore di lezione al giorno (5 o 6) della classe: conta solo per chi la crea, il primo Rappresentante. */
    val lessonHours: Int? = null,
    /** Versione dell'informativa sulla privacy accettata durante la registrazione. */
    val acceptedPrivacyVersion: String? = null
)

// --- Password e codice classe ------------------------------------------------------------------

@Serializable
data class ChangePasswordRequestDto(val currentPassword: String, val newPassword: String)

/** Il server risponde con un token nuovo: quelli di prima del cambio non valgono piu'. */
@Serializable
data class ChangePasswordResponseDto(val success: Boolean = false, val token: String = "")

@Serializable
data class ResetPasswordRequestDto(val username: String, val code: String, val newPassword: String)

@Serializable
data class ResetCodeResponseDto(val code: String = "", val username: String? = null, val expiresAt: String? = null)

@Serializable
data class ClassCodeResponseDto(val code: String = "")

/** Risposta di `/api/preferences/config`: ora dice anche di quale classe si sta parlando. */
@Serializable
data class ClassConfigDto(
    val preferencesOpen: Boolean = false,
    val classId: String? = null,
    val classLabel: String? = null,
    /** Ore di lezione al giorno: 5 (8-13) o 6 (8-14). */
    val lessonHours: Int = 6
)

@Serializable
data class SetLessonHoursRequestDto(val lessonHours: Int)

// --- Sondaggi: invio e scadenza ---------------------------------------------------------------

/**
 * Avanzamento della compilazione di un sondaggio. Sono i campi che `/api/polls/:id` restituisce
 * accanto al dettaglio: si leggono dalla stessa risposta con una seconda deserializzazione,
 * senza una chiamata in più (vedi PollsRepository.getPollWithProgress).
 */
@Serializable
data class PollProgressDto(
    val closesAt: String? = null,
    val totalStudents: Int = 0,
    val submittedCount: Int = 0,
    val hasSubmitted: Boolean = false,
    val isExpired: Boolean = false,
    val canRunAssignments: Boolean = false
)

@Serializable
data class PollSubmitResponseDto(
    val success: Boolean = true,
    val submittedCount: Int = 0,
    val totalStudents: Int = 0
)

@Serializable
data class SetPollDeadlineRequestDto(
    val closesAt: String?
)

// --- Bacheca: modifica di una proposta ---------------------------------------------------------

@Serializable
data class UpdateProposalRequestDto(
    val title: String? = null,
    val description: String? = null,
    val category: String? = null
)

// --- Cambio nome (richiesta da approvare al Rappresentante) -------------------------------------

@Serializable
data class NameChangeRequestDto(val firstName: String, val lastName: String)

@Serializable
data class NameChangeRequestSubmittedDto(val success: Boolean = false, val status: String = "")

/** La propria richiesta in attesa: `request` vale null quando non ce n'e' nessuna. */
@Serializable
data class OwnNameChangeRequestDto(
    val id: String,
    val firstName: String = "",
    val lastName: String = "",
    val createdAt: String? = null
)

@Serializable
data class OwnNameChangeStatusDto(val request: OwnNameChangeRequestDto? = null)

/** Esecuzione a richiesta in attesa per la classe: chi decide la legge nel Profilo. */
@Serializable
data class PendingNameChangeDto(
    val id: String,
    val userId: String = "",
    /** "Vecchio nome completo": e' cosi' che il richiedente si vede adesso. */
    val oldName: String = "",
    val newFirstName: String = "",
    val newLastName: String = "",
    val createdAt: String? = null,
    /** false sulla propria richiesta: decide un altro Rappresentante o la Guardia. */
    val canDecide: Boolean = false
)

@Serializable
data class PendingNameChangesDto(val requests: List<PendingNameChangeDto> = emptyList())

@Serializable
data class NameChangeDecisionDto(val success: Boolean = false, val status: String = "")
