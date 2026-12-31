package com.adham.tamreen

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** representative muscle key per Arabic group, aligned with the seeded program data */
private val GROUP_MUSCLE = mapOf(
    "صدر" to "chest", "ضهر" to "lats", "كتف" to "sideDelt",
    "دراع" to "biceps", "رجلين" to "quads", "بطن" to "abs"
)

private val SET_EQUIP = listOf(
    "barbell" to "بار", "dumbbell" to "دمبل", "cable" to "كابل", "machine" to "ماكينة",
    "body" to "وزن الجسم", "smith" to "سميث", "band" to "حزام المقاومة"
)

private val KIND_LABELS = listOf("مجموعات", "ثبات بالثانية", "كارديو بالدقيقة")

private fun kindLabelAr(kind: String): String = when (kind) {
    K_HOLD -> "ثبات"
    K_CARDIO -> "كارديو"
    else -> "مجموعات"
}

/** every profile write goes through here so alarms stay in sync with the stored time/days */
private fun commitProfile(ctx: Context, p: Profile) {
    Store.db.saveProfile(p)
    Reminders.scheduleAll(ctx)
    Store.bump()
}

// ================================================================ settings

@Composable
fun SettingsScreen() {
    val ctx = LocalContext.current
    val rev = Store.rev
    val scope = rememberCoroutineScope()

    // editable mirror of Profile: re-seeded whenever a write bumps Store.rev
    val pBox = remember(rev) { mutableStateOf(Store.profile.copy()) }
    val p = pBox.value

    var backupMsg by remember { mutableStateOf<String?>(null) }
    var restoreSrc: Uri? by remember { mutableStateOf(null) }
    // true right after a restore: the previous database is still on the phone
    val canUndo = remember(rev) { Backup.canUndo(ctx) }

    val exportL = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) scope.launch {
            backupMsg = "بصدّر..."
            val r = withContext(Dispatchers.IO) { Backup.export(ctx, uri) }
            backupMsg = r.fold({ "تم التصدير — $it" }, { "فشل التصدير: ${it.message}" })
        }
    }
    val importL = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) restoreSrc = uri }

    // ---- 1. body numbers
    Box(Modifier.fillMaxSize().background(Bg0).systemBarsPadding()) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("الإعدادات", style = H1)

            Card("بياناتي", Blue) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Stepper(p.heightCm, { v -> pBox.value = p.copy(heightCm = v) },
                        step = 1.0, label = "الطول", unit = CM, min = 140.0, max = 220.0, decimals = 0)
                    Stepper(p.startWeight, { v -> pBox.value = p.copy(startWeight = v) },
                        step = 0.5, label = "وزن البداية", unit = KG, min = 40.0, max = 200.0, decimals = 1)
                    Stepper(p.targetProtein, { v -> pBox.value = p.copy(targetProtein = v) },
                        step = 5.0, label = "هدف البروتين", unit = GR, min = 60.0, max = 400.0, decimals = 0)
                    Stepper(p.targetKcal, { v -> pBox.value = p.copy(targetKcal = v) },
                        step = 50.0, label = "هدف السعرات", unit = KCAL, min = 1000.0, max = 6000.0, decimals = 0)
                }
                Spacer(Modifier.height(16.dp))
                BigButton("احفظ", { commitProfile(ctx, pBox.value) }, height = 56.dp)
            }

            // ---- 2. gym
            Card("الجيم", Green) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Field(p.gymName, { v -> pBox.value = p.copy(gymName = v) }, label = "اسم الجيم")
                    Field(p.gymHours, { v -> pBox.value = p.copy(gymHours = v) }, label = "المواعيد")
                    Stepper(p.gymCost, { v -> pBox.value = p.copy(gymCost = v) },
                        step = 10.0, label = "شهري (ريال)", min = 0.0, max = 2000.0, decimals = 0)
                }
                Spacer(Modifier.height(16.dp))
                BigButton("احفظ", { commitProfile(ctx, pBox.value) }, color = Green, height = 56.dp)
            }

            // ---- 3. rest + feedback
            Card("راحتي", Amber) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Stepper(p.restHeavy.toDouble(), { v -> pBox.value = p.copy(restHeavy = v.toInt()) },
                        step = 15.0, label = "راحة الثقيل", unit = "ثانية", min = 30.0, max = 300.0, decimals = 0)
                    Stepper(p.restIso.toDouble(), { v -> pBox.value = p.copy(restIso = v.toInt()) },
                        step = 15.0, label = "راحة الخفيف", unit = "ثانية", min = 15.0, max = 180.0, decimals = 0)
                    SwitchRow("صوت نهاية الراحة", p.soundOn, onChange = { on ->
                        pBox.value = p.copy(soundOn = on)
                    })
                    SwitchRow("اهتزاز", p.vibrateOn, onChange = { on -> pBox.value = p.copy(vibrateOn = on) })
                }
                Spacer(Modifier.height(16.dp))
                BigButton("احفظ", { commitProfile(ctx, pBox.value) }, color = Amber, height = 56.dp)
            }

            // ---- 4. reminders (saved on every touch, alarms are re-armed)
            Card("التنبيهات", Purple) {
                SwitchRow("تذكير يوم التمرين", p.workoutRemindOn,
                    onChange = { on ->
                        if (on) MainActivity.askNotif()
                        commitProfile(ctx, p.copy(workoutRemindOn = on))
                    },
                    sub = "نفس المواعيد اللي بتتدرب فيها")
                if (p.workoutRemindOn) {
                    Spacer(Modifier.height(12.dp))
                    TimeRow(p.workoutRemindTime) { t ->
                        commitProfile(ctx, p.copy(workoutRemindTime = t))
                    }
                    Spacer(Modifier.height(10.dp))
                    WeekdayChips(p.workoutRemindDays) { d ->
                        commitProfile(ctx, p.copy(workoutRemindDays = d))
                    }
                    Reminders.nextLabel(ctx, Reminders.ACT_WORKOUT)?.let {
                        Text("التنبيه الجاي: $it", style = Tiny, modifier = Modifier.padding(top = 8.dp))
                    }
                }

                Spacer(Modifier.height(18.dp))

                SwitchRow("تذكير الوزن 3 مرات في الأسبوع", p.weighRemindOn,
                    onChange = { on ->
                        if (on) MainActivity.askNotif()
                        commitProfile(ctx, p.copy(weighRemindOn = on))
                    },
                    sub = "الصبح بعد ما تصحى")
                if (p.weighRemindOn) {
                    Spacer(Modifier.height(12.dp))
                    TimeRow(p.weighRemindTime) { t ->
                        commitProfile(ctx, p.copy(weighRemindTime = t))
                    }
                    Spacer(Modifier.height(10.dp))
                    WeekdayChips(p.weighRemindDays) { d ->
                        commitProfile(ctx, p.copy(weighRemindDays = d))
                    }
                    Text("الافتراضي: اثنين/اربعاء/جمعة — 3 مرات في الأسبوع", style = Tiny,
                        modifier = Modifier.padding(top = 6.dp))
                    Reminders.nextLabel(ctx, Reminders.ACT_WEIGH)?.let {
                        Text("التنبيه الجاي: $it", style = Tiny, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }

            // ---- 5. program
            Card("البرنامج", Blue) {
                Store.db.days().forEach { d ->
                    val n = Store.db.exercises(d.code).size
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(ShapeBtn)
                            .background(Bg2)
                            .clickable { Store.push(Screen.ProgramEdit(d.code)) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(34.dp).clip(ShapeBtn).background(BlueDim), Alignment.Center) {
                            Text(d.code, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(arDay(d.code, d.name), color = Txt, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                            Text("$n تمرين", style = Tiny)
                        }
                        Text("عدّل", color = Blue, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Ico(GIcon.ArrowL, Modifier.padding(start = 4.dp).size(17.dp), Dim)
                    }
                    Spacer(Modifier.height(8.dp))
                }

                Spacer(Modifier.height(6.dp))
                val forced = Store.db.profileMap()["force_day"]
                SectionLabel("اليوم الجاي: A/B/C/D")
                Text("لو عايز تبدأ بيوم معين مش اللي بعده في الدور", style = Tiny,
                    modifier = Modifier.padding(top = 2.dp, bottom = 10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    DAY_ORDER.forEach { c ->
                        Pill(c, color = Blue, filled = forced == c, size = 15, onClick = {
                            Store.db.setForceDay(c)
                            Store.bump()
                        })
                    }
                    Pill("تلقائي", color = Sub, filled = forced.isNullOrEmpty(), size = 14, onClick = {
                        Store.db.setForceDay(null)
                        Store.bump()
                    })
                }
                Text("هييجي دلوقتي: ${Store.db.nextDay()}", style = Tiny, modifier = Modifier.padding(top = 8.dp))
            }

            // ---- 6. backup
            Card("النسخ الاحتياطي", Green) {
                GhostButton("صدّر نسخة", { exportL.launch(Backup.suggestedName()) })
                Spacer(Modifier.height(10.dp))
                GhostButton("رجّع من نسخة", { importL.launch(arrayOf("application/zip", "*/*")) }, color = Amber)
                if (canUndo) {
                    Spacer(Modifier.height(10.dp))
                    GhostButton("تراجع عن الرجوع", {
                        scope.launch {
                            backupMsg = "برجّع..."
                            val r = withContext(Dispatchers.IO) { Backup.undoRestore(ctx) }
                            backupMsg = r.fold({ "تم — $it" }, { "فشل التراجع: ${it.message}" })
                            Store.bump()
                        }
                    }, color = Purple)
                }
                backupMsg?.let {
                    Spacer(Modifier.height(10.dp))
                    Text(it, color = if (it.startsWith("فشل")) Red else Green, fontSize = 14.sp)
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    "قبل أي رجّع، التطبيق بيحتفظ بنسخة من بياناتك الحالية. " +
                        "لو رجّعت ملف غلط، دوس «تراجع عن الرجوع» وترجع بياناتك زي ما كانت.",
                    style = Tiny, lineHeight = 19.sp
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    "حالياً: ${Store.db.count("wo")} تمرين · ${Store.db.count("s")} مجموعة · " +
                        "${Store.db.count("bw")} وزن · ${Store.db.count("photo")} صورة",
                    style = Tiny
                )
            }

            // ---- 7. update channel
            UpdateCard()

            // ---- 8. about
            Card("عن التطبيق", Sub) {
                Text("الإصدار ${Update.currentName(ctx)}", color = Txt, fontSize = 16.sp)
                Text("com.adham.tamreen", style = Small, modifier = Modifier.padding(top = 4.dp))
                Text(
                    "كل بياناتك على الموبايل بس — مفيش حسابات ولا رفع لأي سيرفر. " +
                        "الإنترنت بيتستخدم لحظة واحدة بس: لما تدوس «دوس تحديث».",
                    style = Small, lineHeight = 20.sp, modifier = Modifier.padding(top = 8.dp)
                )
            }

            Spacer(Modifier.height(28.dp))
        }
    }

    // import wipes the live db + photos, so it always needs a yes first
    restoreSrc?.let { src ->
        ConfirmSheet(
            "رجّع من نسخة",
            "ده بيحط اللي في الملف مكان البيانات الحالية — صور التقدّم كمان. البرنامج بيحتفظ بنسخة من بياناتك الحالية قبل ما يرجّع، فتقدر تتراجع لو الملف غلط.",
            yes = "رجّع",
            onYes = {
                restoreSrc = null
                scope.launch {
                    backupMsg = "برجّع من النسخة..."
                    val r = withContext(Dispatchers.IO) { Backup.import(ctx, src) }
                    backupMsg = r.fold({ "تم — $it" }, { "فشل الاسترجاع: ${it.message}" })
                    Store.bump()
                }
            },
            onNo = { restoreSrc = null }
        )
    }
}

/**
 * pickTime is @Composable, so the dialog cannot be opened straight from a click lambda —
 * the flag is consumed during this pass and the dialog call then sits in composition scope.
 */
@Composable
private fun TimeRow(value: String, onChange: (String) -> Unit) {
    val ctx = LocalContext.current
    var req by remember { mutableStateOf(false) }
    if (req) {
        req = false
        pickTime(ctx, value) { onChange(it) }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(ShapeBtn)
            .background(Bg2)
            .clickable { req = true }
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("الوقت", color = Sub, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Text(value, color = Txt, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(8.dp))
        Ico(GIcon.Clock, Modifier.size(17.dp), Txt)
    }
}

// ================================================================ program editor

/**
 * The update card never talks to the network by itself: every request starts from a press, and the
 * downloaded APK is hash-checked before the installer is shown.
 */
@Composable
private fun UpdateCard() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf("idle") }     // idle | check | latest | new | down | ready | err
    var msg by remember { mutableStateOf("") }
    var rel by remember { mutableStateOf<Update.Release?>(null) }
    var apk by remember { mutableStateOf<java.io.File?>(null) }
    var pct by remember { mutableIntStateOf(0) }

    Card("تحديث البرنامج", Blue) {
        Text("الإصدار الحالي ${Update.currentName(ctx)} · على قناة GitHub", style = Small)
        Spacer(Modifier.height(12.dp))
        when (state) {
            "down" -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Ring(pct / 100f, Blue, size = 46.dp, stroke = 4.dp) {
                        Text("$pct", color = Blue, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(12.dp))
                    Text("بينزّل التحديث…", style = Small)
                }
            }
            "ready" -> {
                IcoText(GIcon.Check, "التحديث نزل واتأكد منه", Green, 15)
                Spacer(Modifier.height(12.dp))
                if (Update.canInstall(ctx)) {
                    BigButton("ثبّت التحديث", { apk?.let { Update.install(ctx, it) } }, Green, height = 58.dp)
                } else {
                    GhostButton("اسمح بالتثبيت الأول", { Update.askInstallPermission(ctx) }, color = Amber)
                }
            }
            "new" -> {
                val r = rel
                Text(
                    "فيه إصدار جديد: ${r?.name} (عندك ${Update.currentName(ctx)})",
                    color = Amber, fontSize = 16.sp, fontWeight = FontWeight.SemiBold
                )
                if (!r?.notes.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(r!!.notes, style = Small, lineHeight = 20.sp)
                }
                Spacer(Modifier.height(12.dp))
                BigButton("نزّل التحديث", {
                    state = "down"; pct = 0
                    scope.launch {
                        val f = withContext(Dispatchers.IO) { Update.download(ctx, r!!, onProgress = { p -> pct = p }) }
                        f.fold(
                            { apk = it; state = "ready" },
                            { state = "err"; msg = "فشل التنزيل: ${it.message}" }
                        )
                    }
                }, Green, height = 58.dp)
            }
            "latest" -> IcoText(GIcon.Check, "انت على أحدث إصدار", Green, 15)
            "check" -> Text("بيشوف فيه جديد ولا لا…", style = Small)
            "err" -> Text(msg, color = Red, fontSize = 15.sp, lineHeight = 21.sp)
            else -> Text("البرنامج بيشتغل من غير إنترنت. الزرار ده بيشيك على إصدار جديد بس.", style = Tiny, lineHeight = 19.sp)
        }
        if (state != "down" && state != "check") {
            Spacer(Modifier.height(12.dp))
            GhostButton(if (state == "idle") "دوس تحديث" else "دوس تاني", {
                state = "check"; msg = ""; rel = null
                scope.launch {
                    val r = withContext(Dispatchers.IO) { Update.check(ctx) }
                    r.fold(
                        { info ->
                            rel = info
                            if (info.code > Update.currentCode(ctx)) { state = "new" }
                            else { state = "latest"; msg = "" }
                        },
                        { state = "err"; msg = "فشل الفحص: ${it.message}" }
                    )
                }
            })
        }
    }
}

private data class ExDraft(
    val id: Long,               // -1 == add mode
    val name: String,
    val sets: Double,
    val reps: Double,
    val rest: Double,
    val kind: Int,              // index into KIND_LABELS
    val muscle: String,
    val equip: String,
    val key: String = ""        // English name artwork and guides are indexed by
) {
    fun kindKey(): String = when (kind) {
        1 -> K_HOLD
        2 -> K_CARDIO
        else -> K_WT
    }

    /** reps means seconds for a hold and minutes for cardio, matching the seed rows */
    fun repsLabel(): String = when (kind) {
        1 -> "مدة الثبات (ثانية)"
        2 -> "مدة الكارديو (دقيقة)"
        else -> "تكرارات"
    }

    companion object {
        fun of(e: Exercise) = ExDraft(
            e.id, arEx(e.name), e.sets.toDouble(), e.reps.toDouble(), e.restSec.toDouble(),
            when {
                e.isHold -> 1
                e.isCardio -> 2
                else -> 0
            },
            e.muscleKey, e.equipKey, e.name
        )
    }

    /**
     * Artwork and guides are indexed by the English name, so an untouched Arabic label has to
     * be written back as the original key instead of as Arabic text.
     */
    val storeName: String get() = if (key.isNotEmpty() && name == arEx(key)) key else name
}

@Composable
fun ProgramEditPage(dayCode: String) {
    val rev = Store.rev
    val list = remember(rev) { Store.db.exercises(dayCode) }
    val hidden = remember(rev) { Store.db.archivedExercises().filter { it.dayCode == dayCode } }
    var draft by remember { mutableStateOf<ExDraft?>(null) }
    var archiveId by remember { mutableStateOf<Long?>(null) }
    var delId by remember { mutableStateOf<Long?>(null) }

    Column(
        Modifier
            .fillMaxSize()
            .background(Bg0)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            "${Store.dayName(dayCode)} · ${list.size} تمرين",
            style = H3,
            modifier = Modifier.padding(bottom = 2.dp)
        )
        Text("اسم التمرين بالإنجليزي عشان يمشي مع شرح الحركة", style = Tiny)

        if (list.isEmpty()) Empty("مفيش تمارين هنا لسه")

        list.forEach { e ->
            ExCard(
                e,
                onEdit = { draft = ExDraft.of(e) },
                onMove = { up -> Store.db.moveExercise(e.id, up); Store.bump() },
                onDel = { archiveId = e.id }
            )
        }

        if (hidden.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text("تمارين مستخبية من يوم $dayCode · ${hidden.size}", style = Small)
            Text("مش داخلة في التمرين، لكن كل المجموعات اللي انت مسجلها لها قبل كده لسه موجودة في السجل.", style = Tiny, lineHeight = 19.sp)
            hidden.forEach { e ->
                ExCard(
                    e,
                    onEdit = { draft = ExDraft.of(e) },
                    onMove = {},
                    onDel = { delId = e.id },
                    archived = true,
                    onUnarchive = { Store.db.setArchived(e.id, false); Store.bump() }
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        BigButton("ضيف تمرين", {
            draft = ExDraft(-1L, "", 3.0, 10.0, 90.0, 0, "", "barbell")
        }, height = 58.dp)
        Spacer(Modifier.height(30.dp))
    }

    draft?.let { d ->
        ExSheet(
            d,
            onDismiss = { draft = null },
            onSave = { nd ->
                val nm = nd.storeName.trim().ifEmpty { "تمرين" }
                if (nd.id < 0) Store.db.addExercise(
                    dayCode, nm, nd.sets.toInt(), nd.reps.toInt(), nd.rest.toInt(),
                    nd.kindKey(), nd.muscle, nd.equip
                )
                else Store.db.updateExercise(
                    nd.id, nm, nd.sets.toInt(), nd.reps.toInt(), nd.rest.toInt(),
                    nd.kindKey(), nd.muscle, nd.equip
                )
                draft = null
                Store.bump()
            }
        )
    }

    archiveId?.let { id ->
        ConfirmSheet(
            "خبّي التمرين ده من البرنامج؟",
            "هيختفي من يوم $dayCode ومن الجلسة الجاية، وكل المجموعات اللي انت مسجلها له هتفضل في السجل. تقدر ترجعه في أي وقت.",
            yes = "خبّيه", yesColor = Amber,
            onYes = {
                Store.db.setArchived(id, true)
                archiveId = null
                Store.bump()
            },
            onNo = { archiveId = null }
        )
    }

    delId?.let { id ->
        ConfirmSheet(
            "مسح نهائي",
            "ده هيمسح التمرين وكل المجموعات اللي انت مسجلها له من السجل، وده مرجعش تاني. لو عايز تخفيه بس من غير ما تخسر سجله، دوس «خبّي» وهو لسه في البرنامج.",
            yes = "امسحه نهائي",
            onYes = {
                Store.db.deleteExercise(id)
                delId = null
                Store.bump()
            },
            onNo = { delId = null }
        )
    }
}

@Composable
private fun ExCard(
    e: Exercise, onEdit: () -> Unit, onMove: (Boolean) -> Unit, onDel: () -> Unit,
    archived: Boolean = false, onUnarchive: () -> Unit = {}
) {
    val repsTxt = when {
        e.isHold -> "${e.sets}×${e.reps} ث"
        e.isCardio -> "${e.sets}×${e.reps} د"
        else -> "${e.sets}×${e.reps}"
    }
    Card(pad = 13.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(e.nameAr, color = Txt, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 2)
                Spacer(Modifier.height(7.dp))
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MiniTag(repsTxt, Blue)
                    MiniTag("${e.restSec} ث", Amber)
                    MiniTag(kindLabelAr(e.kind), Green)
                    MiniTag(e.groupAr, Sub)
                }
            }
            if (!archived) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    KeyBox(GIcon.ArrowU) { onMove(true) }
                    Spacer(Modifier.height(6.dp))
                    KeyBox(GIcon.ArrowD) { onMove(false) }
                }
                Spacer(Modifier.width(8.dp))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Pill("عدّل", Blue, size = 13, onClick = onEdit)
                Spacer(Modifier.height(6.dp))
                if (archived) {
                    Pill("رجّع", Green, size = 13, onClick = onUnarchive)
                    Spacer(Modifier.height(6.dp))
                    Pill("امسح نهائي", Red, size = 13, onClick = onDel)
                } else {
                    Pill("خبّي", Amber, size = 13, onClick = onDel)
                }
            }
        }
    }
}

@Composable
private fun ExSheet(d: ExDraft, onDismiss: () -> Unit, onSave: (ExDraft) -> Unit) {
    var s by remember(d) { mutableStateOf(d) }
    Sheet(onDismiss, if (d.id < 0) "تمرين جديد" else "تعديل التمرين") {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 620.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Field(s.name, { v -> s = s.copy(name = v) }, label = "اسم التمرين")

            Stepper(s.sets, { v -> s = s.copy(sets = v) },
                step = 1.0, label = "عدد المجموعات", min = 1.0, max = 8.0, decimals = 0)
            Stepper(s.reps, { v -> s = s.copy(reps = v) },
                step = 1.0, label = s.repsLabel(), min = 1.0, max = 60.0, decimals = 0)
            Stepper(s.rest, { v -> s = s.copy(rest = v) },
                step = 15.0, label = "الراحة", unit = "ثانية", min = 15.0, max = 300.0, decimals = 0)

            Column {
                Text("النوع", style = Small, modifier = Modifier.padding(bottom = 6.dp))
                SegRow(KIND_LABELS, s.kind, onSel = { i -> s = s.copy(kind = i) })
            }

            Column {
                Text("العضلة", style = Small, modifier = Modifier.padding(bottom = 6.dp))
                ChipWrap(GROUP_ORDER, MUSCLE_GROUP_AR[s.muscle] ?: "", cols = 3) { g ->
                    s = s.copy(muscle = GROUP_MUSCLE[g] ?: keysOfGroup(g).firstOrNull() ?: s.muscle)
                }
            }

            Column {
                Text("الأداة", style = Small, modifier = Modifier.padding(bottom = 6.dp))
                ChipWrap(SET_EQUIP.map { it.second }, SET_EQUIP.firstOrNull { it.first == s.equip }?.second ?: "") { lbl ->
                    s = s.copy(equip = SET_EQUIP.firstOrNull { it.second == lbl }?.first ?: s.equip)
                }
            }

            Spacer(Modifier.height(4.dp))
            BigButton(if (d.id < 0) "ضيف التمرين" else "حفظ التعديل", { onSave(s) },
                enabled = s.name.isNotBlank(), height = 58.dp)
            Spacer(Modifier.height(10.dp))
            GhostButton("إلغاء", onDismiss, color = Sub, height = 52.dp)
            Spacer(Modifier.height(16.dp))
        }
    }
}

/** wrapping pill rows — FlowRow is still experimental here, so chunk into fixed rows */
@Composable
private fun ChipWrap(labels: List<String>, sel: String, cols: Int = 4, onPick: (String) -> Unit) {
    labels.chunked(cols).forEach { rowItems ->
        Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            rowItems.forEach { lab ->
                Box(Modifier.weight(1f), Alignment.Center) {
                    Pill(lab, color = if (lab == sel) Blue else Sub, filled = lab == sel, size = 13,
                        onClick = { onPick(lab) })
                }
            }
        }
    }
}

@Composable
private fun MiniTag(t: String, color: Color) = Pill(t, color, size = 12)

@Composable
private fun KeyBox(g: GIcon, onTap: () -> Unit) {
    Box(
        Modifier
            .size(38.dp)
            .clip(ShapeBtn)
            .background(Bg3)
            .clickable { onTap() },
        Alignment.Center
    ) { Ico(g, Modifier.size(19.dp), Txt, 1.1f) }
}
