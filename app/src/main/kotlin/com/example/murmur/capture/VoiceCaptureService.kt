package com.example.murmur.capture

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.murmur.R

/**
 * Explicit, user-initiated microphone foreground service active only while recording.
 * Displays a clear notification with a one-tap Stop action.
 */
class VoiceCaptureService : Service() {

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    if (intent?.action == ACTION_STOP_CAPTURE) {
      sendBroadcast(Intent(BROADCAST_STOP_CAPTURE).setPackage(packageName))
      stopForeground(STOP_FOREGROUND_REMOVE)
      stopSelf()
      return START_NOT_STICKY
    }

    ensureChannel()
    val notification = buildNotification()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      startForeground(
        NOTIFICATION_ID,
        notification,
        ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE,
      )
    } else {
      startForeground(NOTIFICATION_ID, notification)
    }
    return START_NOT_STICKY
  }

  private fun ensureChannel() {
    val nm = getSystemService(NotificationManager::class.java)
    if (nm.getNotificationChannel(CHANNEL_ID) == null) {
      val channel = NotificationChannel(
        CHANNEL_ID,
        "Voice Recording",
        NotificationManager.IMPORTANCE_LOW,
      ).apply {
        description = "Shown while Murmur is actively recording a voice note"
        setShowBadge(false)
      }
      nm.createNotificationChannel(channel)
    }
  }

  private fun buildNotification(): Notification {
    val openIntent = Intent(this, CaptureActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
    }
    val openPi = PendingIntent.getActivity(
      this,
      100,
      openIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    val stopIntent = Intent(this, VoiceCaptureService::class.java).apply {
      action = ACTION_STOP_CAPTURE
    }
    val stopPi = PendingIntent.getService(
      this,
      101,
      stopIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    return NotificationCompat.Builder(this, CHANNEL_ID)
      .setSmallIcon(R.drawable.ic_mic_notification)
      .setContentTitle("Murmur is listening")
      .setContentText("Recording offline on-device")
      .setOngoing(true)
      .setSilent(true)
      .setContentIntent(openPi)
      .addAction(0, "Stop & save", stopPi)
      .build()
  }

  companion object {
    const val CHANNEL_ID = "murmur_recording"
    const val NOTIFICATION_ID = 4001
    const val ACTION_STOP_CAPTURE = "com.example.murmur.ACTION_STOP_CAPTURE"
    const val BROADCAST_STOP_CAPTURE = "com.example.murmur.BROADCAST_STOP_CAPTURE"

    fun start(context: Context) {
      val intent = Intent(context, VoiceCaptureService::class.java)
      runCatching {
        context.startForegroundService(intent)
      }
    }

    fun stop(context: Context) {
      context.stopService(Intent(context, VoiceCaptureService::class.java))
    }
  }
}
