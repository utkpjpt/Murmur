package com.example.murmur.audio

import android.media.MediaPlayer
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class AudioPlaybackState(
  val playingNoteId: String? = null,
  val isPlaying: Boolean = false,
  val positionMs: Long = 0L,
  val durationMs: Long = 0L,
)

class NoteAudioPlayer {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private val _state = MutableStateFlow(AudioPlaybackState())
  val state: StateFlow<AudioPlaybackState> = _state.asStateFlow()

  private var mediaPlayer: MediaPlayer? = null
  private var tickerJob: Job? = null

  fun playOrToggle(noteId: String, filePath: String) {
    val current = _state.value
    if (current.playingNoteId == noteId && mediaPlayer != null) {
      if (current.isPlaying) {
        pause()
      } else {
        resume()
      }
      return
    }
    startFresh(noteId, filePath, startPositionMs = 0L)
  }

  fun playFromWord(noteId: String, filePath: String, startMs: Long) {
    val current = _state.value
    if (current.playingNoteId == noteId && mediaPlayer != null) {
      seekTo(startMs)
      if (!current.isPlaying) resume()
    } else {
      startFresh(noteId, filePath, startPositionMs = startMs)
    }
  }

  private fun startFresh(noteId: String, filePath: String, startPositionMs: Long) {
    stop()
    val file = File(filePath)
    if (!file.exists() || file.length() == 0L) return

    runCatching {
      val player = MediaPlayer().apply {
        setDataSource(file.absolutePath)
        prepare()
        if (startPositionMs > 0L) {
          seekTo(startPositionMs.toInt().coerceIn(0, duration))
        }
        setOnCompletionListener {
          _state.value = _state.value.copy(isPlaying = false, positionMs = 0L)
          tickerJob?.cancel()
        }
        start()
      }
      mediaPlayer = player
      _state.value = AudioPlaybackState(
        playingNoteId = noteId,
        isPlaying = true,
        positionMs = player.currentPosition.toLong(),
        durationMs = player.duration.toLong().coerceAtLeast(1L),
      )
      startTicker()
    }.onFailure {
      stop()
    }
  }

  fun pause() {
    mediaPlayer?.let { player ->
      if (player.isPlaying) {
        player.pause()
      }
      _state.value = _state.value.copy(
        isPlaying = false,
        positionMs = player.currentPosition.toLong(),
      )
    }
    tickerJob?.cancel()
  }

  fun resume() {
    mediaPlayer?.let { player ->
      player.start()
      _state.value = _state.value.copy(isPlaying = true)
      startTicker()
    }
  }

  fun seekTo(ms: Long) {
    mediaPlayer?.let { player ->
      val clamped = ms.toInt().coerceIn(0, player.duration.coerceAtLeast(0))
      player.seekTo(clamped)
      _state.value = _state.value.copy(positionMs = clamped.toLong())
    }
  }

  fun stop() {
    tickerJob?.cancel()
    tickerJob = null
    runCatching {
      mediaPlayer?.stop()
    }
    runCatching {
      mediaPlayer?.release()
    }
    mediaPlayer = null
    _state.value = AudioPlaybackState()
  }

  private fun startTicker() {
    tickerJob?.cancel()
    tickerJob = scope.launch {
      while (isActive) {
        val player = mediaPlayer ?: break
        if (player.isPlaying) {
          _state.value = _state.value.copy(positionMs = player.currentPosition.toLong())
        }
        delay(50L)
      }
    }
  }
}
