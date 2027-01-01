package org.navgurukul.grammarpower.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import org.navgurukul.voice.SharedVoice
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/**
 * Reads lines aloud in NavGurukul's own Hindi + English voice, offline. The voice itself, one copy for all our apps on a
 * phone, is [SharedVoice]; this class plays what it makes. Until it is ready the caller reads with the phone's voice.
 * Everything heavy runs on one background thread, never on the main thread.
 */
class NavVoice(ctx: Context) {
    private val worker = Executors.newSingleThreadExecutor { r -> Thread(r, "voice-player").apply { isDaemon = true } }
    private val voice = SharedVoice.of(ctx)
    val state: SharedVoice.State get() = voice.state

    @Volatile private var track: AudioTrack? = null
    /** Bumped by every [say] and [stop]: a line still being made for an older number stops. */
    private val turn = AtomicInteger()

    /** Gets the voice ready. Called only once the learner's pick is this voice: nobody else needs it. */
    fun start() = voice.start()

    /**
     * Reads [line] (already through [SpeechText.forVoice]) at [speed]. False when the voice isn't ready, so the
     * caller uses the phone's voice. [failed] runs if making the sound fails after all.
     */
    fun say(line: String, speed: Float, failed: () -> Unit): Boolean {
        if (!voice.ready || line.isBlank()) return false
        val mine = turn.incrementAndGet()
        silence()
        worker.execute {
            if (turn.get() != mine) return@execute
            try {
                val sound = voice.say(line, speed)
                if (turn.get() != mine) return@execute
                if (sound == null) return@execute failed()
                val out = trackFor(sound.rate)
                out.play()
                play(out, sound.samples, mine)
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
        worker.execute {
            runCatching { track?.release() }
            track = null
        }
        worker.shutdown()
    }

    private fun silence() {
        track?.let { runCatching { it.pause(); it.flush() } }
    }

    private fun trackFor(rate: Int): AudioTrack {
        track?.let { if (it.sampleRate == rate && it.state == AudioTrack.STATE_INITIALIZED) return it; runCatching { it.release() } }
        return newTrack(rate).also { track = it }
    }

    companion object {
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
