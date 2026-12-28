package io.legado.app.ui.main.bookshelf

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthorRegionsTest {
    private fun names(s: String) = s.map { if (it == '-') null else it.toString() }
    private fun place(s: String, picked: Set<Int>, ranks: List<Long> = List(s.length) { 0L }) =
        authorPlacement(names(s), 4, s.indices.map { it in picked }, ranks)

    @Test fun splitAtRowEndKeepsBothTagsAndSkipsSingletons() {
        val cells = authorRegions(names("abcc" + "cdde"), 4)
        assertEquals(listOf(2, 3, 4, 5, 6), cells.indices.filter { cells[it]!!.region.size > 1 })
        assertEquals(listOf(2, 4, 5), cells.indices.filter { cells[it]!!.region.size > 1 && cells[it]!!.label })
        assertEquals(cells[2]!!.region, cells[4]!!.region)
    }

    @Test fun physicalAndWrappedBlocksAlternateByFirstBook() {
        val cells = authorRegions(names("aaab" + "bbbb" + "bccc" + "cddd"), 4)
        assertEquals("0001111110000111", cells.joinToString("") { it!!.region.color.toString() })
        assertEquals(listOf(0, 3, 9, 12, 13), cells.indices.filter { cells[it]!!.label })
    }

    @Test fun isolatedAndUnknownDoNotMatch() {
        listOf(" ", "未知", "佚名", "未知作者", "unknown").forEach { assertNull(shelfAuthor(it)) }
        assertEquals("雨", shelfAuthor(" 雨 "))
        val result = place("-b-a", setOf(0, 2, 3))
        assertEquals(0, result.matched)
        assertEquals(listOf(0, 1, 2, 3), result.indices)
    }

    @Test fun newestInLargestRegionWinsEvenWhenSingletonIsNewer() {
        val result = place("aabcaefa", setOf(7), listOf(2, 8, 0, 0, 10, 0, 0, 20))
        // 4 与 0 垂直相邻，属于同一个区域。
        assertEquals(listOf(0, 1, 2, 3, 7, 4, 5, 6), result.indices)
        val isolated = place("aabcdeaa", setOf(7), listOf(2, 8, 0, 0, 0, 0, 10, 20))
        assertEquals(listOf(0, 7, 1, 2, 3, 4, 5, 6), isolated.indices)
    }

    @Test fun tiesChooseLatestAndLegacyFallsBackToFirst() {
        assertEquals(listOf(0, 1, 4, 2, 3), place("abaca", setOf(4), listOf(1, 2, 3, 4, 5)).indices)
        assertEquals(listOf(4, 0, 1, 2, 3), place("abaca", setOf(4)).indices)
    }

    @Test fun multiSelectIsStableAndNeverUsesAnotherSelectedAnchor() {
        val result = place("abcdabax", setOf(4, 5, 6, 7))
        assertEquals(listOf(4, 6, 0, 5, 1, 2, 3, 7), result.indices)
        assertEquals(3, result.matched)
        assertEquals(0, place("aa", setOf(0, 1)).matched)
    }

    @Test fun fullRowPanelResetsColumnAlignment() {
        val result = authorRegions(names("a--a--a"), 3, setOf(2))
        assertEquals(1, result[0]!!.region.size)
        assertEquals(2, result[3]!!.region.size)
        assertTrue(result[3]!!.label)
    }
}
