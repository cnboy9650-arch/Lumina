package com.example.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

data class FoundPlace(
    val title: String,
    val subtitle: String,
    val fullLabel: String
)

object LocationHelper {

    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    /**
     * Fetches the user's real current device location via Android LocationManager
     * and reverse-geocodes it into a clean city/place name.
     */
    @SuppressLint("MissingPermission")
    suspend fun detectCurrentLocationName(context: Context): Result<String> = withContext(Dispatchers.IO) {
        if (!hasLocationPermission(context)) {
            return@withContext Result.failure(SecurityException("Location permission is required."))
        }
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return@withContext Result.failure(IllegalStateException("Location service unavailable."))

        val location = fetchBestLocation(context, locationManager)
            ?: return@withContext Result.failure(
                IllegalStateException("Unable to detect current location. Check GPS or search a place manually.")
            )

        val label = reverseGeocode(context, location.latitude, location.longitude)
            ?: String.format(Locale.US, "%.4f, %.4f", location.latitude, location.longitude)

        Result.success(label)
    }

    /**
     * Searches real places/cities/landmarks matching [query] using Android Geocoder.
     */
    suspend fun searchPlaces(context: Context, query: String): List<FoundPlace> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.length < 2 || !Geocoder.isPresent()) return@withContext emptyList()
        val geocoder = Geocoder(context, Locale.getDefault())
        val addresses: List<Address> = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                withTimeoutOrNull(5000L) {
                    suspendCancellableCoroutine { cont ->
                        geocoder.getFromLocationName(trimmed, 8, object : Geocoder.GeocodeListener {
                            override fun onGeocode(addresses: MutableList<Address>) {
                                if (cont.isActive) cont.resume(addresses)
                            }

                            override fun onError(errorMessage: String?) {
                                if (cont.isActive) cont.resume(emptyList())
                            }
                        })
                    }
                }.orEmpty()
            } else {
                @Suppress("DEPRECATION")
                geocoder.getFromLocationName(trimmed, 8).orEmpty()
            }
        } catch (_: Exception) {
            emptyList()
        }

        addresses.mapNotNull { addr ->
            formatFoundPlace(addr)
        }.distinctBy { it.fullLabel.lowercase(Locale.getDefault()) }
    }

    /**
     * Opens a post's location tag in the device's Maps app (with Google Maps web fallback).
     */
    fun openLocationInMaps(context: Context, locationTag: String) {
        val clean = locationTag.trim()
        if (clean.isBlank()) return
        val encoded = Uri.encode(clean)
        val geoIntent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$encoded")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(geoIntent)
        } catch (_: Exception) {
            val webIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://www.google.com/maps/search/?api=1&query=$encoded")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(webIntent)
            } catch (_: Exception) {
            }
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun fetchBestLocation(
        context: Context,
        locationManager: LocationManager
    ): Location? {
        val providers = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(LocationManager.FUSED_PROVIDER)
            }
            add(LocationManager.GPS_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
            add(LocationManager.PASSIVE_PROVIDER)
        }.filter { provider ->
            try {
                locationManager.allProviders.contains(provider)
            } catch (_: Exception) {
                false
            }
        }

        val lastKnown = providers.mapNotNull { provider ->
            try {
                locationManager.getLastKnownLocation(provider)
            } catch (_: Exception) {
                null
            }
        }.maxByOrNull { it.time }

        // If we have a recent fix (< 5 minutes), return immediately for instant UX
        if (lastKnown != null && (System.currentTimeMillis() - lastKnown.time) < 5 * 60 * 1000L) {
            return lastKnown
        }

        // Request a fresh single fix on Android 11+ (API 30+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val activeProvider = providers.firstOrNull { provider ->
                try {
                    locationManager.isProviderEnabled(provider)
                } catch (_: Exception) {
                    false
                }
            }
            if (activeProvider != null) {
                val fresh = withTimeoutOrNull(4500L) {
                    suspendCancellableCoroutine<Location?> { cont ->
                        val cancellationSignal = android.os.CancellationSignal()
                        cont.invokeOnCancellation { cancellationSignal.cancel() }
                        try {
                            locationManager.getCurrentLocation(
                                activeProvider,
                                cancellationSignal,
                                context.mainExecutor
                            ) { loc ->
                                if (cont.isActive) cont.resume(loc)
                            }
                        } catch (_: Exception) {
                            if (cont.isActive) cont.resume(null)
                        }
                    }
                }
                if (fresh != null) return fresh
            }
        }

        return lastKnown
    }

    private suspend fun reverseGeocode(
        context: Context,
        latitude: Double,
        longitude: Double
    ): String? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(context, Locale.getDefault())
        val addresses: List<Address> = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                withTimeoutOrNull(4500L) {
                    suspendCancellableCoroutine { cont ->
                        geocoder.getFromLocation(latitude, longitude, 1, object : Geocoder.GeocodeListener {
                            override fun onGeocode(addresses: MutableList<Address>) {
                                if (cont.isActive) cont.resume(addresses)
                            }

                            override fun onError(errorMessage: String?) {
                                if (cont.isActive) cont.resume(emptyList())
                            }
                        })
                    }
                }.orEmpty()
            } else {
                @Suppress("DEPRECATION")
                geocoder.getFromLocation(latitude, longitude, 1).orEmpty()
            }
        } catch (_: Exception) {
            emptyList()
        }
        return addresses.firstOrNull()?.let { formatFoundPlace(it)?.fullLabel }
    }

    private fun formatFoundPlace(addr: Address): FoundPlace? {
        val feature = addr.featureName?.trim().orEmpty()
        val subLocality = addr.subLocality?.trim().orEmpty()
        val locality = addr.locality?.trim().orEmpty()
        val admin = addr.adminArea?.trim().orEmpty()
        val country = addr.countryName?.trim().orEmpty()

        val primary = listOf(feature, subLocality, locality, admin)
            .firstOrNull { it.isNotBlank() && !it.all { ch -> ch.isDigit() } }
            ?: locality.ifBlank { admin }

        val secondaryParts = listOf(locality, admin, country)
            .filter { it.isNotBlank() && !it.equals(primary, ignoreCase = true) }
            .distinct()

        val title = primary.ifBlank { return null }
        val subtitle = secondaryParts.joinToString(", ")
        val fullLabel = if (subtitle.isNotBlank()) "$title, $subtitle" else title
        return FoundPlace(
            title = title.take(60),
            subtitle = subtitle.take(80),
            fullLabel = fullLabel.take(120)
        )
    }
}
