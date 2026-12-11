package com.nero.apkbuilder.ui.screens.storage

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nero.apkbuilder.di.ServiceLocator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class StorageSetupViewModel(app: Application) : AndroidViewModel(app) {

    private val fileManagerRepository = ServiceLocator.fileManagerRepository

    private val _hasPermission = MutableStateFlow(fileManagerRepository.hasStoragePermission())
    val hasPermission: StateFlow<Boolean> = _hasPermission.asStateFlow()

    fun refreshPermissionState() {
        viewModelScope.launch {
            _hasPermission.value = fileManagerRepository.hasStoragePermission()
        }
    }

    fun buildManageStorageIntent() = fileManagerRepository.buildManageStorageIntent()
    fun legacyPermissions() = fileManagerRepository.legacyPermissionsNeeded()
}
