package com.ashraf.calcpro

import java.math.BigDecimal
import java.math.BigInteger
import java.math.MathContext
import java.math.RoundingMode
import kotlin.math.*
import kotlin.random.Random

class CalcError(message: String) : Exception(message)
class TimeoutEx : Exception("العملية طويلة")

object TimeCap {
    private val tl = ThreadLocal<Long>()
    fun start(ms: Long = 2000) { tl.set(System.currentTimeMillis() + ms) }
    fun stop() { tl.remove() }
    fun check() {
        val d = tl.get() ?: return
        if (System.currentTimeMillis() > d) throw TimeoutEx()
    }
}

enum class AngleMode(val label: String) { DEG("DEG"), RAD("RAD"), GRAD("GRAD") }

data class CalcState(
    var angle: AngleMode = AngleMode.DEG,
    var ans: Double = 0.0,
    val vars: MutableMap<String, Double> = mutableMapOf()
) {
    fun snapshot(): CalcState = CalcState(angle, ans, HashMap(vars))
}

/* ---------- formatting ---------- */
fun fmt(x: Double, d: Int = 12): String {
    if (x.isNaN()) return "غير معرّف"
    if (!x.isFinite()) return if (x > 0) "∞" else "-∞"
    if (x == 0.0) return "0"
    val ax = abs(x)
    if (ax >= 1e15 || ax < 1e-6) {
        val s = String.format(java.util.Locale.US, "%.${max(0, d - 1)}e", x)
        val parts = s.split("e")
        var m = parts[0]
        if (m.contains('.')) m = m.trimEnd('0').trimEnd('.')
        val ex = parts[1].toInt()
        return m + "e" + ex
    }
    return BigDecimal(x).round(MathContext(max(1, d), RoundingMode.HALF_UP)).stripTrailingZeros().toPlainString()
}

fun toFrac(x: Double, maxDen: Long = 100000): String? {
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
    return (if (sign < 0) "-" else "") + "$h1/$k1"
}

fun sub(i: Any): String = i.toString().map { ch ->
    when (ch) { '0' -> '₀'; '1' -> '₁'; '2' -> '₂'; '3' -> '₃'; '4' -> '₄'; '5' -> '₅'; '6' -> '₆'; '7' -> '₇'; '8' -> '₈'; '9' -> '₉'; else -> ch }
}.joinToString("")

fun sup(i: Any): String = i.toString().map { ch ->
    when (ch) { '0' -> '⁰'; '1' -> '¹'; '2' -> '²'; '3' -> '³'; '4' -> '⁴'; '5' -> '⁵'; '6' -> '⁶'; '7' -> '⁷'; '8' -> '⁸'; '9' -> '⁹'; else -> ch }
}.joinToString("")

/* ---------- scalar helpers ---------- */
internal object SMath {
    fun a2r(v: Double, ang: AngleMode): Double = when (ang) {
        AngleMode.DEG -> v * PI / 180.0
        AngleMode.GRAD -> v * PI / 200.0
        else -> v
    }
    fun r2a(v: Double, ang: AngleMode): Double = when (ang) {
        AngleMode.DEG -> v * 180.0 / PI
        AngleMode.GRAD -> v * 200.0 / PI
        else -> v
    }
    fun cl(v: Double): Double = if (abs(v) < 1e-15) 0.0 else v

    fun trig(kind: String, x: Double, ang: AngleMode): Double {
        if (ang != AngleMode.RAD) {
            val full = if (ang == AngleMode.DEG) 360.0 else 400.0
            val q = full / 4.0
            val r = ((x % full) + full) % full
            val kf = r / q
            val k = kf.roundToInt()
            if (abs(kf - k) < 1e-12) {
                return when (kind) {
                    "sin" -> doubleArrayOf(0.0, 1.0, 0.0, -1.0)[k % 4]
                    "cos" -> doubleArrayOf(1.0, 0.0, -1.0, 0.0)[k % 4]
                    "tan" -> if (k % 2 == 0) 0.0 else Double.NaN
                    else -> Double.NaN
                }
            }
        }
        val r = a2r(x, ang)
        return cl(when (kind) { "sin" -> sin(r); "cos" -> cos(r); "tan" -> tan(r); else -> Double.NaN })
    }

    fun gamma(z0: Double): Double {
        var z = z0
        if (z < 0.5) return PI / (sin(PI * z) * gamma(1.0 - z))
        z -= 1.0
        val c = doubleArrayOf(
            0.99999999999980993, 676.5203681218851, -1259.1392167224028, 771.32342877765313,
            -176.61502916214059, 12.507343278686905, -0.13857109526572012, 9.9843695780195716e-6,
            1.5056327351493116e-7
        )
        var x = c[0]
        for (i in 1 until 9) x += c[i] / (z + i)
        val t = z + 7.5
        return sqrt(2.0 * PI) * t.pow(z + 0.5) * exp(-t) * x
    }

    fun fact(n: Double): Double {
        if (n.isFinite() && n == floor(n)) {
            if (n < 0) return Double.NaN
            if (n > 170) return Double.POSITIVE_INFINITY
            var r = 1.0
            var i = 2
            while (i <= n.toInt()) { r *= i; i++ }
            return r
        }
        return gamma(n + 1.0)
    }

    fun ncr(n: Double, r0: Double): Double {
        if (!(n.isFinite() && n == floor(n)) || !(r0.isFinite() && r0 == floor(r0)) || r0 < 0 || r0 > n) return Double.NaN
        var r = min(r0, n - r0)
        var v = 1.0
        var i = 1.0
        while (i <= r) { v = v * (n - r + i) / i; i += 1.0 }
        return floor(v + 0.5)
    }

    fun npr(n: Double, r: Double): Double {
        if (!(n.isFinite() && n == floor(n)) || !(r.isFinite() && r == floor(r)) || r < 0 || r > n) return Double.NaN
        var v = 1.0
        var i = 0.0
        while (i < r) { v *= (n - i); i += 1.0 }
        return v
    }

    fun gcd2(a0: Double, b0: Double): Double {
        var a = abs(a0); var b = abs(b0)
        while (b != 0.0) { val t = a % b; a = b; b = t }
        return a
    }

    fun pw(a: Double, b: Double): Double {
        if (a < 0 && b != floor(b) && b != 0.0) {
            val inv = 1.0 / b
            val ri = round(inv)
            if (abs(inv - ri) < 1e-9 && abs(ri % 2.0) == 1.0) return -((-a).pow(b))
        }
        return a.pow(b)
    }

    fun gcdList(v: List<Double>): Double {
        if (v.isEmpty()) return Double.NaN
        var acc = v[0]
        for (i in 1 until v.size) acc = gcd2(acc, v[i])
        return acc
    }

    fun lcmList(v: List<Double>): Double {
        if (v.isEmpty()) return Double.NaN
        var acc = v[0]
        for (i in 1 until v.size) {
            val g = gcd2(acc, v[i])
            acc = abs(acc * v[i]) / g
        }
        return acc
    }

    fun applyFn(n: String, v: List<Double>, st: CalcState): Double {
        val x = if (v.isNotEmpty()) v[0] else Double.NaN
        return when (n) {
            "sin" -> trig("sin", x, st.angle)
            "cos" -> trig("cos", x, st.angle)
            "tan" -> trig("tan", x, st.angle)
            "asin" -> r2a(asin(x), st.angle)
            "acos" -> r2a(acos(x), st.angle)
            "atan" -> r2a(atan(x), st.angle)
            "sinh" -> sinh(x)
            "cosh" -> cosh(x)
            "tanh" -> tanh(x)
            "asinh" -> asinh(x)
            "acosh" -> acosh(x)
            "atanh" -> atanh(x)
            "sec" -> 1.0 / trig("cos", x, st.angle)
            "csc" -> 1.0 / trig("sin", x, st.angle)
            "cot" -> trig("cos", x, st.angle) / trig("sin", x, st.angle)
            "ln" -> ln(x)
            "log" -> log10(x)
            "log2" -> log2(x)
            "exp" -> exp(x)
            "sqrt" -> sqrt(x)
            "cbrt" -> cbrt(x)
            "abs" -> abs(x)
            "sign" -> sign(x)
            "floor" -> floor(x)
            "ceil" -> ceil(x)
            "round" -> floor(x + 0.5)
            "trunc" -> if (x >= 0) floor(x) else ceil(x)
            "fact" -> fact(x)
            "gamma" -> gamma(x)
            "ncr" -> ncr(x, if (v.size > 1) v[1] else Double.NaN)
            "npr" -> npr(x, if (v.size > 1) v[1] else Double.NaN)
            "gcd" -> gcdList(v)
            "lcm" -> lcmList(v)
            "min" -> v.minOrNull() ?: Double.NaN
            "max" -> v.maxOrNull() ?: Double.NaN
            "root" -> {
                val nn = if (v.size > 1) v[1] else Double.NaN
                if (x < 0 && abs(nn % 2.0) == 1.0) -(-x).pow(1.0 / nn) else x.pow(1.0 / nn)
            }
            "pow" -> pw(x, if (v.size > 1) v[1] else Double.NaN)
            "hypot" -> {
                var s = 0.0
                for (a in v) s += a * a
                sqrt(s)
            }
            "rad" -> x * PI / 180.0
            "deg" -> x * 180.0 / PI
            "mod" -> { val y = if (v.size > 1) v[1] else Double.NaN; ((x % y) + y) % y }
            "rand" -> Random.nextDouble()
            else -> Double.NaN
        }
    }

    private val ONE_ARG = setOf(
        "sin", "cos", "tan", "asin", "acos", "atan", "sinh", "cosh", "tanh", "asinh", "acosh", "atanh",
        "sec", "csc", "cot", "ln", "log", "log2", "exp", "sqrt", "cbrt", "abs", "sign", "floor", "ceil",
        "round", "trunc", "fact", "gamma", "rad", "deg"
    )
    private val TWO_ARG = setOf("ncr", "npr", "root", "pow", "mod")
    private val VARIADIC = setOf("gcd", "lcm", "min", "max", "hypot")

    fun fnArity(n: String): Int? = when {
        n == "rand" -> 0
        n in VARIADIC -> -1
        n in TWO_ARG -> 2
        n in ONE_ARG -> 1
        else -> null
    }

    val CONST = mapOf("pi" to PI, "e" to E, "tau" to 2.0 * PI, "phi" to (1.0 + sqrt(5.0)) / 2.0)
}

/* ---------- tokenizer + compiler ---------- */
data class Compiled(val fn: (Map<String, Double>) -> Double, val vars: List<String>)

class Compiler(private val src: String, private val st: CalcState) {
    private data class Tok(val t: Char, val v: String)
    private val T: List<Tok> = tokenize(src)
    private var p = 0
    private val used = LinkedHashSet<String>()

    private class Node(val f: (Map<String, Double>) -> Double, val pct: Boolean = false)

    private fun fail(m: String): Nothing = throw CalcError(m)
    private fun pk(): Tok? = if (p < T.size) T[p] else null
    private fun nx(): Tok? = if (p < T.size) T[p++] else null
    private fun isOp(v: String): Boolean { val t = pk(); return t != null && t.t == 'o' && t.v == v }

    fun parse(): Compiled {
        if (T.isEmpty()) fail("التعبير فارغ")
        val f = expr()
        if (p < T.size) fail("رمز غير متوقع: ${T[p].v}")
        return Compiled({ e -> f.f(e) }, used.toList())
    }

    private fun expr(): Node {
        var l = term()
        while (isOp("+") || isOp("-")) {
            val o = nx()!!.v
            val r = term()
            val a = l
            l = if (r.pct) {
                Node({ e ->
                    if (o == "+") a.f(e) + a.f(e) * r.f(e) else a.f(e) - a.f(e) * r.f(e)
                })
            } else {
                Node({ e -> if (o == "+") a.f(e) + r.f(e) else a.f(e) - r.f(e) })
            }
        }
        return l
    }

    private fun term(): Node {
        var l = unary()
        while (true) {
            val t = pk() ?: break
            val kind: String
            if (t.t == 'o' && (t.v == "*" || t.v == "/")) { nx(); kind = t.v }
            else if (t.t == 'i' && t.v == "mod") { nx(); kind = "mod" }
            else if (t.t == 'n' || t.t == 'i' || (t.t == 'o' && t.v == "(")) kind = "imp"
            else break
            val r = if (kind == "imp") power() else unary()
            val a = l
            l = when (kind) {
                "/" -> Node({ e -> a.f(e) / r.f(e) })
                "mod" -> Node({ e -> val x = a.f(e); val y = r.f(e); ((x % y) + y) % y })
                else -> Node({ e -> a.f(e) * r.f(e) })
            }
        }
        return l
    }

    private fun unary(): Node {
        if (isOp("-")) { nx(); val a = unary(); return Node({ e -> -a.f(e) }) }
        if (isOp("+")) { nx(); return unary() }
        return power()
    }

    private fun power(): Node {
        val b = postfix()
        if (isOp("^")) {
            nx()
            val x = unary()
            return Node({ e -> SMath.pw(b.f(e), x.f(e)) })
        }
        return b
    }

    private fun postfix(): Node {
        var v = primary()
        while (true) {
            if (isOp("!")) { nx(); val a = v; v = Node({ e -> SMath.fact(a.f(e)) }) }
            else if (isOp("%")) { nx(); val a = v; v = Node({ e -> a.f(e) / 100.0 }, pct = true) }
            else if (isOp("°")) {
                nx(); val a = v
                v = Node({ e ->
                    val x = a.f(e)
                    when (st.angle) {
                        AngleMode.DEG -> x
                        AngleMode.RAD -> x * PI / 180.0
                        AngleMode.GRAD -> x * 200.0 / 180.0
                    }
                })
            } else break
        }
        return v
    }

    private fun closeParen() {
        if (isOp(")")) nx()
        else if (pk() != null) fail("رمز غير متوقع: ${pk()!!.v}")
    }

    private fun primary(): Node {
        val t = nx() ?: fail("التعبير ناقص")
        if (t.t == 'n') { val v = t.v.toDoubleOrNull() ?: fail("رقم غير صالح: ${t.v}"); return Node({ _ -> v }) }
        if (t.t == 'o') {
            if (t.v == "(") { val x = expr(); closeParen(); return x }
            if (t.v == "|") { val x = expr(); if (isOp("|")) nx(); return Node({ e -> abs(x.f(e)) }) }
            fail("رمز غير متوقع: ${t.v}")
        }
        val n0 = t.v
        val n = if (n0.length > 1) n0.lowercase() else n0
        val arity = SMath.fnArity(n)
        if (arity != null) {
            val args = ArrayList<Node>()
            if (isOp("(")) {
                nx()
                if (!isOp(")")) {
                    args.add(expr())
                    while (isOp(",")) { nx(); args.add(expr()) }
                }
                closeParen()
            } else {
                args.add(unary())
            }
            val need = if (arity == -1) 1 else arity
            if (args.size < need) fail("وسائط ناقصة للدالة $n")
            return Node({ e -> SMath.applyFn(n, args.map { it.f(e) }, st) })
        }
        if (SMath.CONST.containsKey(n)) { val v = SMath.CONST[n]!!; return Node({ _ -> v }) }
        if (n == "ans") return Node({ _ -> st.ans })
        val names = splitVars(n0)
        names.forEach { used.add(it) }
        return Node({ e ->
            var acc = 1.0
            for (nm in names) {
                val v = e[nm] ?: st.vars[nm] ?: fail("متغير غير معرّف: $nm")
                acc *= v
            }
            acc
        })
    }

    companion object {
        fun splitVars(n: String): List<String> =
            if (n.length > 1 && n.all { it in 'A'..'Z' || it in 'a'..'z' }) n.map { it.toString() } else listOf(n)

        private fun tokenize(src0: String): List<Tok> {
            var s = src0
            val sb = StringBuilder()
            for (ch in s) {
                when {
                    ch in '\u200E'..'\u200F' || ch in '\u202A'..'\u202E' || ch in '\u2066'..'\u2069' -> {}
                    ch in '\u0660'..'\u0669' -> sb.append(('0' + (ch - '\u0660')))
                    ch in '\u06F0'..'\u06F9' -> sb.append(('0' + (ch - '\u06F0')))
                    else -> sb.append(ch)
                }
            }
            s = sb.toString()
            s = s.replace(Regex("[×·⋅]"), "*").replace("÷", "/").replace(Regex("[−–—]"), "-")
                .replace("√", " sqrt ").replace("∛", " cbrt ").replace("π", " pi ")
                .replace("،", ",").replace("٫", ".").replace("²", "^2").replace("³", "^3")
                .replace("**", "^").trim()

            val out = ArrayList<Tok>()
            var i = 0
            val n = s.length
            while (i < n) {
                val ch = s[i]
                if (ch.isWhitespace()) { i++; continue }
                if (ch.isDigit() || (ch == '.' && i + 1 < n && s[i + 1].isDigit())) {
                    val st0 = i
                    while (i < n && s[i].isDigit()) i++
                    if (i < n && s[i] == '.') { i++; while (i < n && s[i].isDigit()) i++ }
                    if (i < n && (s[i] == 'e' || s[i] == 'E')) {
                        val save = i
                        i++
                        if (i < n && (s[i] == '+' || s[i] == '-')) i++
                        var digits = false
                        while (i < n && s[i].isDigit()) { i++; digits = true }
                        if (!digits) i = save
                    }
                    out.add(Tok('n', s.substring(st0, i)))
                } else if (ch in 'A'..'Z' || ch in 'a'..'z' || ch == '_') {
                    val st0 = i
                    while (i < n && (s[i] in 'A'..'Z' || s[i] in 'a'..'z' || s[i].isDigit() || s[i] == '_')) i++
                    out.add(Tok('i', s.substring(st0, i)))
                } else {
                    out.add(Tok('o', ch.toString()))
                    i++
                }
            }
            return out
        }
    }
}

object MathEval {
    fun compile(src: String, st: CalcState): Compiled = Compiler(src, st).parse()

    fun evalStr(s: String, st: CalcState, env: Map<String, Double> = emptyMap()): Double =
        compile(s, st).fn(env)

    fun evalChecked(s: String, st: CalcState, env: Map<String, Double> = emptyMap()): Double {
        val v = evalStr(s, st, env)
        if (v.isNaN()) throw CalcError("نتيجة غير معرّفة (خارج مجال الدالة)")
        if (!v.isFinite()) throw CalcError("قسمة على صفر أو تجاوز للحد الأقصى")
        return v
    }

    fun mkFn(src: String, st: CalcState, vn: String = "x"): (Double) -> Double {
        val c = compile(src, st)
        return { x -> c.fn(mapOf(vn to x)) }
    }
}

/* ---------- linear algebra ---------- */
typealias Mat = List<List<Double>>

fun mClone(M: Mat): Mat = M.map { it.toList() }

data class RrefRes(val M: Mat, val rank: Int, val piv: List<Int>)

fun rref(M0: Mat): RrefRes {
    val M = mClone(M0).toMutableList()
    val R = M.size
    val C = M[0].size
    var mx = 0.0
    for (r in M) for (v in r) mx = max(mx, abs(v))
    val tol = 1e-11 * max(1.0, mx)
    var row = 0
    val piv = ArrayList<Int>()
    for (c in 0 until C) {
        if (row >= R) break
        var p = row
        for (i in row + 1 until R) if (abs(M[i][c]) > abs(M[p][c])) p = i
        if (abs(M[p][c]) <= tol) continue
        val tmp = M[row]; M[row] = M[p]; M[p] = tmp
        val d = M[row][c]
        M[row] = M[row].map { it / d }
        for (i in 0 until R) {
            if (i != row) {
                val f = M[i][c]
                if (f != 0.0) M[i] = M[i].mapIndexed { j, v -> v - f * M[row][j] }
            }
        }
        piv.add(c)
        row++
    }
    return RrefRes(M, row, piv)
}

fun det(M: Mat): Double {
    val n = M.size
    if (M.any { it.size != n }) throw CalcError("المحدد يتطلب مصفوفة مربعة")
    val A = mClone(M).map { it.toMutableList() }.toMutableList()
    var d = 1.0
    var mx = 0.0
    for (r in A) for (v in r) mx = max(mx, abs(v))
    for (c in 0 until n) {
        var p = c
        for (i in c + 1 until n) if (abs(A[i][c]) > abs(A[p][c])) p = i
        if (abs(A[p][c]) < 1e-13 * max(1.0, mx)) return 0.0
        if (p != c) { val t = A[p]; A[p] = A[c]; A[c] = t; d = -d }
        d *= A[c][c]
        for (i in c + 1 until n) {
            val f = A[i][c] / A[c][c]
            for (j in c until n) A[i][j] -= f * A[c][j]
        }
    }
    return d
}

fun inv(M: Mat): Mat {
    val n = M.size
    if (M.any { it.size != n }) throw CalcError("المعكوس يتطلب مصفوفة مربعة")
    val aug = M.mapIndexed { i, r -> r + List(n) { j -> if (i == j) 1.0 else 0.0 } }
    val rr = rref(aug)
    if (rr.piv.size < n || rr.piv[n - 1] >= n) throw CalcError("المصفوفة شاذة (محددها صفر) ولا معكوس لها")
    return rr.M.map { it.subList(n, 2 * n).toList() }
}

fun mmul(A: Mat, B: Mat): Mat {
    if (A[0].size != B.size) throw CalcError("أبعاد غير متوافقة للضرب")
    return A.map { r ->
        (0 until B[0].size).map { j ->
            var s = 0.0
            for (k in B.indices) s += r[k] * B[k][j]
            s
        }
    }
}

fun mT(A: Mat): Mat = (0 until A[0].size).map { j -> A.map { it[j] } }

sealed class SysSol {
    object None : SysSol()
    data class Inf(val rank: Int) : SysSol()
    data class One(val x: List<Double>) : SysSol()
}

fun solveSys(A: Mat, b: List<Double>): SysSol {
    val n = A[0].size
    val aug = A.mapIndexed { i, r -> r + b[i] }
    val rr = rref(aug)
    if (rr.piv.contains(n)) return SysSol.None
    if (rr.rank < n) return SysSol.Inf(rr.rank)
    val x = MutableList(n) { 0.0 }
    rr.piv.forEachIndexed { i, c -> x[c] = rr.M[i][n] }
    return SysSol.One(x)
}

/* ---------- numeric analysis ---------- */
fun derivative(f: (Double) -> Double, x: Double): Double {
    val h = 1e-4 * max(1.0, abs(x))
    fun D(hh: Double): Double = (f(x + hh) - f(x - hh)) / (2 * hh)
    return (4 * D(h / 2) - D(h)) / 3
}

fun derivative2(f: (Double) -> Double, x: Double): Double {
    val h = 1e-2 * max(1.0, abs(x))
    fun D(hh: Double): Double = (f(x + hh) - 2 * f(x) + f(x - hh)) / (hh * hh)
    return (4 * D(h / 2) - D(h)) / 3
}

fun safe(f: (Double) -> Double, x: Double): Double {
    return try {
        f(x)
    } catch (t: TimeoutEx) {
        throw t
    } catch (e: Throwable) {
        Double.NaN
    }
}

fun integrate(f: (Double) -> Double, a0: Double, b0: Double): Double {
    if (a0 == b0) return 0.0
    var a = a0; var b = b0
    var sign = 1.0
    if (a > b) { val t = a; a = b; b = t; sign = -1.0 }
    val T = 3.3
    val P = PI / 2
    fun g(x: Double): Double {
        val v = f(x)
        if (!v.isFinite()) throw CalcError("الدالة غير معرّفة داخل مجال التكامل")
        return v
    }
    fun piece(lo: Double, hi: Double): Double {
        val hw = (hi - lo) / 2
        fun term(t: Double): Double {
            val u = P * sinh(t)
            val au = abs(u)
            val d = 2 * hw / (exp(2 * au) + 1)
            if (d <= 0) return 0.0
            val x = if (u < 0) lo + d else hi - d
            if ((u < 0 && x <= lo) || (u > 0 && x >= hi)) return 0.0
            val w = hw * P * cosh(t) / (cosh(u) * cosh(u))
            return w * g(x)
        }
        val h = 1.0
        var S = term(0.0)
        var k = 1.0
        while (k * h <= T) { TimeCap.check(); S += term(k * h) + term(-k * h); k += 1.0 }
        var I = h * S
        for (lv in 1..7) {
            val hh = h / (1 shl lv)
            var kk = 1.0
            while (kk * hh <= T) { S += term(kk * hh) + term(-kk * hh); kk += 2.0 }
            val In = hh * S
            if (lv >= 3 && abs(In - I) <= 1e-13 * max(1.0, abs(In))) { I = In; break }
            I = In
        }
        return I
    }
    val N = 8
    val step = (b - a) / N
    var tot = 0.0
    for (i in 0 until N) {
        TimeCap.check()
        tot += piece(a + i * step, if (i == N - 1) b else a + (i + 1) * step)
    }
    return sign * tot
}

fun scanRoots(f: (Double) -> Double, a: Double, b: Double, N: Int = 4000, tol: Double = 1e-6): List<Double> {
    val out = ArrayList<Double>()
    val dx = (b - a) / N
    var xp = a
    var fp = safe(f, xp)
    fun push(r: Double) {
        for (v in out) if (abs(v - r) < 1e-7 * max(1.0, abs(r))) return
        out.add(r)
    }
    for (i in 1..N) {
        if (i % 64 == 0) TimeCap.check()
        val x = a + i * dx
        val fx = safe(f, x)
        if (fp.isFinite() && fx.isFinite()) {
            if (fp == 0.0) push(xp)
            else if (fp * fx < 0) {
                var lo = xp; var hi = x; var flo = fp
                for (k in 0 until 200) {
                    val mid = (lo + hi) / 2
                    val fm = safe(f, mid)
                    if (!fm.isFinite()) break
                    if (fm == 0.0) { lo = mid; hi = mid; break }
                    if (flo * fm < 0) hi = mid else { lo = mid; flo = fm }
                    if (abs(hi - lo) < 1e-15 * max(1.0, abs(lo))) break
                }
                val r = (lo + hi) / 2
                if (abs(safe(f, r)) < tol) push(r)
            }
        }
        xp = x; fp = fx
    }
    if (fp == 0.0) push(xp)
    return out.sorted()
}

fun touchRoots(f: (Double) -> Double, a: Double, b: Double, N: Int = 4000): List<Double> {
    val out = ArrayList<Double>()
    val dx = (b - a) / N
    val v = DoubleArray(N + 1) { i -> abs(safe(f, a + i * dx)) }
    for (i in 1 until N) {
        if (i % 64 == 0) TimeCap.check()
        if (v[i].isFinite() && v[i] <= v[i - 1] && v[i] <= v[i + 1] && v[i] < 1e-2) {
            var lo = a + (i - 1) * dx
            var hi = a + (i + 1) * dx
            for (k in 0 until 120) {
                val m1 = lo + (hi - lo) / 3
                val m2 = hi - (hi - lo) / 3
                if (abs(safe(f, m1)) < abs(safe(f, m2))) hi = m2 else lo = m1
            }
            val r = (lo + hi) / 2
            if (abs(safe(f, r)) < 1e-9 && out.none { abs(it - r) < 1e-6 }) out.add(r)
        }
    }
    return out
}

fun allRealRoots(f: (Double) -> Double): List<Double> {
    val set = ArrayList<Double>()
    val ranges = arrayOf(
        doubleArrayOf(-10.0, 10.0, 20000.0),
        doubleArrayOf(-100.0, 100.0, 20000.0),
        doubleArrayOf(-1000.0, 1000.0, 20000.0)
    )
    for (rg in ranges) {
        val roots = scanRoots(f, rg[0], rg[1], rg[2].toInt()) + touchRoots(f, rg[0], rg[1], rg[2].toInt())
        for (r in roots) {
            if (set.none { abs(it - r) < 1e-6 * max(1.0, abs(r)) }) set.add(r)
        }
    }
    return set.sorted().map { r ->
        val rr = floor(r * 1e9 + 0.5) / 1e9
        if (abs(f(rr)) <= abs(f(r))) rr else r
    }
}

/* ---------- polynomials ---------- */
fun gaussSolve(A: Mat, b: List<Double>): List<Double>? {
    val n = b.size
    val M = A.mapIndexed { i, r -> (r + b[i]).toMutableList() }.toMutableList()
    for (c in 0 until n) {
        TimeCap.check()
        var p = c
        for (i in c + 1 until n) if (abs(M[i][c]) > abs(M[p][c])) p = i
        if (abs(M[p][c]) < 1e-14) return null
        val tmp = M[c]; M[c] = M[p]; M[p] = tmp
        for (i in c + 1 until n) {
            val f = M[i][c] / M[c][c]
            for (j in c..n) M[i][j] -= f * M[c][j]
        }
    }
    val x = DoubleArray(n)
    for (i in n - 1 downTo 0) {
        var s = M[i][n]
        for (j in i + 1 until n) s -= M[i][j] * x[j]
        x[i] = s / M[i][i]
    }
    return x.toList()
}

fun detectPoly(f: (Double) -> Double, maxDeg: Int = 8): List<Double>? {
    try {
        val pts = (0..maxDeg).map { it - floor(maxDeg / 2.0) }
        val ys = pts.map { x ->
            val v = safe(f, x)
            if (!v.isFinite()) return null
            v
        }
        val A = pts.map { x -> (0..maxDeg).map { j -> x.pow(j) } }
        val c0 = gaussSolve(A, ys) ?: return null
        val mx = c0.maxOf { abs(it) }
        val c: MutableList<Double> = c0.map { v ->
            val r = floor(v + 0.5)
            if (abs(v - r) < 1e-7 * (1 + abs(r))) r else v
        }.toMutableList()
        while (c.size > 1 && abs(c.last()) <= 1e-8 * max(1.0, mx)) c.removeAt(c.size - 1)
        fun P(x: Double): Double {
            var s = 0.0
            for (k in c.indices.reversed()) s = s * x + c[k]
            return s
        }
        for (x in doubleArrayOf(0.37, -1.31, 2.13, -2.9, 1.7, 0.05, 7.3, -11.7, 25.1, -60.3)) {
            val v = safe(f, x)
            if (!v.isFinite() || abs(v - P(x)) > 1e-7 * (1 + abs(v))) return null
        }
        return c
    } catch (t: TimeoutEx) {
        throw t
    } catch (e: Throwable) {
        return null
    }
}

private fun cadd(a: DoubleArray, b: DoubleArray) = doubleArrayOf(a[0] + b[0], a[1] + b[1])
private fun csub(a: DoubleArray, b: DoubleArray) = doubleArrayOf(a[0] - b[0], a[1] - b[1])
private fun cmul(a: DoubleArray, b: DoubleArray) = doubleArrayOf(a[0] * b[0] - a[1] * b[1], a[0] * b[1] + a[1] * b[0])
private fun cdiv(a: DoubleArray, b: DoubleArray): DoubleArray {
    val d = b[0] * b[0] + b[1] * b[1]
    return doubleArrayOf((a[0] * b[0] + a[1] * b[1]) / d, (a[1] * b[0] - a[0] * b[1]) / d)
}

fun polyRoots(c: List<Double>): List<DoubleArray> {
    val n = c.size - 1
    val a = c.map { it / c[n] }
    fun P(z: DoubleArray): DoubleArray {
        var r = doubleArrayOf(1.0, 0.0)
        for (i in n - 1 downTo 0) r = cadd(cmul(r, z), doubleArrayOf(a[i], 0.0))
        return r
    }
    var R = 1 + a.subList(0, n).maxOf { abs(it) }
    R = min(R, (abs(a[0]).takeIf { it != 0.0 } ?: 1.0).pow(1.0 / n) * 1.5 + 1)
    val z = ArrayList<DoubleArray>()
    for (k in 0 until n) {
        val ang = 2 * PI * k / n + 0.4
        z.add(doubleArrayOf(R * cos(ang), R * sin(ang)))
    }
    for (it in 0 until 3000) {
        if (it % 50 == 0) TimeCap.check()
        var md = 0.0
        for (i in 0 until n) {
            var den = doubleArrayOf(1.0, 0.0)
            for (j in 0 until n) if (j != i) den = cmul(den, csub(z[i], z[j]))
            if (den[0] == 0.0 && den[1] == 0.0) den = doubleArrayOf(1e-12, 0.0)
            val d = cdiv(P(z[i]), den)
            z[i] = csub(z[i], d)
            md = max(md, hypot(d[0], d[1]) / (1 + hypot(z[i][0], z[i][1])))
        }
        if (md < 1e-15) break
    }
    return z
}

data class GRoot(val re: Double, val im: Double, var m: Int)

fun groupRoots(z: List<DoubleArray>, c: List<Double>): List<GRoot> {
    fun P(x: Double): Double {
        var s = 0.0
        for (k in c.indices.reversed()) s = s * x + c[k]
        return s
    }
    val scale = c.maxOf { abs(it) }
    val items = z.map { (re, im) ->
        if (abs(im) < 1e-6 * (1 + abs(re))) doubleArrayOf(re, 0.0) else doubleArrayOf(re, im)
    }
    val out = ArrayList<GRoot>()
    for (r in items) {
        val idx = out.indexOfFirst { hypot(it.re - r[0], it.im - r[1]) < 1e-5 * (1 + hypot(r[0], r[1])) }
        if (idx >= 0) {
            val g = out[idx]
            val nm = g.m + 1
            out[idx] = GRoot((g.re * g.m + r[0]) / nm, (g.im * g.m + r[1]) / nm, nm)
        } else out.add(GRoot(r[0], r[1], 1))
    }
    for (i in out.indices) {
        val o = out[i]
        if (o.im == 0.0) {
            val r6 = floor(o.re * 1e6 + 0.5) / 1e6
            if (abs(P(r6)) < 1e-9 * max(1.0, scale)) out[i] = GRoot(r6, 0.0, o.m)
        }
    }
    return out.filter { it.im >= 0 }.sortedWith(compareBy({ it.re }, { it.im }))
}

/* ---------- stats ---------- */
data class StatsRes(
    val n: Int, val sum: Double, val mean: Double, val median: Double, val q1: Double, val q3: Double,
    val min: Double, val max: Double, val range: Double, val varP: Double, val varS: Double,
    val sdP: Double, val sdS: Double, val sumsq: Double, val modes: List<Double>, val gm: Double
)

fun statsOf(a: List<Double>): StatsRes {
    val n = a.size
    val s = a.sorted()
    val sum = a.sum()
    val mean = sum / n
    fun q(p: Double): Double {
        val i = (n - 1) * p
        val lo = floor(i).toInt()
        val hi = ceil(i).toInt()
        return s[lo] + (s[hi] - s[lo]) * (i - lo)
    }
    val ss = a.sumOf { (it - mean) * (it - mean) }
    val cnt = LinkedHashMap<Double, Int>()
    for (v in a) cnt[v] = (cnt[v] ?: 0) + 1
    val mxc = cnt.values.maxOrNull() ?: 0
    val modes = if (mxc > 1) cnt.filter { it.value == mxc }.keys.sorted() else emptyList()
    return StatsRes(
        n = n, sum = sum, mean = mean, median = q(0.5), q1 = q(0.25), q3 = q(0.75),
        min = s[0], max = s[n - 1], range = s[n - 1] - s[0],
        varP = ss / n, varS = if (n > 1) ss / (n - 1) else Double.NaN,
        sdP = sqrt(ss / n), sdS = if (n > 1) sqrt(ss / (n - 1)) else Double.NaN,
        sumsq = a.sumOf { it * it }, modes = modes,
        gm = if (a.all { it > 0 }) exp(a.sumOf { ln(it) } / n) else Double.NaN
    )
}

data class RegRes(val a: Double, val b: Double, val r: Double, val r2: Double)

fun regress(x: List<Double>, y: List<Double>): RegRes {
    val n = x.size
    val mx = x.sum() / n
    val my = y.sum() / n
    var sxy = 0.0; var sxx = 0.0; var syy = 0.0
    for (i in 0 until n) {
        sxy += (x[i] - mx) * (y[i] - my)
        sxx += (x[i] - mx) * (x[i] - mx)
        syy += (y[i] - my) * (y[i] - my)
    }
    val b = sxy / sxx
    val a = my - b * mx
    val r = sxy / sqrt(sxx * syy)
    return RegRes(a, b, r, r * r)
}

/* ---------- units ---------- */
class UnitCat(val name: String, val temp: Boolean, val units: LinkedHashMap<String, Double>)

val UNITS: List<UnitCat> = listOf(
    UnitCat("الطول", false, linkedMapOf(
        "مليمتر" to 1e-3, "سنتيمتر" to 1e-2, "متر" to 1.0, "كيلومتر" to 1e3, "بوصة" to 0.0254,
        "قدم" to 0.3048, "ياردة" to 0.9144, "ميل" to 1609.344, "ميل بحري" to 1852.0
    )),
    UnitCat("الكتلة", false, linkedMapOf(
        "ملّيغرام" to 1e-6, "غرام" to 1e-3, "كيلوغرام" to 1.0, "طن" to 1e3,
        "أونصة" to 0.028349523125, "رطل" to 0.45359237
    )),
    UnitCat("المساحة", false, linkedMapOf(
        "مم²" to 1e-6, "سم²" to 1e-4, "م²" to 1.0, "كم²" to 1e6, "هكتار" to 1e4,
        "فدّان" to 4200.833, "قدم²" to 0.09290304, "أكر" to 4046.8564224
    )),
    UnitCat("الحجم", false, linkedMapOf(
        "مليلتر" to 1e-3, "لتر" to 1.0, "م³" to 1e3, "غالون أمريكي" to 3.785411784,
        "كوب أمريكي" to 0.2365882365, "أونصة سائلة" to 0.0295735295625
    )),
    UnitCat("السرعة", false, linkedMapOf(
        "م/ث" to 1.0, "كم/س" to 1.0 / 3.6, "ميل/س" to 0.44704, "عقدة" to 1852.0 / 3600.0
    )),
    UnitCat("الزمن", false, linkedMapOf(
        "ميلي ثانية" to 1e-3, "ثانية" to 1.0, "دقيقة" to 60.0, "ساعة" to 3600.0,
        "يوم" to 86400.0, "أسبوع" to 604800.0, "سنة" to 31557600.0
    )),
    UnitCat("البيانات", false, linkedMapOf(
        "بت" to 0.125, "بايت" to 1.0, "كيلوبايت" to 1024.0, "ميغابايت" to 1048576.0,
        "غيغابايت" to 1073741824.0, "تيرابايت" to 1099511627776.0
    )),
    UnitCat("الطاقة", false, linkedMapOf(
        "جول" to 1.0, "كيلوجول" to 1e3, "سعرة" to 4.184, "كيلوسعرة" to 4184.0,
        "واط·ساعة" to 3600.0, "كيلوواط·ساعة" to 3.6e6
    )),
    UnitCat("الضغط", false, linkedMapOf(
        "باسكال" to 1.0, "كيلوباسكال" to 1e3, "بار" to 1e5, "ضغط جوي" to 101325.0,
        "psi" to 6894.757293168, "ملم زئبق" to 133.322387415
    )),
    UnitCat("الزاوية", false, linkedMapOf(
        "درجة" to 1.0, "راديان" to 180.0 / PI, "غراد" to 0.9
    )),
    UnitCat("الحرارة", true, linkedMapOf(
        "مئوية °C" to 1.0, "فهرنهايت °F" to 1.0, "كلفن K" to 1.0
    ))
)

fun tempTo(v: Double, u: String): Double = when {
    u.contains("°C") -> v
    u.contains("°F") -> (v - 32) * 5 / 9
    else -> v - 273.15
}

fun tempFrom(c: Double, u: String): Double = when {
    u.contains("°C") -> c
    u.contains("°F") -> c * 9 / 5 + 32
    else -> c + 273.15
}

fun convertUnit(cat: UnitCat, v: Double, from: String, to: String): Double {
    if (cat.temp) return tempFrom(tempTo(v, from), to)
    val f = cat.units[from] ?: Double.NaN
    val t = cat.units[to] ?: Double.NaN
    return v * f / t
}

fun convertBase(input: String, radix: Int): LinkedHashMap<Int, String> {
    var t = input.trim().lowercase().replace(Regex("[\\s_]"), "")
    if (t.isEmpty()) throw CalcError("أدخل عدداً")
    var neg = false
    if (t.startsWith("-")) { neg = true; t = t.substring(1) }
    val digits = "0123456789abcdefghijklmnopqrstuvwxyz"
    var n = BigInteger.ZERO
    for (ch in t) {
        val d = digits.indexOf(ch)
        if (d < 0 || d >= radix) throw CalcError("الرمز «$ch» غير صالح في النظام $radix")
        n = n.multiply(BigInteger.valueOf(radix.toLong())).add(BigInteger.valueOf(d.toLong()))
    }
    if (neg) n = n.negate()
    val out = LinkedHashMap<Int, String>()
    for (r in intArrayOf(2, 8, 10, 16, 36)) out[r] = n.toString(r).uppercase()
    return out
}
