package org.navgurukul.grammarpower

import org.junit.Assert.*
import org.junit.Test
import org.navgurukul.grammarpower.domain.AppLinks
import org.navgurukul.grammarpower.domain.CrossApps
import java.io.File

/** What Grammar Power hands Ella and Word Power, and the links Word Power opens it with. */
class CrossAppsTest {
    private val assets = listOf("../app/src/main/assets/content", "app/src/main/assets/content").map(::File).first { it.isDirectory }
    private fun column(file: String, name: String): List<String> {
        val lines = File(assets, file).readLines()
        val i = lines.first().split(',').indexOf(name)
        return lines.drop(1).map { it.substringBefore(',') }.filter { it.isNotBlank() }.also { assertTrue(i == 0) }
    }
    private val lessonIds = column("topics.csv", "id").toSet()
    private val themeIds = column("themes.csv", "id").toSet()

    @Test fun everyLessonHasWordsEllaTakes() {
        lessonIds.forEach { id ->
            val words = CrossApps.ellaWordsFor(id)
            assertTrue(id, words.isNotEmpty())
            assertEquals(id, CrossApps.ellaWords.getValue(id).size, words.size) // none dropped by Ella's checks
        }
        CrossApps.ellaWords.keys.forEach { assertTrue("unknown lesson $it", it in lessonIds) }
        assertTrue(CrossApps.ellaWordsFor("nope").isEmpty())
        assertTrue(CrossApps.ellaWordsFor(null).isEmpty())
    }

    @Test fun wordPowerTopicsAreReal() {
        CrossApps.wordTopic.forEach { (lesson, group) ->
            assertTrue("unknown lesson $lesson", lesson in lessonIds)
            assertTrue("unknown Word Power topic $group", group in CrossApps.wordPowerTopics)
        }
        themeIds.forEach { assertTrue("theme $it has no Word Power topic", CrossApps.themeTopic[it] in CrossApps.wordPowerTopics) }
    }

    @Test fun ellaLink() {
        assertEquals(
            "ellatutor://practice/lesson?w=went&w=didn%27t%20go&src=grammarpower&lesson=Past%20Simple&lang=hi",
            CrossApps.ellaUri(listOf("went", "didn't go"), "Past Simple", "hi"),
        )
        // English is Ella's default; a title Ella wouldn't take is left out
        assertEquals("ellatutor://practice/lesson?w=a&src=grammarpower", CrossApps.ellaUri(listOf("a"), "Bad<title>", "en"))
        assertTrue(CrossApps.ellaUri(listOf("a"), "Riya's Bag: 's and of", null).endsWith("&lesson=Riya%27s%20Bag%3A%20%27s%20and%20of"))
    }

    @Test fun wordPowerLink() = assertEquals("wordpower://topic/food?src=grammarpower", CrossApps.wordPowerUri("food"))

    @Test fun linksFromWordPower() {
        assertEquals("past-simple", AppLinks.lesson("grammarpower://lesson/past-simple?src=wordpower"))
        assertEquals("modals", AppLinks.lesson("grammarpower://lesson/modals"))
        assertNull(AppLinks.lesson("grammarpower://lesson/Past Simple"))
        assertNull(AppLinks.lesson("grammarpower://topic/modals"))
        assertNull(AppLinks.lesson("https://example.com/lesson/modals"))
        assertNull(AppLinks.lesson(null))
        assertEquals("wordpower", AppLinks.source("grammarpower://lesson/modals?src=wordpower"))
        assertEquals("other", AppLinks.source("grammarpower://lesson/modals"))
    }
}
