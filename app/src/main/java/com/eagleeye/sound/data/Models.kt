package com.eagleeye.sound.data

import kotlin.math.roundToInt

enum class EqPreset(val label: String, val bass: Int, val mid: Int, val treble: Int) {
    SIGNATURE("Signature", 0, 0, 0),
    MOVIE("Movie", 1, 0, 1),
    VOCAL("Vocal", -1, 2, 0),
    BASS("Bass", 2, 0, -1),
    CHILL("Chill", -1, 0, -1),
}

enum class LightPattern(val id: Int, val label: String) {
    ROCK(1, "Rock"), NEON(2, "Neon"), CLUB(3, "Club"), FLOW(4, "Flow"),
    RIPPLE(5, "Ripple"), CROSS(6, "Cross"), FLASH(7, "Flash"), LOOP(9, "Loop"),
    BOUNCE(10, "Bounce"), TRIM(11, "Trim"), SWITCH(12, "Switch"), FREEZE(13, "Freeze"),
}

enum class DjSound(val id: Int, val label: String) {
    HORN(1, "Air Horn"), APPLAUSE(2, "Applause"),
    SCRATCH_1(3, "Scratch 1"), SCRATCH_2(4, "Scratch 2"), SCRATCH_3(5, "Scratch 3"),
    DOG(6, "Bark"), LIKE(7, "Like"), BOO(8, "Boo"), READY(9, "Ready"),
    DISCO(10, "Disco"), GAME(13, "Game"), PARTY(14, "Party"),
    HEY(15, "Hey"), HANDS_UP(16, "Hands Up"), COUNT(17, "1 2 3"), LETS_GO(19, "Let's Go"),
}

/** Everything a scene or a saved preset changes. */
data class SoundSetup(
    val volume: Int = 12,
    val bass: Int = 0,
    val eq: EqPreset = EqPreset.SIGNATURE,
    val lightsOn: Boolean = true,
    val pattern: LightPattern = LightPattern.NEON,
    val color: Int = 0xFFFFFF,
)

data class Preset(val name: String, val setup: SoundSetup)

val SCENES = listOf(
    Preset("Party Mode", SoundSetup(24, 2, EqPreset.BASS, true, LightPattern.CLUB, 0xFF1744)),
    Preset("Chill Vibes", SoundSetup(10, 1, EqPreset.CHILL, true, LightPattern.FLOW, 0x00B0FF)),
    Preset("Movie Night", SoundSetup(16, 1, EqPreset.MOVIE, false, LightPattern.FREEZE, 0xFF9100)),
    Preset("Night Drive", SoundSetup(18, 2, EqPreset.SIGNATURE, true, LightPattern.TRIM, 0xFFFFFF)),
)

/**
 * Balance for two speakers. balance -1 = only A, 0 = both equal, +1 = only B.
 * Returns the volume for A and for B.
 */
fun balancedVolumes(master: Int, balance: Float): Pair<Int, Int> {
    val b = balance.coerceIn(-1f, 1f)
    val a = (master * (1f - maxOf(0f, b))).roundToInt()
    val other = (master * (1f + minOf(0f, b))).roundToInt()
    return a to other
}
