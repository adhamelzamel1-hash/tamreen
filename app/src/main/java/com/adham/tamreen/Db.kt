package com.adham.tamreen

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

const val DB_NAME = "tamreen.db"
const val DB_VERSION = 4
val DAY_ORDER = listOf("A", "B", "C", "D")

fun today(): String = ymd.format(Date())
fun ymd(d: Date): String = ymd.format(d)
private val ymd = SimpleDateFormat("yyyy-MM-dd", Locale.US)

fun dateOf(ymdStr: String): Date? = try { ymd.parse(ymdStr) } catch (e: Exception) { null }
fun plusDays(ymdStr: String, n: Int): String {
    val c = Calendar.getInstance(); c.time = dateOf(ymdStr) ?: Date(); c.add(Calendar.DAY_OF_YEAR, n)
    return ymd.format(c.time)
}
fun dayOfWeek(s: String): Int { // 1=Mon .. 7=Sun
    val c = Calendar.getInstance(); c.time = dateOf(s) ?: return 1
    return ((c.get(Calendar.DAY_OF_WEEK) + 5) % 7) + 1
}
fun startOfWeek(s: String): String { // Monday
    val c = Calendar.getInstance(); c.time = dateOf(s) ?: Date()
    c.add(Calendar.DAY_OF_YEAR, -(dayOfWeek(s) - 1))
    return ymd.format(c.time)
}
fun daysBetween(a: String, b: String): Int {
    val da = dateOf(a)?.time ?: 0L
    val db = dateOf(b)?.time ?: 0L
    return Math.round((db - da) / 86400000.0).toInt()
}

data class Day(val code: String, val name: String, val order: Int)
data class Exercise(
    val id: Long, val dayCode: String, val name: String, val order: Int,
    val sets: Int, val reps: Int, val restSec: Int, val kind: String,
    val muscle: String = "", val equip: String = "",
    val slot: String = "", val variantId: Long = 0L, val archived: Boolean = false
) {
    val isHold get() = kind == "hold"
    val isCardio get() = kind == "cardio"
    private val guide get() = GUIDES[name] ?: VAR_GUIDES[name]
    /** primary muscle key, falling back to the bundled guide */
    val muscleKey: String get() = muscle.ifEmpty { guide?.muscles?.firstOrNull() ?: "" }
    val groupAr: String get() = MUSCLE_GROUP_AR[muscleKey] ?: "تاني"
    val equipKey: String get() = equip.ifEmpty { guide?.equip ?: "barbell" }
}
data class SetRow(
    val id: Long, val workoutId: Long, val exerciseId: Long, val setNo: Int,
    val weight: Double, val reps: Int, val sec: Int, val ts: Long, val vrid: Long = 0L
)
data class Workout(
    val id: Long, val dayCode: String, val date: String,
    val startTs: Long, val endTs: Long, val durSec: Int, val volume: Double,
    val accSec: Int = 0, val tickTs: Long = 0L
)
data class WeightRow(val date: String, val kg: Double, val waist: Double?)
data class Food(val id: Long, val name: String, val protein: Double, val kcal: Double, val quick: Boolean)
data class FoodLog(val id: Long, val date: String, val name: String, val protein: Double, val kcal: Double)
data class PhotoRow(val id: Long, val date: String, val path: String, val note: String)
data class Best(val volume: Double, val weight: Double, val reps: Int, val date: String)

/** away from the session longer than this, the clock is not counting */
const val IDLE_SEC = 120

/** seconds actually spent in the session, folded so an overnight pause costs nothing */
fun activeSec(w: Workout, now: Long): Int =
    if (w.tickTs <= 0L) ((now - w.startTs) / 1000).toInt().coerceAtLeast(0)
    else w.accSec + ((now - w.tickTs) / 1000).toInt().coerceIn(0, IDLE_SEC)

/** one interchangeable piece of equipment for a program slot */
data class Variant(
    val id: Long, val slot: String, val name: String,
    val equip: String, val muscle: String, val order: Int
)

data class Profile(
    var heightCm: Double = 185.0,
    var startWeight: Double = 89.0,
    var targetProtein: Double = 165.0,
    var targetKcal: Double = 2650.0,
    var gymName: String = "GymNation Al Sulaymaniyah",
    var gymHours: String = "24/7",
    var gymCost: Double = 180.0,
    var restHeavy: Int = 90,
    var restIso: Int = 60,
    var workoutRemindOn: Boolean = false,
    var workoutRemindTime: String = "18:00",
    var workoutRemindDays: String = "1,2,3,4,5,6,7",
    var weighRemindOn: Boolean = false,
    var weighRemindTime: String = "08:00",
    var weighRemindDays: String = "1,3,5",
    var soundOn: Boolean = true,
    var vibrateOn: Boolean = true
)

class Db private constructor(ctx: Context) : SQLiteOpenHelper(ctx, DB_NAME, null, DB_VERSION) {

    companion object {
        @Volatile private var instance: Db? = null
        fun get(ctx: Context): Db = instance ?: synchronized(this) {
            instance ?: Db(ctx.applicationContext).also { instance = it }
        }

        /** backup import: close the handle so the file can be swapped, then reopen afterwards */
        fun closeForSwap() {
            synchronized(this) {
                try { instance?.close() } catch (e: Exception) {}
                instance = null
            }
        }

        fun reopen(ctx: Context): Db = get(ctx)
    }

    /** make sure the journal is flushed before copying the db file */
    fun checkpoint() {
        try { readableDatabase.execSQL("PRAGMA wal_checkpoint(FULL)") } catch (e: Exception) {}
    }

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE profile(k TEXT PRIMARY KEY, v TEXT)")
        db.execSQL("CREATE TABLE day(code TEXT PRIMARY KEY, name TEXT, ord INTEGER)")
        db.execSQL("CREATE TABLE ex(id INTEGER PRIMARY KEY AUTOINCREMENT, day TEXT, name TEXT, ord INTEGER, sets INTEGER, reps INTEGER, rest INTEGER, kind TEXT, muscle TEXT, equip TEXT, slot TEXT DEFAULT '', variant INTEGER DEFAULT 0, archived INTEGER DEFAULT 0)")
        db.execSQL("CREATE TABLE variant(id INTEGER PRIMARY KEY AUTOINCREMENT, slot TEXT, name TEXT, equip TEXT, muscle TEXT, ord INTEGER)")
        db.execSQL("CREATE TABLE wo(id INTEGER PRIMARY KEY AUTOINCREMENT, day TEXT, date TEXT, start INTEGER, end INTEGER, dur INTEGER, vol REAL, acc INTEGER DEFAULT 0, tick INTEGER DEFAULT 0)")
        db.execSQL("CREATE TABLE s(id INTEGER PRIMARY KEY AUTOINCREMENT, wo INTEGER, ex INTEGER, no INTEGER, kg REAL, reps INTEGER, sec INTEGER, ts INTEGER, vrid INTEGER DEFAULT 0)")
        db.execSQL("CREATE TABLE bw(id INTEGER PRIMARY KEY AUTOINCREMENT, date TEXT UNIQUE, kg REAL, waist REAL)")
        db.execSQL("CREATE TABLE food(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT, pro REAL, kcal REAL, quick INTEGER, ord INTEGER)")
        db.execSQL("CREATE TABLE foodlog(id INTEGER PRIMARY KEY AUTOINCREMENT, date TEXT, fid INTEGER, name TEXT, pro REAL, kcal REAL, ts INTEGER)")
        db.execSQL("CREATE TABLE photo(id INTEGER PRIMARY KEY AUTOINCREMENT, date TEXT, path TEXT, note TEXT)")
        db.execSQL("CREATE INDEX idx_s_ex ON s(ex)")
        db.execSQL("CREATE INDEX idx_s_wo ON s(wo)")
        db.execSQL("CREATE INDEX idx_wo_date ON wo(date)")
        db.execSQL("CREATE INDEX idx_fl_date ON foodlog(date)")
        db.execSQL("CREATE INDEX idx_var_slot ON variant(slot)")
        seed(db)
        // a brand new database is already current; onOpen only needs to seed content upgrades
        db.execSQL("INSERT OR REPLACE INTO profile(k, v) VALUES('seed_ver', '$DB_VERSION')")
    }

    /** v2: equipment variants per program slot, each logged set remembers the variant it used */
    /** v3: sessions count active seconds instead of wall clock */
    override fun onUpgrade(db: SQLiteDatabase, o: Int, n: Int) {
        if (o < 2) {
            addCol(db, "ex", "slot TEXT DEFAULT ''")
            addCol(db, "ex", "variant INTEGER DEFAULT 0")
            addCol(db, "s", "vrid INTEGER DEFAULT 0")
            db.execSQL("CREATE TABLE IF NOT EXISTS variant(id INTEGER PRIMARY KEY AUTOINCREMENT, slot TEXT, name TEXT, equip TEXT, muscle TEXT, ord INTEGER)")
            try { db.execSQL("CREATE INDEX IF NOT EXISTS idx_var_slot ON variant(slot)") } catch (e: Exception) {}
            seed(db)
        }
        if (o < 3) {
            addCol(db, "wo", "acc INTEGER DEFAULT 0")
            addCol(db, "wo", "tick INTEGER DEFAULT 0")
            db.execSQL("UPDATE wo SET tick=start WHERE tick IS NULL OR tick=0")
        }
        /** v4: an exercise can be archived instead of deleted, history untouched */
        if (o < 4) {
            addCol(db, "ex", "archived INTEGER DEFAULT 0")
        }
    }

    /**
     * Seeding is not tied to onCreate any more: an upgrade that only adds content (new equipment
     * variants, corrected names) has to reach a database that already exists. Runs once per version.
     */
    override fun onOpen(db: SQLiteDatabase) {
        super.onOpen(db)
        var ver = 0
        try {
            db.rawQuery("SELECT v FROM profile WHERE k='seed_ver'", null).use {
                if (it.moveToFirst()) ver = it.getString(0)?.toIntOrNull() ?: 0
            }
        } catch (e: Exception) {}
        if (ver >= DB_VERSION) return
        try {
            seed(db)
            db.execSQL("INSERT OR REPLACE INTO profile(k, v) VALUES('seed_ver', '$DB_VERSION')")
        } catch (e: Exception) {}
    }

    private fun addCol(db: SQLiteDatabase, table: String, decl: String) {
        val name = decl.substringBefore(" ")
        var have = false
        db.rawQuery("PRAGMA table_info($table)", null).use {
            while (it.moveToNext()) if (it.getString(1) == name) have = true
        }
        if (!have) try { db.execSQL("ALTER TABLE $table ADD COLUMN $decl") } catch (e: Exception) {}
    }

    private fun s0(db: SQLiteDatabase, k: String, v: String) {
        if (getStr(db, k) == null) {
            val cv = ContentValues(); cv.put("k", k); cv.put("v", v)
            db.insertWithOnConflict("profile", null, cv, SQLiteDatabase.CONFLICT_IGNORE)
        }
    }

    private fun seed(db: SQLiteDatabase) {
        s0(db, "height_cm", "185")
        s0(db, "start_weight", "89")
        s0(db, "target_protein", "165")
        s0(db, "target_kcal", "2650")
        s0(db, "gym_name", "GymNation Al Sulaymaniyah")
        s0(db, "gym_hours", "24/7")
        s0(db, "gym_cost", "180")
        s0(db, "rest_heavy", "90")
        s0(db, "rest_iso", "60")
        s0(db, "sound_on", "1")
        s0(db, "vibrate_on", "1")
        s0(db, "seeded", "1")

        val days = listOf(
            "A" to "عليا 1",
            "B" to "رجل 1",
            "C" to "عليا 2",
            "D" to "رجل 2"
        )
        for ((i, d) in days.withIndex()) {
            val cv = ContentValues(); cv.put("code", d.first); cv.put("name", d.second); cv.put("ord", i)
            db.insertWithOnConflict("day", null, cv, SQLiteDatabase.CONFLICT_IGNORE)
        }

        // day, name, sets, reps, rest, kind, muscle key, equipment
        val ex = listOf(
            ExSeed("A", "Bench Press", 4, 8, 90, K_WT, "chest", "barbell"),
            ExSeed("A", "Lat Pulldown", 4, 10, 90, K_WT, "lats", "cable"),
            ExSeed("A", "Incline DB Press", 3, 10, 90, K_WT, "chest", "dumbbell"),
            ExSeed("A", "Seated Cable Row", 3, 12, 90, K_WT, "midback", "cable"),
            ExSeed("A", "Lateral Raise", 3, 15, 60, K_WT, "sideDelt", "dumbbell"),
            ExSeed("A", "Triceps Pushdown", 3, 12, 60, K_WT, "triceps", "cable"),
            ExSeed("A", "DB Curl", 3, 12, 60, K_WT, "biceps", "dumbbell"),
            ExSeed("B", "Squat/Leg Press", 4, 8, 90, K_WT, "quads", "barbell"),
            ExSeed("B", "Romanian Deadlift", 3, 10, 90, K_WT, "hams", "barbell"),
            ExSeed("B", "Leg Extension", 3, 12, 60, K_WT, "quads", "machine"),
            ExSeed("B", "Leg Curl", 3, 12, 60, K_WT, "hams", "machine"),
            ExSeed("B", "Calf Raise", 4, 15, 60, K_WT, "calves", "machine"),
            ExSeed("B", "Plank", 3, 45, 60, K_HOLD, "abs", "body"),
            ExSeed("C", "Overhead Press", 4, 8, 90, K_WT, "frontDelt", "barbell"),
            ExSeed("C", "Chest-Supported Row", 4, 10, 90, K_WT, "midback", "dumbbell"),
            ExSeed("C", "Cable Fly", 3, 12, 60, K_WT, "chest", "cable"),
            ExSeed("C", "Face Pull", 3, 15, 60, K_WT, "rearDelt", "cable"),
            ExSeed("C", "Hammer Curl", 3, 12, 60, K_WT, "biceps", "dumbbell"),
            ExSeed("C", "Overhead Triceps Extension", 3, 12, 60, K_WT, "triceps", "dumbbell"),
            ExSeed("D", "Hip Thrust", 3, 8, 90, K_WT, "glutes", "barbell"),
            ExSeed("D", "Bulgarian Split Squat", 3, 10, 90, K_WT, "quads", "dumbbell"),
            ExSeed("D", "Leg Press", 3, 12, 90, K_WT, "quads", "machine"),
            ExSeed("D", "Calf Raise", 4, 15, 60, K_WT, "calves", "machine"),
            ExSeed("D", "Incline Walk", 1, 15, 60, K_CARDIO, "quads", "machine")
        )
        if (count(db, "ex") == 0) {
            val counts = HashMap<String, Int>()
            for (e in ex) {
                val ord = counts.getOrDefault(e.day, 0); counts[e.day] = ord + 1
                val cv = ContentValues()
                cv.put("day", e.day); cv.put("name", e.name); cv.put("ord", ord)
                cv.put("sets", e.sets); cv.put("reps", e.reps)
                cv.put("rest", e.rest); cv.put("kind", e.kind)
                cv.put("muscle", e.muscle); cv.put("equip", e.equip); cv.put("slot", slug(e.name))
                db.insert("ex", null, cv)
            }
        }

        val foods = listOf(
            "صدر فراخ 200 جم" to doubleArrayOf(62.0, 330.0),
            "3 بيضات" to doubleArrayOf(18.0, 210.0),
            "زبادي يوناني" to doubleArrayOf(17.0, 120.0),
            "تونة علبة" to doubleArrayOf(30.0, 180.0),
            "سكوب بروتين" to doubleArrayOf(24.0, 120.0),
            "جبنة قريش" to doubleArrayOf(28.0, 150.0)
        )
        if (count(db, "food") == 0) for ((i, f) in foods.withIndex()) {
            val cv = ContentValues()
            cv.put("name", f.first); cv.put("pro", f.second[0]); cv.put("kcal", f.second[1])
            cv.put("quick", 1); cv.put("ord", i)
            db.insert("food", null, cv)
        }
        arabizeQuickFoods(db)

        // starting bodyweight on the seed date
        if (count(db, "bw") == 0) {
            val cv = ContentValues()
            cv.put("date", "2026-12-30"); cv.put("kg", 89.0); cv.putNull("waist")
            db.insertWithOnConflict("bw", null, cv, SQLiteDatabase.CONFLICT_IGNORE)
        }
        seedVariants(db)
    }

    /** names an earlier build stored with a typo — rewrite them in place, idempotent */
    private val SPELL_FIX = listOf(
        "سكوب وبروتين" to "سكوب بروتين",
        "صدرة فراخ 200 جم" to "صدر فراخ 200 جم"
    )

    /** one-time rename of the English quick foods left by an earlier build; idempotent */
    private fun arabizeQuickFoods(db: SQLiteDatabase) {
        for ((en, ar) in AR_FOOD) {
            val q = en.replace("'", "''")
            val to = ar.replace("'", "''")
            db.execSQL("UPDATE food SET name='$to' WHERE quick=1 AND name='$q'")
            db.execSQL("UPDATE foodlog SET name='$to' WHERE name='$q'")
        }
        for ((from, to) in SPELL_FIX) {
            val f = from.replace("'", "''")
            val t = to.replace("'", "''")
            db.execSQL("UPDATE food SET name='$t' WHERE name='$f'")
            db.execSQL("UPDATE foodlog SET name='$t' WHERE name='$f'")
        }
    }

    /** every slot owns a variant list; the slot's own row is variant #0 of that list */
    private fun seedVariants(db: SQLiteDatabase) {
        data class SlotRow(val id: Long, val slot: String, val name: String, val equip: String, val muscle: String)
        val slots = ArrayList<SlotRow>()
        db.rawQuery("SELECT id, name, slot, equip, muscle FROM ex", null).use {
            while (it.moveToNext()) {
                val stored = it.getString(2).orEmpty()
                val s = stored.ifEmpty { slug(it.getString(1)) }
                if (stored != s) {
                    db.execSQL("UPDATE ex SET slot='" + s.replace("'", "''") + "' WHERE id=" + it.getLong(0))
                }
                slots.add(SlotRow(it.getLong(0), s, it.getString(1), it.getString(3), it.getString(4)))
            }
        }
        for (r in slots) {
            var maxOrd = -1
            db.rawQuery("SELECT COALESCE(MAX(ord),-1) FROM variant WHERE slot=?", arrayOf(r.slot)).use {
                if (it.moveToFirst()) maxOrd = it.getInt(0)
            }
            if (maxOrd < 0) {
                insertVariant(db, r.slot, r.name, r.equip, r.muscle, 0)
                maxOrd = 0
            }
            // variants added to VAR_SEED after the first install appear on update, without duplicates
            for (v in VAR_SEED[r.name].orEmpty()) {
                if (variantIdByName(db, r.slot, v.first) <= 0) {
                    maxOrd++
                    insertVariant(db, r.slot, v.first, v.second, v.third, maxOrd)
                }
            }
        }
        // point each slot row at the variant matching its current name
        for (r in slots) {
            var vid = variantIdByName(db, r.slot, r.name)
            if (vid <= 0) vid = firstVariantId(db, r.slot)
            if (vid > 0) db.execSQL("UPDATE ex SET variant=$vid WHERE id=${r.id} AND variant=0")
        }
        // sets logged before variants existed are assumed to have used the slot's current equipment
        db.execSQL("UPDATE s SET vrid=(SELECT variant FROM ex WHERE ex.id=s.ex) WHERE vrid IS NULL OR vrid=0")
    }

    private fun insertVariant(
        db: SQLiteDatabase, slot: String, name: String, equip: String, muscle: String, ord: Int
    ) {
        val cv = ContentValues()
        cv.put("slot", slot); cv.put("name", name); cv.put("ord", ord)
        cv.put("equip", equip.ifEmpty { "barbell" }); cv.put("muscle", muscle.ifEmpty { "chest" })
        db.insert("variant", null, cv)
    }

    private fun variantIdByName(db: SQLiteDatabase, slot: String, name: String): Long {
        db.rawQuery("SELECT id FROM variant WHERE slot=? AND name=? LIMIT 1", arrayOf(slot, name)).use {
            if (it.moveToFirst()) return it.getLong(0)
        }
        return -1L
    }

    private fun firstVariantId(db: SQLiteDatabase, slot: String): Long {
        db.rawQuery("SELECT id FROM variant WHERE slot=? ORDER BY ord LIMIT 1", arrayOf(slot)).use {
            if (it.moveToFirst()) return it.getLong(0)
        }
        return -1L
    }

    private fun slug(s: String): String =
        s.lowercase().map { if (it.isLetterOrDigit()) it else '_' }.joinToString("").trim('_')

    // ---------- low level ----------
    private fun getStr(db: SQLiteDatabase, k: String): String? {
        db.rawQuery("SELECT v FROM profile WHERE k=?", arrayOf(k)).use {
            return if (it.moveToFirst()) it.getString(0) else null
        }
    }

    fun setProfile(k: String, v: String) {
        val cv = ContentValues(); cv.put("k", k); cv.put("v", v)
        writableDatabase.insertWithOnConflict("profile", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    private fun gs(v: java.util.HashMap<String, String>, k: String, d: String): String = v[k] ?: d
    private fun gd(p: Profile, v: java.util.HashMap<String, String>, k: String, d: Double): Double =
        v[k]?.toDoubleOrNull() ?: d
    private fun gi(p: Profile, v: java.util.HashMap<String, String>, k: String, d: Int): Int =
        v[k]?.toIntOrNull() ?: d
    private fun gb(v: java.util.HashMap<String, String>, k: String, d: Boolean): Boolean =
        if (v[k] == null) d else v[k] == "1"

    fun profileMap(): HashMap<String, String> {
        val m = HashMap<String, String>()
        readableDatabase.rawQuery("SELECT k, v FROM profile", null).use {
            while (it.moveToNext()) m[it.getString(0)] = it.getString(1)
        }
        return m
    }

    fun loadProfile(): Profile {
        val v = profileMap()
        val p = Profile()
        p.heightCm = gd(p, v, "height_cm", 185.0)
        p.startWeight = gd(p, v, "start_weight", 89.0)
        p.targetProtein = gd(p, v, "target_protein", 165.0)
        p.targetKcal = gd(p, v, "target_kcal", 2650.0)
        p.gymName = gs(v, "gym_name", "GymNation Al Sulaymaniyah")
        p.gymHours = gs(v, "gym_hours", "24/7")
        p.gymCost = gd(p, v, "gym_cost", 180.0)
        p.restHeavy = gi(p, v, "rest_heavy", 90)
        p.restIso = gi(p, v, "rest_iso", 60)
        p.workoutRemindOn = gb(v, "workout_remind_on", false)
        p.workoutRemindTime = gs(v, "workout_remind_time", "18:00")
        p.workoutRemindDays = gs(v, "workout_remind_days", "1,2,3,4,5,6,7")
        p.weighRemindOn = gb(v, "weigh_remind_on", false)
        p.weighRemindTime = gs(v, "weigh_remind_time", "08:00")
        p.weighRemindDays = gs(v, "weigh_remind_days", "1,3,5")
        p.soundOn = gb(v, "sound_on", true)
        p.vibrateOn = gb(v, "vibrate_on", true)
        return p
    }

    fun saveProfile(p: Profile) {
        setProfile("height_cm", n(p.heightCm)); setProfile("start_weight", n(p.startWeight))
        setProfile("target_protein", n(p.targetProtein)); setProfile("target_kcal", n(p.targetKcal))
        setProfile("gym_name", p.gymName); setProfile("gym_hours", p.gymHours); setProfile("gym_cost", n(p.gymCost))
        setProfile("rest_heavy", p.restHeavy.toString()); setProfile("rest_iso", p.restIso.toString())
        setProfile("workout_remind_on", if (p.workoutRemindOn) "1" else "0")
        setProfile("workout_remind_time", p.workoutRemindTime)
        setProfile("workout_remind_days", p.workoutRemindDays)
        setProfile("weigh_remind_on", if (p.weighRemindOn) "1" else "0")
        setProfile("weigh_remind_time", p.weighRemindTime)
        setProfile("weigh_remind_days", p.weighRemindDays)
        setProfile("sound_on", if (p.soundOn) "1" else "0")
        setProfile("vibrate_on", if (p.vibrateOn) "1" else "0")
    }

    private fun n(d: Double): String =
        if (d == Math.floor(d) && !d.isInfinite()) d.toLong().toString() else d.toString()

    private fun count(db: SQLiteDatabase, t: String): Int =
        db.rawQuery("SELECT COUNT(*) FROM $t", null).use { if (it.moveToFirst()) it.getInt(0) else 0 }

    fun count(table: String): Int = count(readableDatabase, table)

    // ---------- program ----------
    fun days(): List<Day> = mutableListOf<Day>().also { l ->
        readableDatabase.rawQuery("SELECT code, name, ord FROM day ORDER BY ord", null).use {
            while (it.moveToNext()) l.add(Day(it.getString(0), it.getString(1), it.getInt(2)))
        }
    }

    /** archived slots are hidden from the program; pass [includeArchived] for history views */
    fun exercises(day: String? = null, includeArchived: Boolean = false): List<Exercise> =
        mutableListOf<Exercise>().also { l ->
            val cols = "id, day, name, ord, sets, reps, rest, kind, muscle, equip, slot, variant, archived"
            val w = ArrayList<String>()
            if (!includeArchived) w.add("archived=0")
            if (day != null) w.add("day=?")
            val q = "SELECT $cols FROM ex" +
                (if (w.isEmpty()) "" else " WHERE " + w.joinToString(" AND ")) + " ORDER BY day, ord"
            val c = if (day == null) null else arrayOf(day)
            readableDatabase.rawQuery(q, c).use {
                while (it.moveToNext()) l.add(
                    Exercise(
                        it.getLong(0), it.getString(1), it.getString(2), it.getInt(3),
                        it.getInt(4), it.getInt(5), it.getInt(6), it.getString(7),
                        it.getString(8) ?: "", it.getString(9) ?: "",
                        it.getString(10) ?: "", it.getLong(11), it.getInt(12) == 1
                    )
                )
            }
        }

    /** history rows keep pointing at their slot even after it is archived */
    fun exercise(id: Long): Exercise? = exercises(includeArchived = true).firstOrNull { it.id == id }

    /** hide a slot from the program, every logged set stays; use [deleteExercise] for good */
    fun setArchived(id: Long, on: Boolean) {
        val cv = ContentValues(); cv.put("archived", if (on) 1 else 0)
        writableDatabase.update("ex", cv, "id=?", arrayOf(id.toString()))
    }

    fun archivedExercises(): List<Exercise> = exercises(includeArchived = true).filter { it.archived }

    // ---------- equipment variants ----------
    fun variants(slot: String): List<Variant> = vq("slot=?", arrayOf(slot))

    fun allVariants(): List<Variant> = vq(null, null)

    fun variant(id: Long): Variant? = vq("id=?", arrayOf(id.toString())).firstOrNull()

    private fun vq(where: String?, args: Array<String>?): List<Variant> = mutableListOf<Variant>().also { l ->
        val w = if (where == null) "" else " WHERE $where"
        readableDatabase.rawQuery(
            "SELECT id, slot, name, equip, muscle, ord FROM variant$w ORDER BY ord, id", args
        ).use {
            while (it.moveToNext()) l.add(
                Variant(it.getLong(0), it.getString(1), it.getString(2), it.getString(3), it.getString(4), it.getInt(5))
            )
        }
    }

    /** swap the slot's equipment in place — logged sets stay, each keeps its own variant */
    fun setVariant(exId: Long, vrid: Long) {
        val v = variant(vrid) ?: return
        val cv = ContentValues()
        cv.put("variant", vrid); cv.put("name", v.name)
        cv.put("equip", v.equip); cv.put("muscle", v.muscle)
        writableDatabase.update("ex", cv, "id=?", arrayOf(exId.toString()))
    }

    /** "machine busy?" -> alternatives for the same muscle, different equipment first */
    fun variantSuggest(ex: Exercise): List<Variant> {
        val cur = variant(ex.variantId)
        val inSlot = variants(ex.slot).filter { it.id != ex.variantId }
        if (inSlot.isNotEmpty()) {
            return inSlot.sortedBy { if (cur != null && it.equip == cur.equip) 1 else 0 }
        }
        val others = exercises().filter { it.id != ex.id && it.muscleKey == ex.muscleKey }
            .mapNotNull { variant(it.variantId) }.distinctBy { it.id }
        return others.sortedBy { lastVariantUsed(it.id) }
    }

    private fun lastVariantUsed(vrid: Long): Long {
        readableDatabase.rawQuery("SELECT MAX(ts) FROM s WHERE vrid=?", arrayOf(vrid.toString())).use {
            if (it.moveToFirst() && !it.isNull(0)) return it.getLong(0)
        }
        return 0L
    }

    /** an exercise-shaped object for a library row (may not live in any day) */
    fun exFor(v: Variant): Exercise {
        val owner = exercises().firstOrNull { it.slot == v.slot }
        val base = owner ?: Exercise(0, "", v.name, 0, 3, 10, 60, K_WT, v.muscle, v.equip, v.slot, v.id)
        return base.copy(name = v.name, muscle = v.muscle, equip = v.equip, variantId = v.id)
    }

    /** every equipment variant the app knows, one row per name, in library order */
    fun library(): List<Exercise> = mutableListOf<Exercise>().also { l ->
        val bySlot = HashMap<String, Exercise>()
        exercises().forEach { bySlot[it.slot] = it }
        val seen = HashSet<String>()
        for (v in allVariants()) {
            if (!seen.add(v.name)) continue
            val o = bySlot[v.slot]
            l.add(
                Exercise(
                    o?.id ?: 0L, o?.dayCode ?: "", v.name, l.size,
                    o?.sets ?: 3, o?.reps ?: 10, o?.restSec ?: 60, o?.kind ?: K_WT,
                    v.muscle.ifEmpty { o?.muscle ?: "" }, v.equip, v.slot, v.id
                )
            )
        }
    }

    fun addExercise(
        day: String, name: String, sets: Int, reps: Int, rest: Int, kind: String,
        muscle: String = "", equip: String = "barbell"
    ) {
        val ord = (exercises(day).maxOfOrNull { it.order } ?: -1) + 1
        val slot = slug(name)
        val cv = ContentValues()
        cv.put("day", day); cv.put("name", name); cv.put("ord", ord)
        cv.put("sets", sets); cv.put("reps", reps); cv.put("rest", rest); cv.put("kind", kind)
        cv.put("muscle", muscle); cv.put("equip", equip); cv.put("slot", slot)
        val id = writableDatabase.insert("ex", null, cv)
        val vid = insertVariantWritable(slot, name, equip, muscle)
        if (id > 0 && vid > 0) setVariant(id, vid)
    }

    private fun insertVariantWritable(slot: String, name: String, equip: String, muscle: String): Long {
        val cv = ContentValues()
        cv.put("slot", slot); cv.put("name", name); cv.put("ord", 0)
        cv.put("equip", equip.ifEmpty { "barbell" }); cv.put("muscle", muscle.ifEmpty { "chest" })
        return writableDatabase.insert("variant", null, cv)
    }

    fun updateExercise(
        id: Long, name: String, sets: Int, reps: Int, rest: Int, kind: String,
        muscle: String, equip: String
    ) {
        val cv = ContentValues()
        cv.put("name", name); cv.put("sets", sets); cv.put("reps", reps)
        cv.put("rest", rest); cv.put("kind", kind)
        cv.put("muscle", muscle); cv.put("equip", equip)
        writableDatabase.update("ex", cv, "id=?", arrayOf(id.toString()))
        // keep the library entry in step with the slot's own name
        exercise(id)?.let { e ->
            if (e.variantId > 0) {
                val vcv = ContentValues()
                vcv.put("name", name); vcv.put("muscle", muscle); vcv.put("equip", equip)
                writableDatabase.update("variant", vcv, "id=?", arrayOf(e.variantId.toString()))
            }
        }
    }

    /** permanent removal, only offered for an archived slot: history goes with it */
    fun deleteExercise(id: Long) {
        val slot = exercise(id)?.slot.orEmpty()
        writableDatabase.delete("s", "ex=?", arrayOf(id.toString()))
        writableDatabase.delete("ex", "id=?", arrayOf(id.toString()))
        if (slot.isNotEmpty()) {
            val left = readableDatabase.rawQuery(
                "SELECT COUNT(*) FROM ex WHERE slot=?", arrayOf(slot)
            ).use { if (it.moveToFirst()) it.getInt(0) else 0 }
            if (left == 0) writableDatabase.delete("variant", "slot=?", arrayOf(slot))
        }
    }

    /** ord is a per-day number, so only ever swap with the neighbour shown in the same day */
    fun moveExercise(id: Long, up: Boolean) {
        val me = exercise(id) ?: return
        val day = exercises(me.dayCode)
        val cur = day.indexOfFirst { it.id == id }
        if (cur < 0) return
        val other = if (up) cur - 1 else cur + 1
        if (other !in day.indices) return
        val db = writableDatabase
        val a = day[cur]
        val b = day[other]
        db.beginTransaction()
        try {
            if (a.order == b.order) {
                // duplicated ordinals from an old build: rewrite the day from what is on screen
                day.forEachIndexed { i, e ->
                    val cv = ContentValues()
                    cv.put("ord", if (i == cur) other else if (i == other) cur else i)
                    db.update("ex", cv, "id=?", arrayOf(e.id.toString()))
                }
            } else {
                val c1 = ContentValues(); c1.put("ord", b.order)
                val c2 = ContentValues(); c2.put("ord", a.order)
                db.update("ex", c1, "id=?", arrayOf(a.id.toString()))
                db.update("ex", c2, "id=?", arrayOf(b.id.toString()))
            }
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }

    // ---------- workouts ----------
    fun startWorkout(day: String): Long {
        val now = System.currentTimeMillis()
        val cv = ContentValues()
        cv.put("day", day); cv.put("date", today()); cv.put("start", now)
        cv.put("end", 0); cv.put("dur", 0); cv.put("vol", 0.0)
        cv.put("acc", 0); cv.put("tick", now)
        return writableDatabase.insert("wo", null, cv)
    }

    /** bank the seconds since the last tick so the session clock survives an app restart */
    fun foldWorkout(id: Long, accSec: Int, tick: Long) {
        val cv = ContentValues()
        cv.put("acc", accSec); cv.put("tick", tick)
        writableDatabase.update("wo", cv, "id=?", arrayOf(id.toString()))
    }

    fun openWorkout(): Workout? = lastWorkout(where = "end=0")

    fun deleteWorkout(id: Long) {
        val db = writableDatabase
        db.delete("s", "wo=?", arrayOf(id.toString()))
        db.delete("wo", "id=?", arrayOf(id.toString()))
    }

    fun lastWorkout(where: String? = null): Workout? = mutableListOf<Workout>().also { l ->
        val w = if (where == null) "" else " WHERE $where"
        readableDatabase.rawQuery(
            "SELECT id, day, date, start, end, dur, vol, acc, tick FROM wo$w ORDER BY id DESC LIMIT 1", null
        ).use {
            while (it.moveToNext()) l.add(
                Workout(
                    it.getLong(0), it.getString(1), it.getString(2), it.getLong(3),
                    it.getLong(4), it.getInt(5), it.getDouble(6), it.getInt(7), it.getLong(8)
                )
            )
        }
    }.firstOrNull()

    fun workout(id: Long): Workout? = lastWorkout("id=$id")

    fun workoutsOn(date: String): List<Workout> = wq("date=?", arrayOf(date))
    fun workoutsRange(from: String, to: String): List<Workout> =
        wq("date BETWEEN ? AND ?", arrayOf(from, to))
    fun allWorkouts(): List<Workout> = wq(null, null)

    private fun wq(where: String?, args: Array<String>?): List<Workout> = mutableListOf<Workout>().also { l ->
        val w = if (where == null) "" else " WHERE $where"
        readableDatabase.rawQuery(
            "SELECT id, day, date, start, end, dur, vol, acc, tick FROM wo$w ORDER BY date DESC, id DESC", args
        ).use {
            while (it.moveToNext()) l.add(
                Workout(
                    it.getLong(0), it.getString(1), it.getString(2), it.getLong(3),
                    it.getLong(4), it.getInt(5), it.getDouble(6), it.getInt(7), it.getLong(8)
                )
            )
        }
    }

    /** finishes: closes the row and returns per-exercise PR info */
    fun finishWorkout(id: Long): Workout? {
        val now = System.currentTimeMillis()
        val w = workout(id) ?: return null
        val dur = activeSec(w, now)
        var vol = 0.0
        readableDatabase.rawQuery(
            "SELECT kg, reps, sec FROM s WHERE wo=? AND ex IN (SELECT id FROM ex WHERE kind='" + K_WT + "')",
            arrayOf(id.toString())
        ).use {
            while (it.moveToNext()) vol += it.getDouble(0) * it.getInt(1)
        }
        val cv = ContentValues()
        cv.put("end", now); cv.put("dur", dur); cv.put("vol", vol)
        writableDatabase.update("wo", cv, "id=?", arrayOf(id.toString()))
        return workout(id)
    }

    /** a set is stored as done once a value exists; re-log replaces it */
    fun logSet(wo: Long, ex: Long, no: Int, kg: Double, reps: Int, sec: Int, vrid: Long = 0) {
        val existing = readableDatabase.rawQuery(
            "SELECT id FROM s WHERE wo=? AND ex=? AND no=?", arrayOf(wo.toString(), ex.toString(), no.toString())
        ).use { if (it.moveToFirst()) it.getLong(0) else -1L }
        val cv = ContentValues()
        cv.put("wo", wo); cv.put("ex", ex); cv.put("no", no)
        cv.put("kg", kg); cv.put("reps", reps); cv.put("sec", sec); cv.put("ts", System.currentTimeMillis())
        cv.put("vrid", vrid)
        if (existing > 0) writableDatabase.update("s", cv, "id=?", arrayOf(existing.toString()))
        else writableDatabase.insert("s", null, cv)
    }

    fun unlogSet(wo: Long, ex: Long, no: Int) {
        writableDatabase.delete(
            "s", "wo=? AND ex=? AND no=?", arrayOf(wo.toString(), ex.toString(), no.toString())
        )
    }

    fun setsOfWorkout(wo: Long): List<SetRow> = sq("wo=$wo")
    fun setsOfExercise(ex: Long, vrid: Long = -1): List<SetRow> =
        sq("ex=$ex" + if (vrid >= 0) " AND vrid=$vrid" else "")

    private fun sq(where: String): List<SetRow> = mutableListOf<SetRow>().also { l ->
        readableDatabase.rawQuery(
            "SELECT id, wo, ex, no, kg, reps, sec, ts, vrid FROM s WHERE $where ORDER BY id", null
        ).use {
            while (it.moveToNext()) l.add(
                SetRow(
                    it.getLong(0), it.getLong(1), it.getLong(2), it.getInt(3), it.getDouble(4),
                    it.getInt(5), it.getInt(6), it.getLong(7), it.getLong(8)
                )
            )
        }
    }

    /** sets from the most recent *closed* workout for this slot, limited to the variant in play */
    fun lastSessionSets(ex: Long, vrid: Long = -1): List<SetRow> {
        val vf = if (vrid >= 0) " AND vrid=$vrid" else ""
        val row = readableDatabase.rawQuery(
            "SELECT wo FROM s WHERE ex=?$vf AND wo IN (SELECT id FROM wo WHERE end>0) ORDER BY wo DESC LIMIT 1",
            arrayOf(ex.toString())
        ).use { if (it.moveToFirst()) it.getLong(0) else -1L }
        if (row < 0) return emptyList()
        return sq("wo=$row AND ex=$ex" + vf).sortedBy { it.setNo }
    }

    /** best previous set of an exercise, optionally ignoring one workout (the live one) */
    fun best(ex: Long, ignoreWorkout: Long = -1, vrid: Long = -1): Best? {
        val args = ArrayList<String>(listOf(ex.toString()))
        var q = "SELECT s.kg, s.reps, s.wo, wo.date FROM s JOIN wo ON wo.id=s.wo WHERE s.ex=?"
        if (ignoreWorkout > 0) { q += " AND s.wo<>?"; args.add(ignoreWorkout.toString()) }
        if (vrid >= 0) q += " AND s.vrid=$vrid"
        var best: Best? = null
        readableDatabase.rawQuery(q, args.toTypedArray()).use {
            while (it.moveToNext()) {
                val kg = it.getDouble(0); val reps = it.getInt(1)
                val v = kg * reps
                if (best == null || v > best!!.volume) best = Best(v, kg, reps, it.getString(3))
            }
        }
        return best
    }

    /** top set per session: (date, kg, reps) — grouping done in Kotlin so kg/reps come from the same row */
    fun exerciseSeries(ex: Long, vrid: Long = -1): List<Triple<String, Double, Int>> {
        val byWorkout = HashMap<Long, SetRow>()
        for (r in setsOfExercise(ex, vrid)) {
            val cur = byWorkout[r.workoutId]
            if (cur == null || r.weight * r.reps > cur.weight * cur.reps) byWorkout[r.workoutId] = r
        }
        return byWorkout.values.mapNotNull { r ->
            val w = workout(r.workoutId) ?: return@mapNotNull null
            Triple(w.date, r.weight, r.reps)
        }.sortedBy { it.first }
    }

    /** next day in the A->B->C->D rotation, based on the last closed workout */
    fun nextDay(): String {
        val forced = profileMap()["force_day"]
        if (forced != null && DAY_ORDER.contains(forced)) return forced
        val last = lastWorkout("end>0") ?: return "A"
        val i = DAY_ORDER.indexOf(last.dayCode)
        return if (i < 0) "A" else DAY_ORDER[(i + 1) % DAY_ORDER.size]
    }

    fun setForceDay(code: String?) {
        if (code == null) writableDatabase.delete("profile", "k='force_day'", null)
        else setProfile("force_day", code)
    }

    /** consecutive weeks (Mon start) ending this week that contain >=1 workout */
    fun weekStreak(): Int {
        val dates = ArrayList<String>()
        readableDatabase.rawQuery("SELECT DISTINCT date FROM wo WHERE end>0", null).use {
            while (it.moveToNext()) dates.add(it.getString(0))
        }
        if (dates.isEmpty()) return 0
        val weeks = dates.map { startOfWeek(it) }.toHashSet()
        var n = 0
        var w = startOfWeek(today())
        if (!weeks.contains(w)) {
            // current week not trained yet: allow streak to hang from last week
            w = plusDays(w, -7)
            if (!weeks.contains(w)) return 0
        }
        while (weeks.contains(w)) { n++; w = plusDays(w, -7) }
        return n
    }

    // ---------- bodyweight ----------
    fun weights(): List<WeightRow> = mutableListOf<WeightRow>().also { l ->
        readableDatabase.rawQuery("SELECT date, kg, waist FROM bw ORDER BY date", null).use {
            while (it.moveToNext()) l.add(
                WeightRow(it.getString(0), it.getDouble(1), if (it.isNull(2)) null else it.getDouble(2))
            )
        }
    }

    fun weightOn(date: String): WeightRow? = weights().firstOrNull { it.date == date }

    fun addWeight(date: String, kg: Double, waist: Double?) {
        val cv = ContentValues(); cv.put("date", date); cv.put("kg", kg)
        if (waist == null) cv.putNull("waist") else cv.put("waist", waist)
        writableDatabase.insertWithOnConflict("bw", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun deleteWeight(date: String) {
        writableDatabase.delete("bw", "date=?", arrayOf(date))
    }

    /** 7-day rolling average, one point per logged day */
    fun weightAvg(rows: List<WeightRow>, win: Int = 7): List<Pair<String, Double>> {
        if (rows.isEmpty()) return emptyList()
        val out = ArrayList<Pair<String, Double>>()
        for (r in rows) {
            val from = plusDays(r.date, -(win - 1))
            val grp = rows.filter { it.date >= from && it.date <= r.date }
            out.add(r.date to grp.map { it.kg }.average())
        }
        return out
    }

    // ---------- food ----------
    fun foods(quickOnly: Boolean = false): List<Food> = mutableListOf<Food>().also { l ->
        val w = if (quickOnly) " WHERE quick=1" else ""
        readableDatabase.rawQuery("SELECT id, name, pro, kcal, quick FROM food$w ORDER BY ord, id", null).use {
            while (it.moveToNext()) l.add(
                Food(it.getLong(0), it.getString(1), it.getDouble(2), it.getDouble(3), it.getInt(4) == 1)
            )
        }
    }

    fun addFood(name: String, pro: Double, kcal: Double, quick: Boolean): Long {
        val cv = ContentValues()
        cv.put("name", name); cv.put("pro", pro); cv.put("kcal", kcal)
        cv.put("quick", if (quick) 1 else 0); cv.put("ord", count(readableDatabase, "food"))
        return writableDatabase.insert("food", null, cv)
    }

    fun updateFood(id: Long, name: String, pro: Double, kcal: Double, quick: Boolean) {
        val cv = ContentValues()
        cv.put("name", name); cv.put("pro", pro); cv.put("kcal", kcal); cv.put("quick", if (quick) 1 else 0)
        writableDatabase.update("food", cv, "id=?", arrayOf(id.toString()))
    }

    fun deleteFood(id: Long) {
        writableDatabase.delete("food", "id=?", arrayOf(id.toString()))
    }

    fun logFood(date: String, fid: Long, name: String, pro: Double, kcal: Double) {
        val cv = ContentValues()
        cv.put("date", date); cv.put("fid", fid); cv.put("name", name)
        cv.put("pro", pro); cv.put("kcal", kcal); cv.put("ts", System.currentTimeMillis())
        writableDatabase.insert("foodlog", null, cv)
    }

    fun foodLogs(date: String): List<FoodLog> = flq("date=?", arrayOf(date))
    fun foodLogsRange(from: String, to: String): List<FoodLog> = flq("date BETWEEN ? AND ?", arrayOf(from, to))

    private fun flq(where: String, args: Array<String>): List<FoodLog> = mutableListOf<FoodLog>().also { l ->
        readableDatabase.rawQuery(
            "SELECT id, date, name, pro, kcal FROM foodlog WHERE $where ORDER BY id DESC", args
        ).use {
            while (it.moveToNext()) l.add(
                FoodLog(it.getLong(0), it.getString(1), it.getString(2), it.getDouble(3), it.getDouble(4))
            )
        }
    }

    fun deleteFoodLog(id: Long) { writableDatabase.delete("foodlog", "id=?", arrayOf(id.toString())) }

    // ---------- photos ----------

    /**
     * A restored backup carries the paths from the machine that exported it. The image files are
     * copied into this install's photo folder under the same names, so rewrite by basename.
     */
    fun rebasePhotoPaths(dir: String) {
        val rows = ArrayList<Pair<Long, String>>()
        readableDatabase.rawQuery("SELECT id, path FROM photo", null).use {
            while (it.moveToNext()) rows.add(it.getLong(0) to (it.getString(1) ?: ""))
        }
        val db = writableDatabase
        val base = dir.trimEnd('/')
        for ((id, p) in rows) {
            val name = p.substringAfterLast('/')
            if (name.isEmpty()) continue
            val want = "$base/$name"
            if (p != want) {
                val cv = ContentValues(); cv.put("path", want)
                db.update("photo", cv, "id=?", arrayOf(id.toString()))
            }
        }
    }

    fun photos(): List<PhotoRow> = mutableListOf<PhotoRow>().also { l ->
        readableDatabase.rawQuery("SELECT id, date, path, note FROM photo ORDER BY date DESC, id DESC", null).use {
            while (it.moveToNext()) l.add(PhotoRow(it.getLong(0), it.getString(1), it.getString(2), it.getString(3)))
        }
    }

    fun addPhoto(date: String, path: String, note: String): Long {
        val cv = ContentValues(); cv.put("date", date); cv.put("path", path); cv.put("note", note)
        return writableDatabase.insert("photo", null, cv)
    }

    fun photo(id: Long): PhotoRow? = photos().firstOrNull { it.id == id }

    fun setPhotoDate(id: Long, date: String) {
        val cv = ContentValues(); cv.put("date", date)
        writableDatabase.update("photo", cv, "id=?", arrayOf(id.toString()))
    }

    fun deletePhoto(id: Long) {
        val p = photo(id)
        writableDatabase.delete("photo", "id=?", arrayOf(id.toString()))
        if (p != null) try { java.io.File(p.path).delete() } catch (e: Exception) {}
    }
}

const val K_WT = "wt"
const val K_HOLD = "hold"
const val K_CARDIO = "cardio"

private data class ExSeed(
    val day: String, val name: String, val sets: Int, val reps: Int,
    val rest: Int, val kind: String, val muscle: String, val equip: String
)

/**
 * interchangeable equipment per program slot: name -> list of (variant, equipment, muscle).
 * the slot's own seeded exercise is always variant #0, these are the extras.
 */
val VAR_SEED: Map<String, List<Triple<String, String, String>>> = mapOf(
    "Bench Press" to listOf(
        Triple("Dumbbell Press", "dumbbell", "chest"),
        Triple("Smith Machine Press", "smith", "chest"),
        Triple("Chest Press Machine", "machine", "chest"),
        Triple("Cable Press", "cable", "chest")
    ),
    "Lat Pulldown" to listOf(
        Triple("Pull-ups", "body", "lats"),
        Triple("Assisted Pull-up Machine", "machine", "lats"),
        Triple("Straight-Arm Pulldown", "cable", "lats")
    ),
    "Incline DB Press" to listOf(
        Triple("Incline Barbell Press", "barbell", "chest"),
        Triple("Incline Chest Press Machine", "machine", "chest"),
        Triple("Low-to-High Cable Press", "cable", "chest")
    ),
    "Seated Cable Row" to listOf(
        Triple("Chest-Supported Row Machine", "machine", "midback"),
        Triple("T-Bar Row", "barbell", "midback"),
        Triple("One-Arm DB Row", "dumbbell", "midback")
    ),
    "Lateral Raise" to listOf(
        Triple("Cable Lateral Raise", "cable", "sideDelt"),
        Triple("Lateral Raise Machine", "machine", "sideDelt")
    ),
    "Triceps Pushdown" to listOf(
        Triple("Overhead Cable Extension", "cable", "triceps"),
        Triple("Dip Machine", "machine", "triceps"),
        Triple("Skull Crushers", "barbell", "triceps")
    ),
    "DB Curl" to listOf(
        Triple("Cable Curl", "cable", "biceps"),
        Triple("Preacher Curl Machine", "machine", "biceps"),
        Triple("EZ-Bar Curl", "barbell", "biceps")
    ),
    "Squat/Leg Press" to listOf(
        Triple("Hack Squat", "machine", "quads"),
        Triple("Leg Press", "machine", "quads"),
        Triple("Smith Squat", "smith", "quads"),
        Triple("Goblet Squat", "dumbbell", "quads")
    ),
    "Romanian Deadlift" to listOf(
        Triple("DB Romanian Deadlift", "dumbbell", "hams"),
        Triple("Cable Pull-Through", "cable", "hams"),
        Triple("Back Extension", "body", "hams")
    ),
    "Leg Extension" to listOf(
        Triple("Seated Leg Extension", "machine", "quads"),
        Triple("Lying Leg Extension", "machine", "quads")
    ),
    "Leg Curl" to listOf(
        Triple("Seated Leg Curl", "machine", "hams"),
        Triple("Lying Leg Curl", "machine", "hams")
    ),
    "Calf Raise" to listOf(
        Triple("Standing Calf Machine", "machine", "calves"),
        Triple("Seated Calf Raise", "machine", "calves"),
        Triple("Leg-Press Calf Raise", "machine", "calves"),
        Triple("DB Calf Raise", "dumbbell", "calves")
    ),
    "Plank" to listOf(
        Triple("Side Plank", "body", "obliques"),
        Triple("Hollow Hold", "body", "abs"),
        Triple("Weighted Plank", "barbell", "abs")
    ),
    "Overhead Press" to listOf(
        Triple("DB Shoulder Press", "dumbbell", "frontDelt"),
        Triple("Shoulder Press Machine", "machine", "frontDelt"),
        Triple("Smith OHP", "smith", "frontDelt")
    ),
    "Chest-Supported Row" to listOf(
        Triple("Chest-Supported Machine Row", "machine", "midback"),
        Triple("Seal Row", "barbell", "midback"),
        Triple("Cable Seated Row", "cable", "midback")
    ),
    "Cable Fly" to listOf(
        Triple("Pec Deck", "machine", "chest"),
        Triple("Incline DB Fly", "dumbbell", "chest")
    ),
    "Face Pull" to listOf(
        Triple("Reverse Pec Deck", "machine", "rearDelt"),
        Triple("DB Rear Delt Raise", "dumbbell", "rearDelt"),
        Triple("Band Pull-Apart", "band", "rearDelt")
    ),
    "Hammer Curl" to listOf(
        Triple("Rope Hammer Curl", "cable", "biceps"),
        Triple("Barbell Curl", "barbell", "biceps"),
        Triple("Machine Hammer Curl", "machine", "biceps")
    ),
    "Overhead Triceps Extension" to listOf(
        Triple("Cable Overhead Extension", "cable", "triceps"),
        Triple("EZ-Bar Overhead Extension", "barbell", "triceps"),
        Triple("Machine Triceps Extension", "machine", "triceps")
    ),
    "Hip Thrust" to listOf(
        Triple("Machine Hip Thrust", "machine", "glutes"),
        Triple("Glute Bridge", "body", "glutes"),
        Triple("Cable Kickback", "cable", "glutes")
    ),
    "Bulgarian Split Squat" to listOf(
        Triple("Reverse Lunge", "dumbbell", "quads"),
        Triple("Step-Up", "body", "quads"),
        Triple("Smith Split Squat", "smith", "quads")
    ),
    "Leg Press" to listOf(
        Triple("Hack Squat", "machine", "quads"),
        Triple("Single-Leg Press", "machine", "quads"),
        Triple("Smith Squat", "smith", "quads")
    ),
    "Incline Walk" to listOf(
        Triple("Stair Master", "machine", "quads"),
        Triple("Stationary Bike", "machine", "quads"),
        Triple("Elliptical", "machine", "quads")
    )
)
