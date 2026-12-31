package org.navgurukul.grammarpower.web

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.ComposeViewport
import kotlinx.browser.document
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.await
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.navgurukul.grammarpower.AppViewModel
import org.navgurukul.grammarpower.WebHost
import org.navgurukul.grammarpower.WebPrefs
import org.navgurukul.grammarpower.data.Language
import org.navgurukul.grammarpower.ui.*
import org.navgurukul.grammarpower.web.resources.Res
import kotlin.js.Promise

/**
 * Grammar Power on the web: fetches the lessons (and the learner's language's explanations) and the fonts for Indian
 * scripts, then shows the shared app in a readable column in the middle of the page.
 */
@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    listenForBack { WebBack.dispatch() }
    ComposeViewport(document.body!!) {
        var vm by remember { mutableStateOf<AppViewModel?>(null) }
        var failed by remember { mutableStateOf(false) }
        val fonts = LocalFontFamilyResolver.current
        LaunchedEffect(Unit) {
            try {
                // Hindi, Marathi and Gujarati explanations: the browser's canvas has no fonts of its own for them.
                preloadFonts(fonts, SCRIPT_FONTS)
                vm = start()
                hideLoader()
                preloadFonts(fonts, listOf("emoji.ttf"))
            } catch (e: Throwable) {
                failed = true
                hideLoader()
            }
        }
        val v = vm
        when {
            v != null -> Box(Modifier.fillMaxSize().background(Ella.bg), contentAlignment = Alignment.TopCenter) {
                Box(Modifier.fillMaxHeight().widthIn(max = 560.dp)) { GrammarPowerApp(v) }
            }
            failed -> GrammarTheme {
                Box(Modifier.fillMaxSize().background(Ella.bg).padding(24.dp), contentAlignment = Alignment.Center) {
                    Txt("Grammar Power couldn't load. Check your internet and refresh the page.", sans(16.sp, FontWeight.Bold))
                }
            }
        }
    }
}

/** Fetches every tab but the explanation tabs, and the learner's own language's one, then starts the app. */
private suspend fun start(): AppViewModel {
    val version = fetchText("content/version.txt").trim()
    val names = fetchText("content/files.txt").lines().filter { it.isNotBlank() }
    val lang = Language.fromCode(WebPrefs(WebHost.PROGRESS).getString("language", null))
    val first = names.filter { !it.startsWith("tr_") || (lang != null && it == "tr_${lang.code}.csv") }
    val tabs = mutableMapOf<String, String>()
    for (n in first) tabs[n] = fetchText("content/$n")
    val asked = mutableSetOf<String>()
    lateinit var vm: AppViewModel
    val host = WebHost(version, tabs) { name ->
        // Another language's explanations: fetch them, then build the course again.
        // A dropped connection is tried again a few times, then left until the next time the tab is asked for.
        if (name in names && asked.add(name)) MainScope().launch {
            for (attempt in 1..4) {
                val text = runCatching { fetchText("content/$name") }.getOrNull()
                if (text != null) { tabs[name] = text; vm.reloadCourse(); return@launch }
                delay(attempt * 5_000L)
            }
            asked.remove(name)
        }
    }
    vm = AppViewModel(host)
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
    for (f in files) runCatching {
        resolver.preload(FontFamily(Font(identity = f, data = Res.readBytes("files/$f"))))
    }
}

private suspend fun fetchText(url: String): String = jsFetchText(url).await<JsString>().toString()

private fun jsFetchText(url: String): Promise<JsString> =
    js("fetch(url, { cache: 'no-cache' }).then(function (r) { if (!r.ok) throw new Error('HTTP ' + r.status); return r.text(); })")

private fun isPhone(): Boolean = js("/Android|iPhone|iPad/i.test(navigator.userAgent)")
private fun screenWidth(): Int = js("window.innerWidth|0")

private fun hideLoader(): Unit = js("{ var l = document.getElementById('loading'); if (l) l.remove(); }")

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
