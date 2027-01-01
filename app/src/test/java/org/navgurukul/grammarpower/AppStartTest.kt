package org.navgurukul.grammarpower

import android.app.Application
import android.content.ContextWrapper
import android.os.Looper
import android.provider.Settings
import androidx.activity.compose.setContent
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.navgurukul.grammarpower.data.ContentRepo
import org.navgurukul.grammarpower.data.Language
import org.navgurukul.grammarpower.data.QRef
import org.navgurukul.grammarpower.domain.Exam
import org.navgurukul.grammarpower.domain.Exams
import org.navgurukul.grammarpower.domain.Mode
import org.navgurukul.grammarpower.domain.Paper
import org.navgurukul.grammarpower.domain.Progress
import org.navgurukul.grammarpower.ui.GrammarPowerApp
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Proxy
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Opening the app: reading the lessons takes long on a slow phone, so nothing may wait for them, and nothing may break before they are in (issue 61). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class AppStartTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val learner = Progress(language = "en", level = 1, theme = "sport", tourSeen = true)
    /** Opened to let the lessons be read. A new one for every app a test opens. */
    private var go = CountDownLatch(1)
    @Volatile private var readOnMain: Boolean? = null
    @Volatile private var gaveUp = false

    /** Files there is no memory to read just now. */
    @Volatile private var tooBig: (String) -> Boolean = { false }

    @After fun tearDown() = go.countDown()

    /** The app's real host, but its lessons can't be read until [go]. */
    private fun host(contentUrl: String = ""): Host {
        val go = CountDownLatch(1).also { this.go = it }
        val real = AndroidHost(app)
        return Proxy.newProxyInstance(Host::class.java.classLoader, arrayOf(Host::class.java)) { _, m, args ->
            if (m.name == "getContentUrl") return@newProxyInstance contentUrl
            if (m.name == "bundled") {
                if (readOnMain == null) readOnMain = Looper.myLooper() == Looper.getMainLooper()
                // Gives up after 5 seconds, so that lessons read on the main thread fail the test and don't hang it.
                if (!gaveUp && !go.await(5, TimeUnit.SECONDS)) gaveUp = true
                if (tooBig(args!![0] as String)) throw OutOfMemoryError("test")
            }
            try { m.invoke(real, *(args ?: emptyArray())) } catch (e: InvocationTargetException) { throw e.targetException }
        } as Host
    }

    private fun open(p: Progress, contentUrl: String = ""): AppViewModel { progressStore(app).save(p); return AppViewModel(host(contentUrl)) }

    private fun waitFor(what: String, done: () -> Boolean) {
        val end = System.currentTimeMillis() + 30_000
        while (!done()) { assertTrue("no $what after 30 seconds", System.currentTimeMillis() < end); shadowOf(Looper.getMainLooper()).idle(); Thread.sleep(5) }
    }

    private fun lessonsArrive(vm: AppViewModel) { assertFalse("ready before the lessons were read", vm.ready); go.countDown(); waitFor("lessons") { vm.ready } }

    @Test fun theAppOpensWithoutWaitingForTheLessons() {
        val before = System.currentTimeMillis(); val vm = open(learner); val held = System.currentTimeMillis() - before
        assertTrue("the main thread was held for $held ms", held < 4_000)
        assertEquals(Screen.Home(Tab.LEARN), vm.screen)
        lessonsArrive(vm)
        assertEquals("read on the main thread", false, readOnMain)
        assertEquals(60, vm.course.topics.size)
        assertEquals(Screen.Home(Tab.LEARN), vm.screen)
    }

    @Test fun everyFirstScreenDrawsBeforeAndAfterTheLessonsArrive() {
        val starts = listOf(Progress(), Progress(language = "hi"), Progress(language = "hi", tourSeen = true), Progress(language = "hi", tourSeen = true, theme = "sport"), learner)
        // Ella floats for ever, and Robolectric's clock would follow her for ever: animations off, as in a phone's settings.
        Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            fun draw(vm: AppViewModel) { scenario.onActivity { it.setContent { GrammarPowerApp(vm) } }; shadowOf(Looper.getMainLooper()).idle() }
            for (start in starts) {
                val vm = open(start)
                val home = vm.screen is Screen.Home
                draw(vm)
                if (home) Tab.entries.forEach { vm.tab(it); draw(vm) }
                assertFalse("the lessons came too early for this test", vm.ready || gaveUp)
                lessonsArrive(vm)
                draw(vm)
                if (home) Tab.entries.forEach { vm.tab(it); draw(vm) }
            }
        }
    }

    @Test fun aSavedExamIsOpenedOnceTheLessonsAreIn() {
        val course = ContentRepo(App.contentDir(app), { App.bundled(app, it) }, "").course()
        val paper = Paper.entries.first()
        val refs = Exams.questions(course, paper, 1)
        progressStore(app).saveExam(Exam(paper, refs, System.currentTimeMillis(), 1, Exams.sections(course, paper, refs)))
        val vm = open(learner)
        lessonsArrive(vm)
        assertEquals(refs, (vm.screen as Screen.ExamPaper).exam.refs)
    }

    /** Room for everything only from the second time a file is asked for: the app falls back to fewer questions. */
    private fun shortOnce(name: String) { var short = true; tooBig = { n -> (n == name && short).also { if (it) short = false } } }

    @Test fun aSavedExamIsKeptWhenThePhoneIsLowOnMemory() {
        val course = ContentRepo(App.contentDir(app), { App.bundled(app, it) }, "").course()
        // A question a phone with little memory leaves out.
        val refs = listOf(QRef("articles", 101))
        assertNotNull(course.question(refs[0]))
        progressStore(app).saveExam(Exam(Paper.entries.first(), refs, System.currentTimeMillis(), 1, Exams.sections(course, Paper.entries.first(), refs)))
        shortOnce("bank.csv")
        val vm = open(learner)
        lessonsArrive(vm)
        assertTrue(vm.course.partial)
        assertEquals(60, vm.course.topics.size)
        assertEquals(Screen.Home(Tab.LEARN), vm.screen)
        assertEquals("the exam was thrown away", refs, progressStore(app).loadExam(course)?.refs)
    }

    @Test fun withNoRoomForTheLessonsTheLearnerCanTryAgain() {
        tooBig = { it == "lessons.csv" }
        Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        val vm = open(learner)
        vm.openLink("grammarpower://lesson/articles")
        go.countDown()
        waitFor("word about the memory") { vm.noRoom }
        assertFalse(vm.ready)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            Tab.entries.forEach { vm.tab(it); scenario.onActivity { a -> a.setContent { GrammarPowerApp(vm) } }; shadowOf(Looper.getMainLooper()).idle() }
        }
        tooBig = { false }
        vm.reloadCourse()
        waitFor("lessons") { vm.ready }
        assertFalse(vm.noRoom || vm.course.partial)
        assertEquals("the link was forgotten", Screen.Lesson("articles"), vm.screen)
    }

    @Test fun openLessonsStayWhenThereIsNoRoomToReadThemAgain() {
        val vm = open(learner)
        lessonsArrive(vm)
        val all = vm.course.questionCount
        for (short in listOf<() -> Unit>({ tooBig = { it == "lessons.csv" } }, { shortOnce("bank.csv") })) {
            short()
            vm.reloadCourse()
            shadowOf(Looper.getMainLooper()).idle()
            waitFor("end of the reading") { !vm.reading }
            assertTrue(vm.ready && !vm.noRoom && !vm.course.partial)
            assertEquals(all, vm.course.questionCount)
        }
    }

    @Test fun noMemoryIsNotAMissingFile() {
        assertNull(App.bundled(app, "nothing.csv"))
        val full = object : ContextWrapper(app) { override fun getApplicationContext() = throw OutOfMemoryError("test") }
        assertThrows(OutOfMemoryError::class.java) { App.bundled(full, "lessons.csv") }
    }

    @Test fun aLinkTappedToOpenTheAppOpensItsLesson() {
        val vm = open(learner)
        vm.openLink("grammarpower://lesson/articles")
        assertEquals(Screen.Home(Tab.LEARN), vm.screen)
        lessonsArrive(vm)
        assertEquals(Screen.Lesson("articles"), vm.screen)
    }

    @Test fun theShortcutStartsTodaysPractice() {
        val vm = open(learner)
        vm.openFromShortcut()
        lessonsArrive(vm)
        assertEquals(Mode.DAILY, (vm.screen as Screen.Quiz).round.mode)
    }

    @Test fun aLanguageChosenWhileTheLessonsLoadIsTheOneShown() {
        val vm = open(Progress())
        vm.chooseLanguage(Language.HINDI, again = false)
        assertEquals(Screen.Tour, vm.screen)
        lessonsArrive(vm)
        assertNotNull("explanations are not in Hindi", vm.course.topics.first().questions.last().whyIn(Language.HINDI))
    }

    @Test fun theDailyDownloadWaitsUntilTheLessonsAreRead() {
        val vm = open(learner.copy(best = mapOf("articles" to 80)), contentUrl = "http://127.0.0.1:9/index.csv")
        shadowOf(Looper.getMainLooper()).idle()
        assertFalse("downloading while the lessons are read", vm.contentStatus.busy)
        lessonsArrive(vm)
        waitFor("answer from the download") { vm.contentStatus.message == "Using the lessons on this phone." }
        assertEquals(60, vm.course.topics.size)
    }
}
