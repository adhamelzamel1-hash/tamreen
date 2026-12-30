package com.adham.tamreen

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Bg0 = Color(0xFF0B0F14)
val Bg1 = Color(0xFF121821)
val Bg2 = Color(0xFF1B2432)
val Bg3 = Color(0xFF243044)
val Line = Color(0xFF2C3A4F)
val Txt = Color(0xFFEAF0F7)
val Sub = Color(0xFF95A5BC)
val Dim = Color(0xFF6B7B92)
val Blue = Color(0xFF3D82FF)
val BlueDim = Color(0xFF1B3A6B)
val Green = Color(0xFF43D9A3)
val GreenDim = Color(0xFF123F33)
val Amber = Color(0xFFFFB84D)
val Red = Color(0xFFFF6B6B)
val Purple = Color(0xFF9B7CFF)

val ShapeCard = RoundedCornerShape(20.dp)
val ShapeBtn = RoundedCornerShape(16.dp)
val ShapePill = RoundedCornerShape(999.dp)

private val scheme = darkColorScheme(
    primary = Blue,
    onPrimary = Color.White,
    secondary = Green,
    background = Bg0,
    surface = Bg1,
    onSurface = Txt,
    onBackground = Txt,
    error = Red,
    outline = Line
)

@Composable
fun TamreenTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, content = content)
}

// text styles — all deliberately large for gym use
val H1 = TextStyle(color = Txt, fontSize = 26.sp, fontWeight = FontWeight.Bold)
val H2 = TextStyle(color = Txt, fontSize = 20.sp, fontWeight = FontWeight.Bold)
val H3 = TextStyle(color = Txt, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
val Body = TextStyle(color = Txt, fontSize = 16.sp)
val Small = TextStyle(color = Sub, fontSize = 13.sp)
val Tiny = TextStyle(color = Dim, fontSize = 11.sp)
val Num = TextStyle(color = Txt, fontSize = 22.sp, fontWeight = FontWeight.Bold)
val BigNum = TextStyle(color = Txt, fontSize = 34.sp, fontWeight = FontWeight.Bold)

fun durText(sec: Int): String {
    val h = sec / 3600
    val m = (sec % 3600) / 60
    val s = sec % 60
    return if (h > 0) "${h}س ${m}د" else if (m > 0) "${m}د ${s}ث" else "${s}ث"
}

fun mmss(sec: Int): String =
    if (sec >= 3600) "%d:%02d:%02d".format(sec / 3600, (sec % 3600) / 60, sec % 60)
    else "%d:%02d".format(sec / 60, sec % 60)

fun d1(v: Double): String =
    if (v == Math.floor(v)) v.toLong().toString() else String.format("%.1f", v)

fun dateNice(s: String): String {
    val d = dateOf(s) ?: return s
    val c = Calendar2.of(d)
    return "${c.day} ${MON[c.month]} ${c.year}"
}

val MON = listOf("يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو", "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر")
val DOW = listOf("إثنين", "ثلاثاء", "أربعاء", "خميس", "جمعة", "سبت", "أحد")
val DOW_SHORT = listOf("ن", "ث", "ر", "خ", "ج", "س", "ح")

class Calendar2(val year: Int, val month: Int, val day: Int) {
    companion object {
        fun of(d: java.util.Date): Calendar2 {
            val c = java.util.Calendar.getInstance(); c.time = d
            return Calendar2(c.get(java.util.Calendar.YEAR), c.get(java.util.Calendar.MONTH), c.get(java.util.Calendar.DAY_OF_MONTH))
        }
    }
}
