package com.glmrk.cubelitex

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke

private val CL: Map<Char, Color> = mapOf(
    'U' to Color(0xFFFDD835), 'D' to Color(0xFFF2F2F2), 'F' to Color(0xFF25B351),
    'B' to Color(0xFF2F6FE6), 'R' to Color(0xFFFF8A1E), 'L' to Color(0xFFE53935)
)
private val GR = Color(0xFF9B9B9B)
private val PANEL = Color(0xFF2B2B2B)
private val ISO_DARK = Color(0xFF17171A)

private val NV: Map<Char, IntArray> = mapOf(
    'U' to intArrayOf(0, -1, 0), 'D' to intArrayOf(0, 1, 0), 'F' to intArrayOf(0, 0, 1),
    'B' to intArrayOf(0, 0, -1), 'R' to intArrayOf(1, 0, 0), 'L' to intArrayOf(-1, 0, 0)
)

private fun cmllView(st: List<CubeSim.Sticker>): List<CubeSim.Sticker> = st.map { s ->
    if (Math.abs(s.o[0]) + Math.abs(s.o[1]) + Math.abs(s.o[2]) == 2) CubeSim.Sticker(s.o.copyOf(), NV[s.c]!!.copyOf(), 'x', s.o)
    else s
}

@Composable
fun AlgDiagram(c: AlgCase, modifier: Modifier = Modifier) {
    val kind = c.t
    val st = remember(c.id) { if (kind == "cmll") cmllView(c.state) else c.state }
    Canvas(modifier.aspectRatio(1f)) {
        val s = size.width / 200f
        when (kind) {
            "cmll" -> drawTop(st, true, false, s)
            "oll" -> drawTop(st, false, false, s)
            "pll" -> drawTop(st, true, true, s)
            else -> drawIso(st, s)
        }
    }
}

private fun DrawScope.rr(x: Float, y: Float, w: Float, h: Float, r: Float, col: Color, s: Float) {
    drawRoundRect(col, Offset(x * s, y * s), Size(w * s, h * s), CornerRadius(r * s, r * s))
}

private fun DrawScope.drawTop(st: List<CubeSim.Sticker>, pll: Boolean, arrowsOn: Boolean, s: Float) {
    val g = AlgSets.topGrid(st)
    val r = AlgSets.ring(st)
    val cs = 38f
    val gp = 5f
    val x0 = 38f
    fun pp(i: Int) = x0 + i * (cs + gp)
    fun col(c: Char?): Color = if (pll) (if (c == null) GR else CL[c] ?: GR) else (if (c == 'U') CL['U']!! else GR)
    rr(10f, 10f, 180f, 180f, 30f, PANEL, s)
    for (j in 0 until 3) for (i in 0 until 3) rr(pp(i), pp(j), cs, cs, 6f, col(g[j][i]), s)
    for (i in 0 until 3) {
        rr(pp(i), 21f, cs, 9f, 4.5f, col(r.b[i]), s)
        rr(pp(i), 170f, cs, 9f, 4.5f, col(r.f[i]), s)
        rr(21f, pp(i), 9f, cs, 4.5f, col(r.l[i]), s)
        rr(170f, pp(i), 9f, cs, 4.5f, col(r.r[i]), s)
    }
    if (!pll || !arrowsOn) return
    for (a in AlgSets.arrows(st)) {
        val x1 = pp(a.a[0] + 1) + 19f
        val y1 = pp(a.a[1] + 1) + 19f
        val x2 = pp(a.b[0] + 1) + 19f
        val y2 = pp(a.b[1] + 1) + 19f
        val dx = x2 - x1
        val dy = y2 - y1
        val len = Math.hypot(dx.toDouble(), dy.toDouble()).toFloat()
        val ux = dx / len
        val uy = dy / len
        val px = -uy
        val py = ux
        val sx = x1 + ux * (if (a.two) 10f else 6f)
        val sy = y1 + uy * (if (a.two) 10f else 6f)
        val ex = x2 - ux * 10f
        val ey = y2 - uy * 10f
        drawLine(Color.Black, Offset(sx * s, sy * s), Offset(ex * s, ey * s), strokeWidth = 2.4f * s, cap = StrokeCap.Round)
        fun head(x: Float, y: Float, vx: Float, vy: Float) {
            val path = Path().apply {
                moveTo(x * s, y * s)
                lineTo((x - vx * 9f + px * 5f) * s, (y - vy * 9f + py * 5f) * s)
                lineTo((x - vx * 9f - px * 5f) * s, (y - vy * 9f - py * 5f) * s)
                close()
            }
            drawPath(path, Color.White)
            drawPath(path, Color.Black, style = Stroke(width = 1.3f * s, join = StrokeJoin.Round))
        }
        head(ex, ey, ux, uy)
        if (a.two) head(sx, sy, -ux, -uy)
    }
}

private fun DrawScope.drawIso(st: List<CubeSim.Sticker>, s: Float) {
    val k = 27f
    val cx = 100f
    val cy = 100f
    fun pr(x: Float, y: Float, z: Float) = Offset((cx + (x - z) * .866f * k) * s, (cy + ((x + z) * .5f + y) * k) * s)
    fun poly(pts: List<Offset>): Path = Path().apply {
        moveTo(pts[0].x, pts[0].y)
        for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y)
        close()
    }
    val dark = listOf(
        listOf(floatArrayOf(-1.5f, -1.5f, 1.5f), floatArrayOf(1.5f, -1.5f, 1.5f), floatArrayOf(1.5f, 1.5f, 1.5f), floatArrayOf(-1.5f, 1.5f, 1.5f)),
        listOf(floatArrayOf(1.5f, -1.5f, -1.5f), floatArrayOf(1.5f, -1.5f, 1.5f), floatArrayOf(1.5f, 1.5f, 1.5f), floatArrayOf(1.5f, 1.5f, -1.5f)),
        listOf(floatArrayOf(-1.5f, -1.5f, -1.5f), floatArrayOf(1.5f, -1.5f, -1.5f), floatArrayOf(1.5f, -1.5f, 1.5f), floatArrayOf(-1.5f, -1.5f, 1.5f))
    )
    for (q in dark) {
        val path = poly(q.map { pr(it[0], it[1], it[2]) })
        drawPath(path, ISO_DARK)
        drawPath(path, ISO_DARK, style = Stroke(width = 3f * s, join = StrokeJoin.Round))
    }
    val corners = listOf(intArrayOf(1, 1), intArrayOf(1, -1), intArrayOf(-1, -1), intArrayOf(-1, 1))
    for (sk in st) {
        val n = sk.n
        val a: FloatArray
        val b: FloatArray
        if (n[2] == 1) { a = floatArrayOf(1f, 0f, 0f); b = floatArrayOf(0f, 1f, 0f) }
        else if (n[0] == 1) { a = floatArrayOf(0f, 0f, 1f); b = floatArrayOf(0f, 1f, 0f) }
        else if (n[1] == -1) { a = floatArrayOf(1f, 0f, 0f); b = floatArrayOf(0f, 0f, 1f) }
        else continue
        val c0 = sk.p[0] + n[0] * .5f
        val c1 = sk.p[1] + n[1] * .5f
        val c2 = sk.p[2] + n[2] * .5f
        val e = .45f
        val q = corners.map { (i, j) ->
            pr(c0 + e * (i * a[0] + j * b[0]), c1 + e * (i * a[1] + j * b[1]), c2 + e * (i * a[2] + j * b[2]))
        }
        val ctr = Math.abs(sk.o[0]) + Math.abs(sk.o[1]) + Math.abs(sk.o[2]) == 1
        val gray = sk.o[1] == -1 && !ctr
        val path = poly(q)
        drawPath(path, if (gray) GR else CL[sk.c] ?: GR)
        drawPath(path, ISO_DARK, style = Stroke(width = 1f * s, join = StrokeJoin.Round))
    }
}
