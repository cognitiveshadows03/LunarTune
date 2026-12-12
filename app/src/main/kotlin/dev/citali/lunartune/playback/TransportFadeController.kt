/*
 * LunarTune (2026)
 * © cognitiveshadows03 — github.com/cognitiveshadows03
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package dev.citali.lunartune.playback

import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Eases the playback gain so the audio never switches on or off abruptly.
 *
 * The gain is a plain multiplier that sits on top of the volume the user picked, the
 * normalisation factor and the audio-focus factor. It sits at 1 while nothing is
 * happening and is the only thing that moves while a song fades in or the player fades
 * out.
 *
 * A fade-in is *armed* before the play request and only starts once the player is
 * actually producing audio. A slow stream can take seconds to buffer, and a ramp that
 * ran on a clock would be over long before the first sample was decoded, which would
 * leave the song starting at full volume anyway. So the ramp waits for the audio, not
 * for the clock.
 */
internal class TransportFadeController(
    private val scopeProvider: () -> CoroutineScope,
    private val applyFactor: (Float) -> Unit,
    private val fadeInDurationMs: Long = DEFAULT_FADE_IN_MS,
    private val fadeOutDurationMs: Long = DEFAULT_FADE_OUT_MS,
    private val armTimeoutMs: Long = DEFAULT_ARM_TIMEOUT_MS,
) {
    /** The gain multiplier currently applied to the output. */
    var factor: Float = 1f
        private set

    /** Whether the fades are wanted at all. */
    @Volatile
    var enabled: Boolean = true

    /**
     * Whether a fade-out is on its way to silence.
     *
     * A play request that arrives while this is running cancels the fade instead of
     * letting the sound fade away under a track that is meant to be playing.
     */
    var isFadingOut: Boolean = false
        private set

    private var rampJob: Job? = null
    private var armWatchdogJob: Job? = null
    private var fadeInArmed = false

    /**
     * The stop that waits for the fade-out to finish.
     *
     * It is kept here so that a fade that is cut short - by the fades being switched
     * off, say - still carries the stop out instead of dropping it.
     */
    private var pendingStop: (() -> Unit)? = null

    /**
     * Mutes the output ahead of a play request and waits for the audio to start before
     * ramping back up.
     */
    fun armFadeIn() {
        if (!enabled) {
            restoreGain()
            return
        }
        fadeInArmed = true
        setFactor(0f)
        armWatchdogJob?.cancel()
        armWatchdogJob =
            scopeProvider().launch {
                delay(armTimeoutMs)
                // The audio never started. Whatever the reason, a muted output that
                // nobody is going to fade back in would leave the player silent.
                if (fadeInArmed) {
                    fadeInArmed = false
                    restoreGain()
                }
            }
    }

    /**
     * The player started producing audio, so the gain can come up.
     *
     * This also covers playback that was started without going through [armFadeIn], so
     * a gain left at zero by an earlier fade can never leave the player silent.
     */
    fun onAudioStarted() {
        // A stop that is on its way out keeps the gain: the sound has to fade away
        // before the player is paused, not come back up under it.
        if (isFadingOut) return
        armWatchdogJob?.cancel()
        armWatchdogJob = null
        if (fadeInArmed) {
            fadeInArmed = false
            rampTo(1f, fadeInDurationMs)
            return
        }
        if (factor < 1f - FACTOR_EPSILON) {
            rampTo(1f, fadeInDurationMs)
        }
    }

    /** The play attempt fell over, so the gain is given back for the next attempt. */
    fun onAudioStartAbandoned() {
        if (!fadeInArmed) return
        fadeInArmed = false
        restoreGain()
    }

    /**
     * Fades the gain down to silence and runs [onComplete] once the silence is reached.
     *
     * The stop is remembered until it is carried out, so a fade that is cut short
     * still stops the player.
     */
    fun fadeOut(
        durationMs: Long = fadeOutDurationMs,
        onComplete: () -> Unit,
    ) {
        fadeInArmed = false
        armWatchdogJob?.cancel()
        armWatchdogJob = null
        pendingStop = onComplete
        isFadingOut = true
        rampTo(0f, durationMs) {
            isFadingOut = false
            val stop = pendingStop
            pendingStop = null
            stop?.invoke()
        }
    }

    /**
     * Fades the gain back up to where it was and calls off a stop that was waiting for
     * the fade-out to finish.
     */
    fun fadeIn(durationMs: Long = fadeInDurationMs) {
        fadeInArmed = false
        armWatchdogJob?.cancel()
        armWatchdogJob = null
        pendingStop = null
        isFadingOut = false
        rampTo(1f, durationMs)
    }

    /**
     * Drops any running ramp and puts the gain back where it belongs.
     *
     * A stop that was waiting for a fade-out is carried out here, because the fade it
     * was waiting for is not going to happen.
     */
    fun restoreGain() {
        fadeInArmed = false
        armWatchdogJob?.cancel()
        armWatchdogJob = null
        isFadingOut = false
        rampJob?.cancel()
        rampJob = null
        setFactor(1f)
        val stop = pendingStop
        pendingStop = null
        stop?.invoke()
    }

    private fun rampTo(
        target: Float,
        durationMs: Long,
        onComplete: (() -> Unit)? = null,
    ) {
        rampJob?.cancel()
        rampJob = null
        val start = factor
        if (!enabled || durationMs <= 0L || abs(target - start) <= FACTOR_EPSILON) {
            setFactor(target)
            onComplete?.invoke()
            return
        }
        rampJob =
            scopeProvider().launch {
                val startedAtMs = SystemClock.elapsedRealtime()
                while (isActive) {
                    val elapsedMs = SystemClock.elapsedRealtime() - startedAtMs
                    val progress = (elapsedMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                    setFactor(start + (target - start) * smoothstep(progress))
                    if (progress >= 1f) break
                    delay(FRAME_MS)
                }
                setFactor(target)
                rampJob = null
                onComplete?.invoke()
            }
    }

    private fun setFactor(value: Float) {
        val clamped = value.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 1f
        if (abs(clamped - factor) <= FACTOR_EPSILON) return
        factor = clamped
        applyFactor(clamped)
    }

    companion object {
        /**
         * Short enough that a pause or a resume answers the tap, long enough that the
         * gain never steps. The longer ramps the controller shipped with read as the
         * player ignoring the button: the transport fades sit on top of an immediate
         * action, unlike a song change where the gap does the hiding.
         */
        const val DEFAULT_FADE_IN_MS = 450L
        const val DEFAULT_FADE_OUT_MS = 300L

        /**
         * How long a muted output may wait for the audio to start before the gain is
         * given back. A stream that takes longer than this still plays, it just starts
         * at full volume instead of fading in.
         */
        const val DEFAULT_ARM_TIMEOUT_MS = 15_000L
        private const val FRAME_MS = 16L
        private const val FACTOR_EPSILON = 0.001f

        private fun smoothstep(x: Float): Float = x * x * (3f - 2f * x)
    }
}
