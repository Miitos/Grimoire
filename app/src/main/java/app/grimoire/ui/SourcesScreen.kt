package app.grimoire.ui

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.BackHandler
import android.content.Intent
import android.net.Uri
import app.grimoire.data.WebSearch
import app.grimoire.eink.LocalEInk
import kotlinx.coroutines.launch
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import app.grimoire.MainViewModel
import app.grimoire.Screen
import app.grimoire.source.Catalog
import app.grimoire.suite.ConfirmDialog
import app.grimoire.suite.SectionTitle
import app.grimoire.suite.SettingsCard
import app.grimoire.suite.SettingsHint
import app.grimoire.suite.SuiteTopBar

@Composable
fun SourcesScreen(vm: MainViewModel) {
    val data by vm.data.collectAsState()
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Pair<Int?, WebSearch>?>(null) }
    Scaffold(
        topBar = { SuiteTopBar("Sources", onBack = { vm.back() }) },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = { adding = true }, icon = { Icon(Icons.Default.Add, null) }, text = { Text("Ajouter une source") })
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState())) {
            if (data.sources.isEmpty()) Empty("Aucune source. Ajoute-en une avec le bouton en bas.")
            data.sources.forEach { s ->
                ListItem(
                    headlineContent = { Text(s.name, fontWeight = FontWeight.SemiBold) },
                    supportingContent = { Text(s.baseUrl.removePrefix("https://") + if (s.enabled) "" else " · désactivée") },
                    leadingContent = { Icon(Icons.Default.Extension, null, tint = MaterialTheme.colorScheme.primary) },
                    trailingContent = { Switch(s.enabled, { on -> vm.saveSource(s.copy(enabled = on)) }) },
                    modifier = Modifier.tappable { vm.clearTest(); vm.open(Screen.SourceEdit(s.id)) },
                )
            }
            Column(Modifier.padding(16.dp)) {
                SettingsHint(
                    "Les sources de mangas et webtoons sont intégrées à l'application ; une nouvelle sorte arrive avec une mise à jour. " +
                        "Leur réglage est enregistré dans Documents/Grimoire et suit sur tes appareils.",
                )
            }
            Column(Modifier.padding(horizontal = 16.dp)) {
                SectionTitle("Sites de livres")
                SettingsHint("Des sites où chercher un livre depuis Explorer › Livres ou la page d'un livre. Ils s'ouvrent dans Grimoire : un EPUB téléchargé arrive directement dans ta bibliothèque.")
            }
            data.webSearches.forEachIndexed { i, w ->
                ListItem(
                    headlineContent = { Text(w.name, fontWeight = FontWeight.SemiBold) },
                    supportingContent = { Text(w.url.removePrefix("https://"), maxLines = 1) },
                    leadingContent = { Icon(Icons.Default.Public, null, tint = MaterialTheme.colorScheme.primary) },
                    trailingContent = { IconButton(onClick = { vm.removeWebSearch(i) }) { Icon(Icons.Default.DeleteOutline, "Supprimer") } },
                    modifier = Modifier.tappable { editing = i to w },
                )
            }
            if (data.webSearches.isEmpty()) Empty("Aucun site de livres.")
            Spacer(Modifier.height(96.dp))
        }
    }
    if (adding) {
        AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text("Ajouter") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Mangas et webtoons", fontWeight = FontWeight.Bold)
                    Catalog.types.forEach { t ->
                        val existing = data.sources.count { it.type == t.id }
                        ListItem(
                            headlineContent = { Text(t.name, fontWeight = FontWeight.SemiBold) },
                            supportingContent = {
                                Text("${t.lang.uppercase()} · ${t.description}" + if (existing > 0) "\nDéjà ajoutée : en ajouter une deuxième sert seulement pour une autre adresse du site." else "")
                            },
                            modifier = Modifier.tappable {
                                adding = false
                                val id = vm.addSource(t.id)
                                vm.clearTest()
                                vm.open(Screen.SourceEdit(id))
                            },
                        )
                    }
                    Text("Livres", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
                    ListItem(
                        headlineContent = { Text("Site de livres", fontWeight = FontWeight.SemiBold) },
                        supportingContent = { Text("N'importe quel site où chercher et télécharger des EPUB : il s'ouvre dans Grimoire depuis Explorer › Livres.") },
                        leadingContent = { Icon(Icons.Default.Public, null) },
                        modifier = Modifier.tappable { adding = false; editing = null to WebSearch("", "") },
                    )
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { adding = false }) { Text("Annuler") } },
        )
    }
    editing?.let { (index, search) -> WebSearchDialog(vm, index, search) { editing = null } }
}

/**
 * Adds or edits a book site. The user can type the site's address only: Grimoire finds its search
 * (OpenSearch), or takes an address copied after searching "grimoire" on the site.
 */
@Composable
fun WebSearchDialog(vm: MainViewModel, index: Int?, search: WebSearch, onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    var name by remember(index) { mutableStateOf(search.name) }
    var url by remember(index) { mutableStateOf(search.url) }
    var status by remember(index) { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val valid = name.isNotBlank() && url.startsWith("http") && WebSearch.PLACEHOLDER in url
    fun detect() {
        busy = true
        status = "Recherche de la page de recherche du site…"
        scope.launch {
            val found = vm.detectSearch(url)
            busy = false
            if (found != null) {
                url = found
                if (name.isBlank()) name = android.net.Uri.parse(found).host.orEmpty().removePrefix("www.")
                status = "Trouvé. Vérifie avec « Essayer », puis enregistre."
            } else {
                status = "Pas trouvé automatiquement. Sur le site, cherche le mot grimoire, copie l'adresse de la page de résultats et colle-la ici."
            }
        }
    }
    AlertDialog(
        onDismissRequest = onDone,
        title = { Text(if (index == null) "Ajouter un site de livres" else "Modifier le site") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Nom") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    url, { url = it; status = null }, label = { Text("Adresse du site") }, singleLine = true,
                    placeholder = { Text("exemple.com") }, modifier = Modifier.fillMaxWidth(),
                )
                SettingsHint(
                    "Tape l'adresse du site puis « Détecter ». Sinon : cherche grimoire sur le site, copie l'adresse des résultats et colle-la. " +
                        "Avancé : écris {q} là où va la recherche, par exemple https://exemple.com/s/{q}",
                )
                status?.let { SettingsHint(it, color = MaterialTheme.colorScheme.primary) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { detect() }, enabled = url.isNotBlank() && !busy && WebSearch.PLACEHOLDER !in url) { Text("Détecter") }
                    OutlinedButton(onClick = {
                        // Kept first, so trying it does not lose what was typed.
                        val w = WebSearch(name.trim(), url.trim())
                        vm.saveWebSearch(index, w)
                        onDone()
                        vm.openWeb(w, "grimoire")
                    }, enabled = valid) { Text("Enregistrer et essayer") }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { vm.saveWebSearch(index, WebSearch(name.trim(), url.trim())); onDone() }, enabled = valid) { Text("Enregistrer") }
        },
        dismissButton = { TextButton(onClick = onDone) { Text("Annuler") } },
    )
}

@Composable
fun SourceEditScreen(vm: MainViewModel, id: String) {
    val data by vm.data.collectAsState()
    val config = data.sources.firstOrNull { it.id == id } ?: return
    val type = Catalog.type(config.type)
    var name by remember(id) { mutableStateOf(config.name) }
    var url by remember(id) { mutableStateOf(config.baseUrl) }
    var confirmRemove by remember { mutableStateOf(false) }
    val dirty = name != config.name || url.trim().trimEnd('/') != config.baseUrl
    Scaffold(topBar = { SuiteTopBar(config.name, onBack = { vm.back() }) }) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            SectionTitle(type?.name ?: config.type)
            SettingsCard {
                OutlinedTextField(name, { name = it }, label = { Text("Nom") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(url, { url = it }, label = { Text("Adresse du site") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                SettingsHint("Ces sites changent parfois d'adresse : mets la nouvelle ici. Par défaut : ${type?.defaultBaseUrl ?: "—"}")
                Row {
                    Button(
                        onClick = { vm.saveSource(config.copy(name = name.trim().ifBlank { config.name }, baseUrl = url.trim().trimEnd('/'))) },
                        enabled = dirty && url.startsWith("http"),
                    ) { Text("Enregistrer") }
                    Spacer(Modifier.padding(4.dp))
                    OutlinedButton(onClick = { vm.testSource(id) }, enabled = !dirty) { Text("Tester") }
                }
                vm.testResult?.let { SettingsHint(it) }
            }
            if (type != null && type.options.isNotEmpty()) {
                SectionTitle("Options")
                SettingsCard {
                    type.options.forEach { o ->
                        val on = config.options[o.key]?.toBoolean() ?: o.default
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(o.label, fontWeight = FontWeight.SemiBold)
                                SettingsHint(o.hint)
                            }
                            Switch(on, { v -> vm.saveSource(config.copy(options = config.options + (o.key to v.toString()))) })
                        }
                    }
                }
            }
            if (type?.hasLogin == true) {
                SectionTitle("Compte")
                SettingsCard {
                    SettingsHint("Facultatif. Connecte-toi sur le site (ou passe sa vérification anti-robot) : Grimoire réutilise la session.")
                    OutlinedButton(onClick = { vm.open(Screen.Login(id)) }) { Text("Ouvrir le site pour se connecter") }
                }
            }
            SectionTitle("Supprimer")
            SettingsCard {
                SettingsHint("Ta bibliothèque et tes lectures sont gardées ; elles reviennent si tu rajoutes la source.")
                OutlinedButton(onClick = { confirmRemove = true }) { Text("Supprimer la source") }
            }
            Spacer(Modifier.height(32.dp))
        }
    }
    if (confirmRemove) {
        ConfirmDialog("Supprimer ${config.name} ?", null, "Supprimer", onConfirm = { vm.removeSource(id) }, onDismiss = { confirmRemove = false }, destructive = true)
    }
}

/**
 * The site in a WebView, with the device's own browser identity: its cookies (login, anti-robot
 * check) are shared with Grimoire. Back goes back in the site; if the page does not get through
 * on the reader, the site can be opened in the browser instead.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun LoginScreen(vm: MainViewModel, id: String) {
    val config = vm.data.value.sources.firstOrNull { it.id == id } ?: return
    val context = LocalContext.current
    var view by remember { mutableStateOf<WebView?>(null) }
    var progress by remember { mutableFloatStateOf(0f) }
    var current by remember { mutableStateOf(config.baseUrl) }
    DisposableEffect(Unit) { onDispose { CookieManager.getInstance().flush() } }
    BackHandler { if (view?.canGoBack() == true) view?.goBack() else vm.back() }
    Scaffold(topBar = {
        SuiteTopBar("Connexion · ${config.name}", onBack = { vm.back() }) {
            IconButton(onClick = { view?.reload() }) { Icon(Icons.Default.Refresh, "Recharger") }
            IconButton(onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(current))) }) {
                Icon(Icons.AutoMirrored.Filled.OpenInNew, "Ouvrir dans le navigateur")
            }
            TextButton(onClick = { vm.back() }) { Text("Terminé") }
        }
    }) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            SettingsHint(
                "Connecte-toi ou passe la vérification, puis touche Terminé. Si la page reste bloquée, touche ↻ ; " +
                    "en dernier recours ↗ ouvre le site dans le navigateur (la connexion n'y est pas partagée avec Grimoire).",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )
            if (progress in 0.01f..0.99f) {
                if (LocalEInk.current) Text("Chargement… ${(progress * 100).toInt()} %", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 16.dp))
                else LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
            }
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        siteSettings()
                        webViewClient = object : WebViewClient() {
                            override fun onPageStarted(v: WebView, url: String, favicon: android.graphics.Bitmap?) {
                                current = url
                            }
                        }
                        webChromeClient = object : PopupChromeClient() {
                            override fun onProgressChanged(v: WebView, newProgress: Int) {
                                progress = newProgress / 100f
                            }
                        }
                        loadUrl(config.baseUrl)
                        view = this
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
