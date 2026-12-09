/*
 * LunarTune (2026)
 * © cognitiveshadows03 — github.com/cognitiveshadows03
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package dev.citali.lunartune.playback

/**
 * What the room the music plays in is set to.
 *
 * Every value is 0..1 apart from [preDelayMs] and [lowCutHz], which are in
 * milliseconds and hertz. The numbers describe the room, not the sound: a big
 * room with a lot of damping is a hall, a small bright one is a bathroom.
 */
data class ReverbSettings(
    val enabled: Boolean = false,
    val mix: Float = DEFAULT_MIX,
    val roomSize: Float = DEFAULT_ROOM_SIZE,
    val damping: Float = DEFAULT_DAMPING,
    val wet: Float = DEFAULT_WET,
    val dry: Float = DEFAULT_DRY,
    val width: Float = DEFAULT_WIDTH,
    val preDelayMs: Float = DEFAULT_PRE_DELAY_MS,
    val lowCutHz: Float = DEFAULT_LOW_CUT_HZ,
    val presetId: String = ReverbPresets.DEFAULT_ID,
) {
    /** The same room, but with the numbers a preset brings along. */
    fun withPreset(preset: ReverbPresets.Preset): ReverbSettings =
        ReverbSettings(
            enabled = enabled,
            mix = preset.mix,
            roomSize = preset.roomSize,
            damping = preset.damping,
            wet = preset.wet,
            dry = DEFAULT_DRY,
            width = preset.width,
            preDelayMs = preset.preDelayMs,
            lowCutHz = preset.lowCutHz,
            presetId = preset.id,
        )

    companion object {
        const val DEFAULT_MIX = 0.5f
        const val DEFAULT_ROOM_SIZE = 0.55f
        const val DEFAULT_DAMPING = 0.45f
        const val DEFAULT_WET = 0.6f
        const val DEFAULT_DRY = 1f
        const val DEFAULT_WIDTH = 1f
        const val DEFAULT_PRE_DELAY_MS = 12f
        const val DEFAULT_LOW_CUT_HZ = 180f
    }
}

/**
 * The rooms to start from.
 *
 * A preset is only a starting point: moving one of the sliders afterwards
 * leaves the room custom, and the name of the preset goes with it.
 */
object ReverbPresets {
    const val DEFAULT_ID = "room"

    class Preset(
        val id: String,
        val mix: Float,
        val roomSize: Float,
        val damping: Float,
        val wet: Float,
        val width: Float,
        val preDelayMs: Float,
        val lowCutHz: Float,
    )

    val Default =
        Preset(
            id = DEFAULT_ID,
            mix = 0.5f,
            roomSize = 0.55f,
            damping = 0.45f,
            wet = 0.6f,
            width = 1f,
            preDelayMs = 12f,
            lowCutHz = 180f,
        )

    val All =
        listOf(
            Default,
            Preset(
                id = "studio",
                mix = 0.4f,
                roomSize = 0.3f,
                damping = 0.65f,
                wet = 0.45f,
                width = 0.8f,
                preDelayMs = 5f,
                lowCutHz = 250f,
            ),
            Preset(
                id = "bathroom",
                mix = 0.5f,
                roomSize = 0.42f,
                damping = 0.05f,
                wet = 0.7f,
                width = 0.6f,
                preDelayMs = 2f,
                lowCutHz = 120f,
            ),
            Preset(
                id = "plate",
                mix = 0.45f,
                roomSize = 0.65f,
                damping = 0.1f,
                wet = 0.55f,
                width = 1f,
                preDelayMs = 0f,
                lowCutHz = 300f,
            ),
            Preset(
                id = "hall",
                mix = 0.5f,
                roomSize = 0.78f,
                damping = 0.35f,
                wet = 0.6f,
                width = 1f,
                preDelayMs = 25f,
                lowCutHz = 150f,
            ),
            Preset(
                id = "cathedral",
                mix = 0.55f,
                roomSize = 0.95f,
                damping = 0.2f,
                wet = 0.7f,
                width = 1f,
                preDelayMs = 40f,
                lowCutHz = 120f,
            ),
            Preset(
                id = "stadium",
                mix = 0.6f,
                roomSize = 0.9f,
                damping = 0.5f,
                wet = 0.65f,
                width = 1f,
                preDelayMs = 60f,
                lowCutHz = 200f,
            ),
            Preset(
                id = "dream",
                mix = 0.7f,
                roomSize = 0.93f,
                damping = 0.6f,
                wet = 0.85f,
                width = 1f,
                preDelayMs = 30f,
                lowCutHz = 300f,
            ),
        )

    fun byId(id: String): Preset? = All.firstOrNull { it.id == id }
}
