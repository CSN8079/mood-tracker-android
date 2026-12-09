package io.github.csn8079.moodtracker.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.csn8079.moodtracker.data.Backup
import io.github.csn8079.moodtracker.data.MoodRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** 恢复备份的结果，用来提示用户。 */
data class RestoreSummary(val entries: Int, val customTags: Int, val skipped: Int)

/** 设置页：导出 CSV、备份与恢复、由界面层处理文件选择的读写。 */
class SettingsViewModel(private val repository: MoodRepository) : ViewModel() {

    /** 导出全部记录为 CSV（含表头，带 Excel 的 BOM）。 */
    suspend fun buildCsv(zone: ZoneId = ZoneId.systemDefault()): String {
        val entries = repository.entries.first()
        val labels = repository.catalog.first().associate { it.id to it.label }
        return Backup.CSV_BOM + Backup.encodeCsv(entries, labels, zone)
    }

    /** 导出完整备份 JSON：记录 + 自定义标签。 */
    suspend fun buildBackupJson(): String {
        val snapshot = Backup.Snapshot(
            entries = repository.entries.first(),
            customTags = repository.customTags(),
        )
        return Backup.encodeJson(snapshot, System.currentTimeMillis())
    }

    /**
     * 解析并恢复备份；内容不对时抛 [IllegalArgumentException]，由界面提示。
     * 恢复会覆盖当前全部数据。
     */
    suspend fun restore(text: String, zone: ZoneId = ZoneId.systemDefault()): RestoreSummary {
        val plan = Backup.decodeJson(text, zone)
        repository.restore(plan.entries, plan.customTags)
        return RestoreSummary(plan.entries.size, plan.customTags.size, plan.skipped)
    }

    companion object {
        /** 导出文件的默认名字。 */
        fun csvFileName(today: LocalDate = LocalDate.now()): String =
            "mood-tracker-" + today.format(DateTimeFormatter.BASIC_ISO_DATE) + ".csv"

        fun backupFileName(today: LocalDate = LocalDate.now()): String =
            "mood-tracker-backup-" + today.format(DateTimeFormatter.BASIC_ISO_DATE) + ".json"
    }
}
