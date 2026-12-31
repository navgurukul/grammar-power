package org.navgurukul.grammarpower.desktop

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

/** Grammar Power for Windows: one window at phone-like proportions, showing the same screens as the Android app. */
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
            onPreviewKeyEvent = { e -> e.key == Key.Escape && e.type == KeyEventType.KeyDown && DesktopBack.dispatch() },
        ) {
            window.minimumSize = Dimension(360, 560)
            // Hindi, Marathi and Gujarati, before the first screen draws (in-memory fonts load at once).
            val fonts = LocalFontFamilyResolver.current
            remember(fonts) { runBlocking { preloadScriptFonts(fonts) } }
            GrammarPowerApp(vm)
        }
    }
}
