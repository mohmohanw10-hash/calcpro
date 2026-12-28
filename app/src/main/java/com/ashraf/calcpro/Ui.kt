package com.ashraf.calcpro

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class Pal(
    val bg: Color, val card: Color, val card2: Color, val key: Color, val key2: Color,
    val acc: Color, val acc2: Color, val text: Color, val muted: Color, val ok: Color,
    val err: Color, val grid: Color, val axis: Color
)

val DarkPal = Pal(
    bg = Color(0xFF0e1020), card = Color(0xFF171a30), card2 = Color(0xFF1e2240),
    key = Color(0xFF242849), key2 = Color(0xFF2d3260), acc = Color(0xFF6c7bff), acc2 = Color(0xFFa35cff),
    text = Color(0xFFeef0ff), muted = Color(0xFF8d93bd), ok = Color(0xFF3ddc97), err = Color(0xFFFF6B7A),
    grid = Color(0xFF262A50), axis = Color(0xFF5b628f)
)

val LightPal = Pal(
    bg = Color(0xFFf1f3fb), card = Color(0xFFFFFFFF), card2 = Color(0xFFeef0fa),
    key = Color(0xFFe7eaf8), key2 = Color(0xFFdadff4), acc = Color(0xFF4f5df0), acc2 = Color(0xFF8a4dff),
    text = Color(0xFF1a1d36), muted = Color(0xFF6b7092), ok = Color(0xFF3ddc97), err = Color(0xFFFF6B7A),
    grid = Color(0xFFe2e5f3), axis = Color(0xFF8d93bd)
)

val LocalPal = staticCompositionLocalOf { DarkPal }

val QUICK_KEYS = listOf("x", "y", "^", "(", ")", "π", "e", "√", "sin(", "cos(", "tan(", "ln(", "log(", "abs(", "/", "*", "+", "-", "=", "²")

fun copyText(ctx: Context, text: String) {
    try {
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("calc", text))
        Toast.makeText(ctx, "تم النسخ", Toast.LENGTH_SHORT).show()
    } catch (e: Throwable) { }
}

fun shareText(ctx: Context, text: String) {
    try {
        val i = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        ctx.startActivity(Intent.createChooser(i, "مشاركة"))
    } catch (e: Throwable) { }
}

@Composable
fun CChip(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    active: Boolean = false, bg: Color? = null, fg: Color? = null, fs: Int = 14, grad: Boolean = false
) {
    val c = LocalPal.current
    val b = bg ?: if (active) c.acc else c.card2
    val f = fg ?: if (active) Color.White else c.text
    val m = if (grad) modifier.clip(RoundedCornerShape(14.dp)).background(Brush.horizontalGradient(listOf(c.acc, c.acc2)))
    else modifier.clip(RoundedCornerShape(12.dp)).background(b)
    Box(m.clickable { onClick() }.padding(horizontal = 12.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
        Text(text, color = f, fontSize = fs.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
fun CTabChip(text: String, active: Boolean, onClick: () -> Unit) {
    val c = LocalPal.current
    val m = if (active) Modifier.clip(RoundedCornerShape(14.dp)).background(Brush.horizontalGradient(listOf(c.acc, c.acc2)))
    else Modifier.clip(RoundedCornerShape(14.dp)).background(c.card)
    Box(m.clickable { onClick() }.padding(horizontal = 14.dp, vertical = 10.dp)) {
        Text(
            text, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1,
            color = if (active) Color.White else c.muted
        )
    }
}

@Composable
fun CCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val c = LocalPal.current
    Column(
        modifier.fillMaxWidth().padding(bottom = 12.dp).clip(RoundedCornerShape(20.dp)).background(c.card).padding(14.dp),
        content = content
    )
}

@Composable
fun CardTitle(t: String) {
    val c = LocalPal.current
    Text(t, color = c.muted, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
}

@Composable
fun Lbl(t: String) {
    val c = LocalPal.current
    Text(t, color = c.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
}

@Composable
fun NoteText(t: String) {
    val c = LocalPal.current
    Text(t, color = c.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
}

@Composable
fun ActionBtn(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, primary: Boolean = true) {
    val c = LocalPal.current
    val m = if (primary) modifier.clip(RoundedCornerShape(12.dp)).background(Brush.horizontalGradient(listOf(c.acc, c.acc2)))
    else modifier.clip(RoundedCornerShape(12.dp)).background(c.key2)
    Box(m.clickable { onClick() }.padding(vertical = 12.dp, horizontal = 16.dp), contentAlignment = Alignment.Center) {
        Text(text, color = if (primary) Color.White else c.text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun KeyBtn(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, style: Int = 0, fs: Int = 21, sound: Boolean = true) {
    val c = LocalPal.current
    val bg = when (style) { 1 -> c.key2; else -> c.key }
    val fg = when (style) { 1 -> c.acc; 2 -> c.err; 3 -> Color.White; else -> c.text }
    val base = modifier.clip(RoundedCornerShape(15.dp))
    val m = if (style == 3) base.background(Brush.horizontalGradient(listOf(c.acc, c.acc2))) else base.background(bg)
    val interaction = remember { MutableInteractionSource() }
    // بدون أي مؤثر ضغط (ريفِل/حركة) وبدون هزة: الزر ثابت تماماً، وبيشغّل صوت اللوحة المختار
    Box(
        m.clickable(interactionSource = interaction, indication = null, onClick = {
            if (sound) KeySound.play()
            onClick()
        }),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text, color = fg, fontSize = fs.sp,
            fontWeight = if (style == 1 || style == 3) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1
        )
    }
}

@Composable
fun OutBlock(lines: List<OutLine>, modifier: Modifier = Modifier) {
    if (lines.isEmpty()) return
    val c = LocalPal.current
    val ctx = LocalContext.current
    val plain = remember(lines) { lines.joinToString("\n") { it.text } }
    Column(modifier.fillMaxWidth().padding(top = 8.dp)) {
        for (ln in lines) {
            val col = when (ln.kind) {
                OutKind.OK -> c.ok
                OutKind.NOTE -> c.muted
                OutKind.ERR -> c.err
                else -> c.text
            }
            val fs = when (ln.kind) { OutKind.NOTE -> 13; OutKind.ERR -> 14; else -> 15 }
            Text(
                ln.text, color = col, fontSize = fs.sp,
                fontWeight = if (ln.kind == OutKind.OK) FontWeight.Bold else FontWeight.Normal,
                modifier = Modifier.padding(vertical = 2.dp)
            )
        }
        Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CChip("📋 نسخ", onClick = { copyText(ctx, plain) }, fs = 12)
            CChip("📤 مشاركة", onClick = { shareText(ctx, plain) }, fs = 12)
        }
    }
}

@Composable
fun MathField(
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    singleLine: Boolean = true,
    minLines: Int = 3,
    quick: Boolean = true,
    label: String? = null,
    fontSize: Int = 16,
    onDone: (() -> Unit)? = null
) {
    val c = LocalPal.current
    var tfv by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(value) {
        if (value != tfv.text) tfv = TextFieldValue(value, TextRange(value.length))
    }
    Column(modifier) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            OutlinedTextField(
                value = tfv,
                onValueChange = { nv -> tfv = nv; onChange(nv.text) },
                modifier = Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused },
                placeholder = if (placeholder.isNotEmpty()) ({ Text(placeholder, color = c.muted, fontSize = 15.sp) }) else null,
                label = if (label != null) ({ Text(label, color = c.muted, fontSize = 12.sp) }) else null,
                textStyle = TextStyle(color = c.text, fontSize = fontSize.sp, fontFamily = FontFamily.Monospace),
                singleLine = singleLine,
                minLines = if (singleLine) 1 else minLines,
                keyboardOptions = KeyboardOptions(imeAction = if (singleLine) ImeAction.Done else ImeAction.Default),
                keyboardActions = KeyboardActions(onDone = { onDone?.invoke() }),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = c.acc, unfocusedBorderColor = Color.Transparent,
                    focusedContainerColor = c.card2, unfocusedContainerColor = c.card2,
                    cursorColor = c.acc, focusedTextColor = c.text, unfocusedTextColor = c.text
                )
            )
        }
        if (quick && focused) {
            Row(
                Modifier.fillMaxWidth().padding(top = 6.dp).horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                for (k in QUICK_KEYS) {
                    CChip(k, onClick = {
                        val ins = if (k == "²") "^2" else k
                        val s = tfv.selection.start.coerceIn(0, tfv.text.length)
                        val e = tfv.selection.end.coerceIn(0, tfv.text.length)
                        val nt = tfv.text.substring(0, s) + ins + tfv.text.substring(e)
                        val np = s + ins.length
                        tfv = TextFieldValue(nt, TextRange(np))
                        onChange(nt)
                    }, fs = 13)
                }
            }
        }
    }
}

@Composable
fun HelpDialog(onClose: () -> Unit) {
    val c = LocalPal.current
    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = {
            TextButton(onClick = onClose) { Text("تمام", color = c.acc, fontWeight = FontWeight.Bold) }
        },
        title = { Text("🧮 الحاسبة المتقدمة", color = c.text) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                val lines = listOf(
                    "• الحاسبة: اكتب العملية أو استخدم الأزرار. 2x و3(4+1) بدون علامة ضرب، وa=5 لتعريف متغير، وans آخر نتيجة. النسبة % تعني زيادة/خصم: 200−15% = 170.",
                    "• fx دوال: لوحة الدوال. ⌨ لوحة النظام: لفتح لوحة المفاتيح. MC/MR/M+/M−: الذاكرة. السجل: شاشة مستقلة فيها كل العمليات.",
                    "• DEG/RAD/GRAD من زر الزاوية فوق، و☀/☾ للمظهر.",
                    "• الرسم البياني: 4 دوال، اسحب للتحريك واقرص للتكبير، تتبّع، المشتقة، الجذور، القمم والقيعان، التقاطعات.",
                    "• المعادلات: معادلة واحدة (كثيرات حدود حتى الدرجة 8 بجذور مركبة، أو عددي)، ونظام معادلات سطر لكل معادلة.",
                    "• التفاضل والتكامل: f(a)، المشتقتان، المماس، النهاية، التكامل المحدد، المجموع Σ، وأكبر/أصغر قيمة في [a,b].",
                    "• المصفوفات والإحصاء والتحويلات: أدخل القيم ثم اضغط العملية أو احسب.",
                    "• خطوات الحل: تحت العملية يظهر تفصيل مبسط (فك الأقواس وترتيب العمليات والنواتج الوسطية) قبل الناتج عند الإمكان.",
                    "• الكسور: زر «كسر a/b» يكتب /، والكسر المختلط اكتبه بمسافة زي 3 1/5. الناتج يظهر ككسر وكسر مختلط وعشري، واضغط على الناتج (أو ⇄) لتبديل الشكل الكبير.",
                    "• زر ☰ العائم فوق الحاسبة: اسحبه لأي مكان، واضغط عليه تفتح قائمة التبويبات.",
                    "• الإعدادات ⚙: اختيار صوت أزرار اللوحة من 10 أصوات مختلفة أو بدون صوت.",
                    "كل شيء يُحفظ تلقائيًا ويعمل بدون إنترنت."
                )
                Column {
                    for (t in lines) Text(t, color = c.text, fontSize = 14.sp, modifier = Modifier.padding(bottom = 6.dp))
                }
            }
        },
        containerColor = c.card
    )
}
