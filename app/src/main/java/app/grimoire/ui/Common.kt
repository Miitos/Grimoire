package app.grimoire.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.grimoire.GrimoireApp
import app.grimoire.eink.EInk
import app.grimoire.eink.LocalEInk
import coil3.compose.AsyncImage
import coil3.network.NetworkHeaders
import coil3.network.httpHeaders
import coil3.request.ImageRequest

/** A cover, fetched with its source's headers (some sites refuse images without a referer). */
@Composable
fun Cover(url: String?, source: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val app = context.applicationContext as GrimoireApp
    Box(modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh), Alignment.Center) {
        Icon(Icons.Default.MenuBook, null, tint = MaterialTheme.colorScheme.outline)
        if (url != null) {
            val request = remember(url, source) {
                val headers = app.sources.get(source)?.imageHeaders().orEmpty()
                ImageRequest.Builder(context).data(url)
                    .httpHeaders(NetworkHeaders.Builder().apply { headers.forEach { (k, v) -> set(k, v) } }.build())
                    .build()
            }
            val filter = if (LocalEInk.current && app.settings.einkContrast) EInk.imageFilter else null
            AsyncImage(request, null, contentScale = ContentScale.Crop, colorFilter = filter, modifier = Modifier.matchParentSize())
        }
    }
}

/**
 * One series in a grid: framed cover with an optional badge (unread count), then the title, a
 * line below and an optional reading bar. [enabled] false greys it out (offline, nothing downloaded).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SeriesCell(
    title: String,
    cover: String?,
    source: String,
    badge: String? = null,
    subtitle: String? = null,
    enabled: Boolean = true,
    progress: Float? = null,
    tag: String? = null,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    val ink = MaterialTheme.colorScheme.onSurface
    val shape = RoundedCornerShape(6.dp)
    Column(
        Modifier.alpha(if (enabled) 1f else 0.38f)
            .combinedClickable(enabled = enabled, onClick = onClick, onLongClick = onLongClick),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(0.7f).clip(shape).border(1.5.dp, ink, shape)) {
            Cover(cover, source, Modifier.matchParentSize())
            if (tag != null) Box(Modifier.align(Alignment.TopStart).padding(6.dp)) { Tag(tag) }
            if (badge != null) {
                Text(
                    badge, color = MaterialTheme.colorScheme.surface, fontWeight = FontWeight.Bold, fontSize = 12.sp,
                    modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).clip(RoundedCornerShape(4.dp))
                        .background(ink).padding(horizontal = 7.dp, vertical = 2.dp),
                )
            }
        }
        Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (subtitle != null) {
            Text(subtitle, fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (progress != null) ReadBar(progress)
    }
}

/** How far a series or a book is read: a thin bar in the accent colour. */
@Composable
fun ReadBar(progress: Float, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(MaterialTheme.colorScheme.outlineVariant)) {
        Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).height(4.dp).background(MaterialTheme.colorScheme.primary))
    }
}

/** One series in a list (Découvrir): rank, small cover, title, details, and an add button. */
@Composable
fun SeriesRow(
    title: String,
    cover: String?,
    source: String,
    meta: String?,
    rank: Int? = null,
    inLibrary: Boolean? = null,
    onToggle: () -> Unit = {},
    onClick: () -> Unit,
) {
    val ink = MaterialTheme.colorScheme.onSurface
    val paper = MaterialTheme.colorScheme.surface
    val shape = RoundedCornerShape(5.dp)
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (rank != null) {
            Text("$rank", fontFamily = TitleFont, fontWeight = FontWeight.Bold, fontSize = 19.sp, textAlign = TextAlign.End, modifier = Modifier.width(30.dp))
        }
        Cover(cover, source, Modifier.width(56.dp).aspectRatio(0.7f).clip(shape).border(1.5.dp, ink, shape))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (meta != null) Text(meta, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (inLibrary != null) {
            Surface(
                onClick = onToggle, shape = CircleShape, color = if (inLibrary) ink else paper, contentColor = if (inLibrary) paper else ink,
                border = BorderStroke(1.5.dp, ink), modifier = Modifier.size(44.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(if (inLibrary) Icons.Default.Check else Icons.Default.Add, if (inLibrary) "Retirer de la bibliothèque" else "Ajouter à la bibliothèque")
                }
            }
        }
    }
    HorizontalDivider(Modifier.padding(start = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
}

fun relativeDay(at: Long, now: Long = System.currentTimeMillis()): String {
    val days = ((now - at) / 86_400_000L).toInt()
    return when {
        days <= 0 -> "Aujourd'hui"
        days == 1 -> "Hier"
        days < 7 -> "Il y a $days jours"
        else -> java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(java.util.Date(at))
    }
}
