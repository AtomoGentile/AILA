package circolareplus.ui.screens

import circolareplus.domain.model.CalendarEvent
import circolareplus.domain.model.CalendarEventCategory
import circolareplus.util.CivilDate
import kotlin.test.Test
import kotlin.test.assertEquals

class UpcomingEventsTest {
    private val today = CivilDate(2026, 12, 22)

    private fun event(id: String, date: String, time: String? = null, relevant: Boolean? = null) =
        CalendarEvent(
            id = id,
            title = id,
            date = date,
            time = time,
            category = CalendarEventCategory.VERIFICA,
            isRelevantToMe = relevant
        )

    @Test
    fun hidesSameDayUntimedEventsAndStartedTimedEvents() {
        val events = listOf(
            event("past-day", "2026-12-21"),
            event("today-all-day", "2026-12-22"),
            event("today-past-time", "2026-12-22", time = "08:30"),
            event("today-exact-time", "2026-12-22", time = "09:00"),
            event("today-future-time", "2026-12-22", time = "10:15"),
            event("tomorrow", "2026-12-23"),
            event("not-relevant", "2026-12-23", relevant = false)
        )

        val result = upcomingEvents(events, limit = 10, todayDate = today, nowMinutes = 9 * 60)

        assertEquals(listOf("today-future-time", "tomorrow"), result.map { it.id })
    }
}
