package com.example.murmur.work

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.murmur.MainActivity
import com.example.murmur.MurmurApplication
import com.example.murmur.R
import com.example.murmur.domain.resurface.ResurfaceSelector
import java.time.Duration
import java.time.LocalTime
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

object NotificationHelper {
  const val CHANNEL_REMINDERS = "murmur_reminders"
  const val CHANNEL_RESURFACE = "murmur_resurface"

  const val EXTRA_NOTE_ID = "extra_note_id"
  const val ACTION_REMINDER_DONE = "com.example.murmur.ACTION_REMINDER_DONE"
  const val ACTION_REMINDER_SNOOZE = "com.example.murmur.ACTION_REMINDER_SNOOZE"
  const val ACTION_RESURFACE_LATER = "com.example.murmur.ACTION_RESURFACE_LATER"

  fun ensureChannels(context: Context) {
    val nm = context.getSystemService(NotificationManager::class.java)
    if (nm.getNotificationChannel(CHANNEL_REMINDERS) == null) {
      nm.createNotificationChannel(
        NotificationChannel(
          CHANNEL_REMINDERS,
          "Note Reminders",
          NotificationManager.IMPORTANCE_HIGH,
        ).apply {
          description = "Reminders extracted from your voice notes or set manually"
        },
      )
    }
    if (nm.getNotificationChannel(CHANNEL_RESURFACE) == null) {
      nm.createNotificationChannel(
        NotificationChannel(
          CHANNEL_RESURFACE,
          "Daily Resurface",
          NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
          description = "One quiet daily reminder of an unfinished task or forgotten idea"
        },
      )
    }
  }

  fun postReminderNotification(context: Context, noteId: String, title: String, body: String) {
    ensureChannels(context)
    val nm = context.getSystemService(NotificationManager::class.java)
    val notifId = noteId.hashCode()

    val openIntent = Intent(context, MainActivity::class.java).apply {
      putExtra(EXTRA_NOTE_ID, noteId)
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    val openPi = PendingIntent.getActivity(
      context,
      notifId,
      openIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val donePi = PendingIntent.getBroadcast(
      context,
      notifId + 1,
      Intent(context, NotificationActionReceiver::class.java).apply {
        action = ACTION_REMINDER_DONE
        putExtra(EXTRA_NOTE_ID, noteId)
      },
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val snoozePi = PendingIntent.getBroadcast(
      context,
      notifId + 2,
      Intent(context, NotificationActionReceiver::class.java).apply {
        action = ACTION_REMINDER_SNOOZE
        putExtra(EXTRA_NOTE_ID, noteId)
      },
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val notification = NotificationCompat.Builder(context, CHANNEL_REMINDERS)
      .setSmallIcon(R.drawable.ic_mic_notification)
      .setContentTitle(title.ifBlank { "Murmur reminder" })
      .setContentText(body)
      .setAutoCancel(true)
      .setContentIntent(openPi)
      .addAction(0, "Done", donePi)
      .addAction(0, "Snooze 1h", snoozePi)
      .build()

    runCatching { nm.notify(notifId, notification) }
  }

  fun postResurfaceNotification(context: Context, noteId: String, title: String, reason: String) {
    ensureChannels(context)
    val nm = context.getSystemService(NotificationManager::class.java)
    val notifId = 9001

    val openIntent = Intent(context, MainActivity::class.java).apply {
      putExtra(EXTRA_NOTE_ID, noteId)
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    val openPi = PendingIntent.getActivity(
      context,
      notifId,
      openIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val donePi = PendingIntent.getBroadcast(
      context,
      notifId + 1,
      Intent(context, NotificationActionReceiver::class.java).apply {
        action = ACTION_REMINDER_DONE
        putExtra(EXTRA_NOTE_ID, noteId)
      },
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val laterPi = PendingIntent.getBroadcast(
      context,
      notifId + 2,
      Intent(context, NotificationActionReceiver::class.java).apply {
        action = ACTION_RESURFACE_LATER
        putExtra(EXTRA_NOTE_ID, noteId)
      },
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val notification = NotificationCompat.Builder(context, CHANNEL_RESURFACE)
      .setSmallIcon(R.drawable.ic_mic_notification)
      .setContentTitle("Remember this? · $title")
      .setContentText(reason)
      .setAutoCancel(true)
      .setContentIntent(openPi)
      .addAction(0, "Done", donePi)
      .addAction(0, "Later", laterPi)
      .build()

    runCatching { nm.notify(notifId, notification) }
  }
}

class ReminderWorker(
  appContext: Context,
  params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
  override suspend fun doWork(): Result {
    val noteId = inputData.getString(NotificationHelper.EXTRA_NOTE_ID) ?: return Result.success()
    val container = (applicationContext as MurmurApplication).container
    val note = container.noteRepository.getNoteById(noteId) ?: return Result.success()
    if (note.isArchived || note.isCompleted || note.reminderAtMillis == null) return Result.success()

    NotificationHelper.postReminderNotification(
      context = applicationContext,
      noteId = note.id,
      title = note.title,
      body = note.previewText.ifBlank { note.reminderLabel ?: "Reminder" },
    )
    return Result.success()
  }
}

class ResurfaceWorker(
  appContext: Context,
  params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
  override suspend fun doWork(): Result {
    val container = (applicationContext as MurmurApplication).container
    val settings = container.settingsRepository.settings.first()
    if (!settings.resurfaceEnabled) return Result.success()

    val notes = container.noteRepository.getAllNotes()
    val candidate = ResurfaceSelector.select(notes = notes, maxCards = 1).firstOrNull() ?: return Result.success()
    NotificationHelper.postResurfaceNotification(
      context = applicationContext,
      noteId = candidate.note.id,
      title = candidate.note.title,
      reason = candidate.reason,
    )
    return Result.success()
  }
}

class AudioCleanupWorker(
  appContext: Context,
  params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
  override suspend fun doWork(): Result {
    val container = (applicationContext as MurmurApplication).container
    val settings = container.settingsRepository.settings.first()
    container.noteRepository.pruneExpiredAudio(settings.audioRetention)
    return Result.success()
  }
}

class NotificationActionReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    val noteId = intent.getStringExtra(NotificationHelper.EXTRA_NOTE_ID) ?: return
    val nm = context.getSystemService(NotificationManager::class.java)
    nm.cancel(noteId.hashCode())
    nm.cancel(9001)

    val app = context.applicationContext as? MurmurApplication ?: return
    val pendingResult = goAsync()
    CoroutineScope(Dispatchers.IO).launch {
      try {
        when (intent.action) {
          NotificationHelper.ACTION_REMINDER_DONE -> {
            app.container.noteRepository.handleResurfaceDone(noteId)
          }
          NotificationHelper.ACTION_REMINDER_SNOOZE -> {
            val snoozeAt = System.currentTimeMillis() + TimeUnit.HOURS.toMillis(1)
            val note = app.container.noteRepository.getNoteById(noteId)
            if (note != null) {
              app.container.noteRepository.saveNote(
                note.copy(reminderAtMillis = snoozeAt, reminderLabel = "In 1 hour"),
              )
              app.container.reminderScheduler.scheduleReminder(noteId, snoozeAt)
            }
          }
          NotificationHelper.ACTION_RESURFACE_LATER -> {
            app.container.noteRepository.handleResurfaceLater(noteId)
          }
        }
      } finally {
        pendingResult.finish()
      }
    }
  }
}

class ReminderScheduler(private val context: Context) {

  fun scheduleReminder(noteId: String, triggerAtMillis: Long) {
    val delayMs = (triggerAtMillis - System.currentTimeMillis()).coerceAtLeast(1_000L)
    val req = OneTimeWorkRequestBuilder<ReminderWorker>()
      .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
      .setInputData(workDataOf(NotificationHelper.EXTRA_NOTE_ID to noteId))
      .build()
    WorkManager.getInstance(context)
      .enqueueUniqueWork("reminder_$noteId", ExistingWorkPolicy.REPLACE, req)
  }

  fun cancelReminder(noteId: String) {
    WorkManager.getInstance(context).cancelUniqueWork("reminder_$noteId")
  }

  fun scheduleDailyResurface(hour: Int, minute: Int, enabled: Boolean) {
    val wm = WorkManager.getInstance(context)
    if (!enabled) {
      wm.cancelUniqueWork(WORK_RESURFACE)
      return
    }
    val now = ZonedDateTime.now()
    var next = now.with(LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59)))
    if (!next.isAfter(now)) {
      next = next.plusDays(1)
    }
    val initialDelayMin = Duration.between(now, next).toMinutes().coerceAtLeast(1L)
    val req = PeriodicWorkRequestBuilder<ResurfaceWorker>(24, TimeUnit.HOURS)
      .setInitialDelay(initialDelayMin, TimeUnit.MINUTES)
      .build()
    wm.enqueueUniquePeriodicWork(WORK_RESURFACE, ExistingPeriodicWorkPolicy.UPDATE, req)
  }

  fun scheduleAudioCleanup() {
    val req = PeriodicWorkRequestBuilder<AudioCleanupWorker>(24, TimeUnit.HOURS).build()
    WorkManager.getInstance(context)
      .enqueueUniquePeriodicWork(WORK_AUDIO_CLEANUP, ExistingPeriodicWorkPolicy.KEEP, req)
  }

  private companion object {
    const val WORK_RESURFACE = "murmur_daily_resurface"
    const val WORK_AUDIO_CLEANUP = "murmur_audio_cleanup"
  }
}
