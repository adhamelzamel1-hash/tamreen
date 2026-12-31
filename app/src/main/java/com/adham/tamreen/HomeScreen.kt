package com.adham.tamreen

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun HomeScreen() {
    val rev = Store.rev
    val db = Store.db
    val p = Store.profile
    val ctx = LocalContext.current

    val day = db.nextDay()
    val pick = remember(rev) { mutableStateOf<String?>(null) }
    val targetDay = pick.value ?: day
    val exList = remember(rev, targetDay) { db.exercises(targetDay) }
    val lastOfDay = remember(rev, targetDay) { db.lastWorkout("day='$targetDay' AND end>0") }
    val openWo = remember(rev) { if (Store.openWorkout > 0) db.workout(Store.openWorkout) else null }
    val streak = remember(rev) { db.weekStreak() }
    val thisWeek = remember(rev) { db.workoutsRange(startOfWeek(today()), today()).count { it.endTs > 0 } }
    val lastWo = remember(rev) { db.lastWorkout("end>0") }
    val sinceLast = lastWo?.let { daysBetween(it.date, today()) }
    val rows = remember(rev) { db.weights() }
    val logs = remember(rev) { db.foodLogs(today()) }
    val got = logs.sumOf { it.protein }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .systemBarsPadding()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("تمرين", style = H1)
                Text(DOW[dayOfWeek(today()) - 1] + "  " + dateNice(today()), style = Small)
            }
            Box(
                Modifier
                    .size(48.dp)
                    .clip(ShapeBtn)
                    .background(Bg1)
                    .clickable { Store.tab = Tab.Settings },
                Alignment.Center
            ) { Ico(GIcon.Gear, Modifier.size(21.dp), Txt) }
        }
        Spacer(Modifier.height(14.dp))

        // ---- today's workout
        Card("تمرين النهاردة", Blue) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(BlueDim),
                    Alignment.Center
                ) {
                    Text(targetDay, color = Blue, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(Store.dayName(targetDay), style = H2)
                    Text(
                        "${exList.size} تمارين • " +
                            if (targetDay == day) "جاي في الدور" else "مختار يدوي",
                        style = Small
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DAY_ORDER.forEach { c ->
                    val on = c == targetDay
                    Box(
                        Modifier
                            .weight(1f)
                            .height(50.dp)
                            .clip(ShapeBtn)
                            .background(if (on) Blue else Bg2)
                            .clickable { pick.value = c },
                        Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(c, color = if (on) Color.White else Sub, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                            Text(Store.dayName(c), color = if (on) Color(0xFFDCE9FF) else Dim, fontSize = 10.sp)
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                exList.take(3).joinToString("  ·  ") { it.nameAr } + if (exList.size > 3) "  ·  +${exList.size - 3}" else "",
                style = Tiny, maxLines = 2
            )
            Spacer(Modifier.height(12.dp))
            if (lastOfDay != null) {
                Text("آخر مرة يوم ${lastOfDay.dayCode}: ${d1(lastOfDay.volume)} $KG حجم • ${durText(lastOfDay.durSec)}",
                    style = Small)
                Spacer(Modifier.height(12.dp))
            }
            if (openWo != null) {
                BigButton("كمّل تمرين يوم ${openWo.dayCode}", { Store.tab = Tab.Workout }, Green)
                Spacer(Modifier.height(10.dp))
                GhostButton("ابدأ يوم $targetDay من الأول", {
                    val id = db.startWorkout(targetDay)
                    Store.openWorkout = id
                    Store.bump()
                    Store.tab = Tab.Workout
                }, Sub)
            } else {
                BigButton("ابدأ تمرين يوم $targetDay", {
                    val id = db.startWorkout(targetDay)
                    Store.openWorkout = id
                    Store.bump()
                    Store.tab = Tab.Workout
                })
            }
        }

        Spacer(Modifier.height(12.dp))

        // ---- streak / volume
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatBox("سلسلة الأسابيع", "$streak", Amber, if (streak > 0) "أسابيع فيها تمرين" else "ابدأ النهاردة", Modifier.weight(1f))
            StatBox("تمارين الأسبوع", "$thisWeek", Green, "من 4 مخطط", Modifier.weight(1f))
            StatBox(
                "آخر تمرين",
                when {
                    lastWo == null -> "—"
                    sinceLast == 0 -> "النهاردة"
                    sinceLast == 1 -> "أمبارح"
                    else -> "$sinceLast يوم"
                },
                Blue, lastWo?.let { "يوم ${it.dayCode}" } ?: "لسه مفيش", Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(12.dp))

        // ---- bodyweight
        Card("وزنك", Blue, action = { Pill("سجّل", Blue, onClick = { Store.tab = Tab.Track }) }) {
            if (rows.isEmpty()) {
                Empty("سجّل وزنك أول مرة")
            } else {
                val last = rows.last()
                val avg = db.weightAvg(rows)
                val delta = last.kg - p.startWeight
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(d1(last.kg), style = BigNum)
                    Text(" $KG", style = Small, modifier = Modifier.padding(bottom = 6.dp))
                    Spacer(Modifier.width(10.dp))
                    Pill(
                        (if (delta <= 0) "" else "+") + d1(delta) + " من البداية",
                        if (delta <= 0) Green else Amber
                    )
                }
                Spacer(Modifier.height(10.dp))
                LineChart(
                    pts = rows.map { Pt(xOf(it.date), it.kg, dateNice(it.date)) },
                    avg = avg.map { Pt(xOf(it.first), it.second, dateNice(it.first)) },
                    color = Blue, avgColor = Green, height = 96.dp, showDots = false,
                    fmt = { d1(it) }
                )
                Text("الخط الأخضر = متوسط 7 أيام", style = Tiny, modifier = Modifier.padding(top = 6.dp))
            }
        }

        Spacer(Modifier.height(12.dp))

        // ---- protein
        Card("بروتين النهاردة", Green, action = { Pill("الأكل", Green, onClick = { Store.tab = Tab.Food }) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Ring((got / p.targetProtein).toFloat(), Green, size = 116.dp) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(d1(got), style = BigNum)
                        Text("من ${d1(p.targetProtein)} g", style = Tiny)
                    }
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    val left = p.targetProtein - got
                    if (left <= 0) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Ico(GIcon.Check, Modifier.size(20.dp), Green, 1.3f)
                            Spacer(Modifier.width(8.dp))
                            Text("خلصت الهدف", color = Green, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Text("فاضل ${d1(left)} g", color = Txt, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("${logs.size} أكلة مسجلة", style = Small)
                    Spacer(Modifier.height(10.dp))
                    GhostButton(
                        "ضيف أكل", { Store.tab = Tab.Food }, Green, height = 50.dp,
                        mod = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        GhostButton("مكتبة التمارين والشرح", { Store.push(Screen.Library) }, Purple, height = 58.dp, icon = GIcon.Book)
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(p.gymName + " • " + p.gymHours, style = Tiny)
            Text("السعرات: ${d1(logs.sumOf { it.kcal })}/${d1(p.targetKcal)}", style = Tiny)
        }
        Spacer(Modifier.height(20.dp))
    }
}

/** epoch-day so the chart x axis keeps real time gaps between weigh-ins */
fun xOf(date: String): Double = (dateOf(date)?.time ?: 0L) / 86400000.0
