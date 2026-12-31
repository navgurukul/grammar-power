package org.navgurukul.grammarpower

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.navgurukul.grammarpower.data.Block
import org.navgurukul.grammarpower.data.Course
import org.navgurukul.grammarpower.data.Question
import org.navgurukul.grammarpower.data.Topic
import org.navgurukul.grammarpower.domain.Format
import org.navgurukul.grammarpower.domain.Pace
import org.navgurukul.grammarpower.domain.Progress

class PaceTest {
    private fun topic(id: String, order: Int, level: Int) = Topic(
        id, level, order, id, emptyMap(), "", listOf(Block("rule", "r")),
        (1..15).map { Question(it, "She ___ to school.", listOf("go", "goes"), 1, "why") },
    )
    private val course = Course(listOf(topic("a", 1, 1), topic("b", 2, 1), topic("c", 3, 2), topic("d", 4, 2)))
    private fun fast(n: Int) = List(n) { Pace.Timed(Format.CHOOSE, 3_000, true) }
    private fun slow(n: Int) = List(n) { Pace.Timed(Format.CHOOSE, 20_000, true) }

    @Test fun walkingAwayIsNotTimed() {
        assertNull(Pace.timed(Format.CHOOSE, startedAt = 1_000, now = 1_000 + Pace.MAX_MS + 1, right = true))
        assertNull(Pace.timed(Format.CHOOSE, startedAt = 0, now = 5_000, right = true))
        assertEquals(4_000L, Pace.timed(Format.CHOOSE, startedAt = 1_000, now = 5_000, right = true)?.ms)
    }

    @Test fun fastMeansTheMedianBeatsTheMarkForEachFormat() {
        assertTrue(Pace.isFast(fast(6)))
        assertFalse(Pace.isFast(slow(6)))
        // One slow answer doesn't undo five quick ones.
        assertTrue(Pace.isFast(fast(5) + slow(1)))
        // Building a sentence gets more time than tapping an option.
        assertTrue(Pace.isFast(List(6) { Pace.Timed(Format.BUILD, 12_000, true) }))
        assertFalse(Pace.isFast(emptyList()))
    }

    @Test fun quickAndRightSuggestsTheNextUnpassedLesson() {
        val p = Progress(level = 1, best = mapOf("b" to 90))
        val h = Pace.hint(course, p, "a", answered = 6, rightSoFar = 6, timed = fast(6))
        assertEquals("c", (h as Pace.Hint.MoveOn).topic.id)
    }

    @Test fun onlyAfterExactlySixAnswers() {
        val p = Progress(level = 1)
        assertNull(Pace.hint(course, p, "a", answered = 5, rightSoFar = 5, timed = fast(5)))
        assertNull(Pace.hint(course, p, "a", answered = 7, rightSoFar = 7, timed = fast(7)))
    }

    @Test fun quickButWrongOrRightButSlowGetsNoHint() {
        val p = Progress(level = 1)
        assertNull(Pace.hint(course, p, "a", answered = 6, rightSoFar = 4, timed = fast(6)))
        assertNull(Pace.hint(course, p, "a", answered = 6, rightSoFar = 6, timed = slow(6)))
    }

    @Test fun manyMistakesSuggestTheLevelBelow() {
        val h = Pace.hint(course, Progress(level = 2), "c", answered = 6, rightSoFar = 2, timed = slow(6))
        assertEquals(1, (h as Pace.Hint.EasierLevel).level)
        // Already at the lowest level, or already below this lesson's level: nothing to step down to.
        assertNull(Pace.hint(course, Progress(level = 1), "a", answered = 6, rightSoFar = 0, timed = slow(6)))
        assertNull(Pace.hint(course, Progress(level = 1), "c", answered = 6, rightSoFar = 1, timed = slow(6)))
    }

    @Test fun lastLessonHasNowhereToMoveOnTo() {
        val p = Progress(level = 2, best = mapOf("a" to 90, "b" to 90, "c" to 90))
        assertNull(Pace.hint(course, p, "d", answered = 6, rightSoFar = 6, timed = fast(6)))
    }

    @Test fun ownAverageMovesSlowly() {
        assertEquals(5_000, Pace.average(null, 5_000))
        assertEquals(6_000, Pace.average(5_000, 10_000))
    }
}
