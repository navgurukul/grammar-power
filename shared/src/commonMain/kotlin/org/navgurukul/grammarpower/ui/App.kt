package org.navgurukul.grammarpower.ui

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
                        Screens(vm)
                        NoticePill(notice, Modifier.align(Alignment.BottomCenter).padding(bottom = 120.dp))
                    }
                }
            } else {
                Screens(vm)
            }
        }
    }
}

/** The screen on top of the stack. */
@Composable
private fun Screens(vm: AppViewModel) {
    when (val s = vm.screen) {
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
