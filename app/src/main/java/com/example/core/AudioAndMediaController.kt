package com.example.core

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.speech.tts.TextToSpeech
import android.util.Log
import com.example.data.remote.SpiritualApiClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

private const val TAG = "AudioMediaController"

enum class FocusSoundscapeMode(val labelAr: String, val baseHz: Double, val beatHz: Double) {
    OFF("صامت", 0.0, 0.0),
    DEEP_FOCUS("موجات تركيز عميق (ألفا)", 174.0, 10.0),
    FLOW_THETA("تدفق هادئ (ثيتا)", 136.1, 6.0),
    CALM_NIGHT("سكون ليلي (دلتا)", 110.0, 3.5)
}

class AudioAndMediaController(private val context: Context) {
    private var radioPlayer: MediaPlayer? = null
    private var recorder: MediaRecorder? = null
    private var recordedFile: File? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var soundscapeJob: Job? = null
    private var audioTrack: AudioTrack? = null

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val arRes = tts?.setLanguage(Locale("ar"))
                if (arRes == TextToSpeech.LANG_MISSING_DATA || arRes == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts?.setLanguage(Locale.US)
                }
                tts?.setSpeechRate(0.92f)
                ttsReady = true
            }
        }
    }

    // 1. Live Cairo Quran Radio
    fun startQuranRadio(onStarted: () -> Unit, onError: (String) -> Unit) {
        stopQuranRadio()
        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                setDataSource(SpiritualApiClient.CAIRO_QURAN_RADIO_URL)
                setOnPreparedListener {
                    it.start()
                    onStarted()
                }
                setOnErrorListener { _, what, extra ->
                    Log.w(TAG, "Radio playback error: $what/$extra")
                    onError("تعذر تشغيل بث إذاعة القرآن حالياً — تأكد من اتصال الإنترنت.")
                    true
                }
                prepareAsync()
            }
            radioPlayer = mp
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start Quran radio", e)
            onError(e.localizedMessage ?: "تعذر بدء الإذاعة")
        }
    }

    fun stopQuranRadio() {
        try {
            radioPlayer?.stop()
            radioPlayer?.release()
        } catch (_: Exception) {
        } finally {
            radioPlayer = null
        }
    }

    // 2. Calm Text-to-Speech Narration (SOS / Feynman Coach)
    fun speakCalmText(text: String) {
        if (!ttsReady) return
        val clean = text.replace(Regex("[*#`_~]"), " ").take(1200)
        tts?.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "juba_tts_${System.currentTimeMillis()}")
    }

    fun stopSpeaking() {
        tts?.stop()
    }

    // 3. Real Microphone Recording (Audio Transcription & Voice Companion)
    fun startRecording(): Boolean {
        stopRecordingAndGetBytes()
        return try {
            val outFile = File(context.cacheDir, "juba_voice_${System.currentTimeMillis()}.m4a")
            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setAudioEncodingBitRate(64_000)
            mr.setAudioSamplingRate(22_050)
            mr.setOutputFile(outFile.absolutePath)
            mr.prepare()
            mr.start()
            recorder = mr
            recordedFile = outFile
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start audio recording", e)
            recorder = null
            recordedFile = null
            false
        }
    }

    fun stopRecordingAndGetBytes(): ByteArray? {
        return try {
            recorder?.stop()
            recorder?.release()
            recorder = null
            val bytes = recordedFile?.takeIf { it.exists() }?.readBytes()
            recordedFile?.delete()
            recordedFile = null
            bytes
        } catch (e: Exception) {
            Log.w(TAG, "Stop recording error: ${e.message}")
            recorder?.release()
            recorder = null
            recordedFile?.delete()
            recordedFile = null
            null
        }
    }

    // 4. Real Synthesized Binaural Ambient Focus Soundscape (Pomodoro / Ultradian 90m)
    fun startFocusSoundscape(mode: FocusSoundscapeMode, scope: CoroutineScope) {
        stopFocusSoundscape()
        if (mode == FocusSoundscapeMode.OFF) return
        soundscapeJob = scope.launch(Dispatchers.IO) {
            val sampleRate = 22050
            val bufferSamples = 2205 // 100ms chunks
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(bufferSamples * 4)

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            audioTrack = track
            val pcm = ShortArray(bufferSamples * 2)
            var phaseL = 0.0
            var phaseR = 0.0
            var lfoPhase = 0.0
            val stepL = 2.0 * PI * mode.baseHz / sampleRate
            val stepR = 2.0 * PI * (mode.baseHz + mode.beatHz) / sampleRate
            val stepLfo = 2.0 * PI * 0.12 / sampleRate

            try {
                track.play()
                while (isActive) {
                    for (i in 0 until bufferSamples) {
                        val env = 0.65 + 0.35 * sin(lfoPhase)
                        val sampleL = (sin(phaseL) * 0.7 + sin(phaseL * 1.5) * 0.25) * env * 2200.0
                        val sampleR = (sin(phaseR) * 0.7 + sin(phaseR * 1.5) * 0.25) * env * 2200.0
                        pcm[i * 2] = sampleL.toInt().coerceIn(-32767, 32767).toShort()
                        pcm[i * 2 + 1] = sampleR.toInt().coerceIn(-32767, 32767).toShort()
                        phaseL += stepL
                        phaseR += stepR
                        lfoPhase += stepLfo
                    }
                    track.write(pcm, 0, pcm.size)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Soundscape stopped: ${e.message}")
            } finally {
                try {
                    track.stop()
                    track.release()
                } catch (_: Exception) {
                }
            }
        }
    }

    fun stopFocusSoundscape() {
        soundscapeJob?.cancel()
        soundscapeJob = null
        try {
            audioTrack?.stop()
            audioTrack?.release()
        } catch (_: Exception) {
        } finally {
            audioTrack = null
        }
    }

    fun release() {
        stopQuranRadio()
        stopFocusSoundscape()
        stopRecordingAndGetBytes()
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}
