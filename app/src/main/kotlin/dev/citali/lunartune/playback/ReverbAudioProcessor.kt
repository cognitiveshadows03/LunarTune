/*
 * LunarTune (2026)
 * © cognitiveshadows03 — github.com/cognitiveshadows03
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 *
 * The room is built the way Mochy Music builds it (GPL-3.0,
 * © realidkroo — github.com/realidkroo/Mochy-Music): eight damped comb
 * filters feeding four all pass filters for each ear, with the right ear a
 * little out of tune with the left so the room is wide instead of sitting in
 * the middle.
 */

package dev.citali.lunartune.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.tanh

/**
 * Puts the music in a room.
 *
 * The bass is kept out of the room by a high pass, so the low end stays as it
 * was recorded, and the room is fed a little late, so the first note still
 * sounds like it is in the front of the room.
 *
 * Two things keep it from clicking. The room fades in and out over a fraction
 * of a second when it is switched on or off, and the gains slide from their
 * old value to the new one across every buffer, so a slider that is dragged
 * does not zip.
 */
@UnstableApi
internal class ReverbAudioProcessor : BaseAudioProcessor() {
    /** What the room is set to. Read on the playback thread, written by the service. */
    @Volatile
    private var settings: ReverbSettings = ReverbSettings()

    private var sampleRate = 0
    private var channelCount = 0
    private var pcm = ShortArray(0)

    private var combsLeft: Array<Comb> = emptyArray()
    private var combsRight: Array<Comb> = emptyArray()
    private var allpassesLeft: Array<Allpass> = emptyArray()
    private var allpassesRight: Array<Allpass> = emptyArray()
    private var preDelay = FloatArray(1)
    private var preDelayIndex = 0
    private var lowCutState = 0f
    private var lowCutInput = 0f

    /** How much of the room is in the mix right now, between 0 and 1. */
    private var amount = 0f

    /** The gains that are actually in use, sliding toward the ones that were asked for. */
    private var wetLeft = 0f
    private var wetRight = 0f
    private var dryGain = 1f
    private var mix = 0f

    /** Whether the room still holds the tail of a note that has already gone. */
    private var roomEmpty = true

    /** Points the room at a new set of numbers. */
    fun updateSettings(newSettings: ReverbSettings) {
        settings = newSettings
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT || inputAudioFormat.channelCount !in 1..2) {
            // The room is only built for the shapes it knows. Anything else goes
            // through untouched rather than taking the sound down with it.
            return AudioProcessor.AudioFormat.NOT_SET
        }
        sampleRate = inputAudioFormat.sampleRate
        channelCount = inputAudioFormat.channelCount
        buildRoom(sampleRate)
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val bytes = inputBuffer.remaining()
        if (bytes == 0) return
        if (channelCount == 0 || sampleRate <= 0) {
            inputBuffer.position(inputBuffer.limit())
            return
        }

        val current = settings
        val target = if (current.enabled) 1f else 0f
        if (target == 0f && amount == 0f) {
            // Nothing is sounding in the room and nothing is on its way in, so the
            // music goes straight through.
            if (!roomEmpty) clearRoom()
            val straight = replaceOutputBuffer(bytes)
            straight.put(inputBuffer)
            straight.flip()
            return
        }

        roomEmpty = false
        val frames = bytes / (2 * channelCount)
        val samples = frames * channelCount
        if (pcm.size < samples) pcm = ShortArray(samples)
        inputBuffer.order(ByteOrder.nativeOrder())
        inputBuffer.asShortBuffer().get(pcm, 0, samples)
        inputBuffer.position(inputBuffer.position() + samples * 2)

        // The size of the room and how much it damps are set on the filters
        // themselves. They do not need to move every sample.
        val feedback = current.roomSize.coerceIn(0f, 1f) * SCALE_ROOM + OFFSET_ROOM
        val damping = current.damping.coerceIn(0f, 1f) * SCALE_DAMPING
        combsLeft.forEach { it.set(feedback, damping) }
        combsRight.forEach { it.set(feedback, damping) }

        val delayFrames =
            (current.preDelayMs.coerceIn(0f, MAX_PRE_DELAY_MS) / 1000f * sampleRate)
                .roundToInt()
                .coerceIn(0, preDelay.size - 1)
        val lowCut = exp(-2.0 * PI * current.lowCutHz.coerceIn(10f, 2000f) / sampleRate).toFloat()

        val width = current.width.coerceIn(0f, 1f)
        val wetLevel = current.wet.coerceIn(0f, 1f) * SCALE_WET
        val targetWetLeft = wetLevel * (1f + width) / 2f
        val targetWetRight = wetLevel * (1f - width) / 2f
        val targetDry = current.dry.coerceIn(0f, 1f)
        val targetMix = current.mix.coerceIn(0f, 1f)

        // The gains slide across the buffer, so a slider that is being dragged
        // does not make a zip.
        val step = 1f / frames.coerceAtLeast(1)
        val toggleStep = 1f / (sampleRate * TOGGLE_SECONDS)
        val wetLeftStep = (targetWetLeft - wetLeft) * step
        val wetRightStep = (targetWetRight - wetRight) * step
        val dryStep = (targetDry - dryGain) * step
        val mixStep = (targetMix - mix) * step

        val scale = 1f / 32768f
        var index = 0
        for (frame in 0 until frames) {
            val inLeft = pcm[index] * scale
            val inRight = if (channelCount == 2) pcm[index + 1] * scale else inLeft

            amount =
                if (target > amount) {
                    minOf(target, amount + toggleStep)
                } else {
                    maxOf(target, amount - toggleStep)
                }
            wetLeft += wetLeftStep
            wetRight += wetRightStep
            dryGain += dryStep
            mix += mixStep

            // What goes into the room: both ears mixed down, late, and without
            // the low end.
            val send = (inLeft + inRight) * FIXED_GAIN
            preDelay[preDelayIndex] = send
            var read = preDelayIndex - delayFrames
            if (read < 0) read += preDelay.size
            preDelayIndex = if (preDelayIndex + 1 == preDelay.size) 0 else preDelayIndex + 1
            val delayed = preDelay[read]
            lowCutState = lowCut * (lowCutState + delayed - lowCutInput)
            lowCutInput = delayed
            val roomInput = lowCutState + ANTI_DENORMAL

            var accLeft = 0f
            var accRight = 0f
            combsLeft.forEach { accLeft += it.process(roomInput) }
            allpassesLeft.forEach { accLeft = it.process(accLeft) }
            if (channelCount == 2) {
                combsRight.forEach { accRight += it.process(roomInput) }
                allpassesRight.forEach { accRight = it.process(accRight) }
            }

            // How much of the room is heard right now. The music itself stays as
            // it is and the room is mixed into it.
            val roomAmount = amount * mix

            if (channelCount == 2) {
                val roomLeft = accLeft * wetLeft + accRight * wetRight + inLeft * dryGain
                val roomRight = accRight * wetLeft + accLeft * wetRight + inRight * dryGain
                pcm[index] = toPcm(inLeft + (roomLeft - inLeft) * roomAmount)
                pcm[index + 1] = toPcm(inRight + (roomRight - inRight) * roomAmount)
                index += 2
            } else {
                val room = accLeft * (wetLeft + wetRight) + inLeft * dryGain
                pcm[index] = toPcm(inLeft + (room - inLeft) * roomAmount)
                index++
            }
        }
        wetLeft = targetWetLeft
        wetRight = targetWetRight
        dryGain = targetDry
        mix = targetMix

        val out = replaceOutputBuffer(bytes)
        out.order(ByteOrder.nativeOrder())
        out.asShortBuffer().put(pcm, 0, samples)
        out.position(samples * 2)
        out.flip()
    }

    override fun onFlush(streamMetadata: AudioProcessor.StreamMetadata) {
        // A seek leaves the room behind: the tail belongs to music that is no
        // longer playing.
        clearRoom()
        applySettingsToGains()
    }

    override fun onReset() {
        sampleRate = 0
        channelCount = 0
        clearRoom()
    }

    /** Starts the room at the numbers that are set, rather than fading into them. */
    private fun applySettingsToGains() {
        val current = settings
        amount = if (current.enabled) 1f else 0f
        val width = current.width.coerceIn(0f, 1f)
        val wetLevel = current.wet.coerceIn(0f, 1f) * SCALE_WET
        wetLeft = wetLevel * (1f + width) / 2f
        wetRight = wetLevel * (1f - width) / 2f
        dryGain = current.dry.coerceIn(0f, 1f)
        mix = current.mix.coerceIn(0f, 1f)
    }

    private fun clearRoom() {
        combsLeft.forEach { it.clear() }
        combsRight.forEach { it.clear() }
        allpassesLeft.forEach { it.clear() }
        allpassesRight.forEach { it.clear() }
        preDelay.fill(0f)
        preDelayIndex = 0
        lowCutState = 0f
        lowCutInput = 0f
        roomEmpty = true
    }

    private fun buildRoom(rate: Int) {
        val scale = rate / 44_100f
        combsLeft = Array(COMB_TUNING.size) { Comb((COMB_TUNING[it] * scale).roundToInt()) }
        combsRight = Array(COMB_TUNING.size) { Comb(((COMB_TUNING[it] + STEREO_SPREAD) * scale).roundToInt()) }
        allpassesLeft = Array(ALLPASS_TUNING.size) { Allpass((ALLPASS_TUNING[it] * scale).roundToInt()) }
        allpassesRight =
            Array(ALLPASS_TUNING.size) { Allpass(((ALLPASS_TUNING[it] + STEREO_SPREAD) * scale).roundToInt()) }
        preDelay = FloatArray((rate * MAX_PRE_DELAY_MS / 1000f).roundToInt() + 2)
        clearRoom()
        applySettingsToGains()
    }

    /** A comb filter: a delay line that feeds back into itself, with the feedback damped. */
    private class Comb(size: Int) {
        private val line = FloatArray(size.coerceAtLeast(1))
        private var index = 0
        private var store = 0f
        private var feedback = DEFAULT_FEEDBACK
        private var dampOne = 0.2f
        private var dampTwo = 0.8f

        fun set(
            feedback: Float,
            damping: Float,
        ) {
            this.feedback = feedback
            dampOne = damping
            dampTwo = 1f - damping
        }

        fun process(input: Float): Float {
            val output = line[index]
            store = output * dampTwo + store * dampOne
            line[index] = input + store * feedback
            index = if (index + 1 == line.size) 0 else index + 1
            return output
        }

        fun clear() {
            line.fill(0f)
            store = 0f
        }
    }

    /** An all pass filter: it changes the timing of what comes through it, not its level. */
    private class Allpass(size: Int) {
        private val line = FloatArray(size.coerceAtLeast(1))
        private var index = 0

        fun process(input: Float): Float {
            val buffered = line[index]
            line[index] = input + buffered * ALLPASS_FEEDBACK
            index = if (index + 1 == line.size) 0 else index + 1
            return buffered - input
        }

        fun clear() = line.fill(0f)
    }

    companion object {
        /** The lengths of the combs at 44.1 kHz, in samples. */
        private val COMB_TUNING = intArrayOf(1116, 1188, 1277, 1356, 1422, 1491, 1557, 1617)

        /** The lengths of the all pass filters at 44.1 kHz, in samples. */
        private val ALLPASS_TUNING = intArrayOf(556, 441, 341, 225)

        /** How far the right ear is out of tune with the left, in samples. */
        private const val STEREO_SPREAD = 23

        /** How much of the music is sent into the room before it is scaled down. */
        private const val FIXED_GAIN = 0.015f

        private const val SCALE_WET = 3f
        private const val SCALE_DAMPING = 0.4f
        private const val SCALE_ROOM = 0.28f
        private const val OFFSET_ROOM = 0.7f
        private const val ALLPASS_FEEDBACK = 0.5f
        private const val DEFAULT_FEEDBACK = 0.84f
        private const val MAX_PRE_DELAY_MS = 150f

        /** How long the room takes to fade in or out, in seconds. */
        private const val TOGGLE_SECONDS = 0.15f

        /** Keeps a number that is almost zero from turning into a denormal. */
        private const val ANTI_DENORMAL = 1e-18f

        /** The level above which the sound is shaped rather than clipped. */
        private const val KNEE = 0.89f

        /**
         * A soft knee above the knee level instead of a hard clip.
         *
         * A room adds level, so a loud song would otherwise come out of it
         * broken.
         */
        private fun toPcm(sample: Float): Short {
            val magnitude = abs(sample)
            val shaped =
                if (magnitude <= KNEE) {
                    sample
                } else {
                    val over = (magnitude - KNEE) / (1f - KNEE)
                    (KNEE + (1f - KNEE) * tanh(over)) * if (sample < 0) -1f else 1f
                }
            return (shaped * 32767f).roundToInt().coerceIn(-32768, 32767).toShort()
        }
    }
}
