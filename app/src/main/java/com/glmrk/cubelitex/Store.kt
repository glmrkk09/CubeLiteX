package com.glmrk.cubelitex

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class Store(ctx: Context) {
    private val app = ctx.applicationContext

    private val p = ctx.getSharedPreferences("cubelitex", Context.MODE_PRIVATE)

    fun loadSolves(): List<Solve> = parseSolves(p.getString("solves", "[]") ?: "[]")
    fun saveSolves(l: List<Solve>) { p.edit().putString("solves", toJson(l).toString()).apply() }

    fun loadSettings(): Settings {
        val o = try { JSONObject(p.getString("settings", "{}") ?: "{}") } catch (e: Exception) { JSONObject() }
        val d = Settings()
        // settings saved by the older look (ui < 2) get the new Nord / Teal look once
        val fresh = o.optInt("ui", 0) < 2
        return Settings(
            dec = o.optInt("dec", d.dec), insp = o.optInt("insp", d.insp), holdMs = o.optLong("holdMs", d.holdMs),
            sound = o.optBoolean("sound", d.sound), zen = o.optBoolean("zen", d.zen), hideTime = o.optBoolean("hideTime", d.hideTime),
            hideTxt = o.optString("hideTxt", d.hideTxt), whileSolving = o.optString("whileSolving", d.whileSolving),
            theme = if (fresh) d.theme else o.optString("theme", d.theme), event = o.optString("event", d.event),
            accent = if (fresh) d.accent else o.optString("accent", d.accent), speed = o.optDouble("speed", d.speed.toDouble()).toFloat(),
            style = o.optString("style", d.style), font = o.optString("font", d.font),
            bgOpacity = o.optDouble("bgOpacity", d.bgOpacity.toDouble()).toFloat(), backup = o.optString("backup", d.backup),
            exportFmt = o.optString("exportFmt", d.exportFmt), crossColor = o.optString("crossColor", d.crossColor)
        )
    }

    fun saveSettings(s: Settings) {
        val o = JSONObject().put("dec", s.dec).put("insp", s.insp).put("holdMs", s.holdMs).put("sound", s.sound)
            .put("zen", s.zen).put("hideTime", s.hideTime).put("hideTxt", s.hideTxt).put("theme", s.theme).put("event", s.event)
            .put("accent", s.accent).put("speed", s.speed.toDouble()).put("whileSolving", s.whileSolving).put("style", s.style)
            .put("font", s.font).put("bgOpacity", s.bgOpacity.toDouble()).put("backup", s.backup).put("exportFmt", s.exportFmt)
            .put("crossColor", s.crossColor).put("ui", 2)
        p.edit().putString("settings", o.toString()).apply()
    }

    fun lastBackup(): Long = p.getLong("lastBackup", 0L)
    fun setLastBackup(t: Long) { p.edit().putLong("lastBackup", t).apply() }

    /** Derived from the signing key, like the web app. */
    fun solverId(): String = Signer.id(app)

    fun loadLearned(): Set<String> {
        val a = try { JSONArray(p.getString("learned", "[]") ?: "[]") } catch (e: Exception) { JSONArray() }
        return (0 until a.length()).map { a.optString(it) }.toSet()
    }

    fun saveLearned(ids: Collection<String>) {
        val a = JSONArray()
        ids.forEach { a.put(it) }
        p.edit().putString("learned", a.toString()).apply()
    }

    fun loadNotes(): Map<String, AlgNote> {
        val o = try { JSONObject(p.getString("notes", "{}") ?: "{}") } catch (e: Exception) { JSONObject() }
        val out = HashMap<String, AlgNote>()
        o.keys().forEach { k -> o.optJSONObject(k)?.let { out[k] = AlgNote(it.optString("alg"), it.optString("note")) } }
        return out
    }

    fun saveNotes(m: Map<String, AlgNote>) {
        val o = JSONObject()
        m.forEach { (k, v) -> o.put(k, JSONObject().put("alg", v.alg).put("note", v.note)) }
        p.edit().putString("notes", o.toString()).apply()
    }

    fun loadSrs(): Map<String, Srs> {
        val o = try { JSONObject(p.getString("srs", "{}") ?: "{}") } catch (e: Exception) { JSONObject() }
        val out = HashMap<String, Srs>()
        o.keys().forEach { k -> o.optJSONObject(k)?.let { out[k] = Srs(it.optDouble("i", 0.0), it.optDouble("e", 2.3), it.optLong("d", 0L)) } }
        return out
    }

    fun saveSrs(m: Map<String, Srs>) {
        val o = JSONObject()
        m.forEach { (k, v) -> o.put(k, JSONObject().put("i", v.i).put("e", v.e).put("d", v.d)) }
        p.edit().putString("srs", o.toString()).apply()
    }

    companion object {
        fun toJson(l: List<Solve>): JSONArray = JSONArray().also { a ->
            l.forEach {
                a.put(JSONObject().put("id", it.id).put("time", it.timeMs).put("scramble", it.scramble)
                    .put("event", it.event).put("date", it.date).put("penalty", it.penalty).put("remark", it.remark).put("src", it.src))
            }
        }

        /** Readable solve list: tab separated, one solve per line. */
        fun toText(l: List<Solve>): String {
            val df = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
            val sb = StringBuilder("time\tpenalty\tevent\tdate\tscramble\tremark\n")
            l.forEach {
                sb.append(String.format(Locale.US, "%.3f", it.timeMs / 1000.0)).append('\t')
                    .append(when (it.penalty) { 2 -> "+2"; -1 -> "DNF"; else -> "" }).append('\t')
                    .append(it.event).append('\t').append(df.format(Date(it.date))).append('\t')
                    .append(it.scramble).append('\t').append(it.remark.replace('\t', ' ').replace('\n', ' ')).append('\n')
            }
            return sb.toString()
        }

        private fun parseTime(s: String): Long? {
            val x = s.trim()
            if (x.isEmpty()) return null
            val parts = x.split(':')
            return try {
                when (parts.size) {
                    1 -> Math.round(parts[0].toDouble() * 1000)
                    2 -> Math.round((parts[0].toLong() * 60 + parts[1].toDouble()) * 1000)
                    else -> null
                }
            } catch (e: Exception) { null }
        }

        fun parseText(text: String): List<Solve> {
            val df = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
            val out = ArrayList<Solve>()
            text.lines().forEachIndexed { i, line ->
                val c = line.split('\t')
                if (c.size < 3) return@forEachIndexed
                val t = parseTime(c[0]) ?: return@forEachIndexed
                val pen = when (c[1].trim().uppercase()) { "+2" -> 2; "DNF" -> -1; else -> 0 }
                val parsed: Long? = try { df.parse(c.getOrElse(3) { "" })?.time } catch (e: Exception) { null }
                val date = parsed ?: System.currentTimeMillis()
                out.add(Solve(date.toString() + i, t, c.getOrElse(4) { "" }, c[2].trim().ifEmpty { "3x3" }, date, pen, c.getOrElse(5) { "" }))
            }
            return out
        }

        fun parseSolves(text: String): List<Solve> {
            val a = try { JSONArray(text) } catch (e: Exception) {
                try { JSONObject(text).getJSONArray("solves") } catch (e2: Exception) { return parseText(text) }
            }
            return (0 until a.length()).mapNotNull {
                val o = a.optJSONObject(it) ?: return@mapNotNull null
                if (!o.has("time")) return@mapNotNull null
                val pen = o.opt("penalty")
                Solve(
                    o.optString("id", System.nanoTime().toString() + it), o.getLong("time"),
                    o.optString("scramble"), o.optString("event", "3x3"),
                    o.optString("date").toLongOrNull() ?: o.optLong("date", 0L),
                    if (pen == "DNF") -1 else o.optInt("penalty", 0), o.optString("remark"), o.optString("src", "x")
                )
            }
        }
    }
}
