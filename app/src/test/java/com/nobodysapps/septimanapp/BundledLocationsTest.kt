package com.nobodysapps.septimanapp

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.nobodysapps.septimanapp.application.SeptimanappApplication
import com.nobodysapps.septimanapp.model.EventInfo
import com.nobodysapps.septimanapp.model.storage.EventInfoStorage
import com.nobodysapps.septimanapp.model.storage.JsonConverter
import com.nobodysapps.septimanapp.model.storage.LocationStorage
import com.nobodysapps.septimanapp.model.storage.SeptimanaLocation
import com.nobodysapps.septimanapp.utils.CalendarUtils
import com.nobodysapps.septimanapp.viewModel.MainViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/** Checks the event and location files that ship with the app. */
@RunWith(RobolectricTestRunner::class)
class BundledLocationsTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var eventInfoStorage: EventInfoStorage
    private lateinit var locationStorage: LocationStorage

    @Before
    fun setup() {
        val prefs = context.getSharedPreferences("bundled_locations_test", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        eventInfoStorage = EventInfoStorage(prefs, JsonConverter())
        locationStorage = LocationStorage(prefs, JsonConverter())
        for (location in SeptimanaLocation.values()) {
            locationStorage.saveLocations(readAsset("locations_${location.key}.json"), location)
        }
    }

    private fun readAsset(name: String) = context.assets.open(name).bufferedReader().use { it.readText() }

    /** Reads the file directly, as the storage returns no dates once the event is over. */
    @Test
    fun bundledEventHasAKnownLocationAndValidDates() {
        val json = readAsset(SeptimanappApplication.EVENT_INFO_ASSET)
        val event = JsonConverter().fromJson<EventInfo>(json, EventInfo::class.java)
        val format = SimpleDateFormat(EventInfoStorage.EVENT_DATE_FORMAT, Locale.US)

        assertNotNull(SeptimanaLocation.fromKeyOrNull(event.location!!))
        assertTrue(format.parse(event.start!!)!!.before(format.parse(event.end!!)))
    }

    @Test
    fun everyLocationHasExactlyOneMainPlaceInHesse() {
        for (location in SeptimanaLocation.values()) {
            val main = locationStorage.loadLocations(location)!!.single { it.isMain }

            assertTrue("latitude of $location", main.coordinates.latitude in 49.0..52.0)
            assertTrue("longitude of $location", main.coordinates.longitude in 7.0..11.0)
        }
    }

    @Test
    fun routeLinkGivesLatitudeBeforeLongitude() {
        eventInfoStorage.saveSeptimanaLocation(SeptimanaLocation.GRUENBERG)
        val viewModel =
            MainViewModel(eventInfoStorage, locationStorage, CalendarUtils(Calendar.getInstance()))

        assertEquals(
            "geo:50.5952034,8.9526877?q=Bildungsstätte Gartenbau",
            viewModel.septimanaLocationUri.toString()
        )
    }
}
