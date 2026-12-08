package dev.mayurjain.saathi.ui.components

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

object RelativeTime {
    private val months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

    /** "Just now", "5m", "3h", "Yesterday", "Mon", "3 Dec" or "3 Dec 2025". */
    fun format(epochMillis: Long, nowMillis: Long, zone: TimeZone = TimeZone.currentSystemDefault()): String {
        val diff = nowMillis - epochMillis
        if (diff < 60_000) return "Just now"
        if (diff < 3_600_000) return "${diff / 60_000}m"
        val then = Instant.fromEpochMilliseconds(epochMillis).toLocalDateTime(zone)
        val now = Instant.fromEpochMilliseconds(nowMillis).toLocalDateTime(zone)
        val days = then.date.daysUntil(now.date)
        return when {
            days == 0 -> "${diff / 3_600_000}h"
            days == 1 -> "Yesterday"
            days < 7 -> then.date.dayOfWeek.short()
            then.year == now.year -> "${then.day} ${months[then.month.ordinal]}"
            else -> "${then.day} ${months[then.month.ordinal]} ${then.year}"
        }
    }

    private fun DayOfWeek.short() = name.take(3).lowercase().replaceFirstChar { it.uppercaseChar() }
}
