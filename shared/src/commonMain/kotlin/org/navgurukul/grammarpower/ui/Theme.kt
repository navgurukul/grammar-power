package org.navgurukul.grammarpower.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.Font
import org.navgurukul.grammarpower.resources.Res
import org.navgurukul.grammarpower.resources.baloo2_bold
import org.navgurukul.grammarpower.resources.baloo2_extrabold
import org.navgurukul.grammarpower.resources.synonym_bold
import org.navgurukul.grammarpower.resources.synonym_medium
import org.navgurukul.grammarpower.resources.synonym_regular
import org.navgurukul.grammarpower.resources.synonym_semibold

/**
 * Ella's design tokens (ella_mobile app/lib/theme.dart), as Word Power uses them, so Grammar Power looks and feels
 * like part of Ella.
 *
 * The principles, as the Ella team applies them:
 *  - One light look: Ella's purple and lilac on a pale green ground, ink for text. No dark theme.
 *  - Two faces: Baloo 2 for headings and numbers (Ella's voice), Synonym for everything the interface says.
 *  - Minimal: the value alone, the shortest words that say it, no decorative emoji or icons beside a value.
 *  - No stock grey snackbars, toasts or Material dialogs: Ella's own pills, cards and sheets carry every message.
 *  - Controls sink 2 points when pressed instead of rippling; round buttons shrink a little.
 *  - Never a CEFR code (A1, B2...) in front of a learner.
 */
object Ella {
    /** Ella herself, primary actions, the current tab. */
    val purple = Color(0xFF9347DD)
    val purpleDark = Color(0xFF7E3CBE)
    /** Quiet cards, chips. */
    val lilac = Color(0xFFEDE2FA)
    /** The accent that underlines the thing to learn. */
    val pink = Color(0xFFFF3181)
    /** Growth: progress, "done". */
    val green = Color(0xFF68B506)
    /** Warmth: streaks. */
    val orange = Color(0xFFFF7A00)
    /** Text and dark surfaces. */
    val ink = Color(0xFF262626)
    /** The app's ground. */
    val bg = Color(0xFFF3F9EB)
    val white = Color(0xFFFFFFFF)

    /** "Done" and a right answer: a green dark enough to read as text, and its wash. */
    val doneText = Color(0xFF3F7A00)
    val doneWash = Color(0xFFE7F4D6)
    /** A missed answer: Ella's pink, darkened to read as text, and its wash. Ella has no red. */
    val missText = Color(0xFFC4005A)
    val missWash = Color(0xFFFFE3EE)
    /** A locked or empty thing. */
    val lockedWash = Color(0xFFE6E8E0)
    /** The soft purple behind small facts. */
    val cardWash = Color(0xFFF4EEFC)
    val sun = Color(0xFFFFB81C)
    val sunWash = Color(0xFFFFF1C9)
    val blue = Color(0xFF5B7DEF)
    val blueWash = Color(0xFFE4ECFB)
    val blueText = Color(0xFF3F5FD0)
    val orangeWash = Color(0xFFFFE9D4)
    val orangeText = Color(0xFFA34D00)

    fun inkA(a: Float) = ink.copy(alpha = a)

    /** Secondary text: ink at 62%, as Ella's quiet labels are. */
    val muted = inkA(0.62f)
    /** A card's hairline edge. */
    val hairline = inkA(0.08f)
    /** A pill's or a field's edge. */
    val edge = inkA(0.12f)
}

/** Each level's colour, wash and text colour, lowest first: Ella's level ladder. */
@Immutable
data class LevelLook(val color: Color, val tint: Color, val label: Color) {
    companion object {
        private val ladder = listOf(
            LevelLook(Ella.green, Ella.doneWash, Ella.doneText),
            LevelLook(Ella.purple, Ella.lilac, Ella.purpleDark),
            LevelLook(Ella.blue, Ella.blueWash, Ella.blueText),
            LevelLook(Ella.orange, Ella.orangeWash, Ella.orangeText),
            LevelLook(Ella.pink, Ella.missWash, Ella.missText),
            LevelLook(Ella.ink, Ella.lockedWash, Ella.ink),
        )

        /** The look of level [n], counted from 1. */
        fun of(n: Int) = ladder[(if (n < 1) 0 else n - 1) % ladder.size]
    }
}

/** Page gutter, card radius and the like, from Ella's screens. */
object Dims {
    val gutter = 22.dp
    val cardRadius = 24.dp
    val bigCardRadius = 28.dp
    val pill = 54.dp
    val round = 44.dp
}

/**
 * The colour roles the screens use, all Ella's. Kept as one object so every screen reads [LocalColors] the same way.
 * Ella never shows harsh red for a wrong answer: "bad" is her deep pink.
 */
data class AppColors(
    val bg: Color, val card: Color, val ink: Color, val muted: Color, val line: Color,
    val brand: Color, val brandSoft: Color, val accent: Color, val accentSoft: Color,
    val good: Color, val goodBg: Color, val bad: Color, val badBg: Color,
    val pink: Color, val sun: Color,
    val units: List<Color>,
)

private val Light = AppColors(
    bg = Ella.bg, card = Ella.white, ink = Ella.ink, muted = Ella.muted, line = Ella.hairline,
    brand = Ella.purple, brandSoft = Ella.lilac, accent = Ella.orange, accentSoft = Ella.orangeWash,
    good = Ella.doneText, goodBg = Ella.doneWash, bad = Ella.missText, badBg = Ella.missWash,
    pink = Ella.pink, sun = Ella.sun,
    units = listOf(Ella.orangeWash, Ella.lilac, Ella.doneWash, Ella.missWash),
)

val LocalColors = staticCompositionLocalOf { Light }

/**
 * The app's two faces, loaded from the shared resources (composeResources/font) by [GrammarTheme]:
 * [display] is Baloo 2, Ella's heading face (Latin only; Hindi and other scripts fall back to the system font;
 * OFL, see the app's assets/licences), [body] is Synonym, Ella's interface face: labels, buttons, prose.
 */
class EllaFonts(val display: FontFamily, val body: FontFamily)

val LocalFonts = staticCompositionLocalOf { EllaFonts(FontFamily.Default, FontFamily.Default) }

/** CSS "normal" line boxes, as Ella's design sets them: no extra leading above the first line. */
private val Trim = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)

/** Baloo 2: headings, numbers, Ella's own words. */
@Composable
fun display(size: TextUnit, weight: FontWeight = FontWeight.ExtraBold, color: Color = Ella.ink, lineHeight: TextUnit = TextUnit.Unspecified) =
    TextStyle(fontFamily = LocalFonts.current.display, fontSize = size, fontWeight = weight, color = color, lineHeight = lineHeight, lineHeightStyle = Trim)

/** Synonym: labels, buttons, prose. */
@Composable
fun sans(size: TextUnit, weight: FontWeight = FontWeight.Medium, color: Color = Ella.ink, lineHeight: TextUnit = TextUnit.Unspecified) =
    TextStyle(fontFamily = LocalFonts.current.body, fontSize = size, fontWeight = weight, color = color, lineHeight = lineHeight, lineHeightStyle = Trim)

/** The small tracked-out meta labels ("TODAY'S PRACTICE"). */
fun mono(size: TextUnit = 11.sp, color: Color = Ella.muted) =
    TextStyle(fontFamily = FontFamily.Monospace, fontSize = size, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp, color = color)

/** Every Material text style in Synonym, so plain Text() speaks in Ella's interface face. */
private fun ellaType(body: FontFamily): Typography = Typography().let { t ->
    fun TextStyle.ella() = copy(fontFamily = body)
    Typography(
        displayLarge = t.displayLarge.ella(), displayMedium = t.displayMedium.ella(), displaySmall = t.displaySmall.ella(),
        headlineLarge = t.headlineLarge.ella(), headlineMedium = t.headlineMedium.ella(), headlineSmall = t.headlineSmall.ella(),
        titleLarge = t.titleLarge.ella(), titleMedium = t.titleMedium.ella(), titleSmall = t.titleSmall.ella(),
        bodyLarge = t.bodyLarge.ella(), bodyMedium = t.bodyMedium.ella(), bodySmall = t.bodySmall.ella(),
        labelLarge = t.labelLarge.ella(), labelMedium = t.labelMedium.ella(), labelSmall = t.labelSmall.ella(),
    )
}

/** Ella's one light look. Grammar Power has no dark theme, as Ella has none. */
@Composable
fun GrammarTheme(content: @Composable () -> Unit) {
    val scheme = lightColorScheme(
        primary = Ella.purple, onPrimary = Ella.white, background = Ella.bg, surface = Ella.white,
        onSurface = Ella.ink, onBackground = Ella.ink, surfaceVariant = Ella.lilac, outline = Ella.edge,
    )
    val fonts = EllaFonts(
        display = FontFamily(Font(Res.font.baloo2_bold, FontWeight.Bold), Font(Res.font.baloo2_extrabold, FontWeight.ExtraBold)),
        body = FontFamily(
            Font(Res.font.synonym_regular, FontWeight.Normal), Font(Res.font.synonym_medium, FontWeight.Medium),
            Font(Res.font.synonym_semibold, FontWeight.SemiBold), Font(Res.font.synonym_bold, FontWeight.Bold),
        ),
    )
    val type = remember(fonts.body) { ellaType(fonts.body) }
    CompositionLocalProvider(LocalColors provides Light, LocalFonts provides fonts) {
        MaterialTheme(colorScheme = scheme, typography = type, content = content)
    }
}
