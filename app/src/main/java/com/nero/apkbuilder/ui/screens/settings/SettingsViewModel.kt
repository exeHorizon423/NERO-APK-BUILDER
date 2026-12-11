package com.nero.apkbuilder.ui.screens.settings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nero.apkbuilder.data.local.BuildVariant
import com.nero.apkbuilder.di.ServiceLocator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val username: String? = null,
    val hasStoragePermission: Boolean = false,
    val isDarkTheme: Boolean = true,
    val animationsEnabled: Boolean = true,
    val soundEnabled: Boolean = false,
    val buildVariant: BuildVariant = BuildVariant.DEBUG,
    val cacheSizeBytes: Long = 0L,
    val isClearingCache: Boolean = false,
    val appVersionName: String = ""
)

class SettingsViewModel(app: Application) : AndroidViewModel(app) {

    private val tokenStore = ServiceLocator.tokenStore
    private val settingsDataStore = ServiceLocator.settingsDataStore
    private val fileManagerRepository = ServiceLocator.fileManagerRepository
    private val buildRecordDao = ServiceLocator.database.buildRecordDao()

    private val _refreshTick = MutableStateFlow(0)

    private val prefsState = combine(
        settingsDataStore.isDarkTheme,
        settingsDataStore.animationsEnabled,
        settingsDataStore.soundEnabled,
        settingsDataStore.buildVariant
    ) { dark, anim, sound, variant ->
        Quad(dark, anim, sound, variant)
    }

    val uiState: StateFlow<SettingsUiState> = combine(prefsState, _refreshTick) { prefs, _ ->
        SettingsUiState(
            username = tokenStore.getUsername(),
            hasStoragePermission = fileManagerRepository.hasStoragePermission(),
            isDarkTheme = prefs.a,
            animationsEnabled = prefs.b,
            soundEnabled = prefs.c,
            buildVariant = prefs.d,
            cacheSizeBytes = computeCacheSize(),
            appVersionName = appVersionName()
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SettingsUiState())

    fun refreshPermissionState() {
        _refreshTick.value += 1
    }

    fun setDarkTheme(enabled: Boolean) {
        viewModelScope.launch { settingsDataStore.setDarkTheme(enabled) }
    }

    fun setAnimationsEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsDataStore.setAnimationsEnabled(enabled) }
    }

    fun setSoundEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsDataStore.setSoundEnabled(enabled) }
    }

    fun setBuildVariant(variant: BuildVariant) {
        viewModelScope.launch { settingsDataStore.setBuildVariant(variant) }
    }

    fun clearCache(onDone: () -> Unit) {
        viewModelScope.launch {
            getApplication<Application>().cacheDir.deleteRecursively()
            getApplication<Application>().cacheDir.mkdirs()
            _refreshTick.value += 1
            onDone()
        }
    }

    fun clearBuildHistory() {
        viewModelScope.launch { buildRecordDao.clearAll() }
    }

    fun disconnect(onDone: () -> Unit) {
        viewModelScope.launch {
            tokenStore.clear()
            buildRecordDao.clearAll()
            onDone()
        }
    }

    private fun computeCacheSize(): Long {
        return try {
            getApplication<Application>().cacheDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        } catch (e: Exception) {
            0L
        }
    }

    private fun appVersionName(): String {
        return try {
            val ctx = getApplication<Application>()
            ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "1.0.0"
        } catch (e: Exception) {
            "1.0.0"
        }
    }

    private data class Quad(val a: Boolean, val b: Boolean, val c: Boolean, val d: BuildVariant)
}
