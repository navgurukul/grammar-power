package org.navgurukul.grammarpower

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Proxy
import java.util.concurrent.atomic.AtomicInteger

/** Settings > Daily reminder > "Send a test": it reads the lessons, so it must not run on the main thread (issue 37). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class TestReminderTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val calls = AtomicInteger()
    @Volatile private var onMain: Boolean? = null

    /** The app's real host, noting which thread the reminder is made on. */
    private fun host(): Host {
        val real = AndroidHost(app)
        return Proxy.newProxyInstance(Host::class.java.classLoader, arrayOf(Host::class.java)) { _, m, args ->
            if (m.name == "sendTestReminder") { calls.incrementAndGet(); onMain = Looper.myLooper() == Looper.getMainLooper() }
            try { m.invoke(real, *(args ?: emptyArray())) } catch (e: InvocationTargetException) { throw e.targetException }
        } as Host
    }

    private fun waitFor(done: () -> Boolean) {
        val end = System.currentTimeMillis() + 30_000
        while (!done()) { assertTrue("no answer after 30 seconds", System.currentTimeMillis() < end); shadowOf(Looper.getMainLooper()).idle(); Thread.sleep(5) }
    }

    private fun shown() = shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications.size

    @Test fun itIsMadeOffTheMainThreadAndASecondTapWaits() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val vm = AppViewModel(host())
        val answers = mutableListOf<Boolean>()
        vm.testReminder { assertEquals(Looper.getMainLooper(), Looper.myLooper()); answers += it }
        assertTrue(vm.sendingTest)
        vm.testReminder { answers += it }
        waitFor { answers.isNotEmpty() }
        assertEquals(false, onMain)
        assertEquals(listOf(true), answers)
        assertEquals(1, calls.get())
        assertEquals(1, shown())
        assertFalse(vm.sendingTest)
    }

    @Test fun withNotificationsOffItSaysSo() {
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val vm = AppViewModel(host())
        var answer: Boolean? = null
        vm.testReminder { answer = it }
        waitFor { answer != null }
        assertEquals(false, answer)
        assertEquals(0, shown())
        assertFalse(vm.sendingTest)
    }
}
