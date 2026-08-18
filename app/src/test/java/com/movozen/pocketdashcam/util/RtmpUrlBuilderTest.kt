package com.movozen.pocketdashcam.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RtmpUrlBuilderTest {

    @Test
    fun testSanitizeRollNumber() {
        assertEquals("22BCS0421", RtmpUrlBuilder.sanitizeRollNumber("  22bcs0421  "))
        assertEquals("22BCS0421", RtmpUrlBuilder.sanitizeRollNumber("22bcs0421"))
        assertEquals("ROLL123", RtmpUrlBuilder.sanitizeRollNumber("roll 123"))
        assertEquals("", RtmpUrlBuilder.sanitizeRollNumber(null))
    }

    @Test
    fun testBuildFrontStreamUrl() {
        val expected = "rtmp://15.207.177.194:1936/hackathon/22BCS0421_front"
        assertEquals(expected, RtmpUrlBuilder.buildFrontStreamUrl("22bcs0421"))
    }

    @Test
    fun testBuildBackStreamUrl() {
        val expected = "rtmp://15.207.177.194:1936/hackathon/22BCS0421_back"
        assertEquals(expected, RtmpUrlBuilder.buildBackStreamUrl("22bcs0421"))
    }

    @Test
    fun testIsValidRollNumber() {
        assertTrue(RtmpUrlBuilder.isValidRollNumber("22BCS0421"))
        assertTrue(RtmpUrlBuilder.isValidRollNumber("bcs123"))
        assertFalse(RtmpUrlBuilder.isValidRollNumber(""))
        assertFalse(RtmpUrlBuilder.isValidRollNumber("AB")) // too short
        assertFalse(RtmpUrlBuilder.isValidRollNumber("INVALID@#$"))
    }
}
