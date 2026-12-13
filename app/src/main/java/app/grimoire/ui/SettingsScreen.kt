package app.grimoire.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.collectAsState
import app.grimoire.data.WebSearch
import app.grimoire.book.BookTheme
import app.grimoire.eink.EInk
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.FilterChip
import app.grimoire.MainViewModel
import app.grimoire.PageFit
import app.grimoire.Screen
import app.grimoire.suite.AboutSettings
import app.grimoire.suite.ConfirmDialog
import app.grimoire.suite.SectionTitle
import app.grimoire.suite.SettingsCard
import app.grimoire.suite.SettingsHint
import app.grimoire.suite.SuiteTopBar
import app.grimoire.suite.SyncSettings
import app.grimoire.suite.UpdateSettings

@Composable
fun SettingsScreen(vm: MainViewModel) {
    val settings = vm.app.settings
    var rtl by remember { mutableStateOf(settings.rightToLeft) }
    var keepOn by remember { mutableStateOf(settings.keepScreenOn) }
    var textSize by remember { mutableFloatStateOf(settings.textSize.toFloat()) }
    var wifiOnly by remember { mutableStateOf(settings.wifiOnlyDownloads) }
    var size by remember { mutableLongStateOf(vm.app.downloads.sizeBytes()) }
    var confirmDelete by remember { mutableStateOf(false) }
    val data by vm.data.collectAsState()
    val bookBytes = remember { vm.app.books.sizeBytes() }
    var bookTheme by remember { mutableStateOf(BookTheme.of(settings.bookTheme)) }
    var editing by remember { mutableStateOf<Pair<Int?, WebSearch>?>(null) }
    var volumeKeys by remember { mutableStateOf(settings.volumeKeysTurnPages) }
    var refreshEvery by remember { mutableFloatStateOf(settings.einkRefreshEvery.toFloat()) }

    Scaffold(topBar = { SuiteTopBar("Paramètres", onBack = { vm.back() }) }) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            SectionTitle("Sources")
            SettingsCard {
                Text("${vm.data.value.sources.size} source(s)", fontWeight = FontWeight.SemiBold)
                SettingsHint("Ajouter, régler l'adresse d'un site, se connecter, activer les chapitres premium…")
                OutlinedButton(onClick = { vm.open(Screen.Sources) }) { Text("Gérer les sources") }
            }

            SectionTitle("Historique")
            SettingsCard {
                Text("${vm.data.value.progress.values.count { it.last != null }} série(s) commencée(s)", fontWeight = FontWeight.SemiBold)
                SettingsHint("Les derniers chapitres lus, par jour : reprends l'un d'eux où tu l'avais laissé.")
                OutlinedButton(onClick = { vm.open(Screen.History) }) { Text("Voir l'historique") }
            }

            SectionTitle("Lecture")
            SettingsCard {
                Toggle("Mode Pages de droite à gauche", "Pour les mangas japonais", rtl) { rtl = it; settings.rightToLeft = it }
                Toggle("Garder l'écran allumé", "Pendant la lecture", keepOn) { keepOn = it; settings.keepScreenOn = it }
                Text("Taille des pages des mangas (Défilement)", fontWeight = FontWeight.SemiBold)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PageFit.entries.forEach { f ->
                        FilterChip(settings.pageFit == f, { settings.pageFit = f }, { Text(f.label) })
                    }
                }
                SettingsHint(
                    when (settings.pageFit) {
                        PageFit.AUTO -> "Les pages de manga tiennent dans l'écran, les longues bandes de webtoon prennent toute la largeur."
                        PageFit.WIDTH -> "Chaque image prend toute la largeur : une page de manga dépasse alors de l'écran."
                        PageFit.SCREEN -> "Chaque image tient dans l'écran : les longues bandes de webtoon deviennent minuscules."
                    } + " Les webtoons restent en Auto. Touche la page pendant la lecture pour changer la taille d'une série. En mode Pages, une page entière s'affiche toujours.",
                )
                Text("Taille du texte (livres) : ${textSize.toInt()}", fontWeight = FontWeight.SemiBold)
                Slider(textSize, { textSize = it }, valueRange = 14f..28f, steps = 13, onValueChangeFinished = { settings.textSize = textSize.toInt() })
                SettingsHint("Le mode (Défilement ou Pages) se choisit dans le lecteur et est retenu pour chaque série.")
            }

            SectionTitle("Liseuse (encre électronique)")
            SettingsCard {
                Toggle(
                    "Mode liseuse",
                    if (EInk.isBoox) "Activé d'office sur ta Boox : thème contrasté, sans animations, pages tournées d'un coup"
                    else "Pour une liseuse (Boox…) : thème contrasté, sans animations, pages tournées d'un coup",
                    settings.einkMode,
                ) { settings.einkMode = it }
                Toggle("Tourner les pages avec les boutons de volume", "Les boutons page suivante / précédente et les flèches tournent toujours les pages", volumeKeys) {
                    volumeKeys = it; settings.volumeKeysTurnPages = it
                }
                if (settings.einkMode) {
                    val n = refreshEvery.toInt()
                    Text(
                        if (n == 0) "Rafraîchissement complet : jamais" else "Rafraîchissement complet : toutes les $n pages",
                        fontWeight = FontWeight.SemiBold,
                    )
                    Slider(refreshEvery, { refreshEvery = it }, valueRange = 0f..20f, steps = 19, onValueChangeFinished = { settings.einkRefreshEvery = refreshEvery.toInt() })
                    SettingsHint("Efface les traces (rémanence) des pages précédentes : l'écran clignote en noir un instant.")
                    Toggle("Images plus contrastées", "Couleurs plus vives sur un écran couleur (Kaleido)", settings.einkContrast) { settings.einkContrast = it }
                    SettingsHint("Lecteur : touche le haut ou le bas de l'écran pour avancer d'un écran en Défilement, les côtés pour tourner les pages en mode Pages, le milieu pour le menu. Les images apparaissent sans fondu après le redémarrage de l'app.")
                }
            }

            SectionTitle("Téléchargements")
            SettingsCard {
                Toggle("Wi-Fi uniquement", "Les téléchargements attendent le Wi-Fi", wifiOnly) { wifiOnly = it; settings.wifiOnlyDownloads = it }
                Text("Espace utilisé : ${size / 1_000_000} Mo", fontWeight = FontWeight.SemiBold)
                SettingsHint("Gardés sur le téléphone seulement : ils ne sont pas synchronisés.")
                OutlinedButton(onClick = { confirmDelete = true }, enabled = size > 0) { Text("Tout supprimer") }
            }

            SectionTitle("Livres")
            SettingsCard {
                Text("Fichiers EPUB : ${bookBytes / 1_000_000} Mo", fontWeight = FontWeight.SemiBold)
                SettingsHint("Rangés dans Documents/Grimoire/books, au nom de chaque livre, et synchronisés avec tes autres appareils comme ta lecture. Le lien de téléchargement d'un livre est gardé aussi.")
                Text("Couleurs de lecture", fontWeight = FontWeight.SemiBold)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BookTheme.entries.forEach { t ->
                        FilterChip(bookTheme == t, { bookTheme = t; settings.bookTheme = t.raw }, { Text(t.label) })
                    }
                }
                SettingsHint("Indépendant du thème de l'app : Papier imite le papier, Auto suit le thème du téléphone. Aussi réglable dans le lecteur.")
                SettingsHint("Les infos des livres (couverture, auteurs, résumé) viennent d'Open Library et du catalogue de la BnF, d'après l'ISBN. Un livre non reconnu se retrouve en saisissant son ISBN sur sa page.")
            }

            SectionTitle("Recherche web")
            SettingsCard {
                SettingsHint("Des sites où chercher un livre depuis Recherche ou depuis la page d'un livre. Ils s'ouvrent dans Grimoire : un EPUB téléchargé arrive directement dans ta bibliothèque, avec son lien.")
                data.webSearches.forEachIndexed { i, w ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).tappable { editing = i to w }) {
                            Text(w.name, fontWeight = FontWeight.SemiBold)
                            SettingsHint(w.url)
                        }
                        IconButton(onClick = { vm.removeWebSearch(i) }) { Icon(Icons.Default.DeleteOutline, "Supprimer") }
                    }
                }
                OutlinedButton(onClick = { editing = null to WebSearch("", "https://") }) { Text("Ajouter un site") }
            }

            SyncSettings(vm.store.syncPath)
            UpdateSettings(vm.updates)
            AboutSettings(
                "Grimoire",
                "Lecture de mangas et webtoons depuis des sources, comme Mihon. Bibliothèque et lectures synchronisées, téléchargements hors ligne.",
            )
            Spacer(Modifier.height(32.dp))
        }
    }
    editing?.let { (index, search) ->
        var name by remember(index) { mutableStateOf(search.name) }
        var url by remember(index) { mutableStateOf(search.url) }
        val valid = name.isNotBlank() && url.startsWith("http") && WebSearch.PLACEHOLDER in url
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(if (index == null) "Ajouter un site" else "Modifier le site") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text("Nom") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(url, { url = it }, label = { Text("Adresse de recherche") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    SettingsHint("Écris {q} là où va la recherche (titre, auteur ou ISBN), par exemple https://exemple.com/s/{q}")
                }
            },
            confirmButton = {
                TextButton(onClick = { vm.saveWebSearch(index, WebSearch(name.trim(), url.trim())); editing = null }, enabled = valid) { Text("Enregistrer") }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Annuler") } },
        )
    }
    if (confirmDelete) {
        ConfirmDialog(
            "Supprimer tous les téléchargements ?", "${size / 1_000_000} Mo libérés. Tes lectures sont gardées.", "Tout supprimer",
            onConfirm = { vm.app.downloads.deleteAll(); size = 0 }, onDismiss = { confirmDelete = false }, destructive = true,
        )
    }
}

@Composable
private fun Toggle(title: String, hint: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            SettingsHint(hint)
        }
        Switch(value, onChange)
    }
}
