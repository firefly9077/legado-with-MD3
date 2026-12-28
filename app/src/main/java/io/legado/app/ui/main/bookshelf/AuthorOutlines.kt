package io.legado.app.ui.main.bookshelf

import android.graphics.CornerPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp

private data class AuthorTag(val area: RectF, val text: String, val color: Int)

internal fun Modifier.authorOutlines(
    state: LazyGridState,
    entries: List<BookshelfEntry>,
    regions: List<AuthorCell?>,
    padding: PaddingValues,
    spacing: Dp,
    primary: Color,
    onPrimary: Color,
    alternate: Color,
    onAlternate: Color,
) = drawWithCache {
    val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.dp.toPx()
        strokeJoin = Paint.Join.ROUND
        pathEffect = CornerPathEffect(9.dp.toPx())
    }
    // LazyGrid offsets exclude content padding. Store paths relative to the first
    // visible row, so a scroll within the same window needs only a translation.
    val leftPadding = padding.calculateLeftPadding(layoutDirection).toPx()
    val paths = mutableMapOf<AuthorRegion, Path>()
    val labels = mutableListOf<AuthorTag>()
    val background = Paint(Paint.ANTI_ALIAS_FLAG)
    val text = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 11.dp.toPx()
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    val radius = 5.dp.toPx()
    val textOffset = (text.ascent() + text.descent()) / 2f
    val colors = intArrayOf(primary.toArgb(), alternate.toArgb())
    val foreground = intArrayOf(onPrimary.toArgb(), onAlternate.toArgb())
    if (kotlin.math.abs(android.graphics.Color.red(colors[0]) - android.graphics.Color.red(colors[1])) +
        kotlin.math.abs(android.graphics.Color.green(colors[0]) - android.graphics.Color.green(colors[1])) +
        kotlin.math.abs(android.graphics.Color.blue(colors[0]) - android.graphics.Color.blue(colors[1])) < 100
    ) {
        colors[1] = if (android.graphics.Color.blue(colors[0]) > android.graphics.Color.red(colors[0]))
            0xffad4d09.toInt() else 0xff006c89.toInt()
        foreground[1] = android.graphics.Color.WHITE
    }
    val joinX = spacing.toPx() / 2f + 0.6f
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
            paths.clear()
            labels.clear()
            val rows = cells.groupBy { it.row }.mapValues { (_, items) -> items.maxOf { it.size.height } }
            val inset = 1.2.dp.toPx()
            val joinY = info.mainAxisItemSpacing / 2f + 0.6f
            val authors = cells.mapNotNull { cell ->
                val index = when (cell.key) {
                    entries.getOrNull(cell.index)?.key -> cell.index
                    entries.getOrNull(cell.index - 1)?.key -> cell.index - 1
                    else -> return@mapNotNull null
                }
                val item = regions.getOrNull(index) ?: return@mapNotNull null
                if (item.region.size < 2) return@mapNotNull null
                if (item.label) {
                    val name = (entries[index] as BookshelfEntry.Single).item.book.author.trim()
                    val width = (cell.size.width - 12.dp.toPx()).coerceAtLeast(1f)
                    val title = TextUtils.ellipsize(name, text, width, TextUtils.TruncateAt.END).toString()
                    val x = cell.offset.x + inset
                    val y = (cell.offset.y - anchor).toFloat()
                    labels += AuthorTag(
                        RectF(x, y - 19.dp.toPx(), x + text.measureText(title) + 9.dp.toPx(), y - 2.dp.toPx()),
                        title, item.region.color
                    )
                }
                (cell.row to cell.column) to item.region
            }.toMap()
            for (cell in cells) {
                val r = cell.row
                val c = cell.column
                val author = authors[r to c] ?: continue
                val dir = if (layoutDirection == androidx.compose.ui.unit.LayoutDirection.Rtl) -1 else 1
                val left = authors[r to (c - dir)] == author
                val right = authors[r to (c + dir)] == author
                val top = authors[(r - 1) to c] == author
                val bottom = authors[(r + 1) to c] == author

                val x = cell.offset.x.toFloat()
                val y = (cell.offset.y - anchor).toFloat()
                val part = Path().apply {
                    addRect(
                        x + if (left) -joinX else inset,
                        y + if (top) -joinY else inset,
                        x + cell.size.width + if (right) joinX else -inset,
                        y + rows.getValue(r) + if (bottom) joinY else -inset,
                        Path.Direction.CW
                    )
                }
                paths.getOrPut(author) { Path() }.op(part, Path.Op.UNION)
            }
        }
        translate(leftPadding, (anchor + info.beforeContentPadding).toFloat()) {
            val canvas = drawContext.canvas.nativeCanvas
            paths.forEach { (region, path) ->
                stroke.color = colors[region.color]
                canvas.drawPath(path, stroke)
            }
            labels.forEach { tag ->
                background.color = colors[tag.color]
                text.color = foreground[tag.color]
                canvas.drawRoundRect(tag.area, radius, radius, background)
                canvas.drawText(tag.text, tag.area.centerX(), tag.area.centerY() - textOffset, text)
            }
        }
    }
}
