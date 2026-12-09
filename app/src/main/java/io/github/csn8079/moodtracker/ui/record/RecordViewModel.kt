package io.github.csn8079.moodtracker.ui.record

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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** 某一天已有的记录。[date] 用来确认这批记录对应的正是当前选中的日期。 */
data class DayEntries(val date: LocalDate, val entries: List<MoodEntry>)

data class RecordUiState(
    /** 系统当前的日期。应用在后台跨过一天后，回到前台时会更新。 */
    val today: LocalDate = LocalDate.now(),
    val date: LocalDate = today,
    val mood: MoodLevel? = null,
    val note: String = "",
    val tags: Set<Tag> = emptySet(),
    val dayEntries: DayEntries? = null,
    val isSaving: Boolean = false,
) {
    /** 当前选中日期上的记录；还在等待数据库返回时为空。 */
    val entriesOnDate: List<MoodEntry>
        get() = dayEntries?.takeIf { it.date == date }?.entries.orEmpty()

    val canSave: Boolean get() = mood != null && !isSaving
}

/** 记录页发出的一次性事件，由界面转成提示文字。 */
sealed interface RecordEvent {
    data class Saved(val level: MoodLevel) : RecordEvent
    data object SaveFailed : RecordEvent
}

class RecordViewModel(
    private val repository: MoodRepository,
    val zone: ZoneId = ZoneId.systemDefault(),
    /** “今天”的来源，测试里换成可控的值。 */
    private val clock: () -> LocalDate = { LocalDate.now(zone) },
) : ViewModel(), TodayAware {

    private val _uiState = MutableStateFlow(RecordUiState(today = clock()))
    val uiState: StateFlow<RecordUiState> = _uiState.asStateFlow()

    private val _events = Channel<RecordEvent>(Channel.BUFFERED)
    val events: Flow<RecordEvent> = _events.receiveAsFlow()

    init {
        viewModelScope.launch {
            combine(repository.entries, uiState.map { it.date }.distinctUntilChanged()) { entries, date ->
                val epochDay = date.toEpochDay()
                DayEntries(date, entries.filter { it.epochDay == epochDay })
            }
                .collect { day -> _uiState.update { it.copy(dayEntries = day) } }
        }
    }

    fun selectMood(level: MoodLevel) = _uiState.update { it.copy(mood = level) }

    fun updateNote(text: String) = _uiState.update { it.copy(note = text.take(MoodRepository.MAX_NOTE_LENGTH)) }

    fun toggleTag(tag: Tag) = _uiState.update { state ->
        state.copy(tags = if (tag in state.tags) state.tags - tag else state.tags + tag)
    }

    /** 改为补记某一天；不允许选到今天以后。 */
    fun changeDate(date: LocalDate) {
        if (date.isAfter(_uiState.value.today)) return
        _uiState.update { it.copy(date = date) }
    }

    /**
     * 页面回到前台时调用：系统日期变了（比如在后台跨过了午夜）就更新“今天”。
     * 表单还停在原来的“今天”上时跟着挪到新的一天；补记其它日期的选择保持不变。
     */
    override fun refreshToday() {
        val now = clock()
        _uiState.update { state ->
            if (now == state.today) {
                state
            } else {
                state.copy(today = now, date = if (state.date == state.today) now else state.date)
            }
        }
    }

    fun save() {
        val state = _uiState.value
        val level = state.mood ?: return
        if (state.isSaving) return
        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            try {
                repository.add(level, state.note, state.tags, state.date, LocalTime.now(zone), zone)
                _events.send(RecordEvent.Saved(level))
                // 保存后清空表单，日期回到今天，方便接着再记一条
                _uiState.update { RecordUiState(today = it.today, dayEntries = it.dayEntries) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.send(RecordEvent.SaveFailed)
                _uiState.update { it.copy(isSaving = false) }
            }
        }
    }
}
