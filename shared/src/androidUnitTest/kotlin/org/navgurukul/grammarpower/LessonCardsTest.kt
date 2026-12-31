package org.navgurukul.grammarpower

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.navgurukul.grammarpower.data.Block
import org.navgurukul.grammarpower.data.ContentParser
import org.navgurukul.grammarpower.data.Language
import org.navgurukul.grammarpower.data.Tabs
import org.navgurukul.grammarpower.data.Topic
import java.io.File
import org.navgurukul.grammarpower.domain.LessonCard
import org.navgurukul.grammarpower.domain.LessonCards
import org.navgurukul.grammarpower.ui.splitPattern

class LessonCardsTest {
    private val en = "A pronoun is a short word we use so we don't repeat a noun: Arjun plays cricket. He plays every day. " +
        "Use he for a man or boy, she for a woman or girl, it for a thing or animal, and they for more than one. " +
        "Hindi uses woh for all of them, but English chooses."
    private val hi = "Pronoun एक छोटा शब्द है जो हम इसलिए लगाते हैं कि noun बार-बार न बोलना पड़े: Arjun plays cricket. He plays every day. " +
        "आदमी या लड़के के लिए he, औरत या लड़की के लिए she, चीज़ या जानवर के लिए it, और एक से ज़्यादा के लिए they. " +
        "हिंदी में सबके लिए 'वह' चलता है, पर English में चुनना पड़ता है।"

    @Test fun longRuleIsCutIntoBitesWithMatchingTranslation() {
        val bites = LessonCards.bites(en, hi)
        assertTrue(bites.size > 1)
        bites.forEach { (e, t) -> assertTrue(e.split(" ").size < LessonCards.BITE_WORDS + LessonCards.MIN_BITE_WORDS); assertTrue(t != null) }
        assertEquals(en, bites.joinToString(" ") { it.first })
        assertEquals(hi, bites.joinToString(" ") { it.second!! })
    }

    @Test fun shortExampleAtTheEndStaysWithItsRule() {
        val rule = "Use the present simple for things that happen again and again (habits, routines) and for things that " +
            "are always true (facts). I drink chai every morning. Water boils at 100 degrees."
        val bites = LessonCards.bites(rule, null)
        assertEquals(1, bites.size)
        assertEquals(rule, bites[0].first)
    }

    @Test fun shortFirstSentenceJoinsTheNextBite() {
        val long = (1..30).joinToString(" ") { "word" } + "."
        assertEquals(listOf(0..1), LessonCards.groups(listOf("Look here.", long)))
        assertEquals(listOf(0..0, 1..2), LessonCards.groups(listOf(long, long, "Done now.")))
    }

    @Test fun translationThatDoesNotLineUpKeepsRuleWhole() {
        val bites = LessonCards.bites(en, "एक ही वाक्य")
        assertEquals(listOf(en to "एक ही वाक्य"), bites)
    }

    @Test fun englishOnlyStillCuts() {
        val bites = LessonCards.bites(en, null)
        assertTrue(bites.size > 1)
        bites.forEach { assertNull(it.second) }
    }

    @Test fun everyLessonStartsWithIntroAndEndsWithPractice() {
        val dir = listOf("../app/src/main/assets/content", "app/src/main/assets/content").map(::File).first { it.isDirectory }
        fun read(name: String) = File(dir, name).takeIf { it.isFile }?.readText()
        val lang = Language.HINDI
        val course = ContentParser.course(Tabs(
            read("index.csv"), read("topics.csv")!!, read("lessons.csv")!!, read("questions.csv")!!, read("placement.csv"),
            bank = read("bank.csv"), recent = read("recent.csv"), themes = read("themes.csv"), tr = read("tr_hi.csv"), trLanguage = lang,
        ))
        var longest = 0
        course.topics.forEach { t ->
            val cards = LessonCards.build(t, lang, ::splitPattern)
            longest = maxOf(longest, cards.size)
            assertTrue(cards.first() is LessonCard.Intro)
            assertEquals(LessonCard.Done, cards.last())
            cards.filterIsInstance<LessonCard.Rule>().forEach { assertTrue("${t.id}: ${it.en}", it.en.isNotBlank()) }
            // A piece of a cut rule or tip is never a lone short sentence, such as an example on a card labelled "The rule".
            cards.filterIsInstance<LessonCard.Rule>().filter { it.of > 1 }.forEach {
                assertTrue("${t.id}: '${it.en}' alone on a rule card", it.en.split(" ").count { w -> w.isNotBlank() } >= LessonCards.MIN_BITE_WORDS)
            }
            cards.filterIsInstance<LessonCard.Tip>().filter { it.of > 1 }.forEach {
                assertTrue("${t.id}: '${it.en}' alone on a tip card", it.en.split(" ").count { w -> w.isNotBlank() } >= LessonCards.MIN_BITE_WORDS)
            }
        }
        println("longest deck: $longest cards")
    }

    @Test fun eachExampleComesRightAfterItsRule() {
        val t = Topic(
            "x", 1, 1, "X", emptyMap(), "", listOf(
                Block("rule", "Rule one.", n = 1), Block("rule", "Rule two.", n = 2), Block("pattern", "a + b → A b.", n = 3),
                Block("example", "For two.", n = 4, rule = 2), Block("example", "For one.", n = 5, rule = 1),
                Block("example", "Spare.", n = 6), Block("example", "Unknown rule.", n = 7, rule = 99), Block("tip", "Tip.", n = 8),
            ), emptyList(),
        )
        val shown = LessonCards.build(t, Language.ENGLISH, ::splitPattern).drop(1).dropLast(1).map {
            when (it) {
                is LessonCard.Rule -> it.en; is LessonCard.Example -> it.en; is LessonCard.Tip -> it.en
                is LessonCard.Pattern -> "pattern"; else -> "?"
            }
        }
        assertEquals(listOf("Rule one.", "For one.", "Rule two.", "For two.", "pattern", "Spare.", "Unknown rule.", "Tip."), shown)
    }

    /** With the app's content, every rule is followed by an example: the lesson's own, and every interest's. */
    @Test fun everyRuleInTheAppIsFollowedByAnExample() {
        val dir = listOf("../app/src/main/assets/content", "app/src/main/assets/content").map(::File).first { it.isDirectory }
        fun read(name: String) = File(dir, name).takeIf { it.isFile }?.readText()
        val course = ContentParser.course(Tabs(
            read("index.csv"), read("topics.csv")!!, read("lessons.csv")!!, read("questions.csv")!!, read("placement.csv"),
            themes = read("themes.csv"), examples = read("examples.csv"),
        ))
        val themes = listOf<String?>(null) + course.examples.keys.map { it.second }.distinct()
        val missing = mutableListOf<String>()
        course.topics.forEach { t ->
            themes.forEach { theme ->
                val cards = LessonCards.build(t.copy(lesson = course.lessonFor(t, theme)), Language.HINDI, ::splitPattern)
                cards.forEachIndexed { i, c ->
                    if (c is LessonCard.Rule && c.part == c.of && cards[i + 1] !is LessonCard.Example) missing += "${t.id}/${theme ?: "own"}: ${c.en.take(40)}"
                }
            }
        }
        assertTrue("${missing.size} rules without an example, e.g. ${missing.take(5)}", missing.isEmpty())
    }
}
