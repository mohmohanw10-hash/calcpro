package com.ashraf.calcpro

import android.content.Context
import android.content.SharedPreferences

object Store {
    lateinit var sp: SharedPreferences
    fun init(ctx: Context) { sp = ctx.getSharedPreferences("calcpro", Context.MODE_PRIVATE) }

    fun s(k: String, d: String = ""): String = sp.getString(k, d) ?: d
    fun set(k: String, v: String) { sp.edit().putString(k, v).apply() }
    fun b(k: String, d: Boolean = false): Boolean = sp.getBoolean(k, d)
    fun setb(k: String, v: Boolean) { sp.edit().putBoolean(k, v).apply() }
    fun i(k: String, d: Int = 0): Int = sp.getInt(k, d)
    fun seti(k: String, v: Int) { sp.edit().putInt(k, v).apply() }
    fun dbl(k: String, d: Double = 0.0): Double = sp.getString(k, null)?.toDoubleOrNull() ?: d
    fun setd(k: String, v: Double) { sp.edit().putString(k, v.toString()).apply() }
    fun f(k: String, d: Float = 0f): Float = sp.getFloat(k, d)
    fun setf(k: String, v: Float) { sp.edit().putFloat(k, v).apply() }

    fun loadCalcState(): CalcState {
        val ang = try { AngleMode.valueOf(sp.getString("angle", "DEG") ?: "DEG") } catch (e: Throwable) { AngleMode.DEG }
        val st = CalcState(ang, dbl("ans", 0.0))
        val raw = s("vars", "")
        if (raw.isNotEmpty()) {
            for (line in raw.split("\n")) {
                val i = line.indexOf('=')
                if (i > 0) {
                    val v = line.substring(i + 1).toDoubleOrNull()
                    if (v != null) st.vars[line.substring(0, i)] = v
                }
            }
        }
        return st
    }

    fun saveCalcState(st: CalcState) {
        set("angle", st.angle.name)
        setd("ans", st.ans)
        set("vars", st.vars.entries.joinToString("\n") { "${it.key}=${it.value}" })
    }

    fun loadHistory(): List<Pair<String, String>> {
        val raw = s("hist", "")
        if (raw.isEmpty()) return emptyList()
        val out = ArrayList<Pair<String, String>>()
        for (item in raw.split("\u0002")) {
            if (item.isEmpty()) continue
            val i = item.indexOf('\u0001')
            if (i >= 0) out.add(item.substring(0, i) to item.substring(i + 1))
        }
        return out
    }

    fun saveHistory(h: List<Pair<String, String>>) {
        set("hist", h.take(60).joinToString("\u0002") { it.first + "\u0001" + it.second })
    }
}
