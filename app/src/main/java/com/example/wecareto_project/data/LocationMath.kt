package com.example.wecareto_project.data

import kotlin.math.*

object LocationMath {
    fun valid(latitude: Double?, longitude: Double?): Boolean =
        latitude != null && longitude != null && latitude.isFinite() &&
            longitude.isFinite() && latitude in -90.0..90.0 && longitude in -180.0..180.0

    // Haversine formula: straight-line distance on the Earth's surface, in kilometres.
    fun distanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val latitudeChange = Math.toRadians(lat2 - lat1)
        val longitudeChange = Math.toRadians(lon2 - lon1)
        val a = sin(latitudeChange / 2).pow(2) + cos(Math.toRadians(lat1)) *
            cos(Math.toRadians(lat2)) * sin(longitudeChange / 2).pow(2)
        return 6371.0 * 2 * asin(sqrt(a.coerceIn(0.0, 1.0)))
    }

    fun nearby(resources: List<Resource>, latitude: Double, longitude: Double,
               radiusKm: Double): List<NearbyResource> {
        if (!valid(latitude, longitude) || !radiusKm.isFinite() || radiusKm <= 0) return emptyList()
        return resources.mapNotNull { resource ->
            if (!valid(resource.latitude, resource.longitude)) null else {
                val distance = distanceKm(latitude, longitude, resource.latitude!!, resource.longitude!!)
                if (distance <= radiusKm) NearbyResource(resource, distance) else null
            }
        }.sortedBy { it.distanceKm }
    }
}

data class NearbyResource(val resource: Resource, val distanceKm: Double)
