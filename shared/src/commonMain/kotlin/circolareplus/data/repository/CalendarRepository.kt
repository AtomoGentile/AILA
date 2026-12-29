package circolareplus.data.repository

import circolareplus.data.remote.ApiClient
import circolareplus.data.remote.dto.CalendarEventDto
import circolareplus.data.remote.dto.CalendarEventsListResponseDto
import circolareplus.data.remote.dto.CreateCalendarEventRequestDto
import circolareplus.data.remote.dto.CreateCalendarEventResponseDto
import circolareplus.data.remote.dto.CustomEventDayDto
import circolareplus.data.remote.dto.SuccessDto
import circolareplus.data.remote.dto.UpdateCalendarEventRequestDto
import circolareplus.domain.model.CalendarEvent
import circolareplus.domain.model.CalendarEventCategory

class CalendarRepository(private val api: ApiClient) {

    suspend fun listEvents(category: CalendarEventCategory? = null, requireFresh: Boolean = false): List<CalendarEvent> {
        val query = category?.let { "?category=${it.name}" } ?: ""
        val response: CalendarEventsListResponseDto = api.get("/api/calendar$query", offlineCopy = !requireFresh)
        return response.events.map { it.toDomain() }
    }

    /**
     * Crea un evento. Se il server trova lo stesso evento nello stesso giorno (stessa categoria e
     * stesso titolo) risponde con "warning" invece di un errore e NON lo crea: si chiede conferma
     * all'utente e, se vuole comunque, si ripete con [force]. Piu' verifiche diverse nello stesso
     * giorno sono normali e non danno avvisi.
     */
    suspend fun createEvent(
        title: String,
        eventDate: String,
        startTime: String?,
        category: CalendarEventCategory,
        isForAll: Boolean = true,
        isAiGenerated: Boolean = false,
        visibleToUserIds: List<String>? = null,
        notes: String? = null,
        force: Boolean = false,
        circularNumber: Int? = null,
        endDate: String? = null,
        repeat: String = "NONE",
        customSchedule: List<CustomEventDayDto>? = null
    ): CreateCalendarEventResponseDto = api.post<CreateCalendarEventRequestDto, CreateCalendarEventResponseDto>(
        "/api/calendar",
        CreateCalendarEventRequestDto(
            title, eventDate, startTime, category.name, isForAll, isAiGenerated,
            visibleToUserIds = visibleToUserIds, notes = notes, circularNumber = circularNumber, force = force,
            endDate = endDate, repeat = repeat, customSchedule = customSchedule
        )
    ).also {
        circolareplus.data.AppContainer.analytics.trackAction("deadline_added")
    }

    suspend fun deleteEvent(id: String) {
        api.delete<SuccessDto>("/api/calendar/$id")
    }

    suspend fun updateEvent(id: String, title: String, eventDate: String, startTime: String?, category: CalendarEventCategory, notes: String?, isForAll: Boolean? = null, visibleToUserIds: List<String>? = null) {
        api.put<UpdateCalendarEventRequestDto, SuccessDto>(
            "/api/calendar/$id",
            UpdateCalendarEventRequestDto(title, eventDate, startTime, category.name, notes, isForAll, visibleToUserIds)
        )
    }
}

private fun CalendarEventDto.toDomain(): CalendarEvent = CalendarEvent(
    id = id,
    title = circolareplus.util.compactClassLabels(title),
    date = eventDate,
    time = startTime,
    category = try {
        CalendarEventCategory.valueOf(category)
    } catch (e: Exception) {
        CalendarEventCategory.ALTRO
    },
    isForAll = isForAll,
    isAiGenerated = isAiGenerated,
    createdByUserId = createdBy,
    // Prima mancavano qui: il DTO li leggeva dal server ma il dettaglio evento in app li vedeva
    // sempre null, indipendentemente da cosa fosse stato salvato.
    visibleToUserIds = visibleToUserIds,
    notes = notes,
    circularNumber = circularNumber,
    isRelevantToMe=isRelevantToMe
)
