package com.tdot.incidentassist

import android.app.Application
import com.tdot.incidentassist.data.AppDatabase
import org.osmdroid.config.Configuration
import java.io.File

class TdotApp : Application() {
    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }

    override fun onCreate() {
        super.onCreate()
        // Configure osmdroid tile cache and user agent per OSM tile policy
        val osmConfig = Configuration.getInstance()
        osmConfig.userAgentValue = "$packageName/1.0 (TDOT Rural HELP field tool)"
        val basePath = File(cacheDir, "osmdroid")
        osmConfig.osmdroidBasePath = basePath
        osmConfig.osmdroidTileCache = File(basePath, "tiles")
    }
}
