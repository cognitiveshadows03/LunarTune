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
 */

package dev.citali.lunartune.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder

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
        val crossfeedStrength: Float = 0.5f,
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

    /** Guards every touch of the native engine, including processing. */
    private val nativeLock = Any()

    private var nativeHandle = 0L

    private var sampleRate = 0

    /** Frames held until they fill one engine block. */
    private var pending = ShortArray(0)
    private var pendingFrames = 0

    fun updateSettings(newSettings: Settings) {
        settings = newSettings
        synchronized(nativeLock) {
            if (nativeHandle != 0L) applySettingsToNative(newSettings)
        }
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT || inputAudioFormat.channelCount != 2) {
            // The engine is a stereo instrument. Anything else goes through
            // untouched rather than taking the sound down with it.
            return AudioProcessor.AudioFormat.NOT_SET
        }
        sampleRate = inputAudioFormat.sampleRate
        synchronized(nativeLock) {
            releaseNativeLocked()
            if (nativeAvailable) {
                nativeHandle = nativeAlloc(sampleRate.toFloat(), BLOCK_SIZE)
            }
            if (nativeHandle != 0L) applySettingsToNative(settings)
        }
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val bytes = inputBuffer.remaining()
        if (bytes == 0) return
        val frames = bytes / 4
        if (nativeHandle == 0L || !settings.anyEnabled()) {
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
        // cleanest way to empty them is a fresh engine.
        synchronized(nativeLock) {
            releaseNativeLocked()
            if (nativeAvailable && sampleRate > 0) {
                nativeHandle = nativeAlloc(sampleRate.toFloat(), BLOCK_SIZE)
            }
            if (nativeHandle != 0L) applySettingsToNative(settings)
        }
    }

    override fun onReset() {
        synchronized(nativeLock) {
            releaseNativeLocked()
        }
        pending = ShortArray(0)
        pendingFrames = 0
    }

    private fun releaseNativeLocked() {
        if (nativeHandle != 0L) {
            nativeFree(nativeHandle)
            nativeHandle = 0L
        }
    }

    private fun applySettingsToNative(s: Settings) {
        val handle = nativeHandle
        if (handle == 0L) return
        // Sound stage: the slider is the engine's own mix, from untouched to
        // the full spread it detects per band.
        nativeSetStereoWiden(handle, s.soundStageEnabled, s.soundStageWidth.coerceIn(0f, 1f))
        // Crossfeed: the classic BS2B blend, from a whisper of the far channel
        // to the level the headphone crowd calls strong.
        nativeSetCrossfeed(handle, s.crossfeedEnabled, s.crossfeedStrength.coerceIn(0f, 1f))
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
        var writtenFrames = 0
        while (writtenFrames < runnable) {
            val blockFrames = minOf(BLOCK_SIZE, runnable - writtenFrames)
            System.arraycopy(
                pending,
                writtenFrames * 2,
                chunk,
                0,
                blockFrames * 2,
            )
            var processed = -1
            synchronized(nativeLock) {
                if (nativeHandle != 0L) {
                    processed = nativeProcess(nativeHandle, chunk, chunk, blockFrames)
                }
            }
            if (processed < 0) {
                System.arraycopy(pending, writtenFrames * 2, out, writtenFrames * 2, blockFrames * 2)
            } else {
                System.arraycopy(chunk, 0, out, writtenFrames * 2, blockFrames * 2)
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

    private fun passthrough(inputBuffer: ByteBuffer) {
        val bytes = inputBuffer.remaining()
        val straight = replaceOutputBuffer(bytes)
        straight.put(inputBuffer)
        straight.flip()
    }

    private external fun nativeAlloc(sampleRate: Float, blockSize: Int): Long

    private external fun nativeFree(handle: Long)

    private external fun nativeSetStereoWiden(handle: Long, enabled: Boolean, width: Float)

    private external fun nativeSetCrossfeed(handle: Long, enabled: Boolean, strength: Float)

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

        val nativeAvailable: Boolean by lazy {
            try {
                System.loadLibrary("lunartune_dsp")
                true
            } catch (_: UnsatisfiedLinkError) {
                false
            }
        }
    }
}
