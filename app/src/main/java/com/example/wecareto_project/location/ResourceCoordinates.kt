package com.example.wecareto_project.location

import android.content.Context
import android.location.Geocoder
import com.example.wecareto_project.data.LocationMath
import com.example.wecareto_project.data.Resource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

class ResourceCoordinates(context: Context) {
    private val geocoder = Geocoder(context.applicationContext, Locale.CANADA)

    // Only resolve published street addresses, never a city or a hidden shelter address.
    // This runs off the main thread. Failed lookups leave coordinates missing.
    @Suppress("DEPRECATION")
    suspend fun resolve(resource: Resource): Resource = withContext(Dispatchers.IO) {
        if (LocationMath.valid(resource.latitude, resource.longitude)) return@withContext resource
        val streetNumber = Regex("^\\d+").find(resource.address)?.value
            ?: return@withContext resource.copy(latitude = null, longitude = null)
        if (!Geocoder.isPresent()) return@withContext resource.copy(latitude = null, longitude = null)
        try {
            val result = geocoder.getFromLocationName(resource.address, 1,
                43.58, -79.65, 43.86, -79.10)?.firstOrNull()
            // Reject broad or partial matches that do not match the street number.
            if (result != null && result.hasLatitude() && result.hasLongitude() &&
                result.subThoroughfare == streetNumber && !result.thoroughfare.isNullOrBlank() &&
                resource.address.contains(result.thoroughfare, ignoreCase = true) &&
                result.latitude in 43.58..43.86 && result.longitude in -79.65..-79.10) {
                resource.copy(latitude = result.latitude, longitude = result.longitude)
            } else resource.copy(latitude = null, longitude = null)
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            resource.copy(latitude = null, longitude = null)
        }
    }
}
