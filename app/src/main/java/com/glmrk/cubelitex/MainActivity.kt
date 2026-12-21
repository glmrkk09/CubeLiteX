package com.glmrk.cubelitex

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.outlined.Casino
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.foundation.isSystemInDarkTheme

class MainActivity : ComponentActivity() {
    /** cubelitex://scramble?... link waiting to be handled by the UI. */
    private var link by mutableStateOf<android.net.Uri?>(null)

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        link = intent.data
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) link = intent?.data
        enableEdgeToEdge()
        setContent {
            val vm: AppVM = viewModel()
            val pal = Palettes.withAccent(Palettes.get(vm.settings.theme, isSystemInDarkTheme()), vm.settings.accent)
            val ui = STYLES[vm.settings.style] ?: STYLES["soft"]!!
            val ff = vm.fontFamily ?: FontFamily.Default
            val typo = remember(ff) { typographyOf(ff) }
            val dn = LocalDensity.current
            val scaled = remember(dn.density, dn.fontScale) { Density(dn.density * UI_SCALE, dn.fontScale) }
            CompositionLocalProvider(LocalDensity provides scaled, LocalPal provides pal, LocalUi provides ui) {
                MaterialTheme(colorScheme = pal.scheme(), typography = typo) {
                    ProvideTextStyle(TextStyle(fontFamily = ff)) { App(vm, link) { link = null } }
                }
            }
        }
    }
}

private data class Tab(val label: String, val icon: ImageVector)

private val TAB_ROUTES = listOf("timer", "history", "solve")

@Composable
fun App(vm: AppVM, link: android.net.Uri? = null, onLinkHandled: () -> Unit = {}) {
    val p = LocalPal.current
    val ctx = LocalContext.current
    val viewVM: ViewVM = viewModel()
    val solveVM: SolveVM = viewModel()
    val ui = remember { AlgUi() }
    var route by remember { mutableStateOf("timer") }
    var showSettings by remember { mutableStateOf(false) }
    var backupDue by remember { mutableStateOf(vm.backupDue()) }
    val tabs = listOf(Tab("Timer", Icons.Filled.Timer), Tab("History", Icons.Filled.BarChart), Tab("Solve", Icons.Filled.SmartToy))
    val zenHide = vm.settings.zen && (vm.phase == Phase.RUN || vm.phase == Phase.INSP || vm.phase == Phase.ARM_INSP)

    LaunchedEffect(link) {
        val u = link ?: return@LaunchedEffect
        if (u.host == "scramble") {
            val ok = vm.loadSharedScramble(u.getQueryParameter("event") ?: "3x3", u.getQueryParameter("s") ?: "")
            if (ok) { showSettings = false; route = "timer" }
            toast(ctx, if (ok) "Scramble loaded from the link" else "Couldn't load that scramble")
        }
        onLinkHandled()
    }

    BackHandler(!showSettings && route != "timer") { route = "timer" }

    fun watch(alg: String) {
        ui.detail = null
        ui.tutorial = false
        route = "view"
        viewVM.open(alg, true, true)
    }

    /** Bulb button on the timer: cross hint popup, like the web app. */
    var hintScramble by remember { mutableStateOf<String?>(null) }
    fun hint() {
        if (vm.settings.event != "3x3" && vm.settings.event != "cross") { toast(ctx, "Cross hints work for 3x3 and Cross Trainer"); return }
        if (vm.phase == Phase.IDLE && vm.scramble.isNotEmpty()) hintScramble = vm.scramble
    }

    // while the background-opacity slider is held, show the timer so the picture can be judged
    val shown = if (vm.bgPreview && vm.bgImage != null) "timer" else route
    val isSet = AlgSets.sets.containsKey(shown)
    val h1 = if (isSet) "Algorithms" else AlgSets.NAMES[shown] ?: "Timer"
    val h2 = AlgSets.NAMES[shown] ?: ""
    val chip = when {
        isSet -> "${vm.learnedCount(shown)}/${AlgSets.sets[shown]!!.size}"
        shown == "history" -> "${vm.solves.size} solves"
        shown == "timer" -> "${vm.eventSolves().size} solves"
        shown == "solve" -> "Solver"
        else -> "3D"
    }
    val title = if (shown == "solve") "Cube Solver" else h1

    Box(Modifier.fillMaxSize().glowBg(p)) {
        val bg = vm.bgImage
        if (shown == "timer" && bg != null) {
            Image(bg, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alpha = vm.settings.bgOpacity)
        }
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            AnimatedVisibility(!zenHide, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                TopBar(
                    title, if (h2 == h1 || shown == "solve") "" else h2, chip, { showSettings = true },
                    {
                        val t = if (isSet) route else AlgSets.ORDER.random()
                        ui.detail = t to (0 until AlgSets.sets[t]!!.size).random()
                    },
                    if (shown == "timer") ({ EventPicker(vm) }) else null
                )
            }
            AnimatedContent(
                targetState = shown, modifier = Modifier.weight(1f),
                transitionSpec = {
                    val dir = if (TAB_ROUTES.indexOf(targetState) > TAB_ROUTES.indexOf(initialState)) 1 else -1
                    (slideInHorizontally(tween(300)) { it * dir / 4 } + fadeIn(tween(300))) togetherWith
                        (slideOutHorizontally(tween(300)) { -it * dir / 4 } + fadeOut(tween(200)))
                }, label = "tab"
            ) { r ->
                // the three tab pages scroll under the floating nav bar and pad themselves
                Box(Modifier.fillMaxSize().padding(bottom = if (r in TAB_ROUTES) 0.dp else 84.dp)) {
                    when {
                        r == "timer" -> TimerScreen(vm) { hint() }
                        r == "history" -> HistoryScreen(vm)
                        r == "solve" -> SolveScreen()
                        r == "view" -> ViewScreen(vm, viewVM)
                        else -> AlgsScreen(vm, ui, r)
                    }
                }
            }
        }
        AnimatedVisibility(
            !zenHide, modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()
        ) { BottomNav(tabs, TAB_ROUTES.indexOf(shown)) { route = TAB_ROUTES[it] } }

        if (shown == "timer") ScrambleNetOverlay(vm)

        AlgDetailSheet(vm, ui, onWatch = { watch(it) }, onPractice = {
            vm.practice(it)
            ui.detail = null
            route = "timer"
            toast(ctx, "Loaded scramble for practice")
        })
        ReviewSheet(vm, ui)
        hintScramble?.let { CrossHintDialog(it, vm.settings.crossColor) { hintScramble = null } }
        SolveSheet(vm, vm.openSolve) { vm.openSolve = null }
        TutorialSheet(ui) { watch(it) }

        AnimatedVisibility(
            showSettings, enter = slideInVertically(tween(350)) { it } + fadeIn(), exit = slideOutVertically(tween(300)) { it } + fadeOut()
        ) { SettingsScreen(vm, { showSettings = false }) { showSettings = false; route = it } }
    }

    if (backupDue) AlertDialog(
        onDismissRequest = { backupDue = false; vm.markBackup() }, containerColor = p.card,
        title = { Text("Back up your solves") },
        text = { Text("It has been a while since your last backup. Export your solves so they are safe if you change phone or clear the app.") },
        confirmButton = { TextButton({ backupDue = false; shareBackup(ctx, vm) }) { Text("Export now", color = p.ac) } },
        dismissButton = { TextButton({ backupDue = false; vm.markBackup() }) { Text("Later", color = p.mut) } }
    )
}

@Composable
private fun TopBar(title: String, sub: String, chip: String, onSettings: () -> Unit, onRandom: () -> Unit, subSlot: (@Composable () -> Unit)? = null) {
    val p = LocalPal.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp).cardBox(26.dp).padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onSettings, Modifier.size(42.dp)) { Icon(Icons.Outlined.Settings, "Settings", tint = p.fg, modifier = Modifier.size(28.dp)) }
        IconButton(onRandom, Modifier.size(42.dp)) { Icon(Icons.Outlined.Casino, "Random case", tint = p.fg, modifier = Modifier.size(28.dp)) }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            GradText(title, 21.sp)
            if (subSlot != null) subSlot()
            else if (sub.isNotEmpty()) Text(sub, color = p.mut, fontSize = 13.sp, maxLines = 1)
        }
        Text(
            chip, color = OK, fontSize = 14.sp, maxLines = 1,
            modifier = Modifier.padding(end = 8.dp).clip(RoundedCornerShape(50)).background(OK.copy(alpha = 0.14f))
                .border(1.dp, OK.copy(alpha = 0.45f), RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun BottomNav(tabs: List<Tab>, sel: Int, onSel: (Int) -> Unit) {
    val p = LocalPal.current
    val shape = RoundedCornerShape(50)
    Row(
        Modifier.navigationBarsPadding().padding(bottom = 14.dp).fillMaxWidth(0.78f)
            .shadow(12.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(shape).background(p.card).border(1.dp, p.line.copy(alpha = 0.7f), shape).padding(5.dp)
    ) {
        tabs.forEachIndexed { i, t ->
            val on = i == sel
            val bg by animateColorAsState(if (on) p.ac else Color.Transparent, tween(300), label = "bg")
            val fg by animateColorAsState(if (on) Color.White else p.mut, tween(300), label = "fg")
            val sc by animateFloatAsState(if (on) 1.08f else 1f, spring(Spring.DampingRatioMediumBouncy), label = "sc")
            Box(
                Modifier.weight(1f).height(44.dp)
                    .then(if (on) Modifier.shadow(14.dp, shape, ambientColor = p.ac, spotColor = p.ac) else Modifier)
                    .clip(shape).background(bg)
                    .clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) { onSel(i) },
                contentAlignment = Alignment.Center
            ) {
                Icon(t.icon, t.label, tint = fg, modifier = Modifier.size(26.dp).graphicsLayerScale(sc))
            }
        }
    }
}

private fun Modifier.graphicsLayerScale(s: Float) = this.then(Modifier.graphicsLayer(scaleX = s, scaleY = s))
