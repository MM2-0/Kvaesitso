package de.mm20.launcher2.ui.utils

import android.icu.text.DateFormat
import android.icu.text.DateTimePatternGenerator
import android.icu.text.SimpleDateFormat
import android.icu.util.Calendar
import android.icu.util.ULocale

/**
 * Same as [DateFormat.getInstanceForSkeleton], but makes sure that Islamic dates have their day,
 * month and year in the order that is usual for the [locale].
 *
 * ICU has separate patterns for the Islamic calendars, and for some locales these are in a
 * different order. For example, en-AE has "18 April 2026", but "Dhuʻl-Qiʻdah 1, 1447 AH".
 */
fun getDateFormat(
    calendar: Calendar?,
    skeleton: String,
    locale: ULocale = ULocale.getDefault(),
): DateFormat {
    val format = DateFormat.getInstanceForSkeleton(calendar, skeleton, locale)

    if (format !is SimpleDateFormat || calendar?.type?.startsWith("islamic") != true) return format

    val localePattern = DateTimePatternGenerator.getInstance(locale).getBestPattern(skeleton)
    if (getFieldOrder(format.toPattern()) != getFieldOrder(localePattern)) {
        format.applyPattern(addEra(localePattern))
    }
    return format
}

private val QuotedText = Regex("'[^']*'")
private val QuotedTextOrYear = Regex("'[^']*'|y+")

/**
 * The order of day, month and year in the given pattern, e.g. "dMy"
 */
private fun getFieldOrder(pattern: String): String {
    return pattern
        .replace(QuotedText, "")
        .replace('L', 'M')
        .filter { it in "dMy" }
        .toSet()
        .joinToString("")
}

/**
 * Adds the era after the year, unless the pattern has no year or already has an era
 */
private fun addEra(pattern: String): String {
    if ('G' in pattern.replace(QuotedText, "")) return pattern
    return pattern.replace(QuotedTextOrYear) {
        if (it.value.startsWith("'")) it.value else "${it.value} G"
    }
}
