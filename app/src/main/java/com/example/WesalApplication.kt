package com.example

import android.app.Application
import android.content.res.Configuration
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.request.CachePolicy
import com.example.data.config.BackendConfigValidator
import com.example.lifecycle.WesalActivityLifecycleLogger
import com.example.lifecycle.WesalCrashlytics
import java.io.File

class WesalApplication : Application(), ImageLoaderFactory {

    override fun onCreate() {
        super.onCreate()
        WesalCrashlytics.initialize(this)
        BackendConfigValidator.validateStartup(this)
        registerActivityLifecycleCallbacks(WesalActivityLifecycleLogger)
        WesalActivityLifecycleLogger.installUncaughtExceptionLogger()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        WesalActivityLifecycleLogger.logApplicationConfigurationChange(newConfig)
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.20)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(cacheDir, "wesal_image_cache"))
                    .maxSizeBytes(64L * 1024L * 1024L)
                    .build()
            }
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .respectCacheHeaders(false)
            .crossfade(180)
            .build()
    }
}
