package com.seku.qcy.panel

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Parametrik EQ eğrisi (RBJ peaking biquad, 44.1 kHz), resmi uygulamadaki Filter.getPeakEQ ile aynı model.
 * Hem hazır ayarları 10 banda örneklemek hem de kırpılmayı önleyen master kazancı bulmak için.
 */
object EqMath {
    private const val FS = 44100.0

    /** Tek peaking filtrenin f frekansındaki kazancı (dB). */
    fun peakDb(f0: Int, gainDb: Float, q: Float, f: Int): Double {
        if (f0 <= 0 || q <= 0f || gainDb == 0f) return 0.0
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2 * PI * f0 / FS
        val alpha = sin(w0) / (2 * q)
        val b0 = 1 + alpha * a; val b1 = -2 * cos(w0); val b2 = 1 - alpha * a
        val a0 = 1 + alpha / a; val a1 = -2 * cos(w0); val a2 = 1 - alpha / a
        val w = 2 * PI * f / FS
        val cw = cos(w); val c2w = cos(2 * w); val sw = sin(w); val s2w = sin(2 * w)
        val nr = b0 + b1 * cw + b2 * c2w; val ni = -(b1 * sw + b2 * s2w)
        val dr = a0 + a1 * cw + a2 * c2w; val di = -(a1 * sw + a2 * s2w)
        val mag = sqrt(nr * nr + ni * ni) / sqrt(dr * dr + di * di)
        return 20 * log10(mag)
    }

    /** Tüm bantların toplam yanıtı (dB) f frekansında. filterTypes şimdilik bilgi amaçlı (tümü peaking). */
    fun responseDb(freqs: List<Int>, gains: List<Float>, qs: List<Float>, @Suppress("UNUSED_PARAMETER") types: List<Int>, f: Int): Double {
        var s = 0.0
        for (i in freqs.indices) s += peakDb(freqs[i], gains.getOrElse(i) { 0f }, qs.getOrElse(i) { 1f }, f)
        return s
    }

    /**
     * Kırpılmayı önlemek için master kazanç: eğrinin 20 Hz–20 kHz tepe noktası kadar aşağı çek.
     * Tepe ≤ 0 ise 0 döner. (Resmi uygulama benzer şekilde tepe+0,5 dB kullanıyor.)
     */
    fun headroom(freqs: List<Int>, gains: List<Float>, qs: List<Float>, types: List<Int>): Float {
        var peak = 0.0
        var f = 20
        while (f <= 20000) {
            val r = responseDb(freqs, gains, qs, types, f)
            if (r > peak) peak = r
            f += if (f < 1000) 5 else 50
        }
        return if (peak <= 0.0) 0f else -(peak + 0.5).toFloat()
    }
}
