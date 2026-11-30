package com.uep.classhub.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.uep.classhub.AppContainer
import com.uep.classhub.ClassHubApp
import com.uep.classhub.data.StudentRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

enum class TimerMode(val label: String, val minutes: Int) {
    FOCUS("Focus", 25),
    SHORT_BREAK("Short break", 5),
    LONG_BREAK("Long break", 15)
}

data class TimerUiState(
    val mode: TimerMode = TimerMode.FOCUS,
    val secondsLeft: Int = TimerMode.FOCUS.minutes * 60,
    val isRunning: Boolean = false,
    val focusSessions: Int = 0
)

class TimerViewModel(private val repository: StudentRepository) : ViewModel() {

    private val _state = MutableStateFlow(TimerUiState())
    val state: StateFlow<TimerUiState> = _state

    fun selectMode(mode: TimerMode) {
        _state.value = TimerUiState(
            mode = mode,
            secondsLeft = mode.minutes * 60,
            focusSessions = _state.value.focusSessions
        )
    }

    fun toggle() {
        val current = _state.value
        _state.value = current.copy(isRunning = !current.isRunning)
    }

    fun reset() {
        val current = _state.value
        _state.value = current.copy(
            secondsLeft = current.mode.minutes * 60,
            isRunning = false
        )
    }

    fun tick() {
        val current = _state.value
        if (!current.isRunning) return

        if (current.secondsLeft > 1) {
            _state.value = current.copy(secondsLeft = current.secondsLeft - 1)
            return
        }

        val finishedFocus = current.mode == TimerMode.FOCUS
        val nextMode = if (finishedFocus) {
            if ((current.focusSessions + 1) % 4 == 0) TimerMode.LONG_BREAK else TimerMode.SHORT_BREAK
        } else {
            TimerMode.FOCUS
        }
        _state.value = TimerUiState(
            mode = nextMode,
            secondsLeft = nextMode.minutes * 60,
            isRunning = false,
            focusSessions = if (finishedFocus) current.focusSessions + 1 else current.focusSessions
        )
        if (finishedFocus) viewModelScope.launch { repository.addStudySession(TimerMode.FOCUS.minutes) }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val repo = AppContainer.get(ClassHubApp.instance.applicationContext).studentRepository
                return TimerViewModel(repo) as T
            }
        }
    }
}
