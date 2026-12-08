package com.uep.classhub.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.uep.classhub.AppContainer
import com.uep.classhub.ClassHubApp
import com.uep.classhub.data.AuthRepository
import com.uep.classhub.data.AuthResult
import com.uep.classhub.data.UserAccount
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class AuthViewModel(private val repository: AuthRepository) : ViewModel() {

    private val _currentUser = MutableStateFlow(repository.currentUser())
    val currentUser: StateFlow<UserAccount?> = _currentUser

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy

    fun signUp(name: String, email: String, password: String, onResult: (AuthResult) -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.signUp(name, email, password)
            if (result.success) {
                AppContainer.invalidate(ClassHubApp.instance.applicationContext)
                _currentUser.value = repository.currentUser()
            }
            onResult(result)
            _isBusy.value = false
        }
    }

    fun login(email: String, password: String, onResult: (AuthResult) -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.login(email, password)
            if (result.success) {
                AppContainer.invalidate(ClassHubApp.instance.applicationContext)
                _currentUser.value = repository.currentUser()
            }
            onResult(result)
            _isBusy.value = false
        }
    }

    fun setProfilePhoto(path: String?) {
        repository.setProfilePhotoPath(path)
        _currentUser.value = repository.currentUser()
    }

    fun logout() {
        repository.logout()
        AppContainer.invalidate(ClassHubApp.instance.applicationContext)
        _currentUser.value = null
    }

    companion object {
        val Factory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val repo = AppContainer.get(ClassHubApp.instance.applicationContext).authRepository
                return AuthViewModel(repo) as T
            }
        }
    }
}
