package com.movozen.pocketdashcam

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.view.SurfaceHolder
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.movozen.pocketdashcam.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity(), DashcamService.StreamStateListener, SurfaceHolder.Callback {

    private lateinit var binding: ActivityMainBinding
    private var dashcamService: DashcamService? = null
    private var isBound = false
    private var isDualModeActive = false

    private val permissionsToRequest = mutableListOf(
        Manifest.permission.CAMERA,
        Manifest.permission.RECORD_AUDIO
    ).apply {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.entries.all { it.value }
        if (allGranted) {
            setupCameraView()
        } else {
            Toast.makeText(this, "Camera & Audio permissions are required to stream!", Toast.LENGTH_LONG).show()
        }
    }

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val binder = service as DashcamService.LocalBinder
            dashcamService = binder.getService()
            dashcamService?.setListener(this@MainActivity)
            dashcamService?.initCameraViews(binding.openglView, if (isDualModeActive) binding.openglViewSecondary else null)
            isBound = true
            updateUiState()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            dashcamService = null
            isBound = false
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.openglView.holder.addCallback(this)
        
        setupClickListeners()
        checkAndRequestPermissions()

        // Bind DashcamService
        val serviceIntent = Intent(this, DashcamService::class.java)
        startService(serviceIntent)
        bindService(serviceIntent, serviceConnection, Context.BIND_AUTO_CREATE)
    }

    private fun setupClickListeners() {
        binding.btnStartStop.setOnClickListener {
            val rollNo = binding.etRollNo.text.toString().trim().uppercase()
            if (rollNo.isEmpty()) {
                binding.etRollNo.error = "Enter valid Roll Number"
                return@setOnClickListener
            }

            if (dashcamService?.isStreaming == true) {
                dashcamService?.stopStreaming()
                updateUiState()
            } else {
                val started = dashcamService?.startStreaming(rollNo, isDualModeActive) ?: false
                if (!started) {
                    Toast.makeText(this, "Failed to start streaming stream!", Toast.LENGTH_SHORT).show()
                }
                updateUiState()
            }
        }

        binding.btnSwitchCam.setOnClickListener {
            dashcamService?.switchCamera()
        }

        binding.btnDualStream.setOnClickListener {
            isDualModeActive = !isDualModeActive
            if (isDualModeActive) {
                binding.openglViewSecondary.visibility = View.VISIBLE
                binding.btnDualStream.text = "DUAL CAM: ON"
                binding.btnDualStream.setTextColor(Color.parseColor("#10B981"))
            } else {
                binding.openglViewSecondary.visibility = View.GONE
                binding.btnDualStream.text = "DUAL CAM STREAM"
                binding.btnDualStream.setTextColor(Color.parseColor("#818CF8"))
            }
            dashcamService?.initCameraViews(binding.openglView, if (isDualModeActive) binding.openglViewSecondary else null)
        }
    }

    private fun checkAndRequestPermissions() {
        val missingPermissions = permissionsToRequest.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missingPermissions.isNotEmpty()) {
            permissionLauncher.launch(missingPermissions.toTypedArray())
        } else {
            setupCameraView()
        }
    }

    private fun setupCameraView() {
        dashcamService?.initCameraViews(binding.openglView, if (isDualModeActive) binding.openglViewSecondary else null)
    }

    private fun updateUiState() {
        val streaming = dashcamService?.isStreaming == true
        if (streaming) {
            binding.btnStartStop.text = getString(R.string.btn_stop_stream)
            binding.btnStartStop.setBackgroundColor(Color.parseColor("#334155"))
            binding.tvStatus.text = getString(R.string.status_live)
            binding.tvStatus.setTextColor(Color.parseColor("#10B981"))
            binding.etRollNo.isEnabled = false
            binding.btnDualStream.isEnabled = false
        } else {
            binding.btnStartStop.text = getString(R.string.btn_start_stream)
            binding.btnStartStop.setBackgroundColor(Color.parseColor("#EF4444"))
            binding.tvStatus.text = getString(R.string.status_offline)
            binding.tvStatus.setTextColor(Color.parseColor("#94A3B8"))
            binding.etRollNo.isEnabled = true
            binding.btnDualStream.isEnabled = true
        }
    }

    // DashcamService StreamStateListener Callbacks
    override fun onConnected() {
        runOnUiThread {
            binding.tvStatus.text = getString(R.string.status_live)
            binding.tvStatus.setTextColor(Color.parseColor("#10B981"))
            Toast.makeText(this, "● STREAM IS LIVE!", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onDisconnected() {
        runOnUiThread {
            updateUiState()
        }
    }

    override fun onConnectionFailed(reason: String) {
        runOnUiThread {
            binding.tvStatus.text = "FAILED: $reason"
            binding.tvStatus.setTextColor(Color.parseColor("#EF4444"))
            Toast.makeText(this, "Stream Failed: $reason", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onReconnecting() {
        runOnUiThread {
            binding.tvStatus.text = getString(R.string.status_reconnecting)
            binding.tvStatus.setTextColor(Color.parseColor("#F59E0B"))
        }
    }

    override fun onTelemetryUpdate(bitrateKbps: Long, fps: Int, durationSec: Long) {
        runOnUiThread {
            val minutes = durationSec / 60
            val seconds = durationSec % 60
            val timeStr = String.format("%02d:%02d", minutes, seconds)
            binding.tvTelemetry.text = "FPS: $fps | Bitrate: $bitrateKbps Kbps | $timeStr"
        }
    }

    // SurfaceHolder Callbacks
    override fun surfaceCreated(holder: SurfaceHolder) {
        setupCameraView()
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {}

    override fun surfaceDestroyed(holder: SurfaceHolder) {}

    override fun onDestroy() {
        super.onDestroy()
        if (isBound) {
            unbindService(serviceConnection)
            isBound = false
        }
    }
}
