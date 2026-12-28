package com.ashraf.calcpro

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConvTab(st: CalcState) {
    val c = LocalPal.current
    var catIdx by remember { mutableStateOf(Store.i("u_cat", 0).coerceIn(0, UNITS.size - 1)) }
    var uVal by remember { mutableStateOf(Store.s("u_val", "1")) }
    var from by remember { mutableStateOf(Store.s("u_from", "")) }
    var to by remember { mutableStateOf(Store.s("u_to", "")) }
    var fromMenu by remember { mutableStateOf(false) }
    var toMenu by remember { mutableStateOf(false) }
    var bVal by remember { mutableStateOf(Store.s("b_val", "255")) }
    var base by remember { mutableStateOf(Store.i("b_base", 10)) }

    val cat = UNITS[catIdx]
    val names = cat.units.keys.toList()
    val effFrom = if (from in names) from else names[minOf(2, names.size - 1)]
    val effTo = if (to in names) to else names[minOf(3, names.size - 1)]

    var convLine = ""
    var convErr: String? = null
    var allRows: List<Pair<String, String>> = emptyList()
    try {
        val v = MathEval.evalChecked(uVal.ifBlank { "0" }, st)
        val r = convertUnit(cat, v, effFrom, effTo)
        convLine = "${fmt(v, 10)} $effFrom = ${fmt(r, 10)} $effTo"
        allRows = names.map { n -> n to fmt(convertUnit(cat, v, effFrom, n), 10) }
    } catch (e: Throwable) {
        convErr = e.message ?: "خطأ"
    }

    var baseRes: LinkedHashMap<Int, String> = linkedMapOf()
    var baseErr: String? = null
    try {
        baseRes = convertBase(bVal, base)
    } catch (e: Throwable) {
        baseErr = e.message ?: "خطأ"
    }

    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        CCard {
            CardTitle("تحويل الوحدات")
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                UNITS.forEachIndexed { i, u ->
                    CChip(u.name, onClick = { catIdx = i; Store.seti("u_cat", i) }, active = catIdx == i, fs = 13)
                }
            }
            Lbl("القيمة")
            MathField(value = uVal, onChange = { uVal = it; Store.set("u_val", it) }, modifier = Modifier.fillMaxWidth(), quick = false)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    Lbl("من")
                    Box {
                        CChip(effFrom, { fromMenu = true }, fs = 14)
                        DropdownMenu(expanded = fromMenu, onDismissRequest = { fromMenu = false }) {
                            for (n in names) DropdownMenuItem(text = { Text(n, color = c.text) }, onClick = {
                                from = n; Store.set("u_from", n); fromMenu = false
                            })
                        }
                    }
                }
                Column(Modifier.weight(1f)) {
                    Lbl("إلى")
                    Box {
                        CChip(effTo, { toMenu = true }, fs = 14)
                        DropdownMenu(expanded = toMenu, onDismissRequest = { toMenu = false }) {
                            for (n in names) DropdownMenuItem(text = { Text(n, color = c.text) }, onClick = {
                                to = n; Store.set("u_to", n); toMenu = false
                            })
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            if (convErr != null) {
                Text(convErr!!, color = c.err, fontSize = 14.sp)
            } else if (convLine.isNotEmpty()) {
                Text(convLine, color = c.ok, fontSize = 17.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                for ((k, v) in allRows) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                        Text(k, color = c.text, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        Text(v, color = c.muted, fontSize = 14.sp)
                    }
                }
            }
        }
        CCard {
            CardTitle("الأنظمة العددية")
            Lbl("العدد")
            MathField(value = bVal, onChange = { bVal = it; Store.set("b_val", it) }, modifier = Modifier.fillMaxWidth(), quick = false)
            Lbl("النظام")
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (b in intArrayOf(2, 8, 10, 16, 36)) {
                    val label = when (b) { 2 -> "ثنائي (2)"; 8 -> "ثماني (8)"; 10 -> "عشري (10)"; 16 -> "سداسي عشري (16)"; else -> "أساس 36" }
                    CChip(label, onClick = { base = b; Store.seti("b_base", b) }, active = base == b, fs = 13)
                }
            }
            Spacer(Modifier.height(8.dp))
            if (baseErr != null) Text(baseErr!!, color = c.err, fontSize = 14.sp)
            for ((r, v) in baseRes) {
                val label = when (r) { 2 -> "ثنائي"; 8 -> "ثماني"; 10 -> "عشري"; 16 -> "سداسي عشري"; else -> "أساس 36" }
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                    Text("$label ($r)", color = c.text, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    Text(v, color = c.ok, fontSize = 14.sp)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}
