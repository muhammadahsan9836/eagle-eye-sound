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

enum class Surface { PAINT, GLASS, DARK, CHROME, TYRE, HEADLIGHT, EYE, TAIL, FLOOR, ROOF, RIM }

/** What the driver customised. */
data class CarStyle(
    val paint: Int = 0xF4F6F9,
    val rim: Int = 0xB9C0CA,
    val spoiler: Boolean = true,
    val bodyKit: Boolean = true,
    val blackRoof: Boolean = false,
)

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
        floatArrayOf(150f, 83f, 83f, 30f), floatArrayOf(195f, 75f, 78f, 34f),
        floatArrayOf(214f, 71f, 73f, 38f), floatArrayOf(222f, 68f, 68f, 40f),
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

    private fun details(f: MutableList<Face>) {
        val front = 223f
        // Sharp "eagle eye" headlights, wrapping round the corners
        f.both(Surface.HEADLIGHT, V(front, 66f, 66f), V(front, 59f, 22f), V(front, 51f, 27f), V(front, 53f, 58f))
        f.both(Surface.HEADLIGHT, V(front, 66f, 66f), V(front, 53f, 58f), V(212f, 58f, 75f), V(196f, 71f, 79f))
        f.both(Surface.EYE, V(front + .8f, 61f, 46f), V(front + .8f, 59f, 39f), V(front + .8f, 54f, 40f), V(front + .8f, 55f, 47f))
        // Grille and lower intake
        f.add(Face(listOf(V(front, 61f, -17f), V(front, 61f, 17f), V(front, 50f, 13f), V(front, 50f, -13f)), Surface.DARK))
        f.add(Face(listOf(V(front + .8f, 58f, -15f), V(front + .8f, 58f, 15f), V(front + .8f, 55.5f, 14f), V(front + .8f, 55.5f, -14f)), Surface.CHROME))
        f.add(Face(listOf(V(front, 48f, -44f), V(front, 48f, 44f), V(front, 41f, 36f), V(front, 41f, -36f)), Surface.DARK))
        // Tail lights and number plate
        val rear = -223f
        f.both(Surface.TAIL, V(rear, 84f, 64f), V(rear, 82f, 30f), V(rear, 66f, 34f), V(rear, 62f, 62f))
        f.add(Face(listOf(V(rear, 78f, -22f), V(rear, 78f, 22f), V(rear, 63f, 22f), V(rear, 63f, -22f)), Surface.CHROME))
        f.add(Face(listOf(V(rear, 55f, -56f), V(rear, 55f, 56f), V(rear, 47f, 52f), V(rear, 47f, -52f)), Surface.DARK))
        // Door seams and handles
        listOf(86f, -6f, -92f).forEach { x ->
            f.both(Surface.DARK, V(x, 40f, 86.5f), V(x + 1.8f, 40f, 86.5f), V(x + 1.8f, 82f, 85f), V(x, 82f, 85f))
        }
        listOf(14f, -74f).forEach { x ->
            f.both(Surface.CHROME, V(x, 78f, 87f), V(x + 18f, 78f, 87f), V(x + 18f, 74f, 87f), V(x, 74f, 87f))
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

    private fun wheels(spin: Float): List<Face> {
        val faces = mutableListOf<Face>()
        val steps = 24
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
                    faces.quad(ring(x, WHEEL_R, outer, a), ring(x, WHEEL_R, outer, b), ring(x, 23f, outer, b), ring(x, 23f, outer, a), Surface.TYRE)
                    faces.quad(ring(x, 23f, outer, a), ring(x, 23f, outer, b), ring(x, 19f, outer, b), ring(x, 19f, outer, a), Surface.RIM)
                    faces.add(Face(listOf(V(x, WHEEL_R, outer - 4f * s), ring(x, 19f, outer - 4f * s, a), ring(x, 19f, outer - 4f * s, b)), Surface.DARK))
                }
                for (k in 0 until 5) {
                    val a = -spin + (2 * PI * k / 5).toFloat()
                    val z = outer + .6f * s
                    faces.quad(ring(x, 4f, z, a - 1.2f), ring(x, 21f, z, a - .15f), ring(x, 21f, z, a + .15f), ring(x, 4f, z, a + 1.2f), Surface.RIM)
                }
            }
        }
        return faces
    }

    private val spoilerParts: List<Face> = mutableListOf<Face>().apply {
        val top = listOf(V(-216f, 121f, -76f), V(-216f, 121f, 76f), V(-192f, 116f, 76f), V(-192f, 116f, -76f))
        val under = top.map { it + V(0f, -6f, 0f) }
        add(Face(top, Surface.PAINT))
        add(Face(under, Surface.DARK))
        for (i in top.indices) {
            val j = (i + 1) % top.size
            quad(top[i], top[j], under[j], under[i], Surface.PAINT)
        }
        both(Surface.PAINT, V(-212f, 100f, 58f), V(-196f, 100f, 58f), V(-198f, 115f, 58f), V(-212f, 116f, 58f))
    }

    private val kitParts: List<Face> = mutableListOf<Face>().apply {
        // side skirts
        both(Surface.PAINT, V(-94f, 33f, 88f), V(94f, 33f, 88f), V(90f, 22f, 90f), V(-90f, 22f, 90f))
        // front lip
        add(Face(listOf(V(224f, 42f, -62f), V(224f, 42f, 62f), V(232f, 29f, 58f), V(232f, 29f, -58f)), Surface.PAINT))
        add(Face(listOf(V(232f, 29f, -58f), V(232f, 29f, 58f), V(210f, 27f, 62f), V(210f, 27f, -62f)), Surface.DARK))
        both(Surface.PAINT, V(224f, 42f, 62f), V(232f, 29f, 58f), V(180f, 25f, 84f), V(180f, 35f, 84f))
        // rear diffuser
        add(Face(listOf(V(-224f, 46f, -58f), V(-224f, 46f, 58f), V(-214f, 30f, 54f), V(-214f, 30f, -54f)), Surface.DARK))
    }

    private fun floor(): List<Face> = (0 until 40).map { i ->
        val a = (2 * PI * i / 40).toFloat()
        val b = (2 * PI * (i + 1) / 40).toFloat()
        Face(listOf(V(0f, -1f, 0f), V(245f * cos(a), -1f, 125f * sin(a)), V(245f * cos(b), -1f, 125f * sin(b))), Surface.FLOOR)
    }

    fun faces(spin: Float, style: CarStyle): List<Face> {
        val all = floor() + shell + wheels(spin)
        val spoiler = if (style.spoiler) spoilerParts else emptyList()
        val kit = if (style.bodyKit) kitParts else emptyList()
        return all + spoiler + kit
    }

    /** Points where the headlight glow is drawn. */
    val lamps = listOf(V(225f, 60f, 44f), V(225f, 60f, -44f))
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
