package com.ashraf.calcpro

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        Store.init(this)
        setContent { CalcApp() }
    }
}

@Composable
fun CalcApp() {
    var dark by remember { mutableStateOf(Store.s("theme", "dark") != "light") }
    val c = if (dark) DarkPal else LightPal
    var angle by remember { mutableStateOf(AngleMode.valueOf(Store.s("angle", "DEG"))) }
    var tab by remember { mutableStateOf(Store.i("tab", 0)) }
    var showHelp by remember { mutableStateOf(!Store.b("helpSeen", false)) }
    var historyOpen by remember { mutableStateOf(false) }
    var settingsOpen by remember { mutableStateOf(false) }
    var history by remember { mutableStateOf(Store.loadHistory()) }
    val st = remember { Store.loadCalcState() }
    val tabs = listOf("الحاسبة", "الرسم البياني", "المعادلات", "التفاضل والتكامل", "المصفوفات", "الإحصاء", "التحويلات")
    val noHaptic = remember {
        object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {}
        }
    }

    CompositionLocalProvider(LocalPal provides c, LocalHapticFeedback provides noHaptic) {
        Box(
            Modifier.fillMaxSize().background(c.bg)
                .statusBarsPadding().navigationBarsPadding().imePadding()
        ) {
            if (historyOpen) {
                HistoryScreen(
                    history = history,
                    onClear = { history = emptyList(); Store.saveHistory(history) },
                    onPick = { h ->
                        val v = h.second.trim().ifEmpty { h.first }
                        Store.set("calc_expr", v)
                        historyOpen = false; tab = 0; Store.seti("tab", 0)
                    },
                    onUseExpr = { h ->
                        Store.set("calc_expr", h.first)
                        historyOpen = false; tab = 0; Store.seti("tab", 0)
                    },
                    onBack = { historyOpen = false }
                )
            } else if (settingsOpen) {
                SettingsScreen(onBack = { settingsOpen = false })
            } else {
                Column(Modifier.fillMaxSize().padding(horizontal = 12.dp).padding(top = 6.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "🧮 الحاسبة المتقدمة", fontSize = 19.sp, fontWeight = FontWeight.ExtraBold,
                            color = c.acc, modifier = Modifier.weight(1f)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CChip(angle.label, onClick = {
                                val next = AngleMode.values()[(angle.ordinal + 1) % 3]
                                angle = next; st.angle = next; Store.set("angle", next.name)
                            })
                            CChip(if (dark) "☀" else "☾", onClick = {
                                dark = !dark; Store.set("theme", if (dark) "dark" else "light")
                            })
                            CChip("⚙", onClick = { settingsOpen = true })
                            CChip("؟", onClick = { showHelp = true })
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        tabs.forEachIndexed { i, t ->
                            CTabChip(t, active = tab == i, onClick = { tab = i; Store.seti("tab", i) })
                        }
                    }
                    Box(Modifier.fillMaxWidth().weight(1f)) {
                        when (tab) {
                            0 -> CalcTab(st, angle, { Store.saveCalcState(st) }, history, { history = it; Store.saveHistory(it) }, { historyOpen = true })
                            1 -> GraphTab(st)
                            2 -> EqTab(st)
                            3 -> CalculusTab(st)
                            4 -> MatrixTab(st)
                            5 -> StatsTab(st)
                            6 -> ConvTab(st)
                        }
                    }
                }
            }
            if (showHelp) HelpDialog(onClose = { showHelp = false; Store.setb("helpSeen", true) })
        }
    }
}
