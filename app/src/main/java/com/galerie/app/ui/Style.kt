package com.galerie.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import kotlin.math.roundToInt

val GradStart = Color(0xFFA77BFF)
val GradEnd = Color(0xFF5B2EE0)
val VioletGradient get() = Brush.linearGradient(listOf(GradStart, GradEnd))

/** Fond sombre avec halos et courbes violettes lumineuses. */
@Composable
fun GlowBackground(modifier: Modifier = Modifier) {
    val bg = MaterialTheme.colorScheme.background
    val p = MaterialTheme.colorScheme.primary
    val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "bg")
    val phase by t.animateFloat(
        0f, 1f,
        androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(14000, easing = androidx.compose.animation.core.LinearEasing), androidx.compose.animation.core.RepeatMode.Reverse),
        label = "phase",
    )
    Canvas(modifier.fillMaxSize()) {
        drawRect(bg)
        val w = size.width
        val h = size.height
        val k = phase
        fun blob(c: Color, x: Float, y: Float, r: Float) =
            drawCircle(Brush.radialGradient(listOf(c, Color.Transparent), Offset(x, y), r), r, Offset(x, y))
        blob(p.copy(alpha = 0.26f + 0.10f * k), w * (1.05f - 0.12f * k), -h * 0.02f + h * 0.05f * k, w * (0.80f + 0.12f * k))
        blob(GradEnd.copy(alpha = 0.34f - 0.08f * k), -w * 0.1f + w * 0.15f * k, h * 1.02f, w * (0.95f - 0.1f * k))
        blob(Color(0xFFFF5CAA).copy(alpha = 0.08f + 0.08f * k), w * (0.2f + 0.5f * k), h * (0.45f - 0.1f * k), w * 0.6f)
        blob(p.copy(alpha = 0.22f), w * 1.1f, h * (0.95f - 0.08f * k), w * 0.7f)
        fun curve(x0: Float, y0: Float, cx1: Float, cy1: Float, cx2: Float, cy2: Float, x1: Float, y1: Float, a: Float, sw: Float) {
            val path = Path().apply { moveTo(x0, y0); cubicTo(cx1, cy1, cx2, cy2, x1, y1) }
            drawPath(path, Brush.linearGradient(listOf(Color.Transparent, p.copy(alpha = a), Color.Transparent), Offset(x0, y0), Offset(x1, y1)), style = Stroke(sw))
        }
        curve(w * 0.45f, 0f, w * 0.65f, h * 0.06f, w * 0.85f, h * 0.10f, w * 1.05f, h * 0.06f, 0.55f, 3f)
        curve(w * 0.62f, -h * 0.01f, w * 0.80f, h * 0.05f, w * 0.95f, h * 0.15f, w * 1.05f, h * 0.20f, 0.35f, 2f)
        curve(-w * 0.05f, h * 0.86f, w * 0.30f, h * 0.80f, w * 0.65f, h * 0.98f, w * 1.05f, h * 0.88f, 0.45f, 3f)
        curve(w * 0.55f, h * 1.01f, w * 0.75f, h * 0.90f, w * 0.90f, h * 0.84f, w * 1.05f, h * 0.83f, 0.6f, 2.5f)
    }
}

@Composable
fun AppIconTile(size: Dp = 50.dp) {
    Box(
        Modifier.size(size).shadow(12.dp, RoundedCornerShape(16.dp), ambientColor = GradStart, spotColor = GradStart)
            .clip(RoundedCornerShape(16.dp)).background(VioletGradient)
            .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(16.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.Image, null, tint = Color.White, modifier = Modifier.size(size * 0.56f))
    }
}

@Composable
fun RoundIconButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    Box(
        Modifier.size(42.dp).clip(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, description, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(21.dp))
    }
}

@Composable
fun GlowSearchBar(onClick: () -> Unit) {
    val p = MaterialTheme.colorScheme.primary
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.85f),
        border = BorderStroke(1.2.dp, Brush.horizontalGradient(listOf(p.copy(alpha = 0.9f), p.copy(alpha = 0.25f), p.copy(alpha = 0.9f)))),
        modifier = Modifier.fillMaxWidth().height(52.dp).shadow(14.dp, CircleShape, ambientColor = p, spotColor = p),
    ) {
        Row(Modifier.padding(start = 18.dp, end = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Search, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(12.dp))
            Text("Rechercher des photos…", fontSize = fixedSp(15f), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f), maxLines = 1)
            Box(Modifier.size(42.dp).clip(CircleShape).background(VioletGradient), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.AutoAwesome, null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }
    }
}

/**
 * En-tête « Galerie » qui se replie quand on descend et revient quand on remonte.
 * content reçoit la hauteur de l'en-tête à réserver en haut de la liste.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HeaderScaffold(
    vm: GalleryViewModel,
    title: String,
    subtitle: String,
    selectionItems: List<com.galerie.app.data.Media>,
    actions: @Composable RowScope.() -> Unit,
    leading: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable (Dp) -> Unit,
) {
    // En-tête au-dessus de la grille (pas superposé) et sans fond : aucune bande visible.
    Column(Modifier.fillMaxSize()) {
        if (vm.selection.isNotEmpty()) {
            SelectionTopBar(vm, selectionItems)
        } else {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                leading?.invoke(this)
                Text(title, fontSize = fixedSp(22f), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = subtitle.isEmpty()))
                if (subtitle.isNotEmpty()) {
                    Spacer(Modifier.width(8.dp))
                    Text(subtitle, fontSize = fixedSp(13f), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(top = 4.dp))
                }
                Spacer(Modifier.width(10.dp))
                // Toutes les actions regroupées dans une seule pilule : plus net qu'une série de ronds.
                Row(
                    Modifier.height(44.dp).clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.85f))
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), CircleShape)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) { actions() }
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) { content(0.dp) }
    }
}

private data class Tab(val icon: ImageVector, val label: String)

@Composable
fun BottomNav(selected: Int, onSelect: (Int) -> Unit) {
    val tabs = listOf(
        Tab(Icons.Filled.Image, "Galerie"),
        Tab(Icons.Outlined.Map, "Carte"),
        Tab(Icons.Outlined.Folder, "Albums"),
    )
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            Row(Modifier.fillMaxWidth().height(62.dp).padding(horizontal = 24.dp)) {
                tabs.forEachIndexed { i, t -> NavTab(t, i == selected, Modifier.weight(1f)) { onSelect(i) } }
            }
            Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
        }
    }
}

@Composable
private fun NavTab(t: Tab, active: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val color by animateColorAsState(if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, label = "c")
    val indicator by animateFloatAsState(if (active) 1f else 0f, label = "i")
    Column(
        modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier.width(60.dp).height(30.dp).clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.20f * indicator)),
            contentAlignment = Alignment.Center,
        ) {
            val bounce by animateFloatAsState(
                if (active) 1.15f else 1f,
                androidx.compose.animation.core.spring(dampingRatio = 0.35f, stiffness = 400f), label = "b",
            )
            Icon(t.icon, t.label, tint = color, modifier = Modifier.size(22.dp).graphicsLayer { scaleX = bounce; scaleY = bounce })
        }
        Spacer(Modifier.height(3.dp))
        Text(t.label, fontSize = fixedSp(12f), fontWeight = if (active) FontWeight.Bold else FontWeight.Medium, color = color, maxLines = 1)
    }
}
