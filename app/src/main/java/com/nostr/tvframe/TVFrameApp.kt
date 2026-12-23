package com.nostr.tvframe

import android.app.Application
import android.os.Looper
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.request.CachePolicy
import com.nostr.tvframe.data.local.AppDatabase
import com.nostr.tvframe.data.local.SmbCredentialStore
import com.nostr.tvframe.data.local.UserPreferencesRepository
import com.nostr.tvframe.data.remote.WikimediaClient
import com.nostr.tvframe.data.repository.PhotoRepository
import com.nostr.tvframe.data.storage.SmartCacheManager
import com.nostr.tvframe.data.storage.SmbNetworkDataSource
import com.nostr.tvframe.data.storage.UsbStorageDataSource
import com.nostr.tvframe.data.sync.SyncStatusTracker
import com.nostr.tvframe.data.worker.PrefetchWorker
import com.nostr.tvframe.domain.model.UserPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Application singleton managing the dependency container, dynamic Coil DiskCache
 * (supporting hot-swappable USB cache expansion), and periodic WorkManager pre-fetching.
 */
class TVFrameApp : Application(), ImageLoaderFactory {

    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    lateinit var database: AppDatabase
        private set

    lateinit var preferencesRepository: UserPreferencesRepository
        private set

    lateinit var smbCredentialStore: SmbCredentialStore
        private set

    lateinit var usbStorageDataSource: UsbStorageDataSource
        private set

    lateinit var smbNetworkDataSource: SmbNetworkDataSource
        private set

    lateinit var smartCacheManager: SmartCacheManager
        private set

    lateinit var photoRepository: PhotoRepository
        private set

    lateinit var syncStatusTracker: SyncStatusTracker
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this

        database = AppDatabase.getInstance(this)
        preferencesRepository = UserPreferencesRepository(this)
        smbCredentialStore = SmbCredentialStore(this)
        usbStorageDataSource = UsbStorageDataSource(this, preferencesRepository)
        smbNetworkDataSource = SmbNetworkDataSource(smbCredentialStore)
        smartCacheManager = SmartCacheManager(
            context = this,
            photoDao = database.photoDao(),
            preferencesRepository = preferencesRepository,
            usbStorageDataSource = usbStorageDataSource
        )
        syncStatusTracker = SyncStatusTracker(this)
        photoRepository = PhotoRepository(
            context = this,
            database = database,
            photoDao = database.photoDao(),
            seenHistoryDao = database.seenHistoryDao(),
            wikimediaApi = WikimediaClient.apiService,
            usbStorageDataSource = usbStorageDataSource,
            smbNetworkDataSource = smbNetworkDataSource,
            smartCacheManager = smartCacheManager,
            preferencesRepository = preferencesRepository,
            syncStatusTracker = syncStatusTracker
        )

        // Register UsbHotPlugReceiver dynamically so implicit USB/media broadcasts are delivered
        // reliably on Android 11+ without exposing an unprotected manifest receiver.
        registerUsbHotPlugReceiver()
        PrefetchWorker.schedulePeriodicPrefetch(this)

        // Keep a settings snapshot for code that can't suspend (Coil's disk cache setup)
        applicationScope.launch {
            preferencesRepository.userPreferencesFlow.collect { latestPreferences = it }
        }

        // Verify mounted USB path on startup and prune expired cache entries
        applicationScope.launch {
            usbStorageDataSource.verifyUsbMountOrFallback()
            smartCacheManager.enforceStorageQuota()
        }
    }

    private fun registerUsbHotPlugReceiver() {
        val receiver = com.nostr.tvframe.receiver.UsbHotPlugReceiver()
        val mediaFilter = android.content.IntentFilter().apply {
            addAction(android.content.Intent.ACTION_MEDIA_MOUNTED)
            addAction(android.content.Intent.ACTION_MEDIA_UNMOUNTED)
            addAction(android.content.Intent.ACTION_MEDIA_EJECT)
            addAction(android.content.Intent.ACTION_MEDIA_BAD_REMOVAL)
            addAction(android.content.Intent.ACTION_MEDIA_REMOVED)
            addDataScheme("file")
        }
        val usbFilter = android.content.IntentFilter().apply {
            addAction(android.hardware.usb.UsbManager.ACTION_USB_DEVICE_ATTACHED)
            addAction(android.hardware.usb.UsbManager.ACTION_USB_DEVICE_DETACHED)
        }
        androidx.core.content.ContextCompat.registerReceiver(
            this,
            receiver,
            mediaFilter,
            androidx.core.content.ContextCompat.RECEIVER_EXPORTED
        )
        androidx.core.content.ContextCompat.registerReceiver(
            this,
            receiver,
            usbFilter,
            androidx.core.content.ContextCompat.RECEIVER_EXPORTED
        )
    }

    /**
     * Dynamically configures Coil's DiskCache to use the external USB cache directory
     * when available and mounted, or seamlessly falls back to internal TV flash cache.
     */
    override fun newImageLoader(): ImageLoader {
        val okHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val request = chain.request().newBuilder()
                    .header(
                        "User-Agent",
                        "TVFrame/${BuildConfig.VERSION_NAME} (Android TV; https://primal.net/s)"
                    )
                    .build()
                chain.proceed(request)
            }
            .build()

        return ImageLoader.Builder(this)
            .okHttpClient(okHttpClient)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.22)
                    .build()
            }
            .diskCache {
                // Coil builds the disk cache lazily on first use. Settings come from the snapshot
                // kept up to date in onCreate, so nothing blocks here waiting for DataStore.
                val prefs = cacheSettingsForDiskCache()
                val activeCacheDir: File = smartCacheManager.resolveCacheDirectory(prefs.useUsbForImageCache)
                val maxQuotaBytes = prefs.cacheQuotaMb.toLong() * 1024L * 1024L
                DiskCache.Builder()
                    .directory(File(activeCacheDir, "coil_image_cache"))
                    .maxSizeBytes(maxQuotaBytes)
                    .build()
            }
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .crossfade(true)
            .build()
    }

    /** Latest settings, collected in the background from DataStore (null until the first read). */
    @Volatile
    private var latestPreferences: UserPreferences? = null

    /**
     * Settings for building Coil's disk cache. Uses the background snapshot. If Coil asks before
     * the first read has finished, it waits briefly for it, but only on a background thread; on
     * the main thread it never blocks and uses the defaults instead.
     */
    private fun cacheSettingsForDiskCache(): UserPreferences {
        latestPreferences?.let { return it }
        if (Looper.myLooper() == Looper.getMainLooper()) return UserPreferences()
        return runCatching {
            runBlocking(Dispatchers.IO) {
                withTimeoutOrNull(2_000) { preferencesRepository.userPreferencesFlow.first() }
            }
        }.getOrNull() ?: UserPreferences()
    }

    companion object {
        lateinit var instance: TVFrameApp
            private set
    }
}
