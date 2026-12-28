package com.ashraf.calcpro

import java.math.BigInteger
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max

/** «3 1/5» (رقم وبعده كسر بمسافة) = 3 + 1/5 */
val MIXED_FRAC = Regex("(\\d+)\\s+(\\d+)\\s*/\\s*(\\d+)")

fun expandMixed(s: String): String =
    MIXED_FRAC.replace(s) { "(${it.groupValues[1]}+${it.groupValues[2]}/${it.groupValues[3]})" }

private val FRAC_LIT = Regex("(\\d+(?:\\.\\d+)?)\\s*/\\s*(\\d+(?:\\.\\d+)?)")

/** يحوط الكسور العددية بأقواس عشان a/b تتحسب قبل × و÷: 1/2 ÷ 3/4 = (1/2) ÷ (3/4) */
fun braceFrac(s: String): String =
    FRAC_LIT.replace(s) { "(${it.groupValues[1]}/${it.groupValues[2]})" }

fun prepareExpr(s: String): String = braceFrac(expandMixed(s))

/** بسط ومقام الكسر الأبسط لأقرب قيمة (أو null لو الرقم صحيح/مش كسر) */
fun fracParts(x: Double, maxDen: Long = 100000): Pair<Long, Long>? {
    if (!x.isFinite() || x == floor(x)) return null
    val sign = if (x < 0) -1 else 1
    val v = abs(x)
    var h1 = 1L; var h0 = 0L; var k1 = 0L; var k0 = 1L; var b = v
    for (i in 0 until 40) {
        val a = floor(b)
        if (!a.isFinite() || abs(a) > 1e9) break
        val ai = a.toLong()
        val h2 = ai * h1 + h0; val k2 = ai * k1 + k0
        if (k2 > maxDen) break
        h0 = h1; h1 = h2; k0 = k1; k1 = k2
        if (k1 != 0L && abs(v - h1.toDouble() / k1) < 1e-12 * max(1.0, v)) break
        val fr = b - a
        if (fr < 1e-12) break
        b = 1.0 / fr
    }
    if (k1 <= 1L || abs(v - h1.toDouble() / k1) > 1e-9 * max(1.0, v)) return null
    return (if (sign < 0) -h1 else h1) to k1
}

/** كسر مختلط «3 1/5» للناتج غير الحقيقي، أو null لو مش ممكن */
fun mixedStr(x: Double, maxDen: Long = 100000): String? {
    val p = fracParts(x, maxDen) ?: return null
    val neg = p.first < 0
    val an = abs(p.first)
    val d = p.second
    if (an <= d) return null
    val w = an / d
    val r = an % d
    if (r == 0L) return null
    return (if (neg) "-" else "") + "$w $r/$d"
}

/**
 * خطوات حل الكسور:
 * توحيد المقام في الجمع/الطرح، ضرب البسط والمقام في الضرب، قلب الكسر في القسمة،
 * وتحويل الناتج غير الحقيقي إلى عدد كسري (3 1/5).
 * ترجع قائمة بالنصوص الوسيطة، أو null لو التعبير مش كسري/مش قابل للتفصيل.
 */
object FracSteps {

    private data class Q(val n: BigInteger, val d: BigInteger)

    private data class FTok(val kind: Char, val q: Q? = null, val op: String = "", val label: String? = null)

    private val ONE = BigInteger.ONE

    private fun qOf(n: BigInteger, d: BigInteger = ONE): Q = Q(n, d)

    private fun red(q: Q): Q? {
        if (q.d.signum() == 0) return null
        var nn = q.n
        var dd = q.d
        if (dd.signum() < 0) { nn = nn.negate(); dd = dd.negate() }
        if (nn.signum() == 0) return Q(BigInteger.ZERO, ONE)
        val g = nn.gcd(dd)
        if (g > ONE) { nn = nn.divide(g); dd = dd.divide(g) }
        return Q(nn, dd)
    }

    private fun lcm(a: BigInteger, b: BigInteger): BigInteger {
        if (a == ONE) return b
        if (b == ONE) return a
        return a.divide(a.gcd(b)).multiply(b)
    }

    private fun qText(q: Q): String = if (q.d == ONE) q.n.toString() else "${q.n}/${q.d}"

    private fun mixedOf(q: Q): String? {
        if (q.d == ONE) return null
        val neg = q.n.signum() < 0
        val an = q.n.abs()
        if (an <= q.d) return null
        val w = an.divide(q.d)
        val r = an.mod(q.d)
        if (r.signum() == 0) return null
        return (if (neg) "-" else "") + "$w $r/${q.d}"
    }

    private fun isOp(t: FTok, s: String): Boolean = t.kind == 'o' && t.op == s

    private fun normalize(src: String): String? {
        val sb = StringBuilder()
        for (ch in src) {
            when {
                ch in '\u200E'..'\u200F' || ch in '\u202A'..'\u202E' || ch in '\u2066'..'\u2069' -> {}
                ch in '\u0660'..'\u0669' -> sb.append('0' + (ch - '\u0660'))
                ch in '\u06F0'..'\u06F9' -> sb.append('0' + (ch - '\u06F0'))
                else -> sb.append(ch)
            }
        }
        var s = sb.toString()
            .replace("×", "*").replace("·", "*").replace("⋅", "*")
            .replace("−", "-").replace("–", "-").replace("—", "-")
            .replace("**", "^")
            .replace("٫", ".")
            .trim()
        s = expandMixed(s)
        if (s.isEmpty() || !s.contains("/")) return null
        for (ch in s) {
            if (!(ch.isDigit() || ch == '+' || ch == '-' || ch == '*' || ch == '/' || ch == '÷' ||
                    ch == '(' || ch == ')' || ch == ' ' || ch == '\t' || ch == '\n')) return null
        }
        return s
    }

    private fun tokenize(s: String): List<FTok>? {
        val raw = ArrayList<FTok>()
        var i = 0
        val n = s.length
        while (i < n) {
            val ch = s[i]
            when {
                ch.isWhitespace() -> i++
                ch.isDigit() -> {
                    val st0 = i
                    while (i < n && s[i].isDigit()) i++
                    val txt = s.substring(st0, i)
                    val bi = txt.toBigIntegerOrNull() ?: return null
                    if (bi.bitLength() > 60) return null
                    raw.add(FTok('n', qOf(bi)))
                }
                ch in "+-*/()" || ch == '÷' -> { raw.add(FTok('o', op = ch.toString())); i++ }
                else -> return null
            }
        }
        if (raw.isEmpty()) return null

        // merge unary minus with following number
        val merged = ArrayList<FTok>()
        var k = 0
        while (k < raw.size) {
            val t = raw[k]
            val prev = merged.lastOrNull()
            val unaryPos = prev == null || (prev.kind == 'o' && prev.op != ")")
            if (unaryPos && isOp(t, "-") && k + 1 < raw.size && raw[k + 1].kind == 'n') {
                val nx = raw[k + 1]
                merged.add(FTok('n', qOf(nx.q!!.n.negate(), nx.q!!.d)))
                k += 2
            } else if (unaryPos && isOp(t, "+")) {
                k++
            } else {
                merged.add(t); k++
            }
        }

        // implicit multiplication
        val out = ArrayList<FTok>()
        for (t in merged) {
            val prev = out.lastOrNull()
            if (prev != null) {
                val prevVal = prev.kind == 'n' || isOp(prev, ")")
                val curVal = t.kind == 'n' || isOp(t, "(")
                if (prevVal && curVal) out.add(FTok('o', op = "*"))
            }
            out.add(t)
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

    private fun stripParens(cur0: List<FTok>): List<FTok> {
        var cur = cur0
        var changed = true
        while (changed) {
            changed = false
            val out = ArrayList<FTok>()
            var i = 0
            while (i < cur.size) {
                if (i + 2 < cur.size && isOp(cur[i], "(") && cur[i + 1].kind == 'n' && isOp(cur[i + 2], ")")) {
                    out.add(cur[i + 1]); i += 3; changed = true
                } else {
                    out.add(cur[i]); i++
                }
            }
            cur = out
        }
        return cur
    }

    private fun findClose(cur: List<FTok>, open: Int): Int? {
        var d = 0
        for (k in open until cur.size) {
            if (isOp(cur[k], "(")) d++
            else if (isOp(cur[k], ")")) { d--; if (d == 0) return k }
        }
        return null
    }

    private fun pretty(t0: List<FTok>): String {
        val t = stripParens(t0)
        val sb = StringBuilder()
        fun disp(x: FTok): String = if (x.kind == 'n') (x.label ?: qText(x.q!!)) else when (x.op) {
            "*" -> "×"
            "-" -> "−"
            else -> x.op
        }
        for (i in t.indices) {
            val cur = t[i]
            val s = disp(cur)
            if (i > 0) {
                val p = disp(t[i - 1])
                val spaced = p == "+" || p == "−" || s == "+" || s == "−" || p == "÷" || s == "÷" ||
                    (p == ")" && cur.kind == 'n') || (t[i - 1].kind == 'n' && s == "(")
                if (spaced) sb.append(' ')
            }
            sb.append(s)
        }
        return sb.toString()
    }

    private fun precOf(op: String): Int = when (op) {
        "/" -> 4
        "*", "÷" -> 3
        "+", "-" -> 2
        else -> 0
    }

    private fun productLabel(a: Q, b: Q): String {
        val af = a.d != ONE
        val bf = b.d != ONE
        return when {
            af && bf -> "(${a.n}×${b.n})/(${a.d}×${b.d})"
            af -> "(${a.n}×${b.n})/${a.d}"
            else -> "(${a.n}×${b.n})/${b.d}"
        }
    }

    private fun reduceOnce(cur: List<FTok>): List<FTok>? {
        // innermost paren group first
        for (i in cur.indices) {
            if (!isOp(cur[i], "(")) continue
            val j = findClose(cur, i) ?: return null
            var hasParen = false
            for (k in i + 1 until j) {
                if (cur[k].kind == 'o' && (cur[k].op == "(" || cur[k].op == ")")) { hasParen = true; break }
            }
            if (hasParen) continue
            if (j == i + 1) return null
            if (j == i + 2 && cur[i + 1].kind == 'n') continue
            val red0 = reduceRange(cur, i + 1, j)
            if (red0 != null) return red0
        }
        return reduceRange(cur, 0, cur.size)
    }

    private fun replaceToken(cur: List<FTok>, idx: Int, tok: FTok): List<FTok> {
        val out = ArrayList<FTok>(cur.size)
        out.addAll(cur.subList(0, idx))
        out.add(tok)
        out.addAll(cur.subList(idx + 1, cur.size))
        return out
    }

    private fun reduceRange(cur: List<FTok>, l: Int, r: Int): List<FTok>? {
        var best = 0
        var bestK = -1
        for (k in l until r) {
            val t = cur[k]
            if (t.kind != 'o') continue
            val op = t.op
            if (op == "(" || op == ")" || op == "") continue
            val binOk = k > l && k + 1 < r && cur[k - 1].kind == 'n' && cur[k + 1].kind == 'n'
            if (binOk) {
                val pr = precOf(op)
                if (pr > best) { best = pr; bestK = k }
            } else if (op == "-" && k + 1 < r && cur[k + 1].kind == 'n' &&
                (k == l || cur[k - 1].kind == 'o')
            ) {
                if (5 > best) { best = 5; bestK = k }
            }
        }
        if (best == 0 || bestK < 0) return null
        val k = bestK
        if (best == 5) {
            val b = cur[k + 1].q!!
            val out = ArrayList<FTok>(cur.size)
            out.addAll(cur.subList(0, k))
            out.add(FTok('n', red(qOf(b.n.negate(), b.d)) ?: return null))
            out.addAll(cur.subList(k + 2, cur.size))
            return out
        }
        val a = cur[k - 1].q!!
        val b = cur[k + 1].q!!
        val op = cur[k].op

        if (op == "+" || op == "-") {
            if (a.d != b.d) {
                // common denominator step: rewrite both operands, then add next round
                val lc = lcm(a.d, b.d)
                val na = a.n.multiply(lc.divide(a.d))
                val nb = b.n.multiply(lc.divide(b.d))
                val out = ArrayList<FTok>(cur.size)
                out.addAll(cur.subList(0, k - 1))
                out.add(FTok('n', qOf(na, lc)))
                out.add(cur[k])
                out.add(FTok('n', qOf(nb, lc)))
                out.addAll(cur.subList(k + 2, cur.size))
                return out
            }
            val rawN = if (op == "+") a.n.add(b.n) else a.n.subtract(b.n)
            val raw = qOf(rawN, a.d)
            val res = red(raw) ?: return null
            val label = if (raw != res && raw.n.signum() != 0) qText(raw) else null
            return replaceToken(cur, k - 1, FTok('n', res, label = label)).let { list ->
                val out = ArrayList<FTok>(list.size)
                out.addAll(list.subList(0, k))
                out.addAll(list.subList(k + 2, list.size))
                out
            }
        }

        if (op == "*") {
            val raw = qOf(a.n.multiply(b.n), a.d.multiply(b.d))
            val res = red(raw) ?: return null
            val label = if (a.d != ONE || b.d != ONE) productLabel(a, b)
            else if (raw != res && raw.n.signum() != 0) qText(raw) else null
            val out = ArrayList<FTok>(cur.size)
            out.addAll(cur.subList(0, k - 1))
            out.add(FTok('n', res, label = label))
            out.addAll(cur.subList(k + 2, cur.size))
            return out
        }

        if (op == "/" || op == "÷") {
            if (b.n.signum() == 0) return null
            if (a.d == ONE && b.d == ONE) {
                var rn = a.n
                var rd = b.n
                if (rd.signum() < 0) { rn = rn.negate(); rd = rd.negate() }
                val raw = qOf(rn, rd)
                val res = red(raw) ?: return null
                val label = if (raw != res) qText(raw) else null
                val out = ArrayList<FTok>(cur.size)
                out.addAll(cur.subList(0, k - 1))
                out.add(FTok('n', res, label = label))
                out.addAll(cur.subList(k + 2, cur.size))
                return out
            }
            // divide by a fraction = multiply by its reciprocal
            var rn = b.d
            var rd = b.n
            if (rd.signum() < 0) { rn = rn.negate(); rd = rd.negate() }
            val out = ArrayList<FTok>(cur.size)
            out.addAll(cur.subList(0, k - 1))
            out.add(cur[k - 1])
            out.add(FTok('o', op = "*"))
            out.add(FTok('n', qOf(rn, rd)))
            out.addAll(cur.subList(k + 2, cur.size))
            return out
        }
        return null
    }

    fun compute(src: String, st: CalcState, expected: Double): List<String>? {
        if (!expected.isFinite()) return null
        val norm = normalize(src) ?: return null
        var cur = tokenize(norm) ?: return null
        if (cur.size <= 1) return null
        val orig = pretty(cur)
        val steps = ArrayList<String>()
        fun push(list: List<FTok>) {
            if (steps.size >= 7) return
            val s = pretty(list)
            if (s.isNotEmpty() && s != orig && steps.lastOrNull() != s) steps.add(s)
        }
        var guard = 0
        while (guard++ < 80) {
            cur = stripParens(cur)
            if (cur.size == 1 && cur[0].kind == 'n' && cur[0].label == null) break
            val labIdx = cur.indexOfFirst { it.kind == 'n' && it.label != null }
            if (labIdx >= 0) {
                cur = replaceToken(cur, labIdx, cur[labIdx].copy(label = null))
                push(cur)
                continue
            }
            val next = reduceOnce(cur)
            if (next == null) break
            cur = next
            push(cur)
        }
        val fin = cur.singleOrNull() ?: return null
        if (fin.kind != 'n' || fin.q == null) return null
        val qf = red(fin.q) ?: return null
        val valD = qf.n.toDouble() / qf.d.toDouble()
        if (abs(valD - expected) > 1e-9 * maxOf(1.0, abs(expected))) return null
        val fracS = qText(qf)
        if (steps.isEmpty() || steps.lastOrNull() != fracS) {
            if (steps.size < 7 && fracS != orig) steps.add(fracS)
        }
        val mixed = mixedOf(qf)
        if (mixed != null && steps.lastOrNull() != mixed && steps.size < 8) steps.add(mixed)
        if (steps.isEmpty()) return null
        return steps
    }
}
