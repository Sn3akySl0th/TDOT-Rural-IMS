package com.tdot.incidentassist.data

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.tasks.await

object LocationHelper {
    private const val MIN_MOVING_SPEED_MPS = 1.5f // ~3.4 mph
    private const val BEARING_MAX_AGE_MS = 10 * 60 * 1000L // 10 minutes

    @Volatile
    private var lastMovingBearingDeg: Float? = null

    @Volatile
    private var lastMovingBearingTimeMs: Long = 0L

    /**
     * Records a GPS bearing when the vehicle is actually moving so that stopping
     * on the shoulder to start an incident still retains the travel direction.
     */
    fun recordMovingBearing(loc: Location) {
        if (loc.hasBearing() && (!loc.hasSpeed() || loc.speed >= MIN_MOVING_SPEED_MPS)) {
            lastMovingBearingDeg = loc.bearing
            lastMovingBearingTimeMs = System.currentTimeMillis()
        }
    }

    /**
     * Returns the location's live bearing if moving, or falls back to the most recent
     * moving bearing from the last 10 minutes when stationary.
     */
    fun effectiveBearing(loc: Location): Float? {
        if (loc.hasBearing() && (!loc.hasSpeed() || loc.speed >= MIN_MOVING_SPEED_MPS)) {
            recordMovingBearing(loc)
            return loc.bearing
        }
        val age = System.currentTimeMillis() - lastMovingBearingTimeMs
        return if (lastMovingBearingDeg != null && age in 0..BEARING_MAX_AGE_MS) {
            lastMovingBearingDeg
        } else {
            loc.takeIf { it.hasBearing() }?.bearing
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocation(context: Context): Result<Location> {
        return try {
            val client = LocationServices.getFusedLocationProviderClient(context)
            val cts = CancellationTokenSource()
            val fresh = client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token).await()
            val loc = fresh ?: client.lastLocation.await()
            if (loc != null) {
                recordMovingBearing(loc)
                Result.success(loc)
            } else {
                Result.failure(Exception("GPS fix unavailable. Move to clear sky view and try again."))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
