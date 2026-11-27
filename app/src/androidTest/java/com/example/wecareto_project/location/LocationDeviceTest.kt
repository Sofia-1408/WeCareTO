package com.example.wecareto_project.location

import android.app.Application
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.example.wecareto_project.MainActivity
import com.example.wecareto_project.data.Resource
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test

class LocationDeviceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val application = instrumentation.targetContext.applicationContext as Application
    private val mode = InstrumentationRegistry.getArguments().getString("locationMode", "")

    @Before fun requireExplicitLocationTestMode() {
        assumeTrue(mode in listOf("denied", "approximate", "precise"))
    }

    private fun onMain(action: () -> Unit) = instrumentation.runOnMainSync(action)

    private fun waitForLocation(viewModel: LocationViewModel) {
        val deadline = System.currentTimeMillis() + 25000
        while (viewModel.state.value.loading && System.currentTimeMillis() < deadline) Thread.sleep(100)
        assertFalse("Location request did not finish", viewModel.state.value.loading)
    }

    @Test fun permissionStatusMatchesTheDeviceGrant() {
        val viewModel = LocationViewModel(application)
        onMain { viewModel.checkPermission(true, false) }
        val expected = when (mode) {
            "precise" -> LocationPermission.PRECISE
            "approximate" -> LocationPermission.APPROXIMATE
            else -> LocationPermission.SETTINGS_REQUIRED
        }
        assertEquals(expected, viewModel.state.value.permission)
        if (mode == "denied") {
            onMain { viewModel.checkPermission(true, true) }
            assertEquals(LocationPermission.DENIED, viewModel.state.value.permission)
            onMain { viewModel.checkPermission(false, false) }
            assertEquals(LocationPermission.NOT_REQUESTED, viewModel.state.value.permission)
        }
    }

    @Test fun deniedLocationDoesNotCrashOrReturnCoordinates() {
        assumeTrue(mode == "denied")
        val viewModel = LocationViewModel(application)
        onMain { viewModel.refreshLocation() }
        assertEquals(LocationPermission.DENIED, viewModel.state.value.permission)
        assertNull(viewModel.state.value.latitude)
        assertNotNull(viewModel.state.value.error)
        assertFalse(viewModel.state.value.loading)
    }

    @Test fun approximateLocationReturnsAFixOrAnUnavailableMessage() {
        assumeTrue(mode == "approximate")
        ActivityScenario.launch(MainActivity::class.java).use {
            val viewModel = LocationViewModel(application)
            onMain { viewModel.refreshLocation() }
            waitForLocation(viewModel)
            val result = viewModel.state.value
            assertEquals(LocationPermission.APPROXIMATE, result.permission)
            if (result.latitude == null) {
                assertNull(result.longitude)
                assertNotNull(result.error)
                assertTrue(result.nearbyResources.isEmpty())
            } else {
                assertNotNull(result.longitude)
                assertNull(result.error)
            }
        }
    }

    @Test fun currentLocationUpdatesNearbyResultsAndRadius() {
        assumeTrue(mode == "precise")
        ActivityScenario.launch(MainActivity::class.java).use {
            val viewModel = LocationViewModel(application)
            onMain { viewModel.refreshLocation() }
            waitForLocation(viewModel)
            val location = viewModel.state.value
            assertNull(location.error, location.error)
            assertNotNull(location.latitude)
            assertNotNull(location.longitude)
            if (mode == "precise") {
                assertEquals(43.6532, location.latitude!!, 0.02)
                assertEquals(-79.3832, location.longitude!!, 0.02)
            }
            fun resource(id: String, latitude: Double?, longitude: Double?) = Resource(
                id, id, "Shelter", "Test", sourceUrl = "", source = "Test", updatedAtMillis = 0,
                latitude = latitude, longitude = longitude)
            onMain {
                viewModel.setResources(listOf(
                    resource("near", location.latitude, location.longitude),
                    resource("far", location.latitude!! + 0.05, location.longitude),
                    resource("missing", null, null)))
                viewModel.setRadiusKm(1.0)
            }
            assertEquals(listOf("near"), viewModel.state.value.nearbyResources.map { it.resource.id })
            onMain { viewModel.setRadiusKm(10.0) }
            assertEquals(listOf("near", "far"), viewModel.state.value.nearbyResources.map { it.resource.id })
            onMain { viewModel.setResources(emptyList()) }
            assertTrue(viewModel.state.value.nearbyResources.isEmpty())
        }
    }

    @Test fun disabledDeviceLocationReturnsAnError() {
        assumeTrue(mode != "denied")
        fun setLocation(enabled: Boolean) {
            instrumentation.uiAutomation.executeShellCommand("cmd location set-location-enabled $enabled")
                .use { android.os.ParcelFileDescriptor.AutoCloseInputStream(it).readBytes() }
            val manager = application.getSystemService(android.location.LocationManager::class.java)
            val deadline = System.currentTimeMillis() + 5000
            while (androidx.core.location.LocationManagerCompat.isLocationEnabled(manager) != enabled &&
                System.currentTimeMillis() < deadline) Thread.sleep(100)
            assertEquals(enabled, androidx.core.location.LocationManagerCompat.isLocationEnabled(manager))
        }
        try {
            setLocation(false)
            val viewModel = LocationViewModel(application)
            onMain { viewModel.refreshLocation() }
            waitForLocation(viewModel)
            assertNull(viewModel.state.value.latitude)
            assertTrue(viewModel.state.value.error.orEmpty().contains("location is off"))
            assertTrue(viewModel.state.value.nearbyResources.isEmpty())
        } finally {
            setLocation(true)
        }
    }
}
