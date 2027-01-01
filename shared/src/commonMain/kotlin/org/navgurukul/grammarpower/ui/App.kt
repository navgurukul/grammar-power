package org.navgurukul.grammarpower.ui

import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import org.navgurukul.grammarpower.AppViewModel
import org.navgurukul.grammarpower.LocalHost
import org.navgurukul.grammarpower.Screen

/** The whole app: Ella's theme, the screen on top of the stack, and Back. Every platform shows this. */
@Composable
fun GrammarPowerApp(vm: AppViewModel) {
    CompositionLocalProvider(LocalHost provides vm.host) {
        GrammarTheme {
            SystemBack(enabled = vm.canGoBack()) { vm.back() }
            if (vm.host.shareCopies) {
                // A computer: sharing copies the text, and a pill over the screen says so.
                val notice = remember { Notice() }
                CompositionLocalProvider(LocalNotice provides notice) {
                    Box(Modifier.fillMaxSize()) {
                        Roomy(vm)
                        NoticePill(notice, Modifier.align(Alignment.BottomCenter).padding(bottom = 120.dp))
                    }
                }
            } else {
                Roomy(vm)
            }
        }
    }
}

/** Reads how much room the window has, and puts the side bar beside the screen when it is wide. */
@Composable
private fun Roomy(vm: AppViewModel) {
    BoxWithConstraints(Modifier.fillMaxSize().background(Ella.bg).noticePointer(), contentAlignment = Alignment.TopCenter) {
        // The tallest it has been at this width: a tablet's keyboard makes the window short, and must not turn it into a phone.
        val width = maxWidth
        val tallest = remember(width) { arrayOf(0.dp) }.also { it[0] = maxOf(it[0], maxHeight) }[0]
        val room = roomFor(width, tallest)
        CompositionLocalProvider(LocalRoom provides room) {
            Row(if (room == Room.PHONE && width >= 600.dp) Modifier.fillMaxHeight().width(560.dp) else Modifier.fillMaxSize()) {
                if (room != Room.PHONE && hasSideBar(vm)) SideBar(vm)
                Box(Modifier.weight(1f).fillMaxHeight()) { Screens(vm) }
            }
        }
    }
}

/** The screen on top of the stack. */
@Composable
private fun Screens(vm: AppViewModel) {
    val s = vm.screen
    // The lessons are still being read. Home shows its own frame meanwhile; these two need none.
    if (!vm.ready && s !is Screen.Home && s !is Screen.Languages && s != Screen.Tour) { LessonsOnTheWay(vm); return }
    when (s) {
        is Screen.Home -> HomeScreen(vm, s.tab)
        is Screen.Languages -> LanguageScreen(vm, s.again)
        Screen.Tour -> TourScreen(vm)
        is Screen.Themes -> ThemeScreen(vm, s.again)
        is Screen.Levels -> LevelScreen(vm, s.again)
        is Screen.PlacementTest -> PlacementScreen(vm, s.test)
        is Screen.Lesson -> LessonScreen(vm, s.topicId)
        is Screen.Quiz -> QuizScreen(vm, s.round)
        is Screen.Result -> ResultScreen(vm, s.round, s.before, s.badges)
        Screen.Feedback -> FeedbackScreen(vm)
        is Screen.ExamPaper -> ExamScreen(vm, s.exam)
        is Screen.ExamResult -> ExamResultScreen(vm, s.exam, s.score, s.before)
    }
}
