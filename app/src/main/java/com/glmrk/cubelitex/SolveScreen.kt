package com.glmrk.cubelitex

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel

private class MethodInfo(val id: String, val title: String, val blurb: String, val tag: String, val pips: Int, val a: Color, val b: Color, val icon: ImageVector)

private val METHODS = listOf(
    MethodInfo("begin", "Beginner", "Layer by layer with a few easy algorithms.", "Most moves", 1, Color(0xFF34D399), Color(0xFF059669), Icons.Filled.Layers),
    MethodInfo("cfop", "CFOP", "Cross, F2L, OLL, PLL. The speedcuber's choice.", "Balanced", 3, Color(0xFFFFB020), Color(0xFFF97316), Icons.Filled.Bolt),
    MethodInfo("roux", "Roux", "Two side blocks, then only M and U turns.", "Efficient", 4, Color(0xFF38BDF8), Color(0xFF2563EB), Icons.Filled.ViewColumn),
    MethodInfo("kociemba", "Fewest moves", "A computer search for the shortest solution.", "Shortest", 2, Color(0xFFF472B6), Color(0xFF9333EA), Icons.Filled.GpsFixed)
)

@Composable
fun SolveScreen(vm: SolveVM = viewModel()) {
    val p = LocalPal.current
    var camOpen by remember { mutableStateOf(false) }
    if (camOpen) ScanDialog(vm) { camOpen = false }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "Pick a colour, then tap stickers on the cube. Drag to rotate, pinch to zoom. Starts white top, green front; the centres decide each side.",
            color = p.mut, fontSize = 16.sp, lineHeight = 24.sp,
            modifier = Modifier.fillMaxWidth().cardBox(22.dp, fill = p.card.copy(alpha = 0.55f), stroke = p.line, glow = false).padding(horizontal = 18.dp, vertical = 16.dp)
        )
        Palette(vm)
        CubeStage(vm)
        AlgReader(vm) { camOpen = true }
        // playback belongs with the cube you just loaded, not stranded at the very top
        PlayBar(vm)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Btn("Solve", Modifier.weight(1.7f), primary = true, enabled = !vm.solving) { vm.solve() }
            Btn("Solved", Modifier.weight(1f)) { vm.standard() }
            Btn("Clear", Modifier.weight(1f)) { vm.clear() }
        }
        // method picker stays right here, above the (possibly long) step-by-step tutorial,
        // so it's never buried below it
        Text("Solving method", color = p.fg, fontSize = 18.sp, modifier = Modifier.padding(top = 6.dp))
        MethodGrid(vm)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Explain each step while playing", color = p.fg, fontSize = 16.sp, modifier = Modifier.weight(1f))
            Switch(vm.guideOn, { vm.onGuideToggle(it) }, colors = SwitchDefaults.colors(checkedTrackColor = p.ac, checkedThumbColor = Color.White, uncheckedThumbColor = Color.White, uncheckedTrackColor = p.line, uncheckedBorderColor = Color.Transparent))
        }
        OutputCard(vm)
        Spacer(Modifier.height(110.dp))
    }
}

@Composable
private fun Btn(text: String, modifier: Modifier = Modifier, primary: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    val p = LocalPal.current
    val shape = RoundedCornerShape(20.dp * LocalUi.current.r)
    val bg = if (primary) Modifier.background(Brush.linearGradient(listOf(p.ac, lerp(p.ac, Color.Black, 0.35f)))) else Modifier.background(p.card)
    Box(
        modifier.clip(shape).then(bg).border(1.dp, if (primary) Color.Transparent else p.line, shape)
            .clickable(enabled = enabled, onClick = onClick).padding(vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) { Text(text, color = if (primary) Color.White else p.fg, fontSize = 16.sp) }
}

@Composable
private fun PlayBar(vm: SolveVM) {
    val p = LocalPal.current
    val on = vm.ready
    Row(
        Modifier.fillMaxWidth().cardBox(28.dp).padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val tint = if (on) p.fg else p.mut.copy(alpha = 0.6f)
        OutBtn(Icons.Filled.SkipPrevious, "Step back", tint, on) { vm.prev() }
        val pshape = RoundedCornerShape(16.dp * LocalUi.current.r)
        Row(
            Modifier.width(82.dp).height(44.dp).clip(pshape).background(if (on) p.ac else p.card2.copy(alpha = 0.7f), pshape)
                .clickable(enabled = on) { vm.togglePlay() },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center
        ) {
            Icon(if (vm.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, null, tint = if (on) Color.White else tint, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(4.dp))
            Text(if (vm.playing) "Pause" else "Play", color = if (on) Color.White else tint, fontSize = 17.sp, maxLines = 1)
        }
        OutBtn(Icons.Filled.SkipNext, "Step forward", tint, on) { vm.next() }
        OutBtn(Icons.Filled.Replay, "Restart", tint, on) { vm.restart() }
        Icon(Icons.Filled.Bolt, null, tint = WARN, modifier = Modifier.size(22.dp))
        SoftSlider(vm.speed, { vm.speed = it }, 0.25f..4f, Modifier.weight(1f), step = 0.25f)
        Text("${"%.2f".format(vm.speed).trimEnd('0').trimEnd('.')}x", color = p.fg, fontSize = 15.sp, modifier = Modifier.padding(horizontal = 4.dp))
    }
}

@Composable
private fun OutBtn(icon: ImageVector, desc: String, tint: Color, enabled: Boolean, onClick: () -> Unit) {
    val p = LocalPal.current
    val shape = RoundedCornerShape(16.dp * LocalUi.current.r)
    Box(
        Modifier.size(44.dp).clip(shape).border(1.dp, p.line, shape).clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon(icon, desc, tint = tint, modifier = Modifier.size(24.dp)) }
}

@Composable
private fun Palette(vm: SolveVM) {
    val p = LocalPal.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PAL_COLORS.forEachIndexed { i, c ->
            val on = vm.sel == i
            val n = vm.st.count { it == i }
            val shape = RoundedCornerShape(16.dp * LocalUi.current.r)
            Box(
                Modifier.weight(1f).height(48.dp).clip(shape).background(c)
                    .border(if (on) 4.dp else 1.dp, if (on) p.ac else p.line, shape).clickable { vm.sel = i },
                contentAlignment = Alignment.BottomEnd
            ) { Text("$n/9", color = Color.Black.copy(alpha = 0.75f), fontSize = 13.sp, modifier = Modifier.padding(end = 8.dp, bottom = 3.dp)) }
        }
    }
}

@Composable
private fun CubeStage(vm: SolveVM) {
    val p = LocalPal.current
    Box(Modifier.fillMaxWidth().height(370.dp).cardBox(36.dp, stroke = p.line)) {
        Cube3D(vm.cur, vm.view, vm.turn, vm.flagged, onTap = { vm.paint(it) })
        Column(Modifier.align(Alignment.TopEnd).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ZBtn(Icons.Filled.Add, "Zoom in") { vm.zoomTo(vm.view.zm * 1.2f) }
            ZBtn(Icons.Filled.Remove, "Zoom out") { vm.zoomTo(vm.view.zm / 1.2f) }
            ZBtn(Icons.Filled.FitScreen, "Fit cube") { vm.zoomTo(1f) }
            ZBtn(Icons.Filled.Sync, "Reset view") { vm.view.rx = 25f; vm.view.ry = -35f; vm.zoomTo(1f) }
        }
        AnimatedVisibility(vm.guide != null, Modifier.align(Alignment.BottomCenter), enter = fadeIn(), exit = fadeOut()) {
            val g = vm.guide
            if (g != null) {
                Column(
                    Modifier.fillMaxWidth().padding(10.dp).clip(RoundedCornerShape(18.dp)).background(p.bg.copy(alpha = 0.92f))
                        .border(1.dp, p.line, RoundedCornerShape(18.dp)).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(g.title, color = p.fg, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    g.what?.let { Text(it, color = p.fg, fontSize = 13.5.sp, lineHeight = 18.sp) }
                    g.sub?.let { Text(it, color = p.ac, fontSize = 13.5.sp) }
                    g.why?.let { Text("Why: $it", color = p.mut, fontSize = 13.sp, lineHeight = 17.sp) }
                }
            }
        }
    }
}

@Composable
private fun ZBtn(icon: ImageVector, label: String, onClick: () -> Unit) {
    val p = LocalPal.current
    val shape = RoundedCornerShape(14.dp * LocalUi.current.r)
    Box(Modifier.size(40.dp).clip(shape).background(p.card, shape).border(1.dp, p.line, shape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center) { Icon(icon, label, tint = p.fg, modifier = Modifier.size(22.dp)) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OutputCard(vm: SolveVM) {
    val p = LocalPal.current
    val note = vm.solvedNote
    val msg = vm.message
    if (msg != null) {
        Text(msg, color = if (vm.messageErr) DANGER else p.fg,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(p.card).border(1.dp, if (vm.messageErr) DANGER else p.line, RoundedCornerShape(18.dp)).padding(14.dp))
        return
    }
    if (note != null) {
        Text(note, color = p.fg, fontWeight = FontWeight.Bold,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(p.card).border(1.dp, p.line, RoundedCornerShape(18.dp)).padding(14.dp))
        return
    }
    if (vm.stages.isEmpty()) return
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(p.card).border(1.dp, p.line, RoundedCornerShape(18.dp)).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("${vm.steps.size} moves", color = p.mut, fontSize = 12.sp)
        Text(vm.nowText, color = p.fg, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        var k = 0
        if (vm.flipped) {
            StageBlock("0. Orientation", 1, "Flip the cube so white is on the bottom.", listOf("x2"), 0, vm.pos)
            k = 1
        }
        vm.stages.forEachIndexed { i, s ->
            StageBlock("${i + 1}. ${s.n}", s.mv.size, s.what + "\nWhy: " + s.why, s.mv, k, vm.pos)
            k += s.mv.size
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StageBlock(title: String, count: Int, why: String, moves: List<String>, start: Int, pos: Int) {
    val p = LocalPal.current
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(p.card2).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = p.fg, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f))
            Text("$count moves", color = p.mut, fontSize = 11.sp)
        }
        Text(why, color = p.mut, fontSize = 12.sp, lineHeight = 16.sp)
        if (moves.isEmpty()) Text("nothing to do", color = p.mut, fontSize = 12.sp)
        else FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            moves.forEachIndexed { j, t ->
                val cur = start + j == pos - 1
                Text(t, color = if (cur) Color.White else p.fg, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(if (cur) p.ac else p.card).border(1.dp, p.line, RoundedCornerShape(10.dp)).padding(horizontal = 10.dp, vertical = 5.dp))
            }
        }
    }
}

@Composable
private fun AlgReader(vm: SolveVM, onScan: () -> Unit) {
    val p = LocalPal.current
    Column(Modifier.fillMaxWidth().cardBox(34.dp).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text("Load your cube", color = p.fg, fontSize = 20.sp, modifier = Modifier.weight(1f))
            Text("Camera or algorithm", color = p.mut, fontSize = 15.sp)
        }
        val gshape = RoundedCornerShape(24.dp * LocalUi.current.r)
        val green = Color(0xFF10B981)
        Row(
            Modifier.fillMaxWidth().shadow(14.dp, gshape, ambientColor = green, spotColor = green).clip(gshape)
                .background(Brush.linearGradient(listOf(Color(0xFF34D399), Color(0xFF059669)))).border(1.dp, Color.White.copy(alpha = 0.25f), gshape)
                .clickable(onClick = onScan).padding(vertical = 22.dp),
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Outlined.PhotoCamera, null, tint = Color.White, modifier = Modifier.size(30.dp))
            Text("  Scan cube with camera", color = Color.White, fontSize = 21.sp)
        }
        val bad = vm.scanMsg.contains("⚠") || (vm.flagged.isNotEmpty() && !vm.scanMsg.contains("not a valid"))
        val scanText = if (vm.flagged.isNotEmpty() && !vm.scanMsg.contains("not a valid"))
            "⚠ ${vm.flagged.size} sticker${if (vm.flagged.size > 1) "s" else ""} look uncertain (outlined in pink): glare, shadow or two similar colors. Pick a color above and tap each one to fix it, or rescan."
        else vm.scanMsg
        if (scanText.isNotEmpty()) Text(
            scanText, color = if (bad) DANGER else p.fg, fontSize = 14.sp,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(p.card2).border(1.dp, if (bad) DANGER else p.line, RoundedCornerShape(14.dp)).padding(12.dp)
        )
        Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(top = 6.dp)) {
            Text("Algorithm reader", color = p.fg, fontSize = 20.sp, modifier = Modifier.weight(1f))
            Text("Type moves, see them on the cube", color = p.mut, fontSize = 14.sp)
        }
        OutlinedTextField(
            vm.algText, { vm.algText = it }, Modifier.fillMaxWidth(), singleLine = true,
            placeholder = { Text("e.g. R U R' U' or F R U R' U' F'") },
            shape = RoundedCornerShape(18.dp),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { vm.applyAlg() })
        )
        val modes = listOf("sc" to "Scramble: WCA orientation (white top, green front)", "sol" to "Solution: show the case it solves", "cur" to "Apply on top of the current cube")
        var open by remember { mutableStateOf(false) }
        Box {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(p.card2).clickable { open = true }.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(modes.first { it.first == vm.algMode }.second, color = p.fg, fontSize = 14.sp, modifier = Modifier.weight(1f))
                Icon(Icons.Filled.ArrowDropDown, null, tint = p.ac)
            }
            DropdownMenu(open, { open = false }, containerColor = p.card) {
                modes.forEach { (id, label) ->
                    DropdownMenuItem({ Text(label, color = if (id == vm.algMode) p.ac else p.fg, fontSize = 14.sp) }, { vm.algMode = id; open = false })
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Btn("Apply", Modifier.weight(1f)) { vm.applyAlg() }
            Btn("Watch", Modifier.weight(1f), primary = true) { vm.watchAlg() }
            Btn("Invert", Modifier.weight(1f)) { vm.invertAlg() }
        }
        Text(vm.algMsg, color = if (vm.algErr) DANGER else p.mut, fontSize = 13.sp)
    }
}

@Composable
private fun MethodGrid(vm: SolveVM) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        METHODS.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { m -> MethodCard(m, vm.meth == m.id, Modifier.weight(1f)) { vm.meth = m.id } }
            }
        }
    }
}

@Composable
private fun MethodCard(m: MethodInfo, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val p = LocalPal.current
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier.heightIn(min = 170.dp).clip(shape).background(if (on) m.a.copy(alpha = 0.16f) else p.card)
            .border(if (on) 2.dp else 1.dp, if (on) m.a else lerp(p.line, p.ac, 0.22f), shape).clickable(onClick = onClick).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Box(Modifier.size(42.dp).clip(RoundedCornerShape(15.dp)).background(Brush.linearGradient(listOf(m.a, m.b))), contentAlignment = Alignment.Center) {
                Icon(m.icon, null, tint = Color.White, modifier = Modifier.size(23.dp))
            }
            Spacer(Modifier.weight(1f))
            if (on) Box(Modifier.size(24.dp).clip(CircleShape).background(m.a), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(14.dp))
            }
        }
        Text(m.title, color = p.fg, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Text(m.blurb, color = p.mut, fontSize = 11.5.sp, lineHeight = 15.sp)
        Spacer(Modifier.weight(1f))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(m.tag, color = p.mut, fontSize = 11.sp, modifier = Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                repeat(4) { i -> Box(Modifier.width(13.dp).height(5.dp).clip(RoundedCornerShape(3.dp)).background(if (i < m.pips) m.a else p.line)) }
            }
        }
    }
}
