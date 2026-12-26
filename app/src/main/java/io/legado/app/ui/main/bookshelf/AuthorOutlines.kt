package io.legado.app.ui.main.bookshelf

import android.graphics.CornerPathEffect
import android.graphics.Paint
import android.graphics.Path
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp

internal fun Modifier.authorOutlines(
    state: LazyGridState,
    entries: List<BookshelfEntry>,
    shelf: BookshelfUiState,
    color: Color,
    padding: PaddingValues,
) = drawWithCache {
    val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.dp.toPx()
        this.color = color.toArgb()
        pathEffect = CornerPathEffect(9.dp.toPx())
    }
    // LazyGrid offsets exclude content padding. Store paths relative to the first
    // visible row, so a scroll within the same window needs only a translation.
    val leftPadding = padding.calculateLeftPadding(layoutDirection).toPx()
    val paths = mutableMapOf<String, Path>()
    var geometry = IntArray(0)
    var count = -1
    onDrawWithContent {
        drawContent()
        val info = state.layoutInfo
        val visible = info.visibleItemsInfo
        val anchor = visible.firstOrNull()?.offset?.y ?: return@onDrawWithContent
        var changed = count != visible.size
        count = visible.size
        if (geometry.size < count * 7) geometry = IntArray(count * 7)
        var cursor = 0
        fun record(value: Int) {
            if (geometry[cursor] != value) {
                changed = true
                geometry[cursor] = value
            }
            cursor++
        }
        for (cell in visible) {
            record(cell.index)
            record(cell.row)
            record(cell.column)
            record(cell.offset.x)
            record(cell.offset.y - anchor)
            record(cell.size.width)
            record(cell.size.height)
        }
        if (changed) {
            val cells = visible.filter { it.row >= 0 && it.column >= 0 }
            val authors = cells.mapNotNull { cell ->
                // The optional full-width shelf header shifts book indices by one.
                val entry = (entries.getOrNull(cell.index)?.takeIf { it.key == cell.key }
                    ?: entries.getOrNull(cell.index - 1)?.takeIf { it.key == cell.key }) as? BookshelfEntry.Single
                    ?: return@mapNotNull null
                if (shelf.isBookLocked(entry.item)) return@mapNotNull null
                val name = entry.item.book.author.trim()
                if (name.isEmpty() || name == "未知" || name == "未知作者" || name == "佚名" ||
                    name.equals("unknown", true)) return@mapNotNull null
                (cell.row to cell.column) to name
            }.toMap()
            paths.clear()
            val join = info.mainAxisItemSpacing / 2f + 0.6f
            val inset = 1.2.dp.toPx()
            val rows = cells.groupBy { it.row }.mapValues { (_, items) -> items.maxOf { it.size.height } }
            for (cell in cells) {
                val r = cell.row
                val c = cell.column
                val author = authors[r to c] ?: continue
                val dir = if (layoutDirection == androidx.compose.ui.unit.LayoutDirection.Rtl) -1 else 1
                val left = authors[r to (c - dir)] == author
                val right = authors[r to (c + dir)] == author
                val top = authors[(r - 1) to c] == author
                val bottom = authors[(r + 1) to c] == author
                if (!left && !right && !top && !bottom) continue
                val x = cell.offset.x.toFloat()
                val y = (cell.offset.y - anchor).toFloat()
                val part = Path().apply {
                    addRect(
                        x + if (left) -join else inset,
                        y + if (top) -join else inset,
                        x + cell.size.width + if (right) join else -inset,
                        y + rows.getValue(r) + if (bottom) join else -inset,
                        Path.Direction.CW
                    )
                }
                paths.getOrPut(author) { Path() }.op(part, Path.Op.UNION)
            }
        }
        translate(leftPadding, (anchor + info.beforeContentPadding).toFloat()) {
            paths.values.forEach { drawContext.canvas.nativeCanvas.drawPath(it, stroke) }
        }
    }
}
