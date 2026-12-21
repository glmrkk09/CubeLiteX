package com.glmrk.cubelitex

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.hardware.camera2.CaptureRequest
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

private val ORD = listOf(2, 1, 5, 4, 0, 3)
private const val FACES = "URFDLB"
private const val CAM_FAIL = "). Use Photo to take or choose a picture of each face."

private fun loadPhoto(ctx: Context, uri: Uri): List<IntArray>? {
    val cr = ctx.contentResolver
    val b = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, b) }
    var s = 1
    while (maxOf(b.outWidth, b.outHeight) / s > 1600) s *= 2
    val bmp: Bitmap = cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = s }) } ?: return null
    val rot = cr.openInputStream(uri)?.use {
        try {
            when (android.media.ExifInterface(it).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1)) { 6 -> 90; 3 -> 180; 8 -> 270; else -> 0 }
        } catch (e: Exception) { 0 }
    } ?: 0
    return ScanMath.grab(bmp, rot)
}

@androidx.annotation.OptIn(ExperimentalCamera2Interop::class)
private fun lockAeAwb(cam: Camera, on: Boolean) {
    try {
        val o = CaptureRequestOptions.Builder()
            .setCaptureRequestOption(CaptureRequest.CONTROL_AE_LOCK, on)
            .setCaptureRequestOption(CaptureRequest.CONTROL_AWB_LOCK, on)
            .build()
        Camera2CameraControl.from(cam.cameraControl).setCaptureRequestOptions(o)
    } catch (_: Throwable) {}
}

@Composable
private fun ScanChip(label: String, on: Boolean, onClick: () -> Unit) {
    val p = LocalPal.current
    Text(
        label, color = if (on) p.bg else p.fg, fontSize = 12.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(if (on) p.ac else p.card)
            .border(1.dp, if (on) p.ac else p.line, RoundedCornerShape(10.dp)).clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 7.dp)
    )
}

@Composable
fun ScanDialog(vm: SolveVM, onClose: () -> Unit) {
    val p = LocalPal.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val owner = ctx as LifecycleOwner
    val main = remember { Handler(Looper.getMainLooper()) }
    val exec = remember { Executors.newSingleThreadExecutor() }
    val buf = remember { ArrayList<List<IntArray>>() }
    val steady = remember { AtomicInteger(0) }
    val armed = remember { AtomicBoolean(true) }
    val autoOn = remember { AtomicBoolean(true) }
    val expRef = remember { AtomicInteger(-1) }
    val previewView = remember { PreviewView(ctx).apply { scaleType = PreviewView.ScaleType.FILL_CENTER } }

    var caps by remember { mutableStateOf(List<List<IntArray>?>(6) { null }) }
    var cf by remember { mutableIntStateOf(ORD[0]) }
    var cells by remember { mutableStateOf<List<IntArray>?>(null) }
    var warn by remember { mutableStateOf("") }
    var hard by remember { mutableStateOf(false) }
    var torch by remember { mutableStateOf(false) }
    var granted by remember { mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var warnTick by remember { mutableIntStateOf(0) }
    var auto by remember { mutableStateOf(true) }
    var locked by remember { mutableStateOf(false) }
    var still by remember { mutableStateOf(false) }

    val save: (List<IntArray>?) -> Unit = { c ->
        if (c == null) toast(ctx, "Camera not ready. Try Photo.") else {
            val expected = vm.st[cf * 9 + 4]
            val det = ScanMath.gc(c[4])
            caps = caps.toMutableList().also { it[cf] = c }
            hard = false; warn = ""
            if (expected >= 0 && det != expected) {
                hard = true
                warn = "Center looks ${PAL_NAMES[det]} but ${PAL_NAMES[expected]} was expected. Wrong face or lighting? Retake if unsure."
                warnTick++
            }
            ORD.firstOrNull { caps[it] == null }?.let { cf = it }
            toast(ctx, "Face saved")
        }
    }
    val saveState = rememberUpdatedState(save)
    SideEffect {
        autoOn.set(auto)
        expRef.set(if (caps.all { it != null }) -1 else vm.st[cf * 9 + 4])
    }

    val perm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        granted = ok
        if (!ok) { hard = true; warn = "Camera unavailable (NotAllowedError$CAM_FAIL" }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            val c = withContext(Dispatchers.IO) { try { loadPhoto(ctx, uri) } catch (e: Throwable) { null } }
            if (c == null) toast(ctx, "Could not read that picture") else save(c)
        }
    }

    LaunchedEffect(Unit) { if (!granted) perm.launch(Manifest.permission.CAMERA) }
    LaunchedEffect(warnTick) { if (warnTick > 0) { delay(5000); hard = false; warn = "" } }
    DisposableEffect(Unit) { onDispose { exec.shutdown() } }

    DisposableEffect(granted) {
        var provider: ProcessCameraProvider? = null
        if (granted) {
            val fut = ProcessCameraProvider.getInstance(ctx)
            fut.addListener({
                try {
                    val pr = fut.get()
                    provider = pr
                    val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
                    val an = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888).build()
                    var last = 0L
                    var lastAuto = 0L
                    var lastStill = false
                    an.setAnalyzer(exec) { img ->
                        val now = SystemClock.elapsedRealtime()
                        if (now - last >= 110) {
                            last = now
                            try {
                                val c = ScanMath.grab(img.toBitmap(), img.imageInfo.rotationDegrees)
                                if (c != null) {
                                    val prev = synchronized(buf) {
                                        val l = buf.lastOrNull()
                                        buf.add(c)
                                        while (buf.size > 5) buf.removeAt(0)
                                        l
                                    }
                                    if (prev != null && ScanMath.diff(prev, c) <= 9) steady.incrementAndGet()
                                    else { steady.set(0); armed.set(true) }
                                    val st = steady.get() >= 4
                                    if (st != lastStill) { lastStill = st; main.post { still = st } }
                                    if (autoOn.get() && armed.get() && steady.get() >= 6 && now - lastAuto > 1200) {
                                        val e = expRef.get()
                                        if (e >= 0 && ScanMath.gc(c[4]) == e) {
                                            armed.set(false)
                                            lastAuto = now
                                            val med = synchronized(buf) { ScanMath.medianCells(buf.toList()) }
                                            main.post { saveState.value(med) }
                                        }
                                    }
                                }
                                main.post { cells = c }
                            } catch (_: Throwable) {}
                        }
                        img.close()
                    }
                    pr.unbindAll()
                    camera = pr.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, an)
                } catch (e: Exception) {
                    hard = true
                    warn = "Camera unavailable (${e.javaClass.simpleName}$CAM_FAIL"
                }
            }, ContextCompat.getMainExecutor(ctx))
        }
        onDispose { try { provider?.unbindAll() } catch (_: Exception) {}; camera = null }
    }

    LaunchedEffect(locked, camera) { camera?.let { lockAeAwb(it, locked) } }
    LaunchedEffect(cf) { synchronized(buf) { buf.clear() }; steady.set(0) }

    fun nm(f: Int) = if (vm.st[f * 9 + 4] >= 0) PAL_NAMES[vm.st[f * 9 + 4]] else FACES[f].toString()

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(
            Modifier.fillMaxSize().background(p.bg).statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Scan cube", Modifier.weight(1f), color = p.fg, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                IconButton({
                    val cam = camera
                    if (cam == null) toast(ctx, "Camera not ready")
                    else if (!cam.cameraInfo.hasFlashUnit()) toast(ctx, "Flashlight not supported on this camera")
                    else { torch = !torch; cam.cameraControl.enableTorch(torch) }
                }) { Icon(Icons.Filled.FlashOn, "Flashlight", tint = if (torch) p.ac else p.fg) }
                IconButton(onClose) { Icon(Icons.Filled.Close, "Close", tint = p.fg) }
            }
            Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(20.dp)).background(Color.Black)) {
                if (granted) AndroidView({ previewView }, Modifier.fillMaxSize())
                Canvas(Modifier.fillMaxSize()) {
                    val q = size.width * .76f
                    val x0 = (size.width - q) / 2
                    val y0 = (size.height - q) / 2
                    val c = q / 3
                    for (r in 0 until 3) for (k in 0 until 3) {
                        drawRoundRect(if (still) OK else Color.White.copy(alpha = .9f), Offset(x0 + k * c + 3, y0 + r * c + 3), Size(c - 6, c - 6), CornerRadius(0f, 0f), Stroke(2.5f * density))
                        cells?.getOrNull(r * 3 + k)?.let { v ->
                            val ctr = Offset(x0 + k * c + c / 2, y0 + r * c + c / 2)
                            drawCircle(PAL_COLORS[ScanMath.gc(v)], c * .2f, ctr)
                            drawCircle(Color.Black, c * .2f, ctr, style = Stroke(2f * density))
                        }
                    }
                }
            }
            Column {
                Text(rich("<b>${FACES[cf]} face · ${nm(cf)} center</b>"), color = p.fg, fontSize = 14.sp)
                Text(
                    when (cf) {
                        0 -> "Top face toward the camera, ${nm(5)} (back) side at the top of the picture."
                        3 -> "Bottom face toward the camera, ${nm(2)} (front) side at the top."
                        else -> "Face toward the camera with the ${nm(0)} (top) side up."
                    }, color = p.mut, fontSize = 13.sp
                )
            }
            val q = if (hard) warn else ScanMath.quality(cells)
            if (q.isNotEmpty()) Text(q, color = WARN, fontSize = 13.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ORD.forEach { f ->
                    val on = f == cf
                    val col = if (vm.st[f * 9 + 4] >= 0) PAL_COLORS[vm.st[f * 9 + 4]] else UNSET_COLOR
                    Row(
                        Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(if (on) p.ac.copy(alpha = .25f) else p.card)
                            .border(if (on) 2.dp else 1.dp, if (caps[f] != null) OK else if (on) p.ac else p.line, RoundedCornerShape(12.dp))
                            .clickable { cf = f }.padding(vertical = 9.dp),
                        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(12.dp).clip(RoundedCornerShape(6.dp)).background(col))
                        Text(FACES[f].toString(), color = p.fg, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.padding(start = 4.dp))
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActBtn("Photo", Modifier.weight(1f)) { picker.launch("image/*") }
                ActBtn("Capture", Modifier.weight(1f), kind = 1) {
                    save(synchronized(buf) { ScanMath.medianCells(buf.toList()) })
                }
                ActBtn("Apply ${caps.count { it != null }}/6", Modifier.weight(1f)) {
                    if (caps.none { it != null }) toast(ctx, "Capture at least one face")
                    else {
                        val cen = (0..5).map { vm.st[it * 9 + 4] }
                        if (cen.toSet().size < 6 || cen.any { it < 0 }) {
                            onClose()
                            vm.scanError("Give the six centers six different colors first, then scan.")
                        } else {
                            val msg = vm.applyScan(caps)
                            onClose()
                            toast(ctx, msg)
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                ScanChip(if (auto) "Auto-capture on" else "Auto-capture off", auto) { auto = !auto; armed.set(true) }
                ScanChip(if (locked) "Exposure locked" else "Lock exposure", locked) { locked = !locked }
            }
            Text(
                if (caps.all { it != null }) "All 6 faces captured. Press Apply."
                else if (auto && vm.st[cf * 9 + 4] >= 0) (if (still) "Steady. Capturing…" else "Hold the face still and it captures by itself.")
                else "Even light, no glare, fill the grid with the face. Keep the cube still.",
                color = p.mut, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
