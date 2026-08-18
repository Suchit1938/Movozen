package com.movozen.pocketdashcam.util

object RtmpUrlBuilder {

    const val BASE_URL = "rtmp://15.207.177.194:1936/hackathon/"
    const val VIEWER_URL = "http://15.207.177.194:8081/web/player.html"

    /**
     * Sanitizes roll number: removes spaces, converts to uppercase.
     */
    fun sanitizeRollNumber(input: String?): String {
        if (input.isNullOrBlank()) return ""
        return input.replace("\\s+".toRegex(), "").uppercase()
    }

    /**
     * Builds RTMP URL for front camera.
     * Example: rtmp://15.207.177.194:1936/hackathon/22BCS0421_front
     */
    fun buildFrontStreamUrl(rollNumber: String): String {
        val sanitized = sanitizeRollNumber(rollNumber)
        require(sanitized.isNotEmpty()) { "Roll Number cannot be empty" }
        return "${BASE_URL}${sanitized}_front"
    }

    /**
     * Builds RTMP URL for back camera.
     * Example: rtmp://15.207.177.194:1936/hackathon/22BCS0421_back
     */
    fun buildBackStreamUrl(rollNumber: String): String {
        val sanitized = sanitizeRollNumber(rollNumber)
        require(sanitized.isNotEmpty()) { "Roll Number cannot be empty" }
        return "${BASE_URL}${sanitized}_back"
    }

    /**
     * Validates if a roll number matches expected format (non-empty alphanumeric).
     */
    fun isValidRollNumber(rollNumber: String?): Boolean {
        val sanitized = sanitizeRollNumber(rollNumber)
        return sanitized.length in 3..30 && sanitized.matches("^[A-Z0-9]+$".toRegex())
    }
}
