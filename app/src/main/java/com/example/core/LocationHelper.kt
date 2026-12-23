package com.example.core

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.tasks.await

private const val TAG = "LocationHelper"

data class SpatialFix(
    val latitude: Double = 30.0444,
    val longitude: Double = 31.2357,
    val label: String = "القاهرة (افتراضي)",
    val isLiveGps: Boolean = false
)

object LocationHelper {
    @SuppressLint("MissingPermission")
    suspend fun fetchCurrentLocation(context: Context): SpatialFix {
        return try {
            val client = LocationServices.getFusedLocationProviderClient(context)
            val loc = client.lastLocation.await()
                ?: client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, null).await()
            if (loc != null) {
                SpatialFix(
                    latitude = loc.latitude,
                    longitude = loc.longitude,
                    label = String.format("GPS %.4f, %.4f", loc.latitude, loc.longitude),
                    isLiveGps = true
                )
            } else {
                SpatialFix()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Location fetch fallback: ${e.message}")
            SpatialFix()
        }
    }

    fun openInGoogleMaps(context: Context, latitude: Double, longitude: Double, query: String) {
        try {
            val encoded = Uri.encode(query)
            val geoUri = Uri.parse("geo:$latitude,$longitude?q=$encoded")
            val intent = Intent(Intent.ACTION_VIEW, geoUri).apply {
                setPackage("com.google.android.apps.maps")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
            } else {
                val webUri = Uri.parse("https://www.google.com/maps/search/?api=1&query=$encoded")
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, webUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to open Google Maps: ${e.message}")
        }
    }
}
