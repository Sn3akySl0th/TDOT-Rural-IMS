package com.tdot.incidentassist.data

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.tasks.await

object LocationHelper {
    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocation(context: Context): Result<Location> {
        return try {
            val client = LocationServices.getFusedLocationProviderClient(context)
            val cts = CancellationTokenSource()
            val fresh = client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token).await()
            val loc = fresh ?: client.lastLocation.await()
            if (loc != null) Result.success(loc)
            else Result.failure(Exception("GPS fix unavailable. Move to clear sky view and try again."))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
