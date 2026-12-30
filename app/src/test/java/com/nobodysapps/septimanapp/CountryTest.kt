package com.nobodysapps.septimanapp

import com.nobodysapps.septimanapp.model.Country
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
class CountryTest {
    private val originalLocale = Locale.getDefault()

    @Before
    fun setup() = Locale.setDefault(Locale.GERMAN)

    @After
    fun restoreLocale() = Locale.setDefault(originalLocale)

    @Test
    fun containsOnlyRealCountriesIncludingKosovo() {
        val codes = Country.all().map { it.code }

        assertTrue(codes.containsAll(listOf("DE", "AT", "CH", "FR", "XK")))
        assertTrue(codes.all { it.length == 2 })
        assertEquals(codes.distinct(), codes)
    }

    @Test
    fun codesAreShownInTheRequestedLanguage() {
        assertEquals("Deutschland", Country.fromSaved("DE", Locale.GERMAN).name)
        assertEquals("Germany", Country.fromSaved("DE", Locale.ENGLISH).name)
        assertEquals("Allemagne", Country.fromSaved("DE", Locale.FRENCH).name)
    }

    @Test
    fun oldNamesInEveryAppLanguageAreRecognised() {
        for (language in listOf("la", "de", "en", "fr")) {
            for (country in Country.all(Locale.forLanguageTag(language))) {
                assertEquals(
                    "${country.name} ($language)", country.code, Country.fromSaved(country.name).code
                )
            }
        }
    }

    @Test
    @Config(qualifiers = "es")
    fun oldNamesInTheSystemLanguageAreRecognised() {
        Locale.setDefault(Locale.forLanguageTag("la"))

        assertEquals("DE", Country.fromSaved("Alemania").code)
    }

    @Test
    fun unknownValuesAreKept() {
        assertEquals(Country("Atlantis", "Atlantis"), Country.fromSaved("Atlantis"))
    }
}
