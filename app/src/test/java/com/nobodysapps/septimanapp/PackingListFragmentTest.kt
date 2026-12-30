package com.nobodysapps.septimanapp

import android.content.Context
import android.content.Intent
import android.os.Looper.getMainLooper
import androidx.core.content.edit
import androidx.preference.CheckBoxPreference
import androidx.preference.PreferenceManager
import androidx.test.core.app.ApplicationProvider
import com.google.android.material.navigation.NavigationView
import com.nobodysapps.septimanapp.activity.MainActivity
import com.nobodysapps.septimanapp.activity.SettingsActivity.SettingsFragment.Companion.KEY_PREF_LANGUAGE
import com.nobodysapps.septimanapp.fragments.EnrolmentFragment
import com.nobodysapps.septimanapp.fragments.HorariumFragment
import com.nobodysapps.septimanapp.fragments.PackingListFragment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContextImpl
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
class PackingListFragmentTest {
    private val context get() = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun ordinaryLaunchRestoresTheListAndBackReturnsToTheTimetable() {
        checkRecreation(fromReminder = false)
    }

    @Test
    fun reminderLaunchRestoresTheListAndBackReturnsToEnrolment() {
        checkRecreation(fromReminder = true)
    }

    private fun checkRecreation(fromReminder: Boolean) {
        val intent = Intent(context, MainActivity::class.java)
        if (fromReminder) {
            // NotificationHelper launches a fresh task for each enrolment reminder.
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            intent.putExtra(MainActivity.FRAGMENT_TO_LOAD_KEY, EnrolmentFragment::class.java)
        }
        val controller = Robolectric.buildActivity(MainActivity::class.java, intent).setup()
        val start = if (fromReminder) EnrolmentFragment::class.java else HorariumFragment::class.java
        val startItem = if (fromReminder) R.id.nav_enrol else R.id.nav_horarium
        controller.get().assertScreen(start, startItem)
        controller.get().openPackingList().item("packing_water").performClick()

        controller.recreate()
        val restored = controller.get()
        restored.assertScreen(PackingListFragment::class.java, R.id.nav_packing_list)
        assertTrue((restored.screen() as PackingListFragment).item("packing_water").isChecked)
        restored.onBackPressedDispatcher.onBackPressed()
        restored.assertScreen(start, startItem)
        controller.pause().stop().destroy()

        if (fromReminder) {
            val next = Robolectric.buildActivity(MainActivity::class.java, Intent(intent)).setup()
            next.get().assertScreen(EnrolmentFragment::class.java, R.id.nav_enrol)
            next.pause().stop().destroy()
        }
    }

    @Test
    @Config(qualifiers = "fr")
    fun checkedAndUncheckedStatesSurviveReloadingPreferencesFromDisk() {
        val key = "packing_water"
        val initial = Robolectric.buildActivity(MainActivity::class.java).setup()
        val list = initial.get().openPackingList()
        assertFalse(list.item(key).isChecked)
        list.item("packing_dictionary").performClick()
        list.item(key).performClick()
        initial.pause().stop().destroy()

        for (checked in listOf(true, false)) {
            // An empty commit waits for the checkbox's pending apply() without setting the key.
            val preferences = PreferenceManager.getDefaultSharedPreferences(context)
            assertTrue(preferences.edit().commit())
            ShadowContextImpl.reset() // Drop Robolectric's SharedPreferences cache.
            val reloaded = PreferenceManager.getDefaultSharedPreferences(context)
            assertNotSame(preferences, reloaded)
            assertEquals(checked, reloaded.getBoolean(key, !checked))

            val reopened = Robolectric.buildActivity(MainActivity::class.java).setup()
            val restored = reopened.get().openPackingList()
            val water = restored.item(key)
            assertEquals("Gourde", water.title)
            assertEquals(checked, water.isChecked)
            assertTrue(restored.item("packing_dictionary").isChecked)
            assertFalse(restored.item("packing_shoes").isChecked)
            if (checked) water.performClick()
            reopened.pause().stop().destroy()
        }
    }

    @Test
    fun eachItemPersistsIndependentlyAcrossAllFourLanguages() {
        val keys = listOf(
            "packing_documents", "packing_stationery", "packing_dictionary", "packing_clothes",
            "packing_shoes", "packing_toiletries", "packing_water", "packing_phone"
        )
        val originalLocale = Locale.getDefault()
        try {
            withPackingList("en") {
                assertEquals("Latin dictionary", item("packing_dictionary").title)
                keys.forEachIndexed { index, key ->
                    assertFalse(item(key).isChecked)
                    if (index % 2 == 0) item(key).performClick()
                }
            }
            withPackingList("la") {
                assertEquals("Lexicon Latinum", item("packing_dictionary").title)
                keys.forEachIndexed { index, key ->
                    assertEquals(key, index % 2 == 0, item(key).isChecked)
                    item(key).performClick()
                }
            }
            withPackingList("fr") {
                assertEquals("Dictionnaire de latin", item("packing_dictionary").title)
                keys.forEachIndexed { index, key ->
                    assertEquals(key, index % 2 != 0, item(key).isChecked)
                    if (item(key).isChecked) item(key).performClick()
                }
            }
            withPackingList("de") {
                assertEquals("Lateinwörterbuch", item("packing_dictionary").title)
                keys.forEach { assertFalse(it, item(it).isChecked) }
            }
        } finally {
            Locale.setDefault(originalLocale)
        }
    }

    private fun withPackingList(language: String, check: PackingListFragment.() -> Unit) {
        PreferenceManager.getDefaultSharedPreferences(context).edit { putString(KEY_PREF_LANGUAGE, language) }
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        controller.get().openPackingList().check()
        controller.pause().stop().destroy()
    }

    private fun PackingListFragment.item(key: String) = requireNotNull(findPreference<CheckBoxPreference>(key))

    private fun MainActivity.screen() = supportFragmentManager.findFragmentById(R.id.fragment_layout)

    private fun MainActivity.assertScreen(expected: Class<*>, drawerItem: Int) {
        shadowOf(getMainLooper()).idle()
        assertEquals(expected, screen()?.javaClass)
        assertEquals(drawerItem, findViewById<NavigationView>(R.id.nav_view).checkedItem?.itemId)
    }

    private fun MainActivity.openPackingList(): PackingListFragment {
        shadowOf(getMainLooper()).idle()
        val drawer = findViewById<NavigationView>(R.id.nav_view)
        assertTrue(drawer.menu.performIdentifierAction(R.id.nav_packing_list, 0))
        assertScreen(PackingListFragment::class.java, R.id.nav_packing_list)
        return screen() as PackingListFragment
    }
}
