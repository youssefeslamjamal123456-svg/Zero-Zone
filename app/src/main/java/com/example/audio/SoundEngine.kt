package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

object SfxType {
    const val SHOT_PISTOL = 1
    const val SHOT_SMG = 2
    const val SHOT_AR = 3
    const val SHOT_SHOTGUN = 4
    const val SHOT_SNIPER = 5
    const val SHOT_SUPPRESSED = 6
    const val HITMARKER = 7
    const val HEADSHOT = 8
    const val RELOAD = 9
    const val EXPLOSION = 10
    const val PICKUP = 11
    const val HEAL_DONE = 12
}

class SoundEngine {
    @Volatile
    var enabled: Boolean = true

    private val executor = Executors.newFixedThreadPool(3)
    private val sampleRate = 22050
    private val clips: Map<Int, ShortArray> by lazy { buildAllClips() }

    fun play(type: Int, volume: Float = 0.7f) {
        if (!enabled) return
        val pcm = clips[type] ?: return
        executor.execute {
            runCatching {
                val minBuf = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                val bufSize = maxOf(minBuf, pcm.size * 2)
                val track = AudioTrack.Builder()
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
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(bufSize)
                    .build()
                track.write(pcm, 0, pcm.size)
                track.setVolume(volume.coerceIn(0.05f, 1f))
                track.play()
                val durMs = (pcm.size * 1000L / sampleRate) + 40L
                Thread.sleep(durMs)
                track.stop()
                track.release()
            }
        }
    }

    fun release() {
        executor.shutdownNow()
    }

    private fun buildAllClips(): Map<Int, ShortArray> = mapOf(
        SfxType.SHOT_PISTOL to synthGunshot(durSec = 0.14f, pitchStart = 420f, decay = 22f, punch = 0.7f),
        SfxType.SHOT_SMG to synthGunshot(durSec = 0.10f, pitchStart = 520f, decay = 30f, punch = 0.6f),
        SfxType.SHOT_AR to synthGunshot(durSec = 0.17f, pitchStart = 340f, decay = 18f, punch = 0.9f),
        SfxType.SHOT_SHOTGUN to synthGunshot(durSec = 0.28f, pitchStart = 180f, decay = 11f, punch = 1.0f),
        SfxType.SHOT_SNIPER to synthGunshot(durSec = 0.36f, pitchStart = 210f, decay = 8.5f, punch = 1.0f),
        SfxType.SHOT_SUPPRESSED to synthGunshot(durSec = 0.09f, pitchStart = 680f, decay = 38f, punch = 0.35f),
        SfxType.HITMARKER to synthTone(durSec = 0.055f, freq = 1850f, decay = 48f, noiseMix = 0.25f),
        SfxType.HEADSHOT to synthTone(durSec = 0.11f, freq = 2400f, decay = 24f, noiseMix = 0.15f),
        SfxType.RELOAD to synthReload(),
        SfxType.EXPLOSION to synthExplosion(),
        SfxType.PICKUP to synthTone(durSec = 0.07f, freq = 960f, decay = 30f, noiseMix = 0.05f),
        SfxType.HEAL_DONE to synthTone(durSec = 0.18f, freq = 740f, decay = 12f, noiseMix = 0.0f)
    )

    private fun synthGunshot(durSec: Float, pitchStart: Float, decay: Float, punch: Float): ShortArray {
        val count = (sampleRate * durSec).toInt()
        val out = ShortArray(count)
        val rng = Random(pitchStart.toInt() + count)
        var lp = 0f
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * decay)
            val thump = sin(2.0 * PI * pitchStart * exp(-t * 18.0) * t).toFloat() * exp(-t * 28f)
            val white = rng.nextFloat() * 2f - 1f
            lp = lp * 0.65f + white * 0.35f
            val sample = ((thump * 0.65f + lp * 0.7f) * env * punch).coerceIn(-1f, 1f)
            out[i] = (sample * Short.MAX_VALUE * 0.8f).toInt().toShort()
        }
        return out
    }

    private fun synthTone(durSec: Float, freq: Float, decay: Float, noiseMix: Float): ShortArray {
        val count = (sampleRate * durSec).toInt()
        val out = ShortArray(count)
        val rng = Random(freq.toInt())
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * decay)
            val tone = sin(2.0 * PI * freq * t).toFloat()
            val noise = (rng.nextFloat() * 2f - 1f) * noiseMix
            val sample = ((tone * (1f - noiseMix) + noise) * env).coerceIn(-1f, 1f)
            out[i] = (sample * Short.MAX_VALUE * 0.55f).toInt().toShort()
        }
        return out
    }

    private fun synthReload(): ShortArray {
        val count = (sampleRate * 0.24f).toInt()
        val out = ShortArray(count)
        val rng = Random(991)
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val click1 = if (t < 0.05f) exp(-t * 80f) else 0f
            val click2 = if (t > 0.13f) exp(-(t - 0.13f) * 75f) else 0f
            val metal = sin(2.0 * PI * 1350.0 * t).toFloat() * 0.5f + (rng.nextFloat() * 2f - 1f) * 0.5f
            val sample = (metal * (click1 + click2)).coerceIn(-1f, 1f)
            out[i] = (sample * Short.MAX_VALUE * 0.5f).toInt().toShort()
        }
        return out
    }

    private fun synthExplosion(): ShortArray {
        val count = (sampleRate * 0.55f).toInt()
        val out = ShortArray(count)
        val rng = Random(444)
        var lp = 0f
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 5.2f)
            val sub = sin(2.0 * PI * 68.0 * exp(-t * 3.0) * t).toFloat()
            lp = lp * 0.86f + (rng.nextFloat() * 2f - 1f) * 0.14f
            val sample = ((sub * 0.55f + lp * 0.85f) * env).coerceIn(-1f, 1f)
            out[i] = (sample * Short.MAX_VALUE * 0.9f).toInt().toShort()
        }
        return out
    }
}
