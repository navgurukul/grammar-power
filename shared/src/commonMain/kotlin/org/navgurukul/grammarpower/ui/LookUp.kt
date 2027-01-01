package org.navgurukul.grammarpower.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import org.navgurukul.grammarpower.domain.CrossApps
import org.navgurukul.grammarpower.LocalHost
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.navgurukul.grammarpower.AppViewModel
import org.navgurukul.grammarpower.data.VerbForm
import org.navgurukul.grammarpower.data.WordNote
import org.navgurukul.grammarpower.domain.LookUp
import org.navgurukul.grammarpower.domain.RuleHit

/** What the Look up tab shows. */
private enum class Part(val label: String) { ALL("All"), RULES("Rules"), VERBS("Verb forms"), PAIRS("Confused words"), MISTAKES("Common mistakes") }

/**
 * Look up: search every lesson's rules, the verb-forms table, confused word pairs and common mistakes, without
 * starting a lesson.
 */
@Composable
fun LookUpTab(vm: AppViewModel) {
    val lang = vm.language
    // Kept in the view model, so a search survives opening a lesson and coming back.
    var query by vm::lookupQuery
    var part by remember { mutableStateOf(Part.entries.firstOrNull { it.name == vm.lookupPart } ?: Part.ALL) }
    LaunchedEffect(part) { vm.lookupPart = part.name }
    val course = vm.course
    val q = query.trim()
    // Searched off the main thread: going through every lesson on each keystroke could freeze slower phones.
    // The last results stay on screen until the new ones are ready.
    var found by remember(course, lang) { mutableStateOf(LookUp.find(course, "", lang)) }
    LaunchedEffect(course, q, lang) { found = withContext(Dispatchers.Default) { LookUp.find(course, q, lang) } }
    val rules = found.rules
    val verbs = found.verbs
    val pairs = found.pairs
    val mistakes = found.mistakes
    BoxWithConstraints {
    val side = if (wide) maxOf(0.dp, (maxWidth - Wide.page) / 2) else 0.dp
    val columns = if (wide) columnsIn(maxWidth - side * 2 - gutter * 2, 330.dp, 10.dp) else 1
    // Beside each other, cards get their margins from the row.
    val cell = if (columns == 1) Modifier.padding(horizontal = gutter, vertical = 5.dp) else Modifier
    val pad = Modifier.padding(horizontal = gutter, vertical = 5.dp)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = side, end = side, bottom = pageEnd)) {
        item { Header(vm, "Look up") }
        item { SearchField(query, { query = it }, Modifier.padding(horizontal = gutter).padding(top = 8.dp, bottom = 4.dp)) }
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = gutter), horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(vertical = 6.dp),
            ) {
                items(Part.entries) { p -> PartChip(p.label, p == part, Modifier.testTag("part_${p.name.lowercase()}")) { part = p } }
            }
        }
        when {
            part == Part.ALL && q.isEmpty() -> {
                rows(Part.entries.drop(1), columns.coerceAtMost(2), key = { it.name }) { p, m ->
                    val at = m.then(cell)
                    when (p) {
                        Part.RULES -> Entry(at, EllaIcons.book, Ella.purple, Ella.lilac, "Rules", "All ${course.topics.size} lessons") { part = Part.RULES }
                        Part.VERBS -> Entry(at, EllaIcons.again, Ella.blue, Ella.blueWash, "Verb forms", "${course.verbs.size} verbs: go, went, gone") { part = Part.VERBS }
                        Part.PAIRS -> Entry(at, EllaIcons.bubble, Ella.orange, Ella.orangeWash, "Confused words", "${course.words.count { !it.isMistake }} pairs: since / for, say / tell") { part = Part.PAIRS }
                        else -> Entry(at, EllaIcons.close, Ella.pink, Ella.missWash, "Common mistakes", "${course.words.count { it.isMistake }} slips: discuss about, revert back") { part = Part.MISTAKES }
                    }
                }
            }
            part == Part.ALL -> {
                val total = rules.size + verbs.size + pairs.size + mistakes.size
                if (total == 0) item { Nothing(pad, q) }
                // Searching a verb form (went, written) wants its table first; other searches put the word notes first.
                val verbFirst = verbs.firstOrNull()?.forms?.any { f -> f.split('/').any { LookUp.norm(it) == LookUp.norm(q) } } == true
                if (verbFirst) { item { Head(pad, "Verb forms", verbs.size) }; items(verbs.take(8), key = { "v" + it.base + it.example.hashCode() }) { VerbRow(vm, it, pad) } }
                if (pairs.isNotEmpty()) { item { Head(pad, "Confused words", pairs.size) }; rows(pairs.take(5), columns, key = { "p" + it.id }) { n, m -> WordCard(vm, n, m.then(cell)) } }
                if (mistakes.isNotEmpty()) { item { Head(pad, "Common mistakes", mistakes.size) }; rows(mistakes.take(5), columns, key = { "m" + it.id }) { n, m -> WordCard(vm, n, m.then(cell)) } }
                if (!verbFirst && verbs.isNotEmpty()) { item { Head(pad, "Verb forms", verbs.size) }; items(verbs.take(8), key = { "v" + it.base + it.example.hashCode() }) { VerbRow(vm, it, pad) } }
                if (rules.isNotEmpty()) { item { Head(pad, "Rules", rules.size) }; rows(rules.take(10), columns, key = { "r" + it.topic.id }) { r, m -> RuleCard(vm, r, m.then(cell)) } }
            }
            part == Part.RULES && q.isEmpty() -> {
                course.levelNumbers.forEach { n ->
                    item { LevelHead(pad, n, course.level(n).title) }
                    rows(course.inLevel(n), columns, key = { "t" + it.id }) { t, m -> RuleCard(vm, RuleHit(t, null), m.then(cell), showLevel = false) }
                }
            }
            part == Part.RULES -> { if (rules.isEmpty()) item { Nothing(pad, q) }; rows(rules, columns, key = { "r" + it.topic.id }) { r, m -> RuleCard(vm, r, m.then(cell)) } }
            part == Part.VERBS -> {
                if (verbs.isEmpty()) item { Nothing(pad, q) } else item {
                    Row(Modifier.padding(start = gutter + 16.dp, end = gutter + 16.dp, top = 8.dp, bottom = 2.dp)) {
                        listOf("Base", "Past", "Third form").forEach { Label(it, Modifier.weight(1f)) }
                    }
                }
                items(verbs, key = { "v" + it.base + it.example.hashCode() }) { VerbRow(vm, it, pad) }
            }
            else -> {
                val list = if (part == Part.PAIRS) pairs else mistakes
                if (list.isEmpty()) item { Nothing(pad, q) }
                rows(list, columns, key = { it.id }) { n, m -> WordCard(vm, n, m.then(cell)) }
            }
        }
    }
    }
}

/** Ella's search field: a white pill with the search glyph, and a clear button once something is typed. */
@Composable
private fun SearchField(query: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    var focused by remember { mutableStateOf(false) }
    BasicTextField(
        query, onChange,
        modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused }.testTag("lookup_search"),
        singleLine = true, textStyle = sans(16.sp), cursorBrush = SolidColor(Ella.purple),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        decorationBox = { inner ->
            Row(
                Modifier.fillMaxWidth().height(50.dp).clip(CircleShape).background(Ella.white)
                    .border(if (focused) 2.dp else 1.5.dp, if (focused) Ella.purple else Ella.edge, CircleShape).padding(start = 16.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EllaIcon(EllaIcons.search, 20.dp, Ella.muted)
                Spacer(Modifier.width(10.dp))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) Txt("since, went, discuss about…", sans(16.sp), color = Ella.inkA(0.4f), maxLines = 1)
                    inner()
                }
                if (query.isNotEmpty()) RoundButton(EllaIcons.close, "Clear", Modifier.size(36.dp)) { onChange("") }
            }
        },
    )
}

/** A section pill: purple when it is the one showing. */
@Composable
private fun PartChip(label: String, sel: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.height(38.dp).press(role = Role.Tab, onClick = onClick).semantics { selected = sel }.clip(CircleShape)
            .background(if (sel) Ella.purple else Ella.white)
            .then(if (sel) Modifier else Modifier.border(1.5.dp, Ella.edge, CircleShape))
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) { Txt(label, sans(13.5.sp, FontWeight.Bold), color = if (sel) Ella.white else Ella.ink, maxLines = 1) }
}

/** One part of Look up, before a search: a coloured disc with Ella's glyph, a name, one line, and a chevron. */
@Composable
private fun Entry(m: Modifier, icon: EllaIconData, tint: Color, wash: Color, title: String, sub: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(Dims.cardRadius)
    Row(
        m.fillMaxWidth().press(onClick = onClick).clip(shape).background(Ella.white).border(1.5.dp, Ella.hairline, shape)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(wash), contentAlignment = Alignment.Center) { EllaIcon(icon, 22.dp, tint) }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Txt(title, sans(16.sp, FontWeight.Bold))
            Txt(sub, sans(13.5.sp, lineHeight = 18.sp), color = Ella.muted)
        }
        Spacer(Modifier.width(10.dp))
        EllaIcon(EllaIcons.chevron, 16.dp, Ella.inkA(0.35f))
    }
}

@Composable
private fun Head(m: Modifier, title: String, count: Int?) {
    Row(m.padding(top = 12.dp), verticalAlignment = Alignment.Bottom) {
        Txt(title, display(19.sp, lineHeight = 21.sp), Modifier.weight(1f))
        if (count != null) Txt("$count", sans(14.sp, FontWeight.SemiBold), color = Ella.muted)
    }
}

/** A level's heading in the full list of rules: its coloured number and its name. */
@Composable
private fun LevelHead(m: Modifier, n: Int, title: String) {
    Row(m.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        LevelDisc(n, size = 28.dp)
        Spacer(Modifier.width(10.dp))
        Txt(title.substringAfter("· ").ifBlank { title }, display(19.sp, lineHeight = 21.sp), Modifier.weight(1f))
    }
}

@Composable
private fun Nothing(m: Modifier, q: String) {
    Note("Nothing found for “$q”. Try one word, like since, went or advice.", m.fillMaxWidth().padding(top = 20.dp), align = TextAlign.Center)
}

@Composable
private fun RuleCard(vm: AppViewModel, hit: RuleHit, m: Modifier, showLevel: Boolean = true) {
    val t = hit.topic
    Panel(m.testTag("rule_${t.id}"), onClick = { vm.openLesson(t.id) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (showLevel) { LevelDisc(t.level, size = 24.dp); Spacer(Modifier.width(10.dp)) }
            Txt(t.title, sans(16.sp, FontWeight.Bold), Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.width(8.dp))
            EllaIcon(EllaIcons.chevron, 16.dp, Ella.inkA(0.35f))
        }
        val b = hit.block
        if (b == null) {
            Note(t.summary, Modifier.padding(top = 4.dp), size = 14f)
        } else {
            Txt(emphasise(b.en, Ella.purple), sans(15.sp, lineHeight = 21.sp), Modifier.padding(top = 6.dp))
            b.inLang(vm.language)?.let { Note(it, Modifier.padding(top = 2.dp), size = 14f) }
        }
    }
}

@Composable
private fun VerbRow(vm: AppViewModel, v: VerbForm, m: Modifier) {
    var open by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(20.dp)
    Column(
        m.fillMaxWidth().press { open = !open }.clip(shape).background(Ella.white).border(1.5.dp, Ella.hairline, shape)
            .padding(horizontal = 16.dp, vertical = 12.dp).testTag("verb_${v.base}"),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val form = sans(16.sp, FontWeight.Bold)
            Txt(v.base, form, Modifier.weight(1f))
            Txt(v.past, form, Modifier.weight(1f), color = if (v.irregular) Ella.purple else Ella.ink)
            Txt(v.pp, form, Modifier.weight(1f), color = if (v.irregular) Ella.purple else Ella.ink)
        }
        v.meaningIn(vm.language)?.let { Note(it, Modifier.padding(top = 2.dp), size = 14f) }
        if (open) {
            Txt("-ing: ${v.ing}   ·   he / she / it: ${v.s}", sans(14.sp), Modifier.padding(top = 8.dp))
            if (v.example.isNotBlank()) Example(v.example, Modifier.padding(top = 6.dp)) { vm.say(v.example) }
        }
    }
}

/** A sentence to hear: the words, and Ella's speaker beside them. */
@Composable
private fun Example(text: String, modifier: Modifier = Modifier, bar: Color? = null, onSay: () -> Unit) {
    Row(modifier.fillMaxWidth().press(onClick = onSay), verticalAlignment = Alignment.CenterVertically) {
        if (bar != null) { Box(Modifier.width(3.dp).height(18.dp).clip(CircleShape).background(bar)); Spacer(Modifier.width(10.dp)) }
        Txt(text, sans(15.sp, lineHeight = 21.sp), Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        SayButton(onSay, desc = "Listen", size = 34.dp)
    }
}

/** A wrong or right way to say it, on Ella's pink or green wash. */
@Composable
private fun UsageLine(text: String, right: Boolean, modifier: Modifier = Modifier, onSay: (() -> Unit)? = null) {
    val fg = if (right) Ella.doneText else Ella.missText
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (right) Ella.doneWash else Ella.missWash)
            .padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp).heightIn(min = if (onSay != null) 34.dp else 24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(22.dp).clip(CircleShape).background(fg), contentAlignment = Alignment.Center) {
            EllaIcon(if (right) EllaIcons.tick else EllaIcons.close, 12.dp, Ella.white)
        }
        Spacer(Modifier.width(10.dp))
        Txt(
            text, sans(15.sp, if (right) FontWeight.Bold else FontWeight.Medium).let { if (right) it else it.copy(textDecoration = TextDecoration.LineThrough) },
            Modifier.weight(1f), color = fg,
        )
        if (onSay != null) SayButton(onSay, desc = "Listen", size = 34.dp, light = true)
    }
}

@Composable
private fun WordCard(vm: AppViewModel, n: WordNote, m: Modifier) {
    Panel(m.testTag("word_${n.id}")) {
        Txt(n.title, display(19.sp, lineHeight = 22.sp))
        if (n.isMistake) {
            UsageLine(n.wrong, right = false, Modifier.padding(top = 8.dp))
            UsageLine(n.right, right = true, Modifier.padding(top = 6.dp)) { vm.say(n.right) }
        }
        Txt(emphasise(n.explain, Ella.purple), sans(15.sp, lineHeight = 21.sp), Modifier.padding(top = 8.dp))
        n.explainIn(vm.language)?.let { Txt(emphasise(it, Ella.purple), sans(15.sp, lineHeight = 21.sp), Modifier.padding(top = 2.dp), color = Ella.muted) }
        n.examples.forEach { e -> Example(e, Modifier.padding(top = 6.dp), bar = Ella.orange) { vm.say(e) } }
        vm.course.topic(n.topic)?.let { t ->
            Row(Modifier.padding(top = 8.dp).press { vm.openLesson(t.id) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                EllaIcon(EllaIcons.book, 16.dp, Ella.purple)
                Spacer(Modifier.width(6.dp))
                Txt(t.title, sans(14.sp, FontWeight.Bold), color = Ella.purple, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.width(4.dp))
                EllaIcon(EllaIcons.chevron, 12.dp, Ella.purple)
            }
        }
        val group = CrossApps.wordTopic[n.topic]
        val name = group?.let(CrossApps.wordPowerTopics::get)
        if (name != null && LocalHost.current.hasSisterApps) {
            Row(Modifier.press { vm.openWordPowerAt(group, "look_up") }.padding(vertical = 6.dp).testTag("wordpower_look_up"), verticalAlignment = Alignment.CenterVertically) {
                EllaIcon(EllaIcons.star, 16.dp, Ella.orange)
                Spacer(Modifier.width(6.dp))
                Txt("More ${name.lowercase()} words in Word Power", sans(14.sp, FontWeight.Bold), color = Ella.orangeText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.width(4.dp))
                EllaIcon(EllaIcons.chevron, 12.dp, Ella.orangeText)
            }
        }
    }
}
