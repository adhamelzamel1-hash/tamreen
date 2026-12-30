package com.adham.tamreen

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun FoodScreen() {
    val rev = Store.rev
    val ctx = LocalContext.current
    val profile = Store.profile
    val target = profile.targetProtein
    val now = today()
    var sel by remember { mutableStateOf(now) }
    var showAdd by remember { mutableStateOf(false) }
    var delLog by remember { mutableStateOf<FoodLog?>(null) }
    // pickDate is @Composable, so a click can only raise a flag and the call happens in body
    var picking by remember { mutableStateOf(false) }

    val logs = remember(rev, sel) { Store.db.foodLogs(sel) }
    val quick = remember(rev) { Store.db.foods(quickOnly = true) }
    val week = remember(rev, sel) { foodWeekBars(Store.db.foodLogsRange(plusDays(sel, -6), sel), sel) }
    val got = logs.sumOf { it.protein }
    val kcal = logs.sumOf { it.kcal }
    val left = target - got
    val pct = if (target > 0) (got / target).toFloat() else 0f
    val avg7 = week.sumOf { it.second } / 7.0

    Column(
        Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 30.dp)
    ) {
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if (sel == now) "بروتين النهاردة" else "بروتين ${dateNice(sel)}", style = H2)
                Text("${logs.size} وجبة · ${d1(kcal)} $KCAL", style = Small, modifier = Modifier.padding(top = 3.dp))
            }
            Pill("النهاردة", if (sel == now) Green else Blue, filled = sel == now) { sel = now }
            Spacer(Modifier.width(8.dp))
            Pill(foodDateShort(sel), Dim) { picking = true }
        }

        Spacer(Modifier.height(16.dp))
        Box(Modifier.fillMaxWidth(), Alignment.Center) {
            Ring(pct = pct, color = Green, size = 156.dp) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(d1(got), style = BigNum)
                    Text("/ ${d1(target)} $GR بروتين", style = Small)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        if (left <= 0.0) "خلصت ✅" else "فاضل ${d1(left)} $GR",
                        color = if (left <= 0.0) Green else Amber,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatBox(
                "السعرات", d1(kcal), color = if (kcal > profile.targetKcal) Amber else Txt,
                sub = "لسه ${d1((profile.targetKcal - kcal).coerceAtLeast(0.0))} $KCAL", mod = Modifier.weight(1f)
            )
            StatBox("متوسط 7 أيام", "${d1(avg7)} $GR", sub = "من ${d1(target)} $GR", mod = Modifier.weight(1f))
        }

        Spacer(Modifier.height(20.dp))
        SectionLabel("أزرار سريعة")
        Spacer(Modifier.height(10.dp))
        if (quick.isEmpty()) Text("ضيف أكلة جديدة عشان تظهر هنا", style = Small)
        quick.chunked(2).forEach { rowFoods ->
            Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                rowFoods.forEach { f ->
                    FoodQuickCard(f, Modifier.weight(1f)) {
                        Store.db.logFood(sel, f.id, f.nameAr, f.protein, f.kcal)
                        Store.bump()
                    }
                }
                if (rowFoods.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(4.dp))
        GhostButton("ضيف أكلة", onClick = { showAdd = true }, color = Green)

        Spacer(Modifier.height(20.dp))
        SectionLabel("اليوم")
        Spacer(Modifier.height(8.dp))
        if (logs.isEmpty()) Empty("لسه مسجلتش حاجة في اليوم ده")
        logs.forEach { lg ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .clip(ShapeCard)
                    .background(Bg1)
                    .border(BorderStroke(1.dp, Line), ShapeCard)
                    .clickable { delLog = lg }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(lg.nameAr, style = H3, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${d1(lg.kcal)} $KCAL", style = Tiny, modifier = Modifier.padding(top = 2.dp))
                }
                Text("${d1(lg.protein)} $GR", color = Green, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(10.dp))
                Text("امسح", color = Red, fontSize = 12.sp)
            }
        }

        Spacer(Modifier.height(16.dp))
        Card(title = "آخر 7 أيام", accent = Green) {
            BarsChart(vals = week, target = target, color = Green)
            Spacer(Modifier.height(8.dp))
            Text("${week.count { it.second >= target && target > 0 }} من 7 أيام وصلت للهدف", style = Small)
        }

        Spacer(Modifier.height(16.dp))
        GhostButton("سجل الأكل كامل", onClick = { Store.push(Screen.FoodHistory) })
    }

    if (picking) {
        picking = false
        pickDate(ctx, sel) { sel = it }
    }

    if (showAdd) {
        Sheet(onDismiss = { showAdd = false }, title = "ضيف أكلة") {
            var nm by remember { mutableStateOf("") }
            var pro by remember { mutableStateOf(30.0) }
            var kc by remember { mutableStateOf(200.0) }
            var isQ by remember { mutableStateOf(true) }
            Field(nm, onChange = { nm = it }, label = "اسم الأكلة")
            Spacer(Modifier.height(14.dp))
            Stepper(pro, onChange = { pro = it }, step = 5.0, label = "بروتين", unit = GR, max = 400.0, decimals = 1)
            Spacer(Modifier.height(14.dp))
            Stepper(kc, onChange = { kc = it }, step = 10.0, label = "سعرات", unit = KCAL, max = 4000.0, decimals = 0)
            Spacer(Modifier.height(14.dp))
            SwitchRow("يظهر في الأزرار السريعة", isQ, onChange = { isQ = it })
            Spacer(Modifier.height(18.dp))
            val name = nm.trim()
            BigButton(
                "ضيف وسجّل النهاردة",
                onClick = {
                    val id = Store.db.addFood(name, pro, kc, isQ)
                    Store.db.logFood(sel, id, name, pro, kc)
                    Store.bump()
                    showAdd = false
                },
                color = Green,
                enabled = name.isNotEmpty()
            )
        }
    }

    delLog?.let { lg ->
        ConfirmSheet(
            title = "تمسح الوجبة دي؟",
            msg = "${lg.nameAr}\n${d1(lg.protein)} $GR بروتين · ${d1(lg.kcal)} $KCAL",
            onYes = {
                Store.db.deleteFoodLog(lg.id)
                Store.bump()
                delLog = null
            },
            onNo = { delLog = null }
        )
    }
}

@Composable
fun FoodHistoryPage() {
    val rev = Store.rev
    val profile = Store.profile
    val target = profile.targetProtein
    val now = today()
    val rows = remember(rev) { Store.db.foodLogsRange(plusDays(now, -29), now) }
    val byDay = rows.groupBy { it.date }
    val days = byDay.keys.sortedDescending()
    val hits = (0..29).count { (byDay[plusDays(now, -it)]?.sumOf { r -> r.protein } ?: 0.0) >= target }
    var openDay by remember { mutableStateOf<String?>(null) }

    Column(
        Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 30.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        Card(title = "آخر 7 أيام", accent = Green) {
            BarsChart(vals = foodWeekBars(rows, now), target = target, color = Green)
        }
        Spacer(Modifier.height(12.dp))
        Text("أيام وصلت للهدف: $hits من 30", color = Green, style = H3)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatBox(" أيام فيها سجل", days.size.toString(), sub = "من 30 يوم", mod = Modifier.weight(1f))
            StatBox(
                "متوسط البروتين",
                "${d1(if (days.isEmpty()) 0.0 else rows.sumOf { it.protein } / days.size)} $GR",
                sub = "الهدف ${d1(target)} $GR", mod = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(18.dp))
        SectionLabel("آخر 30 يوم")
        Spacer(Modifier.height(8.dp))
        if (days.isEmpty()) Empty("مفيش أي أكل متسجل في 30 يوم اللي فاتوا")
        days.forEach { d ->
            val list = byDay[d] ?: emptyList()
            val pro = list.sumOf { it.protein }
            val done = target > 0.0 && pro >= target
            val open = openDay == d
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .clip(ShapeCard)
                    .background(Bg1)
                    .border(BorderStroke(1.dp, if (done) Green.copy(alpha = 0.5f) else Line), ShapeCard)
                    .clickable { openDay = if (open) null else d }
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(dateNice(d), style = H3)
                        Text("${DOW[dayOfWeek(d) - 1]} · ${list.size} وجبة", style = Tiny, modifier = Modifier.padding(top = 2.dp))
                    }
                    Text("${d1(pro)} $GR", color = if (done) Green else Amber, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(8.dp))
                    Text("${d1(list.sumOf { it.kcal })} $KCAL", style = Small)
                }
                if (open) {
                    Spacer(Modifier.height(10.dp))
                    list.forEach { r ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(r.nameAr, color = Sub, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Text("${d1(r.protein)} $GR", color = Txt, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FoodQuickCard(f: Food, mod: Modifier = Modifier, onAdd: () -> Unit) {
    Column(
        mod
            .fillMaxWidth()
            .heightIn(min = 78.dp)
            .clip(ShapeCard)
            .background(Bg1)
            .border(BorderStroke(1.dp, Line), ShapeCard)
            .clickable { onAdd() }
            .padding(12.dp)
    ) {
        Text(f.nameAr, style = H3, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(5.dp))
        Text("${d1(f.protein)} $GR · ${d1(f.kcal)} $KCAL", style = Tiny)
        Spacer(Modifier.weight(1f))
        Text("+${d1(f.protein)} $GR", color = Green, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}

private fun foodWeekBars(rows: List<FoodLog>, anchor: String): List<Pair<String, Double>> {
    val from = plusDays(anchor, -6)
    return (0..6).map { i ->
        val d = plusDays(from, i)
        DOW_SHORT[dayOfWeek(d) - 1] to rows.filter { it.date == d }.sumOf { it.protein }
    }
}

private fun foodDateShort(s: String): String =
    if (s.length == 10) "${s.substring(8)}/${s.substring(5, 7)}" else s
