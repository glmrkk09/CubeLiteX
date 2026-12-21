package com.glmrk.cubelitex

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

internal fun timeText(s: Solve, dec: Int) = if (s.penalty == -1) "DNF" else fmt(eff(s), dec) + if (s.penalty == 2) "+" else ""

private class Info(val no: Int, val ao5: Long?, val ao12: Long?, val pb: Boolean, val tone: String, val frac: Float)

private sealed interface HItem { val key: String }
private class DayH(override val key: String, val label: String, val sub: String) : HItem
private class RowH(val s: Solve, val info: Info) : HItem { override val key: String get() = s.id }

/** Per solve: its number in the event, Ao5/Ao12 at that point, PB flag, tone and a 0..1 "closeness to best". */
private fun buildInfo(list: List<Solve>): Map<String, Info> {
    val out = HashMap<String, Info>()
    for ((_, g) in list.groupBy { it.event }) {
        val v = g.map(::eff)
        val fin = v.filter { it != INF }
        val best = fin.minOrNull() ?: INF
        val mean = if (fin.isEmpty()) 0.0 else fin.average()
        var bestSoFar: Long? = null
        for (i in g.indices) {
            val t = v[i]
            var pb = false
            if (t != INF) {
                if (bestSoFar != null && t < bestSoFar) pb = true
                if (bestSoFar == null || t < bestSoFar) bestSoFar = t
            }
            val tone = when {
                pb -> "pb"
                t == INF -> "bad"
                t <= mean -> "good"
                t <= mean * 1.15 -> "mid"
                else -> "low"
            }
            val frac = if (t == INF || t <= 0L || best == INF) 0f else (best.toFloat() / t).coerceIn(0.06f, 1f)
            out[g[i].id] = Info(i + 1, ao(v, i, 5), ao(v, i, 12), pb, tone, frac)
        }
    }
    return out
}

private fun dayKey(ms: Long): Int {
    val c = Calendar.getInstance(); c.timeInMillis = ms
    return c.get(Calendar.YEAR) * 1000 + c.get(Calendar.DAY_OF_YEAR)
}

private fun dayLabel(ms: Long): String {
    val k = dayKey(ms)
    val now = System.currentTimeMillis()
    return when (k) {
        dayKey(now) -> "Today"
        dayKey(now - 86_400_000L) -> "Yesterday"
        else -> SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(ms))
    }
}

@Composable
fun HistoryScreen(vm: AppVM) {
    val p = LocalPal.current
    var filter by remember { mutableStateOf("all") }
    var query by remember { mutableStateOf("") }
    val dec = vm.settings.dec

    val list = remember(vm.rev, filter) { vm.solves.filter { filter == "all" || it.event == filter } }
    val st = remember(list) { statsOf(list) }
    val worst = remember(list) { list.map(::eff).filter { it != INF }.maxOrNull() }
    val infoMap = remember(list) { buildInfo(list) }

    val chartEv = if (filter == "all") vm.settings.event else filter
    val chartList = remember(vm.rev, chartEv) { vm.solves.filter { it.event == chartEv } }

    val rows = remember(list, query, dec, infoMap) {
        val q = query.trim().lowercase()
        val shown = (if (q.isEmpty()) list else list.filter {
            (fmt(eff(it), dec) + " " + it.scramble + " " + it.event + " " + it.remark + " " + dayLabel(it.date)).lowercase().contains(q)
        }).asReversed()
        val out = ArrayList<HItem>()
        var curKey = -1
        var bucket = ArrayList<Solve>()
        fun flush() {
            if (bucket.isEmpty()) return
            val sub = "${bucket.size} solve${if (bucket.size == 1) "" else "s"}"
            out.add(DayH("d$curKey", dayLabel(bucket[0].date), sub))
            bucket.forEach { s -> infoMap[s.id]?.let { out.add(RowH(s, it)) } }
            bucket = ArrayList()
        }
        for (s in shown) {
            val k = dayKey(s.date)
            if (k != curKey) { flush(); curKey = k }
            bucket.add(s)
        }
        flush()
        out
    }
    val timeFmt = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 110.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                var m by remember { mutableStateOf(false) }
                Box {
                    Row(
                        Modifier.cardBox(20.dp).clickable { m = true }.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(lerp(p.card2, LAV, 0.16f))
                                .border(1.dp, LAV.copy(alpha = 0.25f), RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) { Text(if (filter == "all") "ALL" else filter.uppercase(), color = LAV, fontSize = 13.sp, maxLines = 1) }
                        Spacer(Modifier.width(10.dp))
                        Text(if (filter == "all") "All events" else EVENTS.first { it.first == filter }.second, color = p.fg, fontSize = 17.sp, maxLines = 1)
                        Icon(Icons.Filled.KeyboardArrowDown, null, tint = p.ac, modifier = Modifier.padding(start = 6.dp).size(24.dp))
                    }
                    DropdownMenu(m, { m = false }, containerColor = p.card) {
                        (listOf("all" to "All events") + EVENTS).forEach { (id, l) ->
                            DropdownMenuItem({ Text(l, color = if (id == filter) p.ac else p.fg) }, { filter = id; m = false })
                        }
                    }
                }
                Row(Modifier.weight(1f).cardBox(20.dp).padding(horizontal = 14.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Search, null, tint = p.ac, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(10.dp))
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) Text("Search time, date, scramble…", color = p.mut, fontSize = 15.sp, maxLines = 1)
                        BasicTextField(
                            query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
                            textStyle = TextStyle(color = p.fg, fontSize = 15.sp), cursorBrush = SolidColor(p.ac)
                        )
                    }
                    if (query.isNotEmpty()) Icon(Icons.Filled.Close, "Clear", tint = p.ac, modifier = Modifier.size(18.dp).clickable { query = "" })
                }
            }
        }
        item { Box(Modifier.padding(bottom = 6.dp)) { StatsCard(st, worst, dec, chartList, EVENTS.first { it.first == chartEv }.second) { vm.openSolve = it.id } } }
        if (rows.isEmpty()) item {
            Text(if (list.isEmpty()) "No solves yet" else "No matching solves", color = p.mut, modifier = Modifier.fillMaxWidth().padding(24.dp), textAlign = TextAlign.Center)
        }
        // timeline rows touch each other so the vertical rail is continuous
        items(rows, key = { it.key }) { h ->
            when (h) {
                is DayH -> DayHeader(h)
                is RowH -> SolveRow(h, dec, filter == "all", timeFmt) { vm.openSolve = h.s.id }
            }
        }
    }
}

private fun Modifier.rail(color: Color): Modifier = drawBehind {
    val x = 22.dp.toPx()
    drawLine(color, Offset(x, 0f), Offset(x, size.height), 3.dp.toPx())
}

@Composable
private fun DayHeader(h: DayH) {
    val p = LocalPal.current
    Row(
        Modifier.fillMaxWidth().rail(lerp(p.line, p.ac, 0.3f)).padding(top = 18.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.width(44.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size(22.dp).clip(CircleShape).background(p.bg).border(3.dp, p.ac, CircleShape))
        }
        Spacer(Modifier.width(14.dp))
        Text(h.label.uppercase(), color = p.fg, fontSize = 17.sp, letterSpacing = 1.sp, modifier = Modifier.weight(1f), maxLines = 1)
        Text(h.sub, color = p.mut, fontSize = 15.sp, modifier = Modifier.padding(end = 6.dp))
    }
}

@Composable
private fun SolveRow(h: RowH, dec: Int, showEvent: Boolean, timeFmt: SimpleDateFormat, onClick: () -> Unit) {
    val p = LocalPal.current
    val s = h.s
    val inf = h.info
    val tc = when (inf.tone) {
        "pb" -> GOLD
        "bad" -> DANGER
        "good" -> OK
        "mid" -> OK.copy(alpha = .8f)
        else -> OK.copy(alpha = .6f)
    }
    val dnf = s.penalty == -1
    Row(
        Modifier.fillMaxWidth().rail(lerp(p.line, p.ac, 0.3f)).clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(vertical = 10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            Modifier.padding(top = 6.dp).width(44.dp).height(30.dp).clip(RoundedCornerShape(10.dp))
                .background(if (inf.tone == "pb") tc else p.bg).border(2.dp, tc, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text("${inf.no}", color = if (inf.tone == "pb") Color(0xFF2A1200) else tc, fontSize = 15.sp, maxLines = 1)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f).padding(end = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(bigTime(timeText(s, dec), 34f), color = if (dnf) DANGER else p.fg, fontSize = 34.sp, maxLines = 1)
                    Text(timeFmt.format(Date(s.date)) + if (showEvent) " · ${s.event}" else "", color = p.mut, fontSize = 15.sp)
                }
                if (inf.pb) Tag("PB", Color(0xFF2A1200), GOLD)
            }
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(6.dp)).background(p.mut.copy(alpha = .22f))) {
                Box(Modifier.fillMaxWidth(inf.frac).fillMaxHeight().clip(RoundedCornerShape(6.dp)).background(tc))
            }
        }
    }
}

@Composable
private fun Tag(text: String, fg: Color, bg: Color) {
    Text(text, color = fg, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(bg).padding(horizontal = 12.dp, vertical = 3.dp))
}

/** "Stats & progress": a collapsible card with the numbers and the progress chart. */
@Composable
private fun StatsCard(st: StatBlock, worst: Long?, dec: Int, chartList: List<Solve>, chartTitle: String, onOpen: (Solve) -> Unit) {
    val p = LocalPal.current
    var open by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().cardBox(24.dp, fill = p.card2).animateContentSize()) {
        Row(Modifier.fillMaxWidth().clickable { open = !open }.padding(horizontal = 18.dp, vertical = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Stats & progress", color = p.fg, fontSize = 21.sp, modifier = Modifier.weight(1f))
            Text(if (open) "▲" else "▼", color = p.mut, fontSize = 13.sp, modifier = Modifier.padding(end = 40.dp))
        }
        if (open) {
            val sdTxt = st.sd?.let { String.format(Locale.US, "%.${minOf(3, dec + 1)}f", it / 1000) } ?: "–"
            val cells = listOf(
                "Solves" to st.n.toString(), "Best" to fmt(st.best, dec), "Worst" to fmt(worst, dec),
                "Mean" to fmt(st.mean, dec), "Deviation" to sdTxt, "Ao5" to fmt(st.ao5, dec),
                "Ao12" to fmt(st.ao12, dec), "Ao50" to fmt(st.ao50, dec), "Ao100" to fmt(st.ao100, dec),
                "Best Ao5" to fmt(st.bestAo5, dec), "Best Ao12" to fmt(st.bestAo12, dec)
            )
            Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                cells.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { (a, b) ->
                            Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(p.card).padding(10.dp)) {
                                Text(a.uppercase(), color = p.mut, fontSize = 11.sp, maxLines = 1)
                                Text(b, color = p.fg, fontSize = 20.sp, maxLines = 1)
                            }
                        }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                HistChart(chartList, chartTitle, dec, onOpen)
            }
        }
    }
}
