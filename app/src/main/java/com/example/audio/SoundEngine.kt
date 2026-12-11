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
    const val BULLET_IMPACT = 13
    const val FLESH_HIT = 14
    const val FOOTSTEP = 15
    const val EMPTY_CLICK = 16
    const val KILL_CONFIRM = 17
    const val ROCKET_LAUNCH = 18
    const val FLARE_LAUNCH = 19
    const val FLASHBANG = 20
    const val SLIDE_VAULT = 21
    const val UAV_PING = 22
    const val ZOMBIE_GROWL = 23
}

class SoundEngine {
    @Volatile
    var enabled: Boolean = true

    private val executor = Executors.newFixedThreadPool(4)
    private val sampleRate = 44100
    private val clips: Map<Int, ShortArray> by lazy { buildAllClips() }

    fun play(type: Int, volume: Float = 0.72f) {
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
        SfxType.SHOT_PISTOL to synthGunshot(durSec = 0.20f, pitchStart = 440f, decay = 18f, punch = 0.78f, crack = 0.85f),
        SfxType.SHOT_SMG to synthGunshot(durSec = 0.14f, pitchStart = 540f, decay = 24f, punch = 0.68f, crack = 0.90f),
        SfxType.SHOT_AR to synthGunshot(durSec = 0.26f, pitchStart = 320f, decay = 14f, punch = 0.94f, crack = 1.0f),
        SfxType.SHOT_SHOTGUN to synthGunshot(durSec = 0.38f, pitchStart = 165f, decay = 8.5f, punch = 1.0f, crack = 0.95f),
        SfxType.SHOT_SNIPER to synthGunshot(durSec = 0.48f, pitchStart = 195f, decay = 6.5f, punch = 1.0f, crack = 1.15f),
        SfxType.SHOT_SUPPRESSED to synthGunshot(durSec = 0.12f, pitchStart = 690f, decay = 34f, punch = 0.42f, crack = 0.35f),
        SfxType.HITMARKER to synthTone(durSec = 0.055f, freq = 1920f, decay = 48f, noiseMix = 0.28f),
        SfxType.HEADSHOT to synthTone(durSec = 0.12f, freq = 2550f, decay = 22f, noiseMix = 0.20f),
        SfxType.RELOAD to synthReload(),
        SfxType.EXPLOSION to synthExplosion(),
        SfxType.PICKUP to synthTone(durSec = 0.07f, freq = 960f, decay = 30f, noiseMix = 0.05f),
        SfxType.HEAL_DONE to synthTone(durSec = 0.18f, freq = 740f, decay = 12f, noiseMix = 0.0f),
        SfxType.BULLET_IMPACT to synthImpact(durSec = 0.09f, pitch = 920f, decay = 34f),
        SfxType.FLESH_HIT to synthImpact(durSec = 0.08f, pitch = 210f, decay = 36f),
        SfxType.FOOTSTEP to synthFootstep(),
        SfxType.EMPTY_CLICK to synthTone(durSec = 0.045f, freq = 1450f, decay = 65f, noiseMix = 0.45f),
        SfxType.KILL_CONFIRM to synthKillConfirm(),
        SfxType.ROCKET_LAUNCH to synthGunshot(durSec = 0.42f, pitchStart = 140f, decay = 5.8f, punch = 0.95f, crack = 0.65f),
        SfxType.FLARE_LAUNCH to synthTone(durSec = 0.34f, freq = 1240f, decay = 8f, noiseMix = 0.42f),
        SfxType.FLASHBANG to synthTone(durSec = 0.55f, freq = 3400f, decay = 6.2f, noiseMix = 0.32f),
        SfxType.SLIDE_VAULT to synthImpact(durSec = 0.16f, pitch = 310f, decay = 20f),
        SfxType.UAV_PING to synthTone(durSec = 0.22f, freq = 1680f, decay = 11f, noiseMix = 0.0f),
        SfxType.ZOMBIE_GROWL to synthImpact(durSec = 0.32f, pitch = 92f, decay = 8f)
    )

    private fun synthGunshot(durSec: Float, pitchStart: Float, decay: Float, punch: Float, crack: Float): ShortArray {
        val count = (sampleRate * durSec).toInt()
        val out = ShortArray(count)
        val rng = Random(pitchStart.toInt() + count)
        var lp = 0f
        var tail = 0f
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            // Supersonic muzzle crack (first 14ms) + chamber thump + echoing outdoor tail
            val crackEnv = exp(-t * 145f) * crack
            val bodyEnv = exp(-t * decay)
            val tailEnv = exp(-t * (decay * 0.45f)) * 0.28f
            val thump = sin(2.0 * PI * pitchStart * exp(-t * 20.0) * t).toFloat() * exp(-t * 24f)
            val bolt = if (t > 0.028f && t < 0.055f) sin(2.0 * PI * 2150.0 * t).toFloat() * 0.12f * exp(-(t - 0.028f) * 90f) else 0f
            val white = rng.nextFloat() * 2f - 1f
            lp = lp * 0.58f + white * 0.42f
            tail = tail * 0.88f + white * 0.12f
            val raw = (white * 0.78f * crackEnv) + (thump * 0.72f + lp * 0.65f) * bodyEnv + (tail * tailEnv) + bolt
            val sample = (raw * punch).coerceIn(-1f, 1f)
            out[i] = (sample * Short.MAX_VALUE * 0.85f).toInt().toShort()
        }
        return out
    }

    private fun synthImpact(durSec: Float, pitch: Float, decay: Float): ShortArray {
        val count = (sampleRate * durSec).toInt()
        val out = ShortArray(count)
        val rng = Random(pitch.toInt() * 7)
        var lp = 0f
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * decay)
            val ping = sin(2.0 * PI * pitch * exp(-t * 16.0) * t).toFloat()
            lp = lp * 0.6f + (rng.nextFloat() * 2f - 1f) * 0.4f
            val sample = ((ping * 0.5f + lp * 0.65f) * env).coerceIn(-1f, 1f)
            out[i] = (sample * Short.MAX_VALUE * 0.58f).toInt().toShort()
        }
        return out
    }

    private fun synthFootstep(): ShortArray {
        val count = (sampleRate * 0.085f).toInt()
        val out = ShortArray(count)
        val rng = Random(517)
        var lp = 0f
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 42f)
            val thud = sin(2.0 * PI * 115.0 * exp(-t * 12.0) * t).toFloat()
            lp = lp * 0.75f + (rng.nextFloat() * 2f - 1f) * 0.25f
            val sample = ((thud * 0.55f + lp * 0.55f) * env).coerceIn(-1f, 1f)
            out[i] = (sample * Short.MAX_VALUE * 0.36f).toInt().toShort()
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
        val count = (sampleRate * 0.28f).toInt()
        val out = ShortArray(count)
        val rng = Random(991)
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val click1 = if (t < 0.05f) exp(-t * 80f) else 0f
            val click2 = if (t > 0.14f) exp(-(t - 0.14f) * 68f) else 0f
            val metal = sin(2.0 * PI * 1380.0 * t).toFloat() * 0.45f + (rng.nextFloat() * 2f - 1f) * 0.55f
            val sample = (metal * (click1 + click2)).coerceIn(-1f, 1f)
            out[i] = (sample * Short.MAX_VALUE * 0.55f).toInt().toShort()
        }
        return out
    }

    private fun synthExplosion(): ShortArray {
        val count = (sampleRate * 0.72f).toInt()
        val out = ShortArray(count)
        val rng = Random(444)
        var lp = 0f
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val shock = exp(-t * 36f)
            val env = exp(-t * 4.2f)
            val sub = sin(2.0 * PI * 62.0 * exp(-t * 2.8) * t).toFloat()
            lp = lp * 0.84f + (rng.nextFloat() * 2f - 1f) * 0.16f
            val sample = ((sub * 0.65f + lp * 0.90f) * env + (rng.nextFloat() * 2f - 1f) * 0.4f * shock).coerceIn(-1f, 1f)
            out[i] = (sample * Short.MAX_VALUE * 0.92f).toInt().toShort()
        }
        return out
    }

    private fun synthKillConfirm(): ShortArray {
        val count = (sampleRate * 0.24f).toInt()
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val chime1 = if (t < 0.11f) sin(2.0 * PI * 1175.0 * t).toFloat() * exp(-t * 28f) else 0f
            val chime2 = if (t >= 0.065f) {
                val dt2 = t - 0.065f
                (sin(2.0 * PI * 1568.0 * dt2).toFloat() * 0.7f + sin(2.0 * PI * 2349.0 * dt2).toFloat() * 0.35f) * exp(-dt2 * 16f)
            } else 0f
            val thump = sin(2.0 * PI * 145.0 * t).toFloat() * exp(-t * 42f) * 0.35f
            val sample = (chime1 * 0.55f + chime2 * 0.72f + thump).coerceIn(-1f, 1f)
            out[i] = (sample * Short.MAX_VALUE * 0.75f).toInt().toShort()
        }
        return out
    }
}
