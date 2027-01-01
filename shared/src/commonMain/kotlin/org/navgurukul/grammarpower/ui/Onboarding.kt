package org.navgurukul.grammarpower.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.navgurukul.grammarpower.AppViewModel
import org.navgurukul.grammarpower.LocalHost
import org.navgurukul.grammarpower.data.Language
import org.navgurukul.grammarpower.domain.Placement

// Onboarding in Ella's look (as Word Power's Screens.kt and TourScreen.kt): the question stays put, only the choices
// scroll, and the one main action sits at the bottom.

/** A choice row's corners. */
private val RowShape = RoundedCornerShape(20.dp)

/** A choice row: white with a hairline ring; chosen, a lilac wash with Ella's purple ring. */
private fun Modifier.choiceRow(sel: Boolean) =
    semantics { selected = sel }.clip(RowShape).background(if (sel) Ella.lilac else Ella.white)
        .border(if (sel) 2.dp else 1.5.dp, if (sel) Ella.purple else Ella.edge, RowShape)

/** Ella's round choice mark: an empty ring, or her purple with a white tick. */
@Composable
private fun TickDisc(on: Boolean) {
    Box(
        Modifier.size(24.dp).clip(CircleShape).background(if (on) Ella.purple else Ella.white)
            .then(if (on) Modifier else Modifier.border(2.dp, Ella.inkA(0.2f), CircleShape)),
        contentAlignment = Alignment.Center,
    ) { if (on) EllaIcon(EllaIcons.tick, 14.dp, Ella.white) }
}

/** The fixed foot of a screen: its one main action, above Android's own buttons. */
@Composable
private fun Foot(content: @Composable () -> Unit) {
    Column(Modifier.navigationBarsPadding().paned().padding(horizontal = gutter).padding(top = 8.dp, bottom = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        content()
    }
}

/** First run's head: Ella with a line, the question, and at most one short note. It does not scroll. */
@Composable
private fun Ask(title: String, note: String?, ella: @Composable () -> Unit) {
    Column(Modifier.statusBarsPadding().paned().padding(horizontal = gutter).padding(top = if (wide) 40.dp else 14.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ella()
        Txt(title, if (wide) display(36.sp, lineHeight = 39.sp) else display(27.sp, lineHeight = 30.sp))
        if (note != null) Note(note)
    }
}

/** First screen: which language the explanations come in. English is the default. */
@Composable
fun LanguageScreen(vm: AppViewModel, again: Boolean) {
    var pick by remember { mutableStateOf(vm.language) }
    Column(Modifier.fillMaxSize().background(Ella.bg)) {
        if (again) TopBar("Explanation language", null, onBack = { vm.back() })
        else Ask("Explanations in which language?", "Lessons stay in English. Rules, tips and answers can be in your language. You can change it later.") {
            var pokes by remember { mutableIntStateOf(0) }
            EllaSays(if (pokes == 0) "Namaste! I'm Ella. I'll help you learn English grammar." else EllaLines.pick(EllaLines.poke, pokes),
                mood = if (pokes == 0) EllaMood.HAPPY else EllaMood.PROUD, size = 96.dp, hop = pokes) { pokes++ }
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).paned().padding(horizontal = gutter, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TileGrid(Language.entries, phone = 1, min = 320.dp) { l, m ->
                val on = l == pick
                Row(
                    m.fillMaxWidth().press(role = Role.RadioButton) { pick = l }.choiceRow(on)
                        .padding(horizontal = 14.dp, vertical = 13.dp).testTag("lang_${l.code}"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TickDisc(on)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Txt(l.nativeName, sans(18.sp, FontWeight.Bold))
                        Txt(l.englishName, sans(13.sp), color = Ella.muted)
                        Txt(l.sample, sans(14.sp, FontWeight.SemiBold, lineHeight = 19.sp), Modifier.padding(top = 4.dp), color = if (on) Ella.purpleDark else Ella.muted)
                    }
                }
            }
        }
        Foot { PrimaryButton(if (again) "Save" else "Continue", Modifier.testTag("continue")) { vm.chooseLanguage(pick, again) } }
    }
}

/** One example on a tour page: [right] null is a plain line, true a right answer, false a wrong one. */
private data class Example(val text: String, val right: Boolean? = null)

private data class TourPage(
    val title: String, val body: String, val examples: List<Example>, val mood: EllaMood = EllaMood.HAPPY, val streak: Int? = null,
    /** The body where there is no daily reminder (desktop). */
    val bodyWithoutReminders: String = body,
)

private val TOUR = listOf(
    TourPage("Short, clear lessons", "From a / an / the to tenses, passive voice and polite English at work. Each rule in simple words, with examples you can hear.",
        listOf(Example("She goes to school."), Example("he, she, it: goes, plays, watches")), EllaMood.HAPPY),
    TourPage("Practise every rule", "Thousands of questions about things you like: cricket, cooking, AI, movies and more. Pick a wrong answer and Ella explains why.",
        listOf(Example("He ___ cricket every day."), Example("play", false), Example("plays", true)), EllaMood.THINKING),
    TourPage("From choosing to saying", "As a question gets easier, you build the sentence from words, then type it, then say it out loud.",
        listOf(Example("I · have · lived · here · since 2020")), EllaMood.PROUD),
    TourPage("Mistakes come back", "A question you miss returns at the end of the lesson, and in daily practice on later days, until you get it right.",
        listOf(Example("I am knowing him.", false), Example("I know him.", true)), EllaMood.CURIOUS),
    TourPage("5 minutes a day", "A reminder at 7 PM, a streak to keep, badges to earn and grammar tests for exams and interviews. No ads, ever.",
        emptyList(), EllaMood.CHEER, streak = 7,
        bodyWithoutReminders = "A streak to keep, badges to earn and grammar tests for exams and interviews. No ads, ever."),
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TourScreen(vm: AppViewModel) {
    val pager = rememberPagerState { TOUR.size }
    val hasReminders = LocalHost.current.hasReminders
    val scope = rememberCoroutineScope()
    val last = pager.currentPage == TOUR.lastIndex
    Column(Modifier.fillMaxSize().background(Ella.bg).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(if (wide) 84.dp else 60.dp).paned().padding(horizontal = gutter), verticalAlignment = Alignment.CenterVertically) {
            Steps(TOUR.size, pager.currentPage, Modifier.weight(1f))
            Spacer(Modifier.width(14.dp))
            // Skip only where it differs from the main button: on the last page that already finishes the tour.
            Box(Modifier.width(72.dp), contentAlignment = Alignment.CenterEnd) {
                if (!last) SmallButton("Skip", Modifier.testTag("tour_skip"), onClick = vm::tourDone)
            }
        }
        HorizontalPager(pager, Modifier.weight(1f)) { i ->
            val p = TOUR[i]
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).paned().padding(horizontal = gutter, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Ella(Modifier.padding(top = 8.dp).size(200.dp, 104.dp), p.mood, hop = pager.currentPage == i)
                Spacer(Modifier.height(6.dp))
                Txt(p.title, display(28.sp, lineHeight = 31.sp), align = TextAlign.Center)
                Note(if (hasReminders) p.body else p.bodyWithoutReminders, align = TextAlign.Center, size = 17f)
                Spacer(Modifier.height(4.dp))
                p.examples.forEach { ExampleRow(it) }
                p.streak?.let { StreakPill(it) }
            }
        }
        Foot {
            PrimaryButton(if (last) "Let's start" else "Next", Modifier.testTag("tour_next")) {
                if (last) vm.tourDone() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
            }
        }
    }
}

/** An example sentence in a white card; a right answer green with a tick, a wrong one pink with a cross. */
@Composable
private fun ExampleRow(e: Example) {
    val shape = RoundedCornerShape(18.dp)
    val (bg, edge) = when (e.right) { true -> Ella.doneWash to Ella.doneText; false -> Ella.missWash to Ella.missText; null -> Ella.white to Ella.hairline }
    Row(
        Modifier.fillMaxWidth().clip(shape).background(bg).border(if (e.right == null) 1.5.dp else 2.dp, edge, shape).padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (e.right != null) {
            Box(Modifier.size(26.dp).clip(CircleShape).background(edge), contentAlignment = Alignment.Center) {
                EllaIcon(if (e.right) EllaIcons.tick else EllaIcons.close, if (e.right) 14.dp else 12.dp, Ella.white)
            }
            Spacer(Modifier.width(12.dp))
        }
        Txt(e.text, sans(17.sp, FontWeight.SemiBold, lineHeight = 22.sp), Modifier.weight(1f))
    }
}

/** Where the learner is in the tour: one short bar per page, purple up to the page showing. */
@Composable
private fun Steps(count: Int, current: Int, modifier: Modifier = Modifier) {
    Row(modifier.semantics { contentDescription = "Page ${current + 1} of $count" }, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(count) { i ->
            val c by animateColorAsState(if (i <= current) Ella.purple else Ella.inkA(0.10f), label = "step")
            Box(Modifier.weight(1f).height(6.dp).clip(CircleShape).background(c))
        }
    }
}

/**
 * Choose an interest: most practice sentences then come from it. First run after the tour; later from Settings or
 * the Home card ([again]).
 */
@Composable
fun ThemeScreen(vm: AppViewModel, again: Boolean) {
    val lang = vm.language
    var pick by remember { mutableStateOf(vm.theme?.id) }
    Column(Modifier.fillMaxSize().background(Ella.bg)) {
        if (again) TopBar("Your interest", null, onBack = { vm.back() })
        else Ask("What do you like?", "Most practice sentences will be about it, a few about other things. The grammar is the same.") {
            EllaSays("I'll make your practice sentences about it.", mood = EllaMood.HAPPY, size = 84.dp)
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).paned().padding(horizontal = gutter, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TileGrid(vm.course.themes, phone = 1, min = 320.dp) { t, m ->
                val on = t.id == pick
                Row(
                    m.fillMaxWidth().press(role = Role.RadioButton) { pick = t.id }.choiceRow(on)
                        .padding(horizontal = 14.dp, vertical = 12.dp).testTag("theme_${t.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // The theme's own emoji is its picture, small on a lilac disc.
                    Box(Modifier.size(44.dp).clip(CircleShape).background(if (on) Ella.white else Ella.lilac), contentAlignment = Alignment.Center) {
                        Txt(t.emoji, sans(22.sp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Txt(t.title, sans(16.sp, FontWeight.Bold), maxLines = 2)
                        Txt(t.blurbIn(lang) ?: t.blurb, sans(13.5.sp, lineHeight = 18.sp), color = Ella.muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.width(12.dp))
                    TickDisc(on)
                }
            }
        }
        Foot {
            PrimaryButton(if (again) "Save" else "Continue", Modifier.testTag("theme_continue"), enabled = pick != null) { vm.chooseTheme(pick, again) }
            if (!again) TextLink("Skip: mix everything", Modifier.padding(top = 6.dp)) { vm.chooseTheme(null, again) }
        }
    }
}

/** Take the short level test, or pick a level. The lessons download meanwhile. */
@Composable
fun LevelScreen(vm: AppViewModel, again: Boolean) {
    Column(Modifier.fillMaxSize().background(Ella.bg)) {
        if (again) TopBar("Your level", null, onBack = { vm.back() })
        else Ask("Where should you start?", null) {
            EllaSays("A 2-minute test finds the lessons you already know. About 4 questions per level.", mood = EllaMood.THINKING, size = 84.dp)
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).paned().padding(horizontal = gutter, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Label("Or choose a level", Modifier.padding(top = 4.dp, bottom = 2.dp))
            TileGrid(vm.course.levels.filter { it.n in vm.course.levelNumbers }, phone = 1, min = 320.dp) { lv, m ->
                val current = lv.n == vm.progress.level
                Row(
                    m.fillMaxWidth().press(role = Role.RadioButton) { vm.chooseLevel(lv.n, "picked") }.choiceRow(current)
                        .padding(horizontal = 14.dp, vertical = 14.dp).testTag("level_${lv.n}"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LevelDisc(lv.n)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Txt(lv.name, display(19.sp, lineHeight = 21.sp))
                        Txt(lv.description, sans(14.sp, lineHeight = 19.sp), color = Ella.muted)
                    }
                    Spacer(Modifier.width(12.dp))
                    TickDisc(current)
                }
            }
            ContentLine(vm)
        }
        Foot { PrimaryButton("Take the level test", Modifier.testTag("level_test"), onClick = vm::startPlacement) }
    }
}

/** One quiet line saying whether the lessons are downloaded. */
@Composable
fun ContentLine(vm: AppViewModel) {
    val s = vm.contentStatus
    if (s.message.isBlank()) return
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        if (s.busy) { Spinner(14.dp, Ella.muted); Spacer(Modifier.width(8.dp)) }
        Note(s.message, align = TextAlign.Center, size = 13f)
    }
}

/** A small turning arc: work in progress. */
@Composable
private fun Spinner(size: Dp, color: Color) {
    val spin = rememberInfiniteTransition(label = "spinner")
    val angle by spin.animateFloat(0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "angle")
    Canvas(Modifier.size(size).graphicsLayer { rotationZ = angle }) {
        val w = 2.dp.toPx()
        drawArc(color, 0f, 270f, false, topLeft = androidx.compose.ui.geometry.Offset(w / 2, w / 2),
            size = androidx.compose.ui.geometry.Size(this.size.width - w, this.size.height - w), style = Stroke(w, cap = StrokeCap.Round))
    }
}

@Composable
fun PlacementScreen(vm: AppViewModel, test: Placement) {
    @Suppress("UNUSED_VARIABLE") val tick = vm.tick
    if (test.finished) {
        val lv = vm.course.level(test.result)
        Box(Modifier.fillMaxSize().background(Ella.bg)) {
            Column(Modifier.fillMaxSize().statusBarsPadding()) {
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).paned().padding(horizontal = gutter, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                ) {
                    Ella(Modifier.size(200.dp, 104.dp), EllaMood.CHEER, hop = test.result)
                    Spacer(Modifier.height(4.dp))
                    Txt("Start at ${lv.title}", display(30.sp, lineHeight = 33.sp), align = TextAlign.Center)
                    Note(lv.description, align = TextAlign.Center, color = Ella.ink, size = 16f)
                    Note("Earlier lessons stay open for revision. You can change level in Settings.", align = TextAlign.Center, size = 14f)
                }
                OnKey { key -> (key == "Enter").also { if (it) vm.chooseLevel(test.result, "test") } }
                Foot { PrimaryButton("Start learning", Modifier.testTag("start_learning")) { vm.chooseLevel(test.result, "test") } }
            }
            Confetti(test.result)
        }
        return
    }
    val ref = test.current ?: return
    val q = vm.question(ref) ?: run { vm.answerPlacement(test, false); return }
    var picked by remember(ref, test.level) { mutableStateOf<Int?>(null) }
    Column(Modifier.fillMaxSize().background(Ella.bg)) {
        TopBar("Level test", "${vm.course.level(test.level).title} · ${test.pos + 1} of ${test.questions.size}", onBack = { vm.back() })
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).paned().padding(horizontal = gutter, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ChooseQuestion(q, picked) { i -> picked = i }
            TextLink("I don't know this yet", Modifier.align(Alignment.CenterHorizontally).testTag("placement_skip")) { vm.answerPlacement(test, false) }
        }
        OnKey(picked != null) { key -> (key == "Enter").also { if (it) vm.answerPlacement(test, picked == q.answer) } }
        Foot {
            PrimaryButton("Next", Modifier.testTag("placement_next"), enabled = picked != null) { vm.answerPlacement(test, picked == q.answer) }
        }
    }
}
