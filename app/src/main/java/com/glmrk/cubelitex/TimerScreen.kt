package com.glmrk.cubelitex

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.util.lerp
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun TimerScreen(vm: AppVM, onHint: () -> Unit) {
    val p = LocalPal.current
    val ctx = LocalContext.current
    val st = remember(vm.rev, vm.settings.event) { statsOf(vm.eventSolves()) }
    val recent = remember(vm.rev, vm.settings.event) { vm.eventSolves().takeLast(5).reversed() }
    val running = vm.phase == Phase.RUN

    val target = when {
        (vm.phase == Phase.ARM_IDLE || vm.phase == Phase.ARM_INSP) && vm.holdReady -> OK
        vm.phase == Phase.ARM_IDLE || vm.phase == Phase.ARM_INSP -> DANGER
        vm.phase == Phase.INSP -> WARN
        else -> p.fg
    }
    val color by animateColorAsState(target, tween(150), label = "tc")
    val scale by animateFloatAsState(
        when { (vm.phase == Phase.ARM_IDLE || vm.phase == Phase.ARM_INSP) && vm.holdReady -> 1.05f
            vm.phase == Phase.ARM_IDLE || vm.phase == Phase.ARM_INSP -> 0.96f else -> 1f },
        spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), label = "ts"
    )

    var banner by remember { mutableStateOf(false) }
    // the enlarged card lives in ScrambleNetOverlay (MainActivity), so it covers the header and nav too
    val netHidden = vm.netBig || vm.netActive
    DisposableEffect(Unit) { onDispose { vm.netBig = false } }
    LaunchedEffect(vm.pbTick) { if (vm.pbTick > 0) { banner = true; delay(3000); banner = false } }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            FitLine(vm.scramble.ifEmpty { "Generating scramble…" }, LAV, Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp))
            if (vm.settings.event == "cross") {
                Text("Cross trainer · solve the ${vm.settings.crossColor.lowercase()} cross", color = p.mut, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 18.dp))
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                SquareBtn(Icons.Outlined.ContentCopy, "Copy scramble", p.fg, size = 42.dp) {
                    (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("scramble", vm.scramble))
                    Toast.makeText(ctx, "Scramble copied", Toast.LENGTH_SHORT).show()
                }
                Spacer(Modifier.width(8.dp))
                SquareBtn(Icons.Outlined.Lightbulb, "Hint", WARN, size = 42.dp, glow = WARN.copy(alpha = 0.55f)) { onHint() }
                Spacer(Modifier.weight(1f))
                SquareBtn(Icons.Outlined.Sync, "New scramble", p.fg, size = 42.dp) { if (vm.phase == Phase.IDLE) vm.newScramble() }
            }
            // touch surface: the whole area below the scramble buttons (digits, stats, and the
            // dead space around the floating nav pill) starts/stops the timer on tap. Real
            // buttons inside it (the +2/DNF/Delete pills, the scramble thumbnail, the nav pill's
            // own icons) are `clickable` and consume their own down-press first, so this gesture
            // never fires for taps that land on them.
            Box(
                Modifier.weight(1f).fillMaxWidth().pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown()
                        vm.down()
                        waitForUpOrCancellation()
                        vm.up()
                    }
                }
            ) {
                Column(Modifier.fillMaxSize()) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text(
                            vm.display, color = color, fontSize = if (vm.display.length > 7) 108.sp else 152.sp, fontWeight = FontWeight.Normal,
                            modifier = Modifier.graphicsLayer(scaleX = scale, scaleY = scale), maxLines = 1, softWrap = false, textAlign = TextAlign.Center
                        )
                        // sits over the digits area so it never covers the scramble
                        androidx.compose.animation.AnimatedVisibility(
                            banner, Modifier.align(Alignment.TopCenter).padding(top = 8.dp),
                            enter = fadeIn() + slideInVertically { -it }, exit = fadeOut() + slideOutVertically { -it }
                        ) {
                            Text("🎉 NEW PERSONAL BEST! 🎉", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp,
                                modifier = Modifier.clip(RoundedCornerShape(30.dp)).background(GOLD).padding(horizontal = 24.dp, vertical = 12.dp))
                        }
                    }
                    // fixed-height slot so the digits never jump when the buttons appear or disappear
                    Box(Modifier.fillMaxWidth().height(46.dp), contentAlignment = Alignment.Center) {
                        androidx.compose.animation.AnimatedVisibility(vm.showPenalty && vm.phase == Phase.IDLE, enter = fadeIn(), exit = fadeOut()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)) {
                                Pill("+2", p.fg) { vm.togglePlus2() }
                                Pill("DNF", p.fg) { vm.toggleDnf() }
                                Pill("Delete", DANGER) { vm.deleteLast() }
                            }
                        }
                    }
                    // stats stay in place while solving (like the web app); only Zen mode fades them out
                    val infoAlpha by animateFloatAsState(if (running && vm.settings.zen) 0f else 1f, tween(250), label = "ia")
                    Row(Modifier.graphicsLayer(alpha = infoAlpha).fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 6.dp, bottom = 96.dp), verticalAlignment = Alignment.Bottom) {
                        Column(Modifier.weight(1f)) {
                            if (vm.scramble.isNotBlank() && NetModel.isCubeEvent(vm.settings.event)) {
                                Box(
                                    Modifier.width(92.dp)
                                        .onGloballyPositioned { c -> val o = c.positionInWindow(); vm.netThumb = Rect(o.x, o.y, o.x + c.size.width, o.y + c.size.height) }
                                        // slot keeps its size (no layout jump) but the card itself is "in flight" while open
                                        .graphicsLayer(alpha = if (netHidden) 0f else 1f)
                                        .cardBox(18.dp, fill = p.card.copy(alpha = 0.6f), glow = false)
                                        .clickable(enabled = !netHidden) { vm.netBig = true }.padding(6.dp)
                                ) { ScrambleNetView(vm.scramble, vm.settings.event, Modifier.fillMaxWidth()) }
                                Spacer(Modifier.height(10.dp))
                            }
                            InfoLine("Deviation: " + (st.sd?.let { String.format(Locale.US, "%.3f", it / 1000) } ?: "-"))
                            InfoLine("Mean: " + fmt(st.mean, 3).replace("–", "-"))
                            InfoLine("Best: " + fmt(st.best, 3).replace("–", "-"))
                            InfoLine("Count: ${st.n}")
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            InfoLine("Recent results:")
                            recent.forEach { InfoLine(timeText(it, 3)) }
                            InfoLine("Ao5: " + fmt(st.ao5, 2).replace("–", "-"))
                            InfoLine("Ao12: " + fmt(st.ao12, 2).replace("–", "-"))
                            InfoLine("Ao50: " + fmt(st.ao50, 2).replace("–", "-"))
                            InfoLine("Ao100: " + fmt(st.ao100, 2).replace("–", "-"))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoLine(text: String) {
    val p = LocalPal.current
    Text(text, color = p.mut, fontSize = 15.sp, lineHeight = 21.sp, maxLines = 1)
}

@Composable
fun Pill(text: String, tint: Color, onClick: () -> Unit) {
    val p = LocalPal.current
    Text(text, color = tint, fontWeight = FontWeight.Bold, fontSize = 14.sp,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(p.card).border(1.dp, p.line, RoundedCornerShape(50))
            .clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 8.dp))
}

/** Event selector shown under the title in the top bar. */
@Composable
fun EventPicker(vm: AppVM) {
    val p = LocalPal.current
    var open by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier.clip(RoundedCornerShape(14.dp)).background(p.bg.copy(alpha = 0.45f)).clickable(enabled = vm.phase == Phase.IDLE) { open = true }
                .padding(start = 12.dp, end = 6.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(EVENTS.first { it.first == vm.settings.event }.second, color = p.fg, fontSize = 16.sp, maxLines = 1)
            Icon(Icons.Filled.KeyboardArrowDown, null, tint = p.ac, modifier = Modifier.size(22.dp))
        }
        DropdownMenu(open, { open = false }, containerColor = p.card) {
            EVENTS.forEach { (id, label) ->
                DropdownMenuItem(
                    text = { Text(label, color = if (id == vm.settings.event) p.ac else p.fg) },
                    onClick = { vm.updateSettings { it.copy(event = id) }; open = false }
                )
            }
        }
    }
}

/**
 * Enlarged scramble card. Placed at the top of the app's root Box so the dim layer covers the header, status bar
 * and nav pill, and the card is centred on the whole screen. It flies out of (and back into) the timer's thumbnail.
 */
@Composable
fun ScrambleNetOverlay(vm: AppVM) {
    val p = LocalPal.current
    val running = vm.phase == Phase.RUN
    val showBig = vm.netBig && !running
    val t by animateFloatAsState(
        if (showBig) 1f else 0f,
        if (showBig) tween(380, easing = FastOutSlowInEasing) else tween(280, easing = FastOutSlowInEasing),
        label = "netT"
    )
    val active = showBig || t > 0f
    SideEffect { vm.netActive = active }
    DisposableEffect(Unit) { onDispose { vm.netActive = false; vm.netBig = false } }
    LaunchedEffect(running) { if (running) vm.netBig = false }
    BackHandler(vm.netBig) { vm.netBig = false }

    var boxPos by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    var cardSize by remember { mutableStateOf(IntSize.Zero) }
    val src = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }

    Box(
        Modifier.fillMaxSize().onGloballyPositioned { boxPos = it.positionInWindow(); boxSize = it.size }
            .then(if (active) Modifier.clickable(interactionSource = src, indication = null) { vm.netBig = false } else Modifier)
    ) {
        if (t > 0f) Box(Modifier.fillMaxSize().graphicsLayer(alpha = t).background(Color.Black.copy(alpha = 0.78f)))
        if (vm.scramble.isNotBlank() && NetModel.isCubeEvent(vm.settings.event)) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                Modifier
                    .padding(16.dp)
                    .onSizeChanged { cardSize = it }
                    .graphicsLayer {
                        val th = vm.netThumb
                        val ready = active && cardSize.width > 0 && cardSize.height > 0 && th.width > 0f
                        if (!ready) { alpha = 0f; return@graphicsLayer }
                        val tcx = th.center.x - boxPos.x - boxSize.width / 2f
                        val tcy = th.center.y - boxPos.y - boxSize.height / 2f
                        scaleX = lerp(th.width / cardSize.width, 1f, t)
                        scaleY = lerp(th.height / cardSize.height, 1f, t)
                        translationX = lerp(tcx, 0f, t)
                        translationY = lerp(tcy, 0f, t)
                        alpha = 1f
                    }
                    .cardBox(lerp(18f, 22f, t).dp, fill = p.card.copy(alpha = lerp(0.6f, 1f, t)), glow = false)
                    .padding(10.dp)
            ) { ScrambleNetView(vm.scramble, vm.settings.event, Modifier.fillMaxWidth()) }
        }
    }
}
