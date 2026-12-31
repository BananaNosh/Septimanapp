package com.nobodysapps.septimanapp.localization

import android.annotation.SuppressLint
import android.content.Context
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
 * Formats a range of dates in the time zone of [start], like "31 Iulii – 7 Augusti 2027". Android
 * has no Latin locale data and would show month codes like "M07", so Latin is formatted with our
 * own month names. A line can only break after the dash, never within a date.
 */
fun formatDateRange(context: Context, start: Calendar, end: Calendar): String =
    breakableDateRange(context, start, end).replace(Regex("(?<!–)[ \\u2009]"), "\u00A0")

private fun breakableDateRange(context: Context, start: Calendar, end: Calendar): String {
    if (Locale.getDefault().language == "la") {
        val startPattern = when {
            start.get(Calendar.YEAR) != end.get(Calendar.YEAR) -> "d MMMM yyyy"
            start.get(Calendar.MONTH) != end.get(Calendar.MONTH) -> "d MMMM"
            else -> "d"
        }
        return "${simpleDateFormat(startPattern, start)} – ${simpleDateFormat("d MMMM yyyy", end)}"
    }
    return DateUtils.formatDateRange(
        context, Formatter(StringBuilder(), Locale.getDefault()), start.timeInMillis, end.timeInMillis,
        DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_YEAR, start.timeZone.id
    ).toString()
}

/** Formats a positive number as a Roman numeral, like 47 as "XLVII". */
fun romanNumeral(number: Int): String {
    val numerals = listOf(
        1000 to "M", 900 to "CM", 500 to "D", 400 to "CD", 100 to "C", 90 to "XC",
        50 to "L", 40 to "XL", 10 to "X", 9 to "IX", 5 to "V", 4 to "IV", 1 to "I"
    )
    var rest = number
    return buildString {
        for ((value, numeral) in numerals) {
            while (rest >= value) {
                append(numeral)
                rest -= value
            }
        }
    }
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