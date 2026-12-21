package com.glmrk.cubelitex

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private val AO12_COL = Color(0xFF4DB8FF)

/** Time text with the decimals drawn smaller (same trick as the web `<span>` in `.hm b`). */
fun bigTime(text: String, sizeSp: Float) = buildAnnotatedString {
    val i = text.indexOf('.')
    if (i < 0) append(text) else {
        append(text.substring(0, i))
        withStyle(SpanStyle(fontSize = (sizeSp * 0.62f).sp, fontWeight = FontWeight.Medium)) { append(text.substring(i)) }
    }
}

private fun nearestIdx(x: Float, widthPx: Float, padL: Float, padR: Float, cnt: Int): Int {
    val w = (widthPx - padL - padR).coerceAtLeast(1f)
    return (((x - padL) / w) * (cnt - 1)).roundToInt().coerceIn(0, cnt - 1)
}

@Composable
fun HistChart(list: List<Solve>, title: String, dec: Int, onOpen: (Solve) -> Unit) {
    val p = LocalPal.current
    var range by remember { mutableIntStateOf(50) }
    var showS by remember { mutableStateOf(true) }
    var show5 by remember { mutableStateOf(true) }
    var show12 by remember { mutableStateOf(true) }
    var sel by remember { mutableStateOf<Int?>(null) }

    val v = remember(list) { list.map(::eff) }
    val a5 = remember(v) { v.indices.map { ao(v, it, 5) } }
    val a12 = remember(v) { v.indices.map { ao(v, it, 12) } }
    val pbAt = remember(v) {
        val out = BooleanArray(v.size); var best: Long? = null
        for (i in v.indices) {
            val t = v[i]
            if (t == INF) continue
            if (best != null && t < best) out[i] = true
            if (best == null || t < best) best = t
        }
        out
    }
    val n = v.size
    LaunchedEffect(range, n) { sel = null }

    val start = if (range == 0) 0 else maxOf(0, n - range)
    val cnt = n - start
    if (cnt < 2) return

    // visible values -> y range
    val vis = ArrayList<Long>()
    for (i in start until n) {
        if (showS && v[i] != INF) vis.add(v[i])
        if (show5) a5[i]?.let { if (it != INF) vis.add(it) }
        if (show12) a12[i]?.let { if (it != INF) vis.add(it) }
    }
    if (vis.size < 2) for (i in start until n) if (v[i] != INF) vis.add(v[i])
    if (vis.size < 2) return
    val rawMn = vis.min().toFloat(); val rawMx = vis.max().toFloat()
    val pad = ((rawMx - rawMn) * 0.08f).coerceAtLeast(50f)
    val lo = rawMn - pad; val hi = rawMx + pad

    // headline
    var cur: Long? = null; var curLbl = "AO5 · NOW"
    for (i in n - 1 downTo start) { val x = a5[i]; if (x != null && x != INF) { cur = x; break } }
    if (cur == null) { curLbl = "LATEST"; for (i in n - 1 downTo start) if (v[i] != INF) { cur = v[i]; break } }
    var firstA5: Long? = null
    for (i in start until n) { val x = a5[i]; if (x != null && x != INF) { firstA5 = x; break } }
    val delta: Float? = if (firstA5 != null && cur != null && curLbl.startsWith("AO5") && firstA5 > 0)
        (cur - firstA5).toFloat() / firstA5 * 100f else null
    val fin = (start until n).map { v[it] }.filter { it != INF }
    val wBest = fin.minOrNull(); val wMean = if (fin.isEmpty()) null else fin.sum() / fin.size

    val shape = RoundedCornerShape(24.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(
            Brush.verticalGradient(listOf(OK.copy(alpha = .10f).compositeOver(p.card), p.card))
        ).border(1.dp, p.line, shape).padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 14.dp)
    ) {
        // header + range
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("PROGRESS · $title", color = p.mut, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, modifier = Modifier.weight(1f))
            listOf(25 to "25", 50 to "50", 100 to "100", 0 to "All").forEach { (r, l) ->
                val on = range == r
                Text(l, color = if (on) OK else p.mut, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 4.dp).clip(RoundedCornerShape(50))
                        .background(if (on) OK.copy(alpha = .18f) else Color.Transparent)
                        .border(1.dp, if (on) OK else p.line, RoundedCornerShape(50))
                        .clickable { range = r }.padding(horizontal = 10.dp, vertical = 5.dp))
            }
        }
        Spacer(Modifier.height(10.dp))
        // headline
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text(curLbl, color = p.mut, fontSize = 10.sp, letterSpacing = 1.2.sp)
                Text(fmt(cur, dec), style = TextStyle(brush = Brush.linearGradient(listOf(p.ac, OK)), fontSize = 38.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1).sp))
            }
            Column(horizontalAlignment = Alignment.End) {
                if (delta != null && Math.abs(delta) >= 0.05f) {
                    val faster = delta < 0
                    val col = if (faster) OK else GOLD
                    Text((if (faster) "▼ " else "▲ ") + String.format(Locale.US, "%.1f%%", Math.abs(delta)), color = col, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(col.copy(alpha = .16f)).padding(horizontal = 9.dp, vertical = 3.dp))
                    Spacer(Modifier.height(4.dp))
                }
                Text("Best  ${fmt(wBest, dec)}", color = p.mut, fontSize = 11.sp)
                Text("Mean  ${fmt(wMean, dec)}", color = p.mut, fontSize = 11.sp)
            }
        }
        Spacer(Modifier.height(8.dp))

        // chart
        val tm = rememberTextMeasurer()
        val lbl = TextStyle(color = p.mut, fontSize = 10.sp)
        BoxWithConstraints(Modifier.fillMaxWidth().height(210.dp)) {
            val boxW = maxWidth
            Canvas(
                Modifier.fillMaxSize()
                    .pointerInput(cnt) {
                        detectTapGestures { o ->
                            val k = nearestIdx(o.x, size.width.toFloat(), 44.dp.toPx(), 8.dp.toPx(), cnt)
                            sel = if (sel == k) null else k
                        }
                    }
                    .pointerInput(cnt) {
                        detectHorizontalDragGestures(
                            onDragStart = { o -> sel = nearestIdx(o.x, size.width.toFloat(), 44.dp.toPx(), 8.dp.toPx(), cnt) },
                            onHorizontalDrag = { ch, _ ->
                                sel = nearestIdx(ch.position.x, size.width.toFloat(), 44.dp.toPx(), 8.dp.toPx(), cnt)
                                ch.consume()
                            }
                        )
                    }
            ) {
                val padL = 44.dp.toPx(); val padR = 8.dp.toPx(); val padT = 12.dp.toPx(); val padB = 12.dp.toPx()
                val w = size.width - padL - padR; val h = size.height - padT - padB
                val bottom = padT + h
                fun xAt(k: Int) = padL + k.toFloat() / (cnt - 1) * w
                fun yAt(t: Long) = padT + (1f - (t - lo) / (hi - lo)) * h

                // grid + labels
                for (g in 0..3) {
                    val y = padT + h * g / 3f
                    drawLine(p.line.copy(alpha = .7f), Offset(padL, y), Offset(size.width - padR, y), 1.dp.toPx())
                    val r = tm.measure(fmt((hi - (hi - lo) * g / 3f).toLong(), 1), lbl)
                    drawText(r, topLeft = Offset(0f, y - r.size.height / 2f))
                }

                fun build(vals: (Int) -> Long?, fill: Boolean): Path {
                    val path = Path()
                    var px = 0f; var py = 0f; var has = false; var x0 = 0f
                    fun end() {
                        if (fill && has) { path.lineTo(px, bottom); path.lineTo(x0, bottom); path.close() }
                        has = false
                    }
                    for (k in 0 until cnt) {
                        val t = vals(start + k)
                        if (t == null || t == INF) { end(); continue }
                        val ox = xAt(k); val oy = yAt(t)
                        if (!has) { path.moveTo(ox, oy); x0 = ox; has = true }
                        else { val mx = (px + ox) / 2f; path.cubicTo(mx, py, mx, oy, ox, oy) }
                        px = ox; py = oy
                    }
                    end()
                    return path
                }

                val st = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                if (show5) drawPath(build({ a5[it] }, true), Brush.verticalGradient(listOf(OK.copy(alpha = .28f), OK.copy(alpha = 0f)), startY = padT, endY = bottom))
                if (show12) drawPath(build({ a12[it] }, false), AO12_COL, style = st)
                if (show5) drawPath(build({ a5[it] }, false), OK, style = st)
                if (showS) for (k in 0 until cnt) {
                    val i = start + k; val t = v[i]
                    if (t == INF) continue
                    if (pbAt[i]) drawCircle(GOLD, 5.dp.toPx(), Offset(xAt(k), yAt(t)))
                    else drawCircle(p.ac.copy(alpha = .6f), 3.dp.toPx(), Offset(xAt(k), yAt(t)))
                }
                sel?.let { s0 ->
                    val k = s0.coerceIn(0, cnt - 1); val i = start + k; val x = xAt(k)
                    drawLine(p.fg.copy(alpha = .35f), Offset(x, padT), Offset(x, bottom), 1.5.dp.toPx())
                    fun dot(t: Long?, c: Color) {
                        if (t != null && t != INF) {
                            drawCircle(p.card, 6.dp.toPx(), Offset(x, yAt(t)))
                            drawCircle(c, 4.dp.toPx(), Offset(x, yAt(t)))
                        }
                    }
                    if (show12) dot(a12[i], AO12_COL)
                    if (show5) dot(a5[i], OK)
                    if (showS) dot(v[i], if (pbAt[i]) GOLD else p.ac)
                }
            }

            // tooltip
            sel?.let { s0 ->
                val k = s0.coerceIn(0, cnt - 1); val i = start + k; val s = list[i]
                val tipW = 146.dp
                val padL = 44.dp; val usable = boxW - padL - 8.dp
                val cx: Dp = padL + usable * (k.toFloat() / (cnt - 1))
                val off = (cx - tipW / 2).coerceIn(0.dp, boxW - tipW)
                val tshape = RoundedCornerShape(16.dp)
                Column(
                    Modifier.offset(x = off, y = 0.dp).width(tipW).clip(tshape).background(p.card2).border(1.dp, p.line, tshape)
                        .clickable { onOpen(s) }.padding(horizontal = 11.dp, vertical = 8.dp)
                ) {
                    Text(SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(s.date)), color = p.mut, fontSize = 10.5.sp)
                    val tt = if (s.penalty == -1) "DNF" else fmt(eff(s), dec) + if (s.penalty == 2) "+" else ""
                    Text(bigTime(tt, 20f), color = if (s.penalty == -1) DANGER else p.fg, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Ao5 ${fmt(a5[i], dec)}", color = p.mut, fontSize = 11.sp)
                        Text("Ao12 ${fmt(a12[i], dec)}", color = p.mut, fontSize = 11.sp)
                    }
                    if (pbAt[i]) Text("★ PERSONAL BEST", color = GOLD, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 3.dp))
                    Text("Tap to open", color = p.mut.copy(alpha = .7f), fontSize = 9.5.sp, modifier = Modifier.padding(top = 3.dp))
                }
            }
        }

        // legend toggles
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            @Composable
            fun Leg(name: String, col: Color, on: Boolean, tap: () -> Unit) {
                Row(Modifier.clickable { tap() }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(RoundedCornerShape(50)).background(col.copy(alpha = if (on) 1f else .3f)))
                    Spacer(Modifier.width(6.dp))
                    Text(name, color = p.mut.copy(alpha = if (on) 1f else .4f), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Leg("Single", p.ac, showS) { showS = !showS }
            Leg("Ao5", OK, show5) { show5 = !show5 }
            Leg("Ao12", AO12_COL, show12) { show12 = !show12 }
        }

        // distribution
        if (fin.size >= 3) {
            Spacer(Modifier.height(10.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(p.line))
            Text("DISTRIBUTION", color = p.mut, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp, modifier = Modifier.padding(top = 10.dp, bottom = 6.dp))
            val mn = fin.min(); val mx = fin.max()
            val bins = 12
            val counts = IntArray(bins)
            fun bin(t: Long) = if (mx == mn) 0 else (((t - mn).toFloat() / (mx - mn)) * bins).toInt().coerceIn(0, bins - 1)
            fin.forEach { counts[bin(it)]++ }
            val peak = counts.max().coerceAtLeast(1)
            val selBin = sel?.let { s0 -> val t = v[start + s0.coerceIn(0, cnt - 1)]; if (t == INF) null else bin(t) }
            Canvas(Modifier.fillMaxWidth().height(64.dp)) {
                val bw = size.width / bins
                for (b in 0 until bins) {
                    if (counts[b] == 0) continue
                    val bh = counts[b].toFloat() / peak * (size.height - 4.dp.toPx())
                    val col = if (b == selBin) OK else p.ac.copy(alpha = .3f + .6f * counts[b] / peak)
                    drawRoundRect(col, Offset(b * bw + 2.dp.toPx(), size.height - bh), Size(bw - 4.dp.toPx(), bh), CornerRadius(4.dp.toPx(), 4.dp.toPx()))
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                Text(fmt(mn, dec), color = p.mut, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                Spacer(Modifier.weight(1f))
                Text("mean ${fmt(wMean, dec)}", color = p.mut, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                Spacer(Modifier.weight(1f))
                Text(fmt(mx, dec), color = p.mut, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
            }
        }
    }
}
