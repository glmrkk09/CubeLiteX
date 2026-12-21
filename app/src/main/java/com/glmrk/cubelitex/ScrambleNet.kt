package com.glmrk.cubelitex

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp

/** One sticker of the unfolded net, in "sticker units" (1 = one sticker). [color] indexes [PAL_COLORS]. */
class NetCell(val x: Float, val y: Float, val color: Int)

class NetLayout(val w: Float, val h: Float, val cells: List<NetCell>)

/**
 * Scramble image model. Works for any NxN (2x2, 3x3, 4x4), understands face turns, wide turns
 * (Rw / r), slices (M E S) and whole-cube rotations (x y z).
 *
 * Face / colour index: U0 D1 F2 B3 R4 L5  ->  White, Yellow, Green, Blue, Red, Orange.
 * Net:        U
 *          L  F  R  B
 *             D
 */
object NetModel {
    private const val GAP = 0.22f
    private val re = Regex("^([URFDLB]w?|[urfdlbMESxyz])(2'|2|')?$")

    // (column,row) of each face inside the net, face index order U D F B R L
    private val FACE_POS = arrayOf(
        intArrayOf(1, 0), intArrayOf(1, 2), intArrayOf(1, 1), intArrayOf(3, 1), intArrayOf(2, 1), intArrayOf(0, 1)
    )

    fun sizeFor(event: String): Int = when (event) { "2x2" -> 2; "4x4" -> 4; else -> 3 }

    /** Only NxN cube events (plus the cross trainer, which scrambles a 3x3) have a drawable net. */
    fun isCubeEvent(event: String): Boolean = event != "sq1" && event != "fto"

    private class St(val p: IntArray, val nrm: IntArray, val c: Int)

    /** +90 degrees (right handed) about +axis, [s] = +1 / -1. In place. */
    private fun rot(v: IntArray, ax: Int, s: Int) {
        val x = v[0]; val y = v[1]; val z = v[2]
        when (ax) {
            0 -> { v[1] = -s * z; v[2] = s * y }
            1 -> { v[0] = s * z; v[2] = -s * x }
            else -> { v[0] = -s * y; v[1] = s * x }
        }
    }

    /** Returns grid[face][row * n + col] = colour index, for the cube after applying [scramble]. */
    fun grid(scramble: String, n: Int): Array<IntArray> {
        val h = n - 1
        val st = ArrayList<St>(6 * n * n)
        for (i in 0 until n) for (j in 0 until n) {
            val a = -h + 2 * i
            val b = -h + 2 * j
            st.add(St(intArrayOf(a, h, b), intArrayOf(0, 1, 0), 0))
            st.add(St(intArrayOf(a, -h, b), intArrayOf(0, -1, 0), 1))
            st.add(St(intArrayOf(a, b, h), intArrayOf(0, 0, 1), 2))
            st.add(St(intArrayOf(a, b, -h), intArrayOf(0, 0, -1), 3))
            st.add(St(intArrayOf(h, a, b), intArrayOf(1, 0, 0), 4))
            st.add(St(intArrayOf(-h, a, b), intArrayOf(-1, 0, 0), 5))
        }

        for (tok in scramble.trim().split(Regex("\\s+"))) {
            if (tok.isEmpty()) continue
            val m = re.matchEntire(tok) ?: continue
            val base = m.groupValues[1]
            val suf = m.groupValues[2]
            val ch = base[0]
            val isRot = ch in "xyz"
            val isSlice = ch in "MES"
            val wide = !isRot && !isSlice && (base.length > 1 || ch.isLowerCase())
            val depth = if (wide) 2 else 1

            val ax: Int
            val dir: Int
            when (ch.uppercaseChar()) {
                'R', 'X' -> { ax = 0; dir = 1 }
                'L', 'M' -> { ax = 0; dir = -1 }
                'U', 'Y' -> { ax = 1; dir = 1 }
                'D', 'E' -> { ax = 1; dir = -1 }
                'F', 'Z', 'S' -> { ax = 2; dir = 1 }
                else -> { ax = 2; dir = -1 } // B
            }
            val lo: Int
            val hi: Int
            when {
                isRot -> { lo = -h; hi = h }
                isSlice -> { if (n % 2 == 0) continue; lo = 0; hi = 0 }
                dir > 0 -> { lo = h - 2 * (depth - 1); hi = h }
                else -> { lo = -h; hi = -(h - 2 * (depth - 1)) }
            }
            // a clockwise turn seen from the outside of a +axis face is -90 about +axis
            var sg = -dir
            if (suf == "'") sg = -sg
            val turns = if (suf.startsWith("2")) 2 else 1

            for (s in st) {
                val c = s.p[ax]
                if (c in lo..hi) repeat(turns) { rot(s.p, ax, sg); rot(s.nrm, ax, sg) }
            }
        }

        val g = Array(6) { IntArray(n * n) }
        for (s in st) {
            val x = s.p[0]; val y = s.p[1]; val z = s.p[2]
            val f: Int; val r: Int; val c: Int
            when {
                s.nrm[1] == 1 -> { f = 0; r = (z + h) / 2; c = (x + h) / 2 }
                s.nrm[1] == -1 -> { f = 1; r = (h - z) / 2; c = (x + h) / 2 }
                s.nrm[2] == 1 -> { f = 2; r = (h - y) / 2; c = (x + h) / 2 }
                s.nrm[2] == -1 -> { f = 3; r = (h - y) / 2; c = (h - x) / 2 }
                s.nrm[0] == 1 -> { f = 4; r = (h - y) / 2; c = (h - z) / 2 }
                else -> { f = 5; r = (h - y) / 2; c = (z + h) / 2 }
            }
            g[f][r * n + c] = s.c
        }
        return g
    }

    fun layout(scramble: String, n: Int): NetLayout {
        val g = grid(scramble, n)
        val fs = n + GAP
        val cells = ArrayList<NetCell>(6 * n * n)
        for (f in 0 until 6) {
            val ox = FACE_POS[f][0] * fs
            val oy = FACE_POS[f][1] * fs
            for (r in 0 until n) for (c in 0 until n) cells.add(NetCell(ox + c, oy + r, g[f][r * n + c]))
        }
        return NetLayout(4 * n + 3 * GAP, 3 * n + 2 * GAP, cells)
    }
}

fun DrawScope.drawNet(lay: NetLayout) {
    val u = minOf(size.width / lay.w, size.height / lay.h)
    val ox = (size.width - lay.w * u) / 2f
    val oy = (size.height - lay.h * u) / 2f
    val inset = u * 0.05f
    val rad = u * 0.16f
    for (c in lay.cells) {
        drawRoundRect(
            PAL_COLORS[c.color],
            Offset(ox + c.x * u + inset, oy + c.y * u + inset),
            Size(u - 2 * inset, u - 2 * inset),
            CornerRadius(rad, rad)
        )
    }
}

/** The scramble image (unfolded cube). Give it a width; the height follows the net's aspect ratio. */
@Composable
fun ScrambleNetView(scramble: String, event: String, modifier: Modifier = Modifier) {
    if (!NetModel.isCubeEvent(event)) return // sq1 / fto: no cube net, the text scramble is shown above
    val n = NetModel.sizeFor(event)
    val lay = remember(scramble, n) { NetModel.layout(scramble, n) }
    Canvas(
        modifier.padding(2.dp).aspectRatio(lay.w / lay.h)
    ) { drawNet(lay) }
}
