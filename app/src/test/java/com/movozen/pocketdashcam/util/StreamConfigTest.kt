package com.movozen.pocketdashcam.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamConfigTest {

    @Test
    fun testCodecConfigSettings() {
        assertEquals(1280, StreamConfig.VIDEO_WIDTH)
        assertEquals(720, StreamConfig.VIDEO_HEIGHT)
        assertEquals(25, StreamConfig.VIDEO_FPS)
        assertEquals(1_500_000, StreamConfig.VIDEO_BITRATE_BPS)
        assertEquals(2, StreamConfig.VIDEO_GOP_KEYFRAME_SEC)
        assertEquals(44100, StreamConfig.AUDIO_SAMPLE_RATE)
        assertTrue(StreamConfig.isConfigValid())
    }
}
