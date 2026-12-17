/**
 * ============================================================================
 * APPLICATION SINGLETON & DEPENDENCY WIRING (BorrowBuddyApp.kt)
 * ============================================================================
 *
 * WHAT THIS FILE DOES:
 * Initializes core app-wide singletons once when Android launches BorrowBuddy:
 * 1. `SecureSessionStore`: Android Keystore-encrypted cookie & user cache.
 * 2. `BorrowBuddyApi`: OkHttp REST client talking to our live HTTPS backend.
 * 3. `BorrowBuddyRepository`: In-memory + disk Stale-While-Revalidate cache.
 * 4. `SessionStateHolder`: Observable login session, unread badge & theme state.
 * 5. `ImageLoader` (Coil): 25% RAM + 64 MB disk image cache + SVG decoder.
 *
 * TEACHER QUICK EXPLANATION:
 * "Sir/Ma'am, this is the Application class registered in AndroidManifest.xml.
 * It initializes our encrypted session store, HTTP API client, repository cache,
 * and Coil image loader once at startup so every screen shares them smoothly."
 * ============================================================================
 */
package com.iiitnr.borrowbuddy

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.SvgDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.iiitnr.borrowbuddy.data.BorrowBuddyApi
import com.iiitnr.borrowbuddy.data.BorrowBuddyRepository
import com.iiitnr.borrowbuddy.data.SecureSessionStore
import com.iiitnr.borrowbuddy.ui.state.SessionStateHolder
import java.io.File

class BorrowBuddyApp : Application(), ImageLoaderFactory {

    lateinit var sessionStore: SecureSessionStore
        private set

    lateinit var api: BorrowBuddyApi
        private set

    lateinit var repository: BorrowBuddyRepository
        private set

    lateinit var sessionState: SessionStateHolder
        private set

    override fun onCreate() {
        super.onCreate()
        sessionStore = SecureSessionStore(this)
        api = BorrowBuddyApi(sessionStore, cacheDir)
        repository = BorrowBuddyRepository(api, sessionStore)
        sessionState = SessionStateHolder(api, sessionStore, repository)
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .okHttpClient(api.httpClient)
            .components {
                add(SvgDecoder.Factory())
            }
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(cacheDir, "coil_image_cache"))
                    .maxSizeBytes(64L * 1024 * 1024)
                    .build()
            }
            .crossfade(120)
            .respectCacheHeaders(false)
            .build()
    }
}
