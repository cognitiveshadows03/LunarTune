/*
 * LunarTune (2026)
 * © cognitiveshadows03 — github.com/cognitiveshadows03
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package dev.citali.lunartune.utils

import android.content.Context
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.datastore.core.DataMigration
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import dev.citali.lunartune.constants.HISTORY_DURATION_DEFAULT
import dev.citali.lunartune.constants.HISTORY_DURATION_MAX
import dev.citali.lunartune.constants.HISTORY_DURATION_MIN
import dev.citali.lunartune.constants.HistoryDuration
import dev.citali.lunartune.constants.PlayerDesignStyle
import dev.citali.lunartune.constants.PlayerDesignStyleKey
import dev.citali.lunartune.constants.REVERB_FIELDS
import dev.citali.lunartune.constants.UpdateChannel
import dev.citali.lunartune.constants.UpdateChannelKey
import dev.citali.lunartune.extensions.toEnum
import kotlin.properties.ReadOnlyProperty

/**
 * The reverb sliders were whole numbers before they became the floats they are
 * today, and the old numbers are still in the file under the very same names.
 * Reading one of them as a float throws, so they are turned into the numbers
 * the sliders use now.
 */
private object LegacyReverbMigration : DataMigration<Preferences> {
    override suspend fun shouldMigrate(currentData: Preferences): Boolean =
        REVERB_FIELDS.any { field -> currentData.rawPreference(field.key) is Int }

    override suspend fun migrate(currentData: Preferences): Preferences =
        currentData.toMutablePreferences().apply {
            REVERB_FIELDS.forEach { field ->
                val stored = currentData.rawPreference(field.key)
                if (stored is Int) {
                    this[field.key] = field.fromLegacy(stored)
                }
            }
        }

    override suspend fun cleanUp() = Unit
}

/**
 * The history length was a float before it became a number of seconds, and
 * both live under the name "historyDuration". A float is turned into the
 * seconds it stands for, and a number that fell out of the range the setting
 * allows is put back into it.
 *
 * The old key and the current one share their name, so writing the number
 * back replaces the float - there is nothing left to remove afterwards, and
 * removing the old key would have taken the number with it.
 */
private object LegacyHistoryDurationMigration : DataMigration<Preferences> {
    override suspend fun shouldMigrate(currentData: Preferences): Boolean =
        when (val stored = currentData.rawPreference(HistoryDuration)) {
            is Float -> true
            is Int -> stored < HISTORY_DURATION_MIN || stored > HISTORY_DURATION_MAX
            else -> false
        }

    override suspend fun migrate(currentData: Preferences): Preferences =
        currentData.toMutablePreferences().apply {
            val stored = currentData.rawPreference(HistoryDuration)
            val seconds =
                when (stored) {
                    is Float -> stored.toInt()
                    is Int -> stored
                    else -> HISTORY_DURATION_DEFAULT
                }
            this[HistoryDuration] = seconds.coerceIn(HISTORY_DURATION_MIN, HISTORY_DURATION_MAX)
        }

    override suspend fun cleanUp() = Unit
}

/**
 * The nightly builds became the canary ones, so anyone who was on a nightly
 * channel is moved over to the channel that is built next.
 */
private object UpdateChannelMigration : DataMigration<Preferences> {
    override suspend fun shouldMigrate(currentData: Preferences): Boolean =
        when (currentData[UpdateChannelKey]) {
            "NIGHTLY", "DAILY_NIGHTLY" -> true
            else -> false
        }

    override suspend fun migrate(currentData: Preferences): Preferences =
        currentData.toMutablePreferences().apply {
            this[UpdateChannelKey] = UpdateChannel.CANARY.name
        }

    override suspend fun cleanUp() = Unit
}

/**
 * Values that no longer exist as styles: V1 and V3 were removed, and
 * V7_LEGACY was the old spelling of the immersive style. Anyone still
 * holding one of those lands on the default immersive player instead of
 * falling through to a style they never picked.
 */
private object RetiredPlayerStyleMigration : DataMigration<Preferences> {
    private val retiredStyles = setOf("V1", "V3", "V7_LEGACY")

    override suspend fun shouldMigrate(currentData: Preferences): Boolean =
        currentData[PlayerDesignStyleKey]?.let { it in retiredStyles } == true

    override suspend fun migrate(currentData: Preferences): Preferences =
        currentData.toMutablePreferences().apply {
            this[PlayerDesignStyleKey] = PlayerDesignStyle.V7.name
        }

    override suspend fun cleanUp() = Unit
}

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
    name = "settings",
    produceMigrations = { _ ->
        listOf(
            // The two that repair values first: every other migration and every
            // reader downstream of them can then count on the types they expect.
            LegacyReverbMigration,
            LegacyHistoryDurationMigration,
            UpdateChannelMigration,
            RetiredPlayerStyleMigration,
        )
    },
)

/**
 * The value stored under [key], whatever type it was written as.
 *
 * Preferences identifies a key by its name alone, so a value that an older
 * version wrote as a whole number comes back unchanged when it is read as a
 * float, and the cast that turns it into the type it is read as throws on it.
 * The raw value never does.
 */
fun <T> Preferences.rawPreference(key: Preferences.Key<T>): Any? {
    // Read as Any on purpose: the value comes back exactly as it was stored,
    // and the cast to the type it is read as happens where it is used.
    val stored: Any? = this[key]
    return stored
}

/**
 * The float a reverb slider holds.
 *
 * A slider that is still a whole number was written before the sliders became
 * floats, and reading it as a float would throw, so the old number is read
 * the old way.
 */
fun Preferences.reverbFloat(key: Preferences.Key<Float>): Float? {
    val stored = rawPreference(key) ?: return null
    if (stored is Float) return stored
    val field = REVERB_FIELDS.firstOrNull { it.key.name == key.name } ?: return null
    return (stored as? Int)?.let { field.fromLegacy(it) }
}

/**
 * Reads a preference without letting a value that was stored under this name
 * with a different type take the app down.
 *
 * The cast that turns a stored value into the type it is read as happens
 * where the value is used, which is outside this function, so the value is
 * looked at here instead and converted where that is possible.
 */
@Suppress("UNCHECKED_CAST")
private fun <T> Preferences.readSafely(key: Preferences.Key<T>, defaultValue: T): T {
    val stored: Any? = this[key]
    if (stored == null) return defaultValue

    // A reverb slider that is still a whole number carries its own scale.
    val reverb = REVERB_FIELDS.firstOrNull { it.key.name == key.name }
    if (reverb != null && stored is Int) {
        return reverb.fromLegacy(stored) as T
    }

    val converted: Any? =
        when {
            defaultValue is Boolean && stored is Boolean -> stored
            defaultValue is Int && stored is Int -> stored
            defaultValue is Int && stored is Float -> stored.toInt()
            defaultValue is Long && stored is Long -> stored
            defaultValue is Long && stored is Int -> stored.toLong()
            defaultValue is Float && stored is Float -> stored
            defaultValue is Double && stored is Double -> stored
            defaultValue is String && stored is String -> stored
            defaultValue is Set<*> && stored is Set<*> -> stored
            defaultValue is ByteArray && stored is ByteArray -> stored
            else -> null
        }
    return (converted ?: defaultValue) as T
}

object PreferenceStore {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _prefs = MutableStateFlow<Preferences?>(null)

    @Volatile private var started = false

    fun start(context: Context) {
        if (started) return
        synchronized(this) {
            if (started) return
            started = true
            scope.launch {
                context.dataStore.data.collect { preferences ->
                    _prefs.value = preferences
                }
            }
        }
    }

    suspend fun awaitReady(timeoutMs: Long = 1_500L): Preferences? =
        withTimeoutOrNull(timeoutMs) {
            _prefs.filterNotNull().first()
        }

    fun snapshot(): Preferences? = _prefs.value

    fun <T> get(key: Preferences.Key<T>): T? = _prefs.value?.get(key)

    /**
     * Applies an edit and publishes the result to the in-memory snapshot before
     * returning, for start-up work whose outcome has to be visible on the very
     * first frame instead of a beat later.
     */
    suspend fun editAndPublish(
        context: Context,
        block: MutablePreferences.() -> Unit,
    ) {
        val updated =
            context.dataStore.edit { prefs ->
                prefs.block()
            }
        _prefs.value = updated
    }

    fun launchEdit(
        dataStore: DataStore<Preferences>,
        block: MutablePreferences.() -> Unit,
    ) {
        scope.launch {
            dataStore.edit { prefs ->
                prefs.block()
            }
        }
    }
}

operator fun <T> DataStore<Preferences>.get(key: Preferences.Key<T>): T? =
    PreferenceStore.get(key)
        ?: if (Looper.getMainLooper().thread == Thread.currentThread()) {
            null
        } else {
            runBlocking(Dispatchers.IO) {
                withTimeoutOrNull(1500) {
                    data.first()[key]
                }
            }
        }

fun <T> DataStore<Preferences>.get(
    key: Preferences.Key<T>,
    defaultValue: T,
): T =
    PreferenceStore.get(key)
        ?: if (Looper.getMainLooper().thread == Thread.currentThread()) {
            defaultValue
        } else {
            runBlocking(Dispatchers.IO) {
                withTimeoutOrNull(1500) {
                    data.first()[key]
                } ?: defaultValue
            }
        }

suspend fun <T> DataStore<Preferences>.getAsync(key: Preferences.Key<T>): T? = data.first()[key]

suspend fun <T> DataStore<Preferences>.getAsync(
    key: Preferences.Key<T>,
    defaultValue: T,
): T = data.first()[key] ?: defaultValue

fun <T> preference(
    context: Context,
    key: Preferences.Key<T>,
    defaultValue: T,
) = ReadOnlyProperty<Any?, T> { _, _ -> context.dataStore[key] ?: defaultValue }

inline fun <reified T : Enum<T>> enumPreference(
    context: Context,
    key: Preferences.Key<String>,
    defaultValue: T,
) = ReadOnlyProperty<Any?, T> { _, _ -> context.dataStore[key].toEnum(defaultValue) }

@Composable
fun <T> rememberPreference(
    key: Preferences.Key<T>,
    defaultValue: T,
): MutableState<T> {
    val context = LocalContext.current

    val initialValue = PreferenceStore.snapshot()?.readSafely(key, defaultValue) ?: defaultValue
    val state =
        remember {
            context.dataStore.data
                .map { it.readSafely(key, defaultValue) }
                .distinctUntilChanged()
        }.collectAsState(initialValue)

    return remember {
        object : MutableState<T> {
            override var value: T
                get() = state.value
                set(value) {
                    PreferenceStore.launchEdit(context.dataStore) {
                        this[key] = value
                    }
                }

            override fun component1() = value

            override fun component2(): (T) -> Unit = { value = it }
        }
    }
}

@Composable
inline fun <reified T : Enum<T>> rememberEnumPreference(
    key: Preferences.Key<String>,
    defaultValue: T,
): MutableState<T> {
    val context = LocalContext.current

    // Same priming as rememberPreference: the snapshot is already loaded before
    // the first frame, so the stored value is used from the start instead of
    // emitting the default once and correcting itself a moment later.
    val initialValue = PreferenceStore.get(key).toEnum(defaultValue = defaultValue)
    val state =
        remember {
            context.dataStore.data
                .map { it[key].toEnum(defaultValue = defaultValue) }
                .distinctUntilChanged()
        }.collectAsState(initialValue)

    return remember {
        object : MutableState<T> {
            override var value: T
                get() = state.value
                set(value) {
                    PreferenceStore.launchEdit(context.dataStore) {
                        this[key] = value.name
                    }
                }

            override fun component1() = value

            override fun component2(): (T) -> Unit = { value = it }
        }
    }
}
