package com.nobodysapps.septimanapp

import android.app.PendingIntent
import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import com.nobodysapps.septimanapp.localization.romanNumeral
import com.nobodysapps.septimanapp.model.Country
import com.nobodysapps.septimanapp.model.EnrolInformation
import com.nobodysapps.septimanapp.model.EnrolInformation.Companion.ACCEPT_STATE_YES
import com.nobodysapps.septimanapp.model.storage.EnrolInformationStorage
import com.nobodysapps.septimanapp.model.storage.EnrolInformationStorage.Companion.ENROLLED_STATE_IN_PROGRESS
import com.nobodysapps.septimanapp.model.storage.EnrolInformationStorage.Companion.ENROLLED_STATE_NOT_ASK_AGAIN
import com.nobodysapps.septimanapp.model.storage.EnrolInformationStorage.Companion.ENROLLED_STATE_REMIND
import com.nobodysapps.septimanapp.model.storage.EventInfoStorage
import com.nobodysapps.septimanapp.model.storage.JsonConverter
import com.nobodysapps.septimanapp.model.storage.SeptimanaLocation
import com.nobodysapps.septimanapp.notifications.AlarmScheduler
import com.nobodysapps.septimanapp.notifications.NotificationHelper
import com.nobodysapps.septimanapp.viewModel.EnrolmentViewModel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito
import org.mockito.Mockito.times
import org.mockito.Mockito.verify
import org.robolectric.RobolectricTestRunner
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
class EnrolmentViewModelTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val originalLocale = Locale.getDefault()
    private lateinit var prefs: SharedPreferences
    private lateinit var informationStorage: EnrolInformationStorage
    private lateinit var eventInfoStorage: EventInfoStorage
    private lateinit var alarmScheduler: AlarmScheduler
    private lateinit var notificationHelper: NotificationHelper
    private lateinit var viewModel: EnrolmentViewModel

    @Before
    fun setup() {
        prefs = context.getSharedPreferences("enrol_vm_test", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        informationStorage = EnrolInformationStorage(prefs, JsonConverter())
        eventInfoStorage = EventInfoStorage(prefs, JsonConverter())
        alarmScheduler = Mockito.mock(AlarmScheduler::class.java)
        notificationHelper = Mockito.mock(NotificationHelper::class.java)
        viewModel = EnrolmentViewModel(
            informationStorage, eventInfoStorage, alarmScheduler, notificationHelper
        )
    }

    @After
    fun restoreLocale() = Locale.setDefault(originalLocale)

    /**
     * Mockito's any()/nullable() return null, which Kotlin's call-site null check rejects for
     * the non-null Calendar parameter — route them through Kotlin helpers to skip that check.
     */
    @Suppress("UNCHECKED_CAST")
    private fun <T> anyMatcher(type: Class<T>): T {
        Mockito.any(type)
        return null as T
    }

    private fun verifyScheduledAlarms(expectedTimes: Int) {
        verify(alarmScheduler, times(expectedTimes)).scheduleAlarm(
            anyMatcher(Calendar::class.java),
            Mockito.nullable(PendingIntent::class.java)
        )
    }

    private fun fillCompletely() {
        viewModel.onTextFieldChanged(EnrolmentViewModel.FIELD_NAME, "Mustermann")
        viewModel.onTextFieldChanged(EnrolmentViewModel.FIELD_FIRSTNAME, "Max")
        viewModel.onTextFieldChanged(EnrolmentViewModel.FIELD_STREET_ADDRESS, "Musterweg 1")
        viewModel.onTextFieldChanged(EnrolmentViewModel.FIELD_POSTAL, "12345")
        viewModel.onTextFieldChanged(EnrolmentViewModel.FIELD_CITY, "Musterstadt")
        viewModel.saveCountry(Country("DE", "Germany"))
        viewModel.onTextFieldChanged(EnrolmentViewModel.FIELD_PHONE, "+49 123")
        viewModel.onTextFieldChanged(EnrolmentViewModel.FIELD_MAIL, "max@example.org")
        viewModel.onTextFieldChanged(EnrolmentViewModel.FIELD_AGE, "30")
        viewModel.onTextFieldChanged(EnrolmentViewModel.FIELD_YEARS_LATIN, "3.5")
        viewModel.onTextFieldChanged(EnrolmentViewModel.FIELD_INSTRUMENT, "tuba")
        viewModel.saveRoomOccupancy(1)
        viewModel.saveRoomBathroom(1)
        viewModel.onTextFieldChanged(EnrolmentViewModel.FIELD_ROOM_REMARKS, "planta inferior")
        viewModel.saveImageConsent(ACCEPT_STATE_YES)
        viewModel.saveAddressConsent(ACCEPT_STATE_YES)
        viewModel.saveIsStudent(true)
    }

    @Test
    fun missingFieldsListsAllRequiredFieldsOnEmptyFormAndShrinksWhenFilled() {
        val empty = viewModel.loadEnrolInformation()
        assertEquals(
            EnrolInformation.RequiredField.values().toList(),
            empty.missingFields()
        )
        assertFalse(empty.isValid())

        fillCompletely()
        val filled = viewModel.loadEnrolInformation()
        assertTrue(filled.missingFields().isEmpty())
        assertTrue(filled.isValid())
    }

    @Test
    fun textFieldChangesArePersisted() {
        fillCompletely()
        val info = viewModel.loadEnrolInformation()
        assertEquals("Mustermann", info.name)
        assertEquals("planta inferior", info.roomRemarks)
        assertEquals(30, info.age)
        assertEquals(3.5f, info.yearsOfLatin)
    }

    @Test
    fun firstEditSchedulesContinueReminderAndAlternatesLikeBefore() {
        // Fresh form: state REMIND -> first edit goes to IN_PROGRESS and schedules.
        viewModel.onTextFieldChanged(EnrolmentViewModel.FIELD_NAME, "M")
        assertEquals(ENROLLED_STATE_IN_PROGRESS, informationStorage.loadEnrolState())
        verifyScheduledAlarms(1)

        // Second edit: state was IN_PROGRESS -> falls back to REMIND, no new alarm.
        viewModel.onTextFieldChanged(EnrolmentViewModel.FIELD_NAME, "Mu")
        assertEquals(ENROLLED_STATE_REMIND, informationStorage.loadEnrolState())
        verifyScheduledAlarms(1)

        // Third edit re-enters the scheduling branch -> reminder moves to "1 day after latest edit".
        viewModel.onTextFieldChanged(EnrolmentViewModel.FIELD_NAME, "Mus")
        verifyScheduledAlarms(2)
    }

    @Test
    fun notAskAgainNeverSchedulesAReminder() {
        informationStorage.saveEnrolState(ENROLLED_STATE_NOT_ASK_AGAIN)
        viewModel.onTextFieldChanged(EnrolmentViewModel.FIELD_NAME, "M")
        verifyScheduledAlarms(0)
    }

    @Test
    fun emptyInputDoesNotTouchTheStateMachine() {
        viewModel.onTextFieldChanged(EnrolmentViewModel.FIELD_NAME, "")
        assertEquals(ENROLLED_STATE_REMIND, informationStorage.loadEnrolState())
        verifyScheduledAlarms(0)
    }

    private fun dateRange(language: String, start: String, end: String): String {
        Locale.setDefault(Locale(language))
        eventInfoStorage.saveEventInfoFromJson(
            """{ "start": "$start", "end": "$end", "location": "braunfels" }"""
        )
        return viewModel.septimanaDateRange(context)!!
    }

    @Test
    fun septimanaDateRangeUsesLatinMonthNamesAndRepeatsOnlyWhatDiffers() {
        val expected = mapOf(
            ("2099-07-31T16:00" to "2099-08-07T14:00") to "31 Iulii – 7 Augusti 2099",
            ("2099-08-01T16:00" to "2099-08-08T14:00") to "1 – 8 Augusti 2099",
            ("2098-12-30T16:00" to "2099-01-06T14:00") to "30 Decembris 2098 – 6 Ianuarii 2099"
        )
        for ((dates, text) in expected) {
            assertEquals(text, dateRange("la", dates.first, dates.second).replace('\u00A0', ' '))
        }
    }

    @Test
    fun septimanaDateRangeShowsGermanDatesWithoutTimesInEveryLanguage() {
        val originalTimeZone = TimeZone.getDefault()
        try {
            // Already 1 August there when the event starts
            TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Auckland"))
            for (language in listOf("la", "de", "en", "fr")) {
                val range = dateRange(language, "2099-07-31T16:00", "2099-08-07T14:00")
                val numbers = Regex("\\d+").findAll(range).map { it.value }.toList()
                assertEquals("$language: $range", listOf("31", "7", "2099"), numbers)
            }
        } finally {
            TimeZone.setDefault(originalTimeZone)
        }
    }

    @Test
    fun septimanaDateRangeOnlyBreaksAfterTheDash() {
        for (language in listOf("la", "de", "en", "fr")) {
            val range = dateRange(language, "2099-07-31T16:00", "2099-08-07T14:00")
            val parts = range.split(' ', '\u2009')
            assertEquals("$language: $range", 2, parts.size)
            assertTrue("$language: $range", parts[0].endsWith("–"))
        }
    }

    @Test
    fun septimanaNameHasARomanNumberIfItIsKnown() {
        val dates = """"start": "2099-07-31T16:00", "end": "2099-08-07T14:00", "location": "gruenberg""""

        eventInfoStorage.saveEventInfoFromJson("""{ "number": 47, $dates }""")
        assertEquals("Septimana Latina XLVII", viewModel.septimanaName(context))

        // An event without a number must not keep the number of the one before
        eventInfoStorage.saveEventInfoFromJson("""{ $dates }""")
        assertEquals("Septimana Latina", viewModel.septimanaName(context))
    }

    @Test
    fun romanNumeralsAreWrittenSubtractively() {
        val expected = mapOf(1 to "I", 4 to "IV", 9 to "IX", 48 to "XLVIII", 49 to "XLIX", 50 to "L", 90 to "XC", 2027 to "MMXXVII")
        for ((number, numeral) in expected) assertEquals(numeral, romanNumeral(number))
    }

    @Test
    fun septimanaDateRangeIsAbsentForMissingOrPastEvents() {
        assertNull(viewModel.septimanaDateRange(context))
        eventInfoStorage.saveEventInfoFromJson(
            """{ "start": "2000-08-01T16:00", "end": "2000-08-08T14:00", "location": "braunfels" }"""
        )
        assertNull(viewModel.septimanaDateRange(context))
    }

    @Test
    fun buildsCompleteEnrolmentEmail() {
        fillCompletely()
        eventInfoStorage.saveEventInfoFromJson(
            """{ "start": "2099-08-01T16:00", "end": "2099-08-08T14:00", "location": "braunfels" }"""
        )

        val email = viewModel.buildEnrolmentEmail(context)

        assertEquals(context.getString(R.string.enrol_send_email_address), email.address)
        assertTrue(email.subject.contains("2099"))
        assertTrue(email.subject.contains("Mustermann"))
        for (expected in listOf(
            "Max", "Mustermann", "Musterweg 1", "12345", "Musterstadt", "Deutschland",
            "+49 123", "max@example.org", "tuba", "planta inferior", "Alter: 30"
        )) {
            assertTrue("body should contain '$expected'", email.body.contains(expected))
        }
    }

    @Test
    fun emailNamesTheHouseOfTheEventLocation() {
        fillCompletely()
        val lines = mapOf(
            SeptimanaLocation.AMOENEBURG to "Im Johanneshaus wohnen: Nein",
            SeptimanaLocation.BRAUNFELS to "Im Haus Höhenblick wohnen: Nein",
            SeptimanaLocation.GRUENBERG to "In der Bildungsstätte Gartenbau wohnen: Nein"
        )
        viewModel.saveStayInMainBuilding(false)
        for (location in SeptimanaLocation.values()) {
            eventInfoStorage.saveSeptimanaLocation(location)

            assertTrue("$location", lines.getValue(location) in viewModel.buildEnrolmentEmail(context).body.lines())
        }
    }

    @Test
    fun countryListIsSortedDistinctAndNonEmpty() {
        val countries = viewModel.countryList().map { it.name }
        assertTrue(countries.isNotEmpty())
        assertEquals(countries.sorted(), countries)
        assertEquals(countries.distinct().size, countries.size)
        assertTrue(countries.none { it.isBlank() })
    }

    @Test
    fun emailNamesTheCountryInGermanWhateverTheAppLanguage() {
        for (language in listOf("la", "de", "en", "fr")) {
            Locale.setDefault(Locale.forLanguageTag(language))
            // The code, and the names older versions stored.
            for (saved in listOf("AT", "Österreich", "Austria", "Autriche")) {
                informationStorage.saveCountry(saved)
                val lines = viewModel.buildEnrolmentEmail(context).body.lines()
                assertTrue("$saved ($language): $lines", "Österreich" in lines)
            }
        }
    }

    @Test
    fun emailKeepsACountryThatCannotBeRecognised() {
        informationStorage.saveCountry("Atlantis")
        assertTrue("Atlantis" in viewModel.buildEnrolmentEmail(context).body.lines())
    }
}
