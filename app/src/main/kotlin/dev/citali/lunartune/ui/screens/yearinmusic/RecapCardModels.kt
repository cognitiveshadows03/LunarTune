/*
 * LunarTune (2026)
 * © cognitiveshadows03 — github.com/cognitiveshadows03
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package dev.citali.lunartune.ui.screens.yearinmusic

import androidx.compose.runtime.Immutable
import dev.citali.lunartune.db.entities.Album
import dev.citali.lunartune.db.entities.Artist
import dev.citali.lunartune.db.entities.SongWithStats
import dev.citali.lunartune.recap.RecapHabits
import dev.citali.lunartune.recap.RecapMonthArtist
import dev.citali.lunartune.recap.RecapMilestone
import java.time.LocalDate

/**
 * One drifting tile on the totals page: an artist portrait (circle) or an album cover (square).
 */
/** Which of the year's lists a drifting cover came from. */
internal enum class RecapArtKind { SONG, ALBUM, ARTIST }

@Immutable
internal data class RecapFloatingArt(
    val artwork: String?,
    val kind: RecapArtKind,
) {
    val circle: Boolean get() = kind == RecapArtKind.ARTIST
}

/**
 * One card of the recap reel.
 *
 * A card carries only the values it draws; the visible labels live in string resources resolved
 * by the renderer, so translations stay in `values/`.
 */
@Immutable
internal sealed interface YearInMusicRecapCard {
    val id: String

    /** Whether a tap anywhere on the page should move the reel on. */
    val tapAdvances: Boolean
        get() = true

    data class Empty(
        val year: Int,
        val month: Int? = null,
    ) : YearInMusicRecapCard {
        override val id: String = "empty_${year}_${month ?: 0}"
    }

    /**
     * The opener: a giant period above the words that name the reel.
     *
     * A year period shows the year's digits; a month period shows the month's name, with the
     * year kept in the model so the renderer can sign the smaller line under it.
     */
    data class Intro(
        val year: Int,
        val month: Int? = null,
        val totalListeningTime: Long,
        val totalSongsPlayed: Long,
    ) : YearInMusicRecapCard {
        override val id: String = "intro_${year}_${month ?: 0}"
    }

    /**
     * "You listened for 5d 0h 33m 0s of music." plus how it was accumulated.
     *
     * [totalSongsPlayed] counts plays and [tracks] counts the distinct songs behind them, which
     * are deliberately not the same number: 412 plays of 18 records is the year, and either
     * figure alone misrepresents it.
     */
    data class Totals(
        val totalListeningTime: Long,
        val totalSongsPlayed: Long,
        val tracks: Int = 0,
        /** Cover art drifting behind the sentence, drawn from this year's top lists. */
        val floating: List<RecapFloatingArt> = emptyList(),
    ) : YearInMusicRecapCard {
        override val id: String = "totals"
    }

    /**
     * The longest run of consecutive listening days in the year.
     *
     * Stated as a figure and a window — [days] days, from [startDay] to [endDay] — because a
     * streak is the one claim in the reel a reader will check against the calendar, and a bare
     * number plus its dates survives that check better than decoration does.
     */
    data class LongestStreak(
        val days: Int,
        val startDay: String,
        val endDay: String,
    ) : YearInMusicRecapCard {
        override val id: String = "longest_streak_${startDay}_$days"
    }

    /**
     * The minute thresholds the year crossed, or how far it got on the next one.
     *
     * [milestones] arrives ascending from the engine, each entry carrying its reached day or its
     * progress, so the renderer only decides which ring leads the page.
     */
    data class Milestones(
        val milestones: List<RecapMilestone>,
    ) : YearInMusicRecapCard {
        override val id: String = "milestones_${milestones.count { it.reachedOn != null }}"
    }

    /**
     * The single track the year kept returning to.
     *
     * The list page already ranks five; this page gives rank one its own room, the way the
     * reference gives the top song a page between the counts and the artists.
     */
    data class TrackHero(
        val song: SongWithStats,
    ) : YearInMusicRecapCard {
        override val id: String = "track_hero_${song.id}"
    }

    /**
     * Twelve tiles, one per calendar month, each holding that month's listening and the artist
     * it listened to most.
     *
     * The busiest month is the renderer's to find: the model is just the year, the twelve
     * values and the twelve artists, so the wall stays honest about being a shape, not a
     * verdict. A month that listened to nothing carries a null artist and a tile that only
     * reports zero.
     */
    data class Months(
        val year: Int,
        val monthMilliseconds: List<Long>,
        val monthTopArtists: List<RecapMonthArtist?> = List(12) { null },
    ) : YearInMusicRecapCard {
        override val id: String = "months_${year}_${monthTopArtists.hashCode()}"
    }

    /**
     * When the listening actually happened: days, weekday, hour.
     *
     * [habits] carries the folded facts verbatim; a null means the year has no answer for that
     * dimension, and the renderer drops the card's punchline rather than inventing one.
     */
    data class Habits(
        val habits: RecapHabits,
    ) : YearInMusicRecapCard {
        override val id: String = "habits_${habits.activeDays}_${habits.favouriteWeekday}_${habits.favouriteHour}"
    }

    /**
     * The long arc: everything since the very first play.
     *
     * [firstPlayedOn] is the day the history table starts, and [tracks] is the distinct songs
     * played from that day through the reel's year — the one page that reaches outside the
     * selected year on purpose.
     */
    data class Since(
        val firstPlayedOn: LocalDate,
        val tracks: Int,
    ) : YearInMusicRecapCard {
        override val id: String = "since_${firstPlayedOn}_$tracks"
    }

    /** Ranks 1–5 with cover art, name and time. */
    data class TopSongs(
        val songs: List<SongWithStats>,
    ) : YearInMusicRecapCard {
        override val id: String = "top_songs_${songs.joinToString("_") { it.id }}"
    }

    /** The top artist in a big circle, then ranks 2–5 underneath. */
    data class TopArtists(
        val artists: List<Artist>,
    ) : YearInMusicRecapCard {
        override val id: String = "top_artists_${artists.joinToString("_") { it.id }}"
    }

    /** Album artwork tiles in rank order, each captioned underneath. */
    data class TopAlbums(
        val albums: List<Album>,
    ) : YearInMusicRecapCard {
        override val id: String = "top_albums_${albums.joinToString("_") { it.id }}"
    }

    /** The Replay-style stat block that closes the reel. */
    data class Summary(
        val year: Int,
        val totalListeningTime: Long,
        val totalSongsPlayed: Long,
        val activeDays: Int,
        val topSongs: List<SongWithStats>,
        val topArtists: List<Artist>,
        val topAlbums: List<Album>,
    ) : YearInMusicRecapCard {
        override val id: String = "summary_$year"
    }
}
