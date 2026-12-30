package com.adham.tamreen

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import java.io.File
import java.io.FileOutputStream

object Img {

    /** internal storage: never needs a permission, removed only with the app or a backup restore */
    fun dir(ctx: Context): File = File(ctx.filesDir, "photos").apply { if (!exists()) mkdirs() }

    private fun targetName(date: String): String {
        val t = System.currentTimeMillis()
        return "${date}_${t}.jpg"
    }

    /** copy any picked / captured uri into the app store, downscaled + compressed */
    fun import(ctx: Context, uri: Uri, date: String): String? {
        return try {
            val src = File(dir(ctx), "_tmp_" + System.currentTimeMillis())
            ctx.contentResolver.openInputStream(uri)?.use { inp -> src.outputStream().use { inp.copyTo(it) } } ?: return null
            val out = File(dir(ctx), targetName(date))
            transcode(src, out)
            src.delete()
            out.absolutePath
        } catch (e: Exception) {
            null
        }
    }

    /** resize to at most 1080px on the long edge and re-encode at quality 78 */
    private fun transcode(src: File, dst: File) {
        val bmp = load(src.absolutePath, 1080)
        if (bmp == null) { src.copyTo(dst, overwrite = true); return }
        FileOutputStream(dst).use { bmp.compress(Bitmap.CompressFormat.JPEG, 78, it) }
        bmp.recycle()
    }

    fun newCaptureFile(ctx: Context): File = File(dir(ctx), "cap_${System.currentTimeMillis()}.jpg")

    /** called after ACTION_IMAGE_CAPTURE wrote into [f] */
    fun adopt(ctx: Context, f: File, date: String): String? {
        return try {
            if (!f.exists() || f.length() == 0L) return null
            val dst = File(dir(ctx), targetName(date))
            transcode(f, dst)
            f.delete()
            dst.absolutePath
        } catch (e: Exception) {
            null
        }
    }

    fun load(path: String, maxDim: Int = 1400): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            if (bounds.outWidth <= 0) return null
            var sample = 1
            while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val raw = BitmapFactory.decodeFile(path, opts) ?: return null
            val rot = rotationOf(path)
            if (rot == 0) raw else {
                val m = Matrix().apply { postRotate(rot.toFloat()) }
                Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true)
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun rotationOf(path: String): Int = try {
        when (ExifInterface(path).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)) {
            3 -> 180; 6 -> 90; 8 -> 270; else -> 0
        }
    } catch (e: Exception) {
        0
    }

    /** disk used by the photo folder, in MB (1 decimal) */
    fun usageMb(ctx: Context): Double = try {
        dir(ctx).listFiles()?.sumOf { it.length() }?.div(1024.0 * 1024.0) ?: 0.0
    } catch (e: Exception) {
        0.0
    }
}
