package com.nobodysapps.septimanapp

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.alamkanak.weekview.WeekViewEvent
import com.nobodysapps.septimanapp.model.Horarium
import com.nobodysapps.septimanapp.view.HorariumView
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
class HorariumViewTest {

    @Test
    fun lastDayRemainsVisibleWhenEventsSpanNewYear() {
        val view = showEventsBetween(date(2026, Calendar.DECEMBER, 27), date(2027, Calendar.JANUARY, 6))

        assertEquals(date(2026, Calendar.DECEMBER, 27), view.minDate)
        assertEquals(date(2027, Calendar.JANUARY, 6), view.maxDate)
    }

    @Test
    fun lastDayRemainsVisibleForLongSpansInTheSameYear() {
        val view = showEventsBetween(date(2026, Calendar.JULY, 1), date(2026, Calendar.JULY, 10))

        assertEquals(date(2026, Calendar.JULY, 10), view.maxDate)
    }

    @Test
    fun shortSpansStillShowEightDaysAcrossNewYear() {
        val view = showEventsBetween(date(2026, Calendar.DECEMBER, 30), date(2026, Calendar.DECEMBER, 31))

        assertEquals(date(2027, Calendar.JANUARY, 6), view.maxDate)
    }

    private fun showEventsBetween(start: Calendar, end: Calendar): HorariumView {
        val context: Context = ApplicationProvider.getApplicationContext()
        return HorariumView(context).apply {
            setHorarium(Horarium(listOf(event(1, start), event(2, end))))
        }
    }

    private fun event(id: Long, day: Calendar): WeekViewEvent {
        val start = (day.clone() as Calendar).apply { set(Calendar.HOUR_OF_DAY, 9) }
        val end = (day.clone() as Calendar).apply { set(Calendar.HOUR_OF_DAY, 10) }
        return WeekViewEvent(id, "Event", "", start, end, false)
    }

    private fun date(year: Int, month: Int, day: Int): Calendar = Calendar.getInstance().apply {
        clear()
        set(year, month, day)
    }
}
