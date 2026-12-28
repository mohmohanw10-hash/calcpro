package com.ashraf.calcpro

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val MATRIX_OPS: List<Pair<String, String>> = listOf(
    "A+B" to "add", "A−B" to "sub", "A×B" to "mul", "k·A" to "k", "Aᵏ" to "pow",
    "det A" to "det", "A⁻¹" to "inv", "Aᵀ" to "T", "rank" to "rank", "trace" to "tr",
    "rref" to "rref", "حلّ A·X = B" to "solve"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MatrixTab(st: CalcState) {
    val c = LocalPal.current
    var mA by remember { mutableStateOf(Store.s("m_a", "2 1 -1\n-3 -1 2\n-2 1 2")) }
    var mB by remember { mutableStateOf(Store.s("m_b", "8\n-11\n-3")) }
    var mK by remember { mutableStateOf(Store.s("m_k", "2")) }
    var out by remember { mutableStateOf(emptyList<OutLine>()) }
    var err by remember { mutableStateOf<String?>(null) }

    fun runOp(op: String) {
        try {
            out = matrixOp(op, mA, mB, mK, st)
            err = null
        } catch (e: Throwable) {
            out = emptyList()
            err = e.message ?: "خطأ"
        }
    }

    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        CCard {
            CardTitle("المصفوفات")
            Lbl("المصفوفة A (صف في كل سطر)")
            MathField(value = mA, onChange = { mA = it; Store.set("m_a", it) }, modifier = Modifier.fillMaxWidth(), singleLine = false, minLines = 3, quick = false)
            Lbl("المصفوفة B")
            MathField(value = mB, onChange = { mB = it; Store.set("m_b", it) }, modifier = Modifier.fillMaxWidth(), singleLine = false, minLines = 3, quick = false)
            Lbl("عدد k (للضرب القياسي والقوى)")
            MathField(value = mK, onChange = { mK = it; Store.set("m_k", it) }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for ((label, op) in MATRIX_OPS) {
                    if (op == "solve") {
                        CChip(label, { runOp(op) }, fs = 13, bg = c.acc, fg = androidx.compose.ui.graphics.Color.White)
                    } else {
                        CChip(label, { runOp(op) }, fs = 13, bg = c.key2)
                    }
                }
            }
            if (err != null) Text(err!!, color = c.err, fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp))
            OutBlock(out)
        }
        Spacer(Modifier.height(16.dp))
    }
}
