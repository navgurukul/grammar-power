package org.navgurukul.grammarpower.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** A card's corners: Ella's 24. */
val Corner = RoundedCornerShape(Dims.cardRadius)

/** Ella's card: radius 24, a hairline edge on white, no shadow. Tappable cards sink when pressed. */
@Composable
fun Panel(
    modifier: Modifier = Modifier,
    color: Color = LocalColors.current.card,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .let { if (onClick != null) it.press(onClick = onClick) else it }
            .clip(Corner)
            .background(color)
            .let { if (color == Ella.white) it.border(1.5.dp, Ella.hairline, Corner) else it }
            .padding(20.dp),
        content = content,
    )
}

/** The main action: Ella's full-width purple pill. */
@Composable
fun BigButton(text: String, modifier: Modifier = Modifier, color: Color = Ella.purple, enabled: Boolean = true, onClick: () -> Unit) =
    PrimaryButton(text, modifier, color = color, enabled = enabled, onClick = onClick)

/** The quieter action: a white pill with a hairline ring. */
@Composable
fun GhostButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) = SecondaryButton(text, modifier, onClick = onClick)

/** Up to three stars for a lesson's best score. */
@Composable
fun Stars(count: Int, size: Int = 16) {
    Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
        repeat(3) { i -> EllaIcon(EllaIcons.star, size.dp, if (i < count) Ella.sun else Ella.inkA(0.12f)) }
    }
}

/** A screen's top: Ella's round back button and the title beside it, in Baloo 2. */
@Composable
fun TopBar(title: String, subtitle: String? = null, onBack: (() -> Unit)?, trailing: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().paned().padding(horizontal = if (wide) gutter else 16.dp).padding(top = if (wide) 24.dp else 10.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            RoundButton(EllaIcons.back, "Back", Modifier.testTag("back"), onClick = onBack)
            Spacer(Modifier.width(12.dp))
        } else Spacer(Modifier.width(6.dp))
        Column(Modifier.weight(1f)) {
            val long = title.length > 22
            Txt(title, display(if (long) 21.sp else 24.sp, lineHeight = if (long) 24.sp else 27.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrBlank()) Txt(subtitle, sans(13.5.sp, FontWeight.SemiBold), color = Ella.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        trailing()
    }
}

/** A small filled pill: a fact about the thing beside it. */
@Composable
fun Pill(text: String, bg: Color, fg: Color) = Chip(text, bg = bg, fg = fg)

/** A lesson's number: filled purple once it is done. */
@Composable
fun NumberBadge(n: Int, done: Boolean) {
    Box(
        Modifier.size(40.dp).clip(CircleShape).background(if (done) Ella.purple else Ella.lilac),
        contentAlignment = Alignment.Center,
    ) { Txt("$n", display(17.sp), color = if (done) Ella.white else Ella.purpleDark) }
}

/** A number and what it counts, side by side with others. */
@Composable
fun Stat(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(0.dp)) {
        Txt(value, display(28.sp, lineHeight = 30.sp))
        Txt(label, sans(13.sp, FontWeight.SemiBold), color = Ella.muted, align = TextAlign.Center)
    }
}

/** A section's heading in Baloo 2, with an optional quiet count or hint on the right. */
@Composable
fun SectionTitle(text: String, hint: String? = null) {
    Row(Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 10.dp), verticalAlignment = Alignment.Bottom) {
        Txt(text, display(21.sp, lineHeight = 23.sp), Modifier.weight(1f))
        if (hint != null) Txt(hint, sans(14.sp, FontWeight.SemiBold), color = Ella.muted)
    }
}
