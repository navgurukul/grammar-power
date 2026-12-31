package org.navgurukul.grammarpower.desktop

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font

/**
 * Noto Sans Devanagari (Hindi, Marathi) and Noto Sans Gujarati, Regular and Bold (SIL Open Font License,
 * fonts/OFL.txt). They are the web app's fonts (tools/web_fonts.py) cut down with fontTools' subsetter to those scripts
 * (U+0900-097F, A8E0-A8FF, 1CD0-1CFF, 0A80-0AFF, U+200B-200D, U+25CC, U+20B9; all layout features, no hinting):
 * about 590 KB for the four.
 *
 * Windows has Nirmala UI for these scripts, but a Linux computer has them only if a font package such as
 * fonts-noto-core is installed, so without these the language choices and explanations showed as empty boxes (#32).
 */
private val SCRIPT_FONTS = listOf(
    "NotoSansDevanagari-Regular" to FontWeight.Normal, "NotoSansDevanagari-Bold" to FontWeight.Bold,
    "NotoSansGujarati-Regular" to FontWeight.Normal, "NotoSansGujarati-Bold" to FontWeight.Bold,
)

/**
 * Registers the fonts with [resolver]. Compose then uses them as fallbacks for any character the text's own font
 * (Baloo 2, Synonym) lacks, as the web app does (web/.../Main.kt).
 */
suspend fun preloadScriptFonts(resolver: FontFamily.Resolver) {
    val loader = ScriptFontsAnchor::class.java.classLoader
    for ((name, weight) in SCRIPT_FONTS) runCatching {
        val bytes = loader.getResourceAsStream("fonts/$name.ttf")?.use { it.readBytes() } ?: return@runCatching
        resolver.preload(FontFamily(Font(identity = name, data = bytes, weight = weight)))
    }
}

private object ScriptFontsAnchor
