package com.adham.tamreen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// ═══════════════════════════════════════ history tab ═══════════════════════════════════════

private val HS_DAY_COLORS = mapOf("A" to Blue, "B" to Green, "C" to Amber, "D" to Purple)
private val HS_EQUIP_AR = mapOf(
    "barbell" to "بار", "dumbbell" to "دمبل", "cable" to "كابل",
    "machine" to "ماكينة", "body" to "جسم", "band" to "حزام المقاومة",
    "smith" to "سميث", "kettlebell" to "كيتل بيل"
)
private val HS_HHMM = SimpleDateFormat("HH:mm", Locale.US)
private const val HS_WO_CAP = 60
private const val HS_EX_CAP = 40

@Composable
fun HistoryScreen() {
    val rev = Store.rev
    val db = Store.db

    var anchor by remember { mutableStateOf(HsThisMonth()) }
    var sel by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }

    // one pass over the workout table feeds the calendar marks + every list below
    val wos = remember(rev) { db.allWorkouts() }
    val marks = remember(rev) { wos.map { it.date }.toHashSet() }
    val setCounts = remember(rev) { wos.take(HS_WO_CAP).associate { it.id to db.setsOfWorkout(it.id).size } }
    val exs = remember(rev) { db.exercises() }
    val bests = remember(rev) { exs.associate { it.id to db.best(it.id) } }
    val streak = remember(rev) { db.weekStreak() }
    val dayNm = remember(rev) { DAY_ORDER.associateWith { Store.dayName(it) } }

    Column(
        Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 10.dp)) {
            Text("السجل", style = H1, modifier = Modifier.weight(1f))
            if (streak > 0) Box(
                Modifier
                    .clip(ShapePill)
                    .background(Green.copy(alpha = 0.15f))
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            ) { IcoText(GIcon.Flame, "$streak أسبوع", Green, 12, gap = 6.dp) }
        }
        Spacer(Modifier.height(12.dp))

        // ---------------------------------------------------------------- calendar
        Card(title = "أيام التمرين", accent = Blue) {
            MonthGrid(
                anchor = anchor,
                sel = sel,
                marks = marks,
                todayStr = today(),
                onPick = { d ->
                    sel = d
                    if (marks.contains(d)) Store.push(Screen.DayDetail(d))
                },
                onShift = { delta ->
                    val a = anchor
                    var m = a.second + delta
                    var y = a.first
                    while (m < 0) { m += 12; y-- }
                    while (m > 11) { m -= 12; y++ }
                    anchor = y to m
                }
            )
            val s = sel
            if (s != null && !marks.contains(s)) {
                Spacer(Modifier.height(8.dp))
                Text("${dateNice(s)} مفيهوش تمرين مسجل", style = Small)
            }
            Spacer(Modifier.height(6.dp))
        }
        Spacer(Modifier.height(14.dp))

        // ---------------------------------------------------------------- month stats
        val (from, to) = HsMonthBounds(anchor)
        val month = wos.filter { it.date >= from && it.date <= to }
        val vol = month.sumOf { it.volume }
        val longest = month.maxOfOrNull { it.durSec } ?: 0
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatBox("تمارين الشهر", month.size.toString(), Blue, sub = MON[anchor.second], mod = Modifier.weight(1f))
            StatBox("حجم الشغل", d1(vol), Green, sub = KG, mod = Modifier.weight(1f))
            StatBox("أطول مدة", if (longest > 0) durText(longest) else "—", Amber, mod = Modifier.weight(1f))
        }
        Spacer(Modifier.height(20.dp))

        // ---------------------------------------------------------------- workouts
        SectionLabel("كل التمارين")
        Spacer(Modifier.height(10.dp))
        if (wos.isEmpty()) {
            Empty("لسه مفيش أي جلسة مسجلة")
        } else {
            wos.take(HS_WO_CAP).forEach { w ->
                HsWoRow(w, dayNm[w.dayCode] ?: "", setCounts[w.id] ?: 0) {
                    Store.push(Screen.DayDetail(w.date))
                }
                Spacer(Modifier.height(8.dp))
            }
            if (wos.size > HS_WO_CAP) {
                Text("وابقي ${wos.size - HS_WO_CAP} جلسة أقدم مخفية — اختار اليوم من التقويم", style = Tiny)
            }
        }
        Spacer(Modifier.height(20.dp))

        // ---------------------------------------------------------------- exercises
        SectionLabel("تمارين")
        Spacer(Modifier.height(10.dp))
        Field(query, { query = it }, "دوّر بالإنجليزي", height = 52.dp)
        Spacer(Modifier.height(12.dp))
        val q = query.trim().lowercase(Locale.US)
        val named = ArrayList<Exercise>()
        val seen = HashSet<String>()
        for (e in exs) {
            if (!matchesQuery(e.name, q)) continue
            if (seen.add(e.name)) named.add(e)
        }
        Card(title = "التمارين (${named.size})", accent = Green) {
            if (named.isEmpty()) {
                Text("مفيش نتيجة للبحث ده", style = Small)
            } else {
                named.take(HS_EX_CAP).forEach { e ->
                    HsExRow(e, bests[e.id]) { Store.push(Screen.ExChart(e.id)) }
                    Spacer(Modifier.height(10.dp))
                }
                if (named.size > HS_EX_CAP) {
                    Text("عايز الباقي؟ كمّل البحث", style = Tiny)
                }
            }
        }
        Spacer(Modifier.height(20.dp))

        // ---------------------------------------------------------------- PR board
        val prs = ArrayList<Pair<Exercise, Best>>()
        for (e in exs) bests[e.id]?.let { prs.add(e to it) }
        prs.sortByDescending { it.second.volume }
        Card(title = "أفضل الأرقام", accent = Purple) {
            if (prs.isEmpty()) {
                Text("سجّل أول مجموعة عشان تظهر أرقامك", style = Small)
            } else {
                prs.take(8).forEachIndexed { i, p ->
                    HsPrRow(i + 1, p.first, p.second) { Store.push(Screen.ExChart(p.first.id)) }
                    if (i < minOf(prs.size, 8) - 1) Spacer(Modifier.height(10.dp))
                }
            }
        }
        Spacer(Modifier.height(30.dp))
    }
}

// ---------------------------------------------------------------- history rows

@Composable
private fun HsWoRow(w: Workout, name: String, setsN: Int, onClick: () -> Unit) {
    val col = HsDayColor(w.dayCode)
    Row(
        Modifier.fillMaxWidth().clip(ShapeCard).background(Bg1).clickable { onClick() }
            .heightIn(min = 64.dp).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Pill(w.dayCode, col, filled = true, size = 13)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(dateNice(w.date), style = H3)
            Text(
                name.ifEmpty { "يوم ${w.dayCode}" } + " · " + DOW[dayOfWeek(w.date) - 1],
                style = Small, modifier = Modifier.padding(top = 2.dp)
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            if (w.endTs <= 0L) Text("لسه مفتوحة", color = Amber, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            else Text(d1(w.volume) + " $KG", color = Green, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(
                if (w.durSec > 0) "${durText(w.durSec)} · $setsN مجموعة" else "$setsN مجموعة",
                style = Tiny, modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

@Composable
private fun HsExRow(e: Exercise, b: Best?, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(ShapeBtn).background(Bg2).clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(e.nameAr, color = Txt, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text("${e.groupAr} · يوم ${e.dayCode}", style = Tiny, modifier = Modifier.padding(top = 3.dp))
        }
        if (b == null) {
            Text("مفيش بيانات", style = Small)
        } else {
            Column(horizontalAlignment = Alignment.End) {
                Text(HsTopSet(e, b), color = Blue, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(dateNice(b.date), style = Tiny, modifier = Modifier.padding(top = 3.dp))
            }
        }
    }
}

@Composable
private fun HsPrRow(rank: Int, e: Exercise, b: Best, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(ShapeBtn).background(Bg2).clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("$rank", color = if (rank == 1) Amber else Dim, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(e.nameAr, color = Txt, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text("${e.groupAr} · ${dateNice(b.date)}", style = Tiny, modifier = Modifier.padding(top = 3.dp))
        }
        Text("${d1(b.volume)} $KG", color = Green, fontSize = 17.sp, fontWeight = FontWeight.Bold)
    }
}

// ══════════════════════════════════════ day detail ══════════════════════════════════════

private data class HsDayData(
    val wos: List<Workout>,
    val sets: Map<Long, List<SetRow>>,
    val exMap: Map<Long, Exercise>
)

@Composable
fun DayDetailPage(date: String) {
    val rev = Store.rev
    val db = Store.db

    val data = remember(rev) {
        val ws = db.workoutsOn(date)
        HsDayData(ws, ws.associate { it.id to db.setsOfWorkout(it.id) },
            db.exercises(includeArchived = true).associateBy { it.id })
    }
    val bw = remember(rev) { db.weightOn(date) }
    val protein = remember(rev) { db.foodLogs(date).sumOf { it.protein } }
    var delId by remember { mutableStateOf(-1L) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        Text("${dateNice(date)} · ${DOW[dayOfWeek(date) - 1]}", style = H2)
        Spacer(Modifier.height(14.dp))

        if (data.wos.isEmpty()) {
            Empty("مفيش تمرين مسجل في اليوم ده")
        }
        data.wos.forEach { w ->
            val wSets = data.sets[w.id] ?: emptyList()
            Card(
                title = "${w.dayCode} · ${Store.dayName(w.dayCode).ifEmpty { "يوم ${w.dayCode}" }}",
                accent = HsDayColor(w.dayCode),
                action = {
                    Box(
                        Modifier.size(40.dp).clip(CircleShape).background(Red.copy(alpha = 0.15f))
                            .clickable { delId = w.id }, Alignment.Center
                    ) { Ico(GIcon.Trash, Modifier.size(18.dp), Red) }
                }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(HsTime(w.startTs), color = Sub, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Ico(GIcon.ArrowR, Modifier.padding(horizontal = 6.dp).size(14.dp), Dim)
                    Text(if (w.endTs > 0L) HsTime(w.endTs) else "لسه مفتوحة", color = Sub, fontSize = 14.sp)
                    Spacer(Modifier.weight(1f))
                    if (w.durSec > 0) Pill(durText(w.durSec), Blue, size = 12)
                    Spacer(Modifier.width(6.dp))
                    Pill(d1(w.volume) + " $KG", Green, size = 12)
                }
                Spacer(Modifier.height(14.dp))

                if (wSets.isEmpty()) {
                    Text("مفيش مجموعات مسجلة في الجلسة دي", style = Small)
                } else {
                    val byEx = LinkedHashMap<Pair<Long, Long>, MutableList<SetRow>>()
                    for (s in wSets) byEx.getOrPut(s.exerciseId to s.vrid) { ArrayList() }.add(s)
                    var first = true
                    for ((key, rows) in byEx) {
                        if (!first) Spacer(Modifier.height(12.dp))
                        first = false
                        val (exId, vrid) = key
                        val e = data.exMap[exId]
                        val vName = if (vrid > 0L) arEx(db.variant(vrid)?.name ?: "") else null
                        Row(
                            Modifier.fillMaxWidth().clickable { Store.push(Screen.ExChart(exId, vrid)) },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                vName ?: e?.nameAr ?: "تمرين متحذف",
                                color = Txt, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            if (vName != null && e != null && vName != e.nameAr) {
                                Text(e.nameAr, color = Dim, fontSize = 12.sp, modifier = Modifier.padding(end = 8.dp))
                            }
                            Text("${rows.size} مجموعة", style = Tiny)
                        }
                        Spacer(Modifier.height(6.dp))
                        HsSetChips(rows.sortedBy { it.setNo }, e)
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }

        if (bw != null || protein > 0.0) {
            SectionLabel("نفس اليوم")
            Spacer(Modifier.height(10.dp))
            Card(accent = Green) {
                if (bw != null) Text("وزن الجسم: ${d1(bw.kg)} $KG", color = Txt, fontSize = 16.sp)
                if (bw != null && protein > 0.0) Spacer(Modifier.height(8.dp))
                if (protein > 0.0) Text("بروتين اليوم: ${d1(protein)} g", color = Txt, fontSize = 16.sp)
            }
            Spacer(Modifier.height(14.dp))
        }
        Spacer(Modifier.height(24.dp))
    }

    if (delId > 0L) {
        val id = delId
        ConfirmSheet(
            title = "امسح التمرين ده؟",
            msg = "الجلسة دي هتتمسح مع كل المجموعات المسجلة جواها، وده مش هيرجع تاني.",
            yes = "امسح الجلسة",
            onYes = {
                db.deleteWorkout(id)
                delId = -1L
                if (db.workoutsOn(date).isEmpty()) Store.pop() else Store.bump()
            },
            onNo = { delId = -1L }
        )
    }
}

@Composable
private fun HsSetChips(sets: List<SetRow>, ex: Exercise?) {
    val col = when {
        ex == null -> Blue
        ex.isHold -> Amber
        ex.isCardio -> Green
        else -> Blue
    }
    sets.chunked(4).forEach { grp ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            grp.forEach { Pill(HsSetTxt(ex, it), col, size = 13) }
        }
    }
}

private fun HsSetTxt(ex: Exercise?, s: SetRow): String = when {
    ex != null && ex.isHold -> "${if (s.sec > 0) s.sec else s.reps} ث"
    ex != null && ex.isCardio -> "${if (s.reps > 0) s.reps else s.sec / 60} د"
    else -> "${d1(s.weight)}×${s.reps}"
}

/** top set shown as "70×8"; holds and cardio keep their own unit */
private fun HsTopSet(ex: Exercise?, b: Best): String = when {
    ex != null && ex.isHold -> "${b.reps} ث"
    ex != null && ex.isCardio -> "${b.reps} د"
    else -> "${d1(b.weight)}×${b.reps}"
}

private fun HsTime(ts: Long): String {
    if (ts <= 0L) return "—"
    val c = Calendar.getInstance().apply { timeInMillis = ts }
    return HS_HHMM.format(Date(c.timeInMillis))
}

private fun HsThisMonth(): Pair<Int, Int> {
    val c = Calendar.getInstance()
    return c.get(Calendar.YEAR) to c.get(Calendar.MONTH)
}

private fun HsMonthBounds(a: Pair<Int, Int>): Pair<String, String> {
    val c = Calendar.getInstance().apply { set(a.first, a.second, 1) }
    val last = c.getActualMaximum(Calendar.DAY_OF_MONTH)
    val f = String.format(Locale.US, "%04d-%02d-01", a.first, a.second + 1)
    val t = String.format(Locale.US, "%04d-%02d-%02d", a.first, a.second + 1, last)
    return f to t
}

private fun HsDayColor(code: String): Color = HS_DAY_COLORS[code] ?: Blue

// ═══════════════════════════════════════ exercise chart ═══════════════════════════════════

private data class HsExData(
    val ex: Exercise?,
    val series: List<Triple<String, Double, Int>>,
    val byDate: Map<String, List<SetRow>>,
    val top: Best?
)

@Composable
fun ExChartPage(exId: Long, vridIn: Long = -1L) {
    val rev = Store.rev
    val db = Store.db
    var metric by remember { mutableStateOf(0) }
    var vrid by remember { mutableStateOf(vridIn) }
    val vlist = remember(exId) { db.variants(db.exercise(exId)?.slot ?: "") }

    val d = remember(rev, vrid) {
        val e = db.exercise(exId)
        val dates = db.allWorkouts().associate { it.id to it.date }
        val rows = db.setsOfExercise(exId, vrid).groupBy { dates[it.workoutId] ?: "—" }
            .mapValues { ent -> ent.value.sortedBy { it.setNo } }
        HsExData(e, db.exerciseSeries(exId, vrid), rows, if (e == null) null else db.best(exId, -1, vrid))
    }

    val ex = d.ex
    if (ex == null) {
        Column(Modifier.fillMaxSize().padding(16.dp)) { Empty("التمرين ده مش موجود") }
        return
    }

    val countByDate = d.byDate.mapValues { it.value.size.toDouble() }
    val first = d.series.firstOrNull()?.first
    val pts = d.series.map { row ->
        val dt = row.first
        val v = when (metric) {
            0 -> row.second * row.third
            1 -> row.second
            else -> countByDate[dt] ?: 0.0
        }
        Pt(
            x = if (first == null) 0.0 else daysBetween(first, dt).toDouble(),
            y = v,
            label = dateNice(dt)
        )
    }
    val fmtF: (Double) -> String = when (metric) {
        2 -> { v -> v.toInt().toString() }
        else -> { v -> d1(v) + " $KG" }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        // ---------------------------------------------------------------- header
        Card(title = null, accent = HsDayColor(ex.dayCode)) {
            val sel = if (vrid >= 0L) db.variant(vrid) else null
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(arEx(sel?.name ?: ex.name), style = H2, modifier = Modifier.weight(1f))
                Pill("يوم ${ex.dayCode} · ${Store.dayName(ex.dayCode)}", HsDayColor(ex.dayCode), size = 11)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                if (sel == null) "${ex.groupAr} · كل الأدوات اللي اتسجلت للتمرين ده"
                else "${MUSCLE_GROUP_AR[sel.muscle] ?: sel.muscle} · ${HS_EQUIP_AR[sel.equip] ?: sel.equip}",
                style = Small
            )
            if (vlist.size > 1) {
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Pill("كل الأدوات", Blue, filled = vrid < 0L, size = 12, onClick = { vrid = -1L })
                    vlist.forEach { v ->
                        Pill(v.nameAr, Blue, filled = vrid == v.id, size = 12) { vrid = v.id }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            val top = d.top
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatBox("المستهدف", HsTarget(ex), Blue, mod = Modifier.weight(1f))
                StatBox(
                    "أفضل شوط", if (top == null) "—" else d1(top.volume), Green,
                    sub = if (top == null) KG else "${d1(top.weight)}×${top.reps} $KG",
                    mod = Modifier.weight(1f)
                )
                StatBox("جلسات", d.series.size.toString(), Amber, mod = Modifier.weight(1f))
            }
            top?.let {
                Spacer(Modifier.height(12.dp))
                Text(
                    "أفضل شوط: ${HsTopSet(ex, it)} = ${d1(it.volume)} $KG · ${dateNice(it.date)}",
                    color = Green, fontSize = 15.sp, fontWeight = FontWeight.Bold
                )
            }
        }
        Spacer(Modifier.height(14.dp))

        // ---------------------------------------------------------------- chart
        Card(title = "المنحنى", accent = Purple) {
            SegRow(listOf("الحجم", "الوزن", "عدد المجموعات"), metric, { metric = it })
            Spacer(Modifier.height(14.dp))
            LineChart(pts = pts, showDots = true, height = 240.dp, fmt = fmtF, onTap = { it })
            if (pts.isEmpty()) {
                Text(
                    if (vrid >= 0L) "مفيش مجموعات متسجلة على الأداة دي بعد"
                    else "مفيش ولا مجموعة مسجلة على التمرين ده",
                    style = Small
                )
            } else if (pts.size < 2) {
                Text("سجّل جلسة تانية عشان تشوف منحنى", style = Small)
            } else {
                val best = pts.maxByOrNull { it.y }
                if (best != null) Text("أعلى نقطة: ${best.label} · ${fmtF(best.y)}", style = Small)
            }
        }
        Spacer(Modifier.height(20.dp))

        // ---------------------------------------------------------------- sessions
        SectionLabel("كل Sessions")
        Spacer(Modifier.height(10.dp))
        if (d.byDate.isEmpty()) {
            Empty("مفيش مجموعات مسجلة على التمرين ده")
        } else {
            d.byDate.keys.sortedDescending().forEach { dt ->
                val rows = d.byDate[dt] ?: emptyList()
                Column(
                    Modifier.fillMaxWidth().clip(ShapeCard).background(Bg1).padding(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (dt == "—") "جلسة مفتوحة" else dateNice(dt),
                            color = Txt, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        Text("${rows.size} مجموعة", style = Tiny)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        rows.joinToString("  ·  ") { HsSetTxt(ex, it) },
                        color = Sub, fontSize = 14.sp
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
        }
        Spacer(Modifier.height(28.dp))
    }
}

private fun HsTarget(ex: Exercise): String = when {
    ex.isHold -> "${ex.sets} × ${ex.reps} ث"
    ex.isCardio -> "${ex.sets} × ${ex.reps} د"
    else -> "${ex.sets} × ${ex.reps}"
}
