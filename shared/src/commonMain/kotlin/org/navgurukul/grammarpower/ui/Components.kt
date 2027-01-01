package org.navgurukul.grammarpower.ui

import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Ella's own controls, as Word Power has them (word-power-android shared/.../ui/Components.kt). No Material
// buttons, switches, dialogs or ripples: these sink 2 points when pressed.

// ---------------------------------------------------------------- text

/** Text in one of Ella's styles. */
@Composable
fun Txt(
    text: String, style: TextStyle, modifier: Modifier = Modifier, color: Color = Color.Unspecified,
    align: TextAlign? = null, maxLines: Int = Int.MAX_VALUE, overflow: TextOverflow = TextOverflow.Clip,
) = BasicText(text, modifier, style.merge(TextStyle(color = color, textAlign = align ?: TextAlign.Unspecified)), overflow = overflow, maxLines = maxLines)

@Composable
fun Txt(
    text: AnnotatedString, style: TextStyle, modifier: Modifier = Modifier, color: Color = Color.Unspecified,
    align: TextAlign? = null, maxLines: Int = Int.MAX_VALUE,
) = BasicText(text, modifier, style.merge(TextStyle(color = color, textAlign = align ?: TextAlign.Unspecified)), maxLines = maxLines)

/** A small tracked-out label, upper case: "TODAY'S PRACTICE". */
@Composable
fun Label(text: String, modifier: Modifier = Modifier, color: Color = Ella.muted) = Txt(text.uppercase(), mono(color = color), modifier)

/** Quiet secondary text. */
@Composable
fun Note(text: String, modifier: Modifier = Modifier, color: Color = Ella.muted, align: TextAlign? = null, size: Float = 15f) =
    Txt(text, sans(size.sp, lineHeight = (size * 1.4f).sp), modifier, color = color, align = align)

// ---------------------------------------------------------------- press

/** Ella's press feedback: the control sinks 2 points (or shrinks a little, for round buttons). No ripple. */
@Composable
fun Modifier.press(enabled: Boolean = true, role: Role? = Role.Button, shrink: Boolean = false, onClick: () -> Unit): Modifier {
    val src = remember { MutableInteractionSource() }
    val down by src.collectIsPressedAsState()
    val on = down && enabled
    return this
        .graphicsLayer { if (shrink) { val s = if (on) 0.95f else 1f; scaleX = s; scaleY = s } else translationY = if (on) 2.dp.toPx() else 0f }
        .then(if (enabled) Modifier.pointerHoverIcon(PointerIcon.Hand) else Modifier)
        .clickable(src, indication = null, enabled = enabled, role = role, onClick = onClick)
}

/** A button fills a phone's width; on a wide window it stops at a comfortable size, in the middle. */
@Composable
private fun Modifier.buttonWidth() = if (wide) pane(Wide.button) else fillMaxWidth()

// ---------------------------------------------------------------- buttons

/** The full-width rounded button: Ella's purple, white Synonym bold. */
@Composable
fun PrimaryButton(
    text: String, modifier: Modifier = Modifier, color: Color = Ella.purple, textColor: Color = Ella.white,
    enabled: Boolean = true, icon: EllaIconData? = null, onClick: () -> Unit,
) {
    Row(
        modifier.buttonWidth().heightIn(min = Dims.pill).alpha(if (enabled) 1f else 0.4f)
            .press(enabled, onClick = onClick).clip(CircleShape).background(color).padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        icon?.let { EllaIcon(it, 20.dp, textColor); Spacer(Modifier.width(9.dp)) }
        Txt(text, sans(16.sp, FontWeight.Bold), color = textColor, align = TextAlign.Center)
    }
}

/** The quieter full-width button: white, with a hairline ring. */
@Composable
fun SecondaryButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, icon: EllaIconData? = null, onClick: () -> Unit) {
    Row(
        modifier.buttonWidth().heightIn(min = 50.dp).alpha(if (enabled) 1f else 0.4f)
            .press(enabled, onClick = onClick).clip(CircleShape).background(Ella.white).border(1.5.dp, Ella.edge, CircleShape)
            .padding(horizontal = 20.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        icon?.let { EllaIcon(it, 18.dp, Ella.ink); Spacer(Modifier.width(8.dp)) }
        Txt(text, sans(15.sp, FontWeight.Bold), align = TextAlign.Center)
    }
}

/** The small outlined "End" / "Skip" button in a header: 36 high. */
@Composable
fun SmallButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.heightIn(min = 36.dp).press(onClick = onClick).clip(CircleShape).border(1.5.dp, Ella.inkA(0.18f), CircleShape)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) { Txt(text, sans(13.sp, FontWeight.Bold), color = Ella.muted) }
}

/** A plain text action in Ella's purple ("Change", "Level test"), 40 high so it is easy to hit. */
@Composable
fun TextAction(text: String, modifier: Modifier = Modifier, color: Color = Ella.purple, enabled: Boolean = true, onClick: () -> Unit) {
    Box(modifier.heightIn(min = 40.dp).alpha(if (enabled) 1f else 0.4f).press(enabled, onClick = onClick).padding(horizontal = 4.dp), contentAlignment = Alignment.CenterStart) {
        Txt(text, sans(15.sp, FontWeight.Bold), color = color, maxLines = 1)
    }
}

/** A plain underlined text link, for small choices ("Skip", "I don't know"). */
@Composable
fun TextLink(text: String, modifier: Modifier = Modifier, color: Color = Ella.muted, onClick: () -> Unit) {
    Box(modifier.heightIn(min = 36.dp).press(onClick = onClick), contentAlignment = Alignment.Center) {
        Txt(text, sans(14.sp, FontWeight.SemiBold).copy(textDecoration = TextDecoration.Underline), color = color)
    }
}

/** The 44-point round button: white with a hairline ring (back, settings, close). */
@Composable
fun RoundButton(icon: EllaIconData, desc: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.size(Dims.round).semantics { contentDescription = desc }.press(shrink = true, onClick = onClick)
            .clip(CircleShape).background(Ella.white).border(1.5.dp, Ella.inkA(0.16f), CircleShape),
        contentAlignment = Alignment.Center,
    ) { EllaIcon(icon, 20.dp, Ella.ink) }
}

/** A round lilac button with Ella's speaker: hear a sentence. */
@Composable
fun SayButton(onClick: () -> Unit, modifier: Modifier = Modifier, desc: String = "Hear it", size: Dp = 42.dp, light: Boolean = false) {
    Box(
        modifier.size(size).semantics { contentDescription = desc }.press(shrink = true, onClick = onClick)
            .clip(CircleShape).background(if (light) Ella.white else Ella.lilac),
        contentAlignment = Alignment.Center,
    ) { EllaIcon(EllaIcons.speaker, size * 0.5f, Ella.purple) }
}

/** A round share button. */
@Composable
fun ShareButton(desc: String, modifier: Modifier = Modifier, light: Boolean = false, onClick: () -> Unit) {
    Box(
        modifier.size(42.dp).semantics { contentDescription = desc }.press(shrink = true, onClick = onClick)
            .clip(CircleShape).background(if (light) Ella.white else Ella.lilac),
        contentAlignment = Alignment.Center,
    ) { EllaIcon(EllaIcons.share, 20.dp, Ella.purple) }
}

// ---------------------------------------------------------------- small pieces

/** A small filled chip: lilac with purple words. */
@Composable
fun Chip(text: String, modifier: Modifier = Modifier, bg: Color = Ella.lilac, fg: Color = Ella.purpleDark) {
    Box(modifier.clip(CircleShape).background(bg).padding(horizontal = 12.dp, vertical = 7.dp)) {
        Txt(text, sans(12.5.sp, FontWeight.Bold), color = fg, maxLines = 1)
    }
}

/** A row of choice pills (reminder hour, a level): the chosen one purple. */
@Composable
fun ChoiceChips(options: List<Pair<String, Boolean>>, tagPrefix: String, modifier: Modifier = Modifier, onPick: (Int) -> Unit) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEachIndexed { i, (label, sel) ->
            Box(
                Modifier.weight(1f).height(40.dp).press(role = Role.RadioButton) { onPick(i) }.clip(CircleShape)
                    .background(if (sel) Ella.purple else Ella.white)
                    .then(if (sel) Modifier else Modifier.border(1.5.dp, Ella.edge, CircleShape)).testTag("${tagPrefix}_$i"),
                contentAlignment = Alignment.Center,
            ) { Txt(label, sans(13.sp, FontWeight.Bold), color = if (sel) Ella.white else Ella.ink, maxLines = 1) }
        }
    }
}

/** Ella's on/off switch. */
@Composable
fun Toggle(on: Boolean, modifier: Modifier = Modifier) {
    val x by animateFloatAsState(if (on) 1f else 0f, tween(180), label = "toggle")
    Box(modifier.size(52.dp, 32.dp).clip(CircleShape).background(mix(Ella.inkA(0.16f), Ella.purple, x)).padding(3.dp)) {
        Box(Modifier.offset(x = 20.dp * x).size(26.dp).shadow(2.dp, CircleShape).clip(CircleShape).background(Ella.white))
    }
}

private fun mix(a: Color, b: Color, t: Float) = Color(
    a.red + (b.red - a.red) * t, a.green + (b.green - a.green) * t, a.blue + (b.blue - a.blue) * t, a.alpha + (b.alpha - a.alpha) * t,
)

/** A labelled on/off row for settings. */
@Composable
fun ToggleRow(title: String, body: String, on: Boolean, modifier: Modifier = Modifier, onChange: (Boolean) -> Unit) {
    Row(modifier.fillMaxWidth().press(role = Role.Switch) { onChange(!on) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Txt(title, sans(16.sp, FontWeight.Bold))
            if (body.isNotBlank()) Txt(body, sans(13.5.sp, lineHeight = 18.sp), color = Ella.muted)
        }
        Spacer(Modifier.width(14.dp))
        Toggle(on)
    }
}

/** A rounded progress bar. */
@Composable
fun Bar(fraction: Float, modifier: Modifier = Modifier, color: Color = Ella.purple, track: Color = Ella.inkA(0.08f), height: Dp = 8.dp) {
    Box(modifier.fillMaxWidth().height(height).clip(CircleShape).background(track)) {
        if (fraction > 0f) Box(Modifier.fillMaxHeight().fillMaxWidth(fraction.coerceIn(0.04f, 1f)).clip(CircleShape).background(color))
    }
}

/** A level's number on its colour: the badge every level wears. */
@Composable
fun LevelDisc(n: Int, modifier: Modifier = Modifier, size: Dp = 36.dp) {
    val look = LevelLook.of(n)
    Box(modifier.size(size).clip(CircleShape).background(look.color), contentAlignment = Alignment.Center) {
        Txt("$n", display((size.value * 0.5f).sp), color = Ella.white)
    }
}

/** The streak: Ella's flame and the number of days, in a white pill. Grey when there is no streak. */
@Composable
fun StreakPill(days: Int, modifier: Modifier = Modifier) {
    Row(
        modifier.height(Dims.round).clip(CircleShape).background(Ella.white).border(1.5.dp, Ella.inkA(0.16f), CircleShape)
            .padding(start = 12.dp, end = 14.dp).semantics(mergeDescendants = true) { contentDescription = "$days-day streak" },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        StreakFlame(20.dp, lit = days > 0)
        Txt("$days", display(18.sp), color = if (days > 0) Ella.orangeText else Ella.muted)
    }
}

// ---------------------------------------------------------------- sheet

/** How many sheets are open: the side bar dims with the page, and the keys wait. */
internal object OpenSheets { var count by mutableIntStateOf(0) }

private val SheetUp = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

/**
 * Ella's tall white sheet, rising over the whole screen, tab bar included: a choice, a badge, a confirmation.
 * Tapping the scrim, the handle or Back closes it; on a wide window it is a card in the middle, with a close button. Use it in place of a Material dialog.
 */
@Composable
fun Sheet(onDismiss: () -> Unit, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shown = remember { MutableTransitionState(false) }.apply { targetState = true }
    SystemBack { onDismiss() }
    DisposableEffect(Unit) { OpenSheets.count++; onDispose { OpenSheets.count-- } }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val maxH = maxHeight * 0.92f
        AnimatedVisibility(shown, enter = fadeIn(tween(200))) {
            Box(Modifier.fillMaxSize().background(Ella.inkA(0.38f)).clickable(remember { MutableInteractionSource() }, null) { onDismiss() })
        }
        if (wide) AnimatedVisibility(shown, Modifier.align(Alignment.Center), enter = fadeIn(tween(200)) + slideInVertically(tween(320, easing = SheetUp)) { it / 12 }) {
            Box(
                modifier.padding(24.dp).widthIn(max = Wide.sheet).fillMaxWidth().heightIn(max = maxH).clip(RoundedCornerShape(30.dp)).background(Ella.white)
                    .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } },
            ) {
                Column(
                    Modifier.verticalScroll(rememberScrollState()).padding(start = 28.dp, end = 28.dp, top = 28.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp), content = content,
                )
                RoundButton(EllaIcons.close, "Close", Modifier.align(Alignment.TopEnd).padding(14.dp), onClick = onDismiss)
            }
        } else AnimatedVisibility(shown, Modifier.align(Alignment.BottomCenter), enter = slideInVertically(tween(320, easing = SheetUp)) { it }) {
            Column(
                modifier.fillMaxWidth().heightIn(max = maxH).clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)).background(Ella.white)
                    .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } },
            ) {
                Box(Modifier.fillMaxWidth().height(24.dp).clickable(remember { MutableInteractionSource() }, null) { onDismiss() }, contentAlignment = Alignment.TopCenter) {
                    Box(Modifier.padding(top = 10.dp).size(40.dp, 5.dp).clip(CircleShape).background(Ella.inkA(0.16f)))
                }
                Column(
                    Modifier.verticalScroll(rememberScrollState()).padding(horizontal = Dims.gutter).padding(top = 6.dp, bottom = 22.dp).navigationBarsPadding(),
                    verticalArrangement = Arrangement.spacedBy(14.dp), content = content,
                )
            }
        }
    }
}

/** A sheet asking one yes-or-no question: a title, a line of detail, the action and "Cancel". */
@Composable
fun ConfirmSheet(title: String, body: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit, cancel: String = "Cancel", confirmTag: String? = null) {
    Sheet(onDismiss) {
        Txt(title, display(24.sp, lineHeight = 27.sp))
        if (body.isNotBlank()) Note(body, color = Ella.ink)
        PrimaryButton(confirm, Modifier.padding(top = 4.dp).let { if (confirmTag != null) it.testTag(confirmTag) else it }, onClick = onConfirm)
        SecondaryButton(cancel, onClick = onDismiss)
    }
}

// ---------------------------------------------------------------- tab bar

val TabBarHeight = 64.dp

/** How far the tab bar's foot floats above the screen's bottom edge: 14 above Android's own buttons or handle. */
val TabBarLift: Dp
    @Composable get() = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 14.dp

/** Room under a scrolling tab page (which ends halfway down the tab bar) for its last card to rest 20 above the bar. */
val TabBarClearance = TabBarHeight / 2 + 20.dp

/**
 * Ella's floating tab bar: white, 64 high, radius 28, a soft shadow, 14 in from the screen's sides; each tab an
 * icon on a pill that fills purple when it is the one showing. Only the icon shows; its name is for screen readers.
 */
@Composable
fun <T> TabBar(tabs: List<Triple<T, String, EllaIconData>>, current: T, modifier: Modifier = Modifier, tag: (T) -> String, onTab: (T) -> Unit) {
    Box(modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
        Row(
            Modifier.fillMaxWidth().height(TabBarHeight).shadow(22.dp, RoundedCornerShape(28.dp), ambientColor = Ella.inkA(0.16f), spotColor = Ella.inkA(0.16f))
                .clip(RoundedCornerShape(28.dp)).background(Ella.white).border(1.dp, Ella.inkA(0.06f), RoundedCornerShape(28.dp)).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEach { (t, name, icon) ->
                val sel = t == current
                Box(
                    Modifier.weight(1f).height(48.dp).press(role = Role.Tab) { onTab(t) }
                        .semantics { contentDescription = name; selected = sel; role = Role.Tab }
                        .clip(RoundedCornerShape(18.dp)).background(if (sel) Ella.purple else Color.Transparent).testTag(tag(t)),
                    contentAlignment = Alignment.Center,
                ) { EllaIcon(icon, 26.dp, if (sel) Ella.white else Ella.muted) }
            }
        }
    }
}

// ---------------------------------------------------------------- icons

/** One of Ella's vector glyphs, from SVG path data on a 24-point grid. */
class EllaIconData(private val d: List<String>, val stroke: Float? = null, private val evenOdd: Boolean = false, val view: Float = 24f) {
    val paths: List<Path> by lazy {
        d.map { PathParser().parsePathString(expandArcFlags(it)).toPath().also { p -> if (evenOdd) p.fillType = PathFillType.EvenOdd } }
    }
}

/**
 * Writes an SVG path's arc flags out in full: the icons use the compact form ("a2.6 2.6 0 105.2 0", where "10" is the
 * two flags 1 and 0), which this version of Compose's path parser reads as the number 105.2.
 */
internal fun expandArcFlags(d: String): String {
    val out = StringBuilder()
    var i = 0
    var cmd = ' '
    var arg = 0 // the index of the next number in the current arc's seven
    fun number(): String {
        val start = i
        if (i < d.length && (d[i] == '-' || d[i] == '+')) i++
        var dot = false
        while (i < d.length && (d[i].isDigit() || (d[i] == '.' && !dot))) { if (d[i] == '.') dot = true; i++ }
        if (i < d.length && (d[i] == 'e' || d[i] == 'E')) { i++; if (i < d.length && (d[i] == '-' || d[i] == '+')) i++; while (i < d.length && d[i].isDigit()) i++ }
        return d.substring(start, i)
    }
    while (i < d.length) {
        val ch = d[i]
        when {
            ch.isLetter() && ch != 'e' && ch != 'E' -> { cmd = ch; arg = 0; out.append(' ').append(ch); i++ }
            ch == ' ' || ch == ',' || ch == '\n' || ch == '\t' -> i++
            (cmd == 'a' || cmd == 'A') && (arg % 7 == 3 || arg % 7 == 4) -> { out.append(' ').append(ch); i++; arg++ }
            else -> { out.append(' ').append(number()); arg++ }
        }
    }
    return out.toString().trim()
}

@Composable
fun EllaIcon(icon: EllaIconData, size: Dp, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        val k = this.size.minDimension / icon.view
        scale(k, k, pivot = Offset.Zero) {
            icon.paths.forEach { p ->
                if (icon.stroke != null) drawPath(p, color, style = Stroke(icon.stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
                else drawPath(p, color)
            }
        }
    }
}

/** Ella's icon set (ella_mobile widgets/icons.dart), as Word Power has it, plus a few drawn the same way. */
object EllaIcons {
    val home = EllaIconData(listOf(
        "M11 3.2a1.6 1.6 0 012 0l7.6 6.2c.5.4.2 1.3-.6 1.3H19v6.1a3.2 3.2 0 01-3.2 3.2H8.2A3.2 3.2 0 015 16.8v-6.1H4c-.8 0-1.1-.9-.6-1.3L11 3.2zm-.6 16.8v-3.2a1.6 1.6 0 013.2 0V20h-3.2z",
    ), evenOdd = true)
    /** An open book. */
    val book = EllaIconData(listOf(
        "M2.5 6.3c0-1 .8-1.8 1.8-1.7 2.7.2 5 1 6.8 2.4V20c-1.8-1.3-4.1-2-6.8-2.2-1 0-1.8-.8-1.8-1.8z",
        "M21.5 6.3c0-1-.8-1.8-1.8-1.7-2.7.2-5 1-6.8 2.4V20c1.8-1.3 4.1-2 6.8-2.2 1 0 1.8-.8 1.8-1.8z",
    ))
    /** Practice: a target, filled as the nav glyphs are. */
    val practice = EllaIconData(listOf(
        "M12 2.5a9.5 9.5 0 110 19 9.5 9.5 0 010-19zm0 3.3a6.2 6.2 0 100 12.4 6.2 6.2 0 000-12.4zm0 3.2a3 3 0 110 6 3 3 0 010-6z",
    ), evenOdd = true)
    /** Progress: three rising bars. */
    val progress = EllaIconData(listOf(
        "M3.5 14a2 2 0 012-2h1a2 2 0 012 2v5a2 2 0 01-2 2h-1a2 2 0 01-2-2z",
        "M9.5 9a2 2 0 012-2h1a2 2 0 012 2v10a2 2 0 01-2 2h-1a2 2 0 01-2-2z",
        "M15.5 4a2 2 0 012-2h1a2 2 0 012 2v15a2 2 0 01-2 2h-1a2 2 0 01-2-2z",
    ))
    /** Look up: a magnifier, filled to sit with the other nav glyphs. */
    val lookup = EllaIconData(listOf(
        "M10.5 2.5a8 8 0 016.4 12.8l4.4 4.4a1.6 1.6 0 01-2.3 2.3l-4.4-4.4A8 8 0 1110.5 2.5zm0 3.2a4.8 4.8 0 100 9.6 4.8 4.8 0 000-9.6z",
    ), evenOdd = true)
    val back = EllaIconData(listOf("M15 5l-7 7 7 7"), stroke = 2.4f)
    val chevron = EllaIconData(listOf("M9 5l7 7-7 7"), stroke = 3f)
    val close = EllaIconData(listOf("M6 6l12 12M18 6L6 18"), stroke = 2.6f)
    val tick = EllaIconData(listOf("M5 12.5l4.5 4.5L19 7.5"), stroke = 3.4f)
    val speaker = EllaIconData(listOf("M4 9.5h3.2L12 5.5v13l-4.8-4H4z", "M15.5 9a4 4 0 010 6", "M18.2 6.3a8 8 0 010 11.4"), stroke = 2.4f)
    val share = EllaIconData(listOf(
        "M15.5 5.5a2.5 2.5 0 105 0a2.5 2.5 0 10-5 0", "M3.5 12a2.5 2.5 0 105 0a2.5 2.5 0 10-5 0",
        "M15.5 18.5a2.5 2.5 0 105 0a2.5 2.5 0 10-5 0", "M8.2 10.8l7.6-4.1", "M8.2 13.2l7.6 4.1",
    ), stroke = 2.2f)
    val lock = EllaIconData(listOf(
        "M7 10V7.5a5 5 0 0110 0V10h.5c.8 0 1.5.7 1.5 1.5v8c0 .8-.7 1.5-1.5 1.5h-11c-.8 0-1.5-.7-1.5-1.5v-8c0-.8.7-1.5 1.5-1.5zm2.2 0h5.6V7.5a2.8 2.8 0 00-5.6 0z",
    ), evenOdd = true)
    val star = EllaIconData(listOf("M12 2.8l2.8 5.7 6.2.9-4.5 4.4 1.1 6.2L12 17.1 6.4 20l1.1-6.2L3 9.4l6.2-.9z"), evenOdd = true)
    val again = EllaIconData(listOf("M3 12a9 9 0 1 0 9-9 9.75 9.75 0 0 0-6.74 2.74L3 8", "M3 3v5h5"), stroke = 2.8f)
    val info = EllaIconData(listOf("M12 3.5a8.5 8.5 0 1 0 0 17a8.5 8.5 0 1 0 0-17z", "M12 11v5.2", "M12 7.7v.1"), stroke = 2.2f)
    /** Settings: two sliders. */
    val settings = EllaIconData(listOf(
        "M4 7.5h9", "M19.2 7.5h.8", "M4 16.5h2.8", "M13.2 16.5H20",
        "M13.4 7.5a2.6 2.6 0 105.2 0a2.6 2.6 0 10-5.2 0", "M7.4 16.5a2.6 2.6 0 105.2 0a2.6 2.6 0 10-5.2 0",
    ), stroke = 2.2f)
    val search = EllaIconData(listOf("M10.5 4a6.5 6.5 0 1 0 0 13a6.5 6.5 0 1 0 0-13z", "M15.5 15.5l4.5 4.5"), stroke = 2.4f)
    /** A clock, for timed tests. */
    val clock = EllaIconData(listOf("M12 3.5a8.5 8.5 0 1 0 0 17a8.5 8.5 0 1 0 0-17z", "M12 7.5V12l3 2"), stroke = 2.2f)
    val bubble = EllaIconData(listOf(
        "M12 2.9c5.3 0 9.6 3.5 9.6 7.8 0 4.3-4.3 7.8-9.6 7.8-.86 0-1.7-.09-2.5-.26l-3.9 1.86c-.9.43-1.86-.46-1.5-1.4l.94-2.5C3.4 14.9 2.4 13 2.4 10.7c0-4.3 4.3-7.8 9.6-7.8z",
    ), evenOdd = true)
}

// ---------------------------------------------------------------- Ella's flame

/** Ella's streak flame (widgets/streak_flame.dart), lit or grey, in a 5:6 box. */
@Composable
fun StreakFlame(height: Dp, modifier: Modifier = Modifier, lit: Boolean = true) {
    val body = if (lit) Color(0xFFFF7300) else Color(0xFFA8A19B)
    val core = if (lit) Color(0xFFFFD547) else Color(0xFFE2DED7)
    Canvas(modifier.size(height * 5 / 6, height)) {
        val k = minOf(size.width / 60f, size.height / 72f)
        translate((size.width - 60f * k) / 2, (size.height - 72f * k) / 2) {
            scale(k, k, pivot = Offset.Zero) {
                drawPath(FlameSilhouette, body)
                drawPath(FlameEmber, core)
            }
        }
    }
}

private val FlameSilhouette = Path().apply {
    moveTo(23.7f, 4.1f); cubicTo(25.1f, 2.4f, 27.6f, 3.0f, 28.1f, 5.3f); cubicTo(29.8f, 13.6f, 31.2f, 22.6f, 39.0f, 28.8f)
    cubicTo(41.1f, 26.8f, 42.0f, 23.5f, 42.7f, 20.9f); cubicTo(43.5f, 18.1f, 46.0f, 17.6f, 47.7f, 19.7f)
    cubicTo(53.6f, 26.8f, 57.0f, 35.0f, 57.0f, 44.5f); cubicTo(57.0f, 59.9f, 46.0f, 69.0f, 30.0f, 69.0f)
    cubicTo(14.2f, 69.0f, 3.0f, 59.3f, 3.0f, 45.3f); cubicTo(3.0f, 32.8f, 11.8f, 18.6f, 23.7f, 4.1f); close()
}
private val FlameEmber = Path().apply {
    moveTo(26.2f, 33.6f); cubicTo(27.6f, 32.0f, 29.7f, 32.5f, 30.4f, 34.6f); cubicTo(32.2f, 39.7f, 35.9f, 43.3f, 39.3f, 46.9f)
    cubicTo(42.0f, 49.7f, 43.3f, 51.7f, 43.3f, 54.5f); cubicTo(43.3f, 60.0f, 38.6f, 63.1f, 30.6f, 63.1f)
    cubicTo(22.5f, 63.1f, 17.0f, 59.2f, 17.0f, 53.1f); cubicTo(17.0f, 46.3f, 21.0f, 39.6f, 26.2f, 33.6f); close()
}
