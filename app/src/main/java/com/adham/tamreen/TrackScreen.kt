package com.adham.tamreen

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** bodyweight log: quick add, chart with 7-day average, optional waist */
@Composable
fun TrackScreen() {
    val ctx = LocalContext.current
    val rev = Store.rev                                     // bump() after every write re-reads these
    val rows = remember(rev) { Store.db.weights() }
    val avg = remember(rev, rows) { Store.db.weightAvg(rows) }

    var date by rememberSaveable { mutableStateOf(today()) }
    val saved = remember(rev, date) { Store.db.weightOn(date) }
    var kgv by remember(date) {
        mutableStateOf(saved?.kg ?: rows.lastOrNull()?.kg ?: Store.profile.startWeight)
    }
    var waistv by remember(date) { mutableDoubleStateOf(saved?.waist ?: 0.0) }
    var note by remember { mutableStateOf<String?>(null) }
    var delDate by remember { mutableStateOf<String?>(null) }

    Column(
        Modifier
            .fillMaxSize()
            .background(Bg0)
            .verticalScroll(rememberScrollState())
            .systemBarsPadding()
            .padding(horizontal = 16.dp)
            .padding(bottom = 30.dp)
    ) {
        Text("المتابعة", style = H1)
        Spacer(Modifier.height(12.dp))

        // purely visual: "الصور" jumps to its own page instead of switching content
        SegRow(listOf("الوزن", "الصور"), 0, { i ->
            if (i == 1) Store.push(Screen.Photos)
        }, Modifier.fillMaxWidth())
        Spacer(Modifier.height(14.dp))

        val cur = rows.lastOrNull()?.kg
        val delta = cur?.let { it - Store.profile.startWeight }
        val lastWaist = rows.lastOrNull { it.waist != null }?.waist ?: 90.0
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            StatBox("الحالي", cur?.let { d1(it) } ?: "—", color = Blue, sub = KG, mod = Modifier.weight(1f))
            StatBox(
                "من أول",
                delta?.let { (if (it > 0) "+" else "") + d1(it) } ?: "—",
                color = if (delta == null || delta <= 0.0) Green else Amber,
                sub = "من ${d1(Store.profile.startWeight)} $KG",
                mod = Modifier.weight(1f)
            )
            StatBox(
                "المتوسط 7 أيام",
                avg.lastOrNull()?.second?.let { d1(it) } ?: "—",
                color = Green, sub = KG, mod = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(14.dp))
        Card(title = "تغيّر الوزن") {
            if (rows.isEmpty()) {
                Empty("سجّل أول وزن ليظهر الرسم")
            } else {
                LineChart(
                    pts = rows.map { Pt(dayAxisX(it.date), it.kg, dateNice(it.date)) },
                    avg = avg.map { Pt(dayAxisX(it.first), it.second, dateNice(it.first)) },
                    color = Blue,
                    avgColor = Green,
                    height = 220.dp,
                    onTap = { p -> note = "${p.label} — ${d1(p.y)} $KG" }
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    ChartLegend("الوزن", Blue)
                    ChartLegend("متوسط 7 أيام", Green)
                }
                note?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(it, color = Txt, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        Card(title = if (saved != null) "تعديل وزن اليوم" else "سجّل وزن") {
            Stepper(
                value = kgv, onChange = { kgv = it }, step = 0.1,
                label = "الوزن", unit = KG, min = 40.0, max = 200.0
            )
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    if (waistv > 0) {
                        Stepper(
                            value = waistv, onChange = { waistv = it }, step = 0.5,
                            label = "الخصر (اختياري)", unit = CM, min = 50.0, max = 200.0
                        )
                    } else {
                        Column {
                            Text("الخصر (اختياري)", style = Small, modifier = Modifier.padding(bottom = 6.dp))
                            Box(
                                Modifier
                                    .clip(ShapePill)
                                    .background(Green.copy(alpha = 0.15f))
                                    .clickable { waistv = lastWaist }
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                            ) { IcoText(GIcon.Plus, "ضيف قياس", Green, 13, gap = 6.dp) }
                        }
                    }
                }
                // the stepper is clamped to 50..200, so 0 is the only "مش متسجل" state
                if (waistv > 0) {
                    Spacer(Modifier.width(8.dp))
                    Pill("امسح", Red) { waistv = 0.0 }
                }
            }
            Spacer(Modifier.height(14.dp))
            WeighDateRow("التاريخ", date, ctx) { date = it }
            Spacer(Modifier.height(14.dp))
            BigButton(if (saved != null) "حدّث" else "سجّل", {
                Store.db.addWeight(date, kgv, if (waistv > 0) waistv else null)
                Store.bump()
            })
        }

        Spacer(Modifier.height(18.dp))
        SectionLabel("آخر 20 تسجيلة")
        Spacer(Modifier.height(10.dp))
        val hist = rows.takeLast(20).reversed()
        if (hist.isEmpty()) Empty("لسه مفيش تسجيلات")
        hist.forEach { w ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .clip(ShapeBtn)
                    .background(Bg2)
                    .clickable { delDate = w.date }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(dateNice(w.date), color = Txt, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Text(DOW[(dayOfWeek(w.date) - 1).coerceIn(0, 6)], style = Tiny)
                }
                w.waist?.let { wa ->
                    Text("خصر ${d1(wa)}", color = Dim, fontSize = 13.sp, modifier = Modifier.padding(end = 12.dp))
                }
                Text("${d1(w.kg)} $KG", color = Blue, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
        }
    }

    delDate?.let { d ->
        val w = Store.db.weightOn(d)
        ConfirmSheet(
            title = "مسح التسجيلة",
            msg = "${dateNice(d)}${if (w != null) " · ${d1(w.kg)} $KG" else ""}. هتتسحل من السجل.",
            yes = "امسح",
            onYes = { Store.db.deleteWeight(d); delDate = null; Store.bump() },
            onNo = { delDate = null }
        )
    }
}

private fun dayAxisX(s: String): Double = (dateOf(s)?.time ?: 0L) / 86400000.0

@Composable
private fun ChartLegend(t: String, c: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(9.dp).clip(CircleShape).background(c))
        Spacer(Modifier.width(6.dp))
        Text(t, color = Sub, fontSize = 12.sp)
    }
}

/** pickDate is @Composable, so it is fired once from composition through a one-shot flag */
@Composable
private fun WeighDateRow(label: String, date: String, ctx: Context, onPick: (String) -> Unit) {
    var askDate by remember { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(ShapeBtn)
            .background(Bg2)
            .border(BorderStroke(1.dp, Line), ShapeBtn)
            .clickable { askDate = true }
            .padding(horizontal = 14.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = Small, modifier = Modifier.weight(1f))
        Text(dateNice(date), color = Txt, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.width(8.dp))
        Text("تغيير", color = Blue, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
    if (askDate) {
        askDate = false
        pickDate(ctx, date, onPick)
    }
}
