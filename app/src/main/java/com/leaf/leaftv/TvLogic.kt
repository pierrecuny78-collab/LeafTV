package com.leaf.leaftv

data class Channel(
    val id: String, val name: String, val category: String, val description: String,
    val siteUrl: String = "", val streamUrl: String = "", val favorite: Boolean = false,
    val lastWatched: Long = 0L, val note: String = "", val starter: Boolean = false
)

data class Programme(
    val id: String, val title: String, val channel: String, val day: String,
    val time: String, val note: String = "", val done: Boolean = false
)

/** Catalogue de départ : noms de chaînes et sites officiels uniquement, aucun flux redistribué. */
val StarterChannels = listOf(
    Channel("tf1", "TF1", "Généraliste", "Grande chaîne généraliste : séries, divertissement, info.", "https://www.tf1.fr", starter = true),
    Channel("france2", "France 2", "Généraliste", "Service public : info, magazines, fiction.", "https://www.france.tv/france-2", starter = true),
    Channel("france3", "France 3", "Régions", "Service public régional et national.", "https://www.france.tv/france-3", starter = true),
    Channel("canalplus", "Canal+", "Cinéma & Séries", "Cinéma, séries et sport (abonnement).", "https://www.canalplus.com", starter = true),
    Channel("france5", "France 5", "Documentaire", "Documentaires, santé, société, C dans l'air.", "https://www.france.tv/france-5", starter = true),
    Channel("m6", "M6", "Généraliste", "Divertissement, cuisine, immobilier.", "https://www.m6.fr", starter = true),
    Channel("arte", "Arte", "Culture", "Culture franco-allemande, cinéma, documentaires.", "https://www.arte.tv/fr", starter = true),
    Channel("c8", "C8", "Divertissement", "Talk-shows et divertissement.", "https://www.canalplus.com/c8", starter = true),
    Channel("w9", "W9", "Divertissement", "Séries, musique, sport.", "https://www.6play.fr/w9", starter = true),
    Channel("tmc", "TMC", "Divertissement", "Quotidien, séries, films.", "https://www.tf1.fr/tmc", starter = true),
    Channel("tfx", "TFX", "Jeunesse", "Téléréalité, séries jeunesse.", "https://www.tf1.fr/tfx", starter = true),
    Channel("nrj12", "NRJ 12", "Musique", "Musique, séries, magazines.", "https://www.nrj-play.fr/nrj12", starter = true),
    Channel("lcp", "LCP", "Politique", "Chaîne parlementaire : débats et institutions.", "https://lcp.fr", starter = true),
    Channel("france4", "France 4", "Jeunesse", "Animation et programmes jeunesse du service public.", "https://www.france.tv/france-4", starter = true),
    Channel("bfmtv", "BFMTV", "Info", "Information en continu.", "https://www.bfmtv.com", starter = true),
    Channel("cnews", "CNews", "Info", "Information et débats en continu.", "https://www.cnews.fr", starter = true),
    Channel("lci", "LCI", "Info", "Chaîne info du groupe TF1.", "https://www.tf1info.fr", starter = true),
    Channel("franceinfo", "Franceinfo", "Info", "Info en continu du service public.", "https://www.franceinfo.fr", starter = true),
    Channel("cstar", "CStar", "Musique", "Clips, concerts, séries.", "https://www.canalplus.com/cstar", starter = true),
    Channel("gulli", "Gulli", "Jeunesse", "Dessins animés et programmes famille.", "https://www.gulli.fr", starter = true),
    Channel("tf1sf", "TF1 Séries Films", "Cinéma & Séries", "Séries et films en continu.", "https://www.tf1.fr/tf1-series-films", starter = true),
    Channel("lequipe", "L'Équipe", "Sport", "Sport en direct et magazines.", "https://www.lequipe.fr/tv", starter = true),
    Channel("6ter", "6ter", "Famille", "Séries familiales, documentaires.", "https://www.6play.fr/6ter", starter = true),
    Channel("rmcstory", "RMC Story", "Documentaire", "Histoire, enquêtes, documentaires.", "https://www.rmcbfmplay.com", starter = true),
    Channel("rmcdecouverte", "RMC Découverte", "Documentaire", "Science, mécanique, exploration.", "https://www.rmcbfmplay.com", starter = true),
    Channel("cherie25", "Chérie 25", "Famille", "Séries, téléfilms, magazines.", "https://www.nrj-play.fr/cherie25", starter = true),
    Channel("franceo", "France Ô / Outre-mer", "Régions", "Programmes d'outre-mer du service public.", "https://www.france.tv", starter = true),
    Channel("tv5monde", "TV5Monde", "International", "Francophonie mondiale, info et culture.", "https://www.tv5monde.com", starter = true),
    Channel("euronews", "Euronews", "International", "Info européenne en plusieurs langues.", "https://fr.euronews.com", starter = true),
    Channel("dw", "DW (Deutsche Welle)", "International", "Chaîne internationale allemande, programmes en français.", "https://www.dw.com/fr", starter = true)
)

val TvCategories = listOf("Toutes", "Favoris", "Récents", "Mes flux", "Généraliste", "Info", "Cinéma & Séries",
    "Documentaire", "Culture", "Divertissement", "Jeunesse", "Famille", "Musique", "Sport", "Régions",
    "Politique", "International", "Personnel")

/** Analyse une playlist M3U fournie par l'utilisateur (flux qu'il a le droit de regarder). */
fun parseM3u(text: String): List<Channel> {
    val out = mutableListOf<Channel>()
    var pendingName: String? = null
    var pendingGroup = "Personnel"
    text.lineSequence().forEach { raw ->
        val line = raw.trim()
        when {
            line.startsWith("#EXTINF", ignoreCase = true) -> {
                pendingName = line.substringAfterLast(',').trim().ifBlank { "Chaîne importée" }
                val group = Regex("""group-title="([^"]*)"""").find(line)?.groupValues?.get(1)
                pendingGroup = group?.trim()?.ifBlank { "Personnel" } ?: "Personnel"
            }
            line.startsWith("http", ignoreCase = true) -> {
                val name = pendingName ?: "Flux ${out.size + 1}"
                out += Channel(
                    id = "m3u-${normalizeText(name).replace(' ', '-')}-${out.size}",
                    name = name, category = pendingGroup,
                    description = "Flux importé depuis ta playlist M3U.", streamUrl = line
                )
                pendingName = null; pendingGroup = "Personnel"
            }
        }
    }
    return out
}

fun filterChannels(channels: List<Channel>, query: String, category: String): List<Channel> =
    channels.filter { ch ->
        val inCategory = when (category) {
            "Toutes" -> true
            "Favoris" -> ch.favorite
            "Récents" -> ch.lastWatched > 0
            "Mes flux" -> ch.streamUrl.isNotBlank()
            else -> ch.category == category
        }
        inCategory && matchesQuery(query, ch.name, ch.category, ch.description, ch.note)
    }.sortedWith(
        if (category == "Récents") compareByDescending<Channel> { it.lastWatched }
        else compareByDescending<Channel> { it.favorite }.thenBy { normalizeText(it.name) }
    )

fun mergeChannels(existing: List<Channel>, incoming: List<Channel>): List<Channel> {
    val byId = existing.associateBy { it.id }.toMutableMap()
    incoming.forEach { ch -> if (ch.id !in byId) byId[ch.id] = ch }
    return byId.values.toList()
}

fun sortProgrammes(programmes: List<Programme>): List<Programme> {
    val days = listOf("Lundi", "Mardi", "Mercredi", "Jeudi", "Vendredi", "Samedi", "Dimanche", "Tous les jours")
    return programmes.sortedWith(compareBy<Programme> { days.indexOf(it.day).let { i -> if (i < 0) 99 else i } }
        .thenBy { it.time }.thenBy { normalizeText(it.title) })
}
