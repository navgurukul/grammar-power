package org.navgurukul.grammarpower

import java.io.BufferedWriter
import java.io.OutputStreamWriter
import java.util.Base64
import java.util.concurrent.TimeUnit

/**
 * Windows' own offline voice (System.Speech), through one PowerShell process that stays open and reads commands on
 * stdin: starting PowerShell for each sentence would take about a second on a slow laptop.
 *
 * It starts on the first sentence. If PowerShell or the voice is missing, or this isn't Windows, it stays silent; it
 * never throws.
 */
class WindowsVoice : Voice {
    private val onWindows = System.getProperty("os.name").orEmpty().startsWith("Windows", ignoreCase = true)
    private var process: Process? = null
    private var input: BufferedWriter? = null
    private var failed = false

    override var slow: Boolean = false
        set(v) { field = v; if (process != null) send("\$s.Rate = ${rate()}") }

    /** System.Speech rates run from -10 to 10; Android's 0.9 and 0.65 sound about like -1 and -4. */
    private fun rate() = if (slow) -4 else -1

    @Synchronized
    private fun start(): Boolean {
        if (input != null) return true
        if (failed || !onWindows) return false
        return runCatching {
            val p = ProcessBuilder("powershell.exe", "-NoLogo", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass", "-Command", "-")
                .redirectErrorStream(true)
                .start()
            // Drain PowerShell's output so it never blocks on a full pipe.
            Thread({ quietly { p.inputStream.use { s -> val b = ByteArray(4096); while (s.read(b) >= 0) continue } } }, "voice-output")
                .apply { isDaemon = true }.start()
            process = p
            input = BufferedWriter(OutputStreamWriter(p.outputStream, Charsets.US_ASCII))
            // One statement per line: PowerShell runs each line of stdin as it arrives.
            send("Add-Type -AssemblyName System.Speech")
            send("\$s = New-Object System.Speech.Synthesis.SpeechSynthesizer")
            send("\$s.SetOutputToDefaultAudioDevice()")
            // An Indian or British English voice if one is installed, as on Android; else Windows' default voice.
            send("foreach (\$c in @('en-IN','en-GB','en-US')) { \$v = \$s.GetInstalledVoices() | Where-Object { \$_.Enabled -and \$_.VoiceInfo.Culture.Name -eq \$c } | Select-Object -First 1; if (\$v) { \$s.SelectVoice(\$v.VoiceInfo.Name); break } }")
            send("\$s.Rate = ${rate()}")
            Runtime.getRuntime().addShutdownHook(Thread { close() })
            true
        }.getOrElse { failed = true; close(); false }
    }

    @Synchronized
    private fun send(line: String) {
        val w = input ?: return
        runCatching { w.write(line); w.write("\r\n"); w.flush() }.onFailure { failed = true; close() }
    }

    override fun say(text: String) {
        val spoken = text.replace("___", "blank").replace(Regex("\\s+"), " ").trim()
        if (spoken.isEmpty() || !start()) return
        // The text travels as Base64 of UTF-8, so quotes, dashes and any script reach the voice unchanged.
        val b64 = Base64.getEncoder().encodeToString(spoken.toByteArray(Charsets.UTF_8))
        send("\$s.SpeakAsyncCancelAll(); [void]\$s.SpeakAsync([Text.Encoding]::UTF8.GetString([Convert]::FromBase64String('$b64')))")
    }

    override fun stop() { if (input != null) send("\$s.SpeakAsyncCancelAll()") }

    @Synchronized
    override fun close() {
        val p = process ?: return
        quietly { input?.write("exit\r\n"); input?.flush(); input?.close() }
        input = null
        process = null
        quietly { if (!p.waitFor(1, TimeUnit.SECONDS)) p.destroy() }
    }

    private inline fun quietly(block: () -> Unit) { try { block() } catch (_: Exception) {} }
}
