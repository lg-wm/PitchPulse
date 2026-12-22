package com.pitchpulse.data.local

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

data class RegionOption(
    val code: String,
    val label: String,
    val flag: String,
)

object RegionDetector {

    val SUPPORTED_REGIONS: List<RegionOption> = listOf(
        RegionOption("IN", "India", "🇮🇳"),
        RegionOption("GB", "United Kingdom", "🇬🇧"),
        RegionOption("ES", "Spain", "🇪🇸"),
        RegionOption("DE", "Germany", "🇩🇪"),
        RegionOption("FR", "France", "🇫🇷"),
        RegionOption("IT", "Italy", "🇮🇹"),
        RegionOption("SA", "Saudi Arabia", "🇸🇦"),
        RegionOption("US", "United States", "🇺🇸"),
        RegionOption("NL", "Netherlands", "🇳🇱"),
        RegionOption("PT", "Portugal", "🇵🇹"),
    )

    fun hasCoarseLocationPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED

    fun labelForCode(code: String?): String {
        if (code.isNullOrBlank()) return Locale.getDefault().displayCountry.ifBlank { "Global" }
        val normalized = code.uppercase(Locale.US)
        SUPPORTED_REGIONS.firstOrNull { it.code == normalized }?.let {
            return "${it.flag} ${it.label}"
        }
        return Locale("", normalized).displayCountry.ifBlank { normalized }
    }

    fun effectiveRegionCode(savedRegionCode: String?): String {
        val saved = savedRegionCode?.trim()?.uppercase(Locale.US)
        if (!saved.isNullOrBlank() && saved.length == 2) return saved
        val localeCountry = Locale.getDefault().country.uppercase(Locale.US)
        return if (localeCountry.length == 2) localeCountry else "IN"
    }

    /**
     * Best-effort approximate country code using Geocoder on the last known location
     * (only when ACCESS_COARSE_LOCATION is already granted), falling back to Locale.
     */
    @SuppressLint("MissingPermission")
    suspend fun detectCountryCode(context: Context): String = withContext(Dispatchers.IO) {
        val fallback = Locale.getDefault().country.uppercase(Locale.US).takeIf { it.length == 2 } ?: "IN"
        if (!hasCoarseLocationPermission(context)) return@withContext fallback

        val location = runCatching {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
            val providers = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER, LocationManager.GPS_PROVIDER)
            providers.mapNotNull { provider ->
                runCatching {
                    if (lm.isProviderEnabled(provider)) lm.getLastKnownLocation(provider) else null
                }.getOrNull()
            }.maxByOrNull(Location::getTime)
        }.getOrNull() ?: return@withContext fallback

        if (!Geocoder.isPresent()) return@withContext fallback

        runCatching {
            val geocoder = Geocoder(context, Locale.getDefault())
            val countryCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                var resolved: String? = null
                val latch = java.util.concurrent.CountDownLatch(1)
                geocoder.getFromLocation(location.latitude, location.longitude, 1) { addresses ->
                    resolved = addresses.firstOrNull()?.countryCode
                    latch.countDown()
                }
                latch.await(2, java.util.concurrent.TimeUnit.SECONDS)
                resolved
            } else {
                @Suppress("DEPRECATION")
                geocoder.getFromLocation(location.latitude, location.longitude, 1)
                    ?.firstOrNull()
                    ?.countryCode
            }
            countryCode?.uppercase(Locale.US)?.takeIf { it.length == 2 } ?: fallback
        }.getOrDefault(fallback)
    }
}
