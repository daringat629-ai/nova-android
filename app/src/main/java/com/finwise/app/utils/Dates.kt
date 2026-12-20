package com.finwise.app.utils

import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

object Dates {
    private val ru = Locale("ru")
    private val dayFmt = DateTimeFormatter.ofPattern("d MMMM yyyy", ru)
    private val shortFmt = DateTimeFormatter.ofPattern("d MMM", ru)
    private val monthFmt = DateTimeFormatter.ofPattern("LLLL yyyy", ru)
    private val monthShort = DateTimeFormatter.ofPattern("LLL", ru)
    fun day(d: LocalDate): String = dayFmt.format(d)
    fun day(epochDay: Long): String = day(LocalDate.ofEpochDay(epochDay))
    fun short(epochDay: Long): String = shortFmt.format(LocalDate.ofEpochDay(epochDay))
    fun month(m: YearMonth): String = monthFmt.format(m).replaceFirstChar { it.uppercase() }
    fun monthShort(m: YearMonth): String = monthShort.format(m).replaceFirstChar { it.uppercase() }
}
