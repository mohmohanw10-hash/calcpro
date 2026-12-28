package com.ashraf.calcpro

import kotlin.math.abs
import kotlin.math.max

/**
 * خطوات مبسطة للحل تُعرض تحت العملية قبل الناتج:
 * فك الأقواس في الضرب (3×(4+1) → 3×4 + 3×1)، تفكيك الأسس لضرب متكرر (2^3 → 2×2×2)،
 * ترتيب العمليات، والنواتج الوسطية.
 * ترجع قائمة بالنصوص الوسيطة (بدون العملية الأصلية وبدون الناتج النهائي)،
 * أو null لو التعبير مش قابل للتفصيل أو لو الناتج المحسوب اختلف عن نتيجة المحرك.
 */
object Steps {
    private data class Tk(val kind: Char, val text: String, val nv: Double? = null)

    private const val MAX_STEPS = 5

    fun compute(src: String, st: CalcState, expected: Double): List<String>? {
        if (!expected.isFinite()) return null
        var cur = tokenize(src, st) ?: return null
        if (cur.size <= 1) return null
        val steps = ArrayList<String>()
        val seen = HashSet<String>()
        var expanded = 0
        var guard = 0
        while (guard++ < 40) {
            cur = stripParens(cur)
            val disp = pretty(cur)
            if (!seen.add(disp)) break
            if (cur.size == 1 && isNum(cur[0])) break
            if (expanded < 3) {
                val d = distribute(cur)
                if (d != null) {
                    val dp = pretty(d)
                    if (dp != disp) {
                        expanded++
                        cur = d
                        if (!(cur.size == 1 && isNum(cur[0]))) addStep(steps, cur)
                        continue
                    }
                }
            }
            if (expanded < 6) {
                val pe = expandPowers(cur)
                if (pe != null) {
                    val pd = pretty(pe)
                    if (pd != disp) {
                        expanded++
                        cur = pe
                        if (!(cur.size == 1 && isNum(cur[0]))) addStep(steps, cur)
                        continue
                    }
                }
            }
            val next = reduceOnce(cur, st) ?: break
            val nd = pretty(next)
            if (nd == disp) break
            cur = next
            if (cur.size == 1 && isNum(cur[0])) break
            addStep(steps, cur)
        }
        val fin = cur.singleOrNull() ?: return null
        if (!isNum(fin)) return null
        if (!close(fin.nv!!, expected)) return null
        return if (steps.isEmpty()) null else steps
    }

    private fun addStep(steps: MutableList<String>, cur: List<Tk>) {
        if (steps.size >= MAX_STEPS) return
        val s = pretty(cur)
        if (s.isNotEmpty() && steps.lastOrNull() != s) steps.add(s)
    }

    private fun close(a: Double, b: Double): Boolean =
        abs(a - b) <= 1e-9 * max(1.0, max(abs(a), abs(b)))

    private fun isNum(t: Tk): Boolean = t.kind == 'n' && t.nv != null
    private fun isOp(t: Tk, s: String): Boolean = t.kind == 'o' && t.text == s

    private fun numTok(v: Double): Tk = Tk('n', fmt(v), v)

    private fun tokenize(src: String, st: CalcState): List<Tk>? {
        val sb = StringBuilder()
        for (ch in src) {
            when {
                ch in '\u200E'..'\u200F' || ch in '\u202A'..'\u202E' || ch in '\u2066'..'\u2069' -> {}
                ch in '\u0660'..'\u0669' -> sb.append('0' + (ch - '\u0660'))
                ch in '\u06F0'..'\u06F9' -> sb.append('0' + (ch - '\u06F0'))
                else -> sb.append(ch)
            }
        }
        val s = sb.toString()
            .replace("×", "*").replace("·", "*").replace("⋅", "*")
            .replace("÷", "/")
            .replace("−", "-").replace("–", "-").replace("—", "-")
            .replace("،", ",").replace("٫", ".")
            .replace("**", "^")
            .replace("π", " pi ")
            .replace("√", " sqrt ")
            .replace("∛", " cbrt ")
            .trim()
        if (s.isEmpty()) return null

        val raw = ArrayList<Tk>()
        var i = 0
        val n = s.length
        while (i < n) {
            val ch = s[i]
            when {
                ch.isWhitespace() -> i++
                ch.isDigit() || (ch == '.' && i + 1 < n && s[i + 1].isDigit()) -> {
                    val st0 = i
                    while (i < n && s[i].isDigit()) i++
                    if (i < n && s[i] == '.') { i++; while (i < n && s[i].isDigit()) i++ }
                    if (i < n && (s[i] == 'e' || s[i] == 'E')) {
                        val save = i
                        i++
                        if (i < n && (s[i] == '+' || s[i] == '-')) i++
                        var dg = false
                        while (i < n && s[i].isDigit()) { i++; dg = true }
                        if (!dg) i = save
                    }
                    val txt = s.substring(st0, i)
                    val v = txt.toDoubleOrNull() ?: return null
                    raw.add(Tk('n', txt, v))
                }
                ch in 'A'..'Z' || ch in 'a'..'z' || ch == '_' -> {
                    val st0 = i
                    while (i < n && (s[i] in 'A'..'Z' || s[i] in 'a'..'z' || s[i].isDigit() || s[i] == '_')) i++
                    raw.add(Tk('i', s.substring(st0, i)))
                }
                ch == '²' -> { raw.add(Tk('o', "^")); raw.add(Tk('n', "2", 2.0)); i++ }
                ch == '³' -> { raw.add(Tk('o', "^")); raw.add(Tk('n', "3", 3.0)); i++ }
                else -> { raw.add(Tk('o', ch.toString())); i++ }
            }
        }

        // resolve identifiers: constants, ans, functions, mod; bail on variables / unsupported
        val id = ArrayList<Tk>()
        for (t in raw) {
            if (t.kind != 'i') { id.add(t); continue }
            val low = if (t.text.length > 1) t.text.lowercase() else t.text
            when {
                low == "mod" -> id.add(Tk('o', "mod"))
                low == "ans" -> id.add(Tk('n', "ans", st.ans))
                SMath.CONST.containsKey(low) -> {
                    val v = SMath.CONST[low]!!
                    val dt = when (low) { "pi" -> "π"; "tau" -> "τ"; "phi" -> "φ"; else -> low }
                    id.add(Tk('n', dt, v))
                }
                SMath.fnArity(low) != null -> id.add(Tk('f', t.text, null))
                else -> return null
            }
        }
        // unsupported ops (percent, degree, absolute bars, etc.)
        for (t in id) {
            if (t.kind == 'o' && t.text !in setOf("+", "-", "*", "/", "^", "(", ")", ",", "!")) return null
        }

        // merge unary minus with following number
        val merged = ArrayList<Tk>()
        var k = 0
        while (k < id.size) {
            val t = id[k]
            val prev = merged.lastOrNull()
            val unaryPos = prev == null || (prev.kind == 'o' && prev.text != ")" && prev.text != "!")
            if (t.kind == 'o' && t.text == "-" && unaryPos && k + 1 < id.size && isNum(id[k + 1])) {
                val nx0 = id[k + 1]
                merged.add(Tk('n', "-" + nx0.text, -(nx0.nv ?: 0.0)))
                k += 2
            } else {
                merged.add(t); k++
            }
        }

        // implicit multiplication
        val out = ArrayList<Tk>()
        for (t in merged) {
            val prev = out.lastOrNull()
            if (prev != null) {
                val prevVal = prev.kind == 'n' || isOp(prev, ")")
                val curVal = t.kind == 'n' || t.kind == 'f' || isOp(t, "(")
                if (prevVal && curVal) out.add(Tk('o', "*"))
            }
            out.add(t)
        }

        // functions must be followed by '('
        for (idx in out.indices) {
            if (out[idx].kind == 'f') {
                if (idx + 1 >= out.size || !isOp(out[idx + 1], "(")) return null
            }
        }
        // balanced parens
        var d = 0
        for (t in out) {
            if (isOp(t, "(")) d++
            else if (isOp(t, ")")) { d--; if (d < 0) return null }
        }
        if (d != 0) return null
        return out
    }

    private fun stripParens(cur0: List<Tk>): List<Tk> {
        var cur = cur0
        var changed = true
        while (changed) {
            changed = false
            val out = ArrayList<Tk>()
            var i = 0
            while (i < cur.size) {
                if (i + 2 < cur.size && isOp(cur[i], "(") && isNum(cur[i + 1]) && isOp(cur[i + 2], ")") &&
                    !(out.isNotEmpty() && out.last().kind == 'f')
                ) {
                    out.add(cur[i + 1]); i += 3; changed = true
                } else {
                    out.add(cur[i]); i++
                }
            }
            cur = out
        }
        return cur
    }

    private fun findClose(cur: List<Tk>, open: Int): Int? {
        var d = 0
        for (k in open until cur.size) {
            if (isOp(cur[k], "(")) d++
            else if (isOp(cur[k], ")")) { d--; if (d == 0) return k }
        }
        return null
    }

    private fun parseFlat(cur: List<Tk>, l: Int, r: Int): List<Pair<Char, Tk>>? {
        if (l >= r) return null
        val res = ArrayList<Pair<Char, Tk>>()
        var k = l
        var sign = '+'
        var expectNum = true
        while (k < r) {
            val t = cur[k]
            if (expectNum) {
                if (!isNum(t)) return null
                res.add(sign to t)
                expectNum = false
            } else {
                if (t.kind == 'o' && (t.text == "+" || t.text == "-")) {
                    sign = t.text[0]; expectNum = true
                } else return null
            }
            k++
        }
        if (expectNum) return null
        return res
    }

    private fun expand(a: Tk, terms: List<Pair<Char, Tk>>): List<Tk> {
        val neg = (a.nv ?: 0.0) < 0
        val aPos = if (neg) Tk('n', fmt(abs(a.nv!!)), abs(a.nv!!)) else a
        val out = ArrayList<Tk>()
        for ((idx, p) in terms.withIndex()) {
            var sign = p.first
            if (neg) sign = if (sign == '+') '-' else '+'
            if (idx == 0) {
                if (sign == '-') out.add(Tk('o', "-"))
            } else {
                out.add(Tk('o', sign.toString()))
            }
            out.add(aPos)
            out.add(Tk('o', "*"))
            out.add(numTok(p.second.nv!!))
        }
        return out
    }

    private fun distribute(cur: List<Tk>): List<Tk>? {
        val n = cur.size
        for (i in cur.indices) {
            val t = cur[i]
            // a * ( flat )
            if (t.kind == 'n' && i + 3 < n && isOp(cur[i + 1], "*") && isOp(cur[i + 2], "(") &&
                !(i > 0 && isOp(cur[i - 1], "^")) &&
                !(i > 0 && cur[i - 1].kind == 'f')
            ) {
                val close = findClose(cur, i + 2) ?: continue
                val terms = parseFlat(cur, i + 3, close) ?: continue
                val after = if (close + 1 < n) cur[close + 1] else null
                if (after != null && !(isOp(after, "+") || isOp(after, "-") || isOp(after, ")"))) continue
                val rep = expand(cur[i], terms)
                val out = ArrayList<Tk>()
                out.addAll(cur.subList(0, i))
                out.addAll(rep)
                out.addAll(cur.subList(close + 1, n))
                return out
            }
            // ( flat ) * a
            if (isOp(t, "(") && !(i > 0 && cur[i - 1].kind == 'f')) {
                val close = findClose(cur, i) ?: continue
                if (close + 2 < n && isOp(cur[close + 1], "*") && cur[close + 2].kind == 'n') {
                    val terms = parseFlat(cur, i + 1, close) ?: continue
                    val a = cur[close + 2]
                    val after = if (close + 3 < n) cur[close + 3] else null
                    if (after != null && !(isOp(after, "+") || isOp(after, "-") || isOp(after, ")"))) continue
                    val rep = expand(a, terms)
                    val out = ArrayList<Tk>()
                    out.addAll(cur.subList(0, i))
                    out.addAll(rep)
                    out.addAll(cur.subList(close + 3, n))
                    return out
                }
            }
        }
        return null
    }

    private fun expandPowers(cur: List<Tk>): List<Tk>? {
        val n = cur.size
        for (i in 0 until n - 2) {
            val b = cur[i]
            if (!isNum(b)) continue
            if (!isOp(cur[i + 1], "^")) continue
            val e = cur[i + 2]
            if (!isNum(e)) continue
            val ev = e.nv ?: continue
            if (ev % 1.0 != 0.0 || ev < 2.0 || ev > 8.0) continue
            // right-assoc: leave a^b^c for the rightmost first
            if (i + 3 < n && isOp(cur[i + 3], "^")) continue
            // don't expand a base that is itself an exponent
            if (i > 0 && isOp(cur[i - 1], "^")) continue
            if ((b.nv ?: 0.0) < 0) continue
            val times = ev.toInt()
            val rep = ArrayList<Tk>()
            for (t in 0 until times) {
                if (t > 0) rep.add(Tk('o', "*"))
                rep.add(Tk('n', b.text, b.nv))
            }
            val out = ArrayList<Tk>()
            out.addAll(cur.subList(0, i))
            out.addAll(rep)
            out.addAll(cur.subList(i + 3, n))
            return out
        }
        return null
    }

    private fun precOf(op: String): Int = when (op) {
        "^" -> 4
        "*", "/", "mod" -> 3
        "+", "-" -> 2
        else -> 0
    }

    private fun applyOp(op: String, a: Double, b: Double): Double? {
        val v = when (op) {
            "+" -> a + b
            "-" -> a - b
            "*" -> a * b
            "/" -> if (b == 0.0) return null else a / b
            "^" -> SMath.pw(a, b)
            "mod" -> if (b == 0.0) return null else ((a % b) + b) % b
            else -> return null
        }
        return if (v.isFinite()) v else null
    }

    private fun reduceOnce(cur: List<Tk>, st: CalcState): List<Tk>? {
        // 1) function calls with numeric args
        for (i in cur.indices) {
            if (cur[i].kind != 'f') continue
            if (i + 1 >= cur.size || !isOp(cur[i + 1], "(")) return null
            val j = findClose(cur, i + 1) ?: return null
            val args = ArrayList<Tk>()
            var okArgs = true
            var depth = 0
            var start = i + 2
            var k = i + 2
            while (k <= j) {
                val t = if (k < j) cur[k] else null
                if (t != null) {
                    if (isOp(t, "(")) depth++
                    else if (isOp(t, ")")) depth--
                }
                val end = k == j || (t != null && isOp(t, ",") && depth == 0)
                if (end) {
                    val seg = cur.subList(start, k)
                    if (seg.size != 1 || !isNum(seg[0])) { okArgs = false; break }
                    args.add(seg[0])
                    start = k + 1
                }
                k++
            }
            if (!okArgs) continue
            val nm = cur[i].text.lowercase()
            val v = SMath.applyFn(nm, args.map { it.nv!! }, st)
            if (!v.isFinite()) return null
            val out = ArrayList<Tk>()
            out.addAll(cur.subList(0, i))
            out.add(numTok(v))
            out.addAll(cur.subList(j + 1, cur.size))
            return out
        }

        // 2) innermost paren group with something to reduce
        for (i in cur.indices) {
            if (!isOp(cur[i], "(")) continue
            val j = findClose(cur, i) ?: return null
            var hasParen = false
            for (k in i + 1 until j) {
                if (cur[k].kind == 'o' && (cur[k].text == "(" || cur[k].text == ")")) { hasParen = true; break }
            }
            if (hasParen) continue
            if (j == i + 1) return null
            if (j == i + 2 && isNum(cur[i + 1])) continue
            val red = reduceRange(cur, i + 1, j, st)
            if (red != null) return red
        }

        // 3) top level
        return reduceRange(cur, 0, cur.size, st)
    }

    private fun reduceRange(cur: List<Tk>, l: Int, r: Int, st: CalcState): List<Tk>? {
        var best = 0
        for (k in l until r) {
            val t = cur[k]
            if (t.kind != 'o') continue
            when (t.text) {
                "!" -> if (k > l && isNum(cur[k - 1])) best = maxOf(best, 6)
                "^" -> if (k > l && k + 1 < r && isNum(cur[k - 1]) && isNum(cur[k + 1])) best = maxOf(best, 4)
                "*", "/", "mod" ->
                    if (k > l && k + 1 < r && isNum(cur[k - 1]) && isNum(cur[k + 1])) best = maxOf(best, 3)
                "+" -> if (k > l && k + 1 < r && isNum(cur[k - 1]) && isNum(cur[k + 1])) best = maxOf(best, 2)
                "-" -> {
                    val prevVal = k > l && isNum(cur[k - 1])
                    if (prevVal && k + 1 < r && isNum(cur[k + 1])) best = maxOf(best, 2)
                    else if (!prevVal && k + 1 < r && isNum(cur[k + 1])) best = maxOf(best, 5)
                }
            }
        }
        if (best == 0) return null

        val out = ArrayList<Tk>()
        out.addAll(cur.subList(0, l))
        var k = l
        var produced = false
        while (k < r) {
            val t = cur[k]
            if (best == 5 && !produced && t.kind == 'o' && t.text == "-" && k + 1 < r && isNum(cur[k + 1])) {
                out.add(numTok(-(cur[k + 1].nv!!)))
                k += 2; produced = true; continue
            }
            if (best == 6 && !produced && isNum(t) && k + 1 < r && isOp(cur[k + 1], "!")) {
                val v = SMath.fact(t.nv!!)
                if (!v.isFinite()) return null
                out.add(numTok(v))
                k += 2; produced = true; continue
            }
            if (best in 2..4 && !produced && isNum(t) && k + 2 < r) {
                val op = cur[k + 1]
                if (op.kind == 'o' && precOf(op.text) == best && isNum(cur[k + 2])) {
                    if (best == 4) {
                        if (k + 3 < r && isOp(cur[k + 3], "^")) {
                            out.add(t); k++; produced = false; continue
                        }
                        val v = applyOp(op.text, t.nv!!, cur[k + 2].nv!!) ?: return null
                        out.add(numTok(v))
                        k += 3; produced = true; continue
                    }
                    // collapse the whole same-precedence chain left-to-right (2×2×2 → 8)
                    var acc = t.nv!!
                    var j = k + 1
                    while (j + 1 < r && cur[j].kind == 'o' && precOf(cur[j].text) == best && isNum(cur[j + 1])) {
                        val v = applyOp(cur[j].text, acc, cur[j + 1].nv!!) ?: return null
                        acc = v
                        j += 2
                    }
                    out.add(numTok(acc))
                    k = j
                    produced = true
                    continue
                }
            }
            out.add(t); k++; produced = false
        }
        out.addAll(cur.subList(r, cur.size))
        return out
    }

    private fun pretty(t: List<Tk>): String {
        val sb = StringBuilder()
        fun disp(x: Tk): String = when {
            x.kind == 'o' && x.text == "*" -> "×"
            x.kind == 'o' && x.text == "/" -> "÷"
            x.kind == 'o' && x.text == "-" -> "−"
            else -> x.text
        }
        for (i in t.indices) {
            val cur = t[i]
            val prev = if (i > 0) t[i - 1] else null
            val s = disp(cur)
            if (prev != null) {
                val p = disp(prev)
                val noSpace = p == "(" || s == ")" || s == "," ||
                    p == "×" || p == "÷" || p == "^" ||
                    s == "×" || s == "÷" || s == "^" ||
                    (prev.kind == 'f' && s == "(") ||
                    s == "!"
                if (!noSpace) sb.append(' ')
            }
            sb.append(s)
        }
        return sb.toString()
    }
}
