package org.navgurukul.grammarpower.desktop

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Assert.*
import org.junit.Test
import org.navgurukul.grammarpower.*
import org.navgurukul.grammarpower.data.Language
import org.navgurukul.grammarpower.domain.Paper
import org.navgurukul.grammarpower.ui.*
import java.io.File
import java.nio.file.Files

/**
 * Draws the main screens at a phone's, a tablet's and two laptops' sizes, into build/wide-shots to look at, and checks
 * that a wide window gets the side bar and a phone keeps its tab bar.
 */
@OptIn(ExperimentalComposeUiApi::class)
class WideTest {
    private val out = File("build/wide-shots").apply { mkdirs() }
    private val sizes = listOf(390 to 844, 600 to 960, 768 to 1024, 1024 to 768, 1280 to 720, 1440 to 900)

    private fun app() = AppViewModel(DesktopHost("1.2.12", Files.createTempDirectory("gp").toFile(), updateUrl = "", send = { _, _ -> true }, startAnalytics = false))
        .apply { setAutoSpeak(false) }

    /** A learner on level 1 who has passed one lesson and missed a few questions. */
    private fun learner() = app().apply {
        chooseLanguage(Language.HINDI, again = false)
        chooseTheme(null, again = false)
        chooseLevel(1, "picked")
        startTopic(course.topics.first().id)
        finishRound(this)
        tab(Tab.LEARN)
    }

    private fun finishRound(vm: AppViewModel) {
        repeat(100) { i ->
            val r = (vm.screen as? Screen.Quiz)?.round ?: return
            vm.record(r, right = i !in 1..2)
            vm.next(r)
        }
    }

    private fun tags(n: SemanticsNode): List<Pair<String, SemanticsNode>> =
        listOfNotNull(n.config.getOrNull(SemanticsProperties.TestTag)?.let { it to n }) + n.children.flatMap(::tags)

    /** Draws the app at each size, does [act] to it, and hands over what is on screen. */
    private fun draw(name: String, vm: AppViewModel, act: (() -> Unit)? = null, before: () -> Unit = {}, check: (Int, Map<String, SemanticsNode>) -> Unit = { _, _ -> }) {
        for ((w, h) in sizes) {
            before()
            val scene = ImageComposeScene(w, h, Density(1f)) { GrammarPowerApp(vm) }
            try {
                var image = scene.render(0)
                for (f in 1..45) image = scene.render(f * 33_000_000L)
                if (act != null) { act(); for (f in 46..90) image = scene.render(f * 33_000_000L) }
                File(out, "$name-$w.png").writeBytes(image.encodeToData(EncodedImageFormat.PNG)!!.bytes)
                check(w, scene.semanticsOwners.flatMap { tags(it.unmergedRootSemanticsNode) }.toMap())
            } finally { scene.close() }
        }
    }

    @Test fun theRoomFollowsTheWindow() {
        assertEquals(Room.PHONE, roomFor(390.dp, 844.dp))
        assertEquals("a phone on its side", Room.PHONE, roomFor(844.dp, 390.dp))
        assertEquals(Room.TABLET, roomFor(768.dp, 1024.dp))
        assertEquals(Room.LAPTOP, roomFor(1280.dp, 600.dp))
        assertEquals(1, columnsIn(200.dp, 300.dp, 10.dp))
        assertEquals(3, columnsIn(920.dp, 300.dp, 10.dp))
    }

    @Test fun tabsUseTheWidth() {
        val vm = learner()
        for (tab in Tab.entries) {
            vm.tab(tab)
            draw("tab-${tab.name.lowercase()}", vm) { w, on ->
                if (w < 600) { if (tab != Tab.SETTINGS) assertTrue("tab bar at the foot", on.getValue("tab_learn").boundsInRoot.top > 700) }
                else on.getValue("tab_learn").boundsInRoot.let { assertTrue("side bar on the left at $w", it.right < 245 && it.top < 200) }
            }
        }
        vm.tab(Tab.LOOKUP)
        vm.lookupPart = "PAIRS"; draw("lookup-pairs", vm)
        vm.lookupPart = "VERBS"; draw("lookup-verbs", vm)
        vm.lookupPart = "RULES"; draw("lookup-rules", vm)
        vm.lookupPart = "ALL"; vm.lookupQuery = "since"; draw("lookup-search", vm)
    }

    @Test fun firstStepsAndChoices() {
        val vm = app()
        draw("language", vm) { _, on -> assertFalse("no side bar before the app is set up", "tab_learn" in on) }
        vm.chooseLanguage(Language.HINDI, again = false); draw("tour", vm)
        vm.tourDone(); draw("themes", vm)
        vm.chooseTheme(null, again = false); draw("levels", vm)
        vm.startPlacement(); draw("placement", vm)
        val done = learner()
        done.go(Screen.Levels(again = true)); draw("levels-again", done) { w, on -> assertEquals(w >= 600, "tab_learn" in on) }
        done.go(Screen.Feedback); draw("feedback", done)
    }

    @Test fun aLessonAndItsKeys() {
        val vm = learner()
        val id = vm.course.topics[1].id
        vm.openLesson(id)
        draw("lesson", vm) { _, on -> assertFalse("nothing beside a lesson", "tab_learn" in on) }
        draw("lesson-rule", vm, act = { assertTrue("the right arrow turns the card", LearnerKeys.press("ArrowRight")) }, before = { vm.back(); vm.openLesson(id) })
        val fresh = { while (vm.screen !is Screen.Home) vm.back(); vm.startDaily() }
        draw("question", vm, before = fresh) { w, on ->
            val opts = on.filterKeys { it.startsWith("option_") }.values.map { it.boundsInRoot.left }.distinct()
            if (opts.isNotEmpty()) assertEquals("choices in columns at $w", if (w < 600) 1 else 2, opts.size)
        }
        draw("answered", vm, before = fresh, act = {
            assertFalse("Enter does nothing before the answer", LearnerKeys.press("Enter"))
            LearnerKeys.press("B")
        }) { _, on -> assertTrue("a letter answers", "feedback" in on) }
        finishRound(vm)
        draw("result", vm)
    }

    @Test fun aMockTest() {
        val vm = learner()
        vm.startExam(Paper.QUICK)
        draw("exam", vm, act = { LearnerKeys.press("2"); LearnerKeys.press("ArrowRight") })
        val exam = (vm.screen as Screen.ExamPaper).exam
        assertTrue("the keys pick answers and move on", exam.pos > 0 && exam.picks.isNotEmpty())
        draw("exam-leave", vm, act = { DesktopBack.dispatch() })
        vm.finishExam(exam)
        draw("exam-result", vm)
    }
}
