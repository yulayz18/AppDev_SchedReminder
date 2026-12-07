package com.uep.classhub.ui.common

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.uep.classhub.data.ClassEntity

/**
 * Stable palette used to give every subject its own color.
 *
 * The color is persisted on the class row (ARGB). Classes that were created
 * before colors existed fall back to a deterministic color derived from the
 * subject name, so the same subject always looks the same.
 */
object SubjectColors {

    val palette: List<Color> = listOf(
        Color(0xFF4361EE), // indigo
        Color(0xFFE63946), // red
        Color(0xFF2A9D8F), // teal
        Color(0xFFF4A261), // orange
        Color(0xFF9B5DE5), // purple
        Color(0xFF00A8E8), // sky blue
        Color(0xFF7A9E00), // olive
        Color(0xFFE76F51), // burnt orange
        Color(0xFFD81B60), // pink
        Color(0xFF00897B), // green
        Color(0xFF6D4C41), // brown
        Color(0xFF3F51B5), // blue violet
        Color(0xFFB8860B), // gold
        Color(0xFF607D8B)  // blue grey
    )

    /** Deterministic color for a subject name. */
    fun colorForSubject(subject: String): Color {
        val key = subject.trim().lowercase()
        if (key.isEmpty()) return palette.first()
        var hash = 7
        key.forEach { hash = hash * 31 + it.code }
        val index = ((hash % palette.size) + palette.size) % palette.size
        return palette[index]
    }

    /** Color actually shown for a class. */
    fun colorForClass(item: ClassEntity): Color =
        if (item.color != 0) Color(item.color) else colorForSubject(item.subject)

    /**
     * Resolves the color to store when saving [subject].
     *
     * - An explicit [chosen] color always wins.
     * - A class of the same subject reuses that subject's existing color.
     * - Otherwise the first unused palette color is picked, so new subjects
     *   are visually distinct from the ones already on the timetable.
     */
    fun resolveForSave(
        subject: String,
        existing: List<ClassEntity>,
        editId: Long?,
        chosen: Int
    ): Int {
        if (chosen != 0) return chosen
        val key = subject.trim()
        val sameSubject = existing.firstOrNull {
            it.id != editId && it.subject.equals(key, ignoreCase = true)
        }
        if (sameSubject != null) return colorForClass(sameSubject).toArgb()

        val taken = existing
            .filter { it.id != editId && !it.subject.equals(key, ignoreCase = true) }
            .map { colorForClass(it).toArgb() }
            .toSet()
        val startColor = colorForSubject(key)
        val startIndex = palette.indexOf(startColor).coerceAtLeast(0)
        for (offset in palette.indices) {
            val candidate = palette[(startIndex + offset) % palette.size]
            if (candidate.toArgb() !in taken) return candidate.toArgb()
        }
        return startColor.toArgb()
    }
}
