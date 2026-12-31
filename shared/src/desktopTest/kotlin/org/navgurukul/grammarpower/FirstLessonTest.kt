package org.navgurukul.grammarpower

import org.navgurukul.grammarpower.domain.Progress
import org.navgurukul.grammarpower.domain.Practice
import org.junit.Test
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

/** The once-per-learner "first lesson finished" event that Ads imports as a conversion. */
class FirstLessonTest {
    @Test fun theFirstLessonRoundCounts() = assertTrue(Practice.isFirstLesson(Progress(), "nouns"))

    @Test fun aRoundOfAnyScoreMeansTheNextIsNotTheFirst() {
        val after = Practice.finishedTopic(Progress(), "nouns", 20)
        assertFalse(Practice.isFirstLesson(after, "nouns"))
        assertFalse(Practice.isFirstLesson(after, "articles"))
    }

    @Test fun aRoundWithoutALessonIsNotOne() = assertFalse(Practice.isFirstLesson(Progress(), null))
}
