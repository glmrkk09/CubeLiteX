package com.glmrk.cubelitex

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput

/** A layer turn in progress: axis, which layers move, and current angle in radians. */
data class Turn(val a: Int, val ls: List<Int>, val ph: Double)

/** Camera / view state of the cube (rotation in degrees, zoom factor, vertical offset in px). */
class CubeView {
    var rx by mutableFloatStateOf(25f)
    var ry by mutableFloatStateOf(-35f)
    var zm by mutableFloatStateOf(1f)
    var gy by mutableFloatStateOf(0f)
}

private class Poly(val d: Double, val col: Color, val i: Int, val xs: FloatArray, val ys: FloatArray)

private val DIRS = arrayOf(intArrayOf(0, 1, 0), intArrayOf(1, 0, 0), intArrayOf(0, 0, 1), intArrayOf(0, -1, 0), intArrayOf(-1, 0, 0), intArrayOf(0, 0, -1))
private const val DD = 9.0
private const val RAD = Math.PI / 180
private val CUBIES: List<IntArray> = buildList {
    for (x in -1..1) for (y in -1..1) for (z in -1..1) if (x != 0 || y != 0 || z != 0) add(intArrayOf(x, y, z))
}
private val BLACK = Color(0xFF111111)

private fun rotA(v: DoubleArray, a: Int, ph: Double): DoubleArray {
    val c = Math.cos(ph); val s = Math.sin(ph); val x = v[0]; val y = v[1]; val z = v[2]
    return when (a) {
        1 -> doubleArrayOf(x * c + z * s, y, -x * s + z * c)
        0 -> doubleArrayOf(x, y * c - z * s, y * s + z * c)
        else -> doubleArrayOf(x * c - y * s, x * s + y * c, z)
    }
}

private fun quad(c: DoubleArray, n: IntArray, h: Double): Array<DoubleArray> {
    val a = if (n[0] != 0) doubleArrayOf(0.0, 1.0, 0.0) else doubleArrayOf(1.0, 0.0, 0.0)
    val b = if (n[0] != 0 || n[1] != 0) doubleArrayOf(0.0, 0.0, 1.0) else doubleArrayOf(0.0, 1.0, 0.0)
    val ij = arrayOf(intArrayOf(1, 1), intArrayOf(1, -1), intArrayOf(-1, -1), intArrayOf(-1, 1))
    return Array(4) { k ->
        val i = ij[k][0]; val j = ij[k][1]
        doubleArrayOf(c[0] + h * (i * a[0] + j * b[0]), c[1] + h * (i * a[1] + j * b[1]), c[2] + h * (i * a[2] + j * b[2]))
    }
}

/**
 * Interactive 3D cube drawn with the painter's algorithm on a Compose Canvas.
 * Drag = rotate, pinch = zoom, tap = [onTap] with the sticker index (0..53).
 */
@Composable
fun Cube3D(
    cur: List<Int>, view: CubeView, turn: Turn?, flagged: Set<Int> = emptySet(), onTap: (Int) -> Unit = {},
    modifier: Modifier = Modifier, letters: Boolean = true
) {
    val hitHolder = remember { arrayOf<List<Poly>>(emptyList()) }
    val tapCb by rememberUpdatedState(onTap)
    val textPaint = remember { android.graphics.Paint().apply { isAntiAlias = true; textAlign = android.graphics.Paint.Align.CENTER; isFakeBoldText = true } }

    Canvas(
        modifier.fillMaxSize()
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    view.ry += pan.x * 0.6f
                    view.rx = (view.rx + pan.y * 0.6f).coerceIn(-89f, 89f)
                    if (zoom != 1f) view.zm = (view.zm * zoom).coerceIn(0.4f, 3f)
                }
            }
            .pointerInput(Unit) {
                detectTapGestures { o ->
                    val h = hitHolder[0]
                    for (j in h.indices.reversed()) {
                        val p = h[j]
                        var ins = false
                        var b = p.xs.size - 1
                        for (a in p.xs.indices) {
                            val xi = p.xs[a]; val yi = p.ys[a]; val xj = p.xs[b]; val yj = p.ys[b]
                            if ((yi > o.y) != (yj > o.y) && o.x < (xj - xi) * (o.y - yi) / (yj - yi) + xi) ins = !ins
                            b = a
                        }
                        if (ins) { tapCb(p.i); return@detectTapGestures }
                    }
                }
            }
    ) {
        val W = size.width; val H = size.height
        val rx = view.rx * RAD; val ry = view.ry * RAD
        fun vw(v: DoubleArray) = rotA(rotA(v, 1, ry), 0, rx)
        val k = Math.min(W, H) / 5.4 * view.zm
        val ox = W / 2.0; val oy = H / 2.0 + view.gy * density
        val polys = ArrayList<Poly>(400)

        for (p in CUBIES) {
            val moving = turn != null && p[turn.a] in turn.ls
            for (n in DIRS) {
                val si = Facelets.stickerIndex(p, n)
                fun add(h: Double, lift: Double, col: Color, i: Int) {
                    var c = doubleArrayOf(p[0] + n[0] * (0.5 + lift), p[1] + n[1] * (0.5 + lift), p[2] + n[2] * (0.5 + lift))
                    var q = quad(c, n, h)
                    var nn = doubleArrayOf(n[0].toDouble(), n[1].toDouble(), n[2].toDouble())
                    if (moving && turn != null) {
                        c = rotA(c, turn.a, turn.ph)
                        q = Array(4) { rotA(q[it], turn.a, turn.ph) }
                        nn = rotA(nn, turn.a, turn.ph)
                    }
                    val cc = vw(c); val nv = vw(nn)
                    val dx = -cc[0]; val dy = -cc[1]; val dz = DD - cc[2]
                    if (nv[0] * dx + nv[1] * dy + nv[2] * dz <= 0) return
                    val xs = FloatArray(4); val ys = FloatArray(4)
                    for (j in 0 until 4) {
                        val w = vw(q[j]); val f = DD / (DD - w[2])
                        xs[j] = (ox + w[0] * k * f).toFloat(); ys[j] = (oy - w[1] * k * f).toFloat()
                    }
                    polys.add(Poly(dx * dx + dy * dy + dz * dz, col, i, xs, ys))
                }
                add(0.5, 0.0, BLACK, -1)
                if (si >= 0) add(0.46, 0.012, if (cur[si] < 0) UNSET_COLOR else PAL_COLORS[cur[si]], si)
            }
        }
        polys.sortByDescending { it.d }
        val stickers = ArrayList<Poly>()
        val lw = Math.max(2.0, k * 0.055).toFloat()
        for (o in polys) {
            val path = Path().apply {
                moveTo(o.xs[0], o.ys[0]); lineTo(o.xs[1], o.ys[1]); lineTo(o.xs[2], o.ys[2]); lineTo(o.xs[3], o.ys[3]); close()
            }
            drawPath(path, o.col)
            if (o.i < 0) { drawPath(path, BLACK, style = Stroke(1f)); continue }
            drawPath(path, Color.Black, style = Stroke(lw))
            stickers.add(o)
            if (o.i in flagged) drawPath(path, Color(0xFFFF2D6F), style = Stroke(Math.max(3.0, k * 0.1).toFloat()))
            if (letters && o.i % 9 == 4) {
                val mx = (o.xs[0] + o.xs[2]) / 2; val my = (o.ys[0] + o.ys[2]) / 2
                textPaint.textSize = (k * 0.4).toFloat()
                textPaint.color = 0xC7000000.toInt()
                drawIntoCanvas { it.nativeCanvas.drawText("URFDLB"[o.i / 9].toString(), mx, my + textPaint.textSize * 0.35f, textPaint) }
            }
        }
        hitHolder[0] = stickers
    }
}
