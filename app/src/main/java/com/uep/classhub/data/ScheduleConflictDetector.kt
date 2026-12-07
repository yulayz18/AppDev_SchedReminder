package com.uep.classhub.data

import java.time.LocalDate
import java.time.LocalTime

/** A concrete overlap that should be shown before the student saves. */
data class ScheduleConflict(
    val title: String,
    val detail: String
)

/**
 * Detects timetable clashes before a class, task or event is saved.
 *
 * Classes repeat weekly, so two classes clash when they are on the same
 * weekday and their time ranges intersect. Tasks and events are one-off
 * activities: their single time falls "inside" a class when it is on a date
 * with the same weekday and between the class start and end.
 */
object ScheduleConflictDetector {

    fun rangesOverlap(
        startA: LocalTime,
        endA: LocalTime,
        startB: LocalTime,
        endB: LocalTime
    ): Boolean = startA < endB && startB < endA

    fun findConflicts(
        candidate: ClassEntity,
        existingClasses: List<ClassEntity>,
        events: List<EventEntity> = emptyList(),
        tasks: List<TaskEntity> = emptyList()
    ): List<ScheduleConflict> {
        val start = parseTime(candidate.startTime) ?: return emptyList()
        val end = parseTime(candidate.endTime) ?: return emptyList()
        if (!end.isAfter(start)) return emptyList()

        val conflicts = mutableListOf<ScheduleConflict>()

        existingClasses
            .filter { it.id != candidate.id && it.dayOfWeek == candidate.dayOfWeek }
            .forEach { other ->
                val otherStart = parseTime(other.startTime) ?: return@forEach
                val otherEnd = parseTime(other.endTime) ?: return@forEach
                if (rangesOverlap(start, end, otherStart, otherEnd)) {
                    conflicts += ScheduleConflict(
                        title = "Class overlap",
                        detail = "${other.subject} is already scheduled " +
                            "${other.startTime}–${other.endTime} on ${dayName(candidate.dayOfWeek)}."
                    )
                }
            }

        events.forEach { event ->
            val time = parseTime(event.time) ?: return@forEach
            val date = parseDate(event.date) ?: return@forEach
            if (date.isBefore(LocalDate.now())) return@forEach
            if (date.dayOfWeek.value == candidate.dayOfWeek && time >= start && time < end) {
                conflicts += ScheduleConflict(
                    title = "Activity overlap",
                    detail = "${event.title} (${event.type}) is at ${event.time} on " +
                        "${prettyDate(date)}, during this class."
                )
            }
        }

        tasks.filter { !it.isDone }.forEach { task ->
            val time = parseTime(task.time) ?: return@forEach
            val date = parseDate(task.dueDate) ?: return@forEach
            if (date.isBefore(LocalDate.now())) return@forEach
            if (date.dayOfWeek.value == candidate.dayOfWeek && time >= start && time < end) {
                conflicts += ScheduleConflict(
                    title = "Activity overlap",
                    detail = "${task.title} is due at ${task.time} on " +
                        "${prettyDate(date)}, during this class."
                )
            }
        }

        return conflicts
    }

    /** Warns when a one-off task/event time falls inside an existing weekly class. */
    fun findActivityConflicts(
        date: String,
        time: String,
        classes: List<ClassEntity>
    ): List<String> {
        val activityTime = parseTime(time) ?: return emptyList()
        val activityDate = parseDate(date) ?: return emptyList()
        if (activityDate.isBefore(LocalDate.now())) return emptyList()
        return classes
            .filter { it.dayOfWeek == activityDate.dayOfWeek.value }
            .mapNotNull { item ->
                val start = parseTime(item.startTime) ?: return@mapNotNull null
                val end = parseTime(item.endTime) ?: return@mapNotNull null
                if (activityTime >= start && activityTime < end) {
                    "${item.subject} (${item.startTime}–${item.endTime}, ${dayName(item.dayOfWeek)})"
                } else {
                    null
                }
            }
    }

    private fun parseTime(value: String): LocalTime? =
        runCatching { LocalTime.parse(value.trim()) }.getOrNull()

    private fun parseDate(value: String): LocalDate? =
        runCatching { LocalDate.parse(value.trim()) }.getOrNull()

    private fun prettyDate(date: LocalDate): String =
        "${date.dayOfMonth} ${date.month.name.lowercase().replaceFirstChar { it.uppercase() }}"

    private fun dayName(day: Int): String = when (day) {
        1 -> "Monday"
        2 -> "Tuesday"
        3 -> "Wednesday"
        4 -> "Thursday"
        5 -> "Friday"
        6 -> "Saturday"
        7 -> "Sunday"
        else -> "that day"
    }
}
