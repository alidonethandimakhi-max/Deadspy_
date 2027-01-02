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
private const val TITLE_Z = 9f
private const val CELL = 0.34f
private const val GAME_CELL = 0.27f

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
    'M' to listOf("1...1", "11.11", "1.1.1", "1.1.1", "1...1", "1...1", "1...1"),
    'I' to listOf("11111", "..1..", "..1..", "..1..", "..1..", "..1..", "11111"),
    'N' to listOf("1...1", "11..1", "11..1", "1.1.1", "1..11", "1..11", "1...1"),
    'C' to listOf(".1111", "1....", "1....", "1....", "1....", "1....", ".1111"),
    'R' to listOf("1111.", "1...1", "1...1", "1111.", "1.1..", "1..1.", "1...1"),
    'F' to listOf("11111", "1....", "1....", "1111.", "1....", "1....", "1...."),
    'T' to listOf("11111", "..1..", "..1..", "..1..", "..1..", "..1..", "..1.."),
    'D' to listOf("1110.", "1..1.", "1...1", "1...1", "1...1", "1..1.", "1110."),
    'E' to listOf("11111", "1....", "1....", "1111.", "1....", "1....", "11111"),
    'A' to listOf(".111.", "1...1", "1...1", "11111", "1...1", "1...1", "1...1"),
    'S' to listOf(".1111", "1....", "1....", ".111.", "....1", "....1", "1111."),
    'P' to listOf("1111.", "1...1", "1...1", "1111.", "1....", "1....", "1...."),
    'Y' to listOf("1...1", "1...1", ".1.1.", "..1..", "..1..", "..1..", "..1.."),
)

private const val STUDIO = "DEADSPY"
private const val GAME = "MINECRAFT"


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

    /** The film in three acts: the emblem in the dark, the name building, the flight through the cave. */
    fun draw(scope: DrawScope, t: Float) = with(scope) {
        focal = minOf(size.height * 0.95f, size.width * 0.5f)
        cx = size.width / 2f
        cy = size.height / 2f
        camX = 0f
        camY = 0f
        camZ = 0f
        when {
            t < BURST_AT -> emblem(t)
            t < CAVE_AT -> {
                drawRect(
                    Brush.radialGradient(
                        listOf(Color(0xFF0F9D6E), Color(0xFF065F46), Color(0xFF021C15)),
                        center, size.width * 0.65f
                    )
                )
                title(STUDIO, CELL, t, BURST_AT + 0.2f, 0.18f, TITLE_Z, -1.5f, fly = true)
            }
            else -> {
                val fly = step(t, CAVE_AT, FLY_TIME)
                camZ = TRAVEL * fly
                val wobble = 1f - fly
                camX = sin(t * 2.3f) * 0.9f * wobble
                camY = cos(t * 1.9f) * 0.6f * wobble
                // A small kick of the camera each time a letter lands
                for (i in GAME.indices) {
                    val since = t - (CAVE_AT + FLY_TIME - 0.3f + 0.13f * i + 0.32f)
                    if (since in 0f..0.2f) camY += sin(since * 60f) * 0.07f * (1f - since / 0.2f)
                }
                cave(t)
                title(GAME, GAME_CELL, t, CAVE_AT + FLY_TIME - 0.3f, 0.13f, TRAVEL + TITLE_Z, -2.4f, fly = false)
            }
        }
        // White flashes between the acts
        val flash = max(1f - abs(t - BURST_AT) / 0.25f, 1f - abs(t - CAVE_AT) / 0.25f)
        if (flash > 0f) drawRect(Color.White.copy(alpha = flash.coerceIn(0f, 1f)))
    }

    /** A wall of blocks carrying the D, and one small block that hops up to it and lights the fuse. */
    private fun DrawScope.emblem(t: Float) {
        camZ = step(t, 0f, BURST_AT) * 1.2f
        val glow = step(t, 0.2f, 1.4f)
        val charge = step(t, BURST_AT - 0.7f, 0.6f)
        val rows = font.getValue('D')
        val size = 0.8f
        for (row in 0 until 9) {
            for (column in 0 until 7) {
                val letter = row in 1..7 && column in 1..5 && rows[row - 1][column - 1] == '1'
                val base = if (letter) Color(0xFF6EE7B7) else Color(0xFF064E3B)
                val lit = (if (letter) glow else glow * (0.55f + 0.3f * hash(row, column, 3)))
                val color = lerp(base, Color.White, charge * if (letter) 1f else 0.5f)
                block(-2.8f + column * size, FLOOR - (9 - row) * size, 9f, size * 0.95f, size * 0.95f, 0.8f, color, lit)
            }
        }
        val walk = step(t, 0.5f, 1.5f)
        val hop = abs(sin(walk * PI.toFloat() * 4f)) * 0.5f
        val x = mix(-7f, -4.2f, walk)
        val body = lerp(Color(0xFF34D399), Color.White, charge)
        block(x, FLOOR - 0.6f - hop, 7.5f, 0.6f, 0.6f, 0.6f, body, 0.4f + charge)
        block(x + 0.08f, FLOOR - 1.1f - hop, 7.55f, 0.44f, 0.44f, 0.44f, body, 0.6f + charge)
        flush()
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

    private fun letterLeft(word: String, cell: Float, index: Int): Float =
        -word.length * 6f * cell / 2f + index * 6f * cell + cell / 2f

    /** The name assembling from loose blocks, one letter after another. */
    private fun DrawScope.title(word: String, cell: Float, t: Float, first: Float, every: Float, z: Float, top: Float, fly: Boolean) {
        word.forEachIndexed { i, letter ->
            val start = first + every * i
            if (t < start && !fly) return@forEachIndexed
            val rows = font.getValue(letter)
            rows.forEachIndexed { row, line ->
                line.forEachIndexed cells@{ column, mark ->
                    if (mark != '1') return@cells
                    val delay = hash(i, row, column) * 0.14f
                    val p = step(t, start + delay, if (fly) 0.7f else 0.32f)
                    val scatter = 1f - p
                    // Loose blocks tumble all over the screen before they snap home
                    val spread = if (fly) 12f else 5f
                    val drift = if (fly) sin(t * 3f + i * 5 + row + column * 2) * 0.4f * scatter else 0f
                    val x = letterLeft(word, cell, i) + column * cell + (hash(row, column, i) - 0.5f) * spread * scatter + drift
                    val y = top + row * cell + (hash(column, i, row) - 0.5f) * spread * 0.6f * scatter + drift
                    val shine = (1f - abs((t - (first + every * word.length + 0.5f)) * 14f - (i * 6 + column) * 0.4f) / 2.5f).coerceAtLeast(0f)
                    val color = lerp(lerp(Color(0xFFD1FAE5), Color(0xFF34D399), row / 6f), Color.White, max(shine, scatter * 0.6f))
                    block(x, y, z - scatter * 3f, cell * 0.96f, cell * 0.96f, cell * 1.6f, color, 1f)
                }
            }
        }
        flush()
    }

    companion object {
        const val BURST_AT = 2.8f
        const val CAVE_AT = 5.8f
        const val FLY_TIME = 2.4f
    }
}
