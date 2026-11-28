package com.galerie.app.ui

import android.content.ContentValues
import android.content.Context
import android.provider.MediaStore
import android.view.LayoutInflater
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Brightness
import androidx.media3.effect.Contrast
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.RgbFilter
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.ui.PlayerView
import com.galerie.app.R
import com.galerie.app.data.Media
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

private enum class VFilter(val label: String) { NONE("Original"), BW("N&B"), VIVID("Vif"), BRIGHT("Lumineux"), CONTRAST("Contraste"), FADE("Doux"), INVERT("Négatif") }

@OptIn(UnstableApi::class)
private fun effectsFor(f: VFilter): List<Effect> = when (f) {
    VFilter.NONE -> emptyList()
    VFilter.BW -> listOf(RgbFilter.createGrayscaleFilter())
    VFilter.VIVID -> listOf(HslAdjustment.Builder().adjustSaturation(35f).build(), Contrast(0.15f))
    VFilter.BRIGHT -> listOf(Brightness(0.12f))
    VFilter.CONTRAST -> listOf(Contrast(0.35f))
    VFilter.FADE -> listOf(HslAdjustment.Builder().adjustSaturation(-30f).build(), Contrast(-0.2f), Brightness(0.06f))
    VFilter.INVERT -> listOf(RgbFilter.createInvertedFilter())
}

private fun previewArray(f: VFilter): FloatArray = when (f) {
    VFilter.NONE -> colorMatrix(Adjust())
    VFilter.BW -> colorMatrix(Adjust(filter = PhotoFilter.BW))
    VFilter.VIVID -> colorMatrix(Adjust(filter = PhotoFilter.VIVID))
    VFilter.FADE -> colorMatrix(Adjust(filter = PhotoFilter.FADE))
    VFilter.INVERT -> colorMatrix(Adjust(filter = PhotoFilter.INVERT))
    VFilter.BRIGHT -> colorMatrix(Adjust(brightness = 0.25f))
    VFilter.CONTRAST -> colorMatrix(Adjust(contrast = 0.6f))
}

/** Aperçu approximatif du filtre dans le lecteur (le rendu final est fait par Media3). */
private fun previewMatrix(f: VFilter): androidx.compose.ui.graphics.ColorFilter? {
    val pf = when (f) {
        VFilter.NONE -> return null
        VFilter.BW -> PhotoFilter.BW; VFilter.VIVID -> PhotoFilter.VIVID; VFilter.FADE -> PhotoFilter.FADE; VFilter.INVERT -> PhotoFilter.INVERT
        VFilter.BRIGHT -> return androidx.compose.ui.graphics.ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix(colorMatrix(Adjust(brightness = 0.25f))))
        VFilter.CONTRAST -> return androidx.compose.ui.graphics.ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix(colorMatrix(Adjust(contrast = 0.6f))))
    }
    return androidx.compose.ui.graphics.ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix(colorMatrix(Adjust(filter = pf))))
}

@OptIn(UnstableApi::class)
@Composable
fun VideoEditorScreen(vm: GalleryViewModel, mediaId: Long) {
    val ctx = LocalContext.current
    val m = remember(mediaId) { vm.all.value.firstOrNull { it.id == mediaId } }
    if (m == null) { LaunchedEffect(Unit) { vm.pop() }; return }
    val dur = m.duration.coerceAtLeast(1000L).toFloat()
    var range by remember { mutableStateOf(0f..dur) }
    var rotation by remember { mutableIntStateOf(0) }
    var mute by remember { mutableStateOf(false) }
    var filter by remember { mutableStateOf(VFilter.NONE) }
    var exporting by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var askQuit by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    val changed = range.start > 0f || range.endInclusive < dur || rotation != 0 || mute || filter != VFilter.NONE

    val player = rememberPlayer(loop = false)
    LaunchedEffect(m.id) { player.setMediaItem(MediaItem.fromUri(m.uri)); player.prepare(); player.playWhenReady = true }
    LaunchedEffect(mute) { player.volume = if (mute) 0f else 1f }
    // Lecture en boucle dans la plage choisie
    LaunchedEffect(range) {
        player.seekTo(range.start.toLong())
        while (true) {
            if (player.currentPosition >= range.endInclusive.toLong() || player.currentPosition < range.start.toLong() - 300) player.seekTo(range.start.toLong())
            delay(120)
        }
    }

    BackHandler(enabled = !exporting) { if (changed) askQuit = true else vm.pop() }

    Column(Modifier.fillMaxSize().background(Color(0xFF0B0910)).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton({ if (changed) askQuit = true else vm.pop() }, enabled = !exporting) { Icon(Icons.Filled.Close, "Fermer", tint = Color.White) }
            Text("Modifier la vidéo", color = Color.White, fontWeight = FontWeight.Bold, fontSize = fixedSp(17f), modifier = Modifier.weight(1f))
            IconButton({ exporting = true }, enabled = changed && !exporting) {
                Icon(Icons.Filled.Check, "Enregistrer", tint = if (changed) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.3f))
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
            val cf = remember(filter) { previewMatrix(filter) }
            AndroidView(
                factory = { c -> (LayoutInflater.from(c).inflate(R.layout.player_view, null) as PlayerView).also { it.player = player } },
                onRelease = { it.player = null },
                modifier = Modifier.fillMaxSize().graphicsLayer {
                    rotationZ = rotation.toFloat()
                    if (rotation % 180 != 0) { scaleX = 0.6f; scaleY = 0.6f }
                    renderEffect = if (cf != null && android.os.Build.VERSION.SDK_INT >= 31)
                        android.graphics.RenderEffect.createColorFilterEffect(android.graphics.ColorMatrixColorFilter(previewArray(filter))).asComposeRenderEffect()
                    else null
                },
            )
            if (cf != null && android.os.Build.VERSION.SDK_INT < 31) Text(
                "Filtre appliqué à l'export : ${filter.label}", color = Color.White, fontSize = fixedSp(11f),
                modifier = Modifier.align(Alignment.TopCenter).background(Color(0x99000000), CircleShape).padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }

        Column(Modifier.padding(horizontal = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Découper", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = fixedSp(13f), modifier = Modifier.weight(1f))
                Text(
                    "${Format.duration(range.start.toLong())} → ${Format.duration(range.endInclusive.toLong())}  (${Format.duration((range.endInclusive - range.start).toLong())})",
                    color = Color.White.copy(alpha = 0.7f), fontSize = fixedSp(12f),
                )
            }
            RangeSlider(value = range, onValueChange = { if (it.endInclusive - it.start >= 500f) range = it }, valueRange = 0f..dur)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Tool(Icons.AutoMirrored.Filled.RotateRight, "Pivoter ${rotation}°") { rotation = (rotation + 90) % 360 }
                Tool(if (mute) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp, if (mute) "Son coupé" else "Son") { mute = !mute }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(vertical = 8.dp)) {
                items(VFilter.entries.toList()) { f -> FilterChip(filter == f, { filter = f }, { Text(f.label, fontSize = fixedSp(12f)) }) }
            }
        }
    }

    if (exporting) {
        val job = remember { VideoExport(ctx, m, range.start.toLong(), range.endInclusive.toLong(), rotation, mute, filter) }
        DisposableEffect(job) { onDispose { job.cancel() } }
        LaunchedEffect(job) {
            player.pause()
            job.start()
            while (!job.finished) { progress = job.progress(); delay(250) }
            val out = job.output
            result = if (out != null) {
                val size = withContext(Dispatchers.IO) { saveEditedVideo(ctx, out, m) }
                if (size > 0) "Vidéo enregistrée dans l'album « Modifiées » (${Format.size(size)})." else "Enregistrement impossible."
            } else "Échec : ${job.error ?: "erreur inconnue"}"
            exporting = false
        }
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Export en cours") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("${(progress * 100).toInt()} %")
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {},
            dismissButton = { TextButton({ exporting = false }) { Text("Annuler") } },
        )
    }
    result?.let { msg ->
        AlertDialog(
            onDismissRequest = { result = null },
            title = { Text("Modifier la vidéo") },
            text = { Text(msg) },
            confirmButton = { TextButton({ result = null; vm.pop() }) { Text("OK") } },
        )
    }
    if (askQuit) AlertDialog(
        onDismissRequest = { askQuit = false },
        title = { Text("Abandonner les modifications ?") },
        confirmButton = { TextButton({ askQuit = false; vm.pop() }) { Text("Abandonner") } },
        dismissButton = { TextButton({ askQuit = false }) { Text("Continuer") } },
    )
}

@Composable
private fun Tool(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.08f)).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, null, tint = Color.White)
        Text(label, color = Color.White, fontSize = fixedSp(12f))
    }
}

@OptIn(UnstableApi::class)
private class VideoExport(
    private val ctx: Context, private val m: Media, private val startMs: Long, private val endMs: Long,
    private val rotation: Int, private val mute: Boolean, private val filter: VFilter,
) {
    private val file = File(ctx.cacheDir, "edit_${m.id}.mp4")
    private val holder = ProgressHolder()
    private var transformer: Transformer? = null
    var finished = false; private set
    var output: File? = null; private set
    var error: String? = null; private set

    fun start() {
        file.delete()
        val item = MediaItem.Builder().setUri(m.uri)
            .setClippingConfiguration(MediaItem.ClippingConfiguration.Builder().setStartPositionMs(startMs).setEndPositionMs(endMs).build())
            .build()
        val video = buildList<Effect> {
            if (rotation != 0) add(ScaleAndRotateTransformation.Builder().setRotationDegrees(-rotation.toFloat()).build())
            addAll(effectsFor(filter))
        }
        val edited = EditedMediaItem.Builder(item).setRemoveAudio(mute).setEffects(Effects(emptyList(), video)).build()
        val t = Transformer.Builder(ctx)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) { output = file; finished = true }
                override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) { error = exportException.message; finished = true }
            })
            .build()
        transformer = t
        t.start(edited, file.absolutePath)
    }

    fun progress(): Float {
        val t = transformer ?: return 0f
        return if (t.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE) holder.progress / 100f else 0f
    }

    fun cancel() {
        if (!finished) runCatching { transformer?.cancel() }
        if (output == null) file.delete()
    }
}

private fun saveEditedVideo(ctx: Context, file: File, src: Media): Long = runCatching {
    val r = ctx.contentResolver
    val values = ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, src.name.substringBeforeLast('.') + "_modif.mp4")
        put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
        put(MediaStore.MediaColumns.RELATIVE_PATH, "Movies/Modifiées/")
        put(MediaStore.MediaColumns.IS_PENDING, 1)
    }
    val uri = r.insert(MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values)!!
    r.openOutputStream(uri)!!.use { o -> file.inputStream().use { it.copyTo(o, 1 shl 16) } }
    r.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
    file.length().also { file.delete() }
}.getOrDefault(0L)
