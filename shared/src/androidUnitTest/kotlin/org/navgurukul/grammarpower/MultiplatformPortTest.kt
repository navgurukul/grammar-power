package org.navgurukul.grammarpower

import org.junit.Assert.assertEquals
import org.junit.Test
import org.navgurukul.grammarpower.data.Store
import org.navgurukul.grammarpower.domain.Card
import org.navgurukul.grammarpower.domain.Days
import org.navgurukul.grammarpower.domain.JavaRandom
import org.navgurukul.grammarpower.domain.Progress
import org.navgurukul.grammarpower.ui.twoPlaces
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/** The pure-Kotlin replacements made for the shared module behave exactly like the Java code they replaced. */
class MultiplatformPortTest {
    @Test fun progressRoundTripsWithTheSameKeys() {
        val p = Progress(
            best = mapOf("articles" to 80), seen = setOf("articles", "tenses"), cards = mapOf("articles#3" to Card(2, 1234L)),
            streak = 4, lastDay = "2026-12-11", bestStreak = 9, answered = 50, correct = 40, sessions = 7,
            days = listOf("2026-12-10", "2026-12-11"), language = "hi", level = 2, theme = "cricket", tourSeen = true,
            reminderOn = false, reminderHour = 8, notifAsked = true, autoSpeak = false, slowVoice = true,
            opens = 6, rated = true, rateNotNow = 1, rateNextAt = 9, paceMs = mapOf("CHOOSE" to 4200), examBest = mapOf("quick" to 75),
        )
        val prefs = MapPrefs()
        Store(prefs).save(p)
        assertEquals(p, Store(prefs).load())
        // The encodings learners' phones already hold.
        assertEquals(setOf("articles#3=2:1234"), prefs.map["cards"])
        assertEquals(setOf("articles=80"), prefs.map["best"])
        assertEquals("2026-12-10,2026-12-11", prefs.map["days"])
        assertEquals(setOf("CHOOSE=4200"), prefs.map["paceMs"])
        assertEquals(
            setOf("best", "seen", "cards", "streak", "lastDay", "bestStreak", "answered", "correct", "sessions", "days", "language",
                "level", "theme", "tourSeen", "reminderOn", "reminderHour", "notifAsked", "autoSpeak", "slowVoice", "opens",
                "rated", "rateNotNow", "rateNextAt", "paceMs", "examBest"),
            prefs.map.keys,
        )
        Store(prefs).reset()
        assertEquals(Progress(), Store(prefs).load())
    }

    @Test fun reminderOrderMatchesJavaRandom() {
        for (seed in listOf(17L, 7936L, 7919L * 41 + 17, -5L)) {
            val mine = JavaRandom(seed)
            val java = java.util.Random(seed)
            for (bound in listOf(1, 2, 7, 16, 100, 151, 1 shl 20, Int.MAX_VALUE)) repeat(50) {
                assertEquals(java.nextInt(bound), mine.nextInt(bound))
            }
        }
    }

    @Test fun dayKeysMatchCalendar() {
        val saved = TimeZone.getDefault()
        try {
            for (zone in listOf("Asia/Kolkata", "America/New_York", "UTC", "Pacific/Kiritimati")) {
                TimeZone.setDefault(TimeZone.getTimeZone(zone))
                var ms = 1_700_000_000_000L
                repeat(200) {
                    val c = Calendar.getInstance().apply { timeInMillis = ms }
                    val want = "%04d-%02d-%02d".format(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
                    assertEquals(want, Days.key(ms))
                    ms += 3 * 60 * 60 * 1000L + 17_000L
                }
                val days = Days.lastN(40, ms)
                assertEquals(40, days.size)
                assertEquals(Days.key(ms), days.last())
                assertEquals((39 downTo 0).map { back ->
                    Days.key(Calendar.getInstance().apply { timeInMillis = ms; add(Calendar.DAY_OF_YEAR, -back) }.timeInMillis)
                }, days)
            }
        } finally {
            TimeZone.setDefault(saved)
        }
    }

    @Test fun marksMatchStringFormat() {
        for (q in -40..400) {
            val m = q / 4.0
            assertEquals(String.format(Locale.US, "%.2f", m), twoPlaces(m))
        }
    }
}
