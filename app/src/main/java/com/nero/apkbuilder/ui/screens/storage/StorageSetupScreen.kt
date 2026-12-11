package com.nero.apkbuilder.ui.screens.storage

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nero.apkbuilder.ui.components.GlowButton
import com.nero.apkbuilder.ui.components.NeonCard
import com.nero.apkbuilder.ui.theme.NeroBlack
import com.nero.apkbuilder.ui.theme.NeroNeonBlue
import com.nero.apkbuilder.ui.theme.NeroTextSecondary

@Composable
fun StorageSetupScreen(
    onGranted: () -> Unit,
    viewModel: StorageSetupViewModel = viewModel()
) {
    val hasPermission by viewModel.hasPermission.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    val legacyLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        viewModel.refreshPermissionState()
    }
    val manageStorageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        viewModel.refreshPermissionState()
    }

    // Re-check permission whenever the user returns from Settings.
    LaunchedEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refreshPermissionState()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
    }

    LaunchedEffect(hasPermission) {
        if (hasPermission) onGranted()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NeroBlack)
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Storage Access Required", color = NeroNeonBlue, style = MaterialTheme.typography.headlineLarge)
        Column(modifier = Modifier.padding(vertical = 16.dp)) {
            NeonCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        "NERO APK Builder reads and writes your project files directly on the " +
                            "filesystem (no system file picker). On Android 11+ this requires " +
                            "\"All files access\"; on Android 9-10 it uses standard storage permissions.",
                        color = NeroTextSecondary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }

        GlowButton(text = "Grant Storage Access") {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                manageStorageLauncher.launch(viewModel.buildManageStorageIntent())
            } else {
                legacyLauncher.launch(viewModel.legacyPermissions())
            }
        }
    }
}
