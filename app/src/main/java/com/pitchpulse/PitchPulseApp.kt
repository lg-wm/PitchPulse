package com.pitchpulse

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.request.CachePolicy
import com.pitchpulse.data.local.PitchPulseDatabase
import com.pitchpulse.data.local.SettingsRepository
import com.pitchpulse.data.repository.FootballRepository

class AppContainer(app: Application) {
    private val database: PitchPulseDatabase = PitchPulseDatabase.getInstance(app)
    val settings: SettingsRepository = SettingsRepository(app)
    val repository: FootballRepository = FootballRepository(database.dao(), settings)
}

class PitchPulseApp : Application(), ImageLoaderFactory {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("coil_image_cache"))
                    .maxSizeBytes(64L * 1024L * 1024L)
                    .build()
            }
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .respectCacheHeaders(false)
            .crossfade(150)
            .build()
    }
}
