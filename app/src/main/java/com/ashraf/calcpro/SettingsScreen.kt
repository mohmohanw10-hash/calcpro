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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val c = LocalPal.current
    BackHandler { onBack() }
    var sel by remember { mutableStateOf(KeySound.current()) }
    Column(Modifier.fillMaxSize().padding(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            CChip("→ رجوع", onClick = onBack, fs = 14)
            Text(
                "الإعدادات", color = c.text, fontSize = 19.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f).padding(horizontal = 10.dp)
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "صوت أزرار لوحة المفاتيح",
            color = c.muted, fontSize = 14.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 6.dp)
        )
        LazyColumn(
            Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 12.dp)
        ) {
            item {
                SoundRow("بدون صوت", sel == 0) {
                    sel = 0; KeySound.set(0)
                }
            }
            items(KeySound.COUNT) { idx ->
                val id = idx + 1
                SoundRow("صوت $id — ${KeySound.names[idx]}", sel == id) {
                    sel = id; KeySound.set(id); KeySound.play(id)
                }
            }
        }
    }
}

@Composable
private fun SoundRow(label: String, selected: Boolean, onClick: () -> Unit) {
    val c = LocalPal.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(if (selected) c.card2 else c.card)
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(if (selected) "●" else "○", color = if (selected) c.acc else c.muted, fontSize = 18.sp)
        Spacer(Modifier.width(10.dp))
        Text(
            label, color = c.text, fontSize = 15.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.weight(1f)
        )
    }
}
