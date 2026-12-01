package com.galerie.app.ui

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrixColorFilter
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.RotateLeft
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.galerie.app.data.Media
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

// ---------------- Modèle d'édition ----------------

/** Description d'un filtre : appliquée sous forme de matrice de couleurs. */
data class FilterSpec(
    val sat: Float = 1f, val con: Float = 1f, val bri: Float = 0f,
    val r: Float = 1f, val g: Float = 1f, val b: Float = 1f,
    val ro: Float = 0f, val go: Float = 0f, val bo: Float = 0f,
    val hue: Float = 0f, val invert: Boolean = false, val sepia: Boolean = false,
)

enum class PhotoFilter(val label: String, val spec: FilterSpec) {
    NONE("Original", FilterSpec()),
    VIVID("Vif", FilterSpec(sat = 1.45f, con = 1.12f)),
    GLOW("Éclat", FilterSpec(sat = 1.3f, con = 1.05f, bri = 10f)),
    POP("Pop", FilterSpec(sat = 1.7f, con = 1.22f)),
    CINEMA("Cinéma", FilterSpec(sat = 0.9f, con = 1.15f, r = 1.08f, b = 0.92f, ro = -6f, bo = 14f)),
    TEALO("Teal & Orange", FilterSpec(sat = 1.1f, con = 1.1f, r = 1.12f, g = 1.0f, b = 0.88f, go = 4f, bo = 20f)),
    NEON("Néon", FilterSpec(sat = 1.8f, con = 1.25f, r = 1.05f, g = 0.9f, b = 1.2f)),
    DRAMA("Drama", FilterSpec(sat = 0.7f, con = 1.45f, bri = -10f)),
    GOLD("Golden", FilterSpec(sat = 1.15f, r = 1.15f, g = 1.04f, b = 0.78f, bri = 8f)),
    SUNSET("Coucher", FilterSpec(sat = 1.1f, r = 1.2f, g = 0.95f, b = 0.8f, bri = 6f)),
    DAWN("Aube", FilterSpec(r = 1.05f, g = 0.98f, b = 1.08f, ro = 12f, bri = 6f)),
    OCEAN("Océan", FilterSpec(r = 0.85f, g = 1.0f, b = 1.2f)),
    FOREST("Forêt", FilterSpec(sat = 1.1f, r = 0.9f, g = 1.15f, b = 0.9f)),
    MINT("Menthe", FilterSpec(g = 1.1f, b = 1.05f, ro = -8f, bri = 6f)),
    LAVENDER("Lavande", FilterSpec(r = 1.05f, g = 0.92f, b = 1.15f, bri = 6f)),
    ROSE("Rose", FilterSpec(r = 1.12f, g = 0.95f, b = 1.05f, ro = 12f)),
    PEACH("Pêche", FilterSpec(r = 1.1f, g = 1.0f, b = 0.9f, ro = 10f, go = 4f, bri = 6f)),
    CHERRY("Cerise", FilterSpec(sat = 1.2f, r = 1.18f, g = 0.9f, b = 0.95f)),
    ICE("Glace", FilterSpec(sat = 0.85f, r = 0.9f, g = 1.0f, b = 1.15f, bri = 14f)),
    ARCTIC("Arctique", FilterSpec(sat = 0.7f, b = 1.15f, bri = 10f)),
    DESERT("Désert", FilterSpec(sat = 0.85f, r = 1.1f, g = 1.02f, b = 0.8f)),
    AUTUMN("Automne", FilterSpec(sat = 1.1f, r = 1.15f, g = 0.95f, b = 0.75f)),
    SPRING("Printemps", FilterSpec(sat = 1.15f, g = 1.08f, bri = 6f)),
    SUMMER("Été", FilterSpec(sat = 1.25f, r = 1.06f, bri = 8f)),
    WINTER("Hiver", FilterSpec(sat = 0.6f, b = 1.1f, bri = 10f)),
    WARM("Chaud", FilterSpec(r = 1.10f, g = 1.02f, b = 0.88f)),
    COOL("Froid", FilterSpec(r = 0.90f, b = 1.12f)),
    VINTAGE("Vintage", FilterSpec(sat = 0.6f, con = 0.9f, r = 1.08f, b = 0.85f, bri = 18f)),
    RETRO("Rétro 70", FilterSpec(sat = 0.75f, con = 0.9f, r = 1.1f, g = 1.05f, b = 0.85f, bri = 15f)),
    POLAROID("Polaroid", FilterSpec(sat = 0.85f, con = 0.92f, ro = 8f, bo = -6f, bri = 12f)),
    KODAK("Kodak", FilterSpec(sat = 1.1f, con = 1.05f, r = 1.08f, g = 1.04f, b = 0.92f)),
    FUJI("Fuji", FilterSpec(sat = 1.1f, g = 1.06f, b = 1.04f)),
    LOMO("Lomo", FilterSpec(sat = 1.35f, con = 1.3f)),
    FADE("Doux", FilterSpec(sat = 0.8f, con = 0.82f, bri = 22f)),
    MATTE("Mat", FilterSpec(sat = 0.9f, con = 0.85f, bri = 18f)),
    MIST("Brume", FilterSpec(sat = 0.8f, con = 0.75f, bri = 30f)),
    PASTEL("Pastel", FilterSpec(sat = 0.65f, con = 0.85f, bri = 25f)),
    DARK("Sombre", FilterSpec(con = 1.15f, bri = -25f)),
    NIGHT("Nuit", FilterSpec(sat = 0.8f, r = 0.8f, g = 0.9f, b = 1.15f, bri = -20f)),
    BW("N&B", FilterSpec(sat = 0f, con = 1.1f)),
    NOIR("Noir", FilterSpec(sat = 0f, con = 1.55f, bri = -14f)),
    SOFTGRAY("Gris doux", FilterSpec(sat = 0f, con = 0.85f, bri = 10f)),
    SEPIA("Sépia", FilterSpec(sepia = true)),
    SELENIUM("Sélénium", FilterSpec(sat = 0f, r = 0.95f, b = 1.1f)),
    CYANO("Cyanotype", FilterSpec(sat = 0f, r = 0.6f, g = 0.85f, b = 1.25f)),
    DUOROSE("Duo rose", FilterSpec(sat = 0f, r = 1.2f, g = 0.8f, b = 1.1f, ro = 10f)),
    PSYCHE("Psyché", FilterSpec(sat = 1.4f, hue = 120f)),
    INFRA("Infrarouge", FilterSpec(sat = 1.3f, hue = -70f, con = 1.1f)),
    ALIEN("Alien", FilterSpec(sat = 1.3f, hue = 200f)),
    INVERT("Négatif", FilterSpec(invert = true)),
}

data class Adjust(
    val brightness: Float = 0f, // -1..1
    val contrast: Float = 0f,   // -1..1
    val saturation: Float = 0f, // -1..1
    val warmth: Float = 0f,     // -1..1
    val vignette: Float = 0f,   // 0..1
    val exposure: Float = 0f,   // -1..1 (≈ ±1 IL)
    val tint: Float = 0f,       // -1..1 vert ↔ magenta
    val hue: Float = 0f,        // -1..1 (±180°)
    val fade: Float = 0f,       // 0..1
    val blur: Float = 0f,       // 0..1
    val grain: Float = 0f,      // 0..1
    val filter: PhotoFilter = PhotoFilter.NONE,
    val strength: Float = 1f,   // intensité du filtre 0..1
)

private typealias CM = android.graphics.ColorMatrix

private fun cm(vararg v: Float) = CM(v)
private fun contrastM(c: Float) = cm(c, 0f, 0f, 0f, 128f * (1 - c), 0f, c, 0f, 0f, 128f * (1 - c), 0f, 0f, c, 0f, 128f * (1 - c), 0f, 0f, 0f, 1f, 0f)
private fun offsetM(r: Float, g: Float, b: Float) = cm(1f, 0f, 0f, 0f, r, 0f, 1f, 0f, 0f, g, 0f, 0f, 1f, 0f, b, 0f, 0f, 0f, 1f, 0f)
private fun scaleM(r: Float, g: Float, b: Float) = CM().apply { setScale(r, g, b, 1f) }
private fun satM(s: Float) = CM().apply { setSaturation(s) }
private fun hueM(deg: Float): CM {
    val a = Math.toRadians(deg.toDouble()); val c = kotlin.math.cos(a).toFloat(); val s = kotlin.math.sin(a).toFloat()
    val lr = 0.213f; val lg = 0.715f; val lb = 0.072f
    return cm(
        lr + c * (1 - lr) + s * (-lr), lg + c * (-lg) + s * (-lg), lb + c * (-lb) + s * (1 - lb), 0f, 0f,
        lr + c * (-lr) + s * 0.143f, lg + c * (1 - lg) + s * 0.140f, lb + c * (-lb) + s * (-0.283f), 0f, 0f,
        lr + c * (-lr) + s * (-(1 - lr)), lg + c * (-lg) + s * lg, lb + c * (1 - lb) + s * lb, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    )
}
private val SepiaM = cm(0.393f, 0.769f, 0.189f, 0f, 0f, 0.349f, 0.686f, 0.168f, 0f, 0f, 0.272f, 0.534f, 0.131f, 0f, 0f, 0f, 0f, 0f, 1f, 0f)
private val InvertM = cm(-1f, 0f, 0f, 0f, 255f, 0f, -1f, 0f, 0f, 255f, 0f, 0f, -1f, 0f, 255f, 0f, 0f, 0f, 1f, 0f)

private fun specMatrix(f: FilterSpec): CM {
    val m = CM()
    if (f.invert) m.postConcat(InvertM)
    if (f.sat != 1f) m.postConcat(satM(f.sat))
    if (f.sepia) m.postConcat(SepiaM)
    if (f.r != 1f || f.g != 1f || f.b != 1f) m.postConcat(scaleM(f.r, f.g, f.b))
    if (f.con != 1f) m.postConcat(contrastM(f.con))
    if (f.bri != 0f || f.ro != 0f || f.go != 0f || f.bo != 0f) m.postConcat(offsetM(f.bri + f.ro, f.bri + f.go, f.bri + f.bo))
    if (f.hue != 0f) m.postConcat(hueM(f.hue))
    return m
}

/** Matrice de couleurs 4×5 (même format pour Android et Compose). */
fun colorMatrix(a: Adjust): FloatArray {
    // Filtre dosé par l'intensité : I + k·(F − I)
    val fArr = specMatrix(a.filter.spec).array
    val id = CM().array
    val m = CM(FloatArray(20) { id[it] + a.strength * (fArr[it] - id[it]) })
    m.postConcat(satM(1f + a.saturation))
    m.postConcat(contrastM(1f + a.contrast * 0.6f))
    val ev = Math.pow(2.0, a.exposure.toDouble()).toFloat()
    m.postConcat(scaleM(ev, ev, ev))
    m.postConcat(offsetM(a.brightness * 80f, a.brightness * 80f, a.brightness * 80f))
    m.postConcat(scaleM(1f + 0.15f * a.warmth, 1f - 0.12f * a.tint, 1f - 0.15f * a.warmth))
    if (a.hue != 0f) m.postConcat(hueM(a.hue * 180f))
    if (a.fade > 0f) { m.postConcat(contrastM(1f - 0.35f * a.fade)); m.postConcat(offsetM(30f * a.fade, 30f * a.fade, 30f * a.fade)) }
    return m.array
}

/** Bruit pour l'effet grain (généré une fois). */
private val Noise: Bitmap by lazy {
    val rnd = java.util.Random(7)
    val px = IntArray(256 * 256) { val v = rnd.nextInt(256); android.graphics.Color.argb(255, v, v, v) }
    Bitmap.createBitmap(px, 256, 256, Bitmap.Config.ARGB_8888)
}

/** Texte posé sur l'image (coordonnées normalisées de l'image pivotée). */
data class TextItem(val text: String, val pos: Offset, val color: Color, val size: Float)

private fun Color.toArgb() = android.graphics.Color.argb((alpha * 255).toInt(), (red * 255).toInt(), (green * 255).toInt(), (blue * 255).toInt())

private fun textPaint(color: Color, sizePx: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    this.color = color.toArgb(); textSize = sizePx; textAlign = Paint.Align.CENTER
    typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
    setShadowLayer(sizePx * 0.08f, 0f, sizePx * 0.04f, android.graphics.Color.argb(150, 0, 0, 0))
}

private fun decode(ctx: Context, m: Media, maxSide: Int): Bitmap =
    ImageDecoder.decodeBitmap(ImageDecoder.createSource(ctx.contentResolver, m.uri)) { d, info, _ ->
        d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        val s = max(info.size.width, info.size.height)
        if (s > maxSide) {
            val f = maxSide.toFloat() / s
            d.setTargetSize((info.size.width * f).toInt().coerceAtLeast(1), (info.size.height * f).toInt().coerceAtLeast(1))
        }
    }

private fun rotateFlip(src: Bitmap, rot: Int, flip: Boolean, angle: Float = 0f): Bitmap {
    if (rot == 0 && !flip && angle == 0f) return src
    val mx = Matrix().apply { if (flip) postScale(-1f, 1f); postRotate(rot.toFloat()) }
    val r = Bitmap.createBitmap(src, 0, 0, src.width, src.height, mx, true)
    if (angle == 0f) return r
    // Redressement : on tourne puis on garde le plus grand rectangle (même format) sans coins vides.
    val a = Math.toRadians(abs(angle).toDouble())
    val w = r.width.toDouble(); val h = r.height.toDouble()
    val cos = kotlin.math.cos(a); val sin = kotlin.math.sin(a)
    val s = min(w / (w * cos + h * sin), h / (w * sin + h * cos))
    val big = Bitmap.createBitmap(r, 0, 0, r.width, r.height, Matrix().apply { postRotate(angle) }, true)
    val cw = (w * s).toInt().coerceIn(1, big.width); val ch = (h * s).toInt().coerceIn(1, big.height)
    return Bitmap.createBitmap(big, (big.width - cw) / 2, (big.height - ch) / 2, cw, ch)
}

/** Trait de dessin, en coordonnées normalisées de l'image pivotée (avant recadrage). */
data class PenStroke(val points: List<Offset>, val color: Color, val width: Float, val eraser: Boolean = false)

private fun strokePath(points: List<Offset>, map: (Offset) -> Offset): androidx.compose.ui.graphics.Path =
    androidx.compose.ui.graphics.Path().apply {
        points.firstOrNull()?.let { val p = map(it); moveTo(p.x, p.y) }
        if (points.size == 1) { val p = map(points[0]); lineTo(p.x + 0.1f, p.y) }
        points.drop(1).forEach { val p = map(it); lineTo(p.x, p.y) }
    }

private fun crop(src: Bitmap, r: Rect): Bitmap {
    if (r.left <= 0f && r.top <= 0f && r.right >= 1f && r.bottom >= 1f) return src
    val x = (r.left * src.width).toInt().coerceIn(0, src.width - 1)
    val y = (r.top * src.height).toInt().coerceIn(0, src.height - 1)
    val w = (r.width * src.width).toInt().coerceIn(1, src.width - x)
    val h = (r.height * src.height).toInt().coerceIn(1, src.height - y)
    return Bitmap.createBitmap(src, x, y, w, h)
}

private fun render(ctx: Context, m: Media, rot: Int, flip: Boolean, angle: Float, rect: Rect, adj: Adjust, strokes: List<PenStroke>, texts: List<TextItem>, pro: Pro = Pro()): Bitmap {
    var base = crop(rotateFlip(decode(ctx, m, 4096), rot, flip, angle), rect)
    if (adj.blur > 0f) {
        // Flou : réduction puis agrandissement filtré
        val f = 1f + adj.blur * 24f
        val small = Bitmap.createScaledBitmap(base, (base.width / f).toInt().coerceAtLeast(1), (base.height / f).toInt().coerceAtLeast(1), true)
        base = Bitmap.createScaledBitmap(small, base.width, base.height, true)
    }
    val out = Bitmap.createBitmap(base.width, base.height, Bitmap.Config.ARGB_8888)
    val c = Canvas(out)
    c.drawBitmap(base, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG).apply { colorFilter = ColorMatrixColorFilter(colorMatrix(adj)) })
    applyPro(out, pro)
    if (adj.vignette > 0f) {
        val r = max(out.width, out.height) * 0.75f
        c.drawRect(0f, 0f, out.width.toFloat(), out.height.toFloat(), Paint().apply {
            shader = android.graphics.RadialGradient(
                out.width / 2f, out.height / 2f, r,
                intArrayOf(android.graphics.Color.TRANSPARENT, android.graphics.Color.argb((adj.vignette * 230).toInt(), 0, 0, 0)),
                floatArrayOf(0.45f, 1f), android.graphics.Shader.TileMode.CLAMP,
            )
        })
    }
    if (adj.grain > 0f) c.drawRect(0f, 0f, out.width.toFloat(), out.height.toFloat(), Paint().apply {
        shader = android.graphics.BitmapShader(Noise, android.graphics.Shader.TileMode.REPEAT, android.graphics.Shader.TileMode.REPEAT)
        alpha = (adj.grain * 70).toInt()
        xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.OVERLAY)
    })
    // Dessin sur un calque à part (la gomme n'efface que le dessin), puis textes
    val unit = out.width / rect.width
    val layer = Bitmap.createBitmap(out.width, out.height, Bitmap.Config.ARGB_8888)
    val lc = Canvas(layer)
    strokes.forEach { st ->
        val path = android.graphics.Path()
        st.points.forEachIndexed { i, p ->
            val x = (p.x - rect.left) / rect.width * out.width
            val y = (p.y - rect.top) / rect.height * out.height
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        if (st.points.size == 1) path.lineTo((st.points[0].x - rect.left) / rect.width * out.width + 0.1f, (st.points[0].y - rect.top) / rect.height * out.height)
        lc.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
            color = st.color.toArgb()
            strokeWidth = st.width * unit
            if (st.eraser) xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.CLEAR)
        })
    }
    texts.forEach { t ->
        val x = (t.pos.x - rect.left) / rect.width * out.width
        val y = (t.pos.y - rect.top) / rect.height * out.height
        val pnt = textPaint(t.color, t.size * unit)
        lc.drawText(t.text, x, y - (pnt.descent() + pnt.ascent()) / 2, pnt)
    }
    c.drawBitmap(layer, 0f, 0f, null)
    return out
}

private fun Bitmap.compressTo(m: Media, out: java.io.OutputStream) {
    val png = m.mime == "image/png"
    compress(if (png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, 95, out)
}

/** Enregistre une nouvelle image à côté de l'original. */
private fun saveCopy(ctx: Context, m: Media, bmp: Bitmap): Boolean = runCatching {
    val png = m.mime == "image/png"
    val path = if (m.relativePath.startsWith("DCIM/") || m.relativePath.startsWith("Pictures/")) m.relativePath else "Pictures/Modifiées/"
    val values = ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, m.name.substringBeforeLast('.') + "_modif." + if (png) "png" else "jpg")
        put(MediaStore.MediaColumns.MIME_TYPE, if (png) "image/png" else "image/jpeg")
        put(MediaStore.MediaColumns.RELATIVE_PATH, path)
        put(MediaStore.MediaColumns.IS_PENDING, 1)
    }
    val r = ctx.contentResolver
    val uri = r.insert(MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values)!!
    r.openOutputStream(uri)!!.use { bmp.compressTo(m, it) }
    r.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
    true
}.getOrDefault(false)

/** Écrase l'original (après autorisation d'écriture accordée par Android). */
fun overwriteOriginal(ctx: Context, m: Media, bmp: Bitmap): Boolean = runCatching {
    val r = ctx.contentResolver
    r.openOutputStream(m.uri, "wt")!!.use { bmp.compressTo(m, it) }
    r.update(m.uri, ContentValues().apply {
        put(MediaStore.MediaColumns.ORIENTATION, 0)
        put(MediaStore.MediaColumns.WIDTH, bmp.width)
        put(MediaStore.MediaColumns.HEIGHT, bmp.height)
    }, null, null)
    true
}.getOrDefault(false)

// ---------------- Écran ----------------

private enum class Tool(val label: String, val h: Int, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    CROP("Recadrer", 150, Icons.Filled.Crop), DRAW("Dessiner", 170, Icons.Filled.Brush),
    ADJUST("Ajuster", 120, Icons.Filled.Tune), LIGHT("Lumière", 220, Icons.Filled.WbSunny),
    COLOR("Couleur", 230, Icons.Filled.Palette), FILTER("Filtres", 150, Icons.Filled.AutoAwesome),
}
private enum class LightParam(val label: String) { HIGHLIGHTS("Hautes lumières"), SHADOWS("Ombres"), WHITES("Blancs"), BLACKS("Noirs"), SHARPEN("Netteté"), CURVE("Courbe") }
private data class Snap(
    val rot: Int, val flip: Boolean, val angle: Float, val rect: Rect, val ratio: Float, val adj: Adjust, val pro: Pro,
    val strokes: List<PenStroke>, val texts: List<TextItem>,
)
private val Palette = listOf(Color.White, Color.Black, Color(0xFFFF4D4D), Color(0xFFFFC83D), Color(0xFF3DDC84), Color(0xFF4DA3FF), Color(0xFFB07CFF), Color(0xFFFF6FB5))
private enum class Param(val label: String, val bipolar: Boolean = true) {
    EXPOSURE("Exposition"), BRIGHT("Luminosité"), CONTRAST("Contraste"), SAT("Saturation"),
    WARM("Chaleur"), TINT("Teinte"), HUE("Couleurs"), FADE("Délavé", false),
    BLUR("Flou", false), GRAIN("Grain", false), VIGNETTE("Vignette", false),
}
private enum class Brush(val label: String) { PEN("Stylo"), MARKER("Surligneur"), ERASER("Gomme"), TEXT("Texte") }

private fun Adjust.get(p: Param): Float = when (p) {
    Param.EXPOSURE -> exposure; Param.BRIGHT -> brightness; Param.CONTRAST -> contrast; Param.SAT -> saturation
    Param.WARM -> warmth; Param.TINT -> tint; Param.HUE -> hue; Param.FADE -> fade
    Param.BLUR -> blur; Param.GRAIN -> grain; Param.VIGNETTE -> vignette
}
private fun Adjust.set(p: Param, v: Float): Adjust = when (p) {
    Param.EXPOSURE -> copy(exposure = v); Param.BRIGHT -> copy(brightness = v); Param.CONTRAST -> copy(contrast = v); Param.SAT -> copy(saturation = v)
    Param.WARM -> copy(warmth = v); Param.TINT -> copy(tint = v); Param.HUE -> copy(hue = v); Param.FADE -> copy(fade = v)
    Param.BLUR -> copy(blur = v); Param.GRAIN -> copy(grain = v); Param.VIGNETTE -> copy(vignette = v)
}
private val Ratios = listOf("Libre" to 0f, "1:1" to 1f, "4:3" to 4f / 3f, "3:4" to 3f / 4f, "16:9" to 16f / 9f)
private val FullRect = Rect(0f, 0f, 1f, 1f)

@Composable
fun EditorScreen(vm: GalleryViewModel, mediaId: Long) {
    val ctx = LocalContext.current
    val m = remember(mediaId) { vm.all.value.firstOrNull { it.id == mediaId } }
    if (m == null) { LaunchedEffect(Unit) { vm.pop() }; return }
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(m.id) { preview = withContext(Dispatchers.IO) { runCatching { decode(ctx, m, 1600) }.getOrNull() } }

    var rot by remember { mutableIntStateOf(0) }
    var angle by remember { mutableFloatStateOf(0f) }
    val strokes = remember { androidx.compose.runtime.mutableStateListOf<PenStroke>() }
    var penColor by remember { mutableStateOf(Color(0xFFFF4D4D)) }
    var penSize by remember { mutableFloatStateOf(0.012f) }
    val texts = remember { androidx.compose.runtime.mutableStateListOf<TextItem>() }
    var brush by remember { mutableStateOf(Brush.PEN) }
    var picking by remember { mutableStateOf(false) }
    var showPicker by remember { mutableStateOf(false) }
    var textAt by remember { mutableStateOf<Offset?>(null) }
    val recent = remember { androidx.compose.runtime.mutableStateListOf<Color>() }
    var flip by remember { mutableStateOf(false) }
    var rect by remember { mutableStateOf(FullRect) }
    var ratio by remember { mutableFloatStateOf(0f) }
    var adj by remember { mutableStateOf(Adjust()) }
    var pro by remember { mutableStateOf(Pro()) }
    var lightParam by remember { mutableStateOf(LightParam.HIGHLIGHTS) }
    var curveCh by remember { mutableIntStateOf(0) }
    var band by remember { mutableIntStateOf(0) }
    var showOriginal by remember { mutableStateOf(false) }
    var showHisto by remember { mutableStateOf(true) }
    var tool by remember { mutableStateOf(Tool.ADJUST) }
    var param by remember { mutableStateOf(Param.BRIGHT) }
    var saving by remember { mutableStateOf(false) }
    var askSave by remember { mutableStateOf(false) }
    var askQuit by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val changed = rot != 0 || flip || angle != 0f || rect != FullRect || adj != Adjust() || strokes.isNotEmpty() || texts.isNotEmpty() || !pro.isDefault

    BackHandler { if (changed) askQuit = true else vm.pop() }

    val rotated = remember(preview, rot, flip, angle) { preview?.let { rotateFlip(it, rot, flip, angle) } }
    val cropped = remember(rotated, rect) { rotated?.let { crop(it, rect) } }
    val filter = remember(adj) { ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix(colorMatrix(adj))) }
    // Aperçu calculé (matrice + réglages pro) et histogramme, en arrière-plan
    var processed by remember { mutableStateOf<Bitmap?>(null) }
    var histo by remember { mutableStateOf<FloatArray?>(null) }
    LaunchedEffect(cropped, adj, pro) {
        val src = cropped ?: return@LaunchedEffect
        kotlinx.coroutines.delay(40)
        val res = withContext(Dispatchers.Default) {
            val sc = min(1f, 1100f / max(src.width, src.height))
            val small = if (sc < 1f) Bitmap.createScaledBitmap(src, (src.width * sc).toInt().coerceAtLeast(1), (src.height * sc).toInt().coerceAtLeast(1), true) else src
            val b = Bitmap.createBitmap(small.width, small.height, Bitmap.Config.ARGB_8888)
            Canvas(b).drawBitmap(small, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG).apply { colorFilter = ColorMatrixColorFilter(colorMatrix(adj)) })
            applyPro(b, pro)
            b to histogram(b)
        }
        processed = if (pro.isDefault) null else res.first
        histo = res.second
    }
    // Historique annuler / rétablir
    val snap = Snap(rot, flip, angle, rect, ratio, adj, pro, strokes.toList(), texts.toList())
    val history = remember { androidx.compose.runtime.mutableStateListOf(snap) }
    var hIndex by remember { mutableIntStateOf(0) }
    LaunchedEffect(snap) {
        kotlinx.coroutines.delay(350)
        if (snap != history.getOrNull(hIndex)) {
            while (history.size > hIndex + 1) history.removeAt(history.lastIndex)
            history.add(snap); hIndex = history.lastIndex
            if (history.size > 60) { history.removeAt(0); hIndex-- }
        }
    }
    fun restore(sn: Snap) {
        rot = sn.rot; flip = sn.flip; angle = sn.angle; rect = sn.rect; ratio = sn.ratio; adj = sn.adj; pro = sn.pro
        strokes.clear(); strokes.addAll(sn.strokes); texts.clear(); texts.addAll(sn.texts)
    }

    fun setRatio(r: Float) {
        ratio = r
        val src = rotated ?: return
        if (r == 0f) { rect = FullRect; return }
        val imgRatio = src.width.toFloat() / src.height
        rect = if (r > imgRatio) { val h = imgRatio / r; Rect(0f, (1 - h) / 2, 1f, (1 + h) / 2) }
        else { val w = r / imgRatio; Rect((1 - w) / 2, 0f, (1 + w) / 2, 1f) }
    }

    Column(Modifier.fillMaxSize().background(Color(0xFF0B0910)).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton({ if (changed) askQuit = true else vm.pop() }) { Icon(Icons.Filled.Close, "Fermer", tint = Color.White) }
            Spacer(Modifier.weight(1f))
            val dim = Color.White.copy(alpha = 0.3f)
            IconButton({ hIndex--; restore(history[hIndex]) }, enabled = hIndex > 0) { Icon(Icons.AutoMirrored.Filled.Undo, "Annuler", tint = if (hIndex > 0) Color.White else dim) }
            IconButton({ hIndex++; restore(history[hIndex]) }, enabled = hIndex < history.lastIndex) { Icon(Icons.AutoMirrored.Filled.Redo, "Rétablir", tint = if (hIndex < history.lastIndex) Color.White else dim) }
            Box(
                Modifier.size(44.dp).clip(CircleShape).pointerInput(Unit) {
                    detectTapGestures(onPress = { showOriginal = true; tryAwaitRelease(); showOriginal = false })
                },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.Compare, "Maintenir pour voir l'original", tint = if (showOriginal) MaterialTheme.colorScheme.primary else Color.White) }
            IconButton({ showHisto = !showHisto }) { Icon(Icons.Filled.BarChart, "Histogramme", tint = if (showHisto) MaterialTheme.colorScheme.primary else Color.White) }
            IconButton({ rot = 0; flip = false; angle = 0f; rect = FullRect; ratio = 0f; adj = Adjust(); pro = Pro(); strokes.clear(); texts.clear() }, enabled = changed) {
                Icon(Icons.Filled.RestartAlt, "Réinitialiser", tint = if (changed) Color.White else Color.White.copy(alpha = 0.3f))
            }
            IconButton({ askSave = true }, enabled = changed && !saving) {
                Icon(Icons.Filled.Check, "Enregistrer", tint = if (changed) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.3f))
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
            when {
                preview == null || saving -> CircularProgressIndicator()
                showOriginal -> {
                    val o = remember(preview) { preview!!.asImageBitmap() }
                    Box {
                        Image(o, null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                        Text("Original", color = Color.White, fontSize = fixedSp(12f), modifier = Modifier.align(Alignment.TopCenter).background(Color(0xCC000000), CircleShape).padding(horizontal = 12.dp, vertical = 4.dp))
                    }
                }
                tool == Tool.CROP && rotated != null -> CropView(rotated, rect, ratio, filter) { rect = it }
                cropped != null -> {
                    val img = remember(cropped) { cropped.asImageBitmap() }
                    val vig = adj.vignette
                    val drawing = tool == Tool.DRAW
                    var live by remember { mutableStateOf<List<Offset>>(emptyList()) }
                    var dragText by remember { mutableIntStateOf(-1) }
                    val grain = adj.grain
                    val noise = remember { Noise.asImageBitmap() }
                    Box(Modifier.aspectRatio(cropped.width.toFloat() / cropped.height)) {
                    val shown = processed
                    val shownImg = remember(shown) { shown?.asImageBitmap() }
                    Image(
                        shownImg ?: img, null, contentScale = ContentScale.Fit, colorFilter = if (shownImg != null) null else filter,
                        modifier = Modifier.fillMaxSize()
                            .then(if (adj.blur > 0f && android.os.Build.VERSION.SDK_INT >= 31) Modifier.blur((adj.blur * 24).dp) else Modifier)
                            .drawWithContent {
                            drawContent()
                            if (grain > 0f) drawRect(
                                androidx.compose.ui.graphics.ShaderBrush(androidx.compose.ui.graphics.ImageShader(noise, androidx.compose.ui.graphics.TileMode.Repeated, androidx.compose.ui.graphics.TileMode.Repeated)),
                                alpha = grain * 0.28f, blendMode = androidx.compose.ui.graphics.BlendMode.Overlay,
                            )
                            if (vig > 0f) drawRect(
                                androidx.compose.ui.graphics.Brush.radialGradient(
                                    0.45f to Color.Transparent, 1f to Color.Black.copy(alpha = vig * 0.9f),
                                    center = center, radius = max(size.width, size.height) * 0.75f,
                                ),
                            )
                        },
                    )
                    val strokeColor = when (brush) { Brush.MARKER -> penColor.copy(alpha = 0.4f); else -> penColor }
                    val strokeWidth = when (brush) { Brush.MARKER -> penSize * 2.5f; Brush.ERASER -> penSize * 2f; else -> penSize }
                    ComposeCanvas(
                        Modifier.fillMaxSize()
                            .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
                            .then(
                                when {
                                    picking -> Modifier.pointerInput(cropped) {
                                        detectTapGestures { p ->
                                            val x = (p.x / size.width * cropped.width).toInt().coerceIn(0, cropped.width - 1)
                                            val y = (p.y / size.height * cropped.height).toInt().coerceIn(0, cropped.height - 1)
                                            penColor = Color(cropped.getPixel(x, y))
                                            if (penColor !in recent) recent.add(0, penColor)
                                            picking = false
                                        }
                                    }
                                    drawing && brush == Brush.TEXT -> Modifier
                                        .pointerInput(rect) {
                                            fun toImg(p: Offset) = Offset(rect.left + p.x / size.width * rect.width, rect.top + p.y / size.height * rect.height)
                                            detectTapGestures { textAt = toImg(it) }
                                        }
                                        .pointerInput(rect, texts.size) {
                                            fun toImg(p: Offset) = Offset(rect.left + p.x / size.width * rect.width, rect.top + p.y / size.height * rect.height)
                                            detectDragGestures(
                                                onDragStart = { p ->
                                                    val q = toImg(p)
                                                    dragText = texts.indices.minByOrNull { (texts[it].pos - q).getDistance() }
                                                        ?.takeIf { (texts[it].pos - q).getDistance() < 0.15f } ?: -1
                                                },
                                                onDragEnd = { dragText = -1 },
                                            ) { ch, d ->
                                                ch.consume()
                                                val i = dragText
                                                if (i in texts.indices) texts[i] = texts[i].copy(pos = texts[i].pos + Offset(d.x / size.width * rect.width, d.y / size.height * rect.height))
                                            }
                                        }
                                    drawing -> Modifier.pointerInput(rect, strokeColor, strokeWidth, brush) {
                                        fun toImg(p: Offset) = Offset(rect.left + p.x / size.width * rect.width, rect.top + p.y / size.height * rect.height)
                                        detectDragGestures(
                                            onDragStart = { live = listOf(toImg(it)) },
                                            onDragEnd = { if (live.isNotEmpty()) strokes.add(PenStroke(live, strokeColor, strokeWidth, brush == Brush.ERASER)); live = emptyList() },
                                            onDragCancel = { live = emptyList() },
                                        ) { ch, _ -> ch.consume(); live = live + toImg(ch.position) }
                                    }
                                    else -> Modifier
                                },
                            ),
                    ) {
                        fun toView(p: Offset) = Offset((p.x - rect.left) / rect.width * size.width, (p.y - rect.top) / rect.height * size.height)
                        val unit = size.width / rect.width
                        (strokes + listOfNotNull(live.takeIf { it.isNotEmpty() }?.let { PenStroke(it, strokeColor, strokeWidth, brush == Brush.ERASER) })).forEach { st ->
                            drawPath(
                                strokePath(st.points, ::toView), if (st.eraser) Color.Black else st.color,
                                style = Stroke(st.width * unit, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round),
                                blendMode = if (st.eraser) androidx.compose.ui.graphics.BlendMode.Clear else androidx.compose.ui.graphics.BlendMode.SrcOver,
                            )
                        }
                        drawIntoCanvas { cv ->
                            texts.forEach { t ->
                                val v = toView(t.pos)
                                val pnt = textPaint(t.color, t.size * unit)
                                cv.nativeCanvas.drawText(t.text, v.x, v.y - (pnt.descent() + pnt.ascent()) / 2, pnt)
                            }
                        }
                    }
                    val hg = histo
                    if (showHisto && hg != null) ComposeCanvas(
                        Modifier.align(Alignment.TopStart).padding(6.dp).size(110.dp, 46.dp).clip(RoundedCornerShape(8.dp)).background(Color(0x99000000)),
                    ) {
                        val bw = size.width / hg.size
                        hg.forEachIndexed { i, v -> drawRect(Color.White.copy(alpha = 0.75f), Offset(i * bw, size.height * (1 - v)), Size(bw, size.height * v)) }
                    }
                    if (picking) Text(
                        "Touche l'image pour prendre la couleur", color = Color.White, fontSize = fixedSp(12f),
                        modifier = Modifier.align(Alignment.TopCenter).padding(8.dp).background(Color(0xCC000000), CircleShape).padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                    }
                }
            }
        }

        // Outils de l'onglet courant
        androidx.compose.material3.Surface(
            color = Color(0xFF17121F),
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
        Column {
        Text(
            tool.label.uppercase(), color = MaterialTheme.colorScheme.primary, fontSize = fixedSp(11f), fontWeight = FontWeight.Bold,
            letterSpacing = androidx.compose.ui.unit.TextUnit(1.4f, androidx.compose.ui.unit.TextUnitType.Sp),
            modifier = Modifier.padding(start = 20.dp, top = 12.dp, bottom = 4.dp),
        )
        Box(Modifier.fillMaxWidth().height(tool.h.dp), contentAlignment = Alignment.Center) {
            when (tool) {
                Tool.CROP -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        IconButton({ rot = (rot + 270) % 360; rect = FullRect; ratio = 0f; strokes.clear() }) { Icon(Icons.AutoMirrored.Filled.RotateLeft, "Pivoter à gauche", tint = Color.White) }
                        IconButton({ rot = (rot + 90) % 360; rect = FullRect; ratio = 0f; strokes.clear() }) { Icon(Icons.AutoMirrored.Filled.RotateRight, "Pivoter à droite", tint = Color.White) }
                        IconButton({ flip = !flip; rect = FullRect; ratio = 0f; strokes.clear() }) { Icon(Icons.Filled.Flip, "Miroir", tint = Color.White) }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(horizontal = 16.dp)) {
                        items(Ratios) { (label, r) -> FilterChip(ratio == r, { setRatio(r) }, { Text(label, fontSize = fixedSp(13f)) }) }
                    }
                    Box(Modifier.padding(horizontal = 16.dp)) {
                        LabeledSlider("Redresser", "${angle.toInt()}°", angle, -45f..45f, onReset = { angle = 0f }) { angle = (it * 2).toInt() / 2f; strokes.clear() }
                    }
                }
                Tool.DRAW -> Column(Modifier.padding(horizontal = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(Brush.entries.toList()) { b -> FilterChip(brush == b, { brush = b }, { Text(b.label, fontSize = fixedSp(13f)) }) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        // Couleur actuelle : ouvre le nuancier complet
                        Box(
                            Modifier.size(34.dp).clip(CircleShape)
                                .background(androidx.compose.ui.graphics.Brush.sweepGradient(listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)))
                                .clickable { showPicker = true }.padding(5.dp).clip(CircleShape).background(penColor),
                        )
                        IconButton({ picking = !picking }) { Icon(Icons.Filled.Colorize, "Pipette", tint = if (picking) MaterialTheme.colorScheme.primary else Color.White) }
                        LazyRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items((recent + Palette).distinct().take(16)) { c ->
                                Box(
                                    Modifier.size(if (penColor == c) 28.dp else 22.dp).clip(CircleShape).background(c)
                                        .border(2.dp, if (penColor == c) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.4f), CircleShape)
                                        .clickable { penColor = c },
                                )
                            }
                        }
                        IconButton({ if (texts.isNotEmpty() && brush == Brush.TEXT) texts.removeAt(texts.lastIndex) else strokes.removeLastOrNull() }) {
                            Icon(Icons.AutoMirrored.Filled.Undo, "Annuler", tint = Color.White)
                        }
                        IconButton({ strokes.clear(); texts.clear() }) { Icon(Icons.Filled.Delete, "Tout effacer", tint = Color.White) }
                    }
                    LabeledSlider(if (brush == Brush.TEXT) "Taille du texte" else "Épaisseur", "${(penSize * 1000).toInt()}", penSize, 0.003f..0.05f) { penSize = it }
                    if (brush == Brush.TEXT) Text("Touche l'image pour ajouter un texte · glisse un texte pour le déplacer", color = Color.White.copy(alpha = 0.6f), fontSize = fixedSp(11f))
                }
                Tool.ADJUST -> Column(Modifier.padding(horizontal = 16.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(Param.entries.toList()) { p ->
                            val on = adj.get(p) != 0f
                            FilterChip(param == p, { param = p }, { Text(if (on) "${p.label} •" else p.label, fontSize = fixedSp(13f)) })
                        }
                    }
                    val v = adj.get(param)
                    Spacer(Modifier.height(10.dp))
                    LabeledSlider(param.label, signed(v), v, if (param.bipolar) -1f..1f else 0f..1f, onReset = { adj = adj.set(param, 0f) }) { adj = adj.set(param, it) }
                }
                Tool.LIGHT -> Column(Modifier.padding(horizontal = 16.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(LightParam.entries.toList()) { lp -> FilterChip(lightParam == lp, { lightParam = lp }, { Text(lp.label, fontSize = fixedSp(13f)) }) }
                    }
                    if (lightParam == LightParam.CURVE) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("RVB" to Color.White, "R" to Color(0xFFFF5A5A), "V" to Color(0xFF4CD964), "B" to Color(0xFF4DA3FF)).forEachIndexed { i, (l, col) ->
                                Text(
                                    l, color = if (curveCh == i) Color.Black else col, fontSize = fixedSp(12f), fontWeight = FontWeight.Bold,
                                    modifier = Modifier.clip(CircleShape).background(if (curveCh == i) col else Color.White.copy(alpha = 0.08f)).clickable { curveCh = i }.padding(horizontal = 12.dp, vertical = 5.dp),
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            TextButton({ pro = pro.copy(curves = pro.curves.toMutableList().also { it[curveCh] = listOf(0.25f, 0.5f, 0.75f) }) }) { Text("Réinit.", fontSize = fixedSp(12f)) }
                        }
                        CurveEditor(pro.curves[curveCh], listOf(Color.White, Color(0xFFFF5A5A), Color(0xFF4CD964), Color(0xFF4DA3FF))[curveCh]) { ys ->
                            pro = pro.copy(curves = pro.curves.toMutableList().also { it[curveCh] = ys })
                        }
                    } else {
                        val v = when (lightParam) { LightParam.HIGHLIGHTS -> pro.highlights; LightParam.SHADOWS -> pro.shadows; LightParam.WHITES -> pro.whites; LightParam.BLACKS -> pro.blacks; else -> pro.sharpen }
                        fun setL(n: Float) {
                            pro = when (lightParam) {
                                LightParam.HIGHLIGHTS -> pro.copy(highlights = n); LightParam.SHADOWS -> pro.copy(shadows = n)
                                LightParam.WHITES -> pro.copy(whites = n); LightParam.BLACKS -> pro.copy(blacks = n); else -> pro.copy(sharpen = n)
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        LabeledSlider(lightParam.label, signed(v), v, if (lightParam == LightParam.SHARPEN) 0f..1f else -1f..1f, onReset = { setL(0f) }) { setL(it) }
                    }
                }
                Tool.COLOR -> Column(Modifier.padding(horizontal = 16.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        HslBands.forEachIndexed { i, (_, hueDeg) ->
                            val col = Color(android.graphics.Color.HSVToColor(floatArrayOf(hueDeg, 0.85f, 1f)))
                            val modified = (0..2).any { pro.hsl[i * 3 + it] != 0f }
                            Box(
                                Modifier.weight(1f).aspectRatio(1f).clip(CircleShape).background(col)
                                    .border(if (band == i) 3.dp else if (modified) 1.5.dp else 0.dp, if (band == i) Color.White else Color.White.copy(alpha = 0.6f), CircleShape)
                                    .clickable { band = i },
                            )
                        }
                    }
                    Text(HslBands[band].first, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = fixedSp(13f), modifier = Modifier.padding(top = 4.dp))
                    listOf("Teinte", "Saturation", "Luminance").forEachIndexed { j, label ->
                        val hv = pro.hsl[band * 3 + j]
                        fun setH(n: Float) { pro = pro.copy(hsl = pro.hsl.toMutableList().also { it[band * 3 + j] = n }) }
                        LabeledSlider(label, signed(hv), hv, -1f..1f, compact = true, onReset = { setH(0f) }) { setH(it) }
                    }
                }
                Tool.FILTER -> Column {
                    val thumb = remember(cropped) { cropped?.let { Bitmap.createScaledBitmap(it, 120, (120f * it.height / it.width).toInt().coerceAtLeast(1), true).asImageBitmap() } }
                    if (adj.filter != PhotoFilter.NONE) Box(Modifier.padding(horizontal = 16.dp)) {
                        LabeledSlider("Intensité · ${adj.filter.label}", "${(adj.strength * 100).toInt()} %", adj.strength, 0f..1f, compact = true, onReset = { adj = adj.copy(strength = 1f) }) { adj = adj.copy(strength = it) }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(horizontal = 16.dp)) {
                        items(PhotoFilter.entries.toList()) { f ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { adj = adj.copy(filter = f, strength = 1f) }) {
                                Box(
                                    Modifier.size(62.dp).clip(RoundedCornerShape(12.dp))
                                        .border(2.dp, if (adj.filter == f) MaterialTheme.colorScheme.primary else Color.Transparent, RoundedCornerShape(12.dp)),
                                ) {
                                    if (thumb != null) Image(
                                        thumb, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
                                        colorFilter = ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix(colorMatrix(Adjust(filter = f)))),
                                    )
                                }
                                Text(f.label, color = Color.White, fontSize = fixedSp(12f), maxLines = 1, modifier = Modifier.padding(top = 4.dp))
                            }
                        }
                    }
                }
            }
        }

        androidx.compose.material3.HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp)) {
            Tool.entries.forEach { t ->
                val on = tool == t
                val col = if (on) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.6f)
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable { tool = t }.padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier.size(width = 44.dp, height = 28.dp).clip(CircleShape)
                            .background(if (on) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else Color.Transparent),
                        contentAlignment = Alignment.Center,
                    ) { Icon(t.icon, null, tint = col, modifier = Modifier.size(20.dp)) }
                    Text(t.label, color = col, fontSize = fixedSp(11f), fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, maxLines = 1, modifier = Modifier.padding(top = 2.dp))
                }
            }
        }
        }
        }
    }

    fun save(replace: Boolean) {
        askSave = false
        saving = true
        scope.launch {
            val bmp = withContext(Dispatchers.Default) { runCatching { render(ctx, m, rot, flip, angle, rect, adj, strokes.toList(), texts.toList(), pro) }.getOrNull() }
            if (bmp == null) { saving = false; vm.toast("Échec de l'enregistrement"); return@launch }
            if (replace) {
                vm.overwrite(m, bmp)
                vm.pop()
            } else {
                val ok = withContext(Dispatchers.IO) { saveCopy(ctx, m, bmp) }
                vm.toast(if (ok) "Copie enregistrée" else "Échec de l'enregistrement")
                vm.pop()
            }
        }
    }

    if (showPicker) ColorPickerDialog(penColor, onDismiss = { showPicker = false }, onEyedropper = { showPicker = false; picking = true }) { c ->
        penColor = c; if (c !in recent) recent.add(0, c); showPicker = false
    }
    textAt?.let { at ->
        var txt by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { textAt = null },
            title = { Text("Ajouter un texte") },
            text = { androidx.compose.material3.OutlinedTextField(txt, { txt = it }, singleLine = false, placeholder = { Text("Ton texte") }) },
            confirmButton = { TextButton({ if (txt.isNotBlank()) texts.add(TextItem(txt, at, penColor, penSize * 5f)); textAt = null }) { Text("Ajouter") } },
            dismissButton = { TextButton({ textAt = null }) { Text("Annuler") } },
        )
    }
    if (askSave) AlertDialog(
        onDismissRequest = { askSave = false },
        title = { Text("Enregistrer") },
        text = { Text("Garder l'original et enregistrer une copie, ou remplacer l'original ?") },
        confirmButton = { TextButton({ save(false) }) { Text("Copie") } },
        dismissButton = { TextButton({ save(true) }) { Text("Remplacer") } },
    )
    if (askQuit) AlertDialog(
        onDismissRequest = { askQuit = false },
        title = { Text("Abandonner les modifications ?") },
        confirmButton = { TextButton({ askQuit = false; vm.pop() }) { Text("Abandonner") } },
        dismissButton = { TextButton({ askQuit = false }) { Text("Continuer") } },
    )
}

/** Image entière avec un cadre de recadrage : coins pour redimensionner, intérieur pour déplacer. */
@Composable
private fun CropView(bmp: Bitmap, rect: Rect, ratio: Float, filter: ColorFilter, onChange: (Rect) -> Unit) {
    val image = remember(bmp) { bmp.asImageBitmap() }
    val touch = with(LocalDensity.current) { 36.dp.toPx() }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val cw = constraints.maxWidth.toFloat()
        val ch = constraints.maxHeight.toFloat()
        val scale = min(cw / bmp.width, ch / bmp.height)
        val iw = bmp.width * scale
        val ih = bmp.height * scale
        val ox = (cw - iw) / 2
        val oy = (ch - ih) / 2
        var cur by remember(bmp) { mutableStateOf(rect) }
        LaunchedEffect(rect) { cur = rect }
        Image(image, null, colorFilter = filter, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
        ComposeCanvas(
            Modifier.fillMaxSize().pointerInput(bmp, ratio) {
                var mode = -1 // 0..3 coins (TL, TR, BL, BR), 4 = déplacer
                detectDragGestures(
                    onDragStart = { p ->
                        val r = cur
                        val corners = listOf(Offset(r.left, r.top), Offset(r.right, r.top), Offset(r.left, r.bottom), Offset(r.right, r.bottom))
                            .map { Offset(ox + it.x * iw, oy + it.y * ih) }
                        val i = corners.indexOfFirst { (it - p).getDistance() < touch * 1.4f }
                        mode = if (i >= 0) i else 4
                    },
                    onDragEnd = { onChange(cur) },
                ) { ch2, d ->
                    ch2.consume()
                    val dx = d.x / iw
                    val dy = d.y / ih
                    val r = cur
                    val minS = 0.08f
                    cur = when (mode) {
                        4 -> {
                            val nx = (r.left + dx).coerceIn(0f, 1f - r.width)
                            val ny = (r.top + dy).coerceIn(0f, 1f - r.height)
                            Rect(nx, ny, nx + r.width, ny + r.height)
                        }
                        else -> {
                            var l = r.left; var t = r.top; var rr = r.right; var b = r.bottom
                            when (mode) { 0 -> { l += dx; t += dy }; 1 -> { rr += dx; t += dy }; 2 -> { l += dx; b += dy }; 3 -> { rr += dx; b += dy } }
                            l = l.coerceIn(0f, rr - minS); rr = rr.coerceIn(l + minS, 1f)
                            t = t.coerceIn(0f, b - minS); b = b.coerceIn(t + minS, 1f)
                            if (ratio > 0f) {
                                // garde le ratio (en pixels) en ajustant la hauteur depuis le coin tiré
                                val wPx = (rr - l) * iw
                                val hN = (wPx / ratio) / ih
                                if (mode == 0 || mode == 1) t = (b - hN) else b = (t + hN)
                                if (t < 0f || b > 1f) return@detectDragGestures
                            }
                            Rect(l, t, rr, b)
                        }
                    }
                }
            },
        ) {
            val r = Rect(ox + cur.left * iw, oy + cur.top * ih, ox + cur.right * iw, oy + cur.bottom * ih)
            val dim = Color.Black.copy(alpha = 0.55f)
            drawRect(dim, Offset(ox, oy), Size(iw, r.top - oy))
            drawRect(dim, Offset(ox, r.bottom), Size(iw, oy + ih - r.bottom))
            drawRect(dim, Offset(ox, r.top), Size(r.left - ox, r.height))
            drawRect(dim, Offset(r.right, r.top), Size(ox + iw - r.right, r.height))
            drawRect(Color.White, r.topLeft, r.size, style = Stroke(2.dp.toPx()))
            for (i in 1..2) {
                drawLine(Color.White.copy(alpha = 0.4f), Offset(r.left + r.width * i / 3, r.top), Offset(r.left + r.width * i / 3, r.bottom))
                drawLine(Color.White.copy(alpha = 0.4f), Offset(r.left, r.top + r.height * i / 3), Offset(r.right, r.top + r.height * i / 3))
            }
            listOf(r.topLeft, Offset(r.right, r.top), Offset(r.left, r.bottom), r.bottomRight).forEach { drawCircle(Color.White, 7.dp.toPx(), it) }
        }
    }
}


/** Nuancier complet : carré saturation/luminosité, barre de teinte, code hexadécimal, pipette. */
@Composable
fun ColorPickerDialog(initial: Color, onDismiss: () -> Unit, onEyedropper: () -> Unit, onPick: (Color) -> Unit) {
    val hsv = remember { FloatArray(3).also { android.graphics.Color.colorToHSV(initial.toArgb(), it) } }
    var h by remember { mutableFloatStateOf(hsv[0]) }
    var sat by remember { mutableFloatStateOf(hsv[1]) }
    var v by remember { mutableFloatStateOf(hsv[2]) }
    var alpha by remember { mutableFloatStateOf(initial.alpha) }
    val color = Color(android.graphics.Color.HSVToColor((alpha * 255).toInt(), floatArrayOf(h, sat, v)))
    val hueColor = Color(android.graphics.Color.HSVToColor(floatArrayOf(h, 1f, 1f)))
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Couleur") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ComposeCanvas(
                    Modifier.fillMaxWidth().aspectRatio(1.4f).clip(RoundedCornerShape(14.dp))
                        .pointerInput(Unit) {
                            fun set(p: Offset) { sat = (p.x / size.width).coerceIn(0f, 1f); v = 1f - (p.y / size.height).coerceIn(0f, 1f) }
                            detectTapGestures { set(it) }
                        }
                        .pointerInput(Unit) {
                            detectDragGestures { ch, _ -> ch.consume(); sat = (ch.position.x / size.width).coerceIn(0f, 1f); v = 1f - (ch.position.y / size.height).coerceIn(0f, 1f) }
                        },
                ) {
                    drawRect(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Color.White, hueColor)))
                    drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                    val c = Offset(sat * size.width, (1 - v) * size.height)
                    drawCircle(Color.White, 11.dp.toPx(), c, style = Stroke(3.dp.toPx()))
                    drawCircle(Color.Black.copy(alpha = 0.5f), 13.dp.toPx(), c, style = Stroke(1.dp.toPx()))
                }
                // Teinte
                ComposeCanvas(
                    Modifier.fillMaxWidth().height(26.dp).clip(CircleShape)
                        .pointerInput(Unit) { detectTapGestures { h = (it.x / size.width).coerceIn(0f, 1f) * 360f } }
                        .pointerInput(Unit) { detectDragGestures { ch, _ -> ch.consume(); h = (ch.position.x / size.width).coerceIn(0f, 1f) * 360f } },
                ) {
                    drawRect(androidx.compose.ui.graphics.Brush.horizontalGradient((0..6).map { Color(android.graphics.Color.HSVToColor(floatArrayOf(it * 60f, 1f, 1f))) }))
                    drawCircle(Color.White, size.height / 2 - 2.dp.toPx(), Offset(h / 360f * size.width, size.height / 2), style = Stroke(3.dp.toPx()))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Opacité", fontSize = fixedSp(12f), modifier = Modifier.width(64.dp))
                    Slider(alpha, { alpha = it }, valueRange = 0.1f..1f, modifier = Modifier.weight(1f))
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(40.dp).clip(CircleShape).background(color).border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape))
                    Text("#%06X".format(color.toArgb() and 0xFFFFFF), fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    TextButton(onEyedropper) { Icon(Icons.Filled.Colorize, null); Text(" Pipette") }
                }
                // Nuances rapides
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0f, 0.2f, 0.4f, 0.6f, 0.8f, 1f).forEach { k ->
                        val c2 = Color(android.graphics.Color.HSVToColor(floatArrayOf(h, sat, k)))
                        Box(Modifier.weight(1f).height(22.dp).clip(RoundedCornerShape(6.dp)).background(c2).clickable { v = k })
                    }
                }
            }
        },
        confirmButton = { TextButton({ onPick(color) }) { Text("OK") } },
        dismissButton = { TextButton(onDismiss) { Text("Annuler") } },
    )
}


/** Éditeur de courbe : 3 points déplaçables verticalement, grille, diagonale de référence. */
@Composable
private fun CurveEditor(ys: List<Float>, color: Color, onChange: (List<Float>) -> Unit) {
    var cur by remember(ys) { mutableStateOf(ys) }
    var drag by remember { mutableIntStateOf(-1) }
    ComposeCanvas(
        Modifier.fillMaxWidth().height(130.dp).padding(vertical = 4.dp).clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.05f))
            .pointerInput(ys) {
                detectDragGestures(
                    onDragStart = { p -> drag = (0..2).minBy { abs((it + 1) * 0.25f * size.width - p.x) } },
                    onDragEnd = { drag = -1; onChange(cur) },
                ) { ch, _ ->
                    ch.consume()
                    val i = drag
                    if (i >= 0) cur = cur.toMutableList().also { it[i] = (1f - ch.position.y / size.height).coerceIn(0f, 1f) }
                }
            },
    ) {
        for (g in 1..3) {
            drawLine(Color.White.copy(alpha = 0.1f), Offset(size.width * g / 4, 0f), Offset(size.width * g / 4, size.height))
            drawLine(Color.White.copy(alpha = 0.1f), Offset(0f, size.height * g / 4), Offset(size.width, size.height * g / 4))
        }
        drawLine(Color.White.copy(alpha = 0.2f), Offset(0f, size.height), Offset(size.width, 0f))
        val lut = curveLut(cur)
        val path = androidx.compose.ui.graphics.Path()
        for (i in 0..255) {
            val x = i / 255f * size.width; val y = (1 - lut[i]) * size.height
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color, style = Stroke(2.5.dp.toPx()))
        cur.forEachIndexed { i, v ->
            val c = Offset((i + 1) * 0.25f * size.width, (1 - v) * size.height)
            drawCircle(color, if (drag == i) 9.dp.toPx() else 7.dp.toPx(), c)
            drawCircle(Color.Black, 3.dp.toPx(), c)
        }
    }
}


private fun signed(v: Float): String { val n = (v * 100).toInt(); return if (n > 0) "+$n" else "$n" }

/** Curseur lisible : nom à gauche, valeur à droite (toucher la valeur = remise à zéro). */
@Composable
private fun LabeledSlider(
    label: String, value: String, v: Float, range: ClosedFloatingPointRange<Float>,
    compact: Boolean = false, onReset: (() -> Unit)? = null, onChange: (Float) -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = Color.White, fontSize = fixedSp(14f), fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            Text(
                value, color = MaterialTheme.colorScheme.primary, fontSize = fixedSp(14f), fontWeight = FontWeight.Bold,
                modifier = Modifier.clip(CircleShape).then(if (onReset != null) Modifier.clickable { onReset() } else Modifier)
                    .background(Color.White.copy(alpha = 0.06f)).padding(horizontal = 10.dp, vertical = 2.dp),
            )
        }
        Slider(v, onChange, valueRange = range, modifier = Modifier.fillMaxWidth().height(if (compact) 30.dp else 40.dp))
    }
}
