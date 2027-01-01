package org.navgurukul.grammarpower.ui

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.navgurukul.grammarpower.AccentVoice
import org.navgurukul.grammarpower.OwnVoice
import org.navgurukul.grammarpower.VoicePick
import org.navgurukul.grammarpower.AppViewModel
import org.navgurukul.grammarpower.LocalHost
import org.navgurukul.grammarpower.PRIVACY_URL
import org.navgurukul.grammarpower.Screen
import org.navgurukul.grammarpower.Tab
import org.navgurukul.grammarpower.data.Topic
import org.navgurukul.grammarpower.domain.Days
import org.navgurukul.grammarpower.domain.Exams
import org.navgurukul.grammarpower.domain.Growth
import org.navgurukul.grammarpower.domain.Milestones
import org.navgurukul.grammarpower.domain.Paper
import org.navgurukul.grammarpower.domain.Practice
import org.navgurukul.grammarpower.domain.Report
import org.navgurukul.grammarpower.domain.Update

/** The four tabs in the floating bar. Settings opens from the round button on Learn, as in Word Power. */
internal val BarTabs = listOf(
    Triple(Tab.LEARN, "Learn", EllaIcons.home),
    Triple(Tab.PRACTICE, "Practice", EllaIcons.practice),
    Triple(Tab.LOOKUP, "Look up", EllaIcons.lookup),
    Triple(Tab.PROGRESS, "Progress", EllaIcons.progress),
)

@Composable
fun HomeScreen(vm: AppViewModel, tab: Tab) {
    Box(Modifier.fillMaxSize().background(Ella.bg)) {
        val pane = when { tab == Tab.SETTINGS && !laptop -> Wide.study; else -> Wide.page }
        CompositionLocalProvider(LocalPane provides pane) {
        if (tab == Tab.SETTINGS) { if (vm.ready) SettingsTab(vm) else LessonsOnTheWay(vm); return@CompositionLocalProvider }
        val phone = !wide // on a wide window the side bar takes the tab bar's place
        val lift = TabBarLift
        // A page ends halfway down the tab bar: it slides behind the bar's top, and nothing of it shows below the bar.
        Box(Modifier.fillMaxSize().padding(bottom = if (phone) lift + TabBarHeight / 2 else 0.dp).clipToBounds()) {
            if (!vm.ready) HomeOnTheWay(vm, tab) else when (tab) {
                Tab.LEARN -> LearnTab(vm)
                Tab.PRACTICE -> PracticeTab(vm)
                Tab.LOOKUP -> LookUpTab(vm)
                Tab.PROGRESS -> ProgressTab(vm)
                Tab.SETTINGS -> Unit
            }
        }
        if (phone) TabBar(BarTabs, tab, Modifier.align(Alignment.BottomCenter).padding(bottom = lift), tag = { "tab_${it.name.lowercase()}" }) { vm.tab(it) }
        }
    }
}

/** A tab's title in Baloo 2, with an optional quiet line under it. On Learn: the streak and the settings button. */
@Composable
internal fun Header(vm: AppViewModel, title: String, sub: String? = null, home: Boolean = false) {
    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(start = gutter, end = if (wide) gutter else 16.dp, top = if (wide) 28.dp else 14.dp, bottom = if (wide) 16.dp else 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Txt(title, if (wide) display(36.sp, lineHeight = 38.sp) else display(30.sp, lineHeight = 32.sp))
            if (!sub.isNullOrBlank()) Txt(sub, sans(14.sp, FontWeight.SemiBold), color = Ella.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (home) {
            StreakPill(vm.streak, Modifier.testTag("streak"))
            if (!wide) { // the side bar has it
                Spacer(Modifier.width(8.dp))
                RoundButton(EllaIcons.settings, "Settings", Modifier.testTag("tab_settings")) { vm.tab(Tab.SETTINGS) }
            }
        }
    }
}

internal const val ON_THE_WAY = "Getting your lessons ready…"

/** A tab while the lessons are still being read: its title, and on Learn Ella too, where they will be a moment later. */
@Composable
private fun HomeOnTheWay(vm: AppViewModel, tab: Tab) {
    Column(Modifier.fillMaxSize()) {
        val sub = if (vm.noRoom) null else ON_THE_WAY
        if (tab == Tab.LEARN) {
            Header(vm, "Namaste!", sub, home = true)
            Ella(Modifier.padding(top = 14.dp).width(132.dp).height(66.dp).align(Alignment.CenterHorizontally).offset(y = 3.dp))
        } else Header(vm, tab.label, sub)
        if (vm.noRoom) NoRoom(vm)
    }
}

/** Too little memory for the lessons: what to do about it. */
@Composable
private fun NoRoom(vm: AppViewModel) {
    Column(Modifier.fillMaxWidth().padding(horizontal = Dims.gutter, vertical = 20.dp), Arrangement.spacedBy(16.dp), Alignment.CenterHorizontally) {
        Note("Your phone is low on memory, so the lessons can't open. Close some other apps, then try again.", align = TextAlign.Center)
        PrimaryButton("Try again", Modifier.testTag("read_again")) { vm.reloadCourse() }
    }
}

/** Any other screen that needs the lessons, while they are still being read. */
@Composable
internal fun LessonsOnTheWay(vm: AppViewModel) {
    Column(Modifier.fillMaxSize().background(Ella.bg), Arrangement.Center, Alignment.CenterHorizontally) {
        Ella(Modifier.width(132.dp).height(66.dp))
        if (vm.noRoom) NoRoom(vm) else Note(ON_THE_WAY, Modifier.padding(top = 12.dp), align = TextAlign.Center)
    }
}

/** Space under a tab page's last card, so it rests above the floating bar. */
private val PageEnd: PaddingValues @Composable get() = PaddingValues(bottom = pageEnd)

@Composable
private fun LearnTab(vm: AppViewModel) {
    val p = vm.progress
    val next = Practice.nextTopic(vm.course, p)
    val fresh = p.best.isEmpty() && p.answered == 0
    val (done, inLevel) = Practice.levelProgress(vm.course, p)
    val level = vm.course.level(p.level.coerceAtLeast(1))
    val host = LocalHost.current
    val tip = Practice.tipOfTheDay(vm.course, Days.today())
    @Composable
    fun Extras() {
        vm.update?.let { UpdateCard(it) }
        if (vm.askRating) RateCard(vm)
        if (p.theme == null && !fresh) ThemeCard(vm)
    }
    BoxWithConstraints {
    val side = if (wide) maxOf(0.dp, (maxWidth - Wide.page) / 2) else 0.dp
    val columns = if (wide) columnsIn(maxWidth - side * 2 - gutter * 2, 300.dp, 10.dp) else 1
    // The tip sits beside today's practice only where both fit well; Ella peeks in only where she leaves room for the words.
    val beside = laptop && maxWidth >= 960.dp
    val ella = maxWidth >= 640.dp
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = side, end = side, bottom = pageEnd)) {
        item { Header(vm, "Namaste!", "${level.title} · $done of $inLevel lessons done", home = true) }
        item {
            if (beside) Row(Modifier.padding(horizontal = gutter).height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                Column(Modifier.weight(1.7f)) { TodayCard(vm, next, ella, Modifier.weight(1f, fill = true)); Extras() }
                tip?.let { (t, words) -> TipCard(vm, t, words, Modifier.weight(1f).fillMaxHeight()) }
            } else Column(Modifier.padding(horizontal = gutter)) {
                // Ella peeks over today's practice, as she stands over her cards in the Ella app. Tap her and she hops.
                if (!wide) {
                    var pokes by remember { mutableStateOf(0) }
                    Ella(Modifier.padding(top = 14.dp).width(132.dp).height(66.dp).align(Alignment.CenterHorizontally).offset(y = 3.dp), hop = pokes) { pokes++ }
                }
                TodayCard(vm, next, ella)
                Extras()
                tip?.let { (t, words) -> Spacer(Modifier.height(12.dp)); TipCard(vm, t, words) }
            }
        }
        // The learner's own level first, then harder levels, then easier ones for revision.
        val levels = vm.course.levelNumbers
        val ordered = levels.filter { it >= p.level } + levels.filter { it < p.level }
        ordered.forEach { n ->
            val topics = vm.course.inLevel(n)
            val lv = vm.course.level(n)
            item(key = "l-$n") {
                Row(Modifier.padding(horizontal = gutter).padding(top = 24.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    LevelDisc(n, size = 30.dp)
                    Spacer(Modifier.width(10.dp))
                    Txt(lv.title.substringAfter("· ").ifBlank { lv.title }, display(21.sp, lineHeight = 23.sp), Modifier.weight(1f))
                    Txt(
                        when { n == p.level -> "Your level · "; n < p.level -> "Revise · "; else -> "" } + "${topics.count { p.passed(it.id) }}/${topics.size}",
                        sans(13.5.sp, FontWeight.SemiBold), color = Ella.muted,
                    )
                }
            }
            rows(topics, columns, key = { it.id }) { t, m -> TopicRow(vm, t, isNext = t.id == next?.id, level = n, if (columns == 1) m.padding(horizontal = gutter, vertical = 4.dp) else m) { vm.openLesson(t.id) } }
        }
        if (host.hasSisterApps) item { Column(Modifier.padding(horizontal = gutter)) { SisterApps(vm) } }
    }
    }
}

/** Today's practice, or the first lesson. On a wide window Ella peeks over the card's foot, inside it. */
@Composable
private fun TodayCard(vm: AppViewModel, next: Topic?, ella: Boolean, modifier: Modifier = Modifier) {
    val p = vm.progress
    val fresh = p.best.isEmpty() && p.answered == 0
    val due = p.due(vm.now()).size
    @Composable
    fun Words() {
                if (fresh && next != null) {
                    Label("Your first lesson")
                    Spacer(Modifier.height(6.dp))
                    Txt(next.title, display(26.sp, lineHeight = 28.sp))
                    next.titleIn(vm.language)?.let { Note(it, Modifier.padding(top = 2.dp)) }
                    Spacer(Modifier.height(14.dp))
                    PrimaryButton("Start lesson", Modifier.testTag("start_lesson")) { vm.openLesson(next.id) }
                } else {
                    Label("Today's practice")
                    Spacer(Modifier.height(6.dp))
                    Txt(
                        when {
                            p.mistakes.isNotEmpty() -> "${p.mistakes.size} to fix · ${Practice.DAILY_SIZE} questions"
                            due > 0 -> "$due to review · ${Practice.DAILY_SIZE} questions"
                            else -> "${Practice.DAILY_SIZE} questions"
                        },
                        display(26.sp, lineHeight = 28.sp), Modifier.testTag("today_title"),
                    )
                    Note(vm.theme?.let { "About 5 minutes, with sentences about ${it.title.lowercase()}." } ?: "About 5 minutes. Mistakes come first.", Modifier.padding(top = 2.dp))
                    Spacer(Modifier.height(14.dp))
                    PrimaryButton(if (p.lastDay == Days.today()) "Practise again" else "Start practice", Modifier.testTag("daily")) { vm.startDaily() }
                    if (next != null) NextLessonRow(next.title) { vm.openLesson(next.id) }
                }
    }
    if (!wide) Panel(modifier.testTag("today")) { Words() }
    else Row(
        modifier.fillMaxWidth().clip(Corner).background(Ella.white).border(1.5.dp, Ella.hairline, Corner).testTag("today"),
        verticalAlignment = Alignment.Bottom,
    ) {
        Column(Modifier.weight(1f).padding(28.dp)) { Words() }
        if (ella) {
            var pokes by remember { mutableStateOf(0) }
            Ella(Modifier.padding(end = 28.dp).size(190.dp, 95.dp), hop = pokes) { pokes++ }
        }
    }
}

/** A newer version of the app is out (Windows, which no store updates): what's new and where to get it. */
@Composable
private fun UpdateCard(u: Update) {
    val host = LocalHost.current
    Spacer(Modifier.height(12.dp))
    Panel(color = Ella.lilac, modifier = Modifier.testTag("update")) {
        Txt("A new version is ready", sans(16.sp, FontWeight.Bold), color = Ella.purpleDark)
        if (u.notes.isNotBlank()) Note(u.notes, Modifier.padding(top = 2.dp), color = Ella.ink, size = 14f)
        Spacer(Modifier.height(12.dp))
        PrimaryButton("Download", Modifier.testTag("update_download")) { host.openUrl(u.url) }
    }
}

/** The quiet "Rate on Play" card: after a few opens and finished rounds, until they rate or say "Not now" twice. */
@Composable
private fun RateCard(vm: AppViewModel) {
    Spacer(Modifier.height(12.dp))
    Panel(color = Ella.lilac, modifier = Modifier.testTag("rate_card")) {
        Txt("Enjoying Grammar Power?", sans(16.sp, FontWeight.Bold), color = Ella.purpleDark)
        Note("A rating on Google Play helps other learners find it. It takes a few seconds.", Modifier.padding(top = 2.dp), color = Ella.ink, size = 14f)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SecondaryButton("Not now", Modifier.weight(1f).testTag("rate_not_now")) { vm.rateNotNow() }
            PrimaryButton("Rate on Play", Modifier.weight(1f).testTag("rate_play")) { vm.rateFromCard() }
        }
    }
}

/** The quiet link under today's practice: the lesson that comes next. */
@Composable
private fun NextLessonRow(title: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(top = 10.dp).press(onClick = onClick).clip(RoundedCornerShape(16.dp)).background(Ella.cardWash)
            .padding(horizontal = 14.dp, vertical = 11.dp).testTag("next_lesson"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Label("Next lesson")
            Txt(title, sans(15.sp, FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        EllaIcon(EllaIcons.chevron, 16.dp, Ella.purple)
    }
}

/** For learners who set up the app before themes existed: one card inviting them to pick an interest. */
@Composable
private fun ThemeCard(vm: AppViewModel) {
    Spacer(Modifier.height(12.dp))
    Panel(color = Ella.lilac, onClick = { vm.go(Screen.Themes(again = true)) }, modifier = Modifier.testTag("theme_card")) {
        Txt("Practise with what you like", sans(16.sp, FontWeight.Bold), color = Ella.purpleDark)
        Note("Cricket, cooking, AI, movies... Pick one and most sentences come from it.", Modifier.padding(top = 2.dp), color = Ella.ink, size = 14f)
    }
}

@Composable
private fun TipCard(vm: AppViewModel, t: Topic, tip: String, modifier: Modifier = Modifier) {
    val share = rememberShare()
    Panel(onClick = { vm.openLesson(t.id) }, modifier = modifier.testTag("tip")) {
        Label("Tip of the day")
        Txt(emphasise(tip, Ella.purple), sans(16.sp, lineHeight = 23.sp), Modifier.padding(top = 8.dp))
        Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Txt(t.title, sans(13.5.sp, FontWeight.SemiBold), Modifier.weight(1f), color = Ella.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            ShareButton("Share this tip", Modifier.testTag("share_tip")) { share(Growth.tip(t.title, tip)) }
        }
    }
}

@Composable
private fun TopicRow(vm: AppViewModel, t: Topic, isNext: Boolean, level: Int, modifier: Modifier, onClick: () -> Unit) {
    val passed = vm.progress.passed(t.id)
    val look = LevelLook.of(level)
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier.fillMaxWidth().press(onClick = onClick).clip(shape)
            .background(Ella.white).border(if (isNext) 2.dp else 1.5.dp, if (isNext) Ella.purple else Ella.hairline, shape)
            .padding(horizontal = 14.dp, vertical = 12.dp).testTag("topic_${t.id}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(if (passed) look.color else look.tint), contentAlignment = Alignment.Center) {
            if (passed) EllaIcon(EllaIcons.tick, 18.dp, Ella.white) else Txt("${t.order}", display(16.sp), color = look.label)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Txt(t.title, sans(16.sp, FontWeight.Bold), maxLines = 2, overflow = TextOverflow.Ellipsis)
            Txt(t.titleIn(vm.language) ?: t.summary, sans(13.5.sp), color = Ella.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        when {
            isNext -> Chip("Next", bg = Ella.purple, fg = Ella.white)
            vm.progress.best.containsKey(t.id) -> Stars(vm.progress.stars(t.id), 14)
        }
    }
}

/**
 * NavGurukul's other apps, carrying on from the learner's latest lesson: Ella to say its words out loud, and the
 * Word Power topic that goes with it (or with the learner's interest).
 */
@Composable
fun SisterApps(vm: AppViewModel) {
    val latest = vm.course.topics.lastOrNull { it.id in vm.progress.best }
    SectionTitle("Keep going")
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SpeakWithElla(vm, latest, "home")
        WordsInWordPower(vm, vm.wordPowerTopicFor(latest?.id), wordPowerWhy(vm, latest), "home", orGeneral = true)
    }
}

/** A row that starts something: a coloured disc with Ella's glyph, a name, one line, and a chevron. */
@Composable
private fun ModeRow(
    title: String, sub: String, icon: EllaIconData, tint: Color, wash: Color, modifier: Modifier = Modifier,
    enabled: Boolean = true, trailing: @Composable () -> Unit = { EllaIcon(EllaIcons.chevron, 16.dp, Ella.inkA(0.35f)) }, onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(Dims.cardRadius)
    Row(
        modifier.fillMaxWidth().press(enabled, onClick = onClick).clip(shape).background(Ella.white).border(1.5.dp, Ella.hairline, shape)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(if (enabled) wash else Ella.lockedWash), contentAlignment = Alignment.Center) {
            EllaIcon(icon, 22.dp, if (enabled) tint else Ella.inkA(0.3f))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Txt(title, sans(16.sp, FontWeight.Bold), color = if (enabled) Ella.ink else Ella.muted)
            Txt(sub, sans(13.5.sp, lineHeight = 18.sp), color = Ella.muted)
        }
        Spacer(Modifier.width(10.dp))
        trailing()
    }
}

@Composable
private fun PracticeTab(vm: AppViewModel) {
    val p = vm.progress
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).paned().padding(PageEnd)) {
        Header(vm, "Practice")
        Column(Modifier.padding(horizontal = gutter), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (vm.course.partial) Column(Modifier.padding(bottom = 6.dp).testTag("fewer_questions"), Arrangement.spacedBy(8.dp)) {
                Note(if (vm.reading) ON_THE_WAY else "Your phone is low on memory, so there are fewer questions for now. Every lesson is here. To get them all, close some other apps and try again.")
                if (!vm.reading) SmallButton("Try again", Modifier.testTag("read_again")) { vm.reloadCourse() }
            }
            val modes = 360.dp // the narrowest a row gets beside another
            TileGrid(listOf(0, 1), phone = 1, min = modes) { i, m -> if (i == 0) ModeRow("Today's practice", "${Practice.DAILY_SIZE} questions, mistakes first", EllaIcons.again, Ella.purple, Ella.lilac, m.testTag("practice_daily")) { vm.startDaily() }
            else ModeRow(
                "Tricky questions", if (p.mistakes.isEmpty()) "None yet. Wrong answers collect here." else "${p.mistakes.size} to fix",
                EllaIcons.practice, Ella.pink, Ella.missWash, m.testTag("practice_tricky"), enabled = p.mistakes.isNotEmpty(),
            ) { vm.startMistakes() } }

            val upTo = Exams.upToLevel(vm.course, p.level.coerceAtLeast(1))
            SectionTitle("Mock tests", "Timed · levels 1-$upTo")
            TileGrid(Paper.entries, phone = 1, min = modes) { paper, m ->
                ModeRow(
                    paper.title, paper.blurb, EllaIcons.clock, Ella.orange, Ella.orangeWash, m.testTag("paper_${paper.id}"),
                    trailing = { p.examBest[paper.id]?.let { Chip("Best $it%", bg = Ella.orangeWash, fg = Ella.orangeText) } ?: EllaIcon(EllaIcons.chevron, 16.dp, Ella.inkA(0.35f)) },
                ) { vm.startExam(paper) }
            }

            SectionTitle("Grammar tests", "No clock")
            ModeRow("All lessons", "20 mixed questions from all ${vm.course.topics.size} lessons", EllaIcons.book, Ella.green, Ella.doneWash, Modifier.testTag("test_all")) { vm.startTest(null) }
            TileGrid(vm.course.levelNumbers, phone = 1, min = modes) { n, m ->
                val lv = vm.course.level(n)
                val look = LevelLook.of(n)
                ModeRow(lv.title, "20 questions", EllaIcons.book, look.color, look.tint, m.testTag("test_$n")) { vm.startTest(n) }
            }
        }
    }
}

@Composable
private fun ProgressTab(vm: AppViewModel) {
    val share = rememberShare()
    val p = vm.progress
    val total = vm.course.topics.size
    val badges = Milestones.of(p, total)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).paned().padding(PageEnd)) {
        Header(vm, "Progress")
        Column(Modifier.padding(horizontal = gutter), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            @Composable
            fun Lessons() {
                Panel {
                    Row(Modifier.fillMaxWidth()) {
                        Stat("${p.lessonsDone}/$total", "lessons", Modifier.weight(1f))
                        Stat("${p.mastered}", "mastered", Modifier.weight(1f))
                        Stat("${p.accuracy}%", "right", Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(14.dp))
                    Bar(if (total == 0) 0f else p.lessonsDone.toFloat() / total, color = Ella.green)
                }
            }
            @Composable
            fun Streak() {
                Panel {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StreakFlame(34.dp, lit = vm.streak > 0)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Txt("${vm.streak}-day streak", display(22.sp, lineHeight = 24.sp))
                            val best = maxOf(p.bestStreak, p.streak)
                            Txt("Best: $best day${if (best == 1) "" else "s"}", sans(14.sp, FontWeight.SemiBold), color = Ella.muted)
                        }
                        if (vm.streak > 1) ShareButton("Share my streak") { share(Growth.streak(vm.streak, p.lessonsDone)) }
                    }
                    Spacer(Modifier.height(14.dp))
                    // Four weeks, one row each, oldest first.
                    Days.lastN(28).chunked(7).forEach { week ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            week.forEach { d -> Box(Modifier.weight(1f).height(22.dp).clip(RoundedCornerShape(7.dp)).background(if (d in p.days) Ella.orange else Ella.inkA(0.06f))) }
                        }
                    }
                    Label("Last 4 weeks", Modifier.padding(top = 8.dp))
                }
            }
            @Composable
            fun WorkOn() {
                val work = Report.toWorkOn(vm.course, p)
                if (work.isNotEmpty()) {
                    SectionTitle("Lessons to work on")
                    Panel(modifier = Modifier.testTag("work_on")) {
                        work.forEachIndexed { i, (t, wrong) ->
                            if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(Ella.hairline))
                            Row(Modifier.fillMaxWidth().press { vm.openLesson(t.id) }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Txt(t.title, sans(16.sp, FontWeight.Bold))
                                    Txt(if (wrong > 0) "$wrong to fix" else "Best ${p.best[t.id] ?: 0}%, not passed yet", sans(13.5.sp), color = Ella.muted)
                                }
                                EllaIcon(EllaIcons.chevron, 16.dp, Ella.inkA(0.35f))
                            }
                        }
                    }
                }
            }
            if (wide) Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) { Lessons(); WorkOn() }
                Column(Modifier.weight(1f)) { Streak() }
            } else { Lessons(); Streak(); WorkOn() }

            SectionTitle("Badges", "${badges.count { it.earned }}/${badges.size}")
            TileGrid(badges, phone = 3, min = 130.dp, gap = if (wide) 12.dp else 8.dp, rowGap = 12.dp) { m, cell ->
                        val shape = RoundedCornerShape(20.dp)
                        Column(
                            cell.height(112.dp).press(enabled = m.earned) { share(Growth.badge(m, p.lessonsDone)) }
                                .clip(shape).background(if (m.earned) Ella.sunWash else Ella.white)
                                .then(if (m.earned) Modifier else Modifier.border(1.5.dp, Ella.hairline, shape)).padding(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(Modifier.size(38.dp).clip(CircleShape).background(if (m.earned) Ella.sun else Ella.lockedWash), contentAlignment = Alignment.Center) {
                                EllaIcon(if (m.earned) EllaIcons.star else EllaIcons.lock, 20.dp, if (m.earned) Ella.white else Ella.inkA(0.3f))
                            }
                            Txt(m.title, sans(12.5.sp, FontWeight.Bold, lineHeight = 15.sp), color = if (m.earned) Ella.ink else Ella.muted, align = TextAlign.Center, maxLines = 2)
                            if (!m.earned) Bar(m.fraction, height = 4.dp, color = Ella.orange)
                        }
            }
            Spacer(Modifier.height(4.dp))
            SecondaryButton("Invite a friend", Modifier.testTag("invite")) { share(Growth.invite(p.lessonsDone)) }
        }
    }
}

private fun hourText(h: Int) = when { h == 0 -> "12 AM"; h < 12 -> "$h AM"; h == 12 -> "12 PM"; else -> "${h - 12} PM" }

private const val WEB_ADDRESS = "grammar.navgurukul.org"
private const val COMPUTER_URL = "https://grammar.navgurukul.org/#computer"

/** Who reads sentences aloud: NavGurukul's own voice, or the phone's Indian or British English. [sample] reads a line in the voice just picked. */
@Composable
private fun AccentRow(v: AccentVoice, sample: () -> Unit) {
    var pick by remember { mutableStateOf(v.pick) }
    var hasIndian by remember { mutableStateOf(true) }
    var own by remember { mutableStateOf(v.ownVoice()) }
    // Checked again every few seconds while Settings is open, so a voice just downloaded shows up.
    LaunchedEffect(v) { while (true) { hasIndian = v.hasIndian(); own = v.ownVoice(); delay(2000) } }
    fun choose(p: VoicePick) { pick = p; v.pick = p; hasIndian = v.hasIndian(); sample() }
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Txt("Voice", sans(16.sp, FontWeight.Bold))
        Txt("Sentences are read by", sans(13.5.sp, lineHeight = 18.sp), color = Ella.muted)
        ChoiceChips(listOf("NavGurukul voice" to (pick == VoicePick.NAVGURUKUL)), "voice", Modifier.padding(top = 8.dp)) { choose(VoicePick.NAVGURUKUL) }
        ChoiceChips(
            listOf("Indian English" to (pick == VoicePick.INDIAN), "British English" to (pick == VoicePick.BRITISH)), "accent", Modifier.padding(top = 6.dp),
        ) { i -> choose(if (i == 1) VoicePick.BRITISH else VoicePick.INDIAN) }
        when {
            pick == VoicePick.NAVGURUKUL && own == OwnVoice.DOWNLOADING ->
                Note("The NavGurukul voice is still downloading. The phone's voice reads until then.", Modifier.padding(top = 8.dp).testTag("own_voice_wait"), size = 13.5f)
            pick == VoicePick.NAVGURUKUL && own == OwnVoice.MISSING ->
                Note("The NavGurukul voice isn't on this phone, so the phone's voice reads.", Modifier.padding(top = 8.dp).testTag("own_voice_missing"), size = 13.5f)
            pick == VoicePick.INDIAN && !hasIndian -> {
                Note("This phone has no Indian English voice yet, so sentences are read in another English voice.", Modifier.padding(top = 8.dp), color = Ella.missText, size = 13.5f)
                TextAction("Get the Indian voice", Modifier.testTag("get_indian_voice")) { v.getIndian() }
            }
        }
    }
}

/** One setting: its name, its value under it, and "Change" on the right. */
@Composable
private fun ValueRow(title: String, value: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(modifier.fillMaxWidth().press(onClick = onClick).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Txt(title, sans(16.sp, FontWeight.Bold))
            Txt(value, sans(13.5.sp, lineHeight = 18.sp), color = Ella.muted)
        }
        Txt("Change", sans(15.sp, FontWeight.Bold), color = Ella.purple)
    }
}

@Composable
private fun Divider() = Box(Modifier.fillMaxWidth().padding(vertical = 6.dp).height(1.dp).background(Ella.hairline))

@Composable
private fun SettingsTab(vm: AppViewModel) {
    val host = LocalHost.current
    val share = rememberShare()
    val p = vm.progress
    var confirmReset by remember { mutableStateOf(false) }
    var pickHour by remember { mutableStateOf(false) }
    var licences by remember { mutableStateOf(false) }
    var sent by remember { mutableStateOf(false) }
    var analytics by remember { mutableStateOf(vm.analyticsOn()) }
    // Bumped when the notification ask is answered, so the "Notifications are off" line is read again.
    var notifAsked by remember { mutableStateOf(0) }
    val ask = host.rememberNotificationAsk { granted -> vm.notifAnswer(granted); vm.setReminder(vm.progress.reminderOn); notifAsked++ }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            TopBar("Settings", onBack = { vm.tab(Tab.LEARN) })
            Column(Modifier.paned().padding(horizontal = gutter).padding(top = if (wide) 16.dp else 8.dp, bottom = 28.dp).padding(WindowBottom), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                @Composable
                fun Learning() {
                    val n = p.level.coerceAtLeast(1)
                    val lv = vm.course.level(n)
                    Panel(modifier = Modifier.testTag("settings_level")) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LevelDisc(n)
                            Spacer(Modifier.width(12.dp))
                            Txt(lv.title, display(20.sp, lineHeight = 22.sp), Modifier.weight(1f))
                        }
                        Note(lv.description, Modifier.padding(top = 8.dp), size = 14f)
                        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            TextAction("Easier", enabled = p.level > (vm.course.levelNumbers.firstOrNull() ?: 1)) { vm.moveLevel(-1) }
                            Spacer(Modifier.width(14.dp))
                            TextAction("Harder", enabled = p.level < (vm.course.levelNumbers.lastOrNull() ?: 1)) { vm.moveLevel(1) }
                            Spacer(Modifier.weight(1f))
                            TextAction("Level test") { vm.go(Screen.Levels(again = true)) }
                        }
                    }
                    Panel {
                        ValueRow("Your interest", vm.theme?.title ?: "Everything mixed", Modifier.testTag("settings_theme")) { vm.go(Screen.Themes(again = true)) }
                        Divider()
                        ValueRow("Explanation language", vm.language.nativeName, Modifier.testTag("settings_language")) { vm.go(Screen.Languages(again = true)) }
                    }
                    Panel {
                        ToggleRow("Read sentences aloud", "After each answer", p.autoSpeak) { vm.setAutoSpeak(it) }
                        Divider()
                        ToggleRow("Slower voice", "Easier to follow", p.slowVoice) { vm.setSlowVoice(it) }
                        (host.voice as? AccentVoice)?.let { v -> Divider(); AccentRow(v) { host.voice.say("This is how sentences will sound.") } }
                    }
                }
                @Composable
                fun App() {
                    if (host.hasReminders) Panel {
                        ToggleRow("Daily reminder", "At ${hourText(p.reminderHour)}, skipped on days you've practised", p.reminderOn, Modifier.testTag("reminder")) { on ->
                            vm.setReminder(on)
                            if (on && !host.canNotify()) ask()
                        }
                        if (p.reminderOn) Row(Modifier.padding(top = 4.dp)) {
                            TextAction("Change time") { pickHour = true }
                            Spacer(Modifier.width(14.dp))
                            TextAction(if (vm.sendingTest) "Sending…" else if (sent) "Sent: check your notifications" else "Send a test", Modifier.testTag("test_reminder"), enabled = !vm.sendingTest) {
                                vm.testReminder { shown -> if (shown) sent = true else host.openNotificationSettings() }
                            }
                        }
                        if (p.reminderOn && notifAsked >= 0 && !host.canNotify()) Note("Notifications are off for Grammar Power. Tap \"Send a test\" to turn them on.", color = Ella.missText, size = 13.5f)
                    }
                    Panel {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Txt("Lessons", sans(16.sp, FontWeight.Bold))
                                Txt("${vm.course.topics.size} lessons, ${vm.course.questionCount} questions", sans(13.5.sp), color = Ella.muted)
                            }
                            // The Windows app carries its lessons and never downloads them, so there is nothing to update.
                            if (host.contentUrl.isNotBlank()) TextAction("Update now", Modifier.testTag("refresh"), enabled = !vm.contentStatus.busy) { vm.refreshContent() }
                        }
                        if (host.contentUrl.isNotBlank()) ContentLine(vm)
                    }
                    if (host.hasAnalytics) Panel {
                        ToggleRow("Share anonymous usage", "Counts like \"lesson finished\" help us improve. Never your answers.", analytics) { analytics = it; vm.setAnalytics(it) }
                    }
                    // Teachers asked for it on a computer or a classroom screen: the web app and the Windows and Linux
                    // downloads exist, but nothing on the phone pointed to them.
                    if (host.deviceNoun == "phone") Panel(modifier = Modifier.testTag("settings_computer")) {
                        Txt("Use Grammar Power on a computer", sans(16.sp, FontWeight.Bold))
                        Note("Free in a web browser at $WEB_ADDRESS, or download it for Windows or Linux. Good on a big screen too.", size = 13.5f)
                        TextAction("See how", Modifier.padding(top = 4.dp)) { host.openUrl(COMPUTER_URL) }
                    }
                    if (host.hasStore) SecondaryButton("Rate Grammar Power") { vm.rateOnStore() }
                    SecondaryButton("Invite a friend") { share(Growth.invite(p.lessonsDone)) }
                    SecondaryButton("Send feedback") { vm.go(Screen.Feedback) }
                }
                if (laptop) Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) { Learning() }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) { App() }
                } else { Learning(); App() }
                Note(
                    "Grammar Power ${vm.version}. Made by NavGurukul, a non-profit. No account, no ads. Your progress stays on this ${host.deviceNoun}.",
                    Modifier.fillMaxWidth().padding(top = 8.dp), align = TextAlign.Center, size = 13f,
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    TextLink("Privacy policy") { host.openUrl(PRIVACY_URL) }
                    Spacer(Modifier.width(18.dp))
                    TextLink("Licences", Modifier.testTag("licences")) { licences = true }
                    Spacer(Modifier.width(18.dp))
                    TextLink("Start over", color = Ella.missText) { confirmReset = true }
                }
            }
        }
        if (confirmReset) ConfirmSheet(
            "Start over?", "This removes all your progress. It can't be undone.", "Yes, start over",
            onConfirm = { confirmReset = false; vm.startOver() }, onDismiss = { confirmReset = false }, cancel = "Keep my progress",
        )
        if (pickHour) Sheet({ pickHour = false }) {
            Txt("Reminder time", display(24.sp))
            (6..23).chunked(3).forEach { row ->
                ChoiceChips(row.map { hourText(it) to (it == p.reminderHour) }, "hour_${row.first()}") { i ->
                    vm.setReminder(true, row[i]); pickHour = false
                    // Setting a time is the moment the learner wants reminders: ask for notifications now if they're off.
                    if (!host.canNotify()) ask()
                }
            }
        }
        if (licences) Sheet({ licences = false }) {
            if (remember { host.licence("voice") }.isNotEmpty()) VoiceLicences(host::licence, host::openUrl)
            Txt("Fonts", display(20.sp), Modifier.padding(top = 12.dp))
            Note("Synonym, by the Indian Type Foundry (Fontshare), is the app's text face. Baloo 2, by Ek Type, is its heading face:", color = Ella.ink, size = 14f)
            val text = remember { runCatching { host.fontLicence() }.getOrDefault("") }
            Txt(text, sans(12.sp, lineHeight = 16.sp), color = Ella.muted)
        }
    }
}

/** Room for Android's own buttons under a screen without the tab bar. */
private val WindowBottom: PaddingValues
    @Composable get() = PaddingValues(bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding())
