package com.leaf.leaftv

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashGuard.install(this)
        val shared = if (intent?.action == android.content.Intent.ACTION_SEND)
            intent.getStringExtra(android.content.Intent.EXTRA_TEXT) ?: "" else ""
        setContent { TvScreen(shared) }
    }
}

private fun channelToJson(c: Channel) = JSONObject().apply {
    put("id", c.id); put("name", c.name); put("category", c.category); put("description", c.description)
    put("siteUrl", c.siteUrl); put("streamUrl", c.streamUrl); put("favorite", c.favorite)
    put("lastWatched", c.lastWatched); put("note", c.note); put("starter", c.starter)
    put("toWatch", c.toWatch); put("watchCount", c.watchCount)
}
private fun channelFromJson(o: JSONObject) = Channel(
    o.optString("id", "ch-${System.nanoTime()}"), o.optString("name", "Sans nom"),
    o.optString("category", "Personnel"), o.optString("description"), o.optString("siteUrl"),
    o.optString("streamUrl"), o.optBoolean("favorite"), o.optLong("lastWatched"),
    o.optString("note"), o.optBoolean("starter"), o.optBoolean("toWatch"), o.optInt("watchCount")
)
private fun programmeToJson(p: Programme) = JSONObject().apply {
    put("id", p.id); put("title", p.title); put("channel", p.channel); put("day", p.day)
    put("time", p.time); put("note", p.note); put("done", p.done)
}
private fun programmeFromJson(o: JSONObject) = Programme(
    o.optString("id", "p-${System.nanoTime()}"), o.optString("title"), o.optString("channel"),
    o.optString("day", "Tous les jours"), o.optString("time"), o.optString("note"), o.optBoolean("done")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TvScreen(sharedText: String) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("leaftv_v2", Context.MODE_PRIVATE) }
    // Ancien format 0.1.0 : "leaftv_library" / "entries" (ensemble de textes) — relu exactement, jamais effacé.
    val legacyPrefs = remember { context.getSharedPreferences("leaftv_library", Context.MODE_PRIVATE) }

    fun loadChannels(): List<Channel> {
        val saved = try {
            val arr = JSONArray(prefs.getString("channels", "[]"))
            (0 until arr.length()).map { channelFromJson(arr.getJSONObject(it)) }
        } catch (_: Exception) { emptyList() }
        var all = mergeChannels(saved, StarterChannels)
        val legacy = legacyPrefs.getStringSet("entries", emptySet()) ?: emptySet()
        if (legacy.isNotEmpty() && !prefs.getBoolean("legacyImported", false)) {
            val imported = legacy.map { entry ->
                val isUrl = entry.startsWith("http")
                Channel("legacy-${normalizeText(entry).hashCode()}", if (isUrl) "Flux personnel" else entry,
                    "Personnel", "Repris de ta bibliothèque LeafTV 0.1.0.",
                    siteUrl = if (isUrl) entry else "", streamUrl = if (isUrl) entry else "")
            }
            all = mergeChannels(all, imported)
            prefs.edit().putBoolean("legacyImported", true).apply()
        }
        return all
    }
    fun loadProgrammes(): List<Programme> = try {
        val arr = JSONArray(prefs.getString("programmes", "[]"))
        (0 until arr.length()).map { programmeFromJson(arr.getJSONObject(it)) }
    } catch (_: Exception) { emptyList() }

    var channels by remember { mutableStateOf(loadChannels()) }
    var programmes by remember { mutableStateOf(loadProgrammes()) }
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Toutes") }
    var playing by remember { mutableStateOf<Channel?>(null) }
    var status by remember { mutableStateOf("48 chaînes de départ avec leurs sites officiels. Ajoute tes flux autorisés, ton guide et tes favoris.") }
    var dark by remember { mutableStateOf(prefs.getBoolean("dark", false)) }
    var colorName by remember { mutableStateOf(prefs.getString("color", "Orange TV") ?: "Orange TV") }
    var showSettings by remember { mutableStateOf(false) }
    var confirmClearHistory by remember { mutableStateOf(false) }
    var calm by remember { mutableStateOf(prefs.getBoolean("calm", false)) }
    var sort by remember { mutableStateOf(prefs.getString("sort", "Favoris d'abord") ?: "Favoris d'abord") }
    var limit by remember { mutableIntStateOf(60) }
    var editingNoteId by remember { mutableStateOf<String?>(null) }
    var noteDraft by remember { mutableStateOf("") }
    var guideFilter by remember { mutableStateOf("Tout le guide") }
    val todayName = remember { frenchDayName(java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK)) }
    // Formulaires
    var newName by remember { mutableStateOf("") }
    var newUrl by remember { mutableStateOf(if (sharedText.startsWith("http")) sharedText else "") }
    var newCategory by remember { mutableStateOf("Personnel") }
    var progTitle by remember { mutableStateOf("") }
    var progChannel by remember { mutableStateOf("") }
    var progDay by remember { mutableStateOf("Tous les jours") }
    var progTime by remember { mutableStateOf("20:00") }

    fun saveChannels(list: List<Channel>) {
        channels = list
        val arr = JSONArray(); list.forEach { arr.put(channelToJson(it)) }
        prefs.edit().putString("channels", arr.toString()).apply()
    }
    fun saveProgrammes(list: List<Programme>) {
        programmes = list
        val arr = JSONArray(); list.forEach { arr.put(programmeToJson(it)) }
        prefs.edit().putString("programmes", arr.toString()).apply()
    }
    fun touch(ch: Channel) = saveChannels(channels.map {
        if (it.id == ch.id) it.copy(lastWatched = System.currentTimeMillis(), watchCount = it.watchCount + 1) else it
    })

    val exportPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) try {
            val root = JSONObject().put("app", "LeafTV").put("version", 3)
                .put("channels", JSONArray().also { a -> channels.forEach { a.put(channelToJson(it)) } })
                .put("programmes", JSONArray().also { a -> programmes.forEach { a.put(programmeToJson(it)) } })
            context.contentResolver.openOutputStream(uri)?.use { it.write(root.toString(2).toByteArray()) }
            status = "Export JSON terminé : ${channels.size} chaînes, ${programmes.size} programmes."
        } catch (e: Exception) { status = "Export impossible : ${e.message}" }
    }
    val m3uExportPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/x-mpegurl")) { uri ->
        if (uri != null) {
            val snapshot = channels
            Thread {
                val ok = try { context.contentResolver.openOutputStream(uri)?.use { it.write(exportM3u(snapshot).toByteArray()) }; true }
                    catch (_: Exception) { false }
                android.os.Handler(android.os.Looper.getMainLooper()).post {
                    status = if (ok) "Playlist M3U exportée : ${snapshot.count { it.streamUrl.isNotBlank() }} flux personnels." else "Export M3U impossible."
                }
            }.start()
        }
    }
    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            status = "Lecture du fichier en arrière-plan…"
            Thread {
            try {
            val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
            android.os.Handler(android.os.Looper.getMainLooper()).post {
            when {
                text.trimStart().startsWith("#EXTM3U") || text.contains("#EXTINF") -> {
                    val imported = parseM3u(text)
                    saveChannels(mergeChannels(channels, imported))
                    status = "Playlist M3U importée : ${imported.size} flux ajoutés (les doublons sont ignorés)."
                }
                else -> {
                    val root = JSONObject(text)
                    val chArr = root.optJSONArray("channels") ?: JSONArray()
                    val prArr = root.optJSONArray("programmes") ?: JSONArray()
                    saveChannels(mergeChannels(channels, (0 until chArr.length()).map { channelFromJson(chArr.getJSONObject(it)) }))
                    val known = programmes.map { it.id }.toSet()
                    saveProgrammes(programmes + (0 until prArr.length()).map { programmeFromJson(prArr.getJSONObject(it)) }.filter { it.id !in known })
                    status = "Import JSON terminé, sans écraser tes données."
                }
            }
            }
            } catch (_: Exception) {
                android.os.Handler(android.os.Looper.getMainLooper()).post { status = "Fichier illisible : JSON LeafTV ou playlist M3U attendu." }
            }
            }.start()
        }
    }

    val visibleAll = remember(channels, query, category, sort) { sortChannels(filterChannels(channels, query, category), sort) }
    LaunchedEffect(query, category, calm) { limit = if (calm) 24 else 60 }
    val visible = visibleAll.take(limit)
    val primary = LeafPalette.firstOrNull { it.first == colorName }?.second ?: Color(0xFFE76F51)

    LeafTheme(primary, dark) {
        Scaffold(topBar = { CenterAlignedTopAppBar(title = { Text("LeafTV", fontWeight = FontWeight.Bold) }) }) { pad ->
            LazyColumn(
                Modifier.fillMaxSize().padding(pad).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 12.dp)
            ) {
                item {
                    Text("📺 Chaînes, guide et replay autorisé", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("${channels.size} chaînes • ${channels.count { it.favorite }} favoris • ${channels.count { it.toWatch }} à voir • ${programmes.size} programmes. " +
                        "Les sites officiels s'ouvrent chez le diffuseur ; seuls les flux que tu ajoutes se lisent ici.")
                }
                item { CrashJournalSection(context) }
                item { SearchField(query, { query = it }, "Rechercher une chaîne, une catégorie, un mot…") }
                item { ChipRow(TvCategories, category) { category = it } }
                item { ChipRow(listOf("Favoris d'abord", "Nom", "Plus regardées", "Récemment regardées"), sort) { sort = it; prefs.edit().putString("sort", it).apply() } }
                item {
                    ActionRow(listOf(
                        "🎲 Chaîne au hasard" to {
                            val pool = visible.ifEmpty { channels }
                            if (pool.isNotEmpty()) {
                                val pick = pool[Random.nextInt(pool.size)]; category = "Toutes"; query = pick.name
                                status = "Au hasard : ${pick.name} (${pick.category})."
                            }
                        },
                        "Importer M3U / JSON" to { importPicker.launch(arrayOf("*/*")) },
                        "Exporter JSON" to { exportPicker.launch("LeafTV.json") },
                        "Exporter mes flux (M3U)" to { m3uExportPicker.launch("LeafTV-flux.m3u") },
                        "Réglages" to { showSettings = !showSettings }
                    ))
                }
                if (showSettings) item {
                    ElevatedCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SectionTitle("Personnalisation")
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = !dark, onClick = { dark = false; prefs.edit().putBoolean("dark", false).apply() }, label = { Text("Clair") })
                                FilterChip(selected = dark, onClick = { dark = true; prefs.edit().putBoolean("dark", true).apply() }, label = { Text("Sombre") })
                            }
                            ChipRow(LeafPalette.map { it.first }, colorName) {
                                colorName = it; prefs.edit().putString("color", it).apply()
                            }
                            CalmChip(calm) { calm = it; prefs.edit().putBoolean("calm", it).apply() }
                            OutlinedButton(onClick = { confirmClearHistory = true }) { Text("Effacer l'historique de visionnage") }
                            Text("Version 0.3.0 — données locales uniquement, aucun compte, aucun suivi.", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                playing?.let { ch ->
                    item {
                        ElevatedCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SectionTitle("Lecture : ${ch.name}")
                                var videoRef by remember(ch.id) { mutableStateOf<VideoView?>(null) }
                                DisposableEffect(ch.id) { onDispose { try { videoRef?.stopPlayback() } catch (_: Exception) { } } }
                                AndroidView(factory = { ctx ->
                                    VideoView(ctx).apply { videoRef = this
                                        setMediaController(MediaController(ctx).also { it.setAnchorView(this) })
                                        setVideoURI(Uri.parse(ch.streamUrl))
                                        setOnPreparedListener { it.start() }
                                        setOnErrorListener { _, _, _ -> status = "Flux illisible ici : essaie « Ouvrir à l'extérieur »."; true }
                                    }
                                }, modifier = Modifier.fillMaxWidth().height(220.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { openExternal(context, ch.streamUrl) }) { Text("Ouvrir à l'extérieur") }
                                    TextButton(onClick = { playing = null }) { Text("Fermer le lecteur") }
                                }
                            }
                        }
                    }
                }
                item { SectionTitle("Chaînes (${visible.size} / ${visibleAll.size})") }
                if (visible.isEmpty()) item { Text("Aucune chaîne dans cette vue. Change de catégorie ou efface la recherche.") }
                items(visible, key = { it.id }) { ch ->
                    ElevatedCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(ch.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                TextButton(onClick = {
                                    saveChannels(channels.map { if (it.id == ch.id) it.copy(favorite = !it.favorite) else it })
                                }) { Text(if (ch.favorite) "★ Favori" else "☆ Favori") }
                            }
                            Text("${ch.category} • ${ch.description}" + if (ch.watchCount > 0) " • regardée ${ch.watchCount}×" else "", style = MaterialTheme.typography.bodySmall)
                            if (ch.note.isNotBlank()) Text("Note : ${ch.note}", style = MaterialTheme.typography.bodySmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (ch.streamUrl.isNotBlank()) Button(onClick = { playing = ch; touch(ch) }) { Text("▶ Regarder") }
                                if (ch.siteUrl.isNotBlank()) OutlinedButton(onClick = {
                                    touch(ch)
                                    if (!openExternal(context, ch.siteUrl)) status = "Impossible d'ouvrir le site officiel."
                                }) { Text("Site / replay officiel") }
                                TextButton(onClick = {
                                    saveChannels(channels.map { if (it.id == ch.id) it.copy(toWatch = !it.toWatch) else it })
                                }) { Text(if (ch.toWatch) "✓ À voir" else "À voir") }
                                TextButton(onClick = { editingNoteId = if (editingNoteId == ch.id) null else ch.id; noteDraft = ch.note }) { Text("Note") }
                                TextButton(onClick = { shareText(context, ch.name, "${ch.name} — ${ch.siteUrl.ifBlank { ch.streamUrl }}") }) { Text("Partager") }
                                if (!ch.starter) TextButton(onClick = {
                                    saveChannels(channels.filterNot { it.id == ch.id }); status = "${ch.name} retirée."
                                }) { Text("Retirer") }
                            }
                            if (editingNoteId == ch.id) {
                                OutlinedTextField(noteDraft, { noteDraft = it }, Modifier.fillMaxWidth(), label = { Text("Ta note sur ${ch.name}") })
                                Button(onClick = {
                                    saveChannels(channels.map { if (it.id == ch.id) it.copy(note = noteDraft.trim()) else it })
                                    editingNoteId = null; status = "Note enregistrée pour ${ch.name}."
                                }) { Text("Enregistrer la note") }
                            }
                        }
                    }
                }
                item { MoreButton(visible.size, visibleAll.size, calm) { limit += if (calm) 24 else 60 } }
                item {
                    ElevatedCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SectionTitle("Ajouter ma chaîne ou mon flux autorisé")
                            OutlinedTextField(newName, { newName = it }, Modifier.fillMaxWidth(), label = { Text("Nom de la chaîne") }, singleLine = true)
                            OutlinedTextField(newUrl, { newUrl = it }, Modifier.fillMaxWidth(), label = { Text("Lien du flux (m3u8/mp4) ou du site") }, singleLine = true)
                            ChipRow(listOf("Personnel", "Info", "Sport", "Cinéma & Séries", "Musique", "International"), newCategory) { newCategory = it }
                            Button(onClick = {
                                val name = newName.trim(); val url = newUrl.trim()
                                if (name.isEmpty()) { status = "Donne un nom à la chaîne."; return@Button }
                                if (url.isNotBlank() && channels.any { it.streamUrl == url || it.siteUrl == url }) {
                                    status = "Ce lien est déjà dans ta bibliothèque."; return@Button
                                }
                                val isStream = url.contains(".m3u8") || url.contains(".mp4") || url.contains(".ts")
                                saveChannels(mergeChannels(channels, listOf(Channel(
                                    "user-${System.currentTimeMillis()}", name, newCategory,
                                    "Chaîne ajoutée par toi.", siteUrl = if (isStream) "" else url,
                                    streamUrl = if (isStream) url else ""))))
                                newName = ""; newUrl = ""; status = "$name ajoutée à ta bibliothèque."
                            }, modifier = Modifier.fillMaxWidth()) { Text("Ajouter la chaîne") }
                        }
                    }
                }
                item { SectionTitle("Mon guide des programmes (${programmes.size}) — aujourd'hui : $todayName") }
                item { ChipRow(listOf("Tout le guide", "Aujourd'hui", "Pas encore vus"), guideFilter) { guideFilter = it } }
                item {
                    ElevatedCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Note tes rendez-vous télé : émission, chaîne, jour et heure. Tout reste sur ton téléphone.")
                            OutlinedTextField(progTitle, { progTitle = it }, Modifier.fillMaxWidth(), label = { Text("Émission") }, singleLine = true)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(progChannel, { progChannel = it }, Modifier.weight(1f), label = { Text("Chaîne") }, singleLine = true)
                                OutlinedTextField(progTime, { progTime = it }, Modifier.weight(1f), label = { Text("Heure (20:00)") }, singleLine = true)
                            }
                            ChipRow(listOf("Tous les jours", "Lundi", "Mardi", "Mercredi", "Jeudi", "Vendredi", "Samedi", "Dimanche"), progDay) { progDay = it }
                            Button(onClick = {
                                if (progTitle.isBlank()) { status = "Donne le nom de l'émission."; return@Button }
                                saveProgrammes(sortProgrammes(programmes + Programme(
                                    "p-${System.currentTimeMillis()}", progTitle.trim(), progChannel.trim(), progDay, progTime.trim())))
                                progTitle = ""; status = "Programme ajouté à ton guide."
                            }, modifier = Modifier.fillMaxWidth()) { Text("Ajouter au guide") }
                        }
                    }
                }
                items(when (guideFilter) {
                    "Aujourd'hui" -> programmesForDay(programmes, todayName)
                    "Pas encore vus" -> sortProgrammes(programmes.filter { !it.done })
                    else -> sortProgrammes(programmes)
                }, key = { it.id }) { prog ->
                    ElevatedCard(Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) {
                                Text("${prog.time} • ${prog.title}", fontWeight = FontWeight.SemiBold)
                                Text("${prog.day} sur ${prog.channel.ifBlank { "chaîne à préciser" }}", style = MaterialTheme.typography.bodySmall)
                            }
                            TextButton(onClick = {
                                saveProgrammes(programmes.map { if (it.id == prog.id) it.copy(done = !it.done) else it })
                            }) { Text(if (prog.done) "✓ Vu" else "Marquer vu") }
                            TextButton(onClick = { saveProgrammes(programmes.filterNot { it.id == prog.id }) }) { Text("Retirer") }
                        }
                    }
                }
                item { Text(status, style = MaterialTheme.typography.bodySmall) }
            }
            if (confirmClearHistory) ConfirmDialog(
                "Effacer l'historique ?", "Les dates de dernier visionnage seront effacées. Chaînes et favoris restent.",
                "Effacer", { saveChannels(channels.map { it.copy(lastWatched = 0) }); confirmClearHistory = false },
                { confirmClearHistory = false })
        }
    }
}
