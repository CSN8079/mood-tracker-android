package io.github.csn8079.moodtracker.ui.timeline

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.csn8079.moodtracker.data.MoodEntry
import io.github.csn8079.moodtracker.data.MoodRepository
import io.github.csn8079.moodtracker.domain.model.MoodLevel
import io.github.csn8079.moodtracker.domain.model.Tag
import io.github.csn8079.moodtracker.ui.TodayAware
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

data class EntryEditUiState(
    val loading: Boolean = true,
    /** 原始记录的时间（Unix 毫秒），只用于展示。 */
    val createdAt: Long = 0L,
    val mood: MoodLevel? = null,
    val note: String = "",
    val tags: Set<Tag> = emptySet(),
    val date: LocalDate? = null,
    val isSaving: Boolean = false,
    val confirmDelete: Boolean = false,
    /** 系统当前的日期，决定最晚能改到哪一天。 */
    val today: LocalDate = LocalDate.now(),
) {
    val canSave: Boolean get() = !loading && mood != null && date != null && !isSaving
}

/** 编辑页发出的一次性事件，由界面转成提示文字并返回上一页。 */
sealed interface EntryEditEvent {
    data object Saved : EntryEditEvent
    data object Deleted : EntryEditEvent
    data object NotFound : EntryEditEvent
    data object SaveFailed : EntryEditEvent
}

class EntryEditViewModel(
    private val repository: MoodRepository,
    private val entryId: Long,
    val zone: ZoneId = ZoneId.systemDefault(),
    /** “今天”的来源，测试里换成可控的值。 */
    private val clock: () -> LocalDate = { LocalDate.now(zone) },
) : ViewModel(), TodayAware {

    private var original: MoodEntry? = null

    /** 保存或删除已经成功，防止连点触发第二次。 */
    private var finished = false

    private val _uiState = MutableStateFlow(EntryEditUiState(today = clock()))
    val uiState: StateFlow<EntryEditUiState> = _uiState.asStateFlow()

    private val _events = Channel<EntryEditEvent>(Channel.BUFFERED)
    val events: Flow<EntryEditEvent> = _events.receiveAsFlow()

    init {
        viewModelScope.launch {
            val entry = repository.get(entryId)
            if (entry == null) {
                finished = true
                _events.send(EntryEditEvent.NotFound)
                return@launch
            }
            original = entry
            _uiState.update {
                it.copy(
                    loading = false,
                    createdAt = entry.createdAt,
                    mood = entry.level,
                    note = entry.note,
                    tags = entry.tagList.toSet(),
                    date = entry.date,
                )
            }
        }
    }

    fun selectMood(level: MoodLevel) = _uiState.update { it.copy(mood = level) }

    fun updateNote(text: String) = _uiState.update { it.copy(note = text.take(MoodRepository.MAX_NOTE_LENGTH)) }

    fun toggleTag(tag: Tag) = _uiState.update { state ->
        state.copy(tags = if (tag in state.tags) state.tags - tag else state.tags + tag)
    }

    /** 修改记录所属的日期；不允许选到今天以后。 */
    fun changeDate(date: LocalDate) {
        if (date.isAfter(_uiState.value.today)) return
        _uiState.update { it.copy(date = date) }
    }

    /** 页面回到前台时调用：系统日期变了就更新“今天”，日期选择器可选的范围随之变化。 */
    override fun refreshToday() {
        _uiState.update { it.copy(today = clock()) }
    }

    fun requestDelete() = _uiState.update { it.copy(confirmDelete = true) }

    fun cancelDelete() = _uiState.update { it.copy(confirmDelete = false) }

    fun save() {
        val entry = original ?: return
        val state = _uiState.value
        val level = state.mood ?: return
        val date = state.date ?: return
        if (state.isSaving || finished) return
        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            try {
                repository.update(entry, level, state.note, state.tags, date, zone)
                finished = true
                _events.send(EntryEditEvent.Saved)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.send(EntryEditEvent.SaveFailed)
                _uiState.update { it.copy(isSaving = false) }
            }
        }
    }

    fun delete() {
        if (finished) return
        finished = true
        _uiState.update { it.copy(confirmDelete = false) }
        viewModelScope.launch {
            try {
                repository.delete(entryId)
                _events.send(EntryEditEvent.Deleted)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                finished = false
                _events.send(EntryEditEvent.SaveFailed)
            }
        }
    }
}
