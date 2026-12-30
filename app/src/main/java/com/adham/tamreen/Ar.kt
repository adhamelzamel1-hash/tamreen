package com.adham.tamreen

import java.util.Locale

/**
 * Egyptian Arabic shown to the user. The database keeps storing the English names
 * because Illus.kt artwork, Guides.kt / GuidesVar.kt records and the VAR_SEED families
 * are all indexed by them, so translation happens at render time only.
 */

val AR_EX: Map<String, String> = mapOf(
    "Assisted Pull-up Machine" to "عقلة بالماكينة المساعدة",
    "Back Extension" to "مد الضهر على البنش المائل",
    "Band Pull-Apart" to "فتح حزام المقاومة",
    "Barbell Curl" to "كيرل بالبار",
    "Bench Press" to "بنش برس مسطح",
    "Bulgarian Split Squat" to "سكوات بلغاري",
    "Cable Curl" to "كيرل بالكابل",
    "Cable Fly" to "فتحة الصدر بالكابل",
    "Cable Kickback" to "ركلة الأرداف بالكابل",
    "Cable Lateral Raise" to "رفعة جانبية بالكابل",
    "Cable Overhead Extension" to "فرد الترايسبس فوق الراس بالكابل",
    "Cable Press" to "ضغط الصدر بالكابل",
    "Cable Pull-Through" to "البول ثرو بالكابل",
    "Cable Seated Row" to "تجديف الكابل قاعد",
    "Calf Raise" to "رفعة السمانة واقف",
    "Chest Press Machine" to "ماكينة ضغط الصدر",
    "Chest-Supported Machine Row" to "تجديف بمسند صدر على الماكينة",
    "Chest-Supported Row" to "تجديف بمسند صدر",
    "Chest-Supported Row Machine" to "ماكينة التجديف بمسند الصدر",
    "DB Calf Raise" to "سمانة بالدمبل",
    "DB Curl" to "كيرل بالدمبل",
    "DB Rear Delt Raise" to "رفعة الكتف الخلفي بالدمبل",
    "DB Romanian Deadlift" to "الروماني بالدمبل",
    "DB Shoulder Press" to "ضغط الكتف بالدمبل",
    "Dip Machine" to "ماكينة المتوازي",
    "Dumbbell Press" to "بنش بالدمبل",
    "EZ-Bar Curl" to "كيرل ببار EZ",
    "EZ-Bar Overhead Extension" to "ترايسبس فوق الراس ببار EZ",
    "Elliptical" to "الإليبتيكال",
    "Face Pull" to "الفيس بول",
    "Glute Bridge" to "جسر الأرداف",
    "Goblet Squat" to "سكوات بالكاس (جوبليه)",
    "Hack Squat" to "الهاك سكوات",
    "Hammer Curl" to "كيرل المطرقة",
    "Hip Thrust" to "دفع الأرداف",
    "Hollow Hold" to "ثبات الهولو للبطن",
    "Incline Barbell Press" to "بنش مائل بالبار",
    "Incline Chest Press Machine" to "ماكينة ضغط الصدر المائل",
    "Incline DB Fly" to "فتحة الدمبل على المائل",
    "Incline DB Press" to "بنش مائل بالدمبل",
    "Incline Walk" to "المشي على المائل",
    "Lat Pulldown" to "السحب الأمامي (لات)",
    "Lateral Raise" to "الرفعة الجانبية",
    "Lateral Raise Machine" to "ماكينة الرفعة الجانبية",
    "Leg Curl" to "ثني الرجل",
    "Leg Extension" to "فرد الرجل",
    "Leg Press" to "ماكينة الرجل (ليج بريس)",
    "Leg-Press Calf Raise" to "سمانة على ماكينة الرجل",
    "Low-to-High Cable Press" to "ضغط كابل من تحت لفوق",
    "Lying Leg Curl" to "ثني الرجل نِيم",
    "Lying Leg Extension" to "فرد الرجل نِيم",
    "Machine Hammer Curl" to "ماكينة كيرل المطرقة",
    "Machine Hip Thrust" to "دفع الأرداف على الماكينة",
    "Machine Triceps Extension" to "ماكينة فرد الترايسبس",
    "One-Arm DB Row" to "تجديف بدمبل ليد واحدة",
    "Overhead Cable Extension" to "الترايسبس فوق الراس بالكابل",
    "Overhead Press" to "ضغط الكتف واقف بالبار",
    "Overhead Triceps Extension" to "الترايسبس فوق الراس",
    "Pec Deck" to "بك ديك (فتحة الصدر)",
    "Plank" to "البلانك",
    "Preacher Curl Machine" to "ماكينة الكيرل المائل",
    "Pull-ups" to "العقلة",
    "Reverse Lunge" to "اللانج للخلف",
    "Reverse Pec Deck" to "عكس البك ديك (كتف خلفي)",
    "Romanian Deadlift" to "الرفعة الرومانية",
    "Rope Hammer Curl" to "كيرل المطرقة بالحبل",
    "Seal Row" to "تجديف نِيم على مسند",
    "Seated Cable Row" to "التجديف القاعد بالكابل",
    "Seated Calf Raise" to "سمانة قاعد",
    "Seated Leg Curl" to "ثني الرجل قاعد",
    "Seated Leg Extension" to "فرد الرجل قاعد",
    "Shoulder Press Machine" to "ماكينة ضغط الكتف",
    "Side Plank" to "بلانك جانبى",
    "Single-Leg Press" to "ليج بريس لرجل واحدة",
    "Skull Crushers" to "سكول كروشر (ترايسبس على البنش)",
    "Smith Machine Press" to "بنش على السميث",
    "Smith OHP" to "ضغط الكتف على السميث",
    "Smith Split Squat" to "سكوات رجل واحدة على السميث",
    "Smith Squat" to "السكوات على السميث",
    "Squat/Leg Press" to "سكوات أو ليج بريس",
    "Stair Master" to "السلم (ستاير ماستر)",
    "Standing Calf Machine" to "ماكينة السمانة واقف",
    "Stationary Bike" to "العجلة الثابتة",
    "Step-Up" to "الطلوع على البوكس",
    "Straight-Arm Pulldown" to "السحب بذراع مفرودة",
    "T-Bar Row" to "التى بار (تجديف مائل)",
    "Triceps Pushdown" to "دفع الترايسبس",
    "Weighted Plank" to "بلانك بوزن"
)

/** muscle words that appear inside the guide target lines, e.g. "Chest · Front delt · Triceps" */
val AR_MUSC: Map<String, String> = mapOf(
    "Abs" to "البطن",
    "Adductors" to "الداخلين",
    "Biceps" to "البيسبس",
    "Calves" to "السمانة",
    "Chest" to "الصدر",
    "Forearms" to "الساعد",
    "Front delt" to "الكتف الأمامي",
    "Glutes" to "الأرداف",
    "Hamstrings" to "خلفية الفخذ",
    "Hip flexors" to "مثنيات الورك",
    "Lats" to "الجناح",
    "Mid back" to "وسط الضهر",
    "Obliques" to "البطن المائل",
    "Quads" to "أمامية الفخذ",
    "Rear delt" to "الكتف الخلفي",
    "Side delt" to "الكتف الجانبي",
    "Traps" to "الترابيز",
    "Triceps" to "الترايسبس",
    "Upper chest" to "أعلى الصدر"
)

val AR_DAY: Map<String, String> = mapOf(
    "A" to "عليا 1", "B" to "رجل 1", "C" to "عليا 2", "D" to "رجل 2"
)

/** the six seeded quick foods, English name as stored -> Arabic label */
val AR_FOOD: Map<String, String> = mapOf(
    "Chicken breast 200g" to "صدر فراخ 200 جم",
    "3 Eggs" to "3 بيضات",
    "Greek yogurt" to "زبادي يوناني",
    "Tuna can" to "تونة علبة",
    "Whey scoop" to "سكوب بروتين",
    "Cottage cheese" to "جبنة قريش"
)

const val KG = "كجم"
const val GR = "جم"
const val KCAL = "سعرة"
const val CM = "سم"

/** Egyptian Arabic name for a stored English exercise name, or the stored name itself
 *  so a custom exercise keeps whatever the user typed. */
fun arEx(name: String): String = AR_EX[name] ?: name

/** target-muscle line, word by word, unknown words pass through untouched */
fun arTargets(text: String): String =
    text.split('·').joinToString(" · ") { t ->
        AR_MUSC[t.trim()] ?: AR_EX[t.trim()] ?: t.trim()
    }

/** day label: use the stored name when the user renamed it in Arabic, else the seeded Arabic */
fun arDay(code: String, stored: String): String =
    if (stored.any { it in 'A'..'Z' || it in 'a'..'z' }) AR_DAY[code] ?: stored else stored

/** Arabic name first, English key kept so the machine is still recognisable at the gym */
fun arNamePair(name: String): Pair<String, String> = arEx(name) to name

/** true when the stored name has no Arabic equivalent, i.e. the user typed it themselves */
fun isCustomName(name: String): Boolean = !AR_EX.containsKey(name)

val Exercise.nameAr: String get() = arEx(name)
val Variant.nameAr: String get() = arEx(name)
val Guide.targetAr: String get() = arTargets(targetText)
val Food.nameAr: String get() = AR_FOOD[name] ?: name
val FoodLog.nameAr: String get() = AR_FOOD[name] ?: name

/** a typed search term has to find "بنش برس" and "Bench Press" alike */
fun matchesQuery(name: String, q: String): Boolean {
    if (q.isEmpty()) return true
    val needle = q.lowercase(Locale.US)
    return name.lowercase(Locale.US).contains(needle) || arEx(name).lowercase(Locale.US).contains(needle)
}
