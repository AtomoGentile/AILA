package circolareplus.data.remote.dto

import circolareplus.algorithms.SeatMapRotationPolicy
import circolareplus.algorithms.SeatRowRotationReset
import circolareplus.domain.model.SeatMapDummy
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/**
 * `layout` è un JSON libero — lato client corrisponde alla serializzazione di
 * List<circolareplus.algorithms.DeskAssignment> scelta dal Rappresentante e pubblicata.
 * Il Worker lo salva/restituisce così com'è (schema.sql: seat_map_history.layout_json).
 */
@Serializable
data class SeatMapEntryDto(
    val id: String,
    val layout: JsonElement,
    val publishedAt: String,
    val mapIndex: Int? = null
)

@Serializable
data class CurrentSeatMapResponseDto(val seatMap: SeatMapEntryDto? = null)

@Serializable
data class SeatMapHistoryResponseDto(
    val history: List<SeatMapEntryDto>,
    val rotation: SeatMapRotationPolicy = SeatMapRotationPolicy(),
    val publishedCount: Int? = null,
    val rotationRevision: Long? = null,
    val rowResets: List<SeatRowRotationReset> = emptyList()
)

@Serializable
data class PublishSeatMapRequestDto(val layout: JsonElement, val rotationRevision: Long? = null)

@Serializable
data class SeatRotationResetRequestDto(
    val id: String,
    val studentIds: List<String> = emptyList(),
    val reason: String = "",
    val status: String = "PENDING",
    val requestedByName: String = "",
    val createdAt: String = "",
    val repApprovals: Int = 0,
    val repRequired: Int = 2,
    val guardApprovals: Int = 0,
    val guardRequired: Int = 1,
    val myApproved: Boolean = false
)

@Serializable
data class SeatRotationResetRequestsListDto(
    val requests: List<SeatRotationResetRequestDto> = emptyList()
)

@Serializable
data class CreateSeatRotationResetRequestDto(
    val studentIds: List<String>,
    val reason: String = ""
)

@Serializable
data class CreateSeatRotationResetResponseDto(
    val id: String = "",
    val status: String = "PENDING"
)

@Serializable
data class ApproveSeatRotationResetResponseDto(
    val success: Boolean = false,
    val executed: Boolean = false
)

/**
 * Fantoccio della Mappa Posti: studente inventato dal Rappresentante per riempire la mappa.
 * Non è un utente vero: non vota le preferenze sociali e non può essere votato.
 */
@Serializable
data class SeatMapDummyDto(
    val id: String,
    val firstName: String,
    val lastName: String
)

@Serializable
data class SeatMapDummiesResponseDto(val dummies: List<SeatMapDummyDto> = emptyList())

@Serializable
data class CreateSeatMapDummyRequestDto(val firstName: String, val lastName: String)

@Serializable
data class CreatedSeatMapDummyResponseDto(val success: Boolean = false, val dummy: SeatMapDummyDto? = null)

/** Converte il fantoccio in modello di dominio. */
fun SeatMapDummyDto.toDomain(): SeatMapDummy = SeatMapDummy(id = id, firstName = firstName, lastName = lastName)
