package com.glmrk.cubelitex

import android.os.SystemClock
import androidx.compose.runtime.*
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val VIEW_FACE_COL = intArrayOf(1, 5, 2, 0, 4, 3)
private val VIEW_SOLVED: List<Int> = List(54) { VIEW_FACE_COL[it / 9] }
private val LETTER_COL: Map<Char, Int> = mapOf('U' to 1, 'D' to 0, 'F' to 2, 'B' to 3, 'R' to 5, 'L' to 4)

class ViewVM : ViewModel() {
    var algText by mutableStateOf("R U R' U'")
    var solveMode by mutableStateOf(false)
    var speed by mutableFloatStateOf(1f)
    val view = CubeView()
    var cur by mutableStateOf(VIEW_SOLVED)
        private set
    var turn by mutableStateOf<Turn?>(null)
        private set
    var seq by mutableStateOf<List<String>>(emptyList())
        private set
    var pos by mutableIntStateOf(0)
        private set
    var playing by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)

    private var busy = false
    private var looping = false
    private var epoch = 0

    init { loadAlg(false) }

    private fun tokens(): List<String>? {
        if (CubeSim.parse(algText) == null) return null
        val ts = algText.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (ts.any { Facelets.mv(it) == null }) return null
        return ts
    }

    private fun caseFacelets(alg: String): List<Int> {
        val st = CubeSim.caseRaw(alg)
        val out = IntArray(54)
        for (s in st) {
            val i = Facelets.stickerIndex(intArrayOf(s.p[0], -s.p[1], s.p[2]), intArrayOf(s.n[0], -s.n[1], s.n[2]))
            if (i >= 0) out[i] = LETTER_COL[s.c] ?: 0
        }
        return out.toList()
    }

    private fun base() {
        epoch++
        turn = null
        busy = false
        cur = if (solveMode) caseFacelets(algText) else VIEW_SOLVED
    }

    fun loadAlg(auto: Boolean = false) {
        val ts = tokens()
        if (ts == null) { error = "Unrecognised move in algorithm"; return }
        playing = false
        seq = ts
        pos = 0
        base()
        if (auto) viewModelScope.launch { delay(350); togglePlay() }
    }

    fun open(alg: String, solve: Boolean, auto: Boolean) {
        algText = alg
        solveMode = solve
        loadAlg(auto)
    }

    fun zoomTo(v: Float) { view.zm = v.coerceIn(0.4f, 3f) }

    private suspend fun anim(t: String, rev: Boolean) {
        val m = Facelets.mv(t) ?: return
        val ep = epoch
        busy = true
        val q = m.k * (if (rev) -1 else 1)
        val th = Math.PI / 2 * m.d * q
        val dur = 300.0 * (if (Math.abs(m.k) == 2) 1.5 else 1.0) / Math.max(0.25f, speed)
        val t0 = SystemClock.elapsedRealtime()
        while (ep == epoch) {
            val k = Math.min(1.0, (SystemClock.elapsedRealtime() - t0) / dur)
            val e = if (k < 0.5) 2 * k * k else 1 - Math.pow(-2 * k + 2, 2.0) / 2
            turn = Turn(m.a, m.ls, th * e)
            if (k >= 1.0) break
            delay(16)
        }
        if (ep == epoch) {
            cur = Facelets.ap(cur, m, q)
            turn = null
            busy = false
        }
    }

    private suspend fun stepF(): Boolean {
        if (busy || pos >= seq.size) return false
        pos++
        anim(seq[pos - 1], false)
        return true
    }

    private suspend fun stepB() {
        if (busy || pos <= 0) return
        val t = seq[pos - 1]
        pos--
        anim(t, true)
    }

    fun togglePlay() {
        if (playing) { playing = false; return }
        playing = true
        if (looping) return
        looping = true
        viewModelScope.launch {
            try {
                if (pos >= seq.size && !busy) { base(); pos = 0 }
                while (playing && pos < seq.size) {
                    stepF()
                    delay(60)
                }
            } finally {
                playing = false
                looping = false
            }
        }
    }

    fun next() { playing = false; viewModelScope.launch { stepF() } }

    fun prev() { playing = false; viewModelScope.launch { stepB() } }

    fun reset() {
        playing = false
        pos = 0
        base()
    }
}
