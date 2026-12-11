package com.nero.apkbuilder.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "nero_settings")

enum class BuildVariant { DEBUG, RELEASE }

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val ANIMATIONS_ENABLED = booleanPreferencesKey("animations_enabled")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val BUILD_VARIANT = stringPreferencesKey("default_build_variant")
    }

    val isDarkTheme: Flow<Boolean> = context.dataStore.data.map { it[Keys.DARK_THEME] ?: true }
    val animationsEnabled: Flow<Boolean> = context.dataStore.data.map { it[Keys.ANIMATIONS_ENABLED] ?: true }
    val soundEnabled: Flow<Boolean> = context.dataStore.data.map { it[Keys.SOUND_ENABLED] ?: false }
    val buildVariant: Flow<BuildVariant> = context.dataStore.data.map {
        when (it[Keys.BUILD_VARIANT]) {
            "RELEASE" -> BuildVariant.RELEASE
            else -> BuildVariant.DEBUG
        }
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun setAnimationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.ANIMATIONS_ENABLED] = enabled }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SOUND_ENABLED] = enabled }
    }

    suspend fun setBuildVariant(variant: BuildVariant) {
        context.dataStore.edit { it[Keys.BUILD_VARIANT] = variant.name }
    }
}
