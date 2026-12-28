package com.ashraf.calcpro

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun CalculusTab(st: CalcState) {
    val c = LocalPal.current
    val scope = rememberCoroutineScope()
    var cF by remember { mutableStateOf(Store.s("c_f", "x^3 - 2x + 1")) }
    var cA by remember { mutableStateOf(Store.s("c_a", "1")) }
    var cB by remember { mutableStateOf(Store.s("c_b", "3")) }
    var out by remember { mutableStateOf(emptyList<OutLine>()) }
    var err by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun go() {
        if (busy) return
        busy = true
        scope.launch {
            val res = withContext(Dispatchers.Default) {
                try {
                    TimeCap.start(2000)
                    SolveRes(solveCalculus(cF, cA, cB, st), null)
                } catch (te: TimeoutEx) {
                    SolveRes(emptyList(), "العملية طويلة")
                } catch (e: Throwable) {
                    SolveRes(emptyList(), e.message ?: "خطأ")
                } finally {
                    TimeCap.stop()
                }
            }
            busy = false
            out = res.lines; err = res.err
        }
    }

    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        CCard {
            CardTitle("تحليل دالة f(x)")
            Lbl("الدالة f(x)")
            MathField(
                value = cF,
                onChange = { cF = it; Store.set("c_f", it) },
                modifier = Modifier.fillMaxWidth(),
                onDone = { go() }
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    Lbl("a (النقطة / بداية)")
                    MathField(value = cA, onChange = { cA = it; Store.set("c_a", it) }, modifier = Modifier.fillMaxWidth(), quick = false)
                }
                Column(Modifier.weight(1f)) {
                    Lbl("b (نهاية)")
                    MathField(value = cB, onChange = { cB = it; Store.set("c_b", it) }, modifier = Modifier.fillMaxWidth(), quick = false)
                }
            }
            Spacer(Modifier.height(8.dp))
            ActionBtn(if (busy) "…" else "احسب", { go() }, Modifier.fillMaxWidth())
            if (err != null) Text(err!!, color = c.err, fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp))
            OutBlock(out)
            NoteText("يحسب: f(a) والمشتقة الأولى والثانية عند a ومعادلة المماس، والنهاية عند a، والتكامل المحدد من a إلى b، والمجموع Σf(i)، وأكبر وأصغر قيمة في [a,b].")
        }
        Spacer(Modifier.height(16.dp))
    }
}
