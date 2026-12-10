package com.seku.qcy.ble

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.sin

/**
 * "Kulaklığımı bul": telefondan kulaklığa yüksek, kesik bir ton çalar (resmi uygulama da BLE komutu değil ses kullanıyor).
 * Sol/sağ kanal ayrı açılıp kapanabilir.
 */
class RingPlayer {
    private var track: AudioTrack? = null

    fun play(left: Boolean, right: Boolean) {
        stop()
        if (!left && !right) return
        val rate = 44100
        val pcm = buildPattern(rate, left, right)
        val t = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(rate)
                .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(pcm.size * 2)
            .build()
        t.write(pcm, 0, pcm.size)
        t.setLoopPoints(0, pcm.size / 2, -1)
        t.play()
        track = t
    }

    fun stop() {
        track?.let { runCatching { it.stop() }; it.release() }
        track = null
    }

    /** 1 sn desen: iki kısa bip (2.7 kHz + 3.2 kHz, kulağın en hassas olduğu aralık) + sessizlik. */
    private fun buildPattern(rate: Int, l: Boolean, r: Boolean): ShortArray {
        val frames = rate
        val out = ShortArray(frames * 2)
        for (i in 0 until frames) {
            val t = i.toDouble() / rate
            val f = when { t < 0.15 -> 2700.0; t in 0.22..0.37 -> 3200.0; else -> 0.0 }
            val v = if (f == 0.0) 0.0 else sin(2 * PI * f * t) * 0.9
            val s = (v * Short.MAX_VALUE).toInt().toShort()
            out[i * 2] = if (l) s else 0
            out[i * 2 + 1] = if (r) s else 0
        }
        return out
    }
}
