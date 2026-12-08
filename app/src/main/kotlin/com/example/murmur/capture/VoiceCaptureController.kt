package com.example.murmur.capture

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.example.murmur.domain.model.WordTimestamp
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.util.UUID
import kotlin.math.abs
import kotlin.math.sqrt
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

enum class CapturePhase {
  IDLE,
  LISTENING,
  PAUSED,
  CLEANING_UP,
  ERROR,
}

data class CaptureUiState(
  val phase: CapturePhase = CapturePhase.IDLE,
  val transcript: String = "",
  val partialSuffix: String = "",
  val rmsLevel: Float = 0f,
  val elapsedMs: Long = 0L,
  val isHandsFreeLocked: Boolean = false,
  val isOnDeviceEngine: Boolean = false,
  val recognizerAvailable: Boolean = true,
  val errorMessage: String? = null,
  val audioFilePath: String? = null,
  val wordTimestamps: List<WordTimestamp> = emptyList(),
) {
  val fullLiveTranscript: String
    get() = listOf(transcript, partialSuffix)
      .filter { it.isNotBlank() }
      .joinToString(" ")
}

/**
 * Manages live on-device voice transcription + optional concurrent WAV audio recording.
 * Uses SpeechRecognizer.createOnDeviceSpeechRecognizer on Android 12+ when available,
 * and on Android 13+ pipes AudioRecord PCM directly to both SpeechRecognizer and a local WAV file
 * so audio-linked word playback works without microphone contention.
 */
class VoiceCaptureController(private val context: Context) {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  private val _state = MutableStateFlow(CaptureUiState())
  val state: StateFlow<CaptureUiState> = _state.asStateFlow()

  private var speechRecognizer: SpeechRecognizer? = null
  private var timerJob: Job? = null
  private var audioThread: Thread? = null
  @Volatile private var isRecordingAudio = false
  private var pipeWriteFd: ParcelFileDescriptor? = null
  private var pipeReadFd: ParcelFileDescriptor? = null

  private var sessionStartElapsedBase = 0L
  private var activeSegmentStartTime = 0L
  private var currentAudioFile: File? = null
  private var currentLanguageTag: String = "en-US"
  private var shouldKeepAudio: Boolean = true
  private var fallbackWithoutAudioPipe = false

  private val committedTimestamps = mutableListOf<WordTimestamp>()
  private var lastPartialWords = emptyList<String>()
  private val partialWordTimes = mutableMapOf<Int, Long>()

  fun isOnDeviceAvailable(): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
    } else {
      false
    }
  }

  fun isAnyRecognizerAvailable(): Boolean {
    return isOnDeviceAvailable() || SpeechRecognizer.isRecognitionAvailable(context)
  }

  fun start(
    languageTag: String,
    keepAudio: Boolean,
    handsFreeLocked: Boolean = false,
  ) {
    if (_state.value.phase == CapturePhase.LISTENING) return
    currentLanguageTag = languageTag
    shouldKeepAudio = keepAudio
    fallbackWithoutAudioPipe = false
    committedTimestamps.clear()
    lastPartialWords = emptyList()
    partialWordTimes.clear()
    sessionStartElapsedBase = 0L

    currentAudioFile = if (keepAudio) {
      val dir = File(context.filesDir, "audio").apply { mkdirs() }
      File(dir, "murmur_${UUID.randomUUID()}.wav")
    } else {
      null
    }

    val onDevice = isOnDeviceAvailable()
    val anyAvailable = onDevice || SpeechRecognizer.isRecognitionAvailable(context)

    _state.value = CaptureUiState(
      phase = if (anyAvailable) CapturePhase.LISTENING else CapturePhase.ERROR,
      isHandsFreeLocked = handsFreeLocked,
      isOnDeviceEngine = onDevice,
      recognizerAvailable = anyAvailable,
      audioFilePath = currentAudioFile?.absolutePath,
      errorMessage = if (anyAvailable) null else "On-device speech service unavailable. Type or edit below.",
    )

    if (!anyAvailable) return

    VoiceCaptureService.start(context)
    beginRecognitionSegment()
    startTimer()
  }

  fun setHandsFreeLocked(locked: Boolean) {
    _state.value = _state.value.copy(isHandsFreeLocked = locked)
  }

  fun pause() {
    if (_state.value.phase != CapturePhase.LISTENING) return
    commitPartialToTranscript()
    sessionStartElapsedBase = _state.value.elapsedMs
    stopRecognitionOnly()
    _state.value = _state.value.copy(
      phase = CapturePhase.PAUSED,
      rmsLevel = 0f,
    )
    timerJob?.cancel()
  }

  fun resume() {
    if (_state.value.phase != CapturePhase.PAUSED) return
    _state.value = _state.value.copy(phase = CapturePhase.LISTENING, errorMessage = null)
    beginRecognitionSegment()
    startTimer()
  }

  fun cancelAndDiscard() {
    timerJob?.cancel()
    stopRecognitionOnly()
    VoiceCaptureService.stop(context)
    currentAudioFile?.let { runCatching { it.delete() } }
    currentAudioFile = null
    committedTimestamps.clear()
    _state.value = CaptureUiState()
  }

  fun stopAndCollect(): CaptureUiState {
    timerJob?.cancel()
    commitPartialToTranscript()
    stopRecognitionOnly()
    VoiceCaptureService.stop(context)
    val snapshot = _state.value.copy(
      phase = CapturePhase.CLEANING_UP,
      rmsLevel = 0f,
      wordTimestamps = committedTimestamps.toList(),
    )
    _state.value = snapshot
    return snapshot
  }

  fun resetToIdle() {
    timerJob?.cancel()
    stopRecognitionOnly()
    VoiceCaptureService.stop(context)
    _state.value = CaptureUiState()
  }

  fun updateManualTranscript(text: String) {
    _state.value = _state.value.copy(
      transcript = text,
      partialSuffix = "",
    )
  }

  private fun beginRecognitionSegment() {
    stopRecognitionOnly()
    activeSegmentStartTime = System.currentTimeMillis()
    lastPartialWords = emptyList()
    partialWordTimes.clear()

    val useOnDevice = isOnDeviceAvailable()
    val recognizer = if (useOnDevice && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
    } else {
      SpeechRecognizer.createSpeechRecognizer(context)
    }
    speechRecognizer = recognizer

    recognizer.setRecognitionListener(object : RecognitionListener {
      override fun onReadyForSpeech(params: Bundle?) = Unit
      override fun onBeginningOfSpeech() = Unit

      override fun onRmsChanged(rmsdB: Float) {
        // Normalize Android SpeechRecognizer RMS (-2 dB .. 10 dB) into 0f..1f
        val normalized = ((rmsdB + 2f) / 12f).coerceIn(0.05f, 1f)
        if (_state.value.phase == CapturePhase.LISTENING) {
          _state.value = _state.value.copy(rmsLevel = normalized)
        }
      }

      override fun onBufferReceived(buffer: ByteArray?) = Unit
      override fun onEndOfSpeech() = Unit

      override fun onError(error: Int) {
        if (_state.value.phase != CapturePhase.LISTENING) return
        // If EXTRA_AUDIO_SOURCE pipe failed on this device, retry once without pipe
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shouldKeepAudio && !fallbackWithoutAudioPipe) {
          fallbackWithoutAudioPipe = true
          beginRecognitionSegment()
          return
        }
        when (error) {
          SpeechRecognizer.ERROR_NO_MATCH,
          SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
            // Tolerate pauses naturally: silently restart listening segment
            if (_state.value.phase == CapturePhase.LISTENING) {
              scope.launch {
                delay(120L)
                if (_state.value.phase == CapturePhase.LISTENING) {
                  beginRecognitionSegment()
                }
              }
            }
          }
          else -> {
            _state.value = _state.value.copy(
              phase = CapturePhase.PAUSED,
              rmsLevel = 0f,
              errorMessage = mapRecognizerError(error),
            )
            timerJob?.cancel()
            stopRecognitionOnly()
          }
        }
      }

      override fun onResults(results: Bundle?) {
        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
        val best = matches?.firstOrNull()?.trim().orEmpty()
        if (best.isNotEmpty()) {
          appendSegmentText(best)
        }
        // Keep listening continuously on pauses until user stops
        if (_state.value.phase == CapturePhase.LISTENING) {
          scope.launch {
            delay(100L)
            if (_state.value.phase == CapturePhase.LISTENING) {
              beginRecognitionSegment()
            }
          }
        }
      }

      override fun onPartialResults(partialResults: Bundle?) {
        val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
        val best = matches?.firstOrNull()?.trim().orEmpty()
        if (best.isNotEmpty() && _state.value.phase == CapturePhase.LISTENING) {
          val words = best.split(Regex("""\s+""")).filter { it.isNotBlank() }
          val currentElapsed = sessionStartElapsedBase + (System.currentTimeMillis() - activeSegmentStartTime)
          for (i in words.indices) {
            if (!partialWordTimes.containsKey(i)) {
              partialWordTimes[i] = currentElapsed
            }
          }
          lastPartialWords = words
          _state.value = _state.value.copy(partialSuffix = best)
        }
      }

      override fun onEvent(eventType: Int, params: Bundle?) = Unit
    })

    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
      putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
      putExtra(RecognizerIntent.EXTRA_LANGUAGE, currentLanguageTag)
      putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
      putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
      putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 4500L)
      putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 3000L)
    }

    // On Android 13+, pipe AudioRecord PCM into both local WAV and SpeechRecognizer
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shouldKeepAudio && !fallbackWithoutAudioPipe) {
      val startedPipe = startAudioRecordPipe(intent)
      if (!startedPipe) {
        fallbackWithoutAudioPipe = true
      }
    }

    runCatching {
      recognizer.startListening(intent)
    }.onFailure { err ->
      _state.value = _state.value.copy(
        phase = CapturePhase.ERROR,
        errorMessage = err.localizedMessage ?: "Unable to start speech recognition",
      )
    }
  }

  private fun appendSegmentText(segment: String) {
    val current = _state.value.transcript
    val joined = if (current.isBlank()) segment else "$current $segment"
    val words = segment.split(Regex("""\s+""")).filter { it.isNotBlank() }
    val segmentEndElapsed = _state.value.elapsedMs
    words.forEachIndexed { idx, w ->
      val start = partialWordTimes[idx] ?: (sessionStartElapsedBase + idx * 280L)
      val end = partialWordTimes[idx + 1] ?: maxOf(start + 220L, segmentEndElapsed)
      committedTimestamps += WordTimestamp(word = w, startMs = start, endMs = end)
    }
    lastPartialWords = emptyList()
    partialWordTimes.clear()
    sessionStartElapsedBase = _state.value.elapsedMs
    _state.value = _state.value.copy(
      transcript = joined,
      partialSuffix = "",
      wordTimestamps = committedTimestamps.toList(),
    )
  }

  private fun commitPartialToTranscript() {
    val partial = _state.value.partialSuffix.trim()
    if (partial.isNotEmpty()) {
      appendSegmentText(partial)
    }
  }

  @SuppressLint("MissingPermission")
  private fun startAudioRecordPipe(intent: Intent): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
    val outFile = currentAudioFile ?: return false
    return runCatching {
      val sampleRate = 16000
      val channelConfig = AudioFormat.CHANNEL_IN_MONO
      val audioFormat = AudioFormat.ENCODING_PCM_16BIT
      val minBuf = AudioRecord.getMinBufferSize(sampleRate, channelConfig, audioFormat)
      if (minBuf <= 0) return false

      val pipe = ParcelFileDescriptor.createPipe()
      pipeReadFd = pipe[0]
      pipeWriteFd = pipe[1]

      intent.putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, pipeReadFd)
      intent.putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT, 1)
      intent.putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING, audioFormat)
      intent.putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE, sampleRate)

      val recorder = AudioRecord(
        MediaRecorder.AudioSource.MIC,
        sampleRate,
        channelConfig,
        audioFormat,
        minBuf * 2,
      )
      if (recorder.state != AudioRecord.STATE_INITIALIZED) {
        recorder.release()
        closePipe()
        return false
      }

      isRecordingAudio = true
      recorder.startRecording()

      audioThread = Thread {
        val appendMode = outFile.exists() && outFile.length() > 44L
        var totalPcmBytes = if (appendMode) (outFile.length() - 44L).coerceAtLeast(0L) else 0L
        val fos = FileOutputStream(outFile, appendMode)
        val pipeOut = ParcelFileDescriptor.AutoCloseOutputStream(pipeWriteFd)
        try {
          if (!appendMode) {
            fos.write(ByteArray(44))
          }
          val buf = ByteArray(minBuf)
          while (isRecordingAudio) {
            val read = recorder.read(buf, 0, buf.size)
            if (read > 0) {
              fos.write(buf, 0, read)
              totalPcmBytes += read
              runCatching { pipeOut.write(buf, 0, read) }

              // Compute smooth amplitude for Orb pulse
              var sumSq = 0.0
              var i = 0
              while (i + 1 < read) {
                val sample = ((buf[i + 1].toInt() shl 8) or (buf[i].toInt() and 0xFF)).toShort()
                sumSq += abs(sample.toDouble())
                i += 2
              }
              val avg = if (read > 0) sumSq / (read / 2.0) else 0.0
              val norm = sqrt((avg / 14000.0).coerceIn(0.0, 1.0)).toFloat().coerceIn(0.05f, 1f)
              if (_state.value.phase == CapturePhase.LISTENING) {
                _state.value = _state.value.copy(rmsLevel = norm)
              }
            }
          }
        } catch (_: Throwable) {
        } finally {
          runCatching { recorder.stop() }
          runCatching { recorder.release() }
          runCatching { pipeOut.close() }
          runCatching { fos.close() }
          if (outFile.exists() && outFile.length() >= 44L) {
            writeWavHeader(outFile, totalPcmBytes, sampleRate, 1, 16)
          }
        }
      }.apply {
        name = "MurmurAudioPipe"
        start()
      }
      true
    }.getOrElse {
      closePipe()
      false
    }
  }

  private fun writeWavHeader(file: File, pcmSize: Long, sampleRate: Int, channels: Int, bitsPerSample: Int) {
    runCatching {
      RandomAccessFile(file, "rw").use { raf ->
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val blockAlign = (channels * bitsPerSample / 8).toShort()
        val totalDataLen = pcmSize + 36
        raf.seek(0)
        raf.writeBytes("RIFF")
        raf.writeIntLE(totalDataLen.toInt())
        raf.writeBytes("WAVEfmt ")
        raf.writeIntLE(16)
        raf.writeShortLE(1)
        raf.writeShortLE(channels.toShort())
        raf.writeIntLE(sampleRate)
        raf.writeIntLE(byteRate)
        raf.writeShortLE(blockAlign)
        raf.writeShortLE(bitsPerSample.toShort())
        raf.writeBytes("data")
        raf.writeIntLE(pcmSize.toInt())
      }
    }
  }

  private fun RandomAccessFile.writeIntLE(v: Int) {
    write(v and 0xFF)
    write((v shr 8) and 0xFF)
    write((v shr 16) and 0xFF)
    write((v shr 24) and 0xFF)
  }

  private fun RandomAccessFile.writeShortLE(v: Short) {
    val i = v.toInt()
    write(i and 0xFF)
    write((i shr 8) and 0xFF)
  }

  private fun stopRecognitionOnly() {
    isRecordingAudio = false
    audioThread?.let { t ->
      runCatching { t.join(250L) }
    }
    audioThread = null
    closePipe()
    runCatching {
      speechRecognizer?.stopListening()
      speechRecognizer?.destroy()
    }
    speechRecognizer = null
  }

  private fun closePipe() {
    runCatching { pipeWriteFd?.close() }
    runCatching { pipeReadFd?.close() }
    pipeWriteFd = null
    pipeReadFd = null
  }

  private fun startTimer() {
    timerJob?.cancel()
    val segmentWallStart = System.currentTimeMillis()
    val base = sessionStartElapsedBase
    timerJob = scope.launch {
      while (isActive) {
        if (_state.value.phase == CapturePhase.LISTENING) {
          _state.value = _state.value.copy(
            elapsedMs = base + (System.currentTimeMillis() - segmentWallStart),
          )
        }
        delay(100L)
      }
    }
  }

  private fun mapRecognizerError(code: Int): String = when (code) {
    SpeechRecognizer.ERROR_AUDIO -> "Microphone audio error. Tap resume or type your note."
    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required."
    SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
    SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> "Selected offline language pack isn't installed on this device."
    SpeechRecognizer.ERROR_NETWORK,
    SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Offline recognizer unavailable for this language."
    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer is busy. Tap resume to retry."
    else -> "Couldn't hear speech clearly. Tap resume or type below."
  }
}
