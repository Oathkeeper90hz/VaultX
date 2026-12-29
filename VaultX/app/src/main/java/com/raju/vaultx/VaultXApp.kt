package com.raju.vaultx

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.VideoFrameDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.raju.vaultx.data.db.AppDatabase
import com.raju.vaultx.data.fs.FileSystemRepository
import com.raju.vaultx.data.fs.StorageAnalyzerUseCase
import com.raju.vaultx.data.prefs.PreferencesManager
import com.raju.vaultx.data.vault.VaultAuthManager
import com.raju.vaultx.data.vault.VaultCryptoEngine
import com.raju.vaultx.data.vault.VaultRepository
import com.raju.vaultx.service.media.AudioArtFetcher
import com.raju.vaultx.service.media.VaultThumbFetcher
import com.raju.vaultx.service.transfer.HighSpeedTransferEngine
import java.io.File

class VaultXApp : Application(), ImageLoaderFactory {

    lateinit var db: AppDatabase
        private set
    lateinit var prefs: PreferencesManager
        private set
    lateinit var fsRepo: FileSystemRepository
        private set
    lateinit var analyzerUseCase: StorageAnalyzerUseCase
        private set
    lateinit var vaultCrypto: VaultCryptoEngine
        private set
    lateinit var vaultAuth: VaultAuthManager
        private set
    lateinit var vaultRepo: VaultRepository
        private set
    lateinit var transferEngine: HighSpeedTransferEngine
        private set

    override fun onCreate() {
        super.onCreate()
        db = AppDatabase.getInstance(this)
        prefs = PreferencesManager(this)
        fsRepo = FileSystemRepository(this, db)
        analyzerUseCase = StorageAnalyzerUseCase()
        vaultCrypto = VaultCryptoEngine()
        vaultAuth = VaultAuthManager(this)
        vaultRepo = VaultRepository(this, db, vaultCrypto)
        transferEngine = HighSpeedTransferEngine(this, fsRepo)
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.18)
                    .build()
            }
            .diskCache {
                DiskCache.Builder(this)
                    .directory(File(cacheDir, "coil_thumb_cache"))
                    .maxSizeBytes(80L * 1024L * 1024L)
                    .build()
            }
            .components {
                add(VideoFrameDecoder.Factory())
                add(VaultThumbFetcher.Factory(this@VaultXApp, vaultCrypto))
                add(AudioArtFetcher.Factory(this@VaultXApp, vaultCrypto))
            }
            .crossfade(false)
            .build()
    }
}
