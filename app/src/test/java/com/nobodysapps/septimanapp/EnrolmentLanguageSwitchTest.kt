package com.nobodysapps.septimanapp

import android.content.Context
import android.os.Looper.getMainLooper
import android.widget.Spinner
import androidx.core.content.edit
import androidx.preference.PreferenceManager
import androidx.test.core.app.ApplicationProvider
import com.nobodysapps.septimanapp.activity.MainActivity
import com.nobodysapps.septimanapp.activity.SettingsActivity
import com.nobodysapps.septimanapp.application.SeptimanappApplication
import com.nobodysapps.septimanapp.fragments.EnrolmentFragment
import com.nobodysapps.septimanapp.model.Country
import com.nobodysapps.septimanapp.viewModel.EnrolmentViewModel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.fakes.RoboMenuItem
import java.util.Locale

/** Drives the real form, because the spinner saves its selection whenever it is laid out. */
@RunWith(RobolectricTestRunner::class)
class EnrolmentLanguageSwitchTest {
    private val originalLocale = Locale.getDefault()
    private lateinit var controller: ActivityController<MainActivity>

    @After
    fun tearDown() {
        controller.close()
        Locale.setDefault(originalLocale)
    }

    @Test
    fun switchingTheLanguageWithTheFormOpenKeepsTheCountry() {
        openForm("de")
        select("Österreich")
        assertEquals("AT", savedCountry())

        for ((language, name) in listOf("fr" to "Autriche", "la" to null, "en" to "Austria", "de" to "Österreich")) {
            setLanguage(language)
            controller.recreate()
            settle()

            assertEquals(language, "AT", savedCountry())
            assertEquals(language, "AT", shownCountry().code)
            name?.let { assertEquals(it, shownCountry().name) }
        }
    }

    @Test
    fun reopeningTheFormInAnotherLanguageKeepsTheCountry() {
        openForm("de")
        select("Österreich")

        for (language in listOf("la", "en", "fr", "de")) {
            controller.close()
            openForm(language)

            assertEquals(language, "AT", savedCountry())
            assertEquals(language, "AT", shownCountry().code)
        }
    }

    @Test
    fun oldSavedNameIsShownAndReplacedByItsCode() {
        openForm("fr", savedCountry = "Österreich")

        assertEquals("Autriche", shownCountry().name)
        assertEquals("AT", savedCountry())
    }

    @Test
    fun unknownSavedNameIsNeverOverwritten() {
        openForm("de", savedCountry = "Atlantis")
        assertEquals("Atlantis", shownCountry().name)
        assertEquals("Atlantis", savedCountry())

        setLanguage("en")
        controller.recreate()
        settle()

        assertEquals("Atlantis", shownCountry().name)
        assertEquals("Atlantis", savedCountry())
    }

    @Test
    fun emptyFormStartsWithGermany() {
        openForm("en")

        assertEquals("Germany", shownCountry().name)
        assertEquals("DE", savedCountry())
    }

    private fun openForm(language: String, savedCountry: String? = null) {
        setLanguage(language)
        controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        settle()
        controller.get().onNavigationItemSelected(RoboMenuItem(R.id.nav_map))
        settle()
        savedCountry?.let {
            ApplicationProvider.getApplicationContext<SeptimanappApplication>()
                .sharedPreferences.edit(commit = true) { putString("country", it) }
        }
        controller.get().onNavigationItemSelected(RoboMenuItem(R.id.nav_enrol))
        settle()
    }

    private fun setLanguage(language: String) {
        PreferenceManager.getDefaultSharedPreferences(ApplicationProvider.getApplicationContext<Context>())
            .edit(commit = true) {
                putString(SettingsActivity.SettingsFragment.KEY_PREF_LANGUAGE, language)
            }
    }

    private fun spinner() = controller.get().findViewById<Spinner>(R.id.enrolCountrySpinner)

    private fun shownCountry() = spinner().selectedItem as Country

    private fun select(name: String) {
        val names = (0 until spinner().count).map { spinner().getItemAtPosition(it).toString() }
        spinner().setSelection(names.indexOf(name))
        settle()
    }

    /** Reads through a new ViewModel, i.e. what the enrolment email would be built from. */
    private fun savedCountry(): String {
        val fragment = controller.get().supportFragmentManager
            .findFragmentById(R.id.fragment_layout) as EnrolmentFragment
        return fragment.viewModelFactory.create(EnrolmentViewModel::class.java)
            .loadEnrolInformation().country
    }

    private fun settle() = shadowOf(getMainLooper()).idle()
}
