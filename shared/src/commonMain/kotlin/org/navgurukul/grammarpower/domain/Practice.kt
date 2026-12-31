package org.navgurukul.grammarpower.domain

import org.navgurukul.grammarpower.data.Course
import org.navgurukul.grammarpower.data.QRef
import org.navgurukul.grammarpower.data.Question
import org.navgurukul.grammarpower.data.Topic
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime
import kotlin.math.floor
import kotlin.random.Random
import kotlin.time.Clock
import kotlin.time.Instant

const val DAY_MS = 24 * 60 * 60 * 1000L

/** The time now, in milliseconds since 1970. */
fun nowMs(): Long = Clock.System.now().toEpochMilliseconds()

/**
 * How well a learner knows one question, Leitner style: a right answer moves it up a box and pushes its next
 * review further away (1, 2, 4, 8, 16, 32 days); a wrong answer sends it back to box 0, due at once.
 */
data class Card(val box: Int, val due: Long) {
    companion object {
        val INTERVAL_DAYS = listOf(0, 1, 2, 4, 8, 16, 32)
        const val TOP = 6
        /** A question this far up is "mastered". */
        const val MASTERED = 4
    }
}

/** Everything the app remembers about the learner. Kept on the phone only. */
data class Progress(
    /** Best first-try score per lesson, as a percentage. */
    val best: Map<String, Int> = emptyMap(),
    /** Lessons whose explanation has been opened. */
    val seen: Set<String> = emptySet(),
    /** Every question answered at least once, by [QRef.key]. */
    val cards: Map<String, Card> = emptyMap(),
    val streak: Int = 0,
    val lastDay: String? = null,
    val bestStreak: Int = 0,
    val answered: Int = 0,
    val correct: Int = 0,
    /** Rounds finished (lessons, daily practice, tests); also what the "Rate on Play" card waits for. */
    val sessions: Int = 0,
    /** Days practised, as yyyy-MM-dd, for the calendar. Last 60 kept. */
    val days: List<String> = emptyList(),
    /** Explanation language code (see Language); null until the learner chooses on the first screen. */
    val language: String? = null,
    /** The learner's level, 1 to 6; 0 until placed. */
    val level: Int = 0,
    /** The interest theme id most practice sentences come from; null until chosen. */
    val theme: String? = null,
    val tourSeen: Boolean = false,
    val reminderOn: Boolean = true,
    val reminderHour: Int = 19,
    /** Whether the learner has been asked for notification permission (Android 13+). */
    val notifAsked: Boolean = false,
    val autoSpeak: Boolean = true,
    val slowVoice: Boolean = false,
    /** Times the app was opened after onboarding, for the "Rate on Play" card (see [Growth.shouldAskRating]). */
    val opens: Int = 0,
    /** Tapped "Rate on Play" on the card: never ask again. */
    val rated: Boolean = false,
    /** Times they tapped "Not now" on the card. */
    val rateNotNow: Int = 0,
    /** Don't show the card again before this many [opens]. */
    val rateNextAt: Int = 0,
    /** The learner's own typical answer time by question format (ms), a running average. Stays on the phone. */
    val paceMs: Map<String, Int> = emptyMap(),
    /** Best mock-exam score per paper ([Paper.id]), as a percentage. */
    val examBest: Map<String, Int> = emptyMap(),
) {
    fun stars(topicId: String): Int = Practice.stars(best[topicId] ?: -1)
    fun passed(topicId: String): Boolean = (best[topicId] ?: -1) >= Practice.PASS
    val lessonsDone: Int get() = best.count { it.value >= Practice.PASS }
    val accuracy: Int get() = if (answered == 0) 0 else (correct * 100 / answered)
    /** Questions to fix: answered wrong last time. */
    val mistakes: List<String> get() = cards.filter { it.value.box == 0 }.keys.toList()
    val mastered: Int get() = cards.count { it.value.box >= Card.MASTERED }
    fun due(now: Long): List<String> = cards.filter { it.value.due <= now }.keys.toList()
    val onboarded: Boolean get() = language != null && level > 0
}

/** How a question is asked. The format climbs as the learner gets a question right more often. */
enum class Format { CHOOSE, BUILD, TYPE, SAY }

enum class Mode { TOPIC, DAILY, TEST, MISTAKES, PLACEMENT }

/** How strong a lesson is, from its best score and how well its questions are remembered. */
enum class Strength(val label: String) { NEW("New"), LEARNING("Learning"), STRONG("Strong"), MASTERED("Mastered") }

object Practice {
    /** Percentage that counts a lesson as done (one star). */
    const val PASS = 60
    const val DAILY_SIZE = 10
    const val TEST_SIZE = 20
    /** Questions in one lesson round. A lesson has many more; each round picks a fresh set. */
    const val LESSON_SIZE = 15
    /**
     * A learner's very first lesson round is short, so it gets finished: [FIRST_SIZE] questions, then the offer of
     * [MORE_SIZE] more (together a full [LESSON_SIZE]). In the first week only 14 of 39 who read a whole lesson finished
     * its 15-question round (store/funnel.md).
     */
    const val FIRST_SIZE = 5
    const val MORE_SIZE = 10
    /**
     * About this share of a round comes from the learner's theme (11 of 15 in a lesson round). The rest are everyday
     * questions that belong to no theme; questions from other themes only fill a round that would otherwise be short.
     */
    const val THEME_SHARE = 0.75
    /** The theme stored when the learner skips choosing one: every theme is mixed equally. */
    const val MIXED = "mixed"
    /** Level test: questions per level, and how many must be right to try the next level. */
    const val PLACE_PASS = 3

    fun stars(percent: Int): Int = when {
        percent >= 95 -> 3
        percent >= 80 -> 2
        percent >= PASS -> 1
        else -> 0
    }

    fun percent(correct: Int, total: Int): Int = if (total <= 0) 0 else (correct * 100 + total / 2) / total

    fun strength(t: Topic, p: Progress): Strength {
        val best = p.best[t.id] ?: return if (t.id in p.seen) Strength.LEARNING else Strength.NEW
        val boxes = t.questions.mapNotNull { p.cards[QRef(t.id, it.n).key]?.box }
        val avg = if (boxes.isEmpty()) 0.0 else boxes.average()
        return when {
            best >= 80 && avg >= Card.MASTERED -> Strength.MASTERED
            best >= PASS -> Strength.STRONG
            else -> Strength.LEARNING
        }
    }

    /** The lesson to suggest next: the first one not yet passed at the learner's level, then above it, then below. */
    fun nextTopic(course: Course, p: Progress): Topic? {
        val lv = p.level.coerceAtLeast(1)
        val order = course.topics.filter { it.level >= lv } + course.topics.filter { it.level < lv }
        return order.firstOrNull { !p.passed(it.id) } ?: course.topics.minByOrNull { p.best[it.id] ?: 0 }
    }

    /** How far through their level the learner is: lessons passed and lessons in it. */
    fun levelProgress(course: Course, p: Progress): Pair<Int, Int> {
        val inLevel = course.inLevel(p.level.coerceAtLeast(1))
        return inLevel.count { p.passed(it.id) } to inLevel.size
    }

    /**
     * One lesson round of [size] questions. Questions answered wrong last time come first, then ones never seen,
     * then ones due for review, then the rest; about [THEME_SHARE] of them from the learner's [theme]. The first
     * round goes from easy to hard; later rounds are shuffled.
     */
    fun topicQuestions(
        topic: Topic, p: Progress, firstTime: Boolean, now: Long, rnd: Random = Random.Default, size: Int = LESSON_SIZE,
        exclude: Set<QRef> = emptySet(),
    ): List<QRef> {
        fun rank(q: Question): Int {
            val card = p.cards[QRef(topic.id, q.n).key] ?: return 1
            return when { card.box == 0 -> 0; card.due <= now -> 2; else -> 3 }
        }
        val order = topic.questions.filter { QRef(topic.id, it.n) !in exclude }.shuffled(rnd).sortedBy(::rank) // shuffle first: same rank, random order
        val picked = blend(order, { tier(it, p.theme) }, size, rnd = null)
        val ordered = if (firstTime) picked.sortedBy { it.difficulty } else picked.shuffled(rnd)
        return ordered.map { QRef(topic.id, it.n) }
    }

    /** How close [q] is to the learner's [theme]: 0 their theme, 1 everyday (no theme), 2 another theme. */
    fun tier(q: Question?, theme: String?): Int = when {
        q == null -> 2
        theme == null || theme == MIXED -> 0 // no theme, or the learner chose to mix them all: everything is equal
        q.theme == theme -> 0
        q.theme.isBlank() -> 1
        else -> 2
    }

    /**
     * Takes [size] items from [items] (already in priority order): about [share] of them from tier 0 (the learner's
     * theme) when there are enough, the rest from tier 1 (everyday), and tier 2 (other themes) only to fill what is
     * still missing. The priority order is kept inside each tier. With [rnd] the result is shuffled; without, tier 0
     * comes first.
     */
    fun <T> blend(items: List<T>, tier: (T) -> Int, size: Int, share: Double = THEME_SHARE, rnd: Random? = Random.Default): List<T> {
        val byTier = items.groupBy(tier)
        val mine = byTier[0].orEmpty()
        val rest = byTier[1].orEmpty() + byTier[2].orEmpty()
        val wantMine = minOf(mine.size, maxOf(floor(size * share + 0.5).toInt(), size - rest.size))
        val out = mine.take(wantMine) + rest.take(size - wantMine)
        return if (rnd == null) out else out.shuffled(rnd)
    }

    /**
     * Today's practice: questions answered wrong last time first (up to half), then questions due for review
     * (the least known first), then questions from lessons already started. A learner who has started nothing
     * gets the next lesson's first questions.
     */
    fun daily(course: Course, p: Progress, now: Long, rnd: Random = Random.Default, size: Int = DAILY_SIZE): List<QRef> {
        fun ok(r: QRef) = course.question(r) != null
        val mistakes = p.mistakes.mapNotNull(QRef::parse).filter(::ok).shuffled(rnd).take(size / 2)
        val due = p.due(now).mapNotNull(QRef::parse).filter { ok(it) && it !in mistakes }
            .sortedBy { p.cards[it.key]?.box ?: 0 }
        val started = course.topics.filter { it.id in p.best || it.id in p.seen }
        val mine = { r: QRef -> tier(course.question(r), p.theme) }
        val fresh = (if (started.isEmpty()) listOfNotNull(nextTopic(course, p)) else started)
            .flatMap { t -> t.questions.map { QRef(t.id, it.n) } }
            .filter { it !in mistakes && it !in due && it.key !in p.cards }
            .shuffled(rnd)
        val old = course.topics.filter { it.id in p.best }.flatMap { t -> t.questions.map { QRef(t.id, it.n) } }.shuffled(rnd)
        val room = size - (mistakes.size + due.size).coerceAtMost(size)
        val rest = blend(fresh, mine, room, rnd = null).let { it + blend(old.filter { r -> r !in it }, mine, room - it.size, rnd = null) }
        return (mistakes + due + rest).distinct().take(size).shuffled(rnd)
    }

    /**
     * All of [items], reordered so that at each step a tier-0 one (the learner's theme) comes next with chance
     * [share]; otherwise the next everyday one, and other themes after all everyday ones.
     */
    fun <T> weave(items: List<T>, tier: (T) -> Int, rnd: Random, share: Double = THEME_SHARE): List<T> {
        val a = ArrayDeque(items.filter { tier(it) == 0 }); val b = ArrayDeque(items.filter { tier(it) != 0 }.sortedBy(tier))
        val out = ArrayList<T>(items.size)
        while (a.isNotEmpty() || b.isNotEmpty()) out += if (a.isNotEmpty() && (b.isEmpty() || rnd.nextDouble() < share)) a.removeFirst() else b.removeFirst()
        return out
    }

    /**
     * A mixed test across level [level] (or the whole course), spread over as many lessons as possible, mostly in
     * the learner's [theme].
     */
    fun test(course: Course, level: Int?, rnd: Random = Random.Default, size: Int = TEST_SIZE, theme: String? = null): List<QRef> {
        val topics = if (level == null) course.topics else course.inLevel(level)
        if (topics.isEmpty()) return emptyList()
        val perTopic = topics.associate { t ->
            val qs = t.questions.shuffled(rnd)
            t.id to weave(qs, { tier(it, theme) }, rnd).map { it.n }.toMutableList()
        }
        val out = mutableListOf<QRef>()
        val order = topics.shuffled(rnd)
        var i = 0
        while (out.size < size && perTopic.values.any { it.isNotEmpty() }) {
            val t = order[i % order.size]
            perTopic.getValue(t.id).removeFirstOrNull()?.let { out += QRef(t.id, it) }
            i++
        }
        return out.shuffled(rnd)
    }

    fun mistakesRound(course: Course, p: Progress, rnd: Random = Random.Default, size: Int = TEST_SIZE): List<QRef> =
        p.mistakes.mapNotNull(QRef::parse).filter { course.question(it) != null }.shuffled(rnd).take(size)

    /** The learner's record after one answer: the question's card moves up a box, or back to box 0. */
    fun answered(p: Progress, ref: QRef, right: Boolean, now: Long): Progress {
        val old = p.cards[ref.key]
        val box = if (right) minOf(Card.TOP, (old?.box ?: 0) + 1) else 0
        val due = now + Card.INTERVAL_DAYS[box] * DAY_MS
        return p.copy(
            answered = p.answered + 1,
            correct = p.correct + if (right) 1 else 0,
            cards = p.cards + (ref.key to Card(box, due)),
        )
    }

    /**
     * How to ask a question, given how well it is known. New and shaky questions are multiple choice; once a
     * sentence question is known it must be built from word tiles, then typed, then said aloud.
     */
    fun format(q: Question, card: Card?, mode: Mode, canSpeak: Boolean): Format {
        if (mode == Mode.PLACEMENT || mode == Mode.TEST) return Format.CHOOSE
        val sentence = q.sentence ?: return Format.CHOOSE
        val box = card?.box ?: 0
        val words = sentence.split(' ').size
        return when {
            box >= 4 && canSpeak && words <= 14 -> Format.SAY
            box >= 3 && q.q.contains("___") && q.correct.length <= 24 -> Format.TYPE
            box >= 2 && words in 3..12 -> Format.BUILD
            else -> Format.CHOOSE
        }
    }

    /** The word tiles for building [sentence]: its words, shuffled so the right order is never the first shown. */
    fun tiles(sentence: String, rnd: Random = Random.Default): List<String> {
        val words = sentence.split(' ').filter { it.isNotBlank() }
        if (words.size < 2) return words
        var s = words.shuffled(rnd)
        var tries = 0
        while (s == words && tries++ < 10) s = words.shuffled(rnd)
        return s
    }

    /** Lower-case words without punctuation, to compare a typed or spoken answer with the right one. */
    fun norm(s: String): String = s.lowercase().replace('’', '\'').replace(Regex("[^a-z0-9' ]"), " ").replace(Regex("\\s+"), " ").trim()

    fun typedRight(typed: String, q: Question): Boolean = norm(typed) == norm(q.correct)

    /**
     * A spoken answer counts if one of the recogniser's guesses has the [answer] words exactly, and the rest of
     * the sentence's words in order (one other word lost by the recogniser is forgiven).
     */
    fun saidRight(guesses: List<String>, sentence: String, answer: String): Boolean {
        val want = norm(sentence)
        val key = " ${norm(answer)} "
        return guesses.any { g ->
            val n = norm(g)
            n == want || n.contains(want) || (" $n ".contains(key) && closeEnough(n.split(' '), want.split(' ')))
        }
    }

    private fun closeEnough(got: List<String>, want: List<String>): Boolean {
        if (want.size < 4) return false
        // Longest common subsequence: the words said, in order, with one word lost by the recogniser forgiven.
        val dp = Array(got.size + 1) { IntArray(want.size + 1) }
        for (i in got.indices) for (j in want.indices) {
            dp[i + 1][j + 1] = if (got[i] == want[j]) dp[i][j] + 1 else maxOf(dp[i][j + 1], dp[i + 1][j])
        }
        return dp[got.size][want.size] >= want.size - 1 && got.size <= want.size + 2
    }

    /** Marks [today] as practised and moves the streak on. */
    fun practised(p: Progress, today: String, yesterday: String): Progress {
        if (p.lastDay == today) return p
        val streak = if (p.lastDay == yesterday) p.streak + 1 else 1
        return p.copy(
            streak = streak, lastDay = today, bestStreak = maxOf(p.bestStreak, streak),
            days = (p.days + today).distinct().takeLast(60),
        )
    }

    /** The streak as it stands today: it is broken if the learner missed yesterday. */
    fun liveStreak(p: Progress, today: String, yesterday: String): Int =
        if (p.lastDay == today || p.lastDay == yesterday) p.streak else 0

    /** How many questions the next round of a lesson has: [FIRST_SIZE] until the learner has finished any lesson round. */
    fun roundSize(p: Progress): Int = if (p.best.isEmpty()) FIRST_SIZE else LESSON_SIZE

    /** Whether finishing a lesson round for [topicId] is the learner's first ever: no lesson has a score yet. */
    fun isFirstLesson(p: Progress, topicId: String?): Boolean = topicId != null && p.best.isEmpty()

    fun finishedTopic(p: Progress, topicId: String, percent: Int): Progress =
        p.copy(best = p.best + (topicId to maxOf(percent, p.best[topicId] ?: 0)))

    /** Today's tip: one tip from the lessons, the same all day, a different one each day. */
    fun tipOfTheDay(course: Course, today: String): Pair<Topic, String>? {
        val tips = course.topics.flatMap { t -> t.tips.map { t to it.en } }
        if (tips.isEmpty()) return null
        return tips[today.hashCode().mod(tips.size)]
    }
}

/**
 * The adaptive level test. It starts at level 1 with a few short questions; getting enough right moves the
 * learner up to the next level's questions, and the first level they don't pass is where they start.
 */
class Placement(private val course: Course) {
    var level: Int = course.levelNumbers.firstOrNull() ?: 1
        private set
    private var right = 0
    private var asked = 0
    var finished: Boolean = false
        private set
    /** The level to start at, once [finished]. */
    var result: Int = 1
        private set
    var questions: List<QRef> = course.placementFor(level)
        private set
    val pos: Int get() = asked
    val current: QRef? get() = questions.getOrNull(asked)

    fun answer(rightAnswer: Boolean) {
        if (finished) return
        asked++
        if (rightAnswer) right++
        if (asked < questions.size) return
        val passed = right >= minOf(Practice.PLACE_PASS, questions.size)
        val next = course.levelNumbers.firstOrNull { it > level }
        if (passed && next != null) {
            level = next; right = 0; asked = 0; questions = course.placementFor(level)
        } else {
            finished = true
            result = if (passed) level else level
        }
    }
}

object Days {
    /** The day [ms] falls on in the device's time zone, as "yyyy-MM-dd". */
    fun key(ms: Long): String = date(ms).toString()

    private fun date(ms: Long) = Instant.fromEpochMilliseconds(ms).toLocalDateTime(TimeZone.currentSystemDefault()).date

    fun today(now: Long = nowMs()) = key(now)
    fun yesterday(now: Long = nowMs()): String = key(now - DAY_MS)

    /** The last [n] days, oldest first. */
    fun lastN(n: Int, now: Long = nowMs()): List<String> {
        val today = date(now)
        return (n - 1 downTo 0).map { back -> today.minus(back, DateTimeUnit.DAY).toString() }
    }
}

/**
 * One round of questions. In lesson practice and daily practice a question answered wrong comes back once at
 * the end, so the learner leaves having got it right; only first tries count toward the score.
 * [short]: the learner's first, short lesson round ([Practice.FIRST_SIZE]); its result offers [Practice.MORE_SIZE] more.
 */
class Round(val mode: Mode, val tag: String?, refs: List<QRef>, val short: Boolean = false) {
    val queue: MutableList<QRef> = refs.toMutableList()
    val total: Int = refs.size
    var pos: Int = 0
        private set
    var firstTryRight: Int = 0
        private set
    private val tried = mutableSetOf<String>()
    val missed = mutableListOf<QRef>()
    /** Each question's first answer in this round, in order: right or not. Feeds the strong / weak lessons report. */
    val results = LinkedHashMap<QRef, Boolean>()

    /** When the current question appeared on screen (ms), for timing the answer; 0 until shown. */
    var shownAt: Long = 0L
    /** First answers so far, and the ones that were timed (see [Pace]). */
    var firstAnswers: Int = 0
        private set
    val timed = mutableListOf<Pace.Timed>()
    /** The pace hint is offered at most once a round. */
    var hint: Pace.Hint? = null

    val current: QRef? get() = queue.getOrNull(pos)
    val done: Boolean get() = pos >= queue.size
    val progress: Float get() = if (queue.isEmpty()) 1f else pos.toFloat() / queue.size

    /** Records an answer to the current question. Returns whether this was its first try. */
    fun answer(right: Boolean): Boolean {
        val ref = current ?: return false
        val first = tried.add(ref.key)
        if (first) firstAnswers++
        if (first && right) firstTryRight++
        if (first) results[ref] = right
        if (first && !right) {
            missed += ref
            if (mode == Mode.TOPIC || mode == Mode.DAILY || mode == Mode.MISTAKES) queue += ref
        }
        return first
    }

    fun next() { if (!done) pos++ }

    val percent: Int get() = Practice.percent(firstTryRight, total)
}
