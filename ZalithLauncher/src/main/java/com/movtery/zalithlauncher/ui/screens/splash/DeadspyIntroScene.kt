package com.movtery.zalithlauncher.ui.screens.splash

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * A very small voxel renderer for the welcome film: boxes are projected with perspective,
 * hidden faces are culled and the rest painted back to front.
 * World axes: x right, y down, z away from the camera.
 */

private const val FLOOR = 3.2f
private const val TRAVEL = 22f
private const val STEVE_Z = 8f
private const val TITLE_Z = 9f
private const val CELL = 0.34f

private class V(val x: Float, val y: Float, val z: Float)

private class Face(val points: List<Offset>, val color: Color, val depth: Float) {
    val decals = ArrayList<Pair<List<Offset>, Color>>(0)
}

/** Corner indices (bit 0 = x, bit 1 = y, bit 2 = z), outward normal and light level per face. */
private class Side(val corners: IntArray, val normal: V, val light: Float)

private val sides = listOf(
    Side(intArrayOf(0, 1, 3, 2), V(0f, 0f, -1f), 0.92f), // front
    Side(intArrayOf(5, 4, 6, 7), V(0f, 0f, 1f), 0.6f),
    Side(intArrayOf(4, 0, 2, 6), V(-1f, 0f, 0f), 0.72f),
    Side(intArrayOf(1, 5, 7, 3), V(1f, 0f, 0f), 0.72f),
    Side(intArrayOf(4, 5, 1, 0), V(0f, -1f, 0f), 1.1f), // top
    Side(intArrayOf(2, 3, 7, 6), V(0f, 1f, 0f), 0.5f),
)

private val font = mapOf(
    'D' to listOf("1110.", "1..1.", "1...1", "1...1", "1...1", "1..1.", "1110."),
    'E' to listOf("11111", "1....", "1....", "1111.", "1....", "1....", "11111"),
    'A' to listOf(".111.", "1...1", "1...1", "11111", "1...1", "1...1", "1...1"),
    'S' to listOf(".1111", "1....", "1....", ".111.", "....1", "....1", "1111."),
    'P' to listOf("1111.", "1...1", "1...1", "1111.", "1....", "1....", "1...."),
    'Y' to listOf("1...1", "1...1", ".1.1.", "..1..", "..1..", "..1..", "..1.."),
)

private const val TITLE = "DEADSPY"

private val Skin = Color(0xFFB9855F)
private val Hair = Color(0xFF3A2616)
private val Shirt = Color(0xFF0FA3A3)
private val Pants = Color(0xFF3F3C9E)
private val Shoe = Color(0xFF5B5B66)

private fun hash(a: Int, b: Int, c: Int): Float {
    var h = a * 374761393 + b * 668265263 + c * 1274126177
    h = (h xor (h ushr 13)) * 1103515245
    return ((h xor (h ushr 16)) and 0xFFFF) / 65535f
}

private fun step(t: Float, start: Float, length: Float): Float {
    val p = ((t - start) / length).coerceIn(0f, 1f)
    return p * p * (3f - 2f * p)
}

private fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t

class IntroScene {
    private val faces = ArrayList<Face>(2200)
    private val path = Path()
    private var focal = 1f
    private var cx = 0f
    private var cy = 0f
    private var camX = 0f
    private var camY = 0f
    private var camZ = 0f

    private fun project(p: V): Offset {
        val z = p.z - camZ
        return Offset(cx + (p.x - camX) * focal / z, cy + (p.y - camY) * focal / z)
    }

    /**
     * Adds the visible sides of a box given by its 8 corners.
     * [turn] rotates a face normal the same way the corners were rotated.
     */
    private fun addBox(
        corners: Array<V>,
        color: Color,
        fog: Float,
        turn: (V) -> V = { it },
        decals: List<Pair<FloatArray, Color>> = emptyList(),
    ) {
        if (corners.any { it.z - camZ < 0.4f }) return
        sides.forEachIndexed { index, side ->
            val n = turn(side.normal)
            var mx = 0f
            var my = 0f
            var mz = 0f
            side.corners.forEach { mx += corners[it].x; my += corners[it].y; mz += corners[it].z }
            mx = mx / 4f - camX
            my = my / 4f - camY
            mz = mz / 4f - camZ
            if (n.x * mx + n.y * my + n.z * mz >= 0f) return@forEachIndexed
            val lit = lerp(Color.Black, color, (side.light * fog).coerceIn(0f, 1f))
            val face = Face(side.corners.map { project(corners[it]) }, lit, sqrt(mx * mx + my * my + mz * mz))
            if (index == 0) {
                // Decals are rectangles on the front face: left, top, right, bottom in 0..1
                decals.forEach { (r, c) ->
                    fun at(u: Float, v: Float): Offset {
                        val a = corners[0]
                        val b = corners[1]
                        val d = corners[2]
                        return project(
                            V(
                                a.x + (b.x - a.x) * u + (d.x - a.x) * v,
                                a.y + (b.y - a.y) * u + (d.y - a.y) * v,
                                a.z + (b.z - a.z) * u + (d.z - a.z) * v
                            )
                        )
                    }
                    face.decals += listOf(at(r[0], r[1]), at(r[2], r[1]), at(r[2], r[3]), at(r[0], r[3])) to
                        lerp(Color.Black, c, fog.coerceIn(0f, 1f))
                }
            }
            faces += face
        }
    }

    private fun block(x: Float, y: Float, z: Float, w: Float, h: Float, d: Float, color: Color, fog: Float) {
        addBox(
            Array(8) { i -> V(x + if (i and 1 != 0) w else 0f, y + if (i and 2 != 0) h else 0f, z + if (i and 4 != 0) d else 0f) },
            color, fog
        )
    }

    private fun DrawScope.polygon(points: List<Offset>, color: Color) {
        path.rewind()
        path.moveTo(points[0].x, points[0].y)
        for (i in 1 until points.size) path.lineTo(points[i].x, points[i].y)
        path.close()
        drawPath(path, color)
    }

    private fun DrawScope.flush() {
        faces.sortByDescending { it.depth }
        faces.forEach { face ->
            polygon(face.points, face.color)
            face.decals.forEach { polygon(it.first, it.second) }
        }
        faces.clear()
    }

    fun draw(scope: DrawScope, t: Float) = with(scope) {
        focal = minOf(size.height * 0.95f, size.width * 0.5f)
        cx = size.width / 2f
        cy = size.height / 2f
        val fly = step(t, BREAK_AT, FLY_UNTIL - BREAK_AT)
        camZ = TRAVEL * fly
        val wobble = 1f - fly
        camX = sin(t * 2.3f) * 0.9f * wobble
        camY = cos(t * 1.9f) * 0.6f * wobble
        // A small kick of the camera each time a letter lands
        for (i in TITLE.indices) {
            val since = t - (FLY_UNTIL + LETTERS_EVERY * i + 0.34f)
            if (since in 0f..0.22f) camY += sin(since * 60f) * 0.07f * (1f - since / 0.22f)
        }

        cave(t)
        title(t)
        hero(t)
    }

    private fun DrawScope.cave(t: Float) {
        val first = floor(camZ).toInt()
        val glows = ArrayList<Pair<V, Color>>()
        for (z in first + 18 downTo first + 1) {
            val fog = (1f - (z - camZ) / 20f).coerceIn(0f, 1f)
            fun stone(x: Int, y: Int): Color = lerp(Color(0xFF3B2522), Color(0xFF6A3B2C), hash(x, y, z))
            for (x in -8..7) {
                val lava = x in 3..5 && (z % 9) in 0..5
                val wave = 0.5f + 0.5f * sin(t * 3f + x * 1.7f + z)
                if (lava) {
                    block(x.toFloat(), FLOOR + 0.25f, z.toFloat(), 1f, 1f, 1f, lerp(Color(0xFFE4480C), Color(0xFFFFB321), wave), 0.35f + fog)
                } else {
                    val bump = if (hash(x, 1, z) > 0.86f && abs(x) > 4) 0.8f else 0f
                    block(x.toFloat(), FLOOR - bump, z.toFloat(), 1f, 1f + bump, 1f, stone(x, 0), fog)
                }
                val hang = if (hash(x, 2, z) > 0.72f) 1f + floor(hash(x, 3, z) * 2f) else 0f
                block(x.toFloat(), -6.4f, z.toFloat(), 1f, 1f + hang * 0.8f, 1f, stone(x, 1), fog * 0.8f)
            }
            for (y in -5..2) {
                val left = if (hash(y, 4, z) > 0.7f) 1f else 0f
                val right = if (hash(y, 5, z) > 0.7f) 1f else 0f
                block(-9f, y.toFloat(), z.toFloat(), 1f + left, 1f, 1f, stone(-9, y), fog)
                block(8f - right, y.toFloat(), z.toFloat(), 1f + right, 1f, 1f, stone(9, y), fog)
            }
            if (z % 6 == 2) {
                val x = if (z % 12 == 2) -6.4f else 5.9f
                block(x + 0.22f, -3.6f, z.toFloat(), 0.08f, 1.9f, 0.08f, Color(0xFF55555F), fog)
                block(x, -1.7f, z.toFloat(), 0.5f, 0.6f, 0.5f, Color(0xFFFFD36B), 0.5f + fog)
                glows += V(x + 0.25f, -1.4f, z.toFloat()) to Color(0xFFFFA53D)
            }
            // One slice at a time keeps the sort short and the overlap right
            flush()
            glows.forEach { (at, color) ->
                val radius = focal * 1.8f / max(1f, at.z - camZ)
                val centre = project(at)
                drawCircle(
                    Brush.radialGradient(listOf(color.copy(alpha = 0.34f * fog), Color.Transparent), centre, radius),
                    radius, centre
                )
            }
            glows.clear()
        }
        // Heat rising from the lava and darkness at the edges
        repeat(40) { i ->
            val seed = (i * 0.618034f) % 1f
            val rise = (t * (0.12f + seed * 0.2f) + seed) % 1f
            drawCircle(
                Color(0xFFFF8A2A).copy(alpha = (1f - rise) * 0.8f),
                (1f + seed * 2.5f) * density,
                Offset(size.width * ((i * 0.381966f) % 1f), size.height * (1f - rise))
            )
        }
        drawRect(
            Brush.radialGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f)), center, size.width * 0.62f)
        )
    }

    private fun letterLeft(index: Int): Float = -TITLE.length * 6f * CELL / 2f + index * 6f * CELL + CELL / 2f

    private fun DrawScope.title(t: Float) {
        val z = TRAVEL + TITLE_Z
        TITLE.forEachIndexed { i, letter ->
            val start = FLY_UNTIL + LETTERS_EVERY * i
            if (t < start) return@forEachIndexed
            val rows = font.getValue(letter)
            rows.forEachIndexed { row, line ->
                line.forEachIndexed cells@{ column, mark ->
                    if (mark != '1') return@cells
                    val delay = hash(i, row, column) * 0.14f
                    val p = step(t, start + delay, 0.32f)
                    val scatter = 1f - p
                    val x = letterLeft(i) + column * CELL + (hash(row, column, i) - 0.5f) * 5f * scatter
                    val y = -3.7f + row * CELL + (FLOOR - 0.5f - (-3.7f)) * scatter * hash(column, i, row)
                    val shine = (1f - abs((t - BUILD_UNTIL - 0.2f) * 14f - (i * 6 + column) * 0.4f) / 2.5f).coerceAtLeast(0f)
                    val color = lerp(lerp(Color(0xFF6EE7B7), Color(0xFF059669), row / 6f), Color.White, max(shine, scatter * 0.7f))
                    block(x, y, z - scatter * 3f, CELL * 0.96f, CELL * 0.96f, CELL * 1.6f, color, 1f)
                }
            }
        }
        flush()
    }

    /**
     * One limb or body part. Sizes are in skin pixels with the origin between the feet;
     * the part swings around [pivot] (forward/back by [swing], sideways by [lift]).
     */
    private fun part(
        origin: V,
        yaw: Float,
        pivot: V,
        from: V,
        to: V,
        color: Color,
        swing: Float = 0f,
        lift: Float = 0f,
        decals: List<Pair<FloatArray, Color>> = emptyList(),
    ) {
        val unit = 0.112f
        fun rotate(v: V): V {
            val x1 = v.x * cos(lift) - v.y * sin(lift)
            val y1 = v.x * sin(lift) + v.y * cos(lift)
            val y2 = y1 * cos(swing) - v.z * sin(swing)
            val z2 = y1 * sin(swing) + v.z * cos(swing)
            return V(x1, y2, z2)
        }
        fun turn(v: V) = V(v.x * cos(yaw) + v.z * sin(yaw), v.y, -v.x * sin(yaw) + v.z * cos(yaw))
        val corners = Array(8) { i ->
            val local = rotate(
                V(
                    if (i and 1 != 0) to.x else from.x,
                    if (i and 2 != 0) to.y else from.y,
                    if (i and 4 != 0) to.z else from.z
                )
            )
            val body = turn(V(pivot.x + local.x, pivot.y + local.y, pivot.z + local.z))
            V(origin.x + body.x * unit, origin.y + body.y * unit, origin.z + body.z * unit)
        }
        addBox(corners, color, 1f, { turn(rotate(it)) }, decals)
    }

    /** The runner: legs and arms swing while he moves, he punches each letter, then waves. */
    private fun DrawScope.hero(t: Float) {
        val enter = FLY_UNTIL - 1.1f
        if (t < enter) return

        fun under(i: Int) = letterLeft(i) + 2.5f * CELL
        // Where he is: run in, hop letter to letter, then walk back to the middle
        val x = when {
            t < FLY_UNTIL -> mix(-11f, under(0), step(t, enter, 1.1f))
            t < BUILD_UNTIL -> {
                val slot = ((t - FLY_UNTIL) / LETTERS_EVERY).toInt().coerceIn(0, TITLE.length - 1)
                val into = (t - FLY_UNTIL) - slot * LETTERS_EVERY
                if (slot < TITLE.length - 1) mix(under(slot), under(slot + 1), step(into, 0.2f, LETTERS_EVERY - 0.2f))
                else under(slot)
            }
            else -> mix(under(TITLE.length - 1), 0f, step(t, BUILD_UNTIL, 0.6f))
        }
        val waving = t >= WAVE_AT
        val running = !waving
        val stride = if (running) sin(t * 13f) else 0f

        var punch = 0f
        var jump = 0f
        if (t >= FLY_UNTIL && t < BUILD_UNTIL) {
            val into = (t - FLY_UNTIL) % LETTERS_EVERY
            if (into < 0.3f) {
                punch = sin(into / 0.3f * PI.toFloat())
                jump = punch * 0.55f
            }
        }
        if (waving) jump = abs(sin((t - WAVE_AT) * 5f)) * 0.7f * (1f - step(t, WAVE_AT + 1.2f, 0.4f))

        // Side-on while running so the legs read clearly, front-on to greet
        val yaw = when {
            t < BUILD_UNTIL -> -1.15f + punch * 0.85f
            t < BUILD_UNTIL + 0.6f -> 1.15f
            else -> mix(1.15f, 0f, step(t, BUILD_UNTIL + 0.6f, 0.25f))
        }
        val origin = V(x, FLOOR - jump, TRAVEL + STEVE_Z)

        // Shadow
        val ground = project(V(x, FLOOR, TRAVEL + STEVE_Z))
        val wide = focal * 1.5f / STEVE_Z * (1f - jump * 0.4f)
        drawOval(
            Color.Black.copy(alpha = 0.5f),
            ground - Offset(wide / 2f, wide * 0.12f),
            androidx.compose.ui.geometry.Size(wide, wide * 0.24f)
        )

        val leg = stride * 0.85f
        part(origin, yaw, V(-2f, -12f, 0f), V(-2f, 0f, -2f), V(2f, 9f, 2f), Pants, swing = leg)
        part(origin, yaw, V(-2f, -12f, 0f), V(-2f, 9f, -2f), V(2f, 12f, 2f), Shoe, swing = leg)
        part(origin, yaw, V(2f, -12f, 0f), V(-2f, 0f, -2f), V(2f, 9f, 2f), Pants, swing = -leg)
        part(origin, yaw, V(2f, -12f, 0f), V(-2f, 9f, -2f), V(2f, 12f, 2f), Shoe, swing = -leg)

        part(origin, yaw, V(0f, -12f, 0f), V(-4f, -12f, -2f), V(4f, 0f, 2f), Shirt)

        val wave = if (waving) step(t, WAVE_AT, 0.25f) else 0f
        // Right arm punches upward; both arms go up to greet. Negative swing is forward.
        val rightSwing = if (punch > 0f) -punch * 3.0f else stride * 0.9f
        val leftSwing = -stride * 0.9f
        val rightLift = wave * (2.6f + sin(t * 11f) * 0.4f)
        val leftLift = -wave * (2.6f - sin(t * 11f) * 0.4f)
        listOf(
            Triple(-6f, rightSwing * (1f - wave), rightLift),
            Triple(6f, leftSwing * (1f - wave), leftLift)
        ).forEach { (shoulder, swing, lift) ->
            part(origin, yaw, V(shoulder, -22f, 0f), V(-2f, -2f, -2f), V(2f, 3f, 2f), Shirt, swing, lift)
            part(origin, yaw, V(shoulder, -22f, 0f), V(-2f, 3f, -2f), V(2f, 10f, 2f), Skin, swing, lift)
        }

        val face = listOf(
            floatArrayOf(0f, 0f, 1f, 0.25f) to Hair,
            floatArrayOf(0.125f, 0.5f, 0.25f, 0.625f) to Color.White,
            floatArrayOf(0.25f, 0.5f, 0.375f, 0.625f) to Color(0xFF4B3FB0),
            floatArrayOf(0.625f, 0.5f, 0.75f, 0.625f) to Color(0xFF4B3FB0),
            floatArrayOf(0.75f, 0.5f, 0.875f, 0.625f) to Color.White,
            floatArrayOf(0.375f, 0.625f, 0.625f, 0.75f) to Color(0xFF8A5A3E),
            floatArrayOf(0.25f, 0.75f, 0.75f, 0.875f) to Color(0xFF5A3620),
        )
        part(origin, yaw, V(0f, -24f, 0f), V(-4f, -8f, -4f), V(4f, 0f, 4f), Skin, decals = face)
        part(origin, yaw, V(0f, -24f, 0f), V(-4.2f, -8.6f, -4.2f), V(4.2f, -7.9f, 4.2f), Hair)
        flush()
    }

    private companion object {
        const val BREAK_AT = 1.4f
        const val FLY_UNTIL = 4.0f
        const val LETTERS_EVERY = 0.46f
        const val BUILD_UNTIL = FLY_UNTIL + LETTERS_EVERY * 7
        const val WAVE_AT = BUILD_UNTIL + 0.85f
    }
}
