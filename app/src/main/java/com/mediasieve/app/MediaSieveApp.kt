package com.mediasieve.app

import android.app.Application
import android.os.Build
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.decode.VideoFrameDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.mediasieve.app.data.ai.AiMediaAnalyzer
import com.mediasieve.app.data.db.AppDatabase
import com.mediasieve.app.data.prefs.PrivacySettingsStore
import com.mediasieve.app.data.storage.FileOperationManager
import com.mediasieve.app.data.storage.FolderBrowserRepository

class MediaSieveApp : Application(), ImageLoaderFactory {

    lateinit var database: AppDatabase
        private set
    lateinit var settingsStore: PrivacySettingsStore
        private set
    lateinit var folderRepository: FolderBrowserRepository
        private set
    lateinit var fileOperationManager: FileOperationManager
        private set
    lateinit var aiAnalyzer: AiMediaAnalyzer
        private set

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.getInstance(this)
        settingsStore = PrivacySettingsStore(this)
        folderRepository = FolderBrowserRepository()
        fileOperationManager = FileOperationManager(this, folderRepository.storageRoot)
        aiAnalyzer = AiMediaAnalyzer()
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .components {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    add(ImageDecoderDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
                add(VideoFrameDecoder.Factory())
            }
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.28)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("coil_media_cache"))
                    .maxSizeBytes(128L * 1024L * 1024L)
                    .build()
            }
            .crossfade(120)
            .build()
    }
}
