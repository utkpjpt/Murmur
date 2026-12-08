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
import java.util.Locale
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
    get() = TranscriptMerger.combineCommittedAndPartial(transcript, partialSuffix)

  val wordCount: Int
    get() = fullLiveTranscript.trim().split(Regex("""\s+""")).count { it.isNotBlank() }

  val wordsPerMinute: Int
    get() {
      if (elapsedMs < 2000L || wordCount == 0) return 0
      val minutes = elapsedMs / 60_000.0
      return (wordCount / minutes).toInt().coerceIn(1, 450)
    }
}

/**
 * Pure helper to merge committed transcript segments and partial hypotheses cleanly
 * without dropping words or duplicating overlaps during rapid 240+ WPM dictation.
 */
object TranscriptMerger {
  fun combineCommittedAndPartial(committed: String, partial: String): String {
    val c = committed.trim()
    val p = partial.trim()
    if (c.isEmpty()) return p
    if (p.isEmpty()) return c

    // If recognizer re-emits cumulative tail overlapping committed end, deduplicate overlap
    val cWords = c.split(Regex("""\s+"""))
    val pWords = p.split(Regex("""\s+"""))
    val maxOverlap = minOf(cWords.size, pWords.size, 8)
    for (k in maxOverlap downTo 1) {
      val tail = cWords.takeLast(k).map { normalizeWord(it) }
      val head = pWords.take(k).map { normalizeWord(it) }
      if (tail == head) {
        val remainder = pWords.drop(k).joinToString(" ")
        return if (remainder.isEmpty()) c else "$c $remainder"
      }
    }
    return "$c $p"
  }

  private fun normalizeWord(w: String): String =
    w.lowercase(Locale.ROOT).trim(',', '.', '!', '?', ';', ':', '"', '\'')
}

/**
 * High-speed, gapless voice capture controller tuned for rapid 240+ WPM continuous speech:
 * - Uses Android 13+ EXTRA_SEGMENTED_SESSION (onSegmentResults / onEndOfSegmentedSession) for
 *   continuous zero-gap streaming recognition without tearing down between phrases.
 * - Uses FORMATTING_OPTIMIZE_LATENCY & extended silence windows (15s) so fast monologues don't cut off.
 * - Reuses the SpeechRecognizer instance on restarts with 0ms delay and commits partial hypotheses
 *   before any restart so no spoken word is lost.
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
  private var disableSegmentedSession = false
  private var receivedAnyResultInSegment = false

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
    disableSegmentedSession = false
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
    ensureRecognizerCreated()
    beginListeningSegment()
    startTimer()
  }

  fun setHandsFreeLocked(locked: Boolean) {
    _state.value = _state.value.copy(isHandsFreeLocked = locked)
  }

  fun pause() {
    if (_state.value.phase != CapturePhase.LISTENING) return
    commitPartialToTranscript()
    sessionStartElapsedBase = _state.value.elapsedMs
    stopAudioAndRecognizer()
    _state.value = _state.value.copy(
      phase = CapturePhase.PAUSED,
      rmsLevel = 0f,
    )
    timerJob?.cancel()
  }

  fun resume() {
    if (_state.value.phase != CapturePhase.PAUSED) return
    _state.value = _state.value.copy(phase = CapturePhase.LISTENING, errorMessage = null)
    ensureRecognizerCreated()
    beginListeningSegment()
    startTimer()
  }

  fun cancelAndDiscard() {
    timerJob?.cancel()
    stopAudioAndRecognizer()
    VoiceCaptureService.stop(context)
    currentAudioFile?.let { runCatching { it.delete() } }
    currentAudioFile = null
    committedTimestamps.clear()
    _state.value = CaptureUiState()
  }

  fun stopAndCollect(): CaptureUiState {
    timerJob?.cancel()
    commitPartialToTranscript()
    stopAudioAndRecognizer()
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
    stopAudioAndRecognizer()
    VoiceCaptureService.stop(context)
    _state.value = CaptureUiState()
  }

  fun updateManualTranscript(text: String) {
    _state.value = _state.value.copy(
      transcript = text,
      partialSuffix = "",
    )
  }

  private fun ensureRecognizerCreated() {
    if (speechRecognizer != null) return
    val useOnDevice = isOnDeviceAvailable()
    val recognizer = if (useOnDevice && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
    } else {
      SpeechRecognizer.createSpeechRecognizer(context)
    }
    recognizer.setRecognitionListener(createListener())
    speechRecognizer = recognizer
  }

  private fun createListener(): RecognitionListener = object : RecognitionListener {
    override fun onReadyForSpeech(params: Bundle?) = Unit
    override fun onBeginningOfSpeech() = Unit

    override fun onRmsChanged(rmsdB: Float) {
      val normalized = ((rmsdB + 2f) / 12f).coerceIn(0.06f, 1f)
      if (_state.value.phase == CapturePhase.LISTENING) {
        _state.value = _state.value.copy(rmsLevel = normalized)
      }
    }

    override fun onBufferReceived(buffer: ByteArray?) = Unit
    override fun onEndOfSpeech() = Unit

    override fun onSegmentResults(segmentResults: Bundle) {
      receivedAnyResultInSegment = true
      val matches = segmentResults.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
      val best = matches?.firstOrNull()?.trim().orEmpty()
      if (best.isNotEmpty()) {
        appendSegmentText(best)
      }
    }

    override fun onEndOfSegmentedSession() {
      commitPartialToTranscript()
      if (_state.value.phase == CapturePhase.LISTENING) {
        beginListeningSegment()
      }
    }

    override fun onError(error: Int) {
      if (_state.value.phase != CapturePhase.LISTENING) return

      // Always commit any spoken partial words before restarting or pausing!
      commitPartialToTranscript()

      // Fallback 1: If EXTRA_AUDIO_SOURCE pipe caused an early error, retry without pipe
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        shouldKeepAudio &&
        !fallbackWithoutAudioPipe &&
        !receivedAnyResultInSegment
      ) {
        fallbackWithoutAudioPipe = true
        stopAudioPipeOnly()
        beginListeningSegment()
        return
      }

      // Fallback 2: If segmented session unsupported on this OEM speech service, switch to standard continuous restart
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        !disableSegmentedSession &&
        !receivedAnyResultInSegment &&
        (error == SpeechRecognizer.ERROR_CLIENT || error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY)
      ) {
        disableSegmentedSession = true
        recreateAndRestart()
        return
      }

      when (error) {
        SpeechRecognizer.ERROR_NO_MATCH,
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
          // Zero-delay restart keeps listening immediately through pauses
          if (_state.value.phase == CapturePhase.LISTENING) {
            beginListeningSegment()
          }
        }
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY,
        SpeechRecognizer.ERROR_CLIENT -> {
          scope.launch {
            delay(40L)
            if (_state.value.phase == CapturePhase.LISTENING) {
              recreateAndRestart()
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
          stopAudioAndRecognizer()
        }
      }
    }

    override fun onResults(results: Bundle?) {
      receivedAnyResultInSegment = true
      val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
      val best = matches?.firstOrNull()?.trim().orEmpty()
      if (best.isNotEmpty()) {
        appendSegmentText(best)
      } else {
        commitPartialToTranscript()
      }
      if (_state.value.phase == CapturePhase.LISTENING) {
        // Immediate 0ms restart so rapid 240 WPM speech isn't missed between utterances
        beginListeningSegment()
      }
    }

    override fun onPartialResults(partialResults: Bundle?) {
      val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
      val best = matches?.firstOrNull()?.trim().orEmpty()
      if (best.isNotEmpty() && _state.value.phase == CapturePhase.LISTENING) {
        receivedAnyResultInSegment = true
        val words = best.split(Regex("""\s+""")).filter { it.isNotBlank() }
        val currentElapsed = _state.value.elapsedMs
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
  }

  private fun recreateAndRestart() {
    runCatching { speechRecognizer?.destroy() }
    speechRecognizer = null
    ensureRecognizerCreated()
    beginListeningSegment()
  }

  private fun beginListeningSegment() {
    val recognizer = speechRecognizer ?: return
    activeSegmentStartTime = System.currentTimeMillis()
    receivedAnyResultInSegment = false
    lastPartialWords = emptyList()
    partialWordTimes.clear()

    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
      putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
      putExtra(RecognizerIntent.EXTRA_LANGUAGE, currentLanguageTag)
      putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
      putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
      putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
      putExtra(RecognizerIntent.EXTRA_MASK_OFFENSIVE_WORDS, false)
      putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 180_000L)
      putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 15_000L)
      putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 8_000L)

      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        putExtra(RecognizerIntent.EXTRA_ENABLE_FORMATTING, RecognizerIntent.FORMATTING_OPTIMIZE_LATENCY)
        if (!disableSegmentedSession) {
          if (shouldKeepAudio && !fallbackWithoutAudioPipe) {
            putExtra(RecognizerIntent.EXTRA_SEGMENTED_SESSION, RecognizerIntent.EXTRA_AUDIO_SOURCE)
          } else {
            putExtra(
              RecognizerIntent.EXTRA_SEGMENTED_SESSION,
              RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS,
            )
          }
        }
      }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        putExtra(RecognizerIntent.EXTRA_ENABLE_LANGUAGE_SWITCH, RecognizerIntent.LANGUAGE_SWITCH_QUICK_RESPONSE)
      }
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shouldKeepAudio && !fallbackWithoutAudioPipe) {
      if (!isRecordingAudio) {
        val startedPipe = startAudioRecordPipe(intent)
        if (!startedPipe) {
          fallbackWithoutAudioPipe = true
          if (!disableSegmentedSession) {
            intent.putExtra(
              RecognizerIntent.EXTRA_SEGMENTED_SESSION,
              RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS,
            )
          }
        }
      } else if (pipeReadFd != null) {
        intent.putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, pipeReadFd)
        intent.putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT, 1)
        intent.putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING, AudioFormat.ENCODING_PCM_16BIT)
        intent.putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE, 16000)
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
    val merged = TranscriptMerger.combineCommittedAndPartial(_state.value.transcript, segment)
    val words = segment.split(Regex("""\s+""")).filter { it.isNotBlank() }
    val segmentEndElapsed = _state.value.elapsedMs
    words.forEachIndexed { idx, w ->
      val start = partialWordTimes[idx] ?: (sessionStartElapsedBase + idx * 190L)
      val end = partialWordTimes[idx + 1] ?: maxOf(start + 160L, segmentEndElapsed)
      committedTimestamps += WordTimestamp(word = w, startMs = start, endMs = end)
    }
    lastPartialWords = emptyList()
    partialWordTimes.clear()
    sessionStartElapsedBase = _state.value.elapsedMs
    _state.value = _state.value.copy(
      transcript = merged,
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

      // 4x minBuf prevents buffer underruns during fast 240 WPM speech
      val recorder = AudioRecord(
        MediaRecorder.AudioSource.MIC,
        sampleRate,
        channelConfig,
        audioFormat,
        minBuf * 4,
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

              var sumSq = 0.0
              var i = 0
              while (i + 1 < read) {
                val sample = ((buf[i + 1].toInt() shl 8) or (buf[i].toInt() and 0xFF)).toShort()
                sumSq += abs(sample.toDouble())
                i += 2
              }
              val avg = if (read > 0) sumSq / (read / 2.0) else 0.0
              val norm = sqrt((avg / 14000.0).coerceIn(0.0, 1.0)).toFloat().coerceIn(0.06f, 1f)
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
        priority = Thread.MAX_PRIORITY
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

  private fun stopAudioPipeOnly() {
    isRecordingAudio = false
    audioThread?.let { t -> runCatching { t.join(250L) } }
    audioThread = null
    closePipe()
  }

  private fun stopAudioAndRecognizer() {
    stopAudioPipeOnly()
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
        delay(80L)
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
