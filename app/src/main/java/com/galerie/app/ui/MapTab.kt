package com.galerie.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.BitmapDrawable
import android.util.LruCache
import android.util.Size
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocationOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.galerie.app.data.Media
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.TilesOverlay

/** Carte sombre : couleurs inversées puis teintes remises à l'endroit (l'eau reste bleue). */
private val DarkTiles = android.graphics.ColorMatrixColorFilter(
    android.graphics.ColorMatrix(floatArrayOf(-1f, 0f, 0f, 0f, 255f, 0f, -1f, 0f, 0f, 255f, 0f, 0f, -1f, 0f, 255f, 0f, 0f, 0f, 1f, 0f)).apply {
        postConcat(android.graphics.ColorMatrix(colorMatrix(Adjust(hue = 1f))))
        postConcat(android.graphics.ColorMatrix(floatArrayOf(0.85f, 0f, 0f, 0f, 0f, 0f, 0.85f, 0f, 0f, 0f, 0f, 0f, 0.95f, 0f, 0f, 0f, 0f, 0f, 1f, 0f)))
    },
)

private data class Pin(val media: Media, val point: GeoPoint)

/**
 * Regroupe les photos proches (à l'écran) en vignettes avec un compteur.
 * Toucher une vignette ouvre les photos de ce lieu.
 */
private class PhotoClusters(private val ctx: Context, private val map: MapView, private val onOpen: (List<Media>) -> Unit) {
    private val scope: CoroutineScope = MainScope()
    private val thumbs = LruCache<Long, Bitmap>(200)
    private var pins: List<Pin> = emptyList()
    private var job: Job? = null
    private val density = ctx.resources.displayMetrics.density

    fun setPins(p: List<Pin>, fit: Boolean) {
        pins = p
        if (fit && p.isNotEmpty()) map.post {
            if (p.size == 1) { map.controller.setZoom(14.0); map.controller.setCenter(p[0].point) }
            else map.zoomToBoundingBox(BoundingBox.fromGeoPointsSafe(p.map { it.point }).increaseByScale(1.3f), false)
        }
        refresh()
    }

    fun refresh() {
        job?.cancel()
        job = scope.launch {
            delay(120)
            val proj = map.projection
            val cell = 72 * density
            val groups = LinkedHashMap<Long, MutableList<Pin>>()
            val pt = android.graphics.Point()
            for (p in pins) {
                proj.toPixels(p.point, pt)
                val key = (Math.floorDiv(pt.x.toLong(), cell.toLong()) shl 32) xor (Math.floorDiv(pt.y.toLong(), cell.toLong()) and 0xffffffffL)
                groups.getOrPut(key) { mutableListOf() }.add(p)
            }
            map.overlays.removeAll { it is Marker }
            groups.values.forEach { g ->
                val cover = g.maxBy { it.media.date }
                val lat = g.sumOf { it.point.latitude } / g.size
                val lon = g.sumOf { it.point.longitude } / g.size
                val mk = Marker(map).apply {
                    position = GeoPoint(lat, lon)
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                    icon = BitmapDrawable(ctx.resources, pinIcon(thumbs.get(cover.media.id), g.size))
                    setInfoWindow(null)
                    setOnMarkerClickListener { _, _ -> onOpen(g.map { it.media }.sortedByDescending { it.date }); true }
                }
                map.overlays.add(mk)
                if (thumbs.get(cover.media.id) == null) scope.launch {
                    val bmp = withContext(Dispatchers.IO) {
                        runCatching { ctx.contentResolver.loadThumbnail(cover.media.uri, Size(160, 160), null) }.getOrNull()
                    }
                    if (bmp != null) {
                        thumbs.put(cover.media.id, bmp)
                        mk.icon = BitmapDrawable(ctx.resources, pinIcon(bmp, g.size))
                        map.invalidate()
                    }
                }
            }
            map.invalidate()
        }
    }

    /** Vignette arrondie avec bord blanc, pointe et pastille du nombre de photos. */
    private fun pinIcon(thumb: Bitmap?, count: Int): Bitmap {
        val s = (58 * density).toInt(); val tip = (8 * density); val pad = 3 * density
        val bmp = Bitmap.createBitmap(s, (s + tip).toInt(), Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = android.graphics.Color.WHITE
        val box = RectF(0f, 0f, s.toFloat(), s.toFloat())
        c.drawRoundRect(box, 14 * density, 14 * density, p)
        c.drawPath(android.graphics.Path().apply { moveTo(s / 2f - tip, s - 1f); lineTo(s / 2f, s + tip); lineTo(s / 2f + tip, s - 1f); close() }, p)
        val inner = RectF(pad, pad, s - pad, s - pad)
        if (thumb != null) {
            val sh = android.graphics.BitmapShader(thumb, android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP)
            val m = android.graphics.Matrix()
            val sc = maxOf(inner.width() / thumb.width, inner.height() / thumb.height)
            m.postScale(sc, sc)
            m.postTranslate(inner.left + (inner.width() - thumb.width * sc) / 2, inner.top + (inner.height() - thumb.height * sc) / 2)
            sh.setLocalMatrix(m)
            c.drawRoundRect(inner, 11 * density, 11 * density, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = sh })
        } else {
            c.drawRoundRect(inner, 11 * density, 11 * density, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF6A3DF0.toInt() })
        }
        if (count > 1) {
            val txt = if (count > 999) "999+" else "$count"
            val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE; textSize = 11 * density; isFakeBoldText = true; textAlign = Paint.Align.CENTER }
            val w = maxOf(20 * density, tp.measureText(txt) + 10 * density)
            val badge = RectF(s - w - 2 * density, 2 * density, s - 2 * density, 20 * density)
            c.drawRoundRect(badge, 9 * density, 9 * density, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF6A3DF0.toInt() })
            c.drawText(txt, badge.centerX(), badge.centerY() - (tp.descent() + tp.ascent()) / 2, tp)
        }
        return bmp
    }

    fun dispose() { scope.cancel() }
}

@Composable
fun MapTab(vm: GalleryViewModel, outer: PaddingValues) {
    val ctx = LocalContext.current
    val all by vm.all.collectAsState()
    val geo by vm.geo.collectAsState()
    val progress by vm.geoProgress.collectAsState()
    val dark = isSystemInDarkTheme() || vm.settings.collectAsState().value.theme.let { it == ThemeMode.DARK || it == ThemeMode.AMOLED }
    LaunchedEffect(all) { vm.loadGeo() }
    val pins = remember(all, geo) {
        all.mapNotNull { m -> geo[m.id]?.let { (la, lo) -> Pin(m, GeoPoint(la, lo)) } }
    }

    val map = remember {
        Configuration.getInstance().apply {
            userAgentValue = ctx.packageName
            osmdroidBasePath = ctx.cacheDir
            osmdroidTileCache = java.io.File(ctx.cacheDir, "tiles")
        }
        MapView(ctx).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            minZoomLevel = 2.5
            maxZoomLevel = 19.0
            isTilesScaledToDpi = true
            controller.setZoom(3.0)
        }
    }
    val clusters = remember { PhotoClusters(ctx, map) { list -> vm.push(Screen.Collection(Source.Ids(list.map { it.id }), "${list.size} photos ici")) } }
    var fitted = remember { booleanArrayOf(false) }

    LaunchedEffect(dark) { map.overlayManager.tilesOverlay.setColorFilter(if (dark) DarkTiles else null) }
    LaunchedEffect(pins) {
        clusters.setPins(pins, fit = !fitted[0] && pins.isNotEmpty())
        if (pins.isNotEmpty()) fitted[0] = true
    }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val listener = object : MapListener {
            override fun onScroll(event: ScrollEvent?): Boolean { clusters.refresh(); return false }
            override fun onZoom(event: ZoomEvent?): Boolean { clusters.refresh(); return false }
        }
        map.addMapListener(listener)
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME) map.onResume()
            if (e == Lifecycle.Event.ON_PAUSE) map.onPause()
        }
        owner.lifecycle.addObserver(obs)
        map.onResume()
        onDispose {
            owner.lifecycle.removeObserver(obs)
            map.removeMapListener(listener)
            map.onPause()
            clusters.dispose()
            map.onDetach()
        }
    }

    Box(Modifier.fillMaxSize()) {
        AndroidView(factory = { map }, modifier = Modifier.fillMaxSize().padding(bottom = outer.calculateBottomPadding() - 8.dp))
        Column(
            Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 8.dp)
                .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.92f), CircleShape)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val p = progress
            Text(
                if (p != null) "Lecture des positions… ${p.first}/${p.second}" else "${pins.size} photos sur la carte",
                fontSize = fixedSp(13f), fontWeight = FontWeight.SemiBold,
            )
        }
        if (pins.isEmpty() && progress == null) {
            Column(
                Modifier.align(Alignment.Center).padding(32.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.95f), androidx.compose.foundation.shape.RoundedCornerShape(20.dp))
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(Icons.Outlined.LocationOff, null, Modifier.size(40.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(8.dp))
                Text("Aucune photo géolocalisée", fontWeight = FontWeight.Bold)
                Text(
                    "Active la localisation dans l'appareil photo pour que tes prochaines photos apparaissent ici. Les photos reçues (WhatsApp…) n'ont souvent pas de position.",
                    textAlign = TextAlign.Center, fontSize = fixedSp(13f), color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
        if (progress != null && pins.isEmpty()) CircularProgressIndicator(Modifier.align(Alignment.Center))
    }
}
