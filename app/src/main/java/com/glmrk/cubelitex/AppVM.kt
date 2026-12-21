package com.glmrk.cubelitex

import android.app.Application
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.SystemClock
import android.net.Uri
import android.widget.Toast
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class Phase { IDLE, ARM_IDLE, ARM_INSP, INSP, RUN }

class AppVM(app: Application) : AndroidViewModel(app) {
    private val store = Store(app)
    private val appCtx = app.applicationContext
    var settings by mutableStateOf(store.loadSettings()); private set
    val solves = mutableStateListOf<Solve>().apply { addAll(store.loadSolves()) }
    var rev by mutableIntStateOf(0); private set
    val learned = mutableStateMapOf<String, Boolean>().apply { store.loadLearned().forEach { put(it, true) } }
    val notes = mutableStateMapOf<String, AlgNote>().apply { putAll(store.loadNotes()) }
    val srs = mutableStateMapOf<String, Srs>().apply { putAll(store.loadSrs()) }

    var scramble by mutableStateOf(""); private set
    var fontFamily by mutableStateOf<FontFamily?>(null); private set
    var bgImage by mutableStateOf<ImageBitmap?>(null); private set
    /** True while the background-opacity slider is held: Settings fades out so the timer image shows. */
    var bgPreview by mutableStateOf(false)
    // enlarged scramble card (drawn by ScrambleNetOverlay above the whole app, not just the timer page)
    var netBig by mutableStateOf(false)
    var netActive by mutableStateOf(false)
    var netThumb by mutableStateOf(androidx.compose.ui.geometry.Rect.Zero)
    var phase by mutableStateOf(Phase.IDLE); private set
    var holdReady by mutableStateOf(false); private set
    var display by mutableStateOf(fmt(0, settings.dec)); private set
    var showPenalty by mutableStateOf(false); private set
    var pbTick by mutableIntStateOf(0); private set
    /** id of the solve whose detail sheet is open (History) */
    var openSolve by mutableStateOf<String?>(null)

    private var t0 = 0L
    private var iT = 0L
    private var pen = 0
    private var holdJob: Job? = null
    private var tickJob: Job? = null
    private val tone by lazy { try { ToneGenerator(AudioManager.STREAM_MUSIC, 80) } catch (e: Exception) { null } }

    // TNoodle scrambles are generated in the background and queued per puzzle (main thread only)
    private val queues = HashMap<String, ArrayDeque<String>>()
    private val filling = HashSet<String>()

    init { newScramble() }

    init { loadFont(); loadBg() }

    // ---------- font, background, backup ----------
    val solverId: String get() = store.solverId()

    /** Fonts are bundled in the app, so this is instant and the first frame already uses Patrick Hand. */
    fun loadFont() { fontFamily = Fonts.family(appCtx, settings.font) }

    fun setFont(name: String) { updateSettings { it.copy(font = name) }; loadFont() }

    fun uploadFont(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val ok = Fonts.saveCustom(appCtx, uri)
            withContext(Dispatchers.Main) {
                if (ok) setFont("custom") else Toast.makeText(appCtx, "That file is not a usable .ttf / .otf font", Toast.LENGTH_LONG).show()
            }
        }
    }

    fun removeFont() {
        Fonts.deleteCustom(appCtx)
        if (settings.font == "custom") setFont(Fonts.DEFAULT)
    }

    fun hasCustomFont() = Fonts.hasCustom(appCtx)

    private fun loadBg() {
        viewModelScope.launch(Dispatchers.IO) {
            val b = Bg.load(appCtx)
            withContext(Dispatchers.Main) { bgImage = b?.asImageBitmap() }
        }
    }

    fun setBg(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val b = Bg.save(appCtx, uri)
            withContext(Dispatchers.Main) {
                if (b != null) bgImage = b.asImageBitmap() else Toast.makeText(appCtx, "Could not read that image", Toast.LENGTH_LONG).show()
            }
        }
    }

    fun removeBg() { Bg.delete(appCtx); bgImage = null }

    fun resetSettings() { updateSettings { Settings(event = it.event) }; loadFont() }

    fun markBackup() = store.setLastBackup(System.currentTimeMillis())

    fun backupDue(): Boolean {
        val days = when (settings.backup) { "1w" -> 7L; "2w" -> 14L; "1m" -> 30L; else -> 0L }
        if (days == 0L || solves.isEmpty()) return false
        val last = store.lastBackup()
        val now = System.currentTimeMillis()
        if (last == 0L) { store.setLastBackup(now); return false }
        return now - last > days * 86_400_000L
    }

    private fun fill(key: String) {
        if (!filling.add(key)) return
        viewModelScope.launch {
            val q = queues.getOrPut(key) { ArrayDeque() }
            try {
                while (q.size < 2 || (scramble.isEmpty() && Scrambler.key(settings.event) == key)) {
                    q.addLast(kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { Scrambler.gen(key) })
                    if (scramble.isEmpty() && Scrambler.key(settings.event) == key) scramble = q.removeFirst()
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                android.util.Log.e("CubeLiteX", "TNoodle failed for $key", e)
                android.widget.Toast.makeText(appCtx, "Scrambler failed: ${e.javaClass.simpleName}", android.widget.Toast.LENGTH_LONG).show()
            } finally {
                filling.remove(key)
            }
        }
    }

    private fun beep(t: Int = ToneGenerator.TONE_PROP_BEEP, ms: Int = 100) { if (settings.sound) tone?.startTone(t, ms) }

    fun eventSolves(ev: String = settings.event) = solves.filter { it.event == ev }

    fun updateSettings(f: (Settings) -> Settings) {
        val oldEv = settings.event
        settings = f(settings); store.saveSettings(settings)
        if (settings.event != oldEv) { showPenalty = false; newScramble(); resetDisplay() }
        else if (phase == Phase.IDLE && !showPenalty) resetDisplay()
    }

    private fun resetDisplay() { display = fmt(0, settings.dec) }
    /** Empty while the next scramble is still being generated. */
    fun newScramble() {
        val key = Scrambler.key(settings.event)
        scramble = queues[key]?.removeFirstOrNull() ?: ""
        fill(key)
    }

    /** Share-link deep link: put that exact scramble on the timer. Returns false if the link is invalid or a solve is running. */
    fun loadSharedScramble(event: String, text: String): Boolean {
        val ev = EVENTS.firstOrNull { it.first == event }?.first ?: return false
        val s = text.trim().replace(Regex("\\s+"), " ")
        if (s.isEmpty() || s.length > 600 || !s.matches(Regex("[A-Za-z0-9'()/,\\- ]+"))) return false
        if (phase != Phase.IDLE) return false
        if (settings.event != ev) updateSettings { it.copy(event = ev) }
        showPenalty = false
        resetDisplay()
        scramble = s
        return true
    }

    private fun mutate() { rev++; store.saveSolves(solves) }

    // ---------- timer state machine ----------
    fun down() {
        when (phase) {
            Phase.RUN -> stop()
            Phase.IDLE, Phase.INSP -> {
                if (scramble.isEmpty()) { newScramble(); if (scramble.isEmpty()) return }
                holdReady = false
                phase = if (phase == Phase.IDLE) Phase.ARM_IDLE else Phase.ARM_INSP
                holdJob?.cancel()
                holdJob = viewModelScope.launch { delay(settings.holdMs); holdReady = true }
            }
            else -> {}
        }
    }

    fun up() {
        holdJob?.cancel()
        if (phase != Phase.ARM_IDLE && phase != Phase.ARM_INSP) return
        val fromIdle = phase == Phase.ARM_IDLE
        if (!holdReady) { phase = if (fromIdle) Phase.IDLE else Phase.INSP; return }
        holdReady = false
        showPenalty = false
        if (fromIdle && settings.insp > 0) {
            pen = 0; iT = SystemClock.elapsedRealtime(); phase = Phase.INSP; startTicker()
        } else {
            if (fromIdle) pen = 0
            t0 = SystemClock.elapsedRealtime(); phase = Phase.RUN; beep(ToneGenerator.TONE_PROP_BEEP2, 60); startTicker()
        }
    }

    private fun startTicker() {
        tickJob?.cancel()
        tickJob = viewModelScope.launch {
            while (phase == Phase.INSP || phase == Phase.ARM_INSP || phase == Phase.RUN) {
                val now = SystemClock.elapsedRealtime()
                if (phase == Phase.RUN) {
                    display = if (settings.hideTime) settings.hideTxt else if (settings.whileSolving == "sec") ((now - t0) / 1000).toString() else fmt(now - t0, settings.dec)
                } else {
                    val e = (now - iT) / 1000.0; val L = settings.insp
                    display = when {
                        e > L + 2 -> { pen = -1; "DNF" }
                        e > L -> { pen = 2; "+2" }
                        else -> Math.ceil(L - e).toInt().toString()
                    }
                }
                delay(16)
            }
        }
    }

    private fun stop() {
        val t = SystemClock.elapsedRealtime() - t0
        phase = Phase.IDLE
        beep(ToneGenerator.TONE_PROP_ACK, 100)
        val ev = settings.event
        val prevBest = eventSolves(ev).minOfOrNull { eff(it) } ?: INF
        val s = Solve(System.currentTimeMillis().toString() + (0..999).random(), t, scramble, ev, System.currentTimeMillis(), pen, src = "t")
        val isPB = solves.any { it.event == ev } && t < prevBest && pen != -1
        solves.add(s); mutate()
        display = fmt(eff(s), settings.dec) + if (s.penalty == 2) "+" else ""
        showPenalty = true
        newScramble()
        if (isPB) pbTick++
    }

    private fun last(): Solve? = eventSolves().lastOrNull()
    private fun replace(old: Solve, new: Solve) { val i = solves.indexOf(old); if (i >= 0) { solves[i] = new; mutate() } }

    fun togglePlus2() { val x = last() ?: return; val n = x.copy(penalty = if (x.penalty == 2) 0 else 2); replace(x, n); display = fmt(eff(n), settings.dec) + if (n.penalty == 2) "+" else "" }
    fun toggleDnf() { val x = last() ?: return; val n = x.copy(penalty = if (x.penalty == -1) 0 else -1); replace(x, n); display = fmt(eff(n), settings.dec) }
    fun deleteLast() { val x = last() ?: return; solves.remove(x); mutate(); showPenalty = false; resetDisplay() }

    // ---------- history actions ----------
    fun setPenalty(s: Solve, p: Int) { replace(s, s.copy(penalty = p)) }
    fun setRemark(s: Solve, r: String) { replace(s, s.copy(remark = r)) }
    fun delete(s: Solve) { solves.remove(s); mutate() }
    fun clearEvent(ev: String) { solves.removeAll { it.event == ev }; mutate(); showPenalty = false; resetDisplay() }

    fun importSolves(text: String): Pair<Int, Int> {
        val inc = Store.parseSolves(text)
        val seen = solves.map { "${it.event}|${it.timeMs}|${it.penalty}|${it.scramble}" }.toHashSet()
        var added = 0
        inc.forEach { if (seen.add("${it.event}|${it.timeMs}|${it.penalty}|${it.scramble}")) { solves.add(it); added++ } }
        val sorted = solves.sortedBy { it.date }
        solves.clear(); solves.addAll(sorted); mutate()
        return added to (inc.size - added)
    }

    fun isLearned(id: String) = learned[id] == true

    fun learnedCount(set: String) = AlgSets.sets[set]?.count { isLearned(it.id) } ?: 0

    fun toggleLearned(id: String) {
        if (isLearned(id)) learned.remove(id) else learned[id] = true
        store.saveLearned(learned.keys)
    }

    fun myAlg(a: AlgCase): String {
        val n = notes[a.id]
        return if (n != null && n.alg.isNotEmpty() && CubeSim.parse(n.alg) != null) n.alg else a.a
    }

    fun setNote(id: String, alg: String, note: String) {
        notes[id] = AlgNote(alg.trim(), note)
        store.saveNotes(notes)
    }

    class Due(val k: String, val i: Int, val d: Long, val s: Double)

    fun dueList(): List<Due> {
        val now = System.currentTimeMillis()
        val o = ArrayList<Due>()
        for ((k, l) in AlgSets.sets) l.forEachIndexed { i, a ->
            if (isLearned(a.id)) {
                val r = srs[a.id]
                if (r == null || r.d <= now) o.add(Due(k, i, r?.d ?: 0L, r?.e ?: 2.3))
            }
        }
        return o.sortedWith(compareBy<Due>({ it.d }, { it.s }))
    }

    fun rate(a: AlgCase, r: String) {
        val o = srs[a.id] ?: Srs(0.0, 2.3, 0L)
        var i = o.i
        var e = o.e
        when (r) {
            "again" -> { i = 0.0; e = Math.max(1.3, e - .2) }
            "slow" -> { i = Math.max(1.0, i * 1.2); e = Math.max(1.3, e - .1) }
            "good" -> { i = if (i != 0.0) i * e else 1.0 }
            else -> { i = Math.max(2.0, (if (i != 0.0) i else 1.0) * e * 1.4); e += .1 }
        }
        srs[a.id] = Srs(i, e, System.currentTimeMillis() + (if (r == "again") 600000L else (i * 86400000.0).toLong()))
        store.saveSrs(srs)
    }

    fun practice(alg: String) {
        if (phase != Phase.IDLE) return
        updateSettings { it.copy(event = "3x3") }
        scramble = CubeSim.invert(alg)
    }

    fun exportJson(): String = Store.toJson(solves).toString(1)
    fun exportText(): String = if (settings.exportFmt == "json") exportJson() else Store.toText(solves)
}
