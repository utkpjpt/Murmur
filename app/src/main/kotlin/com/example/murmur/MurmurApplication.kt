package com.example.murmur

import android.app.Application
import android.content.Context
import com.example.murmur.audio.NoteAudioPlayer
import com.example.murmur.capture.VoiceCaptureController
import com.example.murmur.data.crypto.AndroidKeystoreEncryptor
import com.example.murmur.data.db.MurmurDatabase
import com.example.murmur.data.repository.NoteRepository
import com.example.murmur.data.settings.SettingsRepository
import com.example.murmur.widget.WidgetRefresher
import com.example.murmur.work.NotificationHelper
import com.example.murmur.work.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class AppContainer(context: Context) {
  private val appContext = context.applicationContext
  private val database by lazy { MurmurDatabase.getInstance(appContext) }
  private val encryptor by lazy { AndroidKeystoreEncryptor() }

  val settingsRepository by lazy { SettingsRepository(appContext) }
  val noteRepository by lazy {
    NoteRepository(
      noteDao = database.noteDao(),
      encryptor = encryptor,
      onDataChanged = { WidgetRefresher.refreshAll(appContext) },
    )
  }
  val audioPlayer by lazy { NoteAudioPlayer() }
  val captureController by lazy { VoiceCaptureController(appContext) }
  val reminderScheduler by lazy { ReminderScheduler(appContext) }
}

class MurmurApplication : Application() {
  lateinit var container: AppContainer
    private set

  private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  override fun onCreate() {
    super.onCreate()
    container = AppContainer(this)
    NotificationHelper.ensureChannels(this)

    appScope.launch {
      val settings = container.settingsRepository.settings.first()
      container.reminderScheduler.scheduleDailyResurface(
        hour = settings.resurfaceHour,
        minute = settings.resurfaceMinute,
        enabled = settings.resurfaceEnabled,
      )
      container.reminderScheduler.scheduleAudioCleanup()
    }
  }
}
