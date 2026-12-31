package com.adham.tamreen

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Exercise illustrations are vector figures rendered from pose data (percent coordinates, y down).
 * No bitmaps => zero asset weight, no licensing questions, crisp on the tablet, and it draws offline.
 * A pose is 8 points minimum: head neck hip knee ankle shoulder elbow hand,
 * optionally 5 more: knee2 ankle2 shoulder2 elbow2 hand2 (far side). Missing far-side joints
 * are derived with a small offset so a plain side pose still reads as two limbs.
 * The kit is a "|" list of kind tokens, each either one number (floor), one point (anchor, rope,
 * db, vdb, bbar) or a segment (bench, box, seat, back, plat, tread, stack, pad, cable, rail, bar,
 * pullbar, rod, dhandle, ez). A token whose arity does not match is dropped by toks(), so the
 * scanner in shots/artscan.py exists to prove none of them are malformed.
 */
data class Art(val front: Boolean, val a: String, val b: String, val pa: String, val pb: String = pa)


private val ART: Map<String, Art> = mapOf(
    "Bench Press" to Art(
        false,
        "22,50 27,50 50,55 58,42 60,58 30,48 27,38 31,29",
        "22,50 27,50 50,55 58,42 60,58 30,48 29,32 31,18",
        "floor:58|bench:18,53:52,53|bar:20,29:50,29", "floor:58|bench:18,53:52,53|bar:20,18:50,18"
    ),
    "Incline DB Press" to Art(
        false,
        "22,32 27,36 50,55 56,44 55,60 31,40 26,42 25,34",
        "22,32 27,36 50,55 56,44 55,60 31,40 26,32 21,25",
        "floor:62|bench:14,26:46,56|db:25,33", "floor:62|bench:14,26:46,56|db:21,24"
    ),
    "Lat Pulldown" to Art(
        true,
        "50,20 50,27 50,46 43,58 41,72 38,29 32,20 27,11 57,58 55,72 62,29 68,20 73,11",
        "50,22 50,29 50,48 43,59 41,72 38,31 41,34 44,38 57,59 55,72 62,31 59,34 56,38",
        "stack:44,2:56,10|cable:50,6:27,11|cable:50,6:73,11|pullbar:24,11:76,11|seat:42,48:58,56",
        "stack:44,2:56,10|cable:50,6:44,38|cable:50,6:56,38|pullbar:40,38:60,38|seat:42,48:58,56"
    ),
    "Seated Cable Row" to Art(
        false,
        "40,26 43,32 40,52 58,52 62,72 44,34 52,36 60,38",
        "40,28 43,34 40,52 58,52 62,72 44,36 46,44 46,48",
        "floor:74|seat:34,52:48,58|stack:84,16:94,58|cable:89,52:66,40|rod:60,40:70,40",
        "floor:74|seat:34,52:48,58|stack:84,16:94,58|cable:89,52:52,48|rod:46,48:58,48"
    ),
    "Lateral Raise" to Art(
        true,
        "50,17 50,24 50,46 46,65 45,84 39,26 37,38 35,50 54,65 55,84 61,26 63,38 65,50",
        "50,17 50,24 50,46 46,65 45,84 39,26 30,28 21,29 54,65 55,84 61,26 70,28 79,29",
        "db:35,50|db:65,50", "db:21,29|db:79,29"
    ),
    "Triceps Pushdown" to Art(
        false,
        "44,20 46,26 46,47 47,66 46,85 43,28 43,40 47,31",
        "45,21 47,27 46,47 47,66 46,85 44,29 45,42 50,56",
        "stack:66,8:80,44|cable:68,46:47,31|rod:43,31:53,31", "stack:66,8:80,44|cable:68,46:50,56|rod:46,56:56,56"
    ),
    "DB Curl" to Art(
        false,
        "44,19 46,25 46,46 47,65 46,84 43,27 44,38 45,50",
        "44,19 46,25 46,46 47,65 46,84 43,27 42,38 37,32",
        "db:45,50", "db:37,32"
    ),
    "Squat/Leg Press" to Art(
        false,
        "46,15 48,22 48,45 49,65 47,85 44,25 39,32 35,38",
        "38,22 42,28 46,56 58,60 47,85 41,31 37,37 33,42",
        "floor:86|bbar:42,26", "floor:86|bbar:37,31"
    ),
    "Romanian Deadlift" to Art(
        false,
        "50,15 50,22 50,45 51,64 49,85 47,24 47,37 48,48",
        "31,29 35,33 56,44 57,63 52,85 37,35 36,46 35,56",
        "floor:86|bbar:48,48", "floor:86|bbar:35,56"
    ),
    "Leg Extension" to Art(
        false,
        "36,26 39,32 38,50 54,50 54,70 42,34 40,44 40,50",
        "36,26 39,32 38,50 54,50 74,44 42,34 40,44 40,50",
        "floor:74|back:32,26:38,50|seat:36,48:56,54|pad:52,68:58,74",
        "floor:74|back:32,26:38,50|seat:36,48:56,54|pad:72,40:78,48"
    ),
    "Leg Curl" to Art(
        false,
        "34,26 37,32 36,50 52,52 52,72 40,34 38,44 38,50",
        "34,26 37,32 36,50 50,50 40,62 40,34 38,44 38,50",
        "floor:76|back:30,26:36,50|seat:34,48:54,54|pad:50,70:56,76",
        "floor:76|back:30,26:36,50|seat:34,48:54,54|pad:38,60:44,66"
    ),
    "Calf Raise" to Art(
        false,
        "50,13 50,20 50,43 50,62 48,79 47,22 45,34 44,44",
        "50,10 50,17 50,40 50,59 48,72 47,19 45,31 44,41",
        "box:38,79:62,86|rod:34,40:38,66", "box:38,72:62,79|rod:34,37:38,63"
    ),
    "Plank" to Art(
        false,
        "20,44 25,46 48,52 62,54 78,56 28,48 30,58 38,58",
        "20,42 25,44 48,50 62,52 78,54 28,46 30,56 38,56",
        "floor:60", "floor:60"
    ),
    "Overhead Press" to Art(
        false,
        "46,17 48,24 48,45 49,64 47,84 45,26 42,34 47,27",
        "47,19 49,26 48,47 49,66 47,84 46,28 48,17 50,7",
        "floor:86|bbar:47,27", "floor:86|bbar:50,7"
    ),
    "Chest-Supported Row" to Art(
        false,
        "24,30 29,34 50,52 56,44 55,60 32,38 31,46 32,52",
        "24,30 29,34 50,52 56,44 55,60 32,38 28,38 26,32",
        "floor:62|bench:18,36:48,54|db:32,52", "floor:62|bench:18,36:48,54|db:26,32"
    ),
    "Cable Fly" to Art(
        true,
        "50,17 50,24 50,46 46,65 45,84 39,26 30,30 22,33 54,65 55,84 61,26 70,30 78,33",
        "50,17 50,24 50,46 46,65 45,84 39,26 42,30 47,33 54,65 55,84 61,26 58,30 53,33",
        "cable:14,20:22,33|cable:86,20:78,33|anchor:14,20|anchor:86,20",
        "cable:14,20:47,33|cable:86,20:53,33|anchor:14,20|anchor:86,20"
    ),
    "Face Pull" to Art(
        false,
        "44,20 46,26 46,47 47,66 46,85 43,28 52,30 60,32",
        "44,21 46,27 46,47 47,66 46,85 43,29 48,26 44,28",
        "stack:70,6:84,42|cable:72,44:60,32|rope:60,32", "stack:70,6:84,42|cable:72,44:44,28|rope:44,28"
    ),
    "Hammer Curl" to Art(
        false,
        "44,19 46,25 46,46 47,65 46,84 43,27 44,38 45,50",
        "44,19 46,25 46,46 47,65 46,84 43,27 42,37 39,30",
        "vdb:45,50", "vdb:39,30"
    ),
    "Overhead Triceps Extension" to Art(
        false,
        "46,18 48,25 48,46 49,65 47,84 45,27 44,16 38,22",
        "46,18 48,25 48,46 49,65 47,84 45,27 49,17 52,7",
        "floor:86|db:38,22", "floor:86|db:52,7"
    ),
    "Hip Thrust" to Art(
        false,
        "24,44 30,46 46,58 52,44 52,58 33,47 33,52 34,55",
        "24,42 30,44 50,50 56,40 56,58 33,45 34,48 35,50",
        "floor:60|bench:20,48:34,50|bar:40,55:60,55", "floor:60|bench:20,48:34,50|bar:44,47:64,47"
    ),
    "Bulgarian Split Squat" to Art(
        false,
        "44,17 46,24 46,45 54,60 52,82 43,26 41,37 40,48 34,52 28,74 48,27 46,38 45,49",
        "38,25 41,31 44,54 56,62 52,82 40,33 39,43 38,53 32,58 26,76 45,35 44,45 43,55",
        "floor:84|db:40,48|db:45,49|box:22,58:38,78", "floor:84|db:38,53|db:43,55|box:22,58:38,78"
    ),
    "Leg Press" to Art(
        false,
        "30,40 34,44 50,56 62,42 74,32 37,46 37,52 38,56",
        "30,40 34,44 52,52 66,48 82,44 37,46 37,52 38,56",
        "floor:70|plat:70,20:78,50|back:22,34:34,52|seat:30,52:56,60",
        "floor:70|plat:86,32:94,58|back:22,34:34,52|seat:30,52:56,60"
    ),
    "Incline Walk" to Art(
        false,
        "44,15 46,22 47,43 54,60 50,80 44,24 42,35 41,46 40,56 44,74 49,25 47,36 46,47",
        "43,16 45,23 47,44 42,60 40,78 44,25 43,36 43,47 54,58 58,74 49,26 50,37 52,46",
        "floor:80|tread:30,80:70,86", "floor:80|tread:30,80:70,86"
    )
)

/** used for anything the user adds: a neutral standing barbell figure */
private val GENERIC = Art(
    false,
    "46,17 48,24 48,45 49,64 47,84 45,26 42,34 47,27",
    "47,19 49,26 48,47 49,66 47,84 46,28 48,17 50,7",
    "floor:86|bbar:47,27", "floor:86|bbar:50,7"
)

/**
 * Equipment variants keep the parent movement's body pose and redraw only the apparatus,
 * so a Hack Squat reads as a squat on a machine, not as a generic figure.
 * Null props inherit the parent's props unchanged (pure alias).
 */
private data class Pose(val src: String, val pa: String? = null, val pb: String? = null)

private val VART: Map<String, Pose> = mapOf(
    // ---------------- chest press family
    "Dumbbell Press" to Pose("Bench Press", "floor:58|bench:18,53:52,53|db:31,29", "floor:58|bench:18,53:52,53|db:31,18"),
    "Smith Machine Press" to Pose("Bench Press", "floor:58|bench:18,53:52,53|rail:16,8:16,56|rail:54,8:54,56|bar:20,29:50,29", "floor:58|bench:18,53:52,53|rail:16,8:16,56|rail:54,8:54,56|bar:20,18:50,18"),
    "Chest Press Machine" to Pose("Bench Press", "floor:58|bench:18,53:52,53|stack:80,14:94,54|dhandle:26,32:38,28", "floor:58|bench:18,53:52,53|stack:80,14:94,54|dhandle:26,20:38,16"),
    "Cable Press" to Pose("Bench Press", "floor:58|bench:18,53:52,53|stack:80,14:94,54|cable:87,50:31,29", "floor:58|bench:18,53:52,53|stack:80,14:94,54|cable:87,50:31,18"),
    "Incline Barbell Press" to Pose("Incline DB Press", "floor:62|bench:14,26:46,56|bbar:25,33", "floor:62|bench:14,26:46,56|bbar:21,24"),
    "Incline Chest Press Machine" to Pose("Incline DB Press", "floor:62|bench:14,26:46,56|stack:80,14:94,54|dhandle:22,34:32,28", "floor:62|bench:14,26:46,56|stack:80,14:94,54|dhandle:18,25:28,19"),
    "Low-to-High Cable Press" to Pose("Incline DB Press", "floor:62|bench:14,26:46,56|stack:80,50:94,86|cable:87,52:25,33", "floor:62|bench:14,26:46,56|stack:80,50:94,86|cable:87,52:21,24"),
    // ---------------- vertical pull family
    "Pull-ups" to Pose("Lat Pulldown", "pullbar:24,11:76,11", "pullbar:40,38:60,38"),
    "Assisted Pull-up Machine" to Pose("Lat Pulldown", "stack:78,18:94,62|pullbar:24,11:76,11|pad:42,52:58,60", "stack:78,18:94,62|pullbar:40,38:60,38|pad:42,52:58,60"),
    "Straight-Arm Pulldown" to Pose("Lat Pulldown", "stack:44,2:56,10|cable:50,6:27,11|cable:50,6:73,11|pullbar:24,11:76,11|back:42,48:58,56", "stack:44,2:56,10|cable:50,6:41,34|cable:50,6:59,34|pullbar:38,34:62,34|back:42,48:58,56"),
    // ---------------- row family
    "Chest-Supported Row Machine" to Pose("Chest-Supported Row", "floor:62|bench:18,36:48,54|stack:80,12:94,50|rod:28,40:38,34", "floor:62|bench:18,36:48,54|stack:80,12:94,50|rod:22,34:32,28"),
    "Chest-Supported Machine Row" to Pose("Chest-Supported Row", "floor:62|bench:18,36:48,54|stack:80,12:94,50|rod:28,40:38,34", "floor:62|bench:18,36:48,54|stack:80,12:94,50|rod:22,34:32,28"),
    "T-Bar Row" to Pose("Seated Cable Row", "floor:74|bar:66,64:46,40|plat:62,66:72,62", "floor:74|bar:66,64:40,46|plat:62,66:72,62"),
    "One-Arm DB Row" to Pose("Romanian Deadlift", "floor:86|bench:16,64:40,86|db:35,56", "floor:86|bench:16,64:40,86|db:35,40"),
    "Seal Row" to Pose("Chest-Supported Row", "floor:62|bench:16,44:54,44|db:32,52", "floor:62|bench:16,44:54,44|db:26,32"),
    "Cable Seated Row" to Pose("Seated Cable Row"),
    // ---------------- overhead press family
    "DB Shoulder Press" to Pose("Overhead Press", "floor:86|db:47,27", "floor:86|db:50,7"),
    "Shoulder Press Machine" to Pose("Overhead Press", "floor:86|stack:78,12:92,50|dhandle:42,28:52,24", "floor:86|stack:78,12:92,50|dhandle:46,10:56,6"),
    "Smith OHP" to Pose("Overhead Press", "floor:86|rail:34,4:34,84|rail:62,4:62,84|bar:38,27:56,27", "floor:86|rail:34,4:34,84|rail:62,4:62,84|bar:41,7:59,7"),
    // ---------------- lateral raise family
    "Cable Lateral Raise" to Pose("Lateral Raise", "stack:78,44:94,86|cable:86,46:35,50", "stack:78,44:94,86|cable:86,46:21,29"),
    "Lateral Raise Machine" to Pose("Lateral Raise", "seat:40,52:60,58|stack:80,12:94,50|pad:34,42:40,50", "seat:40,52:60,58|stack:80,12:94,50|pad:22,30:34,38"),
    // ---------------- curl family
    "Cable Curl" to Pose("DB Curl", "stack:62,12:78,50|cable:70,52:45,50|rod:41,50:49,50", "stack:62,12:78,50|cable:70,52:37,32|rod:33,32:41,32"),
    "Preacher Curl Machine" to Pose("DB Curl", "floor:86|bench:20,62:46,42|db:45,50", "floor:86|bench:20,62:46,42|db:37,32"),
    "EZ-Bar Curl" to Pose("DB Curl", "ez:36,52:54,48", "ez:28,34:46,30"),
    "Rope Hammer Curl" to Pose("Hammer Curl", "stack:62,12:78,50|cable:70,52:45,50|rope:45,50", "stack:62,12:78,50|cable:70,52:39,30|rope:39,30"),
    "Barbell Curl" to Pose("DB Curl", "bar:36,50:54,50", "bar:28,32:46,32"),
    "Machine Hammer Curl" to Pose("Hammer Curl", "floor:86|bench:20,62:46,42|stack:74,12:88,50|rod:41,48:49,52", "floor:86|bench:20,62:46,42|stack:74,12:88,50|rod:35,28:43,32"),
    // ---------------- triceps family
    "Overhead Cable Extension" to Pose("Triceps Pushdown", "stack:66,44:80,84|cable:73,46:47,31|rope:47,31", "stack:66,44:80,84|cable:73,46:50,56|rope:50,56"),
    "Dip Machine" to Pose("Triceps Pushdown", "floor:86|seat:34,54:56,60|stack:70,10:84,46|rod:41,32:51,32", "floor:86|seat:34,54:56,60|stack:70,10:84,46|rod:44,56:54,56"),
    "Skull Crushers" to Pose("Bench Press", "floor:58|bench:18,53:52,53|ez:23,32:41,26", "floor:58|bench:18,53:52,53|ez:23,21:41,15"),
    "Cable Overhead Extension" to Pose("Overhead Triceps Extension", "stack:76,50:92,86|cable:84,52:38,22", "stack:76,50:92,86|cable:84,52:52,7"),
    "EZ-Bar Overhead Extension" to Pose("Overhead Triceps Extension", "floor:86|ez:30,26:48,18", "floor:86|ez:44,11:62,4"),
    "Machine Triceps Extension" to Pose("Overhead Triceps Extension", "floor:86|stack:76,12:90,50|rod:34,20:44,24", "floor:86|stack:76,12:90,50|rod:48,6:58,10"),
    // ---------------- squat family
    "Hack Squat" to Pose("Squat/Leg Press", "back:32,18:44,50|plat:40,80:62,88|stack:78,8:92,44", "back:34,26:46,58|plat:44,82:66,90|stack:78,8:92,44"),
    "Smith Squat" to Pose("Squat/Leg Press", "floor:86|rail:32,4:32,84|rail:64,4:64,84|bar:34,26:50,26", "floor:86|rail:32,4:32,84|rail:64,4:64,84|bar:29,31:45,31"),
    "Goblet Squat" to Pose("Squat/Leg Press", "floor:86|db:35,38", "floor:86|db:33,42"),
    "Leg Press" to Pose("Leg Press"),
    // ---------------- hinge family
    "DB Romanian Deadlift" to Pose("Romanian Deadlift", "floor:86|db:48,48", "floor:86|db:35,56"),
    "Cable Pull-Through" to Pose("Romanian Deadlift", "floor:86|stack:74,52:90,88|cable:82,54:48,48|rope:48,48", "floor:86|stack:74,52:90,88|cable:82,54:35,56|rope:35,56"),
    "Back Extension" to Pose("Romanian Deadlift", "floor:86|pad:34,62:60,70|box:26,66:44,86", "floor:86|pad:34,58:60,66|box:26,66:44,86"),
    "Seated Leg Extension" to Pose("Leg Extension"),
    "Lying Leg Extension" to Pose("Leg Extension", "floor:74|back:56,26:50,50|seat:30,48:52,54|pad:52,68:58,74", "floor:74|back:56,26:50,50|seat:30,48:52,54|pad:72,40:78,48"),
    "Seated Leg Curl" to Pose("Leg Curl"),
    "Lying Leg Curl" to Pose("Leg Curl", "floor:76|back:56,26:50,50|seat:30,48:52,54|pad:50,70:56,76", "floor:76|back:56,26:50,50|seat:30,48:52,54|pad:38,60:44,66"),
    // ---------------- calf family
    "Standing Calf Machine" to Pose("Calf Raise", "stack:76,8:92,46|pad:42,18:58,22|box:38,79:62,86", "stack:76,8:92,46|pad:42,15:58,19|box:38,72:62,79"),
    "Seated Calf Raise" to Pose("Calf Raise", "floor:86|seat:32,58:58,64|pad:44,40:56,46", "floor:86|seat:32,58:58,64|pad:44,37:56,43"),
    "Leg-Press Calf Raise" to Pose("Leg Press", "floor:70|plat:70,20:78,50|back:22,34:34,52|seat:30,52:56,60", "floor:70|plat:80,26:88,54|back:22,34:34,52|seat:30,52:56,60"),
    "DB Calf Raise" to Pose("Calf Raise", "box:38,79:62,86|db:44,44", "box:38,72:62,79|db:44,41"),
    // ---------------- glute / lunge family
    "Machine Hip Thrust" to Pose("Hip Thrust", "floor:60|box:20,48:34,60|stack:78,16:92,54|pad:44,50:60,52", "floor:60|box:20,48:34,60|stack:78,16:92,54|pad:48,44:64,46"),
    "Glute Bridge" to Pose("Hip Thrust", "floor:60|box:20,48:34,60", "floor:60|box:20,48:34,60"),
    "Cable Kickback" to Pose("Hip Thrust", "floor:60|box:20,48:34,60|stack:78,8:92,44|cable:85,46:56,52", "floor:60|box:20,48:34,60|stack:78,8:92,44|cable:85,46:60,48"),
    "Reverse Lunge" to Pose("Bulgarian Split Squat", "floor:84|db:40,48|db:45,49", "floor:84|db:38,53|db:43,55"),
    "Step-Up" to Pose("Bulgarian Split Squat", "floor:84|box:20,58:38,80", "floor:84|box:20,58:38,80"),
    "Smith Split Squat" to Pose("Bulgarian Split Squat", "floor:84|rail:30,4:30,82|rail:64,4:64,82|bar:36,26:54,26", "floor:84|rail:30,4:30,82|rail:64,4:64,82|bar:38,33:56,33"),
    "Single-Leg Press" to Pose("Leg Press"),
    // ---------------- rear delt / fly family
    "Pec Deck" to Pose("Cable Fly", "seat:40,50:60,58|stack:42,6:58,16|pad:30,28:38,36", "seat:40,50:60,58|stack:42,6:58,16|pad:44,30:52,36"),
    "Incline DB Fly" to Pose("Incline DB Press", "floor:62|bench:14,26:46,56|db:25,34", "floor:62|bench:14,26:46,56|db:21,25"),
    "Reverse Pec Deck" to Pose("Cable Fly", "seat:40,50:60,58|stack:42,6:58,16|back:44,40:56,44|pad:36,28:44,34", "seat:40,50:60,58|stack:42,6:58,16|back:44,40:56,44|pad:26,28:34,34"),
    "DB Rear Delt Raise" to Pose("Romanian Deadlift", "floor:86|db:48,48", "floor:86|db:35,56"),
    "Band Pull-Apart" to Pose("Cable Fly", "rod:22,33:78,33", "rod:47,33:53,33"),
    // ---------------- cardio / core
    "Stair Master" to Pose("Incline Walk", "box:30,80:46,88|box:44,68:60,80|box:58,56:74,68", "box:30,80:46,88|box:44,68:60,80|box:58,56:74,68"),
    "Stationary Bike" to Pose("Leg Extension", "floor:74|seat:36,48:56,54|back:32,26:38,50|rod:52,60:62,68", "floor:74|seat:36,48:56,54|back:32,26:38,50|rod:52,60:62,68"),
    "Elliptical" to Pose("Incline Walk", "floor:80|tread:30,80:70,86|rod:32,40:42,62", "floor:80|tread:30,80:70,86|rod:32,40:42,62"),
    "Side Plank" to Pose("Plank"),
    "Hollow Hold" to Pose("Plank", "floor:60", "floor:60"),
    "Weighted Plank" to Pose("Plank", "floor:60|pad:42,44:56,48", "floor:60|pad:42,42:56,46")
)

fun artFor(name: String): Art {
    ART[name]?.let { return it }
    VART[name]?.let { v ->
        val a = ART[v.src] ?: return@let
        return a.copy(pa = v.pa ?: a.pa, pb = v.pb ?: a.pb)
    }
    return GENERIC
}

fun hasArt(name: String): Boolean = ART.containsKey(name) || VART.containsKey(name)

private val BEHIND = setOf("floor", "bench", "box", "seat", "back", "stack", "pad", "tread", "plat", "rail", "anchor")

@Composable
fun ExerciseArt(name: String, frame: Int, mod: Modifier, accent: Color = Blue) {
    val art = artFor(name)
    val pts = if (frame == 0) art.a else art.b
    val props = if (frame == 0) art.pa else art.pb
    Canvas(mod) { drawExercise(art.front, pts, props, accent) }
}

// ------------------------------------------------------------------ animated rep

/**
 * Every exercise already stores two poses and the kit for each, so an animated rep is only a timed
 * blend between them: no new assets, still vector, still offline.
 * Tempo is a real set — pause on the stretch, drive up fast, squeeze, lower slower than you pressed.
 * Driven by raw frame ticks instead of rememberInfiniteTransition: this phone runs with "reduce
 * animations" on (animator_duration_scale = 0), which collapses Compose transitions to one frame.
 */
private val EasePush = CubicBezierEasing(0.10f, 0.60f, 0.30f, 1.0f)
private val EaseLower = CubicBezierEasing(0.40f, 0.0f, 0.70f, 0.55f)
private val Blanks = Regex("\\s+")

private const val CARDIO_MS = 1000
private const val REP_MS = 2600

/** where inside the rep a moment belongs: 0 = start pose, 1 = end pose */
private fun repPhase(ms: Float, cardio: Boolean): Float {
    val f = (if (cardio) ms % CARDIO_MS else ms % REP_MS) / (if (cardio) CARDIO_MS else REP_MS)
    return when {
        cardio -> if (f < 0.5f) EasePush.transform(f * 2f) else 1f - EaseLower.transform((f - 0.5f) * 2f)
        f < 0.10f -> 0f
        f < 0.40f -> EasePush.transform((f - 0.10f) / 0.30f)
        f < 0.50f -> 1f
        else -> 1f - EaseLower.transform((f - 0.50f) / 0.50f)
    }
}

@Composable
fun ExerciseArtAnim(
    name: String,
    mod: Modifier,
    accent: Color = Blue,
    cardio: Boolean = false,
    still: Boolean = false
) {
    val art = artFor(name)
    if (still || art.a == art.b) {
        Canvas(mod) { drawExercise(art.front, art.a, art.pa, accent) }
        return
    }
    val j0 = remember(art) { joints(art.a) }
    val j1 = remember(art) { joints(art.b) }
    val p0 = remember(art) { toks(art.pa) }
    val p1 = remember(art) { toks(art.pb) }
    val ms = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(art, cardio) {
        var first = -1L
        var sent = -30f
        while (true) {
            val frame = withFrameNanos { it }
            if (first < 0) first = frame
            val elapsed = (frame - first) / 1_000_000f
            if (elapsed - sent >= 30f) {
                sent = elapsed
                ms.floatValue = elapsed
            }
        }
    }
    Canvas(mod) {
        val t = repPhase(ms.floatValue, cardio)
        drawExercise(art.front, blend(j0, j1, t), blendToks(p0, p1, t), accent)
    }
}

private fun joints(spec: String): List<FloatArray> =
    spec.trim().split(Blanks).mapNotNull { pair ->
        val c = pair.split(",")
        if (c.size < 2) return@mapNotNull null
        val x = c[0].toFloatOrNull(); val y = c[1].toFloatOrNull()
        if (x == null || y == null) null else floatArrayOf(x, y)
    }

private class Tok(val kind: String, val n: List<Float>)

/** number of percent values each kit token expects: one height, one point, or a segment */
private val ONE_NUM = setOf("floor")
private val ONE_PT = setOf("anchor", "rope", "db", "vdb", "bbar")

private fun toks(spec: String): List<Tok> =
    spec.split("|").mapNotNull { raw ->
        val parts = raw.trim().split(":")
        val kind = parts[0]
        if (kind.isEmpty()) return@mapNotNull null
        val nums = ArrayList<Float>(4)
        for (i in 1 until parts.size) for (v in parts[i].split(",")) v.trim().toFloatOrNull()?.let { nums.add(it) }
        val fits = when {
            kind in ONE_NUM -> nums.size <= 1
            kind in ONE_PT -> nums.size == 2
            else -> nums.size == 4
        }
        if (!fits) null else Tok(kind, nums)
    }

private fun blend(a: List<FloatArray>, b: List<FloatArray>, t: Float): List<FloatArray> {
    if (a.size != b.size) return if (t < 0.5f) a else b
    return List(a.size) { i ->
        val x = a[i]; val y = b[i]
        floatArrayOf(x[0] + (y[0] - x[0]) * t, x[1] + (y[1] - x[1]) * t)
    }
}

private fun blendToks(a: List<Tok>, b: List<Tok>, t: Float): List<Tok> {
    if (a.size != b.size) return if (t < 0.5f) a else b
    return List(a.size) { i ->
        val x = a[i]; val y = b[i]
        if (x.kind != y.kind || x.n.size != y.n.size) { if (t < 0.5f) x else y }
        else Tok(x.kind, List(x.n.size) { k -> x.n[k] + (y.n[k] - x.n[k]) * t })
    }
}

/** figure + kit from pose strings; the animation path passes the already parsed lists */
private fun DrawScope.drawExercise(front: Boolean, pts: String, props: String, accent: Color) =
    drawExercise(front, joints(pts), toks(props), accent)

/** figure + kit into a canvas; coordinates are percentages of the canvas box */
// ------------------------------------------------------------- art palette
/**
 * The figure and the kit keep their own colours so a guide reads the same on the card, in the
 * library tile and full screen; only the shirt and the plates follow the accent the caller passes.
 */
private val Skin = Color(0xFFE3B58F)
private val SkinFar = Color(0xFFB98F6C)
private val Shorts = Color(0xFF253449)
private val ShortsFar = Color(0xFF1D2939)
private val ShoeC = Color(0xFFE9EEF5)
private val Hair = Color(0xFF2B2119)
private val Steel = Color(0xFF9EB2CB)
private val SteelDim = Color(0xFF63768F)
private val Frame = Color(0xFF31405A)
private val FrameHi = Color(0xFF465B7C)
private val FrameLo = Color(0xFF232F42)
private val Upholstery = Color(0xFF2C3A50)
private val UpholsteryHi = Color(0xFF3E5170)
private val Slab = Color(0xFF4A5C79)
private val CableC = Color(0xFFC3D0E0)
private val RopeC = Color(0xFFB08D57)
private val Rubber = Color(0xFF1A2331)
private val Shadow = Color(0x40000000)
private val Hole = Color(0x66000000)

private const val RAD = 57.29578f

/** where the ground is, so seats, benches and cable frames can stand on it */
private fun floorOf(props: List<Tok>, h: Float): Float {
    val f = props.firstOrNull { it.kind == "floor" && it.n.isNotEmpty() } ?: return h * 0.9f
    return f.n[0] / 100f * h
}

private fun DrawScope.ovalAt(c: Color, ctr: Offset, deg: Float, along: Float, perp: Float) {
    rotate(deg, ctr) { drawOval(c, Offset(-along, -perp), Size(along * 2f, perp * 2f)) }
}

/** figure + kit into a canvas; coordinates are percentages of the canvas box */
private fun DrawScope.drawExercise(front: Boolean, pts: List<FloatArray>, props: List<Tok>, accent: Color) {
    val w = size.width
    val h = size.height
    val s = minOf(w, h)
    if (pts.size < 8) return
    fun at(i: Int) = Offset(pts[i][0] / 100f * w, pts[i][1] / 100f * h)
    val hd = at(0); val nx = at(1); val hp = at(2); val kn = at(3); val an = at(4)
    val sn = at(5); val el = at(6); val hn = at(7)
    val far = if (pts.size >= 13) (8..12).map { at(it) } else listOf(
        kn + Offset(s * 0.035f, s * 0.012f),
        an + Offset(s * 0.045f, s * 0.012f),
        sn + Offset(s * 0.03f, s * 0.018f),
        el + Offset(s * 0.03f, s * 0.018f),
        hn + Offset(s * 0.03f, s * 0.018f)
    )
    val kn2 = far[0]; val an2 = far[1]; val sn2 = far[2]; val el2 = far[3]; val hn2 = far[4]
    val fy = floorOf(props, h)
    val skinN = Skin
    val skinF = SkinFar.copy(alpha = 0.92f)
    val shirt = accent
    val shirtF = accent.copy(alpha = 0.5f)
    val trunkW = s * if (front) 0.112f else 0.104f
    val thighW = s * 0.082f
    val calfW = s * 0.058f
    val armW = s * 0.058f
    val foreW = s * 0.046f

    groundShadow((0 until pts.size).map { at(it) }, fy, s)
    drawProps(props, behind = true, accent, fy)
    // far side, then the near leg, so the shirt hem can sit over both hips
    leg(hp, kn2, an2, thighW * 0.86f, calfW * 0.86f, ShortsFar, skinF, s)
    arm(sn2, el2, hn2, armW * 0.86f, foreW * 0.86f, shirtF, skinF)
    leg(hp, kn, an, thighW, calfW, Shorts, skinN, s)
    trunk(nx, sn, sn2, hp, front, trunkW, shirt, s)
    headOf(hd, nx, s, skinN)
    arm(sn, el, hn, armW, foreW, shirt, skinN)
    hand(hn2, foreW * 0.86f, skinF)
    hand(hn, foreW, skinN)
    shoe(an2, front, s, ShoeC.copy(alpha = 0.55f))
    shoe(an, front, s, ShoeC)
    drawProps(props, behind = false, accent, fy)
}

/** thigh + shin as filled capsules, a rounded knee, and a shorts panel over the top of the leg */
private fun DrawScope.leg(
    hip: Offset, knee: Offset, ank: Offset,
    wUp: Float, wLow: Float, shortC: Color, skin: Color, s: Float
) {
    drawLine(skin, hip, knee, wUp, StrokeCap.Round)
    drawLine(skin, knee, ank, wLow, StrokeCap.Round)
    drawCircle(skin, wUp * 0.46f, knee)
    val hem = hip + (knee - hip) * 0.42f
    drawLine(shortC, hip, hem, wUp * 1.16f, StrokeCap.Round)
    drawCircle(shortC, wUp * 0.58f, hem)
}

/** upper arm + forearm with a short sleeve over the deltoid */
private fun DrawScope.arm(sh: Offset, elb: Offset, hn: Offset, wUp: Float, wLow: Float, shirt: Color, skin: Color) {
    drawLine(skin, sh, elb, wUp, StrokeCap.Round)
    drawLine(skin, elb, hn, wLow, StrokeCap.Round)
    drawCircle(skin, wUp * 0.44f, elb)
    val cuff = sh + (elb - sh) * 0.44f
    drawLine(shirt, sh, cuff, wUp * 1.18f, StrokeCap.Round)
    drawCircle(shirt, wUp * 0.59f, cuff)
}

/**
 * torso as a filled quad from the shoulder girdle to the hips, edges softened with round caps,
 * plus a shoulder bar so the deltoids read as mass instead of a stick junction
 */
private fun DrawScope.trunk(
    nx: Offset, sn: Offset, sn2: Offset, hp: Offset,
    front: Boolean, w: Float, shirt: Color, s: Float
) {
    val sh = if (front) Offset((sn.x + sn2.x) / 2f, (sn.y + sn2.y) / 2f)
    else Offset((nx.x + sn.x) / 2f, (nx.y + sn.y) / 2f)
    val d = hp - sh
    val len = hypot(d.x, d.y)
    if (len < 1f) { drawCircle(shirt, w * 0.5f, sh); return }
    val u = Offset(d.x / len, d.y / len)
    val pv = Offset(-u.y, u.x)
    val span = hypot(sn.x - sn2.x, sn.y - sn2.y)
    val shHalf = if (front) max(span / 2f + w * 0.10f, w * 0.44f) else w * 0.54f
    val hipHalf = shHalf * (if (front) 0.72f else 0.64f)
    val p1 = sh + pv * shHalf
    val p2 = hp + pv * hipHalf
    val p3 = hp - pv * hipHalf
    val p4 = sh - pv * shHalf
    drawPath(
        Path().apply {
            moveTo(p1.x, p1.y); lineTo(p2.x, p2.y); lineTo(p3.x, p3.y); lineTo(p4.x, p4.y); close()
        }, shirt
    )
    val soft = w * 0.24f
    drawLine(shirt, p1, p2, soft, StrokeCap.Round)
    drawLine(shirt, p4, p3, soft, StrokeCap.Round)
    drawLine(shirt, p1, p4, soft, StrokeCap.Round)
    if (front) drawLine(shirt, sn, sn2, w * 0.40f, StrokeCap.Round)
    else drawLine(shirt, nx, sn, w * 0.44f, StrokeCap.Round)
    val hemP = sh + (hp - sh) * 0.88f
    drawLine(
        shirt.copy(alpha = 0.72f), hemP + pv * hipHalf, hemP - pv * hipHalf,
        max(s * 0.014f, w * 0.13f), StrokeCap.Round
    )
}

/** skull on a neck with a hair cap, so the head reads as a head at card size */
private fun DrawScope.headOf(hd: Offset, nx: Offset, s: Float, skin: Color) {
    val r = s * 0.063f
    val c = hd + Offset(0f, -r * 0.40f)
    drawLine(skin, nx, Offset(c.x, c.y + r * 0.55f), s * 0.036f, StrokeCap.Round)
    drawCircle(skin, r, c)
    drawArc(
        Hair, 168f, 204f, false,
        topLeft = Offset(c.x - r, c.y - r), size = Size(r * 2f, r * 2f),
        style = Stroke(width = r * 0.52f)
    )
}

private fun DrawScope.hand(a: Offset, w: Float, c: Color) = drawCircle(c, w * 0.60f, a)

private fun DrawScope.shoe(a: Offset, front: Boolean, s: Float, c: Color) {
    val l = s * 0.058f
    if (front) drawLine(c, a, a + Offset(0f, l * 0.60f), s * 0.046f, StrokeCap.Round)
    else drawLine(c, a - Offset(l * 0.16f, 0f), a + Offset(l, l * 0.14f), s * 0.044f, StrokeCap.Round)
}

/** soft contact shadow under the whole figure, anchored to the floor line */
private fun DrawScope.groundShadow(pts: List<Offset>, fy: Float, s: Float) {
    if (pts.isEmpty()) return
    var lo = pts[0].x
    var hi = pts[0].x
    for (p in pts) {
        if (p.x < lo) lo = p.x
        if (p.x > hi) hi = p.x
    }
    val cx = (lo + hi) / 2f
    val half = max((hi - lo) / 2f + s * 0.04f, s * 0.16f)
    drawOval(Shadow, Offset(cx - half, fy - s * 0.032f), Size(half * 2f, s * 0.062f))
}

private fun DrawScope.drawProps(props: List<Tok>, behind: Boolean, accent: Color, fy: Float) {
    if (props.isEmpty()) return
    val w = size.width
    val h = size.height
    val s = minOf(w, h)
    for (t in props) {
        val kind = t.kind
        if ((kind in BEHIND) != behind) continue
        fun pt(i: Int) = Offset(t.n[2 * i] / 100f * w, t.n[2 * i + 1] / 100f * h)
        val plate = accent
        when (kind) {
            "floor" -> {
                val y = fy
                drawLine(Color(0xFF384963), Offset(0f, y), Offset(w, y), 2f)
            }

            "bench" -> benchPad(pt(0), pt(1), s, fy)
            "box" -> platform(pt(0), pt(1), s)
            "seat" -> seatPad(pt(0), pt(1), s, fy)
            "back" -> backPad(pt(0), pt(1), s, fy)
            "plat" -> footPlate(pt(0), pt(1), s)
            "tread" -> treadmill(pt(0), pt(1), s)
            "stack" -> weightStack(pt(0), pt(1), s, plate)
            "pad" -> rollerPad(pt(0), pt(1), s)
            "cable" -> cableRun(pt(0), pt(1), s)
            "anchor" -> cablePost(pt(0), s, fy)
            "rail" -> guideRail(pt(0), pt(1), s)
            "bar" -> barbell(pt(0), pt(1), s, plate)
            "pullbar" -> latBar(pt(0), pt(1), s)
            "rod" -> handleBar(pt(0), pt(1), s)
            "dhandle" -> dHandle(pt(0), pt(1), s)
            "ez" -> ezBar(pt(0), pt(1), s, plate)
            "rope" -> ropeHandle(pt(0), s)
            "db" -> dumbbell(pt(0), s, plate)
            "vdb" -> roundDumbbell(pt(0), s, plate)
            "bbar" -> barbellEnd(pt(0), s, plate)
        }
    }
}

/** flat or inclined bench: upholstery with a highlight, legs to the floor, a base bar under it */
private fun DrawScope.benchPad(a: Offset, b: Offset, s: Float, fy: Float) {
    val d = b - a
    val len = hypot(d.x, d.y)
    if (len < 2f) return
    val u = Offset(d.x / len, d.y / len)
    var pv = Offset(-u.y, u.x)
    if (pv.y > 0f) pv = Offset(-pv.x, -pv.y)
    val pw = s * 0.054f
    val l1 = a + u * (len * 0.18f)
    val l2 = a + u * (len * 0.82f)
    drawLine(SteelDim, l1, Offset(l1.x, fy), s * 0.024f)
    drawLine(SteelDim, l2, Offset(l2.x, fy), s * 0.024f)
    drawLine(Frame, Offset(l1.x - s * 0.04f, fy), Offset(l2.x + s * 0.04f, fy), s * 0.022f, StrokeCap.Round)
    drawLine(Upholstery, a, b, pw, StrokeCap.Round)
    drawLine(UpholsteryHi, a + pv * pw * 0.30f, b + pv * pw * 0.30f, pw * 0.30f, StrokeCap.Round)
    val hi = if (a.y <= b.y) a else b
    if (abs(u.y) > 0.16f) drawLine(Steel, hi, hi + Offset(0f, -s * 0.055f), s * 0.02f, StrokeCap.Round)
}

/** step / platform box drawn with a top and a side face so it has volume */
private fun DrawScope.platform(a: Offset, b: Offset, s: Float) {
    val l = min(a.x, b.x); val r = max(a.x, b.x)
    val t = min(a.y, b.y); val bt = max(a.y, b.y)
    val d = min(s * 0.055f, (r - l) * 0.4f)
    drawRect(Frame, Offset(l, t), Size(r - l, bt - t))
    drawPath(
        Path().apply {
            moveTo(l, t); lineTo(r, t); lineTo(r + d, t - d); lineTo(l + d, t - d); close()
        }, FrameHi
    )
    drawPath(
        Path().apply {
            moveTo(r, t); lineTo(r, bt); lineTo(r + d, bt - d); lineTo(r + d, t - d); close()
        }, FrameLo
    )
    drawLine(SteelDim, Offset(l, t), Offset(r, t), max(1.5f, s * 0.010f))
}

private fun DrawScope.seatPad(a: Offset, b: Offset, s: Float, fy: Float) {
    val mid = Offset((a.x + b.x) / 2f, (a.y + b.y) / 2f)
    drawLine(SteelDim, mid, Offset(mid.x, max(fy, mid.y)), s * 0.028f)
    drawLine(Upholstery, a, b, s * 0.050f, StrokeCap.Round)
    drawLine(UpholsteryHi, a, b, s * 0.022f, StrokeCap.Round)
}

/** back pad riding on two rails — an angled sled for leg press and hack squat */
private fun DrawScope.backPad(a: Offset, b: Offset, s: Float, fy: Float) {
    val d = b - a
    val len = hypot(d.x, d.y)
    if (len < 2f) return
    val u = Offset(d.x / len, d.y / len)
    val pv = Offset(-u.y, u.x)
    val gap = s * 0.050f
    val lo = if (a.y >= b.y) a else b
    val footY = max(fy, lo.y)
    for (sgn in floatArrayOf(-1f, 1f)) {
        val o = pv * (gap * sgn)
        drawLine(SteelDim, a + o, b + o, s * 0.018f, StrokeCap.Round)
        drawLine(SteelDim, b + o, Offset(b.x + o.x, footY), s * 0.016f)
    }
    drawLine(Upholstery, a, b, s * 0.048f, StrokeCap.Round)
    drawLine(UpholsteryHi, a, b, s * 0.020f, StrokeCap.Round)
}

/** the plate you push with your feet, on a carriage that slides in a sled */
private fun DrawScope.footPlate(a: Offset, b: Offset, s: Float) {
    val d = b - a
    val len = hypot(d.x, d.y)
    if (len < 2f) return
    val u = Offset(d.x / len, d.y / len)
    var pv = Offset(-u.y, u.x)
    if (pv.x < 0f) pv = Offset(-pv.x, -pv.y)
    val back = pv * (s * 0.075f)
    drawLine(SteelDim, a + back, b + back, s * 0.052f, StrokeCap.Round)
    drawLine(SteelDim, a + back * 0.35f, a + back, s * 0.020f)
    drawLine(SteelDim, b + back * 0.35f, b + back, s * 0.020f)
    drawLine(Steel, a, b, s * 0.034f, StrokeCap.Round)
    for (f in floatArrayOf(0.30f, 0.50f, 0.70f)) {
        val p = a + u * (len * f)
        drawLine(FrameHi, p - pv * (s * 0.012f), p + pv * (s * 0.012f), s * 0.012f)
    }
}

private fun DrawScope.treadmill(a: Offset, b: Offset, s: Float) {
    drawLine(Frame, a, b, s * 0.052f, StrokeCap.Round)
    drawLine(SteelDim, a, b, s * 0.016f, StrokeCap.Round)
    drawCircle(SteelDim, s * 0.026f, a)
    drawCircle(SteelDim, s * 0.026f, b)
    drawLine(SteelDim, Offset(b.x - s * 0.01f, b.y - s * 0.02f), Offset(b.x - s * 0.01f, b.y - s * 0.22f), s * 0.022f)
    drawLine(FrameHi, Offset(b.x - s * 0.10f, b.y - s * 0.24f), Offset(b.x + s * 0.03f, b.y - s * 0.20f), s * 0.048f, StrokeCap.Round)
}

/** selectorised weight tower: housing, guide rods, stacked plates, pin and a top pulley */
private fun DrawScope.weightStack(a: Offset, b: Offset, s: Float, plate: Color) {
    val l = min(a.x, b.x); val r = max(a.x, b.x)
    val t = min(a.y, b.y); val bt = max(a.y, b.y)
    val wd = r - l
    val ht = bt - t
    if (wd < 2f || ht < 4f) return
    drawRect(Frame, Offset(l, t), Size(wd, ht))
    drawLine(SteelDim, Offset(l + wd * 0.14f, t), Offset(l + wd * 0.14f, bt), s * 0.012f)
    drawLine(SteelDim, Offset(r - wd * 0.14f, t), Offset(r - wd * 0.14f, bt), s * 0.012f)
    val ph = s * 0.026f
    var y = t + s * 0.024f
    var k = 0
    while (y + ph < bt - s * 0.008f) {
        drawRect(if (k == 1) plate else Slab, Offset(l + wd * 0.07f, y), Size(wd * 0.86f, ph))
        y += ph * 1.6f
        k++
    }
    drawLine(FrameHi, Offset(l - s * 0.012f, t), Offset(r + s * 0.012f, t), s * 0.024f)
    drawCircle(Steel, s * 0.026f, Offset((l + r) / 2f, t - s * 0.030f))
}

/** padded roller or thigh block on a steel arm */
private fun DrawScope.rollerPad(a: Offset, b: Offset, s: Float) {
    drawLine(SteelDim, a, b, s * 0.022f, StrokeCap.Round)
    drawLine(Upholstery, a, b, s * 0.058f, StrokeCap.Round)
    drawLine(UpholsteryHi, a, b, s * 0.024f, StrokeCap.Round)
    drawCircle(Steel, s * 0.024f, a)
    drawCircle(Steel, s * 0.024f, b)
}

/** cable run with a pulley wheel at its upper anchor */
private fun DrawScope.cableRun(a: Offset, b: Offset, s: Float) {
    drawLine(CableC, a, b, max(2f, s * 0.013f))
    val top = if (a.y <= b.y) a else b
    drawCircle(Bg3, s * 0.030f, top)
    drawCircle(Steel, s * 0.030f, top, style = Stroke(width = s * 0.013f))
}

/** upright of a cable / cross-over station: post, top pulley, base foot */
private fun DrawScope.cablePost(a: Offset, s: Float, fy: Float) {
    val baseY = max(fy, a.y + s * 0.12f)
    drawLine(Frame, Offset(a.x, a.y), Offset(a.x, baseY), s * 0.030f)
    drawLine(FrameHi, Offset(a.x, a.y - s * 0.05f), Offset(a.x, a.y), s * 0.024f)
    drawCircle(Bg3, s * 0.032f, a)
    drawCircle(Steel, s * 0.032f, a, style = Stroke(width = s * 0.014f))
    drawLine(SteelDim, Offset(a.x - s * 0.05f, baseY), Offset(a.x + s * 0.05f, baseY), s * 0.022f, StrokeCap.Round)
}

/** Smith machine rail: a channel with the hook notches the bar rests in */
private fun DrawScope.guideRail(a: Offset, b: Offset, s: Float) {
    drawLine(Frame, a, b, s * 0.044f, StrokeCap.Round)
    drawLine(SteelDim, a, b, s * 0.016f, StrokeCap.Round)
    val d = b - a
    val len = hypot(d.x, d.y)
    if (len < s * 0.2f) return
    val u = Offset(d.x / len, d.y / len)
    val pv = Offset(-u.y, u.x) * (s * 0.030f)
    var f = 0.18f
    while (f < 0.95f) {
        val p = a + u * (len * f)
        drawLine(Steel, p - pv, p + pv, s * 0.014f, StrokeCap.Round)
        f += 0.21f
    }
}

/** barbell along its length: shaft plus a plate pair and a collar at each end */
private fun DrawScope.barbell(a: Offset, b: Offset, s: Float, plate: Color) {
    val d = b - a
    val len = hypot(d.x, d.y)
    if (len < 3f) return
    val u = Offset(d.x / len, d.y / len)
    val deg = (atan2(u.y.toDouble(), u.x.toDouble()) * RAD).toFloat()
    drawLine(Steel, a - u * (len * 0.02f), b + u * (len * 0.02f), s * 0.026f, StrokeCap.Round)
    barEnd(a, Offset(-u.x, -u.y), deg, s, plate)
    barEnd(b, u, deg, s, plate)
}

/** one end of a loaded bar: collar, smaller inner plate, bigger outer plate, hub */
private fun DrawScope.barEnd(end: Offset, out: Offset, deg: Float, s: Float, plate: Color) {
    ovalAt(SteelDim, end + out * (s * 0.034f), deg, s * 0.016f, s * 0.050f)
    ovalAt(plate.copy(alpha = 0.8f), end + out * (s * 0.062f), deg, s * 0.020f, s * 0.076f)
    ovalAt(plate, end + out * (s * 0.100f), deg, s * 0.024f, s * 0.110f)
    ovalAt(Hole, end + out * (s * 0.100f), deg, s * 0.026f, s * 0.020f)
}

/** wide lat-pulldown / pull-up bar: shallow arc, swept ends, grip caps */
private fun DrawScope.latBar(a: Offset, b: Offset, s: Float) {
    val mid = Offset((a.x + b.x) / 2f, (a.y + b.y) / 2f)
    val pa = a + Offset(0f, s * 0.022f)
    val pb = b + Offset(0f, s * 0.022f)
    drawPath(
        Path().apply { moveTo(pa.x, pa.y); quadraticBezierTo(mid.x, mid.y - s * 0.055f, pb.x, pb.y) },
        Steel, style = Stroke(width = s * 0.026f, cap = StrokeCap.Round)
    )
    drawCircle(Rubber, s * 0.026f, pa)
    drawCircle(Rubber, s * 0.026f, pb)
}

/** straight cable handle / machine lever */
private fun DrawScope.handleBar(a: Offset, b: Offset, s: Float) {
    drawLine(Steel, a, b, s * 0.024f, StrokeCap.Round)
    drawCircle(Rubber, s * 0.025f, a)
    drawCircle(Rubber, s * 0.025f, b)
}

/** D-handle: straight grip with the curved back plate that meets the cable */
private fun DrawScope.dHandle(a: Offset, b: Offset, s: Float) {
    val d = b - a
    val len = hypot(d.x, d.y)
    if (len > 1f) {
        val pv = Offset(-d.y / len, d.x / len) * (s * 0.058f)
        val mid = Offset((a.x + b.x) / 2f, (a.y + b.y) / 2f)
        drawPath(
            Path().apply {
                moveTo(a.x, a.y); quadraticBezierTo(mid.x + pv.x, mid.y + pv.y, b.x, b.y)
            }, SteelDim, style = Stroke(width = s * 0.018f, cap = StrokeCap.Round)
        )
    }
    drawLine(Steel, a, b, s * 0.028f, StrokeCap.Round)
    drawCircle(Rubber, s * 0.024f, a)
    drawCircle(Rubber, s * 0.024f, b)
}

/** EZ bar: cambered middle grips so it never reads as a straight bar */
private fun DrawScope.ezBar(a: Offset, b: Offset, s: Float, plate: Color) {
    val d = b - a
    val len = hypot(d.x, d.y)
    if (len < 3f) return
    val u = Offset(d.x / len, d.y / len)
    var pv = Offset(-u.y, u.x)
    if (pv.y > 0f) pv = Offset(-pv.x, -pv.y)
    val lift = s * 0.042f
    val deg = (atan2(u.y.toDouble(), u.x.toDouble()) * RAD).toFloat()
    fun at(f: Float, up: Float) = a + u * (len * f) + pv * up
    drawPath(
        Path().apply {
            val p0 = at(0f, 0f)
            moveTo(p0.x, p0.y)
            lineTo(at(0.20f, 0f).x, at(0.20f, 0f).y)
            quadraticBezierTo(at(0.30f, lift).x, at(0.30f, lift).y, at(0.40f, lift).x, at(0.40f, lift).y)
            lineTo(at(0.60f, lift).x, at(0.60f, lift).y)
            quadraticBezierTo(at(0.70f, lift).x, at(0.70f, lift).y, at(0.80f, 0f).x, at(0.80f, 0f).y)
            lineTo(at(1f, 0f).x, at(1f, 0f).y)
        },
        Steel, style = Stroke(width = s * 0.024f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    barEnd(at(0.04f, 0f), Offset(-u.x, -u.y), deg, s, plate)
    barEnd(at(0.96f, 0f), u, deg, s, plate)
}

/** triceps rope: knot at the top, two strands hanging in a loop, stub ends */
private fun DrawScope.ropeHandle(a: Offset, s: Float) {
    val top = Offset(a.x, a.y - s * 0.070f)
    val l0 = Offset(a.x - s * 0.042f, a.y - s * 0.018f)
    val r0 = Offset(a.x + s * 0.042f, a.y - s * 0.018f)
    drawLine(RopeC, l0, top, s * 0.022f, StrokeCap.Round)
    drawLine(RopeC, r0, top, s * 0.022f, StrokeCap.Round)
    drawPath(
        Path().apply {
            moveTo(l0.x, l0.y)
            quadraticBezierTo(a.x - s * 0.062f, a.y + s * 0.055f, a.x - s * 0.030f, a.y + s * 0.072f)
        }, RopeC, style = Stroke(width = s * 0.026f, cap = StrokeCap.Round)
    )
    drawPath(
        Path().apply {
            moveTo(r0.x, r0.y)
            quadraticBezierTo(a.x + s * 0.062f, a.y + s * 0.055f, a.x + s * 0.030f, a.y + s * 0.072f)
        }, RopeC, style = Stroke(width = s * 0.026f, cap = StrokeCap.Round)
    )
    drawCircle(Steel, s * 0.018f, top)
}

/** dumbbell with hex heads on a knurled handle */
private fun DrawScope.dumbbell(a: Offset, s: Float, plate: Color) {
    val hx = s * 0.052f
    drawLine(Steel, Offset(a.x - hx * 1.05f, a.y), Offset(a.x + hx * 1.05f, a.y), s * 0.026f, StrokeCap.Round)
    hexHead(Offset(a.x - hx * 1.55f, a.y), s * 0.050f, plate)
    hexHead(Offset(a.x + hx * 1.55f, a.y), s * 0.050f, plate)
}

private fun DrawScope.hexHead(c: Offset, r: Float, col: Color) {
    val p = Path()
    for (i in 0 until 6) {
        val ang = Math.toRadians((60 * i - 30).toDouble())
        val x = c.x + cos(ang).toFloat() * r * 0.66f
        val y = c.y + sin(ang).toFloat() * r
        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.close()
    drawPath(p, col)
    drawPath(p, Hole, style = Stroke(width = size.minDimension * 0.012f))
    drawCircle(SteelDim, r * 0.26f, c)
}

/** dumbbell seen with round heads stacked along a vertical handle */
private fun DrawScope.roundDumbbell(a: Offset, s: Float, plate: Color) {
    val hy = s * 0.048f
    drawLine(Steel, Offset(a.x, a.y - hy * 1.05f), Offset(a.x, a.y + hy * 1.05f), s * 0.026f, StrokeCap.Round)
    disc(Offset(a.x, a.y - hy * 1.55f), s * 0.048f, plate)
    disc(Offset(a.x, a.y + hy * 1.55f), s * 0.048f, plate)
}

/** barbell seen end-on: plate rims, collar and sleeve hub */
private fun DrawScope.barbellEnd(c: Offset, s: Float, plate: Color) {
    drawCircle(plate.copy(alpha = 0.55f), s * 0.100f, c)
    drawCircle(plate, s * 0.082f, c)
    drawCircle(SteelDim, s * 0.048f, c)
    drawCircle(Steel, s * 0.030f, c)
    drawCircle(Hole, s * 0.013f, c)
}

private fun DrawScope.disc(c: Offset, r: Float, col: Color) {
    drawCircle(col.copy(alpha = 0.92f), r, c)
    drawCircle(col.copy(alpha = 0.35f), r * 1.24f, c, style = Stroke(width = size.minDimension * 0.012f))
    drawCircle(Hole, r * 0.26f, c)
}

// ------------------------------------------------------------------ muscle body
private val FRONT = mapOf(
    "chest" to listOf(Offset(0.38f, 0.33f), Offset(0.62f, 0.33f)),
    "frontDelt" to listOf(Offset(0.31f, 0.28f), Offset(0.69f, 0.28f)),
    "biceps" to listOf(Offset(0.28f, 0.40f), Offset(0.72f, 0.40f)),
    "forearms" to listOf(Offset(0.25f, 0.52f), Offset(0.75f, 0.52f)),
    "abs" to listOf(Offset(0.50f, 0.46f)),
    "obliques" to listOf(Offset(0.42f, 0.48f), Offset(0.58f, 0.48f)),
    "quads" to listOf(Offset(0.42f, 0.68f), Offset(0.58f, 0.68f)),
    "hipFlexors" to listOf(Offset(0.45f, 0.58f), Offset(0.55f, 0.58f)),
    "adductors" to listOf(Offset(0.50f, 0.63f)),
    "calves" to listOf(Offset(0.42f, 0.85f), Offset(0.58f, 0.85f)),
    "lats" to listOf(Offset(0.38f, 0.39f), Offset(0.62f, 0.39f)),
    "traps" to listOf(Offset(0.43f, 0.25f), Offset(0.57f, 0.25f)),
    "glutes" to listOf(Offset(0.43f, 0.57f), Offset(0.57f, 0.57f)),
    "hams" to listOf(Offset(0.42f, 0.72f), Offset(0.58f, 0.72f)),
    "midback" to listOf(Offset(0.50f, 0.35f)),
    "rearDelt" to listOf(Offset(0.31f, 0.31f), Offset(0.69f, 0.31f)),
    "triceps" to listOf(Offset(0.27f, 0.42f), Offset(0.73f, 0.42f)),
    "sideDelt" to listOf(Offset(0.275f, 0.325f), Offset(0.725f, 0.325f))
)

/** spots for a figure seen from behind — no chest/abs/quads here, that is the front map */
private val BACK = mapOf(
    "traps" to listOf(Offset(0.44f, 0.285f), Offset(0.56f, 0.285f)),
    "midback" to listOf(Offset(0.43f, 0.36f), Offset(0.57f, 0.36f)),
    "lats" to listOf(Offset(0.36f, 0.41f), Offset(0.64f, 0.41f)),
    "rearDelt" to listOf(Offset(0.295f, 0.30f), Offset(0.705f, 0.30f)),
    "sideDelt" to listOf(Offset(0.272f, 0.325f), Offset(0.728f, 0.325f)),
    "triceps" to listOf(Offset(0.245f, 0.45f), Offset(0.755f, 0.45f)),
    "biceps" to listOf(Offset(0.26f, 0.40f), Offset(0.74f, 0.40f)),
    "forearms" to listOf(Offset(0.205f, 0.57f), Offset(0.795f, 0.57f)),
    "glutes" to listOf(Offset(0.43f, 0.575f), Offset(0.57f, 0.575f)),
    "hams" to listOf(Offset(0.42f, 0.70f), Offset(0.58f, 0.70f)),
    "calves" to listOf(Offset(0.415f, 0.86f), Offset(0.585f, 0.86f))
)

@Composable
fun MuscleBody(muscles: Set<String>, back: Boolean, mod: Modifier, hi: Color = Green) {
    Canvas(mod) {
        val w = size.width
        val h = size.height
        val body = Bg3
        val groove = Bg2
        val s = minOf(w, h)
        fun P(o: Offset) = Offset(o.x * w, o.y * h)
        // torso: a front figure is a barrel that narrows at the waist, a back figure is a V
        val torso = Path().apply {
            if (back) {
                moveTo(w * 0.27f, h * 0.26f)
                lineTo(w * 0.73f, h * 0.26f)
                lineTo(w * 0.65f, h * 0.42f)
                lineTo(w * 0.60f, h * 0.56f)
                lineTo(w * 0.40f, h * 0.56f)
                lineTo(w * 0.35f, h * 0.42f)
                close()
            } else {
                moveTo(w * 0.30f, h * 0.26f)
                lineTo(w * 0.70f, h * 0.26f)
                lineTo(w * 0.63f, h * 0.56f)
                lineTo(w * 0.37f, h * 0.56f)
                close()
            }
        }
        drawPath(torso, body)
        drawCircle(body, s * 0.075f, Offset(w * 0.5f, h * 0.155f))
        // arms
        drawLine(body, P(Offset(0.30f, 0.29f)), P(Offset(0.24f, 0.46f)), s * 0.075f, StrokeCap.Round)
        drawLine(body, P(Offset(0.24f, 0.46f)), P(Offset(0.20f, 0.62f)), s * 0.062f, StrokeCap.Round)
        drawLine(body, P(Offset(0.70f, 0.29f)), P(Offset(0.76f, 0.46f)), s * 0.075f, StrokeCap.Round)
        drawLine(body, P(Offset(0.76f, 0.46f)), P(Offset(0.80f, 0.62f)), s * 0.062f, StrokeCap.Round)
        // legs
        drawLine(body, P(Offset(0.42f, 0.56f)), P(Offset(0.41f, 0.78f)), s * 0.10f, StrokeCap.Round)
        drawLine(body, P(Offset(0.41f, 0.78f)), P(Offset(0.41f, 0.95f)), s * 0.07f, StrokeCap.Round)
        drawLine(body, P(Offset(0.58f, 0.56f)), P(Offset(0.59f, 0.78f)), s * 0.10f, StrokeCap.Round)
        drawLine(body, P(Offset(0.59f, 0.78f)), P(Offset(0.59f, 0.95f)), s * 0.07f, StrokeCap.Round)
        // anatomy grooves so the two views read differently even before the highlights
        if (back) {
            drawCircle(body, s * 0.052f, Offset(w * 0.5f, h * 0.235f))          // neck
            drawLine(groove, P(Offset(0.5f, 0.29f)), P(Offset(0.5f, 0.54f)), s * 0.018f, StrokeCap.Round)
            drawLine(groove, P(Offset(0.37f, 0.32f)), P(Offset(0.47f, 0.30f)), s * 0.016f, StrokeCap.Round)
            drawLine(groove, P(Offset(0.63f, 0.32f)), P(Offset(0.53f, 0.30f)), s * 0.016f, StrokeCap.Round)
            drawLine(groove, P(Offset(0.36f, 0.40f)), P(Offset(0.43f, 0.52f)), s * 0.016f, StrokeCap.Round)
            drawLine(groove, P(Offset(0.64f, 0.40f)), P(Offset(0.57f, 0.52f)), s * 0.016f, StrokeCap.Round)
            drawLine(groove, P(Offset(0.5f, 0.55f)), P(Offset(0.5f, 0.60f)), s * 0.016f, StrokeCap.Round)
            drawLine(groove, P(Offset(0.41f, 0.60f)), P(Offset(0.59f, 0.60f)), s * 0.014f, StrokeCap.Round)
        } else {
            drawLine(groove, P(Offset(0.5f, 0.28f)), P(Offset(0.5f, 0.40f)), s * 0.016f, StrokeCap.Round)
            drawLine(groove, P(Offset(0.38f, 0.37f)), P(Offset(0.48f, 0.36f)), s * 0.014f, StrokeCap.Round)
            drawLine(groove, P(Offset(0.62f, 0.37f)), P(Offset(0.52f, 0.36f)), s * 0.014f, StrokeCap.Round)
            drawLine(groove, P(Offset(0.44f, 0.44f)), P(Offset(0.56f, 0.44f)), s * 0.012f, StrokeCap.Round)
            drawLine(groove, P(Offset(0.44f, 0.49f)), P(Offset(0.56f, 0.49f)), s * 0.012f, StrokeCap.Round)
        }
        // highlights
        val map = if (back) BACK else FRONT
        for (m in muscles) {
            val spots = map[m] ?: continue
            for (sp in spots) {
                val r = when (m) {
                    "abs" -> s * 0.075f
                    "chest", "lats", "midback", "glutes" -> s * 0.07f
                    "quads", "hams" -> s * 0.085f
                    "calves" -> s * 0.055f
                    else -> s * 0.055f
                }
                drawCircle(hi.copy(alpha = 0.85f), r, Offset(sp.x * w, sp.y * h))
            }
        }
    }
}

@Composable
fun EquipIcon(equip: String, mod: Modifier, color: Color = Blue) {
    Canvas(mod) {
        val s = minOf(size.width, size.height)
        val c = center
        when (equip) {
            "barbell" -> {
                drawLine(color, Offset(c.x - s * 0.42f, c.y), Offset(c.x + s * 0.42f, c.y), s * 0.09f, StrokeCap.Round)
                drawLine(color, Offset(c.x - s * 0.28f, c.y - s * 0.2f), Offset(c.x - s * 0.28f, c.y + s * 0.2f), s * 0.12f, StrokeCap.Round)
                drawLine(color, Offset(c.x + s * 0.28f, c.y - s * 0.2f), Offset(c.x + s * 0.28f, c.y + s * 0.2f), s * 0.12f, StrokeCap.Round)
            }
            "dumbbell" -> {
                drawLine(color, Offset(c.x - s * 0.18f, c.y), Offset(c.x + s * 0.18f, c.y), s * 0.1f, StrokeCap.Round)
                drawLine(color, Offset(c.x - s * 0.26f, c.y - s * 0.16f), Offset(c.x - s * 0.26f, c.y + s * 0.16f), s * 0.14f, StrokeCap.Round)
                drawLine(color, Offset(c.x + s * 0.26f, c.y - s * 0.16f), Offset(c.x + s * 0.26f, c.y + s * 0.16f), s * 0.14f, StrokeCap.Round)
            }
            "cable" -> {
                drawLine(color, Offset(c.x, c.y - s * 0.4f), Offset(c.x, c.y + s * 0.1f), s * 0.06f)
                drawLine(color, Offset(c.x - s * 0.25f, c.y + s * 0.12f), Offset(c.x + s * 0.25f, c.y + s * 0.12f), s * 0.1f, StrokeCap.Round)
                drawRect(color, Offset(c.x - s * 0.2f, c.y + s * 0.2f), Size(s * 0.4f, s * 0.18f))
            }
            "machine" -> {
                drawLine(color, Offset(c.x - s * 0.3f, c.y + s * 0.2f), Offset(c.x + s * 0.1f, c.y - s * 0.25f), s * 0.1f, StrokeCap.Round)
                drawRect(color, Offset(c.x + s * 0.12f, c.y - s * 0.32f), Size(s * 0.22f, s * 0.55f))
            }
            "smith" -> {
                drawLine(color, Offset(c.x - s * 0.34f, c.y - s * 0.34f), Offset(c.x - s * 0.34f, c.y + s * 0.34f), s * 0.07f)
                drawLine(color, Offset(c.x + s * 0.34f, c.y - s * 0.34f), Offset(c.x + s * 0.34f, c.y + s * 0.34f), s * 0.07f)
                drawLine(color, Offset(c.x - s * 0.34f, c.y), Offset(c.x + s * 0.34f, c.y), s * 0.09f, StrokeCap.Round)
            }
            "band" -> {
                val p = Path().apply {
                    moveTo(c.x - s * 0.3f, c.y - s * 0.25f)
                    quadraticBezierTo(c.x, c.y + s * 0.45f, c.x + s * 0.3f, c.y - s * 0.25f)
                }
                drawPath(p, color, style = Stroke(width = s * 0.09f, cap = StrokeCap.Round))
            }
            else -> { // body weight
                drawCircle(color, s * 0.13f, Offset(c.x, c.y - s * 0.25f))
                drawLine(color, Offset(c.x, c.y - s * 0.1f), Offset(c.x, c.y + s * 0.12f), s * 0.11f, StrokeCap.Round)
                drawLine(color, Offset(c.x, c.y + s * 0.12f), Offset(c.x - s * 0.18f, c.y + s * 0.38f), s * 0.09f, StrokeCap.Round)
                drawLine(color, Offset(c.x, c.y + s * 0.12f), Offset(c.x + s * 0.18f, c.y + s * 0.38f), s * 0.09f, StrokeCap.Round)
                drawLine(color, Offset(c.x, c.y - s * 0.04f), Offset(c.x - s * 0.24f, c.y + s * 0.08f), s * 0.08f, StrokeCap.Round)
                drawLine(color, Offset(c.x, c.y - s * 0.04f), Offset(c.x + s * 0.24f, c.y + s * 0.08f), s * 0.08f, StrokeCap.Round)
            }
        }
    }
}
