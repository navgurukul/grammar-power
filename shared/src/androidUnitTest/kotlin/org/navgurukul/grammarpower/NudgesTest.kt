package org.navgurukul.grammarpower

import org.junit.Assert.*
import org.junit.Test
import org.navgurukul.grammarpower.domain.NudgeFacts
import org.navgurukul.grammarpower.domain.Nudges

/** The daily reminder messages: enough of them, every one shown before any repeats, placeholders always filled. */
class NudgesTest {
    private val full = NudgeFacts(streak = 6, mistakes = 4, nextLesson = "Present Perfect", lessonsDone = 12)
    private val newcomer = NudgeFacts(streak = 0, mistakes = 0, nextLesson = null, lessonsDone = 0)
    private val known = setOf("{streak}", "{mistakes}", "{lesson}", "{done}")

    @Test fun poolIsAtLeast140Unique() {
        assertTrue(Nudges.pool.size >= 140)
        assertEquals(Nudges.pool.size, Nudges.pool.map { it.title + "|" + it.body }.toSet().size)
        assertEquals(Nudges.pool.size, Nudges.pool.map { it.title }.toSet().size)
    }

    @Test fun placeholdersAreKnown() {
        for (m in Nudges.pool) {
            val t = m.title + m.body
            for (ph in Regex("\\{[^}]*\\}").findAll(t).map { it.value }) assertTrue(t, ph in known)
            assertEquals(t, t.count { it == '{' }, t.count { it == '}' })
        }
    }

    @Test fun eachRoundShowsEveryMessageOnce() {
        val n = Nudges.pool.size
        var pos = 0
        val seen = (1..n).map { val (m, next) = Nudges.pick(pos, full); pos = next; m.title }
        assertEquals(n, seen.toSet().size)
    }

    @Test fun noRepeatAcrossManyRoundsBackToBack() {
        var pos = 0; var last = ""
        repeat(Nudges.pool.size * 5) {
            val (m, next) = Nudges.pick(pos, full); pos = next
            assertNotEquals(last, m.title); last = m.title
        }
    }

    @Test fun roundsComeInDifferentOrders() {
        assertFalse(Nudges.order(0).contentEquals(Nudges.order(1)))
        assertTrue(Nudges.order(3).contentEquals(Nudges.order(3)))
    }

    @Test fun placeholdersAreAlwaysFilled() {
        for (f in listOf(full, newcomer, NudgeFacts(2, 1, "Articles", 3), NudgeFacts(1, 0, " ", 2))) {
            var pos = 0
            repeat(Nudges.pool.size * 2) {
                val (m, next) = Nudges.pick(pos, f); pos = next
                assertFalse(m.title + m.body, ('{' in m.title + m.body))
            }
        }
    }

    @Test fun missingFactsAreSkipped() {
        val factFree = Nudges.pool.filter { '{' !in it.title + it.body }.toSet()
        var pos = 0
        val seen = (1..factFree.size).map { val (m, next) = Nudges.pick(pos, newcomer); pos = next; m }
        assertTrue(seen.all { it in factFree })
        assertEquals(factFree.size, seen.toSet().size)
    }

    @Test fun newcomersNeverHearAboutStreaksMistakesOrLessonsDone() {
        var pos = 0
        repeat(Nudges.pool.size) {
            val (m, next) = Nudges.pick(pos, newcomer); pos = next
            val t = (m.title + m.body).lowercase()
            assertFalse(t, "day streak" in t || "0 question" in t || "0 lessons" in t)
        }
    }

    @Test fun oneMistakeIsSingular() {
        var pos = 0
        repeat(Nudges.pool.size) {
            val (m, next) = Nudges.pick(pos, NudgeFacts(0, 1, null, 0)); pos = next
            assertFalse(m.body, "1 questions" in m.body)
        }
    }

    @Test fun messagesStayShort() {
        for (m in Nudges.pool) {
            assertTrue(m.title, m.title.length <= 40)
            assertTrue(m.body, m.body.length <= 110)
        }
    }
}
