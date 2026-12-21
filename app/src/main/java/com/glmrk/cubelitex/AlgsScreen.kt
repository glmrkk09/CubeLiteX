package com.glmrk.cubelitex

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class AlgUi {
    var detail by mutableStateOf<Pair<String, Int>?>(null)
    var review by mutableStateOf(false)
    var tutorial by mutableStateOf(false)
    var queue by mutableStateOf<List<Pair<String, Int>>>(emptyList())
    var k by mutableIntStateOf(0)
    var showAns by mutableStateOf(false)
    val nro = mutableStateMapOf("FR" to true)
}

fun startReview(vm: AppVM, ui: AlgUi, ctx: Context) {
    val q = vm.dueList().take(20).map { it.k to it.i }
    if (q.isEmpty()) {
        toast(ctx, if (vm.learned.values.any { it }) "Nothing due right now" else "Mark some algs as learned first")
        return
    }
    ui.queue = q
    ui.k = 0
    ui.showAns = false
    ui.review = true
}

@Composable
fun AlgsScreen(vm: AppVM, ui: AlgUi, set: String) {
    val p = LocalPal.current
    val ctx = LocalContext.current
    var q by remember(set) { mutableStateOf("") }
    val list = AlgSets.sets[set] ?: return
    val ql = q.trim().lowercase()
    val found = remember(set, ql) { list.withIndex().filter { ql.isEmpty() || (it.value.n + " " + it.value.a).lowercase().contains(ql) }.toList() }
    val due = vm.dueList().size
    val total = vm.learned.values.count { it }

    LazyVerticalGrid(
        GridCells.Adaptive(112.dp), Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            BigBtn(
                "Review learned algs", if (total > 0) "$due due now" else "Mark algs as learned to start",
                Brush.linearGradient(listOf(Color(0xFF12B856), Color(0xFF20E070)))
            ) { startReview(vm, ui, ctx) }
        }
        if (set == "f2l" || set == "pseudo") item(span = { GridItemSpan(maxLineSpan) }) {
            BigBtn(
                "Pseudoslotting tutorial", "Pair pieces that don't belong together — using a temporary D turn",
                Brush.linearGradient(listOf(Color(0xFF673AB7), Color(0xFF9D7BFF)))
            ) { ui.tutorial = true }
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            OutlinedTextField(
                q, { q = it }, Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(20.dp),
                placeholder = { Text("Search name or alg") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false)
            )
        }
        if (set == "norot") {
            val sec = listOf("FR" to "Front right", "FL" to "Front left", "BR" to "Back right", "BL" to "Back left")
            for ((k, title) in sec) {
                val shown = found.filter { it.value.n.endsWith("· $k") }
                if (shown.isEmpty()) continue
                val all = list.filter { it.n.endsWith("· $k") }
                val lr = all.count { vm.isLearned(it.id) }
                val open = ql.isNotEmpty() || ui.nro[k] == true
                item(span = { GridItemSpan(maxLineSpan) }, key = "h$k") {
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(p.card2).border(1.dp, p.line, RoundedCornerShape(18.dp))
                            .clickable { if (ql.isEmpty()) ui.nro[k] = !open }.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(title, color = p.fg, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                        Text("$lr/${all.size}", color = p.mut, fontSize = 12.sp, modifier = Modifier.padding(start = 8.dp).weight(1f))
                        Text(if (open) "▴" else "▾", color = if (open) p.ac else p.mut, fontSize = 16.sp)
                    }
                }
                if (open) items(shown, key = { it.value.id }) { iv -> AlgCard(iv.value, vm.isLearned(iv.value.id)) { ui.detail = set to iv.index } }
            }
        } else {
            items(found, key = { it.value.id }) { iv -> AlgCard(iv.value, vm.isLearned(iv.value.id)) { ui.detail = set to iv.index } }
        }
        item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
private fun BigBtn(title: String, sub: String, brush: Brush, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(brush).clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Text(title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
        Text(sub, color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
    }
}

@Composable
private fun AlgCard(a: AlgCase, learned: Boolean, onClick: () -> Unit) {
    val p = LocalPal.current
    val shape = RoundedCornerShape(22.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(p.card).border(1.dp, if (learned) lerp(p.line, OK, 0.6f) else p.line, shape).clickable(onClick = onClick)
    ) {
        Text(
            a.n, Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(lerp(p.card2, p.ac, 0.14f), p.card2))).padding(horizontal = 6.dp, vertical = 8.dp),
            color = p.fg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, maxLines = 1
        )
        Box(Modifier.fillMaxWidth().height(4.dp).background(if (learned) OK else p.line))
        Box(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 12.dp), contentAlignment = Alignment.Center) {
            AlgDiagram(a, Modifier.fillMaxWidth(0.84f))
        }
    }
}

@Composable
private fun Pill(text: String, col: Color) {
    Text(
        text, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(col).padding(horizontal = 8.dp, vertical = 3.dp)
    )
}

@Composable
private fun NavTxt(t: String, onClick: () -> Unit) {
    val p = LocalPal.current
    Box(Modifier.size(40.dp).clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(t, color = p.fg, fontSize = 26.sp)
    }
}

@Composable
fun AlgDetailSheet(vm: AppVM, ui: AlgUi, onWatch: (String) -> Unit, onPractice: (String) -> Unit) {
    val holder = remember { arrayOf<Pair<String, Int>?>(null) }
    ui.detail?.let { holder[0] = it }
    val cur = holder[0]
    Sheet(ui.detail != null, { ui.detail = null }) {
        if (cur != null) DetailBody(vm, ui, cur.first, cur.second, onWatch, onPractice)
    }
}

@Composable
private fun ColumnScope.DetailBody(vm: AppVM, ui: AlgUi, t: String, i: Int, onWatch: (String) -> Unit, onPractice: (String) -> Unit) {
    val p = LocalPal.current
    val ctx = LocalContext.current
    val l = AlgSets.sets[t] ?: return
    val a = l[i]
    val rec = remember(t, i) { AlgSets.recOf(t, a) }
    val saved = vm.notes[a.id]
    var algIn by remember(a.id) { mutableStateOf(saved?.alg ?: "") }
    var noteIn by remember(a.id) { mutableStateOf(saved?.note ?: "") }
    val sc = remember(a.id) { ScrollState(0) }
    val learned = vm.isLearned(a.id)
    val showTut = t == "f2l" || t == "pseudo"

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        NavTxt("‹") { ui.detail = t to ((i - 1 + l.size) % l.size) }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(a.title, color = p.fg, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
            Text(rec.title, color = p.mut, fontSize = 12.sp, textAlign = TextAlign.Center)
        }
        NavTxt("›") { ui.detail = t to ((i + 1) % l.size) }
    }
    Column(Modifier.weight(1f, fill = false).verticalScroll(sc)) {
        Box(Modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) { AlgDiagram(a, Modifier.width(130.dp)) }
        Lbl("Recognition")
        Text(rich(rec.how), color = p.fg, fontSize = 14.sp, lineHeight = 20.sp)
        Lbl("Algorithm")
        AlgBox(a.a)
        Lbl("My alg & notes")
        OutlinedTextField(
            algIn, { algIn = it; vm.setNote(a.id, algIn, noteIn) }, Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(14.dp),
            isError = algIn.trim().isNotEmpty() && CubeSim.parse(algIn.trim()) == null,
            placeholder = { Text("Your preferred alg (optional)") },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false)
        )
        OutlinedTextField(
            noteIn, { noteIn = it; vm.setNote(a.id, algIn, noteIn) }, Modifier.fillMaxWidth().padding(top = 6.dp), minLines = 2, shape = RoundedCornerShape(14.dp),
            placeholder = { Text("Notes, finger tricks, recognition...") }
        )
        if (t == "f2l" || (t == "norot" && a.x.isEmpty())) {
            Lbl("Pair → Slot")
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(p.card2).border(1.dp, p.line, RoundedCornerShape(14.dp)).padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Pill("1 · Pair", p.ac)
                    Text(a.p.ifEmpty { "already paired" }, color = p.fg, fontFamily = FontFamily.Monospace, fontSize = 14.sp)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Pill("2 · Slot", OK)
                    Text(a.s, color = p.fg, fontFamily = FontFamily.Monospace, fontSize = 14.sp)
                }
            }
        }
        Lbl("Setup (scramble)")
        AlgBox(CubeSim.invert(a.a), muted = true)
    }
    ActRow {
        ActBtn("Copy", Modifier.weight(1f)) {
            (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("algorithm", vm.myAlg(a)))
            toast(ctx, "Algorithm copied!")
        }
        ActBtn("Watch 3D", Modifier.weight(1f), kind = 1) { onWatch(vm.myAlg(a)) }
    }
    if (showTut) {
        ActRow {
            ActBtn("Practice", Modifier.weight(1f)) { onPractice(vm.myAlg(a)) }
            ActBtn("Pseudoslotting", Modifier.weight(1f)) { ui.detail = null; ui.tutorial = true }
        }
        ActRow {
            ActBtn(if (learned) "✓ Learned" else "Mark learned", Modifier.weight(1f), kind = if (learned) 2 else 0) { vm.toggleLearned(a.id) }
            Spacer(Modifier.weight(1f))
        }
    } else {
        ActRow {
            ActBtn("Practice", Modifier.weight(1f)) { onPractice(vm.myAlg(a)) }
            ActBtn(if (learned) "✓ Learned" else "Mark learned", Modifier.weight(1f), kind = if (learned) 2 else 0) { vm.toggleLearned(a.id) }
        }
    }
}

@Composable
fun ReviewSheet(vm: AppVM, ui: AlgUi) {
    val ctx = LocalContext.current
    Sheet(ui.review, { ui.review = false }) {
        val q = ui.queue.getOrNull(ui.k)
        if (q != null) ReviewBody(vm, ui, q.first, q.second) { r ->
            val a = AlgSets.sets[q.first]!![q.second]
            vm.rate(a, r)
            ui.k++
            ui.showAns = false
            if (ui.k >= ui.queue.size) {
                ui.review = false
                toast(ctx, "Review done!")
            }
        }
    }
}

@Composable
private fun ColumnScope.ReviewBody(vm: AppVM, ui: AlgUi, t: String, i: Int, onRate: (String) -> Unit) {
    val p = LocalPal.current
    val a = AlgSets.sets[t]!![i]
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Review ${ui.k + 1}/${ui.queue.size}", color = p.fg, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        Text(a.title, color = p.mut, fontSize = 12.sp)
    }
    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
        Box(Modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) { AlgDiagram(a, Modifier.width(130.dp)) }
        Lbl("Recall the alg, then check")
        AlgBox(vm.myAlg(a), modifier = Modifier.alpha(if (ui.showAns) 1f else 0f))
    }
    if (!ui.showAns) {
        ActRow { ActBtn("Show alg", Modifier.weight(1f), kind = 1) { ui.showAns = true } }
    } else {
        ActRow {
            ActBtn("Forgot", Modifier.weight(1f)) { onRate("again") }
            ActBtn("Slow", Modifier.weight(1f)) { onRate("slow") }
        }
        ActRow {
            ActBtn("Good", Modifier.weight(1f), kind = 1) { onRate("good") }
            ActBtn("Easy", Modifier.weight(1f), kind = 2) { onRate("easy") }
        }
    }
}

@Composable
fun TutorialSheet(ui: AlgUi, onDemo: (String) -> Unit) {
    val p = LocalPal.current
    Sheet(ui.tutorial, { ui.tutorial = false }) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Pseudoslotting", color = p.fg, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text("Advanced F2L technique", color = p.mut, fontSize = 12.sp)
            }
            IconButton({ ui.tutorial = false }) { Icon(Icons.Filled.Close, "Close", tint = p.fg) }
        }
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            Text(
                rich("Normally you pair a corner with the edge it matches. In <b>pseudoslotting</b> you pair up and insert a corner and an edge that <b>don't normally belong together</b>, because the bottom (D) layer is <b>temporarily turned</b>. When you turn D back, the pieces line up and the slot is solved, often in fewer moves or with the next pair already set up."),
                color = p.fg, fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 10.dp)
            )
            Lbl("The 4 steps")
            listOf(
                "<b>Spot it.</b> Find a corner and an edge that would be a matching pair <i>if the bottom layer were turned</i> one step (D, D' or D2).",
                "<b>Shift.</b> Turn the D layer so the slot lines up with the pair. This opens a slot at the front right for pieces that don't normally go there.",
                "<b>Insert.</b> Pair the pieces and insert them with an ordinary F2L algorithm (for example R U R').",
                "<b>Unshift.</b> Turn D back by the same amount. The corner and edge now sit in their real slot, correctly paired."
            ).forEachIndexed { n, s ->
                Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.Top) {
                    Text("${n + 1}", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 2.dp).size(22.dp).clip(RoundedCornerShape(11.dp)).background(p.ac).padding(top = 3.dp))
                    Text(rich(s), color = p.fg, fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.padding(start = 10.dp))
                }
            }
            Lbl("Formula")
            AlgBox("Dᵏ  +  normal insert  +  D⁻ᵏ")
            Lbl("Watch it in 3D (starts from the case, then solves it)")
            listOf("D R U R' D'", "D' R U' R' D", "D2 R U R' D2", "D' R U' R' D'", "D F' U' F D'").forEach { alg ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(14.dp)).background(p.card2).border(1.dp, p.line, RoundedCornerShape(14.dp)).padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(alg, color = p.fg, fontFamily = FontFamily.Monospace, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    ActBtn("▶ Watch", kind = 1) { onDemo(alg) }
                }
            }
            Lbl("Tips")
            listOf(
                "Turning D moves every bottom corner and cross edge. Slots you already solved look broken while D is turned, which is fine as long as you turn D back the same amount before you finish.",
                "It pays off when the D turn is just one move and the insert is shorter than the normal solution, or when the D turn also fixes your cross alignment.",
                "Practise with the demos above: pause after the first D and look at which pieces now face each other."
            ).forEach { s ->
                Row(Modifier.padding(vertical = 3.dp)) {
                    Text("•", color = p.ac, fontSize = 14.sp)
                    Text(s, color = p.fg, fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
        ActRow { ActBtn("Got it", Modifier.weight(1f), kind = 1) { ui.tutorial = false } }
    }
}
