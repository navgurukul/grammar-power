package org.navgurukul.grammarpower.web

import androidx.compose.runtime.*
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.window.ComposeViewport
import kotlinx.browser.document
import kotlinx.coroutines.async
import kotlinx.coroutines.await
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.navgurukul.grammarpower.AppViewModel
import org.navgurukul.grammarpower.Screen
import org.navgurukul.grammarpower.Tab
import org.navgurukul.grammarpower.WebHost
import org.navgurukul.grammarpower.ui.*
import org.navgurukul.grammarpower.web.resources.Res
import kotlin.js.Promise

/**
 * Grammar Power on the web: fetches the lessons it needs to start ([WebLessons]) and the fonts for Indian
 * scripts, then shows the shared app over the whole page.
 */
@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    listenForBack { WebBack.dispatch() }
    listenForKeys { LearnerKeys.press(it) }
    // Its own box: Compose empties the one it gets, and the loading screen has to stay until there is something to see.
    ComposeViewport(document.getElementById("app")!!) {
        var vm by remember { mutableStateOf<AppViewModel?>(null) }
        val lessons = remember { WebLessons() }
        val fonts = LocalFontFamilyResolver.current
        LaunchedEffect(Unit) {
            try {
                // Hindi, Marathi and Gujarati explanations: the browser's canvas has no fonts of its own for them.
                // Together with the lessons: one after the other, a slow network makes the learner wait for each.
                vm = coroutineScope {
                    val script = async { preloadFonts(fonts, SCRIPT_FONTS) }
                    lessons.first()
                    script.await()
                    start(lessons)
                }
                repeat(2) { withFrameNanos { } } // the first screen is drawn now
                hideLoader()
                preloadFonts(fonts, listOf("emoji.ttf"))
            } catch (e: Throwable) {
                stuck()
            }
        }
        val v = vm
        // The rest of a lesson's questions come when the learner opens it, and more to mix when they open Practice.
        if (v != null) LaunchedEffect(v.progress.language, v.progress.theme, v.screen) {
            val s = v.screen
            lessons.want(v.language.code, v.progress.theme, (s as? Screen.Lesson)?.topicId, (s as? Screen.Home)?.tab == Tab.PRACTICE) { v.reloadCourse() }
        }
        if (v != null) GrammarPowerApp(v) // over the whole page; its layout follows the width (ui/Wide.kt)
    }
}

/** Starts the app with the tabs that have arrived. */
private suspend fun start(lessons: WebLessons): AppViewModel {
    // Another language's explanations aren't here when the app first asks for them: LaunchedEffect above fetches them.
    val host = WebHost(lessons.version, lessons.tabs) { }
    val vm = AppViewModel(host)
    vm.awaitLessons() // the page's own loading picture stays until there is something to show
    // One event per visit, so a visit shows up even if nobody finishes a lesson.
    host.property("distribution", "web")
    host.event("web_open", "phone" to isPhone(), "width" to screenWidth())
    return vm
}

/** Noto Sans for the Indian scripts the explanations use (SIL Open Font License, files/OFL.txt). */
private val SCRIPT_FONTS = listOf(
    "NotoSansDevanagari-Regular.ttf", "NotoSansDevanagari-Bold.ttf", "NotoSansGujarati-Regular.ttf", "NotoSansGujarati-Bold.ttf",
)

/** Makes the fonts fallbacks for any text whose own font lacks a character. */
@OptIn(ExperimentalResourceApi::class)
private suspend fun preloadFonts(resolver: FontFamily.Resolver, files: List<String>) {
    coroutineScope {
        val fonts = files.map { f -> async { runCatching { Font(identity = f, data = Res.readBytes("files/$f")) }.getOrNull() } }.awaitAll()
        fonts.filterNotNull().forEach { runCatching { resolver.preload(FontFamily(it)) } }
    }
}

internal suspend fun fetchText(url: String): String = jsFetchText(url).await<JsString>().toString()

/** app.html already started these downloads (appEarly) before this code was there; one that failed is asked for again. */
private fun jsFetchText(url: String): Promise<JsString> = js("""(function () {
    var again = function () { return fetch(url, { cache: 'no-cache' }); }, early = window.appEarly && window.appEarly[url];
    if (early) delete window.appEarly[url];
    return (early ? early.catch(again) : again()).then(function (r) { if (!r.ok) throw new Error('HTTP ' + r.status); return r.text(); });
})()""")

private fun isPhone(): Boolean = js("/Android|iPhone|iPad/i.test(navigator.userAgent)")
private fun screenWidth(): Int = js("window.innerWidth|0")

private fun hideLoader(): Unit = js("{ var l = document.getElementById('loading'); if (l) { l.className = 'done'; setTimeout(function () { l.remove(); }, 220); } }")

/** The loading screen says the app couldn't start, with a "Try again" button (app.html). */
private fun stuck(): Unit = js("window.appStuck('net')")

/**
 * The browser's Back button: one extra history entry keeps the learner on the page; each Back goes to the app
 * ([WebBack]), and only when the app has nothing to go back to does the browser leave. Esc does the same.
 */
private fun listenForBack(back: () -> Boolean): Unit = js("""{
    window.grammarPowerBack = back;
    history.pushState({ gp: 1 }, '');
    window.addEventListener('popstate', function () {
        if (window.grammarPowerBack()) history.pushState({ gp: 1 }, ''); else history.back();
    });
    window.addEventListener('keydown', function (e) { if (e.key === 'Escape') window.grammarPowerBack(); });
}""")

/**
 * A learner's keys (1 to 9, A to D, Enter, left and right): the app hears each new press before the focused control does, and only a key it
 * used stops there. So Enter never presses Continue twice, and typing an answer is left alone.
 */
private fun listenForKeys(press: (String) -> Boolean): Unit = js("""{
    var used = {}; // the keys that are down, and whether the app used them: repeats and the release go the same way
    var stop = function (e) { e.preventDefault(); e.stopImmediatePropagation(); };
    window.addEventListener('keydown', function (e) {
        if (e.isComposing || e.ctrlKey || e.metaKey || e.altKey || !(/^([1-9a-dA-D]|Enter|Tab|ArrowLeft|ArrowRight)$/).test(e.key)) return;
        if (!e.repeat) used[e.key] = press(e.key);
        if (used[e.key]) stop(e);
    }, true);
    window.addEventListener('keyup', function (e) { if (used[e.key]) stop(e); delete used[e.key]; }, true);
    window.addEventListener('blur', function () { used = {}; });
}""")
