package com.movozen.pocketdashcam

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Binder
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.core.app.NotificationCompat
import com.movozen.pocketdashcam.util.RtmpUrlBuilder
import com.movozen.pocketdashcam.util.StreamConfig
import com.pedro.common.ConnectChecker
import com.pedro.library.rtmp.RtmpCamera2
import com.pedro.library.view.OpenGlView

class DashcamService : Service(), ConnectChecker {

    companion object {
        private const val TAG = "DashcamService"
        private const val NOTIFICATION_ID = 1001
    }

    interface StreamStateListener {
        fun onConnected()
        fun onDisconnected()
        fun onConnectionFailed(reason: String)
        fun onReconnecting()
        fun onTelemetryUpdate(bitrateKbps: Long, fps: Int, durationSec: Long)
    }

    private var rtmpCameraFront: RtmpCamera2? = null
    private var rtmpCameraBack: RtmpCamera2? = null

    var isStreaming = false
        private set

    var rollNumber: String = "22BCS0421"
    var isDualMode: Boolean = false

    private var listener: StreamStateListener? = null
    private val binder = LocalBinder()
    private val mainHandler = Handler(Looper.getMainLooper())

    private var streamStartTime: Long = 0
    private var isReconnecting = false
    private var currentBitrateKbps: Long = 0

    private val telemetryRunnable = object : Runnable {
        override fun run() {
            if (isStreaming) {
                val duration = if (streamStartTime > 0) (System.currentTimeMillis() - streamStartTime) / 1000 else 0
                val bitrate = currentBitrateKbps
                val fps = StreamConfig.VIDEO_FPS
                listener?.onTelemetryUpdate(bitrate, fps, duration)
                mainHandler.postDelayed(this, 1000)
            }
        }
    }

    inner class LocalBinder : Binder() {
        fun getService(): DashcamService = this@DashcamService
    }

    override fun onBind(intent: Intent?): IBinder = binder

    fun setListener(listener: StreamStateListener?) {
        this.listener = listener
    }

    fun initCameraViews(frontGlView: OpenGlView, backGlView: OpenGlView? = null) {
        rtmpCameraFront = RtmpCamera2(frontGlView, this)
        if (backGlView != null) {
            rtmpCameraBack = RtmpCamera2(backGlView, object : ConnectChecker {
                override fun onConnectionStarted(url: String) {}
                override fun onConnectionSuccess() { Log.d(TAG, "Back Camera Connected") }
                override fun onConnectionFailed(reason: String) { Log.e(TAG, "Back Camera Failed: $reason") }
                override fun onNewBitrate(bitrate: Long) {}
                override fun onDisconnect() { Log.d(TAG, "Back Camera Disconnected") }
                override fun onAuthError() {}
                override fun onAuthSuccess() {}
            })
        }
    }

    fun startStreaming(rollNo: String, dualCam: Boolean): Boolean {
        val sanitizedRoll = RtmpUrlBuilder.sanitizeRollNumber(rollNo)
        if (!RtmpUrlBuilder.isValidRollNumber(sanitizedRoll)) {
            Log.e(TAG, "Invalid roll number format: $rollNo")
            return false
        }

        this.rollNumber = sanitizedRoll
        this.isDualMode = dualCam

        val frontStreamUrl = RtmpUrlBuilder.buildFrontStreamUrl(rollNumber)
        val backStreamUrl = RtmpUrlBuilder.buildBackStreamUrl(rollNumber)

        startForegroundServiceNotification()

        // Configure video settings: 1280x720 (720p), 25 fps, 1.5 Mbps bitrate, GOP 2s
        val frontVidOk = rtmpCameraFront?.prepareVideo(
            StreamConfig.VIDEO_WIDTH,
            StreamConfig.VIDEO_HEIGHT,
            StreamConfig.VIDEO_FPS,
            StreamConfig.VIDEO_BITRATE_BPS,
            StreamConfig.VIDEO_GOP_KEYFRAME_SEC,
            0
        ) ?: false

        val frontAudOk = rtmpCameraFront?.prepareAudio(
            StreamConfig.AUDIO_BITRATE_BPS,
            StreamConfig.AUDIO_SAMPLE_RATE,
            StreamConfig.AUDIO_IS_STEREO,
            StreamConfig.AUDIO_ECHO_CANCELER,
            StreamConfig.AUDIO_NOISE_SUPPRESSOR
        ) ?: false

        var backVidOk = false
        var backAudOk = false
        if (isDualMode && rtmpCameraBack != null) {
            try {
                backVidOk = rtmpCameraBack?.prepareVideo(
                    StreamConfig.VIDEO_WIDTH,
                    StreamConfig.VIDEO_HEIGHT,
                    StreamConfig.VIDEO_FPS,
                    StreamConfig.VIDEO_BITRATE_BPS,
                    StreamConfig.VIDEO_GOP_KEYFRAME_SEC,
                    0
                ) ?: false
                backAudOk = rtmpCameraBack?.prepareAudio(
                    StreamConfig.AUDIO_BITRATE_BPS,
                    StreamConfig.AUDIO_SAMPLE_RATE,
                    StreamConfig.AUDIO_IS_STEREO,
                    StreamConfig.AUDIO_ECHO_CANCELER,
                    StreamConfig.AUDIO_NOISE_SUPPRESSOR
                ) ?: false
            } catch (e: Exception) {
                Log.w(TAG, "Concurrent dual camera hardware opening failed, fallback to single front camera: ${e.message}")
            }
        }

        if (frontVidOk && frontAudOk) {
            rtmpCameraFront?.startStream(frontStreamUrl)
            if (isDualMode && backVidOk && backAudOk) {
                rtmpCameraBack?.startStream(backStreamUrl)
            }

            isStreaming = true
            streamStartTime = System.currentTimeMillis()
            mainHandler.post(telemetryRunnable)
            return true
        }

        stopForegroundService()
        return false
    }

    fun stopStreaming() {
        if (rtmpCameraFront?.isStreaming == true) {
            rtmpCameraFront?.stopStream()
        }
        if (rtmpCameraBack?.isStreaming == true) {
            rtmpCameraBack?.stopStream()
        }
        isStreaming = false
        streamStartTime = 0
        mainHandler.removeCallbacks(telemetryRunnable)
        stopForegroundService()
        listener?.onDisconnected()
    }

    fun switchCamera() {
        if (rtmpCameraFront?.isStreaming == true || rtmpCameraFront?.isOnPreview == true) {
            rtmpCameraFront?.switchCamera()
        }
    }

    private fun startForegroundServiceNotification() {
        val notificationIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, notificationIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification: Notification = NotificationCompat.Builder(this, DashcamApp.CHANNEL_ID)
            .setContentTitle("Movozen Pocket Dashcam")
            .setContentText("LIVE RTMP Stream: ${rollNumber}_front")
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val serviceType = ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            startForeground(NOTIFICATION_ID, notification, serviceType)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun stopForegroundService() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
    }

    // ConnectChecker Implementation
    override fun onConnectionStarted(url: String) {
        Log.d(TAG, "Stream connecting to: $url")
    }

    override fun onConnectionSuccess() {
        Log.d(TAG, "Stream Connected Successfully!")
        isReconnecting = false
        listener?.onConnected()
    }

    override fun onConnectionFailed(reason: String) {
        Log.e(TAG, "Stream Connection Failed: $reason")
        listener?.onConnectionFailed(reason)

        // Tier 3: Auto-reconnect when network drops
        if (isStreaming && !isReconnecting) {
            isReconnecting = true
            listener?.onReconnecting()
            mainHandler.postDelayed({
                if (isStreaming) {
                    val frontUrl = RtmpUrlBuilder.buildFrontStreamUrl(rollNumber)
                    if (rtmpCameraFront?.isStreaming == false) {
                        rtmpCameraFront?.startStream(frontUrl)
                    }
                }
            }, 3000)
        }
    }

    override fun onNewBitrate(bitrate: Long) {
        currentBitrateKbps = bitrate / 1000
    }

    override fun onDisconnect() {
        Log.d(TAG, "Stream Disconnected")
        if (!isReconnecting) {
            listener?.onDisconnected()
        }
    }

    override fun onAuthError() {
        listener?.onConnectionFailed("RTMP Authentication Error")
    }

    override fun onAuthSuccess() {}
}
