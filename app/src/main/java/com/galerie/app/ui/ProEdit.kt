package com.galerie.app.ui

import android.graphics.Bitmap
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Réglages « pro » appliqués pixel par pixel (non linéaires). */
data class Pro(
    val highlights: Float = 0f, val shadows: Float = 0f, val whites: Float = 0f, val blacks: Float = 0f,
    /** Courbes : 0 = RVB, 1 = R, 2 = V, 3 = B — valeurs aux abscisses 0.25 / 0.5 / 0.75. */
    val curves: List<List<Float>> = List(4) { listOf(0.25f, 0.5f, 0.75f) },
    /** 8 couleurs × (teinte, saturation, luminance), chacune -1..1. */
    val hsl: List<Float> = List(24) { 0f },
    val sharpen: Float = 0f,
) {
    val isDefault get() = this == Pro()
}

val HslBands = listOf("Rouge" to 0f, "Orange" to 30f, "Jaune" to 60f, "Vert" to 120f, "Cyan" to 180f, "Bleu" to 240f, "Violet" to 280f, "Magenta" to 320f)

private fun smooth(e0: Float, e1: Float, x: Float): Float { val t = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f); return t * t * (3 - 2 * t) }

/** Courbe Catmull-Rom passant par (0,0), 3 points, (1,1), échantillonnée sur 256 valeurs. */
fun curveLut(ys: List<Float>): FloatArray {
    val yv = floatArrayOf(0f, ys[0], ys[1], ys[2], 1f)
    return FloatArray(256) { i ->
        val x = i / 255f
        val seg = min(3, (x / 0.25f).toInt())
        val t = (x - seg * 0.25f) / 0.25f
        val p0 = yv[max(seg - 1, 0)]; val p1 = yv[seg]; val p2 = yv[seg + 1]; val p3 = yv[min(seg + 2, 4)]
        (0.5f * (2 * p1 + (-p0 + p2) * t + (2 * p0 - 5 * p1 + 4 * p2 - p3) * t * t + (-p0 + 3 * p1 - 3 * p2 + p3) * t * t * t)).coerceIn(0f, 1f)
    }
}

private fun buildLuts(p: Pro): Array<IntArray> {
    val master = curveLut(p.curves[0])
    val ch = Array(3) { curveLut(p.curves[it + 1]) }
    return Array(3) { c ->
        IntArray(256) { i ->
            var x = i / 255f
            x += p.shadows * 0.28f * (1f - smooth(0f, 0.65f, x)) + p.highlights * 0.28f * smooth(0.35f, 1f, x)
            x = x.coerceIn(0f, 1f)
            x += p.blacks * 0.15f * (1 - x) * (1 - x) * (1 - x) + p.whites * 0.15f * x * x * x
            x = x.coerceIn(0f, 1f)
            x = master[(x * 255).toInt()]
            x = ch[c][(x * 255).toInt()]
            (x * 255).roundToInt().coerceIn(0, 255)
        }
    }
}

private fun hue2rgb(p: Float, q: Float, t0: Float): Float {
    var t = t0; if (t < 0) t += 1f; if (t > 1) t -= 1f
    return when { t < 1f / 6 -> p + (q - p) * 6 * t; t < 0.5f -> q; t < 2f / 3 -> p + (q - p) * (2f / 3 - t) * 6; else -> p }
}

/** Décale teinte / saturation / luminance selon la couleur du pixel. */
private fun hslShift(r: Int, g: Int, b: Int, hsl: List<Float>): Int {
    val rf = r / 255f; val gf = g / 255f; val bf = b / 255f
    val mx = max(rf, max(gf, bf)); val mn = min(rf, min(gf, bf))
    val l = (mx + mn) / 2; val d = mx - mn
    if (d < 0.02f) return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    val s = d / (1 - abs(2 * l - 1)).coerceAtLeast(1e-4f)
    var h = when (mx) { rf -> ((gf - bf) / d).mod(6f); gf -> (bf - rf) / d + 2; else -> (rf - gf) / d + 4 } * 60f
    var dh = 0f; var ds = 0f; var dl = 0f
    for (i in 0 until 8) {
        var dist = abs(h - HslBands[i].second); if (dist > 180) dist = 360 - dist
        val w = (1f - dist / 40f)
        if (w > 0) { dh += w * hsl[i * 3]; ds += w * hsl[i * 3 + 1]; dl += w * hsl[i * 3 + 2] }
    }
    if (dh == 0f && ds == 0f && dl == 0f) return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    h = (h + dh * 30f).mod(360f) / 360f
    val s2 = (s * (1 + ds)).coerceIn(0f, 1f)
    val l2 = (l + dl * 0.22f * s).coerceIn(0f, 1f)
    val q = if (l2 < 0.5f) l2 * (1 + s2) else l2 + s2 - l2 * s2
    val pp = 2 * l2 - q
    val nr = (hue2rgb(pp, q, h + 1f / 3) * 255).roundToInt().coerceIn(0, 255)
    val ng = (hue2rgb(pp, q, h) * 255).roundToInt().coerceIn(0, 255)
    val nb = (hue2rgb(pp, q, h - 1f / 3) * 255).roundToInt().coerceIn(0, 255)
    return (0xFF shl 24) or (nr shl 16) or (ng shl 8) or nb
}

/** Applique les réglages pro sur place, ligne par ligne (mémoire maîtrisée même en 4096 px). */
fun applyPro(bmp: Bitmap, p: Pro) {
    if (p.isDefault) return
    val w = bmp.width; val h = bmp.height
    val luts = buildLuts(p)
    val doHsl = p.hsl.any { it != 0f }
    val k = p.sharpen * 1.2f
    fun row(y: Int) = IntArray(w).also { bmp.getPixels(it, 0, w, 0, y, w, 1) }
    var prev = row(0); var cur = prev.copyOf(); var next = if (h > 1) row(1) else cur
    val out = IntArray(w)
    for (y in 0 until h) {
        for (x in 0 until w) {
            val c = cur[x]
            var r = (c shr 16) and 0xFF; var g = (c shr 8) and 0xFF; var b = c and 0xFF
            if (k > 0f) {
                val l = cur[max(x - 1, 0)]; val rr = cur[min(x + 1, w - 1)]; val u = prev[x]; val d = next[x]
                fun sh(v: Int, s: Int) = (v * (1 + 4 * k) - k * (((l shr s) and 0xFF) + ((rr shr s) and 0xFF) + ((u shr s) and 0xFF) + ((d shr s) and 0xFF))).roundToInt().coerceIn(0, 255)
                r = sh(r, 16); g = sh(g, 8); b = sh(b, 0)
            }
            r = luts[0][r]; g = luts[1][g]; b = luts[2][b]
            out[x] = if (doHsl) hslShift(r, g, b, p.hsl) else (c and 0xFF000000.toInt()) or (r shl 16) or (g shl 8) or b
        }
        bmp.setPixels(out, 0, w, 0, y, w, 1)
        prev = cur; cur = next; next = if (y + 2 < h) row(y + 2) else cur
    }
}

/** Histogramme de luminance sur 64 cases (normalisé 0..1). */
fun histogram(bmp: Bitmap): FloatArray {
    val small = if (bmp.width > 240) Bitmap.createScaledBitmap(bmp, 240, (240f * bmp.height / bmp.width).toInt().coerceAtLeast(1), false) else bmp
    val px = IntArray(small.width * small.height).also { small.getPixels(it, 0, small.width, 0, 0, small.width, small.height) }
    val bins = FloatArray(64)
    for (c in px) {
        val l = (0.299f * ((c shr 16) and 0xFF) + 0.587f * ((c shr 8) and 0xFF) + 0.114f * (c and 0xFF)).toInt()
        bins[(l shr 2).coerceIn(0, 63)]++
    }
    val mx = bins.max().coerceAtLeast(1f)
    return FloatArray(64) { bins[it] / mx }
}
