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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun StatsTab(st: CalcState) {
    val c = LocalPal.current
    var sX by remember { mutableStateOf(Store.s("s_x", "2 4 4 4 5 5 7 9")) }
    var sY by remember { mutableStateOf(Store.s("s_y", "")) }
    var out by remember { mutableStateOf(emptyList<OutLine>()) }
    var err by remember { mutableStateOf<String?>(null) }

    fun go() {
        try {
            out = statsOp(sX, sY, st)
            err = null
        } catch (e: Throwable) {
            out = emptyList()
            err = e.message ?: "خطأ"
        }
    }

    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        CCard {
            CardTitle("الإحصاء والانحدار")
            Lbl("القيم X (افصل بمسافة أو فاصلة أو سطر)")
            MathField(value = sX, onChange = { sX = it; Store.set("s_x", it) }, modifier = Modifier.fillMaxWidth(), singleLine = false, minLines = 3, quick = false)
            Lbl("القيم Y (اختياري، للانحدار الخطي)")
            MathField(value = sY, onChange = { sY = it; Store.set("s_y", it) }, modifier = Modifier.fillMaxWidth(), singleLine = false, minLines = 2, quick = false)
            Spacer(Modifier.height(8.dp))
            ActionBtn("احسب", { go() }, Modifier.fillMaxWidth())
            if (err != null) Text(err!!, color = c.err, fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp))
            OutBlock(out)
        }
        Spacer(Modifier.height(16.dp))
    }
}
