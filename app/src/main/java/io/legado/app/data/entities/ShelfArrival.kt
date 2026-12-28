package io.legado.app.data.entities

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** 入组次序独立于阅读时间、章节更新和手动排序。0 表示加入书架。 */
@Entity(tableName = "shelf_arrivals", indices = [Index(value = ["bookUrl", "groupId"], unique = true), Index("groupId")])
data class ShelfArrival(
    @PrimaryKey(autoGenerate = true) val serial: Long = 0,
    val groupId: Long,
    val bookUrl: String,
)
