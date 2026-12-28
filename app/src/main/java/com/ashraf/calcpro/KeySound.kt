package com.ashraf.calcpro

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/** أصوات أزرار لوحة المفاتيح: ١٠ نغمات قصيرة تتولّد على الجهاز بدون ملفات أو إنترنت. */
object KeySound {
    const val COUNT = 10
    private const val SR = 44100
    private val cache = HashMap<Int, AudioTrack>()

    val names: List<String> = listOf(
        "نقرة ناعمة", "نقرة حادة", "طَقة خشب", "قطرة", "زجاج",
        "جرس صغير", "بوب", "تكّ سريع", "طبل خفيف", "وتر"
    )

    fun current(): Int = try { Store.i("keysound", 1).coerceIn(0, COUNT) } catch (e: Throwable) { 1 }

    fun set(id: Int) { Store.seti("keysound", id.coerceIn(0, COUNT)) }

    fun play(id: Int = current()) {
        if (id <= 0 || id > COUNT) return
        try {
            val tr = cache[id]
            if (tr == null) {
                val t = makeTrack(id)
                cache[id] = t
                t.play()
                return
            }
            try {
                if (tr.playState == AudioTrack.PLAYSTATE_PLAYING) tr.stop()
                tr.reloadStaticData()
                tr.setVolume(1f)
                tr.play()
            } catch (e: Throwable) {
                try { tr.release() } catch (_: Throwable) {}
                cache.remove(id)
                val t2 = makeTrack(id)
                cache[id] = t2
                t2.play()
            }
        } catch (_: Throwable) { }
    }

    private fun makeTrack(id: Int): AudioTrack {
        val pcm = build(id)
        val t = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SR)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(pcm.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        t.write(pcm, 0, pcm.size)
        t.setVolume(1f)
        return t
    }

    private fun build(id: Int): ShortArray {
        val durMs = when (id) {
            1 -> 45; 2 -> 25; 3 -> 55; 4 -> 60; 5 -> 45
            6 -> 75; 7 -> 60; 8 -> 18; 9 -> 50; 10 -> 80
            else -> 40
        }
        val n = SR * durMs / 1000
        val out = ShortArray(n)
        val rnd = Random(id * 7919 + 13)
        var noise = 0.0
        var phase = 0.0
        val fadeIn = SR / 1000.0
        for (i in 0 until n) {
            val t = i.toDouble() / SR
            val p = i.toDouble() / n
            val env = exp(-4.5 * p) * (1.0 - p) * minOf(1.0, i / fadeIn)
            var v = 0.0
            when (id) {
                1 -> v = sin(2.0 * PI * 880.0 * t)
                2 -> {
                    val ph = (t * 880.0) % 1.0
                    v = (if (ph < 0.5) 1.0 else -1.0) * 0.5
                }
                3 -> v = 0.7 * sin(2.0 * PI * 220.0 * t) + 0.25 * sin(2.0 * PI * 440.0 * t)
                4 -> {
                    val f = 900.0 + 600.0 * p
                    phase += 2.0 * PI * f / SR
                    v = sin(phase)
                }
                5 -> v = 0.6 * sin(2.0 * PI * 1760.0 * t) + 0.4 * sin(2.0 * PI * 2640.0 * t)
                6 -> v = 0.7 * sin(2.0 * PI * 1046.5 * t) + 0.3 * sin(2.0 * PI * 2093.0 * t)
                7 -> {
                    val f = 600.0 - 300.0 * p
                    phase += 2.0 * PI * f / SR
                    v = sin(phase)
                }
                8 -> v = sin(2.0 * PI * 2000.0 * t)
                9 -> {
                    noise = 0.65 * noise + 0.35 * (rnd.nextDouble() * 2.0 - 1.0)
                    v = noise
                }
                10 -> v = 0.5 * sin(2.0 * PI * 440.0 * t) + 0.3 * sin(2.0 * PI * 660.0 * t) + 0.2 * sin(2.0 * PI * 880.0 * t)
            }
            out[i] = (v * env * 0.6 * Short.MAX_VALUE).toInt().coerceIn(-32768, 32767).toShort()
        }
        return out
    }
}
