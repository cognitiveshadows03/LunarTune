/*
 * LunarTune (2026)
 * © cognitiveshadows03 — github.com/cognitiveshadows03
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package dev.citali.lunartune.recap

import androidx.compose.runtime.Immutable
import java.time.LocalDate

/**
 * The reel's finished facts. Nothing here is a raw query row, and nothing here is a piece of UI:
 * a card takes one of these and draws it.
 *
 * They are produced by [RecapEngine] in a single pass over the period's day/hour rows, which is
 * the only reason all of these numbers are guaranteed to agree with each other. Folding months
 * from one query and the streak from another is how a recap ends up claiming a nine-day run
 * inside a year whose busiest month holds six days of listening.
 */

/**
 * The reel's scope: a whole year, or one calendar month of one.
 *
 * A null [month] is the year; 1..12 is January..December. Every period-scoped number in the
 * reel — totals, top lists, habits, milestones, the streak — draws its boundaries from this,
 * so a monthly reel cannot disagree with its own month the way a second set of queries could.
 */
@Immutable
data class RecapPeriod(
    val year: Int,
    val month: Int? = null,
) {
    /** "January 2026" for a month, the bare year otherwise. */
    fun label(locale: java.util.Locale): String =
        month?.let {
            java.time.Month.of(it).getDisplayName(java.time.format.TextStyle.FULL, locale) + " $year"
        } ?: year.toString()
}

/** The month wall's artist: the one a calendar month listened to most. */
@Immutable
data class RecapMonthArtist(
    val month: Int,
    val artistId: String,
    val artistName: String,
    val thumbnailUrl: String?,
)

/** A run of consecutive days that all held listening, and the window it fell in. */
@Immutable
data class RecapStreak(
    val days: Int,
    val start: LocalDate,
    val end: LocalDate,
)

/**
 * One listening-time threshold of the period, as the reel draws it.
 *
 * [reachedOn] is the day the running total first crossed the threshold, and null means the
 * period ended short of it — in which case [progress] says how far the year got, so a card can
 * print "85% done" instead of hiding the threshold entirely. A reached milestone always carries
 * progress 1.
 */
@Immutable
data class RecapMilestone(
    val thresholdMinutes: Int,
    val reachedOn: LocalDate?,
    val progress: Float,
)

/**
 * How the period was spent, as opposed to what was played.
 *
 * Every nullable field means "there is no answer", not "the answer is zero": a year with no
 * listening has no busiest month, and a card that printed January for it would be inventing a
 * fact. The reel skips those cards rather than drawing a null.
 *
 * [busiestMonth] is 1..12, [favouriteWeekday] is ISO 1..7 with Monday first so a card can render
 * it through `DayOfWeek` and let the locale order the week, and [favouriteHour] is the hour
 * 0..23 that held the most listening.
 */
@Immutable
data class RecapHabits(
    val activeDays: Int,
    val longestStreak: RecapStreak?,
    val busiestMonth: Int?,
    val favouriteWeekday: Int?,
    val favouriteHour: Int?,
    val bestDay: LocalDate?,
    /** Milliseconds of listening per calendar month, index 0 = January. Always twelve entries. */
    val monthMilliseconds: List<Long>,
    /** The minute thresholds in ascending order, reached or not. Empty for an empty period. */
    val milestones: List<RecapMilestone>,
) {
    companion object {
        /**
         * The habits of a period with nothing in it.
         *
         * A value rather than a null, so the reel's state can be built before the first query
         * answers and a card never has to branch on absence to print a number it does not have.
         */
        val Empty =
            RecapHabits(
                activeDays = 0,
                longestStreak = null,
                busiestMonth = null,
                favouriteWeekday = null,
                favouriteHour = null,
                bestDay = null,
                monthMilliseconds = List(12) { 0L },
                milestones = emptyList(),
            )
    }
}
