package org.navgurukul.grammarpower

import org.navgurukul.grammarpower.data.Block
import org.navgurukul.grammarpower.data.ContentParser
import org.navgurukul.grammarpower.data.Course
import org.navgurukul.grammarpower.data.Language
import org.navgurukul.grammarpower.data.Topic
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

class ThemedExamplesTest {
    private val lesson = listOf(
        Block("rule", "Use he for a man.", n = 1),
        Block("pattern", "he / she + plays → She plays chess.", mapOf(Language.HINDI to "he या she, फिर plays: She plays chess."), n = 2),
        Block("example", "Arjun is my brother.", n = 3),
        Block("example", "My sister lives in Pune.", n = 4),
        Block("tip", "Don't say 'he don't'.", n = 5),
    )
    private val topic = Topic("t", 1, 1, "T", emptyMap(), "", lesson, emptyList())

    private val csv = """
        topic,theme,kind,ref,en,hinglish,hi,mr,gu
        t,cricket,example,,Virat hit a six.,Virat ne chhakka maara.,विराट ने छक्का मारा।,विराटने षटकार मारला.,વિરાટે છગ્ગો માર્યો.
        t,cricket,example,,She bowls fast.,Woh tez bowling karti hai.,वह तेज़ गेंद डालती है।,ती वेगाने गोलंदाजी करते.,એ ઝડપી બોલિંગ કરે છે.
        t,cricket,pattern,2,He plays cricket every evening.,,,,
        t,kitchen,example,,Only one.,Bas ek.,बस एक।,फक्त एक.,ફક્ત એક.
    """.trimIndent()

    private val course = Course(listOf(topic), examples = ContentParser.examples(csv))

    @Test fun themedExamplesReplaceTheLessonsOwn() {
        val b = course.lessonFor(topic, "cricket")
        assertEquals(listOf("Virat hit a six.", "She bowls fast."), b.filter { it.type == "example" }.map { it.en })
        assertEquals(listOf("rule", "pattern", "example", "example", "tip"), b.map { it.type })
        assertEquals("विराट ने छक्का मारा।", b.first { it.type == "example" }.inLang(Language.HINDI))
    }

    @Test fun aPatternGetsTheThemesSentenceInEnglishAndInTheTranslation() {
        val p = course.lessonFor(topic, "cricket").first { it.type == "pattern" }
        assertEquals("he / she + plays → He plays cricket every evening.", p.en)
        assertTrue(p.tr.getValue(Language.HINDI).endsWith("He plays cricket every evening."))
    }

    @Test fun noThemeOrTooFewExamplesKeepsTheLesson() {
        assertEquals(lesson, course.lessonFor(topic, null))
        assertEquals(lesson, course.lessonFor(topic, "tech"))
        assertEquals(lesson, course.lessonFor(topic, "kitchen")) // one themed example is too few to replace them
    }

    @Test fun badRowsAreSkipped() {
        val ex = ContentParser.examples("topic,theme,kind,ref,en\nt,cricket,pattern,,No ref.\nt,,example,,No theme.\nt,cricket,other,,Odd kind.")
        assertTrue(ex.isEmpty())
    }
}

class AppRowsTest {
    @Test fun bundledQuestionsTheSheetLacksAreAdded() {
        val saved = "topic,n,question\r\nt,1,Old one\r\nt,2,\"Edited, in sheet\"\r\n"
        val app = "topic,n,question\nt,1,Old one\nt,2,App copy\nt,3,\"New, from the app\"\n"
        val out = org.navgurukul.grammarpower.data.ContentRepo.withMissingRows(saved, app)
        assertTrue(out.contains("Edited, in sheet")) // the sheet's own rows win
        assertTrue(!out.contains("App copy"))
        assertTrue(out.trimEnd().endsWith("t,3,\"New, from the app\""))
    }

    @Test fun aSheetWithOtherColumnsIsLeftAlone() {
        val saved = "topic,n,why\nt,1,x\n"
        assertEquals(saved, org.navgurukul.grammarpower.data.ContentRepo.withMissingRows(saved, "topic,n,question\nt,9,y\n"))
    }
}
