package org.navgurukul.grammarpower

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.navgurukul.grammarpower.data.Block
import org.navgurukul.grammarpower.data.Course
import org.navgurukul.grammarpower.data.QRef
import org.navgurukul.grammarpower.data.Question
import org.navgurukul.grammarpower.data.Store
import org.navgurukul.grammarpower.data.Topic
import org.navgurukul.grammarpower.domain.Card
import org.navgurukul.grammarpower.domain.DAY_MS
import org.navgurukul.grammarpower.domain.Format
import org.navgurukul.grammarpower.domain.Growth
import org.navgurukul.grammarpower.domain.Mode
import org.navgurukul.grammarpower.domain.Placement
import org.navgurukul.grammarpower.domain.Practice
import org.navgurukul.grammarpower.domain.Progress
import org.navgurukul.grammarpower.domain.Round
import kotlin.random.Random

class PracticeTest {
    private fun topic(id: String, order: Int, level: Int = 1) = Topic(
        id, level, order, id, emptyMap(), "", listOf(Block("rule", "r"), Block("tip", "tip $id")),
        (1..15).map { Question(it, "She ___ to school every day.", listOf("go", "goes", "going"), 1, "why") },
    )
    private val course = Course(listOf(topic("a", 1), topic("b", 2), topic("c", 3, 2), topic("d", 4, 2)))
    private val now = 1_000 * DAY_MS

    @Test fun starsFollowThePercentages() {
        assertEquals(0, Practice.stars(59)); assertEquals(1, Practice.stars(60))
        assertEquals(2, Practice.stars(80)); assertEquals(3, Practice.stars(95)); assertEquals(0, Practice.stars(-1))
    }

    @Test fun nextTopicStartsAtTheLearnersLevel() {
        assertEquals("a", Practice.nextTopic(course, Progress(level = 1))?.id)
        assertEquals("c", Practice.nextTopic(course, Progress(level = 2))?.id)
        assertEquals("a", Practice.nextTopic(course, Progress(level = 2, best = mapOf("c" to 90, "d" to 70)))?.id)
        assertEquals("b", Practice.nextTopic(course, Progress(level = 1, best = mapOf("a" to 70)))?.id)
    }

    @Test fun wrongAnswersComeBackOnceAndOnlyFirstTriesScore() {
        val r = Round(Mode.TOPIC, "a", listOf(QRef("a", 1), QRef("a", 2)))
        assertTrue(r.answer(false)); r.next()
        r.answer(true); r.next()
        assertFalse(r.done)
        assertEquals(QRef("a", 1), r.current)
        assertFalse(r.answer(true)); r.next()
        assertTrue(r.done)
        assertEquals(50, r.percent)
        assertEquals(listOf(QRef("a", 1)), r.missed)
    }

    @Test fun testsDoNotRepeatMissedQuestions() {
        val r = Round(Mode.TEST, null, listOf(QRef("a", 1)))
        r.answer(false); r.next()
        assertTrue(r.done)
    }

    @Test fun cardsClimbBoxesAndFallBackToZero() {
        var p = Practice.answered(Progress(), QRef("a", 1), right = true, now = now)
        assertEquals(Card(1, now + DAY_MS), p.cards["a#1"])
        p = Practice.answered(p, QRef("a", 1), right = true, now = now)
        assertEquals(Card(2, now + 2 * DAY_MS), p.cards["a#1"])
        p = Practice.answered(p, QRef("a", 1), right = false, now = now)
        assertEquals(Card(0, now), p.cards["a#1"])
        assertEquals(listOf("a#1"), p.mistakes)
        assertEquals(3, p.answered); assertEquals(2, p.correct)
    }

    @Test fun dailyPutsMistakesThenDueReviewsFirst() {
        val p = Progress(
            level = 1, best = mapOf("a" to 80),
            cards = mapOf("a#2" to Card(0, now), "b#3" to Card(0, now), "a#5" to Card(3, now - 1), "a#6" to Card(4, now + 5 * DAY_MS), "gone#1" to Card(0, 0)),
        )
        val d = Practice.daily(course, p, now, Random(1))
        assertEquals(Practice.DAILY_SIZE, d.size)
        assertEquals(d.size, d.toSet().size)
        assertTrue(QRef("a", 2) in d && QRef("b", 3) in d && QRef("a", 5) in d)
        assertFalse(QRef("a", 6) in d)
        assertTrue(d.none { it.topicId == "gone" })
    }

    @Test fun dailyForANewLearnerUsesTheNextLesson() {
        assertTrue(Practice.daily(course, Progress(level = 2), now, Random(2)).all { it.topicId == "c" })
    }

    @Test fun testsSpreadOverTopics() {
        val t = Practice.test(course, null, Random(3))
        assertEquals(Practice.TEST_SIZE, t.size)
        assertEquals(t.size, t.toSet().size)
        assertEquals(setOf("a", "b", "c", "d"), t.map { it.topicId }.toSet())
        assertTrue(Practice.test(course, 2, Random(3)).all { it.topicId in setOf("c", "d") })
    }

    @Test fun formatClimbsWithTheBox() {
        val q = course.topics[0].questions[0]
        assertEquals("She goes to school every day.", q.sentence)
        assertEquals(Format.CHOOSE, Practice.format(q, null, Mode.TOPIC, true))
        assertEquals(Format.BUILD, Practice.format(q, Card(2, 0), Mode.DAILY, true))
        assertEquals(Format.TYPE, Practice.format(q, Card(3, 0), Mode.DAILY, true))
        assertEquals(Format.SAY, Practice.format(q, Card(5, 0), Mode.DAILY, true))
        assertEquals(Format.TYPE, Practice.format(q, Card(5, 0), Mode.DAILY, false))
        assertEquals(Format.CHOOSE, Practice.format(q, Card(5, 0), Mode.TEST, true))
        val noSentence = Question(1, "Which word is wrong? He go home.", listOf("He", "go", "home"), 1, "")
        assertEquals(Format.CHOOSE, Practice.format(noSentence, Card(5, 0), Mode.DAILY, true))
    }

    @Test fun typedAndSpokenAnswersAreCompared() {
        val q = course.topics[0].questions[0]
        assertTrue(Practice.typedRight("  Goes ", q))
        assertFalse(Practice.typedRight("go", q))
        assertTrue(Practice.saidRight(listOf("she go to school", "She goes to school every day"), q.sentence!!, q.correct))
        assertTrue(Practice.saidRight(listOf("she goes to school day"), q.sentence!!, q.correct)) // one word lost
        assertFalse(Practice.saidRight(listOf("she go to school every day"), q.sentence!!, q.correct))
        val tiles = Practice.tiles(q.sentence!!, Random(4))
        assertEquals(q.sentence!!.split(' ').sorted(), tiles.sorted())
        assertTrue(tiles != q.sentence!!.split(' '))
    }

    @Test fun placementMovesUpUntilALevelIsMissed() {
        val t = Placement(course)
        assertEquals(1, t.level)
        repeat(t.questions.size) { t.answer(true) }
        assertEquals(2, t.level)
        assertFalse(t.finished)
        repeat(t.questions.size) { t.answer(false) }
        assertTrue(t.finished)
        assertEquals(2, t.result)
        val easy = Placement(course)
        repeat(easy.questions.size) { easy.answer(false) }
        assertTrue(easy.finished); assertEquals(1, easy.result)
    }

    @Test fun streakCountsDaysInARow() {
        var p = Practice.practised(Progress(), "2026-01-01", "2025-12-31")
        p = Practice.practised(p, "2026-01-02", "2026-01-01")
        assertEquals(2, p.streak)
        p = Practice.practised(p, "2026-01-05", "2026-01-04")
        assertEquals(1, p.streak); assertEquals(2, p.bestStreak)
        assertEquals(0, Practice.liveStreak(p, "2026-01-07", "2026-01-06"))
    }

    private fun opened(n: Int, p: Progress = Progress()) = (1..n).fold(p) { a, _ -> Growth.opened(a) }

    @Test fun rateCardWaitsForOpensAndRounds() {
        assertFalse(Growth.shouldAskRating(opened(2, Progress(sessions = 2))))   // only 2 opens
        assertFalse(Growth.shouldAskRating(opened(5, Progress(sessions = 1))))   // only 1 round finished
        assertTrue(Growth.shouldAskRating(opened(3, Progress(sessions = 2))))
    }

    @Test fun rateCardStopsAfterRating() {
        assertFalse(Growth.shouldAskRating(Growth.rated(opened(10, Progress(sessions = 5)))))
    }

    @Test fun rateCardNotNowWaitsThenStopsAfterTwo() {
        val first = Growth.notNow(opened(3, Progress(sessions = 2)))
        assertFalse(Growth.shouldAskRating(opened(4, first)))
        val again = opened(5, first)
        assertTrue(Growth.shouldAskRating(again))
        assertFalse(Growth.shouldAskRating(opened(20, Growth.notNow(again))))
    }

    @Test fun twoOldReviewSheetAsksMeanNoCard() {
        val prefs = MapPrefs()
        prefs.edit().putInt("reviewAsks", 2).putInt("sessions", 40).putInt("opens", 30).commit()
        assertFalse(Growth.shouldAskRating(Store(prefs).load()))
        prefs.edit().putInt("reviewAsks", 1).commit()
        assertTrue(Growth.shouldAskRating(Store(prefs).load()))
    }

    @Test fun newBadgesAreFoundAndShareLinksArePlain() {
        val before = Growth.earned(Progress(), 4)
        val after = Progress(best = mapOf("a" to 100))
        assertEquals(listOf("First lesson"), Growth.newBadges(before, after, 4).map { it.title })
        val text = Growth.invite(3).text
        assertTrue(text.contains("Get it here: https://play.google.com/store/apps/details?id=org.navgurukul.grammarpower\n"))
        assertTrue(text.endsWith(Growth.HINDI_LINE))
        // Plain links only: no referrer or utm tags in anything a learner shares.
        listOf(text, Growth.result("Tenses", 80, 2, 3).text, Growth.streak(3, 2).text, Growth.tip("T", "x").text)
            .forEach { assertFalse(it.contains("referrer") || it.contains("utm_")) }
    }

    /** A big lesson: 15 everyday questions and 8 in each of three themes, with difficulty 1-3. */
    private val big = Topic(
        "big", 1, 1, "big", emptyMap(), "", listOf(Block("rule", "r")),
        (1..15).map { Question(it, "Q$it ___", listOf("a", "b"), 0, "w", difficulty = 1 + (it - 1) / 5) } +
            listOf("cricket", "kitchen", "tech").flatMapIndexed { i, th ->
                (1..8).map { k -> Question(16 + i * 8 + k, "T$th$k ___", listOf("a", "b"), 1, "w", theme = th, difficulty = 1 + k % 3) }
            },
    )

    @Test fun aLessonRoundIsFifteenMostlyFromTheTheme() {
        val p = Progress(theme = "cricket")
        val r = Practice.topicQuestions(big, p, firstTime = true, now = now, rnd = Random(5))
        assertEquals(Practice.LESSON_SIZE, r.size)
        assertEquals(r.size, r.toSet().size)
        val qs = r.map { ref -> big.questions.first { it.n == ref.n } }
        assertEquals(8, qs.count { it.theme == "cricket" }) // all 8 there are (75% of 15 would be 11)
        assertEquals(7, qs.count { it.theme.isBlank() }) // the rest are everyday questions, not other themes
        assertEquals(qs.map { it.difficulty }.sorted(), qs.map { it.difficulty }) // first time: easy to hard
    }

    @Test fun theFirstLessonRoundIsShortUntilOneIsFinished() {
        assertEquals(Practice.FIRST_SIZE, Practice.roundSize(Progress()))
        assertEquals(Practice.LESSON_SIZE, Practice.roundSize(Progress(best = mapOf("big" to 20)))) // even a failed round counts
        assertEquals(Practice.LESSON_SIZE, Practice.FIRST_SIZE + Practice.MORE_SIZE)
    }

    @Test fun aShortFirstRoundIsEasyAndPractiseMoreBringsOnlyNewQuestions() {
        val p = Progress(theme = "cricket")
        val first = Practice.topicQuestions(big, p, firstTime = true, now = now, rnd = Random(8), size = Practice.FIRST_SIZE)
        assertEquals(Practice.FIRST_SIZE, first.size)
        val qs = first.map { ref -> big.questions.first { it.n == ref.n } }
        assertEquals(qs.map { it.difficulty }.sorted(), qs.map { it.difficulty })
        val more = Practice.topicQuestions(big, p, firstTime = true, now = now, rnd = Random(9), size = Practice.MORE_SIZE, exclude = first.toSet())
        assertEquals(Practice.MORE_SIZE, more.size)
        assertTrue(more.none { it in first })
    }

    @Test fun excludingEveryQuestionLeavesNothing() {
        val all = big.questions.map { QRef(big.id, it.n) }.toSet()
        assertTrue(Practice.topicQuestions(big, Progress(), firstTime = true, now = now, exclude = all).isEmpty())
    }

    /** A lesson with 16 questions per theme, as after the 1.2.6 content. */
    private val bigger = big.copy(
        id = "bigger",
        questions = big.questions + listOf("cricket", "kitchen", "tech").flatMapIndexed { i, th ->
            (1..8).map { k -> Question(100 + i * 8 + k, "U$th$k ___", listOf("a", "b"), 1, "w", theme = th, difficulty = 1 + k % 3) }
        },
    )

    @Test fun withSixteenThemedElevenOfFifteenAreFromTheTheme() {
        val r = Practice.topicQuestions(bigger, Progress(theme = "cricket"), firstTime = false, now = now, rnd = Random(3))
        val qs = r.map { ref -> bigger.questions.first { it.n == ref.n } }
        assertEquals(11, qs.count { it.theme == "cricket" })
        assertEquals(4, qs.count { it.theme.isBlank() })
    }

    @Test fun otherThemesOnlyFillWhatIsMissing() {
        val small = big.copy(id = "small", questions = big.questions.filter { it.theme.isNotBlank() }) // no everyday ones
        val qs = Practice.topicQuestions(small, Progress(theme = "cricket"), firstTime = false, now = now, rnd = Random(4))
            .map { ref -> small.questions.first { it.n == ref.n } }
        assertEquals(15, qs.size)
        assertEquals(8, qs.count { it.theme == "cricket" })
    }

    @Test fun mixedMeansEveryThemeEqually() {
        val qs = Practice.topicQuestions(bigger, Progress(theme = Practice.MIXED), firstTime = false, now = now, rnd = Random(2))
            .map { ref -> bigger.questions.first { it.n == ref.n } }
        assertEquals(15, qs.size)
        assertTrue(qs.map { it.theme }.toSet().size >= 3)
    }

    @Test fun laterRoundsBringMistakesAndUnseenQuestionsFirst() {
        val seen = big.questions.filter { it.theme == "cricket" }.take(6).associate { "big#${it.n}" to Card(3, now + 5 * DAY_MS) }
        val p = Progress(theme = "cricket", best = mapOf("big" to 70), cards = seen + ("big#3" to Card(0, now)))
        val r = Practice.topicQuestions(big, p, firstTime = false, now = now, rnd = Random(6)).map { it.n }
        assertTrue(3 in r) // the mistake comes back
        val cricket = big.questions.filter { it.theme == "cricket" }.map { it.n }
        assertTrue(cricket.drop(6).all { it in r }) // the two unseen cricket questions
    }

    @Test fun withoutAThemeEveryQuestionCanCome() {
        val r = Practice.topicQuestions(big, Progress(), firstTime = false, now = now, rnd = Random(7))
        assertEquals(Practice.LESSON_SIZE, r.size)
    }

    @Test fun blendKeepsTheShareWhenItCan() {
        val items = (1..100).toList()
        val out = Practice.blend(items, { if (it <= 50) 0 else 1 }, 10, rnd = null)
        assertEquals(8, out.count { it <= 50 }) // 75% of 10, rounded
        assertEquals(10, Practice.blend(items, { if (it <= 2) 0 else 1 }, 10, rnd = null).size)
        val fill = Practice.blend(items, { if (it <= 2) 0 else if (it > 90) 1 else 2 }, 10, rnd = null)
        assertEquals(listOf(1, 2) + (91..98), fill) // everyday (tier 1) before other themes (tier 2)
        assertEquals(items.size, Practice.weave(items, { it % 2 }, Random(8)).toSet().size)
    }

    @Test fun testsLeanTowardTheTheme() {
        val c = Course(listOf(big, big.copy(id = "big2")))
        val t = Practice.test(c, null, Random(9), theme = "kitchen")
        val kitchen = t.count { ref -> c.question(ref)?.theme == "kitchen" }
        assertTrue("$kitchen of ${t.size}", kitchen >= t.size / 2)
    }

    @Test fun tipOfTheDayIsStableForADay() {
        assertEquals(Practice.tipOfTheDay(course, "2026-12-11"), Practice.tipOfTheDay(course, "2026-12-11"))
    }
}
