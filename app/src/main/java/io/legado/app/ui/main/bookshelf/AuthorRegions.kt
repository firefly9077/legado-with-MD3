package io.legado.app.ui.main.bookshelf

internal fun shelfAuthor(raw: String): String? = raw.trim().takeUnless {
    it.isEmpty() || it == "未知" || it == "未知作者" || it == "佚名" || it.equals("unknown", true)
}

internal data class AuthorRegion(val first: Int, val size: Int, val color: Int)
internal data class AuthorCell(val region: AuthorRegion, val label: Boolean)

/** 同一作者跨行相连时共用数量和颜色。实际不接壤的两段各有一个标签。 */
internal fun authorRegions(
    names: List<String?>,
    columns: Int,
    panels: Set<Int> = emptySet(),
): List<AuthorCell?> {
    require(columns > 0)
    val physical = IntArray(names.size) { it }
    val logical = physical.copyOf()
    fun root(parent: IntArray, start: Int): Int {
        var i = start
        while (parent[i] != i) {
            parent[i] = parent[parent[i]]
            i = parent[i]
        }
        return i
    }
    fun join(parent: IntArray, i: Int, j: Int) {
        val a = root(parent, i)
        val b = root(parent, j)
        parent[maxOf(a, b)] = minOf(a, b)
    }
    var start = 0
    for (i in names.indices) {
        if (i in panels) {
            start = i + 1
            continue
        }
        val name = names[i] ?: continue
        if (i > start && names[i - 1] == name) {
            join(logical, i, i - 1)
            if ((i - start) % columns != 0) join(physical, i, i - 1)
        }
        if (i - start >= columns && names[i - columns] == name) {
            join(logical, i, i - columns)
            join(physical, i, i - columns)
        }
    }
    val counts = IntArray(names.size)
    for (i in names.indices) if (names[i] != null) counts[root(logical, i)]++
    val regions = arrayOfNulls<AuthorRegion>(names.size)
    var color = 0
    return List(names.size) { i ->
        if (names[i] == null) return@List null
        val first = root(logical, i)
        val region = regions[first] ?: AuthorRegion(first, counts[first], color).also {
            regions[first] = it
            if (it.size >= 2) color = 1 - color
        }
        AuthorCell(region, root(physical, i) == i)
    }
}

internal data class AuthorPlacement(val indices: List<Int>, val matched: Int)

/** 固定原网格位置选锚点，多选时不让本批次互相充当旧书。 */
internal fun authorPlacement(
    authors: List<String?>,
    columns: Int,
    selected: List<Boolean>,
    arrivals: List<Long>,
): AuthorPlacement {
    require(authors.size == selected.size && authors.size == arrivals.size)
    val cells = authorRegions(authors.mapIndexed { i, name -> if (selected[i]) null else name }, columns)
    val anchors = mutableMapOf<String, Int>()
    for (i in authors.indices) {
        val region = cells[i]?.region ?: continue
        val name = authors[i] ?: continue
        val old = anchors[name]
        if (old == null || region.size > cells[old]!!.region.size ||
            (region.size == cells[old]!!.region.size && arrivals[i] > arrivals[old])
        ) anchors[name] = i
    }
    val insertions = mutableMapOf<Int, MutableList<Int>>()
    val moved = BooleanArray(authors.size)
    for (i in authors.indices) {
        if (!selected[i]) continue
        val anchor = anchors[authors[i]] ?: continue
        insertions.getOrPut(anchor) { mutableListOf() }.add(i)
        moved[i] = true
    }
    val indices = buildList(authors.size) {
        for (i in authors.indices) {
            insertions[i]?.let { addAll(it) }
            if (!moved[i]) add(i)
        }
    }
    return AuthorPlacement(indices, moved.count { it })
}
