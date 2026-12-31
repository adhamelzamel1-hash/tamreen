package com.adham.tamreen

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.util.Calendar

// ---------------------------------------------------------------- card
@Composable
fun Card(
    title: String? = null,
    accent: Color = Blue,
    action: @Composable (() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    pad: Dp = 16.dp,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ShapeCard)
            .background(Bg1)
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(pad)
    ) {
        if (title != null || action != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (title != null) {
                    Box(
                        Modifier
                            .size(width = 4.dp, height = 18.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(accent)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(title, style = H3)
                }
                Spacer(Modifier.weight(1f))
                if (action != null) action()
            }
            Spacer(Modifier.height(12.dp))
        }
        content()
    }
}

@Composable
fun Pill(
    text: String,
    color: Color = Blue,
    filled: Boolean = false,
    size: Int = 13,
    onClick: (() -> Unit)? = null
) {
    Box(
        Modifier
            .clip(ShapePill)
            .background(if (filled) color else color.copy(alpha = 0.15f))
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Text(
            text,
            color = if (filled) Bg0 else color,
            fontSize = size.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun BigButton(
    text: String,
    onClick: () -> Unit,
    color: Color = Blue,
    enabled: Boolean = true,
    height: Dp = 62.dp,
    mod: Modifier = Modifier,
    icon: GIcon? = null
) {
    Box(
        mod
            .fillMaxWidth()
            .height(height)
            .clip(ShapeBtn)
            .background(if (enabled) color else color.copy(alpha = 0.25f))
            .clickable(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Ico(icon, Modifier.size(22.dp), if (enabled) Color.White else Txt.copy(alpha = 0.4f), 1.15f)
                Spacer(Modifier.width(10.dp))
            }
            Text(
                text,
                color = if (enabled) Color.White else Txt.copy(alpha = 0.4f),
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun GhostButton(
    text: String,
    onClick: () -> Unit,
    color: Color = Blue,
    height: Dp = 54.dp,
    mod: Modifier = Modifier,
    icon: GIcon? = null
) {
    Box(
        mod
            .fillMaxWidth()
            .height(height)
            .clip(ShapeBtn)
            .background(color.copy(alpha = 0.14f))
            .border(BorderStroke(1.5.dp, color.copy(alpha = 0.5f)), ShapeBtn)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Ico(icon, Modifier.size(21.dp), color, 1.15f)
                Spacer(Modifier.width(9.dp))
            }
            Text(text, color = color, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        }
    }
}

// ---------------------------------------------------------------- inputs
@Composable
fun Field(
    value: String,
    onChange: (String) -> Unit,
    label: String? = null,
    numeric: Boolean = false,
    alignEnd: Boolean = false,
    height: Dp = 58.dp
) {
    Column {
        if (label != null) Text(label, style = Small, modifier = Modifier.padding(bottom = 5.dp))
        BasicTextField(
            value = value,
            onValueChange = { if (!numeric) onChange(it) else if (it.all { c -> c.isDigit() || c == '.' }) onChange(it) },
            singleLine = true,
            cursorBrush = SolidColor(Blue),
            textStyle = TextStyle(color = Txt, fontSize = 19.sp, fontWeight = FontWeight.SemiBold, textAlign = if (alignEnd) TextAlign.End else TextAlign.Start),
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .clip(ShapeBtn)
                .background(Bg2)
                .border(BorderStroke(1.dp, Line), ShapeBtn)
                .padding(horizontal = 14.dp, vertical = 14.dp),
            decorationBox = { inner ->
                Box(contentAlignment = if (alignEnd) Alignment.CenterEnd else Alignment.CenterStart) {
                    if (value.isEmpty()) Text("—", color = Dim, fontSize = 19.sp)
                    inner()
                }
            }
        )
    }
}

/** big stepper for sweaty hands: drawn −/+ pads a fixed step, field is still editable */
@Composable
fun Stepper(
    value: Double,
    onChange: (Double) -> Unit,
    step: Double,
    label: String,
    unit: String = "",
    min: Double = 0.0,
    max: Double = 999.0,
    decimals: Int = 1
) {
    val shown = if (decimals == 0) value.toInt().toString() else d1(value)
    var text by remember { mutableStateOf(shown) }
    LaunchedEffect(value) { if (text.toDoubleOrNull() != value) text = shown }
    Column {
        Text("$label${if (unit.isNotEmpty()) " ($unit)" else ""}", style = Small, modifier = Modifier.padding(bottom = 6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            StepKey(GIcon.Minus) { onChange((value - step).coerceAtLeast(min)) }
            Spacer(Modifier.width(9.dp))
            BasicTextField(
                value = text,
                onValueChange = { v ->
                    if (v.all { c -> c.isDigit() || c == '.' }) {
                        text = v
                        val p = v.toDoubleOrNull()
                        if (p != null) onChange(p.coerceIn(min, max))
                    }
                },
                singleLine = true,
                cursorBrush = SolidColor(Blue),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                textStyle = TextStyle(color = Txt, fontSize = 30.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
                modifier = Modifier
                    .weight(1f)
                    .height(70.dp)
                    .clip(ShapeBtn)
                    .background(Bg2)
                    .border(BorderStroke(1.dp, Line), ShapeBtn)
                    .padding(12.dp),
                decorationBox = { inner -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { inner() } }
            )
            Spacer(Modifier.width(9.dp))
            StepKey(GIcon.Plus) { onChange((value + step).coerceAtMost(max)) }
        }
    }
}

@Composable
private fun StepKey(g: GIcon, onTap: () -> Unit) {
    Box(
        Modifier
            .size(70.dp)
            .clip(ShapeBtn)
            .background(Bg3)
            .border(BorderStroke(1.dp, Line), ShapeBtn)
            .clickable { onTap() },
        contentAlignment = Alignment.Center
    ) {
        Ico(g, Modifier.size(32.dp), Txt, 1.35f)
    }
}

@Composable
fun SegRow(opts: List<String>, sel: Int, onSel: (Int) -> Unit, mod: Modifier = Modifier) {
    Row(
        mod
            .clip(ShapePill)
            .background(Bg2)
            .padding(4.dp)
    ) {
        opts.forEachIndexed { i, o ->
            Box(
                Modifier
                    .weight(1f)
                    .clip(ShapePill)
                    .background(if (i == sel) Blue else Color.Transparent)
                    .clickable { onSel(i) }
                    .padding(vertical = 11.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(o, color = if (i == sel) Color.White else Sub, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit, sub: String? = null) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(ShapeBtn)
            .background(Bg2)
            .clickable { onChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, color = Txt, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            if (sub != null) Text(sub, style = Tiny, modifier = Modifier.padding(top = 2.dp))
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedTrackColor = Green,
                checkedThumbColor = Bg0,
                uncheckedTrackColor = Bg3,
                uncheckedThumbColor = Sub
            )
        )
    }
}

/** bottom-anchored dialog used for every sheet in the app */
@Composable
fun Sheet(onDismiss: () -> Unit, title: String? = null, content: @Composable () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(Modifier.fillMaxSize().background(Color(0xAA000000)).clickable { onDismiss() }, Alignment.BottomCenter) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
                    .background(Bg1)
                    .padding(20.dp)
                    .clickable(enabled = false) {}
            ) {
                Box(Modifier.align(Alignment.CenterHorizontally).width(46.dp).height(5.dp).clip(ShapePill).background(Line))
                Spacer(Modifier.height(14.dp))
                if (title != null) {
                    Text(title, style = H2)
                    Spacer(Modifier.height(16.dp))
                }
                content()
            }
        }
    }
}

@Composable
fun ConfirmSheet(
    title: String, msg: String, yes: String = "امسح",
    yesColor: Color = Red, onYes: () -> Unit, onNo: () -> Unit
) {
    Sheet(onNo, title) {
        Text(msg, color = Sub, fontSize = 16.sp, lineHeight = 24.sp)
        Spacer(Modifier.height(20.dp))
        BigButton(yes, onYes, color = yesColor, height = 58.dp)
        Spacer(Modifier.height(10.dp))
        GhostButton("إلغاء", onNo, color = Sub, height = 54.dp)
    }
}

// ---------------------------------------------------------------- protein ring
@Composable
fun Ring(pct: Float, color: Color, size: Dp = 132.dp, stroke: Dp = 15.dp, track: Color = Bg2, content: @Composable () -> Unit) {
    Box(Modifier.size(size), Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val s = this.size
            val sw = stroke.toPx()
            drawArc(
                color = track, -90f, 360f, false,
                topLeft = Offset(sw / 2, sw / 2),
                size = androidx.compose.ui.geometry.Size(s.width - sw, s.height - sw),
                style = Stroke(width = sw, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            )
            val p = pct.coerceIn(0f, 1f)
            if (p > 0.001f) drawArc(
                color = color, -90f, 360f * p, false,
                topLeft = Offset(sw / 2, sw / 2),
                size = androidx.compose.ui.geometry.Size(s.width - sw, s.height - sw),
                style = Stroke(width = sw, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            )
        }
        content()
    }
}

// ---------------------------------------------------------------- charts
data class Pt(val x: Double, val y: Double, val label: String = "")

@Composable
fun LineChart(
    pts: List<Pt>,
    avg: List<Pt> = emptyList(),
    color: Color = Blue,
    avgColor: Color = Green,
    height: Dp = 180.dp,
    showDots: Boolean = true,
    fill: Boolean = true,
    fmt: (Double) -> String = { d1(it) },
    onTap: ((Pt) -> Unit)? = null
) {
    val all = (pts + avg).map { it.y }
    if (all.isEmpty()) {
        Box(Modifier.fillMaxWidth().height(height), Alignment.Center) { Text("مفيش بيانات كفاية", color = Dim, fontSize = 14.sp) }
        return
    }
    var lo = all.min(); var hi = all.max()
    if (hi - lo < 0.0001) { lo -= 1.0; hi += 1.0 }
    val pad = (hi - lo) * 0.12
    lo -= pad; hi += pad
    var xs = (pts + avg).map { it.x }
    var xlo = xs.min(); var xhi = xs.max()
    if (xhi - xlo < 0.0001) { xlo -= 1.0; xhi += 1.0 }

    var sel by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<Pt?>(null) }

    Column {
        Box(Modifier.fillMaxWidth().height(height)) {
            Canvas(
                Modifier
                    .fillMaxSize()
                    .then(if (onTap != null) Modifier.pointerInput(pts) {
                        detectTapGestures { off ->
                            val w = size.width.toFloat(); val h = size.height.toFloat()
                            val fx = ((off.x / w).coerceIn(0f, 1f)).toDouble() * (xhi - xlo) + xlo
                            val fy = (1 - (off.y / h).coerceIn(0f, 1f)).toDouble() * (hi - lo) + lo
                            sel = pts.minByOrNull { Math.abs(it.x - fx) }
                            if (sel != null && onTap != null) onTap(sel!!)
                        }
                    } else Modifier)
            ) {
                val w = size.width; val h = size.height
                // grid
                for (i in 0..3) {
                    val y = h * i / 3f
                    drawLine(Line.copy(alpha = 0.5f), Offset(0f, y), Offset(w, y), 1f)
                }
                fun px(p: Pt) = Offset(
                    ((p.x - xlo) / (xhi - xlo) * w).toFloat(),
                    (h - (p.y - lo) / (hi - lo) * h).toFloat()
                )
                if (fill && pts.size > 1) {
                    val path = Path()
                    path.moveTo(px(pts[0]).x, h)
                    pts.forEach { path.lineTo(px(it).x, px(it).y) }
                    path.lineTo(px(pts.last()).x, h)
                    path.close()
                    drawPath(path, Brush.verticalGradient(listOf(color.copy(alpha = 0.35f), color.copy(alpha = 0.02f))))
                }
                if (pts.size > 1) {
                    val p = Path()
                    pts.forEachIndexed { i, v -> if (i == 0) p.moveTo(px(v).x, px(v).y) else p.lineTo(px(v).x, px(v).y) }
                    drawPath(p, color, style = Stroke(width = 3.5.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round))
                }
                if (avg.size > 1) {
                    val p = Path()
                    avg.forEachIndexed { i, v -> if (i == 0) p.moveTo(px(v).x, px(v).y) else p.lineTo(px(v).x, px(v).y) }
                    drawPath(p, avgColor, style = Stroke(width = 2.5.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round))
                }
                if (showDots) pts.forEach {
                    val c = px(it)
                    drawCircle(Bg1, 5.5.dp.toPx(), c)
                    drawCircle(color, 5.5.dp.toPx(), c, style = Stroke(width = 2.2.dp.toPx()))
                }
                sel?.let {
                    val c = px(it)
                    drawCircle(color, 8.dp.toPx(), c)
                    drawLine(color.copy(alpha = 0.4f), Offset(c.x, 0f), Offset(c.x, h), 1.5f)
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(fmt(hi), style = Tiny)
            Text(fmt(lo), style = Tiny)
        }
        sel?.let {
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(it.label, color = Sub, fontSize = 13.sp)
                Spacer(Modifier.width(10.dp))
                Text(fmt(it.y), color = color, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun BarsChart(vals: List<Pair<String, Double>>, target: Double = 0.0, color: Color = Green, height: Dp = 150.dp) {
    if (vals.isEmpty()) return
    val hi = maxOf(vals.maxOf { it.second }, target, 1.0)
    Column {
        Box(Modifier.fillMaxWidth().height(height)) {
            Canvas(Modifier.fillMaxSize()) {
                val n = vals.size
                val slot = size.width / n
                val bw = slot * 0.56f
                for (i in vals.indices) {
                    val v = vals[i].second
                    val bh = (v / hi * size.height).toFloat().coerceAtMost(size.height)
                    val left = slot * i + (slot - bw) / 2
                    drawRoundRect(
                        color = if (target > 0 && v >= target) color else color.copy(alpha = 0.45f),
                        topLeft = Offset(left, size.height - bh),
                        size = androidx.compose.ui.geometry.Size(bw, bh),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(bw / 3, bw / 3)
                    )
                }
                if (target > 0) {
                    val y = size.height - (target / hi * size.height).toFloat()
                    drawLine(Amber.copy(alpha = 0.9f), Offset(0f, y), Offset(size.width, y), 2.dp.toPx())
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            vals.forEach {
                Box(Modifier.weight(1f), Alignment.Center) {
                    Text(it.first, color = Dim, fontSize = 10.sp)
                }
            }
        }
    }
}

// ---------------------------------------------------------------- calendar
@Composable
fun MonthGrid(
    anchor: Pair<Int, Int>, // year, month0
    sel: String?,
    marks: Set<String>,
    todayStr: String,
    onPick: (String) -> Unit,
    onShift: (Int) -> Unit
) {
    val c = Calendar.getInstance().apply { set(anchor.first, anchor.second, 1) }
    val y = c.get(Calendar.YEAR); val m = c.get(Calendar.MONTH)
    val first = Calendar.getInstance().apply { set(y, m, 1) }
    val lead = ((first.get(Calendar.DAY_OF_WEEK) + 5) % 7) // Monday first
    val nDays = first.getActualMaximum(Calendar.DAY_OF_MONTH)
    val cells = ArrayList<String?>()
    repeat(lead) { cells.add(null) }
    for (d in 1..nDays) cells.add(String.format("%04d-%02d-%02d", y, m + 1, d))

    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(46.dp).clip(ShapeBtn).background(Bg2).clickable { onShift(-1) }, Alignment.Center) {
                Ico(GIcon.ArrowL, Modifier.size(22.dp), Txt, 1.1f)
            }
            Spacer(Modifier.width(10.dp))
            Text("${MON[m]} $y", style = H3, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
            Spacer(Modifier.width(10.dp))
            Box(Modifier.size(46.dp).clip(ShapeBtn).background(Bg2).clickable { onShift(1) }, Alignment.Center) {
                Ico(GIcon.ArrowR, Modifier.size(22.dp), Txt, 1.1f)
            }
        }
        Spacer(Modifier.height(10.dp))
        Row {
            DOW_SHORT.forEach {
                Box(Modifier.weight(1f), Alignment.Center) { Text(it, color = Dim, fontSize = 12.sp) }
            }
        }
        Spacer(Modifier.height(6.dp))
        var i = 0
        while (i < cells.size) {
            Row(Modifier.fillMaxWidth()) {
                for (col in 0 until 7) {
                    val d = if (i < cells.size) cells[i] else null
                    i++
                    Box(Modifier.weight(1f).height(50.dp), Alignment.Center) {
                        if (d != null) {
                            val isSel = d == sel
                            val isToday = d == todayStr
                            Box(
                                Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            isSel -> Blue
                                            isToday -> BlueDim
                                            else -> Color.Transparent
                                        }
                                    )
                                    .clickable { onPick(d) },
                                Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        d.substring(8).toInt().toString(),
                                        color = if (isSel) Color.White else if (marks.contains(d)) Txt else Sub,
                                        fontSize = 16.sp,
                                        fontWeight = if (marks.contains(d)) FontWeight.Bold else FontWeight.Normal
                                    )
                                    Box(
                                        Modifier
                                            .size(5.dp)
                                            .clip(CircleShape)
                                            .background(if (marks.contains(d)) Green else Color.Transparent)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- misc
@Composable
fun StatBox(label: String, value: String, color: Color = Txt, sub: String? = null, mod: Modifier = Modifier) {
    Column(mod.clip(ShapeBtn).background(Bg2).padding(horizontal = 12.dp, vertical = 12.dp)) {
        Text(label, style = Tiny, maxLines = 1)
        Spacer(Modifier.height(4.dp))
        Text(value, color = color, fontSize = 21.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        if (sub != null) Text(sub, color = Dim, fontSize = 11.sp, maxLines = 1, modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
fun SectionLabel(t: String, mod: Modifier = Modifier) {
    Text(t, color = Sub, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = mod)
}

fun pickDate(ctx: Context, start: String, onSet: (String) -> Unit) {
    val d = dateOf(start) ?: java.util.Date()
    val c = Calendar.getInstance().apply { time = d }
    DatePickerDialog(
        ctx,
        { _, y, m, day -> onSet(String.format("%04d-%02d-%02d", y, m + 1, day)) },
        c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)
    ).show()
}

fun pickTime(ctx: Context, hhmm: String, onSet: (String) -> Unit) {
    val h = hhmm.substringBefore(":").toIntOrNull() ?: 8
    val m = hhmm.substringAfter(":").toIntOrNull() ?: 0
    TimePickerDialog(ctx, { _, hh, mm -> onSet("%02d:%02d".format(hh, mm)) }, h, m, true).show()
}

@Composable
fun WeekdayChips(daysCsv: String, onChange: (String) -> Unit) {
    val set = daysCsv.split(",").map { it.trim() }.toHashSet()
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (i in 1..7) {
            val on = set.contains(i.toString())
            Box(
                Modifier
                    .weight(1f)
                    .height(46.dp)
                    .clip(ShapeBtn)
                    .background(if (on) Blue else Bg2)
                    .clickable {
                        if (on) set.remove(i.toString()) else set.add(i.toString())
                        onChange((1..7).filter { set.contains(it.toString()) }.joinToString(","))
                    },
                Alignment.Center
            ) {
                Text(DOW_SHORT[i - 1], color = if (on) Color.White else Sub, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun Empty(msg: String) {
    Box(Modifier.fillMaxWidth().padding(24.dp), Alignment.Center) { Text(msg, color = Dim, fontSize = 15.sp) }
}
