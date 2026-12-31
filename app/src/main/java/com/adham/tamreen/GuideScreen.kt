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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val EQUIP_AR = mapOf(
    "barbell" to "بار", "dumbbell" to "دمبل", "cable" to "كابل", "machine" to "ماكينة",
    "body" to "وزن الجسم", "smith" to "سميث", "band" to "حزام المقاومة"
)

private fun guideFor(name: String, muscle: String, equip: String): Guide =
    GUIDES[name] ?: VAR_GUIDES[name] ?: Guide(
        name, setOf(muscle.ifEmpty { "chest" }), false, equip,
        "مفيش تفاصيل محفوظة للتمرين ده — اضبط الجهاز على طولك وحرّك ببطء.",
        listOf("حرك الوزن ببطء وسيطر على الرجوع", "كمل المد الكامل من غير ما تخدع", "خلص المجموعة وأنت محتفظ بشكل جسمك"),
        listOf("وزن تقيل على حساب الأداء", "تقطع الحركة نص مدى"),
        "اتنفس وإنت نازل بالوزن، وطلع وإنت دافع",
        ""
    )

@Composable
fun GuideSheet(ex: Exercise, onDismiss: () -> Unit) {
    val g = guideFor(ex.name, ex.muscleKey, ex.equipKey)
    val hasReal = GUIDES.containsKey(ex.name) || VAR_GUIDES.containsKey(ex.name)
    Sheet(onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(ex.nameAr, style = H2)
                    if (!isCustomName(ex.name)) {
                        Text(ex.name, color = Dim, fontSize = 12.sp)
                        Spacer(Modifier.height(4.dp))
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "${ex.sets}×${if (ex.isHold) "${ex.reps} ث" else if (ex.isCardio) "${ex.reps} د" else ex.reps}" +
                            "  •  راحة ${ex.restSec} ث",
                        color = Sub, fontSize = 14.sp
                    )
                }
                Pill(MUSCLE_GROUP_AR[g.muscles.firstOrNull() ?: ""] ?: "عضلات", Blue)
            }
            Spacer(Modifier.height(16.dp))

            // the movement on a loop, then the two poses labelled for reference
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(206.dp)
                    .clip(ShapeBtn)
                    .background(Bg2)
            ) {
                ExerciseArtAnim(
                    ex.name,
                    Modifier.fillMaxSize().padding(10.dp),
                    Blue,
                    cardio = ex.isCardio,
                    still = ex.isHold
                )
                Box(
                    Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                        .clip(CircleShape)
                        .background(Bg0.copy(alpha = 0.65f))
                        .padding(horizontal = 9.dp, vertical = 3.dp)
                ) { Text("مدى الحركة", color = Sub, fontSize = 11.sp) }
            }
            Spacer(Modifier.height(12.dp))

            // start / end frames
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ArtBox("البداية", ex.name, 0, Modifier.weight(1f))
                ArtBox("النهاية", ex.name, 1, Modifier.weight(1f))
            }
            Spacer(Modifier.height(14.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .width(110.dp)
                        .height(150.dp)
                        .clip(ShapeBtn)
                        .background(Bg2),
                    Alignment.Center
                ) {
                    MuscleBody(g.muscles, g.viewBack, Modifier.fillMaxSize().padding(8.dp))
                    Text(
                        if (g.viewBack) "من الخلف" else "من الأمام",
                        style = Tiny,
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp)
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(34.dp).clip(RoundedCornerShape(9.dp)).background(Bg2).padding(4.dp)
                        ) { EquipIcon(g.equip, Modifier.fillMaxSize(), Blue) }
                        Spacer(Modifier.width(8.dp))
                        Text("الأداة: ${EQUIP_AR[g.equip] ?: g.equip}", color = Txt, fontSize = 15.sp)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("العضلات: ${arTargets(if (g.targetText.isNotEmpty()) g.targetText else g.muscles.joinToString(" · ") { MUSCLE_GROUP_AR[it] ?: it })}",
                        color = Sub, fontSize = 14.sp, lineHeight = 20.sp)
                    Spacer(Modifier.height(8.dp))
                    Text("شغل العضلة دي في يوم ${ex.dayCode}", color = Dim, fontSize = 13.sp)
                }
            }

            if (!hasReal) {
                Spacer(Modifier.height(12.dp))
                Text("التمرين ده مضاف منك — دي نصايح عامة.", color = Amber, fontSize = 13.sp)
            }

            Block("🛠  تهيئة الجهاز", g.setup)
            Col("✅  الشكل الصح", g.cues.mapIndexed { i, c -> "${i + 1}. $c" })
            Col("⚠️  أخطاء شائعة", g.mistakes.map { "• $it" })
            Block("🌬  التنفس", g.breath)
            Spacer(Modifier.height(10.dp))
            BigButton("فهمت", onDismiss, Green, height = 58.dp)
        }
    }
}

@Composable
private fun ArtBox(label: String, name: String, frame: Int, mod: Modifier) {
    Column(mod, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(150.dp)
                .clip(ShapeBtn)
                .background(Bg2)
        ) {
            ExerciseArt(name, frame, Modifier.fillMaxSize().padding(6.dp), Blue)
        }
        Spacer(Modifier.height(6.dp))
        Text(label, color = Dim, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun Block(t: String, body: String) {
    Spacer(Modifier.height(16.dp))
    Text(t, color = Blue, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(6.dp))
    Text(body, color = Txt, fontSize = 16.sp, lineHeight = 24.sp)
}

@Composable
private fun Col(t: String, lines: List<String>) {
    Spacer(Modifier.height(16.dp))
    Text(t, color = Blue, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(6.dp))
    lines.forEach {
        Text(it, color = Txt, fontSize = 16.sp, lineHeight = 25.sp, modifier = Modifier.padding(bottom = 5.dp))
    }
}

private val LIB_EQUIP = listOf(
    "" to "الكل", "barbell" to "بار", "dumbbell" to "دمبل", "cable" to "كابل",
    "machine" to "ماكينة", "body" to "وزن الجسم", "smith" to "سميث", "band" to "حزام المقاومة"
)

@Composable
fun LibraryPage() {
    val rev = Store.rev
    var q by remember { mutableStateOf("") }
    var eq by remember { mutableStateOf("") }
    val all = remember(rev) { Store.db.library() }
    val rows = all.filter {
        matchesQuery(it.name, q) ||
            (MUSCLE_GROUP_AR[it.muscleKey] ?: "").contains(q) ||
            (EQUIP_AR[it.equipKey] ?: "").contains(q)
    }
    val byGroup = GROUP_ORDER.map { g -> g to rows.filter { it.groupAr == g } }.filter { it.second.isNotEmpty() }
    val extra = rows.filter { !GROUP_ORDER.contains(it.groupAr) }
    var open by remember { mutableStateOf<Exercise?>(null) }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            Field(q, { q = it }, "دوّر على تمرين أو عضلة أو أداة")
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LIB_EQUIP.forEach { (key, lbl) ->
                    val n = if (key.isEmpty()) all.size else all.count { it.equipKey == key }
                    if (n == 0) return@forEach
                    val on = eq == key
                    Box(
                        Modifier
                            .clip(ShapePill)
                            .background(if (on) Blue else Bg1)
                            .clickable { eq = if (on && key.isNotEmpty()) "" else key }
                            .padding(horizontal = 15.dp, vertical = 11.dp)
                    ) {
                        Text(
                            "$lbl  $n", color = if (on) Color.White else Sub,
                            fontSize = 13.sp, fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            val shown = if (eq.isEmpty()) byGroup else byGroup.map { g ->
                g.first to g.second.filter { it.equipKey == eq }
            }.filter { it.second.isNotEmpty() }
            val shownExtra = extra.filter { eq.isEmpty() || it.equipKey == eq }
            if (shown.isEmpty() && shownExtra.isEmpty()) {
                Empty(if (q.isEmpty()) "مفيش تمارين بالأداة دي" else "مفيش نتيجة لـ $q")
            }
            (shown + listOf("تاني" to shownExtra)).forEach { (g, list) ->
                if (list.isEmpty()) return@forEach
                Spacer(Modifier.height(14.dp))
                SectionLabel("$g (${list.size})")
                Spacer(Modifier.height(8.dp))
                list.forEach { ex ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .clip(ShapeBtn)
                            .background(Bg1)
                            .clickable { open = ex }
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)).background(Bg2)) {
                            ExerciseArt(ex.name, 0, Modifier.fillMaxSize().padding(3.dp), Blue)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(ex.nameAr, color = Txt, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${MUSCLE_GROUP_AR[ex.muscleKey] ?: ""}  •  ${EQUIP_AR[ex.equipKey] ?: ""}" +
                                    "  •  ${ex.sets}×${if (ex.isHold) "ثبات" else ex.reps}",
                                color = Dim, fontSize = 13.sp
                            )
                        }
                        if (ex.dayCode.isNotEmpty()) {
                            Text("يوم ${ex.dayCode}", color = Blue, fontSize = 13.sp, textAlign = TextAlign.Center)
                        } else {
                            Text("في البرنامج", color = Dim, fontSize = 12.sp, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            GhostButton("➕  ضيف تمرين جديد", { Store.push(Screen.ProgramEdit(DAY_ORDER.first())) }, Purple, height = 54.dp)
            Spacer(Modifier.height(24.dp))
        }
    }
    open?.let { GuideSheet(it) { open = null } }
}
