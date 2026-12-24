package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.speech.tts.TextToSpeech
import java.util.Locale
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightweight procedural audio engine synthesizing all atmospheric loops and
 * directional SFX in memory via AudioTrack — zero missing raw files, zero network calls.
 * Also drives optional system TextToSpeech for Elena's hushed Spanish lines.
 */
class SoundEngine(context: Context) {
    private val sampleRate = 22050

    @Volatile
    var volume: Float = 0.85f

    @Volatile
    private var ambientRunning = false

    @Volatile
    private var ambientTension = 0f // 0..1 ramps drone & monstrous breathing layer

    private var ambientTrack: AudioTrack? = null
    private var ambientThread: Thread? = null

    private var tts: TextToSpeech? = null
    @Volatile
    private var ttsReady = false

    // Pre-synthesized mono SFX buffers
    private val footstepWoodBuf: ShortArray
    private val footstepConcreteBuf: ShortArray
    private val floorCreakBuf: ShortArray
    private val heartbeatBuf: ShortArray
    private val doorKnockBuf: ShortArray
    private val doorOpenBuf: ShortArray
    private val hideRustleBuf: ShortArray
    private val keyChimeBuf: ShortArray
    private val switchClickBuf: ShortArray
    private val furnitureScrapeBuf: ShortArray
    private val mirrorShatterCalmBuf: ShortArray

    init {
        footstepWoodBuf = synthFootstep(isConcrete = false)
        footstepConcreteBuf = synthFootstep(isConcrete = true)
        floorCreakBuf = synthCreak()
        heartbeatBuf = synthHeartbeat()
        doorKnockBuf = synthDoorKnock()
        doorOpenBuf = synthDoorOpen()
        hideRustleBuf = synthHideRustle()
        keyChimeBuf = synthKeyChime()
        switchClickBuf = synthSwitchClick()
        furnitureScrapeBuf = synthFurnitureScrape()
        mirrorShatterCalmBuf = synthMirrorChord()

        try {
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val result = tts?.setLanguage(Locale("es", "MX"))
                    if (result == TextToSpeech.LANG_MISSING_DATA ||
                        result == TextToSpeech.LANG_NOT_SUPPORTED
                    ) {
                        tts?.setLanguage(Locale("es", "ES"))
                    }
                    tts?.setSpeechRate(0.76f)
                    tts?.setPitch(0.86f)
                    ttsReady = true
                }
            }
        } catch (_: Exception) {
            ttsReady = false
        }
    }

    fun startAmbient() {
        if (ambientRunning) return
        ambientRunning = true
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(4096)

        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (_: Exception) {
            ambientRunning = false
            return
        }
        ambientTrack = track
        ambientThread = thread(name = "LaTorreAmbient", isDaemon = true) {
            val chunk = ShortArray(2048)
            val rng = Random(42)
            var t = 0.0
            var windLp = 0.0
            var breathPhase = 0.0
            try {
                track.play()
                while (ambientRunning) {
                    val master = volume
                    val tension = ambientTension
                    for (i in chunk.indices) {
                        t += 1.0 / sampleRate
                        // Deep old-house hum & subtle discordant fifth
                        val hum = sin(2.0 * PI * 46.0 * t) * 0.24 +
                            sin(2.0 * PI * 68.5 * t) * 0.10 +
                            sin(2.0 * PI * 92.4 * t + sin(t * 0.4)) * (0.04 + tension * 0.08)
                        // Filtered draft wind
                        val white = rng.nextDouble(-1.0, 1.0)
                        windLp = windLp * 0.985 + white * 0.015
                        val wind = windLp * (0.9 + sin(t * 0.27) * 0.35)
                        // Slow heavy breath swell when Elena is close
                        breathPhase += (0.28 + tension * 0.28) / sampleRate
                        val breathEnv = (0.5 + 0.5 * sin(2.0 * PI * breathPhase)).let { it * it }
                        val breath = windLp * 1.9 * breathEnv * tension
                        val sample = ((hum + wind + breath) * (0.22 + tension * 0.12) * master)
                            .coerceIn(-0.95, 0.95)
                        chunk[i] = (sample * 32767.0).toInt().toShort()
                    }
                    track.write(chunk, 0, chunk.size)
                }
            } catch (_: Exception) {
            } finally {
                try {
                    track.stop()
                } catch (_: Exception) {
                }
                track.release()
                ambientTrack = null
            }
        }
    }

    fun setTension(level: Float) {
        ambientTension = level.coerceIn(0f, 1f)
    }

    fun stopAmbient() {
        ambientRunning = false
        ambientThread = null
    }

    fun playFootstep(isConcrete: Boolean, gain: Float = 0.8f, pan: Float = 0f) {
        playOneShot(if (isConcrete) footstepConcreteBuf else footstepWoodBuf, gain, pan)
    }

    fun playFloorCreak(gain: Float = 0.7f, pan: Float = 0f) = playOneShot(floorCreakBuf, gain, pan)
    fun playHeartbeat(gain: Float = 0.85f) = playOneShot(heartbeatBuf, gain, 0f)
    fun playDoorKnock(gain: Float = 0.95f) = playOneShot(doorKnockBuf, gain, 0f)
    fun playDoorOpen(gain: Float = 0.8f) = playOneShot(doorOpenBuf, gain, 0f)
    fun playHideRustle(gain: Float = 0.65f) = playOneShot(hideRustleBuf, gain, 0f)
    fun playKeyChime(gain: Float = 0.8f) = playOneShot(keyChimeBuf, gain, 0f)
    fun playSwitchClick(gain: Float = 0.75f) = playOneShot(switchClickBuf, gain, 0f)
    fun playFurnitureScrape(gain: Float = 0.9f, pan: Float = 0f) =
        playOneShot(furnitureScrapeBuf, gain, pan)
    fun playMirrorCalm(gain: Float = 0.85f) = playOneShot(mirrorShatterCalmBuf, gain, 0f)

    fun speakElena(line: String, trembling: Boolean = false) {
        if (!ttsReady || volume <= 0.05f) return
        try {
            tts?.setSpeechRate(if (trembling) 0.70f else 0.76f)
            tts?.setPitch(if (trembling) 1.04f else 0.82f)
            tts?.speak(line, TextToSpeech.QUEUE_FLUSH, null, "elena_line")
        } catch (_: Exception) {
        }
    }

    fun speakMartin(line: String) {
        if (!ttsReady || volume <= 0.05f) return
        try {
            tts?.setSpeechRate(0.68f)
            tts?.setPitch(0.56f)
            tts?.speak(line, TextToSpeech.QUEUE_FLUSH, null, "martin_line")
        } catch (_: Exception) {
        }
    }

    fun release() {
        stopAmbient()
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
    }

    private fun playOneShot(mono: ShortArray, gain: Float, pan: Float) {
        val effVol = (gain * volume).coerceIn(0f, 1f)
        if (effVol <= 0.01f) return
        val clampedPan = pan.coerceIn(-1f, 1f)
        val leftG = effVol * ((1f - clampedPan) * 0.5f + 0.5f).coerceIn(0.15f, 1f)
        val rightG = effVol * ((1f + clampedPan) * 0.5f + 0.5f).coerceIn(0.15f, 1f)
        thread(name = "LaTorreSfx", isDaemon = true) {
            val stereo = ShortArray(mono.size * 2)
            for (i in mono.indices) {
                val s = mono[i].toFloat()
                stereo[i * 2] = (s * leftG).toInt().coerceIn(-32767, 32767).toShort()
                stereo[i * 2 + 1] = (s * rightG).toInt().coerceIn(-32767, 32767).toShort()
            }
            val track = try {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .build()
                    )
                    .setBufferSizeInBytes((stereo.size * 2).coerceAtLeast(1024))
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
            } catch (_: Exception) {
                return@thread
            }
            try {
                track.write(stereo, 0, stereo.size)
                track.play()
                val ms = (mono.size * 1000L / sampleRate) + 80L
                Thread.sleep(ms)
            } catch (_: Exception) {
            } finally {
                try {
                    track.stop()
                } catch (_: Exception) {
                }
                track.release()
            }
        }
    }

    private fun synthFootstep(isConcrete: Boolean): ShortArray {
        val count = (sampleRate * 0.14f).toInt()
        val rng = Random(if (isConcrete) 7 else 11)
        var lp = 0.0
        return ShortArray(count) { i ->
            val t = i.toDouble() / sampleRate
            val env = exp(-t * if (isConcrete) 36.0 else 22.0)
            val freq = if (isConcrete) 135.0 else 86.0
            val thud = sin(2.0 * PI * freq * t * (1.0 - t * 2.0))
            val n = rng.nextDouble(-1.0, 1.0)
            lp = lp * (if (isConcrete) 0.55 else 0.85) + n * (if (isConcrete) 0.45 else 0.15)
            val v = (thud * 0.68 + lp * (if (isConcrete) 0.55 else 0.25)) * env * 0.85
            (v.coerceIn(-1.0, 1.0) * 32767.0).toInt().toShort()
        }
    }

    private fun synthCreak(): ShortArray {
        val count = (sampleRate * 0.36f).toInt()
        var phase = 0.0
        return ShortArray(count) { i ->
            val u = i.toDouble() / count
            val f = 185.0 + sin(u * 26.0) * 28.0 - u * 45.0
            phase += 2.0 * PI * f / sampleRate
            val env = sin(u * PI) * (0.6 + 0.4 * sin(u * 55.0))
            val s = (sin(phase) * 0.55 + sin(phase * 2.03) * 0.30 + sin(phase * 3.1) * 0.15) * env * 0.48
            (s.coerceIn(-1.0, 1.0) * 32767.0).toInt().toShort()
        }
    }

    private fun synthHeartbeat(): ShortArray {
        val count = (sampleRate * 0.38f).toInt()
        return ShortArray(count) { i ->
            val t = i.toDouble() / sampleRate
            val lub = if (t < 0.14) sin(2.0 * PI * 54.0 * t) * exp(-t * 28.0) else 0.0
            val dt = t - 0.17
            val dub = if (dt > 0.0) sin(2.0 * PI * 48.0 * dt) * exp(-dt * 32.0) * 0.72 else 0.0
            ((lub + dub) * 0.92).coerceIn(-1.0, 1.0).let { (it * 32767.0).toInt().toShort() }
        }
    }

    private fun synthDoorKnock(): ShortArray {
        val count = (sampleRate * 0.16f).toInt()
        val rng = Random(99)
        var lp = 0.0
        return ShortArray(count) { i ->
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 34.0)
            val body = sin(2.0 * PI * 145.0 * t) * 0.65 + sin(2.0 * PI * 270.0 * t) * 0.32
            lp = lp * 0.6 + rng.nextDouble(-1.0, 1.0) * 0.4
            ((body + lp * 0.4) * env * 0.92).coerceIn(-1.0, 1.0).let { (it * 32767.0).toInt().toShort() }
        }
    }

    private fun synthDoorOpen(): ShortArray {
        val count = (sampleRate * 0.75f).toInt()
        var phase = 0.0
        return ShortArray(count) { i ->
            val u = i.toDouble() / count
            val f = 140.0 + sin(u * 14.0) * 22.0 + u * 55.0
            phase += 2.0 * PI * f / sampleRate
            val env = sin(u * PI)
            val s = (sin(phase) * 0.45 + sin(phase * 2.5) * 0.25) * env * 0.45
            (s.coerceIn(-1.0, 1.0) * 32767.0).toInt().toShort()
        }
    }

    private fun synthHideRustle(): ShortArray {
        val count = (sampleRate * 0.24f).toInt()
        val rng = Random(23)
        var lp = 0.0
        return ShortArray(count) { i ->
            val u = i.toDouble() / count
            lp = lp * 0.72 + rng.nextDouble(-1.0, 1.0) * 0.28
            (lp * sin(u * PI) * 0.55).coerceIn(-1.0, 1.0).let { (it * 32767.0).toInt().toShort() }
        }
    }

    private fun synthKeyChime(): ShortArray {
        val count = (sampleRate * 0.42f).toInt()
        return ShortArray(count) { i ->
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 7.5)
            val s = (sin(2.0 * PI * 987.0 * t) * 0.45 + sin(2.0 * PI * 1480.0 * t) * 0.35 +
                sin(2.0 * PI * 2217.0 * t) * 0.20) * env * 0.55
            (s.coerceIn(-1.0, 1.0) * 32767.0).toInt().toShort()
        }
    }

    private fun synthSwitchClick(): ShortArray {
        val count = (sampleRate * 0.07f).toInt()
        val rng = Random(5)
        return ShortArray(count) { i ->
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 75.0)
            ((rng.nextDouble(-1.0, 1.0) * 0.6 + sin(2.0 * PI * 680.0 * t) * 0.4) * env * 0.7)
                .coerceIn(-1.0, 1.0).let { (it * 32767.0).toInt().toShort() }
        }
    }

    private fun synthFurnitureScrape(): ShortArray {
        val count = (sampleRate * 0.95f).toInt()
        val rng = Random(77)
        var lp = 0.0
        return ShortArray(count) { i ->
            val u = i.toDouble() / count
            val t = i.toDouble() / sampleRate
            val env = sin(u * PI)
            val rumble = sin(2.0 * PI * (62.0 + sin(u * 18.0) * 14.0) * t) * 0.55
            lp = lp * 0.88 + rng.nextDouble(-1.0, 1.0) * 0.12
            val thump = if (u in 0.62..0.72) exp(-(u - 0.62) * 35.0) * sin(2.0 * PI * 75.0 * t) * 0.75 else 0.0
            ((rumble + lp * 1.4 + thump) * env * 0.68).coerceIn(-1.0, 1.0)
                .let { (it * 32767.0).toInt().toShort() }
        }
    }

    private fun synthMirrorChord(): ShortArray {
        val count = (sampleRate * 1.8f).toInt()
        return ShortArray(count) { i ->
            val t = i.toDouble() / sampleRate
            val env = sin((t / 1.8).coerceIn(0.0, 1.0) * PI) * exp(-t * 0.9)
            val s = (sin(2.0 * PI * 220.0 * t) * 0.35 +
                sin(2.0 * PI * 261.63 * t) * 0.25 +
                sin(2.0 * PI * 329.63 * t) * 0.25 +
                sin(2.0 * PI * 440.0 * t) * 0.20) * env * 0.55
            (s.coerceIn(-1.0, 1.0) * 32767.0).toInt().toShort()
        }
    }
}
