package com.adham.tamreen

import android.content.Context
import android.net.Uri
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** one portable .zip: sqlite file + photos + manifest. nothing leaves the phone by itself */
object Backup {

    fun suggestedName(): String = "tamreen-backup-${today()}.zip"

    private fun snapDir(ctx: Context) = File(ctx.filesDir, "pre_restore")

    private fun killJournals(target: File) {
        File(target.absolutePath + "-wal").delete()
        File(target.absolutePath + "-shm").delete()
        File(target.absolutePath + "-journal").delete()
    }

    /** keep the state as it is right now so a restore that turns out wrong can be rolled back */
    private fun snapshot(ctx: Context) {
        val d = snapDir(ctx)
        d.listFiles()?.forEach { it.deleteRecursively() }
        d.mkdirs()
        Store.db.checkpoint()
        ctx.getDatabasePath(DB_NAME).copyTo(File(d, DB_NAME), overwrite = true)
        val pd = File(d, "photos").apply { mkdirs() }
        Img.dir(ctx).listFiles()?.forEach { it.copyTo(File(pd, it.name), overwrite = true) }
    }

    fun canUndo(ctx: Context): Boolean = File(snapDir(ctx), DB_NAME).exists()

    /** put back whatever snapshot() saved, i.e. the data from before the last restore */
    fun undoRestore(ctx: Context): Result<String> {
        val d = snapDir(ctx)
        val keep = File(d, DB_NAME)
        if (!keep.exists()) return Result.failure(Exception("مفيش نسخة محفوظة من قبل الرجوع"))
        return try {
            Store.db.checkpoint()
            Db.closeForSwap()
            val target = ctx.getDatabasePath(DB_NAME)
            target.delete()
            killJournals(target)
            keep.copyTo(target, overwrite = true)
            val live = Img.dir(ctx).apply { mkdirs() }
            live.listFiles()?.forEach { it.delete() }
            File(d, "photos").listFiles()?.forEach { it.copyTo(File(live, it.name), overwrite = true) }
            Store.db = Db.reopen(ctx)
            Store.db.rebasePhotoPaths(live.absolutePath)
            Store.bump()
            Result.success("رجعت كل البيانات زي ما كانت قبل الاسترجاع")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** reject anything that is not a readable tamreen database before a single file is touched */
    private fun validateDb(f: File): String? {
        var db: android.database.sqlite.SQLiteDatabase? = null
        return try {
            db = android.database.sqlite.SQLiteDatabase.openDatabase(
                f.absolutePath, null, android.database.sqlite.SQLiteDatabase.OPEN_READONLY
            )
            val version = db.rawQuery("PRAGMA user_version", null).use {
                if (it.moveToFirst()) it.getInt(0) else 0
            }
            if (version < 1) return "الملف مفيهوش بيانات تمرين"
            if (version > DB_VERSION) return "النسخة دي اتعملت ببرنامج أحدث من اللي عندك"
            for (t in listOf("profile", "day", "ex", "wo", "s", "bw", "food", "photo")) {
                val found = db.rawQuery(
                    "SELECT name FROM sqlite_master WHERE type='table' AND name=?", arrayOf(t)
                ).use { it.moveToFirst() }
                if (!found) return "الملف ناقص جدول $t — مش نسخة تمرين كاملة"
            }
            val sound = db.rawQuery("PRAGMA quick_check", null).use {
                it.moveToFirst() && it.getString(0) == "ok"
            }
            if (!sound) return "الملف بايظ، الاسترجاع مرفوض"
            null
        } catch (e: Exception) {
            "مقدرتش أفتح الملف أتأكد منه: ${e.message}"
        } finally {
            try { db?.close() } catch (e: Exception) {}
        }
    }

    private fun manifest(counts: JSONObject): String = JSONObject().apply {
        put("app", "tamreen")
        put("format", 1)
        put("version", "1.1")
        put("db", DB_VERSION)
        put("exported", System.currentTimeMillis())
        put("counts", counts)
    }.toString()

    fun export(ctx: Context, dest: Uri): Result<String> {
        return try {
            val db = Store.db
            db.checkpoint()
            val src = ctx.getDatabasePath(DB_NAME)
            if (!src.exists()) return Result.failure(Exception("قاعدة البيانات لسه اتعملتهاش"))
            val photos = Img.dir(ctx).listFiles()?.filter { it.isFile } ?: emptyList()
            val counts = JSONObject().apply {
                put("workouts", db.count("wo"))
                put("sets", db.count("s"))
                put("weights", db.count("bw"))
                put("foods", db.count("food"))
                put("photos", photos.size)
            }
            val sink = ctx.contentResolver.openOutputStream(dest, "w")
                ?: return Result.failure(Exception("مقدرتش أكتب على الملف"))
            sink.use { out ->
                ZipOutputStream(out).use { z ->
                    z.putNextEntry(ZipEntry("manifest.json"))
                    z.write(manifest(counts).toByteArray())
                    z.closeEntry()
                    z.putNextEntry(ZipEntry("tamreen.db"))
                    src.inputStream().use { it.copyTo(z) }
                    z.closeEntry()
                    for (p in photos) {
                        z.putNextEntry(ZipEntry("photos/${p.name}"))
                        p.inputStream().use { it.copyTo(z) }
                        z.closeEntry()
                    }
                }
            }
            Result.success("ملف فيه ${counts.getInt("workouts")} تمرين و ${photos.size} صورة")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Restore replaces the live database and photo folder.
     * Returns the manifest summary so the caller can show what was loaded.
     */
    fun import(ctx: Context, source: Uri): Result<String> {
        val tmp = File(ctx.cacheDir, "restore_" + System.currentTimeMillis())
        return try {
            if (!tmp.mkdirs()) return Result.failure(Exception("مقدرش أعمل مجلد مؤقت"))
            var dbFile: File? = null
            var manifestText: String? = null
            val photoDir = File(tmp, "photos").apply { mkdirs() }
            ctx.contentResolver.openInputStream(source)?.use { inp ->
                ZipInputStream(inp).use { z ->
                    while (true) {
                        val e = z.nextEntry ?: break
                        val out = when {
                            e.name == "tamreen.db" -> File(tmp, "tamreen.db").also { dbFile = it }
                            e.name == "manifest.json" -> File(tmp, "manifest.json")
                            e.name.startsWith("photos/") && !e.isDirectory -> File(photoDir, File(e.name).name)
                            else -> null
                        }
                        if (out != null) out.outputStream().use { z.copyTo(it) }
                        z.closeEntry()
                    }
                }
            } ?: return Result.failure(Exception("مقدرش يقرا الملف"))

            val mf = File(tmp, "manifest.json")
            if (mf.exists()) manifestText = mf.readText()
            val db = dbFile ?: return Result.failure(Exception("الملف مفيهوش قاعدة بيانات"))
            if (db.length() < 4096) return Result.failure(Exception("الملف بايظ أو فاضي"))
            val header = ByteArray(16)
            db.inputStream().use { it.read(header) }
            val sig = String(header, 0, 15, Charsets.ISO_8859_1)
            if (!sig.startsWith("SQLite format 3")) return Result.failure(Exception("ده مش ملف نسخة احتياطية تبع تمرين"))

            val info = try { JSONObject(manifestText ?: "{}") } catch (e: Exception) { JSONObject() }
            val app = info.optString("app", "")
            if (app.isNotEmpty() && app != "tamreen") return Result.failure(Exception("الملف ده من برنامج تاني"))

            // schema check happens before anything on the phone is touched
            validateDb(db)?.let { return Result.failure(Exception(it)) }

            // swap time: close handles, drop live files, copy the backup in
            snapshot(ctx)
            Store.db.checkpoint()
            Db.closeForSwap()
            val target = ctx.getDatabasePath(DB_NAME)
            target.delete()
            killJournals(target)
            db.copyTo(target, overwrite = true)

            val livePhotos = Img.dir(ctx).apply { mkdirs() }
            livePhotos.listFiles()?.forEach { it.delete() }
            photoDir.listFiles()?.forEach { p -> p.copyTo(File(livePhotos, p.name), overwrite = true) }

            Store.db = Db.reopen(ctx)
            // the exported paths belong to another install; point them at this device's folder
            Store.db.rebasePhotoPaths(livePhotos.absolutePath)
            Store.bump()
            val c = info.optJSONObject("counts")
            val msg = if (c != null)
                "رجع ${c.optInt("workouts")} تمرين و ${c.optInt("photos")} صورة"
            else "تم الاسترجاع"
            tmp.deleteRecursively()
            Result.success(msg)
        } catch (e: Exception) {
            tmp.deleteRecursively()
            Result.failure(e)
        }
    }
}
