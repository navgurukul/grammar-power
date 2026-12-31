package org.navgurukul.grammarpower.voice

import android.media.AudioTrack
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Android must accept the sound buffer the voice asks for, or every sentence goes to the phone's voice without a word. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class NavVoiceTrackTest {
    @Test fun theBufferIsWholeSamplesAtAnyRate() {
        for (rate in listOf(16000, 22050, 24000, 44100)) for (min in listOf(-2, 0, 3528, 22050, 30001)) {
            val bytes = NavVoice.bufferBytes(rate, min)
            assertEquals("$rate $min", 0, bytes % 4)
            assert(bytes >= min)
        }
    }

    @Test fun androidOpensATrackAtTheVoicesRate() {
        val track = NavVoice.newTrack(22050)
        assertEquals(AudioTrack.STATE_INITIALIZED, track.state)
        track.release()
    }
}
