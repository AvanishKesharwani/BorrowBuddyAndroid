/**
 * ============================================================================
 * ENCRYPTED SESSION & KEYSTORE SECURITY LAYER (SecureSessionStore.kt)
 * ============================================================================
 *
 * WHAT THIS FILE DOES:
 * Acts as OkHttp's `CookieJar` and local secure storage for BorrowBuddy:
 * 1. Captures the `campus_session` HTTP-only JWT cookie sent by `/api/auth/login`
 *    and `/api/auth/register` over HTTPS.
 * 2. Encrypts the cookie and cached `UserSummary` using hardware-backed
 *    Android Keystore (`AES/GCM/NoPadding`, 256-bit key) before saving to
 *    private `SharedPreferences`.
 * 3. Only attaches the cookie to HTTPS requests destined for `borrowbuddy-iiitnr.vercel.app`.
 * 4. Caches the public Explore catalog JSON (`explore_items_cache.json`) for
 *    instant offline/startup rendering, and stores UI theme preferences.
 *
 * TEACHER QUICK EXPLANATION:
 * "Sir/Ma'am, this is our mobile security layer. Even though our backend uses
 * HTTP-only JWT cookies, on Android we intercept and encrypt that session cookie
 * inside the phone's hardware Android Keystore using AES-256-GCM so no plain
 * token is ever written to disk."
 * ============================================================================
 */
package com.iiitnr.borrowbuddy.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.iiitnr.borrowbuddy.AppConfig
import com.iiitnr.borrowbuddy.ui.theme.ThemePreference
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import java.io.File
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Hardware-backed Android Keystore AES-256-GCM storage for the HTTP-only session cookie
 * (`campus_session`) and cached user profile summary so app startup is instantaneous.
 */
class SecureSessionStore(context: Context) : CookieJar {
    private val securePrefs = context.getSharedPreferences(SECURE_PREFS_NAME, Context.MODE_PRIVATE)
    private val uiPrefs = context.getSharedPreferences(UI_PREFS_NAME, Context.MODE_PRIVATE)
    private val exploreCacheFile = File(context.cacheDir, "explore_items_cache.json")

    @Volatile
    private var cachedCookie: Cookie? = loadPersistedCookie()

    // [PRESENTATION]: Intercepts the HTTP-only `campus_session` cookie and encrypts it via Android Keystore
    @Synchronized
    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        if (!url.isHttps || url.host != AppConfig.BASE_HOST) return
        val sessionCookie = cookies.firstOrNull { it.name == AppConfig.AUTH_COOKIE_NAME } ?: return

        val now = System.currentTimeMillis()
        if (sessionCookie.value.isBlank() || sessionCookie.expiresAt <= now) {
            clearSession()
        } else {
            cachedCookie = sessionCookie
            persistCookie(sessionCookie)
        }
    }

    @Synchronized
    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        if (!url.isHttps || url.host != AppConfig.BASE_HOST) return emptyList()
        val cookie = cachedCookie ?: return emptyList()
        if (cookie.expiresAt <= System.currentTimeMillis()) {
            clearSession()
            return emptyList()
        }
        return if (cookie.matches(url)) listOf(cookie) else emptyList()
    }

    @Synchronized
    fun hasActiveSession(): Boolean {
        val cookie = cachedCookie ?: return false
        if (cookie.expiresAt <= System.currentTimeMillis()) {
            clearSession()
            return false
        }
        return cookie.value.isNotBlank()
    }

    fun saveCachedUserJson(userJson: String) {
        runCatching {
            val encrypted = encrypt(userJson)
            securePrefs.edit().putString(KEY_ENCRYPTED_USER, encrypted).apply()
        }
    }

    fun loadCachedUserJson(): String? {
        if (!hasActiveSession()) return null
        val encrypted = securePrefs.getString(KEY_ENCRYPTED_USER, null) ?: return null
        return runCatching { decrypt(encrypted) }.getOrNull()
    }

    fun saveExploreCacheJson(jsonString: String) {
        runCatching { exploreCacheFile.writeText(jsonString) }
    }

    fun loadExploreCacheJson(): String? {
        return runCatching {
            if (exploreCacheFile.exists()) exploreCacheFile.readText() else null
        }.getOrNull()
    }

    @Synchronized
    fun clearSession() {
        cachedCookie = null
        securePrefs.edit()
            .remove(KEY_ENCRYPTED_COOKIE)
            .remove(KEY_COOKIE_EXPIRY)
            .remove(KEY_ENCRYPTED_USER)
            .apply()
    }

    fun getThemePreference(): ThemePreference {
        val name = uiPrefs.getString(KEY_THEME_PREF, ThemePreference.SYSTEM.name)
        return ThemePreference.entries.firstOrNull { it.name == name } ?: ThemePreference.SYSTEM
    }

    fun setThemePreference(preference: ThemePreference) {
        uiPrefs.edit().putString(KEY_THEME_PREF, preference.name).apply()
    }

    private fun persistCookie(cookie: Cookie) {
        runCatching {
            val encrypted = encrypt(cookie.value)
            securePrefs.edit()
                .putString(KEY_ENCRYPTED_COOKIE, encrypted)
                .putLong(KEY_COOKIE_EXPIRY, cookie.expiresAt)
                .apply()
        }
    }

    private fun loadPersistedCookie(): Cookie? {
        val encrypted = securePrefs.getString(KEY_ENCRYPTED_COOKIE, null) ?: return null
        val expiresAt = securePrefs.getLong(KEY_COOKIE_EXPIRY, 0L)
        if (expiresAt <= System.currentTimeMillis()) {
            securePrefs.edit().clear().apply()
            return null
        }
        val decrypted = runCatching { decrypt(encrypted) }.getOrNull() ?: return null
        if (decrypted.isBlank()) return null

        return Cookie.Builder()
            .name(AppConfig.AUTH_COOKIE_NAME)
            .value(decrypted)
            .domain(AppConfig.BASE_HOST)
            .path("/")
            .expiresAt(expiresAt)
            .secure()
            .httpOnly()
            .build()
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEYSTORE_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEYSTORE_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun encrypt(plainText: String): String {
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val cipherText = cipher.doFinal(plainText.toByteArray(StandardCharsets.UTF_8))
        val combined = ByteArray(1 + iv.size + cipherText.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(cipherText, 0, combined, 1 + iv.size, cipherText.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decrypt(encoded: String): String {
        val combined = Base64.decode(encoded, Base64.NO_WRAP)
        val ivLength = combined[0].toInt() and 0xFF
        val iv = combined.copyOfRange(1, 1 + ivLength)
        val cipherText = combined.copyOfRange(1 + ivLength, combined.size)
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
        val plainBytes = cipher.doFinal(cipherText)
        return String(plainBytes, StandardCharsets.UTF_8)
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEYSTORE_ALIAS = "borrowbuddy_session_aes_key"
        private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val SECURE_PREFS_NAME = "borrowbuddy_secure_session"
        private const val UI_PREFS_NAME = "borrowbuddy_ui_prefs"
        private const val KEY_ENCRYPTED_COOKIE = "enc_campus_session"
        private const val KEY_COOKIE_EXPIRY = "campus_session_expiry"
        private const val KEY_ENCRYPTED_USER = "enc_cached_user"
        private const val KEY_THEME_PREF = "theme_preference"
    }
}
