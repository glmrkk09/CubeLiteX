package com.glmrk.cubelitex

import android.os.SystemClock
import androidx.compose.runtime.*
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class Step(val t: String, val g: String, val s: Int)
class Guide(val title: String, val what: String? = null, val why: String? = null, val sub: String? = null)

class SolveVM : ViewModel() {
    // ---- cube state ----
    var st by mutableStateOf<List<Int>>(List(54) { if (it % 9 == 4) CEN[it / 9] else -1 })
        private set
    var cur by mutableStateOf<List<Int>>(st)
        private set
    var sel by mutableIntStateOf(0)
    val view = CubeView()
    var turn by mutableStateOf<Turn?>(null)
        private set
    var flagged by mutableStateOf<Set<Int>>(emptySet())
        private set
    var scanMsg by mutableStateOf("")
        private set

    // ---- options ----
    var meth by mutableStateOf("begin")
    var speed by mutableFloatStateOf(1f)
    var guideOn by mutableStateOf(true)

    // ---- solution ----
    var steps by mutableStateOf<List<Step>>(emptyList())
        private set
    var stages by mutableStateOf<List<StageOut>>(emptyList())
        private set
    var flipped by mutableStateOf(false)
        private set
    var pos by mutableIntStateOf(0)
        private set
    var playing by mutableStateOf(false)
        private set
    var busy by mutableStateOf(false)
        private set
    var solving by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)
        private set
    var messageErr by mutableStateOf(false)
        private set
    var nowText by mutableStateOf("Ready")
        private set
    var guide by mutableStateOf<Guide?>(null)
        private set
    var solvedNote by mutableStateOf<String?>(null)
        private set

    // ---- algorithm reader ----
    var algText by mutableStateOf("")
    var algMode by mutableStateOf("sc")
    var algMsg by mutableStateOf("Moves: U R F D L B M E S, wide (r, Rw), x y z, with ' and 2. Then pick a method below and press Solve.")
        private set
    var algErr by mutableStateOf(false)
        private set

    private var guides: List<Guide> = emptyList()
    private var intro: Guide? = null
    private var done: Guide? = null
    private var lastSeg = -2
    private var playJob: Job? = null

    init { viewModelScope.launch(Dispatchers.Default) { try { Solver.init() } catch (_: Throwable) {} } }

    val ready: Boolean get() = steps.isNotEmpty()

    // ---------- painting ----------
    fun paint(i: Int) {
        if (busy) return
        if (steps.isNotEmpty() || stages.isNotEmpty() || message != null) reset()
        st = st.toMutableList().also { it[i] = sel }
        cur = st
        flagged = flagged - i
    }

    fun standard() { flagged = emptySet(); scanMsg = ""; applySt(SOLVED_ST) }
    fun clear() { flagged = emptySet(); scanMsg = ""; applySt(List(54) { if (it % 9 == 4) st[it] else -1 }) }

    fun scanError(m: String) { reset(); err(m) }

    private fun scanErr(ns: List<Int>, cen: List<Int>): String {
        val fm = HashMap<Int, Int>()
        cen.forEachIndexed { f, c -> fm[c] = f }
        val res = Solver.toCubie(IntArray(54) { fm[ns[it]] ?: 0 })
        return res.err ?: (res.c?.let { Solver.check(it) } ?: "")
    }

    /**
     * An invalid scan is usually one or two stickers read as the wrong color. Tries swapping the colors of
     * pairs (then 3-cycles) among the least certain stickers and keeps the most plausible swap that gives
     * a valid cube. Swaps keep every color at 9 stickers.
     */
    private fun repairScan(ns: List<Int>, cen: List<Int>, ms: List<ScanMath.Margin>, alt: IntArray): Pair<List<Int>, Set<Int>>? {
        val c = ms.filter { it.i % 9 != 4 }.sortedBy { it.m }.take(10)
        val idx = c.map { it.i }
        val mm = c.map { it.m }
        var best: Pair<List<Int>, Set<Int>>? = null
        var bestCost = Double.MAX_VALUE
        fun tryIt(set: List<Int>, cols: List<Int>, base: Double) {
            val cost = base - 4.0 * set.indices.count { cols[it] == alt[set[it]] }
            if (cost >= bestCost) return
            val t = ns.toMutableList()
            set.forEachIndexed { k, i -> t[i] = cols[k] }
            if (scanErr(t, cen).isEmpty()) { bestCost = cost; best = Pair(t, set.toSet()) }
        }
        for (a in idx.indices) for (b in a + 1 until idx.size) {
            if (ns[idx[a]] == ns[idx[b]]) continue
            tryIt(listOf(idx[a], idx[b]), listOf(ns[idx[b]], ns[idx[a]]), mm[a] + mm[b])
        }
        if (best == null) {
            for (a in idx.indices) for (b in a + 1 until idx.size) for (d in b + 1 until idx.size) {
                val x = ns[idx[a]]
                val y = ns[idx[b]]
                val z = ns[idx[d]]
                if (x == y && y == z) continue
                val set = listOf(idx[a], idx[b], idx[d])
                val base = mm[a] + mm[b] + mm[d]
                tryIt(set, listOf(y, z, x), base)
                tryIt(set, listOf(z, x, y), base)
            }
        }
        return best
    }

    fun applyScan(caps: List<List<IntArray>?>): String {
        val cen = (0..5).map { st[it * 9 + 4] }
        val r = ScanMath.readCols(caps, cen)
        var ns = st.toMutableList()
        r.res.forEachIndexed { i, c -> if (c >= 0) ns[i] = c }
        val fl = HashSet<Int>()
        var fixed = 0
        if (r.full) {
            val ms = r.margins.sortedBy { it.m }
            ms.forEach { if (it.m < 7) fl.add(it.i) }
            var bad = ""
            if (ns.all { it >= 0 }) {
                bad = scanErr(ns, cen)
                if (bad.isNotEmpty()) {
                    val rp = repairScan(ns, cen, ms, r.alt)
                    if (rp != null) {
                        ns = rp.first.toMutableList()
                        fixed = rp.second.size
                        fl.addAll(rp.second)
                        bad = ""
                    } else ms.take(6).forEach { fl.add(it.i) }
                }
            }
            scanMsg = if (bad.isNotEmpty()) "⚠ The scan is not a valid cube: $bad The least certain stickers are outlined. Fix them or rescan."
            else if (fixed > 0) "⚠ The first read was not a valid cube, so $fixed stickers were auto-corrected (outlined). Check them against your cube, or rescan."
            else if (fl.isNotEmpty()) "" else "✓ All 54 stickers read with good confidence. Choose a method and press Solve."
        } else {
            scanMsg = "Only ${caps.count { it != null }}/6 faces scanned, so colors were read without calibration. Scan all 6 for reliable results."
        }
        st = ns.toList()
        flagged = fl
        reset()
        return if (fixed > 0) "$fixed sticker${if (fixed > 1) "s" else ""} auto-corrected" else if (fl.isNotEmpty()) "${fl.size} sticker${if (fl.size > 1) "s" else ""} need checking" else "Scan applied"
    }

    private fun applySt(a: List<Int>) { st = a; reset() }

    fun reset() {
        playJob?.cancel(); playing = false; busy = false
        steps = emptyList(); stages = emptyList(); guides = emptyList(); pos = 0; cur = st
        message = null; messageErr = false; solvedNote = null; view.gy = 0f; turn = null; guide = null; nowText = "Ready"
        lastSeg = -2
    }

    fun zoomTo(v: Float) { view.zm = v.coerceIn(0.4f, 3f) }

    // ---------- solving ----------
    private fun err(m: String) { message = m; messageErr = true; solving = false }

    fun solve() {
        if (busy || solving) return
        reset()
        val miss = st.count { it < 0 }
        if (miss > 0) return err("$miss sticker${if (miss > 1) "s" else ""} still empty. Fill every square.")
        val ctr = (0..5).map { st[it * 9 + 4] }
        if (ctr.toSet().size < 6) return err("The six centers must be six different colors.")
        for (c in PAL_NAMES.indices) {
            val n = st.count { it == c }
            if (n != 9) return err("${PAL_NAMES[c]} is used $n times. Each color must appear exactly 9 times.")
        }
        val mt = meth
        val flipX = (mt == "begin" || mt == "cfop") && ctr[0] == 0
        val st2 = if (flipX) Facelets.ap(st, Facelets.mv("x2")!!, 2) else st
        val ctr2 = (0..5).map { st2[it * 9 + 4] }
        val fm = HashMap<Int, Int>().also { m -> ctr2.forEachIndexed { f, c -> m[c] = f } }
        val res = Solver.toCubie(IntArray(54) { fm[st2[it]]!! })
        val cu = res.c ?: return err(res.err ?: "Invalid cube.")
        val ck = Solver.check(cu)
        if (ck.isNotEmpty()) return err(ck)
        val names = ctr2.map { PAL_NAMES[it].lowercase() }

        solving = true; message = "Solving…"; messageErr = false
        viewModelScope.launch {
            val r = withContext(Dispatchers.Default) {
                try { Methods(names).byMethod(cu, mt) } catch (e: Throwable) { null }
            }
            solving = false
            message = null
            if (r == null) return@launch err("No solution found. Re-check your colors.")
            build(r, mt, flipX)
        }
    }

    private fun build(R: List<StageOut>, mt: String, flipX: Boolean) {
        val gs = ArrayList<Guide>(); val ss = ArrayList<Step>()
        if (flipX) {
            gs.add(Guide("Orientation: x2", "Turn the whole cube over (x2) so the white face is on the bottom and the yellow face is on top.",
                "The cube is read in the WCA start position (white top, green front). Most solvers build the white cross on the bottom, so we flip first. This is a rotation, not a layer turn."))
            ss.add(Step("x2", "Orientation · x2", 0))
        }
        R.forEachIndexed { si, s ->
            s.seg.forEachIndexed { qi, sg ->
                val gi = gs.size
                gs.add(Guide("Step ${si + 1} of ${R.size}: ${s.n}", if (qi == 0) s.what else null, if (qi == 0) s.why else null,
                    if (sg.n != s.n) sg.n + (if (sg.t.isNotEmpty()) " — " + sg.t else "") else null))
                sg.mv.forEach { t -> ss.add(Step(t, s.n + " · " + sg.n, gi)) }
            }
        }
        if (ss.isEmpty()) { solvedNote = "Already solved 🎉"; return }
        val I = INTRO[mt]!!
        intro = Guide(I.first, I.second, "Press Play. The guide pauses at each new step and explains what and why.")
        done = Guide("Solved! 🎉", "${ss.size} moves in ${R.count { it.mv.isNotEmpty() }} steps with the ${I.first} method.")
        flagged = emptySet()
        guides = gs; steps = ss; stages = R; flipped = flipX
        view.gy = -70f
        lastSeg = -2
        mark()
        togglePlay() // start playing automatically as soon as the solution is found
    }

    // ---------- playback ----------
    private fun showG(g: Guide?) { guide = if (guideOn) g else null }

    private fun mark() {
        val c = steps.getOrNull(pos - 1)
        val id = c?.s ?: -1
        nowText = c?.g ?: "Ready"
        if (id != lastSeg) { lastSeg = id; showG(if (id >= 0) guides[id] else intro) }
    }

    fun onGuideToggle(on: Boolean) { guideOn = on; lastSeg = -2; if (steps.isNotEmpty()) mark() else guide = null }

    private suspend fun anim(t: String, rev: Boolean) {
        busy = true
        val m = Facelets.mv(t)!!
        val q = m.k * (if (rev) -1 else 1)
        val th = Math.PI / 2 * m.d * q
        val dur = 350.0 * (if (Math.abs(m.k) == 2) 1.5 else 1.0) / Math.max(0.25f, speed)
        val t0 = SystemClock.elapsedRealtime()
        while (true) {
            val k = Math.min(1.0, (SystemClock.elapsedRealtime() - t0) / dur)
            val e = if (k < 0.5) 2 * k * k else 1 - Math.pow(-2 * k + 2, 2.0) / 2
            turn = Turn(m.a, m.ls, th * e)
            if (k >= 1.0) break
            delay(16)
        }
        cur = Facelets.ap(cur, m, q)
        turn = null
        busy = false
    }

    private suspend fun nx(): Boolean {
        if (busy || pos >= steps.size) return false
        val ch = steps[pos].s != lastSeg
        pos++
        mark()
        if (ch && playing && guideOn) {
            val g = guides[steps[pos - 1].s]
            val len = ((g.what ?: "").length + (g.why ?: "").length + g.title.length)
            delay((Math.max(1800.0, Math.min(6500.0, len * 22.0)) / Math.max(0.25f, speed)).toLong())
        }
        anim(steps[pos - 1].t, false)
        if (pos >= steps.size) { lastSeg = -3; showG(done) }
        return true
    }

    private suspend fun pv() {
        if (busy || pos <= 0) return
        val t = steps[pos - 1].t
        pos--
        mark()
        anim(t, true)
    }

    fun togglePlay() {
        if (steps.isEmpty()) return
        if (playing) { playing = false; return }
        playing = true
        playJob?.cancel()
        playJob = viewModelScope.launch {
            if (pos >= steps.size) { cur = st; pos = 0; lastSeg = -2; mark() }
            while (playing && pos < steps.size) { nx(); delay(60) }
            playing = false
        }
    }

    fun next() { playing = false; viewModelScope.launch { nx() } }
    fun prev() { playing = false; viewModelScope.launch { pv() } }
    fun restart() { if (busy || steps.isEmpty()) return; playing = false; cur = st; pos = 0; lastSeg = -2; mark() }

    // ---------- algorithm reader ----------
    private fun am(m: String, e: Boolean = false) { algMsg = m; algErr = e }

    private fun readAlg(): List<String>? {
        val tokens = algText.replace(Regex("[’′‘]"), "'").replace(Regex("[(),\\[\\]]"), " ").trim()
            .split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) { am("Type an algorithm first.", true); return null }
        val bad = tokens.filter { Facelets.mv(it) == null }
        if (bad.isNotEmpty()) {
            am("Not recognised: ${bad.take(4).joinToString(" ")}. Use letters U R F D L B M E S r l u d f b x y z, with ' or 2.", true)
            return null
        }
        return tokens
    }

    private fun plan(tokens: List<String>): Pair<List<Int>, List<Int>> {
        if (algMode == "sol") { val c = Facelets.runA(SOLVED_ST, Facelets.invA(tokens)); return c to c }
        val from = if (algMode == "cur") st else SOLVED_ST
        return from to Facelets.runA(from, tokens)
    }

    fun applyAlg() {
        if (busy) return
        val tokens = readAlg() ?: return
        val (_, end) = plan(tokens)
        applySt(if (algMode == "sc") Facelets.ap(end, Facelets.mv("x2")!!, 2) else end)
        am("✓ ${tokens.size} move${if (tokens.size > 1) "s" else ""} applied. Pick a method below and press Solve.")
    }

    fun watchAlg() {
        if (busy) return
        val tokens = readAlg() ?: return
        val (from, end) = plan(tokens)
        applySt(from)
        am("Playing ${tokens.size} moves…")
        viewModelScope.launch {
            delay(250)
            for (t in tokens) { anim(t, false); delay(40) }
            delay(400)
            if (algMode == "sc") {
                applySt(end)
                am("Flipping to yellow on top…")
                delay(300)
                anim("x2", false)
                delay(250)
                applySt(Facelets.ap(end, Facelets.mv("x2")!!, 2))
                am("✓ Scrambled, then flipped so yellow is on top (white bottom). Pick a method and press Solve.")
                return@launch
            }
            applySt(end)
            am("✓ Done. The cube now shows ${if (algMode == "sol") "the case this algorithm solves" else "the result"}. Pick a method below and press Solve.")
        }
    }

    fun invertAlg() { readAlg()?.let { algText = Facelets.invA(it).joinToString(" ") } }
}
