package com.beatlab.app

import com.beatlab.app.audio.AudioDecoder
import org.junit.Assert.assertEquals
import org.junit.Test

class AudioDecoderTest {
    @Test fun trimsSilenceBeforeTheHitKeepingOneMillisecond() {
        val sr = 48000
        val data = FloatArray(sr) { if (it >= 4800) 0.5f else 0f } // hit at 100 ms
        val trimmed = AudioDecoder.trimLeadingSilence(data, sr)
        assertEquals(sr - 4800 + 48, trimmed.size)
        assertEquals(0f, trimmed[0], 0f)
        assertEquals(0.5f, trimmed[48], 0f)
    }

    @Test fun keepsSoundThatStartsImmediately() {
        val data = floatArrayOf(0.4f, 0.2f, 0f)
        assertEquals(3, AudioDecoder.trimLeadingSilence(data, 48000).size)
    }
}
