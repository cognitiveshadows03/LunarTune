/*
 * LunarTune (2026)
 * © cognitiveshadows03 — github.com/cognitiveshadows03
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package dev.citali.lunartune

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.CachePolicy
import coil3.request.allowHardware
import coil3.request.crossfade
import dev.citali.lunartune.utils.isLowRamDevice
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import dev.citali.lunartune.canvas.LunarTuneCanvas
import dev.citali.lunartune.constants.*
import dev.citali.lunartune.discord.DiscordOAuthRepository
import dev.citali.lunartune.extensions.*
import dev.citali.lunartune.gatekeeper.GatekeeperResult
import dev.citali.lunartune.gatekeeper.RunGatekeeperCheckUseCase
import moe.rukamori.archivetune.innertube.YouTube
import moe.rukamori.archivetune.innertube.models.YouTubeLocale
import moe.rukamori.archivetune.kugou.KuGou
import dev.citali.lunartune.lastfm.LastFM
import dev.citali.lunartune.lyrics.BetterLyricsClient
import dev.citali.lunartune.lyrics.JapaneseLanguagePackManager
import moe.rukamori.archivetune.morideobfuscator.MoriCipherConfig
import moe.rukamori.archivetune.morideobfuscator.MoriCipherRuntime
import moe.rukamori.archivetune.paxsenix.PaxsenixLyrics
import dev.citali.lunartune.scrobbling.LastFmServiceConfig
import dev.citali.lunartune.storage.StorageFolderKind
import dev.citali.lunartune.storage.StorageLocationRepository
import dev.citali.lunartune.ui.player.CanvasArtworkPlaybackCache
import dev.citali.lunartune.ui.screens.settings.ThemePalettes
import dev.citali.lunartune.ui.theme.CustomFontLoader
import dev.citali.lunartune.ui.theme.ThemeSeedPalette
import dev.citali.lunartune.ui.theme.ThemeSeedPaletteCodec
import dev.citali.lunartune.utils.MoriCipherUpdateScheduler
import dev.citali.lunartune.utils.PreferenceStore
import dev.citali.lunartune.utils.ProxyUtils
import dev.citali.lunartune.utils.YTPlayerUtils
import dev.citali.lunartune.utils.clearPlaybackAuthSession
import dev.citali.lunartune.utils.clearPlaybackWebAuthSession
import dev.citali.lunartune.utils.dataStore
import dev.citali.lunartune.utils.get
import dev.citali.lunartune.utils.potoken.BotGuardTokenGenerator
import dev.citali.lunartune.utils.reportException
import dev.citali.lunartune.utils.toPlaybackAuthState
import okhttp3.ConnectionPool
import okhttp3.Dns
import okhttp3.OkHttpClient
import timber.log.Timber
import java.util.concurrent.TimeUnit
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.net.Proxy
import java.util.*
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import kotlin.system.exitProcess

@HiltAndroidApp
class App :
    Application(),
    SingletonImageLoader.Factory {
    @Inject
    lateinit var runGatekeeperCheckUseCase: RunGatekeeperCheckUseCase

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    @Volatile private var isInitialized = false
    private val didRunImageCacheTrim = AtomicBoolean(false)

    private fun currentProcessName(): String? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            Application.getProcessName()
        } else {
            val pid = android.os.Process.myPid()
            val activityManager = getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            activityManager
                ?.runningAppProcesses
                ?.firstOrNull { it.pid == pid }
                ?.processName
        }

    @OptIn(DelicateCoroutinesApi::class)
    override fun onCreate() {
        super.onCreate()
        instance = this
        if (currentProcessName()?.endsWith(":crash") == true) {
            Timber.plant(Timber.DebugTree())
            return
        }
        JapaneseLanguagePackManager.initialize(this)
        BotGuardTokenGenerator.initialize(this)
        PreferenceStore.start(this)
        // stream source modules (beta): attach inbuilt modules with their hosts
        dev.citali.lunartune.modules.StreamSourceManager.attachAll(this)
        // SoundCloud source: the auth layer needs an application context before anything runs
        dev.citali.lunartune.soundcloud.SoundCloudAuth.attach(this)
        // Start-up no longer blocks on the data store.
        //
        // This used to be a runBlocking that awaited preferences - with a 1.5s
        // timeout - and then warmed the custom font, on the theory that the first
        // frame had to already carry the user's own colours. It does not: the
        // theme colour is read reactively inside the composition, so it arrives a
        // moment later and settles without a visible correction.
        //
        // The custom typeface is the one thing that genuinely wants warming
        // before the first frame, because the face is resolved through a
        // synchronous cache lookup: cold, the app opens in the stock face and
        // visibly swaps. So only that work waits, and only for as long as the
        // store takes to answer on its own - see warmCustomFont.
        warmCustomFont()
        Timber.plant(Timber.DebugTree())
        try {
            Timber.plant(
                dev.citali.lunartune.utils
                    .GlobalLogTree(),
            )
        } catch (_: Exception) {
        }

        rollStartupThemeIfNeeded()
        initializeGatekeeper()
        initializeCriticalSync()
        initializeDeferredAsync()
    }

    /**
     * Warms the custom typeface, and only the typeface.
     *
     * The face is resolved through a synchronous cache lookup at composition
     * time, so if nothing has filled that cache the app opens in the stock face
     * and swaps once the font loads - the one visible correction start-up used
     * to have. Warming it is worth a short wait on the devices that actually use
     * a custom font, and worth none at all on the rest.
     *
     * So this asks the data store for its answer with a short budget rather than
     * the old 1.5s: on a normal launch the store answers in single-digit
     * milliseconds and the warm happens before the first frame; if it is slow,
     * start-up gives up waiting and the face arrives with the rest of the theme
     * instead of holding the window hostage.
     */
    private fun warmCustomFont() {
        runBlocking {
            val prefs = PreferenceStore.awaitReady(timeoutMs = CustomFontWarmBudgetMs) ?: return@runBlocking
            if (prefs[FontPreferenceKey].toEnum(defaultValue = AppFontPreference.DEFAULT) !=
                AppFontPreference.CUSTOM
            ) {
                return@runBlocking
            }
            prefs[CustomFontUriKey]?.takeIf { it.isNotBlank() }?.let { uri ->
                withContext(Dispatchers.IO) {
                    runCatching { CustomFontLoader.preload(this@App, uri) }
                        .onFailure { Timber.w(it, "Could not preload the custom font") }
                }
            }
        }
    }

    /**
     * Rolls the "random theme on startup" choice, if the user asked for one.
     *
     * This used to run before the first frame with the rest of the start-up work.
     * It does not need to: the shell theme is already on screen, and the Random
     * palette repaints the palette the composition is reading, so it lands the
     * same way a theme change from Settings does. Off the start-up path it costs
     * nothing on the launches that do not use it, which is most of them.
     */
    private fun rollStartupThemeIfNeeded() {
        applicationScope.launch(Dispatchers.IO) {
            runCatching {
                if (PreferenceStore.get(RandomThemeOnStartupKey) == true) {
                    val randomPalette = ThemePalettes.generateRandomPalette()
                    val seedPalette =
                        ThemeSeedPalette(
                            primary = randomPalette.primary,
                            secondary = randomPalette.secondary,
                            tertiary = randomPalette.tertiary,
                            neutral = randomPalette.neutral,
                        )
                    val encodedPalette = ThemeSeedPaletteCodec.encodeForPreference(seedPalette, "Random")
                    PreferenceStore.editAndPublish(this@App) { this[CustomThemeColorKey] = encodedPalette }
                }
            }.onFailure { Timber.w(it, "Could not roll the startup theme") }
        }
    }

    private fun initializeGatekeeper() {
        applicationScope.launch(Dispatchers.IO) {
            while (isActive) {
                val result = runGatekeeperCheckUseCase()
                when (result) {
                    GatekeeperResult.Allowed -> return@launch
                    GatekeeperResult.Unavailable -> Unit
                    is GatekeeperResult.Blocked -> if (!result.retryable) return@launch
                }
                delay(GATEKEEPER_RETRY_INTERVAL_MILLIS)
            }
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        // WebView cleanup happens automatically on process death
    }

    private fun initializeCriticalSync() {
        MoriCipherRuntime.initialize(
            MoriCipherConfig(
                cacheDirectory = File(noBackupFilesDir, "mori_cipher"),
                proxyProvider = { YouTube.streamProxy },
            ),
        )
        MoriCipherUpdateScheduler.schedule(this)
        CanvasArtworkPlaybackCache.init(this)
        LunarTuneCanvas.initialize(BuildConfig.CANVAS_BEARER_TOKEN)
        PaxsenixLyrics.setUserAgent("LunarTune", BuildConfig.VERSION_NAME)

        val locale = Locale.getDefault()
        val languageTag = locale.toLanguageTag().replace("-Hant", "")
        YouTube.locale =
            YouTubeLocale(
                gl = locale.country.takeIf { it in CountryCodeToName } ?: "US",
                hl =
                    locale.language.takeIf { it in LanguageCodeToName }
                        ?: languageTag.takeIf { it in LanguageCodeToName }
                        ?: "en",
            )
        if (languageTag == "zh-TW") {
            KuGou.useTraditionalChinese = true
        }
        LastFM.initialize(
            apiKey = BuildConfig.LASTFM_API_KEY,
            secret = BuildConfig.LASTFM_SECRET,
        )
    }

    private fun initializeDeferredAsync() {
        applicationScope.launch(Dispatchers.IO) {
            MoriCipherRuntime
                .refresh(force = false)
                .onFailure { Timber.w(it, "Mori cipher background initialization failed") }
        }
        applicationScope.launch(Dispatchers.IO) {
            runCatching { DiscordOAuthRepository.clearSessionFromOtherApplication(this@App) }
                .onFailure { Timber.w(it, "Failed to check the Discord session's application") }
        }
        applicationScope.launch(Dispatchers.IO) {
            try {
                val prefs = dataStore.data.first()

                // Uncached BetterLyrics queries need a key the project does not hand out;
                // without one only cached results are served. A user-supplied key is applied
                // here, at startup, so it is in place before any lyrics request goes out.
                BetterLyricsClient.apiKey = prefs[BetterLyricsApiKeyKey]

                prefs[ContentCountryKey]?.takeIf { it != SYSTEM_DEFAULT }?.let { country ->
                    YouTube.locale = YouTube.locale.copy(gl = country)
                }
                prefs[ContentLanguageKey]?.takeIf { it != SYSTEM_DEFAULT }?.let { lang ->
                    YouTube.locale = YouTube.locale.copy(hl = lang)
                }

                LastFmServiceConfig.fromPreferences(prefs).apply(prefs[LastFMSessionKey])

                ProxyUtils.applyYouTubeProxy(
                    enabled = prefs[ProxyEnabledKey] == true,
                    type = prefs[ProxyTypeKey].toEnum(defaultValue = Proxy.Type.HTTP),
                    host = prefs[ProxyHostKey],
                    port = prefs[ProxyPortKey],
                    username = prefs[ProxyUsernameKey],
                    password = prefs[ProxyPasswordKey],
                )
                YouTube.streamBypassProxy = YouTube.proxy != null && prefs[StreamBypassProxyKey] == true

                if (prefs[IpRotationEnabledKey] == true) {
                    try {
                        YouTube.enableIpRotation()
                    } catch (e: Exception) {
                        reportException(e)
                    }
                }

                if (prefs[UseLoginForBrowse] != false) {
                    YouTube.useLoginForBrowse = true
                }

                isInitialized = true
            } catch (e: Exception) {
                Timber.e(e, "Error during deferred initialization")
                reportException(e)
            }
        }

        applicationScope.launch(Dispatchers.IO) {
            // A key typed into Lyrics settings has to be tried on the very next request,
            // not after the next cold start. The client's setter drops the 401 backoff when
            // the value actually changes, so the new credential is used immediately.
            dataStore.data
                .map { it[BetterLyricsApiKeyKey] }
                .distinctUntilChanged()
                .collect { BetterLyricsClient.apiKey = it }
        }

        applicationScope.launch(Dispatchers.IO) {
            dataStore.data
                .map {
                    Triple(
                        it[EnableDnsOverHttpsKey] ?: false,
                        it[DnsOverHttpsProviderKey] ?: "Cloudflare",
                        it[stringPreferencesKey("customDnsUrl")] ?: "https://",
                    )
                }.distinctUntilChanged()
                .collect { (enabled, provider, customUrl) ->
                    if (enabled) {
                        val dnsProviderUrls =
                            mapOf(
                                "Google" to "https://dns.google/dns-query",
                                "Cloudflare" to "https://cloudflare-dns.com/dns-query",
                                "AdGuard" to "https://dns.adguard.com/dns-query",
                                "Quad9" to "https://dns.quad9.net/dns-query",
                            )
                        val url = if (provider == "Custom") customUrl else dnsProviderUrls[provider]
                        if (!url.isNullOrBlank() && url.startsWith("https://")) {
                            runCatching {
                                YouTube.dns = YouTube.createDnsOverHttps(url)
                            }
                        } else {
                            YouTube.dns = Dns.SYSTEM
                        }
                    } else {
                        YouTube.dns = Dns.SYSTEM
                    }
                }
        }

        applicationScope.launch(Dispatchers.IO) {
            dataStore.data
                .map { it.toPlaybackAuthState() }
                .distinctUntilChanged()
                .collect { authState ->
                    val previousFingerprint = YTPlayerUtils.currentStreamCacheFingerprint()
                    val nextFingerprint = YTPlayerUtils.currentStreamCacheFingerprint(authState)
                    YouTube.authState = authState
                    if (previousFingerprint != nextFingerprint) {
                        YTPlayerUtils.clearPlaybackAuthCaches()
                    }
                    YTPlayerUtils.preWarmWebPoTokens(authState)
                }
        }

        applicationScope.launch(Dispatchers.IO) {
            dataStore.data
                .map { it.toPlaybackAuthState().visitorData }
                .distinctUntilChanged()
                .collect { visitorData ->
                    if (!visitorData.isNullOrBlank()) return@collect
                    YouTube
                        .visitorData()
                        .onFailure {
                            reportException(it)
                        }.getOrNull()
                        ?.also { newVisitorData ->
                            dataStore.edit { settings ->
                                settings[VisitorDataKey] = newVisitorData
                            }
                        }
                }
        }

        try {
            Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                try {
                    val sw = StringWriter()
                    val pw = PrintWriter(sw)
                    throwable.printStackTrace(pw)
                    val stack = sw.toString()

                    val intent =
                        Intent(this@App, DebugActivity::class.java).apply {
                            putExtra(DebugActivity.EXTRA_STACK_TRACE, stack)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                        }
                    startActivity(intent)
                    try {
                        Thread.sleep(100)
                    } catch (_: InterruptedException) {
                    }
                } catch (e: Exception) {
                    reportException(e)
                } finally {
                    android.os.Process.killProcess(android.os.Process.myPid())
                    exitProcess(2)
                }
            }
        } catch (e: Exception) {
            reportException(e)
        }
        applicationScope.launch(Dispatchers.IO) {
            dataStore.data
                .map { prefs ->
                    LastFmServiceConfig.fromPreferences(prefs) to prefs[LastFMSessionKey]
                }.distinctUntilChanged()
                .collect { (serviceConfig, sessionKey) ->
                    serviceConfig.apply(sessionKey)
                }
        }
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        val smartTrimmer = dataStore[SmartTrimmerKey] ?: false
        val imageCacheConfig = resolveImageDiskCacheConfig(dataStore[MaxImageCacheSizeKey])
        val lowRam = isLowRamDevice()

        val diskCache =
            DiskCache
                .Builder()
                .directory(StorageLocationRepository.cacheDirectory(this, StorageFolderKind.IMAGE_CACHE))
                .maxSizeBytes(imageCacheConfig.maxSizeBytes)
                .build()

        if (smartTrimmer && imageCacheConfig.policy == CachePolicy.ENABLED && didRunImageCacheTrim.compareAndSet(false, true)) {
            applicationScope.launch(Dispatchers.IO) { trimImageDiskCache(diskCache) }
        }

        // Home feed fires many thumbnail requests in parallel. Coil/OkHttp defaults
        // (5 idle connections) serialize those fetches and make grids feel slow.
        val imageHttpClient =
            OkHttpClient
                .Builder()
                .connectionPool(ConnectionPool(20, 5, TimeUnit.MINUTES))
                .connectTimeout(6, TimeUnit.SECONDS)
                .readTimeout(10, TimeUnit.SECONDS)
                .writeTimeout(10, TimeUnit.SECONDS)
                .retryOnConnectionFailure(true)
                .followRedirects(true)
                .followSslRedirects(true)
                .build()

        return ImageLoader
            .Builder(this)
            .components {
                add(OkHttpNetworkFetcherFactory(imageHttpClient))
            }
            .crossfade(!lowRam)
            .allowHardware(Build.VERSION.SDK_INT >= Build.VERSION_CODES.P)
            .memoryCache {
                MemoryCache
                    .Builder()
                    .maxSizePercent(this@App, if (lowRam) 0.15 else 0.25)
                    .build()
            }.memoryCachePolicy(CachePolicy.ENABLED)
            .diskCache(diskCache)
            .diskCachePolicy(imageCacheConfig.policy)
            .build()
    }

    private fun trimImageDiskCache(diskCache: DiskCache) {
        try {
            val limitBytes = diskCache.maxSize
            if (limitBytes <= 0L || limitBytes == Long.MAX_VALUE) return

            val dir = java.io.File(diskCache.directory.toString())
            if (!dir.exists()) return

            val files =
                dir
                    .walkTopDown()
                    .filter { it.isFile }
                    .sortedBy { it.lastModified() }
                    .toList()
            var currentSize = files.sumOf { it.length() }
            if (currentSize <= limitBytes) return

            for (file in files) {
                if (currentSize <= limitBytes) break
                val size = file.length()
                if (runCatching { file.delete() }.getOrDefault(false)) currentSize -= size
            }
        } catch (_: Exception) {
        }
    }

    companion object {
        private const val GATEKEEPER_RETRY_INTERVAL_MILLIS = 30_000L

        /**
         * How long start-up waits for the preference store when it only needs to
         * know whether a custom font is set. Enough for a warm store, short enough
         * that a cold one is not felt.
         */
        private const val CustomFontWarmBudgetMs = 120L

        lateinit var instance: App
            private set

        fun forgetAccount(
            context: Context,
            clearWebAuthSession: Boolean = true,
        ) {
            if (clearWebAuthSession) {
                clearPlaybackWebAuthSession(context)
            }
            CoroutineScope(Dispatchers.IO).launch {
                context.dataStore.edit { settings ->
                    settings.clearPlaybackAuthSession()
                }
            }
        }
    }
}

internal data class ImageDiskCacheConfig(
    val policy: CachePolicy,
    val maxSizeBytes: Long,
)

internal fun resolveImageDiskCacheConfig(maxImageCacheSizeMb: Int?): ImageDiskCacheConfig {
    val sizeMb = maxImageCacheSizeMb ?: 512
    if (sizeMb == 0) return ImageDiskCacheConfig(policy = CachePolicy.DISABLED, maxSizeBytes = 1L)
    if (sizeMb < 0) return ImageDiskCacheConfig(policy = CachePolicy.ENABLED, maxSizeBytes = Long.MAX_VALUE)
    val bytesPerMb = 1024L * 1024L
    val safeSizeMb = sizeMb.toLong().coerceAtMost(Long.MAX_VALUE / bytesPerMb)
    return ImageDiskCacheConfig(policy = CachePolicy.ENABLED, maxSizeBytes = safeSizeMb * bytesPerMb)
}
