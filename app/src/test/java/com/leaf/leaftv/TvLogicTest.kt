package com.leaf.leaftv
import org.junit.Assert.*
import org.junit.Test
class TvLogicTest {
 @Test fun starterCatalogue() { assertEquals(30, StarterChannels.size); assertTrue(StarterChannels.all { it.siteUrl.startsWith("https://") }); assertEquals(30, StarterChannels.map { it.id }.distinct().size) }
 @Test fun parseM3u() { val list = parseM3u("#EXTM3U\n#EXTINF:-1 group-title=\"Info\",Ma Chaîne\nhttps://exemple.fr/flux.m3u8\n#EXTINF:-1,Autre\nhttps://exemple.fr/a.mp4\n")
   assertEquals(2, list.size); assertEquals("Ma Chaîne", list[0].name); assertEquals("Info", list[0].category); assertTrue(list[1].streamUrl.endsWith(".mp4")) }
 @Test fun filterAndMerge() { val fav = StarterChannels[0].copy(favorite = true)
   assertEquals(1, filterChannels(listOf(fav) + StarterChannels.drop(1), "", "Favoris").size)
   assertTrue(filterChannels(StarterChannels, "arte culture", "Toutes").any { it.id == "arte" })
   assertEquals(30, mergeChannels(StarterChannels, StarterChannels).size) }
 @Test fun programmeSort() { val sorted = sortProgrammes(listOf(
   Programme("2","B","TF1","Mardi","20:00"), Programme("1","A","TF1","Lundi","21:00"), Programme("3","C","TF1","Lundi","19:00")))
   assertEquals(listOf("3","1","2"), sorted.map { it.id }) }
 @Test fun accentsSearch() { assertTrue(matchesQuery("equipe sport", "L'Équipe", "Sport")) }
}
