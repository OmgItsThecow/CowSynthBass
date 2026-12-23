package com.cowbass.synth.model

/**
 * 16-step funky drum backing patterns.
 * Velocities are in 0.0f..1.0f (0.0f = rest).
 */
data class DrumPattern(
    val name: String,
    val kitId: Int,
    val kick: FloatArray,
    val snare: FloatArray,
    val closedHat: FloatArray,
    val openHat: FloatArray
)

object FunkDrumPatterns {
    val all = listOf(
        DrumPattern(
            name = "Off",
            kitId = 0,
            kick = FloatArray(16),
            snare = FloatArray(16),
            closedHat = FloatArray(16),
            openHat = FloatArray(16)
        ),
        DrumPattern(
            name = "P-Funk",
            kitId = 0,
            kick      = floatArrayOf(1.0f, 0f, 0f, 0.7f, 0f, 0f, 0.9f, 0f, 0.8f, 0f, 0.9f, 0f, 0f, 0f, 0.75f, 0f),
            snare     = floatArrayOf(0f, 0f, 0f, 0f, 1.0f, 0f, 0f, 0.35f, 0f, 0.3f, 0f, 0f, 1.0f, 0f, 0f, 0.4f),
            closedHat = floatArrayOf(0.8f, 0.4f, 0.75f, 0.45f, 0.8f, 0.4f, 0.7f, 0.4f, 0.8f, 0.4f, 0.75f, 0.45f, 0.8f, 0.4f, 0f, 0.5f),
            openHat   = floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0.75f, 0f)
        ),
        DrumPattern(
            name = "Ghost",
            kitId = 1,
            kick      = floatArrayOf(1.0f, 0f, 0.65f, 0f, 0f, 0f, 0f, 0.8f, 0.9f, 0f, 0f, 0f, 0f, 0.7f, 0f, 0f),
            snare     = floatArrayOf(0f, 0.25f, 0f, 0.3f, 1.0f, 0.28f, 0f, 0.32f, 0f, 0.25f, 0f, 0.35f, 1.0f, 0f, 0.3f, 0.25f),
            closedHat = floatArrayOf(0.85f, 0.35f, 0.7f, 0.4f, 0.85f, 0.35f, 0f, 0.45f, 0.85f, 0.35f, 0.7f, 0.4f, 0.85f, 0.35f, 0.7f, 0.45f),
            openHat   = floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f, 0.65f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)
        ),
        DrumPattern(
            name = "Disco",
            kitId = 2,
            kick      = floatArrayOf(1.0f, 0f, 0f, 0f, 1.0f, 0f, 0f, 0f, 1.0f, 0f, 0f, 0f, 1.0f, 0f, 0f, 0.6f),
            snare     = floatArrayOf(0f, 0f, 0f, 0f, 1.0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 1.0f, 0f, 0f, 0f),
            closedHat = floatArrayOf(0.75f, 0.4f, 0f, 0.45f, 0.75f, 0.4f, 0f, 0.45f, 0.75f, 0.4f, 0f, 0.45f, 0.75f, 0.4f, 0f, 0.45f),
            openHat   = floatArrayOf(0f, 0f, 0.85f, 0f, 0f, 0f, 0.85f, 0f, 0f, 0f, 0.85f, 0f, 0f, 0f, 0.85f, 0f)
        ),
        DrumPattern(
            name = "Break",
            kitId = 3,
            kick      = floatArrayOf(1.0f, 0f, 0.85f, 0f, 0f, 0f, 0f, 0.75f, 0f, 0f, 0.95f, 0.6f, 0f, 0f, 0f, 0.7f),
            snare     = floatArrayOf(0f, 0f, 0f, 0.3f, 1.0f, 0f, 0.35f, 0.25f, 0f, 0.35f, 0f, 0f, 1.0f, 0.3f, 0f, 0.4f),
            closedHat = floatArrayOf(0.85f, 0.4f, 0.75f, 0.4f, 0.85f, 0.4f, 0.75f, 0.4f, 0.85f, 0.4f, 0f, 0.45f, 0.85f, 0.4f, 0.75f, 0.4f),
            openHat   = floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0.8f, 0f, 0f, 0f, 0f, 0f)
        )
    )
}
