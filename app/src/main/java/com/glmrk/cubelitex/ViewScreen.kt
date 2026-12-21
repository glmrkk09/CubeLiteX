package com.glmrk.cubelitex

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ViewScreen(app: AppVM, vm: ViewVM) {
    val p = LocalPal.current
    val ctx = LocalContext.current

    LaunchedEffect(app.settings.speed) { vm.speed = app.settings.speed }
    LaunchedEffect(vm.error) { vm.error?.let { toast(ctx, it); vm.error = null } }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val h = minOf(maxWidth * 0.75f, 420.dp)
            val shape = RoundedCornerShape(28.dp)
            Box(
                Modifier.fillMaxWidth().height(h).clip(shape)
                    .background(Brush.radialGradient(listOf(androidx.compose.ui.graphics.lerp(p.card, p.ac, 0.14f), p.card)))
                    .border(1.dp, p.line, shape)
            ) {
                Cube3D(vm.cur, vm.view, vm.turn, letters = false)
                Column(Modifier.align(Alignment.TopEnd).padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ZoomBtn(Icons.Filled.Add, "Zoom in") { vm.zoomTo(vm.view.zm * 1.2f) }
                    ZoomBtn(Icons.Filled.Remove, "Zoom out") { vm.zoomTo(vm.view.zm / 1.2f) }
                    ZoomBtn(Icons.Filled.CenterFocusStrong, "Reset zoom") { vm.zoomTo(1f) }
                }
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                vm.algText, { vm.algText = it }, Modifier.weight(1f), singleLine = true, shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { vm.loadAlg(false) })
            )
            ActBtn("Load") { vm.loadAlg(false) }
        }

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Solve mode (start from the case the alg solves)", color = p.fg, fontSize = 14.sp, modifier = Modifier.weight(1f))
            Switch(vm.solveMode, { vm.solveMode = it; vm.loadAlg(false) }, colors = SwitchDefaults.colors(checkedTrackColor = p.ac))
        }

        FlowRow(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            vm.seq.forEachIndexed { i, t ->
                val on = i == vm.pos - 1
                Text(
                    t, color = if (on) Color.White else p.fg, fontFamily = FontFamily.Monospace, fontSize = 17.sp,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(if (on) p.ac else Color.Transparent).padding(horizontal = 7.dp, vertical = 3.dp)
                )
            }
        }

        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                Modifier.clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(listOf(p.card2, p.card))).border(1.dp, p.line, RoundedCornerShape(14.dp))
                    .clickable { vm.togglePlay() }.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(if (vm.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, null, tint = p.fg, modifier = Modifier.size(18.dp))
                Text(if (vm.playing) "Pause" else "Play", color = p.fg, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            }
            StepBtn("Step", Icons.Filled.SkipPrevious, true) { vm.prev() }
            StepBtn("Step", Icons.Filled.SkipNext, false) { vm.next() }
            ActBtn("Reset") { vm.reset() }
            Row(Modifier.height(42.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Speed", color = p.fg, fontSize = 14.sp)
                Slider(
                    vm.speed, { vm.speed = it }, Modifier.width(130.dp).padding(horizontal = 6.dp), valueRange = 0.25f..4f, steps = 14,
                    onValueChangeFinished = { app.updateSettings { it.copy(speed = vm.speed) } }
                )
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun StepBtn(text: String, icon: ImageVector, iconFirst: Boolean, onClick: () -> Unit) {
    val p = LocalPal.current
    Row(
        Modifier.clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(listOf(p.card2, p.card))).border(1.dp, p.line, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (iconFirst) Icon(icon, null, tint = p.fg, modifier = Modifier.size(18.dp))
        Text(text, color = p.fg, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        if (!iconFirst) Icon(icon, null, tint = p.fg, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun ZoomBtn(icon: ImageVector, label: String, onClick: () -> Unit) {
    val p = LocalPal.current
    Box(
        Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xD1141026)).border(1.dp, p.line, RoundedCornerShape(12.dp)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon(icon, label, tint = Color(0xFFF3F0FF), modifier = Modifier.size(20.dp)) }
}
