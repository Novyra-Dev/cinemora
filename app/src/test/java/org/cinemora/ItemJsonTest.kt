package org.cinemora
import org.cinemora.core.importer.ItemJson
import org.junit.Assert.*
import org.junit.Test

class ItemJsonTest {
    @Test fun singleObject() {
        val r = ItemJson.parse("""{"title":"Heat","year":1995,"genres":"Crime, Drama"}""")
        assertEquals(1, r.size)
        assertEquals("Heat", r[0].title); assertEquals(1995, r[0].year)
        assertEquals(listOf("Crime", "Drama"), r[0].genres)
    }
    @Test fun listAndItemsWrapper() {
        assertEquals(2, ItemJson.parse("""[{"title":"A"},{"title":"B"}]""").size)
        assertEquals(2, ItemJson.parse("""{"items":[{"name":"A"},{"name":"B"}]}""").size)
    }
    @Test fun yearFromDate() = assertEquals(2019, ItemJson.parse("""{"title":"X","year":"2019-05-01"}""")[0].year)
    @Test fun missingTitleIsKeptAsNull() = assertNull(ItemJson.parse("""[{"year":2000}]""")[0].title)
    @Test fun seasonsFromPlainNumbers() {
        val s = ItemJson.parse("""{"title":"S","seasons":[7,13]}""")[0].seasons
        assertEquals(listOf(1, 2), s.map { it.number })
        assertEquals(listOf(7, 13), s.map { it.episodes.size })
    }
    @Test fun seasonsWithEpisodeTitles() {
        val s = ItemJson.parse("""{"title":"S","seasons":[{"number":2,"episodes":[{"number":1,"title":"Pilot"}]}]}""")[0].seasons
        assertEquals(2, s[0].number); assertEquals("Pilot", s[0].episodes[0].title)
    }
    @Test fun bomIsIgnored() = assertEquals(1, ItemJson.parse("\uFEFF{\"title\":\"A\"}").size)
    @Test fun invalidJsonThrows() { assertThrows(IllegalArgumentException::class.java) { ItemJson.parse("{oops") } }
    @Test fun nonObjectItemThrows() { assertThrows(IllegalArgumentException::class.java) { ItemJson.parse("[1,2]") } }
    @Test fun tooManyEpisodesThrows() { assertThrows(IllegalArgumentException::class.java) { ItemJson.parse("""{"title":"S","seasons":[5000]}""") } }
}
