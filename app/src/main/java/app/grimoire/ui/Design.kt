package app.grimoire.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/*
 * The building blocks of the design: black outlines and filled selections that stay readable on
 * e-ink (no greys to tell selected from not), one accent colour, large touch targets.
 */

/** Titles in a book face, like the covers. */
val TitleFont = FontFamily.Serif

/** The big screen title: "Bibliothèque", "Découvrir"… */
@Composable
fun ScreenTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text, fontFamily = TitleFont, fontWeight = FontWeight.Bold, fontSize = 28.sp, letterSpacing = (-0.3).sp,
        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = modifier,
    )
}

/** One choice of a [Segmented] control: a label and an optional count below. */
data class Segment<T>(val value: T, val label: String, val count: String? = null)

/** Mangas | Webtoons | Livres: equal cells in a black frame, the chosen one filled. */
@Composable
fun <T> Segmented(segments: List<Segment<T>>, selected: T, onPick: (T) -> Unit, modifier: Modifier = Modifier) {
    val ink = MaterialTheme.colorScheme.onSurface
    val paper = MaterialTheme.colorScheme.surface
    val shape = RoundedCornerShape(10.dp)
    Row(modifier.fillMaxWidth().height(IntrinsicSize.Min).clip(shape).border(2.dp, ink, shape)) {
        segments.forEachIndexed { i, s ->
            if (i > 0) Box(Modifier.width(2.dp).fillMaxHeight().background(ink))
            val on = s.value == selected
            Column(
                Modifier.weight(1f).heightIn(min = 52.dp).background(if (on) ink else paper)
                    .clickable(role = Role.Tab) { onPick(s.value) }.padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
            ) {
                Text(s.label, color = if (on) paper else ink, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1)
                if (s.count != null) Text(s.count, color = if (on) paper else ink, fontSize = 12.sp, maxLines = 1)
            }
        }
    }
}

/** A filter: a rounded outline, filled when chosen. */
@Composable
fun Pill(label: String, selected: Boolean, onClick: () -> Unit, enabled: Boolean = true) {
    val ink = MaterialTheme.colorScheme.onSurface
    val paper = MaterialTheme.colorScheme.surface
    Surface(
        onClick = onClick, enabled = enabled, shape = RoundedCornerShape(50),
        color = if (selected) ink else paper, contentColor = if (selected) paper else ink,
        border = BorderStroke(1.5.dp, ink), modifier = Modifier.alpha(if (enabled) 1f else 0.4f),
    ) {
        Box(Modifier.heightIn(min = 36.dp).padding(horizontal = 14.dp), Alignment.Center) {
            Text(label, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1)
        }
    }
}

/** A row of [Pill]s that scrolls sideways. */
@Composable
fun <T> PillRow(options: List<Pair<T, String>>, selected: (T) -> Boolean, onPick: (T) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Row(modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (v, label) -> Pill(label, selected(v), { onPick(v) }, enabled) }
    }
}

/** [Pill]s that wrap onto several lines (genres). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> PillFlow(options: List<Pair<T, String>>, selected: (T) -> Boolean, onPick: (T) -> Unit, modifier: Modifier = Modifier) {
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (v, label) -> Pill(label, selected(v), { onPick(v) }) }
    }
}

/** Populaires · Nouveaux chapitres · …: words underlined in the accent colour when chosen. */
@Composable
fun <T> UnderlineTabs(tabs: List<Pair<T, String>>, selected: T, onPick: (T) -> Unit, modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            tabs.forEach { (v, label) ->
                val on = v == selected
                Text(
                    label, fontSize = 15.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, maxLines = 1,
                    modifier = Modifier.clickable(role = Role.Tab) { onPick(v) }
                        .drawBehind { if (on) drawRect(accent, topLeft = Offset(0f, size.height - 3.dp.toPx()), size = size.copy(height = 3.dp.toPx())) }
                        .padding(top = 10.dp, bottom = 11.dp),
                )
            }
        }
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** A small framed label: the type or a genre of a series; [strong] fills it. */
@Composable
fun Tag(text: String, strong: Boolean = false) {
    val ink = MaterialTheme.colorScheme.onSurface
    val paper = MaterialTheme.colorScheme.surface
    Text(
        text, fontSize = 12.sp, fontWeight = if (strong) FontWeight.Bold else FontWeight.SemiBold, maxLines = 1,
        color = if (strong) paper else ink,
        modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(if (strong) ink else paper)
            .border(1.5.dp, ink, RoundedCornerShape(4.dp)).padding(horizontal = 7.dp, vertical = 2.dp),
    )
}

/** A section title inside a panel ("TYPE", "TRIER PAR"…). */
@Composable
fun Caption(text: String, modifier: Modifier = Modifier) {
    Text(text.uppercase(), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp, modifier = modifier)
}

/** One destination of the [BottomBar]. */
data class NavItem(val label: String, val icon: ImageVector, val selected: Boolean, val onClick: () -> Unit)

/** Bibliothèque · Découvrir · Recherche · Paramètres, under a black line; the current one marked on top. */
@Composable
fun BottomBar(items: List<NavItem>) {
    val ink = MaterialTheme.colorScheme.onSurface
    val accent = MaterialTheme.colorScheme.primary
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column {
            HorizontalDivider(thickness = 2.dp, color = ink)
            Row(Modifier.fillMaxWidth().navigationBarsPadding()) {
                items.forEach { item ->
                    Column(
                        Modifier.weight(1f).clickable(role = Role.Tab, onClick = item.onClick)
                            .drawBehind { if (item.selected) drawRect(accent, size = size.copy(height = 3.dp.toPx())) }
                            .padding(top = 9.dp, bottom = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(item.icon, null, tint = ink)
                        Text(item.label, fontSize = 12.sp, fontWeight = if (item.selected) FontWeight.Bold else FontWeight.Medium, maxLines = 1, color = ink)
                    }
                }
            }
        }
    }
}

/** 2,1 M · 980 k · 783: view counts, short. */
fun shortCount(n: Int): String = when {
    n >= 1_000_000 -> String.format(java.util.Locale.FRENCH, "%.1f M", n / 1_000_000f).replace(",0 ", " ")
    n >= 10_000 -> "${n / 1000} k"
    n >= 1000 -> String.format(java.util.Locale.FRENCH, "%.1f k", n / 1000f).replace(",0 ", " ")
    else -> n.toString()
}
