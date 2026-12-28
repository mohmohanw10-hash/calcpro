package com.ashraf.calcpro

import kotlin.math.*

enum class OutKind { NORMAL, OK, NOTE, ERR }
data class OutLine(val text: String, val kind: OutKind = OutKind.NORMAL)

private fun supStr(c: List<Double>, vn: String): String {
    val t = ArrayList<String>()
    for (k in c.indices.reversed()) {
        val v = c[k]
        if (abs(v) < 1e-12) continue
        val a = abs(v)
        val cs = if (a == 1.0 && k > 0) "" else fmt(a, 8)
        val body = if (k == 0) fmt(a, 8) else cs + vn + (if (k > 1) sup(k) else "")
        val prefix = if (t.isNotEmpty()) (if (v < 0) " − " else " + ") else (if (v < 0) "−" else "")
        t.add(prefix + body)
    }
    return if (t.isEmpty()) "0" else t.joinToString("")
}

private fun rootLine(label: String, re: Double, im: Double, m: Int): OutLine {
    val fr = if (im == 0.0) toFrac(re) else null
    val valTxt = if (im == 0.0) fmt(re) + (if (fr != null) "  (= $fr)" else "")
    else "${fmt(re, 8)} ± ${fmt(im, 8)}i"
    var s = "$label = $valTxt"
    if (m > 1) s += "  (جذر مكرر ×$m)"
    return OutLine(s, OutKind.OK)
}

fun solveEquation(sIn: String, st0: CalcState): List<OutLine> {
    val st = st0.snapshot()
    val s = sIn.trim()
    if (s.isEmpty()) return emptyList()
    val out = ArrayList<OutLine>()
    val parts = s.split("=")
    if (parts.size > 2) throw CalcError("يجب أن تحتوي المعادلة على علامة = واحدة")
    if (parts.size == 2 && parts[1].trim().isEmpty()) throw CalcError("الطرف الأيمن فارغ")
    val L = MathEval.compile(parts[0], st)
    val R = if (parts.size == 2) MathEval.compile(parts[1], st) else Compiled({ 0.0 }, emptyList())
    val names = (L.vars + R.vars).distinct()
    val unk = names.filter { !st.vars.containsKey(it) }.toMutableList()
    if (unk.isEmpty() && names.contains("x")) unk.add("x")
    if (unk.isEmpty()) {
        val d = L.fn(emptyMap()) - R.fn(emptyMap())
        return listOf(
            if (abs(d) < 1e-9) OutLine("المساواة صحيحة ✔", OutKind.OK)
            else OutLine("المساواة غير صحيحة ✘")
        )
    }
    if (unk.size > 1) throw CalcError("في المعادلة أكثر من مجهول (${unk.joinToString("، ")}). استخدم قسم «نظام معادلات» وأدخل معادلة لكل مجهول.")
    val vn = unk[0]
    fun f(x: Double): Double {
        val env = mapOf(vn to x)
        return L.fn(env) - R.fn(env)
    }
    val c = detectPoly(::f)
    if (c != null) {
        val deg = c.size - 1
        out.add(OutLine("كثير حدود من الدرجة $deg:", OutKind.NOTE))
        out.add(OutLine("${supStr(c, vn)} = 0"))
        if (deg == 0) {
            out.add(OutLine(if (abs(c[0]) < 1e-9) "المعادلة متطابقة: كل عدد حقيقي حلّ" else "لا يوجد حلّ"))
            return out
        }
        if (deg == 1) {
            out.add(rootLine(vn, -c[0] / c[1], 0.0, 1))
            return out
        }
        if (deg == 2) {
            val C = c[0]; val B = c[1]; val A = c[2]
            val D = B * B - 4 * A * C
            out.add(OutLine("المميّز Δ = b² − 4ac = ${fmt(D)}", OutKind.NOTE))
            if (D > 0) {
                val q = sqrt(D)
                val ra = (-B - q) / (2 * A)
                val rb = (-B + q) / (2 * A)
                out.add(rootLine(vn + sub(1), min(ra, rb), 0.0, 1))
                out.add(rootLine(vn + sub(2), max(ra, rb), 0.0, 1))
            } else if (D == 0.0) {
                out.add(rootLine(vn, -B / (2 * A), 0.0, 2))
            } else {
                out.add(rootLine(vn + sub(1) + "," + sub(2), -B / (2 * A), sqrt(-D) / (2 * abs(A)), 1))
            }
            return out
        }
        val roots = groupRoots(polyRoots(c), c)
        var i = 1
        for (r in roots) {
            if (r.im == 0.0) {
                out.add(rootLine(vn + sub(i++), r.re, 0.0, r.m))
            } else {
                out.add(rootLine(vn + sub(i) + "," + sub(i + 1), r.re, r.im, r.m))
                i += 2
            }
        }
        return out
    }
    val roots = allRealRoots(::f)
    if (roots.isEmpty()) {
        out.add(OutLine("لم أجد جذوراً حقيقية في المدى [−1000 , 1000]."))
        return out
    }
    roots.take(40).forEachIndexed { i, r -> out.add(rootLine(vn + sub(i + 1), r, 0.0, 1)) }
    if (roots.size > 40) out.add(OutLine("… وجذور أخرى (${roots.size} إجمالاً)", OutKind.NOTE))
    out.add(OutLine("بحث عددي في المدى [−1000 , 1000]؛ الدوال الدورية لها جذور لا نهائية.", OutKind.NOTE))
    return out
}

fun solveSystem(txt: String, st0: CalcState): List<OutLine> {
    val st = st0.snapshot()
    val lines = txt.split(Regex("[\\n;]")).map { it.trim() }.filter { it.isNotEmpty() }
    if (lines.isEmpty()) throw CalcError("اكتب معادلة في كل سطر")
    val Fs = ArrayList<(Map<String, Double>) -> Double>()
    val names = LinkedHashSet<String>()
    for (l in lines) {
        val p = l.split("=")
        if (p.size != 2 || p[1].trim().isEmpty()) throw CalcError("كل سطر يجب أن يحتوي علامة = واحدة: $l")
        val A = MathEval.compile(p[0], st)
        val B = MathEval.compile(p[1], st)
        for (n in A.vars + B.vars) if (!st.vars.containsKey(n)) names.add(n)
        Fs.add { env -> A.fn(env) - B.fn(env) }
    }
    val vars = names.sorted()
    val n = vars.size
    val m = Fs.size
    if (n == 0) throw CalcError("لا توجد مجاهيل في النظام")
    if (m < n) throw CalcError("عدد المعادلات ($m) أقل من عدد المجاهيل ($n: ${vars.joinToString("، ")})")

    fun ev(F: (Map<String, Double>) -> Double, v: List<Double>): Double {
        val env = HashMap<String, Double>()
        for (i in vars.indices) env[vars[i]] = v[i]
        return F(env)
    }

    val zero = List(n) { 0.0 }
    val rows = ArrayList<List<Double>>()
    val rhs = ArrayList<Double>()
    var linear = true
    for (F in Fs) {
        TimeCap.check()
        val c0 = ev(F, zero)
        val co = (0 until n).map { j ->
            val e = zero.toMutableList(); e[j] = 1.0
            ev(F, e) - c0
        }
        val t = (0 until n).map { j -> 0.73 + 0.41 * j }
        val pred = c0 + co.indices.sumOf { j -> co[j] * t[j] }
        val act = ev(F, t)
        if (!act.isFinite() || abs(pred - act) > 1e-8 * (1 + abs(act))) linear = false
        rows.add(co); rhs.add(-c0)
    }

    fun showSol(x: List<Double>, label: String): OutLine {
        val body = vars.mapIndexed { i, nm ->
            val fr = toFrac(x[i])
            "$nm = ${fmt(x[i])}" + (if (fr != null) " ($fr)" else "")
        }.joinToString("  ،  ")
        return OutLine(label + body, OutKind.OK)
    }

    if (linear) {
        val out = ArrayList<OutLine>()
        when (val r = solveSys(rows, rhs)) {
            is SysSol.None -> out.add(OutLine("النظام غير متسق: لا يوجد حلّ."))
            is SysSol.Inf -> out.add(OutLine("النظام له عدد لا نهائي من الحلول (رتبة المصفوفة ${r.rank} من $n)."))
            is SysSol.One -> {
                out.add(OutLine("نظام خطي (${m}×${n})", OutKind.NOTE))
                out.add(showSol(r.x, ""))
            }
        }
        return out
    }
    if (m != n) throw CalcError("الأنظمة غير الخطية تتطلب عدد معادلات يساوي عدد المجاهيل")

    var seed = 12345L
    fun rnd(): Double {
        seed = (seed * 1664525L + 1013904223L) % 4294967296L
        return seed.toDouble() / 4294967296.0
    }
    val sols = ArrayList<List<Double>>()
    fun Fv(v: List<Double>): List<Double> = Fs.map { ev(it, v) }
    fun norm(a: List<Double>): Double = sqrt(a.sumOf { it * it })
    var stIdx = 0
    while (stIdx < 120 && sols.size < 12) {
        TimeCap.check()
        stIdx++
        var v = List(n) { (rnd() * 2 - 1) * (if (stIdx < 60) 10.0 else 100.0) }
        var ok = false
        for (it in 0 until 80) {
            TimeCap.check()
            val F0 = Fv(v)
            if (F0.any { !it.isFinite() }) break
            val n0 = norm(F0)
            if (n0 < 1e-11) { ok = true; break }
            val J = F0.map { List(n) { 0.0 } }.toMutableList()
            for (j in 0 until n) {
                val h = 1e-7 * max(1.0, abs(v[j]))
                val w = v.toMutableList(); w[j] += h
                val F1 = Fv(w)
                for (i in 0 until n) J[i] = J[i].toMutableList().also { it[j] = (F1[i] - F0[i]) / h }
            }
            val d = gaussSolve(J, F0.map { -it }) ?: break
            var t = 1.0
            var nv = v
            for (k in 0 until 20) {
                nv = v.indices.map { i -> v[i] + t * d[i] }
                val nf = norm(Fv(nv))
                if (nf.isFinite() && nf < n0) break
                t /= 2
            }
            v = nv
        }
        if (ok || norm(Fv(v)) < 1e-9) {
            val r = v.map { x -> if (abs(x - floor(x + 0.5)) < 1e-8) floor(x + 0.5) else x }
            if (sols.none { s -> s.indices.all { i -> abs(s[i] - r[i]) < 1e-6 } }) sols.add(r)
        }
    }
    if (sols.isEmpty()) return listOf(OutLine("لم أجد حلولاً حقيقية (قد لا توجد، أو تقع بعيداً عن منطقة البحث)."))
    sols.sortBy { it[0] }
    val out = ArrayList<OutLine>()
    out.add(OutLine("نظام غير خطي — وُجد ${sols.size} حلّ/حلول حقيقية:", OutKind.NOTE))
    sols.forEachIndexed { i, s -> out.add(showSol(s, "#${i + 1}  ")) }
    return out
}

fun solveCalculus(fSrc: String, aSrc: String, bSrc: String, st0: CalcState): List<OutLine> {
    val st = st0.snapshot()
    val f = MathEval.mkFn(fSrc, st)
    val a = MathEval.evalChecked(aSrc.ifBlank { "0" }, st)
    val b = MathEval.evalChecked(bSrc.ifBlank { "1" }, st)
    val out = ArrayList<OutLine>()
    fun row(l: String, v: String) {
        out.add(OutLine(l, OutKind.NOTE))
        out.add(OutLine(v))
    }
    val fa = f(a)
    row("f(${fmt(a, 6)})", if (fa.isFinite()) fmt(fa) else "غير معرّف")
    if (fa.isFinite()) {
        val d1 = derivative(f, a)
        val d2 = derivative2(f, a)
        row("f′(${fmt(a, 6)}) المشتقة الأولى", fmt(d1))
        row("f″(${fmt(a, 6)}) المشتقة الثانية", fmt(d2))
        val cc = fa - d1 * a
        row("معادلة المماس عند x = a", "y = ${fmt(d1, 8)}·x ${if (cc < 0) "−" else "+"} ${fmt(abs(cc), 8)}")
    }
    val hh = 1e-7 * max(1.0, abs(a))
    val lv = safe(f, a - hh)
    val rv = safe(f, a + hh)
    if (lv.isFinite() && rv.isFinite()) {
        if (abs(lv - rv) <= 1e-5 * max(1.0, abs(lv))) {
            row("النهاية عندما x → ${fmt(a, 6)}", fmt(if (abs(lv + rv) < 2e-9) 0.0 else (lv + rv) / 2))
        } else {
            row("النهاية عندما x → ${fmt(a, 6)}", "اليسار: ${fmt(lv)} ، اليمين: ${fmt(rv)} — النهاية غير موجودة")
        }
    } else {
        row("النهاية عندما x → ${fmt(a, 6)}", "تتباعد أو غير معرّفة")
    }
    try {
        row("التكامل المحدد ∫ من ${fmt(a, 6)} إلى ${fmt(b, 6)}", fmt(integrate(f, a, b)))
    } catch (e: CalcError) {
        row("التكامل المحدد", e.message ?: "خطأ")
    }
    if (a.isFinite() && b.isFinite() && a == floor(a) && b == floor(b) && abs(b - a) <= 1e6 && a <= b) {
        var s = 0.0
        var i = a
        var guard = 0
        while (i <= b + 1e-9 && guard < 2000000) {
            if (guard % 1000 == 0) TimeCap.check()
            s += f(i)
            i += 1.0
            guard++
        }
        row("المجموع Σ f(i) من i=${fmt(a, 0)} إلى ${fmt(b, 0)}", fmt(s))
    }
    if (a < b) {
        val N = 4000
        val dx = (b - a) / N
        var mn = Double.POSITIVE_INFINITY
        var mx = Double.NEGATIVE_INFINITY
        var xm = a
        var xM = a
        for (i in 0..N) {
            if (i % 64 == 0) TimeCap.check()
            val x = a + i * dx
            val y = safe(f, x)
            if (y.isFinite()) {
                if (y < mn) { mn = y; xm = x }
                if (y > mx) { mx = y; xM = x }
            }
        }
        if (mn.isFinite()) {
            fun ref(x0: Double, sg: Double): Double {
                var lo = max(a, x0 - dx)
                var hi = min(b, x0 + dx)
                for (k in 0 until 100) {
                    val m1 = lo + (hi - lo) / 3
                    val m2 = hi - (hi - lo) / 3
                    if (sg * safe(f, m1) < sg * safe(f, m2)) hi = m2 else lo = m1
                }
                return (lo + hi) / 2
            }
            val xm2 = ref(xm, 1.0)
            val xM2 = ref(xM, -1.0)
            out.add(OutLine("أصغر قيمة في [a,b]", OutKind.NOTE))
            out.add(OutLine("${fmt(min(f(xm2), mn))} عند x ≈ ${fmt(xm2)}"))
            out.add(OutLine("أكبر قيمة في [a,b]", OutKind.NOTE))
            out.add(OutLine("${fmt(max(f(xM2), mx))} عند x ≈ ${fmt(xM2)}"))
        }
    }
    return out
}

fun parseMat(t: String, st0: CalcState): Mat {
    val st = st0.snapshot()
    val rows = t.trim().split(Regex("\\n+")).map { it.trim() }.filter { it.isNotEmpty() }.map { r ->
        r.split(Regex("[\\s,;،]+")).filter { it.isNotEmpty() }.map { x -> MathEval.evalChecked(x, st) }
    }
    if (rows.isEmpty()) throw CalcError("المصفوفة فارغة")
    if (rows.any { it.size != rows[0].size }) throw CalcError("كل الصفوف يجب أن تكون بنفس الطول")
    return rows
}

fun matLines(M: Mat): List<OutLine> {
    val strs = M.map { r -> r.map { fmt(it, 8) } }
    val cols = M[0].size
    val w = (0 until cols).map { j -> strs.maxOf { it[j].length } }
    return strs.map { row ->
        OutLine("[ " + row.mapIndexed { j, s -> s.padStart(w[j]) }.joinToString("  ") + " ]")
    }
}

fun matrixOp(op: String, aTxt: String, bTxt: String, kTxt: String, st: CalcState): List<OutLine> {
    val A = parseMat(aTxt, st)
    val out = ArrayList<OutLine>()
    fun same(B: Mat) {
        if (A.size != B.size || A[0].size != B[0].size) throw CalcError("الأبعاد يجب أن تتطابق")
    }
    when (op) {
        "add", "sub", "mul", "solve" -> {
            val B = parseMat(bTxt, st)
            when (op) {
                "add" -> { same(B); out.addAll(matLines(A.mapIndexed { i, r -> r.mapIndexed { j, v -> v + B[i][j] } })) }
                "sub" -> { same(B); out.addAll(matLines(A.mapIndexed { i, r -> r.mapIndexed { j, v -> v - B[i][j] } })) }
                "mul" -> out.addAll(matLines(mmul(A, B)))
                else -> {
                    if (A.size != B.size) throw CalcError("عدد صفوف A يجب أن يساوي عدد صفوف B")
                    if (B[0].size != 1) throw CalcError("B يجب أن يكون عموداً واحداً")
                    when (val r = solveSys(A, B.map { it[0] })) {
                        is SysSol.None -> out.add(OutLine("لا يوجد حلّ (نظام غير متسق)."))
                        is SysSol.Inf -> out.add(OutLine("عدد لا نهائي من الحلول (الرتبة ${r.rank})."))
                        is SysSol.One -> out.addAll(matLines(r.x.map { listOf(it) }))
                    }
                }
            }
        }
        "k" -> {
            val k = MathEval.evalChecked(kTxt, st)
            out.addAll(matLines(A.map { r -> r.map { it * k } }))
        }
        "pow" -> {
            val k = MathEval.evalChecked(kTxt, st)
            if (k != floor(k) || abs(k) > 64) throw CalcError("k يجب أن يكون عدداً صحيحاً (حتى 64)")
            if (A.size != A[0].size) throw CalcError("القوى تتطلب مصفوفة مربعة")
            val base = if (k < 0) inv(A) else A
            var res: Mat = A.indices.map { i -> A[0].indices.map { j -> if (i == j) 1.0 else 0.0 } }
            for (i in 0 until abs(k).toInt()) res = mmul(res, base)
            out.addAll(matLines(res))
        }
        "det" -> out.add(OutLine("det(A) = ${fmt(det(A))}", OutKind.OK))
        "inv" -> out.addAll(matLines(inv(A)))
        "T" -> out.addAll(matLines(mT(A)))
        "rank" -> out.add(OutLine("رتبة A = ${rref(A).rank}", OutKind.OK))
        "tr" -> {
            if (A.size != A[0].size) throw CalcError("الأثر يتطلب مصفوفة مربعة")
            var s = 0.0
            for (i in A.indices) s += A[i][i]
            out.add(OutLine("tr(A) = ${fmt(s)}", OutKind.OK))
        }
        "rref" -> out.addAll(matLines(rref(A).M))
        else -> {}
    }
    return out
}

fun parseList(t: String, st0: CalcState): List<Double> {
    val st = st0.snapshot()
    return t.split(Regex("[\\s,;،]+")).filter { it.isNotEmpty() }.map { x -> MathEval.evalChecked(x, st) }
}

fun statsOp(xTxt: String, yTxt: String, st: CalcState): List<OutLine> {
    val X = parseList(xTxt, st)
    if (X.isEmpty()) throw CalcError("أدخل قيماً")
    val s = statsOf(X)
    val rows = listOf(
        "العدد n" to fmt(s.n.toDouble()),
        "المجموع Σx" to fmt(s.sum),
        "المتوسط" to fmt(s.mean),
        "الوسيط" to fmt(s.median),
        "المنوال" to if (s.modes.isNotEmpty()) s.modes.joinToString("، ") { fmt(it) } else "لا يوجد",
        "أصغر قيمة" to fmt(s.min),
        "أكبر قيمة" to fmt(s.max),
        "المدى" to fmt(s.range),
        "الربيع الأول Q1" to fmt(s.q1),
        "الربيع الثالث Q3" to fmt(s.q3),
        "المدى الربيعي IQR" to fmt(s.q3 - s.q1),
        "التباين (مجتمع)" to fmt(s.varP),
        "التباين (عيّنة)" to fmt(s.varS),
        "الانحراف المعياري (مجتمع)" to fmt(s.sdP),
        "الانحراف المعياري (عيّنة)" to fmt(s.sdS),
        "Σx²" to fmt(s.sumsq),
        "المتوسط الهندسي" to fmt(s.gm)
    )
    val out = ArrayList<OutLine>()
    for ((k, v) in rows) out.add(OutLine("$k: $v"))
    if (yTxt.trim().isNotEmpty()) {
        val Y = parseList(yTxt, st)
        if (Y.size != X.size) throw CalcError("عدد قيم Y يجب أن يساوي عدد قيم X")
        if (X.size < 2) throw CalcError("الانحدار يتطلب نقطتين على الأقل")
        val r = regress(X, Y)
        out.add(OutLine("الانحدار الخطي:", OutKind.OK))
        out.add(OutLine("y = ${fmt(r.a, 8)} ${if (r.b < 0) "−" else "+"} ${fmt(abs(r.b), 8)}·x", OutKind.OK))
        out.add(OutLine("معامل الارتباط r = ${fmt(r.r)}", OutKind.OK))
        out.add(OutLine("معامل التحديد R² = ${fmt(r.r2)}", OutKind.OK))
    }
    return out
}
