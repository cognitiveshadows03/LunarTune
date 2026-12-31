/*
 * LunarTune (2026)
 * © cognitiveshadows03 — github.com/cognitiveshadows03
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

@file:Suppress("DEPRECATION")

package dev.citali.lunartune.playback

import dev.citali.lunartune.constants.NeverRecommendSongIdsKey
import dev.citali.lunartune.utils.neverRecommendIds
import dev.citali.lunartune.utils.parseIdSet
import dev.citali.lunartune.playback.queues.YouTubeAlbumRadio
import dev.citali.lunartune.playback.queues.LocalMixQueue
import dev.citali.lunartune.playback.queues.LocalAlbumRadio
import android.app.ActivityManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.database.ContentObserver
import android.database.SQLException
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.audiofx.AudioEffect
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import android.net.ConnectivityManager
import android.net.Uri
import android.os.Binder
import android.os.Build
import android.os.Handler
import android.os.PowerManager
import android.os.SystemClock
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.content.getSystemService
import androidx.core.net.toUri
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.ParserException
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Player.EVENT_POSITION_DISCONTINUITY
import androidx.media3.common.Player.EVENT_TIMELINE_CHANGED
import androidx.media3.common.Player.REPEAT_MODE_ALL
import androidx.media3.common.Player.REPEAT_MODE_OFF
import androidx.media3.common.Player.REPEAT_MODE_ONE
import androidx.media3.common.Player.STATE_IDLE
import androidx.media3.common.Timeline
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.CacheDataSink
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR
import androidx.media3.datasource.cache.ContentMetadata
import androidx.media3.datasource.cache.ContentMetadataMutations
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.analytics.PlaybackStats
import androidx.media3.exoplayer.analytics.PlaybackStatsListener
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.SilenceSkippingAudioProcessor
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.ShuffleOrder.DefaultShuffleOrder
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaController
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.MoreExecutors
import dagger.hilt.android.AndroidEntryPoint
import dev.citali.lunartune.constants.PreloadNextSongKey
import dev.citali.lunartune.constants.PreloadQueueSongsCountKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import dev.citali.lunartune.MainActivity
import dev.citali.lunartune.R
import dev.citali.lunartune.aod.ACTION_AOD_MODE
import dev.citali.lunartune.constants.AodAutoStartScreenOffKey
import dev.citali.lunartune.constants.AodModeEnabledKey
import dev.citali.lunartune.cast.CastMediaItemResolver
import dev.citali.lunartune.cast.CastPlaybackRepository
import dev.citali.lunartune.cast.CastPlaybackRepositoryLocator
import dev.citali.lunartune.cast.CastScreenState
import dev.citali.lunartune.constants.AudioNormalizationKey
import dev.citali.lunartune.constants.AudioOffload
import dev.citali.lunartune.constants.AudioQuality
import dev.citali.lunartune.constants.AudioQualityKey
import dev.citali.lunartune.constants.AutoDownloadOnLikeKey
import dev.citali.lunartune.constants.AutoLoadMoreKey
import dev.citali.lunartune.models.QueueFilter
import dev.citali.lunartune.playback.queues.QueueFilterProvider
import dev.citali.lunartune.constants.AutoSkipNextOnErrorKey
import dev.citali.lunartune.constants.AutoStartOnBluetoothKey
import dev.citali.lunartune.constants.CrossfadeCurve
import dev.citali.lunartune.constants.CrossfadeCurveKey
import dev.citali.lunartune.constants.CrossfadeDurationKey
import dev.citali.lunartune.constants.CrossfadeEnabledKey
import dev.citali.lunartune.constants.CrossfadeGaplessKey
import dev.citali.lunartune.constants.FastPlaybackStartKey
import dev.citali.lunartune.constants.PlaybackPitchKey
import dev.citali.lunartune.constants.PlaybackSpeedKey
import dev.citali.lunartune.constants.CrossfadeManualSkipKey
import dev.citali.lunartune.constants.DeviceMutePlaybackRecoveryVolumeKey
import dev.citali.lunartune.constants.CrossfeedEnabledKey
import dev.citali.lunartune.constants.DiscordShowWhenPausedKey
import dev.citali.lunartune.constants.DiscordTokenKey
import dev.citali.lunartune.constants.EnableDiscordRPCKey
import dev.citali.lunartune.constants.EnableLastFMScrobblingKey
import dev.citali.lunartune.constants.EqualizerAutoHeadroomEnabledKey
import dev.citali.lunartune.constants.EqualizerBandLevelsMbKey
import dev.citali.lunartune.constants.EqualizerBassBoostEnabledKey
import dev.citali.lunartune.constants.EqualizerBassBoostStrengthKey
import dev.citali.lunartune.constants.EqualizerEnabledKey
import dev.citali.lunartune.constants.EqualizerOutputGainEnabledKey
import dev.citali.lunartune.constants.EqualizerOutputGainMbKey
import dev.citali.lunartune.constants.EqualizerSelectedProfileIdKey
import dev.citali.lunartune.constants.EqualizerVirtualizerEnabledKey
import dev.citali.lunartune.constants.EqualizerVirtualizerStrengthKey
import dev.citali.lunartune.constants.HISTORY_DURATION_DEFAULT
import dev.citali.lunartune.constants.HISTORY_DURATION_MAX
import dev.citali.lunartune.constants.HISTORY_DURATION_MIN
import dev.citali.lunartune.constants.HideExplicitKey
import dev.citali.lunartune.constants.HideVideoKey
import dev.citali.lunartune.constants.HistoryDuration
import dev.citali.lunartune.constants.LastFMSessionKey
import dev.citali.lunartune.constants.LastFMUseNowPlaying
import dev.citali.lunartune.constants.LastFMScrobbleBackupKey
import dev.citali.lunartune.constants.ListenBrainzEnabledKey
import dev.citali.lunartune.constants.ListenBrainzTokenKey
import dev.citali.lunartune.constants.MaxSongCacheSizeKey
import dev.citali.lunartune.constants.MediaSessionConstants.CommandToggleLike
import dev.citali.lunartune.constants.MediaSessionConstants.CommandToggleRepeatMode
import dev.citali.lunartune.constants.MediaSessionConstants.CommandToggleShuffle
import dev.citali.lunartune.constants.MediaSessionConstants.CommandToggleStartRadio
import dev.citali.lunartune.constants.PauseListenHistoryKey
import dev.citali.lunartune.constants.PauseOnDeviceMuteKey
import dev.citali.lunartune.constants.PermanentShuffleKey
import dev.citali.lunartune.constants.PersistentQueueKey
import dev.citali.lunartune.constants.PlayerStreamClient
import dev.citali.lunartune.constants.PlayerStreamClientKey
import dev.citali.lunartune.constants.PlayerVolumeKey
import dev.citali.lunartune.constants.RepeatModeKey
import dev.citali.lunartune.constants.ReverbDampingKey
import dev.citali.lunartune.constants.ReverbDryKey
import dev.citali.lunartune.constants.ReverbEnabledKey
import dev.citali.lunartune.constants.ReverbLowCutKey
import dev.citali.lunartune.constants.ReverbMixKey
import dev.citali.lunartune.constants.ReverbPreDelayKey
import dev.citali.lunartune.constants.ReverbPresetKey
import dev.citali.lunartune.constants.ReverbRoomSizeKey
import dev.citali.lunartune.constants.ReverbWetKey
import dev.citali.lunartune.constants.ReverbWidthKey
import dev.citali.lunartune.constants.ScrobbleDelayPercentKey
import dev.citali.lunartune.constants.ScrobbleDelaySecondsKey
import dev.citali.lunartune.constants.ScrobbleMinSongDurationKey
import dev.citali.lunartune.constants.ShowLyricsKey
import dev.citali.lunartune.constants.SkipSilenceKey
import dev.citali.lunartune.constants.SmoothFadeEnabledKey
import dev.citali.lunartune.constants.SoundStageEnabledKey
import dev.citali.lunartune.constants.SoundStageWidthKey
import dev.citali.lunartune.constants.VirtualRoomDampingKey
import dev.citali.lunartune.constants.VirtualRoomEnabledKey
import dev.citali.lunartune.constants.VirtualRoomMixKey
import dev.citali.lunartune.constants.VirtualRoomPresetKey
import dev.citali.lunartune.constants.VirtualRoomSizeKey
import dev.citali.lunartune.constants.SmartTrimmerKey
import dev.citali.lunartune.constants.StopMusicOnTaskClearKey
import dev.citali.lunartune.constants.TogetherClientIdKey
import dev.citali.lunartune.constants.WakelockKey
import dev.citali.lunartune.db.MusicDatabase
import dev.citali.lunartune.db.entities.AlbumEntity
import dev.citali.lunartune.db.entities.ArtistEntity
import dev.citali.lunartune.db.entities.Event
import dev.citali.lunartune.db.entities.FormatEntity
import dev.citali.lunartune.modules.ModulePlaybackFormat
import dev.citali.lunartune.modules.SourceStream
import dev.citali.lunartune.modules.MatchedTrack
import dev.citali.lunartune.modules.StreamFormat
import dev.citali.lunartune.constants.PreferredStreamSource
import dev.citali.lunartune.modules.StreamFallbackResolver
import dev.citali.lunartune.modules.TrackQuery
import dev.citali.lunartune.soundcloud.SoundCloudClient
import dev.citali.lunartune.soundcloud.SoundCloudConverter
import dev.citali.lunartune.db.entities.RelatedSongMap
import dev.citali.lunartune.db.entities.Song
import dev.citali.lunartune.db.entities.SongEntity
import dev.citali.lunartune.di.DownloadCache
import dev.citali.lunartune.di.PlayerCache
import dev.citali.lunartune.extensions.SilentHandler
import dev.citali.lunartune.extensions.collect
import dev.citali.lunartune.extensions.collectLatest
import dev.citali.lunartune.extensions.currentMetadata
import dev.citali.lunartune.extensions.directorySizeBytes
import dev.citali.lunartune.extensions.findNextMediaItemById
import dev.citali.lunartune.extensions.getQueueWindows
import dev.citali.lunartune.extensions.mediaItems
import dev.citali.lunartune.extensions.metadata
import dev.citali.lunartune.extensions.move
import dev.citali.lunartune.extensions.setOffloadEnabled
import dev.citali.lunartune.extensions.toContinuationQueue
import dev.citali.lunartune.extensions.toEnum
import dev.citali.lunartune.extensions.toMediaItem
import dev.citali.lunartune.extensions.toPersistQueue
import dev.citali.lunartune.extensions.toQueue
import moe.rukamori.archivetune.innertube.YouTube
import moe.rukamori.archivetune.innertube.models.SongItem
import moe.rukamori.archivetune.innertube.models.WatchEndpoint
import moe.rukamori.archivetune.innertube.models.response.PlayerResponse
import dev.citali.lunartune.lastfm.LastFM
import dev.citali.lunartune.lyrics.LyricsHelper
import dev.citali.lunartune.lyrics.LyricsPreloadManager
import dev.citali.lunartune.models.MediaMetadata
import dev.citali.lunartune.models.PersistPlayerState
import dev.citali.lunartune.models.PersistQueue
import dev.citali.lunartune.models.toMediaMetadata
import dev.citali.lunartune.playback.queues.EmptyQueue
import dev.citali.lunartune.playback.queues.ListQueue
import dev.citali.lunartune.playback.queues.Queue
import dev.citali.lunartune.playback.queues.YouTubeQueue
import dev.citali.lunartune.playback.queues.filterBlockedArtists
import dev.citali.lunartune.playback.queues.filterExplicit
import dev.citali.lunartune.playback.queues.filterVideo
import dev.citali.lunartune.playback.queues.hasBlockedArtist
import dev.citali.lunartune.scrobbling.LastFmServiceConfig
import dev.citali.lunartune.storage.StorageFolderKind
import dev.citali.lunartune.storage.StorageLocationRepository
import dev.citali.lunartune.together.TogetherPlaybackSync
import dev.citali.lunartune.ui.menu.PitchMax
import dev.citali.lunartune.ui.menu.PitchMin
import dev.citali.lunartune.ui.menu.TempoMax
import dev.citali.lunartune.ui.menu.TempoMin
import dev.citali.lunartune.ui.menu.safeCoerceIn
import dev.citali.lunartune.ui.screens.settings.DiscordPresenceManager
import dev.citali.lunartune.ui.screens.settings.ListenBrainzManager
import dev.citali.lunartune.utils.AuthScopedCacheValue
import dev.citali.lunartune.utils.CoilBitmapLoader
import dev.citali.lunartune.utils.NetworkConnectivityObserver
import dev.citali.lunartune.utils.StreamClientUtils
import dev.citali.lunartune.utils.SyncUtils
import dev.citali.lunartune.utils.YTPlayerUtils
import dev.citali.lunartune.utils.PreferenceStore
import dev.citali.lunartune.utils.dataStore
import dev.citali.lunartune.utils.preference
import dev.citali.lunartune.utils.enumPreference
import dev.citali.lunartune.utils.get
import dev.citali.lunartune.utils.getAsync
import dev.citali.lunartune.utils.ipVersionDns
import dev.citali.lunartune.utils.isLocalMediaId
import dev.citali.lunartune.utils.isLowDataModeActive
import dev.citali.lunartune.utils.reportException
import dev.citali.lunartune.utils.retryWithoutPlaybackLoginContext
import dev.citali.lunartune.utils.reverbFloat
import dev.citali.lunartune.widget.LoadWidgetInsightsUseCase
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import timber.log.Timber
import java.io.EOFException
import java.io.FileOutputStream
import java.io.IOException
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import java.io.Serializable
import java.net.ConnectException
import java.net.ProtocolException
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketAddress
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.URI
import java.net.UnknownHostException
import java.time.LocalDateTime
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.net.ssl.SSLException
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.pow
import kotlin.math.roundToLong
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class, UnstableApi::class)
@AndroidEntryPoint
class MusicService :
    MediaLibraryService(),
    Player.Listener,
    PlaybackStatsListener.Callback {
    @Inject
    lateinit var database: MusicDatabase

    @Inject
    lateinit var lyricsHelper: LyricsHelper

    @Inject
    lateinit var syncUtils: SyncUtils

    @Inject
    lateinit var mediaLibrarySessionCallback: MediaLibrarySessionCallback

    @Inject
    internal lateinit var loadWidgetInsightsUseCase: LoadWidgetInsightsUseCase

    @Inject
    lateinit var equalizerPlaybackController: EqualizerPlaybackController

    private lateinit var audioManager: AudioManager
    private var audioFocusRequest: AudioFocusRequest? = null
    private var lastAudioFocusState = AudioManager.AUDIOFOCUS_NONE
    private var wasPlayingBeforeAudioFocusLoss = false
    private var pauseOnDeviceMuteEnabled = false
    private var deviceMutePlaybackRecoveryVolumePercent = 0
    private var wasAutoPausedByDeviceMute = false
    private var muteRecoveryObserver: ContentObserver? = null
    private var lastDeviceMutePlaybackNoticeAtElapsedMs = 0L
    private var hasAudioFocus = false
    private var autoStartOnBluetoothEnabled = false
    private var bluetoothReceiverRegistered = false
    private var wakeLock: PowerManager.WakeLock? = null
    private var wakelockEnabled = false
    private var audioDeviceCallbackRegistered = false
    private var audioRouteRecoveryJob: Job? = null
    private var audiblePlaybackRecoveryJob: Job? = null
    private var lastAudioOutputDeviceSignature: String? = null
    private var lastAudioRouteRecoveryRealtimeMs = 0L
    private var aodScreenOffReceiver: BroadcastReceiver? = null

    private lateinit var audioOutputResolver: AudioOutputResolver

    val activeAudioDevice get() = audioOutputResolver.activeAudioDevice

    fun refreshActiveDevice() = audioOutputResolver.refresh()

    private val audioDeviceCallback =
        object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<AudioDeviceInfo>) {
                if (addedDevices.any { it.isSink }) onAudioOutputDeviceChanged()
            }

            override fun onAudioDevicesRemoved(removedDevices: Array<AudioDeviceInfo>) {
                if (removedDevices.any { it.isSink }) onAudioOutputDeviceChanged()
            }
        }

    private var scopeJob = Job()
    private var scope = CoroutineScope(Dispatchers.Main + scopeJob)
    private var ioScope = CoroutineScope(Dispatchers.IO + scopeJob)
    private val binder = MusicBinder()
    private var hasBoundClients = false
    private var idleStopJob: Job? = null

    private lateinit var connectivityManager: ConnectivityManager
    lateinit var connectivityObserver: NetworkConnectivityObserver
    val waitingForNetworkConnection = MutableStateFlow(false)
    private val isNetworkConnected = MutableStateFlow(false)

    private val audioQuality by enumPreference(
        this,
        AudioQualityKey,
        dev.citali.lunartune.constants.AudioQuality.AUTO,
    )
    private val preferredStreamClient by enumPreference(
        this,
        PlayerStreamClientKey,
        PlayerStreamClient.WEB_REMIX,
    )
    @Volatile private var preloadNextSongEnabled = false
    // Developer-options opt-in. Read once in onCreate because it changes how the
    // ExoPlayer instance is built; toggling it takes effect on the next app start.
    @Volatile private var fastPlaybackStartEnabled = false
    @Volatile private var preloadQueueSongsCount = 1
    private val nextStreamPreloadLock = Any()
    private var nextStreamPreloadTargetIds: List<String> = emptyList()
    private var nextStreamPreloadJob: Job? = null
    private val playbackUrlCache = ConcurrentHashMap<String, AuthScopedCacheValue>()

    // SoundCloud CDN urls, keyed by the sc_ media id; separate from the YouTube cache
    // because their validity has nothing to do with the YouTube auth fingerprint
    private val soundCloudUrlCache = ConcurrentHashMap<String, AuthScopedCacheValue>()

    // The title/artist a native sc_ track hydrated into, kept briefly so one playback attempt
    // can hand it to every fallback source instead of re-fetching the same track from
    // SoundCloud once per source (three sources, two endpoints each).
    private val soundCloudQueryMemo = ConcurrentHashMap<String, Pair<Long, TrackQuery>>()
    private var nextMediaItemPrefetchJob: Job? = null
    private val prefetchingMediaIds = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    // Buffering-stall watchdog state.
    @Volatile private var bufferingSinceMs = 0L
    private val bufferingStallRecoveryTracker = BufferingStallRecoveryTracker()
    private val remotePlaybackTrackingUrlCache = ConcurrentHashMap<String, String>()
    private val contentLengthCache = ConcurrentHashMap<String, Long>()
    private val mediaOkHttpClient: OkHttpClient by lazy {
        OkHttpClient
            .Builder()
            .proxySelector(
                object : ProxySelector() {
                    override fun select(uri: URI?): List<Proxy> = listOf(YouTube.streamOkHttpProxy)

                    override fun connectFailed(
                        uri: URI?,
                        sa: SocketAddress?,
                        ioe: IOException?,
                    ) {
                        Timber.tag(TAG).v(ioe, "Stream proxy connection failed for %s", uri)
                    }
                },
            ).dns(ipVersionDns(this@MusicService))
            .retryOnConnectionFailure(true)
            .followRedirects(true)
            .followSslRedirects(true)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val request = chain.request()
                val host = request.url.host
                val isYouTubeMediaHost =
                    host.endsWith("googlevideo.com") ||
                        host.endsWith("googleusercontent.com") ||
                        host.endsWith("youtube.com") ||
                        host.endsWith("youtube-nocookie.com") ||
                        host.endsWith("ytimg.com")

                if (!isYouTubeMediaHost) return@addInterceptor chain.proceed(request)

                val requestProfile = StreamClientUtils.resolveRequestProfile(request.url)
                val updatedRequestBuilder =
                    StreamClientUtils.applyRequestProfile(
                        request.newBuilder(),
                        requestProfile,
                    )
                request.header("User-Agent")?.let { updatedRequestBuilder.header("User-Agent", it) }
                request.header("Origin")?.let { updatedRequestBuilder.header("Origin", it) }
                request.header("Referer")?.let { updatedRequestBuilder.header("Referer", it) }

                val updatedRequest: Request = updatedRequestBuilder.build()
                val response = chain.proceed(updatedRequest)
                if (response.code in RETRYABLE_STREAM_RESPONSE_CODES &&
                    (host.endsWith("googlevideo.com") || host.endsWith("googleusercontent.com"))
                ) {
                    if (response.code == 403) {
                        Timber.tag(TAG).w(
                            "YouTube media 403 host=%s client=%s c=%s cver=%s hasPot=%s range=%s",
                            host,
                            requestProfile.variantLabel,
                            request.url.queryParameter("c").orEmpty(),
                            request.url.queryParameter("cver").orEmpty(),
                            request.url.queryParameter("pot") != null,
                            updatedRequest.header("Range").orEmpty(),
                        )
                    }
                    invalidateFailedResolvedStreamUrl(
                        failedUrl = request.url.toString(),
                        responseCode = response.code,
                        requestProfile = requestProfile,
                    )
                }
                response
            }.build()
    }

    private fun invalidateFailedResolvedStreamUrl(
        failedUrl: String,
        responseCode: Int,
        requestProfile: StreamClientUtils.StreamRequestProfile,
    ) {
        val expired = YTPlayerUtils.isExpiredOrNearExpiredStreamUrl(failedUrl)
        playbackUrlCache.entries.forEach { (mediaId, cached) ->
            if (cached.url == failedUrl) {
                playbackUrlCache.remove(mediaId, cached)
                YTPlayerUtils.invalidateCachedStreamUrls(mediaId)
                if (!expired && requestProfile.clientKey.isNotEmpty()) {
                    YTPlayerUtils.markStreamClientFailed(mediaId, requestProfile.clientKey, responseCode)
                }
            }
        }
    }
    private var currentQueue: Queue = EmptyQueue
    var queueTitle: String? = null
    private var blockedArtistIds: Set<String> = emptySet()
    private var hideMusicVideos = false
    private var infiniteQueueJob: Job? = null
    private var infiniteQueueGeneration = 0L
    private val persistentStateLock = Any()
    private val persistentSaveGeneration = AtomicLong(0L)

    @Volatile
    private var isRestoringPersistentState = false

    @Volatile
    private var isHydratingRestoredQueue = false
    private val restoredQueueHydrationGeneration = AtomicLong(0L)
    private var restoredQueueBackfillJob: Job? = null

    @Volatile
    private var suppressAutoPlayback = false
    private var lastPresenceToken: String? = null
    private var discordKeepAliveJob: Job? = null

    @Volatile
    private var pausedPresenceGate = PausedPresenceGate.FollowPreference

    @Volatile
    /**
     * Set on the way out (task removed, destroy) so the last Discord sync clears the presence
     * instead of publishing one. Android does not always honour the stop — a client re-binding
     * or the media session keeps the same service instance alive — so this is reset again the
     * moment playback comes back, otherwise every later sync would stay Hidden(ServiceStopping).
     */
    private var discordServiceStopping = false

    @Volatile
    private var lastDiscordPresenceDecision: DiscordPresenceDecision? = null

    @Volatile
    private var activeDiscordHoldState: ActiveHoldState? = null

    private var activeDiscordHoldTimeoutJob: Job? = null

    @Volatile
    private var lastAppliedVisiblePresence: LastAppliedVisiblePresence? = null

    private val discordSyncEpoch = AtomicLong(0L)
    private val discordSyncRequests = Channel<DiscordSyncRequest>(Channel.CONFLATED)
    private var discordSyncWorkerJob: Job? = null
    private val pendingDiscordRefreshWaiters = mutableListOf<CompletableDeferred<Boolean>>()
    private val discordRefreshWaitersMutex = Mutex()
    private val toggleLikeMutex = Mutex()

    @Volatile
    private var lastLoginRecoveryPrompt: Pair<String, Long>? = null
    private val playbackStreamRecoveryTracker = PlaybackStreamRecoveryTracker()
    private var nextHistorySessionToken = 0L
    private var currentHistorySessionToken = 0L
    private var currentHistoryMediaId: String? = null
    private var currentHistoryAccumulatedPlayMs = 0L
    private var currentHistoryStartedAtElapsedMs: Long? = null
    private var currentHistoryEventId: Long? = null
    private var currentHistoryRemoteRegistered = false
    private var currentHistoryImmediateAttempted = false
    private var currentHistorySessionQueued = false
    private var historyThresholdJob: Job? = null
    private val pendingHistoryFinalizations = mutableMapOf<String, MutableList<PendingHistoryFinalization>>()
    private val historyRecordingJobs = ConcurrentHashMap<Long, kotlinx.coroutines.Deferred<ImmediateHistoryResult>>()

    val currentMediaMetadata = MutableStateFlow<dev.citali.lunartune.models.MediaMetadata?>(null)
    val queueRestoreCompleted = MutableStateFlow(false)
    val infiniteQueueLoading = MutableStateFlow(false)
    val currentQueueFilter = MutableStateFlow(QueueFilter.ALL)
    private val playerInitialized = MutableStateFlow(false)
    private val currentSong =
        currentMediaMetadata
            .flatMapLatest { mediaMetadata ->
                database.song(mediaMetadata?.id)
            }.flowOn(Dispatchers.IO)
            .stateIn(scope, SharingStarted.Lazily, null)
    private val currentFormat =
        currentMediaMetadata
            .flatMapLatest { mediaMetadata ->
                database.format(mediaMetadata?.id)
            }.flowOn(Dispatchers.IO)

    /**
     * What a stream source module actually handed over for a media item, so the player can
     * describe the stream that is really playing instead of the one that was catalogued.
     */
    val modulePlaybackFormat = MutableStateFlow<ModulePlaybackFormat?>(null)

    private val normalizeFactor = MutableStateFlow(1f)
    private val audioNormalizationFactorCache = ConcurrentHashMap<String, Float>()
    private var audioNormalizationEnabled = true
    private val primaryGainAndSyncProcessor = PlaybackGainAndSyncAudioProcessor()

    /**
     * The room the music plays in.
     *
     * The crossfade player has one of its own, because a room that is only on one
     * of the two would put them out of step with each other.
     */
    private val primaryReverbProcessor = ReverbAudioProcessor()
    private var secondaryReverbProcessor: ReverbAudioProcessor? = null

    /** The room as it is set right now, so a new player starts in the same room. */
    private var currentReverbSettings = ReverbSettings()

    /**
     * The three JamesDSP effects — sound stage, crossfeed, and the virtual
     * room. Like the room, the crossfade player carries its own, so both
     * players wear the same effects while they overlap.
     */
    private val primaryJamesDspProcessor = JamesDspAudioProcessor()
    private var secondaryJamesDspProcessor: JamesDspAudioProcessor? = null

    /** The effects as they are set right now, so a new player starts with them on. */
    private var currentJamesDspSettings = JamesDspAudioProcessor.Settings()

    private var secondaryGainAndSyncProcessor: PlaybackGainAndSyncAudioProcessor? = null
    private var appliedPrimaryLinearGain = 1f
    var playerVolume = MutableStateFlow(1f)
    private val audioFocusVolumeFactor = MutableStateFlow(1f)
    private var effectiveVolumeRampJob: Job? = null

    /**
     * Eases the gain so the audio does not switch on or off abruptly.
     *
     * The fade-in is armed before a play request and only starts once the player is
     * actually producing audio; the fade-out runs before the player is paused.
     */
    private val transportFadeController =
        TransportFadeController(
            scopeProvider = { scope },
            applyFactor = { _ -> applyEffectiveVolumeImmediately() },
        )

    private var crossfadeEnabled = false
    private var crossfadeDurationMs = 0L
    private var crossfadeGapless = false
    private var crossfadeManualSkip = false
    private var crossfadeCurve: CrossfadeCurve = CrossfadeCurve.EQUAL_POWER
    private var crossfadeTriggerJob: Job? = null
    private var crossfadeJob: Job? = null
    private var secondaryCrossfadePlayer: ExoPlayer? = null
    private var secondaryCrossfadeTarget: CrossfadeTarget? = null
    private val _isCrossfading = MutableStateFlow(false)
    private val _crossfadeHandoffInProgress = MutableStateFlow(false)
    private val _crossfadePlaybackRequested = MutableStateFlow(false)

    /**
     * Backed by a StateFlow but read and written as a plain Boolean everywhere
     * in the service, so the observable state is added without rewriting the
     * existing crossfade logic.
     */
    private var isCrossfading: Boolean
        get() = _isCrossfading.value
        set(value) {
            _isCrossfading.value = value
        }

    private var crossfadeHandoffInProgress: Boolean
        get() = _crossfadeHandoffInProgress.value
        set(value) {
            _crossfadeHandoffInProgress.value = value
        }

    private var crossfadePlaybackRequested: Boolean
        get() = _crossfadePlaybackRequested.value
        set(value) {
            _crossfadePlaybackRequested.value = value
        }

    /**
     * Observable crossfade state, for the player UI.
     *
     * The UI uses these to avoid showing a buffering spinner or flipping the
     * Play/Pause icon during the handoff. Both are false signals here: the
     * incoming track is playing continuously on the secondary crossfade player,
     * and the primary only reports STATE_BUFFERING / !isPlaying because it is
     * re-preparing the same cached track to take over. Surfacing that as
     * "stopping" made an intentional, continuous transition look like a stall.
     *
     * Exposed as plain flows rather than one combined flow so that no
     * CoroutineScope is captured during property initialisation, which would
     * make it depend on superclass field ordering.
     */
    val isCrossfadingFlow: StateFlow<Boolean> = _isCrossfading
    val crossfadeHandoffFlow: StateFlow<Boolean> = _crossfadeHandoffInProgress
    val crossfadePlaybackRequestedFlow: StateFlow<Boolean> = _crossfadePlaybackRequested
    private var crossfadeBaseVolume = 1f
    private var crossfadeIncomingBaseVolume = 1f
    private var crossfadeProgress = 0f
    private var crossfadeHandoffProgress = 0f
    private var crossfadeSuppressedMediaId: String? = null

    fun isCrossfadeContinuouslyPlaying(): Boolean =
        (isCrossfading || crossfadeHandoffInProgress) &&
            crossfadePlaybackRequested &&
            (::player.isInitialized && player.playbackSuppressionReason == Player.PLAYBACK_SUPPRESSION_REASON_NONE)

    fun togglePlayPause() {
        if (!::player.isInitialized) return
        if ((isCrossfading || crossfadeHandoffInProgress) && crossfadePlaybackRequested) {
            crossfadePlaybackRequested = false
            secondaryCrossfadePlayer?.let { secondaryPlayer ->
                secondaryPlayer.playWhenReady = false
                secondaryPlayer.pause()
            }
            player.playWhenReady = false
            return
        }
        if (!player.playWhenReady && player.playbackState == Player.STATE_IDLE) {
            player.prepare()
        } else if (player.playbackState == Player.STATE_ENDED) {
            player.seekToDefaultPosition()
            requestPlaybackStart()
            return
        }
        if (player.playWhenReady) {
            requestPlaybackStop()
        } else {
            requestPlaybackStart()
        }
    }

    /**
     * Applies a play request that came with a queue.
     *
     * [fadeIn] says whether the sound was absent when the queue was asked for, which is
     * what decides between easing the song in and leaving the playback alone.
     */
    private fun applyPlaybackRequest(
        playWhenReady: Boolean,
        fadeIn: Boolean,
    ) {
        if (playWhenReady) {
            requestPlaybackStart(fadeIn = fadeIn)
        } else {
            player.playWhenReady = false
        }
    }

    /**
     * Starts playback, easing the gain up from silence once the audio actually flows.
     *
     * The gain is muted before the request goes out, so the song is already at the
     * bottom of its fade-in by the time the first sample is decoded. A stream that
     * takes a while to buffer therefore still fades in when it starts rather than
     * landing at full volume.
     */
    internal fun requestPlaybackStart(fadeIn: Boolean = true) {
        if (!::player.isInitialized) return
        if (isPlaybackCasted()) {
            player.playWhenReady = true
            return
        }
        if (transportFadeController.isFadingOut) {
            // The stop was called off before the sound had faded away, so the gain
            // comes back up and the track keeps playing.
            transportFadeController.fadeIn()
            player.playWhenReady = true
            return
        }
        val alreadyPlaying = player.isPlaying || (player.playWhenReady && player.playbackState == Player.STATE_READY)
        if (!fadeIn || alreadyPlaying) {
            // The sound is already there. Muting it now would cut the song off in the
            // middle, so the request is passed straight through.
            player.playWhenReady = true
            return
        }
        transportFadeController.armFadeIn()
        if (player.playbackState == Player.STATE_IDLE) {
            // An idle player does not start on its own, so it is prepared first.
            player.prepare()
        }
        player.playWhenReady = true
    }

    /**
     * Starts the playback again after something went wrong.
     *
     * The stream is fetched again from the start, so the sound eases back in instead of
     * landing at full volume.
     */
    fun retryPlayback() {
        if (!::player.isInitialized) return
        player.prepare()
        requestPlaybackStart()
    }

    /**
     * Stops playback, easing the gain down to silence before the player is paused.
     *
     * Pausing with the player itself would cut the audio at the first sample, so the
     * gain goes down first and the pause follows once the sound has faded away.
     */
    internal fun requestPlaybackStop(afterPause: (() -> Unit)? = null) {
        if (!::player.isInitialized) return
        val hasAudiblePlayback = player.isPlaying
        if (!hasAudiblePlayback || isPlaybackCasted()) {
            transportFadeController.restoreGain()
            player.playWhenReady = false
            player.pause()
            afterPause?.invoke()
            return
        }
        if (songChangeInFlight) {
            // A pause that lands while a song is changing takes over the fade the
            // change was waiting on: the stop this pause carries replaces the one
            // the pipeline queued. The queued changes go with it, and the flag has
            // to go too - otherwise every skip after this one would queue behind a
            // continuation that is never going to run.
            pendingSongChanges.clear()
            songChangeInFlight = false
        }
        transportFadeController.fadeOut {
            if (!::player.isInitialized) return@fadeOut
            player.playWhenReady = false
            player.pause()
            afterPause?.invoke()
        }
    }

    /**
     * The song changes that are waiting for the sound to ease out of the old one.
     *
     * A tap on "next" while the music is playing asks for two things at once: the old
     * song has to go and the new one has to come. The changes are lined up here so
     * that a second tap does not cut across the first one.
     */
    private val pendingSongChanges = ArrayDeque<() -> Unit>()

    /** Whether a song change is on its way right now. */
    private var songChangeInFlight = false

    /**
     * Moves on to another song, easing the sound out of the old one and into the new one.
     *
     * A skip that happens while the music is playing would otherwise cut one song off in
     * the middle and start the next one at full volume. The gain goes down first, the
     * song changes while the sound is away, and the gain comes back up once the new
     * song is under way.
     */
    internal fun requestSongChange(change: () -> Unit) {
        if (!::player.isInitialized) {
            change()
            return
        }
        if (isPlaybackCasted() ||
            !transportFadeController.enabled ||
            isCrossfading ||
            crossfadeHandoffInProgress
        ) {
            // A speaker across the room has a volume of its own, a crossfade mixes
            // the two songs with its own gains, and a fade that is switched off is
            // not wanted either.
            change()
            return
        }
        if (transportFadeController.isFadingOut) {
            // A skip while the sound is on its way out is the user changing their
            // mind. The stop the fade was holding - a pause, or the tail of the
            // previous song change - is cancelled, so it cannot land under the song
            // that was just asked for and pause it a beat later.
            pendingSongChanges.clear()
            songChangeInFlight = false
            transportFadeController.fadeIn()
            change()
            return
        }
        pendingSongChanges.addLast(change)
        if (songChangeInFlight) return
        songChangeInFlight = true
        runNextSongChange()
    }

    private fun runNextSongChange() {
        val change = pendingSongChanges.removeFirstOrNull()
        if (change == null) {
            songChangeInFlight = false
            return
        }
        if (!player.isPlaying) {
            // Nothing is sounding, so the song that is about to start only has to
            // ease in.
            transportFadeController.armFadeIn()
            change()
            pendingSongChanges.clear()
            songChangeInFlight = false
            return
        }
        transportFadeController.fadeOut(SONG_CHANGE_FADE_OUT_MS) {
            if (!::player.isInitialized) return@fadeOut
            // The gain is muted before the song changes, so the new song starts at
            // the bottom of its fade-in.
            transportFadeController.armFadeIn()
            change()
            runNextSongChange()
        }
    }

    private var lyricsPreloadManager: LyricsPreloadManager? = null

    private val secondaryCrossfadeListener =
        object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                Timber.tag(TAG).w(error, "Secondary crossfade player failed")
                scope.launch {
                    abortCrossfadeAndResumePrimary("secondary_player_error")
                }
            }
        }

    private data class CrossfadeConfig(
        val enabled: Boolean,
        val durationSeconds: Float,
        val gapless: Boolean,
        val curve: CrossfadeCurve,
        val manualSkip: Boolean,
    )

    private data class DiscordSyncRequest(
        val epoch: Long,
        val reason: String,
        val force: Boolean,
    )

    private data class Quadruple<A, B, C, D>(
        val first: A,
        val second: B,
        val third: C,
        val fourth: D,
    )

    private class StaleDiscordSyncException : CancellationException("Stale Discord sync request")

    private data class CrossfadeTarget(
        val index: Int,
        val mediaId: String,
    )

    private data class PlaybackRecoverySnapshot(
        val mediaId: String,
        val positionMs: Long,
        val playWhenReady: Boolean,
    )

    private data class PendingHistoryFinalization(
        val sessionToken: Long,
        val eventId: Long?,
        val remoteRegistered: Boolean,
    )

    private data class ImmediateHistoryResult(
        val eventId: Long?,
        val remoteRegistered: Boolean,
    )

    private fun PlayerResponse.PlaybackTracking.remotePlaybackTrackingUrl(): String? =
        videostatsPlaybackUrl
            ?.baseUrl
            ?.trim()
            ?.takeIf { it.isNotEmpty() }

    private fun isAppInForeground(): Boolean {
        val activityManager = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val appProcesses = activityManager.runningAppProcesses ?: return false
        return appProcesses.any { processInfo ->
            processInfo.importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND &&
                processInfo.processName == packageName
        }
    }

    private fun promptLoginRecovery(
        mediaId: String,
        targetUrl: String,
    ) {
        if (!isAppInForeground()) return

        val now = System.currentTimeMillis()
        val lastPrompt = lastLoginRecoveryPrompt
        if (lastPrompt?.first == mediaId && now - lastPrompt.second < 10000L) return
        lastLoginRecoveryPrompt = mediaId to now

        val deepLink = Uri.parse("lunartune://login?url=${Uri.encode(targetUrl)}")
        val intent =
            Intent(Intent.ACTION_VIEW, deepLink, this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }

        runCatching {
            startActivity(intent)
        }.onFailure {
            Timber.e(it, "Failed to open login recovery for %s", mediaId)
        }
    }

    private fun Throwable.isRequestTimeout(): Boolean {
        var current: Throwable? = this
        while (current != null) {
            if (current is SocketTimeoutException) return true
            if (current.message?.contains("Request timeout has expired", ignoreCase = true) == true) return true
            current = current.cause
        }
        return false
    }

    private fun Throwable.isNetworkConnectionFailure(): Boolean {
        var current: Throwable? = this
        while (current != null) {
            if (
                current is ConnectException ||
                current is UnknownHostException ||
                current is SocketException ||
                current is SSLException ||
                current is ProtocolException
            ) {
                return true
            }
            current = current.cause
        }
        return false
    }

    private fun isNetworkCurrentlyConnected(): Boolean =
        isNetworkConnected.value ||
            (::connectivityObserver.isInitialized && connectivityObserver.isCurrentlyConnected())

    private fun Throwable.isTransientNetworkFailure(): Boolean =
        isRequestTimeout() || isNetworkConnectionFailure()

    private fun PlaybackException.isRetryableUnspecifiedStreamIoError(): Boolean {
        if (errorCode != PlaybackException.ERROR_CODE_IO_UNSPECIFIED) return false
        if (YTPlayerUtils.isBotDetectionException(this) || YTPlayerUtils.isBadStreamPlayerResponseException(this)) {
            return false
        }
        var current: Throwable? = cause
        while (current != null) {
            if (
                current is YTPlayerUtils.LoginRequiredForPlaybackException ||
                current is YTPlayerUtils.InvalidPlaybackLoginContextException
            ) {
                return false
            }
            current = current.cause
        }
        return true
    }

    lateinit var sleepTimer: SleepTimer

    @Inject
    @PlayerCache
    lateinit var playerCache: Cache

    @Inject
    @DownloadCache
    lateinit var downloadCache: Cache

    lateinit var localPlayer: ExoPlayer
        private set
    lateinit var player: Player
        private set
    private lateinit var castPlaybackRepository: CastPlaybackRepository
    private lateinit var mediaSession: MediaLibrarySession

    /**
     * The player the media session drives.
     *
     * Transport commands from outside the app - the notification, the lock screen, a
     * headset button - arrive here and are handed to the service, which eases the gain
     * instead of letting the player cut the sound on the spot.
     */
    private lateinit var transportFadePlayer: TransportFadePlayer

    private var isAudioEffectSessionOpened = false
    private var openedAudioSessionId: Int? = null
    val eqCapabilities = MutableStateFlow<EqCapabilities?>(null)
    private val desiredEqSettings =
        MutableStateFlow(
            EqSettings(
                enabled = false,
                bandLevelsMb = emptyList(),
                outputGainEnabled = false,
                outputGainMb = 0,
                bassBoostEnabled = false,
                bassBoostStrength = 0,
                virtualizerEnabled = false,
                virtualizerStrength = 0,
                autoHeadroomEnabled = false,
            ),
        )

    private var audioEffectsSessionId: Int? = null
    private var audioEffectsInitializationJob: Job? = null
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private val audioEffectPlayerListener =
        object : Player.Listener {
            override fun onEvents(
                player: Player,
                events: Player.Events,
            ) {
                if (events.containsAny(
                        Player.EVENT_AUDIO_SESSION_ID,
                        Player.EVENT_PLAYBACK_STATE_CHANGED,
                        Player.EVENT_IS_PLAYING_CHANGED,
                    )
                ) {
                    reconcileAudioEffectSession()
                }
            }
        }

    private var scrobbleManager: dev.citali.lunartune.utils.ScrobbleManager? = null

    private lateinit var widgetUpdater: MusicServiceWidgetUpdater

    val autoAddedMediaIds: MutableSet<String> = java.util.Collections.synchronizedSet(mutableSetOf())

    private var consecutivePlaybackErr = 0

    val maxSafeGainFactor = MAX_AUDIO_NORMALIZATION_FACTOR

    @Volatile
    private var hasCalledStartForeground = false

    val togetherSessionState =
        MutableStateFlow<dev.citali.lunartune.together.TogetherSessionState>(
            dev.citali.lunartune.together.TogetherSessionState.Idle,
        )
    private var togetherServer: dev.citali.lunartune.together.TogetherServer? = null
    private var togetherOnlineHost: dev.citali.lunartune.together.TogetherOnlineHost? = null
    private var togetherClient: dev.citali.lunartune.together.TogetherClient? = null
    private var togetherBroadcastJob: Job? = null
    private var togetherOnlineConnectJob: Job? = null
    private var togetherClientEventsJob: Job? = null
    private var togetherHeartbeatJob: Job? = null
    private var togetherHostInactivityJob: Job? = null
    private var togetherHostInactivityEndSession: (suspend () -> Unit)? = null
    private var togetherClock: dev.citali.lunartune.together.TogetherClock? = null
    private var togetherSelfParticipantId: String? = null
    private var togetherAuthorityParticipantId: String? = null
    private var togetherLastAppliedQueueHash: String? = null
    private var togetherIsOnlineSession: Boolean = false

    @Volatile
    private var togetherApplyingRemote: Boolean = false

    @Volatile
    private var togetherSuppressEchoUntilElapsedMs: Long = 0L

    @Volatile
    private var togetherLastAppliedRoomStateSentAtElapsedMs: Long = 0L

    @Volatile
    private var togetherLastRemoteAppliedPlayWhenReady: Boolean? = null

    @Volatile
    private var togetherLastRemoteAppliedIndex: Int = -1

    @Volatile
    private var togetherLastSentControlAtElapsedMs: Long = 0L

    @Volatile
    private var togetherLastSentControlAction: dev.citali.lunartune.together.ControlAction? = null

    @Volatile
    private var togetherPendingGuestControl: TogetherPendingGuestControl? = null

    private fun isTogetherApplyingRemote(): Boolean = togetherApplyingRemote

    private val togetherHostId: String = "host"
    private val togetherParticipantNames = ConcurrentHashMap<String, String>()
    private var lastTogetherNoticeAtElapsedMs: Long = 0L
    private var lastTogetherNoticeKey: String? = null

    private data class TogetherPendingGuestControl(
        val desiredIsPlaying: Boolean? = null,
        val desiredIndex: Int? = null,
        val desiredTrackId: String? = null,
        val requestedAtElapsedMs: Long,
        val expiresAtElapsedMs: Long,
    )

    private fun showTogetherNotice(
        message: String,
        key: String? = null,
    ) {
        val now = android.os.SystemClock.elapsedRealtime()
        val normalizedKey = key ?: message
        if (normalizedKey == lastTogetherNoticeKey && now - lastTogetherNoticeAtElapsedMs < 1200L) return
        lastTogetherNoticeKey = normalizedKey
        lastTogetherNoticeAtElapsedMs = now
        scope.launch(SilentHandler) {
            Toast.makeText(this@MusicService, message, Toast.LENGTH_SHORT).show()
        }
    }

    private fun showTogetherParticipantNotification(
        participantName: String,
        joined: Boolean,
    ) {
        val normalizedName = participantName.trim().ifBlank { getString(R.string.together_unknown_participant) }
        val contentText =
            getString(
                if (joined) {
                    R.string.together_participant_joined_notification
                } else {
                    R.string.together_participant_left_notification
                },
                normalizedName,
            )
        val contentIntent =
            PendingIntent.getActivity(
                this,
                0,
                Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        val notification =
            NotificationCompat
                .Builder(this, TOGETHER_NOTIFICATION_CHANNEL_ID)
                .setSmallIcon(R.drawable.small_icon)
                .setContentTitle(getString(R.string.music_together))
                .setContentText(contentText)
                .setContentIntent(contentIntent)
                .setCategory(Notification.CATEGORY_STATUS)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .build()

        runCatching {
            getSystemService(NotificationManager::class.java)
                ?.notify(TOGETHER_PARTICIPANT_NOTIFICATION_ID, notification)
        }.onFailure { error ->
            Timber.tag("Together").v(error, "Unable to show participant notification")
        }
    }

    private fun showTogetherInactivityNotification() {
        val contentIntent =
            PendingIntent.getActivity(
                this,
                0,
                Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        val notification =
            NotificationCompat
                .Builder(this, TOGETHER_NOTIFICATION_CHANNEL_ID)
                .setSmallIcon(R.drawable.small_icon)
                .setContentTitle(getString(R.string.music_together))
                .setContentText(getString(R.string.together_room_closed_inactivity_notification))
                .setContentIntent(contentIntent)
                .setCategory(Notification.CATEGORY_STATUS)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .build()

        runCatching {
            getSystemService(NotificationManager::class.java)
                ?.notify(TOGETHER_INACTIVITY_NOTIFICATION_ID, notification)
        }.onFailure { error ->
            Timber.tag("Together").v(error, "Unable to show inactivity notification")
        }
    }

    private fun cancelTogetherHostInactivityTimeout() {
        togetherHostInactivityJob?.cancel()
        togetherHostInactivityJob = null
    }

    private fun scheduleTogetherHostInactivityTimeout(
        sessionId: String,
        endOnlineSession: (suspend () -> Unit)? = togetherHostInactivityEndSession,
    ) {
        cancelTogetherHostInactivityTimeout()
        togetherHostInactivityEndSession = endOnlineSession
        togetherHostInactivityJob =
            ioScope.launch(SilentHandler) {
                delay(TOGETHER_HOST_INACTIVITY_TIMEOUT_MS)

                val currentState = togetherSessionState.value
                val isCurrentHostSession =
                    when (currentState) {
                        is dev.citali.lunartune.together.TogetherSessionState.Hosting -> {
                            currentState.sessionId == sessionId
                        }

                        is dev.citali.lunartune.together.TogetherSessionState.HostingOnline -> {
                            currentState.sessionId == sessionId
                        }

                        is dev.citali.lunartune.together.TogetherSessionState.Joined -> {
                            currentState.sessionId == sessionId &&
                                currentState.role is dev.citali.lunartune.together.TogetherRole.Host
                        }

                        else -> {
                            false
                        }
                    }
                val isLocalAuthority =
                    togetherAuthorityParticipantId == null ||
                        togetherAuthorityParticipantId == togetherHostId
                val participants =
                    togetherServer?.currentParticipants()
                        ?: togetherOnlineHost?.currentParticipants()
                        ?: emptyList()
                val hasConnectedGuest =
                    participants.any { participant ->
                        participant.id != togetherHostId &&
                            participant.isConnected &&
                            !participant.isPending
                    }
                if (!isCurrentHostSession ||
                    !isLocalAuthority ||
                    togetherParticipantNames.isNotEmpty() ||
                    hasConnectedGuest
                ) {
                    togetherHostInactivityJob = null
                    return@launch
                }

                togetherHostInactivityJob = null
                runCatching { endOnlineSession?.invoke() }
                    .onFailure { error ->
                        Timber.tag("Together").w(error, "Unable to end inactive online room")
                    }
                stopTogetherInternal()
                togetherSessionState.value = dev.citali.lunartune.together.TogetherSessionState.Idle
                showTogetherInactivityNotification()
                scheduleStopIfIdle()
            }
    }

    private suspend fun getOrCreateTogetherClientId(): String {
        val existing = dataStore.getAsync(TogetherClientIdKey)?.trim().orEmpty()
        if (existing.isNotBlank()) return existing
        val generated =
            java.util.UUID
                .randomUUID()
                .toString()
        dataStore.edit { prefs -> prefs[TogetherClientIdKey] = generated }
        return generated
    }

    private fun ensureStartedAsForeground() {
        if (hasCalledStartForeground) return

        val notification =
            try {
                val contentIntent =
                    PendingIntent.getActivity(
                        this,
                        0,
                        Intent(this, MainActivity::class.java),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )

                NotificationCompat
                    .Builder(this, CHANNEL_ID)
                    .setSmallIcon(R.drawable.small_icon)
                    .setContentTitle(getString(R.string.music_player))
                    .setContentText(getString(R.string.app_name))
                    .setContentIntent(contentIntent)
                    .setCategory(Notification.CATEGORY_SERVICE)
                    .setPriority(NotificationCompat.PRIORITY_LOW)
                    .setOngoing(true)
                    .setOnlyAlertOnce(true)
                    .build()
            } catch (e: Exception) {
                reportException(e)
                return
            }

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            hasCalledStartForeground = true
        } catch (e: Exception) {
            reportException(e)
        }
    }

    private fun promoteToStartedService() {
        runCatching { startService(Intent(this, MusicService::class.java)) }
            .onFailure { reportException(it) }
    }

    private fun cancelIdleStop() {
        idleStopJob?.cancel()
        idleStopJob = null
    }

    private fun hasResumablePlaybackNotification(): Boolean {
        val state = player.playbackState
        return player.mediaItemCount > 0 &&
            player.currentMediaItem != null &&
            state != Player.STATE_IDLE &&
            state != Player.STATE_ENDED
    }

    private fun stopForegroundAndSelf() {
        cancelIdleStop()
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
                stopForeground(true)
            }
        }
        hasCalledStartForeground = false
        stopSelf()
    }

    private fun scheduleStopIfIdle() {
        if (hasBoundClients) return
        if (hasResumablePlaybackNotification()) {
            cancelIdleStop()
            promoteToStartedService()
            ensureStartedAsForeground()
            return
        }
        val togetherIdle = togetherSessionState.value is dev.citali.lunartune.together.TogetherSessionState.Idle
        if (!togetherIdle) {
            cancelIdleStop()
            return
        }

        val state = player.playbackState
        val delayMs =
            when (state) {
                Player.STATE_ENDED, Player.STATE_IDLE -> 30_000L
                else -> 60_000L
            }

        cancelIdleStop()
        idleStopJob =
            scope.launch {
                delay(delayMs)
                if (hasBoundClients) return@launch
                if (hasResumablePlaybackNotification()) return@launch
                if (togetherSessionState.value !is dev.citali.lunartune.together.TogetherSessionState.Idle) return@launch
                stopForegroundAndSelf()
            }
    }

    override fun onCreate() {
        super.onCreate()
        equalizerPlaybackController.attach(this)
        ensureScopesActive()

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = getSystemService(NotificationManager::class.java)
                nm?.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_ID,
                        getString(R.string.music_player),
                        NotificationManager.IMPORTANCE_LOW,
                    ),
                )
                nm?.createNotificationChannel(
                    NotificationChannel(
                        TOGETHER_NOTIFICATION_CHANNEL_ID,
                        getString(R.string.music_together),
                        NotificationManager.IMPORTANCE_DEFAULT,
                    ),
                )
            }
        } catch (e: Exception) {
            reportException(e)
        }

        // Read before the ExoPlayer instance exists: the flag changes the load control
        // (start-buffer depth) and cannot be applied to an already-built player.
        fastPlaybackStartEnabled =
            runCatching { dataStore.get(FastPlaybackStartKey, false) }.getOrDefault(false)

        localPlayer =
            ExoPlayer
                .Builder(this)
                .setMediaSourceFactory(createMediaSourceFactory())
                .setRenderersFactory(
                    createRenderersFactory(
                        primaryGainAndSyncProcessor,
                        primaryReverbProcessor,
                        primaryJamesDspProcessor,
                    )
                )
                .setLoadControl(createPrimaryLoadControl())
                .setTrackSelector(DefaultTrackSelector(this, SafeTrackSelectionFactory()))
                .setHandleAudioBecomingNoisy(true)
                .setWakeMode(C.WAKE_MODE_NETWORK)
                .setAudioAttributes(
                    playbackAudioAttributes(),
                    false,
                ).setSeekBackIncrementMs(5000)
                .setSeekForwardIncrementMs(5000)
                .setDeviceVolumeControlEnabled(true)
                .build()
                .apply {
                    addAnalyticsListener(PlaybackStatsListener(false, this@MusicService))
                    addListener(audioEffectPlayerListener)
                    setOffloadEnabled(false)
                }
        castPlaybackRepository = CastPlaybackRepositoryLocator.get(this)
        player =
            castPlaybackRepository
                .createPlayer(
                    context = this,
                    localPlayer = localPlayer,
                    mediaItemResolver = CastMediaItemResolver(::resolveMediaItemForCast),
                ).apply {
                    addListener(this@MusicService)
                    sleepTimer = SleepTimer(scope, this, this@MusicService)
                    addListener(sleepTimer)
                }
        restoreSavedPlaybackParameters()
        playerInitialized.value = true
        database
            .blockedArtistIds()
            .map { ids -> ids.toSet() }
            .distinctUntilChanged()
            .flowOn(Dispatchers.IO)
            .collect(scope) { updatedBlockedArtistIds ->
                blockedArtistIds = updatedBlockedArtistIds
                removeBlockedArtistItems(updatedBlockedArtistIds)
            }
        dataStore.data
            .map { preferences -> parseIdSet(preferences[NeverRecommendSongIdsKey].orEmpty()) }
            .distinctUntilChanged()
            .collect(scope) { hidden -> removeNeverRecommendedItems(hidden) }
        dataStore.data
            .map { preferences -> preferences[HideVideoKey] ?: false }
            .distinctUntilChanged()
            .collect(scope) { shouldHideMusicVideos ->
                hideMusicVideos = shouldHideMusicVideos
                if (shouldHideMusicVideos) {
                    removeMusicVideoItems()
                }
            }
        widgetUpdater =
            MusicServiceWidgetUpdater(
                service = this,
                player = player,
                scope = scope,
                loadWidgetInsights = loadWidgetInsightsUseCase,
            )

        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audioOutputResolver = AudioOutputResolver(context = this, audioManager = audioManager)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            audioManager.setAllowedCapturePolicy(android.media.AudioAttributes.ALLOW_CAPTURE_BY_ALL)
        }
        wakeLock =
            (getSystemService(Context.POWER_SERVICE) as PowerManager)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "LunarTune:Playback")
                .also { it.setReferenceCounted(false) }
        setupAudioFocusRequest()
        audioManager.registerAudioDeviceCallback(audioDeviceCallback, android.os.Handler(mainLooper))
        audioDeviceCallbackRegistered = true
        lastAudioOutputDeviceSignature = currentAudioOutputDeviceSignature()
        audioOutputResolver.refresh()

        val screenOffFilter = IntentFilter(Intent.ACTION_SCREEN_OFF)
        val screenReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action != Intent.ACTION_SCREEN_OFF) return
                scope.launch {
                    val preferences = dataStore.data.first()
                    val aodEnabled = preferences[AodModeEnabledKey] ?: true
                    val autoStartAod = preferences[AodAutoStartScreenOffKey] ?: true
                    if (!aodEnabled || !autoStartAod || !player.isPlaying) return@launch

                    val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
                    val aodLaunchWl = pm?.newWakeLock(
                        PowerManager.PARTIAL_WAKE_LOCK,
                        "LunarTune:AodAutoStart",
                    )
                    aodLaunchWl?.acquire(3000L)

                    val aodIntent = Intent(this@MusicService, MainActivity::class.java).apply {
                        action = ACTION_AOD_MODE
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP
                    }
                    try {
                        startActivity(aodIntent)
                    } finally {
                        if (aodLaunchWl?.isHeld == true) aodLaunchWl.release()
                    }
                }
            }
        }
        aodScreenOffReceiver = screenReceiver
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(screenReceiver, screenOffFilter, Context.RECEIVER_EXPORTED)
        } else {
            registerReceiver(screenReceiver, screenOffFilter)
        }

        mediaLibrarySessionCallback.apply {
            toggleLike = ::toggleLike
            toggleStartRadio = ::toggleStartRadio
            toggleLibrary = ::toggleLibrary
        }
        transportFadePlayer =
            TransportFadePlayer(
                delegate = player,
                onPlayRequested = { requestPlaybackStart() },
                onPauseRequested = { requestPlaybackStop() },
            )
        mediaSession =
            MediaLibrarySession
                .Builder(this, transportFadePlayer, mediaLibrarySessionCallback)
                .setSessionActivity(
                    PendingIntent.getActivity(
                        this,
                        0,
                        Intent(this, MainActivity::class.java),
                        PendingIntent.FLAG_IMMUTABLE,
                    ),
                ).setBitmapLoader(CoilBitmapLoader(this, scope))
                .build()
        setMediaNotificationProvider(
            LunarTuneMediaNotificationProvider(
                context = this,
                smallIconResId = R.drawable.small_icon,
            ),
        )

        updateNotification()
        player.repeatMode = REPEAT_MODE_OFF

        val sessionToken = SessionToken(this, ComponentName(this, MusicService::class.java))
        val controllerFuture = MediaController.Builder(this, sessionToken).buildAsync()
        controllerFuture.addListener({ controllerFuture.get() }, MoreExecutors.directExecutor())
        scope.launch(Dispatchers.IO) {
            val prefs = dataStore.data.first()
            val repeatMode = prefs[RepeatModeKey] ?: REPEAT_MODE_OFF
            val volume = (prefs[PlayerVolumeKey] ?: 1f).coerceIn(0f, 1f)
            val offload = prefs[AudioOffload] ?: false
            val crossfadePrefEnabled = prefs[CrossfadeEnabledKey] ?: false
            val eqEnabled = prefs[EqualizerEnabledKey] ?: false
            val skipSilencePref = prefs[SkipSilenceKey] ?: false
            withContext(Dispatchers.Main) {
                player.repeatMode = repeatMode
                playerVolume.value = volume
                val effectiveOffload =
                    offload && !crossfadePrefEnabled && !eqEnabled && !skipSilencePref
                updateAudioOffload(effectiveOffload)
                applySkipSilence(requested = skipSilencePref, offloadActive = effectiveOffload)
            }
        }

        connectivityManager = getSystemService()!!
        connectivityObserver = NetworkConnectivityObserver(this)

        scope.launch {
            connectivityObserver.networkStatus.collect { isConnected ->
                isNetworkConnected.value = isConnected
                if (isConnected && waitingForNetworkConnection.value) {
                    waitingForNetworkConnection.value = false
                    if (player.currentMediaItem != null && player.playWhenReady &&
                        player.playbackState == Player.STATE_IDLE
                    ) {
                        if (!preparePlaybackFromSnapshot(capturePlaybackRecoverySnapshot())) {
                            player.prepare()
                        }
                        requestPlaybackStart()
                    }
                }
            }
        }

        combine(playerVolume, normalizeFactor, audioFocusVolumeFactor) { playerVolume, normalizeFactor, audioFocusVolumeFactor ->
            calculateEffectivePlayerVolume(playerVolume, normalizeFactor, audioFocusVolumeFactor)
        }.collectLatest(scope) { finalVolume ->
            updateEffectiveVolume(finalVolume)
        }

        playerVolume.debounce(1000).collect(ioScope) { volume ->
            dataStore.edit { settings ->
                settings[PlayerVolumeKey] = volume
            }
        }

        currentSong.debounce(300).collect(scope) { song ->
            updateNotification()
            requestDiscordSync(
                reason =
                    if (song == null) {
                        "current_song_cleared"
                    } else {
                        "current_song_changed"
                    },
            )
            if (song != null && player.playWhenReady && player.playbackState == Player.STATE_READY) {
                ensurePresenceManager()
            }
        }

        combine(
            currentMediaMetadata.distinctUntilChangedBy { it?.id },
            dataStore.data.map { it[ShowLyricsKey] ?: false }.distinctUntilChanged(),
        ) { mediaMetadata, showLyrics ->
            mediaMetadata to showLyrics
        }.collectLatest(ioScope) { (mediaMetadata, showLyrics) ->
            if (showLyrics && mediaMetadata != null && database
                    .lyrics(mediaMetadata.id)
                    .first() == null
            ) {
                val lyrics = lyricsHelper.getLyrics(mediaMetadata)
                database.query {
                    insertLyricsIfAbsent(
                        id = mediaMetadata.id,
                        lyrics = lyrics,
                    )
                }
            }
        }

        // Skip silence is applied by the offload collector above, which is the only
        // place that knows whether the stream can actually be trimmed right now.

        dataStore.data
            .map { it[PreloadNextSongKey] ?: false }
            .distinctUntilChanged()
            .collectLatest(scope) { enabled ->
                preloadNextSongEnabled = enabled
                updateNextStreamPreload()
            }

        dataStore.data
            .map { (it[PreloadQueueSongsCountKey] ?: 1).coerceIn(1, 10) }
            .distinctUntilChanged()
            .collectLatest(scope) { count ->
                preloadQueueSongsCount = count
                updateNextStreamPreload()
            }

        dataStore.data
            .map { it[PauseOnDeviceMuteKey] ?: false }
            .distinctUntilChanged()
            .collectLatest(scope) { enabled ->
                pauseOnDeviceMuteEnabled = enabled
                if (!enabled) {
                    wasAutoPausedByDeviceMute = false
                    unregisterMuteRecoveryObserver()
                } else {
                    handleDeviceMuteStateChanged()
                }
            }

        dataStore.data
            .map { (it[DeviceMutePlaybackRecoveryVolumeKey] ?: 0).coerceIn(0, 100) }
            .distinctUntilChanged()
            .collectLatest(scope) { percent ->
                deviceMutePlaybackRecoveryVolumePercent = percent
            }

        dataStore.data
            .map { it[AutoStartOnBluetoothKey] ?: false }
            .distinctUntilChanged()
            .collectLatest(scope) { enabled ->
                autoStartOnBluetoothEnabled = enabled
                if (enabled) {
                    registerBluetoothReceiver()
                } else {
                    unregisterBluetoothReceiver()
                }
            }

        combine(
            dataStore.data.map { it[AudioOffload] ?: false },
            dataStore.data.map { it[CrossfadeEnabledKey] ?: false },
            dataStore.data.map { it[EqualizerEnabledKey] ?: false },
            dataStore.data.map { it[SkipSilenceKey] ?: false },
        ) { offloadEnabled, crossfadeEnabled, eqEnabled, skipSilenceEnabled ->
            OffloadInputs(offloadEnabled, crossfadeEnabled, eqEnabled, skipSilenceEnabled)
        }.distinctUntilChanged()
            .collectLatest(scope) { inputs ->
                // Everything Media3 has to keep its hands on the PCM stream for.
                // Silence skipping is in that list: the sink silently refuses it while
                // offloading and switches the player's own flag back off, so with
                // offload on the switch did nothing at all. It now wins instead, the
                // way the equalizer and crossfade already did.
                val effectiveOffload =
                    inputs.offloadEnabled &&
                        !inputs.crossfadeEnabled &&
                        !inputs.eqEnabled &&
                        !inputs.skipSilenceEnabled
                updateAudioOffload(effectiveOffload)
                reconcileAudioEffectSession()
                // The user's choice is never rewritten: the preference keeps saying
                // what they asked for, and only the player's copy follows reality.
                applySkipSilence(
                    requested = inputs.skipSilenceEnabled,
                    offloadActive = effectiveOffload,
                )
            }

        combine(dataStore.data, togetherSessionState) { prefs, togetherState ->
            val enabled = prefs[CrossfadeEnabledKey] ?: false
            val durationSeconds = prefs[CrossfadeDurationKey] ?: 5f
            val gapless = prefs[CrossfadeGaplessKey] ?: true
            val curve = prefs[CrossfadeCurveKey].toEnum(CrossfadeCurve.EQUAL_POWER)
            val manualSkip = prefs[CrossfadeManualSkipKey] ?: false
            CrossfadeConfig(
                enabled = enabled && togetherState is dev.citali.lunartune.together.TogetherSessionState.Idle,
                durationSeconds = durationSeconds,
                gapless = gapless,
                curve = curve,
                manualSkip = manualSkip,
            )
        }.distinctUntilChanged()
            .collectLatest(scope) { config ->
                crossfadeEnabled = config.enabled
                if (!config.enabled) {
                    crossfadeSuppressedMediaId = null
                }
                crossfadeDurationMs =
                    (config.durationSeconds.coerceIn(0f, 10f) * 1000f)
                        .roundToLong()
                        .coerceAtLeast(0L)
                crossfadeGapless = config.gapless
                crossfadeCurve = config.curve
                crossfadeManualSkip = config.manualSkip
                if (crossfadeEnabled && crossfadeDurationMs > 0L) {
                    scheduleCrossfade()
                } else {
                    cancelCrossfade(resetVolume = true, resetPauseAtEnd = true)
                }
            }

        dataStore.data
            .map { it[SmoothFadeEnabledKey] ?: true }
            .distinctUntilChanged()
            .collectLatest(scope) { enabled ->
                transportFadeController.enabled = enabled
                if (!enabled) {
                    // The gain goes back to where it belongs, so turning the fades off
                    // in the middle of one does not leave the player quiet.
                    transportFadeController.restoreGain()
                }
            }

        dataStore.data
            .map { preferences ->
                ReverbSettings(
                    enabled = preferences[ReverbEnabledKey] ?: false,
                    mix = preferences.reverbFloat(ReverbMixKey) ?: ReverbSettings.DEFAULT_MIX,
                    roomSize = preferences.reverbFloat(ReverbRoomSizeKey) ?: ReverbSettings.DEFAULT_ROOM_SIZE,
                    damping = preferences.reverbFloat(ReverbDampingKey) ?: ReverbSettings.DEFAULT_DAMPING,
                    wet = preferences.reverbFloat(ReverbWetKey) ?: ReverbSettings.DEFAULT_WET,
                    dry = preferences.reverbFloat(ReverbDryKey) ?: ReverbSettings.DEFAULT_DRY,
                    width = preferences.reverbFloat(ReverbWidthKey) ?: ReverbSettings.DEFAULT_WIDTH,
                    preDelayMs = preferences.reverbFloat(ReverbPreDelayKey) ?: ReverbSettings.DEFAULT_PRE_DELAY_MS,
                    lowCutHz = preferences.reverbFloat(ReverbLowCutKey) ?: ReverbSettings.DEFAULT_LOW_CUT_HZ,
                    presetId = preferences[ReverbPresetKey] ?: ReverbPresets.DEFAULT_ID,
                )
            }.distinctUntilChanged()
            .collect(scope) { reverbSettings ->
                // Both players get the same room, so the crossfade still lines up.
                currentReverbSettings = reverbSettings
                primaryReverbProcessor.updateSettings(reverbSettings)
                secondaryReverbProcessor?.updateSettings(reverbSettings)
            }

        dataStore.data
            .map { preferences ->
                JamesDspAudioProcessor.Settings(
                    soundStageEnabled = preferences[SoundStageEnabledKey] ?: false,
                    soundStageWidth = preferences[SoundStageWidthKey] ?: 0.5f,
                    crossfeedEnabled = preferences[CrossfeedEnabledKey] ?: false,
                    virtualRoomEnabled = preferences[VirtualRoomEnabledKey] ?: false,
                    virtualRoomPresetId =
                        preferences[VirtualRoomPresetKey] ?: JamesDspAudioProcessor.VirtualRoomPreset.DEFAULT_ID,
                    virtualRoomSize = preferences[VirtualRoomSizeKey] ?: 0.6f,
                    virtualRoomDamping = preferences[VirtualRoomDampingKey] ?: 0.4f,
                    virtualRoomMix = preferences[VirtualRoomMixKey] ?: 0.5f,
                )
            }.distinctUntilChanged()
            .collectLatest(scope) { jamesDspSettings ->
                // A slider being dragged writes a dozen values a second, and
                // every one of them would build an engine. Waiting a beat for
                // the drag to settle keeps the swap rate humane.
                delay(150)
                // The same logic as the room: both players wear the same
                // effects, so the crossfade keeps them in step.
                currentJamesDspSettings = jamesDspSettings
                primaryJamesDspProcessor.updateSettings(jamesDspSettings)
                secondaryJamesDspProcessor?.updateSettings(jamesDspSettings)
            }

        dataStore.data
            .map { it[WakelockKey] ?: false }
            .distinctUntilChanged()
            .collectLatest(scope) { enabled ->
                wakelockEnabled = enabled
                updateWakeLock()
            }

        // Initialize lyrics pre-load manager
        lyricsPreloadManager =
            LyricsPreloadManager(
                context = this,
                database = database,
                networkConnectivity = connectivityObserver,
                lyricsHelper = lyricsHelper,
            )

        dataStore.data
            .map(::readEqSettingsFromPrefs)
            .distinctUntilChanged()
            .collectLatest(scope) { settings ->
                desiredEqSettings.value = settings
                applyEqSettingsToEffects(settings)
            }

        combine(
            currentMediaMetadata
                .map { it?.id }
                .distinctUntilChanged(),
            currentFormat,
            dataStore.data
                .map { it[AudioNormalizationKey] ?: true }
                .distinctUntilChanged(),
        ) { mediaId, format, normalizeAudio ->
            normalizeAudio to resolveAudioNormalizationFactor(mediaId, format, normalizeAudio)
        }.distinctUntilChanged()
            .collectLatest(scope) { (normalizeAudio, factor) ->
                val normalizationToggled = audioNormalizationEnabled != normalizeAudio
                audioNormalizationEnabled = normalizeAudio
                normalizeFactor.value = factor
                if (normalizationToggled && (isCrossfading || crossfadeHandoffInProgress)) {
                    applyEffectiveVolumeImmediately(currentEffectivePlayerVolume())
                }
            }

        dataStore.data
            .map { it[DiscordTokenKey] to (it[EnableDiscordRPCKey] ?: true) }
            .debounce(300)
            .distinctUntilChanged()
            .collectLatest(scope) { (key, enabled) ->
                requestDiscordSync(
                    reason =
                        when {
                            !enabled -> "discord_rpc_disabled"
                            key.isNullOrBlank() -> "discord_token_missing"
                            else -> "discord_token_or_toggle_changed"
                        },
                    force = !enabled || key.isNullOrBlank(),
                )
                if (!key.isNullOrBlank() && enabled) {
                    if (player.playbackState == Player.STATE_READY && player.playWhenReady) {
                        currentSong.value?.let {
                            ensurePresenceManager()
                        }
                    }
                }
            }

        dataStore.data
            .map { prefs ->
                (prefs[SmartTrimmerKey] ?: false) to (prefs[MaxSongCacheSizeKey] ?: 1024)
            }.debounce(300)
            .distinctUntilChanged()
            .collectLatest(ioScope) { (enabled, maxSongCacheSizeMb) ->
                if (!enabled) return@collectLatest
                if (maxSongCacheSizeMb <= 0 || maxSongCacheSizeMb == -1) return@collectLatest
                val bytesPerMb = 1024L * 1024L
                val safeSizeMb = maxSongCacheSizeMb.toLong().coerceAtMost(Long.MAX_VALUE / bytesPerMb)
                val limitBytes = safeSizeMb * bytesPerMb
                trimPlayerCacheToBytes(limitBytes)
            }

        dataStore.data
            .map { preferences ->
                val serviceConfig = LastFmServiceConfig.fromPreferences(preferences)
                val enabled = preferences[EnableLastFMScrobblingKey] ?: false
                val hasSession = !preferences[LastFMSessionKey].isNullOrBlank()
                val serviceConfigured = serviceConfig.initialized
                val historyPaused = preferences[PauseListenHistoryKey] ?: false
                enabled && hasSession && serviceConfigured && !historyPaused
            }.debounce(300)
            .distinctUntilChanged()
            .collect(scope) { shouldEnable ->
                if (shouldEnable && scrobbleManager == null) {
                    val delayPercent = dataStore.get(ScrobbleDelayPercentKey, LastFM.DEFAULT_SCROBBLE_DELAY_PERCENT)
                    val minSongDuration = dataStore.get(ScrobbleMinSongDurationKey, LastFM.DEFAULT_SCROBBLE_MIN_SONG_DURATION)
                    val delaySeconds = dataStore.get(ScrobbleDelaySecondsKey, LastFM.DEFAULT_SCROBBLE_DELAY_SECONDS)

                    scrobbleManager =
                        dev.citali.lunartune.utils.ScrobbleManager(
                            this@MusicService,
                            ioScope,
                            minSongDuration = minSongDuration,
                            scrobbleDelayPercent = delayPercent,
                            scrobbleDelaySeconds = delaySeconds,
                        )
                    scrobbleManager?.useNowPlaying = dataStore.get(LastFMUseNowPlaying, false)
                    scrobbleManager?.setBackupEnabled(dataStore.get(LastFMScrobbleBackupKey, false))
                } else if (!shouldEnable && scrobbleManager != null) {
                    scrobbleManager?.destroy()
                    scrobbleManager = null
                }
            }

        dataStore.data
            .map { it[LastFMUseNowPlaying] ?: false }
            .distinctUntilChanged()
            .collectLatest(scope) {
                scrobbleManager?.useNowPlaying = it
            }

        dataStore.data
            .map { it[LastFMScrobbleBackupKey] ?: false }
            .distinctUntilChanged()
            .collect(scope) { enabled ->
                scrobbleManager?.setBackupEnabled(enabled)
            }

        dataStore.data
            .map { prefs ->
                Triple(
                    prefs[ScrobbleDelayPercentKey] ?: LastFM.DEFAULT_SCROBBLE_DELAY_PERCENT,
                    prefs[ScrobbleMinSongDurationKey] ?: LastFM.DEFAULT_SCROBBLE_MIN_SONG_DURATION,
                    prefs[ScrobbleDelaySecondsKey] ?: LastFM.DEFAULT_SCROBBLE_DELAY_SECONDS,
                )
            }.distinctUntilChanged()
            .collect(scope) { (delayPercent, minSongDuration, delaySeconds) ->
                scrobbleManager?.let {
                    it.scrobbleDelayPercent = delayPercent
                    it.minSongDuration = minSongDuration
                    it.scrobbleDelaySeconds = delaySeconds
                }
            }

        scope.launch(Dispatchers.IO) {
            runCatching {
                if (dataStore.get(PersistentQueueKey, true)) {
                    playerInitialized.first { it }
                    val persistedQueue = readPersistentObject<PersistQueue>(PERSISTENT_QUEUE_FILE)
                    val persistedPlayerState = readPersistentObject<PersistPlayerState>(PERSISTENT_PLAYER_STATE_FILE)

                    // Warm the persisted target's stream URL in parallel with the
                    // queue restore, so a widget/auto-resume does not have to wait
                    // on a full InnerTube round trip before the first audio byte.
                    val restoreTargetId =
                        persistedQueue?.items?.getOrNull(persistedQueue.mediaItemIndex)?.id
                            ?: persistedQueue?.items?.firstOrNull()?.id
                    if (!restoreTargetId.isNullOrBlank()) {
                        prefetchMediaItemStream(restoreTargetId)
                    }

                    if (persistedQueue != null || persistedPlayerState != null) {
                        isRestoringPersistentState = true
                    }

                    var restoredQueue = false
                    try {
                        persistedQueue?.let { queue ->
                            restorePersistentQueue(queue)
                            restoredQueue = true
                        }
                        persistedPlayerState?.let { playerState ->
                            restorePersistentPlayerState(playerState, restoredQueue)
                        }
                    } finally {
                        isRestoringPersistentState = false
                    }
                }
            }.onFailure { error ->
                if (error is CancellationException) throw error
                Timber.tag(TAG).w(error, "Failed to restore persisted queue, clearing data")
                isRestoringPersistentState = false
                cancelRestoredQueueHydration()
                clearPersistedQueueFiles()
            }
            withContext(Dispatchers.Main) {
                queueRestoreCompleted.value = true
            }
        }

        scope.launch {
            while (isActive) {
                delay(if (player.isPlaying) 10.seconds else 30.seconds)
                val shouldSave = withContext(Dispatchers.IO) { dataStore.get(PersistentQueueKey, true) }
                if (shouldSave && player.mediaItemCount > 0) {
                    saveQueueToDisk()
                }
            }
        }
    }

    /**
     * Re-applies the playback speed and pitch saved by the Tempo and pitch dialog.
     * PreferenceStore is loaded before the service starts (see App.onCreate), so
     * the synchronous read here sees the stored values.
     */
    private fun restoreSavedPlaybackParameters() {
        val savedSpeed = runCatching { dataStore.get(PlaybackSpeedKey, 1f) }.getOrDefault(1f)
        val savedPitch = runCatching { dataStore.get(PlaybackPitchKey, 1f) }.getOrDefault(1f)
        if (savedSpeed == 1f && savedPitch == 1f) return
        player.playbackParameters =
            PlaybackParameters(
                savedSpeed.safeCoerceIn(TempoMin, TempoMax, fallback = 1f),
                savedPitch.safeCoerceIn(PitchMin, PitchMax, fallback = 1f),
            )
    }

    private fun ensureScopesActive() {
        if (!scopeJob.isActive) {
            scopeJob = Job()
        }
        if (!scope.isActive) {
            scope = CoroutineScope(Dispatchers.Main + scopeJob)
        }
        if (!ioScope.isActive) {
            ioScope = CoroutineScope(Dispatchers.IO + scopeJob)
        }
        startDiscordSyncWorker()
    }

    private fun startDiscordSyncWorker() {
        if (discordSyncWorkerJob?.isActive == true) return
        discordSyncWorkerJob =
            scope.launch(Dispatchers.IO) {
                for (request in discordSyncRequests) {
                    try {
                        syncDiscordStateInternal(request)
                    } catch (_: StaleDiscordSyncException) {
                        Timber.tag(DISCORD_SYNC_TAG).d(
                            "stale sync aborted epoch=%d reason=%s",
                            request.epoch,
                            request.reason,
                        )
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: Exception) {
                        Timber.tag(DISCORD_SYNC_TAG).e(
                            error,
                            "sync failed epoch=%d reason=%s",
                            request.epoch,
                            request.reason,
                        )
                    }
                }
            }
    }

    private fun requestDiscordSync(
        reason: String,
        force: Boolean = false,
    ) {
        val request =
            DiscordSyncRequest(
                epoch = discordSyncEpoch.incrementAndGet(),
                reason = reason,
                force = force,
            )
        if (discordSyncRequests.trySend(request).isFailure) {
            Timber.tag(DISCORD_SYNC_TAG).w(
                "failed to enqueue sync epoch=%d reason=%s",
                request.epoch,
                request.reason,
            )
        }
    }

    fun forceDiscordSync(reason: String) {
        requestDiscordSync(
            reason = reason,
            force = true,
        )
    }

    private fun ensureDiscordSyncFresh(epoch: Long) {
        if (epoch != discordSyncEpoch.get()) {
            throw StaleDiscordSyncException()
        }
    }

    private fun updateActiveDiscordHoldState(nextHoldState: ActiveHoldState?) {
        val previousHoldState = activeDiscordHoldState
        activeDiscordHoldState = nextHoldState
        Timber.tag(DISCORD_SYNC_TAG).d(
            "hold state transition previous=%s next=%s",
            previousHoldState,
            nextHoldState,
        )
        reconcileDiscordHoldTimeoutJob(previousHoldState, nextHoldState)
    }

    private fun reconcileDiscordHoldTimeoutJob(
        previousHoldState: ActiveHoldState?,
        nextHoldState: ActiveHoldState?,
    ) {
        if (previousHoldState === nextHoldState) {
            Timber.tag(DISCORD_SYNC_TAG).v("hold timeout job unchanged for holdState=%s", nextHoldState)
            return
        }

        activeDiscordHoldTimeoutJob?.cancel()
        activeDiscordHoldTimeoutJob = null

        if (nextHoldState == null) {
            Timber.tag(DISCORD_SYNC_TAG).d("no active hold state, no timeout job scheduled")
            return
        }

        Timber.tag(DISCORD_SYNC_TAG).d(
            "scheduling hold timeout job state=%s timeoutMs=%d",
            nextHoldState,
            DISCORD_HOLD_TIMEOUT_MS,
        )
        activeDiscordHoldTimeoutJob =
            scope.launch {
                delay(DISCORD_HOLD_TIMEOUT_MS)
                Timber.tag(DISCORD_SYNC_TAG).d(
                    "hold timeout fired state=%s -> enqueue resync",
                    nextHoldState,
                )
                requestDiscordSync(
                    reason = "hold_timeout_check",
                    force = true,
                )
            }
    }

    private fun clearDiscordHoldState() {
        if (activeDiscordHoldState != null) {
            Timber.tag(DISCORD_SYNC_TAG).d("clearing active hold state=%s", activeDiscordHoldState)
        }
        updateActiveDiscordHoldState(null)
    }

    private fun markLastAppliedVisiblePresence(visibleDecision: DiscordPresenceDecision.Visible) {
        lastAppliedVisiblePresence =
            LastAppliedVisiblePresence(
                songId = visibleDecision.songId,
                mode = visibleDecision.mode,
                appliedAtMs = System.currentTimeMillis(),
            )
        Timber.tag(DISCORD_SYNC_TAG).d(
            "marked last applied visible presence songId=%s mode=%s",
            visibleDecision.songId,
            visibleDecision.mode,
        )
    }

    private suspend fun addPendingDiscordRefreshWaiter(waiter: CompletableDeferred<Boolean>) {
        discordRefreshWaitersMutex.withLock {
            pendingDiscordRefreshWaiters += waiter
        }
    }

    private suspend fun takePendingDiscordRefreshWaiters(): List<CompletableDeferred<Boolean>> =
        discordRefreshWaitersMutex.withLock {
            val snapshot = pendingDiscordRefreshWaiters.toList()
            pendingDiscordRefreshWaiters.removeAll(snapshot)
            snapshot
        }

    private suspend fun requeueDiscordRefreshWaiters(waiters: List<CompletableDeferred<Boolean>>) {
        if (waiters.isEmpty()) return
        discordRefreshWaitersMutex.withLock {
            waiters.forEach { waiter ->
                if (!waiter.isCompleted && !waiter.isCancelled) {
                    pendingDiscordRefreshWaiters += waiter
                }
            }
        }
    }

    private fun completeDiscordRefreshWaiters(
        waiters: List<CompletableDeferred<Boolean>>,
        result: Boolean,
    ) {
        waiters.forEach { waiter ->
            if (!waiter.isCompleted && !waiter.isCancelled) {
                waiter.complete(result)
            }
        }
    }

    suspend fun refreshDiscordNow(): Boolean {
        val waiter = CompletableDeferred<Boolean>()
        addPendingDiscordRefreshWaiter(waiter)
        requestDiscordSync(
            reason = "manual_refresh",
            force = true,
        )
        return try {
            withTimeout(15_000L) { waiter.await() }
        } catch (error: CancellationException) {
            false
        } catch (_: Exception) {
            false
        }
    }

    private suspend fun syncDiscordStateInternal(request: DiscordSyncRequest) {
        val refreshWaiters = takePendingDiscordRefreshWaiters()
        try {
            ensureDiscordSyncFresh(request.epoch)

            val enabled = dataStore.get(EnableDiscordRPCKey, true)
            val token = dataStore.get(DiscordTokenKey, "")
            val hasToken = token.isNotBlank()
            val showWhenPaused = dataStore.get(DiscordShowWhenPausedKey, false)
            val (song, isPlaying, playWhenReady, playbackState) =
                withContext(Dispatchers.Main.immediate) {
                    Quadruple(
                        currentPresenceSong(),
                        player.isPlaying,
                        player.playWhenReady,
                        player.playbackState,
                    )
                }

            if (playWhenReady && pausedPresenceGate != PausedPresenceGate.FollowPreference) {
                pausedPresenceGate = PausedPresenceGate.FollowPreference
                Timber.tag(DISCORD_SYNC_TAG).d(
                    "sync epoch=%d reason=%s reset paused gate because playback intent resumed",
                    request.epoch,
                    request.reason,
                )
            }

            val inputs =
                DiscordPresenceInputs(
                    enabled = enabled,
                    hasToken = hasToken,
                    song = song,
                    isPlaying = isPlaying,
                    showWhenPaused = showWhenPaused,
                    pausedPresenceGate = pausedPresenceGate,
                    serviceStopping = discordServiceStopping,
                    playWhenReady = playWhenReady,
                    playbackState = playbackState,
                )
            val holdContext =
                DiscordHoldContext(
                    nowMs = System.currentTimeMillis(),
                    activeHoldState = activeDiscordHoldState,
                    lastAppliedVisiblePresence = lastAppliedVisiblePresence,
                    holdTimeoutMs = DISCORD_HOLD_TIMEOUT_MS,
                )
            val semanticState = derivePlaybackSemanticState(inputs)
            val rawDecision = deriveRawDiscordPresenceDecision(inputs, semanticState)
            val resolution = resolveDiscordPresenceDecision(rawDecision, holdContext)

            val decision = resolution.decision
            ensureDiscordSyncFresh(request.epoch)

            val effectiveForce = request.force || refreshWaiters.isNotEmpty()
            if (!effectiveForce && decision == lastDiscordPresenceDecision) {
                Timber.tag(DISCORD_SYNC_TAG).v(
                    "sync epoch=%d reason=%s unchanged decision=%s",
                    request.epoch,
                    request.reason,
                    decision,
                )
                completeDiscordRefreshWaiters(refreshWaiters, true)
                return
            }

            Timber.tag(DISCORD_SYNC_TAG).d(
                "sync epoch=%d reason=%s force=%s effectiveForce=%s songId=%s playWhenReady=%s playbackState=%d isPlaying=%s semantic=%s raw=%s decision=%s holdState=%s lastAppliedVisible=%s refreshWaiters=%d",
                request.epoch,
                request.reason,
                request.force,
                effectiveForce,
                song?.song?.id,
                playWhenReady,
                playbackState,
                isPlaying,
                semanticState,
                rawDecision,
                decision,
                resolution.nextHoldState,
                lastAppliedVisiblePresence,
                refreshWaiters.size,
            )

            val applied =
                applyDiscordPresenceDecision(
                    request = request,
                    resolution = resolution,
                    token = token,
                    song = song,
                )

            if (applied) {
                lastDiscordPresenceDecision = decision
            }
            if (decision is DiscordPresenceDecision.Hold) {
                requeueDiscordRefreshWaiters(refreshWaiters)
                Timber.tag(DISCORD_SYNC_TAG).d(
                    "refresh waiters requeued because decision is Hold count=%d",
                    refreshWaiters.size,
                )
            } else {
                completeDiscordRefreshWaiters(refreshWaiters, applied)
            }
        } catch (_: StaleDiscordSyncException) {
            requeueDiscordRefreshWaiters(refreshWaiters)
            Timber.tag(DISCORD_SYNC_TAG).d(
                "stale sync aborted epoch=%d reason=%s and refresh waiters requeued=%d",
                request.epoch,
                request.reason,
                refreshWaiters.size,
            )
        } catch (error: CancellationException) {
            completeDiscordRefreshWaiters(refreshWaiters, false)
            throw error
        } catch (error: Exception) {
            Timber.tag(DISCORD_SYNC_TAG).e(error, "syncDiscordStateInternal failed epoch=%d reason=%s", request.epoch, request.reason)
            completeDiscordRefreshWaiters(refreshWaiters, false)
            throw error
        }
    }

    private suspend fun applyDiscordPresenceDecision(
        request: DiscordSyncRequest,
        resolution: DiscordPresenceResolution,
        token: String,
        song: Song?,
    ): Boolean {
        ensureDiscordSyncFresh(request.epoch)

        val decision = resolution.decision
        Timber.tag(DISCORD_SYNC_TAG).d(
            "apply decision epoch=%d decision=%s tokenPresent=%s songId=%s",
            request.epoch,
            decision,
            token.isNotBlank() || !lastPresenceToken.isNullOrBlank(),
            song?.song?.id,
        )
        return when (decision) {
            is DiscordPresenceDecision.Hidden -> {
                clearDiscordHoldState()
                when (decision.reason) {
                    HiddenReason.NoSong,
                    HiddenReason.PausedByPreference,
                    HiddenReason.PausedByNotificationDismiss,
                    HiddenReason.NoStablePlaybackYet,
                    HiddenReason.PlaybackStalled,
                    -> {
                        ensureDiscordSyncFresh(request.epoch)
                        val cleared =
                            DiscordPresenceManager.clearNow(
                                context = this@MusicService,
                                token = token.takeIf { it.isNotBlank() } ?: lastPresenceToken,
                            )
                        if (!cleared) {
                            Timber.tag(DISCORD_SYNC_TAG).d(
                                "clear skipped or failed for hidden reason=%s",
                                decision.reason,
                            )
                        }
                        cleared
                    }

                    HiddenReason.Disabled -> {
                        ensureDiscordSyncFresh(request.epoch)
                        DiscordPresenceManager.stop(clearActivity = false)
                        lastPresenceToken = null
                        true
                    }

                    HiddenReason.ServiceStopping -> {
                        val clearToken = token.takeIf { it.isNotBlank() } ?: lastPresenceToken
                        ensureDiscordSyncFresh(request.epoch)
                        val cleared =
                            DiscordPresenceManager.clearNow(
                                context = this@MusicService,
                                token = clearToken,
                            )
                        if (!cleared) {
                            Timber.tag(DISCORD_SYNC_TAG).d(
                                "terminal clear skipped or failed for hidden reason=%s",
                                decision.reason,
                            )
                        }
                        ensureDiscordSyncFresh(request.epoch)
                        DiscordPresenceManager.stop()
                        lastPresenceToken = null
                        true
                    }

                    HiddenReason.NoToken -> {
                        val clearToken = token.takeIf { it.isNotBlank() } ?: lastPresenceToken
                        ensureDiscordSyncFresh(request.epoch)
                        if (clearToken.isNullOrBlank()) {
                            Timber.tag(DISCORD_SYNC_TAG).v(
                                "no token available for terminal clear; stopping manager only",
                            )
                        } else {
                            val cleared =
                                DiscordPresenceManager.clearNow(
                                    context = this@MusicService,
                                    token = clearToken,
                                )
                            if (!cleared) {
                                Timber.tag(DISCORD_SYNC_TAG).d(
                                    "terminal clear skipped or failed for hidden reason=%s",
                                    decision.reason,
                                )
                            }
                        }
                        ensureDiscordSyncFresh(request.epoch)
                        DiscordPresenceManager.stop()
                        lastPresenceToken = null
                        true
                    }
                }
            }

            is DiscordPresenceDecision.Visible -> {
                clearDiscordHoldState()
                ensureDiscordSyncFresh(request.epoch)
                val snapshot = buildDiscordPresenceSnapshot(song, decision.isPaused) ?: return false
                ensureDiscordSyncFresh(request.epoch)
                val updated =
                    DiscordPresenceManager.updateNow(
                        context = this@MusicService,
                        token = token,
                        song = snapshot.song,
                        positionMs = snapshot.positionMs,
                        isPaused = snapshot.isPaused,
                        isMusicVideo = currentMediaMetadata.value?.isMusicVideo ?: false,
                    )
                if (!updated) {
                    Timber.tag(DISCORD_SYNC_TAG).d(
                        "visible update failed songId=%s paused=%s",
                        decision.songId,
                        decision.isPaused,
                    )
                    false
                } else {
                    if (token.isNotBlank()) {
                        lastPresenceToken = token
                    }
                    markLastAppliedVisiblePresence(decision)
                    true
                }
            }

            is DiscordPresenceDecision.Hold -> {
                updateActiveDiscordHoldState(resolution.nextHoldState)
                true
            }
        }
    }

    private suspend fun buildDiscordPresenceSnapshot(
        song: Song?,
        isPaused: Boolean,
    ): DiscordPresenceSnapshot? {
        val resolvedSong = song ?: return null
        val positionMs = withContext(Dispatchers.Main.immediate) { player.currentPosition }
        return DiscordPresenceSnapshot(
            song = resolvedSong,
            positionMs = positionMs,
            isPaused = isPaused,
        )
    }

    private fun cancelRestoredQueueHydration() {
        restoredQueueHydrationGeneration.incrementAndGet()
        restoredQueueBackfillJob?.cancel()
        restoredQueueBackfillJob = null
        isHydratingRestoredQueue = false
    }

    private suspend fun Queue.Status.filterPlaybackContent(
        hideExplicit: Boolean,
        hideVideo: Boolean,
    ): Queue.Status =
        filterExplicit(hideExplicit)
            .filterVideo(hideVideo)
            .filterBlockedArtists(loadBlockedArtistIds())

    private suspend fun List<MediaItem>.filterPlaybackContent(
        hideExplicit: Boolean,
        hideVideo: Boolean,
    ): List<MediaItem> =
        filterExplicit(hideExplicit)
            .filterVideo(hideVideo)
            .filterBlockedArtists(loadBlockedArtistIds())
            .withoutNeverRecommended()

    /** Pages loaded to extend a queue (radio, autoplay, infinite queue) never bring back hidden songs. */
    private fun List<MediaItem>.withoutNeverRecommended(): List<MediaItem> {
        val hidden = neverRecommendIds()
        return if (hidden.isEmpty()) this else filterNot { it.mediaId in hidden }
    }

    private fun isRecommendationQueue(queue: Queue): Boolean =
        (queue is YouTubeQueue && queue.followAutomixPreview) ||
            queue is YouTubeAlbumRadio ||
            queue is LocalMixQueue ||
            queue is LocalAlbumRadio

    /** Drops newly hidden songs from what is already queued as recommendations (never the current song). */
    private fun removeNeverRecommendedItems(hidden: Set<String>) {
        if (hidden.isEmpty() || player.mediaItemCount == 0) return
        val currentId = player.currentMediaItem?.mediaId
        val radio = isRecommendationQueue(currentQueue)
        val autoAdded = synchronized(autoAddedMediaIds) { autoAddedMediaIds.toSet() }
        removeQueueItems { item ->
            item.mediaId in hidden &&
                item.mediaId != currentId &&
                (radio || item.mediaId in autoAdded)
        }
    }

    private suspend fun loadBlockedArtistIds(): Set<String> =
        withContext(Dispatchers.IO) {
            database.getBlockedArtistIds().toSet()
        }

    private fun removeBlockedArtistItems(updatedBlockedArtistIds: Set<String>) {
        if (updatedBlockedArtistIds.isEmpty() || player.mediaItemCount == 0) return

        removeQueueItems { item -> item.hasBlockedArtist(updatedBlockedArtistIds) }
    }

    private fun removeMusicVideoItems() {
        removeQueueItems { item -> item.metadata?.isMusicVideo == true }
    }

    private inline fun removeQueueItems(shouldRemove: (MediaItem) -> Boolean) {
        if (player.mediaItemCount == 0) return

        var blockedRangeEnd = C.INDEX_UNSET
        for (index in player.mediaItemCount - 1 downTo 0) {
            val item = player.getMediaItemAt(index)
            if (shouldRemove(item)) {
                autoAddedMediaIds.remove(item.mediaId)
                if (blockedRangeEnd == C.INDEX_UNSET) {
                    blockedRangeEnd = index + 1
                }
            } else if (blockedRangeEnd != C.INDEX_UNSET) {
                player.removeMediaItems(index + 1, blockedRangeEnd)
                blockedRangeEnd = C.INDEX_UNSET
            }
        }
        if (blockedRangeEnd != C.INDEX_UNSET) {
            player.removeMediaItems(0, blockedRangeEnd)
        }
        if (player.mediaItemCount == 0) {
            cancelInfiniteQueueBootstrap()
            currentQueue = EmptyQueue
            queueTitle = null
        }
    }

    private suspend fun restorePersistentQueue(persistedQueue: PersistQueue) {
        cancelRestoredQueueHydration()
        val hydrationGeneration = restoredQueueHydrationGeneration.incrementAndGet()
        isHydratingRestoredQueue = true

        val itemQueue = persistedQueue.toQueue()
        val continuationQueue = persistedQueue.toContinuationQueue()
        val hideExplicit = dataStore.get(HideExplicitKey, false)
        val hideVideo = dataStore.get(HideVideoKey, false)
        val initialStatus =
            itemQueue
                .getInitialStatus()
                .filterPlaybackContent(hideExplicit, hideVideo)

        withContext(Dispatchers.Main) {
            currentQueue = continuationQueue
            queueTitle = initialStatus.title

            val items = initialStatus.items
            if (items.isEmpty()) {
                if (hydrationGeneration == restoredQueueHydrationGeneration.get()) {
                    isHydratingRestoredQueue = false
                }
                return@withContext
            }

            val fullIndex = initialStatus.mediaItemIndex.coerceIn(0, items.lastIndex)
            val windowStart = (fullIndex - 20).coerceAtLeast(0)
            val windowEnd = (fullIndex + 50).coerceAtMost(items.size)

            val initialChunk = items.subList(windowStart, windowEnd)
            val relativeIndex = (fullIndex - windowStart).coerceIn(0, initialChunk.lastIndex)

            player.setMediaItems(
                initialChunk,
                relativeIndex,
                initialStatus.position,
            )
            player.prepare()
            player.playWhenReady = false
            currentMediaMetadata.value = player.currentMetadata
            updateNotification()

            if (items.size > initialChunk.size) {
                restoredQueueBackfillJob =
                    scope.launch(SilentHandler) {
                        try {
                            delay(2000)
                            if (!isActive || player.mediaItemCount == 0) return@launch
                            if (windowStart > 0) {
                                player.addMediaItems(0, items.subList(0, windowStart))
                            }
                            if (windowEnd < items.size) {
                                player.addMediaItems(items.subList(windowEnd, items.size))
                            }
                        } finally {
                            if (hydrationGeneration == restoredQueueHydrationGeneration.get()) {
                                isHydratingRestoredQueue = false
                                restoredQueueBackfillJob = null
                                if (isActive && dataStore.get(PersistentQueueKey, true) && player.mediaItemCount > 0) {
                                    saveQueueToDisk()
                                }
                            }
                        }
                    }
            } else {
                if (hydrationGeneration == restoredQueueHydrationGeneration.get()) {
                    isHydratingRestoredQueue = false
                }
            }
        }
    }

    private suspend fun restorePersistentPlayerState(
        playerState: PersistPlayerState,
        restoredQueue: Boolean,
    ) {
        withContext(Dispatchers.Main) {
            player.repeatMode = playerState.repeatMode
            player.shuffleModeEnabled = playerState.shuffleModeEnabled
            playerVolume.value = playerState.volume.coerceIn(0f, 1f)

            if (player.mediaItemCount > 0) {
                val index =
                    when {
                        restoredQueue -> {
                            player.currentMediaItemIndex.coerceIn(0, player.mediaItemCount - 1)
                        }

                        playerState.currentMediaItemIndex in 0 until player.mediaItemCount -> {
                            playerState.currentMediaItemIndex
                        }

                        else -> {
                            player.currentMediaItemIndex.coerceIn(0, player.mediaItemCount - 1)
                        }
                    }
                player.seekTo(index, playerState.currentPosition.coerceAtLeast(0L))
            }

            player.playWhenReady = false
            abandonAudioFocus()

            currentMediaMetadata.value = player.currentMetadata.takeIf { player.mediaItemCount > 0 }
            updateNotification()
        }
    }

    /**
     * Lifts the "service is stopping" Discord gate when the service turns out to still be in
     * use. Called from the paths that prove it: a new start command, a client binding, and a
     * new media item / play request. Cheap no-op while the flag is already clear.
     */
    private fun clearDiscordServiceStoppingIfRevived(reason: String) {
        if (!discordServiceStopping) return
        discordServiceStopping = false
        Timber.tag(DISCORD_SYNC_TAG).i("service revived (%s); lifting stopping gate", reason)
        // With nothing loaded there is nothing to publish yet; the first playback event syncs.
        if (::player.isInitialized && player.currentMediaItem != null) {
            requestDiscordSync(
                reason = "service_revived:$reason",
                force = true,
            )
        }
    }

    private fun ensurePresenceManager() {
        scope.launch {
            if (!dataStore.get(EnableDiscordRPCKey, true)) {
                discordKeepAliveJob?.cancel()
                discordKeepAliveJob = null
                if (DiscordPresenceManager.isRunning()) {
                    Timber.tag("MusicService").d("Discord RPC disabled → stopping presence manager")
                    try {
                        DiscordPresenceManager.stop()
                    } catch (_: Exception) {
                    }
                    lastPresenceToken = null
                }
                return@launch
            }

            val key: String = dataStore.get(DiscordTokenKey, "")
            if (key.isNullOrBlank()) {
                discordKeepAliveJob?.cancel()
                discordKeepAliveJob = null
                if (DiscordPresenceManager.isRunning()) {
                    Timber.tag("MusicService").d("No Discord OAuth session -> stopping presence manager")
                    try {
                        DiscordPresenceManager.stop()
                    } catch (_: Exception) {
                    }
                    lastPresenceToken = null
                }
                return@launch
            }

            startDiscordKeepAlive()

            if (DiscordPresenceManager.isRunning() && lastPresenceToken == key) {
                return@launch
            }

            try {
                if (DiscordPresenceManager.isRunning() && lastPresenceToken != key) {
                    DiscordPresenceManager.stop()
                }
                DiscordPresenceManager.start(
                    context = this@MusicService,
                    token = key,
                )
                DiscordPresenceManager.setOnTransportInvalidated { reason ->
                    Timber.tag(DISCORD_SYNC_TAG).w(
                        "transport invalidated reason=%s; requesting forced sync",
                        reason,
                    )
                    ensurePresenceManager()
                    requestDiscordSync(
                        reason = "transport_invalidated:$reason",
                        force = true,
                    )
                }
                Timber.tag("MusicService").d("Presence manager started")
                lastPresenceToken = key
                requestDiscordSync(
                    reason = "presence_manager_started",
                    force = true,
                )
            } catch (ex: Exception) {
                Timber.tag("MusicService").e(ex, "Failed to start presence manager")
            }
        }
    }

    private fun startDiscordKeepAlive() {
        if (discordKeepAliveJob?.isActive == true) return
        discordKeepAliveJob =
            scope.launch(SilentHandler) {
                while (isActive) {
                    delay(DISCORD_KEEP_ALIVE_MS)
                    if (discordServiceStopping) return@launch
                    if (!dataStore.get(EnableDiscordRPCKey, true)) return@launch
                    if (dataStore.get(DiscordTokenKey, "").isBlank()) return@launch
                    if (!::player.isInitialized || player.currentMediaItem == null) continue
                    if (!DiscordPresenceManager.isRunning()) {
                        Timber.tag(DISCORD_SYNC_TAG).w("keep-alive found manager stopped; restarting")
                        ensurePresenceManager()
                    }
                    requestDiscordSync(
                        reason = "discord_keep_alive",
                        force = true,
                    )
                }
            }
    }

    private fun setupAudioFocusRequest() {
        audioFocusRequest =
            AudioFocusRequest
                .Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    android.media.AudioAttributes
                        .Builder()
                        .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                ).setOnAudioFocusChangeListener { focusChange ->
                    handleAudioFocusChange(focusChange)
                }.setAcceptsDelayedFocusGain(true)
                .build()
    }

    private fun onAudioOutputDeviceChanged() {
        if (!::player.isInitialized) return
        audioOutputResolver.refresh()
        val outputSignature = currentAudioOutputDeviceSignature()
        if (outputSignature == lastAudioOutputDeviceSignature) return
        lastAudioOutputDeviceSignature = outputSignature
        cancelCrossfade(resetVolume = true, resetPauseAtEnd = true)
        player.setAudioAttributes(playbackAudioAttributes(), false)
        audioRouteRecoveryJob?.cancel()
        audioRouteRecoveryJob =
            scope.launch {
                delay(AUDIO_ROUTE_CHANGE_DEBOUNCE_MS)
                recoverAudioRouteAfterDeviceChange()
            }
    }

    private suspend fun recoverAudioRouteAfterDeviceChange() {
        if (!::player.isInitialized) return

        rebindAudioEffectsAfterRouteChange()

        if (!shouldRebuildPlaybackForAudioRouteChange()) return

        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastAudioRouteRecoveryRealtimeMs < AUDIO_ROUTE_RECOVERY_MIN_INTERVAL_MS) return
        lastAudioRouteRecoveryRealtimeMs = now

        val mediaItemIndex = player.currentMediaItemIndex.takeIf { it != C.INDEX_UNSET } ?: return
        val playbackPosition = player.currentPosition.coerceAtLeast(0L)
        val shouldResumePlayback = player.playWhenReady

        Timber.tag("MusicService").i(
            "Recovering audio route after output change at index=$mediaItemIndex position=$playbackPosition resume=$shouldResumePlayback",
        )

        if (shouldResumePlayback && !requestAudioFocus()) {
            wasPlayingBeforeAudioFocusLoss = true
            player.playWhenReady = false
            return
        }

        player.playWhenReady = false
        player.prepare()
        player.seekTo(mediaItemIndex, playbackPosition)
        delay(AUDIO_ROUTE_RECOVERY_RESUME_DELAY_MS)

        if (
            shouldResumePlayback &&
            player.currentMediaItem != null &&
            player.playbackState != Player.STATE_ENDED &&
            requestAudioFocus()
        ) {
            player.playWhenReady = true
        }
    }

    private suspend fun rebindAudioEffectsAfterRouteChange() {
        if (!isAudioEffectSessionOpened) return
        closeAudioEffectSession()
        if (!player.playWhenReady) return
        delay(AUDIO_EFFECT_ROUTE_REBIND_DELAY_MS)
        openAudioEffectSession()
    }

    private fun shouldRebuildPlaybackForAudioRouteChange(): Boolean {
        if (player.currentMediaItem == null) return false
        if (player.playbackState == Player.STATE_IDLE || player.playbackState == Player.STATE_ENDED) return false
        return player.playWhenReady || player.playbackState == Player.STATE_BUFFERING
    }

    private fun currentAudioOutputDeviceSignature(): String =
        runCatching {
            audioManager
                .getDevices(AudioManager.GET_DEVICES_OUTPUTS)
                .asSequence()
                .filter { it.isSink }
                .sortedWith(
                    compareBy<AudioDeviceInfo>(
                        { it.type },
                        { it.id },
                        { it.productName?.toString().orEmpty() },
                    ),
                ).joinToString(separator = "|") { device ->
                    "${device.type}:${device.id}:${device.productName?.toString().orEmpty()}"
                }
        }.getOrDefault("")

    private fun playbackAudioAttributes(): AudioAttributes =
        AudioAttributes
            .Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .setAllowedCapturePolicy(C.ALLOW_CAPTURE_BY_ALL)
            .build()

    private fun calculateEffectivePlayerVolume(
        playerVolume: Float,
        normalizeFactor: Float,
        audioFocusVolumeFactor: Float,
        fadeFactor: Float = transportFadeController.factor,
    ): Float {
        val safePlayerVolume = playerVolume.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 1f
        val safeNormalizeFactor =
            normalizeFactor.takeIf { it.isFinite() }?.coerceIn(MIN_AUDIO_NORMALIZATION_FACTOR, MAX_AUDIO_NORMALIZATION_FACTOR) ?: 1f
        val safeAudioFocusVolumeFactor =
            audioFocusVolumeFactor.takeIf { it.isFinite() }?.coerceIn(MIN_AUDIO_FOCUS_VOLUME_FACTOR, 1f) ?: 1f
        val safeFadeFactor = fadeFactor.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 1f
        return (safePlayerVolume * safeNormalizeFactor * safeAudioFocusVolumeFactor * safeFadeFactor)
            .coerceIn(0f, maxSafeGainFactor)
    }

    private fun currentEffectivePlayerVolume(): Float =
        calculateEffectivePlayerVolume(playerVolume.value, normalizeFactor.value, audioFocusVolumeFactor.value)

    private fun currentEffectivePlayerVolumeForMediaId(mediaId: String): Float {
        val targetNormalizeFactor =
            if (audioNormalizationEnabled) {
                audioNormalizationFactorCache[mediaId]
                    ?: if (currentMediaMetadata.value?.id == mediaId) normalizeFactor.value else 1f
            } else {
                1f
            }
        return calculateEffectivePlayerVolume(playerVolume.value, targetNormalizeFactor, audioFocusVolumeFactor.value)
    }

    private fun setPlayerLinearGain(
        targetPlayer: ExoPlayer,
        gainProcessor: PlaybackGainAndSyncAudioProcessor?,
        linearGain: Float,
    ) {
        val split = splitPlayerAndPostGain(linearGain, maxSafeGainFactor)
        gainProcessor?.postVolumeGain = split.postVolumeGain
        targetPlayer.volume = split.playerVolume
        if (::localPlayer.isInitialized && targetPlayer === localPlayer) {
            appliedPrimaryLinearGain = split.playerVolume * split.postVolumeGain
        }
    }

    private fun setActivePlayerLinearGain(linearGain: Float) {
        if (!::player.isInitialized) return
        if (::localPlayer.isInitialized && player === localPlayer) {
            setPlayerLinearGain(localPlayer, primaryGainAndSyncProcessor, linearGain)
        } else {
            primaryGainAndSyncProcessor.postVolumeGain = 1f
            val clamped = linearGain.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
            player.volume = clamped
            appliedPrimaryLinearGain = clamped
        }
    }

    private fun updateEffectiveVolume(finalVolume: Float) {
        if (!::player.isInitialized || !shouldRampEffectiveVolume(finalVolume)) {
            applyEffectiveVolumeImmediately(finalVolume)
            return
        }

        val startVolume = appliedPrimaryLinearGain.takeIf { it.isFinite() }?.coerceIn(0f, maxSafeGainFactor) ?: finalVolume
        val targetVolume = finalVolume.coerceIn(0f, maxSafeGainFactor)
        if (abs(targetVolume - startVolume) <= EFFECTIVE_VOLUME_RAMP_MIN_DELTA) {
            applyEffectiveVolumeImmediately(targetVolume)
            return
        }

        effectiveVolumeRampJob?.cancel()
        effectiveVolumeRampJob =
            scope.launch {
                val durationMs =
                    if (targetVolume > startVolume) {
                        EFFECTIVE_VOLUME_RAMP_UP_MS
                    } else {
                        EFFECTIVE_VOLUME_RAMP_DOWN_MS
                    }
                val startedAtMs = android.os.SystemClock.elapsedRealtime()
                while (isActive) {
                    val elapsedMs = android.os.SystemClock.elapsedRealtime() - startedAtMs
                    val progress = (elapsedMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                    val easedProgress = progress * progress * (3f - (2f * progress))
                    val interpolatedVolume = startVolume + ((targetVolume - startVolume) * easedProgress)
                    applyEffectiveVolume(interpolatedVolume)
                    if (progress >= 1f) break
                    delay(EFFECTIVE_VOLUME_RAMP_FRAME_MS)
                }
                applyEffectiveVolume(targetVolume)
                effectiveVolumeRampJob = null
            }
    }

    private fun shouldRampEffectiveVolume(finalVolume: Float): Boolean {
        if (isCrossfading || crossfadeHandoffInProgress) return false
        if (!shouldKeepPlaybackAudible()) return false
        if (!finalVolume.isFinite()) return false
        if (player.volume <= STUCK_MUTED_VOLUME_EPSILON) return false
        return true
    }

    private fun applyEffectiveVolumeImmediately(finalVolume: Float = currentEffectivePlayerVolume()) {
        effectiveVolumeRampJob?.cancel()
        effectiveVolumeRampJob = null
        applyEffectiveVolume(finalVolume)
    }

    private fun applyEffectiveVolume(finalVolume: Float = currentEffectivePlayerVolume()) {
        crossfadeBaseVolume = finalVolume
        val incomingPlayer = secondaryCrossfadePlayer
        if (crossfadeHandoffInProgress && incomingPlayer != null) {
            val handoffBaseVolume =
                secondaryCrossfadeTarget?.let { currentEffectivePlayerVolumeForMediaId(it.mediaId) }
                    ?: finalVolume
            crossfadeIncomingBaseVolume = handoffBaseVolume
            applyCrossfadeHandoffVolumes(
                progress = crossfadeHandoffProgress,
                handoffBaseVolume = handoffBaseVolume,
                outgoingSecondaryPlayer = incomingPlayer,
                incomingPrimaryPlayer = localPlayer,
            )
            return
        }
        if (isCrossfading && incomingPlayer != null) {
            val outgoingBaseVolume =
                player.currentMediaItem
                    ?.mediaId
                    ?.let(::currentEffectivePlayerVolumeForMediaId)
                    ?: finalVolume
            val incomingBaseVolume =
                secondaryCrossfadeTarget?.let { currentEffectivePlayerVolumeForMediaId(it.mediaId) }
                    ?: finalVolume
            crossfadeBaseVolume = outgoingBaseVolume
            crossfadeIncomingBaseVolume = incomingBaseVolume
            applyCrossfadeVolumes(crossfadeProgress, outgoingBaseVolume, incomingBaseVolume, localPlayer, incomingPlayer)
            return
        }
        setActivePlayerLinearGain(finalVolume)
        if (incomingPlayer != null) {
            setPlayerLinearGain(incomingPlayer, secondaryGainAndSyncProcessor, 0f)
        }
    }

    private fun ensureAudiblePlaybackVolume(reason: String) {
        if (!::player.isInitialized) return
        if (isCrossfading || crossfadeHandoffInProgress) return
        if (!shouldKeepPlaybackAudible()) return
        if (playerVolume.value <= 0f) return

        val expectedVolume = currentEffectivePlayerVolume()
        if (expectedVolume <= MIN_AUDIBLE_EFFECTIVE_VOLUME) return
        if (player.volume > STUCK_MUTED_VOLUME_EPSILON) return

        Timber.tag(TAG).w(
            "Restoring muted primary player volume during active playback: reason=%s expected=%s actual=%s",
            reason,
            expectedVolume,
            player.volume,
        )
        applyEffectiveVolumeImmediately(expectedVolume)
    }

    private fun updateAudiblePlaybackRecovery() {
        if (!::player.isInitialized || !shouldKeepPlaybackAudible()) {
            audiblePlaybackRecoveryJob?.cancel()
            audiblePlaybackRecoveryJob = null
            return
        }

        if (audiblePlaybackRecoveryJob?.isActive == true) return
        audiblePlaybackRecoveryJob =
            scope.launch {
                while (isActive && shouldKeepPlaybackAudible()) {
                    ensureAudiblePlaybackVolume("watchdog")
                    refreshAgingPlaybackUrlIfNeeded()
                    detectBufferingStall()
                    delay(AUDIBLE_PLAYBACK_VOLUME_CHECK_MS)
                }
                audiblePlaybackRecoveryJob = null
            }
    }

    /**
     * Recover from a stream that resolved successfully but never starts.
     *
     * This is the failure mode with no error in it. The URL is minted, the player enters
     * STATE_BUFFERING, and then nothing arrives, so none of the handlers that key off a
     * PlaybackException ever run and the track sits there indefinitely. It is what a
     * throttled stream looks like: the bytes do come, just far too slowly to ever fill
     * the buffer.
     *
     * The retry is deliberately different from the HTTP-failure retry. That one re-walks
     * the same InnerTube clients; this one asks for the NewPipe resolver, which returns
     * descrambled, unthrottled URLs and is already trusted on the download path. One
     * attempt is allowed per continuous stall: if the alternate URL also stalls, playback
     * is stopped or skipped instead of leaving the item buffering indefinitely.
     */
    private fun detectBufferingStall() {
        if (!::player.isInitialized) return
        if (player.playbackState != Player.STATE_BUFFERING || !player.playWhenReady) {
            bufferingSinceMs = 0L
            return
        }
        // A crossfade handoff legitimately reports BUFFERING on the primary player.
        if (isCrossfading || crossfadeHandoffInProgress) {
            bufferingSinceMs = 0L
            return
        }

        val mediaId = player.currentMediaItem?.mediaId?.trim().orEmpty()
        if (mediaId.isEmpty() || mediaId.isLocalMediaId()) {
            bufferingSinceMs = 0L
            return
        }

        val hasRetried = bufferingStallRecoveryTracker.hasAttemptedRecovery(mediaId)
        val timeoutMs = if (hasRetried) STALL_RECOVERY_RETRY_TIMEOUT_MS else STALL_RECOVERY_TIMEOUT_MS
        val now = SystemClock.elapsedRealtime()
        if (bufferingSinceMs == 0L) {
            bufferingSinceMs = now
            return
        }
        if (now - bufferingSinceMs < timeoutMs) return

        bufferingSinceMs = 0L
        val recoverySnapshot = capturePlaybackRecoverySnapshot()

        if (hasRetried) {
            Timber.tag(TAG).e(
                "Stream for %s is still buffering after the unthrottled retry (%dms); stopping recovery",
                mediaId,
                timeoutMs,
            )

            if (!isNetworkCurrentlyConnected()) {
                waitOnNetworkError()
                stopPlaybackAtSnapshot(
                    recoverySnapshot,
                    resumeWhenReady = recoverySnapshot?.playWhenReady == true,
                )
            } else if (dataStore.get(AutoSkipNextOnErrorKey, false)) {
                player.playWhenReady = false
                player.stop()
                skipOnError()
            } else {
                stopPlaybackAtSnapshot(recoverySnapshot, resumeWhenReady = false)
            }
            return
        }

        if (!bufferingStallRecoveryTracker.registerRecoveryAttempt(mediaId)) return

        Timber.tag(TAG).w(
            "Stream for %s has been buffering for over %dms with no error; retrying with unthrottled URLs",
            mediaId,
            timeoutMs,
        )

        playbackUrlCache.remove(mediaId)
        YTPlayerUtils.invalidateCachedStreamUrls(mediaId)
        YTPlayerUtils.requestUnthrottledResolution(mediaId)

        if (preparePlaybackFromSnapshot(recoverySnapshot, forceReload = true)) return

        if (player.currentMediaItem?.mediaId == mediaId) {
            if (dataStore.get(AutoSkipNextOnErrorKey, false)) skipOnError() else stopOnError()
        }
    }

    private fun stopPlaybackAtSnapshot(
        snapshot: PlaybackRecoverySnapshot?,
        resumeWhenReady: Boolean,
    ) {
        if (snapshot != null && player.currentMediaItem?.mediaId != snapshot.mediaId) return

        // The recovery restarts the stream from scratch, so the gain is handed back
        // before the player is put back together.
        transportFadeController.restoreGain()
        player.playWhenReady = false
        player.stop()

        if (snapshot != null) {
            val targetIndex =
                (0 until player.mediaItemCount)
                    .firstOrNull { index -> player.getMediaItemAt(index).mediaId == snapshot.mediaId }
            if (targetIndex != null) {
                player.seekTo(targetIndex, snapshot.positionMs)
            }
        }

        if (resumeWhenReady && snapshot?.playWhenReady == true) {
            requestPlaybackStart()
        } else {
            player.playWhenReady = false
        }
    }

    /**
     * Opt-in 2004 prevention.
     *
     * A stream URL is only valid for a while, and the safety margin in
     * resolvePlaybackDataSpec only protects requests that *start* after it expires. A long
     * track can therefore sit on a URL that dies while it is still playing, and the next
     * range request - a seek, or simply a read past the buffered region - comes back 403.
     * That is the 2004 (ERROR_CODE_IO_BAD_HTTP_STATUS) that the retry path then has to
     * clean up, at the cost of a stall.
     *
     * This refreshes in the background once the remaining validity no longer covers the
     * remaining playback time. It does not extend any expiry and does not change which
     * URL is in use until it is replaced, so a failure here is a no-op.
     */
    private fun refreshAgingPlaybackUrlIfNeeded() {
        if (!::player.isInitialized) return
        if (isCrossfading || crossfadeHandoffInProgress) return
        if (isLowDataModeActive()) return
        val mediaId = player.currentMediaItem?.mediaId?.trim().orEmpty()
        if (mediaId.isEmpty() || mediaId.isLocalMediaId()) return
        if (mediaId in prefetchingMediaIds) return

        val duration = player.duration
        if (duration == C.TIME_UNSET || duration <= 0L) return
        val remainingPlaybackMs = (duration - player.currentPosition).coerceAtLeast(0L)
        val authFingerprint = YTPlayerUtils.currentStreamCacheFingerprint()
        val cached = playbackUrlCache[mediaId] ?: return

        if (cached.isValidFor(
                authFingerprint = authFingerprint,
                minimumRemainingMs = remainingPlaybackMs + REFRESH_URL_LEAD_MS,
            )
        ) {
            return
        }

        Timber.tag(TAG).d(
            "Refreshing aging stream URL for %s: %dms left on the URL, %dms left to play",
            mediaId,
            cached.expiresAtMs - System.currentTimeMillis(),
            remainingPlaybackMs,
        )
        prefetchMediaItemStream(mediaId)
    }

    private fun applyCrossfadeVolumes(
        progress: Float,
        outgoingBaseVolume: Float,
        incomingBaseVolume: Float,
        outgoingPlayer: ExoPlayer,
        incomingPlayer: ExoPlayer,
    ) {
        val mixGains = calculateCrossfadeMixGains(crossfadeCurve, progress)
        val outgoingProcessor =
            if (outgoingPlayer === localPlayer) primaryGainAndSyncProcessor else secondaryGainAndSyncProcessor
        val incomingProcessor =
            if (incomingPlayer === localPlayer) primaryGainAndSyncProcessor else secondaryGainAndSyncProcessor
        setPlayerLinearGain(
            outgoingPlayer,
            outgoingProcessor,
            outgoingBaseVolume * mixGains.outgoingGain,
        )
        setPlayerLinearGain(
            incomingPlayer,
            incomingProcessor,
            incomingBaseVolume * mixGains.incomingGain,
        )
    }

    private fun applyCrossfadeHandoffVolumes(
        progress: Float,
        handoffBaseVolume: Float,
        outgoingSecondaryPlayer: ExoPlayer,
        incomingPrimaryPlayer: ExoPlayer,
    ) {
        val handoffGains = calculateCorrelatedHandoffGains(progress)
        setPlayerLinearGain(
            outgoingSecondaryPlayer,
            secondaryGainAndSyncProcessor,
            handoffBaseVolume * handoffGains.outgoingGain,
        )
        setPlayerLinearGain(
            incomingPrimaryPlayer,
            primaryGainAndSyncProcessor,
            handoffBaseVolume * handoffGains.incomingGain,
        )
    }

    fun pauseFromSleepTimer() {
        sleepTimer.clear()
        crossfadeTriggerJob?.cancel()
        crossfadeTriggerJob = null
        cancelCrossfade(resetVolume = true, resetPauseAtEnd = true)
        releaseSecondaryCrossfadePlayer()
        requestPlaybackStop { localPlayer.playWhenReady = false }
    }

    private fun scheduleCrossfade() {
        if (!::player.isInitialized) return
        crossfadeTriggerJob?.cancel()
        crossfadeTriggerJob = null

        if (isCrossfading) return
        if (!player.playWhenReady || sleepTimer.pauseWhenSongEnd) {
            localPlayer.pauseAtEndOfMediaItems = false
            releaseSecondaryCrossfadePlayer()
            return
        }
        if (isCastingForCrossfade()) {
            localPlayer.pauseAtEndOfMediaItems = false
            releaseSecondaryCrossfadePlayer()
            return
        }

        val currentMediaId = player.currentMediaItem?.mediaId ?: return
        if (crossfadeSuppressedMediaId == currentMediaId) {
            localPlayer.pauseAtEndOfMediaItems = false
            releaseSecondaryCrossfadePlayer()
            return
        }
        if (crossfadeSuppressedMediaId != null) {
            crossfadeSuppressedMediaId = null
        }

        val target = resolveCrossfadeTarget()
        val duration = player.duration
        val effectiveDuration = effectiveCrossfadeDuration(duration)
        if (target == null || effectiveDuration == null) {
            localPlayer.pauseAtEndOfMediaItems = false
            releaseSecondaryCrossfadePlayer()
            return
        }

        val currentIndex = player.currentMediaItemIndex
        val triggerAt = duration - effectiveDuration - CROSSFADE_END_GUARD_MS

        crossfadeTriggerJob =
            scope.launch {
                var hasPreparedSecondaryPlayer = false
                while (isActive) {
                    if (!crossfadeEnabled || isCrossfading) return@launch
                    if (player.currentMediaItem?.mediaId != currentMediaId || player.currentMediaItemIndex != currentIndex) {
                        return@launch
                    }
                    if (player.playbackState == Player.STATE_IDLE || player.playbackState == Player.STATE_ENDED) {
                        return@launch
                    }
                    if (isCastingForCrossfade()) {
                        releaseSecondaryCrossfadePlayer()
                        return@launch
                    }

                    val remainingToTrigger = triggerAt - player.currentPosition
                    if (!hasPreparedSecondaryPlayer && remainingToTrigger <= CROSSFADE_PREPARE_AHEAD_MS) {
                        prepareSecondaryCrossfadePlayer(target)
                        hasPreparedSecondaryPlayer = true
                    }
                    if (remainingToTrigger <= 0L) {
                        val adjustedDuration =
                            (duration - player.currentPosition - CROSSFADE_END_GUARD_MS)
                                .coerceAtMost(effectiveDuration)
                        if (adjustedDuration >= MIN_CROSSFADE_DURATION_MS) {
                            startCrossfade(target, adjustedDuration)
                        }
                        return@launch
                    }

                    val sleepMs =
                        when {
                            remainingToTrigger > 5_000L -> 1_000L
                            remainingToTrigger > 1_000L -> 250L
                            else -> 50L
                        }.coerceAtMost(remainingToTrigger).coerceAtLeast(1L)
                    delay(sleepMs)
                }
            }
    }

    private fun resolveCrossfadeTarget(): CrossfadeTarget? {
        if (!crossfadeEnabled || crossfadeDurationMs <= 0L) return null
        if (player.mediaItemCount == 0 || player.currentTimeline.isEmpty) return null
        if (player.playbackState == Player.STATE_IDLE || player.playbackState == Player.STATE_ENDED) return null

        val currentIndex = player.currentMediaItemIndex
        if (currentIndex !in 0 until player.mediaItemCount) return null

        val repeatCurrent = player.repeatMode == REPEAT_MODE_ONE
        val targetIndex = if (repeatCurrent) currentIndex else player.nextMediaItemIndex
        if (targetIndex == C.INDEX_UNSET || targetIndex !in 0 until player.mediaItemCount) return null
        if (!repeatCurrent && targetIndex == currentIndex) return null

        val currentItem = player.getMediaItemAt(currentIndex)
        val targetItem = player.getMediaItemAt(targetIndex)
        if (!repeatCurrent && crossfadeGapless && isGaplessAlbumTransition(currentItem, targetItem)) return null

        return CrossfadeTarget(
            index = targetIndex,
            mediaId = targetItem.mediaId,
        )
    }

    private fun effectiveCrossfadeDuration(duration: Long): Long? {
        if (duration == C.TIME_UNSET || duration <= 0L) return null
        val maxDuration = duration - CROSSFADE_END_GUARD_MS
        if (maxDuration < MIN_CROSSFADE_DURATION_MS) return null
        return crossfadeDurationMs
            .coerceAtLeast(MIN_CROSSFADE_DURATION_MS)
            .coerceAtMost(maxDuration)
    }

    /**
     * Whether playback is currently routed to a Cast device. Crossfade renders the incoming
     * track on a local secondary player, so it must stay out of the way while casting.
     */
    private fun isCastingForCrossfade(): Boolean = isPlaybackCasted()

    /**
     * Whether the sound is leaving the phone for a Cast device.
     *
     * The gain of the local player has no say in what a speaker across the room plays,
     * so the local fades are skipped while casting.
     */
    private fun isPlaybackCasted(): Boolean {
        if (!::castPlaybackRepository.isInitialized) return false
        val screenState = castPlaybackRepository.screenState.value
        return screenState is CastScreenState.Success && screenState.uiState.isConnected
    }

    /**
     * Starts a crossfade to [targetIndex] for an explicit user skip (next/previous buttons,
     * widget actions, queue taps). Returns true when a fade actually started and the caller
     * must skip its normal instant seek.
     */
    fun manualSeekToIndexWithCrossfade(targetIndex: Int): Boolean {
        if (!crossfadeEnabled || !crossfadeManualSkip) return false
        if (!::player.isInitialized) return false
        if (isCrossfading || crossfadeHandoffInProgress) return false
        if (sleepTimer.pauseWhenSongEnd) return false
        if (isCastingForCrossfade()) return false
        if (targetIndex == C.INDEX_UNSET || targetIndex !in 0 until player.mediaItemCount) return false
        val currentIndex = player.currentMediaItemIndex
        if (currentIndex !in 0 until player.mediaItemCount || targetIndex == currentIndex) return false
        if (player.playbackState == Player.STATE_IDLE || player.playbackState == Player.STATE_ENDED) return false
        val duration = player.duration
        val fadeMs = effectiveCrossfadeDuration(duration) ?: return false
        if (duration != C.TIME_UNSET && duration - player.currentPosition < MIN_CROSSFADE_DURATION_MS) return false
        val currentItem = player.getMediaItemAt(currentIndex)
        val targetItem = player.getMediaItemAt(targetIndex)
        if (crossfadeGapless && isGaplessAlbumTransition(currentItem, targetItem)) return false
        val target = CrossfadeTarget(index = targetIndex, mediaId = targetItem.mediaId)
        prepareSecondaryCrossfadePlayer(target) ?: return false
        startCrossfade(target, fadeMs)
        return true
    }

    private fun isGaplessAlbumTransition(
        currentItem: MediaItem,
        targetItem: MediaItem,
    ): Boolean {
        val currentAlbum =
            currentItem.metadata
                ?.album
                ?.id
                ?.takeIf { it.isNotBlank() }
                ?: currentItem.metadata
                    ?.album
                    ?.title
                    ?.takeIf { it.isNotBlank() }
                ?: currentItem.mediaMetadata.albumTitle
                    ?.toString()
                    ?.takeIf { it.isNotBlank() }
        val targetAlbum =
            targetItem.metadata
                ?.album
                ?.id
                ?.takeIf { it.isNotBlank() }
                ?: targetItem.metadata
                    ?.album
                    ?.title
                    ?.takeIf { it.isNotBlank() }
                ?: targetItem.mediaMetadata.albumTitle
                    ?.toString()
                    ?.takeIf { it.isNotBlank() }
        return currentAlbum != null && currentAlbum == targetAlbum
    }

    private fun prepareSecondaryCrossfadePlayer(target: CrossfadeTarget): ExoPlayer? {
        val existingPlayer = secondaryCrossfadePlayer
        if (existingPlayer != null && secondaryCrossfadeTarget == target) {
            scope.launch { ensureAudioNormalizationFactorCached(target.mediaId) }
            return existingPlayer
        }

        releaseSecondaryCrossfadePlayer()

        val targetItem =
            runCatching { player.getMediaItemAt(target.index) }
                .getOrNull()
                ?.takeIf { it.mediaId == target.mediaId }
                ?: return null

        scope.launch { ensureAudioNormalizationFactorCached(target.mediaId) }
        prefetchMediaItemStream(target.mediaId)

        return runCatching {
            createSecondaryCrossfadePlayer().also { secondaryPlayer ->
                secondaryCrossfadePlayer = secondaryPlayer
                secondaryCrossfadeTarget = target
                secondaryPlayer.setMediaItem(targetItem)
                secondaryPlayer.playbackParameters = player.playbackParameters
                setPlayerLinearGain(secondaryPlayer, secondaryGainAndSyncProcessor, 0f)
                secondaryPlayer.prepare()
            }
        }.onFailure { error ->
            Timber.tag(TAG).w(error, "Failed to prepare crossfade player")
            releaseSecondaryCrossfadePlayer()
        }.getOrNull()
    }

    private fun createSecondaryCrossfadePlayer(): ExoPlayer {
        val gainAndSyncProcessor = PlaybackGainAndSyncAudioProcessor()
        secondaryGainAndSyncProcessor = gainAndSyncProcessor
        val reverbProcessor = ReverbAudioProcessor()
        reverbProcessor.updateSettings(currentReverbSettings)
        secondaryReverbProcessor = reverbProcessor
        val jamesDspProcessor = JamesDspAudioProcessor()
        jamesDspProcessor.updateSettings(currentJamesDspSettings)
        secondaryJamesDspProcessor = jamesDspProcessor
        return ExoPlayer
            .Builder(this)
            .setMediaSourceFactory(createMediaSourceFactory())
            .setRenderersFactory(
                createRenderersFactory(gainAndSyncProcessor, reverbProcessor, jamesDspProcessor),
            )
            .setLoadControl(createCrossfadeLoadControl())
            .setTrackSelector(DefaultTrackSelector(this, SafeTrackSelectionFactory()))
            .setHandleAudioBecomingNoisy(false)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .setAudioAttributes(playbackAudioAttributes(), false)
            .setSeekBackIncrementMs(5000)
            .setSeekForwardIncrementMs(5000)
            .build()
            .apply {
                addListener(secondaryCrossfadeListener)
                setOffloadEnabled(false)
                skipSilenceEnabled = localPlayer.skipSilenceEnabled
            }
    }

    private fun startCrossfade(
        target: CrossfadeTarget,
        durationMs: Long,
    ) {
        if (isCrossfading || !crossfadeEnabled) return

        if (transportFadeController.isFadingOut) {
            // The player is on its way to a stop, so there is nothing to cross over to.
            return
        }

        // The crossfade mixes the two songs with its own gains, so the transport fade
        // has to be out of the way before they are worked out.
        transportFadeController.restoreGain()

        val incomingPlayer = prepareSecondaryCrossfadePlayer(target) ?: return
        val outgoingMediaId = player.currentMediaItem?.mediaId ?: return

        crossfadeTriggerJob?.cancel()
        crossfadeTriggerJob = null
        crossfadeJob?.cancel()
        crossfadeJob =
            scope.launch {
                isCrossfading = true
                crossfadeProgress = 0f
                ensureAudioNormalizationFactorCached(outgoingMediaId)
                ensureAudioNormalizationFactorCached(target.mediaId)
                crossfadeBaseVolume = currentEffectivePlayerVolumeForMediaId(outgoingMediaId)
                crossfadeIncomingBaseVolume = currentEffectivePlayerVolumeForMediaId(target.mediaId)
                crossfadePlaybackRequested = player.playWhenReady

                try {
                    val requiredBufferedMs = requiredCrossfadeStartBufferMs(durationMs)
                    if (!awaitCrossfadePlayerReady(incomingPlayer, CROSSFADE_READY_TIMEOUT_MS, requiredBufferedMs)) {
                        abortCrossfadeAndResumePrimary("secondary_player_not_ready")
                        return@launch
                    }

                    ensureAudioNormalizationFactorCached(outgoingMediaId)
                    ensureAudioNormalizationFactorCached(target.mediaId)

                    val hasMovedToAnotherMediaItem = player.currentMediaItem?.mediaId != outgoingMediaId
                    if (!crossfadePlaybackRequested) {
                        cancelCrossfade(resetVolume = true, resetPauseAtEnd = true)
                        return@launch
                    }
                    if (hasMovedToAnotherMediaItem) {
                        cancelCrossfade(resetVolume = true, resetPauseAtEnd = true)
                        scheduleCrossfade()
                        return@launch
                    }
                    if (player.playbackState == Player.STATE_IDLE || player.playbackState == Player.STATE_ENDED) {
                        abortCrossfadeAndResumePrimary("primary_ended_before_crossfade_start")
                        return@launch
                    }

                    val currentDuration = player.duration
                    val remainingDurationMs =
                        (
                            if (currentDuration != C.TIME_UNSET) {
                                (currentDuration - player.currentPosition).coerceAtLeast(0L)
                            } else {
                                durationMs
                            }
                        ).coerceAtMost(durationMs)
                    if (remainingDurationMs < MIN_CROSSFADE_DURATION_MS) {
                        abortCrossfadeAndResumePrimary("secondary_player_ready_too_late")
                        return@launch
                    }

                    localPlayer.pauseAtEndOfMediaItems = true

                    incomingPlayer.playbackParameters = player.playbackParameters
                    incomingPlayer.playWhenReady = crossfadePlaybackRequested
                    if (crossfadePlaybackRequested) {
                        incomingPlayer.play()
                    }

                    var elapsedMs = 0L
                    var lastTickMs = android.os.SystemClock.elapsedRealtime()
                    while (isActive && elapsedMs < remainingDurationMs) {
                        if (player.currentMediaItem?.mediaId != outgoingMediaId) {
                            cancelCrossfade(resetVolume = true, resetPauseAtEnd = true)
                            scheduleCrossfade()
                            return@launch
                        }
                        if (isCastingForCrossfade()) {
                            abortCrossfadeAndResumePrimary("cast_started")
                            return@launch
                        }

                        val nowMs = android.os.SystemClock.elapsedRealtime()
                        if (crossfadePlaybackRequested) {
                            incomingPlayer.playWhenReady = true
                            elapsedMs = (elapsedMs + (nowMs - lastTickMs)).coerceAtMost(remainingDurationMs)
                            crossfadeProgress =
                                (elapsedMs.toFloat() / remainingDurationMs.toFloat()).coerceIn(0f, 1f)
                            crossfadeBaseVolume = currentEffectivePlayerVolumeForMediaId(outgoingMediaId)
                            crossfadeIncomingBaseVolume = currentEffectivePlayerVolumeForMediaId(target.mediaId)
                            applyCrossfadeVolumes(
                                crossfadeProgress,
                                crossfadeBaseVolume,
                                crossfadeIncomingBaseVolume,
                                localPlayer,
                                incomingPlayer,
                            )
                        } else {
                            incomingPlayer.pause()
                        }
                        lastTickMs = nowMs
                        delay(CROSSFADE_FRAME_MS)
                    }

                    finishCrossfade(target, incomingPlayer)
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    Timber.tag(TAG).w(error, "Crossfade failed")
                    abortCrossfadeAndResumePrimary("crossfade_exception")
                }
            }
    }

    private suspend fun awaitCrossfadePlayerReady(
        crossfadePlayer: ExoPlayer,
        timeoutMs: Long,
        minimumBufferedMs: Long,
    ): Boolean {
        val deadlineMs = android.os.SystemClock.elapsedRealtime() + timeoutMs
        while (kotlinx.coroutines.currentCoroutineContext().isActive && android.os.SystemClock.elapsedRealtime() < deadlineMs) {
            when (crossfadePlayer.playbackState) {
                Player.STATE_READY -> {
                    if (hasBufferedForSmoothStart(crossfadePlayer, minimumBufferedMs)) {
                        return true
                    }
                }

                Player.STATE_IDLE -> {
                    crossfadePlayer.prepare()
                }

                Player.STATE_ENDED -> {
                    return false
                }
            }
            delay(50L)
        }
        return crossfadePlayer.playbackState == Player.STATE_READY &&
            hasBufferedForSmoothStart(crossfadePlayer, minimumBufferedMs)
    }

    private suspend fun finishCrossfade(
        target: CrossfadeTarget,
        incomingPlayer: ExoPlayer,
    ) {
        val targetIndex = resolveCrossfadeTargetIndex(target)
        if (targetIndex == C.INDEX_UNSET) {
            cancelCrossfade(resetVolume = true, resetPauseAtEnd = true)
            return
        }

        val incomingPosition = incomingPlayer.currentPosition.coerceAtLeast(0L)
        val shouldContinuePlayback = crossfadePlaybackRequested

        var handoffCompleted = false
        val previousSeekParameters = localPlayer.seekParameters
        // The incoming player has already decoded this portion of the track. A
        // sync-point seek can land up to a segment/frame earlier and audibly repeat
        // the final part of the fade, so handoff seeks must be sample-accurate.
        localPlayer.setSeekParameters(SeekParameters.EXACT)
        try {
            localPlayer.pauseAtEndOfMediaItems = false
            primaryGainAndSyncProcessor.clearPendingSkip()
            setPlayerLinearGain(localPlayer, primaryGainAndSyncProcessor, 0f)
            if (player !== localPlayer) {
                player.volume = 0f
            }
            crossfadeHandoffInProgress = true
            crossfadeHandoffProgress = 0f
            player.seekTo(targetIndex, incomingPosition)
            player.playWhenReady = shouldContinuePlayback
            if (shouldContinuePlayback) {
                if (!awaitPrimaryCrossfadeHandoffReady(incomingPlayer)) {
                    completeFallbackHandoffFromSecondary(
                        targetIndex = targetIndex,
                        targetMediaId = target.mediaId,
                        incomingPlayer = incomingPlayer,
                        reason = "primary_handoff_not_ready",
                    )
                    handoffCompleted = true
                    return
                }

                if (!synchronizePrimaryForCrossfadeHandoff(targetIndex, incomingPosition, incomingPlayer)) {
                    if (crossfadePlaybackRequested && player.currentMediaItemIndex == targetIndex) {
                        completeFallbackHandoffFromSecondary(
                            targetIndex = targetIndex,
                            targetMediaId = target.mediaId,
                            incomingPlayer = incomingPlayer,
                            reason = "primary_handoff_sync_failed",
                        )
                    } else {
                        cancelCrossfade(resetVolume = true, resetPauseAtEnd = true)
                    }
                    handoffCompleted = true
                    return
                }

                if (!performCrossfadeHandoff(targetIndex, incomingPlayer)) {
                    if (crossfadePlaybackRequested && player.currentMediaItemIndex == targetIndex) {
                        completeFallbackHandoffFromSecondary(
                            targetIndex = targetIndex,
                            targetMediaId = target.mediaId,
                            incomingPlayer = incomingPlayer,
                            reason = "primary_handoff_failed",
                        )
                    } else {
                        cancelCrossfade(resetVolume = true, resetPauseAtEnd = true)
                    }
                    handoffCompleted = true
                    return
                }
            } else {
                incomingPlayer.pause()
            }
            currentMediaMetadata.value = player.getMediaItemAt(targetIndex).metadata
            normalizeFactor.value =
                resolveAudioNormalizationFactor(
                    mediaId = target.mediaId,
                    format = null,
                    normalizeAudio = audioNormalizationEnabled,
                )
            handoffCompleted = true
        } finally {
            primaryGainAndSyncProcessor.clearPendingSkip()
            localPlayer.setSeekParameters(previousSeekParameters)
            if (!handoffCompleted) {
                crossfadeHandoffInProgress = false
                crossfadeHandoffProgress = 0f
                isCrossfading = false
                crossfadeProgress = 0f
                crossfadePlaybackRequested = false
                releaseSecondaryCrossfadePlayer()
                applyEffectiveVolumeImmediately()
            }
        }

        isCrossfading = false
        crossfadeHandoffInProgress = false
        crossfadeHandoffProgress = 0f
        crossfadeProgress = 0f
        crossfadeIncomingBaseVolume = 1f
        crossfadePlaybackRequested = false
        releaseSecondaryCrossfadePlayer()
        applyEffectiveVolumeImmediately()
        updateAudiblePlaybackRecovery()
        scheduleCrossfade()
    }

    private suspend fun awaitPrimaryCrossfadeHandoffReady(incomingPlayer: ExoPlayer): Boolean {
        val deadlineMs = android.os.SystemClock.elapsedRealtime() + CROSSFADE_HANDOFF_READY_TIMEOUT_MS
        while (kotlinx.coroutines.currentCoroutineContext().isActive && android.os.SystemClock.elapsedRealtime() < deadlineMs) {
            if (player.playbackState == Player.STATE_READY && canHandoffWithoutRebuffer(incomingPlayer)) {
                return true
            }
            if (player.playbackState == Player.STATE_IDLE || player.playbackState == Player.STATE_ENDED) {
                return false
            }
            delay(CROSSFADE_HANDOFF_POLL_MS)
        }
        return player.playbackState == Player.STATE_READY && canHandoffWithoutRebuffer(incomingPlayer)
    }

    private suspend fun synchronizePrimaryForCrossfadeHandoff(
        targetIndex: Int,
        initialSeekPositionMs: Long,
        incomingPlayer: ExoPlayer,
    ): Boolean {
        var seekOriginMs = initialSeekPositionMs
        if (!awaitPrimaryPositionAdvance(targetIndex, seekOriginMs)) {
            return false
        }

        var primaryPositionMs = player.currentPosition.coerceAtLeast(0L)
        var secondaryPositionMs = incomingPlayer.currentPosition.coerceAtLeast(0L)
        var lagMs = secondaryPositionMs - primaryPositionMs

        if (lagMs > CROSSFADE_HANDOFF_MAX_SKIP_SYNC_MS ||
            (
                lagMs < 0L &&
                    needsCorrectiveCrossfadeSeek(
                        primaryPositionMs = primaryPositionMs,
                        secondaryPositionMs = secondaryPositionMs,
                        maximumDriftMs = CROSSFADE_HANDOFF_MAX_DRIFT_MS,
                    )
            )
        ) {
            val correctiveTargetMs =
                clampCrossfadeHandoffSeekPosition(
                    desiredPositionMs =
                        incomingPlayer.currentPosition.coerceAtLeast(0L) + CROSSFADE_HANDOFF_RESEEK_LEAD_MS,
                    durationMs = incomingPlayer.duration,
                )
            primaryGainAndSyncProcessor.clearPendingSkip()
            player.seekTo(targetIndex, correctiveTargetMs)
            seekOriginMs = correctiveTargetMs
            if (!awaitPrimaryCrossfadeHandoffReady(incomingPlayer)) {
                return false
            }
            if (!awaitPrimaryPositionAdvance(targetIndex, seekOriginMs)) {
                return false
            }
            primaryPositionMs = player.currentPosition.coerceAtLeast(0L)
            secondaryPositionMs = incomingPlayer.currentPosition.coerceAtLeast(0L)
            lagMs = secondaryPositionMs - primaryPositionMs
        }

        if (lagMs in (CROSSFADE_HANDOFF_PHASE_TOLERANCE_MS + 1L)..CROSSFADE_HANDOFF_MAX_SKIP_SYNC_MS) {
            if (!awaitPrimaryBufferForSkip(targetIndex, lagMs)) {
                return false
            }
            primaryPositionMs = player.currentPosition.coerceAtLeast(0L)
            secondaryPositionMs = incomingPlayer.currentPosition.coerceAtLeast(0L)
            lagMs = (secondaryPositionMs - primaryPositionMs).coerceAtMost(CROSSFADE_HANDOFF_MAX_SKIP_SYNC_MS)
            if (lagMs > CROSSFADE_HANDOFF_PHASE_TOLERANCE_MS &&
                primaryGainAndSyncProcessor.scheduleSkipMs(lagMs)
            ) {
                try {
                    val drainDeadlineMs =
                        android.os.SystemClock.elapsedRealtime() +
                            lagMs +
                            CROSSFADE_HANDOFF_SPLICE_DRAIN_TIMEOUT_MS
                    while (kotlinx.coroutines.currentCoroutineContext().isActive &&
                        android.os.SystemClock.elapsedRealtime() < drainDeadlineMs
                    ) {
                        if (!crossfadePlaybackRequested || !player.playWhenReady) return false
                        if (player.currentMediaItemIndex != targetIndex) return false
                        if (player.playbackState == Player.STATE_IDLE || player.playbackState == Player.STATE_ENDED) {
                            return false
                        }
                        val incomingDuration = incomingPlayer.duration
                        if (incomingDuration != C.TIME_UNSET &&
                            incomingDuration - incomingPlayer.currentPosition.coerceAtLeast(0L) <= CROSSFADE_END_GUARD_MS
                        ) {
                            break
                        }
                        val splicePosMs = primaryGainAndSyncProcessor.spliceMediaPositionMs(seekOriginMs)
                        if (splicePosMs != null &&
                            player.currentPosition.coerceAtLeast(0L) >= splicePosMs + CROSSFADE_HANDOFF_SPLICE_SAFETY_MS
                        ) {
                            break
                        }
                        delay(CROSSFADE_HANDOFF_POLL_MS)
                    }
                } finally {
                    primaryGainAndSyncProcessor.clearPendingSkip()
                }
            }
        }
        return true
    }

    private suspend fun awaitPrimaryBufferForSkip(
        targetIndex: Int,
        lagMs: Long,
    ): Boolean {
        if (lagMs <= 0L) return true
        if (player.currentMediaItem
                ?.localConfiguration
                ?.uri
                ?.shouldBypassPlayerCache() == true
        ) {
            return true
        }
        val deadlineMs = android.os.SystemClock.elapsedRealtime() + CROSSFADE_HANDOFF_READY_TIMEOUT_MS
        while (kotlinx.coroutines.currentCoroutineContext().isActive &&
            android.os.SystemClock.elapsedRealtime() < deadlineMs
        ) {
            if (!crossfadePlaybackRequested || !player.playWhenReady) return false
            if (player.currentMediaItemIndex != targetIndex) return false
            if (player.playbackState == Player.STATE_IDLE || player.playbackState == Player.STATE_ENDED) return false
            val currentPosition = localPlayer.currentPosition.coerceAtLeast(0L)
            val duration = localPlayer.duration
            val remainingDuration =
                if (duration != C.TIME_UNSET && duration > currentPosition) {
                    duration - currentPosition
                } else {
                    null
                }
            val requiredBufferedMs =
                requiredBufferBeforeCrossfadeSkipMs(
                    lagMs = lagMs,
                    postSkipCushionMs = PRIMARY_BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS.toLong(),
                    remainingTrackDurationMs = remainingDuration,
                    endGuardMs = CROSSFADE_END_GUARD_MS,
                )
            if (localPlayer.totalBufferedDuration.coerceAtLeast(0L) >= requiredBufferedMs) {
                return true
            }
            delay(CROSSFADE_HANDOFF_POLL_MS)
        }
        return false
    }

    private fun clampCrossfadeHandoffSeekPosition(
        desiredPositionMs: Long,
        durationMs: Long,
    ): Long {
        val safeDesired = desiredPositionMs.coerceAtLeast(0L)
        if (durationMs == C.TIME_UNSET || durationMs <= 0L) return safeDesired
        val maxSeekMs = (durationMs - CROSSFADE_END_GUARD_MS).coerceAtLeast(0L)
        return safeDesired.coerceAtMost(maxSeekMs)
    }

    private suspend fun awaitPrimaryPositionAdvance(
        targetIndex: Int,
        positionAfterSeekMs: Long,
    ): Boolean {
        val deadlineMs = android.os.SystemClock.elapsedRealtime() + CROSSFADE_HANDOFF_READY_TIMEOUT_MS
        while (kotlinx.coroutines.currentCoroutineContext().isActive && android.os.SystemClock.elapsedRealtime() < deadlineMs) {
            if (!crossfadePlaybackRequested || !player.playWhenReady) return false
            if (player.currentMediaItemIndex != targetIndex) return false
            if (player.playbackState == Player.STATE_IDLE || player.playbackState == Player.STATE_ENDED) return false
            if (player.playbackState == Player.STATE_READY &&
                player.isPlaying &&
                hasPlaybackPositionAdvanced(positionAfterSeekMs, player.currentPosition)
            ) {
                return true
            }
            delay(CROSSFADE_HANDOFF_POLL_MS)
        }
        return player.currentMediaItemIndex == targetIndex &&
            player.playbackState == Player.STATE_READY &&
            player.isPlaying &&
            hasPlaybackPositionAdvanced(positionAfterSeekMs, player.currentPosition)
    }

    private suspend fun performCrossfadeHandoff(
        targetIndex: Int,
        incomingPlayer: ExoPlayer,
    ): Boolean {
        var startedAtMs = android.os.SystemClock.elapsedRealtime()
        var lastConfirmedPrimaryPositionMs = player.currentPosition.coerceAtLeast(0L)
        while (kotlinx.coroutines.currentCoroutineContext().isActive) {
            if (!crossfadePlaybackRequested || !player.playWhenReady) {
                incomingPlayer.pause()
                return false
            }
            if (player.currentMediaItemIndex != targetIndex) return false
            if (player.playbackState != Player.STATE_READY || !player.isPlaying) {
                crossfadeHandoffProgress = 0f
                applyEffectiveVolume()
                if (!awaitPrimaryPositionAdvance(targetIndex, lastConfirmedPrimaryPositionMs)) return false
                lastConfirmedPrimaryPositionMs = player.currentPosition.coerceAtLeast(0L)
                startedAtMs = android.os.SystemClock.elapsedRealtime()
                continue
            }

            val elapsedMs = android.os.SystemClock.elapsedRealtime() - startedAtMs
            crossfadeHandoffProgress =
                (elapsedMs.toFloat() / CROSSFADE_HANDOFF_DURATION_MS.toFloat()).coerceIn(0f, 1f)
            val handoffBaseVolume =
                secondaryCrossfadeTarget?.let { currentEffectivePlayerVolumeForMediaId(it.mediaId) }
                    ?: crossfadeIncomingBaseVolume
            applyCrossfadeHandoffVolumes(
                progress = crossfadeHandoffProgress,
                handoffBaseVolume = handoffBaseVolume,
                outgoingSecondaryPlayer = incomingPlayer,
                incomingPrimaryPlayer = localPlayer,
            )
            if (crossfadeHandoffProgress >= 1f) return true
            delay(CROSSFADE_HANDOFF_FRAME_MS)
        }
        return false
    }

    private fun canHandoffWithoutRebuffer(incomingPlayer: ExoPlayer): Boolean {
        if (player.currentMediaItem
                ?.localConfiguration
                ?.uri
                ?.shouldBypassPlayerCache() == true
        ) {
            return true
        }
        if (hasBufferedForSmoothStart(localPlayer, CROSSFADE_HANDOFF_BUFFER_MS)) {
            val bufferedPosition = localPlayer.bufferedPosition
            val incomingPosition = incomingPlayer.currentPosition.coerceAtLeast(0L)
            return bufferedPosition == C.TIME_UNSET ||
                incomingPosition + CROSSFADE_HANDOFF_SEEK_GUARD_MS <= bufferedPosition
        }
        return false
    }

    private fun requiredCrossfadeStartBufferMs(durationMs: Long): Long =
        (durationMs + CROSSFADE_HANDOFF_BUFFER_MS)
            .coerceAtLeast(CROSSFADE_MIN_BUFFER_BEFORE_START_MS)
            .coerceAtMost(CROSSFADE_MAX_BUFFER_BEFORE_START_MS)

    private fun hasBufferedForSmoothStart(
        targetPlayer: ExoPlayer,
        minimumBufferedMs: Long,
    ): Boolean {
        if (minimumBufferedMs <= 0L) return true
        if (targetPlayer.currentMediaItem
                ?.localConfiguration
                ?.uri
                ?.shouldBypassPlayerCache() == true
        ) {
            return true
        }

        val duration = targetPlayer.duration
        val currentPosition = targetPlayer.currentPosition.coerceAtLeast(0L)
        val remainingDuration =
            if (duration != C.TIME_UNSET && duration > currentPosition) {
                duration - currentPosition
            } else {
                Long.MAX_VALUE
            }
        val requiredBufferedMs = minimumBufferedMs.coerceAtMost(remainingDuration)
        if (requiredBufferedMs <= 0L) return true

        val bufferedDuration = targetPlayer.totalBufferedDuration.coerceAtLeast(0L)
        if (bufferedDuration >= requiredBufferedMs) return true

        return duration != C.TIME_UNSET &&
            targetPlayer.bufferedPosition >= duration - CROSSFADE_END_GUARD_MS
    }

    private fun resolveCrossfadeTargetIndex(target: CrossfadeTarget): Int {
        if (target.index in 0 until player.mediaItemCount &&
            player.getMediaItemAt(target.index).mediaId == target.mediaId
        ) {
            return target.index
        }

        for (index in 0 until player.mediaItemCount) {
            if (player.getMediaItemAt(index).mediaId == target.mediaId) {
                return index
            }
        }
        return C.INDEX_UNSET
    }

    private fun cancelCrossfade(
        resetVolume: Boolean,
        resetPauseAtEnd: Boolean,
    ) {
        crossfadeTriggerJob?.cancel()
        crossfadeTriggerJob = null
        crossfadeJob?.cancel()
        crossfadeJob = null
        isCrossfading = false
        crossfadeHandoffInProgress = false
        crossfadeHandoffProgress = 0f
        crossfadeProgress = 0f
        crossfadeIncomingBaseVolume = 1f
        crossfadePlaybackRequested = false
        if (::player.isInitialized && resetPauseAtEnd) {
            localPlayer.pauseAtEndOfMediaItems = false
        }
        releaseSecondaryCrossfadePlayer()
        if (resetVolume && ::player.isInitialized) {
            applyEffectiveVolumeImmediately()
        }
    }

    private suspend fun completeFallbackHandoffFromSecondary(
        targetIndex: Int,
        targetMediaId: String,
        incomingPlayer: ExoPlayer,
        reason: String,
    ) {
        if (!::player.isInitialized ||
            !crossfadePlaybackRequested ||
            player.currentMediaItemIndex != targetIndex
        ) {
            abortCrossfadeAndResumePrimary(reason)
            return
        }

        Timber.tag(TAG).w(
            "Deferring secondary crossfade release until primary is ready: reason=%s",
            reason,
        )
        player.playWhenReady = true

        val waitDeadlineMs =
            android.os.SystemClock.elapsedRealtime() + CROSSFADE_FALLBACK_READY_TIMEOUT_MS
        while (kotlinx.coroutines.currentCoroutineContext().isActive &&
            android.os.SystemClock.elapsedRealtime() < waitDeadlineMs
        ) {
            if (!crossfadePlaybackRequested || !player.playWhenReady) {
                incomingPlayer.pause()
                cancelCrossfade(resetVolume = true, resetPauseAtEnd = true)
                return
            }
            if (player.currentMediaItemIndex != targetIndex) {
                cancelCrossfade(resetVolume = true, resetPauseAtEnd = true)
                return
            }
            if (player.playbackState == Player.STATE_READY && player.isPlaying) {
                break
            }
            if (!incomingPlayer.isPlaying &&
                (incomingPlayer.playbackState == Player.STATE_ENDED || incomingPlayer.playbackState == Player.STATE_IDLE)
            ) {
                break
            }
            delay(CROSSFADE_HANDOFF_POLL_MS)
        }

        if (player.playbackState == Player.STATE_READY &&
            player.isPlaying &&
            incomingPlayer.isPlaying &&
            crossfadePlaybackRequested &&
            player.currentMediaItemIndex == targetIndex
        ) {
            performCrossfadeHandoff(targetIndex, incomingPlayer)
        }

        if (player.currentMediaItemIndex == targetIndex) {
            currentMediaMetadata.value = player.getMediaItemAt(targetIndex).metadata
            normalizeFactor.value =
                resolveAudioNormalizationFactor(
                    mediaId = targetMediaId,
                    format = null,
                    normalizeAudio = audioNormalizationEnabled,
                )
        }

        isCrossfading = false
        crossfadeHandoffInProgress = false
        crossfadeHandoffProgress = 0f
        crossfadeProgress = 0f
        crossfadeIncomingBaseVolume = 1f
        crossfadePlaybackRequested = false
        releaseSecondaryCrossfadePlayer()
        applyEffectiveVolumeImmediately()
        updateAudiblePlaybackRecovery()
        scheduleCrossfade()
    }

    private fun abortCrossfadeAndResumePrimary(reason: String) {
        if (!::player.isInitialized) return

        val currentMediaId = player.currentMediaItem?.mediaId
        val targetIndex = secondaryCrossfadeTarget?.let(::resolveCrossfadeTargetIndex) ?: C.INDEX_UNSET
        val shouldResumePlayback = crossfadePlaybackRequested || player.playWhenReady
        val primaryAtEnd =
            player.playbackState == Player.STATE_ENDED ||
                (player.duration != C.TIME_UNSET && player.currentPosition >= player.duration)

        crossfadeSuppressedMediaId = currentMediaId

        Timber.tag(TAG).w("Falling back to primary playback after crossfade failure: reason=%s", reason)
        cancelCrossfade(resetVolume = true, resetPauseAtEnd = true)

        if (!shouldResumePlayback || player.currentMediaItem == null) return

        if (primaryAtEnd && targetIndex != C.INDEX_UNSET) {
            player.seekTo(targetIndex, 0L)
        }
        requestPlaybackStart()
    }

    private fun releaseSecondaryCrossfadePlayer() {
        val playerToRelease = secondaryCrossfadePlayer
        secondaryCrossfadePlayer = null
        secondaryCrossfadeTarget = null
        secondaryGainAndSyncProcessor?.clearPendingSkip()
        secondaryGainAndSyncProcessor = null
        secondaryReverbProcessor = null
        if (playerToRelease == null) return
        runCatching { playerToRelease.removeListener(secondaryCrossfadeListener) }
        runCatching { playerToRelease.stop() }
        runCatching { playerToRelease.clearMediaItems() }
        runCatching { playerToRelease.release() }
    }

    private suspend fun ensureAudioNormalizationFactorCached(mediaId: String?) {
        val cleanMediaId = mediaId?.takeIf { it.isNotBlank() } ?: return
        if (audioNormalizationFactorCache.containsKey(cleanMediaId)) return
        val storedFormat =
            withContext(Dispatchers.IO) {
                database.format(cleanMediaId).first()
            } ?: return
        val factor = calculateAudioNormalizationFactor(storedFormat, normalizeAudio = true)
        audioNormalizationFactorCache[cleanMediaId] = factor
    }

    private fun calculateAudioNormalizationFactor(
        format: FormatEntity?,
        normalizeAudio: Boolean,
    ): Float {
        Timber.tag("AudioNormalization").d("Audio normalization enabled: $normalizeAudio")
        Timber
            .tag(
                "AudioNormalization",
            ).d("Format loudnessDb: ${format?.loudnessDb}, perceptualLoudnessDb: ${format?.perceptualLoudnessDb}")

        if (!normalizeAudio) {
            Timber.tag("AudioNormalization").d("Normalization disabled - using factor 1.0")
            return 1f
        }

        val loudnessDb = format?.normalizationLoudnessDb()
        if (loudnessDb == null || !loudnessDb.isFinite()) {
            Timber.tag("AudioNormalization").w("Normalization enabled but no valid loudness data available - no normalization applied")
            return 1f
        }

        val rawFactor = 10f.pow(-loudnessDb / 20)
        val factor =
            if (rawFactor.isFinite()) {
                rawFactor.coerceIn(MIN_AUDIO_NORMALIZATION_FACTOR, MAX_AUDIO_NORMALIZATION_FACTOR)
            } else {
                1f
            }

        if (factor != rawFactor) {
            Timber.tag("AudioNormalization").d("Normalization factor clamped from $rawFactor to $factor")
        }
        Timber.tag("AudioNormalization").i("Applying normalization factor: $factor")
        return factor
    }

    private fun resolveAudioNormalizationFactor(
        mediaId: String?,
        format: FormatEntity?,
        normalizeAudio: Boolean,
    ): Float {
        val currentMediaId = mediaId?.takeIf { it.isNotBlank() } ?: return 1f
        if (!normalizeAudio) {
            return 1f
        }

        if (format?.id == currentMediaId) {
            val factor = calculateAudioNormalizationFactor(format, normalizeAudio = true)
            audioNormalizationFactorCache[currentMediaId] = factor
            return factor
        }

        return audioNormalizationFactorCache[currentMediaId] ?: 1f
    }

    private fun FormatEntity.normalizationLoudnessDb(): Float? =
        sequenceOf(perceptualLoudnessDb, loudnessDb)
            .mapNotNull { it?.toFloat() }
            .firstOrNull { it.isFinite() }

    private fun shouldKeepPlaybackAudible(): Boolean {
        if (!::player.isInitialized) return false
        if (player.currentMediaItem == null || !player.playWhenReady) return false
        return player.playbackState != Player.STATE_IDLE && player.playbackState != Player.STATE_ENDED
    }

    private fun restoreAudioFocusVolume() {
        audioFocusVolumeFactor.value = 1f
        hasAudioFocus = true
        lastAudioFocusState = AudioManager.AUDIOFOCUS_GAIN
    }

    private fun pauseForAudioFocusLoss(resumeWhenFocusReturns: Boolean) {
        audioFocusVolumeFactor.value = 1f
        wasPlayingBeforeAudioFocusLoss = resumeWhenFocusReturns && player.playWhenReady
        if (player.playWhenReady) {
            requestPlaybackStop()
        }
    }

    private fun ensureAudioFocusForActivePlayback(): Boolean {
        if (!player.playWhenReady) return true
        if (requestAudioFocus()) return true
        pauseForAudioFocusLoss(resumeWhenFocusReturns = true)
        return false
    }

    private fun handleAudioFocusChange(focusChange: Int) {
        when (focusChange) {
            AudioManager.AUDIOFOCUS_GAIN -> {
                hasAudioFocus = true
                audioFocusVolumeFactor.value = 1f

                if (wasPlayingBeforeAudioFocusLoss) {
                    requestPlaybackStart()
                    wasPlayingBeforeAudioFocusLoss = false
                }

                lastAudioFocusState = focusChange
            }

            AudioManager.AUDIOFOCUS_LOSS -> {
                hasAudioFocus = false
                pauseForAudioFocusLoss(resumeWhenFocusReturns = false)

                abandonAudioFocus()

                lastAudioFocusState = focusChange
            }

            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                hasAudioFocus = false
                pauseForAudioFocusLoss(resumeWhenFocusReturns = true)

                lastAudioFocusState = focusChange
            }

            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                hasAudioFocus = false
                pauseForAudioFocusLoss(resumeWhenFocusReturns = true)

                lastAudioFocusState = focusChange
            }

            AudioManager.AUDIOFOCUS_GAIN_TRANSIENT -> {
                hasAudioFocus = true
                audioFocusVolumeFactor.value = 1f

                if (wasPlayingBeforeAudioFocusLoss) {
                    requestPlaybackStart()
                    wasPlayingBeforeAudioFocusLoss = false
                }

                lastAudioFocusState = focusChange
            }

            AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK -> {
                hasAudioFocus = true
                audioFocusVolumeFactor.value = 1f

                lastAudioFocusState = focusChange
            }
        }
    }

    private fun requestAudioFocus(): Boolean {
        if (hasAudioFocus) {
            if (audioFocusVolumeFactor.value != 1f || lastAudioFocusState == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK) {
                restoreAudioFocusVolume()
            }
            return true
        }

        audioFocusRequest?.let { request ->
            val result = audioManager.requestAudioFocus(request)
            hasAudioFocus = result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            if (hasAudioFocus) {
                restoreAudioFocusVolume()
            }
            return hasAudioFocus
        }
        return false
    }

    private fun abandonAudioFocus() {
        if (hasAudioFocus) {
            audioFocusRequest?.let { request ->
                audioManager.abandonAudioFocusRequest(request)
                hasAudioFocus = false
            }
        }
    }

    fun hasAudioFocusForPlayback(): Boolean = hasAudioFocus

    private fun isDeviceMutedNow(): Boolean {
        val streamVolume =
            runCatching {
                audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
            }.getOrElse { error ->
                reportException(error)
                return player.isDeviceMuted || player.deviceVolume <= 0
            }
        val isStreamMuted =
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
                runCatching {
                    audioManager.isStreamMute(AudioManager.STREAM_MUSIC)
                }.getOrElse { error ->
                    reportException(error)
                    false
                }

        return isStreamMuted || streamVolume <= 0
    }

    private fun isTogetherGuestSession(): Boolean {
        val joined = togetherSessionState.value as? dev.citali.lunartune.together.TogetherSessionState.Joined
        return joined?.role is dev.citali.lunartune.together.TogetherRole.Guest
    }

    private fun registerMuteRecoveryObserver() {
        if (muteRecoveryObserver != null) return
        val observer =
            object : ContentObserver(Handler(mainLooper)) {
                override fun onChange(selfChange: Boolean) {
                    if (audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) > 0) {
                        handleDeviceMuteStateChanged()
                    }
                }
            }
        contentResolver.registerContentObserver(
            android.provider.Settings.System.CONTENT_URI,
            true,
            observer,
        )
        muteRecoveryObserver = observer
    }

    private fun unregisterMuteRecoveryObserver() {
        muteRecoveryObserver?.let { contentResolver.unregisterContentObserver(it) }
        muteRecoveryObserver = null
    }

    private fun handleDeviceMuteStateChanged(playbackRequestedWhileMuted: Boolean = false) {
        if (!pauseOnDeviceMuteEnabled || isTogetherGuestSession()) {
            wasAutoPausedByDeviceMute = false
            unregisterMuteRecoveryObserver()
            return
        }

        if (isDeviceMutedNow()) {
            if (playbackRequestedWhileMuted && restoreDeviceMusicVolumeForPlayback()) {
                wasAutoPausedByDeviceMute = false
                unregisterMuteRecoveryObserver()
                return
            }

            val canPauseNow =
                player.currentMediaItem != null &&
                    player.playWhenReady &&
                    player.playbackState != Player.STATE_IDLE &&
                    player.playbackState != Player.STATE_ENDED

            if (canPauseNow) {
                player.pause()
                wasAutoPausedByDeviceMute = true
                registerMuteRecoveryObserver()
                if (playbackRequestedWhileMuted) {
                    showDeviceMutePlaybackNotice()
                }
            }
            return
        }

        unregisterMuteRecoveryObserver()

        if (!wasAutoPausedByDeviceMute) return

        wasAutoPausedByDeviceMute = false
        val canResumeNow =
            player.currentMediaItem != null &&
                player.playbackState != Player.STATE_IDLE &&
                player.playbackState != Player.STATE_ENDED
        if (canResumeNow) {
            requestPlaybackStart()
        }
    }

    private fun restoreDeviceMusicVolumeForPlayback(): Boolean {
        val recoveryPercent = deviceMutePlaybackRecoveryVolumePercent.coerceIn(0, 100)
        if (recoveryPercent <= 0) return false

        val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        if (maxVolume <= 0) return false

        val targetVolume =
            ceil(maxVolume * (recoveryPercent / 100.0))
                .toInt()
                .coerceIn(1, maxVolume)

        return runCatching {
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVolume, 0)
            audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) > 0
        }.getOrElse {
            reportException(it)
            false
        }
    }

    private fun showDeviceMutePlaybackNotice() {
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastDeviceMutePlaybackNoticeAtElapsedMs < DEVICE_MUTE_PLAYBACK_NOTICE_INTERVAL_MS) return
        lastDeviceMutePlaybackNoticeAtElapsedMs = now
        scope.launch(SilentHandler) {
            Toast
                .makeText(
                    this@MusicService,
                    R.string.device_volume_zero_playback_paused,
                    Toast.LENGTH_SHORT,
                ).show()
        }
    }

    private val bluetoothReceiver =
        object : BroadcastReceiver() {
            override fun onReceive(
                context: Context,
                intent: Intent,
            ) {
                if (intent.action != BluetoothDevice.ACTION_ACL_CONNECTED) return
                if (!autoStartOnBluetoothEnabled) return

                val device = intent.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE) ?: return

                val isAudioDevice =
                    try {
                        val majorClass = device.bluetoothClass?.majorDeviceClass
                        majorClass == BluetoothClass.Device.Major.AUDIO_VIDEO ||
                            majorClass == BluetoothClass.Device.Major.WEARABLE
                    } catch (_: SecurityException) {
                        true
                    }

                if (!isAudioDevice) return

                scope.launch {
                    delay(1500)
                    handleBluetoothAutoStart()
                }
            }
        }

    private fun handleBluetoothAutoStart() {
        if (isTogetherGuestSession()) return

        if (player.currentMediaItem != null &&
            player.playbackState != Player.STATE_IDLE &&
            player.playbackState != Player.STATE_ENDED
        ) {
            if (!player.playWhenReady) {
                requestPlaybackStart()
            }
            return
        }

        if (player.mediaItemCount > 0) {
            player.prepare()
            requestPlaybackStart()
        }
    }

    @Suppress("DEPRECATION")
    private fun registerBluetoothReceiver() {
        if (bluetoothReceiverRegistered) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val filter = IntentFilter(BluetoothDevice.ACTION_ACL_CONNECTED)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(bluetoothReceiver, filter, RECEIVER_EXPORTED)
        } else {
            registerReceiver(bluetoothReceiver, filter)
        }
        bluetoothReceiverRegistered = true
    }

    private fun unregisterBluetoothReceiver() {
        if (!bluetoothReceiverRegistered) return
        try {
            unregisterReceiver(bluetoothReceiver)
        } catch (_: Exception) {
        }
        bluetoothReceiverRegistered = false
    }

    private fun waitOnNetworkError() {
        waitingForNetworkConnection.value = true
    }

    private fun skipOnError() {
        /**
         * Auto skip to the next media item on error.
         *
         * To prevent a "runaway diesel engine" scenario, force the user to take action after
         * too many errors come up too quickly. Pause to show player "stopped" state
         */
        consecutivePlaybackErr += 2
        val nextWindowIndex = player.nextMediaItemIndex

        if (consecutivePlaybackErr <= MAX_CONSECUTIVE_ERR && nextWindowIndex != C.INDEX_UNSET) {
            player.seekTo(nextWindowIndex, C.TIME_UNSET)
            player.prepare()
            requestPlaybackStart()
            return
        }

        requestPlaybackStop()
        consecutivePlaybackErr = 0
    }

    private fun stopOnError() {
        requestPlaybackStop()
    }

    private fun findStreamHttpFailure(
        error: PlaybackException,
    ): androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException? {
        var throwable: Throwable? = error.cause
        while (throwable != null) {
            if (throwable is androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException) {
                return throwable
            }
            throwable = throwable.cause
        }
        return null
    }

    private fun isRetryableRemoteParserFailure(error: PlaybackException): Boolean {
        if (
            error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED ||
            error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED
        ) {
            return true
        }

        var throwable: Throwable? = error.cause
        while (throwable != null) {
            if (throwable.message?.contains("Skipping atom with length", ignoreCase = true) == true) {
                return true
            }
            throwable = throwable.cause
        }
        return false
    }

    private fun isCacheCorruptionError(
        error: PlaybackException,
        isContentCached: Boolean,
    ): Boolean {
        val isIoError =
            error.errorCode == PlaybackException.ERROR_CODE_IO_UNSPECIFIED ||
                error.errorCode == PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE
        val isContainerParseError =
            error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED

        if (!isIoError && !isContainerParseError) {
            return false
        }

        var throwable: Throwable? = error.cause
        while (throwable != null) {
            when {
                throwable is EOFException -> {
                    return true
                }

                throwable is IOException &&
                    throwable.message?.contains("unexpected end of stream", ignoreCase = true) == true -> {
                    return true
                }

                throwable is IllegalStateException || throwable is IllegalArgumentException -> {
                    if (throwable.stackTrace.any { it.className.startsWith("androidx.media3.extractor") }) {
                        return true
                    }
                }

                isContainerParseError && isContentCached && throwable is ParserException -> {
                    return true
                }

                isContainerParseError && isContentCached &&
                    throwable.message?.let {
                        it.contains("Invalid integer size", ignoreCase = true) ||
                            it.contains("Skipping atom with length", ignoreCase = true) ||
                            it.contains("contentIsMalformed=true", ignoreCase = true)
                    } == true -> {
                    return true
                }
            }
            throwable = throwable.cause
        }
        return false
    }

    private fun retryPlaybackAfterStreamFailure(
        mediaId: String,
        isFullyDownloadedMedia: Boolean,
        responseException: androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException,
    ): Boolean {
        if (isFullyDownloadedMedia) return false

        val recoverySnapshot = capturePlaybackRecoverySnapshot()

        val failedUrl = responseException.dataSpec.uri.toString()
        val requestProfile = StreamClientUtils.resolveRequestProfile(failedUrl)
        val authFingerprint = YTPlayerUtils.currentStreamCacheFingerprint()
        val cachedFailedUrl = playbackUrlCache[mediaId]?.takeIf { it.url == failedUrl }
        val failedExpiredUrl =
            YTPlayerUtils.isExpiredOrNearExpiredStreamUrl(failedUrl) ||
                (
                    cachedFailedUrl?.let {
                        !it.isValidFor(
                            authFingerprint = authFingerprint,
                            minimumRemainingMs = YTPlayerUtils.STREAM_URL_EXPIRY_SAFETY_MS,
                        )
                    } == true
                )

        playbackUrlCache.remove(mediaId)
        contentLengthCache.remove(mediaId)
        YTPlayerUtils.invalidateCachedStreamUrls(mediaId)
        if (!failedExpiredUrl && requestProfile.clientKey.isNotEmpty()) {
            YTPlayerUtils.markStreamClientFailed(mediaId, requestProfile.clientKey, responseException.responseCode)
        }

        if (!playbackStreamRecoveryTracker.registerRetryAttempt(mediaId)) {
            return false
        }
        if (playbackStreamRecoveryTracker.isFinalRetryAttempt(mediaId)) {
            YTPlayerUtils.requestUnthrottledResolution(mediaId)
        }

        Timber.tag("MusicService").i(
            "Retrying playback for %s after stream HTTP %d from %s failed",
            mediaId,
            responseException.responseCode,
            requestProfile.variantLabel,
        )
        return preparePlaybackFromSnapshot(recoverySnapshot)
    }

    private fun retryPlaybackAfterNetworkFailure(
        mediaId: String,
        isFullyDownloadedMedia: Boolean,
    ): Boolean {
        if (isFullyDownloadedMedia) return false

        val recoverySnapshot = capturePlaybackRecoverySnapshot()

        playbackUrlCache.remove(mediaId)
        contentLengthCache.remove(mediaId)
        YTPlayerUtils.invalidateCachedStreamUrls(mediaId)

        if (!playbackStreamRecoveryTracker.registerRetryAttempt(mediaId)) {
            return false
        }
        if (playbackStreamRecoveryTracker.isFinalRetryAttempt(mediaId)) {
            YTPlayerUtils.requestUnthrottledResolution(mediaId)
        }

        Timber.tag("MusicService").i("Retrying playback for %s after a transient network failure", mediaId)
        return preparePlaybackFromSnapshot(recoverySnapshot)
    }

    private fun capturePlaybackRecoverySnapshot(): PlaybackRecoverySnapshot? {
        val mediaItem = player.currentMediaItem ?: return null
        val mediaItemIndex = player.currentMediaItemIndex
        if (mediaItemIndex == C.INDEX_UNSET) return null

        val duration = player.duration
        val positionMs =
            player.currentPosition
                .coerceAtLeast(0L)
                .let { position ->
                    if (duration > 0L && duration != C.TIME_UNSET) {
                        position.coerceAtMost(duration)
                    } else {
                        position
                    }
                }

        return PlaybackRecoverySnapshot(
            mediaId = mediaItem.mediaId,
            positionMs = positionMs,
            playWhenReady = player.playWhenReady,
        )
    }

    private fun preparePlaybackFromSnapshot(
        snapshot: PlaybackRecoverySnapshot?,
        forceReload: Boolean = false,
    ): Boolean {
        if (snapshot == null) {
            if (forceReload) {
                player.playWhenReady = false
                player.stop()
            }
            player.prepare()
            return true
        }
        if (player.currentMediaItem?.mediaId != snapshot.mediaId) return false

        if (forceReload) {
            // prepare() is a no-op while ExoPlayer is already in STATE_BUFFERING. Stop
            // first so the stalled DataSource is released and the resolver is invoked
            // again for a fresh URL.
            player.playWhenReady = false
            player.stop()
        }

        val currentIndex = player.currentMediaItemIndex
        val targetIndex =
            if (currentIndex in 0 until player.mediaItemCount &&
                player.getMediaItemAt(currentIndex).mediaId == snapshot.mediaId
            ) {
                currentIndex
            } else {
                (0 until player.mediaItemCount)
                    .firstOrNull { index -> player.getMediaItemAt(index).mediaId == snapshot.mediaId }
                    ?: return false
            }
        player.seekTo(targetIndex, snapshot.positionMs)
        player.prepare()
        player.playWhenReady = snapshot.playWhenReady
        return true
    }

    private fun updateNotification() {
        try {
            val customLayout =
                listOf(
                    CommandButton
                        .Builder()
                        .setDisplayName(
                            getString(
                                if (currentSong.value?.song?.liked == true) {
                                    R.string.action_remove_like
                                } else {
                                    R.string.action_like
                                },
                            ),
                        ).setIconResId(if (currentSong.value?.song?.liked == true) R.drawable.favorite else R.drawable.favorite_border)
                        .setSessionCommand(CommandToggleLike)
                        .setEnabled(currentSong.value != null)
                        .build(),
                    CommandButton
                        .Builder()
                        .setDisplayName(
                            getString(
                                when (player.repeatMode) {
                                    REPEAT_MODE_OFF -> R.string.repeat_mode_off
                                    REPEAT_MODE_ONE -> R.string.repeat_mode_one
                                    REPEAT_MODE_ALL -> R.string.repeat_mode_all
                                    else -> R.string.repeat_mode_off
                                },
                            ),
                        ).setIconResId(
                            when (player.repeatMode) {
                                REPEAT_MODE_OFF -> R.drawable.repeat
                                REPEAT_MODE_ONE -> R.drawable.repeat_one_on
                                REPEAT_MODE_ALL -> R.drawable.repeat_on
                                else -> R.drawable.repeat
                            },
                        ).setSessionCommand(CommandToggleRepeatMode)
                        .build(),
                    CommandButton
                        .Builder()
                        .setDisplayName(
                            getString(if (player.shuffleModeEnabled) R.string.action_shuffle_off else R.string.action_shuffle_on),
                        ).setIconResId(if (player.shuffleModeEnabled) R.drawable.shuffle_on else R.drawable.shuffle)
                        .setSessionCommand(CommandToggleShuffle)
                        .build(),
                    CommandButton
                        .Builder()
                        .setDisplayName(getString(R.string.start_radio))
                        .setIconResId(R.drawable.radio)
                        .setSessionCommand(CommandToggleStartRadio)
                        .setEnabled(currentSong.value != null)
                        .build(),
                )
            mediaSession.setCustomLayout(customLayout)
        } catch (e: Exception) {
            reportException(e)
        }
    }

    fun refreshPlaybackNotification() {
        updateNotification()
        onUpdateNotification(mediaSession, hasResumablePlaybackNotification())
    }

    private suspend fun recoverSong(
        mediaId: String,
        playbackData: YTPlayerUtils.PlaybackData? = null,
    ) {
        val song = database.song(mediaId).first()
        val mediaMetadata =
            withContext(Dispatchers.Main) {
                player.findNextMediaItemById(mediaId)?.metadata
            } ?: return
        val duration =
            song?.song?.duration?.takeIf { it != -1 }
                ?: mediaMetadata.duration.takeIf { it != -1 }
                ?: (
                    playbackData?.videoDetails ?: YTPlayerUtils
                        .playerResponseForMetadata(mediaId)
                        .getOrNull()
                        ?.videoDetails
                )?.lengthSeconds?.toInt()
                ?: -1
        database.query {
            if (song == null) {
                insert(mediaMetadata.copy(duration = duration))
            } else if (song.song.duration == -1) {
                update(song.song.copy(duration = duration))
            }
        }
        if (!database.hasRelatedSongs(mediaId)) {
            val relatedEndpoint =
                YouTube.next(WatchEndpoint(videoId = mediaId)).getOrNull()?.relatedEndpoint
                    ?: return
            val relatedPage = YouTube.related(relatedEndpoint).getOrNull() ?: return
            database.query {
                relatedPage.songs
                    .map(SongItem::toMediaMetadata)
                    .onEach(::insert)
                    .map {
                        RelatedSongMap(
                            songId = mediaId,
                            relatedSongId = it.id,
                        )
                    }.forEach(::insert)
            }
        }
    }

    fun playQueue(
        queue: Queue,
        playWhenReady: Boolean = true,
    ) {
        val joined = togetherSessionState.value as? dev.citali.lunartune.together.TogetherSessionState.Joined
        if (!isTogetherApplyingRemote() && joined?.role is dev.citali.lunartune.together.TogetherRole.Guest) {
            if (!joined.roomState.settings.allowGuestsToControlPlayback) {
                showTogetherNotice(getString(R.string.not_allowed), key = "GUEST_PLAYQUEUE_DISABLED")
                return
            }
            ensureScopesActive()
            scope.launch(SilentHandler) {
                val initialStatus =
                    withContext(Dispatchers.IO) {
                        queue
                            .getInitialStatus()
                            .filterPlaybackContent(
                                hideExplicit = dataStore.get(HideExplicitKey, false),
                                hideVideo = dataStore.get(HideVideoKey, false),
                            )
                    }

                val targetItem =
                    initialStatus.items.getOrNull(initialStatus.mediaItemIndex)
                        ?: queue.preloadItem
                            ?.toMediaItem()
                            ?.takeUnless { item ->
                                item.hasBlockedArtist(loadBlockedArtistIds())
                            }

                val meta = targetItem?.metadata
                val trackId =
                    meta?.id?.trim().orEmpty().ifBlank {
                        targetItem?.mediaId?.trim().orEmpty()
                    }
                if (trackId.isBlank()) {
                    showTogetherNotice(getString(R.string.not_allowed), key = "GUEST_PLAYQUEUE_NO_TRACK")
                    return@launch
                }

                val track =
                    dev.citali.lunartune.together.TogetherTrack(
                        id = trackId,
                        title = meta?.title ?: trackId,
                        artists = meta?.artists?.map { it.name }.orEmpty(),
                        durationSec = meta?.duration ?: -1,
                        thumbnailUrl = meta?.thumbnailUrl,
                    )

                val ops =
                    dev.citali.lunartune.together.TogetherGuestPlaybackPlanner.planPlayTrackNow(
                        roomState = joined.roomState,
                        track = track,
                        positionMs = initialStatus.position,
                        playWhenReady = playWhenReady,
                    )

                if (ops.isEmpty()) {
                    showTogetherNotice(getString(R.string.not_allowed), key = "GUEST_PLAYQUEUE_BLOCKED")
                    return@launch
                }

                showTogetherNotice(getString(R.string.together_requesting_song_change), key = "GUEST_PLAYQUEUE_REQUEST")
                ops.forEach { op ->
                    when (op) {
                        is dev.citali.lunartune.together.TogetherGuestOp.Control -> requestTogetherControl(op.action)
                        is dev.citali.lunartune.together.TogetherGuestOp.AddTrack -> requestTogetherAddTrack(op.track, op.mode)
                    }
                }
            }
            return
        }
        if (playWhenReady) {
            cancelIdleStop()
            promoteToStartedService()
            ensureStartedAsForeground()
        }
        cancelRestoredQueueHydration()
        ensureScopesActive()
        // Whether there was sound to begin with decides how the queue is handed over: a
        // queue that starts the player eases the song in, a queue that replaces a
        // running one leaves the song that is playing alone.
        val hadAudiblePlayback = ::player.isInitialized && player.isPlaying
        cancelCrossfade(resetVolume = true, resetPauseAtEnd = true)
        cancelInfiniteQueueBootstrap()
        suppressAutoPlayback = false
        currentQueue = queue
        queueTitle = null
        val permanentShuffle = dataStore.get(PermanentShuffleKey, false)
        if (!permanentShuffle) {
            player.shuffleModeEnabled = false
        }

        clearAutomix()
        autoAddedMediaIds.clear()
        scope.launch(SilentHandler) {
            // Start preparing a safe preload item before preference reads and queue hydration.
            val preloadItem =
                queue.preloadItem
                    ?.toMediaItem()
                    ?.takeUnless { item ->
                        item.hasBlockedArtist(loadBlockedArtistIds())
                    }
            if (preloadItem != null) {
                player.setMediaItem(preloadItem)
                player.prepare()
                applyPlaybackRequest(playWhenReady, fadeIn = !hadAudiblePlayback)
            }

            val hideExplicit = dataStore.get(HideExplicitKey, false)
            val hideVideo = dataStore.get(HideVideoKey, false)
            val autoLoadMoreEnabled = dataStore.get(AutoLoadMoreKey, true)
            var initialStatus =
                withContext(Dispatchers.IO) {
                    try {
                        queue
                            .getInitialStatus()
                            .filterPlaybackContent(hideExplicit, hideVideo)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Timber.e(e, "playQueue: failed to load queue, keeping preload item only")
                        reportException(e)
                        throw e
                    }
                }
            if (!autoLoadMoreEnabled && queue.shouldExpandToFullQueueWhenAutoLoadMoreDisabled() && queue.hasNextPage()) {
                val expandedItems = initialStatus.items.toMutableList()
                var pagesLoaded = 0
                while (queue.hasNextPage() && pagesLoaded < 200) {
                    pagesLoaded++
                    val nextItems =
                        withContext(Dispatchers.IO) {
                            queue
                                .nextPage()
                                .filterPlaybackContent(hideExplicit, hideVideo)
                        }
                    if (nextItems.isNotEmpty()) {
                        expandedItems += nextItems
                    }
                }
                initialStatus = initialStatus.copy(items = expandedItems)
            }
            if (initialStatus.title != null) {
                queueTitle = initialStatus.title
            }
            if (initialStatus.items.isEmpty()) return@launch
            if (preloadItem != null) {
                val preloadMediaId = preloadItem.mediaId.trim()
                val insertionIndex =
                    initialStatus.mediaItemIndex.coerceIn(0, initialStatus.items.size)
                val itemsBeforeCurrent =
                    initialStatus.items
                        .subList(0, insertionIndex)
                        .filterNot { preloadMediaId.isNotEmpty() && it.mediaId.trim() == preloadMediaId }
                val itemsAfterCurrent =
                    initialStatus.items
                        .subList(insertionIndex, initialStatus.items.size)
                        .filterNot { preloadMediaId.isNotEmpty() && it.mediaId.trim() == preloadMediaId }

                player.addMediaItems(0, itemsBeforeCurrent)
                player.addMediaItems(itemsAfterCurrent)
                if (player.shuffleModeEnabled) {
                    applyCurrentFirstShuffleOrder()
                }
            } else {
                val items = initialStatus.items
                val index = initialStatus.mediaItemIndex

                // Opt-in fast start: begin resolving the item the user is about to hear
                // before the player's loading thread gets to it. The loader blocks on
                // resolvePlaybackDataSpec, which does a full InnerTube round trip on a
                // cache miss; starting that here overlaps it with queue hydration and
                // with the format lookup, and leaves a warm playbackUrlCache entry
                // behind. Both paths dedupe through YTPlayerUtils' per-video mutex, so
                // this can never issue a duplicate request.
                if (fastPlaybackStartEnabled) {
                    items.getOrNull(index)?.mediaId?.let(::prefetchMediaItemStream)
                }

                player.setMediaItems(items, index, initialStatus.position)
                player.prepare()
                applyPlaybackRequest(playWhenReady, fadeIn = !hadAudiblePlayback)
                if (player.shuffleModeEnabled) {
                    applyCurrentFirstShuffleOrder()
                }
            }

            if (
                autoLoadMoreEnabled &&
                !queue.hasNextPage() &&
                player.mediaItemCount - player.currentMediaItemIndex <= 3
            ) {
                onInfiniteQueueEnabled()
            }
        }
    }

    private fun applyCurrentFirstShuffleOrder() {
        val count = player.mediaItemCount
        if (count <= 1) return
        val currentIndex = player.currentMediaItemIndex.coerceIn(0, count - 1)
        val shuffledIndices = IntArray(count) { it }
        shuffledIndices.shuffle()
        val currentPos = shuffledIndices.indexOf(currentIndex)
        if (currentPos >= 0) {
            shuffledIndices[currentPos] = shuffledIndices[0]
        }
        shuffledIndices[0] = currentIndex
        localPlayer.setShuffleOrder(DefaultShuffleOrder(shuffledIndices, System.currentTimeMillis()))
    }

    private fun buildPlayNextShuffleOrder(
        currentIndex: Int,
        insertionIndex: Int,
        insertionCount: Int,
    ): DefaultShuffleOrder? {
        if (insertionCount <= 0 || player.currentTimeline.isEmpty) return null

        fun adjustedIndex(index: Int): Int =
            if (index >= insertionIndex) {
                index + insertionCount
            } else {
                index
            }

        val timeline = player.currentTimeline
        val previousIndices = ArrayDeque<Int>()
        var traversalIndex = currentIndex
        while (true) {
            traversalIndex = timeline.getPreviousWindowIndex(traversalIndex, REPEAT_MODE_OFF, true)
            if (traversalIndex == C.INDEX_UNSET) {
                break
            }
            previousIndices.addFirst(adjustedIndex(traversalIndex))
        }

        val nextIndices = mutableListOf<Int>()
        traversalIndex = currentIndex
        while (true) {
            traversalIndex = timeline.getNextWindowIndex(traversalIndex, REPEAT_MODE_OFF, true)
            if (traversalIndex == C.INDEX_UNSET) {
                break
            }
            nextIndices += adjustedIndex(traversalIndex)
        }

        val shuffledIndices =
            buildList(player.mediaItemCount + insertionCount) {
                addAll(previousIndices)
                add(currentIndex)
                repeat(insertionCount) { offset ->
                    add(insertionIndex + offset)
                }
                addAll(nextIndices)
            }.toIntArray()

        return DefaultShuffleOrder(shuffledIndices, System.currentTimeMillis())
    }

    fun startRadioSeamlessly() {
        val joined = togetherSessionState.value as? dev.citali.lunartune.together.TogetherSessionState.Joined
        if (!isTogetherApplyingRemote() && joined?.role is dev.citali.lunartune.together.TogetherRole.Guest) {
            if (!joined.roomState.settings.allowGuestsToControlPlayback) {
                showTogetherNotice(getString(R.string.not_allowed), key = "GUEST_RADIO_DISABLED")
                return
            }
            showTogetherNotice(getString(R.string.not_allowed), key = "GUEST_RADIO_UNSUPPORTED")
            return
        }
        cancelInfiniteQueueBootstrap()
        suppressAutoPlayback = false
        val currentMediaMetadata = player.currentMetadata ?: return

        val currentIndex = player.currentMediaItemIndex
        val currentMediaId = currentMediaMetadata.id
        if (currentSong.value?.song?.isLocal == true || currentMediaId.isLocalMediaId()) {
            return
        }

        scope.launch(SilentHandler) {
            val radioQueue =
                YouTubeQueue(
                    endpoint = WatchEndpoint(videoId = currentMediaId),
                    followAutomixPreview = true,
                )
            val initialStatus =
                withContext(Dispatchers.IO) {
                    try {
                        radioQueue
                            .getInitialStatus()
                            .filterPlaybackContent(
                                hideExplicit = dataStore.get(HideExplicitKey, false),
                                hideVideo = dataStore.get(HideVideoKey, false),
                            )
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Timber.e(e, "startRadioSeamlessly: radio fetch failed")
                        reportException(e)
                        throw e
                    }
                }

            if (initialStatus.title != null) {
                queueTitle = initialStatus.title
            }

            val radioItems =
                initialStatus.items.filter { item ->
                    item.mediaId != currentMediaId
                }

            if (radioItems.isNotEmpty()) {
                val itemCount = player.mediaItemCount

                if (itemCount > currentIndex + 1) {
                    player.removeMediaItems(currentIndex + 1, itemCount)
                }

                player.addMediaItems(currentIndex + 1, radioItems)
            }

            currentQueue = radioQueue
        }
    }

    fun clearAutomix() {
        autoAddedMediaIds.clear()
    }

    fun onInfiniteQueueDisabled() {
        cancelInfiniteQueueBootstrap()
        val currentIndex = player.currentMediaItemIndex
        val idsToRemove = synchronized(autoAddedMediaIds) { autoAddedMediaIds.toSet() }
        if (idsToRemove.isEmpty()) {
            return
        }
        for (i in player.mediaItemCount - 1 downTo 0) {
            if (i == currentIndex) continue
            val item = player.getMediaItemAt(i)
            if (item.mediaId in idsToRemove) {
                player.removeMediaItem(i)
            }
        }
        autoAddedMediaIds.clear()
        currentQueue = EmptyQueue
    }

    /** Change the auto-play filter chips. Only upcoming auto-added songs are replaced. */
    fun setQueueFilter(filter: QueueFilter) {
        currentQueueFilter.value = filter
        val currentMeta = player.currentMetadata ?: return
        if (isCurrentPlaybackItemLocal(currentMeta)) return

        cancelInfiniteQueueBootstrap()
        val currentIndex = player.currentMediaItemIndex
        val idsToRemove = synchronized(autoAddedMediaIds) { autoAddedMediaIds.toSet() }
        for (i in player.mediaItemCount - 1 downTo 0) {
            if (i <= currentIndex) continue
            if (player.getMediaItemAt(i).mediaId in idsToRemove) {
                player.removeMediaItem(i)
            }
        }
        autoAddedMediaIds.clear()
        PreferenceStore.launchEdit(dataStore) {
            this[AutoLoadMoreKey] = true
        }
        onInfiniteQueueEnabled()
    }

    fun onInfiniteQueueEnabled() {
        val currentMeta = player.currentMetadata ?: return
        if (isCurrentPlaybackItemLocal(currentMeta)) return
        if (infiniteQueueJob?.isActive == true) return

        val seedMediaId = currentMeta.id.trim().ifBlank { return }
        val generation = ++infiniteQueueGeneration
        infiniteQueueLoading.value = true

        infiniteQueueJob =
            scope.launch(SilentHandler) {
                try {
                    val hideExplicit = dataStore.get(HideExplicitKey, false)
                    val hideVideo = dataStore.get(HideVideoKey, false)
                    val filter = currentQueueFilter.value
                    val (candidates, activeQueue) =
                        withContext(Dispatchers.IO) {
                            QueueFilterProvider.fetchFilteredQueue(
                                seedSong = currentMeta,
                                filter = filter,
                                database = database,
                                hideExplicit = hideExplicit,
                                hideVideo = hideVideo,
                            )
                        }
                    val initialItems =
                        withContext(Dispatchers.IO) {
                            candidates.filterPlaybackContent(hideExplicit, hideVideo)
                        }
                    val knownIds =
                        (0 until player.mediaItemCount)
                            .mapTo(mutableSetOf()) { player.getMediaItemAt(it).mediaId }
                    val newItems = initialItems.filter { knownIds.add(it.mediaId) }.toMutableList()
                    var loadedPageCount = 1

                    while (
                        filter == QueueFilter.ALL &&
                        newItems.isEmpty() &&
                        activeQueue.hasNextPage() &&
                        loadedPageCount < INFINITE_QUEUE_MAX_BOOTSTRAP_PAGES
                    ) {
                        loadedPageCount++
                        val page =
                            withContext(Dispatchers.IO) {
                                activeQueue
                                    .nextPage()
                                    .filterPlaybackContent(hideExplicit, hideVideo)
                            }
                        newItems += page.filter { knownIds.add(it.mediaId) }
                    }

                    if (generation != infiniteQueueGeneration) return@launch

                    if (newItems.isNotEmpty()) {
                        player.addMediaItems(newItems)
                        newItems.forEach { autoAddedMediaIds.add(it.mediaId) }
                    }

                    currentQueue = activeQueue

                    if (player.playbackState == Player.STATE_ENDED ||
                        player.mediaItemCount == player.currentMediaItemIndex + 1
                    ) {
                        player.seekToNext()
                        requestPlaybackStart()
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.e(e, "Failed to bootstrap auto-queue")
                } finally {
                    if (generation == infiniteQueueGeneration) {
                        infiniteQueueJob = null
                        infiniteQueueLoading.value = false
                    }
                }
            }
    }

    private fun cancelInfiniteQueueBootstrap() {
        infiniteQueueGeneration++
        infiniteQueueJob?.cancel()
        infiniteQueueJob = null
        infiniteQueueLoading.value = false
    }

    fun stopAndClearPlayback(
        clearPersistentState: Boolean = false,
        fadeOut: Boolean = true,
    ) {
        cancelRestoredQueueHydration()
        cancelInfiniteQueueBootstrap()
        suppressAutoPlayback = true
        cancelCrossfade(resetVolume = true, resetPauseAtEnd = true)
        clearAutomix()
        currentQueue = EmptyQueue
        queueTitle = null
        waitingForNetworkConnection.value = false
        currentMediaMetadata.value = null
        val finishStop = {
            player.playWhenReady = false
            player.stop()
            player.clearMediaItems()
            abandonAudioFocus()
            closeAudioEffectSession()
            consecutivePlaybackErr = 0
            if (clearPersistentState) {
                clearPersistedQueueFiles()
            }
        }
        if (fadeOut && ::player.isInitialized && player.isPlaying && !isPlaybackCasted()) {
            // The sound eases down to silence first, so it does not cut off in the
            // middle of a word.
            transportFadeController.fadeOut { finishStop() }
        } else {
            transportFadeController.restoreGain()
            finishStop()
        }
    }

    fun playNext(items: List<MediaItem>) {
        val allowedItems =
            items
                .filterBlockedArtists(blockedArtistIds)
                .filterVideo(hideMusicVideos)
        if (allowedItems.isEmpty()) return
        val joined = togetherSessionState.value as? dev.citali.lunartune.together.TogetherSessionState.Joined
        if (joined?.role is dev.citali.lunartune.together.TogetherRole.Guest) {
            if (!joined.roomState.settings.allowGuestsToAddTracks) {
                return
            }
            val tracks =
                allowedItems.mapNotNull { it.metadata }.map { meta ->
                    dev.citali.lunartune.together.TogetherTrack(
                        id = meta.id,
                        title = meta.title,
                        artists = meta.artists.map { it.name },
                        durationSec = meta.duration,
                        thumbnailUrl = meta.thumbnailUrl,
                    )
                }
            tracks.asReversed().forEach { track ->
                requestTogetherAddTrack(track, dev.citali.lunartune.together.AddTrackMode.PLAY_NEXT)
            }
            return
        }
        suppressAutoPlayback = false
        val insertionIndex = if (player.mediaItemCount == 0) 0 else player.currentMediaItemIndex + 1
        val playNextShuffleOrder =
            if (player.shuffleModeEnabled && player.mediaItemCount > 0) {
                buildPlayNextShuffleOrder(
                    currentIndex = player.currentMediaItemIndex,
                    insertionIndex = insertionIndex,
                    insertionCount = allowedItems.size,
                )
            } else {
                null
            }

        player.addMediaItems(insertionIndex, allowedItems)
        playNextShuffleOrder?.let(localPlayer::setShuffleOrder)
        player.prepare()
    }

    fun moveQueueItemToNext(mediaItemIndex: Int) {
        val currentIndex = player.currentMediaItemIndex
        if (
            player.mediaItemCount < 2 ||
            currentIndex == C.INDEX_UNSET ||
            mediaItemIndex !in 0 until player.mediaItemCount ||
            mediaItemIndex == currentIndex
        ) {
            return
        }

        if (player.shuffleModeEnabled) {
            val shuffledIndices = player.getQueueWindows().map { it.firstPeriodIndex }.toMutableList()
            val sourcePosition = shuffledIndices.indexOf(mediaItemIndex)
            val currentPosition = shuffledIndices.indexOf(currentIndex)
            if (sourcePosition == -1 || currentPosition == -1) return

            val destinationPosition = (currentPosition + 1).coerceAtMost(shuffledIndices.lastIndex)
            if (sourcePosition == destinationPosition) return

            shuffledIndices.move(sourcePosition, destinationPosition)
            localPlayer.setShuffleOrder(
                DefaultShuffleOrder(
                    shuffledIndices.toIntArray(),
                    System.currentTimeMillis(),
                ),
            )
            return
        }

        val destinationIndex = (currentIndex + 1).coerceAtMost(player.mediaItemCount - 1)
        if (mediaItemIndex != destinationIndex) {
            player.moveMediaItem(mediaItemIndex, destinationIndex)
        }
    }

    fun addToQueue(items: List<MediaItem>) {
        val allowedItems =
            items
                .filterBlockedArtists(blockedArtistIds)
                .filterVideo(hideMusicVideos)
        if (allowedItems.isEmpty()) return
        val joined = togetherSessionState.value as? dev.citali.lunartune.together.TogetherSessionState.Joined
        if (joined?.role is dev.citali.lunartune.together.TogetherRole.Guest) {
            if (!joined.roomState.settings.allowGuestsToAddTracks) {
                return
            }
            val tracks =
                allowedItems.mapNotNull { it.metadata }.map { meta ->
                    dev.citali.lunartune.together.TogetherTrack(
                        id = meta.id,
                        title = meta.title,
                        artists = meta.artists.map { it.name },
                        durationSec = meta.duration,
                        thumbnailUrl = meta.thumbnailUrl,
                    )
                }
            tracks.forEach { track ->
                requestTogetherAddTrack(track, dev.citali.lunartune.together.AddTrackMode.ADD_TO_QUEUE)
            }
            return
        }
        suppressAutoPlayback = false
        player.addMediaItems(allowedItems)
        player.prepare()
    }

    fun playFromVoiceSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return
        ensureScopesActive()
        scope.launch(SilentHandler) {
            val mediaItems =
                withContext(Dispatchers.IO) {
                    mediaLibrarySessionCallback.resolveVoiceMediaItems(trimmed)
                }
            if (mediaItems.isEmpty()) return@launch
            playQueue(ListQueue(items = mediaItems))
        }
    }

    fun startTogetherHost(
        port: Int,
        displayName: String,
        settings: dev.citali.lunartune.together.TogetherRoomSettings,
    ) {
        ensureScopesActive()
        scope.launch(SilentHandler) {
            togetherSessionState.value = dev.citali.lunartune.together.TogetherSessionState.Idle
        }

        ioScope.launch(SilentHandler) {
            stopTogetherInternal()
            togetherIsOnlineSession = false

            val localIp = getLocalIpv4Address()
            val sessionId =
                java.util.UUID
                    .randomUUID()
                    .toString()
            val sessionKey =
                java.util.UUID
                    .randomUUID()
                    .toString()
            val joinInfo =
                dev.citali.lunartune.together.TogetherJoinInfo(
                    host = localIp ?: "127.0.0.1",
                    port = port,
                    sessionId = sessionId,
                    sessionKey = sessionKey,
                )
            val joinLink =
                dev.citali.lunartune.together.TogetherLink
                    .encode(joinInfo)

            val server =
                dev.citali.lunartune.together.TogetherServer(
                    scope = ioScope,
                    sessionId = sessionId,
                    sessionKey = sessionKey,
                    hostDisplayName = displayName.trim().ifBlank { getString(R.string.app_name) },
                    initialSettings = settings,
                    hostParticipantId = togetherHostId,
                )

            server.onEvent = { event ->
                ioScope.launch(SilentHandler) {
                    handleTogetherHostEvent(event) { server.currentSettings() }
                }
            }

            server.start(port)
            togetherServer = server
            scheduleTogetherHostInactivityTimeout(sessionId)

            scope.launch(SilentHandler) {
                togetherSessionState.value =
                    dev.citali.lunartune.together.TogetherSessionState.Hosting(
                        sessionId = sessionId,
                        joinLink = joinLink,
                        localAddressHint = localIp,
                        port = port,
                        settings = settings,
                        roomState = null,
                    )
            }

            togetherBroadcastJob =
                ioScope.launch(SilentHandler) {
                    while (togetherServer === server) {
                        if (togetherAuthorityParticipantId == null || togetherAuthorityParticipantId == togetherHostId) {
                            val state = buildTogetherRoomState(sessionId = sessionId, hostId = togetherHostId)
                            server.broadcastRoomState(state)
                            scope.launch(SilentHandler) {
                                val hosting = togetherSessionState.value as? dev.citali.lunartune.together.TogetherSessionState.Hosting
                                if (hosting?.sessionId == sessionId) {
                                    togetherSessionState.value =
                                        hosting.copy(
                                            settings = server.currentSettings(),
                                            roomState =
                                                state.copy(
                                                    participants = server.currentParticipants(),
                                                    settings = server.currentSettings(),
                                                ),
                                        )
                                }
                            }
                        }
                        kotlinx.coroutines.delay(TogetherPlaybackSync.BroadcastIntervalMs)
                    }
                }
        }
    }

    private fun togetherOnlineErrorMessage(t: Throwable): String {
        if (t is dev.citali.lunartune.together.TogetherOnlineApiException) {
            val code = t.statusCode
            return when {
                code == 404 -> getString(R.string.together_session_not_found)
                code != null && code in 500..599 -> getString(R.string.together_server_error)
                else -> t.message ?: getString(R.string.network_unavailable)
            }
        }
        val root = generateSequence(t) { it.cause }.lastOrNull() ?: t
        return when (root) {
            is UnknownHostException -> getString(R.string.together_server_unreachable)
            is ConnectException -> getString(R.string.together_server_unreachable)
            is SocketTimeoutException -> getString(R.string.together_connection_timed_out)
            is javax.net.ssl.SSLHandshakeException -> getString(R.string.together_server_unreachable)
            else -> getString(R.string.network_unavailable)
        }
    }

    fun startTogetherOnlineHost(
        displayName: String,
        settings: dev.citali.lunartune.together.TogetherRoomSettings,
    ) {
        ensureScopesActive()
        scope.launch(SilentHandler) {
            togetherSessionState.value = dev.citali.lunartune.together.TogetherSessionState.Idle
        }

        ioScope.launch(SilentHandler) {
            stopTogetherInternal()
            togetherIsOnlineSession = true

            val baseUrl =
                dev.citali.lunartune.together.TogetherOnlineEndpoint
                    .baseUrlOrNull(dataStore)
            if (baseUrl == null) {
                scope.launch(SilentHandler) {
                    togetherSessionState.value =
                        dev.citali.lunartune.together.TogetherSessionState.Error(
                            message = getString(R.string.together_online_not_configured),
                            recoverable = true,
                        )
                }
                return@launch
            }

            val togetherToken =
                dev.citali.lunartune.BuildConfig.TOGETHER_BEARER_TOKEN
                    .trim()
                    .takeIf { it.isNotBlank() }
            if (togetherToken == null) {
                scope.launch(SilentHandler) {
                    togetherSessionState.value =
                        dev.citali.lunartune.together.TogetherSessionState.Error(
                            message = getString(R.string.together_token_missing),
                            recoverable = true,
                        )
                }
                return@launch
            }

            val api =
                dev.citali.lunartune.together
                    .TogetherOnlineApi(baseUrl = baseUrl, bearerToken = togetherToken)
            val hostName = displayName.trim().ifBlank { getString(R.string.app_name) }

            val created =
                runCatching {
                    api.createSession(
                        hostDisplayName = hostName,
                        settings = settings,
                    )
                }.getOrElse { t ->
                    scope.launch(SilentHandler) {
                        togetherSessionState.value =
                            dev.citali.lunartune.together.TogetherSessionState.Error(
                                message = togetherOnlineErrorMessage(t),
                                recoverable = true,
                            )
                    }
                    reportException(t)
                    return@launch
                }

            val onlineHost =
                dev.citali.lunartune.together.TogetherOnlineHost(
                    externalScope = ioScope,
                    sessionId = created.sessionId,
                    sessionKey = created.hostKey,
                    hostId = togetherHostId,
                    hostDisplayName = hostName,
                    initialSettings = created.settings,
                    clientId = getOrCreateTogetherClientId(),
                    bearerToken = togetherToken,
                )

            onlineHost.onEvent = { event ->
                ioScope.launch(SilentHandler) {
                    handleTogetherHostEvent(event) { onlineHost.currentSettings() }
                }
            }

            togetherOnlineHost = onlineHost
            scheduleTogetherHostInactivityTimeout(created.sessionId) {
                api.endSession(
                    sessionId = created.sessionId,
                    hostKey = created.hostKey,
                )
            }

            scope.launch(SilentHandler) {
                togetherSessionState.value =
                    dev.citali.lunartune.together.TogetherSessionState.HostingOnline(
                        sessionId = created.sessionId,
                        code = created.code,
                        settings = created.settings,
                        roomState = null,
                    )
            }

            val wsUrl =
                dev.citali.lunartune.together.TogetherOnlineEndpoint.onlineWebSocketUrlOrNull(
                    rawWsUrl = created.wsUrl,
                    baseUrl = baseUrl,
                )
            if (wsUrl == null) {
                scope.launch(SilentHandler) {
                    togetherSessionState.value =
                        dev.citali.lunartune.together.TogetherSessionState.Error(
                            message = "Connection failed: Invalid server websocket URL",
                            recoverable = true,
                        )
                }
                ioScope.launch(SilentHandler) { stopTogetherInternal() }
                return@launch
            }

            togetherOnlineConnectJob?.cancel()
            togetherOnlineConnectJob =
                ioScope.launch(SilentHandler) {
                    onlineHost.connect(wsUrl)
                }

            togetherBroadcastJob =
                ioScope.launch(SilentHandler) {
                    while (togetherOnlineHost === onlineHost) {
                        val state =
                            if (togetherAuthorityParticipantId == null || togetherAuthorityParticipantId == togetherHostId) {
                                buildTogetherRoomState(
                                    sessionId = created.sessionId,
                                    hostId = togetherHostId,
                                )
                            } else {
                                null
                            }
                        if (state != null) {
                            onlineHost.broadcastRoomState(state)
                            scope.launch(SilentHandler) {
                                val hosting =
                                    togetherSessionState.value as? dev.citali.lunartune.together.TogetherSessionState.HostingOnline
                                if (hosting?.sessionId == created.sessionId) {
                                    val currentSettings = onlineHost.currentSettings()
                                    togetherSessionState.value =
                                        hosting.copy(
                                            settings = currentSettings,
                                            roomState =
                                                state.copy(
                                                    participants = onlineHost.currentParticipants(),
                                                    settings = currentSettings,
                                                ),
                                        )
                                }
                            }
                        }
                        kotlinx.coroutines.delay(TogetherPlaybackSync.BroadcastIntervalMs)
                    }
                }
        }
    }

    fun joinTogether(
        rawLink: String,
        displayName: String,
    ) {
        ensureScopesActive()
        val joinInfo =
            dev.citali.lunartune.together.TogetherLink
                .decode(rawLink)
        if (joinInfo == null) {
            scope.launch(SilentHandler) {
                togetherSessionState.value =
                    dev.citali.lunartune.together.TogetherSessionState.Error(
                        message = getString(R.string.invalid_link),
                        recoverable = true,
                    )
            }
            return
        }

        scope.launch(SilentHandler) {
            togetherSessionState.value =
                dev.citali.lunartune.together.TogetherSessionState
                    .Joining(joinInfo.toDeepLink())
        }

        ioScope.launch(SilentHandler) {
            stopTogetherInternal()
            togetherIsOnlineSession = false
            val client =
                dev.citali.lunartune.together.TogetherClient(
                    ioScope,
                    clientId = getOrCreateTogetherClientId(),
                )
            togetherClient = client
            togetherClock =
                dev.citali.lunartune.together
                    .TogetherClock()
            togetherSelfParticipantId = null
            togetherLastAppliedQueueHash = null

            togetherClientEventsJob?.cancel()
            togetherClientEventsJob =
                ioScope.launch(SilentHandler) {
                    client.events.collect { event ->
                        when (event) {
                            is dev.citali.lunartune.together.TogetherClientEvent.Welcome -> {
                                togetherSelfParticipantId = event.welcome.participantId
                                scope.launch(SilentHandler) {
                                    val state = togetherSessionState.value
                                    if (state is dev.citali.lunartune.together.TogetherSessionState.Joining) {
                                        val selfName = displayName.trim().ifBlank { getString(R.string.together_role_guest) }
                                        val initial =
                                            dev.citali.lunartune.together.TogetherRoomState(
                                                sessionId = joinInfo.sessionId,
                                                hostId = togetherHostId,
                                                participants =
                                                    listOf(
                                                        dev.citali.lunartune.together.TogetherParticipant(
                                                            id = event.welcome.participantId,
                                                            name = selfName,
                                                            isHost = false,
                                                            isPending = event.welcome.isPending,
                                                            isConnected = true,
                                                        ),
                                                    ),
                                                settings = event.welcome.settings,
                                                queue = emptyList(),
                                                queueHash = "",
                                                currentIndex = 0,
                                                isPlaying = false,
                                                positionMs = 0L,
                                                repeatMode = 0,
                                                shuffleEnabled = false,
                                                sentAtElapsedRealtimeMs = android.os.SystemClock.elapsedRealtime(),
                                            )
                                        togetherSessionState.value =
                                            dev.citali.lunartune.together.TogetherSessionState.Joined(
                                                role = dev.citali.lunartune.together.TogetherRole.Guest,
                                                sessionId = joinInfo.sessionId,
                                                selfParticipantId = event.welcome.participantId,
                                                roomState = initial,
                                            )
                                    }
                                }
                                startTogetherHeartbeat(joinInfo.sessionId, client)
                            }

                            is dev.citali.lunartune.together.TogetherClientEvent.RoomState -> {
                                applyRemoteRoomState(event.state)
                            }

                            is dev.citali.lunartune.together.TogetherClientEvent.HostTransferred -> {
                                handleTogetherClientHostTransferred(event.transfer)
                            }

                            is dev.citali.lunartune.together.TogetherClientEvent.ControlRequested -> {
                                val joined =
                                    togetherSessionState.value as? dev.citali.lunartune.together.TogetherSessionState.Joined
                                if (togetherAuthorityParticipantId == togetherSelfParticipantId &&
                                    joined?.roomState?.settings?.allowGuestsToControlPlayback == true
                                ) {
                                    applyHostControl(event.request.action)
                                }
                            }

                            is dev.citali.lunartune.together.TogetherClientEvent.AddTrackRequested -> {
                                val joined =
                                    togetherSessionState.value as? dev.citali.lunartune.together.TogetherSessionState.Joined
                                if (togetherAuthorityParticipantId == togetherSelfParticipantId &&
                                    joined?.roomState?.settings?.allowGuestsToAddTracks == true
                                ) {
                                    applyHostAddTrack(event.request.track, event.request.mode)
                                }
                            }

                            is dev.citali.lunartune.together.TogetherClientEvent.JoinDecision -> {
                                if (!event.decision.approved) {
                                    scope.launch(SilentHandler) {
                                        togetherSessionState.value =
                                            dev.citali.lunartune.together.TogetherSessionState.Error(
                                                message = getString(R.string.not_allowed),
                                                recoverable = true,
                                            )
                                    }
                                    ioScope.launch(SilentHandler) { stopTogetherInternal() }
                                }
                            }

                            is dev.citali.lunartune.together.TogetherClientEvent.ServerIssue -> {
                                Timber.tag("Together").w("server issue (lan) code=${event.code.orEmpty()} message=${event.message}")
                                when (event.code) {
                                    "GUEST_CONTROL_DISABLED" -> {
                                        showTogetherNotice(event.message, key = "GUEST_CONTROL_DISABLED")
                                        val joined =
                                            togetherSessionState.value as? dev.citali.lunartune.together.TogetherSessionState.Joined
                                        if (joined?.role is dev.citali.lunartune.together.TogetherRole.Guest) {
                                            togetherPendingGuestControl = null
                                            togetherLastSentControlAction = null
                                            scope.launch(SilentHandler) { applyRemoteRoomState(joined.roomState, force = true) }
                                        }
                                    }

                                    "GUEST_ADD_DISABLED" -> {
                                        showTogetherNotice(event.message, key = "GUEST_ADD_DISABLED")
                                    }

                                    "HOST_OFFLINE" -> {
                                        showTogetherNotice(event.message, key = "HOST_OFFLINE")
                                    }

                                    else -> {
                                        scope.launch(SilentHandler) {
                                            togetherSessionState.value =
                                                dev.citali.lunartune.together.TogetherSessionState.Error(
                                                    message = event.message,
                                                    recoverable = true,
                                                )
                                        }
                                        ioScope.launch(SilentHandler) { stopTogetherInternal() }
                                    }
                                }
                            }

                            is dev.citali.lunartune.together.TogetherClientEvent.HeartbeatPong -> {
                                val clock = togetherClock ?: return@collect
                                clock.onPong(
                                    sentAtElapsedMs = event.pong.clientElapsedRealtimeMs,
                                    receivedAtElapsedMs = event.receivedAtElapsedRealtimeMs,
                                    serverElapsedMs = event.pong.serverElapsedRealtimeMs,
                                )
                            }

                            is dev.citali.lunartune.together.TogetherClientEvent.Error -> {
                                scope.launch(SilentHandler) {
                                    togetherSessionState.value =
                                        dev.citali.lunartune.together.TogetherSessionState.Error(
                                            message = event.message,
                                            recoverable = true,
                                        )
                                }
                                ioScope.launch(SilentHandler) { stopTogetherInternal() }
                            }

                            dev.citali.lunartune.together.TogetherClientEvent.Disconnected -> {
                                val current = togetherSessionState.value
                                if (current is dev.citali.lunartune.together.TogetherSessionState.Idle) return@collect
                                scope.launch(SilentHandler) {
                                    val currentState = togetherSessionState.value
                                    togetherSessionState.value =
                                        dev.citali.lunartune.together.TogetherSessionState.Error(
                                            message =
                                                if (currentState is dev.citali.lunartune.together.TogetherSessionState.Joined &&
                                                    currentState.role is dev.citali.lunartune.together.TogetherRole.Guest
                                                ) {
                                                    getString(R.string.together_host_left_session)
                                                } else {
                                                    getString(R.string.network_unavailable)
                                                },
                                            recoverable = true,
                                        )
                                }
                                ioScope.launch(SilentHandler) { stopTogetherInternal() }
                            }
                        }
                    }
                }

            client.connect(joinInfo, displayName.trim().ifBlank { getString(R.string.together_role_guest) })
        }
    }

    fun joinTogetherOnline(
        code: String,
        displayName: String,
    ) {
        ensureScopesActive()
        val trimmedCode = code.trim()
        if (trimmedCode.isBlank()) {
            scope.launch(SilentHandler) {
                togetherSessionState.value =
                    dev.citali.lunartune.together.TogetherSessionState.Error(
                        message = getString(R.string.invalid_code),
                        recoverable = true,
                    )
            }
            return
        }

        scope.launch(SilentHandler) {
            togetherSessionState.value =
                dev.citali.lunartune.together.TogetherSessionState
                    .JoiningOnline(trimmedCode)
        }

        ioScope.launch(SilentHandler) {
            stopTogetherInternal()
            togetherIsOnlineSession = true

            val baseUrl =
                dev.citali.lunartune.together.TogetherOnlineEndpoint
                    .baseUrlOrNull(dataStore)
            if (baseUrl == null) {
                scope.launch(SilentHandler) {
                    togetherSessionState.value =
                        dev.citali.lunartune.together.TogetherSessionState.Error(
                            message = getString(R.string.together_online_not_configured),
                            recoverable = true,
                        )
                }
                return@launch
            }

            val togetherToken =
                dev.citali.lunartune.BuildConfig.TOGETHER_BEARER_TOKEN
                    .trim()
                    .takeIf { it.isNotBlank() }
            if (togetherToken == null) {
                scope.launch(SilentHandler) {
                    togetherSessionState.value =
                        dev.citali.lunartune.together.TogetherSessionState.Error(
                            message = getString(R.string.together_token_missing),
                            recoverable = true,
                        )
                }
                return@launch
            }

            val api =
                dev.citali.lunartune.together
                    .TogetherOnlineApi(baseUrl = baseUrl, bearerToken = togetherToken)
            val resolved =
                runCatching { api.resolveCode(trimmedCode) }
                    .getOrElse { t ->
                        scope.launch(SilentHandler) {
                            togetherSessionState.value =
                                dev.citali.lunartune.together.TogetherSessionState.Error(
                                    message = togetherOnlineErrorMessage(t),
                                    recoverable = true,
                                )
                        }
                        reportException(t)
                        return@launch
                    }

            val client =
                dev.citali.lunartune.together.TogetherClient(
                    ioScope,
                    clientId = getOrCreateTogetherClientId(),
                    bearerToken = togetherToken,
                )
            togetherClient = client
            togetherClock =
                dev.citali.lunartune.together
                    .TogetherClock()
            togetherSelfParticipantId = null
            togetherLastAppliedQueueHash = null

            togetherClientEventsJob?.cancel()
            togetherClientEventsJob =
                ioScope.launch(SilentHandler) {
                    client.events.collect { event ->
                        when (event) {
                            is dev.citali.lunartune.together.TogetherClientEvent.Welcome -> {
                                togetherSelfParticipantId = event.welcome.participantId
                                scope.launch(SilentHandler) {
                                    val state = togetherSessionState.value
                                    if (state is dev.citali.lunartune.together.TogetherSessionState.JoiningOnline) {
                                        val selfName = displayName.trim().ifBlank { getString(R.string.together_role_guest) }
                                        val initial =
                                            dev.citali.lunartune.together.TogetherRoomState(
                                                sessionId = resolved.sessionId,
                                                hostId = togetherHostId,
                                                participants =
                                                    listOf(
                                                        dev.citali.lunartune.together.TogetherParticipant(
                                                            id = event.welcome.participantId,
                                                            name = selfName,
                                                            isHost = false,
                                                            isPending = event.welcome.isPending,
                                                            isConnected = true,
                                                        ),
                                                    ),
                                                settings = event.welcome.settings,
                                                queue = emptyList(),
                                                queueHash = "",
                                                currentIndex = 0,
                                                isPlaying = false,
                                                positionMs = 0L,
                                                repeatMode = 0,
                                                shuffleEnabled = false,
                                                sentAtElapsedRealtimeMs = android.os.SystemClock.elapsedRealtime(),
                                            )
                                        togetherSessionState.value =
                                            dev.citali.lunartune.together.TogetherSessionState.Joined(
                                                role = dev.citali.lunartune.together.TogetherRole.Guest,
                                                sessionId = resolved.sessionId,
                                                selfParticipantId = event.welcome.participantId,
                                                roomState = initial,
                                            )
                                    }
                                }
                                startTogetherHeartbeat(resolved.sessionId, client)
                            }

                            is dev.citali.lunartune.together.TogetherClientEvent.RoomState -> {
                                applyRemoteRoomState(event.state)
                            }

                            is dev.citali.lunartune.together.TogetherClientEvent.HostTransferred -> {
                                handleTogetherClientHostTransferred(event.transfer)
                            }

                            is dev.citali.lunartune.together.TogetherClientEvent.ControlRequested -> {
                                val joined =
                                    togetherSessionState.value as? dev.citali.lunartune.together.TogetherSessionState.Joined
                                if (togetherAuthorityParticipantId == togetherSelfParticipantId &&
                                    joined?.roomState?.settings?.allowGuestsToControlPlayback == true
                                ) {
                                    applyHostControl(event.request.action)
                                }
                            }

                            is dev.citali.lunartune.together.TogetherClientEvent.AddTrackRequested -> {
                                val joined =
                                    togetherSessionState.value as? dev.citali.lunartune.together.TogetherSessionState.Joined
                                if (togetherAuthorityParticipantId == togetherSelfParticipantId &&
                                    joined?.roomState?.settings?.allowGuestsToAddTracks == true
                                ) {
                                    applyHostAddTrack(event.request.track, event.request.mode)
                                }
                            }

                            is dev.citali.lunartune.together.TogetherClientEvent.JoinDecision -> {
                                if (!event.decision.approved) {
                                    scope.launch(SilentHandler) {
                                        togetherSessionState.value =
                                            dev.citali.lunartune.together.TogetherSessionState.Error(
                                                message = getString(R.string.not_allowed),
                                                recoverable = true,
                                            )
                                    }
                                    ioScope.launch(SilentHandler) { stopTogetherInternal() }
                                }
                            }

                            is dev.citali.lunartune.together.TogetherClientEvent.ServerIssue -> {
                                Timber.tag("Together").w("server issue (online) code=${event.code.orEmpty()} message=${event.message}")
                                when (event.code) {
                                    "GUEST_CONTROL_DISABLED" -> {
                                        showTogetherNotice(event.message, key = "GUEST_CONTROL_DISABLED")
                                        val joined =
                                            togetherSessionState.value as? dev.citali.lunartune.together.TogetherSessionState.Joined
                                        if (joined?.role is dev.citali.lunartune.together.TogetherRole.Guest) {
                                            togetherPendingGuestControl = null
                                            togetherLastSentControlAction = null
                                            scope.launch(SilentHandler) { applyRemoteRoomState(joined.roomState, force = true) }
                                        }
                                    }

                                    "GUEST_ADD_DISABLED" -> {
                                        showTogetherNotice(event.message, key = "GUEST_ADD_DISABLED")
                                    }

                                    "HOST_OFFLINE" -> {
                                        showTogetherNotice(event.message, key = "HOST_OFFLINE")
                                    }

                                    else -> {
                                        scope.launch(SilentHandler) {
                                            togetherSessionState.value =
                                                dev.citali.lunartune.together.TogetherSessionState.Error(
                                                    message = event.message,
                                                    recoverable = true,
                                                )
                                        }
                                        ioScope.launch(SilentHandler) { stopTogetherInternal() }
                                    }
                                }
                            }

                            is dev.citali.lunartune.together.TogetherClientEvent.HeartbeatPong -> {
                                val clock = togetherClock ?: return@collect
                                clock.onPong(
                                    sentAtElapsedMs = event.pong.clientElapsedRealtimeMs,
                                    receivedAtElapsedMs = event.receivedAtElapsedRealtimeMs,
                                    serverElapsedMs = event.pong.serverElapsedRealtimeMs,
                                )
                            }

                            is dev.citali.lunartune.together.TogetherClientEvent.Error -> {
                                scope.launch(SilentHandler) {
                                    togetherSessionState.value =
                                        dev.citali.lunartune.together.TogetherSessionState.Error(
                                            message = event.message,
                                            recoverable = true,
                                        )
                                }
                                ioScope.launch(SilentHandler) { stopTogetherInternal() }
                            }

                            dev.citali.lunartune.together.TogetherClientEvent.Disconnected -> {
                                val current = togetherSessionState.value
                                if (current is dev.citali.lunartune.together.TogetherSessionState.Idle) return@collect
                                scope.launch(SilentHandler) {
                                    val currentState = togetherSessionState.value
                                    togetherSessionState.value =
                                        dev.citali.lunartune.together.TogetherSessionState.Error(
                                            message =
                                                if (currentState is dev.citali.lunartune.together.TogetherSessionState.Joined &&
                                                    currentState.role is dev.citali.lunartune.together.TogetherRole.Guest
                                                ) {
                                                    getString(R.string.together_host_left_session)
                                                } else {
                                                    getString(R.string.network_unavailable)
                                                },
                                            recoverable = true,
                                        )
                                }
                                ioScope.launch(SilentHandler) { stopTogetherInternal() }
                            }
                        }
                    }
                }

            val wsUrl =
                dev.citali.lunartune.together.TogetherOnlineEndpoint.onlineWebSocketUrlOrNull(
                    rawWsUrl = resolved.wsUrl,
                    baseUrl = baseUrl,
                )
            if (wsUrl == null) {
                scope.launch(SilentHandler) {
                    togetherSessionState.value =
                        dev.citali.lunartune.together.TogetherSessionState.Error(
                            message = "Connection failed: Invalid server websocket URL",
                            recoverable = true,
                        )
                }
                ioScope.launch(SilentHandler) { stopTogetherInternal() }
                return@launch
            }

            client.connect(
                wsUrl = wsUrl,
                sessionId = resolved.sessionId,
                sessionKey = resolved.guestKey,
                displayName = displayName.trim().ifBlank { getString(R.string.together_role_guest) },
            )
        }
    }

    fun leaveTogether() {
        ensureScopesActive()
        scope.launch(SilentHandler) {
            togetherSessionState.value = dev.citali.lunartune.together.TogetherSessionState.Idle
        }
        ioScope.launch(SilentHandler) { stopTogetherInternal() }
    }

    fun updateTogetherSettings(settings: dev.citali.lunartune.together.TogetherRoomSettings) {
        val server = togetherServer
        val onlineHost = togetherOnlineHost
        if (server == null && onlineHost == null) return
        ioScope.launch(SilentHandler) {
            server?.updateSettings(settings)
            onlineHost?.updateSettings(settings)
        }
    }

    fun approveTogetherParticipant(
        participantId: String,
        approved: Boolean,
    ) {
        val server = togetherServer
        val onlineHost = togetherOnlineHost
        if (server == null && onlineHost == null) return
        ioScope.launch(SilentHandler) {
            server?.approveParticipant(participantId, approved)
            onlineHost?.approveParticipant(participantId, approved)
        }
    }

    fun kickTogetherParticipant(
        participantId: String,
        reason: String? = null,
    ) {
        val onlineHost = togetherOnlineHost ?: return
        ioScope.launch(SilentHandler) {
            onlineHost.kickParticipant(participantId, reason)
        }
    }

    fun banTogetherParticipant(
        participantId: String,
        reason: String? = null,
    ) {
        val onlineHost = togetherOnlineHost ?: return
        ioScope.launch(SilentHandler) {
            onlineHost.banParticipant(participantId, reason)
        }
    }

    fun transferTogetherHostOwnership(participantId: String) {
        val targetId = participantId.trim()
        if (targetId.isBlank() || targetId == togetherHostId || targetId == togetherSelfParticipantId) return
        val server = togetherServer
        val onlineHost = togetherOnlineHost
        val client = togetherClient
        val joined = togetherSessionState.value as? dev.citali.lunartune.together.TogetherSessionState.Joined
        ioScope.launch(SilentHandler) {
            when {
                server != null -> {
                    server.transferHostOwnership(targetId)
                }

                onlineHost != null -> {
                    onlineHost.transferHostOwnership(targetId)
                }

                joined?.role is dev.citali.lunartune.together.TogetherRole.Host && client != null -> {
                    client.transferHostOwnership(joined.sessionId, targetId)
                }
            }
        }
    }

    fun requestTogetherControl(action: dev.citali.lunartune.together.ControlAction) {
        val client =
            togetherClient ?: run {
                showTogetherNotice(getString(R.string.network_unavailable), key = "TOGETHER_CLIENT_MISSING")
                return
            }
        val state = togetherSessionState.value as? dev.citali.lunartune.together.TogetherSessionState.Joined ?: return
        if (state.role !is dev.citali.lunartune.together.TogetherRole.Guest) return
        if (!state.roomState.settings.allowGuestsToControlPlayback) {
            Timber.tag("Together").i("control blocked locally (disabled) action=${action::class.java.simpleName}")
            showTogetherNotice(getString(R.string.not_allowed), key = "GUEST_CONTROL_DISABLED_LOCAL")
            return
        }
        val now = android.os.SystemClock.elapsedRealtime()
        val lastAction = togetherLastSentControlAction
        val lastAt = togetherLastSentControlAtElapsedMs
        if (lastAction == action && now - lastAt < 350L) return
        togetherLastSentControlAction = action
        togetherLastSentControlAtElapsedMs = now

        val timeout = if (togetherIsOnlineSession) 5000L else 2000L
        togetherPendingGuestControl =
            when (action) {
                dev.citali.lunartune.together.ControlAction.Play -> {
                    TogetherPendingGuestControl(desiredIsPlaying = true, requestedAtElapsedMs = now, expiresAtElapsedMs = now + timeout)
                }

                dev.citali.lunartune.together.ControlAction.Pause -> {
                    TogetherPendingGuestControl(desiredIsPlaying = false, requestedAtElapsedMs = now, expiresAtElapsedMs = now + timeout)
                }

                is dev.citali.lunartune.together.ControlAction.SeekToIndex -> {
                    TogetherPendingGuestControl(
                        desiredIndex = action.index.coerceAtLeast(0),
                        requestedAtElapsedMs = now,
                        expiresAtElapsedMs =
                            now + timeout,
                    )
                }

                is dev.citali.lunartune.together.ControlAction.SeekToTrack -> {
                    TogetherPendingGuestControl(
                        desiredTrackId = action.trackId.trim().ifBlank { null },
                        requestedAtElapsedMs = now,
                        expiresAtElapsedMs = now + timeout,
                    )
                }

                else -> {
                    togetherPendingGuestControl
                }
            }
        client.requestControl(state.sessionId, action)
    }

    fun requestTogetherAddTrack(
        track: dev.citali.lunartune.together.TogetherTrack,
        mode: dev.citali.lunartune.together.AddTrackMode,
    ) {
        val client = togetherClient ?: return
        val state = togetherSessionState.value as? dev.citali.lunartune.together.TogetherSessionState.Joined ?: return
        if (state.role !is dev.citali.lunartune.together.TogetherRole.Guest) return
        if (!state.roomState.settings.allowGuestsToAddTracks) {
            Timber.tag("Together").i("add blocked locally (disabled) mode=$mode trackId=${track.id}")
            showTogetherNotice(getString(R.string.not_allowed), key = "GUEST_ADD_DISABLED_LOCAL")
            return
        }
        client.requestAddTrack(state.sessionId, track, mode)
    }

    private suspend fun handleTogetherHostEvent(
        event: dev.citali.lunartune.together.TogetherServerEvent,
        currentSettings: suspend () -> dev.citali.lunartune.together.TogetherRoomSettings,
    ) {
        when (event) {
            is dev.citali.lunartune.together.TogetherServerEvent.ControlRequested -> {
                val settings = currentSettings()
                if (!settings.allowGuestsToControlPlayback) return
                applyHostControl(event.request.action)
            }

            is dev.citali.lunartune.together.TogetherServerEvent.AddTrackRequested -> {
                val settings = currentSettings()
                if (!settings.allowGuestsToAddTracks) return
                applyHostAddTrack(event.request.track, event.request.mode)
            }

            is dev.citali.lunartune.together.TogetherServerEvent.ParticipantJoined -> {
                val participant = event.participant
                if (!participant.isHost && !participant.isPending) {
                    togetherParticipantNames[participant.id] = participant.name
                    cancelTogetherHostInactivityTimeout()
                    showTogetherParticipantNotification(participant.name, joined = true)
                }
            }

            is dev.citali.lunartune.together.TogetherServerEvent.ParticipantLeft -> {
                val participantName =
                    togetherParticipantNames.remove(event.participantId)
                        ?: return
                showTogetherParticipantNotification(participantName, joined = false)
                if (togetherParticipantNames.isEmpty()) {
                    val sessionId =
                        when (val state = togetherSessionState.value) {
                            is dev.citali.lunartune.together.TogetherSessionState.Hosting -> {
                                state.sessionId
                            }

                            is dev.citali.lunartune.together.TogetherSessionState.HostingOnline -> {
                                state.sessionId
                            }

                            is dev.citali.lunartune.together.TogetherSessionState.Joined -> {
                                state.sessionId.takeIf {
                                    state.role is dev.citali.lunartune.together.TogetherRole.Host
                                }
                            }

                            else -> {
                                null
                            }
                        }
                    if (sessionId != null) {
                        scheduleTogetherHostInactivityTimeout(sessionId)
                    }
                }
            }

            is dev.citali.lunartune.together.TogetherServerEvent.HostTransferred -> {
                val currentState = togetherSessionState.value
                val sessionId =
                    when (currentState) {
                        is dev.citali.lunartune.together.TogetherSessionState.Hosting -> currentState.sessionId
                        is dev.citali.lunartune.together.TogetherSessionState.HostingOnline -> currentState.sessionId
                        is dev.citali.lunartune.together.TogetherSessionState.Joined -> currentState.sessionId
                        else -> null
                    }
                if (event.participantId == togetherHostId &&
                    togetherParticipantNames.isEmpty() &&
                    sessionId != null
                ) {
                    scheduleTogetherHostInactivityTimeout(sessionId)
                } else {
                    cancelTogetherHostInactivityTimeout()
                    togetherHostInactivityEndSession = null
                }
                handleTogetherHostTransferred(event.participantId)
            }

            is dev.citali.lunartune.together.TogetherServerEvent.RoomStateReceived -> {
                if (event.state.hostId != togetherHostId) {
                    togetherSelfParticipantId = togetherHostId
                    applyRemoteRoomState(event.state, force = true)
                }
            }

            is dev.citali.lunartune.together.TogetherServerEvent.Error -> {
                val current = togetherSessionState.value
                if (current is dev.citali.lunartune.together.TogetherSessionState.Idle) return
                togetherSessionState.value =
                    dev.citali.lunartune.together.TogetherSessionState.Error(
                        message = event.message,
                        recoverable = true,
                    )
                ioScope.launch(SilentHandler) { stopTogetherInternal() }
            }

            else -> {
                Unit
            }
        }
    }

    private suspend fun applyHostControl(action: dev.citali.lunartune.together.ControlAction) {
        withContext(Dispatchers.Main) {
            when (action) {
                dev.citali.lunartune.together.ControlAction.Play -> {
                    if (!player.playWhenReady) {
                        player.prepare()
                        player.playWhenReady = true
                    }
                }

                dev.citali.lunartune.together.ControlAction.Pause -> {
                    if (player.playWhenReady) {
                        player.playWhenReady = false
                    }
                }

                is dev.citali.lunartune.together.ControlAction.SeekTo -> {
                    player.seekTo(action.positionMs.coerceAtLeast(0L))
                    player.prepare()
                }

                dev.citali.lunartune.together.ControlAction.SkipNext -> {
                    if (player.hasNextMediaItem()) {
                        player.seekToNext()
                        player.prepare()
                        player.playWhenReady = true
                    }
                }

                dev.citali.lunartune.together.ControlAction.SkipPrevious -> {
                    if (player.hasPreviousMediaItem()) {
                        player.seekToPrevious()
                        player.prepare()
                        player.playWhenReady = true
                    }
                }

                is dev.citali.lunartune.together.ControlAction.SeekToTrack -> {
                    val trackId = action.trackId.trim()
                    if (trackId.isNotBlank()) {
                        val idx =
                            player.mediaItems.indexOfFirst {
                                val metaId = it.metadata?.id
                                it.mediaId == trackId || metaId == trackId
                            }
                        if (idx >= 0 && idx < player.mediaItemCount) {
                            player.seekTo(idx, action.positionMs.coerceAtLeast(0L))
                            player.prepare()
                        }
                    }
                }

                is dev.citali.lunartune.together.ControlAction.SeekToIndex -> {
                    val idx = action.index.coerceAtLeast(0)
                    if (idx < player.mediaItemCount) {
                        player.seekTo(idx, action.positionMs.coerceAtLeast(0L))
                        player.prepare()
                    }
                }

                is dev.citali.lunartune.together.ControlAction.SetRepeatMode -> {
                    if (player.repeatMode != action.repeatMode) {
                        player.repeatMode = action.repeatMode
                    }
                }

                is dev.citali.lunartune.together.ControlAction.SetShuffleEnabled -> {
                    if (player.shuffleModeEnabled != action.shuffleEnabled) {
                        player.shuffleModeEnabled = action.shuffleEnabled
                    }
                }
            }
        }
    }

    private suspend fun applyHostAddTrack(
        track: dev.citali.lunartune.together.TogetherTrack,
        mode: dev.citali.lunartune.together.AddTrackMode,
    ) {
        val mediaItem = track.toMediaMetadata().toMediaItem()
        withContext(Dispatchers.Main) {
            when (mode) {
                dev.citali.lunartune.together.AddTrackMode.PLAY_NEXT -> playNext(listOf(mediaItem))
                dev.citali.lunartune.together.AddTrackMode.ADD_TO_QUEUE -> addToQueue(listOf(mediaItem))
            }
        }
    }

    private suspend fun buildTogetherRoomState(
        sessionId: String,
        hostId: String,
    ): dev.citali.lunartune.together.TogetherRoomState =
        withContext(Dispatchers.Main) {
            val tracks =
                player.mediaItems.mapNotNull { it.metadata }.map { meta ->
                    dev.citali.lunartune.together.TogetherTrack(
                        id = meta.id,
                        title = meta.title,
                        artists = meta.artists.map { it.name },
                        durationSec = meta.duration,
                        thumbnailUrl = meta.thumbnailUrl,
                    )
                }

            val queueHash =
                dev.citali.lunartune.utils
                    .md5(tracks.joinToString(separator = "|") { it.id })

            dev.citali.lunartune.together.TogetherRoomState(
                sessionId = sessionId,
                hostId = hostId,
                settings =
                    dev.citali.lunartune.together
                        .TogetherRoomSettings(),
                participants = emptyList(),
                queue = tracks,
                queueHash = queueHash,
                currentIndex = player.currentMediaItemIndex.coerceAtLeast(0),
                isPlaying = player.playWhenReady && player.playbackState != Player.STATE_ENDED,
                positionMs = player.currentPosition.coerceAtLeast(0L),
                repeatMode = player.repeatMode,
                shuffleEnabled = player.shuffleModeEnabled,
                sentAtElapsedRealtimeMs = android.os.SystemClock.elapsedRealtime(),
            )
        }

    private fun markTogetherHostParticipant(
        state: dev.citali.lunartune.together.TogetherRoomState,
        hostId: String,
    ): dev.citali.lunartune.together.TogetherRoomState =
        state.copy(
            hostId = hostId,
            participants =
                state.participants.map { participant ->
                    participant.copy(isHost = participant.id == hostId)
                },
        )

    private fun handleTogetherHostTransferred(participantId: String) {
        togetherAuthorityParticipantId = participantId
        if (participantId != togetherHostId) {
            togetherSelfParticipantId = togetherHostId
        }
        scope.launch(SilentHandler) {
            when (val current = togetherSessionState.value) {
                is dev.citali.lunartune.together.TogetherSessionState.Hosting -> {
                    val roomState = current.roomState?.let { markTogetherHostParticipant(it, participantId) }
                    togetherSessionState.value =
                        dev.citali.lunartune.together.TogetherSessionState.Joined(
                            role =
                                if (participantId == togetherHostId) {
                                    dev.citali.lunartune.together.TogetherRole.Host
                                } else {
                                    dev.citali.lunartune.together.TogetherRole.Guest
                                },
                            sessionId = current.sessionId,
                            selfParticipantId = togetherHostId,
                            roomState =
                                roomState
                                    ?: dev.citali.lunartune.together.TogetherRoomState(
                                        sessionId = current.sessionId,
                                        hostId = participantId,
                                    ),
                        )
                }

                is dev.citali.lunartune.together.TogetherSessionState.HostingOnline -> {
                    val roomState = current.roomState?.let { markTogetherHostParticipant(it, participantId) }
                    togetherSessionState.value =
                        dev.citali.lunartune.together.TogetherSessionState.Joined(
                            role =
                                if (participantId == togetherHostId) {
                                    dev.citali.lunartune.together.TogetherRole.Host
                                } else {
                                    dev.citali.lunartune.together.TogetherRole.Guest
                                },
                            sessionId = current.sessionId,
                            selfParticipantId = togetherHostId,
                            roomState =
                                roomState
                                    ?: dev.citali.lunartune.together.TogetherRoomState(
                                        sessionId = current.sessionId,
                                        hostId = participantId,
                                    ),
                        )
                }

                is dev.citali.lunartune.together.TogetherSessionState.Joined -> {
                    togetherSessionState.value =
                        current.copy(
                            role =
                                if (current.selfParticipantId == participantId) {
                                    dev.citali.lunartune.together.TogetherRole.Host
                                } else {
                                    dev.citali.lunartune.together.TogetherRole.Guest
                                },
                            roomState = markTogetherHostParticipant(current.roomState, participantId),
                        )
                }

                else -> {
                    Unit
                }
            }
        }
    }

    private fun handleTogetherClientHostTransferred(transfer: dev.citali.lunartune.together.HostTransferred) {
        val participantId = transfer.participantId
        handleTogetherHostTransferred(participantId)
        val client = togetherClient ?: return
        if (participantId != togetherSelfParticipantId) return
        startTogetherAuthorityBroadcast(transfer.sessionId, participantId, client)
    }

    private fun startTogetherAuthorityBroadcast(
        sessionId: String,
        participantId: String,
        client: dev.citali.lunartune.together.TogetherClient,
    ) {
        togetherBroadcastJob?.cancel()
        togetherBroadcastJob =
            ioScope.launch(SilentHandler) {
                while (togetherClient === client && togetherAuthorityParticipantId == participantId) {
                    val state = buildTogetherRoomState(sessionId = sessionId, hostId = participantId)
                    client.sendRoomState(state)
                    kotlinx.coroutines.delay(TogetherPlaybackSync.BroadcastIntervalMs)
                }
            }
    }

    private suspend fun applyRemoteRoomState(
        state: dev.citali.lunartune.together.TogetherRoomState,
        force: Boolean = false,
    ) {
        val pid = togetherSelfParticipantId ?: return
        val now = android.os.SystemClock.elapsedRealtime()

        val pending = togetherPendingGuestControl
        if (force) {
            togetherPendingGuestControl = null
        } else if (pending != null) {
            val currentTrackId = state.queue.getOrNull(state.currentIndex.coerceAtLeast(0))?.id
            val mismatch =
                (pending.desiredIsPlaying != null && state.isPlaying != pending.desiredIsPlaying) ||
                    (pending.desiredIndex != null && state.currentIndex != pending.desiredIndex) ||
                    (pending.desiredTrackId != null && currentTrackId != pending.desiredTrackId)
            if (now >= pending.expiresAtElapsedMs) {
                if ((pending.desiredIndex != null || pending.desiredTrackId != null) &&
                    now - pending.requestedAtElapsedMs >= 1200L &&
                    mismatch
                ) {
                    showTogetherNotice(getString(R.string.together_song_change_failed), key = "GUEST_SEEK_TIMEOUT")
                }
                togetherPendingGuestControl = null
            } else {
                if (mismatch) return
                togetherPendingGuestControl = null
            }
        }

        val sentAt = state.sentAtElapsedRealtimeMs
        if (TogetherPlaybackSync.isStaleRoomState(
                sentAtElapsedRealtimeMs = sentAt,
                lastAppliedSentAtElapsedRealtimeMs = togetherLastAppliedRoomStateSentAtElapsedMs,
                force = force,
            )
        ) {
            return
        }

        val targetPos =
            TogetherPlaybackSync.targetPositionMs(
                state = state,
                isOnlineSession = togetherIsOnlineSession,
                clockSnapshot = if (togetherIsOnlineSession) null else togetherClock?.snapshot(),
                nowElapsedRealtimeMs = now,
            )

        withContext(Dispatchers.Main) {
            togetherApplyingRemote = true
            togetherSuppressEchoUntilElapsedMs =
                TogetherPlaybackSync.echoSuppressionUntil(
                    android.os.SystemClock.elapsedRealtime(),
                )
            try {
                val desiredItems = state.queue.map { it.toMediaMetadata().toMediaItem() }
                val desiredIds = state.queue.map { it.id }
                val desiredHash = state.queueHash
                val localIds = player.mediaItems.mapNotNull { it.metadata?.id ?: it.mediaId }.filter { it.isNotBlank() }
                val localHash =
                    if (localIds.isEmpty()) {
                        ""
                    } else {
                        dev.citali.lunartune.utils
                            .md5(localIds.joinToString(separator = "|"))
                    }
                val needsRebuild =
                    TogetherPlaybackSync.needsQueueRebuild(
                        desiredHash = desiredHash,
                        desiredIds = desiredIds,
                        localHash = localHash,
                        localIds = localIds,
                    )

                if (desiredItems.isNotEmpty() && needsRebuild) {
                    togetherLastAppliedQueueHash = desiredHash.ifBlank { localHash }
                    val startIndex = state.currentIndex.coerceIn(0, desiredItems.lastIndex)
                    suppressAutoPlayback = false
                    currentQueue =
                        dev.citali.lunartune.playback.queues.ListQueue(
                            title = getString(R.string.music_player),
                            items = desiredItems,
                            startIndex = startIndex,
                            position = targetPos,
                        )
                    queueTitle = null
                    player.setMediaItems(desiredItems, startIndex, targetPos)
                    player.prepare()
                    player.repeatMode = state.repeatMode
                    player.shuffleModeEnabled = state.shuffleEnabled
                    player.playWhenReady = state.isPlaying
                    togetherLastRemoteAppliedIndex = startIndex
                } else {
                    val index =
                        if (player.mediaItemCount > 0) {
                            state.currentIndex.coerceIn(0, player.mediaItemCount - 1)
                        } else {
                            0
                        }
                    val indexChanged = player.mediaItemCount > 0 && index != player.currentMediaItemIndex

                    if (indexChanged) {
                        if (player.repeatMode != state.repeatMode) player.repeatMode = state.repeatMode
                        if (player.shuffleModeEnabled != state.shuffleEnabled) player.shuffleModeEnabled = state.shuffleEnabled
                        player.seekTo(index, targetPos)
                        player.prepare()
                        player.playWhenReady = state.isPlaying
                    } else {
                        val playbackStateChanged = player.playWhenReady != state.isPlaying
                        if (player.repeatMode != state.repeatMode) player.repeatMode = state.repeatMode
                        if (player.shuffleModeEnabled != state.shuffleEnabled) player.shuffleModeEnabled = state.shuffleEnabled
                        if (playbackStateChanged) player.playWhenReady = state.isPlaying
                        val shouldSeekForDrift =
                            TogetherPlaybackSync.shouldSeekForDrift(
                                currentPositionMs = player.currentPosition,
                                targetPositionMs = targetPos,
                                isPlaying = state.isPlaying,
                                isOnlineSession = togetherIsOnlineSession,
                            )
                        if (shouldSeekForDrift || (playbackStateChanged && !state.isPlaying)) {
                            player.seekTo(targetPos)
                            player.prepare()
                        }
                    }
                    togetherLastRemoteAppliedIndex = index
                }
                togetherLastRemoteAppliedPlayWhenReady = state.isPlaying
                togetherLastAppliedRoomStateSentAtElapsedMs = sentAt

                togetherSessionState.value =
                    dev.citali.lunartune.together.TogetherSessionState.Joined(
                        role = dev.citali.lunartune.together.TogetherRole.Guest,
                        sessionId = state.sessionId,
                        selfParticipantId = pid,
                        roomState = state,
                    )
            } finally {
                togetherApplyingRemote = false
            }
        }
    }

    private fun startTogetherHeartbeat(
        sessionId: String,
        client: dev.citali.lunartune.together.TogetherClient,
    ) {
        togetherHeartbeatJob?.cancel()
        togetherHeartbeatJob =
            ioScope.launch(SilentHandler) {
                var pingId = 0L
                while (togetherClient === client) {
                    val now = android.os.SystemClock.elapsedRealtime()
                    client.sendHeartbeat(sessionId = sessionId, pingId = pingId++, clientElapsedRealtimeMs = now)
                    kotlinx.coroutines.delay(2000)
                }
            }
    }

    private suspend fun stopTogetherInternal() {
        cancelTogetherHostInactivityTimeout()
        togetherHostInactivityEndSession = null

        togetherBroadcastJob?.cancel()
        togetherBroadcastJob = null

        togetherOnlineConnectJob?.cancel()
        togetherOnlineConnectJob = null

        togetherClientEventsJob?.cancel()
        togetherClientEventsJob = null

        togetherHeartbeatJob?.cancel()
        togetherHeartbeatJob = null

        togetherClock = null
        togetherSelfParticipantId = null
        togetherAuthorityParticipantId = null
        togetherParticipantNames.clear()
        togetherLastAppliedQueueHash = null
        togetherIsOnlineSession = false
        togetherApplyingRemote = false
        togetherSuppressEchoUntilElapsedMs = 0L
        togetherLastAppliedRoomStateSentAtElapsedMs = 0L
        togetherLastRemoteAppliedPlayWhenReady = null
        togetherLastRemoteAppliedIndex = -1
        togetherLastSentControlAtElapsedMs = 0L
        togetherLastSentControlAction = null
        togetherPendingGuestControl = null

        try {
            togetherClient?.disconnect()
        } catch (_: Exception) {
        }
        togetherClient?.close()
        togetherClient = null

        try {
            togetherOnlineHost?.disconnect()
        } catch (_: Exception) {
        }
        togetherOnlineHost?.close()
        togetherOnlineHost = null

        try {
            togetherServer?.stop()
        } catch (_: Exception) {
        }
        togetherServer = null
    }

    private fun dev.citali.lunartune.together.TogetherTrack.toMediaMetadata(): dev.citali.lunartune.models.MediaMetadata =
        dev.citali.lunartune.models.MediaMetadata(
            id = id,
            title = title,
            artists =
                artists.map { name ->
                    dev.citali.lunartune.models.MediaMetadata
                        .Artist(id = null, name = name)
                },
            duration = durationSec,
            thumbnailUrl = thumbnailUrl,
            album = null,
            setVideoId = null,
            explicit = false,
            liked = false,
            likedDate = null,
            inLibrary = null,
        )

    private fun getLocalIpv4Address(): String? =
        runCatching {
            java.net.NetworkInterface
                .getNetworkInterfaces()
                .toList()
                .asSequence()
                .filter { it.isUp && !it.isLoopback }
                .flatMap { it.inetAddresses.toList().asSequence() }
                .filterIsInstance<java.net.Inet4Address>()
                .map { it.hostAddress }
                .firstOrNull { it.isNotBlank() && it != "127.0.0.1" }
        }.getOrNull()

    private fun toggleLibrary() {
        database.query {
            currentSong.value?.let {
                update(it.song.toggleLibrary())
            }
        }
    }

    fun toggleLike() {
        val mediaMetadata = currentMediaMetadata.value ?: return
        ioScope.launch {
            try {
                val song =
                    toggleLikeMutex.withLock {
                        database.withTransaction {
                            val currentSongEntity =
                                getSongById(mediaMetadata.id)
                                    ?: run {
                                        insert(mediaMetadata) {
                                            it.copy(isLocal = mediaMetadata.id.isLocalMediaId())
                                        }
                                        getSongById(mediaMetadata.id)
                                    }
                                    ?: return@withTransaction null
                            currentSongEntity.song.toggleLike().also(::update)
                        }
                    } ?: return@launch

                syncUtils.likeSong(song)

                // Check if auto-download on like is enabled and the song is now liked
                if (!song.isLocal && dataStore.get(AutoDownloadOnLikeKey, false) && song.liked) {
                    // Trigger download for the liked song
                    val downloadRequest =
                        androidx.media3.exoplayer.offline.DownloadRequest
                            .Builder(song.id, song.id.toUri())
                            .setCustomCacheKey(song.id)
                            .setData(song.title.toByteArray())
                            .build()
                    androidx.media3.exoplayer.offline.DownloadService.sendAddDownload(
                        this@MusicService,
                        ExoDownloadService::class.java,
                        downloadRequest,
                        false,
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                reportException(error)
            }
        }
    }

    fun toggleStartRadio() {
        startRadioSeamlessly()
    }

    private fun decodeBandLevelsMb(raw: String?): List<Int> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { EqualizerJson.json.decodeFromString<List<Int>>(raw) }.getOrNull() ?: emptyList()
    }

    private fun encodeBandLevelsMb(levelsMb: List<Int>): String =
        runCatching {
            EqualizerJson.json.encodeToString(levelsMb)
        }.getOrNull().orEmpty()

    private fun readEqSettingsFromPrefs(prefs: Preferences): EqSettings {
        val levels = decodeBandLevelsMb(prefs[EqualizerBandLevelsMbKey])
        return EqSettings(
            enabled = prefs[EqualizerEnabledKey] ?: false,
            bandLevelsMb = levels,
            outputGainEnabled = prefs[EqualizerOutputGainEnabledKey] ?: false,
            outputGainMb = prefs[EqualizerOutputGainMbKey] ?: 0,
            bassBoostEnabled = prefs[EqualizerBassBoostEnabledKey] ?: false,
            bassBoostStrength = (prefs[EqualizerBassBoostStrengthKey] ?: 0).coerceIn(0, 1000),
            virtualizerEnabled = prefs[EqualizerVirtualizerEnabledKey] ?: false,
            virtualizerStrength = (prefs[EqualizerVirtualizerStrengthKey] ?: 0).coerceIn(0, 1000),
            autoHeadroomEnabled = prefs[EqualizerAutoHeadroomEnabledKey] ?: false,
        )
    }

    fun applyEqFlatPreset() {
        ioScope.launch {
            val caps = eqCapabilities.value
            val bandCount =
                caps?.bandCount ?: equalizer?.let { readAudioEffectValue("equalizer band count") { it.numberOfBands.toInt() } } ?: 0
            val encoded = encodeBandLevelsMb(List(bandCount.coerceAtLeast(0)) { 0 })
            dataStore.edit { prefs ->
                prefs[EqualizerEnabledKey] = true
                prefs[EqualizerBandLevelsMbKey] = encoded
                prefs[EqualizerSelectedProfileIdKey] = "flat"
            }
        }
    }

    fun applySystemEqPreset(presetIndex: Int) {
        scope.launch {
            ensureAudioEffects(localPlayer.audioSessionId)
            val eq = equalizer ?: return@launch
            val maxPreset = readAudioEffectValue("equalizer preset count") { eq.numberOfPresets.toInt() } ?: 0
            if (presetIndex !in 0 until maxPreset) return@launch

            runCatching { eq.usePreset(presetIndex.toShort()) }.getOrNull() ?: return@launch

            val bandCount = readAudioEffectValue("equalizer band count") { eq.numberOfBands.toInt() } ?: 0
            val levels =
                (0 until bandCount).map { band ->
                    readAudioEffectValue("equalizer band level for band $band") {
                        eq.getBandLevel(band.toShort()).toInt()
                    } ?: 0
                }

            val encoded = encodeBandLevelsMb(levels)
            if (encoded.isBlank()) return@launch

            ioScope.launch {
                dataStore.edit { prefs ->
                    prefs[EqualizerEnabledKey] = true
                    prefs[EqualizerBandLevelsMbKey] = encoded
                    prefs[EqualizerSelectedProfileIdKey] = "system:$presetIndex"
                }
            }
        }
    }

    private fun resampleLevelsByIndex(
        levelsMb: List<Int>,
        targetCount: Int,
    ): List<Int> {
        if (targetCount <= 0) return emptyList()
        if (levelsMb.isEmpty()) return List(targetCount) { 0 }
        if (levelsMb.size == targetCount) return levelsMb
        if (targetCount == 1) return listOf(levelsMb.sum() / levelsMb.size)

        val lastIndex = levelsMb.lastIndex.toFloat().coerceAtLeast(1f)
        return List(targetCount) { i ->
            val pos = i.toFloat() * lastIndex / (targetCount - 1).toFloat()
            val lo =
                kotlin.math
                    .floor(pos)
                    .toInt()
                    .coerceIn(0, levelsMb.lastIndex)
            val hi =
                kotlin.math
                    .ceil(pos)
                    .toInt()
                    .coerceIn(0, levelsMb.lastIndex)
            val t = (pos - lo.toFloat()).coerceIn(0f, 1f)
            val a = levelsMb[lo]
            val b = levelsMb[hi]
            (a + ((b - a) * t)).toInt()
        }
    }

    private inline fun <T> readAudioEffectValue(
        operation: String,
        block: () -> T,
    ): T? =
        runCatching(block)
            .onFailure { error ->
                Timber.tag("MusicService").w(error, "Audio effect query failed: %s", operation)
            }.getOrNull()

    private fun updateEqCapabilitiesFromEffect(eq: Equalizer) {
        val bandCount = readAudioEffectValue("equalizer band count") { eq.numberOfBands.toInt().coerceAtLeast(0) } ?: 0
        val range = readAudioEffectValue("equalizer band range") { eq.bandLevelRange }
        val minMb = range?.getOrNull(0)?.toInt() ?: -1500
        val maxMb = range?.getOrNull(1)?.toInt() ?: 1500
        val center =
            (0 until bandCount).map { band ->
                (
                    readAudioEffectValue("equalizer center frequency for band $band") {
                        eq.getCenterFreq(band.toShort())
                    } ?: 0
                ) / 1000
            }
        val presetCount = readAudioEffectValue("equalizer preset count") { eq.numberOfPresets.toInt().coerceAtLeast(0) } ?: 0
        val presets =
            (0 until presetCount).map { idx ->
                readAudioEffectValue("equalizer preset name for preset $idx") {
                    eq.getPresetName(idx.toShort()).toString()
                } ?: "Preset ${idx + 1}"
            }
        val capabilities =
            EqCapabilities(
                bandCount = bandCount,
                minBandLevelMb = minMb,
                maxBandLevelMb = maxMb,
                centerFreqHz = center,
                systemPresets = presets,
            )
        eqCapabilities.value = capabilities
        equalizerPlaybackController.updateCapabilities(capabilities)
    }

    private fun releaseAudioEffectInstances() {
        audioEffectsSessionId = null
        try {
            equalizer?.release()
        } catch (_: Exception) {
        }
        try {
            bassBoost?.release()
        } catch (_: Exception) {
        }
        try {
            virtualizer?.release()
        } catch (_: Exception) {
        }
        try {
            loudnessEnhancer?.release()
        } catch (_: Exception) {
        }
        equalizer = null
        bassBoost = null
        virtualizer = null
        loudnessEnhancer = null
        eqCapabilities.value = null
        equalizerPlaybackController.updateCapabilities(null)
    }

    private fun releaseAudioEffects() {
        audioEffectsInitializationJob?.cancel()
        audioEffectsInitializationJob = null
        releaseAudioEffectInstances()
    }

    private fun ensureAudioEffects(sessionId: Int) {
        if (sessionId <= 0) return
        if (audioEffectsSessionId == sessionId && equalizer != null) return

        audioEffectsInitializationJob?.cancel()
        audioEffectsInitializationJob = null
        if (initializeAudioEffects(sessionId)) return

        audioEffectsInitializationJob =
            scope.launch {
                repeat(AUDIO_EFFECT_INITIALIZATION_MAX_ATTEMPTS - 1) {
                    delay(AUDIO_EFFECT_INITIALIZATION_RETRY_DELAY_MS)
                    if (localPlayer.audioSessionId != sessionId || !shouldKeepAudioEffectSessionOpen()) {
                        return@launch
                    }
                    if (initializeAudioEffects(sessionId)) return@launch
                }
            }
    }

    private fun initializeAudioEffects(sessionId: Int): Boolean {
        releaseAudioEffectInstances()
        audioEffectsSessionId = sessionId

        equalizer = createAudioEffect("Equalizer", sessionId) { Equalizer(0, sessionId) }
        bassBoost = createAudioEffect("BassBoost", sessionId) { BassBoost(0, sessionId) }
        virtualizer = createAudioEffect("Virtualizer", sessionId) { Virtualizer(0, sessionId) }
        loudnessEnhancer = createAudioEffect("LoudnessEnhancer", sessionId) { LoudnessEnhancer(sessionId) }

        equalizer?.let(::updateEqCapabilitiesFromEffect)
        applyEqSettingsToEffects(desiredEqSettings.value)
        return equalizer != null
    }

    private inline fun <T> createAudioEffect(
        name: String,
        sessionId: Int,
        factory: () -> T,
    ): T? =
        runCatching(factory)
            .onFailure { error ->
                Timber.tag(TAG).w(error, "%s initialization failed for audio session %d", name, sessionId)
            }.getOrNull()

    private fun applyEqSettingsToEffects(settings: EqSettings) {
        val eq = equalizer ?: return
        val caps = eqCapabilities.value
        val bandCount = caps?.bandCount ?: readAudioEffectValue("equalizer band count") { eq.numberOfBands.toInt() } ?: 0
        val minMb =
            caps?.minBandLevelMb ?: readAudioEffectValue("equalizer minimum band level") { eq.bandLevelRange.getOrNull(0)?.toInt() }
                ?: -1500
        val maxMb =
            caps?.maxBandLevelMb ?: readAudioEffectValue("equalizer maximum band level") { eq.bandLevelRange.getOrNull(1)?.toInt() } ?: 1500

        val levels = resampleLevelsByIndex(settings.bandLevelsMb, bandCount)
        runCatching { eq.enabled = settings.enabled }

        for (band in 0 until bandCount) {
            val levelMb = levels.getOrNull(band)?.coerceIn(minMb, maxMb) ?: 0
            runCatching { eq.setBandLevel(band.toShort(), levelMb.toShort()) }
        }

        bassBoost?.let { bb ->
            runCatching { bb.enabled = settings.enabled && settings.bassBoostEnabled }
            runCatching { bb.setStrength(settings.bassBoostStrength.toShort()) }
        }

        virtualizer?.let { v ->
            runCatching { v.enabled = settings.enabled && settings.virtualizerEnabled }
            runCatching { v.setStrength(settings.virtualizerStrength.toShort()) }
        }

        loudnessEnhancer?.let { le ->
            val automaticHeadroomMb = -(levels.maxOrNull()?.coerceAtLeast(0) ?: 0)
            val gainMb =
                when {
                    settings.autoHeadroomEnabled -> automaticHeadroomMb
                    settings.outputGainEnabled -> settings.outputGainMb.coerceIn(-1500, 1500)
                    else -> 0
                }
            runCatching { le.setTargetGain(gainMb) }
            runCatching { le.enabled = settings.enabled && (settings.autoHeadroomEnabled || settings.outputGainEnabled) }
        }
    }

    private fun shouldKeepAudioEffectSessionOpen(): Boolean {
        val playbackState = localPlayer.playbackState
        return playbackState == Player.STATE_BUFFERING || playbackState == Player.STATE_READY
    }

    private fun reconcileAudioEffectSession() {
        if (!shouldKeepAudioEffectSessionOpen()) {
            closeAudioEffectSession()
            return
        }

        val sessionId = localPlayer.audioSessionId
        if (sessionId > 0) {
            rebindAudioEffectSession(sessionId)
        }
    }

    private fun openAudioEffectSession() {
        if (isAudioEffectSessionOpened) return
        val sessionId = localPlayer.audioSessionId
        if (sessionId <= 0) return
        isAudioEffectSessionOpened = true
        openedAudioSessionId = sessionId
        ensureAudioEffects(sessionId)
        sendOpenAudioEffectSessionBroadcast(sessionId)
    }

    private fun closeAudioEffectSession() {
        if (!isAudioEffectSessionOpened) return
        isAudioEffectSessionOpened = false
        val sessionId = openedAudioSessionId ?: localPlayer.audioSessionId
        openedAudioSessionId = null
        releaseAudioEffects()
        if (sessionId <= 0) return
        sendCloseAudioEffectSessionBroadcast(sessionId)
    }

    private fun rebindAudioEffectSession(newSessionId: Int) {
        if (newSessionId <= 0 || !shouldKeepAudioEffectSessionOpen()) return
        val oldSessionId = openedAudioSessionId
        if (!isAudioEffectSessionOpened) {
            openAudioEffectSession()
            return
        }
        if (oldSessionId == newSessionId) {
            ensureAudioEffects(newSessionId)
            return
        }

        if (oldSessionId != null && oldSessionId > 0) {
            sendCloseAudioEffectSessionBroadcast(oldSessionId)
        }
        openedAudioSessionId = newSessionId
        ensureAudioEffects(newSessionId)
        sendOpenAudioEffectSessionBroadcast(newSessionId)
    }

    private fun sendOpenAudioEffectSessionBroadcast(sessionId: Int) {
        sendBroadcast(
            Intent(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION).apply {
                putExtra(AudioEffect.EXTRA_AUDIO_SESSION, sessionId)
                putExtra(AudioEffect.EXTRA_PACKAGE_NAME, packageName)
                putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
            },
        )
    }

    private fun sendCloseAudioEffectSessionBroadcast(sessionId: Int) {
        sendBroadcast(
            Intent(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION).apply {
                putExtra(AudioEffect.EXTRA_AUDIO_SESSION, sessionId)
                putExtra(AudioEffect.EXTRA_PACKAGE_NAME, packageName)
            },
        )
    }

    private fun historyThresholdMs(): Long =
        (runCatching { dataStore[HistoryDuration] }.getOrNull() ?: HISTORY_DURATION_DEFAULT)
            .coerceIn(HISTORY_DURATION_MIN, HISTORY_DURATION_MAX)
            .toLong() * 1000L

    private fun currentHistoryPlayedMs(nowElapsedMs: Long = android.os.SystemClock.elapsedRealtime()): Long {
        val runningPlayMs =
            currentHistoryStartedAtElapsedMs
                ?.let { (nowElapsedMs - it).coerceAtLeast(0L) }
                ?: 0L
        return currentHistoryAccumulatedPlayMs + runningPlayMs
    }

    private fun flushCurrentHistoryPlayedTime(nowElapsedMs: Long = android.os.SystemClock.elapsedRealtime()) {
        currentHistoryAccumulatedPlayMs = currentHistoryPlayedMs(nowElapsedMs)
        currentHistoryStartedAtElapsedMs = null
    }

    private fun updatePendingHistoryFinalization(
        mediaId: String,
        sessionToken: Long,
        result: ImmediateHistoryResult,
    ) {
        val pendingSessions = pendingHistoryFinalizations[mediaId] ?: return
        val index = pendingSessions.indexOfFirst { it.sessionToken == sessionToken }
        if (index == -1) return

        val existing = pendingSessions[index]
        pendingSessions[index] =
            existing.copy(
                eventId = result.eventId ?: existing.eventId,
                remoteRegistered = existing.remoteRegistered || result.remoteRegistered,
            )
    }

    private fun enqueueCurrentHistorySessionForFinalization() {
        val mediaId = currentHistoryMediaId ?: return
        if (currentHistorySessionQueued) return

        pendingHistoryFinalizations
            .getOrPut(mediaId) { mutableListOf() }
            .add(
                PendingHistoryFinalization(
                    sessionToken = currentHistorySessionToken,
                    eventId = currentHistoryEventId,
                    remoteRegistered = currentHistoryRemoteRegistered,
                ),
            )
        currentHistorySessionQueued = true
    }

    private fun popPendingHistoryFinalization(mediaId: String): PendingHistoryFinalization? {
        val pendingSessions = pendingHistoryFinalizations[mediaId] ?: return null
        val pending = pendingSessions.firstOrNull() ?: return null
        pendingSessions.removeAt(0)
        if (pendingSessions.isEmpty()) {
            pendingHistoryFinalizations.remove(mediaId)
        }
        return pending
    }

    private fun beginHistorySession(
        mediaId: String?,
        forceNew: Boolean = false,
    ) {
        val normalizedMediaId = mediaId?.trim()?.takeIf { it.isNotEmpty() }
        if (!forceNew && currentHistoryMediaId == normalizedMediaId && currentHistorySessionToken != 0L) {
            updateHistoryTrackingPlaybackState()
            return
        }

        historyThresholdJob?.cancel()
        historyThresholdJob = null
        flushCurrentHistoryPlayedTime()
        enqueueCurrentHistorySessionForFinalization()

        currentHistorySessionToken = ++nextHistorySessionToken
        currentHistoryMediaId = normalizedMediaId
        currentHistoryAccumulatedPlayMs = 0L
        currentHistoryStartedAtElapsedMs = null
        currentHistoryEventId = null
        currentHistoryRemoteRegistered = false
        currentHistoryImmediateAttempted = false
        currentHistorySessionQueued = false

        updateHistoryTrackingPlaybackState()
    }

    private fun updateHistoryTrackingPlaybackState() {
        val mediaId = currentHistoryMediaId
        if (mediaId == null || currentHistorySessionQueued) {
            historyThresholdJob?.cancel()
            historyThresholdJob = null
            currentHistoryStartedAtElapsedMs = null
            return
        }

        if (player.isPlaying) {
            if (currentHistoryStartedAtElapsedMs == null) {
                currentHistoryStartedAtElapsedMs = android.os.SystemClock.elapsedRealtime()
            }
        } else {
            flushCurrentHistoryPlayedTime()
        }

        syncHistoryThresholdJob()
    }

    private fun syncHistoryThresholdJob() {
        historyThresholdJob?.cancel()
        historyThresholdJob = null

        val mediaId = currentHistoryMediaId ?: return
        if (currentHistorySessionQueued) return
        if (dataStore.get(PauseListenHistoryKey, false)) return
        if (currentHistoryEventId != null && currentHistoryRemoteRegistered) return

        val thresholdMs = historyThresholdMs()
        val playedMs = currentHistoryPlayedMs()
        if (playedMs >= thresholdMs) {
            if (!currentHistoryImmediateAttempted) {
                maybeRecordCurrentPlaybackHistory()
            }
            return
        }
        if (!player.isPlaying) return

        historyThresholdJob =
            scope.launch {
                delay((thresholdMs - playedMs).coerceAtLeast(0L))
                maybeRecordCurrentPlaybackHistory()
            }
    }

    private fun maybeRecordCurrentPlaybackHistory() {
        val mediaId = currentHistoryMediaId ?: return
        if (currentHistorySessionQueued) return
        if (dataStore.get(PauseListenHistoryKey, false)) return

        val thresholdMs = historyThresholdMs()
        val playedMs = currentHistoryPlayedMs()
        if (playedMs < thresholdMs) {
            syncHistoryThresholdJob()
            return
        }

        val sessionToken = currentHistorySessionToken
        if (historyRecordingJobs.containsKey(sessionToken)) return
        currentHistoryImmediateAttempted = true

        val eventIdSnapshot = currentHistoryEventId
        val remoteRegisteredSnapshot = currentHistoryRemoteRegistered
        val mediaMetadataSnapshot = player.currentMetadata?.takeIf { it.id == mediaId }

        val deferred =
            scope.async {
                withContext(Dispatchers.IO) {
                    val resolvedEventId =
                        eventIdSnapshot
                            ?: insertPlaybackHistoryEvent(
                                mediaId = mediaId,
                                playTimeMs = playedMs,
                                mediaMetadata = mediaMetadataSnapshot,
                            )
                    val remoteRegistered = remoteRegisteredSnapshot || registerRemotePlaybackHistory(mediaId)
                    ImmediateHistoryResult(
                        eventId = resolvedEventId,
                        remoteRegistered = remoteRegistered,
                    )
                }
            }

        historyRecordingJobs[sessionToken] = deferred
        scope.launch {
            val result =
                runCatching { deferred.await() }
                    .onFailure(::reportException)
                    .getOrNull()

            historyRecordingJobs.remove(sessionToken)

            if (result != null) {
                if (currentHistorySessionToken == sessionToken &&
                    !currentHistorySessionQueued &&
                    currentHistoryMediaId == mediaId
                ) {
                    currentHistoryEventId = result.eventId ?: currentHistoryEventId
                    currentHistoryRemoteRegistered = currentHistoryRemoteRegistered || result.remoteRegistered
                } else {
                    updatePendingHistoryFinalization(mediaId, sessionToken, result)
                }
            }

            syncHistoryThresholdJob()
        }
    }

    private suspend fun insertPlaybackHistoryEvent(
        mediaId: String,
        playTimeMs: Long,
        mediaMetadata: dev.citali.lunartune.models.MediaMetadata?,
    ): Long? =
        try {
            database.withTransaction {
                if (song(mediaId).first() == null && mediaMetadata != null) {
                    insert(mediaMetadata)
                }

                insert(
                    Event(
                        songId = mediaId,
                        timestamp = LocalDateTime.now(),
                        playTime = playTimeMs,
                    ),
                ).takeIf { it > 0L }
            }
        } catch (_: SQLException) {
            null
        } catch (throwable: Throwable) {
            reportException(throwable)
            null
        }

    private suspend fun registerRemotePlaybackHistory(mediaId: String): Boolean {
        if (database
                .song(mediaId)
                .first()
                ?.song
                ?.isLocal == true
        ) {
            return false
        }

        suspend fun registerTracking(playbackTrackingUrl: String): Boolean =
            YouTube
                .registerPlayback(
                    playlistId = null,
                    playbackTracking = playbackTrackingUrl,
                ).onFailure { throwable ->
                    if (throwable is CancellationException) {
                        throw throwable
                    }
                    Timber.tag("MusicService").w(
                        throwable,
                        "Failed to register remote playback history for %s",
                        mediaId,
                    )
                }.onSuccess {
                    YouTube.notifyHistorySynced()
                }.isSuccess

        remotePlaybackTrackingUrlCache[mediaId]?.let { cachedPlaybackTrackingUrl ->
            if (registerTracking(cachedPlaybackTrackingUrl)) {
                return true
            }
            remotePlaybackTrackingUrlCache.remove(mediaId, cachedPlaybackTrackingUrl)
        }

        val remotePlaybackTracking =
            retryWithoutPlaybackLoginContext {
                YTPlayerUtils.playerResponseForMetadata(mediaId)
            }.onFailure { throwable ->
                if (throwable is CancellationException) {
                    throw throwable
                }
                when (throwable) {
                    is YTPlayerUtils.InvalidPlaybackLoginContextException -> {
                        promptLoginRecovery(mediaId, throwable.targetUrl)
                    }

                    is YTPlayerUtils.LoginRequiredForPlaybackException -> {
                        Timber.tag("MusicService").w(
                            throwable,
                            "Playback confirmation is required before refreshing remote playback tracking for %s",
                            mediaId,
                        )
                    }

                    else -> {
                        Timber.tag("MusicService").w(
                            throwable,
                            "Failed to refresh remote playback tracking for %s",
                            mediaId,
                        )
                    }
                }
            }.getOrNull()
                ?.playbackTracking

        val refreshedPlaybackTrackingUrl = remotePlaybackTracking?.remotePlaybackTrackingUrl()
        if (refreshedPlaybackTrackingUrl != null) {
            remotePlaybackTrackingUrlCache[mediaId] = refreshedPlaybackTrackingUrl
            return registerTracking(refreshedPlaybackTrackingUrl)
        }

        return false
    }

    override fun onMediaItemTransition(
        mediaItem: MediaItem?,
        reason: Int,
    ) {
        super.onMediaItemTransition(mediaItem, reason)

        if (sleepTimer.pauseWhenSongEnd) {
            pauseFromSleepTimer()
            return
        }

        crossfadeSuppressedMediaId = null

        beginHistorySession(mediaItem?.mediaId, forceNew = true)

        val currentIndex = player.currentMediaItemIndex
        val queue = player.mediaItems.map { it.metadata }
        if (queue.any { it != null }) {
            lyricsPreloadManager?.onSongChanged(currentIndex, queue)
        }

        val joined = togetherSessionState.value as? dev.citali.lunartune.together.TogetherSessionState.Joined
        if (joined?.role is dev.citali.lunartune.together.TogetherRole.Guest &&
            reason == Player.MEDIA_ITEM_TRANSITION_REASON_SEEK
        ) {
            if (!joined.roomState.settings.allowGuestsToControlPlayback) {
                scope.launch(SilentHandler) { applyRemoteRoomState(joined.roomState, force = true) }
                return
            }
            val now = android.os.SystemClock.elapsedRealtime()
            val index = player.currentMediaItemIndex.coerceAtLeast(0)
            val isEcho =
                isTogetherApplyingRemote() ||
                    (now < togetherSuppressEchoUntilElapsedMs && togetherLastRemoteAppliedIndex == index)
            if (!isEcho) {
                val trackId = (mediaItem?.metadata ?: player.currentMetadata)?.id?.trim().orEmpty()
                requestTogetherControl(
                    if (trackId.isBlank()) {
                        dev.citali.lunartune.together.ControlAction.SeekToIndex(
                            index = index,
                            positionMs = player.currentPosition.coerceAtLeast(0L),
                        )
                    } else {
                        dev.citali.lunartune.together.ControlAction.SeekToTrack(
                            trackId = trackId,
                            positionMs = player.currentPosition.coerceAtLeast(0L),
                        )
                    },
                )
            }
        }

        val timelineEmpty = player.currentTimeline.isEmpty || player.mediaItemCount == 0 || player.currentMediaItem == null
        currentMediaMetadata.value = if (timelineEmpty) null else (mediaItem?.metadata ?: player.currentMetadata)

        widgetUpdater.update()

        scrobbleManager?.onSongStop()

        if (!timelineEmpty &&
            dataStore.get(AutoLoadMoreKey, true) &&
            reason != Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT &&
            player.repeatMode == REPEAT_MODE_OFF
        ) {
            // No redundant seeding update check.
        }

        // Auto-load more from queue if available
        if (!suppressAutoPlayback &&
            !timelineEmpty &&
            dataStore.get(AutoLoadMoreKey, true) &&
            reason != Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT &&
            player.mediaItemCount - player.currentMediaItemIndex <= 5 &&
            currentQueue.hasNextPage() &&
            player.repeatMode == REPEAT_MODE_OFF
        ) {
            scope.launch(SilentHandler) {
                val mediaItems =
                    currentQueue
                        .nextPage()
                        .filterPlaybackContent(
                            hideExplicit = dataStore.get(HideExplicitKey, false),
                            hideVideo = dataStore.get(HideVideoKey, false),
                        )
                if (player.playbackState != STATE_IDLE) {
                    player.addMediaItems(mediaItems.drop(1))
                } else {
                    requestDiscordSync(
                        reason = "player_idle_after_queue_extension",
                        force = true,
                    )
                }
            }
        }

        if (!suppressAutoPlayback &&
            !timelineEmpty &&
            dataStore.get(AutoLoadMoreKey, true) &&
            reason != Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT &&
            player.repeatMode == REPEAT_MODE_OFF &&
            player.mediaItemCount - player.currentMediaItemIndex <= 3 &&
            !currentQueue.hasNextPage()
        ) {
            onInfiniteQueueEnabled()
        }

        if (player.playWhenReady && player.playbackState == Player.STATE_READY) {
            scrobbleManager?.onSongStart(player.currentMetadata, duration = player.duration)
        }

        bufferingSinceMs = 0L
        bufferingStallRecoveryTracker.onMediaItemChanged(mediaItem?.mediaId)

        scope.launch {
            val shouldSave = withContext(Dispatchers.IO) { dataStore.get(PersistentQueueKey, true) }
            if (shouldSave) {
                saveQueueToDisk()
            }
        }
        ensurePresenceManager()
        if (!isCrossfading) {
            scheduleCrossfade()
        }
        if (player.playbackState == Player.STATE_READY) {
            prefetchNextMediaItemStream()
        } else {
            nextMediaItemPrefetchJob?.cancel()
            nextMediaItemPrefetchJob = null
        }
    }

    /**
     * Resolve the next queue item's YouTube stream URL in the background so skip/next
     * can hit [playbackUrlCache] instead of waiting on Innertube.
     */
    private fun prefetchNextMediaItemStream() {
        if (player.mediaItemCount == 0 || player.currentTimeline.isEmpty) return
        val nextIndex = player.nextMediaItemIndex
        if (nextIndex == C.INDEX_UNSET || nextIndex < 0 || nextIndex >= player.mediaItemCount) return
        prefetchMediaItemStream(player.getMediaItemAt(nextIndex).mediaId)
    }

    /**
     * Warm [playbackUrlCache] for a media id that is about to be played.
     *
     * This is the whole point of the developer-options fast-start path. Without a warm
     * entry, resolvePlaybackDataSpec has to block the loading thread on a full InnerTube
     * round trip (signature timestamp, PoToken, client fallback) before the first byte of
     * audio can be fetched. With one, the same prepare is a cache hit.
     *
     * No URL lifetime is extended here - the entry is written with the expiry the server
     * gave us and re-validated by the usual STREAM_URL_EXPIRY_SAFETY_MS check - so this
     * cannot on its own cause a 2004.
     */
    private fun prefetchMediaItemStream(rawMediaId: String) {
        val mediaId = rawMediaId.trim().takeIf { it.isNotBlank() } ?: return
        if (mediaId.isLocalMediaId()) return
        val authFingerprint = YTPlayerUtils.currentStreamCacheFingerprint()
        if (playbackUrlCache[mediaId]?.isValidFor(authFingerprint) == true) return
        if (isLowDataModeActive()) return
        if (mediaId in prefetchingMediaIds) return

        // Only one job is kept for bookkeeping, but an in-flight resolve is deliberately
        // NOT cancelled when the queue moves on: it is keyed by media id, so a late result
        // is still a cache hit if the user comes back, and cancelling a nearly-finished
        // request just means paying for it twice.
        prefetchingMediaIds += mediaId
        nextMediaItemPrefetchJob =
            scope.launch(Dispatchers.IO + SilentHandler) {
                try {
                    runCatching {
                        val lowData = isLowDataModeActive()
                        val result =
                            retryWithoutPlaybackLoginContext {
                                YTPlayerUtils.playerResponseForPlayback(
                                    mediaId,
                                    audioQuality = if (lowData) AudioQuality.LOW else audioQuality,
                                    connectivityManager = connectivityManager,
                                    preferredStreamClient = preferredStreamClient,
                                    networkMetered = lowData,
                                )
                            }
                        result.onSuccess { playbackData ->
                            if (lowData) return@onSuccess
                            persistResolvedPlaybackFormat(mediaId, playbackData)
                            playbackUrlCache[mediaId] =
                                AuthScopedCacheValue(
                                    url = playbackData.streamUrl,
                                    expiresAtMs =
                                        System.currentTimeMillis() +
                                            (playbackData.streamExpiresInSeconds.coerceAtLeast(1) * 1000L),
                                    authFingerprint = playbackData.authFingerprint,
                                )
                        }
                    }.onFailure { error ->
                        if (error is CancellationException) throw error
                        Timber.tag(TAG).d(error, "Prefetch failed for %s", mediaId)
                    }
                } finally {
                    prefetchingMediaIds -= mediaId
                }
            }
    }

    private fun isCurrentPlaybackItemLocal(currentMediaMetadata: MediaMetadata): Boolean =
        currentSong.value?.song?.isLocal == true ||
            currentMediaMetadata.id.trim().isLocalMediaId() ||
            player.currentMediaItem
                ?.localConfiguration
                ?.uri
                ?.shouldBypassPlayerCache() == true

    override fun onPlaybackStateChanged(
        @Player.State playbackState: Int,
    ) {
        super.onPlaybackStateChanged(playbackState)

        updateHistoryTrackingPlaybackState()
        if (playbackState == Player.STATE_IDLE && !player.playWhenReady) {
            // The player was stopped, so a muted output waiting for an audio that is
            // never going to come has to be given back. A player that is on its way
            // to play is left alone: its audio is still to come.
            transportFadeController.onAudioStartAbandoned()
        } else if (playbackState == Player.STATE_READY && !player.playWhenReady) {
            transportFadeController.onAudioStartAbandoned()
        }
        if (playbackState == Player.STATE_ENDED || playbackState == Player.STATE_IDLE) {
            enqueueCurrentHistorySessionForFinalization()
            if (!isCrossfading || playbackState == Player.STATE_IDLE) {
                cancelCrossfade(resetVolume = true, resetPauseAtEnd = true)
            }
            if (playbackState == Player.STATE_ENDED &&
                !suppressAutoPlayback &&
                dataStore.get(AutoLoadMoreKey, true) &&
                player.repeatMode == REPEAT_MODE_OFF &&
                player.currentMediaItem != null
            ) {
                onInfiniteQueueEnabled()
            }
        } else if (playbackState == Player.STATE_READY) {
            bufferingSinceMs = 0L
            scheduleCrossfade()
            prefetchNextMediaItemStream()
        }

        widgetUpdater.update()
        widgetUpdater.updateProgressTracking()

        scope.launch {
            val shouldSave = withContext(Dispatchers.IO) { dataStore.get(PersistentQueueKey, true) }
            if (shouldSave) {
                saveQueueToDisk()
            }
        }
    }

    override fun onPlayWhenReadyChanged(
        playWhenReady: Boolean,
        reason: Int,
    ) {
        super.onPlayWhenReadyChanged(playWhenReady, reason)
        secondaryCrossfadePlayer?.let { secondaryPlayer ->
            if (isCrossfading) {
                val isEndOfOutgoingItemPause =
                    !playWhenReady &&
                        reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM &&
                        localPlayer.pauseAtEndOfMediaItems
                if (!isEndOfOutgoingItemPause) {
                    crossfadePlaybackRequested = playWhenReady
                    secondaryPlayer.playWhenReady = crossfadePlaybackRequested
                    if (crossfadePlaybackRequested) {
                        secondaryPlayer.play()
                    } else {
                        secondaryPlayer.pause()
                    }
                } else if (!crossfadeHandoffInProgress) {
                    secondaryPlayer.playWhenReady = crossfadePlaybackRequested
                    if (crossfadePlaybackRequested) {
                        secondaryPlayer.play()
                    }
                }
            }
        }
        if (playWhenReady && !isCrossfading) {
            scheduleCrossfade()
        } else if (!playWhenReady && !isCrossfading) {
            crossfadeTriggerJob?.cancel()
            crossfadeTriggerJob = null
            localPlayer.pauseAtEndOfMediaItems = false
            releaseSecondaryCrossfadePlayer()
        }
    }

    override fun onPlaybackParametersChanged(playbackParameters: androidx.media3.common.PlaybackParameters) {
        super.onPlaybackParametersChanged(playbackParameters)
        secondaryCrossfadePlayer?.playbackParameters = playbackParameters
    }

    override fun onIsPlayingChanged(isPlaying: Boolean) {
        super.onIsPlayingChanged(isPlaying)
        secondaryCrossfadePlayer?.let { secondaryPlayer ->
            if (isCrossfading && !crossfadeHandoffInProgress) {
                val shouldKeepSecondaryPlaying =
                    isPlaying ||
                        (
                            crossfadePlaybackRequested &&
                                player.playbackSuppressionReason == Player.PLAYBACK_SUPPRESSION_REASON_NONE
                        )
                if (shouldKeepSecondaryPlaying) {
                    secondaryPlayer.play()
                } else {
                    secondaryPlayer.pause()
                }
            }
        }
        if (isPlaying && !isCrossfading) {
            scheduleCrossfade()
        }
        if (isPlaying) {
            // The audio is flowing, so a fade-in that was armed before the play request
            // can start now. A crossfade owns the gain while it runs.
            if (!isCrossfading && !crossfadeHandoffInProgress) {
                transportFadeController.onAudioStarted()
            }
        }
        updateAudiblePlaybackRecovery()

        widgetUpdater.update()
        widgetUpdater.updateProgressTracking()
    }

    /**
     * Preload Mode resolves the next configured number of queue stream URLs in the
     * background. It fetches playback metadata only, not audio bytes.
     */
    private fun updateNextStreamPreload() {
        if (!preloadNextSongEnabled || isLowDataModeActive() ||
            player.playbackState != Player.STATE_READY
        ) {
            cancelNextStreamPreload()
            return
        }

        val mediaIds = nextQueueMediaIdsToPreload(preloadQueueSongsCount.coerceIn(1, 10))
        if (mediaIds.isEmpty()) {
            cancelNextStreamPreload()
            return
        }
        startNextStreamPreload(mediaIds)
    }

    private fun nextQueueMediaIdsToPreload(count: Int): List<String> {
        val timeline = player.currentTimeline
        val currentIndex = player.currentMediaItemIndex
        if (timeline.isEmpty || currentIndex == C.INDEX_UNSET || count <= 0) return emptyList()

        val currentMediaId = player.currentMediaItem?.mediaId?.trim()?.takeIf(String::isNotEmpty)
        val seenMediaIds = mutableSetOf<String>()
        currentMediaId?.let(seenMediaIds::add)
        val visitedIndices = mutableSetOf(currentIndex)
        val result = ArrayList<String>(count)
        var itemIndex = currentIndex

        while (result.size < count) {
            val nextIndex =
                timeline.getNextWindowIndex(
                    itemIndex,
                    player.repeatMode,
                    player.shuffleModeEnabled,
                )
            if (nextIndex == C.INDEX_UNSET ||
                nextIndex !in 0 until player.mediaItemCount ||
                !visitedIndices.add(nextIndex)
            ) {
                break
            }

            val nextMediaItem = player.getMediaItemAt(nextIndex)
            val mediaId = nextMediaItem.mediaId.trim().takeIf(String::isNotEmpty)
            val nextUri = nextMediaItem.localConfiguration?.uri
            if (mediaId != null && mediaId !in seenMediaIds && !mediaId.isLocalMediaId() &&
                nextUri != null && !nextUri.shouldBypassYouTubeResolver()
            ) {
                result += mediaId
                seenMediaIds += mediaId
            }
            itemIndex = nextIndex
        }

        return result
    }

    private fun startNextStreamPreload(mediaIds: List<String>) {
        val targetIds = mediaIds.distinct()
        val jobToStart =
            synchronized(nextStreamPreloadLock) {
                if (nextStreamPreloadTargetIds == targetIds) return
                nextStreamPreloadJob?.cancel()
                nextStreamPreloadTargetIds = targetIds
                scope.launch(Dispatchers.IO) {
                    targetIds.forEach { mediaId ->
                        currentCoroutineContext().ensureActive()
                        preloadNextStream(mediaId)
                    }
                }.also { nextStreamPreloadJob = it }
            }
        jobToStart.invokeOnCompletion { cause ->
            synchronized(nextStreamPreloadLock) {
                if (nextStreamPreloadTargetIds == targetIds && nextStreamPreloadJob === jobToStart) {
                    nextStreamPreloadJob = null
                    if (cause != null && cause !is CancellationException) {
                        nextStreamPreloadTargetIds = emptyList()
                    }
                }
            }
        }
    }

    private fun cancelNextStreamPreload() {
        val jobToCancel =
            synchronized(nextStreamPreloadLock) {
                nextStreamPreloadTargetIds = emptyList()
                nextStreamPreloadJob.also { nextStreamPreloadJob = null }
            }
        jobToCancel?.cancel()
    }

    private suspend fun preloadNextStream(mediaId: String) {
        try {
            // SoundCloud items resolve on open; their urls are short-lived CDN grants and
            // the warm-up path below is YouTube-specific
            if (SoundCloudConverter.isSoundCloudMediaId(mediaId)) return
            currentCoroutineContext().ensureActive()
            val authFingerprint = YTPlayerUtils.currentStreamCacheFingerprint()
            playbackUrlCache[mediaId]
                ?.takeIf {
                    it.isValidFor(
                        authFingerprint = authFingerprint,
                        minimumRemainingMs = YTPlayerUtils.STREAM_URL_EXPIRY_SAFETY_MS,
                    )
                }?.let { return }
            if (isPreloadFullyCached(mediaId)) return
            currentCoroutineContext().ensureActive()
            val playbackData =
                retryWithoutPlaybackLoginContext {
                    YTPlayerUtils.playerResponseForPlayback(
                        mediaId,
                        audioQuality = audioQuality,
                        connectivityManager = connectivityManager,
                        preferredStreamClient = preferredStreamClient,
                        networkMetered = false,
                    )
                }.getOrThrow()
            currentCoroutineContext().ensureActive()
            persistResolvedPlaybackFormat(mediaId, playbackData)
            playbackUrlCache[mediaId] =
                AuthScopedCacheValue(
                    url = playbackData.streamUrl,
                    expiresAtMs = System.currentTimeMillis() + (playbackData.streamExpiresInSeconds * 1000L),
                    authFingerprint = playbackData.authFingerprint,
                )
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (throwable: Throwable) {
            Timber.tag("MusicService").d(throwable, "Preload Mode: failed to preload %s", mediaId)
        }
    }

    private fun isPreloadFullyCached(mediaId: String): Boolean {
        listOf(downloadCache, playerCache).forEach { cache ->
            val contentLength =
                runCatching {
                    cache.getContentMetadata(mediaId).get(ContentMetadata.KEY_CONTENT_LENGTH, -1L)
                }.getOrNull() ?: -1L
            if (contentLength > 0L &&
                runCatching { cache.isCached(mediaId, 0L, contentLength) }.getOrDefault(false)
            ) {
                return true
            }
        }
        return false
    }

    override fun onEvents(
        player: Player,
        events: Player.Events,
    ) {
        if (events.containsAny(
                Player.EVENT_PLAYBACK_STATE_CHANGED,
                Player.EVENT_MEDIA_ITEM_TRANSITION,
                Player.EVENT_TIMELINE_CHANGED,
                Player.EVENT_SHUFFLE_MODE_ENABLED_CHANGED,
                Player.EVENT_REPEAT_MODE_CHANGED,
            )
        ) {
            updateNextStreamPreload()
        }
        val currentMediaId = player.currentMediaItem?.mediaId
        if (currentMediaId == null && currentHistoryMediaId != null) {
            beginHistorySession(null, forceNew = true)
        } else if (currentHistoryMediaId == null && currentMediaId != null) {
            beginHistorySession(currentMediaId)
        }
        if (events.contains(Player.EVENT_MEDIA_ITEM_TRANSITION)) {
            playbackStreamRecoveryTracker.onMediaItemChanged(currentMediaId)
            bufferingSinceMs = 0L
            bufferingStallRecoveryTracker.onMediaItemChanged(currentMediaId)
        }
        if (
            (events.contains(Player.EVENT_PLAYBACK_STATE_CHANGED) && player.playbackState == Player.STATE_READY) ||
            (events.contains(Player.EVENT_IS_PLAYING_CHANGED) && player.isPlaying)
        ) {
            if (player.playbackState == Player.STATE_READY) {
                bufferingSinceMs = 0L
            }
            if (player.isPlaying || (player.playbackState == Player.STATE_READY && !player.playWhenReady)) {
                playbackStreamRecoveryTracker.onPlaybackRecovered(currentMediaId)
            }
            if (player.isPlaying) {
                bufferingSinceMs = 0L
                bufferingStallRecoveryTracker.onPlaybackRecovered(currentMediaId)
            }
            currentMediaId
                ?.let(playbackUrlCache::get)
                ?.url
                ?.let(YTPlayerUtils::markStreamUrlSuccessful)
            ensureAudiblePlaybackVolume("player_event")
        }
        if (events.containsAny(
                Player.EVENT_PLAYBACK_STATE_CHANGED,
                Player.EVENT_PLAY_WHEN_READY_CHANGED,
                Player.EVENT_IS_PLAYING_CHANGED,
            )
        ) {
            updateAudiblePlaybackRecovery()
        }
        if (events.contains(Player.EVENT_MEDIA_METADATA_CHANGED)) {
            currentMediaMetadata.value = player.currentMetadata
        }
        if (events.containsAny(
                Player.EVENT_PLAYBACK_STATE_CHANGED,
                Player.EVENT_PLAY_WHEN_READY_CHANGED,
                Player.EVENT_IS_PLAYING_CHANGED,
            )
        ) {
            updateHistoryTrackingPlaybackState()
        }
        val joined = togetherSessionState.value as? dev.citali.lunartune.together.TogetherSessionState.Joined
        if (joined?.role is dev.citali.lunartune.together.TogetherRole.Guest &&
            events.contains(Player.EVENT_PLAY_WHEN_READY_CHANGED)
        ) {
            if (!joined.roomState.settings.allowGuestsToControlPlayback) {
                scope.launch(SilentHandler) { applyRemoteRoomState(joined.roomState, force = true) }
            } else {
                val now = android.os.SystemClock.elapsedRealtime()
                val playWhenReady = this.player.playWhenReady
                val isEcho =
                    isTogetherApplyingRemote() ||
                        (
                            now < togetherSuppressEchoUntilElapsedMs &&
                                togetherLastRemoteAppliedPlayWhenReady != null &&
                                togetherLastRemoteAppliedPlayWhenReady == playWhenReady
                        )
                if (!isEcho) {
                    val action =
                        if (playWhenReady) {
                            dev.citali.lunartune.together.ControlAction.Play
                        } else {
                            dev.citali.lunartune.together.ControlAction.Pause
                        }
                    requestTogetherControl(action)
                }
            }
        }
        if (events.contains(Player.EVENT_DEVICE_VOLUME_CHANGED)) {
            handleDeviceMuteStateChanged()
        }
        if (events.contains(Player.EVENT_PLAY_WHEN_READY_CHANGED) && isDeviceMutedNow() && this.player.playWhenReady) {
            handleDeviceMuteStateChanged(playbackRequestedWhileMuted = true)
        }
        if (events.contains(Player.EVENT_PLAYBACK_STATE_CHANGED) &&
            (this.player.playbackState == Player.STATE_IDLE || this.player.playbackState == Player.STATE_ENDED)
        ) {
            wasAutoPausedByDeviceMute = false
            unregisterMuteRecoveryObserver()
            updateAudiblePlaybackRecovery()
        }
        if (events.contains(Player.EVENT_PLAYBACK_STATE_CHANGED) &&
            isDeviceMutedNow() &&
            this.player.playWhenReady
        ) {
            handleDeviceMuteStateChanged(playbackRequestedWhileMuted = true)
        }
        if (events.containsAny(
                Player.EVENT_PLAYBACK_STATE_CHANGED,
                Player.EVENT_PLAY_WHEN_READY_CHANGED,
            )
        ) {
            if (player.playWhenReady && shouldKeepAudioEffectSessionOpen()) {
                ensureAudioFocusForActivePlayback()
            }
            updateWakeLock()
            if (hasResumablePlaybackNotification()) {
                cancelIdleStop()
                promoteToStartedService()
                ensureStartedAsForeground()
            } else {
                scheduleStopIfIdle()
            }
        }

        if (events.containsAny(EVENT_TIMELINE_CHANGED, EVENT_POSITION_DISCONTINUITY)) {
            currentMediaMetadata.value = player.currentMetadata
            requestDiscordSync(
                reason = "timeline_or_position_discontinuity",
                force = true,
            )
            val currentMediaId = player.currentMediaItem?.mediaId
            val currentMetadata = player.currentMetadata
            val currentDuration = player.duration
            val currentPosition = player.currentPosition
            scope.launch {
                try {
                    val song = if (currentMediaId != null) withContext(Dispatchers.IO) { database.song(currentMediaId).first() } else null
                    val finalSong =
                        resolvePresenceSong(
                            dbSong = song,
                            mediaMetadata = currentMetadata,
                            durationMs = currentDuration,
                        ) ?: return@launch
                    try {
                        val lbEnabled = dataStore.get(ListenBrainzEnabledKey, false)
                        val lbToken = dataStore.get(ListenBrainzTokenKey, "")
                        val historyPaused = dataStore.get(PauseListenHistoryKey, false)
                        if (lbEnabled && !lbToken.isNullOrBlank() && !historyPaused) {
                            scope.launch(Dispatchers.IO) {
                                try {
                                    ListenBrainzManager.submitPlayingNow(
                                        this@MusicService,
                                        lbToken,
                                        finalSong,
                                        currentPosition,
                                    )
                                } catch (ie: Exception) {
                                    Timber.tag("MusicService").v(ie, "ListenBrainz playing_now submit failed on transition")
                                }
                            }
                        }

                        // Last.fm now playing - handled by ScrobbleManager
                    } catch (_: Exception) {
                    }
                } catch (e: Exception) {
                    Timber.tag("MusicService").v(e, "timeline/position follow-up work failed")
                }
            }
        }
        if (events.contains(EVENT_TIMELINE_CHANGED) && !isCrossfading) {
            scheduleCrossfade()
        }

        // Also handle immediate update for play state and media item transition events explicitly
        if (events.containsAny(
                Player.EVENT_PLAYBACK_STATE_CHANGED,
                Player.EVENT_PLAY_WHEN_READY_CHANGED,
                Player.EVENT_IS_PLAYING_CHANGED,
                Player.EVENT_MEDIA_ITEM_TRANSITION,
            )
        ) {
            if (events.contains(Player.EVENT_MEDIA_ITEM_TRANSITION)) {
                currentMediaMetadata.value = player.currentMetadata
            }
            // A stopping service does not start playing something new: if it does, the stop
            // never happened and the presence gate must come off before this sync runs.
            if (player.playWhenReady && player.currentMediaItem != null) {
                clearDiscordServiceStoppingIfRevived("playback_resumed")
            }
            requestDiscordSync(
                reason = "is_playing_or_media_item_transition",
                force = true,
            )
            // Capture player state on Main thread
            val currentMediaId = player.currentMediaItem?.mediaId
            val currentMetadata = player.currentMetadata
            val currentPosition = player.currentPosition
            val currentDuration = player.duration
            val isPlaying = player.isPlaying

            scope.launch {
                try {
                    val song =
                        if (currentMediaId !=
                            null
                        ) {
                            withContext(Dispatchers.IO) { database.song(currentMediaId).first() }
                        } else {
                            null
                        }
                    val finalSong =
                        resolvePresenceSong(
                            dbSong = song,
                            mediaMetadata = currentMetadata,
                            durationMs = currentDuration,
                        ) ?: return@launch
                    try {
                        val lbEnabled = withContext(Dispatchers.IO) { dataStore.get(ListenBrainzEnabledKey, false) }
                        val lbToken = withContext(Dispatchers.IO) { dataStore.get(ListenBrainzTokenKey, "") }
                        val historyPaused = withContext(Dispatchers.IO) { dataStore.get(PauseListenHistoryKey, false) }
                        if (lbEnabled && !lbToken.isNullOrBlank() && !historyPaused) {
                            scope.launch(Dispatchers.IO) {
                                try {
                                    ListenBrainzManager.submitPlayingNow(this@MusicService, lbToken, finalSong, currentPosition)
                                } catch (ie: Exception) {
                                    Timber
                                        .tag(
                                            "MusicService",
                                        ).v(ie, "ListenBrainz playing_now submit failed for isPlaying/mediaTransition")
                                }
                            }
                        }

                        // Last.fm now playing - handled by ScrobbleManager
                    } catch (_: Exception) {
                    }
                } catch (e: Exception) {
                    Timber.tag("MusicService").v(e, "isPlaying/mediaTransition follow-up work failed")
                }
            }
        }

        if (events.containsAny(Player.EVENT_IS_PLAYING_CHANGED)) {
            // Scrobble: Track play/pause state
            scrobbleManager?.onPlayerStateChanged(player.isPlaying, player.currentMetadata, duration = player.duration)
        }

        // Persist queue on play/pause so a force-stop right after pausing still restores the correct position
        if (events.contains(Player.EVENT_PLAY_WHEN_READY_CHANGED) && player.mediaItemCount > 0) {
            scope.launch(SilentHandler) {
                if (withContext(Dispatchers.IO) { dataStore.get(PersistentQueueKey, true) }) {
                    saveQueueToDisk()
                }
            }
        }
    }

    override fun onPositionDiscontinuity(
        oldPosition: Player.PositionInfo,
        newPosition: Player.PositionInfo,
        reason: Int,
    ) {
        super.onPositionDiscontinuity(oldPosition, newPosition, reason)
        val isSeekDiscontinuity =
            reason == Player.DISCONTINUITY_REASON_SEEK || reason == Player.DISCONTINUITY_REASON_SEEK_ADJUSTMENT
        if (isSeekDiscontinuity) {
            if (!crossfadeHandoffInProgress) {
                cancelCrossfade(resetVolume = true, resetPauseAtEnd = true)
            }
        }
        if (!isCrossfading && !crossfadeHandoffInProgress) {
            scheduleCrossfade()
        }
    }

    override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
        updateNotification()
        val joined = togetherSessionState.value as? dev.citali.lunartune.together.TogetherSessionState.Joined
        if (joined?.role is dev.citali.lunartune.together.TogetherRole.Guest) {
            if (!isTogetherApplyingRemote()) {
                if (!joined.roomState.settings.allowGuestsToControlPlayback) {
                    scope.launch(SilentHandler) { applyRemoteRoomState(joined.roomState, force = true) }
                    return
                }
                requestTogetherControl(
                    dev.citali.lunartune.together.ControlAction.SetShuffleEnabled(
                        shuffleEnabled = shuffleModeEnabled,
                    ),
                )
            }
            return
        }
        if (shuffleModeEnabled) {
            applyCurrentFirstShuffleOrder()
        }

        // Save state when shuffle mode changes - must be on Main thread to access player
        scope.launch {
            if (dataStore.get(PersistentQueueKey, true)) {
                saveQueueToDisk()
            }
        }
        if (!isCrossfading) {
            scheduleCrossfade()
        }
    }

    override fun onRepeatModeChanged(repeatMode: Int) {
        updateNotification()
        val joined = togetherSessionState.value as? dev.citali.lunartune.together.TogetherSessionState.Joined
        if (joined?.role is dev.citali.lunartune.together.TogetherRole.Guest) {
            if (!isTogetherApplyingRemote()) {
                if (!joined.roomState.settings.allowGuestsToControlPlayback) {
                    scope.launch(SilentHandler) { applyRemoteRoomState(joined.roomState, force = true) }
                    return
                }
                requestTogetherControl(
                    dev.citali.lunartune.together.ControlAction.SetRepeatMode(
                        repeatMode = repeatMode,
                    ),
                )
            }
            return
        }
        scope.launch {
            dataStore.edit { settings ->
                settings[RepeatModeKey] = repeatMode
            }
        }

        // Save state when repeat mode changes - must be on Main thread to access player
        scope.launch {
            if (dataStore.get(PersistentQueueKey, true)) {
                saveQueueToDisk()
            }
        }
        if (!isCrossfading) {
            scheduleCrossfade()
        }
    }

    override fun onPlayerError(error: PlaybackException) {
        super.onPlayerError(error)

        // The play attempt is over, so a gain that was muted for the fade-in has to come
        // back before the next attempt, or the next song would start silent.
        transportFadeController.onAudioStartAbandoned()

        val currentMediaId = player.currentMediaItem?.mediaId ?: return
        val isLocalMedia = currentMediaId.isLocalMediaId()

        // a failed SoundCloud stream must not retry the same stale CDN url: drop it so the
        // next DataSpec open resolves a fresh one
        if (SoundCloudConverter.isSoundCloudMediaId(currentMediaId)) {
            soundCloudUrlCache.remove(currentMediaId)
        }

        val isFullyDownloadedMedia =
            runCatching {
                val contentLength =
                    downloadCache
                        .getContentMetadata(currentMediaId)
                        .get(ContentMetadata.KEY_CONTENT_LENGTH, -1L)
                contentLength > 0L && downloadCache.isCached(currentMediaId, 0L, contentLength)
            }.getOrDefault(false)

        val hasAnyCachedData =
            isFullyDownloadedMedia ||
                runCatching {
                    downloadCache.getCachedSpans(currentMediaId).isNotEmpty() ||
                        playerCache.getCachedSpans(currentMediaId).isNotEmpty()
                }.getOrDefault(false)

        if (!isLocalMedia && !isFullyDownloadedMedia && !isNetworkCurrentlyConnected()) {
            waitOnNetworkError()
            return
        }

        if (!isLocalMedia &&
            !isFullyDownloadedMedia &&
            error.isTransientNetworkFailure() &&
            !bufferingStallRecoveryTracker.hasAttemptedRecovery(currentMediaId) &&
            retryPlaybackAfterNetworkFailure(currentMediaId, isFullyDownloadedMedia)
        ) {
            return
        }

        if (error.errorCode == PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND) {
            scope.launch(Dispatchers.IO) {
                runCatching { downloadCache.removeResource(currentMediaId) }
                runCatching { playerCache.removeResource(currentMediaId) }
            }
        }

        val streamHttpFailure = findStreamHttpFailure(error)
        if (streamHttpFailure != null) {
            if (streamHttpFailure.responseCode in RETRYABLE_STREAM_RESPONSE_CODES &&
                retryPlaybackAfterStreamFailure(currentMediaId, isFullyDownloadedMedia, streamHttpFailure)
            ) {
                return
            }
        }

        if (!isLocalMedia && isCacheCorruptionError(error, hasAnyCachedData)) {
            // Snapshot on the Main thread before dispatching; these can change.
            val recoverySnapshot = capturePlaybackRecoverySnapshot()

            Timber.tag("MusicService").w(
                "Cache corruption / truncated stream for %s (fullyCached=%b); purging caches then retrying",
                currentMediaId,
                isFullyDownloadedMedia,
            )

            playbackUrlCache.remove(currentMediaId)
            contentLengthCache.remove(currentMediaId)
            YTPlayerUtils.invalidateCachedStreamUrls(currentMediaId)

            scope.launch(Dispatchers.IO) {
                // Always purge the streaming/player cache.
                runCatching { playerCache.removeResource(currentMediaId) }
                // Keep a complete offline download in place; deleting a user's saved download
                // to recover from a read error is surprising. Only purge partial entries.
                if (!isFullyDownloadedMedia) {
                    runCatching { downloadCache.removeResource(currentMediaId) }
                } else {
                    Timber.tag("MusicService").w(
                        "Keeping offline download for %s; corruption may require manual re-download",
                        currentMediaId,
                    )
                }

                // Re-prepare ONLY after the purge completes, back on the Main thread, so the
                // fresh prepare cannot re-read the spans we just deleted.
                withContext(Dispatchers.Main) {
                    if (player.currentMediaItem?.mediaId != currentMediaId) return@withContext
                    if (playbackStreamRecoveryTracker.registerRetryAttempt(currentMediaId) &&
                        preparePlaybackFromSnapshot(recoverySnapshot)
                    ) {
                        return@withContext
                    }

                    if (player.currentMediaItem?.mediaId == currentMediaId) {
                        // Retry budget for this item is spent; fall back to configured behavior.
                        if (dataStore.get(AutoSkipNextOnErrorKey, false)) skipOnError() else stopOnError()
                    }
                }
            }
            return
        }

        if (!isLocalMedia && !isFullyDownloadedMedia && YTPlayerUtils.isBotDetectionException(error)) {
            val recoverySnapshot = capturePlaybackRecoverySnapshot()
            playbackUrlCache.remove(currentMediaId)
            YTPlayerUtils.invalidateCachedStreamUrls(currentMediaId)
            YTPlayerUtils.clearPlaybackAuthCaches()
            if (playbackStreamRecoveryTracker.registerRetryAttempt(currentMediaId)) {
                Timber.tag("MusicService").i("Retrying playback for %s after bot-detection source error", currentMediaId)
                if (preparePlaybackFromSnapshot(recoverySnapshot)) return
            }
        }

        if (!isLocalMedia && !isFullyDownloadedMedia && YTPlayerUtils.isBadStreamPlayerResponseException(error)) {
            val recoverySnapshot = capturePlaybackRecoverySnapshot()
            playbackUrlCache.remove(currentMediaId)
            YTPlayerUtils.invalidateCachedStreamUrls(currentMediaId)
            if (playbackStreamRecoveryTracker.registerRetryAttempt(currentMediaId)) {
                scope.launch(Dispatchers.IO) {
                    runCatching {
                        YTPlayerUtils.recoverFromBadStreamPlayerResponse(currentMediaId)
                    }.onFailure {
                        Timber.tag("MusicService").w(
                            it,
                            "Failed to refresh stream session for %s after all stream clients failed",
                            currentMediaId,
                        )
                        reportException(it)
                    }
                    withContext(Dispatchers.Main) {
                        if (player.currentMediaItem?.mediaId == currentMediaId) {
                            Timber.tag("MusicService").i(
                                "Retrying playback for %s after refreshing stream session",
                                currentMediaId,
                            )
                            preparePlaybackFromSnapshot(recoverySnapshot)
                        }
                    }
                }
                return
            }
        }

        if (!isLocalMedia && !isFullyDownloadedMedia && isRetryableRemoteParserFailure(error)) {
            val recoverySnapshot = capturePlaybackRecoverySnapshot()
            val failedUrl = playbackUrlCache[currentMediaId]?.url
            playbackUrlCache.remove(currentMediaId)
            contentLengthCache.remove(currentMediaId)
            YTPlayerUtils.invalidateCachedStreamUrls(currentMediaId)
            failedUrl
                ?.let(StreamClientUtils::resolveRequestProfile)
                ?.clientKey
                ?.takeIf(String::isNotEmpty)
                ?.let { clientKey ->
                    YTPlayerUtils.markStreamClientFailed(
                        videoId = currentMediaId,
                        clientKey = clientKey,
                        httpStatusCode = null,
                    )
                }
            if (playbackStreamRecoveryTracker.registerRetryAttempt(currentMediaId)) {
                Timber.tag("MusicService").i(
                    "Retrying playback for %s after parser source error %d",
                    currentMediaId,
                    error.errorCode,
                )
                if (preparePlaybackFromSnapshot(recoverySnapshot)) return
            }
        }

        if (!isLocalMedia &&
            !isFullyDownloadedMedia &&
            error.isRetryableUnspecifiedStreamIoError()
        ) {
            val failedUrl = playbackUrlCache[currentMediaId]?.url
            failedUrl
                ?.let(StreamClientUtils::resolveRequestProfile)
                ?.clientKey
                ?.takeIf(String::isNotEmpty)
                ?.let { clientKey ->
                    YTPlayerUtils.markStreamClientFailed(
                        videoId = currentMediaId,
                        clientKey = clientKey,
                        httpStatusCode = null,
                    )
                }
            scope.launch(Dispatchers.IO) {
                runCatching { playerCache.removeResource(currentMediaId) }
            }
            if (retryPlaybackAfterNetworkFailure(currentMediaId, isFullyDownloadedMedia)) {
                return
            }
        }

        if (dataStore.get(AutoSkipNextOnErrorKey, false)) {
            skipOnError()
        } else {
            stopOnError()
        }
    }

    private suspend fun trimPlayerCacheToBytes(limitBytes: Long) {
        if (limitBytes <= 0L) return

        withContext(Dispatchers.IO) {
            val cacheDir = StorageLocationRepository.cacheDirectory(this@MusicService, StorageFolderKind.SONG_CACHE)
            val currentSpace = runCatching { playerCache.cacheSpace }.getOrNull() ?: 0L
            var totalBytes = if (currentSpace > 0L) currentSpace else cacheDir.directorySizeBytes()
            if (totalBytes <= limitBytes) return@withContext

            data class Candidate(
                val key: String,
                val lastTouchTimestamp: Long,
                val sizeBytes: Long,
            )

            val candidates =
                runCatching {
                    playerCache.keys
                        .mapNotNull { key ->
                            runCatching {
                                val spans = playerCache.getCachedSpans(key)
                                if (spans.isEmpty()) return@runCatching null
                                val oldestTouch = spans.minOf { it.lastTouchTimestamp }
                                val sizeBytes = spans.sumOf { it.length }
                                Candidate(key = key, lastTouchTimestamp = oldestTouch, sizeBytes = sizeBytes)
                            }.getOrNull()
                        }.sortedBy { it.lastTouchTimestamp }
                }.getOrNull().orEmpty()

            for (candidate in candidates) {
                if (totalBytes <= limitBytes) break
                val removedSize = candidate.sizeBytes.coerceAtLeast(0L)
                runCatching { playerCache.removeResource(candidate.key) }
                totalBytes -= removedSize
            }
        }
    }

    private fun createPlayerCacheDataSourceFactory(cacheWriteEnabled: Boolean): CacheDataSource.Factory =
        CacheDataSource
            .Factory()
            .setCache(playerCache)
            .setUpstreamDataSourceFactory(createResolvedUpstreamDataSourceFactory())
            .setCacheWriteDataSinkFactory(
                if (cacheWriteEnabled) {
                    CacheDataSink
                        .Factory()
                        .setCache(playerCache)
                        .setFragmentSize(PLAYER_CACHE_FRAGMENT_SIZE)
                } else {
                    null
                },
            ).setFlags(FLAG_IGNORE_CACHE_ON_ERROR)

    private fun createCacheDataSource(): CacheDataSource.Factory =
        CacheDataSource
            .Factory()
            .setCache(downloadCache)
            .setUpstreamDataSourceFactory(
                DataSource.Factory {
                    createPlayerCacheDataSourceFactory(
                        cacheWriteEnabled = !isLowDataModeActive(),
                    ).createDataSource()
                },
            ).setCacheWriteDataSinkFactory(null)
            .setFlags(FLAG_IGNORE_CACHE_ON_ERROR)

    private fun createDataSourceFactory(): DataSource.Factory {
        val rawCachedFactory = createCacheDataSource()
        val directFactory = createResolvedUpstreamDataSourceFactory()

        return DataSource.Factory {
            SchemeRoutingDataSource(
                cachedFactory = rawCachedFactory,
                directFactory = directFactory,
            )
        }
    }

    private fun createResolvedUpstreamDataSourceFactory(): DataSource.Factory {
        val youtubeMediaFactory =
            DefaultDataSource.Factory(
                this,
                OkHttpDataSource.Factory(mediaOkHttpClient),
            )
        val chunkedYoutubeMediaFactory =
            DataSource.Factory {
                ChunkedDataSource(
                    upstream = youtubeMediaFactory.createDataSource(),
                    chunkLength = CHUNK_LENGTH,
                )
            }

        return ResolvingDataSource.Factory(chunkedYoutubeMediaFactory) { dataSpec ->
            resolvePlaybackDataSpec(dataSpec = dataSpec)
        }
    }

    private fun resolveMediaItemForCast(mediaItem: MediaItem): MediaItem {
        val localConfiguration = mediaItem.localConfiguration ?: return mediaItem
        val uri = localConfiguration.uri
        if (uri.shouldBypassYouTubeResolver()) return mediaItem
        val mediaId = localConfiguration.customCacheKey ?: mediaItem.mediaId
        val dataSpec =
            DataSpec
                .Builder()
                .setUri(uri)
                .setKey(mediaId)
                .build()
        val resolvedDataSpec = resolvePlaybackDataSpec(dataSpec = dataSpec)
        val resolvedMimeType =
            localConfiguration.mimeType
                ?.substringBefore(";")
                ?.takeIf { it.isNotBlank() && !it.endsWith("/*") }
                ?: runBlocking(Dispatchers.IO) {
                    database.format(mediaId).first()?.mimeType?.substringBefore(";")
                }
        return mediaItem
            .buildUpon()
            .setUri(resolvedDataSpec.uri)
            .apply { resolvedMimeType?.let(::setMimeType) }
            .build()
    }

    private fun resolvePlaybackDataSpec(dataSpec: DataSpec): DataSpec {
        if (dataSpec.uri.shouldBypassYouTubeResolver()) {
            return dataSpec
        }
        val mediaId = dataSpec.key ?: return dataSpec

        val storedFormat =
            runBlocking(Dispatchers.IO) {
                database.format(mediaId).first()
            }
        storedFormat?.let { format ->
            audioNormalizationFactorCache[mediaId] = calculateAudioNormalizationFactor(format, normalizeAudio = true)
        }
        val knownContentLength =
            contentLengthCache[mediaId] ?: storedFormat?.contentLength?.takeIf { it > 0L } ?: runCatching {
                downloadCache
                    .getContentMetadata(mediaId)
                    .get(ContentMetadata.KEY_CONTENT_LENGTH, -1L)
            }.getOrNull()?.takeIf { it > 0L } ?: runCatching {
                playerCache
                    .getContentMetadata(mediaId)
                    .get(ContentMetadata.KEY_CONTENT_LENGTH, -1L)
            }.getOrNull()?.takeIf { it > 0L }

        knownContentLength?.takeIf { it > 0L }?.let { contentLengthCache[mediaId] = it }

        val lowDataModeActive = isLowDataModeActive()

        val authFingerprint = YTPlayerUtils.currentStreamCacheFingerprint()
        playbackUrlCache[mediaId]
            ?.takeUnless { lowDataModeActive }
            ?.takeIf {
                it.isValidFor(
                    authFingerprint = authFingerprint,
                    minimumRemainingMs = YTPlayerUtils.STREAM_URL_EXPIRY_SAFETY_MS,
                )
            }?.takeIf { storedFormat.hasDisplayablePlaybackDetails() }
            ?.let { cachedStream ->
                clearModulePlayback(mediaId)
                scope.launch(Dispatchers.IO) { recoverSong(mediaId) }
                val streamContentLength = extractContentLengthFromUrl(cachedStream.url) ?: knownContentLength
                val streamItag = extractItagFromUrl(cachedStream.url) ?: storedFormat?.itag
                streamContentLength?.takeIf { it > 0L }?.let { contentLengthCache[mediaId] = it }
                ensureCompatiblePlayerCacheFormat(
                    mediaId = mediaId,
                    itag = streamItag,
                    contentLength = streamContentLength,
                )
                return dataSpec
                    .withUri(cachedStream.url.toUri())
                    .withKnownStreamLength(streamContentLength)
            }

        // stream source priority: tried in the user's order, first one that serves the
        // song wins. YouTube Music is a participant (usually first), resolved by the
        // player's own path; the others match the song in their catalogs.
        var firstFailure: Throwable? = null

        // native SoundCloud items (sc_ media ids) have no YouTube equivalent: resolve
        // through SoundCloud first, and only fall into the priority list if it can't
        // serve the track (Go+ keeps its own clear message instead of silently
        // hopping sources)
        if (SoundCloudConverter.isSoundCloudMediaId(mediaId)) {
            try {
                return resolveSoundCloudDataSpec(dataSpec, mediaId)
            } catch (throwable: Throwable) {
                if (throwable is PlaybackException &&
                    throwable.message == getString(R.string.soundcloud_goplus_track)
                ) {
                    throw throwable
                }
                Timber.tag(TAG).w(throwable, "SoundCloud native resolution failed for %s; trying priority list", mediaId)
                firstFailure = throwable
            }
        }

        for (source in StreamFallbackResolver.priorityOrder()) {
            when (source) {
                PreferredStreamSource.YTM -> {
                    // An "sc_<numeric>" id is not, and can never be, a YouTube video id, so
                    // asking innertube for it is a guaranteed miss that still costs a full
                    // player round trip. It is the longest single slice of the dead time the
                    // player spends in BUFFERING before the real error surfaces.
                    if (SoundCloudConverter.isSoundCloudMediaId(mediaId)) {
                        Timber.tag(TAG).d("skipping YouTube Music for native SoundCloud item %s", mediaId)
                        continue
                    }
                    try {
                        return resolveYouTubeDataSpec(
                            dataSpec = dataSpec,
                            mediaId = mediaId,
                            storedFormat = storedFormat,
                            knownContentLength = knownContentLength,
                            lowDataModeActive = lowDataModeActive,
                        )
                    } catch (throwable: Throwable) {
                        if (firstFailure == null) firstFailure = throwable
                    }
                }

                else -> {
                    try {
                        resolveExternalStream(source, mediaId)?.let { externalStream ->
                            // the source's own file size only: the cache lengths above belong
                            // to YouTube's stream of the same song, and mixing the two up
                            // would mislabel the next fetch
                            val streamLength =
                                externalStream.contentLengthBytes
                                    ?: extractContentLengthFromUrl(externalStream.url)
                            modulePlaybackFormat.value =
                                externalStream.asPlaybackFormat(mediaId, storedFormat, streamLength)
                            return dataSpec
                                .withUri(externalStream.url.toUri())
                                .withKnownStreamLength(streamLength)
                        }
                    } catch (throwable: Throwable) {
                        if (firstFailure == null) firstFailure = throwable
                    }
                }
            }
        }
        // nothing served it: the first failure carries the story the user sees
        clearModulePlayback(mediaId)
        throw (firstFailure ?: PlaybackException(
            getString(R.string.error_no_stream),
            null,
            PlaybackException.ERROR_CODE_REMOTE_ERROR,
        ))
    }

    /**
     * YouTube Music's own resolution: innertube player response, format pick, url cache.
     * Throws on failure so the priority loop can move on to the next source.
     */
    private fun resolveYouTubeDataSpec(
        dataSpec: DataSpec,
        mediaId: String,
        storedFormat: FormatEntity?,
        knownContentLength: Long?,
        lowDataModeActive: Boolean,
    ): DataSpec {
        val playbackResult: Result<YTPlayerUtils.PlaybackData> =
            runBlocking(Dispatchers.IO) {
                withTimeoutOrNull(PLAYBACK_STREAM_RESOLUTION_TIMEOUT_MS) {
                    retryWithoutPlaybackLoginContext {
                        YTPlayerUtils.playerResponseForPlayback(
                            mediaId,
                            audioQuality = if (lowDataModeActive) AudioQuality.LOW else audioQuality,
                            connectivityManager = connectivityManager,
                            preferredStreamClient = preferredStreamClient,
                            networkMetered = lowDataModeActive,
                        )
                    }.recoverCatching { youtubeFailure ->
                        if (youtubeFailure !is YTPlayerUtils.BotDetectionPlaybackException) throw youtubeFailure

                        Timber.tag(TAG).w(
                            youtubeFailure,
                            "YouTube stream clients hit bot detection for %s; trying external audio fallback",
                            mediaId,
                        )
                        throw youtubeFailure
                    }
                } ?: run {
                    Timber.tag(TAG).w(
                        "Stream URL resolution for %s exceeded %dms",
                        mediaId,
                        PLAYBACK_STREAM_RESOLUTION_TIMEOUT_MS,
                    )
                    Result.failure(
                        SocketTimeoutException(
                            "Stream URL resolution exceeded ${PLAYBACK_STREAM_RESOLUTION_TIMEOUT_MS}ms",
                        ),
                    )
                }
            }

        val playbackData =
            playbackResult.getOrElse { throwable ->
                when {
                    throwable is YTPlayerUtils.InvalidPlaybackLoginContextException -> {
                        promptLoginRecovery(mediaId, throwable.targetUrl)
                        throw PlaybackException(
                            getString(R.string.playback_requires_youtube_music_login_refresh),
                            throwable,
                            PlaybackException.ERROR_CODE_REMOTE_ERROR,
                        )
                    }

                    throwable is YTPlayerUtils.LoginRequiredForPlaybackException -> {
                        throw PlaybackException(
                            getString(R.string.playback_requires_youtube_music_confirmation),
                            throwable,
                            PlaybackException.ERROR_CODE_REMOTE_ERROR,
                        )
                    }

                    throwable is YTPlayerUtils.BotDetectionPlaybackException -> {
                        throw PlaybackException(
                            getString(R.string.error_no_stream),
                            throwable,
                            PlaybackException.ERROR_CODE_REMOTE_ERROR,
                        )
                    }

                    throwable is YTPlayerUtils.BadStreamPlayerResponseException -> {
                        throw PlaybackException(
                            getString(R.string.error_no_stream),
                            throwable,
                            PlaybackException.ERROR_CODE_REMOTE_ERROR,
                        )
                    }

                    throwable is PlaybackException -> {
                        throw throwable
                    }

                    throwable.isNetworkConnectionFailure() -> {
                        throw PlaybackException(
                            getString(R.string.error_no_internet),
                            throwable,
                            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                        )
                    }

                    throwable.isRequestTimeout() -> {
                        throw PlaybackException(
                            getString(R.string.error_timeout),
                            throwable,
                            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
                        )
                    }

                    else -> {
                        throw PlaybackException(
                            getString(R.string.error_unknown),
                            throwable,
                            PlaybackException.ERROR_CODE_REMOTE_ERROR,
                        )
                    }
                }
            }

        val nonNullPlayback =
            requireNotNull(playbackData) {
                getString(R.string.error_unknown)
            }
        nonNullPlayback.playbackTracking
            ?.remotePlaybackTrackingUrl()
            ?.let { remotePlaybackTrackingUrlCache[mediaId] = it }
        val format = nonNullPlayback.format
        persistResolvedPlaybackFormat(mediaId, nonNullPlayback)
        scope.launch(Dispatchers.IO) { recoverSong(mediaId, nonNullPlayback) }

        val streamUrl = nonNullPlayback.streamUrl
        val resolvedContentLength =
            format.contentLength?.takeIf { it > 0L }
                ?: extractContentLengthFromUrl(streamUrl)
                ?: knownContentLength
        resolvedContentLength?.takeIf { it > 0L }?.let { contentLengthCache[mediaId] = it }
        ensureCompatiblePlayerCacheFormat(
            mediaId = mediaId,
            itag = format.itag,
            contentLength = resolvedContentLength,
        )

        val trackingExpiryMs = System.currentTimeMillis() + (nonNullPlayback.streamExpiresInSeconds * 1000L)

        if (!lowDataModeActive) {
            playbackUrlCache[mediaId] =
                AuthScopedCacheValue(
                    url = streamUrl,
                    expiresAtMs = trackingExpiryMs,
                    authFingerprint = nonNullPlayback.authFingerprint,
                )
        }
        return dataSpec
            .withUri(streamUrl.toUri())
            .withKnownStreamLength(resolvedContentLength)

    }

    private fun DataSpec.withKnownStreamLength(knownContentLength: Long?): DataSpec {
        if (length != C.LENGTH_UNSET.toLong() || knownContentLength == null) return this
        val remainingLength = knownContentLength - position
        if (remainingLength <= 0L) return this
        return subrange(0L, remainingLength)
    }

    /**
     * Resolves a native SoundCloud item (`sc_` media id) to its CDN stream.
     *
     * The resolved url is cached — this resolver runs on every DataSpec open, including
     * seeks — and dropped again from onPlayerError, so a dead url is never retried.
     * Go+ / preview tracks are rejected with a clear message instead of a stream.
     */
    private fun resolveSoundCloudDataSpec(
        dataSpec: DataSpec,
        mediaId: String,
    ): DataSpec {
        val trackId =
            SoundCloudConverter.trackIdOf(mediaId)
                ?: throw PlaybackException(
                    getString(R.string.error_no_stream),
                    null,
                    PlaybackException.ERROR_CODE_REMOTE_ERROR,
                )

        soundCloudUrlCache[mediaId]
            ?.takeIf {
                it.isValidFor(
                    authFingerprint = SoundCloudStreamFingerprint,
                    minimumRemainingMs = SoundCloudStreamMinRemainingMs,
                )
            }?.let { cached ->
                return dataSpec.withUri(cached.url.toUri())
            }

        val track =
            runBlocking(Dispatchers.IO) {
                withTimeoutOrNull(SoundCloudResolutionTimeoutMs) {
                    val hydrated = SoundCloudClient.trackByIdMobile(trackId)
                    hydrated ?: SoundCloudClient.trackById(trackId)
                }
            } ?: throw PlaybackException(
                getString(R.string.error_no_stream),
                null,
                PlaybackException.ERROR_CODE_REMOTE_ERROR,
            )

        // remember what this track is: every fallback source below asks the same question
        memoSoundCloudQuery(
            mediaId,
            TrackQuery(
                title = track.title,
                artists = listOf(track.artistName),
                durationMs = track.durationMs,
            ),
        )

        if (track.isGoPlus || !track.streamable) {
            throw PlaybackException(
                getString(R.string.soundcloud_goplus_track),
                null,
                PlaybackException.ERROR_CODE_REMOTE_ERROR,
            )
        }

        val resolved =
            runBlocking(Dispatchers.IO) {
                withTimeoutOrNull(SoundCloudResolutionTimeoutMs) {
                    SoundCloudClient.resolveProgressive(track)
                }
            } ?: throw PlaybackException(
                getString(R.string.error_no_stream),
                null,
                PlaybackException.ERROR_CODE_REMOTE_ERROR,
            )

        val isMp3 = resolved.url.contains(".mp3")
        modulePlaybackFormat.value =
            SourceStream(
                url = resolved.url,
                format = StreamFormat.Progressive,
                sourceLabel = "SoundCloud",
                qualityLabel = if (isMp3) "MP3 128" else "AAC",
                matched =
                    MatchedTrack(
                        id = trackId.toString(),
                        title = track.title,
                        artist = track.artistName,
                        album = null,
                        durationMs = track.durationMs,
                        confidence = 1f,
                    ),
                codec = if (isMp3) "MP3" else "AAC",
            ).asPlaybackFormat(mediaId, storedFormat = null, contentLength = null)

        soundCloudUrlCache[mediaId] =
            AuthScopedCacheValue(
                url = resolved.url,
                expiresAtMs = System.currentTimeMillis() + SoundCloudStreamTtlMs,
                authFingerprint = SoundCloudStreamFingerprint,
            )
        return dataSpec.withUri(resolved.url.toUri())
    }

    /**
     * Asks one fallback source (SoundCloud / JioSaavn / Monochrome) for this track.
     * Returns null when it can't serve it — the caller moves on down the priority list.
     * Runs on the caller's thread (already a blocking IO context).
     */
    private fun resolveExternalStream(
        source: PreferredStreamSource,
        mediaId: String,
    ): SourceStream? {
        val song = runBlocking(Dispatchers.IO) { database.song(mediaId).first() }
        val query =
            song?.let {
                TrackQuery(
                    title = it.song.title,
                    artists = it.artists.map { artist -> artist.name },
                    album = it.album?.title,
                    durationMs = it.song.duration.takeIf { d -> d > 0 }?.toLong()?.times(1000L),
                )
            } ?: queryForUntrackedMediaId(mediaId) ?: return null
        return runBlocking(Dispatchers.IO) {
            withTimeoutOrNull(SOURCE_RESOLUTION_TIMEOUT_MS) {
                StreamFallbackResolver.resolveExternal(source, query, mediaId)
            }
        }
    }

    /**
     * Songs played straight from an external queue (for example a SoundCloud chart)
     * may have no database row yet: for sc_ ids the track is hydrated as a guest so
     * the fallback sources still know what to match.
     */
    private fun queryForUntrackedMediaId(mediaId: String): TrackQuery? {
        if (!SoundCloudConverter.isSoundCloudMediaId(mediaId)) return null
        val trackId = SoundCloudConverter.trackIdOf(mediaId) ?: return null

        // the resolver already hydrated this track before failing; reuse it rather than paying
        // for the same two endpoints again for each source in the priority list
        soundCloudQueryMemo[mediaId]?.let { (storedAtMs, memoQuery) ->
            if (System.currentTimeMillis() - storedAtMs <= SoundCloudQueryMemoTtlMs) return memoQuery
            soundCloudQueryMemo.remove(mediaId)
        }

        val track =
            runBlocking(Dispatchers.IO) {
                withTimeoutOrNull(SOURCE_RESOLUTION_TIMEOUT_MS) {
                    SoundCloudClient.trackByIdMobile(trackId) ?: SoundCloudClient.trackById(trackId)
                }
            } ?: return null
        val query =
            TrackQuery(
                title = track.title,
                artists = listOf(track.artistName),
                durationMs = track.durationMs,
            )
        memoSoundCloudQuery(mediaId, query)
        return query
    }

    /**
     * Records what a native sc_ track hydrated into, so the remaining fallback sources in the
     * same resolution attempt can match it without fetching it again. Pruned opportunistically:
     * this map lives for the whole service, so a long listening session would otherwise retain
     * every SoundCloud track it ever touched.
     */
    private fun memoSoundCloudQuery(
        mediaId: String,
        query: TrackQuery,
    ) {
        val now = System.currentTimeMillis()
        soundCloudQueryMemo[mediaId] = now to query
        if (soundCloudQueryMemo.size <= SOUND_CLOUD_QUERY_MEMO_MAX) return
        soundCloudQueryMemo.entries
            .filter { now - it.value.first > SoundCloudQueryMemoTtlMs }
            .forEach { soundCloudQueryMemo.remove(it.key) }
        while (soundCloudQueryMemo.size > SOUND_CLOUD_QUERY_MEMO_MAX) {
            val oldest = soundCloudQueryMemo.entries.minByOrNull { it.value.first } ?: break
            soundCloudQueryMemo.remove(oldest.key)
        }
    }

    private fun clearModulePlayback(mediaId: String) {
        if (modulePlaybackFormat.value?.mediaId == mediaId) modulePlaybackFormat.value = null
    }

    /** describes a module's stream in the shape the player already reads formats in */
    private fun SourceStream.asPlaybackFormat(
        mediaId: String,
        storedFormat: FormatEntity?,
        contentLength: Long?,
    ): ModulePlaybackFormat {
        val codecName = codec?.uppercase().orEmpty()
        val mimeType =
            when {
                codecName.contains("FLAC") -> "audio/flac"
                codecName.contains("ALAC") -> "audio/mp4"
                codecName.contains("AAC") -> "audio/mp4"
                codecName.contains("OPUS") -> "audio/opus"
                codecName.contains("VORBIS") -> "audio/ogg"
                else -> "audio/mpeg"
            }
        val codecs =
            when {
                codecName.contains("FLAC") -> "flac"
                codecName.contains("ALAC") -> "alac"
                codecName.contains("AAC") -> "AAC"
                codecName.contains("OPUS") -> "opus"
                codecName.contains("VORBIS") -> "vorbis"
                else -> codecName.lowercase()
            }
        return ModulePlaybackFormat(
            mediaId = mediaId,
            sourceLabel = sourceLabel,
            catalogueId = matched.id,
            qualityLabel = qualityLabel,
            format =
                FormatEntity(
                    id = mediaId,
                    itag = 0,
                    mimeType = mimeType,
                    codecs = codecs,
                    bitrate = bitrateBps ?: 0,
                    sampleRate = sampleRateHz,
                    contentLength = contentLength ?: 0L,
                    loudnessDb = storedFormat?.loudnessDb,
                    perceptualLoudnessDb = storedFormat?.perceptualLoudnessDb,
                    playbackUrl = storedFormat?.playbackUrl,
                ),
        )
    }

    private fun extractContentLengthFromUrl(url: String): Long? =
        url
            .toHttpUrlOrNull()
            ?.queryParameter("clen")
            ?.toLongOrNull()
            ?.takeIf { it > 0L }

    private fun extractItagFromUrl(url: String): Int? =
        url
            .toHttpUrlOrNull()
            ?.queryParameter("itag")
            ?.toIntOrNull()
            ?.takeIf { it > 0 }

    private fun ensureCompatiblePlayerCacheFormat(
        mediaId: String,
        itag: Int?,
        contentLength: Long?,
    ) {
        runCatching {
            val metadata = playerCache.getContentMetadata(mediaId)
            val cachedItag = metadata.get(PLAYBACK_FORMAT_ID_METADATA_KEY, C.INDEX_UNSET.toLong()).toInt()
            val cachedLength = ContentMetadata.getContentLength(metadata)
            val hasIncompatibleItag =
                itag != null &&
                    itag > 0 &&
                    cachedItag != C.INDEX_UNSET &&
                    cachedItag != itag
            val hasIncompatibleLength =
                contentLength != null &&
                    contentLength > 0L &&
                    cachedLength != C.LENGTH_UNSET.toLong() &&
                    cachedLength > 0L &&
                    cachedLength != contentLength

            if ((hasIncompatibleItag || hasIncompatibleLength) && playerCache.getCachedSpans(mediaId).isNotEmpty()) {
                Timber.tag(TAG).i(
                    "Evicting incompatible playerCache resource for %s (cachedItag=%d nextItag=%s cachedLen=%d nextLen=%s)",
                    mediaId,
                    cachedItag,
                    itag,
                    cachedLength,
                    contentLength,
                )
                playerCache.removeResource(mediaId)
            }

            if ((itag != null && itag > 0) || (contentLength != null && contentLength > 0L)) {
                val mutations = ContentMetadataMutations()
                if (itag != null && itag > 0) {
                    mutations.set(PLAYBACK_FORMAT_ID_METADATA_KEY, itag.toLong())
                }
                if (contentLength != null && contentLength > 0L) {
                    ContentMetadataMutations.setContentLength(mutations, contentLength)
                }
                playerCache.applyContentMetadataMutations(mediaId, mutations)
            }
        }
    }


    private fun FormatEntity?.hasDisplayablePlaybackDetails(): Boolean {
        val format = this ?: return false
        return format.bitrate > 0 ||
            format.codecs.isNotBlank() ||
            format.mimeType.isNotBlank() ||
            format.contentLength > 0L
    }

    private fun persistResolvedPlaybackFormat(
        mediaId: String,
        playbackData: YTPlayerUtils.PlaybackData,
    ) {
        val format = playbackData.format
        val loudnessDb = playbackData.audioConfig?.loudnessDb
        val perceptualLoudnessDb = playbackData.audioConfig?.perceptualLoudnessDb
        val resolvedContentLength =
            format.contentLength?.takeIf { it > 0L }
                ?: extractContentLengthFromUrl(playbackData.streamUrl)
                ?: 0L
        val resolvedCodecs =
            format.mimeType
                .substringAfter("codecs=", "")
                .removeSurrounding("\"")
                .substringBefore("\"")
        resolvedContentLength.takeIf { it > 0L }?.let { contentLengthCache[mediaId] = it }

        Timber
            .tag(
                "AudioNormalization",
            ).d("Storing format for $mediaId with loudnessDb: $loudnessDb, perceptualLoudnessDb: $perceptualLoudnessDb")
        if (loudnessDb == null && perceptualLoudnessDb == null) {
            Timber.tag("AudioNormalization").w("No loudness data available from YouTube for video: $mediaId")
        }

        val formatEntity =
            FormatEntity(
                id = mediaId,
                itag = format.itag,
                mimeType = format.mimeType.split(";")[0],
                codecs = resolvedCodecs,
                bitrate = format.bitrate,
                sampleRate = format.audioSampleRate,
                contentLength = resolvedContentLength,
                loudnessDb = loudnessDb,
                perceptualLoudnessDb = perceptualLoudnessDb,
                playbackUrl = playbackData.playbackTracking?.videostatsPlaybackUrl?.baseUrl,
            )
        val resolvedNormalizationFactor = calculateAudioNormalizationFactor(formatEntity, normalizeAudio = true)
        audioNormalizationFactorCache[mediaId] = resolvedNormalizationFactor
        scope.launch {
            if (currentMediaMetadata.value?.id == mediaId &&
                dataStore.get(AudioNormalizationKey, true)
            ) {
                normalizeFactor.value = resolvedNormalizationFactor
            } else if ((isCrossfading || crossfadeHandoffInProgress) &&
                secondaryCrossfadeTarget?.mediaId == mediaId
            ) {
                applyEffectiveVolumeImmediately(currentEffectivePlayerVolume())
            }
        }

        database.query {
            upsert(formatEntity)
        }
    }

    private fun resolveCachedDataSpec(
        dataSpec: DataSpec,
        mediaId: String,
        knownContentLength: Long?,
    ): DataSpec? {
        val requestedLength =
            when {
                dataSpec.length > 0L -> {
                    dataSpec.length
                }

                knownContentLength != null && knownContentLength > dataSpec.position -> {
                    knownContentLength - dataSpec.position
                }

                else -> {
                    return null
                }
            }

        val cachedLength =
            getContinuousCachedLength(
                mediaId = mediaId,
                position = dataSpec.position,
                requestedLength = requestedLength,
            )

        if (cachedLength < requestedLength) return null

        return dataSpec.subrange(0L, requestedLength)
    }

    private fun getContinuousCachedLength(
        mediaId: String,
        position: Long,
        requestedLength: Long,
    ): Long {
        val targetEnd = position.saturatingAdd(requestedLength)
        var cursor = position
        val spans =
            (
                runCatching { downloadCache.getCachedSpans(mediaId).toList() }.getOrNull().orEmpty() +
                    runCatching { playerCache.getCachedSpans(mediaId).toList() }.getOrNull().orEmpty()
            ).asSequence()
                .filter { span -> span.position.saturatingAdd(span.length) > position }
                .sortedBy { span -> span.position }
                .toList()

        for (span in spans) {
            if (span.position > cursor) break
            val spanEnd = span.position.saturatingAdd(span.length)
            if (spanEnd > cursor) {
                cursor = minOf(spanEnd, targetEnd)
                if (cursor >= targetEnd) break
            }
        }

        return (cursor - position).coerceAtLeast(0L)
    }

    private fun Long.saturatingAdd(value: Long): Long {
        if (value <= 0L) return this
        val result = this + value
        return if (result < this) Long.MAX_VALUE else result
    }

    private fun Uri.shouldBypassYouTubeResolver(): Boolean {
        val normalizedScheme = scheme?.lowercase(Locale.US)
        return normalizedScheme == "content" ||
            normalizedScheme == "file" ||
            normalizedScheme == "android.resource" ||
            normalizedScheme == "http" ||
            normalizedScheme == "https"
    }

    private fun Uri.shouldBypassPlayerCache(): Boolean {
        val normalizedScheme = scheme?.lowercase(Locale.US)
        return normalizedScheme == "content" ||
            normalizedScheme == "file" ||
            normalizedScheme == "android.resource"
    }

    private fun createMediaSourceFactory() =
        DefaultMediaSourceFactory(
            createDataSourceFactory(),
            DefaultExtractorsFactory(),
        )

    private class SchemeRoutingDataSource(
        private val cachedFactory: DataSource.Factory,
        private val directFactory: DataSource.Factory,
    ) : DataSource {
        private val transferListeners = mutableListOf<TransferListener>()
        private var delegate: DataSource? = null

        override fun addTransferListener(transferListener: TransferListener) {
            transferListeners += transferListener
            delegate?.addTransferListener(transferListener)
        }

        override fun open(dataSpec: DataSpec): Long {
            val normalizedScheme = dataSpec.uri.scheme?.lowercase(Locale.US)
            val selectedFactory =
                if (
                    normalizedScheme == "content" ||
                    normalizedScheme == "file" ||
                    normalizedScheme == "android.resource"
                ) {
                    directFactory
                } else {
                    cachedFactory
                }
            val selectedDataSource = selectedFactory.createDataSource()
            transferListeners.forEach(selectedDataSource::addTransferListener)
            delegate = selectedDataSource
            return selectedDataSource.open(dataSpec)
        }

        override fun read(
            buffer: ByteArray,
            offset: Int,
            length: Int,
        ): Int = checkNotNull(delegate).read(buffer, offset, length)

        override fun getUri(): Uri? = delegate?.uri

        override fun getResponseHeaders(): Map<String, List<String>> = delegate?.responseHeaders ?: emptyMap()

        override fun close() {
            delegate?.close()
            delegate = null
        }
    }

    /**
     * Applies the user's skip-silence choice to both players, minus the cases the
     * audio sink cannot honour: silence trimming needs the PCM stream, so it is off
     * while the stream is offloaded. The player's flag is the only thing that gives
     * way here - the preference is left alone.
     */
    private fun applySkipSilence(
        requested: Boolean,
        offloadActive: Boolean,
    ) {
        val effective = requested && !offloadActive
        localPlayer.skipSilenceEnabled = effective
        secondaryCrossfadePlayer?.skipSilenceEnabled = effective
    }

    private data class OffloadInputs(
        val offloadEnabled: Boolean,
        val crossfadeEnabled: Boolean,
        val eqEnabled: Boolean,
        val skipSilenceEnabled: Boolean,
    )

    private fun updateAudioOffload(enabled: Boolean) {
        val effectiveEnabled = enabled && !crossfadeEnabled
        runCatching {
            val builder = localPlayer.trackSelectionParameters.buildUpon()
            val audioOffloadPrefsClass = Class.forName("androidx.media3.common.AudioOffloadPreferences")
            val audioOffloadPrefsBuilderClass = Class.forName("androidx.media3.common.AudioOffloadPreferences\$Builder")

            val modeFieldName = if (effectiveEnabled) "AUDIO_OFFLOAD_MODE_ENABLED" else "AUDIO_OFFLOAD_MODE_DISABLED"
            val mode = audioOffloadPrefsClass.getField(modeFieldName).getInt(null)

            val prefsBuilder = audioOffloadPrefsBuilderClass.getDeclaredConstructor().newInstance()
            audioOffloadPrefsBuilderClass.getMethod("setAudioOffloadMode", Int::class.javaPrimitiveType).invoke(prefsBuilder, mode)
            val prefs = audioOffloadPrefsBuilderClass.getMethod("build").invoke(prefsBuilder)

            val setMethod =
                builder.javaClass.methods.firstOrNull { method ->
                    method.name == "setAudioOffloadPreferences" && method.parameterTypes.size == 1
                }
            if (setMethod != null) {
                setMethod.invoke(builder, prefs)
                localPlayer.trackSelectionParameters = builder.build()
            }
        }
        localPlayer.setOffloadEnabled(effectiveEnabled)
    }

    private fun updateWakeLock() {
        val wl = wakeLock ?: return
        val shouldHold = wakelockEnabled && (player.isPlaying || isCrossfadeContinuouslyPlaying())
        if (shouldHold && !wl.isHeld) {
            wl.acquire()
        } else if (!shouldHold && wl.isHeld) {
            wl.release()
        }
    }

    private fun createPrimaryLoadControl(): DefaultLoadControl =
        DefaultLoadControl
            .Builder()
            .setBufferDurationsMs(
                PRIMARY_MIN_BUFFER_MS,
                PRIMARY_MAX_BUFFER_MS,
                if (fastPlaybackStartEnabled) {
                    FAST_START_BUFFER_FOR_PLAYBACK_MS
                } else {
                    PRIMARY_BUFFER_FOR_PLAYBACK_MS
                },
                if (fastPlaybackStartEnabled) {
                    FAST_START_BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS
                } else {
                    PRIMARY_BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS
                },
            ).setPrioritizeTimeOverSizeThresholds(true)
            .build()

    private fun createCrossfadeLoadControl(): DefaultLoadControl =
        DefaultLoadControl
            .Builder()
            .setBufferDurationsMs(
                CROSSFADE_MIN_BUFFER_MS,
                CROSSFADE_MAX_BUFFER_MS,
                CROSSFADE_MIN_BUFFER_BEFORE_START_MS.toInt(),
                CROSSFADE_MIN_BUFFER_BEFORE_START_MS.toInt(),
            ).setPrioritizeTimeOverSizeThresholds(true)
            .build()

    private fun createRenderersFactory(
        gainAndSyncProcessor: PlaybackGainAndSyncAudioProcessor,
        reverbProcessor: ReverbAudioProcessor,
        jamesDspProcessor: JamesDspAudioProcessor,
    ) =
        object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean,
            ) = DefaultAudioSink
                .Builder(context)
                .setEnableFloatOutput(false)
                .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                .setAudioProcessorChain(
                    PlaybackAudioProcessorChain(
                        gainAndSyncProcessor = gainAndSyncProcessor,
                        reverbProcessor = reverbProcessor,
                        jamesDspProcessor = jamesDspProcessor,
                        silenceSkippingAudioProcessor =
                            SilenceSkippingAudioProcessor(),
                        sonicAudioProcessor = SonicAudioProcessor(),
                    ),
                ).build()
        }

    override fun onPlaybackStatsReady(
        eventTime: AnalyticsListener.EventTime,
        playbackStats: PlaybackStats,
    ) {
        val mediaItem = eventTime.timeline.getWindow(eventTime.windowIndex, Timeline.Window()).mediaItem
        val mediaId = mediaItem.mediaId
        val thresholdMs = historyThresholdMs()
        val pendingSession = popPendingHistoryFinalization(mediaId)
        val alreadyPersistedForSession = pendingSession?.eventId != null || pendingSession?.remoteRegistered == true
        val reachedHistoryThreshold =
            playbackStats.totalPlayTimeMs >= thresholdMs &&
                !dataStore.get(PauseListenHistoryKey, false)
        val shouldPersistHistory = alreadyPersistedForSession || reachedHistoryThreshold

        if (shouldPersistHistory) {
            ioScope.launch {
                val pendingResult =
                    pendingSession?.let { session ->
                        historyRecordingJobs[session.sessionToken]
                            ?.let { deferred ->
                                runCatching { deferred.await() }
                                    .onFailure(::reportException)
                                    .getOrNull()
                            }?.let { result ->
                                session.copy(
                                    eventId = result.eventId ?: session.eventId,
                                    remoteRegistered = session.remoteRegistered || result.remoteRegistered,
                                )
                            }
                            ?: session
                    }

                val fallbackMetadata = mediaItem.metadata
                val eventId =
                    pendingResult?.eventId ?: insertPlaybackHistoryEvent(
                        mediaId = mediaId,
                        playTimeMs = playbackStats.totalPlayTimeMs,
                        mediaMetadata = fallbackMetadata,
                    )

                if (eventId != null) {
                    runCatching {
                        database.updateEventPlayTime(eventId, playbackStats.totalPlayTimeMs)
                    }.onFailure(::reportException)
                }

                try {
                    database.withTransaction {
                        incrementTotalPlayTime(mediaId, playbackStats.totalPlayTimeMs)
                    }
                } catch (_: SQLException) {
                } catch (throwable: Throwable) {
                    reportException(throwable)
                }

                if (pendingResult?.remoteRegistered != true) {
                    registerRemotePlaybackHistory(mediaId)
                }
            }

            ioScope.launch {
                try {
                    val song =
                        database.song(mediaId).first()
                            ?: return@launch

                    val lbEnabled = dataStore.get(ListenBrainzEnabledKey, false)
                    val lbToken = dataStore.get(ListenBrainzTokenKey, "")
                    val historyPaused = dataStore.get(PauseListenHistoryKey, false)
                    if (lbEnabled && !lbToken.isNullOrBlank() && !historyPaused) {
                        val endMs = System.currentTimeMillis()
                        val startMs = endMs - playbackStats.totalPlayTimeMs
                        try {
                            ListenBrainzManager.submitFinished(this@MusicService, lbToken, song, startMs, endMs)
                        } catch (ie: Exception) {
                            Timber.tag("MusicService").v(ie, "ListenBrainz finished submit failed")
                        }
                    }
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun currentPresenceSong(): Song? =
        resolvePresenceSong(
            dbSong = currentSong.value,
            mediaMetadata = player.currentMetadata,
            durationMs = player.duration,
        )

    private fun resolvePresenceSong(
        dbSong: Song?,
        mediaMetadata: MediaMetadata?,
        durationMs: Long,
    ): Song? {
        val metadataSong = mediaMetadata?.let { createTransientSongFromMedia(it) }
        val song =
            when {
                dbSong == null -> metadataSong
                metadataSong == null -> dbSong
                else -> dbSong.withPresenceMetadata(metadataSong)
            }

        return song.withResolvedPresenceDuration(durationMs)
    }

    private fun Song.withPresenceMetadata(metadataSong: Song): Song {
        val resolvedArtists =
            metadataSong.artists.takeIf { metadataArtists ->
                metadataArtists.any { it.hasRemotePresenceId() }
            } ?: artists

        return copy(
            song =
                song.copy(
                    thumbnailUrl = song.thumbnailUrl ?: metadataSong.song.thumbnailUrl,
                    albumId = song.albumId ?: metadataSong.song.albumId,
                    albumName = song.albumName ?: metadataSong.song.albumName,
                ),
            artists = resolvedArtists,
            album = album ?: metadataSong.album,
        )
    }

    private fun Song?.withResolvedPresenceDuration(durationMs: Long): Song? {
        val song = this ?: return null
        if (song.song.duration > 0 || durationMs <= 0) return song
        val durationSeconds =
            (durationMs / 1000L)
                .coerceAtLeast(1L)
                .coerceAtMost(Int.MAX_VALUE.toLong())
                .toInt()
        return song.copy(song = song.song.copy(duration = durationSeconds))
    }

    private fun ArtistEntity.hasRemotePresenceId(): Boolean = channelId.isRemotePresenceId() || id.isRemotePresenceId()

    private fun String?.isRemotePresenceId(): Boolean {
        val id = this?.trim()?.takeIf { it.isNotBlank() } ?: return false
        return !id.isLocalMediaId() &&
            !id.startsWith("LOCAL_ARTIST_") &&
            !id.startsWith("LA") &&
            !id.contains("privately_owned_artist", ignoreCase = true)
    }

    // Create a transient Song object from current Player MediaMetadata when the DB doesn't have it.
    private fun createTransientSongFromMedia(media: MediaMetadata): Song {
        val songEntity =
            SongEntity(
                id = media.id,
                title = media.title,
                duration = media.duration,
                thumbnailUrl = media.thumbnailUrl,
                albumId = media.album?.id,
                albumName = media.album?.title,
                explicit = media.explicit,
                isMusicVideo = media.isMusicVideo,
                isLocal = media.id.isLocalMediaId(),
            )

        val artists =
            media.artists.map { artist ->
                ArtistEntity(
                    id = artist.id ?: "LA_unknown_${artist.name}",
                    name = artist.name,
                    thumbnailUrl = if (!artist.thumbnailUrl.isNullOrBlank()) artist.thumbnailUrl else media.thumbnailUrl,
                    isLocal = artist.id == null || artist.id.isLocalMediaId(),
                )
            }

        val album =
            media.album?.let { alb ->
                AlbumEntity(
                    id = alb.id,
                    playlistId = null,
                    title = alb.title,
                    year = null,
                    thumbnailUrl = media.thumbnailUrl,
                    themeColor = null,
                    songCount = 1,
                    duration = media.duration,
                    isLocal = media.id.isLocalMediaId(),
                )
            }

        return Song(
            song = songEntity,
            artists = artists,
            album = album,
            format = null,
        )
    }

    private inline fun <reified T> readPersistentObject(fileName: String): T? {
        val persistentFile = filesDir.resolve(fileName)
        if (!persistentFile.exists() || !persistentFile.isFile) return null

        return synchronized(persistentStateLock) {
            runCatching {
                persistentFile.inputStream().use { fis ->
                    ObjectInputStream(fis).use { input ->
                        val payload = input.readObject()
                        check(payload is T) { "Unexpected persistent payload type for $fileName" }
                        payload
                    }
                }
            }.onFailure {
                Timber.tag(TAG).w(it, "Failed to read persistent file: $fileName")
            }.getOrNull()
        }
    }

    private fun clearPersistedQueueFiles() {
        persistentSaveGeneration.incrementAndGet()
        synchronized(persistentStateLock) {
            listOf(
                PERSISTENT_QUEUE_FILE,
                PERSISTENT_PLAYER_STATE_FILE,
                PERSISTENT_AUTOMIX_FILE,
            ).forEach { fileName ->
                val persistentFile = filesDir.resolve(fileName)
                val tempFile = filesDir.resolve("$fileName.tmp")
                runCatching {
                    if (persistentFile.exists() && !persistentFile.delete()) {
                        Timber.tag(TAG).w("Failed to delete persistent file: $fileName")
                    }
                    if (tempFile.exists() && !tempFile.delete()) {
                        Timber.tag(TAG).w("Failed to delete temporary persistent file: $fileName")
                    }
                }.onFailure {
                    Timber.tag(TAG).w(it, "Failed to clear persistent file: $fileName")
                }
            }
        }
    }

    private fun writePersistentObject(
        fileName: String,
        payload: Serializable,
    ) {
        val persistentFile = filesDir.resolve(fileName)
        val tempFile = filesDir.resolve("$fileName.tmp")

        synchronized(persistentStateLock) {
            runCatching {
                FileOutputStream(tempFile).use { fos ->
                    ObjectOutputStream(fos).use { output ->
                        output.writeObject(payload)
                        output.flush()
                    }
                }

                if (!tempFile.renameTo(persistentFile)) {
                    if (persistentFile.exists() && !persistentFile.delete()) {
                        error("Could not replace $fileName")
                    }
                    if (!tempFile.renameTo(persistentFile)) {
                        error("Could not atomically move $fileName")
                    }
                }
            }.onFailure {
                runCatching { tempFile.delete() }
                reportException(it)
            }
        }
    }

    private fun MediaItem.toPersistableMetadata(): dev.citali.lunartune.models.MediaMetadata? {
        val tagged = metadata
        if (tagged != null) return tagged

        val id =
            mediaId
                .trim()
                .ifBlank {
                    localConfiguration
                        ?.uri
                        ?.toString()
                        ?.trim()
                        .orEmpty()
                }.takeIf { it.isNotBlank() } ?: return null

        val title =
            mediaMetadata.title
                ?.toString()
                ?.trim()
                .takeIf { !it.isNullOrBlank() }
                ?: id

        val artistText =
            mediaMetadata.artist
                ?.toString()
                ?.trim()
                .takeIf { !it.isNullOrBlank() }
                ?: mediaMetadata.subtitle
                    ?.toString()
                    ?.trim()
                    .takeIf { !it.isNullOrBlank() }

        val artists =
            artistText
                ?.split(",")
                ?.mapNotNull { it.trim().takeIf(String::isNotBlank) }
                ?.map { name ->
                    dev.citali.lunartune.models.MediaMetadata
                        .Artist(id = null, name = name)
                }.orEmpty()

        val thumbnailUrl = mediaMetadata.artworkUri?.toString()
        val albumTitle =
            mediaMetadata.albumTitle
                ?.toString()
                ?.trim()
                .takeIf { !it.isNullOrBlank() }
        val album =
            albumTitle?.let { titleValue ->
                dev.citali.lunartune.models.MediaMetadata
                    .Album(id = titleValue, title = titleValue)
            }

        return dev.citali.lunartune.models.MediaMetadata(
            id = id,
            title = title,
            artists = artists,
            duration = -1,
            thumbnailUrl = thumbnailUrl,
            album = album,
            explicit = false,
            liked = false,
            likedDate = null,
            inLibrary = null,
        )
    }

    private suspend fun saveQueueToDisk() {
        val saveGeneration = persistentSaveGeneration.get()
        val snapshot =
            withContext(Dispatchers.Main.immediate) {
                if (
                    saveGeneration != persistentSaveGeneration.get() ||
                    isRestoringPersistentState ||
                    isHydratingRestoredQueue
                ) {
                    return@withContext null
                }

                val mediaItemsSnapshot = player.mediaItems.mapNotNull { it.toPersistableMetadata() }
                if (mediaItemsSnapshot.isEmpty()) return@withContext null

                val currentMediaItemIndex = player.currentMediaItemIndex
                val currentPosition = player.currentPosition
                val persistQueue =
                    currentQueue.toPersistQueue(
                        title = queueTitle,
                        items = mediaItemsSnapshot,
                        mediaItemIndex = currentMediaItemIndex,
                        position = currentPosition,
                    )
                val persistPlayerState =
                    PersistPlayerState(
                        playWhenReady = player.playWhenReady,
                        repeatMode = player.repeatMode,
                        shuffleModeEnabled = player.shuffleModeEnabled,
                        volume = playerVolume.value,
                        currentPosition = currentPosition,
                        currentMediaItemIndex = currentMediaItemIndex,
                        playbackState = player.playbackState,
                    )

                persistQueue to persistPlayerState
            } ?: return

        withContext(Dispatchers.IO) {
            if (saveGeneration != persistentSaveGeneration.get()) return@withContext
            writePersistentObject(PERSISTENT_QUEUE_FILE, snapshot.first)
            if (saveGeneration != persistentSaveGeneration.get()) return@withContext
            writePersistentObject(PERSISTENT_PLAYER_STATE_FILE, snapshot.second)
        }
    }

    override fun onDestroy() {
        equalizerPlaybackController.detach(this)
        discordServiceStopping = true
        discordKeepAliveJob?.cancel()
        discordKeepAliveJob = null
        requestDiscordSync(
            reason = "service_destroy",
            force = true,
        )
        super.onDestroy()
        effectiveVolumeRampJob?.cancel()
        effectiveVolumeRampJob = null
        cancelCrossfade(resetVolume = false, resetPauseAtEnd = true)
        audioRouteRecoveryJob?.cancel()
        if (audioDeviceCallbackRegistered) {
            audioManager.unregisterAudioDeviceCallback(audioDeviceCallback)
            audioDeviceCallbackRegistered = false
        }
        unregisterBluetoothReceiver()
        unregisterMuteRecoveryObserver()
        if (aodScreenOffReceiver != null) {
            try {
                unregisterReceiver(aodScreenOffReceiver)
            } catch (_: Exception) {
            }
            aodScreenOffReceiver = null
        }
        try {
            scope.launch { stopTogetherInternal() }
        } catch (_: Exception) {
        }
        try {
            connectivityObserver.unregister()
        } catch (_: Exception) {
        }
        lyricsPreloadManager?.destroy()
        lyricsPreloadManager = null
        abandonAudioFocus()
        try {
            releaseAudioEffects()
        } catch (_: Exception) {
        }
        try {
            if (dataStore.get(PersistentQueueKey, true) && player.mediaItemCount > 0) {
                runBlocking {
                    saveQueueToDisk()
                }
            }
        } catch (_: Exception) {
        }
        try {
            mediaSession.release()
        } catch (_: Exception) {
        }
        try {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        } catch (_: Exception) {
        }
        try {
            localPlayer.removeListener(audioEffectPlayerListener)
            player.removeListener(this)
            player.removeListener(sleepTimer)
            player.release()
        } catch (_: Exception) {
        }
        scopeJob.cancel()
    }

    override fun onBind(intent: Intent?): android.os.IBinder? {
        hasBoundClients = true
        cancelIdleStop()
        clearDiscordServiceStoppingIfRevived("bind")
        val result = super.onBind(intent) ?: binder
        if (player.mediaItemCount > 0 && player.currentMediaItem != null) {
            currentMediaMetadata.value = player.currentMetadata
            scope.launch {
                delay(50)
                updateNotification()
            }
        }
        return result
    }

    override fun onUnbind(intent: Intent?): Boolean {
        hasBoundClients = false
        scheduleStopIfIdle()
        return super.onUnbind(intent)
    }

    override fun onRebind(intent: Intent?) {
        hasBoundClients = true
        cancelIdleStop()
        clearDiscordServiceStoppingIfRevived("rebind")
        super.onRebind(intent)
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)

        val stopMusicOnTaskClearEnabled = dataStore.get(StopMusicOnTaskClearKey, false)

        try {
            val state = togetherSessionState.value
            val isHostSessionActive =
                state is dev.citali.lunartune.together.TogetherSessionState.Hosting ||
                    state is dev.citali.lunartune.together.TogetherSessionState.HostingOnline ||
                    (
                        state is dev.citali.lunartune.together.TogetherSessionState.Joined &&
                            state.role is dev.citali.lunartune.together.TogetherRole.Host
                    )

            val isPlaybackInactive = player.playbackState == Player.STATE_IDLE || player.mediaItemCount == 0

            if (shouldStopServiceOnTaskRemoved(stopMusicOnTaskClearEnabled, isHostSessionActive, isPlaybackInactive)) {
                if (stopMusicOnTaskClearEnabled) {
                    discordServiceStopping = true
                    requestDiscordSync(
                        reason = "task_removed_stop_music_on_task_clear",
                        force = true,
                    )
                    runCatching { stopAndClearPlayback(clearPersistentState = true, fadeOut = false) }
                    stopForegroundAndSelf()
                    return
                }

                if (isHostSessionActive && isPlaybackInactive) {
                    discordServiceStopping = true
                    requestDiscordSync(
                        reason = "task_removed_host_inactive",
                        force = true,
                    )
                    runCatching { scope.launch { stopTogetherInternal() } }
                    runCatching { togetherSessionState.value = dev.citali.lunartune.together.TogetherSessionState.Idle }
                    stopSelf()
                    return
                }
            }

            if (dataStore.get(PersistentQueueKey, true) && player.mediaItemCount > 0) {
                runBlocking { saveQueueToDisk() }
            }
        } catch (_: Exception) {
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo) = mediaSession

    private fun handleMediaNotificationDismissed(intent: Intent) {
        val originalDeleteIntent =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(
                    EXTRA_MEDIA_NOTIFICATION_DELETE_INTENT,
                    PendingIntent::class.java,
                )
            } else {
                intent.getParcelableExtra(EXTRA_MEDIA_NOTIFICATION_DELETE_INTENT)
            }

        val isForeground = isAppInForeground()
        if (!player.isPlaying && !isForeground) {
            pausedPresenceGate = PausedPresenceGate.HiddenByNotificationDismiss
            requestDiscordSync(
                reason = "notification_dismissed_while_paused_background",
                force = true,
            )
        } else if (!player.isPlaying) {
            Timber.tag(DISCORD_SYNC_TAG).d(
                "notification dismissed while paused but app is foreground; keeping paused RPC visible",
            )
        }

        runCatching {
            originalDeleteIntent?.send()
        }.onFailure {
            Timber.tag(DISCORD_SYNC_TAG).w(it, "failed to forward original notification delete intent")
        }
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        if (intent?.action == ACTION_MEDIA_NOTIFICATION_DISMISSED) {
            handleMediaNotificationDismissed(intent)
            return START_NOT_STICKY
        }

        ensureStartedAsForeground()
        clearDiscordServiceStoppingIfRevived("start_command")
        when (intent?.action) {
            "dev.citali.lunartune.WIDGET_PLAY_PAUSE" -> {
                if (player.isPlaying) requestPlaybackStop() else requestPlaybackStart()
            }

            "dev.citali.lunartune.WIDGET_SKIP_NEXT" -> {
                if (!manualSeekToIndexWithCrossfade(player.nextMediaItemIndex)) {
                    if (player.hasNextMediaItem()) {
                        requestSongChange {
                            player.seekToNext()
                            player.prepare()
                            player.playWhenReady = true
                        }
                    }
                }
            }

            "dev.citali.lunartune.WIDGET_SKIP_PREV" -> {
                if (!manualSeekToIndexWithCrossfade(player.previousMediaItemIndex)) {
                    if (player.hasPreviousMediaItem()) {
                        requestSongChange {
                            player.seekToPrevious()
                            player.prepare()
                            player.playWhenReady = true
                        }
                    }
                }
            }
        }
        super.onStartCommand(intent, flags, startId)
        return START_NOT_STICKY
    }

    override fun onUpdateNotification(
        session: MediaSession,
        startInForegroundRequired: Boolean,
    ) {
        val shouldShowNotification =
            shouldShowPlaybackNotification(
                startInForegroundRequired = startInForegroundRequired,
                hasResumablePlayback = hasResumablePlaybackNotification(),
            )
        if (!shouldShowNotification) return

        ensureStartedAsForeground()
        runCatching { super.onUpdateNotification(session, true) }
            .onFailure { reportException(it) }
    }

    // ── Widget Support ────────────────────────────────────────────────────────────

    fun updateWidget() {
        widgetUpdater.update()
        widgetUpdater.updateProgressTracking()
    }

    inner class MusicBinder : Binder() {
        val service: MusicService
            get() = this@MusicService
    }

    companion object {
        internal fun shouldStopServiceOnTaskRemoved(
            stopMusicOnTaskClearEnabled: Boolean,
            isHostSessionActive: Boolean,
            isPlaybackInactive: Boolean,
        ): Boolean = (isHostSessionActive && isPlaybackInactive) || stopMusicOnTaskClearEnabled

        internal fun shouldShowPlaybackNotification(
            startInForegroundRequired: Boolean,
            hasResumablePlayback: Boolean,
        ): Boolean = startInForegroundRequired || hasResumablePlayback

        const val ROOT = "root"
        const val HOME = "home"
        const val HOME_QUICK_PICKS = "home_quick_picks"
        const val HOME_FORGOTTEN_FAVORITES = "home_forgotten_favorites"
        const val HOME_KEEP_LISTENING = "home_keep_listening"
        const val HOME_SUGGESTED_SONGS = "home_suggested_songs"
        const val HOME_MIXES_AND_RADIOS = "home_mixes_and_radios"
        const val QUICK_PICKS = "quick_picks"
        const val RECENT = "recent"
        const val LIKED = "liked"
        const val DOWNLOADED = "downloaded"
        const val SONG = "song"
        const val ARTIST = "artist"
        const val ALBUM = "album"
        const val PLAYLIST = "playlist"
        const val ONLINE_PLAYLIST = "online_playlist"

        private const val TAG = "MusicService"
        private const val AUDIO_EFFECT_INITIALIZATION_MAX_ATTEMPTS = 4
        private const val AUDIO_EFFECT_INITIALIZATION_RETRY_DELAY_MS = 250L
        private const val INFINITE_QUEUE_MAX_BOOTSTRAP_PAGES = 3

        /**
         * How long the old song takes to fade away when another song is picked.
         *
         * A song change is quicker than a stop, so the sound does not have to be gone
         * for long before the next one comes in.
         */
        private const val SONG_CHANGE_FADE_OUT_MS = 320L
        private const val DISCORD_SYNC_TAG = "DiscordSync"
        private const val DISCORD_HOLD_TIMEOUT_MS = 7_000L
        private const val DISCORD_KEEP_ALIVE_MS = 3 * 60 * 1000L
        const val CHANNEL_ID = "music_channel_01"
        const val ACTION_MEDIA_NOTIFICATION_DISMISSED =
            "dev.citali.lunartune.action.MEDIA_NOTIFICATION_DISMISSED"
        const val EXTRA_MEDIA_NOTIFICATION_DELETE_INTENT =
            "dev.citali.lunartune.extra.MEDIA_NOTIFICATION_DELETE_INTENT"
        const val NOTIFICATION_ID = 888
        private const val TOGETHER_NOTIFICATION_CHANNEL_ID = "together_room_events"
        private const val TOGETHER_PARTICIPANT_NOTIFICATION_ID = 891
        private const val TOGETHER_INACTIVITY_NOTIFICATION_ID = 892
        private const val TOGETHER_HOST_INACTIVITY_TIMEOUT_MS = 10 * 60 * 1000L
        const val ERROR_CODE_NO_STREAM = 1000001
        const val CHUNK_LENGTH = 1024 * 1024L
        const val PLAYER_CACHE_FRAGMENT_SIZE = 128 * 1024L
        private const val PLAYBACK_FORMAT_ID_METADATA_KEY = "lunartune_itag"
        val RETRYABLE_STREAM_RESPONSE_CODES = setOf(403, 404, 410, 416)
        const val PERSISTENT_QUEUE_FILE = "persistent_queue.data"
        const val PERSISTENT_AUTOMIX_FILE = "persistent_automix.data"
        const val PERSISTENT_PLAYER_STATE_FILE = "persistent_player_state.data"
        const val MAX_CONSECUTIVE_ERR = 5
        const val AUDIO_ROUTE_CHANGE_DEBOUNCE_MS = 350L
        const val AUDIO_EFFECT_ROUTE_REBIND_DELAY_MS = 200L
        const val AUDIO_ROUTE_RECOVERY_MIN_INTERVAL_MS = 1_500L
        const val AUDIO_ROUTE_RECOVERY_RESUME_DELAY_MS = 150L
        const val DEVICE_MUTE_PLAYBACK_NOTICE_INTERVAL_MS = 1_200L
        const val MIN_AUDIO_FOCUS_VOLUME_FACTOR = 0.2f
        const val MIN_AUDIO_NORMALIZATION_FACTOR = 0.25f
        const val MAX_AUDIO_NORMALIZATION_FACTOR = 1.414f
        const val EFFECTIVE_VOLUME_RAMP_FRAME_MS = 16L
        const val EFFECTIVE_VOLUME_RAMP_UP_MS = 350L
        const val EFFECTIVE_VOLUME_RAMP_DOWN_MS = 180L
        const val EFFECTIVE_VOLUME_RAMP_MIN_DELTA = 0.015f
        const val MIN_CROSSFADE_DURATION_MS = 500L
        const val CROSSFADE_END_GUARD_MS = 150L
        const val CROSSFADE_PREPARE_AHEAD_MS = 30_000L
        const val CROSSFADE_READY_TIMEOUT_MS = 5_000L
        const val CROSSFADE_HANDOFF_READY_TIMEOUT_MS = 5_000L
        const val CROSSFADE_FALLBACK_READY_TIMEOUT_MS = 4_000L
        const val CROSSFADE_HANDOFF_BUFFER_MS = 5_000L
        const val CROSSFADE_HANDOFF_SEEK_GUARD_MS = 2_500L
        const val CROSSFADE_HANDOFF_PHASE_TOLERANCE_MS = 3L
        const val CROSSFADE_HANDOFF_MAX_SKIP_SYNC_MS = 2_500L
        const val CROSSFADE_HANDOFF_RESEEK_LEAD_MS = 65L
        const val CROSSFADE_HANDOFF_SPLICE_SAFETY_MS = 8L
        const val CROSSFADE_HANDOFF_SPLICE_DRAIN_TIMEOUT_MS = 1_200L
        const val CROSSFADE_HANDOFF_MAX_DRIFT_MS = 12L
        const val CROSSFADE_HANDOFF_DURATION_MS = 36L
        const val CROSSFADE_HANDOFF_FRAME_MS = 4L
        const val CROSSFADE_HANDOFF_POLL_MS = 4L
        const val CROSSFADE_MIN_BUFFER_BEFORE_START_MS = 5_000L
        const val CROSSFADE_MAX_BUFFER_BEFORE_START_MS = 20_000L
        const val PRIMARY_MIN_BUFFER_MS = 20_000
        const val PRIMARY_MAX_BUFFER_MS = 60_000
        const val PRIMARY_BUFFER_FOR_PLAYBACK_MS = 500
        const val PRIMARY_BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS = 1_500

        // Opt-in only. 150ms starts audio almost immediately but leaves no cushion at
        // all, so any read that fails surfaces straight away as a 2000
        // (ERROR_CODE_IO_UNSPECIFIED). 500ms is still five times faster than the
        // Media3 default of 2500ms, and hides the ordinary jitter of a mobile link.
        const val FAST_START_BUFFER_FOR_PLAYBACK_MS = 500
        const val FAST_START_BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS = 1_500

        // How far ahead of the last usable moment a mid-track URL refresh is started.
        const val REFRESH_URL_LEAD_MS = 20_000L

        // How long the original stream may sit in STATE_BUFFERING before one fresh,
        // unthrottled stream resolution is attempted.
        const val STALL_RECOVERY_TIMEOUT_MS = 15_000L
        // Give the alternate resolution one bounded window. If the player still has no
        // audio after this, stop/skip instead of leaving the track buffering forever.
        const val STALL_RECOVERY_RETRY_TIMEOUT_MS = 45_000L
        // Bound the full YouTube stream URL resolution, including client fallbacks.
        const val PLAYBACK_STREAM_RESOLUTION_TIMEOUT_MS = 45_000L
        const val SOURCE_RESOLUTION_TIMEOUT_MS = 12_000L

    private const val SoundCloudResolutionTimeoutMs = 15_000L
    private const val SoundCloudStreamTtlMs = 30 * 60 * 1000L
    private const val SoundCloudStreamMinRemainingMs = 10_000L
    private const val SoundCloudStreamFingerprint = "soundcloud"
        // How long a hydrated sc_ track stays reusable by the fallback sources. Only needs to
        // outlive one resolution attempt; a minute covers retries without going stale.
        private const val SoundCloudQueryMemoTtlMs = 60_000L

        // Ceiling on how many sc_ tracks may sit in that memo at once.
        private const val SOUND_CLOUD_QUERY_MEMO_MAX = 32
        const val CROSSFADE_MIN_BUFFER_MS = 25_000
        const val CROSSFADE_MAX_BUFFER_MS = 60_000
        const val CROSSFADE_FRAME_MS = 32L
        const val MIN_AUDIBLE_EFFECTIVE_VOLUME = 0.01f
        const val STUCK_MUTED_VOLUME_EPSILON = 0.001f
        const val AUDIBLE_PLAYBACK_VOLUME_CHECK_MS = 2_000L
    }
}

/**
 * Silence trimming, in the units [SilenceSkippingAudioProcessor] takes: microseconds
 * for the durations, a percentage for the volume floor, and a raw 16-bit sample level
 * for "this sample is silent" (500 of 32767 is about -36 dBFS - quiet room tone
 * registers, tape hiss and breathing do not).
 */
private const val SkipSilenceMinimumSilenceUs = 300_000L
private const val SkipSilenceRetentionRatio = 0.15f
private const val SkipSilenceMaxKeptUs = 400_000L
private const val SkipSilenceMinVolumePercent = 10
private const val SkipSilenceThresholdLevel: Short = 500
