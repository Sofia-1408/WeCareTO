package com.example.wecareto_project.location

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.example.wecareto_project.MainActivity
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.rememberCameraPositionState
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import java.util.concurrent.atomic.AtomicBoolean

class MapsConfigurationTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    // Run explicitly after configuring a local key; no key is included in the test.
    @Test fun configuredKeyLoadsATorontoMap() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("verifyMapsKey") == "true")
        val loaded = AtomicBoolean(false)
        compose.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                val camera = rememberCameraPositionState {
                    position = CameraPosition.fromLatLngZoom(LatLng(43.6532, -79.3832), 12f)
                }
                GoogleMap(modifier = Modifier.fillMaxSize(), cameraPositionState = camera,
                    onMapLoaded = { loaded.set(true) })
            }
        }
        compose.waitUntil(60000) { loaded.get() }
    }
}
