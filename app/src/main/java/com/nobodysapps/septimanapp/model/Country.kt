package com.nobodysapps.septimanapp.model

import android.content.res.Resources
import androidx.core.os.ConfigurationCompat
import java.util.Locale

/**
 * A country of the enrolment form. Only the language-independent [code] (ISO 3166 alpha-2) is
 * stored; [name] is for display and depends on the language it was created for.
 */
data class Country(val code: String, val name: String) {

    /** The label shown by the spinner's ArrayAdapter. */
    override fun toString() = name

    companion object {
        private val ISO_CODE = Regex("[A-Z]{2}")

        /** The languages of the app, in which older versions stored the translated name. */
        private val APP_LANGUAGES = listOf("la", "de", "en", "fr").map(Locale::forLanguageTag)

        // Not Locale.getISOCountries(): that list lacks Kosovo (XK).
        private val codes: List<String> by lazy {
            Locale.getAvailableLocales().map { it.country }.filter(ISO_CODE::matches).distinct()
        }

        /** All countries, named in and sorted for [locale]. */
        fun all(locale: Locale = Locale.getDefault()): List<Country> =
            codes.map { Country(it, displayName(it, locale)) }.sortedBy { it.name }

        /**
         * The country for a stored value: an ISO code or, from older versions, a translated name.
         * A value that is neither is kept unchanged as code and name, so that it is never lost.
         */
        fun fromSaved(saved: String, locale: Locale = Locale.getDefault()): Country {
            val code = if (saved in codes) saved else codeForName(saved)
            return if (code != null) Country(code, displayName(code, locale)) else Country(saved, saved)
        }

        private fun codeForName(name: String): String? {
            // The app can also follow a system language other than its own four.
            val systemLocale = ConfigurationCompat.getLocales(Resources.getSystem().configuration)[0]
            return (listOfNotNull(Locale.getDefault(), systemLocale) + APP_LANGUAGES).distinct()
                .firstNotNullOfOrNull { locale -> codes.find { displayName(it, locale) == name } }
        }

        private fun displayName(code: String, locale: Locale): String =
            Locale.Builder().setRegion(code).build().getDisplayCountry(locale)
    }
}
