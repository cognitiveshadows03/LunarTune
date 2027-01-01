/*
 * LunarTune (2026)
 * © cognitiveshadows03 — github.com/cognitiveshadows03
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package dev.citali.lunartune.db.entities

import androidx.compose.runtime.Immutable

/**
 * Raw rows for the recap. They are shaped the way the aggregate queries return them and nothing
 * else: no entity relations, no derived facts. Turning these into statements is
 * `recap/RecapEngine`'s job, so the numbers in the reel are decided in one place and can be
 * read without a database in front of you.
 */

/**
 * The period's headline counts.
 *
 * [plays] counts listening events and [tracks] counts the distinct songs those events fell on,
 * which are different numbers and both belong in the reel: a year of 400 plays of one album is a
 * real fact about how it was spent, and so is "three tracks". Neither can be derived from the
 * other, and no existing query returns the distinct count — [ListeningTotals] counts events only.
 */
@Immutable
data class RecapTotalsRow(
    val milliseconds: Long,
    val plays: Int,
    val tracks: Int,
)

/**
 * One day-and-hour cell of listening, the grain the habits are folded from.
 *
 * Grouping by both, rather than by day and by hour separately, is what lets one pass over these
 * rows fill the month, weekday and hour buckets *and* find the calendar days that count — a
 * streak needs to know which days had listening, not just how much each hour held.
 *
 * [day] is the wall-clock `yyyy-MM-dd` the event timestamps resolve to, matching
 * [ListeningByDate], so nothing here re-derives a timezone on the UI side.
 */
/**
 * One month-and-artist cell of listening, the grain the month wall is built from.
 *
 * The query attributes each eligible event to every artist on its song and groups by calendar
 * month and artist, ordered by month then listening time; [RecapEngine] keeps the first artist
 * of each month. The month is the `01`..`12` string `strftime('%m')` returns, so the fold owns
 * the parsing, not the SQL.
 */
@Immutable
data class RecapMonthArtistRow(
    val month: String,
    val artistId: String,
    val artistName: String,
    val thumbnailUrl: String?,
    val milliseconds: Long,
)

@Immutable
data class RecapDayHourRow(
    val day: String,
    val hour: Int,
    val milliseconds: Long,
)
