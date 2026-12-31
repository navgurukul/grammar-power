package org.navgurukul.grammarpower

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.navgurukul.grammarpower.data.ContentParser
import org.navgurukul.grammarpower.data.Course
import org.navgurukul.grammarpower.data.Tabs
import org.navgurukul.grammarpower.domain.LookUp
import java.io.File

/** Guards for the two Play vitals issues: a duplicate list key crash (1.2.7) and a slow Look up search (ANR, 1.2.3). */
class LookUpSafetyTest {
    private val course: Course by lazy {
        val dir = listOf("../app/src/main/assets/content", "app/src/main/assets/content").map(::File).first { it.isDirectory }
        fun read(name: String) = File(dir, name).takeIf { it.isFile }?.readText()
        ContentParser.course(Tabs(
            read("index.csv"), read("topics.csv")!!, read("lessons.csv")!!, read("questions.csv")!!, read("placement.csv"),
            bank = read("bank.csv"), recent = read("recent.csv"), themes = read("themes.csv"),
            verbs = read("verbs.csv"), words = read("words.csv"),
        ))
    }

    @Test fun repeatedSheetRowsAreDroppedSoListKeysStayUnique() {
        val twice = Course(
            course.topics + course.topics.first(), course.levels, course.placement, course.themes,
            course.verbs + course.verbs.first(), course.words + course.words.first(), course.examples,
        )
        assertEquals(course.topics.size, twice.topics.size)
        assertEquals(course.verbs.size, twice.verbs.size)
        assertEquals(course.words.size, twice.words.size)
        assertEquals(twice.verbs.size, twice.verbs.map { "v" + it.base + it.example.hashCode() }.distinct().size)
    }

    @Test fun normStillCleansText() {
        assertEquals("don't go", LookUp.norm("  Don’t,   GO! "))
        assertEquals("since for", LookUp.norm("since / for"))
    }

    @Test fun findMatchesTheSeparateSearches() {
        val f = LookUp.find(course, "since for")
        assertEquals(LookUp.rules(course, "since for"), f.rules)
        assertTrue(f.pairs.isNotEmpty() || f.rules.isNotEmpty())
        val empty = LookUp.find(course, "")
        assertTrue(empty.rules.isEmpty())
        assertEquals(course.verbs, empty.verbs)
    }

    @Test fun aSearchOverEveryLessonIsQuick() {
        LookUp.find(course, "warm up")
        val start = System.nanoTime()
        repeat(20) { LookUp.find(course, "have been going") }
        val perSearchMs = (System.nanoTime() - start) / 20 / 1_000_000
        assertTrue("search took $perSearchMs ms", perSearchMs < 200)
    }
}
