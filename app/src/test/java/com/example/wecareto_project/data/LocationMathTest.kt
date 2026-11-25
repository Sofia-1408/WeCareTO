package com.example.wecareto_project.data

import org.junit.Assert.*
import com.example.wecareto_project.data.local.toEntity
import com.example.wecareto_project.data.remote.TorontoResourceDto
import org.junit.Test

class LocationMathTest {
    private fun resource(id: String, lat: Double?, lon: Double?) = Resource(
        id, id, "Shelter", "Test", sourceUrl = "", source = "Test", updatedAtMillis = 0,
        latitude = lat, longitude = lon)

    @Test fun coordinatesSurviveStorageMapping() {
        val original = resource("located", 43.65, -79.38)
        assertEquals(original, original.toEntity().toResource())
        val missing = resource("missing", null, null)
        assertEquals(missing, missing.toEntity().toResource())
    }

    @Test fun sourceCoordinatesMustBeAValidPair() {
        val missing = TorontoResourceDto(programId = "1", programName = "Example").toResource(0)!!
        assertNull(missing.latitude)
        assertNull(missing.longitude)
        val invalid = TorontoResourceDto(programId = "1", programName = "Example",
            latitude = 43.65, longitude = 200.0).toResource(0)!!
        assertNull(invalid.latitude)
        assertNull(invalid.longitude)
    }

    @Test fun distanceUsesKilometres() {
        assertEquals(0.0, LocationMath.distanceKm(43.65, -79.38, 43.65, -79.38), 0.00001)
        assertEquals(111.195, LocationMath.distanceKm(0.0, 0.0, 1.0, 0.0), 0.01)
    }

    @Test fun invalidAndMissingCoordinatesAreExcluded() {
        assertFalse(LocationMath.valid(null, -79.0))
        assertFalse(LocationMath.valid(Double.NaN, 0.0))
        assertFalse(LocationMath.valid(91.0, 0.0))
        val results = LocationMath.nearby(listOf(resource("missing", null, null),
            resource("invalid", 100.0, 0.0)), 43.65, -79.38, 10.0)
        assertTrue(results.isEmpty())
    }

    @Test fun radiusAndLocationChangeTheResultsAndSortNearestFirst() {
        val resources = listOf(resource("far", 43.70, -79.38), resource("near", 43.65, -79.38))
        assertEquals(listOf("near"), LocationMath.nearby(resources, 43.65, -79.38, 1.0).map { it.resource.id })
        assertEquals(listOf("near", "far"), LocationMath.nearby(resources, 43.65, -79.38, 10.0).map { it.resource.id })
        assertEquals(listOf("far"), LocationMath.nearby(resources, 43.70, -79.38, 1.0).map { it.resource.id })
    }
}
