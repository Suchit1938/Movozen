package com.movozen.pocketdashcam

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build

class DashcamApp : Application() {

    companion object {
        const val CHANNEL_ID = "dashcam_stream_channel"
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Dashcam Live Streaming",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Foreground service channel for Movozen live dashcam streaming"
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }
}
