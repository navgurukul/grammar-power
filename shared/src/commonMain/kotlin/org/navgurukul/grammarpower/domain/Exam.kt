package org.navgurukul.grammarpower.domain

import org.navgurukul.grammarpower.data.Course
import org.navgurukul.grammarpower.data.QRef
import org.navgurukul.grammarpower.data.Question
import org.navgurukul.grammarpower.data.Topic
import kotlin.random.Random

/** How one lesson went in a round or an exam: [right] of [total] questions right first time. */
data class TopicScore(val topic: Topic, val right: Int, val total: Int) {
    val percent: Int get() = Practice.percent(right, total)
    val weak: Boolean get() = percent < Practice.PASS
}

/** The strong / weak lessons report shown after a mixed round or an exam. */
object Report {
    /** Scores per lesson, weakest first (then the lesson with more questions in it, so the clearest signal leads). */
    fun byTopic(course: Course, results: Map<QRef, Boolean>): List<TopicScore> =
        results.entries.groupBy { it.key.topicId }.mapNotNull { (id, rs) ->
            course.topic(id)?.let { TopicScore(it, rs.count { r -> r.value }, rs.size) }
        }.sortedWith(compareBy<TopicScore> { it.percent }.thenByDescending { it.total }.thenBy { it.topic.order })

    /**
     * Lessons to work on, from everything answered so far: lessons with questions answered wrong last time
     * (most first), then started lessons whose best score is under the pass mark.
     */
    fun toWorkOn(course: Course, p: Progress, max: Int = 3): List<Pair<Topic, Int>> {
        val wrong = p.mistakes.mapNotNull(QRef::parse).groupingBy { it.topicId }.eachCount()
        val fromMistakes = wrong.entries.sortedByDescending { it.value }.mapNotNull { (id, n) -> course.topic(id)?.let { it to n } }
        val lowBest = course.topics.filter { t -> (p.best[t.id] ?: 100) < Practice.PASS && t.id !in wrong }.map { it to 0 }
        return (fromMistakes + lowBest).take(max)
    }
}

/** A timed mock exam paper. Questions come from lessons up to a level that suits the learner. */
enum class Paper(val id: String, val title: String, val emoji: String, val size: Int, val minutes: Int, val blurb: String) {
    QUICK("quick", "Quick mock test", "⏱️", 20, 12, "20 questions in 12 minutes"),
    COMPETITIVE("competitive", "SSC and bank exam style", "🏛️", 30, 20, "30 questions in 20 minutes: spot the error, fill in the blank, choose the correct sentence"),
    FULL("full", "Full mock test", "📝", 50, 35, "50 questions in 35 minutes, from every lesson you can reach");

    val millis: Long get() = minutes * 60_000L

    companion object {
        fun of(id: String?): Paper? = entries.firstOrNull { it.id == id }
    }
}

/** One part of the competitive paper, by how its questions are written (see [Question.kind]). */
enum class Section(val title: String, val kind: String) {
    ERRORS("Spot the error", "Find the mistake"),
    BLANKS("Fill in the blanks", "Fill in the blank"),
    SENTENCES("Sentence improvement", "Choose the correct sentence"),
}

/**
 * A mock exam being taken. No feedback until the end: the learner picks an answer for each question (and can
 * change it or skip), the clock runs, and the paper is marked when they finish or time runs out.
 */
class Exam(
    val paper: Paper, val refs: List<QRef>, val startedAt: Long, val upToLevel: Int,
    /** The section of each question in [refs] (see [Exams.sections]); empty for papers without sections. */
    val sections: List<Section?> = emptyList(),
) {
    /** The picked option for each question, by its place in [refs]. */
    val picks = mutableMapOf<Int, Int>()
    var pos: Int = 0
    var finishedAt: Long = 0L
    val done: Boolean get() = finishedAt > 0L
    val endsAt: Long get() = startedAt + paper.millis
    fun left(now: Long): Long = (endsAt - now).coerceAtLeast(0L)
    val answeredCount: Int get() = picks.size
}

/** An exam's marks. Competitive exams take off a quarter mark for each wrong answer; skipped ones cost nothing. */
data class ExamScore(val right: Int, val wrong: Int, val skipped: Int) {
    val total: Int get() = right + wrong + skipped
    val percent: Int get() = Practice.percent(right, total)
    /** Marks with negative marking: right minus a quarter for each wrong answer. */
    val marks: Double get() = right - wrong * Exams.NEGATIVE
}

object Exams {
    const val NEGATIVE = 0.25

    /** The highest level a paper draws on: one above the learner's level, at least level 4, and only levels that exist. */
    fun upToLevel(course: Course, level: Int): Int {
        val top = course.levelNumbers.maxOrNull() ?: 1
        return maxOf(level + 1, 4).coerceAtMost(top)
    }

    /**
     * The paper's questions: spread over as many lessons as possible, each lesson at most once until all have had
     * a turn, harder questions preferred. The competitive paper is three sections of equal size, in order.
     */
    fun questions(course: Course, paper: Paper, level: Int, rnd: Random = Random.Default): List<QRef> {
        val top = upToLevel(course, level)
        val topics = course.topics.filter { it.level <= top }
        if (topics.isEmpty()) return emptyList()
        return if (paper == Paper.COMPETITIVE) {
            // Equal sections in order. A section the lessons can't fill leaves its places to the sections after it.
            val out = mutableListOf<QRef>()
            Section.entries.forEachIndexed { k, s ->
                out += spread(topics, (paper.size - out.size) / (Section.entries.size - k), rnd) { it.kind == s.kind }
            }
            out
        } else spread(topics, paper.size, rnd) { true }.shuffled(rnd)
    }

    private fun spread(topics: List<Topic>, size: Int, rnd: Random, ok: (Question) -> Boolean): List<QRef> {
        val pools = topics.associate { t ->
            // Hard and medium first: an exam should stretch. Recent-events questions (1001+) are left out.
            t.id to t.questions.filter { ok(it) && it.n < 1000 }.shuffled(rnd).sortedByDescending { it.difficulty }.map { it.n }.toMutableList()
        }.filterValues { it.isNotEmpty() }
        val order = pools.keys.shuffled(rnd)
        if (order.isEmpty()) return emptyList()
        val out = mutableListOf<QRef>()
        var i = 0
        while (out.size < size && pools.values.any { it.isNotEmpty() }) {
            val id = order[i % order.size]
            pools.getValue(id).removeFirstOrNull()?.let { out += QRef(id, it) }
            i++
        }
        return out
    }

    /**
     * Which section each question of a competitive paper belongs to, by how the question is written ([Question.kind]);
     * empty for other papers. Sections can be shorter than a third of the paper, so never work it out from the place.
     */
    fun sections(course: Course, paper: Paper, refs: List<QRef>): List<Section?> =
        if (paper != Paper.COMPETITIVE) emptyList()
        else refs.map { r -> course.question(r)?.kind.let { k -> Section.entries.firstOrNull { it.kind == k } } }

    /** Which section question [i] of the competitive paper belongs to; null for other papers. */
    fun section(exam: Exam, i: Int): Section? = exam.sections.getOrNull(i)

    fun score(course: Course, exam: Exam): ExamScore {
        var right = 0; var wrong = 0; var skipped = 0
        exam.refs.forEachIndexed { i, r ->
            val pick = exam.picks[i]
            val q = course.question(r)
            when {
                pick == null || q == null -> skipped++
                pick == q.answer -> right++
                else -> wrong++
            }
        }
        return ExamScore(right, wrong, skipped)
    }

    /** First answers for the report: answered questions only (a skipped one says nothing about the lesson). */
    fun results(course: Course, exam: Exam): Map<QRef, Boolean> = buildMap {
        exam.refs.forEachIndexed { i, r ->
            val pick = exam.picks[i] ?: return@forEachIndexed
            val q = course.question(r) ?: return@forEachIndexed
            put(r, pick == q.answer)
        }
    }
}
