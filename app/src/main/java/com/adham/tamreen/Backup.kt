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

    private fun manifest(counts: JSONObject): String = JSONObject().apply {
        put("app", "tamreen")
        put("format", 1)
        put("version", "1.0")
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

            // swap time: close handles, drop live files, copy the backup in
            Store.db.checkpoint()
            Db.closeForSwap()
            val target = ctx.getDatabasePath(DB_NAME)
            target.delete()
            File(target.absolutePath + "-wal").delete()
            File(target.absolutePath + "-shm").delete()
            File(target.absolutePath + "-journal").delete()
            db.copyTo(target, overwrite = true)

            val livePhotos = Img.dir(ctx)
            livePhotos.listFiles()?.forEach { it.delete() }
            photoDir.listFiles()?.forEach { p -> p.copyTo(File(livePhotos, p.name), overwrite = true) }

            Store.db = Db.reopen(ctx)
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
