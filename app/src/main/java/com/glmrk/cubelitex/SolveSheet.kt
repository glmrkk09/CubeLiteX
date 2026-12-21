package com.glmrk.cubelitex

import android.graphics.Bitmap
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.Sell
import androidx.compose.material.icons.outlined.Share
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SolveSheet(vm: AppVM, openId: String?, onClose: () -> Unit) {
    val p = LocalPal.current
    val ctx = LocalContext.current
    val dec = vm.settings.dec
    val cur = openId?.let { id -> vm.solves.firstOrNull { it.id == id } }
    var last by remember { mutableStateOf<Solve?>(null) }
    SideEffect { if (cur != null) last = cur }
    val s = cur ?: last

    var step by remember { mutableStateOf(0) } // 1 name, 2 image, 3 card
    val prefs = remember { ctx.getSharedPreferences("share", Context.MODE_PRIVATE) }
    var name by remember { mutableStateOf(prefs.getString("solverName", "") ?: "") }
    var solver by remember { mutableStateOf("") }
    var link by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf("Fill") }
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    var confirm by remember { mutableStateOf(false) }

    fun build(photo: Bitmap?) {
        val x = s ?: return
        try {
            link = Signer.link(ctx, x)
            preview = ShareCard.render(ctx, x, dec, solveCtx(vm.solves, x).pb, vm.solves.filter { it.event == x.event }, p, solver, link, vm.solverId, photo, mode)
        } catch (e: Exception) {
            Toast.makeText(ctx, "Could not create the share card", Toast.LENGTH_SHORT).show()
            step = 0
            return
        }
        step = 3
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) build(loadPhoto(ctx, uri))
    }

    Sheet(openId != null, onClose) {
        if (s != null) {
            val sc = remember(vm.rev, s.id) { solveCtx(vm.solves, s) }
            SolveBody(vm, s, sc, dec,
                onShare = { step = 1 },
                onDelete = { confirm = true }, onClose = onClose)
        }
    }

    if (step == 1) Popup("Add your name to card?", "Shows as \"solver: name\" on this card.", { step = 0 }) {
        OutlinedTextField(name, { name = it.take(20) }, Modifier.fillMaxWidth(), singleLine = true,
            shape = RoundedCornerShape(14.dp), placeholder = { Text("Your name") })
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Soft("Add name", Modifier.weight(1f)) {
                val n = name.trim().replace(Regex("\\s+"), " ")
                if (n.isEmpty()) Toast.makeText(ctx, "Type a name or tap Skip", Toast.LENGTH_SHORT).show()
                else { solver = n; prefs.edit().putString("solverName", n).apply(); step = 2 }
            }
            Soft("Skip", Modifier.weight(1f)) { solver = ""; step = 2 }
        }
    }
    if (step == 2) Popup("Add image to card?", "The photo is only used for this card and is not saved.", { step = 0 }) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Fill", "Fit", "Stretch").forEach { m ->
                Box(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(if (mode == m) p.ac else Color.Transparent)
                    .border(1.dp, p.line, RoundedCornerShape(14.dp)).clickable { mode = m }.padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center) { Text(m, color = if (mode == m) p.bg else p.fg) }
            }
        }
        Text(when (mode) {
            "Fill" -> "Fill: covers the card, edges may be cropped"
            "Fit" -> "Fit: shows the whole photo"
            else -> "Stretch: fills the card, may distort"
        }, color = p.mut, fontSize = 13.sp, textAlign = TextAlign.Center)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Soft("Add photo", Modifier.weight(1f)) { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
            Soft("Skip", Modifier.weight(1f)) { build(null) }
        }
    }
    val bmp = preview
    if (step == 3 && bmp != null) Popup("Verified solve", null, { step = 0 }) {
        Image(bmp.asImageBitmap(), "Share card", Modifier.weight(1f, fill = false).fillMaxWidth().clip(RoundedCornerShape(16.dp)), contentScale = ContentScale.Fit)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Soft("Save", Modifier.weight(1f)) {
                if (Build.VERSION.SDK_INT < 29) ShareCard.share(ctx, bmp, link)
                else Toast.makeText(ctx, if (ShareCard.save(ctx, bmp)) "Saved to Pictures/CubeLiteX" else "Could not save the card", Toast.LENGTH_SHORT).show()
            }
            Soft("Copy link", Modifier.weight(1f)) {
                (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("solve link", link))
                Toast.makeText(ctx, "Link copied", Toast.LENGTH_SHORT).show()
            }
            Soft("Close", Modifier.weight(1f)) { step = 0 }
        }
    }

    if (confirm && s != null) {
        AlertDialog(
            onDismissRequest = { confirm = false }, containerColor = p.card,
            title = { Text("Delete this solve?") },
            confirmButton = { TextButton({ confirm = false; vm.delete(s); onClose() }) { Text("Delete", color = DANGER) } },
            dismissButton = { TextButton({ confirm = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun ColumnScope.SolveBody(
    vm: AppVM, s: Solve, sc: SolveCtx, dec: Int,
    onShare: () -> Unit, onDelete: () -> Unit, onClose: () -> Unit
) {
    val p = LocalPal.current
    var remark by remember(s.id) { mutableStateOf(s.remark) }
    LaunchedEffect(s.id, remark) {
        delay(500)
        val c = vm.solves.firstOrNull { it.id == s.id }
        if (c != null && c.remark != remark) vm.setRemark(c, remark)
    }
    val evLabel = EVENTS.firstOrNull { it.first == s.event }?.second ?: s.event
    val dnf = s.penalty == -1

    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
        val ctx = LocalContext.current
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton({ vm.setPenalty(s, when (s.penalty) { 0 -> 2; 2 -> -1; else -> 0 }) }) { Icon(Icons.Outlined.Sell, "Change penalty", tint = p.fg) }
            Row(Modifier.clip(RoundedCornerShape(14.dp)).border(1.dp, p.ac, RoundedCornerShape(14.dp))
                .clickable(onClick = onShare).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Share, null, tint = p.fg, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Share solve", color = p.fg, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
            Spacer(Modifier.weight(1f))
            IconButton({
                val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, s.scramble)
                ctx.startActivity(Intent.createChooser(send, "Share scramble"))
            }) { Icon(Icons.Outlined.IosShare, "Export", tint = p.fg) }
            IconButton(onDelete) { Icon(Icons.Outlined.Delete, "Delete", tint = DANGER) }
            IconButton(onClose) { Icon(Icons.Filled.Close, "Close", tint = p.fg) }
        }

        Text(SimpleDateFormat("MMM d, yyyy h:mm a", Locale.getDefault()).format(Date(s.date)) + " · $evLabel", color = p.mut, fontSize = 14.sp,
            modifier = Modifier.padding(top = 4.dp))
        Text(bigTime(timeText(s, dec), 80f), color = if (dnf) DANGER else p.fg, fontSize = 80.sp, fontWeight = FontWeight.Bold)

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Tile("Penalty", if (dnf) "DNF" else if (s.penalty == 2) "+2" else "None", Modifier.weight(1f))
            Tile("Raw time", fmt(s.timeMs, dec), Modifier.weight(1f))
        }
        Row(Modifier.padding(top = 10.dp, bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Tile("Ao5", fmt(sc.ao5, dec), Modifier.weight(1f))
            Tile("Ao12", fmt(sc.ao12, dec), Modifier.weight(1f))
        }

        Text(s.scramble.ifBlank { "No scramble saved" }, color = p.fg, fontSize = 18.sp, lineHeight = 28.sp)
        if (s.scramble.isNotBlank()) ScrambleNetView(s.scramble, s.event, Modifier.padding(top = 12.dp).width(270.dp))

        Lbl("Remark")
        OutlinedTextField(remark, { remark = it }, Modifier.fillMaxWidth(), placeholder = { Text("Add a note…") })
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun Tile(label: String, value: String, modifier: Modifier) {
    val p = LocalPal.current
    Column(modifier.clip(RoundedCornerShape(18.dp)).background(p.card2).padding(14.dp)) {
        Text(label.uppercase(), color = p.mut, fontSize = 11.sp, letterSpacing = 1.sp)
        Text(value, color = p.fg, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun Popup(title: String, sub: String?, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val p = LocalPal.current
    Dialog(onDismiss) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(p.card).padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(title, color = p.fg, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            if (sub != null) Text(sub, color = p.mut, fontSize = 13.sp, textAlign = TextAlign.Center)
            content()
        }
    }
}

@Composable
private fun Soft(text: String, modifier: Modifier, onClick: () -> Unit) {
    val p = LocalPal.current
    Box(modifier.clip(RoundedCornerShape(18.dp)).background(p.card2).clickable(onClick = onClick).padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
        Text(text, color = p.fg, fontSize = 15.sp, maxLines = 1)
    }
}

private fun loadPhoto(ctx: Context, uri: Uri): Bitmap? = try {
    if (Build.VERSION.SDK_INT >= 28) {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(ctx.contentResolver, uri)) { d, info, _ ->
            d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            d.setTargetSampleSize(maxOf(1, maxOf(info.size.width, info.size.height) / 1600))
        }
    } else {
        ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = 2 }) }
    }
} catch (e: Exception) {
    Toast.makeText(ctx, "Could not open that photo", Toast.LENGTH_SHORT).show()
    null
}
