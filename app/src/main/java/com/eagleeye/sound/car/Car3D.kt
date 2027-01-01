package com.eagleeye.sound.car

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * A small 3D engine for one stylised sedan. Pure Kotlin, no libraries.
 * x = length (front is +), y = up, z = width.
 */

data class V(val x: Float, val y: Float, val z: Float) {
    operator fun plus(o: V) = V(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: V) = V(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Float) = V(x * s, y * s, z * s)
    infix fun dot(o: V) = x * o.x + y * o.y + z * o.z
    infix fun cross(o: V) = V(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)
    fun unit(): V {
        val l = sqrt(this dot this)
        return if (l < 1e-6f) V(0f, 1f, 0f) else this * (1f / l)
    }
}

enum class Surface { PAINT, GLASS, DARK, CHROME, TYRE, HEADLIGHT, EYE, TAIL, FLOOR, ROOF, RIM, AMBER, FOG, SMOKE, PLATE, BLUE, INK }

/** What the driver customised. */
data class CarStyle(
    val paint: Int = 0xF4F6F9,
    val rim: Int = 0xB9C0CA,
    /** [STOCK], [MILD] or [SPORT]. */
    val kit: Int = MILD,
    /** Number plate text. Typed by the owner and kept on the phone only. */
    val plate: String = "",
    val blackRoof: Boolean = false,
) {
    companion object {
        const val STOCK = 0
        const val MILD = 1
        const val SPORT = 2
    }
}

class Face(val points: List<V>, val surface: Surface)

class CarLook(
    val style: CarStyle = CarStyle(),
    /** Headlight colour, or null when the lights are off. */
    val glow: Int? = null,
    /** 0..1, brightens the tail lights (pulses while music plays). */
    val tail: Float = 0f,
    /** Wheel angle in radians. */
    val spin: Float = 0f,
)

object CarModel {
    // x, top of body, half width, bottom
    private val profile = arrayOf(
        floatArrayOf(-222f, 86f, 66f, 46f), floatArrayOf(-210f, 98f, 78f, 36f),
        floatArrayOf(-160f, 101f, 83f, 30f), floatArrayOf(-80f, 99f, 84f, 28f),
        floatArrayOf(0f, 95f, 85f, 28f), floatArrayOf(90f, 90f, 85f, 28f),
        floatArrayOf(150f, 83f, 83f, 30f), floatArrayOf(195f, 75f, 78f, 31f),
        floatArrayOf(214f, 71f, 73f, 31f), floatArrayOf(222f, 68f, 68f, 33f),
    )
    const val AXLE = 137f
    private const val WHEEL_R = 34f
    private const val ARCH_R = 40f

    private fun at(x: Float, column: Int): Float {
        if (x <= profile.first()[0]) return profile.first()[column]
        for (i in 1 until profile.size) {
            val a = profile[i - 1]
            val b = profile[i]
            if (x <= b[0]) return a[column] + (b[column] - a[column]) * (x - a[0]) / (b[0] - a[0])
        }
        return profile.last()[column]
    }

    private fun bottom(x: Float): Float {
        val base = at(x, 3)
        val d = min(abs(x - AXLE), abs(x + AXLE))
        return if (d < ARCH_R) max(base, WHEEL_R + sqrt(ARCH_R * ARCH_R - d * d)) else base
    }

    /** Cross-section of the lower body, from the right sill over the top to the left sill. */
    private fun section(x: Float): List<V> {
        val top = at(x, 1)
        val w = at(x, 2)
        val low = bottom(x)
        val mid = max(low + 2f, top - 24f)
        return listOf(
            V(x, low, w * .95f), V(x, mid, w), V(x, top - 6f, w * .95f), V(x, top, w * .76f),
            V(x, top + 3f, 0f),
            V(x, top, -w * .76f), V(x, top - 6f, -w * .95f), V(x, mid, -w), V(x, low, -w * .95f),
        )
    }

    // 5 x 7 letters, one number per row, bit 4 is the left column.
    private val font: Map<Char, IntArray> by lazy { mapOf(
        'A' to "14,17,17,31,17,17,17", 'B' to "30,17,17,30,17,17,30", 'C' to "14,17,16,16,16,17,14",
        'D' to "30,17,17,17,17,17,30", 'E' to "31,16,16,30,16,16,31", 'F' to "31,16,16,30,16,16,16",
        'G' to "14,17,16,23,17,17,14", 'H' to "17,17,17,31,17,17,17", 'I' to "14,4,4,4,4,4,14",
        'J' to "7,2,2,2,2,18,12", 'K' to "17,18,20,24,20,18,17", 'L' to "16,16,16,16,16,16,31",
        'M' to "17,27,21,21,17,17,17", 'N' to "17,25,21,19,17,17,17", 'O' to "14,17,17,17,17,17,14",
        'P' to "30,17,17,30,16,16,16", 'Q' to "14,17,17,17,21,18,13", 'R' to "30,17,17,30,20,18,17",
        'S' to "15,16,16,14,1,1,30", 'T' to "31,4,4,4,4,4,4", 'U' to "17,17,17,17,17,17,14",
        'V' to "17,17,17,17,17,10,4", 'W' to "17,17,17,21,21,21,10", 'X' to "17,17,10,4,10,17,17",
        'Y' to "17,17,10,4,4,4,4", 'Z' to "31,1,2,4,8,16,31", '0' to "14,17,19,21,25,17,14",
        '1' to "4,12,4,4,4,4,14", '2' to "14,17,1,2,4,8,31", '3' to "31,2,4,2,1,17,14",
        '4' to "2,6,10,18,31,2,2", '5' to "31,16,30,1,1,17,14", '6' to "6,8,16,30,17,17,14",
        '7' to "31,1,2,4,8,8,8", '8' to "14,17,17,14,17,17,14", '9' to "14,17,17,15,1,2,12",
        '-' to "0,0,0,31,0,0,0",
    ).mapValues { (_, rows) -> rows.split(",").map { it.toInt() }.toIntArray() } }

    private val shell: List<Face> = build()

    private fun MutableList<Face>.quad(a: V, b: V, c: V, d: V, s: Surface) = add(Face(listOf(a, b, c, d), s))

    private fun MutableList<Face>.both(surface: Surface, vararg p: V) {
        add(Face(p.toList(), surface))
        add(Face(p.map { V(it.x, it.y, -it.z) }, surface))
    }

    private fun build(): List<Face> {
        val faces = mutableListOf<Face>()

        // Lower body
        val xs = sortedSetOf<Float>()
        var x = -222f
        while (x < 222f) { xs.add(x); x += 12f }
        profile.forEach { xs.add(it[0]) }
        listOf(-AXLE, AXLE).forEach { axle ->
            listOf(-40f, -37f, -30f, -20f, -10f, 0f, 10f, 20f, 30f, 37f, 40f).forEach { xs.add(axle + it) }
        }
        val sections = xs.map { section(it) }
        for (i in 1 until sections.size) {
            val a = sections[i - 1]
            val b = sections[i]
            for (j in 0 until a.size - 1) faces.quad(a[j], b[j], b[j + 1], a[j + 1], Surface.PAINT)
            faces.quad(a.first(), b.first(), b.last(), a.last(), Surface.DARK) // underside
        }
        faces.add(Face(sections.first(), Surface.PAINT))
        faces.add(Face(sections.last(), Surface.PAINT))

        cabin(faces)
        details(faces)
        return faces
    }

    private fun cabin(faces: MutableList<Face>) {
        // x, roof height, half width at the roof, half width at the base
        val rows = arrayOf(
            floatArrayOf(108f, 90f, 70f, 74f), floatArrayOf(76f, 114f, 66f, 75f),
            floatArrayOf(38f, 139f, 61f, 76f), floatArrayOf(5f, 146f, 61f, 76f),
            floatArrayOf(-8f, 147f, 61f, 76f), floatArrayOf(-45f, 146f, 61f, 76f),
            floatArrayOf(-80f, 139f, 60f, 76f), floatArrayOf(-112f, 122f, 64f, 75f),
            floatArrayOf(-148f, 102f, 69f, 72f),
        )
        for (i in 1 until rows.size) {
            val a = rows[i - 1]
            val b = rows[i]
            fun base(r: FloatArray, side: Float) = V(r[0], at(r[0], 1) - 2f, r[3] * side)
            fun roof(r: FloatArray, side: Float) = V(r[0], r[1], r[2] * side)
            fun rail(r: FloatArray, side: Float) = base(r, side) + (roof(r, side) - base(r, side)) * .84f
            fun crown(r: FloatArray) = V(r[0], r[1] + 4f, 0f)
            val screen = a[0] > 40f || b[0] < -75f
            val pillar = (a[0] == 5f) || b[0] < -110f // B and C pillars
            listOf(1f, -1f).forEach { s ->
                faces.quad(base(a, s), base(b, s), rail(b, s), rail(a, s), if (pillar) Surface.PAINT else Surface.GLASS)
                faces.quad(rail(a, s), rail(b, s), roof(b, s), roof(a, s), Surface.ROOF)
                faces.quad(roof(a, s), roof(b, s), crown(b), crown(a), if (screen) Surface.GLASS else Surface.ROOF)
            }
        }
    }

    /** A small flat shape on the nose (dir = 1) or the tail (dir = -1). Bigger layer sits on top. */
    private fun MutableList<Face>.panel(dir: Float, layer: Int, s: Surface, vararg zy: Float) {
        val x = dir * (222.6f + layer * .5f)
        add(Face((0 until zy.size / 2).map { V(x, zy[it * 2 + 1], zy[it * 2]) }, s))
    }

    private fun MutableList<Face>.disc(dir: Float, layer: Int, s: Surface, z: Float, y: Float, r: Float) {
        val x = dir * (222.6f + layer * .5f)
        add(Face((0 until 12).map { V(x, y + r * sin(it * PI.toFloat() / 6), z + r * cos(it * PI.toFloat() / 6)) }, s))
    }

    /** The H badge. */
    private fun MutableList<Face>.badge(dir: Float, y: Float) {
        panel(dir, 2, Surface.CHROME, -7f, y - 6f, 7f, y - 6f, 8f, y + 6f, -8f, y + 6f)
        panel(dir, 3, Surface.DARK, -5.5f, y - 4.5f, 5.5f, y - 4.5f, 6.3f, y + 4.5f, -6.3f, y + 4.5f)
        listOf(-3.6f, 3.6f).forEach { z ->
            panel(dir, 4, Surface.CHROME, z - 1.2f, y - 4.5f, z + 1.2f, y - 4.5f, z + 1.2f, y + 4.5f, z - 1.2f, y + 4.5f)
        }
        panel(dir, 5, Surface.CHROME, -3.6f, y - 1f, 3.6f, y - 1f, 3.6f, y + 1f, -3.6f, y + 1f)
    }

    private fun details(f: MutableList<Face>) {
        // Front: chrome bar over a body-colour grille with two slats
        f.panel(1f, 1, Surface.CHROME, -30f, 64f, 30f, 64f, 31f, 67.5f, -31f, 67.5f)
        f.panel(1f, 1, Surface.DARK, -28f, 60f, 28f, 60f, 29f, 63f, -29f, 63f)
        f.panel(1f, 1, Surface.DARK, -23f, 53f, 23f, 53f, 26f, 55.5f, -26f, 55.5f)
        f.badge(1f, 58.5f)
        // Clear headlights with two round lamps and an amber corner
        listOf(1f, -1f).forEach { s ->
            f.panel(1f, 1, Surface.HEADLIGHT, 32f * s, 53f, 60f * s, 54f, 68f * s, 61f, 66f * s, 68f, 33f * s, 64f)
            f.disc(1f, 2, Surface.CHROME, 53f * s, 60.5f, 6.2f)
            f.disc(1f, 3, Surface.EYE, 53f * s, 60.5f, 4.4f)
            f.disc(1f, 2, Surface.CHROME, 40f * s, 59.5f, 4.6f)
            f.disc(1f, 3, Surface.EYE, 40f * s, 59.5f, 3f)
            f.panel(1f, 4, Surface.AMBER, 61f * s, 60f, 66f * s, 62f, 65f * s, 66f, 60f * s, 65f)
            // Fog lamps
            f.panel(1f, 1, Surface.DARK, 40f * s, 35f, 63f * s, 38f, 62f * s, 47f, 38f * s, 45f)
            f.panel(1f, 2, Surface.FOG, 43f * s, 38f, 59f * s, 40f, 58f * s, 45f, 42f * s, 43f)
        }
        f.both(Surface.HEADLIGHT, V(223f, 68f, 66f), V(223f, 61f, 68f), V(212f, 62f, 75.5f), V(194f, 72f, 79.5f))
        // Lower intake and front lip
        f.panel(1f, 1, Surface.DARK, -34f, 34f, 34f, 34f, 37f, 40f, -37f, 40f)
        f.both(Surface.DARK, V(223f, 33.5f, 66f), V(223f, 35f, 66f), V(178f, 31f, 83f), V(178f, 29.5f, 83f))

        // Rear: red lamps with a smoked lower half, chrome strip, badges
        listOf(1f, -1f).forEach { s ->
            f.panel(-1f, 1, Surface.TAIL, 35f * s, 74f, 64f * s, 74f, 66f * s, 87f, 34f * s, 85f)
            f.panel(-1f, 1, Surface.SMOKE, 36f * s, 62f, 62f * s, 63f, 64f * s, 74f, 35f * s, 74f)
            f.disc(-1f, 2, Surface.SMOKE, 43f * s, 79.5f, 5.8f)
            f.disc(-1f, 3, Surface.TAIL, 43f * s, 79.5f, 4.2f)
            f.disc(-1f, 2, Surface.SMOKE, 55f * s, 80f, 5.8f)
            f.disc(-1f, 3, Surface.TAIL, 55f * s, 80f, 4.2f)
        }
        f.badge(-1f, 83f)
        f.panel(-1f, 1, Surface.CHROME, -30f, 73f, 30f, 73f, 31f, 77f, -31f, 77f)
        f.panel(-1f, 1, Surface.DARK, -56f, 47f, 56f, 47f, 54f, 49f, -54f, 49f)
        word(f, "CIVIC", V(-223.6f, 58f, 34f), V(0f, 0f, 1f), V(0f, -1f, 0f), .95f, Surface.INK)
        word(f, "VTI", V(-223.6f, 58f, -50f), V(0f, 0f, 1f), V(0f, -1f, 0f), .95f, Surface.INK)
        // Rear window sticker
        word(f, "CIVIC", V(-92f, 137.5f, -14f), V(0f, 0f, 1f), V(-.88f, -.47f, 0f), .95f, Surface.PLATE)
        // Exhaust
        tube(f, V(-200f, 31f, -48f), V(-228f, 31f, -48f), 4.5f)

        // Door seams, handles and side mouldings
        listOf(86f, -6f, -92f).forEach { x ->
            f.both(Surface.DARK, V(x, 40f, 86.5f), V(x + 1.8f, 40f, 86.5f), V(x + 1.8f, 82f, 85f), V(x, 82f, 85f))
        }
        listOf(14f, -74f).forEach { x ->
            f.both(Surface.CHROME, V(x, 78f, 87f), V(x + 18f, 78f, 87f), V(x + 18f, 74f, 87f), V(x, 74f, 87f))
        }
        f.both(Surface.PAINT, V(-96f, 57f, 87.5f), V(92f, 57f, 87.5f), V(92f, 63f, 87.5f), V(-96f, 63f, 87.5f))
        f.both(Surface.SMOKE, V(-96f, 55.5f, 87.4f), V(92f, 55.5f, 87.4f), V(92f, 57f, 87.4f), V(-96f, 57f, 87.4f))
        // Side markers: amber in front, red at the back
        f.both(Surface.AMBER, V(103f, 66f, 87f), V(113f, 66f, 87f), V(113f, 71f, 87f), V(103f, 71f, 87f))
        f.both(Surface.TAIL, V(-196f, 56f, 84f), V(-183f, 56f, 85f), V(-183f, 61f, 85f), V(-196f, 61f, 84f))
        // Black mud flaps behind each wheel
        listOf(AXLE, -AXLE).forEach { axle ->
            f.both(Surface.DARK, V(axle - 39f, 42f, 87.5f), V(axle - 45f, 42f, 87.5f), V(axle - 48f, 17f, 87.5f), V(axle - 39f, 17f, 87.5f))
        }
        // Mirrors
        listOf(1f, -1f).forEach { s ->
            val p = listOf(V(92f, 92f, 78f * s), V(80f, 92f, 101f * s), V(80f, 107f, 101f * s), V(90f, 106f, 80f * s))
            val q = p.map { it + V(-10f, 0f, 0f) }
            f.add(Face(p, Surface.PAINT))
            f.add(Face(q, Surface.GLASS))
            for (i in p.indices) {
                val j = (i + 1) % p.size
                f.quad(p[i], p[j], q[j], q[i], Surface.PAINT)
            }
        }
    }

    /** Writes text on a flat surface: [at] is the top left, [right] and [down] are unit vectors. */
    private fun word(f: MutableList<Face>, text: String, at: V, right: V, down: V, cell: Float, s: Surface) {
        text.uppercase().forEachIndexed { i, c ->
            val rows = font[c] ?: return@forEachIndexed
            for (r in 0 until 7) for (col in 0 until 5) {
                if (rows[r] and (16 shr col) == 0) continue
                val p = at + right * ((i * 6 + col) * cell) + down * (r * cell)
                f.quad(p, p + right * cell, p + right * cell + down * cell, p + down * cell, s)
            }
        }
    }

    private fun plates(text: String): List<Face> {
        val f = mutableListOf<Face>()
        val shown = text.trim().uppercase().take(8)
        listOf(Triple(1f, 51.5f, 37.5f), Triple(-1f, 72f, 58f)).forEach { (dir, top, low) ->
            f.panel(dir, 6, Surface.DARK, -27f, low - 1.2f, 27f, low - 1.2f, 27f, top + 1.2f, -27f, top + 1.2f)
            f.panel(dir, 7, Surface.PLATE, -26f, low, 26f, low, 26f, top, -26f, top)
            // Blue strip on the reader's left
            val left = if (dir > 0) 26f else -26f
            val inner = if (dir > 0) 18f else -18f
            f.panel(dir, 8, Surface.BLUE, left, low, inner, low, inner, top, left, top)
            if (shown.isNotEmpty()) {
                val cell = min(1.25f, 41f / (shown.length * 6 - 1))
                val wide = (shown.length * 6 - 1) * cell
                // Centre of the white area, mirrored for the front so it reads the right way
                val right = V(0f, 0f, -dir)
                val start = V(dir * 227.2f, (top + low) / 2f + 3.5f * cell, -4f * dir) - right * (wide / 2f)
                word(f, shown, start, right, V(0f, -1f, 0f), cell, Surface.INK)
            }
        }
        return f
    }

    private fun tube(f: MutableList<Face>, a: V, b: V, r: Float) {
        fun ring(c: V, i: Int) = c + V(0f, r * sin(i * PI.toFloat() / 5), r * cos(i * PI.toFloat() / 5))
        for (i in 0 until 10) f.quad(ring(a, i), ring(b, i), ring(b, i + 1), ring(a, i + 1), Surface.CHROME)
        f.add(Face((0 until 10).map { ring(b, it) }, Surface.DARK))
    }

    private fun wheels(spin: Float): List<Face> {
        val faces = mutableListOf<Face>()
        val steps = 28
        fun ring(x: Float, r: Float, z: Float, angle: Float) =
            V(x + r * cos(angle), WHEEL_R + r * sin(angle), z)
        listOf(AXLE, -AXLE).forEach { x ->
            listOf(1f, -1f).forEach { s ->
                val outer = 87f * s
                val inner = 58f * s
                for (i in 0 until steps) {
                    val a = (2 * PI * i / steps).toFloat()
                    val b = (2 * PI * (i + 1) / steps).toFloat()
                    faces.quad(ring(x, WHEEL_R, outer, a), ring(x, WHEEL_R, outer, b), ring(x, WHEEL_R, inner, b), ring(x, WHEEL_R, inner, a), Surface.TYRE)
                    faces.quad(ring(x, WHEEL_R, outer, a), ring(x, WHEEL_R, outer, b), ring(x, 25f, outer, b), ring(x, 25f, outer, a), Surface.TYRE)
                    faces.quad(ring(x, 25f, outer, a), ring(x, 25f, outer, b), ring(x, 22f, outer, b), ring(x, 22f, outer, a), Surface.RIM)
                    faces.add(Face(listOf(V(x, WHEEL_R, outer - 4f * s), ring(x, 22f, outer - 4f * s, a), ring(x, 22f, outer - 4f * s, b)), Surface.DARK))
                }
                // Seven spokes, like the real alloys
                for (k in 0 until 7) {
                    val a = -spin + (2 * PI * k / 7).toFloat()
                    val z = outer + .6f * s
                    faces.quad(ring(x, 6f, z, a - .42f), ring(x, 23f, z, a - .16f), ring(x, 23f, z, a + .16f), ring(x, 6f, z, a + .42f), Surface.RIM)
                }
                faces.add(Face((0 until 12).map { ring(x, 7.5f, outer + 1.2f * s, it * PI.toFloat() / 6) }, Surface.RIM))
                faces.add(Face((0 until 10).map { ring(x, 2.8f, outer + 1.8f * s, it * PI.toFloat() / 5) }, Surface.DARK))
            }
        }
        return faces
    }

    /** Dark rain visors along the top of the side windows. */
    private val visors: List<Face> = mutableListOf<Face>().apply {
        val edge = listOf(V(70f, 111f, 73f), V(38f, 131f, 70f), V(5f, 138f, 70f), V(-45f, 138.5f, 70f), V(-80f, 132f, 69f), V(-108f, 118f, 72f))
        for (i in 1 until edge.size) {
            val a = edge[i - 1]
            val b = edge[i]
            both(Surface.SMOKE, a, b, b + V(0f, -6.5f, 2f), a + V(0f, -6.5f, 2f))
        }
    }

    /** A flat wing with a dark underside and two legs. */
    private fun wing(front: Float, back: Float, y: Float, base: Float, half: Float, legs: Float): List<Face> = mutableListOf<Face>().apply {
        val top = listOf(V(back, y + 2f, -half), V(back, y + 2f, half), V(front, y, half), V(front, y, -half))
        val under = top.map { it + V(0f, -4f, 0f) }
        add(Face(top, Surface.PAINT))
        add(Face(under, Surface.DARK))
        for (i in top.indices) {
            val j = (i + 1) % top.size
            quad(top[i], top[j], under[j], under[i], Surface.PAINT)
        }
        if (legs > 0f) both(Surface.PAINT, V(back + 2f, base, legs), V(front - 2f, base, legs), V(front - 5f, y - 3f, legs), V(back + 2f, y - 2f, legs))
    }

    /** The small boot lip the car left the showroom with. */
    private val stockLip = wing(-196f, -214f, 100f, 96f, 70f, 0f) +
        mutableListOf<Face>().apply { both(Surface.PAINT, V(-214f, 98f, 70f), V(-196f, 100f, 70f), V(-214f, 94f, 70f)) }

    private val mildKit: List<Face> = wing(-194f, -218f, 108f, 98f, 72f, 60f) + mutableListOf<Face>().apply {
        both(Surface.PAINT, V(-94f, 33f, 88f), V(94f, 33f, 88f), V(90f, 22f, 90f), V(-90f, 22f, 90f))
        add(Face(listOf(V(223f, 35f, -62f), V(223f, 35f, 62f), V(230f, 25f, 58f), V(230f, 25f, -58f)), Surface.PAINT))
        add(Face(listOf(V(230f, 25f, -58f), V(230f, 25f, 58f), V(210f, 25f, 62f), V(210f, 25f, -62f)), Surface.DARK))
        both(Surface.PAINT, V(223f, 35f, 62f), V(230f, 25f, 58f), V(178f, 23f, 84f), V(178f, 31f, 84f))
        add(Face(listOf(V(-224f, 46f, -58f), V(-224f, 46f, 58f), V(-216f, 32f, 54f), V(-216f, 32f, -54f)), Surface.DARK))
    }

    private val sportKit: List<Face> = wing(-190f, -222f, 124f, 98f, 82f, 56f) + mutableListOf<Face>().apply {
        both(Surface.PAINT, V(-96f, 35f, 89f), V(96f, 35f, 89f), V(92f, 21f, 93f), V(-92f, 21f, 93f))
        both(Surface.DARK, V(-92f, 21f, 93f), V(92f, 21f, 93f), V(90f, 16f, 93f), V(-90f, 16f, 93f))
        add(Face(listOf(V(223f, 36f, -66f), V(223f, 36f, 66f), V(234f, 23f, 62f), V(234f, 23f, -62f)), Surface.PAINT))
        add(Face(listOf(V(234f, 23f, -62f), V(234f, 23f, 62f), V(244f, 19f, 60f), V(244f, 19f, -60f)), Surface.DARK))
        both(Surface.PAINT, V(223f, 36f, 66f), V(234f, 23f, 62f), V(176f, 20f, 86f), V(176f, 33f, 86f))
        add(Face(listOf(V(-224f, 47f, -62f), V(-224f, 47f, 62f), V(-218f, 26f, 58f), V(-218f, 26f, -58f)), Surface.DARK))
        listOf(-22f, 0f, 22f).forEach { z ->
            add(Face(listOf(V(-224f, 40f, z), V(-232f, 24f, z), V(-212f, 26f, z)), Surface.SMOKE))
        }
        tube(this, V(-200f, 31f, 40f), V(-230f, 31f, 40f), 5f)
        tube(this, V(-200f, 31f, 52f), V(-230f, 31f, 52f), 5f)
    }

    private fun floor(): List<Face> = (0 until 40).map { i ->
        val a = (2 * PI * i / 40).toFloat()
        val b = (2 * PI * (i + 1) / 40).toFloat()
        Face(listOf(V(0f, -1f, 0f), V(245f * cos(a), -1f, 125f * sin(a)), V(245f * cos(b), -1f, 125f * sin(b))), Surface.FLOOR)
    }

    fun faces(spin: Float, style: CarStyle): List<Face> {
        val extras = when (style.kit) {
            CarStyle.SPORT -> sportKit
            CarStyle.MILD -> mildKit
            else -> stockLip
        }
        return floor() + shell + visors + wheels(spin) + plates(style.plate) + extras
    }

    /** Points where the headlight glow is drawn. */
    val lamps = listOf(V(226f, 60f, 52f), V(226f, 60f, -52f))
}

class CarRenderer(private val width: Int, private val height: Int) {
    private val depth = FloatArray(width * height)
    val pixels = IntArray(width * height) // ARGB, transparent background

    private class Camera(yaw: Float, pitch: Float, zoom: Float, val width: Int, val height: Int) {
        private val a = yaw * (PI.toFloat() / 180f)
        private val b = pitch * (PI.toFloat() / 180f)

        /** Direction from the car to the eye. yaw 0 looks at the front. */
        val eye = V(cos(b) * cos(a), sin(b), cos(b) * sin(a))
        val right = V(sin(a), 0f, -cos(a))
        val up = eye cross right
        private val target = V(0f, 68f, 0f)
        private val distance = 1300f
        private val focal = min(width / 540f, height / 300f) * distance * zoom

        /** Screen x, screen y, and 1/distance (bigger is nearer). */
        fun project(p: V): V {
            val q = p - target
            val d = distance - (q dot eye)
            return V(width / 2f + (q dot right) * focal / d, height / 2f - (q dot up) * focal / d, 1f / d)
        }
    }

    private val light = V(.45f, .85f, .3f).unit()

    fun render(yaw: Float, pitch: Float, zoom: Float, look: CarLook): IntArray {
        pixels.fill(0)
        depth.fill(0f)
        val camera = Camera(yaw, pitch, zoom, width, height)
        val faces = CarModel.faces(look.spin, look.style)
        val normals = faces.map { ((it.points[1] - it.points[0]) cross (it.points[2] - it.points[0])).unit().let { n ->
            if (n == V(0f, 1f, 0f) && it.points.size > 3) ((it.points[2] - it.points[0]) cross (it.points[3] - it.points[0])).unit() else n
        } }

        // Average normals of neighbouring paint faces so the body looks smooth.
        val shared = HashMap<V, MutableList<V>>()
        faces.forEachIndexed { i, face ->
            if (face.surface == Surface.PAINT || face.surface == Surface.ROOF || face.surface == Surface.TYRE) {
                face.points.forEach { shared.getOrPut(it) { mutableListOf() }.add(normals[i]) }
            }
        }

        faces.forEachIndexed { i, face ->
            var flat = normals[i]
            if (flat dot camera.eye < 0f) flat = flat * -1f // light both sides
            val colors = face.points.map { p ->
                var n = flat
                shared[p]?.let { list ->
                    var sum = V(0f, 0f, 0f)
                    list.forEach { other ->
                        val d = other dot flat
                        if (abs(d) > .72f) sum += if (d > 0) other else other * -1f
                    }
                    if (sum dot sum > 0f) n = sum.unit()
                }
                shade(face.surface, n, camera.eye, look)
            }
            val screen = face.points.map(camera::project)
            for (k in 1 until screen.size - 1) {
                triangle(screen[0], screen[k], screen[k + 1], colors[0], colors[k], colors[k + 1], face.surface == Surface.FLOOR)
            }
        }

        look.glow?.let { color ->
            if (camera.eye.x > .05f) {
                val strength = min(1f, camera.eye.x * 1.6f)
                CarModel.lamps.forEach { glow(camera.project(it), color, strength) }
            }
        }
        return pixels
    }

    private fun shade(surface: Surface, n: V, eye: V, look: CarLook): Int {
        val diffuse = max(0f, n dot light)
        val half = (light + eye).unit()
        val shine = max(0f, n dot half)
        fun lit(color: Int, ambient: Float, power: Float, spec: Float): Int {
            val k = ambient + (1f - ambient) * diffuse
            val s = shine.pow(power) * spec * 255f
            fun channel(shift: Int) = min(255f, ((color shr shift) and 0xFF) * k + s).toInt()
            return argb(255, channel(16), channel(8), channel(0))
        }
        return when (surface) {
            Surface.PAINT -> lit(look.style.paint, .55f, 30f, .35f)
            Surface.ROOF -> lit(if (look.style.blackRoof) 0x17191D else look.style.paint, .55f, 30f, .35f)
            Surface.RIM -> lit(look.style.rim, .5f, 18f, .5f)
            Surface.GLASS -> lit(0x2B3A50, .6f, 60f, .65f)
            Surface.DARK -> lit(0x15171B, .7f, 20f, .08f)
            Surface.CHROME -> lit(0xB9C0CA, .5f, 18f, .5f)
            Surface.TYRE -> lit(0x1C1E22, .65f, 8f, .05f)
            Surface.HEADLIGHT -> if (look.glow != null) argb(255, 255, 252, 235) else lit(0x8FA0B5, .6f, 40f, .8f)
            Surface.EYE -> look.glow?.let { argb(255, (it shr 16) and 0xFF, (it shr 8) and 0xFF, it and 0xFF) }
                ?: lit(0x2A303A, .7f, 40f, .6f)
            Surface.TAIL -> argb(255, 150 + (105 * look.tail).toInt(), (40 * look.tail).toInt() + 8, 20)
            Surface.AMBER -> lit(0xD98A1E, .75f, 30f, .4f)
            Surface.FOG -> if (look.glow != null) argb(255, 255, 214, 120) else lit(0x6E7580, .7f, 40f, .7f)
            Surface.SMOKE -> lit(0x2A1418, .7f, 40f, .35f)
            Surface.PLATE -> lit(0xF1F1EA, .85f, 20f, .05f)
            Surface.BLUE -> lit(0x2E9BD6, .85f, 20f, .05f)
            Surface.INK -> argb(255, 16, 18, 22)
            Surface.FLOOR -> argb(255, 0, 0, 0)
        }
    }

    private fun argb(a: Int, r: Int, g: Int, b: Int) = (a shl 24) or (r shl 16) or (g shl 8) or b

    private fun triangle(a: V, b: V, c: V, ca: Int, cb: Int, cc: Int, floor: Boolean) {
        val area = (b.x - a.x) * (c.y - a.y) - (b.y - a.y) * (c.x - a.x)
        if (abs(area) < .01f) return
        val x0 = max(0, min(a.x, min(b.x, c.x)).toInt())
        val x1 = min(width - 1, max(a.x, max(b.x, c.x)).toInt() + 1)
        val y0 = max(0, min(a.y, min(b.y, c.y)).toInt())
        val y1 = min(height - 1, max(a.y, max(b.y, c.y)).toInt() + 1)
        for (y in y0..y1) {
            val py = y + .5f
            for (x in x0..x1) {
                val px = x + .5f
                val wa = ((b.x - px) * (c.y - py) - (b.y - py) * (c.x - px)) / area
                val wb = ((c.x - px) * (a.y - py) - (c.y - py) * (a.x - px)) / area
                val wc = 1f - wa - wb
                if (wa < -1e-4f || wb < -1e-4f || wc < -1e-4f) continue
                val i = y * width + x
                if (floor) {
                    pixels[i] = argb(85, 0, 0, 0) // shadow: no depth, the car draws over it
                    continue
                }
                val z = wa * a.z + wb * b.z + wc * c.z
                if (z <= depth[i]) continue
                depth[i] = z
                fun mix(shift: Int) = (wa * ((ca shr shift) and 0xFF) + wb * ((cb shr shift) and 0xFF) +
                    wc * ((cc shr shift) and 0xFF)).toInt().coerceIn(0, 255)
                pixels[i] = argb(255, mix(16), mix(8), mix(0))
            }
        }
    }

    private fun glow(at: V, color: Int, strength: Float) {
        val radius = width * .075f
        for (y in max(0, (at.y - radius).toInt())..min(height - 1, (at.y + radius).toInt())) {
            for (x in max(0, (at.x - radius).toInt())..min(width - 1, (at.x + radius).toInt())) {
                val d = sqrt((x - at.x) * (x - at.x) + (y - at.y) * (y - at.y)) / radius
                if (d >= 1f) continue
                val t = (1f - d) * (1f - d) * .75f * strength
                val i = y * width + x
                val old = pixels[i]
                val oa = (old ushr 24) / 255f
                val na = t + oa * (1f - t)
                fun blend(shift: Int) = ((((color shr shift) and 0xFF) * t +
                    ((old shr shift) and 0xFF) * oa * (1f - t)) / max(na, .001f)).toInt().coerceIn(0, 255)
                pixels[i] = argb((na * 255).toInt(), blend(16), blend(8), blend(0))
            }
        }
    }
}
