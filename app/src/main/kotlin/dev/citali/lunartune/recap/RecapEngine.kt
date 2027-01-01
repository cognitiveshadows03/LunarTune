/*
 * LunarTune (2026)
 * © cognitiveshadows03 — github.com/cognitiveshadows03
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package dev.citali.lunartune.recap

import dev.citali.lunartune.db.entities.RecapDayHourRow
import dev.citali.lunartune.db.entities.RecapMonthArtistRow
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
            milestones = milestones(dayMilliseconds),
        )
    }

    /**
     * The minute thresholds, in ascending order, each with the day it was crossed.
     *
     * Folded from the day-ordered map in one walk: a threshold is reached on the first day whose
     * running total crosses it, and the walk never rewinds, so crossing 5,000 minutes resumes
     * from wherever 1,000 left off. An unreached threshold still reports progress against the
     * period's whole total, which is what lets a card say "85% done" about a line the year never
     * crossed. A period with no listening has no thresholds to report at all.
     */
    private fun milestones(days: Map<LocalDate, Long>): List<RecapMilestone> {
        val total = days.values.sum()
        if (total <= 0L) return emptyList()

        val thresholds = intArrayOf(1_000, 5_000, 20_000, 50_000, 100_000)
        val result = ArrayList<RecapMilestone>(thresholds.size)
        var cumulative = 0L
        var lastDay: LocalDate? = null
        val remaining = days.entries.iterator()

        thresholds.forEach { thresholdMinutes ->
            val thresholdMs = thresholdMinutes * 60_000L
            // A single day can carry a total past several thresholds at once; when it does, all
            // of them belong to that day, and the walk must not consume a further day to notice.
            var reachedOn: LocalDate? = lastDay?.takeIf { cumulative >= thresholdMs }
            while (reachedOn == null && remaining.hasNext()) {
                val entry = remaining.next()
                cumulative += entry.value
                lastDay = entry.key
                if (cumulative >= thresholdMs) reachedOn = entry.key
            }
            result.add(
                RecapMilestone(
                    thresholdMinutes = thresholdMinutes,
                    reachedOn = reachedOn,
                    progress = (cumulative.toFloat() / thresholdMs).coerceIn(0f, 1f),
                ),
            )
        }
        return result
    }

    /**
     * The month wall's artists: one per calendar month, or none for a month with no listening.
     *
     * The rows arrive month-and-artist grouped, already ordered by listening time, and the fold
     * keeps each month's first row — an argmax that trusts the ordering the query guarantees.
     * A month that listened to nothing stays null, because a tile that named a favourite artist
     * for an idle month would be inventing one.
     */
    fun monthTopArtists(rows: List<RecapMonthArtistRow>): List<RecapMonthArtist?> =
        buildList {
            repeat(12) { add(null) }
            rows.forEach { row ->
                // A month key outside 1..12 is a reason to drop the row, not to clamp it: a
                // malformed "13" folded into the December slot would name a favourite artist
                // for a month the database never grouped. parse-or-drop, never clamp.
                val month = row.month.toIntOrNull()?.takeIf { it in 1..12 } ?: return@forEach
                val milliseconds = row.milliseconds
                if (milliseconds <= 0L) return@forEach
                if (this[month - 1] == null) {
                    this[month - 1] =
                        RecapMonthArtist(
                            month = month,
                            artistId = row.artistId,
                            artistName = row.artistName,
                            thumbnailUrl = row.thumbnailUrl,
                        )
                }
            }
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
