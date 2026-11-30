package com.uep.classhub.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.uep.classhub.AppContainer
import com.uep.classhub.ClassHubApp
import com.uep.classhub.data.BackupRepository
import com.uep.classhub.data.SyncRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DataViewModel(
    private val backupRepository: BackupRepository,
    private val syncRepository: SyncRepository
) : ViewModel() {

    val pendingCount: StateFlow<Int> = syncRepository.pendingChanges
        .map { changes -> changes.count { !it.synced } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private val _status = MutableStateFlow<String?>(null)
    val status: StateFlow<String?> = _status

    fun clearStatus() {
        _status.value = null
    }

    fun export(uri: Uri) = viewModelScope.launch {
        _status.value = backupRepository.export(uri).fold(
            onSuccess = { "Exported $it records to this device." },
            onFailure = { "Export failed: ${it.message ?: "Unknown error"}" }
        )
    }

    fun import(uri: Uri) = viewModelScope.launch {
        _status.value = backupRepository.import(uri).fold(
            onSuccess = { "Imported $it records." },
            onFailure = { "Import failed: ${it.message ?: "Unknown error"}" }
        )
    }

    fun syncOffline() = viewModelScope.launch {
        _status.value = syncRepository.syncOffline().fold(
            onSuccess = { if (it == 0) "Everything is already synced offline." else "Flushed $it local changes offline." },
            onFailure = { "Sync failed: ${it.message ?: "Unknown error"}" }
        )
    }

    companion object {
        val Factory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val container = AppContainer.get(ClassHubApp.instance.applicationContext)
                return DataViewModel(container.backupRepository, container.syncRepository) as T
            }
        }
    }
}
