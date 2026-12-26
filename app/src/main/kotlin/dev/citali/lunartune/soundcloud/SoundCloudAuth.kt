/*
 * LunarTune (2026)
 * © cognitiveshadows03 — github.com/cognitiveshadows03
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 *
 * Portions Copyright (C) 2026 alan7383 / KittyTune contributors — adapted from KittyTune's
 * TokenManager / SessionManager / PkceHelper (github.com/alan7383/kittytune, GPL-3.0). Modified.
 */

package dev.citali.lunartune.soundcloud

import android.content.Context
import android.util.Base64
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import timber.log.Timber
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.TimeUnit

/**
 * SoundCloud account state for the whole app: the OAuth session (official-app style PKCE
 * login through Custom Tabs, refresh-token rotation) and the guest flag.
 *
 * Guest mode is the default: every public api-v2 endpoint works with only a client_id, so
 * search, charts and playback need no account. Signing in adds the user's likes, playlists
 * and feed (api-mobile endpoints).
 */
object SoundCloudAuth {

    private const val PREFS_NAME = "soundcloud_auth"
    private const val KEY_ACCESS_TOKEN = "access_token"
    private const val KEY_REFRESH_TOKEN = "refresh_token"
    private const val KEY_EXPIRES_AT = "expires_at"
    private const val KEY_IS_GUEST = "is_guest"

    private const val AUTH_TOKEN_URL = "https://api-auth.soundcloud.com/oauth/token"
    private const val DEFAULT_TOKEN_VALIDITY_MS = 25 * 60 * 1000L
    private const val REFRESH_SKEW_MS = 5 * 60 * 1000L

    @Volatile
    private var appContext: Context? = null

    private val refreshMutex = Mutex()

    private val http: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    /** call once from the application, before any SoundCloud feature runs */
    fun attach(context: Context) {
        appContext = context.applicationContext
    }

    fun appContextOrNull(): Context? = appContext

    /** the auth HTTP stack, shared with the login exchange */
    fun httpForLogin(): OkHttpClient = http

    private val prefs
        get() = appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun accessToken(): String? = prefs?.getString(KEY_ACCESS_TOKEN, null)?.takeIf { it.isNotBlank() }

    fun refreshToken(): String? = prefs?.getString(KEY_REFRESH_TOKEN, null)?.takeIf { it.isNotBlank() }

    fun expiresAt(): Long = prefs?.getLong(KEY_EXPIRES_AT, 0L) ?: 0L

    fun hasSession(): Boolean = accessToken() != null

    fun isGuest(): Boolean = !hasSession() || (prefs?.getBoolean(KEY_IS_GUEST, false) ?: false)

    fun setGuest(guest: Boolean) {
        prefs?.edit()?.putBoolean(KEY_IS_GUEST, guest)?.apply()
    }

    fun saveTokens(accessToken: String, refreshToken: String?, expiresInSeconds: Long?) {
        val now = System.currentTimeMillis()
        val expiresAt =
            expiresInSeconds?.takeIf { it > 0L }?.let { now + it * 1000L }
                ?: jwtExpiryMillis(accessToken)
                ?: now + DEFAULT_TOKEN_VALIDITY_MS
        prefs?.edit()?.apply {
            putString(KEY_ACCESS_TOKEN, accessToken)
            refreshToken?.let { putString(KEY_REFRESH_TOKEN, it) }
            putLong(KEY_EXPIRES_AT, expiresAt)
            putBoolean(KEY_IS_GUEST, false)
        }?.apply()
    }

    fun signOut() {
        prefs?.edit()?.clear()?.apply()
    }

    /** whether the access token is inside the proactive-refresh window (or gone entirely) */
    fun shouldRefreshAccessToken(): Boolean {
        val token = accessToken() ?: return false
        val expiresAt = expiresAt()
        if (expiresAt <= 0L) {
            // no recorded expiry: fall back to the JWT's own claim, else the default validity
            val now = System.currentTimeMillis()
            return jwtExpiryMillis(token)?.let { it - now < REFRESH_SKEW_MS } ?: true
        }
        return System.currentTimeMillis() + REFRESH_SKEW_MS >= expiresAt
    }

    /**
     * A token good for now: refreshes proactively when close to expiry. Refresh tokens
     * rotate on every use, so the refresh runs single-flight — the first caller wins,
     * everyone else awaits the same result.
     */
    /** the stored token with zero side effects — no refresh, no network. Playback paths
     *  use this so a slow refresh can never stall stream resolution; staleness is
     *  handled by the callers' guest retry instead. */
    fun cachedAccessToken(): String? = accessToken()

    private val refreshScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** refreshes the token off the critical path (call when a tokened request was refused) */
    fun scheduleTokenRefresh() {
        if (isGuest()) return
        refreshScope.launch { runCatching { freshAccessToken() } }
    }

    suspend fun freshAccessToken(): String? =
        withContext(Dispatchers.IO) {
            val current = accessToken() ?: return@withContext null
            if (!shouldRefreshAccessToken()) return@withContext current
            refreshMutex.withLock {
                val rechecked = accessToken() ?: return@withLock null
                if (!shouldRefreshAccessToken()) return@withLock rechecked
                val refreshed = redeemRefreshToken(rechecked)
                refreshed ?: rechecked
            }
        }

    /** the stale token the server refused, when there is one: only the first 401 may refresh */
    suspend fun awaitFreshAccessToken(staleToken: String? = null): String? =
        withContext(Dispatchers.IO) {
            if (isGuest()) return@withContext null
            refreshMutex.withLock {
                val current = accessToken() ?: return@withLock null
                if (staleToken != null && current != staleToken) return@withLock current
                redeemRefreshToken(current)
            }
        }

    private fun redeemRefreshToken(refreshToken: String): String? {
        val context = appContext ?: return null
        val form =
            FormBody.Builder()
                .add("grant_type", "refresh_token")
                .add("client_id", SoundCloudClient.OFFICIAL_CLIENT_ID)
                .add("refresh_token", refreshToken)
                .build()
        val request =
            Request.Builder()
                .url(AUTH_TOKEN_URL)
                .header("User-Agent", SoundCloudClient.userAgent())
                .header("Accept", "application/json")
                .header("Content-Type", "application/x-www-form-urlencoded")
                .header("Origin", "https://soundcloud.com")
                .header("Referer", "https://soundcloud.com/")
                .post(form)
                .build()
        return try {
            http.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    if (response.code == 400) {
                        // the refresh token was invalidated server-side: only a new login recovers
                        Timber.tag("SoundCloudAuth").w("Token refresh refused (HTTP 400); ending session")
                        signOut()
                    }
                    return null
                }
                val json = JSONObject(body)
                val access = json.optString("access_token", "").trim().takeIf { it.isNotEmpty() && it != "null" }
                    ?: return null
                val refresh = json.optString("refresh_token", "").trim().takeIf { it.isNotEmpty() && it != "null" }
                saveTokens(access, refresh ?: refreshToken, json.optLong("expires_in", 0L).takeIf { it > 0L })
                access
            }
        } catch (e: Exception) {
            Timber.tag("SoundCloudAuth").w(e, "Token refresh failed")
            null
        }
    }

    /** Expiry of a JWT access token (official expiring sessions), or null for opaque tokens. */
    fun jwtExpiryMillis(accessToken: String?): Long? {
        val parts = accessToken?.split('.')?.takeIf { it.size == 3 } ?: return null
        return runCatching {
            val payload = String(java.util.Base64.getUrlDecoder().decode(parts[1]), Charsets.UTF_8)
            JSONObject(payload).optLong("exp", 0L).takeIf { it > 0L }?.times(1000L)
        }.getOrNull()
    }
}

/** The authorization code the browser flow handed back through the sc://auth deep link. */
object SoundCloudAuthFlow {
    private val _authCode = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)
    val authCode: kotlinx.coroutines.flow.StateFlow<String?> = _authCode

    fun setAuthCode(code: String) {
        _authCode.value = code
    }

    fun clearAuthCode() {
        _authCode.value = null
    }
}

/**
 * PKCE (Proof Key for Code Exchange) helper, mirroring SoundCloud's official Android app:
 * a 64-character verifier, and an S256 challenge derived from it.
 */
object PkceHelper {

    private const val VERIFIER_LENGTH = 64
    private const val VALID_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~"

    fun generateVerifier(): String {
        val random = SecureRandom()
        val chars = CharArray(VERIFIER_LENGTH)
        for (i in 0 until VERIFIER_LENGTH) {
            chars[i] = VALID_CHARS[random.nextInt(VALID_CHARS.length)]
        }
        return String(chars)
    }

    fun generateChallenge(verifier: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(digest, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
    }
}
