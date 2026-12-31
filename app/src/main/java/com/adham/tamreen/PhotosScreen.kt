package com.adham.tamreen

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val PHOTO_FP_AUTH = "com.adham.tamreen.fileprovider"
private const val PHOTO_COLS = 3

/** progress photos: local only, add with a date, compare any two dates */
@Composable
fun PhotosPage() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val rev = Store.rev
    val photos = remember(rev) { Store.db.photos() }
    val usage = remember(rev) { Img.usageMb(ctx) }

    var compare by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf(listOf<Long>()) }
    var addSheet by remember { mutableStateOf(false) }
    var addDate by remember { mutableStateOf(today()) }
    var err by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var capFile by remember { mutableStateOf<File?>(null) }
    var viewCmp by remember { mutableStateOf(false) }
    var editP by remember { mutableStateOf<PhotoRow?>(null) }
    var delP by remember { mutableStateOf<PhotoRow?>(null) }

    // --- import runs off the main thread: transcode decodes a full bitmap
    fun store(date: String, path: String?) {
        busy = false
        if (path == null) {
            err = "مصيرش نحمّل الصورة"
        } else {
            Store.db.addPhoto(date, path, "")
            Store.bump()
        }
    }

    val take = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val f = capFile
        capFile = null
        if (!ok || f == null) {
            if (!ok) err = "اتلغت الصورة"
        } else {
            busy = true
            val d = addDate
            scope.launch(Dispatchers.IO) {
                val p = Img.adopt(ctx, f, d)
                withContext(Dispatchers.Main) { store(d, p) }
            }
        }
    }

    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            busy = true
            val d = addDate
            scope.launch(Dispatchers.IO) {
                val p = Img.import(ctx, uri, d)
                withContext(Dispatchers.Main) { store(d, p) }
            }
        }
    }

    val capture = {
        err = null
        val f = Img.newCaptureFile(ctx)
        capFile = f
        val uri = try { FileProvider.getUriForFile(ctx, PHOTO_FP_AUTH, f) } catch (e: Exception) { null }
        if (uri == null) { capFile = null; err = "مش قادر يجهّز ملف الكاميرا" } else take.launch(uri)
    }

    fun wantCamera() {
        addSheet = false
        // ACTION_IMAGE_CAPTURE runs in the camera app, so the CAMERA permission is not needed
        capture()
    }

    fun tapPhoto(p: PhotoRow) {
        if (!compare) { editP = p; return }
        picked = when {
            picked.contains(p.id) -> picked.filter { it != p.id }
            picked.size >= 2 -> listOf(p.id)
            else -> picked + p.id
        }
    }

    val pa = photos.firstOrNull { it.id == picked.getOrNull(0) }
    val pb = photos.firstOrNull { it.id == picked.getOrNull(1) }

    Column(
        Modifier
            .fillMaxSize()
            .background(Bg0)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp)
            .padding(bottom = 30.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill(if (compare) "خلص" else "قارن", color = if (compare) Amber else Blue, filled = compare) {
                compare = !compare
                picked = emptyList()
            }
            Box(
                Modifier
                    .clip(ShapePill)
                    .background(Green.copy(alpha = 0.15f))
                    .clickable { err = null; addDate = today(); addSheet = true }
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            ) { IcoText(GIcon.Plus, "صورة", Green, 13, gap = 6.dp) }
            Spacer(Modifier.weight(1f))
            if (busy) Text("جاري حفظ الصورة…", style = Small)
        }
        Spacer(Modifier.height(10.dp))

        if (compare) {
            SectionLabel(if (picked.size < 2) "اختار صورتين من الجدول" else "جاهزين للمقارنة")
            Spacer(Modifier.height(10.dp))
            if (picked.size == 2) {
                BigButton("قارن", { viewCmp = true })
                Spacer(Modifier.height(12.dp))
            }
        }

        if (photos.isEmpty()) Empty("لسه مفيش صور")

        val total = photos.size + 1                    // slot 0 is the add tile
        var row = 0
        while (row < total) {
            val start = row
            row += PHOTO_COLS
            Row(Modifier.fillMaxWidth()) {
                for (k in 0 until PHOTO_COLS) {
                    val idx = start + k
                    Box(Modifier.weight(1f).padding(3.dp)) {
                        if (idx >= total) {
                            Box(Modifier.fillMaxWidth().aspectRatio(0.78f))
                        } else if (idx == 0) {
                            AddPhotoTile { addSheet = true; err = null }
                        } else {
                            val p = photos[idx - 1]
                            PhotoCellTile(p, picked.indexOf(p.id) + 1) { tapPhoto(p) }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        Text("الصور على الجهاز: ${d1(usage)} م.ب — كلها هنا، مفيش أي رفع.", style = Tiny)
    }

    // ---- add sheet
    if (addSheet) {
        Sheet(onDismiss = { addSheet = false }, title = "صورة جديدة") {
            PhotoDateRow(addDate, ctx) { addDate = it }
            Spacer(Modifier.height(16.dp))
            BigButton("صور بالكاميرا", { wantCamera() }, icon = GIcon.Camera)
            Spacer(Modifier.height(10.dp))
            GhostButton("من الألبوم", { addSheet = false; gallery.launch("image/*") })
            err?.let {
                Spacer(Modifier.height(12.dp))
                Text(it, color = Red, fontSize = 14.sp)
            }
        }
    }

    // ---- one photo: date + delete
    editP?.let { p ->
        Sheet(onDismiss = { editP = null }, title = dateNice(p.date)) {
            PhotoDateRow(p.date, ctx) { nd ->
                Store.db.setPhotoDate(p.id, nd)
                Store.bump()
            }
            Spacer(Modifier.height(16.dp))
            GhostButton("امسح الصورة", { delP = p }, color = Red)
            Spacer(Modifier.height(10.dp))
            BigButton("خلص", { editP = null })
        }
    }

    // ---- side by side
    if (viewCmp && pa != null && pb != null) {
        val a = pa
        val b = pb
        Sheet(onDismiss = { viewCmp = false }, title = "مقارنة") {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                ComparePane(a, "أ", Modifier.weight(1f))
                ComparePane(b, "ب", Modifier.weight(1f))
            }
            Spacer(Modifier.height(14.dp))
            val days = daysBetween(a.date, b.date)
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(dateNice(a.date), color = Sub, fontSize = 14.sp)
                Ico(GIcon.ArrowR, Modifier.padding(horizontal = 6.dp).size(14.dp), Sub)
                Text(dateNice(b.date), color = Sub, fontSize = 14.sp)
            }
            Spacer(Modifier.height(6.dp))
            Text("الفرق ${kotlin.math.abs(days)} يوم", color = Blue, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                GhostButton("امسح أ", { delP = a }, color = Red, mod = Modifier.weight(1f))
                GhostButton("امسح ب", { delP = b }, color = Red, mod = Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            BigButton("قفل", { viewCmp = false })
            Spacer(Modifier.height(10.dp))
            GhostButton("خرج وضع المقارنة", { viewCmp = false; compare = false; picked = emptyList() }, color = Sub, height = 50.dp)
        }
    }

    delP?.let { p ->
        ConfirmSheet(
            title = "مسح الصورة",
            msg = "الصورة بتاعة ${dateNice(p.date)} هتتمسح من الجهاز نهائي.",
            yes = "امسح",
            onYes = {
                Store.db.deletePhoto(p.id)
                picked = picked.filter { it != p.id }
                delP = null
                editP = null
                Store.bump()
            },
            onNo = { delP = null }
        )
    }
}

@Composable
private fun AddPhotoTile(onTap: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(0.78f)
            .clip(ShapeBtn)
            .background(Bg2)
            .clickable { onTap() },
        Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Ico(GIcon.Camera, Modifier.size(26.dp), Sub)
            Spacer(Modifier.height(4.dp))
            IcoText(GIcon.Plus, "صورة", Blue, 13, gap = 5.dp)
        }
    }
}

@Composable
private fun PhotoCellTile(p: PhotoRow, selNo: Int, onTap: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(0.78f)
            .clip(ShapeBtn)
            .background(Bg2)
            .clickable { onTap() }
    ) {
        PhotoBitmapBox(p.path, p.id, 512, ContentScale.Crop, Modifier.fillMaxSize())
        Box(
            Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(Color(0x99000000))
                .padding(horizontal = 7.dp, vertical = 4.dp)
        ) {
            Text(dateNice(p.date), color = Color.White, fontSize = 11.sp, maxLines = 1)
        }
        if (selNo > 0) {
            Box(Modifier.align(Alignment.TopStart).padding(6.dp)) {
                Ring(1f, Green, size = 28.dp, stroke = 3.dp, track = Bg0) {
                    Text(selNo.toString(), color = Green, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun ComparePane(p: PhotoRow, tag: String, mod: Modifier) {
    Column(mod) {
        // fixed height: the bottom sheet is not scrollable, so the panes must never push it off screen
        Box(
            Modifier
                .fillMaxWidth()
                .height(280.dp)
                .clip(ShapeBtn)
                .background(Bg2)
        ) {
            PhotoBitmapBox(p.path, p.id, 1200, ContentScale.Fit, Modifier.fillMaxSize())
        }
        Spacer(Modifier.height(6.dp))
        Text("$tag · ${dateNice(p.date)}", color = Txt, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

/** decoding happens on IO, keyed by id+path so the grid never decodes on the hot path */
@Composable
private fun PhotoBitmapBox(path: String, key: Long, maxDim: Int, scale: ContentScale, mod: Modifier) {
    val bmp = loadPhotoBitmap(path, key, maxDim)
    if (bmp == null) Box(mod.background(Bg2)) else Image(bmp, null, mod, contentScale = scale)
}

@Composable
private fun loadPhotoBitmap(path: String, key: Any, maxDim: Int): ImageBitmap? {
    val bmp by produceState<ImageBitmap?>(null, path, key, maxDim) {
        value = withContext(Dispatchers.IO) { Img.load(path, maxDim)?.asImageBitmap() }
    }
    return bmp
}

@Composable
private fun PhotoDateRow(date: String, ctx: Context, onPick: (String) -> Unit) {
    var askDate by remember { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(ShapeBtn)
            .background(Bg2)
            .clickable { askDate = true }
            .padding(horizontal = 14.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("التاريخ", style = Small, modifier = Modifier.weight(1f))
        Text(dateNice(date), color = Txt, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.width(8.dp))
        Text("تغيير", color = Blue, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
    if (askDate) {
        askDate = false
        pickDate(ctx, date, onPick)
    }
}
