package com.ashraf.calcpro

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private class EvalOut(val value: Double, val err: String?, val snap: CalcState?, val assign: String?)

private val MAIN_KEYS: List<Triple<String, String, Int>> = listOf(
    Triple("(", "(", 0), Triple(")", ")", 0), Triple("%", "%", 0), Triple("AC", "#clear", 2), Triple("⌫", "#back", 2),
    Triple("7", "7", 0), Triple("8", "8", 0), Triple("9", "9", 0), Triple("÷", "÷", 1), Triple("√", "√(", 1),
    Triple("4", "4", 0), Triple("5", "5", 0), Triple("6", "6", 0), Triple("×", "×", 1), Triple("^", "^", 1),
    Triple("1", "1", 0), Triple("2", "2", 0), Triple("3", "3", 0), Triple("−", "−", 1), Triple("!", "!", 1),
    Triple("0", "0", 0), Triple(".", ".", 0), Triple("π", "π", 0), Triple("+", "+", 1), Triple("=", "#eq", 3)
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

@Composable
private fun KeyGrid(rows: List<List<Triple<String, String, Int>>>, onClick: (String) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (row in rows) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((lab, act, style) in row) {
                    KeyBtn(lab, { onClick(act) }, Modifier.weight(1f), style = style, fs = if (style == 4) 15 else 21)
                }
                repeat(5 - row.size) { Spacer(Modifier.weight(1f)) }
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
    var frac by remember { mutableStateOf(Store.s("calc_frac", "")) }
    var preview by remember { mutableStateOf("") }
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
                        val v = MathEval.evalChecked(m.groupValues[2], snap)
                        snap.vars[m.groupValues[1]] = v
                        EvalOut(v, null, snap, m.groupValues[1])
                    } else if (s.contains("=")) {
                        EvalOut(Double.NaN, "لحلّ معادلة استخدم تبويب «المعادلات»", null, null)
                    } else {
                        val v = MathEval.evalChecked(s, snap)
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
                frac = ""
                Store.setb("calc_err", true)
                Store.set("calc_result", result)
                Store.set("calc_frac", "")
            } else {
                val snap = res.snap!!
                st.ans = snap.ans
                st.vars.clear()
                st.vars.putAll(snap.vars)
                onStateChanged()
                isErr = false
                result = fmt(res.value)
                val fr = toFrac(res.value)
                frac = if (fr != null) "≈ $fr" else if (res.assign != null) "${res.assign} = ${fmt(res.value)}" else ""
                Store.setb("calc_err", false)
                Store.set("calc_result", result)
                Store.set("calc_frac", frac)
                justEval = true
                val hv = fmt(res.value)
                onHistory((listOf(s to hv) + history).take(60))
            }
        }
    }

    fun press(act: String) {
        when (act) {
            "#clear" -> {
                tfv = TextFieldValue("", TextRange(0))
                Store.set("calc_expr", "")
                result = "0"; isErr = false; frac = ""; preview = ""; justEval = false
                Store.set("calc_result", "0"); Store.setb("calc_err", false); Store.set("calc_frac", "")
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
                    val isOpStart = (act.isNotEmpty() && act[0] in "+-−×÷^%!") || act == "^(-1)" || act == "^2" || act == "^3"
                    val base = if (isOpStart) "ans" else ""
                    setExpr(base)
                    justEval = false
                }
                insert(act)
            }
        }
    }

    LaunchedEffect(tfv.text, angle) {
        preview = ""
        val s = tfv.text.trim()
        if (s.isEmpty() || s.contains("=")) return@LaunchedEffect
        delay(120)
        val res = withContext(Dispatchers.Default) {
            try {
                TimeCap.start(600)
                val v = MathEval.evalStr(s, st.snapshot())
                if (v.isFinite() && !Regex("^[\\d.\\s]+$").matches(s)) "= " + fmt(v) else ""
            } catch (e: Throwable) {
                ""
            } finally {
                TimeCap.stop()
            }
        }
        preview = res
    }

    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        CCard {
            val tfStyle = TextStyle(
                color = c.text, fontSize = 26.sp, fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold, textAlign = TextAlign.Right
            )
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                OutlinedTextField(
                    value = tfv,
                    onValueChange = { nv -> tfv = nv; Store.set("calc_expr", nv.text); justEval = false },
                    modifier = Modifier.fillMaxWidth(),
                    readOnly = !kbOn,
                    textStyle = tfStyle,
                    placeholder = { Text("0", color = c.muted, fontSize = 26.sp, fontFamily = FontFamily.Monospace) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { doEval() }),
                    shape = RoundedCornerShape(0.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Transparent, unfocusedBorderColor = Color.Transparent,
                        focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                        cursorColor = c.acc
                    )
                )
            }
            if (preview.isNotEmpty()) {
                Text(preview, color = c.muted, fontSize = 16.sp, fontFamily = FontFamily.Monospace, textAlign = TextAlign.Right, modifier = Modifier.fillMaxWidth())
            }
            Text(
                if (busy) "…" else result,
                color = if (isErr) c.err else c.text,
                fontSize = if (isErr) 15.sp else 40.sp,
                fontWeight = if (isErr) FontWeight.SemiBold else FontWeight.ExtraBold,
                textAlign = TextAlign.Right,
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp)
            )
            if (frac.isNotEmpty()) {
                Text(frac, color = c.ok, fontSize = 15.sp, textAlign = TextAlign.Right, modifier = Modifier.fillMaxWidth())
            }
            if (!isErr && result.isNotEmpty() && result != "0") {
                Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CChip("📋 نسخ الناتج", onClick = { copyText(ctx, result) }, fs = 12)
                    CChip("📤 مشاركة", onClick = { shareText(ctx, "${tfv.text.trim()} = $result") }, fs = 12)
                }
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(bottom = 10.dp).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CChip("fx دوال", onClick = { fxOpen = !fxOpen }, fs = 13)
            CChip(if (kbOn) "⌨ لوحة التطبيق" else "⌨ لوحة النظام", onClick = { kbOn = !kbOn }, fs = 13)
            CChip(if (mem != 0.0) "MR•" else "MR", onClick = { press(fmt(mem)) }, fs = 13)
            CChip("MC", onClick = { mem = 0.0; Store.setd("mem", 0.0) }, fs = 13)
            CChip("M+", onClick = { mem += st.ans; Store.setd("mem", mem) }, fs = 13)
            CChip("M−", onClick = { mem -= st.ans; Store.setd("mem", mem) }, fs = 13)
            CChip("📜 السجل", onClick = onOpenHistory, fs = 13, active = history.isNotEmpty(), bg = c.key2, fg = c.acc)
        }

        if (fxOpen) {
            Box(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                KeyGrid(FN_KEYS.map { Triple(it.first, it.second, 4) }.chunked(5)) { act -> press(act) }
            }
        }

        Box(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
            KeyGrid(MAIN_KEYS.chunked(5)) { act -> press(act) }
        }

        NoteText("نصائح: يمكنك كتابة 2x و3(4+1) بدون علامة ضرب، وتعريف متغير مثل a=5 ثم استخدامه. ans هو آخر نتيجة.")
        Spacer(Modifier.height(16.dp))
    }
}

