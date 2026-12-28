package com.ashraf.calcpro

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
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

class SolveRes(val lines: List<OutLine>, val err: String?)

@Composable
fun EqTab(st: CalcState) {
    val c = LocalPal.current
    val scope = rememberCoroutineScope()
    var eqIn by remember { mutableStateOf(Store.s("eq_in", "x^3-6x^2+11x-6=0")) }
    var sysIn by remember { mutableStateOf(Store.s("sys_in", "2x + y - z = 3\nx - y + 2z = 1\n3x + 2y + z = 10")) }
    var eqOut by remember { mutableStateOf(emptyList<OutLine>()) }
    var eqErr by remember { mutableStateOf<String?>(null) }
    var sysOut by remember { mutableStateOf(emptyList<OutLine>()) }
    var sysErr by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun solveEqNow() {
        val s = eqIn.trim()
        if (s.isEmpty()) { eqOut = emptyList(); eqErr = null; return }
        if (busy) return
        busy = true
        scope.launch {
            val res = withContext(Dispatchers.Default) {
                try {
                    TimeCap.start(2000)
                    SolveRes(solveEquation(s, st), null)
                } catch (te: TimeoutEx) {
                    SolveRes(emptyList(), "العملية طويلة")
                } catch (e: Throwable) {
                    SolveRes(emptyList(), e.message ?: "خطأ")
                } finally {
                    TimeCap.stop()
                }
            }
            busy = false
            eqOut = res.lines; eqErr = res.err
        }
    }

    fun solveSysNow() {
        if (busy) return
        busy = true
        scope.launch {
            val res = withContext(Dispatchers.Default) {
                try {
                    TimeCap.start(2000)
                    SolveRes(solveSystem(sysIn, st), null)
                } catch (te: TimeoutEx) {
                    SolveRes(emptyList(), "العملية طويلة")
                } catch (e: Throwable) {
                    SolveRes(emptyList(), e.message ?: "خطأ")
                } finally {
                    TimeCap.stop()
                }
            }
            busy = false
            sysOut = res.lines; sysErr = res.err
        }
    }

    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        CCard {
            CardTitle("معادلة بمجهول واحد")
            MathField(
                value = eqIn,
                onChange = { eqIn = it; Store.set("eq_in", it) },
                modifier = Modifier.fillMaxWidth(),
                onDone = { solveEqNow() }
            )
            Spacer(Modifier.height(8.dp))
            ActionBtn(if (busy) "…" else "حلّ المعادلة", { solveEqNow() }, Modifier.fillMaxWidth())
            if (eqErr != null) Text(eqErr!!, color = c.err, fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp))
            OutBlock(eqOut)
            NoteText("تدعم كثيرات الحدود (حتى الدرجة 8 بالجذور المركبة) والمعادلات المثلثية واللوغاريتمية والأسية وغيرها عددياً.")
        }
        CCard {
            CardTitle("نظام معادلات (معادلة في كل سطر)")
            MathField(
                value = sysIn,
                onChange = { sysIn = it; Store.set("sys_in", it) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = false,
                minLines = 4,
                quick = false
            )
            Spacer(Modifier.height(8.dp))
            ActionBtn(if (busy) "…" else "حلّ النظام", { solveSysNow() }, Modifier.fillMaxWidth())
            if (sysErr != null) Text(sysErr!!, color = c.err, fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp))
            OutBlock(sysOut)
            NoteText("الأنظمة الخطية تُحلّ بالحذف الغاوسي، وغير الخطية (مثل x^2+y^2=25 و x*y=12) بطريقة نيوتن.")
        }
        Spacer(Modifier.height(16.dp))
    }
}
