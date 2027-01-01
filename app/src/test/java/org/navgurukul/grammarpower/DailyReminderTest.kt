package org.navgurukul.grammarpower

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.content.Intent
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.navgurukul.grammarpower.data.ContentRepo
import org.navgurukul.grammarpower.domain.Progress
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** The daily alarm going off: it reads the lessons, so it must not hold the main thread, and tomorrow's alarm must be set whatever happens. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class DailyReminderTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val alarms = shadowOf(app.getSystemService(AlarmManager::class.java))
    private val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    @Volatile private var readOnMain: Boolean? = null

    @Before fun setUp() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        progressStore(app).save(Progress(language = "en", level = 1, theme = "sport", tourSeen = true, reminderOn = true, reminderHour = hour).also { assertTrue(it.onboarded) })
    }

    @After fun tearDown() = lessons(null)

    /** Puts [repo] in the place of the lessons the reminder reads. */
    private fun lessons(repo: ContentRepo?) = App::class.java.getDeclaredField("repo").run { isAccessible = true; set(App, repo) }

    private fun lessonsFrom(read: (String) -> String?) = lessons(ContentRepo(App.contentDir(app), bundled = {
        if (readOnMain == null) readOnMain = Looper.myLooper() == Looper.getMainLooper()
        read(it)
    }, indexUrl = ""))

    /** The alarm's own broadcast, delivered as Android does. */
    private fun fire() { app.sendBroadcast(Intent(app, ReminderReceiver::class.java).setAction(ReminderReceiver.FIRE)); shadowOf(Looper.getMainLooper()).idle() }

    private fun shown() = shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications.size

    private fun waitForReminder() {
        val end = System.currentTimeMillis() + 30_000
        while (shown() == 0) { assertTrue("no reminder after 30 seconds", System.currentTimeMillis() < end); shadowOf(Looper.getMainLooper()).idle(); Thread.sleep(5) }
    }

    private fun assertNextIsTomorrow() {
        val next = alarms.peekNextScheduledAlarm(); assertNotNull("no next alarm", next)
        val at = Calendar.getInstance().apply { timeInMillis = next!!.triggerAtMs }
        val tomorrow = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1) }
        assertEquals(tomorrow.get(Calendar.DAY_OF_YEAR), at.get(Calendar.DAY_OF_YEAR)); assertEquals(hour, at.get(Calendar.HOUR_OF_DAY))
    }

    @Test fun theLessonsAreReadOffTheMainThreadAndTheReminderShows() {
        lessonsFrom { App.bundled(app, it) }
        fire(); waitForReminder()
        assertEquals("read on the main thread", false, readOnMain)
        assertEquals(1, shown()); assertNextIsTomorrow()
    }

    @Test fun tomorrowsAlarmIsSetWhileTheLessonsAreStillLoading() {
        val go = CountDownLatch(1)
        // Gives up after 5 seconds, so that the old code, which waits on the main thread, fails here and does not hang.
        var waited = true
        lessonsFrom { if (waited) { waited = go.await(5, TimeUnit.SECONDS) }; App.bundled(app, it) }
        val before = System.currentTimeMillis(); fire(); val held = System.currentTimeMillis() - before
        assertTrue("the main thread was held for $held ms", held < 4_000)
        assertEquals(0, shown()); assertNextIsTomorrow()
        go.countDown(); waitForReminder()
    }

    @Test fun lessonsThatCannotBeReadStillLeaveAReminderAndTomorrowsAlarm() {
        lessonsFrom { error("the lessons are damaged") }
        fire(); waitForReminder(); assertNextIsTomorrow()
    }
}
