package com.liquidcinema

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import com.liquidcinema.data.worker.SourceRefreshScheduler
import dagger.Lazy
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okio.Path.Companion.toOkioPath
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Inject

/**
 * Application entry point configuring Hilt DI, Hilt WorkManager, periodic source refresh,
 * and shared Coil 3 image caching.
 */
@HiltAndroidApp
class LiquidCinemaApp : Application(), SingletonImageLoader.Factory, Configuration.Provider {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Inject
    lateinit var okHttpClient: Lazy<OkHttpClient>

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var sourceRefreshScheduler: Lazy<SourceRefreshScheduler>

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        // Schedule periodic 12-hour config refresh off the main thread to keep cold start < 2s.
        appScope.launch {
            sourceRefreshScheduler.get().schedule(this@LiquidCinemaApp, intervalHours = 12)
        }
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        val clientProvider = {
            if (::okHttpClient.isInitialized) {
                okHttpClient.get()
            } else {
                OkHttpClient.Builder()
                    .connectTimeout(8, TimeUnit.SECONDS)
                    .readTimeout(12, TimeUnit.SECONDS)
                    .build()
            }
        }
        return ImageLoader.Builder(context)
            .components {
                add(OkHttpNetworkFetcherFactory(callFactory = clientProvider))
            }
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, 0.22)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(context.cacheDir, "poster_cache").toOkioPath())
                    .maxSizeBytes(120L * 1024L * 1024L)
                    .build()
            }
            .crossfade(220)
            .build()
    }
}
