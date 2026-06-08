package com.example.util

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class CycleRange(
    val startDate: LocalDate,
    val endDate: LocalDate,
    val name: String
)

object SalaryCycleUtil {
    private val formatter = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH)
    private val monthYearFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)

    fun getCycleForDate(date: LocalDate): CycleRange {
        val start: LocalDate
        val end: LocalDate
        
        if (date.dayOfMonth >= 10) {
            start = LocalDate.of(date.year, date.month, 10)
            end = start.plusMonths(1).withDayOfMonth(9)
        } else {
            val prevMonthDate = date.minusMonths(1)
            start = LocalDate.of(prevMonthDate.year, prevMonthDate.month, 10)
            end = LocalDate.of(date.year, date.month, 9)
        }
        
        val name = "${start.format(formatter)} - ${end.format(formatter)}"
        return CycleRange(start, end, name)
    }

    fun getCycleForMillis(millis: Long): CycleRange {
        val date = Instant.ofEpochMilli(millis)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
        return getCycleForDate(date)
    }

    fun formatMillisDate(millis: Long): String {
        val date = Instant.ofEpochMilli(millis)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
        return date.format(formatter)
    }

    fun formatDateForDb(date: LocalDate): Long {
        return date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }

    fun formatCurrency(amount: Double): String {
        val rounded = amount.toLong()
        val isWhole = (amount - rounded) == 0.0
        return if (isWhole) {
            "₹" + String.format(Locale.ENGLISH, "%,d", rounded)
        } else {
            "₹" + String.format(Locale.ENGLISH, "%,.2f", amount)
        }
    }

    fun getRecentCycles(count: Int = 12): List<CycleRange> {
        val current = LocalDate.now()
        val list = mutableListOf<CycleRange>()
        var runningDate = current
        for (i in 0 until count) {
            list.add(getCycleForDate(runningDate))
            runningDate = runningDate.minusMonths(1)
        }
        // Deduplicate in case overlapping month transitions occurred
        return list.distinctBy { it.name }
    }
}
