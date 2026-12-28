package com.ashraf.calcpro

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow

fun graphFn(src: String, st: CalcState): (Double) -> Double {
    val snap = st.snapshot()
    snap.angle = AngleMode.RAD
    val comp = MathEval.compile(src, snap)
    val env = HashMap<String, Double>()
    return { x ->
        env["x"] = x
        comp.fn(env)
    }
}

fun tryGraphFn(src: String, st: CalcState): ((Double) -> Double)? =
    try {
        if (src.trim().isEmpty()) null else graphFn(src, st)
    } catch (e: Throwable) {
        null
    }

private fun niceStep(raw: Double): Double {
    val p = 10.0.pow(floor(log10(raw)))
    for (m in doubleArrayOf(1.0, 2.0, 5.0, 10.0)) if (m * p >= raw) return m * p
    return 10 * p
}

private fun round8(v: Double): Double = kotlin.math.round(v * 1e8) / 1e8

private class MarksRes(val marks: List<Pair<Double, Double>>?, val err: String?)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GraphTab(st: CalcState) {
    val c = LocalPal.current
    val scope = rememberCoroutineScope()
    val defFns = (0..3).map { Store.s("g_fn$it", if (it == 0) "sin(x)" else if (it == 1) "x^2/4" else "") }
    var fns by remember { mutableStateOf(defFns) }
    var checks by remember { mutableStateOf((0..3).map { Store.b("g_chk$it", it < 2) }) }
    var deriv by remember { mutableStateOf(Store.b("g_deriv", false)) }
    var trace by remember { mutableStateOf(false) }
    var sel by remember { mutableStateOf(Store.i("g_sel", 0)) }
    var cx by remember { mutableStateOf(Store.dbl("g_cx", 0.0)) }
    var cy by remember { mutableStateOf(Store.dbl("g_cy", 0.0)) }
    var sc by remember { mutableStateOf(Store.dbl("g_s", 50.0)) }
    var tx by remember { mutableStateOf(0.0) }
    var marks by remember { mutableStateOf(listOf<Pair<Double, Double>>()) }
    var info by remember { mutableStateOf("اسحب للتحريك • اقرص للتكبير") }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var busy by remember { mutableStateOf(false) }
    val colors = listOf(Color(0xFF6c7bff), Color(0xFFFF6B7A), Color(0xFF3DDC97), Color(0xFFFFB84D))

    LaunchedEffect(cx, cy, sc) {
        delay(400)
        Store.setd("g_cx", cx); Store.setd("g_cy", cy); Store.setd("g_s", sc)
    }

    fun saveFns() {
        fns.forEachIndexed { i, v -> Store.set("g_fn$i", v) }
        checks.forEachIndexed { i, v -> Store.setb("g_chk$i", v) }
    }

    val activeFns: List<Pair<Int, (Double) -> Double>> = (0..3)
        .filter { checks[it] && fns[it].trim().isNotEmpty() }
        .mapNotNull { i -> tryGraphFn(fns[i], st)?.let { i to it } }
    val selFn: ((Double) -> Double)? = if (fns[sel].trim().isNotEmpty()) tryGraphFn(fns[sel], st) else null

    LaunchedEffect(trace, tx, sel, fns, sc, cx, checks) {
        if (!trace) return@LaunchedEffect
        val f = selFn ?: return@LaunchedEffect
        val y = safe(f, tx)
        info = if (y.isFinite()) "x = ${fmt(tx, 8)}   y = ${fmt(y, 8)}   f′ = ${fmt(derivative(f, tx), 6)}"
        else "x = ${fmt(tx, 8)}   y غير معرّف"
    }

    fun runMarks(kind: String) {
        val snap = st.snapshot()
        val activeIdx = (0..3).filter { checks[it] && fns[it].trim().isNotEmpty() }
        val W = if (canvasSize.width > 0) canvasSize.width.toDouble() else 1080.0
        if (kind != "clear" && (kind == "roots" || kind == "ext") && fns[sel].trim().isEmpty()) {
            info = "اختر دالة مكتوبة"
            return
        }
        if (kind == "inter" && activeIdx.size < 2) {
            info = "فعّل دالتين على الأقل"
            return
        }
        if (busy) return
        busy = true
        scope.launch {
            val res = withContext(Dispatchers.Default) {
                try {
                    TimeCap.start(2000)
                    val a = cx - W / 2 / sc
                    val b = cx + W / 2 / sc
                    when (kind) {
                        "roots" -> {
                            val f = graphFn(fns[sel], snap)
                            MarksRes(scanRoots(f, a, b, 6000).map { it to 0.0 }, null)
                        }
                        "ext" -> {
                            val f = graphFn(fns[sel], snap)
                            MarksRes(scanRoots({ x -> derivative(f, x) }, a, b, 6000, 1e-4).map { it to f(it) }, null)
                        }
                        "inter" -> {
                            val fs = activeIdx.map { graphFn(fns[it], snap) }
                            val out = ArrayList<Pair<Double, Double>>()
                            for (i in fs.indices) for (j in i + 1 until fs.size) {
                                scanRoots({ x -> fs[i](x) - fs[j](x) }, a, b, 6000).forEach { x -> out.add(x to fs[i](x)) }
                            }
                            MarksRes(out, null)
                        }
                        else -> MarksRes(emptyList(), null)
                    }
                } catch (te: TimeoutEx) {
                    MarksRes(null, "العملية طويلة")
                } catch (e: Throwable) {
                    MarksRes(null, e.message ?: "خطأ")
                } finally {
                    TimeCap.stop()
                }
            }
            busy = false
            if (res.err != null) {
                info = res.err
            } else {
                val mk = res.marks ?: emptyList()
                marks = mk
                val title = when (kind) {
                    "roots" -> "الجذور (تقاطع مع محور x):"
                    "ext" -> "النقاط الحرجة (قمم وقيعان):"
                    else -> "نقاط التقاطع:"
                }
                info = if (mk.isEmpty()) "$title\nلا توجد نقاط ضمن النافذة الحالية"
                else title + "\n" + mk.joinToString("\n") { "(${fmt(it.first, 8)} ، ${fmt(it.second, 8)})" }
            }
        }
    }

    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        CCard {
            for (i in 0..3) {
                Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = checks[i],
                        onCheckedChange = { v ->
                            checks = checks.toMutableList().also { it[i] = v }
                            marks = emptyList(); saveFns()
                        },
                        colors = CheckboxDefaults.colors(checkedColor = c.acc, uncheckedColor = c.muted)
                    )
                    Box(Modifier.size(12.dp).clip(CircleShape).background(colors[i]))
                    Spacer(Modifier.size(8.dp))
                    MathField(
                        value = fns[i],
                        onChange = { v ->
                            fns = fns.toMutableList().also { it[i] = v }
                            Store.set("g_fn$i", v)
                            marks = emptyList()
                        },
                        modifier = Modifier.weight(1f),
                        placeholder = "f${i + 1}(x) = ...",
                        fontSize = 15,
                        quick = false
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Canvas(
                Modifier.fillMaxWidth().height(340.dp).clip(RoundedCornerShape(16.dp))
                    .background(c.card2)
                    .onSizeChanged { canvasSize = it }
                    .pointerInput(trace) {
                        if (trace) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                tx = cx + (down.position.x - size.width / 2f) / sc
                                drag(down.id) { change ->
                                    tx = cx + (change.position.x - size.width / 2f) / sc
                                    change.consume()
                                }
                            }
                        } else {
                            detectTransformGestures { centroid, pan, zoom, _ ->
                                val W = size.width.toDouble()
                                val H = size.height.toDouble()
                                val oldS = sc
                                val newS = (oldS * zoom).coerceIn(1e-5, 1e7)
                                val wx = cx + (centroid.x - W / 2) / oldS
                                val wy = cy - (centroid.y - H / 2) / oldS
                                cx = wx - (centroid.x + pan.x - W / 2) / newS
                                cy = wy + (centroid.y + pan.y - H / 2) / newS
                                sc = newS
                            }
                        }
                    }
            ) {
                val W = size.width
                val H = size.height
                val X = { x: Double -> (W / 2 + (x - cx) * sc).toFloat() }
                val Y = { y: Double -> (H / 2 - (y - cy) * sc).toFloat() }
                val x0 = cx - W / 2 / sc
                val x1 = cx + W / 2 / sc
                val y0 = cy - H / 2 / sc
                val y1 = cy + H / 2 / sc
                val step = niceStep(70.0 / sc)
                drawRect(color = c.card2)

                var gx = ceil(x0 / step) * step
                var guard = 0
                while (gx <= x1 && guard < 400) {
                    drawLine(c.grid, Offset(X(gx), 0f), Offset(X(gx), H), strokeWidth = 1f)
                    gx += step; guard++
                }
                var gy = ceil(y0 / step) * step
                guard = 0
                while (gy <= y1 && guard < 400) {
                    drawLine(c.grid, Offset(0f, Y(gy)), Offset(W, Y(gy)), strokeWidth = 1f)
                    gy += step; guard++
                }
                if (y0 <= 0 && y1 >= 0) drawLine(c.axis, Offset(0f, Y(0.0)), Offset(W, Y(0.0)), strokeWidth = 1.6f)
                if (x0 <= 0 && x1 >= 0) drawLine(c.axis, Offset(X(0.0), 0f), Offset(X(0.0), H), strokeWidth = 1.6f)

                drawIntoCanvas { cv ->
                    val paint = Paint().apply {
                        color = c.muted.toArgb()
                        textSize = 11.sp.toPx()
                        typeface = Typeface.MONOSPACE
                        isAntiAlias = true
                    }
                    val ay = Y(0.0).coerceIn(12f, H - 4f)
                    val ax = X(0.0).coerceIn(4f, W - 30f)
                    paint.textAlign = Paint.Align.CENTER
                    var lx = ceil(x0 / step) * step
                    var g1 = 0
                    while (lx <= x1 && g1 < 200) {
                        if (abs(lx) >= step / 2) {
                            cv.nativeCanvas.drawText(fmt(round8(lx), 8), X(lx), (ay + 13f).coerceAtMost(H - 3f), paint)
                        }
                        lx += step; g1++
                    }
                    paint.textAlign = Paint.Align.LEFT
                    var ly = ceil(y0 / step) * step
                    var g2 = 0
                    while (ly <= y1 && g2 < 200) {
                        if (abs(ly) >= step / 2) {
                            cv.nativeCanvas.drawText(fmt(round8(ly), 8), ax + 3f, Y(ly) - 3f, paint)
                        }
                        ly += step; g2++
                    }
                }

                fun plot(f: (Double) -> Double, color: Color, dash: Boolean) {
                    val path = Path()
                    var pen = false
                    var py = 0f
                    var px = 0f
                    var iter = 0
                    while (px <= W && iter < 2000) {
                        val x = cx + (px - W / 2) / sc
                        val y = safe(f, x)
                        if (!y.isFinite()) {
                            pen = false
                        } else {
                            val sy = Y(y)
                            if (abs(sy) > 1e6f) {
                                pen = false
                            } else {
                                if (pen && abs(sy - py) > H * 1.2f) pen = false
                                if (!pen) {
                                    path.moveTo(px, sy); pen = true
                                } else path.lineTo(px, sy)
                                py = sy
                            }
                        }
                        px += 1.5f; iter++
                    }
                    drawPath(
                        path, color,
                        style = Stroke(
                            width = 2.2.dp.toPx(), cap = StrokeCap.Round,
                            pathEffect = if (dash) PathEffect.dashPathEffect(floatArrayOf(12f, 10f)) else null
                        )
                    )
                }

                for ((i, f) in activeFns) plot(f, colors[i], false)
                if (deriv && activeFns.isNotEmpty()) {
                    val f0 = activeFns[0].second
                    plot({ x -> derivative(f0, x) }, Color.White.copy(alpha = 0.55f), true)
                }

                for (m in marks) {
                    val p = Offset(X(m.first), Y(m.second))
                    drawCircle(Color(0xFFFFD24D), radius = 5.dp.toPx(), center = p)
                    drawCircle(Color.Black, radius = 5.dp.toPx(), center = p, style = Stroke(width = 1.dp.toPx()))
                }

                if (trace) {
                    val f = selFn
                    if (f != null) {
                        val y = safe(f, tx)
                        if (y.isFinite()) {
                            drawLine(
                                c.muted, Offset(X(tx), 0f), Offset(X(tx), H), strokeWidth = 1f,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
                            )
                            drawLine(
                                c.muted, Offset(0f, Y(y)), Offset(W, Y(y)), strokeWidth = 1f,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
                            )
                            drawCircle(colors[sel], radius = 6.dp.toPx(), center = Offset(X(tx), Y(y)))
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                CChip("＋", onClick = { sc = (sc * 1.5).coerceIn(1e-5, 1e7) }, fs = 15)
                CChip("－", onClick = { sc = (sc / 1.5).coerceIn(1e-5, 1e7) }, fs = 15)
                CChip("إعادة ضبط", onClick = { cx = 0.0; cy = 0.0; sc = 50.0; marks = emptyList() }, fs = 13)
                CChip(if (trace) "تتبّع ✓" else "تتبّع", onClick = {
                    trace = !trace
                    if (!trace) info = "اسحب للتحريك • اقرص للتكبير"
                }, active = trace, fs = 13)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = deriv,
                        onCheckedChange = { deriv = it; Store.setb("g_deriv", it) },
                        colors = CheckboxDefaults.colors(checkedColor = c.acc, uncheckedColor = c.muted)
                    )
                    Text("المشتقة", color = c.text, fontSize = 13.sp)
                }
            }
            FlowRow(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (i in 0..3) {
                    CChip("f${i + 1}", onClick = { sel = i; Store.seti("g_sel", i) }, active = sel == i, fs = 13)
                }
                CChip("الجذور", onClick = { runMarks("roots") }, fs = 13)
                CChip("القمم والقيعان", onClick = { runMarks("ext") }, fs = 13)
                CChip("التقاطعات", onClick = { runMarks("inter") }, fs = 13)
                CChip("مسح العلامات", onClick = { marks = emptyList() }, fs = 13)
            }
            Text(info, color = c.text, fontSize = 14.sp, modifier = Modifier.padding(top = 10.dp))
            NoteText("الرسم يستخدم الراديان دائماً للدوال المثلثية (مثل sin(x)).")
        }
        Spacer(Modifier.height(16.dp))
    }
}
