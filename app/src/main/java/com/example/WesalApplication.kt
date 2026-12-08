package com.example

import android.app.Application
import android.content.ComponentCallbacks2
import android.content.res.Configuration
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.request.CachePolicy
import com.example.data.config.BackendConfigValidator
import com.example.data.media.MediaCompressor
import com.example.lifecycle.ErrorDomain
import com.example.lifecycle.WesalActivityLifecycleLogger
import com.example.lifecycle.WesalCrashlytics
import java.io.File

class WesalApplication : Application(), ImageLoaderFactory {

    @Volatile
    private var cachedImageLoader: ImageLoader? = null

    override fun onCreate() {
        super.onCreate()
        WesalCrashlytics.initialize(this)
        val startupValidation = BackendConfigValidator.validateStartup(this)
        if (!startupValidation.isValid) {
            WesalCrashlytics.logWarning(
                domain = ErrorDomain.SYSTEM,
                stage = "backend_config_startup",
                message = startupValidation.errors.joinToString(separator = "; "),
            )
        }
        runCatching { com.example.data.ai.configureAppCheck(this, null) }
            .onFailure { err ->
                WesalCrashlytics.logWarning(
                    domain = ErrorDomain.SYSTEM,
                    stage = "app_check_app_on_create",
                    message = err.message ?: "App Check initialization skipped",
                    throwable = err,
                )
            }
        registerActivityLifecycleCallbacks(WesalActivityLifecycleLogger)
        WesalActivityLifecycleLogger.installUncaughtExceptionLogger()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        WesalActivityLifecycleLogger.logApplicationConfigurationChange(newConfig)
    }

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        when {
            level >= ComponentCallbacks2.TRIM_MEMORY_MODERATE -> {
                MediaCompressor.clearBitmapCache()
                cachedImageLoader?.memoryCache?.clear()
            }
            level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN ||
                level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW -> {
                MediaCompressor.trimBitmapCache()
                cachedImageLoader?.memoryCache?.clear()
            }
        }
    }

    @Suppress("DEPRECATION")
    override fun onLowMemory() {
        super.onLowMemory()
        MediaCompressor.clearBitmapCache()
        cachedImageLoader?.memoryCache?.clear()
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
            .also { cachedImageLoader = it }
    }
}
