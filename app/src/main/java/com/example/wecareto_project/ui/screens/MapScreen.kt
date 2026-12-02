package com.example.wecareto_project.ui.screens
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.wecareto_project.data.LocationMath
import com.example.wecareto_project.data.Resource
import com.example.wecareto_project.location.LocationPermission
import com.example.wecareto_project.location.LocationPermissionControl
import com.example.wecareto_project.location.LocationViewModel
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.rememberCameraPositionState
import java.util.Locale

//converts valid coordinates into a Google Maps position
private fun mapPosition(
    latitude: Double?,
    longitude: Double?
): LatLng? {
    return if (LocationMath.valid(latitude, longitude)) {
        LatLng(latitude!!, longitude!!)
    } else {
        null
    }
}

@Composable
fun MapScreen(
    initialResourceId: String?,
    resources: List<Resource>,
    isLoading: Boolean,
    locationViewModel: LocationViewModel,
    onBackClick: () -> Unit
) {
    val context = LocalContext.current
    //observe the existing location ViewModel
    val locationState by locationViewModel.state
        .collectAsStateWithLifecycle()
    var selectedResourceId by rememberSaveable(initialResourceId) {
        mutableStateOf(initialResourceId)
    }
    var nearbyOnly by rememberSaveable {
        mutableStateOf(false)
    }
    val selectedResource = resources.firstOrNull {
        it.id == selectedResourceId
    }
    val selectedPosition = mapPosition(
        selectedResource?.latitude,
        selectedResource?.longitude
    )
    val locationAllowed =
        locationState.permission == LocationPermission.PRECISE ||
                locationState.permission == LocationPermission.APPROXIMATE
    val userPosition = if (locationAllowed) {
        mapPosition(
            locationState.latitude,
            locationState.longitude
        )
    } else {
        null
    }
    //only resources with valid coordinates can have map markers
    val mappableResources = resources.filter {
        LocationMath.valid(it.latitude, it.longitude)
    }
    val nearbyFilterActive = nearbyOnly && userPosition != null

    val visibleResources = if (nearbyFilterActive) {
        locationState.nearbyResources.map { it.resource }
    } else {
        mappableResources
    }
    //keep the selected resource visible even if it is
    //outside the user's selected distance radius
    val selectedOutsideRadius =
        nearbyFilterActive &&
                selectedPosition != null &&
                visibleResources.none {
                    it.id == selectedResourceId
                }
    val markerResources = if (
        selectedOutsideRadius && selectedResource != null
    ) {
        visibleResources + selectedResource
    } else {
        visibleResources
    }
    //default to downtown Toronto when no resource can be located
    val toronto = LatLng(43.6532, -79.3832)
    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(
            selectedPosition ?: toronto,
            if (selectedPosition != null) 15f else 11f
        )
    }
    //reposition the camera when the selected resource changes
    LaunchedEffect(selectedResourceId, selectedPosition) {
        if (selectedPosition != null) {
            cameraPositionState.position =
                CameraPosition.fromLatLngZoom(
                    selectedPosition,
                    15f
                )
        }
    }
    fun distanceTo(resource: Resource): Double? {
        val origin = userPosition ?: return null
        val destination = mapPosition(
            resource.latitude,
            resource.longitude
        ) ?: return null
        return LocationMath.distanceKm(
            origin.latitude,
            origin.longitude,
            destination.latitude,
            destination.longitude
        )
    }
    fun formatDistance(distance: Double): String {
        return String.format(
            Locale.CANADA,
            "%.1f km",
            distance
        )
    }
    //opens directions in Google Maps or a browser
    //no location permission is required to select a destination
    fun openDirections(destination: LatLng) {
        val directionsUri =
            Uri.parse("https://www.google.com/maps/dir/")
                .buildUpon()
                .appendQueryParameter("api", "1")
                .appendQueryParameter(
                    "destination",
                    "${destination.latitude},${destination.longitude}"
                )
                .build()
        try {
            context.startActivity(
                Intent(
                    Intent.ACTION_VIEW,
                    directionsUri
                )
            )
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(
                context,
                "No mapping application or browser is available.",
                Toast.LENGTH_SHORT
            ).show()
        } catch (_: SecurityException) {
            Toast.makeText(
                context,
                "Unable to open directions.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Resource Location",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )
        //interactive map occupies the upper part of the screen
        GoogleMap(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            cameraPositionState = cameraPositionState
        ) {
            //display all currently visible resource markers
            markerResources.forEach { resource ->
                val point = mapPosition(
                    resource.latitude,
                    resource.longitude
                )
                if (point != null) {
                    key(resource.id, point) {
                        val markerState = remember {
                            MarkerState(position = point)
                        }
                        val selected =
                            resource.id == selectedResourceId
                        Marker(
                            state = markerState,
                            title = resource.name,
                            snippet = resource.address,
                            icon = BitmapDescriptorFactory.defaultMarker(
                                if (selected) {
                                    BitmapDescriptorFactory.HUE_GREEN
                                } else {
                                    BitmapDescriptorFactory.HUE_RED
                                }
                            ),
                            onClick = {
                                selectedResourceId = resource.id
                                true
                            }
                        )
                    }
                }
            }
            //blue marker represents the user's available location
            userPosition?.let { point ->
                key(point) {
                    val markerState = remember {
                        MarkerState(position = point)
                    }
                    Marker(
                        state = markerState,
                        title = if (
                            locationState.permission ==
                            LocationPermission.APPROXIMATE
                        ) {
                            "Your approximate location"
                        } else {
                            "Your location"
                        },
                        icon = BitmapDescriptorFactory.defaultMarker(
                            BitmapDescriptorFactory.HUE_AZURE
                        )
                    )
                }
            }
        }
        //controls are scrollable independently of the map
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Location access",
                style = MaterialTheme.typography.titleMedium
            )
            LocationPermissionControl(locationViewModel)
            if (userPosition != null) {
                OutlinedButton(
                    onClick = {
                        cameraPositionState.position =
                            CameraPosition.fromLatLngZoom(
                                userPosition,
                                13f
                            )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Center on my location")
                }
            }
            HorizontalDivider()
            Text(
                text = "Distance filter",
                style = MaterialTheme.typography.titleMedium
            )
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = nearbyFilterActive,
                    enabled = userPosition != null,
                    onCheckedChange = {
                        nearbyOnly = it
                    }
                )
                Text("Show nearby resources only")
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(1.0, 5.0, 10.0, 20.0).forEach { radius ->
                    FilterChip(
                        selected =
                            locationState.radiusKm == radius,
                        enabled = userPosition != null,
                        onClick = {
                            locationViewModel.setRadiusKm(radius)
                            nearbyOnly = true
                        },
                        label = {
                            Text("${radius.toInt()} km")
                        }
                    )
                }
            }
            if (userPosition == null) {
                Text(
                    text = "Enable location to filter nearby resources. " +
                            "You can still browse the map.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Text(
                text = "Distances are straight-line estimates, " +
                        "not walking or driving distances.",
                style = MaterialTheme.typography.bodySmall
            )
            HorizontalDivider()
            Text(
                text = "Selected resource",
                style = MaterialTheme.typography.titleMedium
            )
            if (selectedResource != null) {
                Text(
                    text = selectedResource.name,
                    fontWeight = FontWeight.Bold
                )
                Text(selectedResource.address)
                distanceTo(selectedResource)?.let {
                    Text(
                        "Estimated distance: ${formatDistance(it)}"
                    )
                }
                if (selectedOutsideRadius) {
                    Text(
                        "This selected resource is outside " +
                                "your distance filter."
                    )
                }
                if (selectedPosition == null) {
                    Text(
                        "No verified map coordinates are available " +
                                "for this resource."
                    )
                }
            } else if (isLoading) {

                Text("Loading resource information…")
            } else {
                Text("Select a resource marker or list item.")
            }
            Button(
                onClick = {
                    selectedPosition?.let {
                        openDirections(it)
                    }
                },
                enabled = selectedPosition != null,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Get Directions")
            }
            HorizontalDivider()
            Text(
                text = if (nearbyFilterActive) {
                    "Nearby resources"
                } else {
                    "Mappable resources"
                },
                style = MaterialTheme.typography.titleMedium
            )
            Text("${visibleResources.size} resources found")
            if (visibleResources.isEmpty()) {
                Text(
                    if (isLoading) {
                        "Loading resources…"
                    } else if (nearbyFilterActive) {
                        "No resources within this radius. " +
                                "Try a larger distance."
                    } else {
                        "No resources with map coordinates are available."
                    }
                )
            }
            //users can also select a resource from the list
            visibleResources.forEach { resource ->
                OutlinedCard(
                    onClick = {
                        selectedResourceId = resource.id
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement =
                            Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = resource.name,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(resource.category)
                        Text(
                            text = resource.address,
                            style = MaterialTheme.typography.bodySmall
                        )
                        distanceTo(resource)?.let {
                            Text(
                                "Estimated distance: ${formatDistance(it)}"
                            )
                        }
                    }
                }
            }
            Text(
                text = "Contact the provider to confirm availability, " +
                        "eligibility and hours before travelling.",
                style = MaterialTheme.typography.bodySmall
            )
            OutlinedButton(
                onClick = onBackClick,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Back")
            }
        }
    }
}