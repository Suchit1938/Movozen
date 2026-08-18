package com.movozen.pocketdashcam.util

object StreamConfig {
    const val VIDEO_WIDTH = 1280
    const val VIDEO_HEIGHT = 720
    const val VIDEO_FPS = 25
    const val VIDEO_BITRATE_BPS = 1_500_000 // 1.5 Mbps
    const val VIDEO_GOP_KEYFRAME_SEC = 2 // 2 seconds keyframe interval

    const val AUDIO_BITRATE_BPS = 128_000 // 128 Kbps
    const val AUDIO_SAMPLE_RATE = 44100 // 44.1 kHz AAC
    const val AUDIO_IS_STEREO = true
    const val AUDIO_ECHO_CANCELER = false
    const val AUDIO_NOISE_SUPPRESSOR = false

    fun isConfigValid(): Boolean {
        return VIDEO_WIDTH == 1280 &&
                VIDEO_HEIGHT == 720 &&
                VIDEO_FPS == 25 &&
                VIDEO_BITRATE_BPS in 1_000_000..2_000_000 &&
                VIDEO_GOP_KEYFRAME_SEC == 2
    }
}
