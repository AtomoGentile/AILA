package circolareplus.ui.screens

import circolareplus.ai.LessonHourRange
import circolareplus.ai.LessonHours
import circolareplus.domain.model.CalendarEvent
import circolareplus.domain.model.CalendarEventCategory.INTERROGAZIONE
import circolareplus.util.parseIsoDate
import circolareplus.util.parseTimeToMinutes

internal enum class CalendarConflictKind(val label: String) {
    OVERLAP("Sovrapposizione di orario"),
    POSSIBLE("Possibile sovrapposizione"),
    SAME_DAY("Stesso giorno · orario da verificare")
}

internal data class CalendarConflict(
    val date: String,
    val first: CalendarEvent,
    val second: CalendarEvent,
    val kind: CalendarConflictKind
)

private class ParsedConflictEvent(
    val event: CalendarEvent,
    val clockMinutes: Int?,
    val lessonHours: LessonHourRange?,
    val clockLessonHour: Int?
)

internal fun calendarConflicts(events: List<CalendarEvent>): List<CalendarConflict> {
    val byDate = events.asSequence()
        .filter { it.isRelevantToMe != false }
        .mapNotNull { event -> parseIsoDate(event.date)?.toIso()?.let { it to event } }
        .groupBy({ it.first }, { it.second })

    return buildList {
        for ((date, sameDay) in byDate.entries.sortedBy { it.key }) {
            if (sameDay.size < 2) continue
            val parsed = sameDay.map { event ->
                val time = event.time.orEmpty()
                val clock = if (time.isNotEmpty()) parseTimeToMinutes(time) else null
                val hours = if (time.isNotEmpty()) LessonHours.parse(time, LessonHours.MAX) else null
                val clockHour = if (clock != null) {
                    LessonHours.fromClock(time.split(':').take(2).joinToString(":"), LessonHours.MAX)
                } else null
                ParsedConflictEvent(event, clock, hours, clockHour)
            }
            for (index in parsed.indices) {
                val first = parsed[index]
                for (secondIndex in index + 1 until parsed.size) {
                    val second = parsed[secondIndex]
                    if (first.event.id == second.event.id) continue
                    val kind = conflictKind(first, second) ?: continue
                    add(CalendarConflict(date, first.event, second.event, kind))
                }
            }
        }
    }
}

private fun conflictKind(first: ParsedConflictEvent, second: ParsedConflictEvent): CalendarConflictKind? {
    val firstClock = first.clockMinutes
    val secondClock = second.clockMinutes
    if (firstClock != null && secondClock != null) {
        return CalendarConflictKind.OVERLAP.takeIf { firstClock == secondClock }
    }

    val firstHours = first.lessonHours
    val secondHours = second.lessonHours
    if (firstHours != null && secondHours != null) {
        return CalendarConflictKind.OVERLAP.takeIf { firstHours.from <= secondHours.to && secondHours.from <= firstHours.to }
    }

    val hours = firstHours ?: secondHours
    val clock = if (firstHours != null) secondClock else firstClock
    if (hours != null && clock != null) {
        val clockHour = (if (firstHours != null) second.clockLessonHour else first.clockLessonHour) ?: return null
        return CalendarConflictKind.POSSIBLE.takeIf { clockHour in hours.from..hours.to }
    }

    val circularAndExam = (first.event.circularNumber != null && second.event.category == INTERROGAZIONE) ||
        (second.event.circularNumber != null && first.event.category == INTERROGAZIONE)
    return CalendarConflictKind.SAME_DAY.takeIf { circularAndExam }
}
