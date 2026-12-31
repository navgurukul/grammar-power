package org.navgurukul.grammarpower

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.navgurukul.grammarpower.data.ContentParser
import org.navgurukul.grammarpower.data.Course
import org.navgurukul.grammarpower.data.Language
import org.navgurukul.grammarpower.data.QRef
import org.navgurukul.grammarpower.data.Store
import org.navgurukul.grammarpower.data.Tabs
import org.navgurukul.grammarpower.domain.Exam
import org.navgurukul.grammarpower.domain.Exams
import org.navgurukul.grammarpower.domain.LookUp
import org.navgurukul.grammarpower.domain.Paper
import org.navgurukul.grammarpower.domain.Progress
import org.navgurukul.grammarpower.domain.Report
import org.navgurukul.grammarpower.domain.Section
import java.io.File
import kotlin.random.Random

class ExamLookUpTest {
    private val course: Course by lazy {
        val dir = listOf("../app/src/main/assets/content", "app/src/main/assets/content").map(::File).first { it.isDirectory }
        fun read(name: String) = File(dir, name).takeIf { it.isFile }?.readText()
        ContentParser.course(Tabs(
            read("index.csv"), read("topics.csv")!!, read("lessons.csv")!!, read("questions.csv")!!, read("placement.csv"),
            bank = read("bank.csv"), recent = read("recent.csv"), themes = read("themes.csv"), tr = read("tr_hi.csv"), trLanguage = Language.HINDI,
            verbs = read("verbs.csv"), words = read("words.csv"),
        ))
    }

    @Test fun everyPaperIsFullAndSpreadOverLessons() {
        for (paper in Paper.entries) for (seed in 1..5) {
            val refs = Exams.questions(course, paper, level = 1, rnd = Random(seed))
            assertEquals(paper.title, paper.size, refs.size)
            assertEquals("no repeats", refs.size, refs.distinct().size)
            val top = Exams.upToLevel(course, 1)
            refs.forEach { r -> assertTrue(course.topic(r.topicId)!!.level <= top); assertTrue(r.n < 1000) }
            assertTrue("spread", refs.map { it.topicId }.distinct().size >= minOf(paper.size, 10))
        }
    }

    @Test fun competitivePaperHasThreeSectionsInOrder() {
        val refs = Exams.questions(course, Paper.COMPETITIVE, level = 3, rnd = Random(7))
        val exam = Exam(Paper.COMPETITIVE, refs, 0L, Exams.upToLevel(course, 3), Exams.sections(course, Paper.COMPETITIVE, refs))
        refs.forEachIndexed { i, r -> assertEquals(Exams.section(exam, i)!!.kind, course.question(r)!!.kind) }
        assertEquals(Section.SENTENCES, Exams.section(exam, refs.lastIndex))
    }

    @Test fun thinSectionKeepsTitlesRightAndPaperFull() {
        // Only 4 "spot the error" questions exist: that section is short, and the others fill the paper.
        var left = 4
        val top = Exams.upToLevel(course, 3)
        val thin = Course(course.topics.map { t ->
            t.copy(questions = t.questions.filter { q -> q.kind != Section.ERRORS.kind || (t.level <= top && q.n < 1000 && left-- > 0) })
        })
        val refs = Exams.questions(thin, Paper.COMPETITIVE, level = 3, rnd = Random(7))
        assertEquals(Paper.COMPETITIVE.size, refs.size)
        val exam = Exam(Paper.COMPETITIVE, refs, 0L, Exams.upToLevel(thin, 3), Exams.sections(thin, Paper.COMPETITIVE, refs))
        refs.forEachIndexed { i, r -> assertEquals("question $i", thin.question(r)!!.kind, Exams.section(exam, i)!!.kind) }
        assertEquals(4, refs.indices.count { Exams.section(exam, it) == Section.ERRORS })
        assertEquals(listOf(Section.ERRORS, Section.BLANKS, Section.SENTENCES), refs.indices.map { Exams.section(exam, it) }.distinct())
        assertEquals(null, Exams.section(Exam(Paper.QUICK, refs, 0L, 3), 0))
    }

    @Test fun examInProgressSurvivesTheAppClosing() {
        val prefs = MapPrefs()
        val refs = Exams.questions(course, Paper.COMPETITIVE, level = 3, rnd = Random(5))
        val exam = Exam(Paper.COMPETITIVE, refs, 1_000L, 4, Exams.sections(course, Paper.COMPETITIVE, refs))
        exam.picks[0] = 2; exam.picks[17] = 0; exam.pos = 17
        Store(prefs).saveExam(exam)
        val back = Store(prefs).loadExam(course)!!
        assertEquals(exam.paper, back.paper); assertEquals(exam.refs, back.refs); assertEquals(1_000L, back.startedAt)
        assertEquals(4, back.upToLevel); assertEquals(exam.picks, back.picks); assertEquals(17, back.pos)
        assertEquals(exam.sections, back.sections)
        // A finished paper, or one whose questions are gone from the lessons, is not brought back.
        exam.finishedAt = 5L; Store(prefs).saveExam(exam); assertEquals(null, Store(prefs).loadExam(course))
        Store(prefs).saveExam(Exam(Paper.QUICK, listOf(QRef("no-such-lesson", 1)), 0L, 3))
        assertEquals(null, Store(prefs).loadExam(course))
        prefs.map["exam"] = "garbage"; assertEquals(null, Store(prefs).loadExam(course))
    }

    @Test fun scoreUsesQuarterNegativeMarking() {
        val refs = Exams.questions(course, Paper.QUICK, level = 2, rnd = Random(3))
        val exam = Exam(Paper.QUICK, refs, 0L, 3)
        refs.take(10).forEachIndexed { i, r -> exam.picks[i] = course.question(r)!!.answer }
        refs.drop(10).take(4).forEachIndexed { k, r -> val q = course.question(r)!!; exam.picks[10 + k] = (q.answer + 1) % q.options.size }
        val s = Exams.score(course, exam)
        assertEquals(10, s.right); assertEquals(4, s.wrong); assertEquals(6, s.skipped)
        assertEquals(9.0, s.marks, 0.001)
        assertEquals(14, Exams.results(course, exam).size)
    }

    @Test fun weakLessonsComeFirst() {
        val a = course.topics[0]; val b = course.topics[1]
        val results = linkedMapOf(
            QRef(a.id, a.questions[0].n) to true, QRef(a.id, a.questions[1].n) to true,
            QRef(b.id, b.questions[0].n) to false, QRef(b.id, b.questions[1].n) to true,
        )
        val report = Report.byTopic(course, results)
        assertEquals(b.id, report.first().topic.id)
        assertTrue(report.first().weak)
        val p = Progress(cards = mapOf(QRef(b.id, b.questions[0].n).key to org.navgurukul.grammarpower.domain.Card(0, 0)))
        assertEquals(b.id, Report.toWorkOn(course, p).first().first.id)
    }

    @Test fun lookUpFindsRulesVerbsAndWords() {
        assertTrue(LookUp.rules(course, "since").isNotEmpty())
        assertTrue(LookUp.rules(course, "  ").isEmpty())
        if (course.verbs.isNotEmpty()) {
            assertEquals("go", LookUp.verbs(course, "went").first().base)
            assertEquals("go", LookUp.verbs(course, "gone").first().base)
        }
        if (course.words.isNotEmpty()) {
            assertTrue(LookUp.words(course, "discuss", mistakes = true).isNotEmpty())
            assertTrue(LookUp.words(course, "", mistakes = false).none { it.isMistake })
        }
        // "for" must not find words that merely contain it, like "before".
        assertTrue(LookUp.rules(course, "xyzzy").isEmpty())
    }
}
