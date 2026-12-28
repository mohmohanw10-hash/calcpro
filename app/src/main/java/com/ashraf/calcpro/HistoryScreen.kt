package com.ashraf.calcpro

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun HistoryScreen(
    history: List<Pair<String, String>>,
    onClear: () -> Unit,
    onPick: (Pair<String, String>) -> Unit,
    onUseExpr: (Pair<String, String>) -> Unit,
    onBack: () -> Unit
) {
    val c = LocalPal.current
    val ctx = LocalContext.current
    BackHandler { onBack() }
    Column(Modifier.fillMaxSize().padding(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            CChip("→ رجوع", onClick = onBack, fs = 14)
            Text(
                "السجل", color = c.text, fontSize = 19.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f).padding(horizontal = 10.dp)
            )
            if (history.isNotEmpty()) {
                CChip("📋 نسخ الكل", onClick = { copyText(ctx, history.joinToString("\n") { "${it.first} = ${it.second}" }) }, fs = 12)
                Spacer(Modifier.width(6.dp))
                CChip("🗑 مسح", onClick = onClear, fs = 12, fg = c.err)
            }
        }
        Spacer(Modifier.height(10.dp))
        if (history.isEmpty()) {
            Text("لا توجد عمليات بعد.", color = c.muted, fontSize = 15.sp, modifier = Modifier.padding(16.dp))
        } else {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(history) { _, h ->
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.card)
                            .clickable { onPick(h) }.padding(12.dp)
                    ) {
                        Text(h.first, color = c.text, fontSize = 16.sp, fontFamily = FontFamily.Monospace)
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "= ${h.second}", color = c.acc, fontSize = 19.sp, fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f)
                            )
                            CChip("↩ العملية", onClick = { onUseExpr(h) }, fs = 12)
                            Spacer(Modifier.width(6.dp))
                            CChip("📋", onClick = { copyText(ctx, "${h.first} = ${h.second}") }, fs = 14)
                        }
                    }
                }
            }
        }
    }
}
