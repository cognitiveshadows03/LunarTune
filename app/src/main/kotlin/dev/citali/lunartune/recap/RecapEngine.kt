/*
 * LunarTune (2026)
 * © cognitiveshadows03 — github.com/cognitiveshadows03
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package dev.citali.lunartune.recap

import dev.citali.lunartune.db.entities.RecapDayHourRow
import java.time.LocalDate

/**
 * Folds the period's day/hour rows into [RecapHabits].
 *
 * One pass, because the buckets all come out of the same rows and splitting them across queries
 * invites a year whose parts contradict each other. Everything here is pure and synchronous on
 * purpose: no coroutine, no database, no Compose — a habit is a fact about rows that already
 * arrived, and the reel's page list needs it before it can decide what to draw.
 *
 * Rows arrive day-and-hour grouped and day-ordered from SQL, but none of that is relied on: the
 * days go through a sorted map, so a duplicated or out-of-order key cannot invent a longer
 * streak.
 */
internal object RecapEngine {
    fun habits(rows: List<RecapDayHourRow>): RecapHabits {
        // An empty period has no habits to fold, and answering "January" or "2 a.m." for it would
        // be inventing a fact out of an all-zero bucket array.
        if (rows.isEmpty()) return RecapHabits.Empty

        val monthMilliseconds = LongArray(12)
        val weekdayMilliseconds = LongArray(7)
        val hourMilliseconds = LongArray(24)
        val dayMilliseconds = sortedMapOf<LocalDate, Long>()

        rows.forEach { row ->
            // A day key the database wrote but Java cannot read is a reason to drop that row, not
            // a reason to lose the whole page: the rest of the period is still true.
            val day = runCatching { LocalDate.parse(row.day) }.getOrNull() ?: return@forEach
            val millis = row.milliseconds
            if (millis <= 0L) return@forEach

            monthMilliseconds[day.monthValue - 1] += millis
            // dayOfWeek.value is ISO, Monday = 1..Sunday = 7, so index 0 is Monday.
            weekdayMilliseconds[day.dayOfWeek.value - 1] += millis
            hourMilliseconds[row.hour.coerceIn(0, 23)] += millis
            dayMilliseconds.merge(day, millis, Long::plus)
        }

        return RecapHabits(
            activeDays = dayMilliseconds.size,
            longestStreak = longestStreak(dayMilliseconds.keys),
            busiestMonth = monthMilliseconds.peakIndex()?.plus(1),
            favouriteWeekday = weekdayMilliseconds.peakIndex()?.plus(1),
            favouriteHour = hourMilliseconds.peakIndex(),
            bestDay = dayMilliseconds.maxByOrNull { entry -> entry.value }?.key,
            monthMilliseconds = monthMilliseconds.toList(),
        )
    }

    /**
     * The longest run of consecutive days with listening.
     *
     * Consecutive means exactly one day apart. A gap of two days breaks the run even when both
     * sides of it are busy, because "you listened every day" is a claim the reader will check.
     */
    private fun longestStreak(days: Collection<LocalDate>): RecapStreak? {
        var bestDays = 0
        var bestStart: LocalDate? = null
        var bestEnd: LocalDate? = null
        var run = 0
        var runStart: LocalDate? = null
        var previous: LocalDate? = null

        days.forEach { day ->
            val continues = previous != null && previous?.plusDays(1) == day
            run = if (continues) run + 1 else 1
            if (!continues) runStart = day
            if (run > bestDays) {
                bestDays = run
                bestStart = runStart
                bestEnd = day
            }
            previous = day
        }

        val start = bestStart ?: return null
        val end = bestEnd ?: return null
        if (bestDays <= 0) return null
        return RecapStreak(days = bestDays, start = start, end = end)
    }

    /**
     * The index holding the largest value, or null when nothing was listened.
     *
     * The `> 0` guard is what stops an all-zero bucket array from answering "January" and "2
     * a.m." to a period that has no data behind one of its dimensions.
     */
    private fun LongArray.peakIndex(): Int? =
        indices.maxByOrNull { index -> this[index] }?.takeIf { index -> this[index] > 0L }
}
