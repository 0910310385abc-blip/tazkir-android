package com.tazkir.app.ui.util

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

object DateTimeFormatters {
    private val arabicLocale = Locale("ar")
    private val timeFormatter = DateTimeFormatter.ofPattern("hh:mm a", arabicLocale)
    private val dayDateFormatter = DateTimeFormatter.ofPattern("EEEE d MMMM", arabicLocale)

    fun formatReminderTime(
        epochMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val target = Instant.ofEpochMilli(epochMillis).atZone(zoneId)
        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        val targetDate = target.toLocalDate()

        val dateLabel = when (targetDate) {
            today -> "اليوم"
            today.plusDays(1) -> "غداً"
            today.minusDays(1) -> "أمس"
            else -> target.format(dayDateFormatter)
        }
        val timeLabel = target.format(timeFormatter)
            .replace("AM", "ص")
            .replace("PM", "م")
        return "$dateLabel • $timeLabel"
    }

    fun inOneHourMillis(nowMillis: Long = System.currentTimeMillis()): Long {
        return nowMillis + 60 * 60 * 1000L
    }

    fun tonightEightPmMillis(
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long {
        val now = Instant.ofEpochMilli(nowMillis).atZone(zoneId)
        var target = ZonedDateTime.of(now.toLocalDate(), LocalTime.of(20, 0), zoneId)
        if (!target.isAfter(now)) {
            target = target.plusDays(1)
        }
        return target.toInstant().toEpochMilli()
    }

    fun tomorrowNineAmMillis(
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long {
        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        return ZonedDateTime.of(today.plusDays(1), LocalTime.of(9, 0), zoneId)
            .toInstant()
            .toEpochMilli()
    }

    fun combineDateAndTime(
        dateMillisUtcFromPicker: Long,
        hour: Int,
        minute: Int,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long {
        // Material3 DatePicker returns UTC midnight millis for the selected calendar date
        val selectedDate: LocalDate = Instant.ofEpochMilli(dateMillisUtcFromPicker)
            .atZone(ZoneId.of("UTC"))
            .toLocalDate()
        return ZonedDateTime.of(selectedDate, LocalTime.of(hour, minute), zoneId)
            .toInstant()
            .toEpochMilli()
    }
}
