package com.ashraf.calcpro

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/** زر عائم صغير فوق الحاسبة: اسحبه لأي مكان، واضغط عليه تفتح قائمة التبويبات */
@Composable
fun FloatingTabButton(tabs: List<String>, current: Int, onPick: (Int) -> Unit) {
    val c = LocalPal.current
    var menu by remember { mutableStateOf(false) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val wPx = with(density) { maxWidth.toPx() }
        val hPx = with(density) { maxHeight.toPx() }
        val sizePx = with(density) { 44.dp.toPx() }
        val marginPx = with(density) { 6.dp.toPx() }
        val savedX = Store.f("tabx", -1f)
        val savedY = Store.f("taby", -1f)
        val defX = (wPx - sizePx - marginPx).coerceAtLeast(0f)
        val defY = with(density) { 58.dp.toPx() }
        var pos by remember {
            mutableStateOf(if (savedX < 0f || savedY < 0f) Offset(defX, defY) else Offset(savedX, savedY))
        }
        val maxX = (wPx - sizePx).coerceAtLeast(0f)
        val maxY = (hPx - sizePx).coerceAtLeast(0f)
        val safe = Offset(pos.x.coerceIn(0f, maxX), pos.y.coerceIn(0f, maxY))

        Box(
            Modifier
                .offset { IntOffset(safe.x.roundToInt(), safe.y.roundToInt()) }
                .size(44.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(c.acc, c.acc2)))
                .pointerInput(maxX, maxY) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var dragged = false
                        var last = down.position
                        while (true) {
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                            if (!ch.pressed) break
                            val d = ch.position - last
                            if (!dragged && (ch.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                                dragged = true
                            }
                            if (dragged && d.getDistance() > 0f) {
                                ch.consume()
                                pos = Offset(
                                    (pos.x + d.x).coerceIn(0f, maxX),
                                    (pos.y + d.y).coerceIn(0f, maxY)
                                )
                            }
                            last = ch.position
                        }
                        if (dragged) {
                            Store.setf("tabx", pos.x)
                            Store.setf("taby", pos.y)
                        } else {
                            menu = true
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Text("☰", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                tabs.forEachIndexed { i, t ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                t,
                                color = if (i == current) c.acc else c.text,
                                fontSize = 15.sp,
                                fontWeight = if (i == current) FontWeight.ExtraBold else FontWeight.Normal
                            )
                        },
                        onClick = { menu = false; onPick(i) }
                    )
                }
            }
        }
    }
}
