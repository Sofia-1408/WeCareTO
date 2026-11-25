package com.example.wecareto_project.location

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle

private fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

// Requests location access and handles returning from app settings.
@Composable
fun LocationPermissionControl(viewModel: LocationViewModel) {
    val context = LocalContext.current
    val activity = context.findActivity()
    val owner = LocalLifecycleOwner.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val preferences = remember { context.getSharedPreferences("location_permission", Context.MODE_PRIVATE) }
    fun checkPermission() {
        val canAsk = activity != null && (
            ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.ACCESS_FINE_LOCATION) ||
                ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.ACCESS_COARSE_LOCATION))
        viewModel.checkPermission(preferences.getBoolean("requested", false), canAsk)
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        checkPermission()
        if (viewModel.state.value.permission in listOf(LocationPermission.PRECISE, LocationPermission.APPROXIMATE)) {
            viewModel.refreshLocation()
        }
    }
    DisposableEffect(owner, activity) {
        checkPermission()
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) checkPermission()
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    // Refresh only while this screen is visible and location access is allowed.
    LaunchedEffect(owner, state.permission) {
        if (state.permission == LocationPermission.PRECISE || state.permission == LocationPermission.APPROXIMATE) {
            owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (isActive) {
                    viewModel.refreshLocation()
                    delay(30000)
                }
            }
        }
    }
    Text(when (state.permission) {
        LocationPermission.APPROXIMATE -> "Approximate location allowed. Distances are estimates."
        LocationPermission.PRECISE -> "Precise location allowed."
        LocationPermission.DENIED -> "Location was denied. You can still browse resources or try again."
        LocationPermission.SETTINGS_REQUIRED -> "Allow location in app settings to find nearby resources."
        LocationPermission.NOT_REQUESTED -> "Location is optional and is used to find nearby resources."
    })
    Button(enabled = !state.loading, onClick = {
        when (state.permission) {
            LocationPermission.SETTINGS_REQUIRED -> context.startActivity(Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))
            LocationPermission.PRECISE, LocationPermission.APPROXIMATE -> viewModel.refreshLocation()
            else -> {
                preferences.edit().putBoolean("requested", true).apply()
                launcher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
            }
        }
    }) {
        Text(if (state.loading) "Finding location…" else if (state.permission == LocationPermission.SETTINGS_REQUIRED) "Open app settings" else "Use my location")
    }
    state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
}
