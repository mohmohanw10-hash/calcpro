package com.ashraf.calcpro

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private class EvalOut(val value: Double, val err: String?, val snap: CalcState?, val assign: String?)

// ١٫٢: تبديل المواضع: = مكان √، √ مكان =، + مكان ×، × مكان +
private val MAIN_KEYS: List<Triple<String, String, Int>> = listOf(
    Triple("(", "(", 0), Triple(")", ")", 0), Triple("%", "%", 0), Triple("AC", "#clear", 2), Triple("⌫", "#back", 2),
    Triple("7", "7", 0), Triple("8", "8", 0), Triple("9", "9", 0), Triple("÷", "÷", 1), Triple("×", "×", 1),
    Triple("4", "4", 0), Triple("5", "5", 0), Triple("6", "6", 0), Triple("+", "+", 1), Triple("√", "√(", 1),
    Triple("1", "1", 0), Triple("2", "2", 0), Triple("3", "3", 0), Triple("−", "−", 1), Triple("=", "#eq", 3),
    Triple("0", "0", 0), Triple(".", ".", 0), Triple("π", "π", 0), Triple("^", "^", 1), Triple("!", "!", 1)
)

private val FN_KEYS: List<Pair<String, String>> = listOf(
    "sin" to "sin(", "cos" to "cos(", "tan" to "tan(", "x" to "x", "ans" to "ans",
    "sin⁻¹" to "asin(", "cos⁻¹" to "acos(", "tan⁻¹" to "atan(", "y" to "y", "e" to "e",
    "sinh" to "sinh(", "cosh" to "cosh(", "tanh" to "tanh(", "x²" to "^2", "x³" to "^3",
    "ln" to "ln(", "log" to "log(", "log₂" to "log2(", "eˣ" to "exp(", "10ˣ" to "10^(",
    "|x|" to "abs(", "∛" to "cbrt(", "1/x" to "^(-1)", "nCr" to "ncr(", "nPr" to "npr(",
    "mod" to " mod ", "gcd" to "gcd(", "lcm" to "lcm(", "round" to "round(", "," to ",",
    "°" to "°", "floor" to "floor(", "ceil" to "ceil(", "rand" to "rand()", "n!" to "fact("
)

/** أكبر حجم خط لخانة العملية يخلي كل السطور ظاهرة كاملة جوه المساحة */
private fun fitExprFont(text: String, wDp: Float, hDp: Float): Int {
    val sizes = intArrayOf(28, 26, 24, 22, 20, 18, 16, 15, 14, 13, 12, 11, 10)
    val w = maxOf(20f, wDp)
    val h = maxOf(16f, hDp)
    for (sp in sizes) {
        val cpl = maxOf(1, (w / (sp * 0.62f)).toInt())
        var lines = 0
        for (seg in text.split('\n')) {
            lines += if (seg.isEmpty()) 1 else (seg.length + cpl - 1) / cpl
        }
        if (lines * sp * 1.26f <= h) return sp
    }
    return 10
}

@Composable
private fun KeyGrid(
    rows: List<List<Triple<String, String, Int>>>,
    modifier: Modifier = Modifier,
    stretch: Boolean = true,
    keyHeight: Dp = 44.dp,
    onClick: (String) -> Unit
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for (row in rows) {
            val rowMod = if (stretch) Modifier.fillMaxWidth().weight(1f) else Modifier.fillMaxWidth().height(keyHeight)
            Row(rowMod, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for ((lab, act, style) in row) {
                    KeyBtn(
                        lab, { onClick(act) },
                        Modifier.weight(1f).fillMaxHeight(),
                        style = style,
                        fs = if (style == 4) 14 else if (style == 3) 23 else 20
                    )
                }
                repeat(5 - row.size) { Spacer(Modifier.weight(1f).fillMaxHeight()) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CalcTab(
    st: CalcState,
    angle: AngleMode,
    onStateChanged: () -> Unit,
    history: List<Pair<String, String>>,
    onHistory: (List<Pair<String, String>>) -> Unit,
    onOpenHistory: () -> Unit
) {
    val c = LocalPal.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val initExpr = Store.s("calc_expr", "")
    var tfv by remember { mutableStateOf(TextFieldValue(initExpr, TextRange(initExpr.length))) }
    var result by remember { mutableStateOf(Store.s("calc_result", "0")) }
    var isErr by remember { mutableStateOf(Store.b("calc_err", false)) }
    var resVal by remember { mutableStateOf(Store.s("calc_resval", "").toDoubleOrNull()) }
    var assignText by remember { mutableStateOf(Store.s("calc_assign", "")) }
    var resCycle by remember {
        mutableStateOf(if (Store.s("calc_resval", "").toDoubleOrNull()?.let { fracParts(it) } != null) 1 else 0)
    }
    var preview by remember { mutableStateOf("= 0") }
    var stepsText by remember { mutableStateOf("") }
    var fxOpen by remember { mutableStateOf(false) }
    var kbOn by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var mem by remember { mutableStateOf(Store.dbl("mem", 0.0)) }
    var justEval by remember { mutableStateOf(false) }

    fun setExpr(t: String, sel: Int = t.length) {
        tfv = TextFieldValue(t, TextRange(sel.coerceIn(0, t.length)))
        Store.set("calc_expr", t)
    }

    fun insert(t: String) {
        val s = tfv.selection.start.coerceIn(0, tfv.text.length)
        val e = tfv.selection.end.coerceIn(0, tfv.text.length)
        val nt = tfv.text.substring(0, s) + t + tfv.text.substring(e)
        setExpr(nt, s + t.length)
    }

    fun doEval() {
        val s = tfv.text.trim()
        if (s.isEmpty() || busy) return
        busy = true
        scope.launch {
            val res = withContext(Dispatchers.Default) {
                try {
                    TimeCap.start(2000)
                    val snap = st.snapshot()
                    val m = Regex("^([A-Za-z])\\s*=\\s*(.+)$").find(s)
                    if (m != null) {
                        val v = MathEval.evalChecked(prepareExpr(m.groupValues[2]), snap)
                        snap.vars[m.groupValues[1]] = v
                        EvalOut(v, null, snap, m.groupValues[1])
                    } else if (s.contains("=")) {
                        EvalOut(Double.NaN, "لحلّ معادلة استخدم تبويب «المعادلات»", null, null)
                    } else {
                        val v = MathEval.evalChecked(prepareExpr(s), snap)
                        snap.ans = v
                        EvalOut(v, null, snap, null)
                    }
                } catch (te: TimeoutEx) {
                    EvalOut(Double.NaN, "العملية طويلة", null, null)
                } catch (e: CalcError) {
                    EvalOut(Double.NaN, e.message ?: "خطأ", null, null)
                } catch (e: Throwable) {
                    EvalOut(Double.NaN, e.message ?: "خطأ", null, null)
                } finally {
                    TimeCap.stop()
                }
            }
            busy = false
            if (res.err != null) {
                isErr = true
                result = res.err
                resVal = null
                assignText = ""
                resCycle = 0
                Store.setb("calc_err", true)
                Store.set("calc_result", result)
                Store.set("calc_resval", "")
                Store.set("calc_assign", "")
            } else {
                val snap = res.snap!!
                st.ans = snap.ans
                st.vars.clear()
                st.vars.putAll(snap.vars)
                onStateChanged()
                isErr = false
                val rv = res.value
                resVal = rv
                assignText = res.assign ?: ""
                result = fmt(rv)
                Store.setb("calc_err", false)
                Store.set("calc_result", result)
                Store.set("calc_resval", rv.toString())
                Store.set("calc_assign", assignText)
                resCycle = when {
                    fracParts(rv) == null -> 0
                    s.contains("/") -> 0
                    else -> 1
                }
                justEval = true
                val hv = fmt(rv)
                onHistory((listOf(s to hv) + history).take(60))
            }
        }
    }

    fun press(act: String) {
        when (act) {
            "#clear" -> {
                tfv = TextFieldValue("", TextRange(0))
                Store.set("calc_expr", "")
                result = "0"; isErr = false; assignText = ""; resVal = null; resCycle = 0
                preview = "= 0"; stepsText = ""; justEval = false
                Store.set("calc_result", "0"); Store.setb("calc_err", false)
                Store.set("calc_resval", ""); Store.set("calc_assign", "")
            }
            "#back" -> {
                justEval = false
                val s = tfv.selection.start.coerceIn(0, tfv.text.length)
                val e = tfv.selection.end.coerceIn(0, tfv.text.length)
                if (s != e) {
                    setExpr(tfv.text.removeRange(s, e), s)
                } else if (s > 0) {
                    setExpr(tfv.text.removeRange(s - 1, s), s - 1)
                }
            }
            "#eq" -> doEval()
            else -> {
                if (justEval) {
                    val isOpStart = (act.isNotEmpty() && act[0] in "+-−×÷^%!/") || act == "^(-1)" || act == "^2" || act == "^3"
                    val base = if (isOpStart) "ans" else ""
                    setExpr(base)
                    justEval = false
                }
                insert(act)
            }
        }
    }

    LaunchedEffect(tfv.text, angle) {
        val s = tfv.text.trim()
        if (s.isEmpty() || s.contains("=")) {
            preview = "= 0"
            stepsText = ""
            return@LaunchedEffect
        }
        delay(120)
        val out = withContext(Dispatchers.Default) {
            try {
                TimeCap.start(800)
                val snap = st.snapshot()
                val v = MathEval.evalStr(prepareExpr(s), snap)
                val plain = Regex("^[\\d.\\s]+$").matches(s)
                val pv = if (v.isFinite() && !plain) "= " + fmt(v) else ""
                val stt = if (v.isFinite() && !plain) {
                    (FracSteps.compute(s, snap, v) ?: Steps.compute(s, snap, v)).orEmpty().joinToString(" = ")
                } else ""
                Pair(pv, stt)
            } catch (e: Throwable) {
                Pair("", "")
            } finally {
                TimeCap.stop()
            }
        }
        preview = out.first
        stepsText = out.second
    }

    val previewShown = when {
        tfv.text.isBlank() -> "= 0"
        preview.isNotEmpty() -> preview
        else -> "= …"
    }

    val fracP = if (!isErr) resVal?.let { fracParts(it) } else null
    val fracText = fracP?.let { "${it.first}/${it.second}" }
    val mixedText = if (!isErr) resVal?.let { mixedStr(it) } else null
    val cycleFormats = ArrayList<String>()
    if (!isErr) {
        if (fracText != null) cycleFormats.add(fracText)
        cycleFormats.add(result)
        if (fracText != null && mixedText != null) cycleFormats.add(mixedText)
    }
    val curIdx = if (cycleFormats.isEmpty()) 0 else resCycle.coerceIn(0, cycleFormats.size - 1) % cycleFormats.size
    val mainResult = if (isErr || cycleFormats.isEmpty()) result else cycleFormats[curIdx]
    val fracLine = when {
        isErr -> ""
        assignText.isNotEmpty() -> "$assignText = $result"
        cycleFormats.size <= 1 -> ""
        else -> "= " + cycleFormats.filterIndexed { i, _ -> i != curIdx }.joinToString(" = ")
    }

    Column(Modifier.fillMaxSize()) {
        // منطقة العرض: كبيرة شوية واللوحة أصغر
        Column(
            Modifier.fillMaxWidth().weight(1.05f).clip(RoundedCornerShape(20.dp))
                .background(c.card).padding(10.dp)
        ) {
            // خانة العملية: كل السطور تظهر كاملة (حجم الخط بيتصغّر تلقائيًا)
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                val empty = tfv.text.isEmpty()
                val dispText = if (empty) "0" else tfv.text
                val fsp = fitExprFont(dispText, maxWidth.value - 8f, maxHeight.value - 2f)
                val stl = TextStyle(
                    color = if (empty) c.muted else c.text,
                    fontSize = fsp.sp, lineHeight = (fsp * 1.24f).sp,
                    fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Right
                )
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    if (kbOn) {
                        BasicTextField(
                            value = tfv,
                            onValueChange = { nv -> tfv = nv; Store.set("calc_expr", nv.text); justEval = false },
                            modifier = Modifier.fillMaxSize(),
                            textStyle = stl,
                            singleLine = false,
                            maxLines = 30,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { doEval() }),
                            cursorBrush = SolidColor(c.acc)
                        )
                    } else {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopEnd) {
                            Text(
                                dispText,
                                color = if (empty) c.muted else c.text,
                                fontSize = fsp.sp, lineHeight = (fsp * 1.24f).sp,
                                fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Right, maxLines = 30,
                                modifier = Modifier.fillMaxWidth().wrapContentHeight()
                            )
                        }
                    }
                }
            }
            // سطر خطوات الحل (ارتفاع ثابت)
            Box(Modifier.fillMaxWidth().height(40.dp), contentAlignment = Alignment.CenterEnd) {
                if (stepsText.isNotEmpty()) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            stepsText, color = c.muted, fontSize = 11.sp, lineHeight = 13.sp,
                            fontFamily = FontFamily.Monospace,
                            textAlign = TextAlign.Right, maxLines = 3, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
            // سطر المعاينة اللحظية (ارتفاع ثابت، ظاهر دايماً)
            Box(Modifier.fillMaxWidth().height(18.dp), contentAlignment = Alignment.CenterEnd) {
                Text(
                    previewShown, color = c.muted, fontSize = 14.sp, fontFamily = FontFamily.Monospace,
                    textAlign = TextAlign.Right, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            // النتيجة (ارتفاع ثابت) — اضغط عليها لتبديل الشكل: كسر ← عشري ← كسر مختلط
            val rfs = when {
                isErr -> 15.sp
                mainResult.length <= 10 -> 38.sp
                mainResult.length <= 16 -> 27.sp
                else -> 20.sp
            }
            Row(Modifier.fillMaxWidth().height(46.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (busy) "…" else mainResult,
                    color = if (isErr) c.err else c.text,
                    fontSize = rfs,
                    fontWeight = if (isErr) FontWeight.SemiBold else FontWeight.ExtraBold,
                    textAlign = TextAlign.Right,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).clickable {
                        if (cycleFormats.size > 1) resCycle = (curIdx + 1) % cycleFormats.size
                    }
                )
                if (!isErr && cycleFormats.size > 1) {
                    Spacer(Modifier.width(4.dp))
                    CChip("⇄", onClick = { resCycle = (curIdx + 1) % cycleFormats.size }, fs = 13)
                }
                if (!isErr && result.isNotEmpty() && result != "0") {
                    Spacer(Modifier.width(4.dp))
                    CChip("📋", onClick = { copyText(ctx, mainResult) }, fs = 13)
                    Spacer(Modifier.width(4.dp))
                    CChip("📤", onClick = { shareText(ctx, "${tfv.text.trim()} = $mainResult") }, fs = 13)
                }
            }
            // الكسر / الأشكال التانية (ارتفاع ثابت)
            Box(Modifier.fillMaxWidth().height(20.dp), contentAlignment = Alignment.CenterEnd) {
                if (fracLine.isNotEmpty()) {
                    Text(
                        fracLine, color = c.ok, fontSize = 12.sp, textAlign = TextAlign.Right,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        Spacer(Modifier.height(5.dp))

        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CChip("كسر a/b", onClick = { press("/") }, fs = 13, bg = c.key2, fg = c.acc)
            CChip("fx دوال", onClick = { fxOpen = !fxOpen }, fs = 13)
            CChip(if (kbOn) "⌨ لوحة التطبيق" else "⌨ لوحة النظام", onClick = { kbOn = !kbOn }, fs = 13)
            CChip(if (mem != 0.0) "MR•" else "MR", onClick = { press(fmt(mem)) }, fs = 13)
            CChip("MC", onClick = { mem = 0.0; Store.setd("mem", 0.0) }, fs = 13)
            CChip("M+", onClick = { mem += st.ans; Store.setd("mem", mem) }, fs = 13)
            CChip("M−", onClick = { mem -= st.ans; Store.setd("mem", mem) }, fs = 13)
            CChip("📜 السجل", onClick = onOpenHistory, fs = 13, active = history.isNotEmpty(), bg = c.key2, fg = c.acc)
        }

        if (fxOpen) {
            Box(Modifier.fillMaxWidth().height(136.dp).padding(bottom = 4.dp).verticalScroll(rememberScrollState())) {
                KeyGrid(
                    FN_KEYS.map { Triple(it.first, it.second, 4) }.chunked(5),
                    stretch = false, keyHeight = 40.dp
                ) { act -> press(act) }
            }
        }

        KeyGrid(MAIN_KEYS.chunked(5), Modifier.fillMaxWidth().weight(0.92f), stretch = true) { act -> press(act) }
    }
}
