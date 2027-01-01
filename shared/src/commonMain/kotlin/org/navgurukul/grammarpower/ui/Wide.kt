package org.navgurukul.grammarpower.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.navgurukul.grammarpower.AppViewModel
import org.navgurukul.grammarpower.Screen
import org.navgurukul.grammarpower.Tab

// Wide windows: a browser, the Windows and Linux app, a tablet. A phone keeps its own layout; everything that differs
// on a wide window goes through this file.

/** How much room the window has. [PHONE]: one column and the floating tab bar. [TABLET]: a slim side bar. [LAPTOP]: a side bar with names, and pages in columns. */
enum class Room { PHONE, TABLET, LAPTOP }

val LocalRoom = compositionLocalOf { Room.PHONE }

/** Whether the window is wider than a phone's. */
internal val wide: Boolean @Composable get() = LocalRoom.current != Room.PHONE
internal val laptop: Boolean @Composable get() = LocalRoom.current == Room.LAPTOP

/** A phone lying on its side is wide but too short for a side bar, so it stays a phone. */
fun roomFor(width: Dp, height: Dp) = when {
    width < 600.dp || height < 480.dp -> Room.PHONE
    width < 1000.dp -> Room.TABLET
    else -> Room.LAPTOP
}

/** Widest a page of cards, a page of settings or text, and a practice get. */
internal object Wide {
    val page = 1160.dp
    val study = 824.dp
    val button = 420.dp
    val sheet = 560.dp
}

/** Keeps a page at most [max] wide, in the middle. Put it after a scroll modifier, so the wheel works in the margins too. */
internal fun Modifier.pane(max: Dp) = fillMaxWidth().wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = max).fillMaxWidth()

/** How wide the page showing gets; its top bar, body and foot all read it through [paned]. */
internal val LocalPane = compositionLocalOf { Wide.study }

/** [pane] at the page's own width on a wide window; nothing on a phone. */
@Composable
internal fun Modifier.paned() = if (wide) pane(LocalPane.current) else this

/** The page's side margin. */
internal val gutter: Dp @Composable get() = if (wide) 32.dp else Dims.gutter

/** Room under a tab's last card (a phone's tab bar floats over it). */
internal val pageEnd: Dp @Composable get() = if (wide) 40.dp else TabBarClearance

/** How many columns of at least [min] fit in [width]. */
fun columnsIn(width: Dp, min: Dp, gap: Dp) = ((width + gap) / (min + gap)).toInt().coerceAtLeast(1)

/** Fills the rows: never more columns than tiles, and four tiles go two by two rather than three and one. */
fun tileColumns(tiles: Int, fit: Int) = if (tiles == 4 && fit == 3) 2 else fit.coerceIn(1, maxOf(1, tiles))

/** Equal tiles in rows: [phone] to a row on a phone, as many as fit at [min] each on a wide window. */
@Composable
internal fun <T> TileGrid(items: List<T>, phone: Int, min: Dp, modifier: Modifier = Modifier, gap: Dp = 10.dp, rowGap: Dp = gap, tile: @Composable (T, Modifier) -> Unit) {
    if (!wide) TileRows(items, phone, gap, rowGap, modifier, sameHeight = false, tile)
    else BoxWithConstraints(modifier.fillMaxWidth()) { TileRows(items, tileColumns(items.size, columnsIn(maxWidth, min, gap)), gap, rowGap, Modifier, sameHeight = true, tile) }
}

@Composable
private fun <T> TileRows(items: List<T>, columns: Int, gap: Dp, rowGap: Dp, modifier: Modifier, sameHeight: Boolean, tile: @Composable (T, Modifier) -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(rowGap)) {
        items.chunked(columns).forEach { row ->
            Row(if (sameHeight) Modifier.height(IntrinsicSize.Max) else Modifier, horizontalArrangement = Arrangement.spacedBy(gap)) {
                row.forEach { tile(it, Modifier.weight(1f).then(if (sameHeight) Modifier.fillMaxHeight() else Modifier)) }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** A lazy list's items, [columns] to a row, each row as tall as its tallest. One to a row, they are plain items. */
internal fun <T> LazyListScope.rows(list: List<T>, columns: Int, key: (T) -> Any, cell: @Composable (T, Modifier) -> Unit) {
    if (columns == 1) items(list, key = key) { cell(it, Modifier) }
    else items(list.chunked(columns), key = { key(it.first()) }) { row ->
        Row(Modifier.padding(horizontal = gutter, vertical = 5.dp).height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            row.forEach { cell(it, Modifier.weight(1f).fillMaxHeight()) }
            repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

/** A question's choices: one under another on a phone, two by two on a wide window. Keys 1, 2, 3… and A, B, C… choose while [enabled]. */
@Composable
internal fun <T> Choices(items: List<T>, enabled: Boolean, onChoose: (T) -> Unit, row: @Composable (Int, T, Modifier) -> Unit) {
    OnKey(enabled) { key -> (key.toIntOrNull()?.minus(1) ?: key.singleOrNull()?.let { it.uppercaseChar() - 'A' })?.let(items::getOrNull)?.let { onChoose(it); true } ?: false }
    if (!wide) items.forEachIndexed { i, o -> row(i, o, Modifier) }
    else Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items.withIndex().chunked(2).forEach { pair ->
            Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { (i, o) -> row(i, o, Modifier.weight(1f).fillMaxHeight()) }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

// ---------------------------------------------------------------- keyboard

/**
 * A computer's keys: "1" to "9" or "A" to "D" choose an answer, "Enter" goes on, "ArrowLeft" and "ArrowRight" turn a lesson's cards. The browser page and the desktop window pass each
 * new press to [press] before the focused control sees it, and drop it if it was used.
 */
object LearnerKeys {
    private val stack = mutableListOf<(String) -> Boolean>()
    internal fun push(h: (String) -> Boolean) { stack += h }
    internal fun remove(h: (String) -> Boolean) { stack -= h }
    /** Whether the learner is moving from control to control with Tab. Then Enter belongs to the control they are on. */
    private var tabbing = false
    internal fun pointed() { tabbing = false }
    /** Returns whether the key did something. */
    fun press(key: String): Boolean {
        if (key == "Tab") tabbing = true else if (key != "Enter") tabbing = false
        return !tabbing && OpenSheets.count == 0 && stack.asReversed().any { it(key) }
    }
}

/** Tells [LearnerKeys] when the learner goes back to the mouse or a finger. */
internal fun Modifier.noticePointer() = pointerInput(Unit) {
    awaitPointerEventScope { while (true) if (awaitPointerEvent(PointerEventPass.Initial).type == PointerEventType.Press) LearnerKeys.pointed() }
}

/** Handles a computer's keys while this is on screen and [enabled]. */
@Composable
internal fun OnKey(enabled: Boolean = true, onKey: (String) -> Boolean) {
    val current = rememberUpdatedState(onKey)
    if (enabled) DisposableEffect(Unit) {
        val h: (String) -> Boolean = { current.value(it) }
        LearnerKeys.push(h)
        onDispose { LearnerKeys.remove(h) }
    }
}

// ---------------------------------------------------------------- side bar

/** Whether the side bar shows beside this screen: everywhere a learner looks around, never in a lesson, a practice, a test or the first steps. */
internal fun hasSideBar(vm: AppViewModel): Boolean = when (val s = vm.screen) {
    is Screen.Home, Screen.Feedback -> true
    is Screen.Languages -> s.again
    is Screen.Themes -> s.again
    is Screen.Levels -> s.again
    else -> false
}

/** The app's places down the left of a wide window, in place of a phone's tab bar. */
@Composable
internal fun SideBar(vm: AppViewModel) {
    val names = laptop
    val tab = (vm.screen as? Screen.Home)?.tab ?: Tab.SETTINGS
    Box(Modifier.fillMaxHeight()) {
        Row(Modifier.fillMaxHeight()) {
            Column(
                Modifier.width(if (names) 240.dp else 92.dp).fillMaxHeight().background(Ella.white).verticalScroll(rememberScrollState())
                    .systemBarsPadding().padding(horizontal = if (names) 16.dp else 8.dp, vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = if (names) Alignment.Start else Alignment.CenterHorizontally,
            ) {
                Row(Modifier.padding(start = if (names) 6.dp else 0.dp, bottom = 22.dp), verticalAlignment = Alignment.CenterVertically) {
                    Ella(Modifier.size(44.dp, 24.dp))
                    if (names) { Spacer(Modifier.width(10.dp)); Txt("Grammar Power", display(20.sp), maxLines = 1) }
                }
                BarTabs.forEach { (t, name, icon) -> SideItem(name, icon, tab == t, "tab_${t.name.lowercase()}") { vm.tab(t) } }
                Spacer(Modifier.height(18.dp))
                SideItem("Settings", EllaIcons.settings, tab == Tab.SETTINGS, "tab_settings") { vm.tab(Tab.SETTINGS) }
            }
            Box(Modifier.width(1.5.dp).fillMaxHeight().background(Ella.hairline))
        }
        // An open sheet dims the side bar with the page, and takes its presses.
        AnimatedVisibility(OpenSheets.count > 0, Modifier.matchParentSize(), enter = fadeIn(), exit = fadeOut()) {
            Box(Modifier.fillMaxSize().background(Ella.inkA(0.38f)).pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } })
        }
    }
}

@Composable
private fun SideItem(name: String, icon: EllaIconData, on: Boolean, tag: String, onClick: () -> Unit) {
    val m = Modifier.fillMaxWidth().press(role = Role.Tab, onClick = onClick).semantics { contentDescription = name; selected = on; role = Role.Tab }
        .clip(RoundedCornerShape(16.dp)).background(if (on) Ella.lilac else Color.Transparent).testTag(tag)
    val fg = if (on) Ella.purpleDark else Ella.inkA(0.72f)
    if (laptop) Row(m.height(48.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        EllaIcon(icon, 22.dp, if (on) Ella.purple else Ella.muted)
        Spacer(Modifier.width(14.dp))
        Txt(name, sans(15.5.sp, if (on) FontWeight.Bold else FontWeight.SemiBold), color = fg, maxLines = 1)
    } else Column(m.padding(vertical = 9.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        EllaIcon(icon, 24.dp, if (on) Ella.purple else Ella.muted)
        Txt(name, sans(11.sp, FontWeight.Bold), color = fg, maxLines = 1)
    }
}
