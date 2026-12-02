package com.example.sensor

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.core.content.ContextCompat
import com.example.domain.GeoPoint
import com.example.domain.TarakanFaultGeo

object LocationHelper {
    fun hasCoarseLocationPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun getBestKnownOrTarakanCenter(context: Context): Pair<GeoPoint, Boolean> {
        if (!hasCoarseLocationPermission(context)) {
            return TarakanFaultGeo.TARAKAN_CENTER to false
        }
        return try {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            val providers = lm?.getProviders(true).orEmpty()
            var bestLat: Double? = null
            var bestLon: Double? = null
            var bestTime = Long.MIN_VALUE

            for (provider in providers) {
                @Suppress("MissingPermission")
                val loc = lm?.getLastKnownLocation(provider)
                if (loc != null && loc.time > bestTime) {
                    bestTime = loc.time
                    bestLat = loc.latitude
                    bestLon = loc.longitude
                }
            }

            if (bestLat != null && bestLon != null) {
                GeoPoint(bestLat, bestLon, "Lokasi Perangkat") to true
            } else {
                TarakanFaultGeo.TARAKAN_CENTER to false
            }
        } catch (_: SecurityException) {
            TarakanFaultGeo.TARAKAN_CENTER to false
        } catch (_: Exception) {
            TarakanFaultGeo.TARAKAN_CENTER to false
        }
    }
}
