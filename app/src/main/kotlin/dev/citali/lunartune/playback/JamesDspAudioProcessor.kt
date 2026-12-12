/*
 * LunarTune (2026)
 * © cognitiveshadows03 — github.com/cognitiveshadows03
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 *
 * The three JamesDSP effects, in the playback chain: sound stage, crossfeed,
 * and the virtual room. The heavy lifting lives in the engine — the native
 * sources under src/main/cpp carry the notice — and this processor hands the
 * engine interleaved 16-bit blocks and the numbers the Audio FX page writes.
 *
 * Every settings change is applied by swapping engines while both run side
 * by side for a few dozen milliseconds: the old engine keeps ringing — its
 * reverb tail keeps its shape — while the new one fades in underneath. The
 * dry sound never moves, so a slider dragged or a switch thrown lands as one
 * smooth change instead of a click. Building an engine can cost a few
 * milliseconds, so it happens on the thread that brings the settings, never
 * on the playback thread; freeing a retired engine happens even later, on a
 * thread of its own.
 */

package dev.citali.lunartune.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReference

@UnstableApi
internal class JamesDspAudioProcessor : BaseAudioProcessor() {
    /**
     * What the three effects are set to. Read on the playback thread, written
     * by the service.
     */
    data class Settings(
        val soundStageEnabled: Boolean = false,
        val soundStageWidth: Float = 0.5f,
        val crossfeedEnabled: Boolean = false,
        val virtualRoomEnabled: Boolean = false,
        val virtualRoomPresetId: String = VirtualRoomPreset.DEFAULT_ID,
        val virtualRoomSize: Float = 0.6f,
        val virtualRoomDamping: Float = 0.4f,
        val virtualRoomMix: Float = 0.5f,
    ) {
        fun anyEnabled(): Boolean = soundStageEnabled || crossfeedEnabled || virtualRoomEnabled
    }

    /**
     * The character of a virtual room: the numbers the engine's room is built
     * from. The sliders move the tail length and the damping away from this
     * starting point, and the mix slider walks the dry/wet pair.
     */
    data class VirtualRoomCharacter(
        val id: String,
        val rt60Seconds: Float,
        val dampingLpfHz: Float,
        val wetDb: Float,
        val earlyWetDb: Float,
        val earlyFactor: Float,
        val earlyToLate: Float,
        val inputLpfHz: Float,
        val bassLpfHz: Float,
        val outputLpfHz: Float,
    )

    object VirtualRoomPreset {
        const val DEFAULT_ID = "music"

        val Default = VirtualRoomCharacter(
            id = DEFAULT_ID,
            rt60Seconds = 1.2f,
            dampingLpfHz = 7000f,
            wetDb = -8f,
            earlyWetDb = -9f,
            earlyFactor = 1.2f,
            earlyToLate = 0.4f,
            inputLpfHz = 18000f,
            bassLpfHz = 500f,
            outputLpfHz = 10000f,
        )

        val All = listOf(
            Default,
            VirtualRoomCharacter(
                id = "movie",
                rt60Seconds = 2.8f,
                dampingLpfHz = 8000f,
                wetDb = -7f,
                earlyWetDb = -9f,
                earlyFactor = 1.4f,
                earlyToLate = 0.4f,
                inputLpfHz = 18000f,
                bassLpfHz = 400f,
                outputLpfHz = 16000f,
            ),
            VirtualRoomCharacter(
                id = "voice",
                rt60Seconds = 0.5f,
                dampingLpfHz = 18000f,
                wetDb = -10f,
                earlyWetDb = -12f,
                earlyFactor = 0.7f,
                earlyToLate = 0.4f,
                inputLpfHz = 18000f,
                bassLpfHz = 1000f,
                outputLpfHz = 18000f,
            ),
            VirtualRoomCharacter(
                id = "club",
                rt60Seconds = 0.8f,
                dampingLpfHz = 10000f,
                wetDb = -8f,
                earlyWetDb = -8f,
                earlyFactor = 0.8f,
                earlyToLate = 0.4f,
                inputLpfHz = 18000f,
                bassLpfHz = 1000f,
                outputLpfHz = 18000f,
            ),
            VirtualRoomCharacter(
                id = "hall",
                rt60Seconds = 3.8f,
                dampingLpfHz = 9000f,
                wetDb = -8f,
                earlyWetDb = -9f,
                earlyFactor = 1.5f,
                earlyToLate = 0.4f,
                inputLpfHz = 18000f,
                bassLpfHz = 400f,
                outputLpfHz = 14000f,
            ),
            VirtualRoomCharacter(
                id = "studio",
                rt60Seconds = 0.4f,
                dampingLpfHz = 14000f,
                wetDb = -12f,
                earlyWetDb = -14f,
                earlyFactor = 0.5f,
                earlyToLate = 0.4f,
                inputLpfHz = 18000f,
                bassLpfHz = 700f,
                outputLpfHz = 17000f,
            ),
            VirtualRoomCharacter(
                id = "outdoor",
                rt60Seconds = 4.2f,
                dampingLpfHz = 5000f,
                wetDb = -14f,
                earlyWetDb = -20f,
                earlyFactor = 2.2f,
                earlyToLate = 0.4f,
                inputLpfHz = 18000f,
                bassLpfHz = 200f,
                outputLpfHz = 18000f,
            ),
        )

        fun byId(id: String): VirtualRoomCharacter = All.firstOrNull { it.id == id } ?: Default
    }

    @Volatile
    private var settings: Settings = Settings()

    private var sampleRate = 0

    // ---- engine handles ----
    // activeHandle and retiringHandle belong to the playback thread alone:
    // queueInput swaps and reads them there, and so do flush and reset, which
    // arrive on the same thread. The service thread only ever builds a fresh
    // engine and publishes it through the swap reference below, which both
    // sides touch atomically: whichever runs first wins, and nothing is lost
    // or leaked in between.
    private var activeHandle = 0L
    private var retiringHandle = 0L
    private var retireFramesLeft = 0

    /** Counts down a fade-in over the dry signal when there is no old engine to hand over from. */
    private var fadeInFramesLeft = 0

    /** The engine waiting to be swapped in, or null when nothing is waiting. Zero means bypass. */
    private val pendingSwap = AtomicReference<Long?>(null)

    /** Frames held until they fill one engine block. */
    private var pending = ShortArray(0)
    private var pendingFrames = 0

    fun updateSettings(newSettings: Settings) {
        settings = newSettings
        if (sampleRate <= 0 || !nativeAvailable) {
            // No stream is shaped yet; onConfigure builds the engine for the
            // stream that arrives with these settings already on it.
            return
        }
        val handle =
            if (newSettings.anyEnabled()) {
                buildEngine(newSettings)
            } else {
                0L
            }
        val stale = pendingSwap.getAndSet(handle)
        if (stale != null && stale != handle) {
            // A change nobody started playing: the swap it was waiting for is
            // replaced before it happened, so its engine is retired at once.
            freeLater(stale)
        }
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT || inputAudioFormat.channelCount != 2) {
            // The engine is a stereo instrument. Anything else goes through
            // untouched rather than taking the sound down with it.
            sampleRate = 0
            return AudioProcessor.AudioFormat.NOT_SET
        }
        sampleRate = inputAudioFormat.sampleRate
        releaseAll()
        if (nativeAvailable && settings.anyEnabled()) {
            activeHandle = buildEngine(settings)
        }
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val bytes = inputBuffer.remaining()
        if (bytes == 0) return
        val frames = bytes / 4
        // Claim whatever the settings thread has queued: null means nothing
        // is waiting, zero means the effects are going off.
        val next = pendingSwap.getAndSet(null)
        if (next != null && next != activeHandle) {
            if (retiringHandle != 0L) {
                // A swap landed while one was still fading out: the fade
                // in progress is already quiet, so it is cut rather than
                // chained, and only the newest change is heard easing in.
                freeNow(retiringHandle)
            }
            retiringHandle = activeHandle
            if (retiringHandle != 0L) {
                retireFramesLeft = FADE_FRAMES
                fadeInFramesLeft = 0
            } else if (next != 0L) {
                // From silence of effects straight into them: the wet
                // share eases in over the dry signal instead of jumping.
                fadeInFramesLeft = FADE_FRAMES
            }
            activeHandle = next
        }
        if (activeHandle == 0L && retiringHandle == 0L) {
            passthrough(inputBuffer)
            return
        }
        val needed = (pendingFrames + frames) * 2
        if (pending.size < needed) {
            val grown = ShortArray(maxOf(needed, pending.size * 2))
            System.arraycopy(pending, 0, grown, 0, pendingFrames * 2)
            pending = grown
        }
        inputBuffer.order(ByteOrder.nativeOrder())
        inputBuffer.asShortBuffer().get(pending, pendingFrames * 2, frames * 2)
        inputBuffer.position(inputBuffer.position() + frames * 4)
        pendingFrames += frames
        processPending(endOfStream = false)
    }

    override fun onQueueEndOfStream() {
        // Whatever the block buffer is still holding belongs to the stream
        // that is ending, so it goes out now rather than never.
        processPending(endOfStream = true)
    }

    override fun onFlush(streamMetadata: AudioProcessor.StreamMetadata) {
        // A seek leaves the old room and the old crossfeed state behind; the
        // cleanest way to empty them is a fresh engine. This runs on the
        // playback thread, which owns the handles, and the discontinuity of a
        // seek hides the rebuild.
        releaseAll()
        if (nativeAvailable && settings.anyEnabled()) {
            activeHandle = buildEngine(settings)
        }
    }

    override fun onReset() {
        releaseAll()
        pending = ShortArray(0)
        pendingFrames = 0
    }

    /** Frees every engine this processor owns. Playback thread only. */
    private fun releaseAll() {
        if (activeHandle != 0L) {
            freeNow(activeHandle)
            activeHandle = 0L
        }
        if (retiringHandle != 0L) {
            freeNow(retiringHandle)
            retiringHandle = 0L
        }
        retireFramesLeft = 0
        fadeInFramesLeft = 0
        pendingSwap.getAndSet(null)?.let { freeLater(it) }
    }

    private fun buildEngine(s: Settings): Long {
        val handle = nativeAlloc(sampleRate.toFloat(), BLOCK_SIZE)
        if (handle == 0L) return 0L
        applySettingsToNative(handle, s)
        return handle
    }

    private fun applySettingsToNative(handle: Long, s: Settings) {
        // Sound stage: half of the engine's mix range is its transparent
        // point — below it the widener pulls the image towards a phasey
        // middle, which is the muffled zone. The slider walks only the
        // widening side, from untouched at zero to the full spread at full.
        if (s.soundStageEnabled && s.soundStageWidth > 0.01f) {
            val mix = 0.5f + 0.35f * s.soundStageWidth.coerceIn(0f, 1f)
            nativeSetStereoWiden(handle, true, mix)
        } else {
            nativeSetStereoWiden(handle, false, 0f)
        }
        // Crossfeed: one shape, the engine's own "Joe0Bloggs realistic
        // surround" HRTF convolution, on or off.
        nativeSetCrossfeed(handle, s.crossfeedEnabled)
        // Virtual room: the preset gives the room its character and the
        // sliders move the tail, the damping, and the dry/wet pair from it.
        val room = virtualRoomNumbers(s)
        nativeSetVirtualRoom(
            handle,
            s.virtualRoomEnabled,
            room[0], room[1], room[2], room[3],
            room[4], room[5], room[6], room[7],
            room[8], room[9], room[10],
        )
    }

    /**
     * The room's numbers: tail length, damping filter, dry and wet levels,
     * early reflection level, how far the early reflections sit from the late
     * tail, then the input, bass, and output filters. Size stretches the tail
     * and pushes the early reflections back, damping darkens the tail, and
     * mix walks the sound from the recording to the room.
     */
    private fun virtualRoomNumbers(s: Settings): FloatArray {
        val character = VirtualRoomPreset.byId(s.virtualRoomPresetId)
        val size = s.virtualRoomSize.coerceIn(0f, 1f)
        val damping = s.virtualRoomDamping.coerceIn(0f, 1f)
        val mix = s.virtualRoomMix.coerceIn(0f, 1f)

        val rt60 = character.rt60Seconds * (0.4f + size)
        val earlyFactor = character.earlyFactor * (0.6f + 0.8f * size)
        val dampingLpf = (character.dampingLpfHz * (1.4f - damping)).coerceIn(500f, 20000f)
        val dryDb = -18f * mix
        val wetDb = character.wetDb + 9f * mix
        val earlyWetDb = character.earlyWetDb + 6f * mix

        return floatArrayOf(
            rt60,
            dampingLpf,
            dryDb,
            wetDb,
            earlyWetDb,
            earlyFactor,
            character.earlyToLate,
            1f,
            character.inputLpfHz,
            character.bassLpfHz,
            character.outputLpfHz,
        )
    }

    private fun processPending(endOfStream: Boolean) {
        val runnable = if (endOfStream) pendingFrames else (pendingFrames / BLOCK_SIZE) * BLOCK_SIZE
        if (runnable == 0) return
        val out = ShortArray(runnable * 2)
        val chunk = ShortArray(BLOCK_SIZE * 2)
        val activeOut = ShortArray(BLOCK_SIZE * 2)
        val retireOut = ShortArray(BLOCK_SIZE * 2)
        var writtenFrames = 0
        while (writtenFrames < runnable) {
            val blockFrames = minOf(BLOCK_SIZE, runnable - writtenFrames)
            System.arraycopy(pending, writtenFrames * 2, chunk, 0, blockFrames * 2)

            val sampleCount = blockFrames * 2
            val activeOk = activeHandle != 0L &&
                nativeProcess(activeHandle, chunk, activeOut, blockFrames) >= 0
            val retireOk = retiringHandle != 0L &&
                nativeProcess(retiringHandle, chunk, retireOut, blockFrames) >= 0

            // The fade walks one step per frame, so each sample of a stereo
            // block moves it half a step.
            val fadeStep = 0.5f / FADE_FRAMES

            when {
                // Both engines ran: the old one hands over to the new one
                // across the fade, its share shrinking to nothing.
                activeOk && retireOk -> {
                    var f = retireFramesLeft.coerceAtLeast(0).toFloat() / FADE_FRAMES
                    for (i in 0 until sampleCount) {
                        val blend = (retireOut[i] * f + activeOut[i] * (1f - f)).toInt()
                        out[writtenFrames * 2 + i] = blend.coerceIn(-32768, 32767).toShort()
                        f -= fadeStep
                    }
                }
                // Only the retiring engine is left: the effects are being
                // switched off, and their share fades into the dry signal.
                retireOk -> {
                    var f = retireFramesLeft.coerceAtLeast(0).toFloat() / FADE_FRAMES
                    for (i in 0 until sampleCount) {
                        val blend = (retireOut[i] * f + chunk[i] * (1f - f)).toInt()
                        out[writtenFrames * 2 + i] = blend.coerceIn(-32768, 32767).toShort()
                        f -= fadeStep
                    }
                }
                // The new engine is taking over from plain dry signal: its
                // share eases in rather than jumping in.
                activeOk && fadeInFramesLeft > 0 -> {
                    var f = 1f - fadeInFramesLeft.coerceAtLeast(0).toFloat() / FADE_FRAMES
                    for (i in 0 until sampleCount) {
                        val blend = (chunk[i] * (1f - f) + activeOut[i] * f).toInt()
                        out[writtenFrames * 2 + i] = blend.coerceIn(-32768, 32767).toShort()
                        f += fadeStep
                    }
                }
                activeOk -> System.arraycopy(activeOut, 0, out, writtenFrames * 2, sampleCount)
                else -> System.arraycopy(chunk, 0, out, writtenFrames * 2, sampleCount)
            }

            if (retiringHandle != 0L) {
                retireFramesLeft -= blockFrames
                if (retireFramesLeft <= 0) {
                    freeLater(retiringHandle)
                    retiringHandle = 0L
                    retireFramesLeft = 0
                }
            }
            if (fadeInFramesLeft > 0) {
                fadeInFramesLeft -= blockFrames
                if (fadeInFramesLeft < 0) fadeInFramesLeft = 0
            }
            writtenFrames += blockFrames
        }

        val outBuffer = replaceOutputBuffer(writtenFrames * 4)
        outBuffer.order(ByteOrder.nativeOrder())
        outBuffer.asShortBuffer().put(out, 0, writtenFrames * 2)
        outBuffer.position(writtenFrames * 4)
        outBuffer.flip()

        val leftFrames = pendingFrames - runnable
        if (leftFrames > 0) {
            System.arraycopy(
                pending,
                runnable * 2,
                pending,
                0,
                leftFrames * 2,
            )
        }
        pendingFrames = leftFrames
    }

    /** Frees an engine now; only ever called on the playback thread. */
    private fun freeNow(handle: Long) {
        if (handle != 0L) nativeFree(handle)
    }

    /** Frees an engine later, off the playback thread. */
    private fun freeLater(handle: Long) {
        if (handle != 0L) {
            freeExecutor.execute { nativeFree(handle) }
        }
    }

    private fun passthrough(inputBuffer: ByteBuffer) {
        val bytes = inputBuffer.remaining()
        val straight = replaceOutputBuffer(bytes)
        straight.put(inputBuffer)
        straight.flip()
    }

    private external fun nativeAlloc(sampleRate: Float, blockSize: Int): Long

    private external fun nativeFree(handle: Long)

    private external fun nativeSetStereoWiden(handle: Long, enabled: Boolean, mix: Float)

    private external fun nativeSetCrossfeed(handle: Long, enabled: Boolean)

    private external fun nativeSetVirtualRoom(
        handle: Long,
        enabled: Boolean,
        rt60: Float,
        dampingLpf: Float,
        dryDb: Float,
        wetDb: Float,
        earlyWetDb: Float,
        earlyFactor: Float,
        earlyToLate: Float,
        width: Float,
        inputLpf: Float,
        bassLpf: Float,
        outputLpf: Float,
    )

    private external fun nativeProcess(
        handle: Long,
        input: ShortArray,
        output: ShortArray,
        frames: Int,
    ): Int

    companion object {
        /** The engine works in fixed blocks, so the stream is fed in blocks. */
        private const val BLOCK_SIZE = 1024

        /**
         * How long a retiring engine takes to hand over, in frames — long
         * enough that a reverb tail keeps its shape under the crossfade,
         * short enough that a change feels immediate.
         */
        private const val FADE_FRAMES = 2048

        val nativeAvailable: Boolean by lazy {
            try {
                System.loadLibrary("lunartune_dsp")
                true
            } catch (_: UnsatisfiedLinkError) {
                false
            }
        }

        /** Retired engines go here to be freed without touching the playback thread. */
        private val freeExecutor =
            Executors.newSingleThreadExecutor { runnable ->
                Thread(runnable, "JamesDspEngineFree").apply { isDaemon = true }
            }
    }
}
