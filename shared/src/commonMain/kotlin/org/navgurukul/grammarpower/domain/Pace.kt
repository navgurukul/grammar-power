package org.navgurukul.grammarpower.domain

import org.navgurukul.grammarpower.data.Course
import org.navgurukul.grammarpower.data.Topic

/**
 * How quickly a learner answers compared with other learners, and the one hint that can follow in a lesson.
 *
 * Every first answer is timed and sent to Google Analytics as the "answer_time" event (format, ms, right, level).
 * The numbers below are copied in by hand from those events every 1-2 months; store/pace.md has the steps.
 * Until enough real answers exist they are careful estimates.
 */
object Pace {
    /** When the numbers below were last taken from Analytics ("estimate" before the first update). */
    const val BENCHMARKS_FROM = "estimate"

    /**
     * Seconds to a right first answer that only about 15% of learners beat, by question format.
     * Answering faster than this means "faster than ~85% of people".
     */
    val FAST_SECONDS: Map<Format, Double> = mapOf(
        Format.CHOOSE to 6.0,
        Format.BUILD to 14.0,
        Format.TYPE to 16.0,
        Format.SAY to 8.0,
    )

    /** Longer than this, the learner probably put the phone down: not timed, not sent. */
    const val MAX_MS = 120_000L

    /** The hint comes once, after this many first answers in a lesson (of 15). */
    const val CHECK_AFTER = 6

    /** "Move on": at least this many of the first [CHECK_AFTER] right, at a fast pace. */
    const val FAST_MIN_RIGHT = 5

    /** "Try an easier level": this many or fewer of the first [CHECK_AFTER] right. */
    const val STRUGGLE_MAX_RIGHT = 2

    data class Timed(val format: Format, val ms: Long, val right: Boolean)

    sealed interface Hint {
        /** Quick and right: suggest skipping ahead to [topic]. */
        data class MoveOn(val topic: Topic) : Hint
        /** Many mistakes: suggest dropping to [level]. */
        data class EasierLevel(val level: Int) : Hint
    }

    /** The hint was offered and the learner chose to keep going; nothing more this round. */
    object Dismissed : Hint

    /** How long a first answer took, or null when it shouldn't count (too long, or the clock is odd). */
    fun timed(format: Format, startedAt: Long, now: Long, right: Boolean): Timed? {
        val ms = now - startedAt
        return if (startedAt <= 0 || ms <= 0 || ms > MAX_MS) null else Timed(format, ms, right)
    }

    /**
     * True when the learner's typical answer is quicker than the "fast" mark for its format.
     * Uses the median, so one lucky tap or one slow question doesn't decide it.
     */
    fun isFast(answers: List<Timed>): Boolean {
        val ratios = answers.mapNotNull { a -> FAST_SECONDS[a.format]?.let { a.ms / 1000.0 / it } }.sorted()
        if (ratios.isEmpty()) return false
        val mid = ratios.size / 2
        val median = if (ratios.size % 2 == 1) ratios[mid] else (ratios[mid - 1] + ratios[mid]) / 2
        return median <= 1.0
    }

    /**
     * The hint for a lesson after [CHECK_AFTER] first answers, or null.
     * [answered] is how many first answers the round has (timed or not); [timed] the ones that were timed.
     */
    fun hint(course: Course, p: Progress, topicId: String, answered: Int, rightSoFar: Int, timed: List<Timed>): Hint? {
        if (answered != CHECK_AFTER) return null
        val topic = course.topic(topicId) ?: return null
        if (rightSoFar >= FAST_MIN_RIGHT && timed.size >= CHECK_AFTER - 1 && isFast(timed)) {
            return nextAfter(course, p, topic)?.let { Hint.MoveOn(it) }
        }
        if (rightSoFar <= STRUGGLE_MAX_RIGHT) {
            val levels = course.levelNumbers
            val below = levels.getOrNull(levels.indexOf(topic.level) - 1) ?: return null
            // Only worth saying when it really is a step down for this learner.
            if (below < p.level) return Hint.EasierLevel(below)
        }
        return null
    }

    /** The next lesson in course order that the learner hasn't passed yet. */
    fun nextAfter(course: Course, p: Progress, topic: Topic): Topic? {
        val i = course.topics.indexOfFirst { it.id == topic.id }
        return course.topics.drop(i + 1).firstOrNull { !p.passed(it.id) }
    }

    /** The learner's own typical time per format, a running average kept on the phone (ms). */
    fun average(old: Int?, ms: Long): Int = if (old == null || old <= 0) ms.toInt() else ((old * 4 + ms) / 5).toInt()
}
