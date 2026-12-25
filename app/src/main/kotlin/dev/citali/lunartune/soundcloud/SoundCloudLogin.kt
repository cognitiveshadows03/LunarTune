/*
 * LunarTune (2026)
 * © cognitiveshadows03 — github.com/cognitiveshadows03
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 *
 * Portions Copyright (C) 2026 alan7383 / KittyTune contributors — adapted from KittyTune's
 * LoginScreen / PkceHelper / Config (github.com/alan7383/kittytune, GPL-3.0). Modified.
 */

package dev.citali.lunartune.soundcloud

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.browser.customtabs.CustomTabsIntent
import okhttp3.FormBody
import org.json.JSONObject
import timber.log.Timber
import java.security.MessageDigest
import java.util.UUID

/**
 * The SoundCloud login flow, as the official Android app performs it:
 *
 * 1. Custom Tabs opens `secure.soundcloud.com/web-auth` with PKCE (S256) and the
 *    `sc://auth` redirect the official app itself reserves.
 * 2. SoundCloud redirects to `sc://auth?code=...`; MainActivity hands the code to
 *    [SoundCloudAuthFlow].
 * 3. [exchangeAuthCode] trades the code (+ verifier) for OAuth tokens at api-auth.
 *
 * The PKCE verifier survives process death: it is persisted when the browser is
 * launched and consumed on exchange.
 */
object SoundCloudLogin {

    private const val AUTH_BASE_URL = "https://secure.soundcloud.com/"
    private const val AUTH_API_BASE = "https://api-auth.soundcloud.com"
    private const val REDIRECT_URI = "sc://auth"
    private const val OFFICIAL_APP_ID = 3152

    private const val PREFS_NAME = "soundcloud_login"
    private const val KEY_VERIFIER = "pkce_verifier"
    private const val KEY_DEVICE_ID = "device_id"
    private const val KEY_USER_ID = "user_id"
    private const val KEY_USER_NAME = "user_name"
    private const val KEY_USER_AVATAR = "user_avatar"

    /**
     * The official app authenticates its token exchanges with a signature derived from
     * its client credentials: base64url(SHA-256("client_id:client_secret")).
     */
    private const val OFFICIAL_CLIENT_SIGNATURE = "ztQ_RKaMCPavrjcXvMT6t0STPQ0vU2cY4YKGVeLU6Iw"

    private fun appContext(): Context? = SoundCloudAuth.appContextOrNull()

    private fun loginPrefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // ------------------------------------------------------------------ device id

    /** A stable per-install device id: hashed ANDROID_ID, falling back to a random UUID. */
    fun deviceId(context: Context): String {
        val prefs = loginPrefs(context)
        prefs.getString(KEY_DEVICE_ID, null)?.takeIf { it.isNotBlank() }?.let { return it }
        val id =
            try {
                val raw =
                    Settings.Secure.getString(
                        context.contentResolver,
                        Settings.Secure.ANDROID_ID,
                    )
                if (!raw.isNullOrBlank() && raw != "9774d56d682e549c") {
                    MessageDigest.getInstance("MD5").digest(raw.toByteArray(Charsets.UTF_8))
                        .joinToString("") { "%02x".format(it) }
                } else {
                    UUID.randomUUID().toString().replace("-", "")
                }
            } catch (e: Exception) {
                UUID.randomUUID().toString().replace("-", "")
            }
        prefs.edit().putString(KEY_DEVICE_ID, id).apply()
        return id
    }

    // ------------------------------------------------------------------ login launch

    fun buildAuthUrl(context: Context): String {
        val verifier = PkceHelper.generateVerifier()
        val challenge = PkceHelper.generateChallenge(verifier)
        loginPrefs(context).edit().putString(KEY_VERIFIER, verifier).apply()
        val locale = java.util.Locale.getDefault().language

        return buildString {
            append(AUTH_BASE_URL).append("web-auth?")
            append("client_id=").append(Uri.encode(SoundCloudClient.OFFICIAL_CLIENT_ID))
            append("&app_id=").append(OFFICIAL_APP_ID)
            append("&device_id=").append(Uri.encode(deviceId(context)))
            append("&start_view=").append(Uri.encode("sign_in"))
            append("&redirect_uri=").append(Uri.encode(REDIRECT_URI))
            append("&response_type=code")
            append("&code_challenge=").append(Uri.encode(challenge))
            append("&code_challenge_method=S256")
            append("&ui_evo=true")
            append("&stand_alone=true")
            append("&tracking=local")
            append("&show_confirmation=true")
            append("&theme=dark")
            append("&locale=").append(Uri.encode(locale))
        }
    }

    /**
     * Opens the SoundCloud login page in a Custom Tab (falls back to the browser).
     *
     * Callers hand us whatever context they have — usually the ViewModel's application
     * context — and Android refuses startActivity outside an Activity context without
     * FLAG_ACTIVITY_NEW_TASK, so the flag is added whenever one is missing.
     */
    fun launchLogin(context: Context) {
        val url = buildAuthUrl(context)
        val uri = Uri.parse(url)
        val needsNewTask = context !is android.app.Activity
        try {
            val intent =
                CustomTabsIntent.Builder()
                    .setShowTitle(true)
                    .build()
                    .intent
            intent.data = uri
            if (needsNewTask) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (e: Exception) {
            Timber.tag("SoundCloudLogin").w(e, "No Custom Tabs provider, falling back")
            context.startActivity(
                Intent(Intent.ACTION_VIEW, uri).apply {
                    addCategory(Intent.CATEGORY_BROWSABLE)
                    if (needsNewTask) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                },
            )
        }
    }

    /** true when [uri] is the sc://auth?code=... redirect */
    fun isAuthRedirect(uri: Uri?): Boolean =
        uri != null && uri.scheme == "sc" && uri.host == "auth"

    // ------------------------------------------------------------------ token exchange

    /**
     * Exchanges the authorization code for tokens, saves them, and fetches the profile.
     * Returns false when the exchange failed (the verifier survives for a retry).
     */
    suspend fun exchangeAuthCode(context: Context, code: String): Boolean {
        val prefs = loginPrefs(context)
        val verifier = prefs.getString(KEY_VERIFIER, null)
        if (verifier.isNullOrBlank()) {
            Timber.tag("SoundCloudLogin").w("No PKCE verifier for code exchange")
            return false
        }

        val form =
            FormBody.Builder()
                .add("grant_type", "authorization_code")
                .add("client_id", SoundCloudClient.OFFICIAL_CLIENT_ID)
                .add("code", code)
                .add("redirect_uri", REDIRECT_URI)
                .add("code_verifier", verifier)
                .build()
        val request =
            okhttp3.Request.Builder()
                .url("$AUTH_API_BASE/oauth/token")
                .header("User-Agent", SoundCloudClient.userAgent())
                .header("Accept", "application/json")
                .header("Content-Type", "application/x-www-form-urlencoded")
                .header("Authorization", OFFICIAL_CLIENT_SIGNATURE)
                .header("Origin", "https://soundcloud.com")
                .header("Referer", "https://soundcloud.com/")
                .post(form)
                .build()

        return try {
            SoundCloudAuth.httpForLogin().newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    Timber.tag("SoundCloudLogin").w("Token exchange failed: HTTP %d", response.code)
                    return false
                }
                val json = JSONObject(body)
                val access =
                    json.optString("access_token", "").trim().takeIf { it.isNotEmpty() && it != "null" }
                        ?: return false
                val refresh =
                    json.optString("refresh_token", "").trim().takeIf { it.isNotEmpty() && it != "null" }
                SoundCloudAuth.saveTokens(
                    accessToken = access,
                    refreshToken = refresh,
                    expiresInSeconds = json.optLong("expires_in", 0L).takeIf { it > 0L },
                )
                prefs.edit().remove(KEY_VERIFIER).apply()
                refreshProfile(context)
                true
            }
        } catch (e: Exception) {
            Timber.tag("SoundCloudLogin").w(e, "Token exchange error")
            false
        }
    }

    // ------------------------------------------------------------------ profile

    /** Fetches /me and persists id/name/avatar for the Library and account UI. */
    suspend fun refreshProfile(context: Context): Boolean =
        try {
            val me = SoundCloudClient.me() ?: return false
            loginPrefs(context).edit()
                .putLong(KEY_USER_ID, me.id)
                .putString(KEY_USER_NAME, me.username)
                .putString(KEY_USER_AVATAR, me.avatarUrl.orEmpty())
                .apply()
            true
        } catch (e: Exception) {
            Timber.tag("SoundCloudLogin").w(e, "Profile fetch failed")
            false
        }

    fun profile(context: Context): SoundCloudProfile? {
        val prefs = loginPrefs(context)
        val id = prefs.getLong(KEY_USER_ID, 0L)
        if (id <= 0L) return null
        return SoundCloudProfile(
            id = id,
            username = prefs.getString(KEY_USER_NAME, null).orEmpty().ifBlank { "SoundCloud" },
            avatarUrl = prefs.getString(KEY_USER_AVATAR, null).takeIf { it?.isNotBlank() == true },
        )
    }

    fun signOut(context: Context) {
        SoundCloudAuth.signOut()
        loginPrefs(context).edit()
            .remove(KEY_USER_ID)
            .remove(KEY_USER_NAME)
            .remove(KEY_USER_AVATAR)
            .apply()
    }

    fun deviceModel(): String = Build.MODEL ?: "Pixel 8"
}

class SoundCloudProfile(
    val id: Long,
    val username: String,
    val avatarUrl: String?,
)
