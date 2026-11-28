package com.galerie.app.ui

import android.content.ClipData
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.galerie.app.data.Media

data class ShareTarget(val component: ComponentName, val label: String, val icon: Drawable)

object ShareApps {
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("galerie", Context.MODE_PRIVATE)

    fun pinned(ctx: Context): Set<String> = prefs(ctx).getStringSet("share_pins", emptySet())!!

    fun setPinned(ctx: Context, pins: Set<String>) = prefs(ctx).edit().putStringSet("share_pins", pins).apply()

    /** Toutes les applis capables de recevoir une image ou une vidéo. */
    fun all(ctx: Context): List<ShareTarget> {
        val pm = ctx.packageManager
        return pm.queryIntentActivities(Intent(Intent.ACTION_SEND).setType("image/*"), 0)
            .asSequence()
            .filter { it.activityInfo.packageName != ctx.packageName }
            .map { ShareTarget(ComponentName(it.activityInfo.packageName, it.activityInfo.name), it.loadLabel(pm).toString(), it.loadIcon(pm)) }
            .distinctBy { it.component }
            .sortedBy { it.label.lowercase() }
            .toList()
    }

    fun intentFor(items: List<Media>): Intent {
        val type = when {
            items.all { it.isVideo } -> "video/*"
            items.none { it.isVideo } -> "image/*"
            else -> "*/*"
        }
        val intent = if (items.size == 1) Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, items[0].uri)
        else Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(items.map { it.uri }))
        intent.type = type
        intent.clipData = ClipData.newRawUri("", items[0].uri).apply { items.drop(1).forEach { addItem(ClipData.Item(it.uri)) } }
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        return intent
    }
}

/** Menu de partage de l'app : applis favorites choisies dans Paramètres + « Autres applis ». */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareSheet(items: List<Media>, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val pins = remember { ShareApps.pinned(ctx) }
    val targets = remember { ShareApps.all(ctx).filter { it.component.flattenToString() in pins } }
    if (targets.isEmpty()) {
        // Aucune appli choisie : feuille système directement
        androidx.compose.runtime.LaunchedEffect(Unit) { Actions.share(ctx, items); onDismiss() }
        return
    }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        Text(
            if (items.size == 1) "Partager" else "Partager ${items.size} éléments",
            style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 24.dp, bottom = 8.dp),
        )
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(targets, key = { it.component.flattenToString() }) { t ->
                val img = remember(t) { t.icon.toBitmap(128, 128).asImageBitmap() }
                AppTile(label = t.label, onClick = {
                    runCatching { ctx.startActivity(ShareApps.intentFor(items).setComponent(t.component)) }
                    onDismiss()
                }) { Image(img, null, Modifier.size(52.dp)) }
            }
            item {
                AppTile("Autres applis…", onClick = { Actions.share(ctx, items); onDismiss() }) {
                    Box(Modifier.size(52.dp).background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.MoreHoriz, null)
                    }
                }
            }
        }
    }
}

@Composable
private fun AppTile(label: String, onClick: () -> Unit, icon: @Composable () -> Unit) {
    Column(
        Modifier.clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        icon()
        Text(label, fontSize = fixedSp(11f), maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp, start = 2.dp, end = 2.dp))
    }
}

/** Choix des applis affichées dans le menu de partage. */
@Composable
fun ShareAppsDialog(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val all = remember { ShareApps.all(ctx) }
    var pins by remember { mutableStateOf(ShareApps.pinned(ctx)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Applis de partage") },
        text = {
            LazyColumn(Modifier.heightIn(max = 460.dp).fillMaxWidth()) {
                items(all, key = { it.component.flattenToString() }) { t ->
                    val key = t.component.flattenToString()
                    val img = remember(t) { t.icon.toBitmap(96, 96).asImageBitmap() }
                    ListItem(
                        leadingContent = { Image(img, null, Modifier.size(36.dp)) },
                        headlineContent = { Text(t.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        trailingContent = { Checkbox(key in pins, null) },
                        modifier = Modifier.clickable { pins = if (key in pins) pins - key else pins + key },
                    )
                }
            }
        },
        confirmButton = { TextButton({ ShareApps.setPinned(ctx, pins); onDismiss() }) { Text("Enregistrer (${pins.size})") } },
        dismissButton = { TextButton(onDismiss) { Text("Annuler") } },
    )
}
