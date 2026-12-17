package com.example.service

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import com.example.R

class ScreenCaptureService : Service() {

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var capturedFrame = false

    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() {
            cleanupProjection()
            stopSelf()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            cleanupProjection()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        ensureChannel()
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
            ?: Activity.RESULT_CANCELED
        val resultData = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent?.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent?.getParcelableExtra(EXTRA_RESULT_DATA)
        }

        if (resultCode == Activity.RESULT_OK && resultData != null) {
            startSingleFrameCapture(resultCode, resultData)
        } else {
            ScreenCaptureRepository.setCaptureError("Screen capture permission was not granted.")
            stopSelf()
        }

        return START_NOT_STICKY
    }

    private fun startSingleFrameCapture(resultCode: Int, data: Intent) {
        try {
            cleanupProjection()
            val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            val projection = manager.getMediaProjection(resultCode, data)
            if (projection == null) {
                ScreenCaptureRepository.setCaptureError("Unable to obtain MediaProjection session.")
                stopSelf()
                return
            }
            mediaProjection = projection
            projection.registerCallback(projectionCallback, mainHandler)
            ScreenCaptureRepository.setProjectionActive(true)

            val metrics = resources.displayMetrics
            val scale = if (metrics.widthPixels > 1080) 1080f / metrics.widthPixels else 1f
            val width = (metrics.widthPixels * scale).toInt().coerceAtLeast(320)
            val height = (metrics.heightPixels * scale).toInt().coerceAtLeast(480)
            val density = metrics.densityDpi

            capturedFrame = false
            val reader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
            imageReader = reader
            reader.setOnImageAvailableListener({ imgReader ->
                if (capturedFrame) return@setOnImageAvailableListener
                val image = imgReader.acquireLatestImage() ?: return@setOnImageAvailableListener
                try {
                    val planes = image.planes
                    val buffer = planes[0].buffer
                    val pixelStride = planes[0].pixelStride
                    val rowStride = planes[0].rowStride
                    val rowPadding = rowStride - pixelStride * width
                    val rawBitmap = Bitmap.createBitmap(
                        width + rowPadding / pixelStride,
                        height,
                        Bitmap.Config.ARGB_8888
                    )
                    rawBitmap.copyPixelsFromBuffer(buffer)
                    val cropped = Bitmap.createBitmap(rawBitmap, 0, 0, width, height)
                    if (cropped != rawBitmap) {
                        rawBitmap.recycle()
                    }
                    capturedFrame = true
                    ScreenCaptureRepository.updateScreenshot(cropped)
                } catch (e: Exception) {
                    ScreenCaptureRepository.setCaptureError(e.localizedMessage ?: "Failed to decode captured frame.")
                } finally {
                    image.close()
                    // Keep short delay before ending single-shot capture so UI receives cleanly
                    mainHandler.postDelayed({
                        cleanupProjection()
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf()
                    }, 350L)
                }
            }, mainHandler)

            virtualDisplay = projection.createVirtualDisplay(
                "JarvisScreenVision",
                width,
                height,
                density,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                reader.surface,
                null,
                mainHandler
            )
        } catch (e: Exception) {
            ScreenCaptureRepository.setCaptureError(e.localizedMessage ?: "MediaProjection initialization failed.")
            cleanupProjection()
            stopSelf()
        }
    }

    private fun cleanupProjection() {
        virtualDisplay?.release()
        virtualDisplay = null
        imageReader?.close()
        imageReader = null
        mediaProjection?.unregisterCallback(projectionCallback)
        mediaProjection?.stop()
        mediaProjection = null
        ScreenCaptureRepository.setProjectionActive(false)
    }

    override fun onDestroy() {
        cleanupProjection()
        super.onDestroy()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                "JARVIS Screen Vision",
                NotificationManager.IMPORTANCE_LOW
            )
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("JARVIS AI Vision Active")
            .setContentText("Capturing screen frame with your permission")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setOngoing(true)
            .build()
    }

    companion object {
        const val ACTION_STOP = "com.example.action.STOP_SCREEN_CAPTURE"
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_RESULT_DATA = "result_data"
        private const val CHANNEL_ID = "jarvis_screen_capture"
        private const val NOTIFICATION_ID = 4102

        fun createStartIntent(context: Context, resultCode: Int, data: Intent): Intent {
            return Intent(context, ScreenCaptureService::class.java).apply {
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_RESULT_DATA, data)
            }
        }

        fun createStopIntent(context: Context): Intent {
            return Intent(context, ScreenCaptureService::class.java).apply {
                action = ACTION_STOP
            }
        }
    }
}
