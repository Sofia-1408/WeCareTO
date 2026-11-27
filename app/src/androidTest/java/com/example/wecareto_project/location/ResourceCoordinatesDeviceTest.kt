package com.example.wecareto_project.location

import androidx.test.platform.app.InstrumentationRegistry
import com.example.wecareto_project.data.LocationMath
import com.example.wecareto_project.data.Resource
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

class ResourceCoordinatesDeviceTest {
    private val resolver = ResourceCoordinates(InstrumentationRegistry.getInstrumentation().targetContext)
    private fun resource(address: String) = Resource("test", "Test", "Shelter", "Test",
        address = address, sourceUrl = "", source = "Test", updatedAtMillis = 0)

    @Test fun missingOrHiddenAddressesDoNotGetCoordinates() = runBlocking {
        for (address in listOf("Address not published", "Toronto", "")) {
            val result = resolver.resolve(resource(address))
            assertNull(result.latitude)
            assertNull(result.longitude)
        }
    }

    @Test fun suppliedValidCoordinatesArePreserved() = runBlocking {
        val original = resource("Toronto").copy(latitude = 43.65, longitude = -79.38)
        assertEquals(original, resolver.resolve(original))
    }

    // Run explicitly because this checks Android's online geocoding service.
    @Test fun publishedStreetAddressResolvesToToronto() = runBlocking {
        assumeTrue(InstrumentationRegistry.getArguments().getString("liveGeocoder") == "true")
        val result = resolver.resolve(resource("100 Queen Street West, Toronto, Ontario"))
        assertTrue("Android did not return matching address coordinates",
            LocationMath.valid(result.latitude, result.longitude))
        assertEquals(43.653, result.latitude!!, 0.02)
        assertEquals(-79.384, result.longitude!!, 0.02)
    }
}
