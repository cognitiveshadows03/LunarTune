/*
 * LunarTune (2026)
 * © cognitiveshadows03 — github.com/cognitiveshadows03
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package dev.citali.lunartune.constants

import androidx.datastore.preferences.core.stringPreferencesKey

/**
 * The streaming sources, in the order the player tries them. YouTube Music stays a
 * participant (usually first); the others are the fallbacks — the first one that can
 * serve a song wins.
 */
enum class PreferredStreamSource(val displayName: String) {
    YTM("YouTube Music"),
    SOUNDCLOUD("SoundCloud"),
    JIOSAAVN("JioSaavn"),
    MONOCHROME("Monochrome"),
}

val DefaultStreamSourcePriority =
    listOf(
        PreferredStreamSource.YTM,
        PreferredStreamSource.SOUNDCLOUD,
        PreferredStreamSource.JIOSAAVN,
        PreferredStreamSource.MONOCHROME,
    )

val StreamSourcePriorityKey = stringPreferencesKey("streamSourcePriority")

fun deserializeStreamSourcePriority(orderStr: String?): List<PreferredStreamSource> {
    if (orderStr.isNullOrBlank()) return DefaultStreamSourcePriority

    val parsed =
        orderStr
            .split(",")
            .mapNotNull { name ->
                PreferredStreamSource.entries.find { it.name == name.trim() }
            }.distinct()

    val missing = DefaultStreamSourcePriority.filterNot { it in parsed }
    return parsed + missing
}

fun List<PreferredStreamSource>.toStreamSourcePriority(): String =
    joinToString(",") { it.name }
