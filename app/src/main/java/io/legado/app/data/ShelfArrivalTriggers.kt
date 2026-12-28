package io.legado.app.data

import androidx.sqlite.db.SupportSQLiteDatabase
import io.legado.app.constant.BookType

/** 直接覆盖导入、批量改组、从临时书转入书架等写入路径。REPLACE 之前读取旧分组。 */
internal fun installShelfArrivalTriggers(db: SupportSQLiteDatabase) {
    val notShelf = BookType.notShelf
    db.execSQL("""
        CREATE TRIGGER IF NOT EXISTS shelf_arrival_insert BEFORE INSERT ON books
        WHEN (NEW.type & $notShelf) = 0
        BEGIN
            DELETE FROM shelf_arrivals WHERE bookUrl = NEW.bookUrl AND NOT EXISTS
                (SELECT 1 FROM books b WHERE b.bookUrl = NEW.bookUrl AND (b.type & $notShelf) = 0
                 AND (shelf_arrivals.groupId = 0 OR (b.[group] & shelf_arrivals.groupId) != 0));
            INSERT INTO shelf_arrivals(groupId, bookUrl)
            SELECT g.groupId, NEW.bookUrl
            FROM (SELECT 0 AS groupId UNION ALL SELECT groupId FROM book_groups
                  WHERE groupId > 0 AND (NEW.[group] & groupId) != 0) g
            WHERE NOT EXISTS (SELECT 1 FROM books b WHERE b.bookUrl = NEW.bookUrl
                AND (b.type & $notShelf) = 0 AND (g.groupId = 0 OR (b.[group] & g.groupId) != 0));
        END
    """.trimIndent())
    db.execSQL("""
        CREATE TRIGGER IF NOT EXISTS shelf_arrival_update AFTER UPDATE OF [group], type ON books
        WHEN (NEW.type & $notShelf) = 0 AND
             (OLD.[group] != NEW.[group] OR (OLD.type & $notShelf) != 0)
        BEGIN
            DELETE FROM shelf_arrivals WHERE bookUrl = NEW.bookUrl
                AND ((OLD.type & $notShelf) != 0 OR
                     (groupId > 0 AND ((NEW.[group] & groupId) = 0 OR (OLD.[group] & groupId) = 0)));
            INSERT INTO shelf_arrivals(groupId, bookUrl)
            SELECT 0, NEW.bookUrl WHERE (OLD.type & $notShelf) != 0;
            INSERT INTO shelf_arrivals(groupId, bookUrl)
            SELECT groupId, NEW.bookUrl FROM book_groups WHERE groupId > 0
              AND (NEW.[group] & groupId) != 0
              AND ((OLD.type & $notShelf) != 0 OR (OLD.[group] & groupId) = 0);
        END
    """.trimIndent())
}
