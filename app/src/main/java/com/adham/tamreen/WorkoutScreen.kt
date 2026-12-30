package com.adham.tamreen

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay

@Composable
fun WorkoutScreen() {
    val rev = Store.rev
    val db = Store.db
    val woId = Store.openWorkout
    val wo = remember(rev, woId) { if (woId > 0) db.workout(woId) else null }
    val doneId = Store.summaryWo
    if (doneId > 0L) {
        val sum = remember(doneId, rev) {
            db.workout(doneId)?.let {
                buildSummary(doneId, it, db.exercises(it.dayCode, includeArchived = true))
            }
        }
        StartPane()
        if (sum != null) SummarySheet(sum) {
            Store.summaryWo = -1L
            Store.tab = Tab.Home
            Store.bump()
        }
    } else if (wo == null || wo.endTs > 0) StartPane() else SessionPane(wo)
}

// ------------------------------------------------------------------ start pane
@Composable
private fun StartPane() {
    val rev = Store.rev
    val db = Store.db
    val next = db.nextDay()
    var chosen by remember(rev, next) { mutableStateOf(next) }
    val exList = remember(rev, chosen) { db.exercises(chosen) }
    val last = remember(rev, chosen) { db.lastWorkout("day='$chosen' AND end>0") }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .systemBarsPadding()
            .padding(16.dp)
    ) {
        Text("ابدأ تمرين", style = H1)
        Spacer(Modifier.height(4.dp))
        Text("الدور بيكمل أوتوماتيك A ← B ← C ← D", style = Small)
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DAY_ORDER.forEach { c ->
                val on = c == chosen
                Box(
                    Modifier
                        .weight(1f)
                        .height(64.dp)
                        .clip(ShapeBtn)
                        .background(if (on) Blue else Bg1)
                        .clickable { chosen = c },
                    Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(c, color = if (on) Color.White else Sub, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Text(Store.dayName(c), color = if (on) Color(0xFFDCE9FF) else Dim, fontSize = 11.sp)
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        if (last != null) {
            Card {
                Text("آخر مرة ليوم $chosen", style = Small)
                Spacer(Modifier.height(6.dp))
                Text(
                    "${dateNice(last.date)} • ${durText(last.durSec)} • ${d1(last.volume)} $KG حجم",
                    color = Txt, fontSize = 16.sp, fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(Modifier.height(14.dp))
        }
        BigButton("ابدأ يوم $chosen — ${exList.size} تمارين", {
            val id = Store.db.startWorkout(chosen)
            Store.openWorkout = id
            Store.bump()
        })
        Spacer(Modifier.height(12.dp))
        GhostButton("📖  مكتبة التمارين", { Store.push(Screen.Library) }, Purple, height = 56.dp)
        Spacer(Modifier.height(14.dp))
        Text("التمارين", style = H3)
        Spacer(Modifier.height(10.dp))
        exList.forEach { ex ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .clip(ShapeBtn)
                    .background(Bg1)
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(50.dp).clip(RoundedCornerShape(12.dp)).background(Bg2)) {
                    ExerciseArt(ex.name, 0, Modifier.fillMaxSize().padding(2.dp), Blue)
                }
                Spacer(Modifier.width(12.dp))
                Text(ex.nameAr, color = Txt, fontSize = 16.sp, modifier = Modifier.weight(1f))
                Text(setLabel(ex), color = Sub, fontSize = 14.sp)
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}

private fun setLabel(ex: Exercise): String = when {
    ex.isHold -> "${ex.sets}×${ex.reps} ث"
    ex.isCardio -> "${ex.reps} دقيقة"
    else -> "${ex.sets}×${ex.reps}"
}

// ------------------------------------------------------------------ live session
@Composable
private fun SessionPane(wo: Workout) {
    val rev = Store.rev
    val db = Store.db
    val ctx = LocalContext.current
    val exList = remember(rev, wo.id) { db.exercises(wo.dayCode) }
    val logged = remember(rev, wo.id) { db.setsOfWorkout(wo.id).groupBy { it.exerciseId } }

    var now by remember(wo.id) { mutableLongStateOf(System.currentTimeMillis()) }
    var acc by remember(wo.id) { mutableIntStateOf(wo.accSec) }
    var anchor by remember(wo.id) { mutableLongStateOf(System.currentTimeMillis()) }
    var onScreen by remember(wo.id) { mutableStateOf(true) }
    val life = LocalLifecycleOwner.current
    DisposableEffect(life, wo.id) {
        val obs = LifecycleEventObserver { _, ev ->
            when (ev) {
                Lifecycle.Event.ON_RESUME -> {
                    anchor = System.currentTimeMillis(); onScreen = true
                }
                Lifecycle.Event.ON_STOP -> {
                    onScreen = false
                    db.foldWorkout(wo.id, acc, System.currentTimeMillis())
                }
                else -> {}
            }
        }
        life.lifecycle.addObserver(obs)
        onDispose {
            life.lifecycle.removeObserver(obs)
            db.foldWorkout(wo.id, acc, System.currentTimeMillis())
        }
    }
    LaunchedEffect(wo.id, onScreen) {
        if (!onScreen) return@LaunchedEffect
        while (true) {
            val t = System.currentTimeMillis()
            now = t
            val d = ((t - anchor) / 1000L).toInt()
            if (d >= 1) {
                acc += d.coerceAtMost(IDLE_SEC)
                anchor = t
            }
            delay(500)
        }
    }

    val restEnd = RestTimer.endAt
    var doneBanner by remember(wo.id) { mutableStateOf(false) }
    var seenTick by remember(wo.id) { mutableIntStateOf(RestTimer.doneTick) }
    var fired by remember(wo.id, restEnd) { mutableStateOf(false) }
    val remain = ((restEnd - now) / 1000L).toInt()
    // fallback only: if the foreground service could not start, the open screen still alerts
    LaunchedEffect(now, restEnd) {
        if (restEnd > 0 && now > restEnd + 1500 && !fired) {
            fired = true
            Feedback.restOver(ctx, Store.profile.soundOn, Store.profile.vibrateOn)
            RestTimer.complete(ctx)
            doneBanner = true
        }
    }
    LaunchedEffect(RestTimer.doneTick) {
        if (RestTimer.doneTick > seenTick) {
            seenTick = RestTimer.doneTick
            doneBanner = true
            delay(4000)
            doneBanner = false
        }
    }

    var guideFor by remember(wo.id) { mutableStateOf<Exercise?>(null) }
    var variantFor by remember(wo.id) { mutableStateOf<Pair<Exercise, Boolean>?>(null) }
    var editing by remember(wo.id) { mutableStateOf<Pair<Exercise, Int>?>(null) }
    var askCancel by remember(wo.id) { mutableStateOf(false) }
    var askFinish by remember(wo.id) { mutableStateOf(false) }

    fun closeSession() {
        db.foldWorkout(wo.id, acc, System.currentTimeMillis())
        db.finishWorkout(wo.id)
        RestTimer.stop(ctx)
        Store.summaryWo = wo.id
        Store.openWorkout = -1L
        Store.bump()
    }

    val elapsed = acc
    val totalSets = exList.sumOf { if (it.isCardio) 1 else it.sets }
    val doneSets = logged.values.sumOf { it.size }

    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .systemBarsPadding()
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(BlueDim),
                    Alignment.Center
                ) { Text(wo.dayCode, color = Blue, fontSize = 21.sp, fontWeight = FontWeight.Bold) }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(Store.dayName(wo.dayCode), style = H2)
                    Text("$doneSets/$totalSets مجموعة • ${mmss(elapsed)}", style = Small)
                }
                Box(
                    Modifier
                        .size(48.dp)
                        .clip(ShapeBtn)
                        .background(Bg1)
                        .clickable { askCancel = true },
                    Alignment.Center
                ) { Text("✕", color = Dim, fontSize = 22.sp) }
            }
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(Bg2)
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(if (totalSets > 0) doneSets.toFloat() / totalSets else 0f)
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(Green)
                )
            }
            Spacer(Modifier.height(14.dp))

            exList.forEach { ex ->
                ExerciseCard(
                    wo, ex, logged[ex.id] ?: emptyList(),
                    anim = ex.id == RestTimer.exId && RestTimer.active,
                    onGuide = { guideFor = ex },
                    onSet = { no -> editing = ex to no },
                    onVariant = { suggest -> variantFor = ex to suggest }
                )
            }

            Spacer(Modifier.height(8.dp))
            BigButton("خلص التمرين ✓", { if (doneSets == 0) askFinish = true else closeSession() }, Green, height = 66.dp)
            Spacer(Modifier.height(16.dp))
        }

        if (RestTimer.active && remain > 0) {
            RestBar(remain, RestTimer.totalSec,
                onAdj = { d -> RestTimer.nudge(ctx, d) },
                onSkip = { RestTimer.stop(ctx) },
                onStop = { RestTimer.stop(ctx) })
        }
    }

    if (doneBanner) {
        Box(Modifier.fillMaxSize(), Alignment.BottomCenter) {
            Box(
                Modifier
                    .padding(bottom = 110.dp)
                    .clip(ShapePill)
                    .background(Green)
                    .padding(horizontal = 22.dp, vertical = 12.dp)
            ) { Text("يلا يا بطل 🔥  الراحة خلصت", color = Bg0, fontSize = 17.sp, fontWeight = FontWeight.Bold) }
        }
    }

    editing?.let { (ex, no) ->
        SetSheet(ex, no, wo.id, logged[ex.id] ?: emptyList(),
            onLog = { slot, kg, reps, sec, rest ->
                db.logSet(wo.id, ex.id, slot, kg, reps, sec, ex.variantId)
                db.foldWorkout(wo.id, acc, System.currentTimeMillis())
                if (rest) RestTimer.start(ctx, Store.restFor(ex), ex.id, ex.nameAr)
                editing = null
                Store.bump()
                Feedback.tap(ctx, Store.profile.vibrateOn)
            },
            onUnlog = {
                db.unlogSet(wo.id, ex.id, no)
                editing = null
                Store.bump()
            },
            onDismiss = { editing = null })
    }

    guideFor?.let { GuideSheet(it) { guideFor = null } }
    variantFor?.let { (ex, suggest) ->
        VariantSheet(ex, suggest, { vid ->
            db.setVariant(ex.id, vid)
            variantFor = null
            Store.bump()
            Feedback.tap(ctx, Store.profile.vibrateOn)
        }, { variantFor = null })
    }
    if (askCancel) {
        ConfirmSheet("الغي التمرين ده؟", "هيمسح كل المجموعات المسجلة في الجلسة دي.", yes = "امسح", onYes = {
            db.deleteWorkout(wo.id)
            RestTimer.stop(ctx)
            Store.openWorkout = -1L
            askCancel = false
            Store.bump()
            Store.tab = Tab.Home
        }, onNo = { askCancel = false })
    }
    if (askFinish) {
        ConfirmSheet(
            "لسه ما سجلتش أي مجموعة — تخلص برضه؟",
            "هيقفل يوم ${wo.dayCode} ويقدّم الدور لليوم اللي بعده، وهيتحسب تمرين فاضي في السجل.",
            yes = "تخلص", yesColor = Amber,
            onYes = { askFinish = false; closeSession() },
            onNo = { askFinish = false }
        )
    }
}

// ------------------------------------------------------------------ one exercise
@Composable
private fun ExerciseCard(
    wo: Workout,
    ex: Exercise,
    mine: List<SetRow>,
    anim: Boolean,
    onGuide: () -> Unit,
    onSet: (Int) -> Unit,
    onVariant: (Boolean) -> Unit
) {
    val db = Store.db
    val prev = remember(ex.id, ex.variantId) { db.lastSessionSets(ex.id, ex.variantId) }
    val hint = overloadHit(prev, ex)
    val best = remember(ex.id, ex.variantId, wo.id) { db.best(ex.id, wo.id, ex.variantId) }
    // the swap tag has to compare the variant row, not the Arabic label against the English one
    val slotDefault = remember(ex.id, ex.slot) { db.variants(ex.slot).firstOrNull() }
    val swapped = slotDefault != null && ex.variantId > 0 && ex.variantId != slotDefault.id
    val allDone = mine.size >= (if (ex.isCardio) 1 else ex.sets)

    Column(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .clip(ShapeCard)
            .background(if (allDone) GreenDim.copy(alpha = 0.45f) else Bg1)
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Bg2)
                    .clickable { onGuide() }
            ) {
                if (anim) {
                    ExerciseArtAnim(
                        ex.name, Modifier.fillMaxSize().padding(3.dp),
                        if (allDone) Green else Blue, cardio = ex.isCardio, still = ex.isHold
                    )
                } else {
                    ExerciseArt(ex.name, if (allDone) 1 else 0, Modifier.fillMaxSize().padding(3.dp), if (allDone) Green else Blue)
                }
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(3.dp)
                        .clip(CircleShape)
                        .background(Bg0.copy(alpha = 0.75f))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                ) { Text("؟", color = Sub, fontSize = 10.sp) }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(ex.nameAr, style = H3, modifier = Modifier.clickable { onGuide() })
                Spacer(Modifier.height(3.dp))
                if (swapped) {
                    Text("بدل مكان ${arEx(slotDefault!!.name)}", color = Purple, fontSize = 11.sp)
                    Spacer(Modifier.height(3.dp))
                }
                Text(setLabel(ex) + "  •  راحة ${Store.restFor(ex)} ث", style = Small)
            }
            Column(horizontalAlignment = Alignment.End) {
                if (best != null && best.volume > 0) {
                    Text("أفضل: ${d1(best.weight)}×${best.reps}", color = Dim, fontSize = 11.sp)
                }
                if (prev.isNotEmpty()) {
                    Text(
                        "آخر مرة: " + prev.take(3).joinToString(" ") { setTxt(ex, it) },
                        color = Sub, fontSize = 12.sp, maxLines = 1
                    )
                } else {
                    Text("أول مرة", color = Amber, fontSize = 12.sp)
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                Modifier
                    .weight(1.25f)
                    .height(46.dp)
                    .clip(ShapeBtn)
                    .background(Bg2)
                    .border2(Purple)
                    .clickable { onVariant(false) },
                Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(22.dp)) { EquipIcon(ex.equipKey, Modifier.fillMaxSize(), Purple) }
                    Spacer(Modifier.width(7.dp))
                    Text(
                        "الأداة: ${EQUIP_AR[ex.equipKey] ?: ex.equipKey} — بدّل",
                        color = Txt, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1
                    )
                }
            }
            Box(
                Modifier
                    .weight(1f)
                    .height(46.dp)
                    .clip(ShapeBtn)
                    .background(Amber.copy(alpha = 0.14f))
                    .border2(Amber)
                    .clickable { onVariant(true) },
                Alignment.Center
            ) { Text("الجهاز متحجز؟", color = Amber, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
        }

        if (hint) {
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Pill("+2.5 $KG", Amber, filled = true, size = 13)
                Spacer(Modifier.width(8.dp))
                Text("حققت كل التكرارات المرة دي — زوّد الشغل", color = Amber, fontSize = 12.sp)
            }
        }

        Spacer(Modifier.height(12.dp))
        val n = if (ex.isCardio) 1 else maxOf(ex.sets, mine.maxOfOrNull { it.setNo } ?: 0)
        if (ex.isCardio) {
            val s = mine.firstOrNull()
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .clip(ShapeBtn)
                    .background(if (s != null) Green.copy(alpha = 0.2f) else Bg2)
                    .border2(if (s != null) Green else Line)
                    .clickable { onSet(1) },
                Alignment.Center
            ) {
                Text(
                    if (s == null) "سجّل ${ex.reps} دقيقة" else "✓ ${s.reps} دقيقة",
                    color = if (s == null) Sub else Green, fontSize = 17.sp, fontWeight = FontWeight.Bold
                )
            }
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (i in 1..n) {
                    val s = mine.firstOrNull { it.setNo == i }
                    Box(
                        Modifier
                            .width(if (n > 6) 82.dp else 96.dp)
                            .height(64.dp)
                            .clip(ShapeBtn)
                            .background(if (s != null) Green.copy(alpha = 0.18f) else Bg2)
                            .border2(if (s != null) Green else Line)
                            .clickable { onSet(i) },
                        Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("$i", color = if (s != null) Green else Dim, fontSize = 11.sp)
                            Text(
                                if (s == null) "—" else setTxt(ex, s),
                                color = if (s != null) Txt else Sub, fontSize = 16.sp, fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun setTxt(ex: Exercise, s: SetRow): String = when {
    ex.isHold -> "${s.reps} ث"
    ex.isCardio -> "${s.reps} د"
    else -> "${d1(s.weight)}×${s.reps}"
}

/** all programmed sets were hit for reps last time -> suggest +2.5 kg */
private fun overloadHit(prev: List<SetRow>, ex: Exercise): Boolean {
    if (ex.isHold || ex.isCardio || prev.isEmpty()) return false
    if (prev.size < ex.sets) return false
    return prev.all { it.reps >= ex.reps }
}

private fun Modifier.border2(c: Color): Modifier = this.border(1.5.dp, c, ShapeBtn)

// ------------------------------------------------------------------ equipment variants
/**
 * One-tap equipment swap mid-set. Logged sets keep the variant they were made with,
 * so history and PRs stay per machine and nothing is lost by switching.
 */
@Composable
private fun VariantSheet(
    ex: Exercise,
    suggest: Boolean,
    onPick: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val db = Store.db
    val opts = remember(ex.id, ex.variantId, suggest, Store.rev) {
        if (suggest) db.variantSuggest(ex) else db.variants(ex.slot)
    }
    val loggedHere = remember(ex.id, Store.rev) {
        db.setsOfWorkout(Store.openWorkout).count { it.exerciseId == ex.id }
    }

    Sheet(onDismiss, if (suggest) "الجهاز متحجز — بديل سريع" else "غيّر الأداة") {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Text(
                if (suggest) "نفس العضلة بأداة تانية فاضية — اختار وهتكمل من غير ما تبدأ من الأول."
                else "المجموعات اللي سجلتها هتفضل زي ما هي، وكل أداة ليها سجلها ورقمها القياسي لوحدها.",
                color = Sub, fontSize = 14.sp, lineHeight = 21.sp
            )
            if (loggedHere > 0) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Pill("$loggedHere مجموعة متسجلة", Green)
                    Spacer(Modifier.width(8.dp))
                    Text("مش هتتمسح لو غيّرت", color = Dim, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(14.dp))

            if (opts.isEmpty()) {
                Empty("مفيش بدائل محفوظة للعضلة دي — تقدر تضيف واحد من مكتبة التمارين")
                Spacer(Modifier.height(10.dp))
                GhostButton("📖  المكتبة", { onDismiss(); Store.push(Screen.Library) }, Purple, height = 54.dp)
            }
            opts.forEach { v ->
                val on = v.id == ex.variantId
                val b = remember(v.id, ex.id, Store.openWorkout) { db.best(ex.id, Store.openWorkout, v.id) }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(bottom = 9.dp)
                        .clip(ShapeBtn)
                        .background(if (on) GreenDim else Bg2)
                        .border2(if (on) Green else Line)
                        .clickable { if (on) onDismiss() else onPick(v.id) }
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(58.dp).clip(RoundedCornerShape(12.dp)).background(Bg1)) {
                        ExerciseArt(v.name, 0, Modifier.fillMaxSize().padding(3.dp), if (on) Green else Blue)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(v.nameAr, color = Txt, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${EQUIP_AR[v.equip] ?: v.equip}  •  ${MUSCLE_GROUP_AR[v.muscle] ?: v.muscle}",
                            style = Tiny
                        )
                        Spacer(Modifier.height(2.dp))
                        if (b != null && b.volume > 0) {
                            Text("أفضل: ${d1(b.weight)}×${b.reps}", color = Dim, fontSize = 12.sp)
                        } else {
                            Text("مفيش تسجيلات عليها بعد", color = Amber, fontSize = 12.sp)
                        }
                    }
                    if (on) {
                        Text("✓ الحالية", color = Green, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    } else {
                        Box(
                            Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Purple.copy(alpha = 0.16f)),
                            Alignment.Center
                        ) { Text("⇄", color = Purple, fontSize = 19.sp) }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            GhostButton("قفل", onDismiss, Sub, height = 54.dp)
        }
    }
}

// ------------------------------------------------------------------ set logger
@Composable
private fun SetSheet(
    ex: Exercise,
    setNo: Int,
    woId: Long,
    mine: List<SetRow>,
    onLog: (Int, Double, Int, Int, Boolean) -> Unit,
    onUnlog: () -> Unit,
    onDismiss: () -> Unit
) {
    val db = Store.db
    val prev = remember(ex.id, ex.variantId) { db.lastSessionSets(ex.id, ex.variantId) }
    val otherVr = remember(ex.id, ex.variantId) {
        if (prev.isNotEmpty()) emptyList() else db.lastSessionSets(ex.id)
    }
    val existing = mine.firstOrNull { it.setNo == setNo }
    // a set logged on another machine must not be silently rewritten when the slot got swapped
    val wasVr = existing?.vrid ?: 0L
    val clash = existing != null && ex.variantId > 0 && wasVr > 0 && wasVr != ex.variantId
    val wasName = remember(wasVr) { arEx(db.variant(wasVr)?.name ?: "") }
    val newNo = if (clash) (mine.maxOfOrNull { it.setNo } ?: setNo) + 1 else setNo
    val same = mine.filter { ex.variantId <= 0 || it.vrid == ex.variantId || it.vrid <= 0L }
    val earlier = same.filter { it.setNo < setNo }.maxByOrNull { it.setNo }

    val basePrev = prev.firstOrNull { it.setNo == setNo } ?: prev.lastOrNull()
    val hint = overloadHit(prev, ex)
    val suggestKg = if (hint) (prev.maxOfOrNull { it.weight } ?: 20.0) + 2.5
    else (earlier?.weight ?: basePrev?.weight ?: 20.0)

    var kg by remember(ex.id, setNo) { mutableStateOf(existing?.weight ?: suggestKg) }
    var reps by remember(ex.id, setNo) {
        mutableIntStateOf(existing?.reps ?: (earlier?.reps ?: basePrev?.reps ?: ex.reps))
    }

    Sheet(onDismiss, "${ex.nameAr} — مجموعة ${if (clash) newNo else setNo}") {
        if (ex.isCardio) {
            Stepper(reps.toDouble(), { reps = it.toInt() }, 1.0, "المدة", "دقيقة", 1.0, 120.0, 0)
        } else if (ex.isHold) {
            Stepper(reps.toDouble(), { reps = it.toInt() }, 5.0, "المدة", "ثانية", 5.0, 600.0, 0)
        } else {
            Stepper(kg, { kg = it }, 2.5, "الوزن", KG, 0.0, 500.0)
            Spacer(Modifier.height(14.dp))
            Stepper(reps.toDouble(), { reps = it.toInt() }, 1.0, "التكرارات", "تكرارة", 1.0, 100.0, 0)
            if (basePrev != null) {
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("آخر مرة بنفس الأداة: ", style = Small)
                    Text("${d1(basePrev.weight)}×${basePrev.reps}", color = Sub, fontSize = 15.sp)
                    if (hint && setNo == 1) {
                        Spacer(Modifier.width(10.dp))
                        Pill("مقترح +2.5", Amber)
                    }
                }
            } else if (otherVr.isNotEmpty()) {
                val slotName = remember(ex.slot) { arEx(db.variants(ex.slot).firstOrNull()?.name ?: "") }
                Spacer(Modifier.height(12.dp))
                Text(
                    "أول تسجيل بالأداة دي" + if (slotName.isNotEmpty()) " — آخر مرة بـ$slotName: " +
                        otherVr.take(3).joinToString(" ") { setTxt(ex, it) } else "",
                    color = Purple, fontSize = 13.sp
                )
            }
        }
        if (clash) {
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(ShapeBtn)
                    .background(Amber.copy(alpha = 0.12f))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("⚠", color = Amber, fontSize = 17.sp)
                Spacer(Modifier.width(10.dp))
                Text(
                    "المجموعة $setNo مسجلة" + (if (wasName.isEmpty()) " على أداة تانية" else " على $wasName") +
                        " — سيبلها زي ما هي وهتنزل اللي انت داخله دلوقتي كمجموعة $newNo.",
                    color = Amber, fontSize = 13.sp, lineHeight = 19.sp
                )
            }
        }
        Spacer(Modifier.height(20.dp))
        BigButton(
            when {
                clash -> if (ex.isCardio || ex.isHold) "سجّل كمجموعة $newNo" else "سجّل $newNo وابدأ الراحة"
                ex.isCardio || ex.isHold -> "سجّل"
                else -> "سجّل وابدأ الراحة"
            },
            { onLog(newNo, kg, reps, if (ex.isHold) reps else 0, !ex.isCardio && !ex.isHold) }, Green, height = 62.dp
        )
        if (!ex.isCardio && !ex.isHold) {
            Spacer(Modifier.height(10.dp))
            GhostButton("سجّل من غير راحة", { onLog(newNo, kg, reps, 0, false) }, Sub, height = 54.dp)
        }
        if (existing != null) {
            Spacer(Modifier.height(10.dp))
            GhostButton("امسح السجل ده", onUnlog, Red, height = 54.dp)
        }
    }
}

// ------------------------------------------------------------------ rest timer
@Composable
private fun RestBar(remain: Int, total: Int, onAdj: (Int) -> Unit, onSkip: () -> Unit, onStop: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Bg1)
            .systemBarsPadding()
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Ring(1f - remain.toFloat() / maxOf(total, 1), Amber, size = 58.dp, stroke = 7.dp) {
                Text(mmss(remain), color = Txt, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("راحة", color = Amber, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text("المجموعة الجاية بعد ${mmss(remain)}", style = Tiny)
            }
            Box(
                Modifier
                    .size(52.dp)
                    .clip(ShapeBtn)
                    .background(Bg2)
                    .clickable { onAdj(-15) },
                Alignment.Center
            ) { Text("−15", color = Txt, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier
                    .size(52.dp)
                    .clip(ShapeBtn)
                    .background(Bg2)
                    .clickable { onAdj(15) },
                Alignment.Center
            ) { Text("+15", color = Txt, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier
                    .height(52.dp)
                    .width(60.dp)
                    .clip(ShapeBtn)
                    .background(Red.copy(alpha = 0.18f))
                    .clickable { onStop() },
                Alignment.Center
            ) { Text("إيقاف", color = Red, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
        }
    }
}

// ------------------------------------------------------------------ summary
data class Summary(
    val durSec: Int,
    val volume: Double,
    val sets: Int,
    val prs: List<Triple<String, String, String>>,
    val firsts: List<String>
)

private fun buildSummary(woId: Long, wo: Workout, exList: List<Exercise>): Summary {
    val db = Store.db
    val sets = db.setsOfWorkout(woId)
    val prs = ArrayList<Triple<String, String, String>>()
    val firsts = ArrayList<String>()
    for (ex in exList) {
        if (ex.isHold || ex.isCardio) continue
        val byVr = sets.filter { it.exerciseId == ex.id }.groupBy { it.vrid }
        for ((vrid, rows) in byVr) {
            val top = rows.maxByOrNull { it.weight * it.reps } ?: continue
            val name = arEx(if (vrid > 0) db.variant(vrid)?.name ?: ex.name else ex.name)
            val prev = db.best(ex.id, woId, vrid)
            if (prev == null) firsts.add(name)
            else if (top.weight * top.reps > prev.volume) {
                prs.add(Triple(name, "${d1(top.weight)}×${top.reps}", "${d1(prev.weight)}×${prev.reps}"))
            }
        }
    }
    return Summary(wo.durSec, wo.volume, sets.size, prs, firsts)
}

@Composable
private fun SummarySheet(s: Summary, onClose: () -> Unit) {
    Sheet(onClose, "خلصت التمرين 💪") {
        Column(Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState())) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatBox("المدة", durText(s.durSec), Blue, mod = Modifier.weight(1f))
                StatBox("حجم الشغل", d1(s.volume), Green, "$KG إجمالي", Modifier.weight(1f))
                StatBox("مجموعات", "${s.sets}", Amber, "متسجلة", Modifier.weight(1f))
            }
            if (s.prs.isNotEmpty()) {
                Spacer(Modifier.height(18.dp))
                Text("🏆 أرقام جديدة", color = Amber, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                s.prs.forEach { (name, now, before) ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .clip(ShapeBtn)
                            .background(Amber.copy(alpha = 0.12f))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(name, color = Txt, fontSize = 15.sp, modifier = Modifier.weight(1f))
                        Text(now, color = Amber, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text("  (كان $before)", color = Dim, fontSize = 12.sp)
                    }
                }
            }
            if (s.firsts.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Text("أول تسجيل: " + s.firsts.joinToString("، "), color = Sub, fontSize = 14.sp)
            }
            Spacer(Modifier.height(20.dp))
            BigButton("تمام", onClose, Green, height = 62.dp)
        }
    }
}
