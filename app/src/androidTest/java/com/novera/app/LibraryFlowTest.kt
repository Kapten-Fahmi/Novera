package com.novera.app

import android.widget.Button
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.scrollTo
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom
import androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.novera.app.data.Flags
import com.novera.app.ui.main.MainActivity
import org.hamcrest.Matchers.allOf
import org.hamcrest.Matchers.containsString
import org.hamcrest.Matchers.not
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Regresi crash layar utama & Library (lihat ENGINEERING_HANDOFF.md bagian 3C).
 * Dijalankan di emulator: workflow manual "Android instrumented tests" atau `./gradlew connectedDebugAndroidTest`.
 * Loading demo memakai Handler.postDelayed 700 ms, jadi tes menunggu singkat (settle) — sederhana dan eksplisit.
 */
@RunWith(AndroidJUnit4::class)
class LibraryFlowTest {

    @Before
    fun resetFlags() {
        Flags.freshMode = false
        Flags.failLoad = false
        Flags.offline = false
    }

    @After
    fun cleanup() {
        Flags.freshMode = false
        Flags.failLoad = false
        Flags.offline = false
    }

    private fun settle() {
        Thread.sleep(1300)
    }

    private fun openLibrary() {
        onView(withId(R.id.nav_library)).perform(click())
        settle()
    }

    @Test
    fun home_recentSeriesListRenders() {
        ActivityScenario.launch(MainActivity::class.java).use {
            settle()
            onView(withId(R.id.rvRecent)).perform(scrollTo())
            onView(withId(R.id.rvRecent)).check(matches(isDisplayed()))
        }
    }

    @Test
    fun library_survivesFilterGridListSortAndTabSwitch() {
        ActivityScenario.launch(MainActivity::class.java).use {
            openLibrary()
            onView(withId(R.id.rvLibrary)).check(matches(isDisplayed()))

            for (genre in listOf("Fantasi", "Sci-Fi", "Semua")) {
                onView(allOf(isDescendantOfA(withId(R.id.chips)), withText(genre))).perform(click())
                onView(withId(R.id.rvLibrary)).check(matches(isDisplayed()))
            }

            repeat(3) {
                onView(withId(R.id.segList)).perform(click())
                onView(withId(R.id.rvLibrary)).check(matches(isDisplayed()))
                onView(withId(R.id.segGrid)).perform(click())
                onView(withId(R.id.rvLibrary)).check(matches(isDisplayed()))
            }

            for (label in listOf("Terakhir diperbarui", "Judul", "Tanggal dibuat", "Terakhir dibuka")) {
                onView(withId(R.id.btnSort)).perform(click())
                onView(withText(containsString(label))).perform(click())
                onView(withId(R.id.rvLibrary)).check(matches(isDisplayed()))
            }

            onView(withId(R.id.nav_home)).perform(click())
            openLibrary()
            onView(withId(R.id.rvLibrary)).check(matches(isDisplayed()))
        }
    }

    @Test
    fun library_errorStateThenRetryRecovers() {
        Flags.failLoad = true
        ActivityScenario.launch(MainActivity::class.java).use {
            openLibrary()
            onView(withId(R.id.libStateContainer)).check(matches(isDisplayed()))
            onView(withId(R.id.rvLibrary)).check(matches(not(isDisplayed())))
            onView(allOf(isDescendantOfA(withId(R.id.libStateContainer)), isAssignableFrom(Button::class.java))).perform(click())
            settle()
            onView(withId(R.id.rvLibrary)).check(matches(isDisplayed()))
        }
    }

    @Test
    fun library_emptyStateWhenNoSeries() {
        Flags.freshMode = true
        ActivityScenario.launch(MainActivity::class.java).use {
            openLibrary()
            onView(withId(R.id.libStateContainer)).check(matches(isDisplayed()))
            onView(withId(R.id.rvLibrary)).check(matches(not(isDisplayed())))
        }
    }
}
