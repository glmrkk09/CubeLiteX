package com.glmrk.cubelitex

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.ui.res.painterResource
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import java.io.File

private const val GITHUB_URL = "https://github.com/glmrkk09/CubeLiteX"
private const val TIKTOK_URL = "https://www.tiktok.com/@glmrk89"

private const val MIT_TEXT = "CubeLiteX is free software under the MIT License. It stays free for everyone, and the ownership stays with its author, Glmrk.\n\n" +
    "Ownership\n\u2022 Glmrk keeps the copyright. Nobody can claim this app, its code or its name as theirs.\n\n" +
    "You are free to\n\u2022 Use the app for any purpose, including commercially.\n\u2022 Copy it and share it with others.\n\u2022 Study and change it, and share, sell or keep your changes as you like.\n\n" +
    "On this condition\n\u2022 The copyright notice and this license text must be kept with any copy.\n\n" +
    "Copyright (c) 2026 Glmrk.\n\n" +
    "Permission is hereby granted, free of charge, to any person obtaining a copy of this software and associated documentation files (the \"Software\"), " +
    "to deal in the Software without restriction, including without limitation the rights to use, copy, modify, merge, publish, distribute, sublicense, " +
    "and/or sell copies of the Software, and to permit persons to whom the Software is furnished to do so, subject to the following conditions:\n\n" +
    "The above copyright notice and this permission notice shall be included in all copies or substantial portions of the Software.\n\n" +
    "THE SOFTWARE IS PROVIDED \"AS IS\", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, " +
    "FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER " +
    "LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.\n\n" +
    "Third-party code\nNo outside libraries, frameworks or CDNs are used for the algorithms, solver or scanner. Everything runs on your device.\n\n" +
    "Algorithms and methods\nF2L, OLL and PLL algorithms, and the CFOP, Roux and beginner methods, are shared by the speedcubing community and are not owned by anyone. The fewest-moves solver follows the two-phase approach popularized by Herbert Kociemba, implemented from scratch here.\n\n" +
    "Trademarks\nRubik's Cube is a registered trademark of Rubik's Brand Ltd. This app is an independent project and is not affiliated with or endorsed by them or by the WCA."

/** Share every solve as a file (format chosen in Data settings) and remember the backup time. */
fun shareBackup(ctx: Context, vm: AppVM) {
    try {
        val json = vm.settings.exportFmt == "json"
        val dir = File(ctx.cacheDir, "shared").also { it.mkdirs() }
        val f = File(dir, if (json) "cubelitex-backup.json" else "cubelitex-solves.txt")
        f.writeText(vm.exportText())
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", f)
        val i = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "CubeLiteX backup")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(Intent.createChooser(i, "Export solves"))
        vm.markBackup()
    } catch (e: Exception) {
        Toast.makeText(ctx, "Could not export: ${e.message}", Toast.LENGTH_LONG).show()
    }
}

private fun openUrl(ctx: Context, url: String) {
    try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } catch (e: Exception) { Toast.makeText(ctx, "No app can open this link", Toast.LENGTH_SHORT).show() }
}

@Composable
fun SettingsScreen(vm: AppVM, onClose: () -> Unit, onGo: (String) -> Unit) {
    val p = LocalPal.current
    val ctx = LocalContext.current
    val s = vm.settings
    var confirmClear by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    var license by remember { mutableStateOf(false) }
    // [rootX, rootY, rowX, rowY, rowW, rowH] in px; plain array so scrolling does not recompose the screen
    val geo = remember { FloatArray(6) }
    val fade by animateFloatAsState(if (vm.bgPreview) 0f else 1f, tween(220), label = "sf")
    DisposableEffect(Unit) { onDispose { vm.bgPreview = false } }

    val importer = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            val text = try { ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.readText() ?: "" } catch (e: Exception) { "" }
            val (a, d) = vm.importSolves(text)
            Toast.makeText(ctx, "Imported $a solves ($d duplicates skipped)", Toast.LENGTH_LONG).show()
        }
    }
    val fontPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri -> if (uri != null) vm.uploadFont(uri) }
    val bgPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri -> if (uri != null) vm.setBg(uri) }

    Box(Modifier.fillMaxSize().onGloballyPositioned { val o = it.positionInRoot(); geo[0] = o.x; geo[1] = o.y }) {
    Column(Modifier.fillMaxSize().graphicsLayer { alpha = fade }.glowBg(p).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            GradText("Settings", 34.sp, Modifier.weight(1f), colors = listOf(lerp(p.ac, Color.White, 0.45f), p.ac))
            Box(
                Modifier.size(50.dp).clip(RoundedCornerShape(16.dp)).background(p.card2).clickable(onClick = onClose),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Filled.Close, "Close", tint = p.fg, modifier = Modifier.size(26.dp)) }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
            AboutCard(vm)

            Section("License") {
                Row(Modifier.fillMaxWidth().clickable { license = true }.padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconTile(Icons.Filled.Description)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("App license: MIT", color = p.fg, fontSize = 19.sp)
                        Text("Tap to open the full license", color = p.mut, fontSize = 15.sp)
                    }
                    Icon(Icons.Filled.KeyboardArrowRight, null, tint = p.mut)
                }
            }

            Section("Algorithms") {
                var algOpen by remember { mutableStateOf(false) }
                Row(Modifier.fillMaxWidth().clickable { algOpen = !algOpen }.padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconTile(Icons.Filled.Layers)
                    Spacer(Modifier.width(14.dp))
                    Text("Practice algorithm sets", Modifier.weight(1f), color = p.fg, fontSize = 19.sp)
                    Text(if (algOpen) "▲" else "▼", color = p.mut, fontSize = 13.sp, modifier = Modifier.padding(end = 6.dp))
                }
                if (algOpen) AlgSets.MENU.chunked(2).forEach { row ->
                    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { (k, label) ->
                            Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(p.card2).clickable { onGo(k) }.padding(12.dp)) {
                                Text(label, color = p.fg, fontSize = 15.sp)
                                Text("${vm.learnedCount(k)}/${AlgSets.sets[k]!!.size} learned", color = p.mut, fontSize = 12.sp)
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }

            Section("Timer") {
                SRow("Time precision") { Select(listOf("1" to "0.0", "2" to "0.00", "3" to "0.000"), s.dec.toString()) { v -> vm.updateSettings { it.copy(dec = v.toInt()) } } }
                SDiv()
                SRow("While solving") { Select(listOf("live" to "Live time", "sec" to "Seconds only"), s.whileSolving) { v -> vm.updateSettings { it.copy(whileSolving = v) } } }
                SDiv()
                SRow("Inspection") { Select(listOf("0" to "Off", "8" to "8s", "15" to "15s"), s.insp.toString()) { v -> vm.updateSettings { it.copy(insp = v.toInt()) } } }
                SDiv()
                SRow("Hold to start", "ms") {
                    var hold by remember(s.holdMs) { mutableStateOf(s.holdMs.toString()) }
                    FieldBox(Modifier.width(158.dp)) {
                        BasicTextField(
                            hold, { v ->
                                val d = v.filter { it.isDigit() }.take(4)
                                hold = d
                                d.toLongOrNull()?.let { n -> vm.updateSettings { it.copy(holdMs = n.coerceIn(0, 3000)) } }
                            },
                            Modifier.fillMaxWidth(), singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            textStyle = TextStyle(color = p.fg, fontSize = 18.sp, textAlign = TextAlign.End), cursorBrush = SolidColor(p.ac)
                        )
                    }
                }
                SDiv()
                SRow("Sound") { Toggle(s.sound) { v -> vm.updateSettings { it.copy(sound = v) } } }
                SDiv()
                SRow("Zen mode", "hide the UI while solving") { Toggle(s.zen) { v -> vm.updateSettings { it.copy(zen = v) } } }
                SDiv()
                SRow("Hide time while solving") { Toggle(s.hideTime) { v -> vm.updateSettings { it.copy(hideTime = v) } } }
                SDiv()
                SRow("Hidden text") {
                    FieldBox(Modifier.weight(1f).padding(start = 16.dp)) {
                        BasicTextField(
                            s.hideTxt, { v -> vm.updateSettings { it.copy(hideTxt = v.take(12)) } },
                            Modifier.fillMaxWidth(), singleLine = true,
                            textStyle = TextStyle(color = p.fg, fontSize = 18.sp, textAlign = TextAlign.End), cursorBrush = SolidColor(p.ac)
                        )
                    }
                }
            }

            Section("Cross trainer") {
                SRow("Cross color") {
                    Select(listOf("White", "Yellow", "Green", "Blue", "Red", "Orange").map { it to it }, s.crossColor) { v -> vm.updateSettings { it.copy(crossColor = v) } }
                }
            }

            Section("Appearance") {
                val fontOptions = listOf(Fonts.DEFAULT to "${Fonts.DEFAULT} (default)", "system" to "System font") + Fonts.GOOGLE.drop(1).map { it to it } +
                    (if (vm.hasCustomFont()) listOf("custom" to "Uploaded font") else emptyList())
                SRow("Font") { Select(fontOptions, s.font, Modifier.width(200.dp)) { v -> vm.setFont(v) } }
                Text("Sample 18.30 · Cherry blossom", color = p.mut, fontSize = 20.sp, modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp))
                Text("Your own font", color = p.fg, fontSize = 18.sp, modifier = Modifier.padding(top = 6.dp, bottom = 8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SBtn("Upload font", Modifier.weight(1f)) { fontPicker.launch("*/*") }
                    SBtn("Remove", Modifier.weight(1f)) { vm.removeFont() }
                }
                Text(
                    "All fonts are built into the app and work offline. Pick System font to use your phone's own font. Uploaded font files always work offline.",
                    color = p.mut, fontSize = 14.sp, lineHeight = 21.sp, modifier = Modifier.padding(vertical = 14.dp)
                )
                SRow("Theme") {
                    Select(
                        listOf("system" to "System", "#Dark" to "") + Palettes.all.filter { it.value.dark }.map { it.key to it.value.name } +
                            listOf("#Light" to "") + Palettes.all.filter { !it.value.dark }.map { it.key to it.value.name }, s.theme, Modifier.width(200.dp),
                        swatch = { id -> ThemeSwatch(id) }
                    ) { v -> vm.updateSettings { it.copy(theme = v) } }
                }
                SDiv()
                SRow("Style") { Select(STYLES.map { it.key to it.value.name }, s.style) { v -> vm.updateSettings { it.copy(style = v) } } }
                SDiv()
                SRow("Accent color") { Select(Palettes.accentNames, s.accent) { v -> vm.updateSettings { it.copy(accent = v) } } }
                SDiv()
                Text("Timer background", color = p.fg, fontSize = 18.sp, modifier = Modifier.padding(top = 14.dp, bottom = 10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SBtn("Choose Image", Modifier.weight(1f), Icons.Outlined.PhotoCamera) { bgPicker.launch("image/*") }
                    SBtn("Remove BG", Modifier.weight(1f)) { vm.removeBg() }
                }
                OpacityRow(
                    s.bgOpacity, { v -> vm.updateSettings { it.copy(bgOpacity = v) } }, { on -> vm.bgPreview = on && vm.bgImage != null },
                    Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 10.dp).onGloballyPositioned { val o = it.positionInRoot(); geo[2] = o.x; geo[3] = o.y; geo[4] = it.size.width.toFloat(); geo[5] = it.size.height.toFloat() }
                )
            }

            Section("Data") {
                SRow("Backup reminder") {
                    Select(listOf("off" to "Off", "1w" to "Weekly", "2w" to "Every 2 weeks", "1m" to "Monthly"), s.backup) { v -> vm.updateSettings { it.copy(backup = v) } }
                }
                SDiv()
                SRow("Format") {
                    Select(listOf("text" to "Text\nsolve list", "json" to "Backup\nTXT (everything)"), s.exportFmt) { v -> vm.updateSettings { it.copy(exportFmt = v) } }
                }
                SDiv()
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SBtn("Export", Modifier.weight(1f), outlined = true) { shareBackup(ctx, vm) }
                    SBtn("Import", Modifier.weight(1f)) { importer.launch("*/*") }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SBtn("Clear event", Modifier.weight(1f), outlined = true, color = DANGER) { confirmClear = true }
                    SBtn("Reset settings", Modifier.weight(1f), outlined = true, color = DANGER) { confirmReset = true }
                }
                Text("Your Solver ID: ${vm.solverId}", color = p.mut, fontSize = 17.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 26.dp))
            }
            Spacer(Modifier.height(28.dp))
        }
    }
        // while the slider is held everything else fades away; this copy of the slider stays exactly under the finger
        if (fade < 0.99f && geo[4] > 0f) {
            val dn = LocalDensity.current
            val pad = with(dn) { 14.dp.roundToPx() }
            Box(
                Modifier.offset { IntOffset((geo[2] - geo[0]).roundToInt() - pad, (geo[3] - geo[1]).roundToInt() - pad) }
                    .graphicsLayer(alpha = 1f - fade)
                    .clip(RoundedCornerShape(24.dp)).background(p.card2.copy(alpha = 0.88f)).border(1.dp, p.line, RoundedCornerShape(24.dp))
                    .padding(14.dp)
            ) {
                OpacityRow(
                    vm.settings.bgOpacity, {}, {},
                    Modifier.width(with(dn) { geo[4].toDp() }).height(with(dn) { geo[5].toDp() })
                )
            }
        }
    }
    BackHandler(true) { onClose() }
    if (confirmClear) AlertDialog(
        onDismissRequest = { confirmClear = false }, containerColor = p.card,
        title = { Text("Clear all times for ${s.event}?") },
        confirmButton = { TextButton({ vm.clearEvent(s.event); confirmClear = false }) { Text("Clear", color = DANGER) } },
        dismissButton = { TextButton({ confirmClear = false }) { Text("Cancel") } }
    )
    if (confirmReset) AlertDialog(
        onDismissRequest = { confirmReset = false }, containerColor = p.card,
        title = { Text("Reset all settings?") },
        text = { Text("Your solves are kept. Theme, font, timer and backup options go back to the defaults.") },
        confirmButton = { TextButton({ vm.resetSettings(); confirmReset = false }) { Text("Reset", color = DANGER) } },
        dismissButton = { TextButton({ confirmReset = false }) { Text("Cancel") } }
    )
    if (license) AlertDialog(
        onDismissRequest = { license = false }, containerColor = p.card,
        title = { Text("MIT License") },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) { Text(MIT_TEXT, color = p.mut, fontSize = 13.sp, lineHeight = 19.sp) } },
        confirmButton = { TextButton({ license = false }) { Text("Close", color = p.ac) } }
    )
}

@Composable
private fun AboutCard(vm: AppVM) {
    val p = LocalPal.current
    val ctx = LocalContext.current
    Box(Modifier.fillMaxWidth().cardBox(30.dp)) {
        val bg = vm.bgImage
        if (bg != null) Image(bg, null, Modifier.matchParentSize().blur(20.dp), contentScale = ContentScale.Crop, alpha = 0.5f)
        // no custom timer background set: use the app's own portrait, softly blurred, as the card's backdrop
        else Image(
            painterResource(R.drawable.about_bg_girl), null, Modifier.matchParentSize().blur(20.dp),
            contentScale = ContentScale.Crop, alpha = 0.5f
        )
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(70.dp).clip(RoundedCornerShape(22.dp)).background(Brush.linearGradient(listOf(lerp(p.ac, Color.White, 0.2f), lerp(p.ac, Color.Black, 0.3f)))),
                contentAlignment = Alignment.Center
            ) { Image(painterResource(R.drawable.cube_logo), null, modifier = Modifier.size(44.dp)) }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                GradText("CubeLiteX", 26.sp)
                Text("  by: Glmrk", color = p.mut, fontSize = 15.sp, modifier = Modifier.padding(bottom = 3.dp))
            }
            Text("Info · Links and licenses", color = p.mut, fontSize = 14.sp)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Chip("Free software"); Chip("MIT")
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LinkDot(GithubIcon, "Source code") { openUrl(ctx, GITHUB_URL) }
                LinkDot(TiktokIcon, "TikTok") { openUrl(ctx, TIKTOK_URL) }
            }
        }
    }
}

@Composable
private fun Chip(text: String) {
    val p = LocalPal.current
    Text(text, color = p.fg, fontSize = 15.sp, modifier = Modifier.clip(RoundedCornerShape(50)).border(1.dp, p.ac.copy(alpha = 0.55f), RoundedCornerShape(50)).padding(horizontal = 14.dp, vertical = 6.dp))
}

@Composable
private fun LinkDot(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, onClick: () -> Unit) {
    val p = LocalPal.current
    Box(
        Modifier.size(44.dp).clip(CircleShape).border(1.dp, p.ac.copy(alpha = 0.6f), CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon(icon, desc, tint = p.ac, modifier = Modifier.size(24.dp)) }
}

@Composable
private fun IconTile(icon: androidx.compose.ui.graphics.vector.ImageVector) {
    val p = LocalPal.current
    Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(lerp(p.card, p.ac, 0.22f)), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = p.ac, modifier = Modifier.size(28.dp))
    }
}

/** Section title (accent bar + small caps + hairline) followed by one rounded card. */
@Composable
private fun OpacityRow(value: Float, onChange: (Float) -> Unit, onActive: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val p = LocalPal.current
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Text("Background opacity", Modifier.width(112.dp), color = p.fg, fontSize = 18.sp, lineHeight = 22.sp)
        Text("${(value * 100).toInt()}%", color = p.mut, fontSize = 18.sp, modifier = Modifier.padding(horizontal = 8.dp))
        SoftSlider(value, onChange, 0f..1f, Modifier.weight(1f), step = 0.05f, onActive = onActive)
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    val p = LocalPal.current
    Row(Modifier.fillMaxWidth().padding(top = 26.dp, bottom = 12.dp, start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(6.dp).height(22.dp).clip(CircleShape).background(p.ac))
        Spacer(Modifier.width(12.dp))
        Text(title.uppercase(), color = p.fg.copy(alpha = 0.9f), fontSize = 15.sp, letterSpacing = 2.sp)
        Spacer(Modifier.width(14.dp))
        Box(Modifier.weight(1f).height(1.dp).background(Brush.horizontalGradient(listOf(p.line, Color.Transparent))))
    }
    Column(Modifier.fillMaxWidth().cardBox(26.dp).padding(horizontal = 18.dp, vertical = 4.dp), content = content)
}

@Composable
private fun SRow(label: String, sub: String? = null, content: @Composable RowScope.() -> Unit) {
    val p = LocalPal.current
    Row(Modifier.fillMaxWidth().padding(vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.Bottom) {
            Text(label, color = p.fg, fontSize = 18.sp, lineHeight = 22.sp)
            if (sub != null) Text(sub, color = p.mut, fontSize = 14.sp, lineHeight = 17.sp, modifier = Modifier.padding(start = 10.dp, bottom = 2.dp).weight(1f, fill = false))
        }
        content()
    }
}

@Composable
private fun SDiv() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(LocalPal.current.line.copy(alpha = 0.55f)))
}

@Composable
private fun FieldBox(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val p = LocalPal.current
    val shape = RoundedCornerShape(20.dp * LocalUi.current.r)
    Box(modifier.clip(shape).background(lerp(p.card2, p.ac, 0.14f), shape).border(1.dp, p.ac.copy(alpha = 0.25f), shape).padding(horizontal = 16.dp, vertical = 11.dp), contentAlignment = Alignment.CenterEnd) { content() }
}

@Composable
private fun Toggle(on: Boolean, onChange: (Boolean) -> Unit) {
    val p = LocalPal.current
    Switch(
        on, onChange,
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color.White, checkedTrackColor = p.ac, checkedBorderColor = Color.Transparent,
            uncheckedThumbColor = Color.White, uncheckedTrackColor = p.line, uncheckedBorderColor = Color.Transparent
        )
    )
}

@Composable
private fun SBtn(text: String, modifier: Modifier = Modifier, icon: androidx.compose.ui.graphics.vector.ImageVector? = null, outlined: Boolean = false, color: Color? = null, onClick: () -> Unit) {
    val p = LocalPal.current
    val shape = RoundedCornerShape(20.dp * LocalUi.current.r)
    val fg = color ?: p.fg
    Row(
        modifier.clip(shape).background(if (outlined) Color.Transparent else lerp(p.card, p.bg, 0.45f), shape)
            .border(1.dp, if (outlined) (color?.copy(alpha = 0.55f) ?: p.line) else Color.Transparent, shape)
            .clickable(onClick = onClick).padding(vertical = 13.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) { Icon(icon, null, tint = fg, modifier = Modifier.size(24.dp)); Spacer(Modifier.width(8.dp)) }
        Text(text, color = fg, fontSize = 18.sp, maxLines = 1)
    }
}

/** Round color swatch for a theme: background color with the accent color on the lower-right diagonal. */
@Composable
private fun ThemeSwatch(id: String, dia: Dp = 38.dp) {
    val p = LocalPal.current
    val pal = Palettes.all[id]
    val a = pal?.bg ?: Color.White
    val b = pal?.ac ?: Color(0xFF111118)
    Box(Modifier.size(dia).clip(CircleShape).border(2.dp, p.line, CircleShape)) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawRect(a)
            drawPath(Path().apply { moveTo(w, 0f); lineTo(w, h); lineTo(0f, h); close() }, b)
        }
    }
}

/**
 * Dropdown field. A "\n" in the label shows the second line smaller. Ids starting with "#" are section titles.
 * [swatch] draws a round icon in front of each option (and in the closed field).
 */
@Composable
private fun Select(
    options: List<Pair<String, String>>, value: String, modifier: Modifier = Modifier.width(158.dp),
    swatch: (@Composable (String) -> Unit)? = null, onPick: (String) -> Unit
) {
    val p = LocalPal.current
    var open by remember { mutableStateOf(false) }
    val glow by animateFloatAsState(if (open) 1f else 0f, tween(160), label = "selglow")
    val shape = RoundedCornerShape(20.dp * LocalUi.current.r)
    val lines = (options.firstOrNull { it.first == value }?.second ?: value).split("\n")
    Box(modifier) {
        Row(
            Modifier.fillMaxWidth().shadow((6 + 8 * glow).dp, shape, ambientColor = lerp(Color.Black, p.ac, glow), spotColor = lerp(Color.Black, p.ac, glow)).clip(shape)
                .background(p.bg, shape).border(2.dp, p.ac.copy(alpha = glow), shape).clickable { open = true }.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (swatch != null) { swatch(value); Spacer(Modifier.width(10.dp)) }
            Column(Modifier.weight(1f)) {
                Text(lines[0], color = p.fg, fontSize = 18.sp, maxLines = 1)
                if (lines.size > 1) Text(lines[1], color = p.mut, fontSize = 14.sp, maxLines = 1)
            }
            Icon(Icons.Filled.KeyboardArrowDown, null, tint = p.ac, modifier = Modifier.size(26.dp).graphicsLayer { rotationZ = 180f * glow })
        }
        DropdownMenu(
            open, { open = false }, Modifier.widthIn(min = if (swatch != null) 270.dp else 220.dp),
            offset = DpOffset(0.dp, 8.dp),
            containerColor = p.card, shape = RoundedCornerShape(28.dp * LocalUi.current.r), tonalElevation = 0.dp, shadowElevation = 18.dp,
            border = BorderStroke(1.dp, lerp(p.line, p.ac, 0.35f))
        ) {
            options.forEachIndexed { i, (id, l) ->
                if (id.startsWith("#")) {
                    if (i > 0) Box(Modifier.padding(horizontal = 14.dp, vertical = 4.dp).fillMaxWidth().height(1.dp).background(p.line))
                    Text(id.drop(1).uppercase(), color = p.mut, fontSize = 13.sp, letterSpacing = 1.8.sp, modifier = Modifier.padding(start = 20.dp, top = 12.dp, bottom = 4.dp))
                } else {
                    val on = id == value
                    DropdownMenuItem(
                        text = {
                            Column {
                                val ls = l.split("\n")
                                Text(ls[0], color = p.fg, fontSize = 18.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal)
                                if (ls.size > 1) Text(ls[1], color = p.mut, fontSize = 13.sp)
                            }
                        },
                        leadingIcon = if (swatch != null) ({ swatch(id) }) else null,
                        trailingIcon = {
                            Box(
                                Modifier.size(28.dp).clip(CircleShape).background(if (on) p.ac else Color.Transparent).border(2.dp, if (on) p.ac else p.line, CircleShape),
                                contentAlignment = Alignment.Center
                            ) { if (on) Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(17.dp)) }
                        },
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 6.dp),
                        modifier = Modifier.heightIn(min = 60.dp).background(if (on) p.ac.copy(alpha = 0.10f) else Color.Transparent),
                        onClick = { onPick(id); open = false }
                    )
                }
            }
        }
    }
}
