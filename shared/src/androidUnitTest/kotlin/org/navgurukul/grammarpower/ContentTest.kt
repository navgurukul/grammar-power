package org.navgurukul.grammarpower

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.navgurukul.grammarpower.data.ContentParser
import org.navgurukul.grammarpower.data.Course
import org.navgurukul.grammarpower.data.Csv
import org.navgurukul.grammarpower.data.Language
import org.navgurukul.grammarpower.data.Tabs
import org.navgurukul.grammarpower.data.Theme
import java.io.File

/** Checks the lessons that ship inside the app (the same tabs the Google Sheet publishes), in every language. */
class ContentTest {
    private val dir = listOf("../app/src/main/assets/content", "app/src/main/assets/content").map(::File).first { it.isDirectory }
    private fun read(name: String) = File(dir, name).takeIf { it.isFile }?.readText()
    private fun tabs(lang: Language) = Tabs(
        read("index.csv"), read("topics.csv")!!, read("lessons.csv")!!, read("questions.csv")!!, read("placement.csv"),
        bank = read("bank.csv"), recent = read("recent.csv"), themes = read("themes.csv"),
        tr = if (lang == Language.ENGLISH) null else read("tr_${lang.code}.csv"), trLanguage = lang,
    )
    private val problems = mutableListOf<String>()
    private val course = ContentParser.course(tabs(Language.ENGLISH), problems)
    private val byLang: Map<Language, Course> = Language.TRANSLATED.associateWith { ContentParser.course(tabs(it)) }
    private val themeIds = course.themes.map { it.id }.toSet()

    @Test fun everyRowIsUsable() {
        assertEquals(emptyList<String>(), problems)
        assertEquals(60, course.topics.size)
        assertTrue("${course.questionCount} questions", course.questionCount >= 4500)
        assertEquals(listOf(1, 2, 3, 4, 5, 6, 7, 8), course.levelNumbers)
        assertEquals(8, course.levels.size)
        assertEquals(13, course.themes.size)
        assertTrue(Theme.RECENT in themeIds)
    }

    @Test fun lessonsHaveEveryKindOfBlockAndAllLanguages() {
        val jargon = Regex("\\bV[1-3]\\b|\\bV-?ing\\b|Subject \\+")
        course.topics.forEach { t ->
            assertTrue(t.id, t.lesson.any { it.type == "rule" } && t.lesson.any { it.type == "example" } && t.lesson.any { it.type == "tip" })
            Language.TRANSLATED.forEach { l -> assertTrue("${t.id} title ${l.code}", t.titleIn(l) != null) }
            t.lesson.forEach { b ->
                assertTrue("${t.id} formula: ${b.en}", !jargon.containsMatchIn(b.en))
                Language.TRANSLATED.forEach { l -> assertTrue("${t.id} ${b.type} ${l.code}: ${b.en}", b.inLang(l) != null) }
            }
        }
    }

    @Test fun questionsAreWellFormedAndEveryWrongOptionIsExplained() {
        course.topics.forEach { t ->
            val ns = t.questions.map { it.n }
            assertEquals(t.id, ns.size, ns.toSet().size)
            if (t.level <= 4 && t.questions.any { it.theme.isBlank() }) assertTrue("${t.id}: originals 1-15 kept", ns.containsAll((1..15).toList()))
            var a = 0
            t.questions.forEach { q ->
                val where = "${t.id}#${q.n}"
                assertTrue(where, q.options.size in 3..4 || (q.options.size == 2 && q.q.contains("___")))
                assertEquals("$where duplicate options", q.options.size, q.options.map { it.trim().lowercase() }.toSet().size)
                assertTrue(where, q.q.split("___").size <= 2)
                assertTrue("$where why", q.why.isNotBlank())
                assertTrue("$where theme ${q.theme}", q.theme.isBlank() || q.theme in themeIds)
                q.options.indices.filter { it != q.answer }.forEach { i -> assertTrue("$where wrong ${'a' + i}", q.wrongFor(i) != null) }
                if (q.answer == 0) a++
            }
            assertTrue("${t.id}: answer A too often", a <= t.questions.size * 0.45)
        }
    }

    @Test fun everyExplanationIsInEveryLanguage() {
        val devanagari = Regex("[\\u0900-\\u097F]")
        val gujarati = Regex("[\\u0A80-\\u0AFF]")
        byLang.forEach { (lang, c) ->
            c.topics.forEach { t ->
                t.questions.forEach { q ->
                    val where = "${t.id}#${q.n} ${lang.code}"
                    val texts = listOfNotNull(q.whyIn(lang)) + q.options.indices.filter { it != q.answer }.mapNotNull { q.wrongIn(it, lang) }
                    assertEquals("$where: why and every wrong option", q.options.size, texts.size)
                    texts.forEach { s ->
                        when (lang) {
                            Language.HINGLISH -> assertTrue("$where ascii: $s", s.all { it.code < 0x2500 })
                            Language.HINDI, Language.MARATHI -> assertTrue("$where devanagari", devanagari.containsMatchIn(s))
                            Language.GUJARATI -> assertTrue("$where gujarati", gujarati.containsMatchIn(s))
                            else -> {}
                        }
                    }
                }
            }
        }
    }

    @Test fun everyThemeHasQuestionsInEveryLesson() {
        val evergreen = themeIds - Theme.RECENT
        course.topics.forEach { t ->
            evergreen.forEach { th -> assertTrue("${t.id} $th", t.questions.count { it.theme == th } >= 8) }
        }
    }

    @Test fun levelTestHasQuestionsForEveryLevel() {
        course.levelNumbers.forEach { n ->
            val refs = course.placementFor(n)
            assertTrue("level $n", refs.size >= 3)
            refs.forEach { assertTrue(it.key, course.question(it) != null && course.topic(it.topicId)?.level == n) }
        }
    }

    @Test fun olderAppsStillSeeTheirThirtyLessons() {
        // App 1.1 reads only these five tabs; new lessons have no questions there, so it skips them.
        val old = ContentParser.course(read("index.csv"), read("topics.csv")!!, read("lessons.csv")!!, read("questions.csv")!!, read("placement.csv"))
        assertEquals(30, old.topics.size)
        assertEquals(450, old.questionCount)
        assertTrue(old.topics.all { it.level in 1..4 })
    }

    @Test fun recentEventsAreDatedAndOldOnesAreDropped() {
        val c = ContentParser.course(tabs(Language.ENGLISH), recentSince = "2999-01-01")
        assertTrue(c.topics.flatMap { it.questions }.none { it.theme == Theme.RECENT })
    }

    @Test fun csvHandlesQuotesCommasAndLineBreaks() {
        val rows = Csv.parse("a,b\n\"x, y\",\"say \"\"hi\"\"\nthere\"\r\n")
        assertEquals(listOf(listOf("a", "b"), listOf("x, y", "say \"hi\"\nthere")), rows)
    }

    @Test fun hiddenRowsAndBrokenRowsAreSkipped() {
        val topics = "id,level,order,title,show\nok,1,1,OK,yes\nhid,1,2,Hidden,no\nBad Id,1,3,Bad,yes\n"
        val lessons = "topic,n,type,en\nok,1,rule,A rule\nhid,1,rule,x\nok,2,poem,bad type\n"
        val qs = "topic,n,question,option_a,option_b,option_c,answer,why\n" +
            (1..3).joinToString("") { "ok,$it,Q$it ___,a,b,c,B,because\n" } + "ok,4,Q4 ___,a,b,c,E,bad answer\nhid,1,Q ___,a,b,c,A,x\n"
        val p = mutableListOf<String>()
        val c = ContentParser.course(null, topics, lessons, qs, null, p)
        assertEquals(listOf("ok"), c.topics.map { it.id })
        assertEquals(3, c.topics[0].questions.size)
        assertEquals(1, c.topics[0].lesson.size)
        assertEquals(3, p.size) // bad id, bad lesson type, bad answer
    }

    @Test fun bankAndLanguageTabsJoinByTopicAndNumber() {
        val topics = "id,level,order,title\nok,1,1,OK\n"
        val lessons = "topic,n,type,en\nok,1,rule,A rule\n"
        val qs = "topic,n,question,option_a,option_b,answer,why,wrong_a,why_hi,wrong_a_hi\nok,1,Q1 ___,a,b,B,because,a is for I,क्योंकि,a I के लिए\n"
        val bank = "topic,n,theme,difficulty,question,option_a,option_b,option_c,answer,why,wrong_a,wrong_b\n" +
            "ok,16,cricket,1,Q16 ___,x,y,z,C,why16,x no,y no\nok,1,cricket,1,dup ___,x,y,z,A,dup,,\nok,17,kitchen,3,Q17 ___,x,y,z,A,why17,,y no\n"
        val tr = "topic,n,why,wrong_a,wrong_b\nok,16,क्यों16,x नहीं,y नहीं\n"
        val c = ContentParser.course(Tabs(null, topics, lessons, qs, bank = bank, tr = tr, trLanguage = Language.HINDI))
        val t = c.topics.single()
        assertEquals(listOf(1, 16, 17), t.questions.map { it.n }) // the questions tab wins for n=1
        val q1 = t.questions[0]
        assertEquals("a is for I", q1.wrongFor(0)); assertEquals(null, q1.wrongFor(1))
        assertEquals("a I के लिए", q1.wrongIn(0, Language.HINDI))
        val q16 = c.question(org.navgurukul.grammarpower.data.QRef("ok", 16))!!
        assertEquals("cricket", q16.theme); assertEquals(1, q16.difficulty)
        assertEquals("क्यों16", q16.whyIn(Language.HINDI)); assertEquals("y नहीं", q16.wrongIn(1, Language.HINDI))
        assertEquals(2, q16.optionMatching(" Z ", { it.trim().lowercase() }))
    }
}
