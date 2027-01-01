package org.navgurukul.grammarpower.desktop

import org.navgurukul.grammarpower.ui.LearnerKeys
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import org.navgurukul.grammarpower.AppViewModel
import org.navgurukul.grammarpower.DesktopHost
import org.navgurukul.grammarpower.ui.DesktopBack
import org.navgurukul.grammarpower.ui.GrammarPowerApp
import java.awt.Dimension
import java.awt.GraphicsEnvironment
import javax.imageio.ImageIO
import kotlinx.coroutines.runBlocking

/** Grammar Power for Windows: one window with the shared screens, laid out for its width (ui/Wide.kt). */
fun main() {
    val host = DesktopHost(APP_VERSION)
    val vm = AppViewModel(host)
    // How big the laptops are (cores, memory), to know what the app must run on. Queued like every event.
    val ramGb = runCatching {
        val os = java.lang.management.ManagementFactory.getOperatingSystemMXBean() as com.sun.management.OperatingSystemMXBean
        ((os.totalMemorySize + 512L * 1024 * 1024) / (1024L * 1024 * 1024)).toInt()
    }.getOrDefault(0)
    host.event("desktop_open", "cores" to Runtime.getRuntime().availableProcessors(), "ram_gb" to ramGb)
    // A last try to send what is waiting when the app closes (never more than two seconds).
    Runtime.getRuntime().addShutdownHook(Thread { runCatching { host.analytics.flushSoon() } })
    val icon = Thread.currentThread().contextClassLoader.getResourceAsStream("icon.png")
        ?.use { BitmapPainter(ImageIO.read(it).toComposeImageBitmap()) }
    // A landscape window, like other laptop apps: nearly the whole screen of a 1366 x 768 laptop, at most 1280 x 800
    // on bigger screens.
    val screen = runCatching { GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds }.getOrNull()
    val width = minOf(1280, (screen?.width ?: 1280) - 40).coerceAtLeast(720)
    val height = minOf(800, (screen?.height ?: 800) - 24).coerceAtLeast(520)

    application {
        val state = rememberWindowState(size = DpSize(width.dp, height.dp), position = WindowPosition(Alignment.Center))
        Window(
            onCloseRequest = { host.voice.close(); exitApplication() },
            state = state,
            title = "Grammar Power",
            icon = icon,
            resizable = true,
            // Esc is Back: it closes a sheet, leaves a lesson, or goes back a screen.
            onPreviewKeyEvent = { e -> if (e.key == Key.Escape) e.type == KeyEventType.KeyDown && DesktopBack.dispatch() else LearnerKey.press(e) },
        ) {
            window.minimumSize = Dimension(360, 560)
            val focused = LocalWindowInfo.current.isWindowFocused
            LaunchedEffect(focused) { if (!focused) LearnerKey.letGo() }
            // Hindi, Marathi and Gujarati, before the first screen draws (in-memory fonts load at once).
            val fonts = LocalFontFamilyResolver.current
            remember(fonts) { runBlocking { preloadScriptFonts(fonts) } }
            GrammarPowerApp(vm)
        }
    }
}

/** A learner's keys (1 to 9, Enter) go to the app first. Holding a key down counts once. */
private object LearnerKey {
    private val names = listOf(Key.One, Key.Two, Key.Three, Key.Four, Key.Five, Key.Six, Key.Seven, Key.Eight, Key.Nine)
        .mapIndexed { i, k -> k to "${i + 1}" }.toMap() +
        listOf(Key.NumPad1, Key.NumPad2, Key.NumPad3, Key.NumPad4, Key.NumPad5, Key.NumPad6, Key.NumPad7, Key.NumPad8, Key.NumPad9)
            .mapIndexed { i, k -> k to "${i + 1}" } + mapOf(Key.Tab to "Tab", Key.Enter to "Enter", Key.NumPadEnter to "Enter",
            Key.A to "A", Key.B to "B", Key.C to "C", Key.D to "D", Key.DirectionLeft to "ArrowLeft", Key.DirectionRight to "ArrowRight")
    /** The keys that are down, and whether the app used them: their repeats and their release go the same way. */
    private val held = mutableMapOf<Key, Boolean>()
    fun press(e: KeyEvent): Boolean {
        val name = names[e.key] ?: return false
        if (e.type == KeyEventType.KeyUp) return held.remove(e.key) ?: false
        held[e.key]?.let { return it }
        if (e.type != KeyEventType.KeyDown || e.isCtrlPressed || e.isAltPressed || e.isMetaPressed) return false
        return LearnerKeys.press(name).also { held[e.key] = it }
    }
    /** The window lost the keyboard, so it won't hear the keys come up. */
    fun letGo() = held.clear()
}
