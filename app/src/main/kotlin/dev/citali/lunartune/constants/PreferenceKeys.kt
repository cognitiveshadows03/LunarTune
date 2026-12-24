/*
 * LunarTune (2026)
 * © cognitiveshadows03 — github.com/cognitiveshadows03
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package dev.citali.lunartune.constants

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import java.time.LocalDateTime
import java.time.ZoneOffset
import kotlin.math.cos
import kotlin.math.sin

val DynamicThemeKey = booleanPreferencesKey("dynamicTheme")
val CustomThemeColorKey = stringPreferencesKey("customThemeColor")
val RandomThemeOnStartupKey = booleanPreferencesKey("randomThemeOnStartup")
val DarkModeKey = stringPreferencesKey("darkMode")
val PureBlackKey = booleanPreferencesKey("pureBlack")
val DisableAnimationsKey = booleanPreferencesKey("disableAnimations")
val ForceHighRefreshRateKey = booleanPreferencesKey("forceHighRefreshRate")
val LogSlowFramesKey = booleanPreferencesKey("log_slow_frames")
val EnableHapticFeedbackKey = booleanPreferencesKey("enableHapticFeedback")
val UseSystemFontKey = booleanPreferencesKey("useSystemFont")
val FontPreferenceKey = stringPreferencesKey("fontPreference")
val CustomFontUriKey = stringPreferencesKey("customFontUri")
val CustomFontNameKey = stringPreferencesKey("customFontName")
val DefaultOpenTabKey = stringPreferencesKey("defaultOpenTab")
val SliderStyleKey = stringPreferencesKey("sliderStyle")
val SwipeToSongKey = booleanPreferencesKey("SwipeToSong")
val PlayerDesignStyleKey = stringPreferencesKey("playerDesignStyle")
val PlayerDesignStyleOverridesKey = stringPreferencesKey("playerDesignStyleOverrides")
val PerSongAlbumArtOverridesKey = stringPreferencesKey("perSongAlbumArtOverrides")
val PerSongTagsKey = stringPreferencesKey("perSongTags")
val NeverRecommendSongIdsKey = stringPreferencesKey("neverRecommendSongIds")
val ShowPlayerVolumeBarKey = booleanPreferencesKey("showPlayerVolumeBar")
val HidePlayerThumbnailKey = booleanPreferencesKey("hidePlayerThumbnail")
val LunarTuneCanvasKey = booleanPreferencesKey("archiveTuneCanvas")
val ThumbnailCornerRadiusKey = floatPreferencesKey("thumbnailCornerRadius")
val CropThumbnailToSquareKey = booleanPreferencesKey("cropThumbnailToSquare")

val AodModeEnabledKey = booleanPreferencesKey("aodModeEnabled")
val AodThumbnailShapeKey = stringPreferencesKey("aodThumbnailShape")
val AodThumbnailSizeKey = floatPreferencesKey("aodThumbnailSize")
val AodThumbnailShapeRotationKey = intPreferencesKey("aodThumbnailShapeRotation")
val AodShowThumbnailKey = booleanPreferencesKey("aodShowThumbnail")
val AodShowArtistKey = booleanPreferencesKey("aodShowArtist")
val AodShowAlbumKey = booleanPreferencesKey("aodShowAlbum")
val AodShowProgressKey = booleanPreferencesKey("aodShowProgress")
val AodShowTimeLabelsKey = booleanPreferencesKey("aodShowTimeLabels")
val AodShowControlsKey = booleanPreferencesKey("aodShowControls")
val AodShowExitButtonKey = booleanPreferencesKey("aodShowExitButton")
val AodArtworkGlowKey = booleanPreferencesKey("aodArtworkGlow")
val AodBackgroundStyleKey = stringPreferencesKey("aodBackgroundStyle")
val AodAccentStyleKey = stringPreferencesKey("aodAccentStyle")
val AodContentPositionKey = stringPreferencesKey("aodContentPosition")
val AodTextAlignmentKey = stringPreferencesKey("aodTextAlignment")
val AodControlStyleKey = stringPreferencesKey("aodControlStyle")
val AodControlSizeKey = floatPreferencesKey("aodControlSize")
val AodHorizontalPaddingKey = floatPreferencesKey("aodHorizontalPadding")
val AodVerticalSpacingKey = floatPreferencesKey("aodVerticalSpacing")
val AodTitleMaxLinesKey = intPreferencesKey("aodTitleMaxLines")
val AodAmbientIntensityKey = floatPreferencesKey("aodAmbientIntensity")
val AodTouchLockEnabledKey = booleanPreferencesKey("aodTouchLockEnabled")
val AodUnlockMethodKey = stringPreferencesKey("aodUnlockMethod")
val AodShowClockKey = booleanPreferencesKey("aodShowClock")
val AodClockStyleKey = stringPreferencesKey("aodClockStyle")
val AodShowBatteryKey = booleanPreferencesKey("aodShowBattery")
val AodPixelShiftEnabledKey = booleanPreferencesKey("aodPixelShiftEnabled")
val AodShowLyricTickerKey = booleanPreferencesKey("aodShowLyricTicker")
val AodAutoDimmingKey = booleanPreferencesKey("aodAutoDimming")
val AodAutoDimTimeoutKey = intPreferencesKey("aodAutoDimTimeout")
val AodGesturesEnabledKey = booleanPreferencesKey("aodGesturesEnabled")

val AodShakeToUnlockKey = booleanPreferencesKey("aodShakeToUnlock")
val AodAutoLockEnabledKey = booleanPreferencesKey("aodAutoLockEnabled")
val AodAutoLockTimeoutKey = intPreferencesKey("aodAutoLockTimeout")
val AodMarqueeTitlesKey = booleanPreferencesKey("aodMarqueeTitles")
val AodMinimalLockedStateKey = booleanPreferencesKey("aodMinimalLockedState")
val AodBrightnessKey = floatPreferencesKey("aodBrightness")
val AodProximityBlackoutKey = booleanPreferencesKey("aodProximityBlackout")
val AodTrueAmbientModeKey = booleanPreferencesKey("aodTrueAmbientMode")
val AodAutoStartScreenOffKey = booleanPreferencesKey("aodAutoStartScreenOff")
val SeekExtraSeconds = booleanPreferencesKey("seekExtraSeconds")
val DisableBlurKey = booleanPreferencesKey("disableBlur")
val BlurRadiusKey = floatPreferencesKey("blurRadius")

// Backdrop blur for detail pages
val BackdropEnabledKey = booleanPreferencesKey("backdropEnabled")
val BackdropBlurAmountKey = intPreferencesKey("backdropBlurAmount")
val MiniPlayerLastAnchorKey = intPreferencesKey("miniPlayerLastAnchor")
val MiniPlayerBackgroundStyleKey = stringPreferencesKey("miniPlayerBackgroundStyle")

enum class AodThumbnailShape {
    ROUNDED,
    SQUARE,
    CIRCLE,
    PILL,
    ARCH,
    SLANTED,
    DIAMOND,
    PENTAGON,
    TRIANGLE,
    HEART,
    FLOWER,
    CLOVER_4,
    COOKIE_6,
    COOKIE_9,
    SUNNY,
    SOFT_BURST,
    GHOSTISH,
    PIXEL_CIRCLE,
}

enum class AodBackgroundStyle {
    PURE_BLACK,
    SOFT_RADIAL,
    TONAL_EDGE,
    AMBIENT_GLOW,
    ADAPTIVE_ART,
    FROSTED_WALLPAPER,
    ADAPTIVE_FROSTED,
}

enum class AodAccentStyle {
    MONOCHROME,
    THEME,
}

enum class AodContentPosition {
    TOP,
    CENTER,
    BOTTOM,
}

enum class AodTextAlignment {
    START,
    CENTER,
    END,
}

enum class AodControlStyle {
    FILLED,
    TONAL,
    MINIMAL,
}

enum class AodUnlockMethod {
    SLIDE,
    HOLD,
}

enum class AodClockStyle {
    BOLD_DIGITAL,
    MINIMAL,
    ELEGANT_THIN,
    PIXEL_STACKED,
}

enum class SliderStyle {
    Standard,
    Wavy,
    Thick,
    Circular,
    Simple,
}

const val SYSTEM_DEFAULT = "SYSTEM_DEFAULT"

enum class AppFontPreference {
    DEFAULT,
    SYSTEM,
    CUSTOM,
}

enum class PlaylistSuggestionSource {
    PLAYLIST_TITLE,
    PLAYLIST_CONTENT,
    BOTH,
}

val AppLanguageKey = stringPreferencesKey("appLanguage")
val UseSystemLanguageKey = booleanPreferencesKey("useSystemLanguage")
val ContentLanguageKey = stringPreferencesKey("contentLanguage")
val ContentCountryKey = stringPreferencesKey("contentCountry")
val PlaylistSuggestionSourceKey = stringPreferencesKey("playlistSuggestionSource")
val EnableKugouKey = booleanPreferencesKey("enableKugou")
val EnableLrcLibKey = booleanPreferencesKey("enableLrclib")
val EnableLrcRedKey = booleanPreferencesKey("enableLrcRed")
val EnableBetterLyricsKey = booleanPreferencesKey("enableBetterLyrics")
val EnableBetterLyricsPortatoKey = booleanPreferencesKey("enableBetterLyricsPortato")

/** Optional key for uncached BetterLyrics queries. Empty = cached results only. */
val BetterLyricsApiKeyKey = stringPreferencesKey("betterLyricsApiKey")
val EnableYouLyPlusLyricsKey = booleanPreferencesKey("enableYouLyPlusLyrics")
val EnableSimpMusicLyricsKey = booleanPreferencesKey("enableSimpMusicLyrics")
val EnableMegalobizLyricsKey = booleanPreferencesKey("enableMegalobizLyrics")
val EnableMusixmatchLyricsKey = booleanPreferencesKey("enableMusixmatchLyrics")
val EnableUnisonLyricsKey = booleanPreferencesKey("enableUnisonLyrics")
val HideExplicitKey = booleanPreferencesKey("hideExplicit")
val HideVideoKey = booleanPreferencesKey("hideVideo")
val AiContentFilterEnabledKey = booleanPreferencesKey("aiContentFilterEnabled")
val AiContentFilterIncludeModerateKey = booleanPreferencesKey("aiContentFilterIncludeModerate")
val AiContentFilterLastUpdatedKey = longPreferencesKey("aiContentFilterLastUpdated")
val ProxyEnabledKey = booleanPreferencesKey("proxyEnabled")
val ProxyHostKey = stringPreferencesKey("proxyHost")
val ProxyPortKey = intPreferencesKey("proxyPort")
val ProxyUsernameKey = stringPreferencesKey("proxyUsername")
val ProxyPasswordKey = stringPreferencesKey("proxyPassword")
val ProxyTypeKey = stringPreferencesKey("proxyType")
val EnableDnsOverHttpsKey = booleanPreferencesKey("enableDnsOverHttps")
val DnsOverHttpsProviderKey = stringPreferencesKey("dnsOverHttpsProvider")
val StreamBypassProxyKey = booleanPreferencesKey("streamBypassProxy")
val IpRotationEnabledKey = booleanPreferencesKey("ipRotationEnabled")
val IpVersionKey = stringPreferencesKey("ipVersion")

enum class IpVersion {
    AUTO,
    IPV4,
    IPV6,
}

val YtmSyncKey = booleanPreferencesKey("ytmSync")
val ForceSyncOnAccountSwitchKey = booleanPreferencesKey("forceSyncOnAccountSwitch")
val SelectedYtmPlaylistsKey = stringPreferencesKey("ytm_selected_playlists")
val ImportSourcePriorityKey = booleanPreferencesKey("import_local_first")
val LocalSongsMinDurationSecondsKey = intPreferencesKey("local_songs_min_duration_seconds")
val LocalSongsIncludedFoldersKey = stringSetPreferencesKey("local_songs_included_folders")
val LocalSongsExcludedFoldersKey = stringSetPreferencesKey("local_songs_excluded_folders")
val LocalSongsSortTypeKey = stringPreferencesKey("local_songs_sort_type")
val LocalSongsSortDescendingKey = booleanPreferencesKey("local_songs_sort_descending")

val TogetherDisplayNameKey = stringPreferencesKey("together_display_name")
val TogetherClientIdKey = stringPreferencesKey("together_client_id")
val TogetherDefaultPortKey = intPreferencesKey("together_default_port")
val TogetherAllowGuestsToAddTracksKey = booleanPreferencesKey("together_allow_guests_add_tracks")
val TogetherAllowGuestsToControlPlaybackKey = booleanPreferencesKey("together_allow_guests_control_playback")
val TogetherRequireHostApprovalToJoinKey = booleanPreferencesKey("together_require_host_approval_to_join")
val TogetherLastJoinLinkKey = stringPreferencesKey("together_last_join_link")
val TogetherWelcomeShownKey = booleanPreferencesKey("together_welcome_shown")

// ListenBrainz scrobbling
val ListenBrainzEnabledKey = booleanPreferencesKey("listenbrainz_enabled")
val ListenBrainzTokenKey = stringPreferencesKey("listenbrainz_token")

val AiProviderKey = stringPreferencesKey("ai_provider")
val AiCustomEndpointKey = stringPreferencesKey("ai_custom_endpoint")
val AiApiKeyKey = stringPreferencesKey("ai_api_key")
val AiApiValidationStatusKey = stringPreferencesKey("ai_api_validation_status")
val AiSelectedModelKey = stringPreferencesKey("ai_selected_model")
val AiCustomModelKey = stringPreferencesKey("ai_custom_model")

enum class AiProvider {
    CHATGPT,
    GEMINI,
    CUSTOM,
    NONE,
}

enum class AiApiValidationStatus {
    UNKNOWN,
    SUCCESS,
    FAILED,
}

// Last.fm scrobbling
val LastFMSessionKey = stringPreferencesKey("lastfmSession")
val LastFMUsernameKey = stringPreferencesKey("lastfmUsername")
val LastFMProviderKey = stringPreferencesKey("lastfmProvider")
val LastFMCustomEndpointKey = stringPreferencesKey("lastfmCustomEndpoint")
val LastFMApiKeyOverrideKey = stringPreferencesKey("lastfmApiKeyOverride")
val LastFMSecretOverrideKey = stringPreferencesKey("lastfmSecretOverride")
val EnableLastFMScrobblingKey = booleanPreferencesKey("lastfmScrobblingEnable")
val LastFMScrobbleBackupKey = booleanPreferencesKey("lastfmScrobbleBackup")
val LastFMUseNowPlaying = booleanPreferencesKey("lastfmUseNowPlaying")
val ScrobbleDelayPercentKey = floatPreferencesKey("scrobbleDelayPercent")
val ScrobbleMinSongDurationKey = intPreferencesKey("scrobbleMinSongDuration")
val ScrobbleDelaySecondsKey = intPreferencesKey("scrobbleDelaySeconds")

enum class LastFmProvider {
    LASTFM,
    LIBREFM,
    CUSTOM,
}

val AudioQualityKey = stringPreferencesKey("audioQuality")

val NetworkMeteredKey = booleanPreferencesKey("networkMetered")
val LowDataModeKey = NetworkMeteredKey
val PreloadNextSongKey = booleanPreferencesKey("preloadNextSong")

/**
 * Opt-in from Developer options. Warms the stream for the item the user is about to
 * play, reuses the signature timestamp, and keeps a little more audio buffered before
 * the first frame - the last part deliberately slows the very start in exchange for
 * far fewer 2000 (IO_UNSPECIFIED) failures. Read once when the player service is
 * created, so toggling it takes effect on the next app start.
 */
val FastPlaybackStartKey = booleanPreferencesKey("fastPlaybackStart")

/**
 * Playback speed and pitch multiplier last set in the Tempo and pitch dialog.
 * Saved on every change and applied when the player service starts, so the
 * values survive app restarts.
 */
val PlaybackSpeedKey = floatPreferencesKey("playbackSpeed")
val PlaybackPitchKey = floatPreferencesKey("playbackPitch")
val PreloadQueueSongsCountKey = intPreferencesKey("preload_queue_songs_count")

enum class AudioQuality {
    AUTO,
    HIGH,
    HIGHEST,
    LOW,
}

val PlayerStreamClientKey = stringPreferencesKey("playerStreamClient")
val StreamSourcesOrderKey = stringPreferencesKey("streamSourcesOrder")
val StreamSourcesEnabledKey = stringSetPreferencesKey("streamSourcesEnabled")


enum class PlayerStreamClient {
    VISION_OS,
    ANDROID_VR,
    WEB_REMIX,
    TVHTML5,
    WEB_CREATOR,
    HI_RES_LOSSLESS,
    IOS,
    ANDROID_MUSIC,
}

val DefaultStreamSources =
    listOf(
        PlayerStreamClient.WEB_REMIX,
        PlayerStreamClient.ANDROID_VR,
        PlayerStreamClient.TVHTML5,
        PlayerStreamClient.WEB_CREATOR,
        PlayerStreamClient.VISION_OS,
    )

fun PlayerStreamClient.isSelectableStreamSource(): Boolean = this in DefaultStreamSources

fun deserializeStreamSourcesOrder(orderStr: String?): List<PlayerStreamClient> {
    val parsed =
        orderStr
            .orEmpty()
            .split(",")
            .mapNotNull { name ->
                PlayerStreamClient.entries.find { it.name == name.trim() }?.takeIf { it.isSelectableStreamSource() }
            }.distinct()
    return parsed + DefaultStreamSources.filterNot { it in parsed }
}

val PersistentQueueKey = booleanPreferencesKey("persistentQueue")
val PermanentShuffleKey = booleanPreferencesKey("permanentShuffle")
val SkipSilenceKey = booleanPreferencesKey("skipSilence")
val AudioNormalizationKey = booleanPreferencesKey("audioNormalization")
val AudioOffload = booleanPreferencesKey("audioOffload")
val CrossfadeEnabledKey = booleanPreferencesKey("crossfadeEnabled")
val CrossfadeDurationKey = floatPreferencesKey("crossfadeDuration")
val CrossfadeGaplessKey = booleanPreferencesKey("crossfadeGapless")
val CrossfadeManualSkipKey = booleanPreferencesKey("crossfadeManualSkip")
val CrossfadeCurveKey = stringPreferencesKey("crossfadeCurve")

/**
 * Whether the audio eases in when a song starts and eases out when the player stops,
 * instead of switching on and off in one step.
 */
val SmoothFadeEnabledKey = booleanPreferencesKey("smoothFadeEnabled")

/**
 * The room the music plays in.
 *
 * The presets are the rooms to start from; the numbers behind them are what the
 * sliders move.
 */
val ReverbEnabledKey = booleanPreferencesKey("reverbEnabled")
val ReverbPresetKey = stringPreferencesKey("reverbPreset")
val ReverbMixKey = floatPreferencesKey("reverbMix")
val ReverbRoomSizeKey = floatPreferencesKey("reverbRoomSize")
val ReverbDampingKey = floatPreferencesKey("reverbDamping")
val ReverbWetKey = floatPreferencesKey("reverbWet")
val ReverbDryKey = floatPreferencesKey("reverbDry")
val ReverbWidthKey = floatPreferencesKey("reverbWidth")
val ReverbPreDelayKey = floatPreferencesKey("reverbPreDelayMs")
val ReverbLowCutKey = floatPreferencesKey("reverbLowCutHz")

/**
 * A reverb slider and the range it lives in.
 *
 * The sliders were whole numbers before they became the floats they are
 * today: mix, room size, damping, wet, dry and width were percentages, the
 * pre-delay was in milliseconds and the low cut in hertz.
 */
class ReverbField(
    val key: Preferences.Key<Float>,
    val min: Float,
    val max: Float,
    val wasPercent: Boolean,
) {
    /** The name the value is stored under. */
    val name: String get() = key.name

    /** The number the slider holds today, read from the whole number of before. */
    fun fromLegacy(stored: Int): Float =
        (if (wasPercent) stored / 100f else stored.toFloat()).coerceIn(min, max)
}

/** Every reverb slider that is stored as a float. */
val REVERB_FIELDS =
    listOf(
        ReverbField(ReverbMixKey, 0f, 1f, wasPercent = true),
        ReverbField(ReverbRoomSizeKey, 0f, 1f, wasPercent = true),
        ReverbField(ReverbDampingKey, 0f, 1f, wasPercent = true),
        ReverbField(ReverbWetKey, 0f, 1f, wasPercent = true),
        ReverbField(ReverbDryKey, 0f, 1f, wasPercent = true),
        ReverbField(ReverbWidthKey, 0f, 1f, wasPercent = true),
        ReverbField(ReverbPreDelayKey, 0f, 120f, wasPercent = false),
        ReverbField(ReverbLowCutKey, 20f, 1000f, wasPercent = false),
    )

/**
 * Sound stage / stereo wideness. Spreads the stereo image wider so the music
 * does not sit pinned between the ears.
 */
val SoundStageEnabledKey = booleanPreferencesKey("soundStageEnabled")
val SoundStageWidthKey = floatPreferencesKey("soundStageWidth")

/**
 * Crossfeed for headphone listening. Blends a little of each channel into the
 * other so the sound feels like it is coming from speakers in front of you
 * instead of from inside your head.
 */
val CrossfeedEnabledKey = booleanPreferencesKey("crossfeedEnabled")
val CrossfeedStrengthKey = floatPreferencesKey("crossfeedStrength")

/**
 * Virtual room effect. Places the music in a simulated space — a room, a hall,
 * a club — inspired by JamesDSP / RootlessJamesDSP virtualizer presets.
 */
val VirtualRoomEnabledKey = booleanPreferencesKey("virtualRoomEnabled")
val VirtualRoomPresetKey = stringPreferencesKey("virtualRoomPreset")
val VirtualRoomSizeKey = floatPreferencesKey("virtualRoomSize")
val VirtualRoomDampingKey = floatPreferencesKey("virtualRoomDamping")
val VirtualRoomMixKey = floatPreferencesKey("virtualRoomMix")

/**
 * Shape of the volume ramp used while crossfading between two tracks.
 * [fadeOut] drives the outgoing track and [fadeIn] drives the incoming track,
 * both as a function of normalized progress t in [0, 1].
 */
enum class CrossfadeCurve {
    EQUAL_POWER,
    EASE_OUT_QUAD,
    EASE_OUT_CUBIC,
    SMOOTHSTEP;

    fun fadeOut(t: Float): Float =
        when (this) {
            EQUAL_POWER -> cos((t * Math.PI / 2.0)).toFloat()
            EASE_OUT_QUAD -> (1f - t) * (1f - t)
            EASE_OUT_CUBIC -> 1f - t * t * t
            SMOOTHSTEP -> 1f - (3f * t * t - 2f * t * t * t)
        }

    fun fadeIn(t: Float): Float =
        when (this) {
            SMOOTHSTEP -> 3f * t * t - 2f * t * t * t
            else -> sin((t * Math.PI / 2.0)).toFloat()
        }
}
val AutoLoadMoreKey = booleanPreferencesKey("autoLoadMore")
val AutoDownloadOnLikeKey = booleanPreferencesKey("autoDownloadOnLike")
val AutoSkipNextOnErrorKey = booleanPreferencesKey("autoSkipNextOnError")
val PauseOnDeviceMuteKey = booleanPreferencesKey("pauseOnDeviceMute")
val DeviceMutePlaybackRecoveryVolumeKey = intPreferencesKey("deviceMutePlaybackRecoveryVolume")
val AutoStartOnBluetoothKey = booleanPreferencesKey("autoStartOnBluetooth")
val StopMusicOnTaskClearKey = booleanPreferencesKey("stopMusicOnTaskClear")
val WakelockKey = booleanPreferencesKey("wakelock")
val ArtistSeparatorsKey = stringPreferencesKey("artistSeparators")
val ExternalDownloaderEnabledKey = booleanPreferencesKey("externalDownloaderEnabled")
val ExternalDownloaderPackageKey = stringPreferencesKey("externalDownloaderPackage")
val PlaylistTagsFilterKey = stringPreferencesKey("playlistTagsFilter")
val LibraryChipOrderKey = stringPreferencesKey("libraryChipOrder")
val PlaylistTagOrderKey = stringPreferencesKey("playlistTagOrder")
val ShowHomeCategoryChipsKey = booleanPreferencesKey("showHomeCategoryChips")
val SharedScreenHeaderImageUriKey = stringPreferencesKey("sharedScreenHeaderImageUri")
val HomeHeaderImageUriKey = stringPreferencesKey("homeHeaderImageUri")
val SettingsHeaderImageUriKey = stringPreferencesKey("settingsHeaderImageUri")
val HeaderImageDimKey = floatPreferencesKey("headerImageDim")
val ShowTagsInLibraryKey = booleanPreferencesKey("showTagsInLibrary")
val ShowLibraryCardLikedKey = booleanPreferencesKey("showLibraryCardLiked")
val ShowLibraryCardOfflineKey = booleanPreferencesKey("showLibraryCardOffline")
val ShowLibraryCardCachedKey = booleanPreferencesKey("showLibraryCardCached")
val ShowLibraryCardLocalKey = booleanPreferencesKey("showLibraryCardLocal")
val ShowLibraryCardMyTopKey = booleanPreferencesKey("showLibraryCardMyTop")
val ShowLibraryCardWatermarksKey = booleanPreferencesKey("showLibraryCardWatermarks")

val EqualizerEnabledKey = booleanPreferencesKey("equalizerEnabled")
val EqualizerControlModeKey = stringPreferencesKey("equalizerControlMode")
val EqualizerBandLevelsMbKey = stringPreferencesKey("equalizerBandLevelsMb")
val EqualizerAutoHeadroomEnabledKey = booleanPreferencesKey("equalizerAutoHeadroomEnabled")
val EqualizerOutputGainEnabledKey = booleanPreferencesKey("equalizerOutputGainEnabled")
val EqualizerOutputGainMbKey = intPreferencesKey("equalizerOutputGainMb")
val EqualizerBassBoostEnabledKey = booleanPreferencesKey("equalizerBassBoostEnabled")
val EqualizerBassBoostStrengthKey = intPreferencesKey("equalizerBassBoostStrength")
val EqualizerVirtualizerEnabledKey = booleanPreferencesKey("equalizerVirtualizerEnabled")
val EqualizerVirtualizerStrengthKey = intPreferencesKey("equalizerVirtualizerStrength")
val EqualizerSelectedProfileIdKey = stringPreferencesKey("equalizerSelectedProfileId")
val EqualizerCustomProfilesJsonKey = stringPreferencesKey("equalizerCustomProfilesJson")

val MaxImageCacheSizeKey = intPreferencesKey("maxImageCacheSize")
val SmartTrimmerKey = booleanPreferencesKey("smartTrimmer")
val MaxSongCacheSizeKey = intPreferencesKey("maxSongCacheSize")
val MaxCanvasCacheSizeKey = intPreferencesKey("maxCanvasCacheSize")
val MaxBannerStorageSizeKey = intPreferencesKey("maxBannerStorageSize")
val StorageFolderIdKey = stringPreferencesKey("storageFolderId")
val StorageFolderTreeUriKey = stringPreferencesKey("storageFolderTreeUri")
val StorageFolderPathKey = stringPreferencesKey("storageFolderPath")
val StorageFolderDisplayNameKey = stringPreferencesKey("storageFolderDisplayName")

val PauseListenHistoryKey = booleanPreferencesKey("pauseListenHistory")
val PauseSearchHistoryKey = booleanPreferencesKey("pauseSearchHistory")
val DisableScreenshotKey = booleanPreferencesKey("disableScreenshot")

val DiscordTokenKey = stringPreferencesKey("discordToken")
val DiscordRefreshTokenKey = stringPreferencesKey("discordRefreshToken")
val DiscordTokenExpiresAtKey = longPreferencesKey("discordTokenExpiresAt")
val DiscordApplicationIdKey = stringPreferencesKey("discordApplicationId")
val DiscordUsernameKey = stringPreferencesKey("discordUsername")
val DiscordNameKey = stringPreferencesKey("discordName")
val DiscordAvatarUrlKey = stringPreferencesKey("discordAvatarUrl")
val EnableDiscordRPCKey = booleanPreferencesKey("discordRPCEnable")

// Discord activity customization keys
val DiscordActivityNameKey = stringPreferencesKey("discordActivityName")
val DiscordActivityDetailsKey = stringPreferencesKey("discordActivityDetails")
val DiscordActivityStateKey = stringPreferencesKey("discordActivityState")

// Custom button labels and urls for Discord activity buttons
val DiscordActivityButton1LabelKey = stringPreferencesKey("discordActivityButton1Label")
val DiscordActivityButton1UrlSourceKey = stringPreferencesKey("discordActivityButton1UrlSource")
val DiscordActivityButton1CustomUrlKey = stringPreferencesKey("discordActivityButton1CustomUrl")
val DiscordActivityButton2LabelKey = stringPreferencesKey("discordActivityButton2Label")
val DiscordActivityButton2UrlSourceKey = stringPreferencesKey("discordActivityButton2UrlSource")
val DiscordActivityButton2CustomUrlKey = stringPreferencesKey("discordActivityButton2CustomUrl")
val DiscordActivityButton1EnabledKey = booleanPreferencesKey("discordActivityButton1Enabled")
val DiscordActivityButton2EnabledKey = booleanPreferencesKey("discordActivityButton2Enabled")
val DiscordShowWhenPausedKey = booleanPreferencesKey("discordShowWhenPaused")

// Activity type for Discord presence (PLAYING, STREAMING, LISTENING, WATCHING, COMPETING)
val DiscordActivityTypeKey = stringPreferencesKey("discordActivityType")
val DiscordPresenceStatusKey = stringPreferencesKey("discordPresenceStatus") // "ONLINE", "IDLE", "DND", "INVISIBLE"

// Discord image selection keys
// Values for type keys: "thumbnail", "artist", "appicon", "custom"
val DiscordLargeImageTypeKey = stringPreferencesKey("discordLargeImageType")
val DiscordLargeTextSourceKey = stringPreferencesKey("discordLargeTextSource")
val DiscordLargeTextCustomKey = stringPreferencesKey("discordLargeTextCustom")
val DiscordLargeImageCustomUrlKey = stringPreferencesKey("discordLargeImageCustomUrl")
val DiscordSmallImageTypeKey = stringPreferencesKey("discordSmallImageType")
val DiscordSmallImageCustomUrlKey = stringPreferencesKey("discordSmallImageCustomUrl")

// Activity platform (discord client platform) selection
val DiscordActivityPlatformKey = stringPreferencesKey("discordActivityPlatform")

val TranslatorContextsKey = stringPreferencesKey("translatorContexts")
val TranslatorTargetLangKey = stringPreferencesKey("translatorTargetLang")
val EnableTranslatorKey = booleanPreferencesKey("enableTranslator")

val ChipSortTypeKey = stringPreferencesKey("chipSortType")
val SongSortTypeKey = stringPreferencesKey("songSortType")
val SongSortDescendingKey = booleanPreferencesKey("songSortDescending")
val AutoPlaylistSongSortTypeKey = stringPreferencesKey("autoPlaylistSongSortType")
val AutoPlaylistSongSortDescendingKey = booleanPreferencesKey("autoPlaylistSongSortDescending")
val ArtistSortTypeKey = stringPreferencesKey("artistSortType")
val ArtistSortDescendingKey = booleanPreferencesKey("artistSortDescending")
val AlbumSortTypeKey = stringPreferencesKey("albumSortType")
val AlbumSortDescendingKey = booleanPreferencesKey("albumSortDescending")
val PlaylistSortTypeKey = stringPreferencesKey("playlistSortType")
val PlaylistSortDescendingKey = booleanPreferencesKey("playlistSortDescending")
val ArtistSongSortTypeKey = stringPreferencesKey("artistSongSortType")
val ArtistSongSortDescendingKey = booleanPreferencesKey("artistSongSortDescending")

val SongFilterKey = stringPreferencesKey("songFilter")
val ArtistFilterKey = stringPreferencesKey("artistFilter")
val AlbumFilterKey = stringPreferencesKey("albumFilter")

val LastFullSyncAtKey = longPreferencesKey("last_full_sync_at")


val PlaylistEditLockKey = booleanPreferencesKey("playlistEditLock")
val QuickPicksKey = stringPreferencesKey("discover")

val SpeedDialSongIdsKey = stringPreferencesKey("speedDialSongIds")
val LyricsProviderOrderKey = stringPreferencesKey("lyricsProviderOrder")
val QueueEditLockKey = booleanPreferencesKey("queueEditLock")

enum class LibraryViewType {
    LIST,
    GRID,
    ;

    fun toggle() =
        when (this) {
            LIST -> GRID
            GRID -> LIST
        }
}

enum class QuickPicksDisplayMode {
    CARD,
    LIST,
    APPLE_MUSIC,
}

val QuickPicksDisplayModeKey = stringPreferencesKey("quickPicksDisplayMode")

enum class SongFilter {
    LIBRARY,
    LIKED,
    DOWNLOADED,
}

enum class ArtistFilter {
    LIBRARY,
    LIKED,
}

enum class AlbumFilter {
    LIBRARY,
    LIKED,
    DOWNLOADED,
    DOWNLOADED_FULL,
}

enum class SongSortType {
    CREATE_DATE,
    NAME,
    ARTIST,
    PLAY_TIME,
}

enum class PlaylistSongSortType {
    CUSTOM,
    CREATE_DATE,
    NAME,
    ARTIST,
    PLAY_TIME,
}

enum class AutoPlaylistSongSortType {
    CREATE_DATE,
    NAME,
    ARTIST,
    PLAY_TIME,
}

enum class ArtistSortType {
    CREATE_DATE,
    NAME,
    SONG_COUNT,
    PLAY_TIME,
}

enum class ArtistSongSortType {
    CREATE_DATE,
    NAME,
    PLAY_TIME,
}

enum class AlbumSortType {
    CREATE_DATE,
    NAME,
    ARTIST,
    YEAR,
    SONG_COUNT,
    LENGTH,
    PLAY_TIME,
}

enum class PlaylistSortType {
    CREATE_DATE,
    NAME,
    SONG_COUNT,
    LAST_UPDATED,
    CUSTOM,
}

enum class MixSortType {
    CREATE_DATE,
    NAME,
    LAST_UPDATED,
}


enum class MyTopFilter {
    ALL_TIME,
    DAY,
    WEEK,
    MONTH,
    YEAR,
    ;

    fun toTimeMillis(): Long =
        when (this) {
            DAY -> {
                LocalDateTime
                    .now()
                    .minusDays(1)
                    .toInstant(ZoneOffset.UTC)
                    .toEpochMilli()
            }

            WEEK -> {
                LocalDateTime
                    .now()
                    .minusWeeks(1)
                    .toInstant(ZoneOffset.UTC)
                    .toEpochMilli()
            }

            MONTH -> {
                LocalDateTime
                    .now()
                    .minusMonths(1)
                    .toInstant(ZoneOffset.UTC)
                    .toEpochMilli()
            }

            YEAR -> {
                LocalDateTime
                    .now()
                    .minusMonths(12)
                    .toInstant(ZoneOffset.UTC)
                    .toEpochMilli()
            }

            ALL_TIME -> {
                0
            }
        }
}

enum class QuickPicks {
    QUICK_PICKS,
    LAST_LISTEN,
    DONT_SHOW,
}

enum class PreferredLyricsProvider {
    BETTER_LYRICS,
    BETTER_LYRICS_PORTATO,
    YOULY_PLUS,
    LRCLIB,
    LRC_RED,
    KUGOU,
    MEGALOBIZ,
    MUSIXMATCH,
    SIMPMUSIC,
    UNISON,
}

val DefaultLyricsProviderOrder =
    listOf(
        PreferredLyricsProvider.BETTER_LYRICS,
        PreferredLyricsProvider.BETTER_LYRICS_PORTATO,
        PreferredLyricsProvider.YOULY_PLUS,
        PreferredLyricsProvider.LRCLIB,
        PreferredLyricsProvider.LRC_RED,
        PreferredLyricsProvider.KUGOU,
        PreferredLyricsProvider.MEGALOBIZ,
        PreferredLyricsProvider.MUSIXMATCH,
        PreferredLyricsProvider.SIMPMUSIC,
        PreferredLyricsProvider.UNISON,
    )

fun deserializeLyricsProviderOrder(orderStr: String?): List<PreferredLyricsProvider> {
    if (orderStr.isNullOrBlank()) return DefaultLyricsProviderOrder

    val parsed =
        orderStr
            .split(",")
            .mapNotNull { name ->
                PreferredLyricsProvider.entries.find { it.name == name.trim() }
            }.distinct()

    val normalized =
        when {
            parsed.take(3) ==
                listOf(
                    PreferredLyricsProvider.LRCLIB,
                    PreferredLyricsProvider.KUGOU,
                    PreferredLyricsProvider.BETTER_LYRICS,
                )
            -> listOf(PreferredLyricsProvider.BETTER_LYRICS) + parsed.filterNot { it == PreferredLyricsProvider.BETTER_LYRICS }

            else -> parsed
        }

    val missing = DefaultLyricsProviderOrder.filterNot { it in normalized }
    return normalized + missing
}

enum class PlayerButtonsStyle {
    DEFAULT,
    SECONDARY,
}

enum class PlayerDesignStyle {
    V2,
    V4,
    V5,
    V6,
    V7,
    V8,
    V9,
    V10,
    ;

    /**
     * Styles that draw their own chrome edge to edge and expect the status bar
     * out of the way: Immersive (V7) and the full-bleed artwork style (V10).
     * Immersive Extended (V8) keeps the normal status bar - it lays out against
     * the system bars rather than painting through them.
     */
    val hidesStatusBar: Boolean
        get() = this == V7 || this == V10
}

enum class PlayerBackgroundStyle {
    DEFAULT,
    GRADIENT,
    CUSTOM,
    BLUR,
    COLORING,
    BLUR_GRADIENT,
    GLOW,
    GLOW_ANIMATED,
}

enum class LyricsBackgroundStyle {
    DEFAULT,
    COLORING,
    CUSTOM,
    MOVING_BLUR;

    fun resolveFor(playerBackgroundStyle: PlayerBackgroundStyle): LyricsBackgroundStyle =
        when {
            playerBackgroundStyle == PlayerBackgroundStyle.CUSTOM -> CUSTOM
            this == CUSTOM -> DEFAULT
            else -> this
        }
}

enum class MiniPlayerBackgroundStyle {
    THEME,
    GRADIENT,
    GLOW,
    FROSTED,
}

// Keys for customized background
val PlayerCustomImageUriKey = stringPreferencesKey("playerCustomImageUri")
val PlayerCustomBlurKey = floatPreferencesKey("playerCustomBlur")
val PlayerCustomContrastKey = floatPreferencesKey("playerCustomContrast")
val PlayerCustomBrightnessKey = floatPreferencesKey("playerCustomBrightness")

val LyricsAnimationStyleKey = stringPreferencesKey("lyricsAnimationStyle")

enum class LyricsAnimationStyle {
    NONE,
    FADE,
    GLOW,
    SLIDE,
    KARAOKE,
    APPLE,
}

val LyricsTextSizeKey = floatPreferencesKey("lyricsTextSize")
val LyricsLineSpacingKey = floatPreferencesKey("lyricsLineSpacing")
val LyricsLineBlurKey = booleanPreferencesKey("lyricsLineBlur")
val LyricsLowEndModeKey = booleanPreferencesKey("lyricsLowEndMode")
val ShowLyricsPlayerControlsKey = booleanPreferencesKey("showLyricsPlayerControls")
val LyricsAutoHidePlayerControlsKey = booleanPreferencesKey("lyricsAutoHidePlayerControls")

val TopSize = stringPreferencesKey("topSize")

const val HISTORY_DURATION_DEFAULT = 30
const val HISTORY_DURATION_MIN = 5
const val HISTORY_DURATION_MAX = 60
val HISTORY_DURATION_RANGE = HISTORY_DURATION_MIN.toFloat()..HISTORY_DURATION_MAX.toFloat()

/**
 * The length of the playback history in seconds.
 *
 * The length used to be a float under this very name, so a file that still
 * holds one is repaired by the migration in DataStore.kt before anything
 * reads it.
 */
val HistoryDuration = intPreferencesKey("historyDuration")

val PlayerButtonsStyleKey = stringPreferencesKey("player_buttons_style")
val PlayerBackgroundStyleKey = stringPreferencesKey("playerBackgroundStyle")
val LyricsBackgroundStyleKey = stringPreferencesKey("lyricsBackgroundStyle")
val ShowLyricsKey = booleanPreferencesKey("showLyrics")
val LyricsTextPositionKey = stringPreferencesKey("lyricsTextPosition")
val LyricsClickKey = booleanPreferencesKey("lyricsClick")
val LyricsScrollKey = booleanPreferencesKey("lyricsScrollKey")
val LyricsRomanizeJapaneseKey = booleanPreferencesKey("lyricsRomanizeJapanese")
val LyricsRomanizeKoreanKey = booleanPreferencesKey("lyricsRomanizeKorean")
val LyricsRomanizeChineseKey = booleanPreferencesKey("lyricsRomanizeChinese")
val LyricsRomanizeHindiKey = booleanPreferencesKey("lyricsRomanizeHindi")
val LyricsRomanizeOtherLanguagesKey = booleanPreferencesKey("lyricsRomanizeOtherLanguages")
val TranslateLyricsKey = booleanPreferencesKey("translateLyrics")
val LyricsModeKey = stringPreferencesKey("lyricsMode")

enum class LyricsMode {
    V2,
    ENHANCED,
}

val LyricsV2BounceFactorKey = floatPreferencesKey("lyricsV2BounceFactor")
val LyricsV2GlowFactorKey = floatPreferencesKey("lyricsV2GlowFactor")
val LyricsV2FillTransitionWidthKey = floatPreferencesKey("lyricsV2FillTransitionWidth")
val LyricsV2LrcBounceEnabledKey = booleanPreferencesKey("lyricsV2LrcBounceEnabled")

// Queue lyrics pre-load settings
val PreloadQueueLyricsEnabledKey = booleanPreferencesKey("preload_queue_lyrics_enabled")
val QueueLyricsPreloadCountKey = intPreferencesKey("queue_lyrics_preload_count")

val PlayerVolumeKey = floatPreferencesKey("playerVolume")
val RepeatModeKey = intPreferencesKey("repeatMode")

val SearchSourceKey = stringPreferencesKey("searchSource")
val SwipeThumbnailKey = booleanPreferencesKey("swipeThumbnail")
val SwipeSensitivityKey = floatPreferencesKey("swipeSensitivity")

enum class SearchSource {
    LOCAL,
    ONLINE,
    ;

    fun toggle() =
        when (this) {
            LOCAL -> ONLINE
            ONLINE -> LOCAL
        }
}

val VisitorDataKey = stringPreferencesKey("visitorData")
val DataSyncIdKey = stringPreferencesKey("dataSyncId")
val InnerTubeCookieKey = stringPreferencesKey("innerTubeCookie")
val PoTokenKey = stringPreferencesKey("poToken")
val AccountNameKey = stringPreferencesKey("accountName")
val AccountEmailKey = stringPreferencesKey("accountEmail")
val AccountChannelHandleKey = stringPreferencesKey("accountChannelHandle")
val AccountRowIdentityEnabledKey = booleanPreferencesKey("accountRowIdentityEnabled")
// Account card banner: "youtube" (channel banner, default), "custom" (picked image) or "none"
val AccountBannerSourceKey = stringPreferencesKey("accountBannerSource")
val AccountBannerUpdatedAtKey = longPreferencesKey("accountBannerUpdatedAt")
val AccountYouTubeBannerUrlKey = stringPreferencesKey("accountYouTubeBannerUrl")
val AccountYouTubeBannerHandleKey = stringPreferencesKey("accountYouTubeBannerHandle")
val SavedAccountsKey = stringPreferencesKey("savedAccounts")
val UseLoginForBrowse = booleanPreferencesKey("useLoginForBrowse")
val SpotifySpDcKey = stringPreferencesKey("spotify_sp_dc")
val SpotifySpKeyKey = stringPreferencesKey("spotify_sp_key")
val SpotifyAccessTokenKey = stringPreferencesKey("spotify_access_token")
val SpotifyAccessTokenExpiresAtKey = longPreferencesKey("spotify_access_token_expires_at")
val SpotifyAccountNameKey = stringPreferencesKey("spotify_account_name")
val SpotifyAccountAvatarUrlKey = stringPreferencesKey("spotify_account_avatar_url")
val ShowSpotifyPlaylistsKey = booleanPreferencesKey("show_spotify_playlists")
val ShowSoundCloudPlaylistsKey = booleanPreferencesKey("show_soundcloud_playlists")
val SpotifyLibraryPlaylistsCacheKey = stringPreferencesKey("spotify_library_playlists_cache")

val WebClientPoTokenEnabledKey = booleanPreferencesKey("webClientPoTokenEnabled")
val PoTokenGvsKey = stringPreferencesKey("poTokenGvs")
val PoTokenPlayerKey = stringPreferencesKey("poTokenPlayer")
val PoTokenSourceUrlKey = stringPreferencesKey("poTokenSourceUrl")

val LanguageCodeToName =
    mapOf(
        "en" to "English (US)",
        "en-GB" to "English (UK)",
        "en-NG" to "English (Nigeria)",
        "ja" to "日本語",
        "ko" to "한국어",
        "vi" to "Tiếng Việt",
        "zh" to "中文",
        "zh-CN" to "简体中文",
        "zh-TW" to "繁體中文",
        "fr" to "Français",
        "de" to "Deutsch",
        "es" to "Español",
        "pt" to "Português",
        "pt-BR" to "Português (Brasil)",
        "ru" to "Русский",
        "it" to "Italiano",
        "nl" to "Nederlands",
        "pl" to "Polski",
        "tr" to "Türkçe",
        "ar" to "العربية",
        "hi" to "हिन्दी",
        "th" to "ไทย",
        "id" to "Bahasa Indonesia",
        "ms" to "Bahasa Melayu",
        "uk" to "Українська",
        "cs" to "Čeština",
        "el" to "Ελληνικά",
        "he" to "עברית",
        "hu" to "Magyar",
        "ro" to "Română",
        "fi" to "Suomi",
        "da" to "Dansk",
        "no" to "Norsk",
        "sv" to "Svenska",
        "sk" to "Slovenčina",
        "bg" to "Български",
        "hr" to "Hrvatski",
        "sr" to "Срpsки",
        "lt" to "Lietuvių",
        "lv" to "Latviešu",
        "et" to "Eesti",
    )

val CountryCodeToName =
    mapOf(
        "JP" to "Japan",
        "KR" to "South Korea",
        "US" to "United States",
        "GB" to "United Kingdom",
        "CN" to "China",
        "TW" to "Taiwan",
        "HK" to "Hong Kong",
        "FR" to "France",
        "DE" to "Germany",
        "ES" to "Spain",
        "MX" to "Mexico",
        "BR" to "Brazil",
        "RU" to "Russia",
        "IT" to "Italy",
        "NL" to "Netherlands",
        "PL" to "Poland",
        "TR" to "Turkey",
        "AU" to "Australia",
        "CA" to "Canada",
        "IN" to "India",
        "ID" to "Indonesia",
        "TH" to "Thailand",
        "VN" to "Vietnam",
        "NG" to "Nigeria",
        "PH" to "Philippines",
        "MY" to "Malaysia",
        "SG" to "Singapore",
        "AR" to "Argentina",
        "CL" to "Chile",
        "CO" to "Colombia",
        "PE" to "Peru",
        "ZA" to "South Africa",
        "EG" to "Egypt",
        "SA" to "Saudi Arabia",
        "AE" to "United Arab Emirates",
    )

// App rating / star prompt preferences
val LaunchCountKey = intPreferencesKey("launch_count")
val OnboardingCompletedKey = booleanPreferencesKey("onboarding_completed")
val HasPressedStarKey = booleanPreferencesKey("has_pressed_star")
val RemindAfterKey = intPreferencesKey("remind_after")

// Update settings
val EnableUpdateNotificationKey = booleanPreferencesKey("enableUpdateNotification")
val UpdateChannelKey = stringPreferencesKey("updateChannel")
val LastUpdateCheckKey = longPreferencesKey("lastUpdateCheck")
val MoriCipherManualRefreshHistoryKey = stringSetPreferencesKey("moriCipherManualRefreshHistory")
val LastNotifiedVersionKey = stringPreferencesKey("lastNotifiedVersion")

val GitHubContributorsEtagKey = stringPreferencesKey("github_contributors_etag")
val GitHubContributorsJsonKey = stringPreferencesKey("github_contributors_json")
val GitHubContributorsLastCheckedAtKey = longPreferencesKey("github_contributors_last_checked_at")
val GitHubTranslationContributorsJsonKey = stringPreferencesKey("github_translation_contributors_json")
val GitHubTranslationContributorsLastCheckedAtKey = longPreferencesKey("github_translation_contributors_last_checked_at")

val GitHubReleasesEtagKey = stringPreferencesKey("github_releases_etag")
val GitHubReleasesJsonKey = stringPreferencesKey("github_releases_json")

val GitHubReleasesLastCheckedAtKey = longPreferencesKey("github_releases_last_checked_at")
val GitHubReleasesFingerprintKey = stringPreferencesKey("github_releases_fingerprint")

val CanaryReleasesEtagKey = stringPreferencesKey("daily_nightly_releases_etag")
val CanaryReleasesJsonKey = stringPreferencesKey("daily_nightly_releases_json")
val CanaryReleasesLastCheckedAtKey = longPreferencesKey("daily_nightly_releases_last_checked_at")
val CanaryReleasesFingerprintKey = stringPreferencesKey("daily_nightly_releases_fingerprint")

val TogetherOnlineEndpointCacheKey = stringPreferencesKey("together_online_endpoint_cache")
val TogetherOnlineEndpointLastCheckedAtKey = longPreferencesKey("together_online_endpoint_last_checked_at")

val RedownloadOnRestoreKey = booleanPreferencesKey("redownloadOnRestore")

enum class NavigationBarStyle {
    DEFAULT,
    FLOATING,
    FROSTED,
    CAPSULE,
}

val NavigationBarStyleKey = stringPreferencesKey("navigationBarStyle")
val NavBarHideOnScrollKey = booleanPreferencesKey("navBarHideOnScroll")

val HideNavigationBarLabelsKey = booleanPreferencesKey("hideNavigationBarLabels")

val NavigationBarWidthKey = floatPreferencesKey("navigationBarWidth")
const val NAVIGATION_BAR_WIDTH_DEFAULT = 0.8f

val NavigationBarHeightKey = floatPreferencesKey("navigationBarHeight")
const val NAVIGATION_BAR_HEIGHT_DEFAULT = 1.0f

val NavigationBarOpacityKey = floatPreferencesKey("navigationBarOpacity")
const val NAVIGATION_BAR_OPACITY_DEFAULT = 1.0f

val NavigationBarTransparencyKey = floatPreferencesKey("navigationBarTransparency")
const val NAVIGATION_BAR_TRANSPARENCY_DEFAULT = 0.0f

val NavigationBarLabelSpacingKey = floatPreferencesKey("navigationBarLabelSpacing")
const val NAVIGATION_BAR_LABEL_SPACING_DEFAULT = 4f

val NavigationBarCornerRadiusKey = floatPreferencesKey("navigationBarCornerRadius")
const val NAVIGATION_BAR_CORNER_RADIUS_DEFAULT = 28f


enum class UpdateChannel {
    STABLE,
    CANARY,
    ;

    companion object {
        fun fromStoredName(
            value: String?,
            defaultValue: UpdateChannel,
        ): UpdateChannel =
            when (value) {
                "NIGHTLY", "DAILY_NIGHTLY" -> CANARY
                else -> entries.firstOrNull { it.name == value } ?: defaultValue
            }
    }
}

/** Tab switch transition style (survivor of the removed Motion Lab screen). */
enum class TabTransitionStyle {
    FADE,
    BLOOM,
    SPRING_SLIDE,
}


val HideStatusBarKey = booleanPreferencesKey("hideStatusBar")

/**
 * The master switch for module playback.
 *
 * Off means no module is consulted at all, whatever its own switch says — so
 * turning modules off is one action, and turning them back on restores exactly
 * the arrangement that was there before.
 */
val ModulesEnabledKey = booleanPreferencesKey("modulesPlaybackEnabled")

/** Stream source modules (beta): priority order as comma-separated module ids. */
val StreamSourceOrderKey = stringPreferencesKey("streamSourceOrder")

/** Per-module enabled flag. */
fun ModuleEnabledKey(moduleId: String) = booleanPreferencesKey("module_enabled_$moduleId")

/** Per-module choice picks, encoded as "choiceId=optionId;..." */
fun ModulePicksKey(moduleId: String) = stringPreferencesKey("module_picks_$moduleId")

/**
 * Set once the user ticks "Don't show again" in the remove-translation
 * confirmation, so later removals happen straight away.
 */
val LyricsRemoveTranslationSkipConfirmKey =
    booleanPreferencesKey("lyricsRemoveTranslationSkipConfirm")

/** How far a catalog track's length may drift from the song's, in seconds. */
val ModuleMatchToleranceKey = intPreferencesKey("moduleMatchToleranceSeconds")

/**
 * Per-style customisation. A blank value means "use the global key", so styles
 * that were never customised keep following the look chosen in Appearance.
 */
fun SliderStyleKeyFor(designStyle: String) = stringPreferencesKey("sliderStyle_$designStyle")

fun PlayerButtonsStyleKeyFor(designStyle: String) =
    stringPreferencesKey("player_buttons_style_$designStyle")

fun PlayerBackgroundStyleKeyFor(designStyle: String) =
    stringPreferencesKey("playerBackgroundStyle_$designStyle")

