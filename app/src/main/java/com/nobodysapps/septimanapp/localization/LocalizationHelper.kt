package com.nobodysapps.septimanapp.localization

import android.annotation.SuppressLint
import android.content.Context
import android.text.format.DateFormat
import android.text.format.DateUtils
import com.nobodysapps.septimanapp.R
import java.text.DateFormatSymbols
import java.text.SimpleDateFormat
import java.util.*


fun dateFormatSymbolsForLatin(alternativeWeekDays: Boolean = false): DateFormatSymbols {
    val latinDFS = DateFormatSymbols(Locale("la"))
    val days = arrayOf(
        "",
        "dies Solis",
        "dies Lunae",
        "dies Martis",
        "dies Mercurii",
        "dies Iovis",
        "dies Veneris",
        "dies Saturni"
    )
    if (alternativeWeekDays) {
        days[1] = "dies Dominicus"
        days[7] = "dies Sabbati"
    }
    val shortDays = days.map {
        if (it.isEmpty()) {
            ""
        } else {
            it.split(" ")[1].slice(IntRange(0, 2))
        }
    }.toTypedArray()
    latinDFS.weekdays = days
    latinDFS.shortWeekdays = shortDays
    // Genitive, as the months are only used within dates ("31 Iulii 2027").
    latinDFS.months = arrayOf(
        "Ianuarii",
        "Februarii",
        "Martii",
        "Aprilis",
        "Maii",
        "Iunii",
        "Iulii",
        "Augusti",
        "Septembris",
        "Octobris",
        "Novembris",
        "Decembris"
    )
    return latinDFS
}

/**
 * Formats the date in its own time zone.
 */
@SuppressLint("SimpleDateFormat")
fun simpleDateFormat(dateFormat: String, date: Calendar): String {
    val locale = Locale.getDefault()
    return when (locale.language) {
        "la" -> SimpleDateFormat(dateFormat, dateFormatSymbolsForLatin())
        else -> SimpleDateFormat(dateFormat, locale)
    }.apply { timeZone = date.timeZone }.format(date.time)
}

/**
 * Formats a range of dates with times in the time zone of [start]. Android has no Latin locale data
 * and would show month codes like "M07", so Latin is formatted with our own month names.
 * A line can only break after the dash, never within a date.
 */
fun formatDateTimeRange(context: Context, start: Calendar, end: Calendar): String =
    breakableDateTimeRange(context, start, end).replace(Regex("(?<!–)[ \\u2009]"), "\u00A0")

private fun breakableDateTimeRange(context: Context, start: Calendar, end: Calendar): String {
    if (Locale.getDefault().language == "la") {
        val time = if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a"
        val pattern = "d MMMM yyyy, $time"
        return "${simpleDateFormat(pattern, start)} – ${simpleDateFormat(pattern, end)}"
    }
    return DateUtils.formatDateRange(
        context, Formatter(StringBuilder(), Locale.getDefault()), start.timeInMillis, end.timeInMillis,
        DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_YEAR or DateUtils.FORMAT_SHOW_TIME,
        start.timeZone.id
    ).toString()
}

/**
 * Gets the displayLanguage string(the name of the language) for the given locale
 * in the default locale's language
 * @param context the context of the application
 * @param locale the locale whose name is returned
 */
fun localizedDisplayLanguage(context: Context?, locale: Locale): String {
    @Suppress("MoveVariableDeclarationIntoWhen")
    val appLocale = Locale.getDefault()
    return when (appLocale) {
        Locale("la") -> {
            if (context == null) return ""
            return displayLanguageInLatin(context, locale)
        }
        else -> locale.displayLanguage
    }
}

@SuppressLint("StringFormatInvalid")
private fun displayLanguageInLatin(context: Context, locale: Locale): String {
    return context.getString(
        R.string.language, context.getString(
            when (locale) {
                Locale("la") -> R.string.language_latin
                Locale.GERMAN -> R.string.language_german
                Locale.FRENCH -> R.string.language_french
                Locale.ENGLISH -> R.string.language_english
                else -> R.string.language_unknown
            }
        )
    )
}