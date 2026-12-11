package com.nero.apkbuilder

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.nero.apkbuilder.di.ServiceLocator
import com.nero.apkbuilder.nav.NeroNavGraph
import com.nero.apkbuilder.ui.theme.NeroApkBuilderTheme
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn

/**
 * Single-activity host. All screens live behind [NeroNavGraph]; this activity only wires the
 * Compose tree into the dark/neon theme driven by the user's saved theme preference.
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val isDarkThemeFlow = ServiceLocator.settingsDataStore.isDarkTheme
            .stateIn(lifecycleScope, SharingStarted.Eagerly, true)

        setContent {
            val useDarkTheme by isDarkThemeFlow.collectAsStateWithLifecycle()

            NeroApkBuilderTheme(useDarkTheme = useDarkTheme) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    NeroNavGraph()
                }
            }
        }
    }
}
