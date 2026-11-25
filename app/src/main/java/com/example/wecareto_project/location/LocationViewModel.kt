package com.example.wecareto_project.location

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.wecareto_project.data.*
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

enum class LocationPermission { NOT_REQUESTED, APPROXIMATE, PRECISE, DENIED, SETTINGS_REQUIRED }

data class LocationState(
    val latitude: Double? = null,
    val longitude: Double? = null,
    val loading: Boolean = false,
    val permission: LocationPermission = LocationPermission.NOT_REQUESTED,
    val error: String? = null,
    val radiusKm: Double = 5.0,
    val nearbyResources: List<NearbyResource> = emptyList()
)

// Map screen connection:
// 1. Observe state with collectAsStateWithLifecycle().
// 2. Use latitude/longitude for the user marker, and nearbyResources for filtered markers.
// 3. Call setRadiusKm() when the distance filter changes.
// AppNavigation supplies the full resource list using setResources().
class LocationViewModel(application: Application) : AndroidViewModel(application) {
    private val client = LocationServices.getFusedLocationProviderClient(application)
    private val mutableState = MutableStateFlow(LocationState())
    val state = mutableState.asStateFlow()
    private var resources: List<Resource> = emptyList()

    fun setResources(value: List<Resource>) {
        resources = value
        updateNearby()
    }

    fun setRadiusKm(value: Double) {
        if (!value.isFinite() || value <= 0) return
        mutableState.value = state.value.copy(radiusKm = value)
        updateNearby()
    }

    private fun updateNearby() {
        val current = state.value
        val nearby = if (LocationMath.valid(current.latitude, current.longitude)) {
            LocationMath.nearby(resources, current.latitude!!, current.longitude!!, current.radiusKm)
        } else emptyList()
        mutableState.value = current.copy(nearbyResources = nearby)
    }

    // Called after a permission result, and when returning from Android Settings.
    fun checkPermission(requestedBefore: Boolean, canAskAgain: Boolean) {
        val context = getApplication<Application>()
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val permission = when {
            fine -> LocationPermission.PRECISE
            coarse -> LocationPermission.APPROXIMATE
            !requestedBefore -> LocationPermission.NOT_REQUESTED
            canAskAgain -> LocationPermission.DENIED
            else -> LocationPermission.SETTINGS_REQUIRED
        }
        mutableState.value = if (fine || coarse) state.value.copy(permission = permission, error = null)
        else LocationState(permission = permission, radiusKm = state.value.radiusKm)
    }

    fun refreshLocation() {
        if (state.value.loading) return
        val context = getApplication<Application>()
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!fine && !coarse) {
            mutableState.value = LocationState(permission = LocationPermission.DENIED,
                radiusKm = state.value.radiusKm, error = "Allow location access to find nearby resources.")
            return
        }
        viewModelScope.launch {
            mutableState.value = state.value.copy(loading = true, error = null,
                permission = if (fine) LocationPermission.PRECISE else LocationPermission.APPROXIMATE)
            val token = CancellationTokenSource()
            try {
                val manager = context.getSystemService(LocationManager::class.java)
                if (!manager.isProviderEnabled(LocationManager.GPS_PROVIDER) &&
                    !manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                    mutableState.value = state.value.copy(latitude = null, longitude = null,
                        error = "Device location is off. Turn it on in Settings and try again.")
                } else {
                    val priority = if (fine) Priority.PRIORITY_HIGH_ACCURACY else Priority.PRIORITY_BALANCED_POWER_ACCURACY
                    val location = withTimeoutOrNull(20000) {
                        client.getCurrentLocation(priority, token.token).await()
                    }
                    mutableState.value = state.value.copy(latitude = location?.latitude,
                        longitude = location?.longitude,
                        error = if (location == null) "Location unavailable. Try again outdoors or check device settings." else null)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: SecurityException) {
                mutableState.value = state.value.copy(latitude = null, longitude = null,
                    permission = LocationPermission.DENIED, error = "Location permission changed. Please allow access again.")
            } catch (_: Exception) {
                mutableState.value = state.value.copy(latitude = null, longitude = null,
                    error = "Could not get location. Check Google Play Services and try again.")
            } finally {
                token.cancel()
                mutableState.value = state.value.copy(loading = false)
                updateNearby()
            }
        }
    }
}
