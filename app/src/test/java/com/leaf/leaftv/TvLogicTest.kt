package com.leaf.leaftv
import org.junit.Assert.*
import org.junit.Test
class TvLogicTest {
 @Test fun starterCatalogue() { assertEquals(48, StarterChannels.size); assertTrue(StarterChannels.all { it.siteUrl.startsWith("https://") }); assertEquals(48, StarterChannels.map { it.id }.distinct().size) }
 @Test fun parseM3u() { val list = parseM3u("#EXTM3U\n#EXTINF:-1 group-title=\"Info\",Ma Chaîne\nhttps://exemple.fr/flux.m3u8\n#EXTINF:-1,Autre\nhttps://exemple.fr/a.mp4\n")
   assertEquals(2, list.size); assertEquals("Ma Chaîne", list[0].name); assertEquals("Info", list[0].category); assertTrue(list[1].streamUrl.endsWith(".mp4")) }
 @Test fun filterAndMerge() { val fav = StarterChannels[0].copy(favorite = true)
   assertEquals(1, filterChannels(listOf(fav) + StarterChannels.drop(1), "", "Favoris").size)
   assertTrue(filterChannels(StarterChannels, "arte culture", "Toutes").any { it.id == "arte" })
   assertEquals(48, mergeChannels(StarterChannels, StarterChannels).size) }
 @Test fun programmeSort() { val sorted = sortProgrammes(listOf(
   Programme("2","B","TF1","Mardi","20:00"), Programme("1","A","TF1","Lundi","21:00"), Programme("3","C","TF1","Lundi","19:00")))
   assertEquals(listOf("3","1","2"), sorted.map { it.id }) }
 @Test fun accentsSearch() { assertTrue(matchesQuery("equipe sport", "L'Équipe", "Sport")) }

 @Test fun toWatchSortM3uGuide() {
   val ch = listOf(Channel("a","A","Info","",streamUrl="https://x.fr/a.m3u8",toWatch=true,watchCount=3),
                   Channel("b","B","Info","",siteUrl="https://x.fr",watchCount=9))
   assertEquals(1, filterChannels(ch,"","À voir").size)
   assertEquals("b", sortChannels(ch,"Plus regardées").first().id)
   val m3u = exportM3u(ch); assertTrue(m3u.contains("a.m3u8")); assertFalse(m3u.contains("https://x.fr\n"))
   assertEquals(2, parseM3u(m3u + "#EXTINF:-1,C\nhttps://x.fr/c.mp4\n").size)
   val progs = listOf(Programme("1","A","TF1","Lundi","20:00"), Programme("2","B","M6","Tous les jours","21:00"), Programme("3","C","Arte","Mardi","20:00"))
   assertEquals(listOf("1","2"), programmesForDay(progs,"Lundi").map { it.id })
   assertEquals("Lundi", frenchDayName(2)); assertEquals("Dimanche", frenchDayName(1)) }
}
