package org.navgurukul.grammarpower.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import com.google.android.play.core.assetpacks.AssetPackManager
import com.google.android.play.core.assetpacks.AssetPackManagerFactory
import com.google.android.play.core.assetpacks.AssetPackStateUpdateListener
import com.google.android.play.core.assetpacks.model.AssetPackStatus
import com.k2fsa.sherpa.onnx.GenerationConfig
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig
import org.navgurukul.grammarpower.BuildConfig
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/**
 * NavGurukul's own Hindi + English voice (a Piper voice), read on the phone by sherpa-onnx 1.13.8, offline.
 *
 * The voice comes in the Play asset pack "voicepack" (fast-follow: Play downloads it right after install). Until it is
 * there, or if the engine fails on this phone, [ready] stays false and the caller reads with the phone's voice.
 * Everything heavy (loading the 32 MB model, speaking) runs on one background thread, never on the main thread.
 */
class NavVoice(ctx: Context) {
    enum class State { DOWNLOADING, READY, MISSING }

    private val app = ctx.applicationContext
    private val worker = Executors.newSingleThreadExecutor { r -> Thread(r, "navgurukul-voice").apply { isDaemon = true } }

    @Volatile var state: State = State.DOWNLOADING
        private set
    val ready: Boolean get() = state == State.READY

    private var tts: OfflineTts? = null // only touched on [worker]
    @Volatile private var track: AudioTrack? = null
    /** Bumped by every [say] and [stop]: a line still being made for an older number stops. */
    private val turn = AtomicInteger()

    private val packs: AssetPackManager? = runCatching { AssetPackManagerFactory.getInstance(app) }.getOrNull()
    private val listener = AssetPackStateUpdateListener { s ->
        if (s.name() != PACK) return@AssetPackStateUpdateListener
        when (s.status()) {
            AssetPackStatus.COMPLETED -> worker.execute { load() }
            AssetPackStatus.FAILED, AssetPackStatus.CANCELED -> if (state != State.READY) state = State.MISSING
            else -> {}
        }
    }

    // A crash inside the engine ends the app, and no catch can stop it. So each call into it leaves a mark first and
    // takes it away after. Two calls in a row that never came back, and this version leaves the engine alone.
    private val marks = app.getSharedPreferences("voice_engine", Context.MODE_PRIVATE)
    private val mark = "unfinished_${BuildConfig.VERSION_CODE}"
    private fun <T> guarded(call: () -> T): T {
        marks.edit().putInt(mark, marks.getInt(mark, 0) + 1).commit() // on disk before the call
        try { return call() } finally { marks.edit().putInt(mark, 0).apply() }
    }

    private var started = false

    /** Gets the voice ready. Called only once the learner's pick is this voice: nobody else needs the engine. */
    fun start() {
        if (started) return
        started = true
        if (packs == null || marks.getInt(mark, 0) >= MOST_UNFINISHED) { state = State.MISSING; return }
        runCatching { packs?.registerListener(listener) }
        worker.execute {
            load()
            if (state != State.READY) ask()
        }
    }

    /** The pack isn't on the phone yet: make sure Play is bringing it (it does by itself after install). */
    private fun ask() {
        val p = packs ?: return
        runCatching {
            p.getPackStates(listOf(PACK)).addOnSuccessListener { states ->
                when (states.packStates()[PACK]?.status()) {
                    AssetPackStatus.COMPLETED -> worker.execute { load() }
                    AssetPackStatus.PENDING, AssetPackStatus.DOWNLOADING, AssetPackStatus.TRANSFERRING,
                    AssetPackStatus.WAITING_FOR_WIFI, AssetPackStatus.REQUIRES_USER_CONFIRMATION -> {}
                    else -> runCatching { p.fetch(listOf(PACK)).addOnFailureListener { if (state != State.READY) state = State.MISSING } }
                }
            }.addOnFailureListener { if (state != State.READY) state = State.MISSING } // not installed from Play
        }.onFailure { state = State.MISSING }
    }

    /** Loads the voice from the pack's folder on disk and speaks one short line silently, so the first tap is quick. */
    private fun load() {
        if (tts != null) return
        val dir = runCatching { packs?.getPackLocation(PACK)?.assetsPath() }.getOrNull()?.let { File(it, "voice") } ?: return
        val model = File(dir, "model.onnx")
        val tokens = File(dir, "tokens.txt")
        val data = File(dir, "espeak-ng-data")
        if (!model.isFile || !tokens.isFile || !data.isDirectory) return
        // Also keeps out the pack of 1.2.12 (34), which can still be on the phone while Play brings the new one.
        if (!runCatching { VoiceTokens.valid(tokens.readText()) }.getOrDefault(false)) return
        try {
            val vits = OfflineTtsVitsModelConfig(
                model = model.path, tokens = tokens.path, dataDir = data.path, lexicon = "",
                noiseScale = 0.667f, noiseScaleW = 0.8f, lengthScale = 1.0f,
            )
            val config = OfflineTtsConfig(
                model = OfflineTtsModelConfig(vits = vits, numThreads = 2, debug = false, provider = "cpu"),
                maxNumSentences = 1,
            )
            tts = guarded {
                OfflineTts(config = config).also { it.generateWithConfig(SpeechText.forVoice("Hello"), settings(1.0f)) } // warm up
            }
            state = State.READY
        } catch (e: Throwable) { // no native library for this phone, a broken file...: the phone's voice reads instead
            state = State.MISSING
        }
    }

    /**
     * Reads [line] (already through [SpeechText.forVoice]) at [speed]. False when the voice isn't ready, so the
     * caller uses the phone's voice. [failed] runs if making the sound fails after all.
     */
    fun say(line: String, speed: Float, failed: () -> Unit): Boolean {
        if (!ready || line.isBlank()) return false
        val mine = turn.incrementAndGet()
        silence()
        worker.execute {
            if (turn.get() != mine) return@execute
            val engine = tts ?: return@execute failed()
            try {
                // Not generateWithConfigAndCallback: the engine looks for invoke(float[]) on the callback, which Kotlin 2's
                // lambdas don't have, and the app ends. A line is one sentence, so waiting for all of it costs nothing.
                val samples = guarded { engine.generateWithConfig(line, settings(speed)) }.samples
                if (turn.get() != mine) return@execute
                val out = trackFor(engine.sampleRate())
                out.play()
                play(out, samples, mine)
                if (turn.get() == mine) out.stop() // plays what is left, then stops
            } catch (e: Throwable) {
                Log.w("NavVoice", "Could not read a line; the phone's voice reads it", e)
                if (turn.get() == mine) failed()
            }
        }
        return true
    }

    /**
     * Writes [samples] a little at a time, so a [stop] (pause + flush) frees a waiting write at once and the line
     * ends there; one big blocking write into a paused track would wait for ever. False once another turn began.
     */
    private fun play(out: AudioTrack, samples: FloatArray, mine: Int): Boolean {
        var at = 0
        while (at < samples.size) {
            if (turn.get() != mine) return false
            val n = out.write(samples, at, minOf(CHUNK, samples.size - at), AudioTrack.WRITE_BLOCKING)
            if (n <= 0) return false
            at += n
        }
        return turn.get() == mine
    }

    fun stop() {
        turn.incrementAndGet()
        silence()
    }

    fun close() {
        stop()
        runCatching { packs?.unregisterListener(listener) }
        worker.execute {
            runCatching { tts?.release() }
            tts = null
            runCatching { track?.release() }
            track = null
        }
        worker.shutdown()
    }

    private fun silence() {
        track?.let { runCatching { it.pause(); it.flush() } }
    }

    private fun settings(speed: Float) = GenerationConfig(silenceScale = 1.0f, speed = speed, sid = 0)

    private fun trackFor(rate: Int): AudioTrack {
        track?.let { if (it.sampleRate == rate && it.state == AudioTrack.STATE_INITIALIZED) return it; runCatching { it.release() } }
        return newTrack(rate).also { track = it }
    }

    companion object {
        const val PACK = "voicepack"
        private const val MOST_UNFINISHED = 2 // one can be the learner closing the app at that moment
        private const val CHUNK = 1024 // samples per write: well under the track's buffer
        private const val SAMPLE_BYTES = 4 // one float

        /**
         * About a quarter of a second of sound, in bytes. Always whole samples: Android refuses any other size, and until
         * 1.2.12 (35) this was 22050, so every sentence fell back to the phone's voice.
         */
        internal fun bufferBytes(rate: Int, min: Int): Int {
            val bytes = maxOf(min, rate / 4 * SAMPLE_BYTES, CHUNK * 2 * SAMPLE_BYTES)
            return (bytes + SAMPLE_BYTES - 1) / SAMPLE_BYTES * SAMPLE_BYTES
        }

        internal fun newTrack(rate: Int): AudioTrack {
            val min = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_FLOAT)
            return AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_FLOAT).setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(bufferBytes(rate, min))
                .build()
        }
    }
}
