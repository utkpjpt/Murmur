package com.example.murmur

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.example.murmur.domain.model.MurmurSettings
import com.example.murmur.ui.theme.MurmurTheme
import com.example.murmur.work.NotificationHelper

class MainActivity : ComponentActivity() {

  private var deepLinkNoteId by mutableStateOf<String?>(null)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    deepLinkNoteId = intent?.getStringExtra(NotificationHelper.EXTRA_NOTE_ID)

    enableEdgeToEdge()
    val container = (application as MurmurApplication).container

    setContent {
      val settings by container.settingsRepository.settings.collectAsState(initial = MurmurSettings())
      MurmurTheme(
        themeMode = settings.themeMode,
        dynamicColor = settings.dynamicColor,
      ) {
        Surface(
          modifier = Modifier.fillMaxSize(),
          color = MaterialTheme.colorScheme.background,
        ) {
          MainNavigation(
            container = container,
            initialNoteId = deepLinkNoteId,
          )
        }
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    deepLinkNoteId = intent.getStringExtra(NotificationHelper.EXTRA_NOTE_ID)
  }
}
