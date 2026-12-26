package com.levelupirl.app.training

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.core.location.LocationListenerCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.location.LocationRequestCompat
import com.levelupirl.domain.training.RoutePoint

/** Where positions come from during a run, walk or ride. */
interface GpsSource {
    /** The player allowed the exact location; the approximate one is too rough to measure anything. */
    fun isAllowed(): Boolean

    /** GPS is switched on in the phone. */
    fun isOn(): Boolean
    fun start(onPoint: (RoutePoint) -> Unit)
    fun stop()
}

/** The phone's GPS, without Google services: works everywhere and offline. */
class PhoneGps(private val context: Context, private val now: () -> Long) : GpsSource {
    private val manager = context.getSystemService(LocationManager::class.java)
    private var listener: LocationListenerCompat? = null

    override fun isAllowed() = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    override fun isOn() = manager != null && LocationManager.GPS_PROVIDER in manager.allProviders && manager.isProviderEnabled(LocationManager.GPS_PROVIDER)

    @SuppressLint("MissingPermission") // isAllowed() checks it
    override fun start(onPoint: (RoutePoint) -> Unit) {
        if (listener != null || manager == null || !isAllowed() || LocationManager.GPS_PROVIDER !in manager.allProviders) return
        // The phone's clock, because the workout's times come from it too and the GPS clock can differ.
        val new = LocationListenerCompat { l: Location -> onPoint(RoutePoint(now(), l.latitude, l.longitude, if (l.hasAccuracy()) l.accuracy else UNKNOWN)) }
        val request = LocationRequestCompat.Builder(INTERVAL_MS).setQuality(LocationRequestCompat.QUALITY_HIGH_ACCURACY).build()
        listener = new
        LocationManagerCompat.requestLocationUpdates(manager, LocationManager.GPS_PROVIDER, request, new, Looper.getMainLooper())
    }

    override fun stop() {
        listener?.let { manager?.removeUpdates(it) }
        listener = null
    }

    private companion object {
        const val INTERVAL_MS = 1_000L
        const val UNKNOWN = 1_000f
    }
}
