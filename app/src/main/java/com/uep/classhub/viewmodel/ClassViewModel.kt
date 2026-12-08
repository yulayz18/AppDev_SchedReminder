package com.uep.classhub.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.uep.classhub.AppContainer
import com.uep.classhub.ClassHubApp
import com.uep.classhub.data.ClassEntity
import com.uep.classhub.data.ClassRepository
import com.uep.classhub.reminders.ReminderScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

class ClassViewModel(private val repository: ClassRepository) : ViewModel() {

    val allClasses: StateFlow<List<ClassEntity>> =
        repository.allClasses.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            emptyList()
        )

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    fun clearError() {
        _error.value = null
    }

    /** "Next class" for the dashboard — compares current time against today's classes. */
    fun nextClass(): ClassEntity? {
        val now = LocalTime.now()
        val today = LocalDate.now().dayOfWeek.value
        return allClasses.value
            .filter { it.dayOfWeek == today }
            .filter { LocalTime.parse(it.startTime).isAfter(now) }
            .minByOrNull { LocalTime.parse(it.startTime) }
    }

    fun classesForDay(day: Int): List<ClassEntity> =
        allClasses.value.filter { it.dayOfWeek == day }

    fun save(item: ClassEntity, context: Context, onSaved: (Long) -> Unit = {}) {
        saveMany(listOf(item), context) { ids -> onSaved(ids.firstOrNull() ?: 0L) }
    }

    /**
     * Saves one class per selected day in a single trip. Each day is stored as its own
     * row so it can keep a different time (and its own reminder alarm), and updating an
     * existing class reuses that row's id instead of creating a duplicate.
     */
    fun saveMany(items: List<ClassEntity>, context: Context, onSaved: (List<Long>) -> Unit = {}) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            try {
                val savedIds = mutableListOf<Long>()
                items.forEach { item ->
                    val savedId = repository.save(item)
                    repository.shareSubjectColor(item.subject, savedId, item.color)
                    if (item.id != 0L) {
                        ReminderScheduler.cancel(context, item.id)
                    }
                    ReminderScheduler.schedule(context, item.copy(id = savedId))
                    savedIds += savedId
                }
                _error.value = null
                onSaved(savedIds)
            } catch (e: IllegalArgumentException) {
                _error.value = e.message ?: "Please check the class details."
            } catch (e: Exception) {
                _error.value = "Could not save the class. Please try again."
            }
        }
    }

    fun delete(item: ClassEntity, context: Context) {
        viewModelScope.launch {
            try {
                ReminderScheduler.cancel(context, item.id)
                repository.delete(item)
                _error.value = null
            } catch (e: Exception) {
                _error.value = "Could not delete the class. Please try again."
            }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val repo = AppContainer.get(ClassHubApp.instance.applicationContext).classRepository
                return ClassViewModel(repo) as T
            }
        }
    }
}
