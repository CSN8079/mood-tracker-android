package io.github.csn8079.moodtracker.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/** 用户自己添加的标签。删除后旧记录里的 id 保留原样，只是不再显示与统计。 */
@Entity(tableName = "custom_tags")
data class CustomTagEntity(
    @PrimaryKey val id: String,
    val label: String,
    /** 创建时间，Unix 毫秒，用于备份与恢复。 */
    val createdAt: Long,
    /** 目录里的展示顺序。 */
    val sort: Int,
)
