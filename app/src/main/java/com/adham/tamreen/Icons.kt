package com.adham.tamreen

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * UI icons are drawn here instead of using emoji: same stroke weight, same corner style, and they
 * take the theme colour so they stay legible on the dark background. Vector paths cost nothing in
 * the APK, render offline and never fall back to another font.
 * Geometry is normalised 0..1 inside a square box so every glyph keeps the same optical size.
 */
enum class GIcon {
    Home, Lift, Scale, Meat, Calendar, Gear, Book, Wrench, Check, CheckBox, Warn, Wind,
    Plus, Minus, Trash, Camera, Flame, Trophy, Close, Swap, Clock, Pencil, Info, Image, Target,
    ArrowR, ArrowL, ArrowU, ArrowD, Undo, Repeat
}

@Composable
fun Ico(g: GIcon, mod: Modifier = Modifier, tint: Color = Txt, weight: Float = 1f) {
    Canvas(mod) {
        val s = minOf(size.width, size.height)
        if (s <= 0f) return@Canvas
        val ox = (size.width - s) / 2f
        val oy = (size.height - s) / 2f
        val st = s * 0.082f * weight
        val col = tint

        fun P(x: Float, y: Float) = Offset(ox + x * s, oy + y * s)

        fun poly(v: FloatArray, closed: Boolean): Path {
            val p = Path()
            var i = 0
            while (i + 1 < v.size) {
                val o = P(v[i], v[i + 1])
                if (i == 0) p.moveTo(o.x, o.y) else p.lineTo(o.x, o.y)
                i += 2
            }
            if (closed) p.close()
            return p
        }

        fun stroke(vararg v: Float, closed: Boolean = false, w: Float = st) {
            drawPath(poly(v, closed), col, style = Stroke(width = w, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }

        fun curve(x1: Float, y1: Float, cx: Float, cy: Float, x2: Float, y2: Float, w: Float = st) {
            val p = Path().apply {
                moveTo(P(x1, y1).x, P(x1, y1).y)
                quadraticBezierTo(P(cx, cy).x, P(cx, cy).y, P(x2, y2).x, P(x2, y2).y)
            }
            drawPath(p, col, style = Stroke(width = w, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }

        fun fill(vararg v: Float) {
            if (v.size < 6) return
            drawPath(poly(v, true), col)
        }

        fun dot(x: Float, y: Float, r: Float) = drawCircle(col, s * r, P(x, y))

        fun ring(x: Float, y: Float, r: Float, w: Float = st) =
            drawCircle(col, s * r, P(x, y), style = Stroke(width = w))

        fun rr(x: Float, y: Float, ww: Float, hh: Float, r: Float, w: Float = st) {
            val p = Path().apply {
                val a = P(x, y)
                addRoundRect(RoundRect(a.x, a.y, a.x + ww * s, a.y + hh * s, CornerRadius(r * s)))
            }
            drawPath(p, col, style = Stroke(width = w, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }

        fun head(x: Float, y: Float, dx: Float, dy: Float, arm: Float) {
            // arrow head: two short strokes symmetric about the (dx,dy) direction
            val px = -dy
            val py = dx
            stroke(x - dx * arm + px * arm, y - dy * arm + py * arm, x, y, x - dx * arm - px * arm, y - dy * arm - py * arm)
        }

        when (g) {
            GIcon.Home -> {
                stroke(0.08f, 0.46f, 0.50f, 0.10f, 0.92f, 0.46f)
                stroke(0.20f, 0.43f, 0.20f, 0.90f, 0.80f, 0.90f, 0.80f, 0.43f)
                stroke(0.40f, 0.90f, 0.40f, 0.62f, 0.60f, 0.62f, 0.60f, 0.90f)
            }

            GIcon.Lift -> {
                stroke(0.06f, 0.50f, 0.94f, 0.50f)
                stroke(0.20f, 0.30f, 0.20f, 0.70f, w = st * 1.15f)
                stroke(0.31f, 0.38f, 0.31f, 0.62f)
                stroke(0.69f, 0.38f, 0.69f, 0.62f)
                stroke(0.80f, 0.30f, 0.80f, 0.70f, w = st * 1.15f)
            }

            GIcon.Scale -> {
                rr(0.10f, 0.16f, 0.80f, 0.68f, 0.20f)
                ring(0.50f, 0.46f, 0.15f, st * 0.9f)
                stroke(0.50f, 0.46f, 0.60f, 0.36f)
                stroke(0.34f, 0.66f, 0.66f, 0.66f, w = st * 0.8f)
            }

            GIcon.Meat -> {
                drawCircle(col, s * 0.25f, P(0.42f, 0.60f))
                stroke(0.58f, 0.44f, 0.80f, 0.22f, w = st * 1.1f)
                dot(0.86f, 0.26f, 0.075f)
                dot(0.78f, 0.15f, 0.075f)
            }

            GIcon.Calendar -> {
                rr(0.11f, 0.20f, 0.78f, 0.66f, 0.12f)
                stroke(0.30f, 0.12f, 0.30f, 0.28f)
                stroke(0.70f, 0.12f, 0.70f, 0.28f)
                stroke(0.11f, 0.40f, 0.89f, 0.40f, w = st * 0.85f)
                dot(0.34f, 0.58f, 0.055f)
                dot(0.52f, 0.58f, 0.055f)
                dot(0.34f, 0.73f, 0.055f)
            }

            GIcon.Gear -> {
                ring(0.50f, 0.50f, 0.16f, st)
                for (i in 0 until 8) {
                    val a = Math.toRadians((i * 45).toDouble())
                    val cx = Math.cos(a).toFloat()
                    val sy = Math.sin(a).toFloat()
                    stroke(0.50f + cx * 0.26f, 0.50f + sy * 0.26f, 0.50f + cx * 0.40f, 0.50f + sy * 0.40f, w = st * 1.1f)
                }
            }

            GIcon.Book -> {
                stroke(0.50f, 0.24f, 0.50f, 0.78f)
                stroke(0.50f, 0.24f, 0.16f, 0.20f, 0.10f, 0.26f, 0.10f, 0.78f, 0.50f, 0.78f)
                stroke(0.50f, 0.24f, 0.84f, 0.20f, 0.90f, 0.26f, 0.90f, 0.78f, 0.50f, 0.78f)
            }

            GIcon.Wrench -> {
                drawArc(
                    col, -35f, 250f, false,
                    topLeft = P(0.52f, 0.08f),
                    size = Size(s * 0.40f, s * 0.40f),
                    style = Stroke(width = st * 1.1f, cap = StrokeCap.Round)
                )
                stroke(0.60f, 0.44f, 0.20f, 0.84f, w = st * 1.3f)
            }

            GIcon.Check -> stroke(0.16f, 0.54f, 0.40f, 0.78f, 0.86f, 0.28f, w = st * 1.2f)

            GIcon.CheckBox -> {
                rr(0.10f, 0.10f, 0.80f, 0.80f, 0.22f)
                stroke(0.27f, 0.51f, 0.43f, 0.67f, 0.74f, 0.33f, w = st * 1.1f)
            }

            GIcon.Warn -> {
                stroke(0.50f, 0.12f, 0.90f, 0.82f, 0.10f, 0.82f, closed = true, w = st * 0.95f)
                stroke(0.50f, 0.36f, 0.50f, 0.58f, w = st * 1.1f)
                dot(0.50f, 0.70f, 0.055f)
            }

            GIcon.Wind -> {
                stroke(0.12f, 0.38f, 0.56f, 0.38f)
                curve(0.56f, 0.38f, 0.78f, 0.38f, 0.72f, 0.22f)
                stroke(0.12f, 0.56f, 0.66f, 0.56f)
                curve(0.66f, 0.56f, 0.90f, 0.56f, 0.80f, 0.74f)
                stroke(0.12f, 0.74f, 0.40f, 0.74f)
            }

            GIcon.Plus -> stroke(0.50f, 0.14f, 0.50f, 0.86f, 0.14f, 0.50f, 0.86f, 0.50f, w = st * 1.15f)

            GIcon.Minus -> stroke(0.14f, 0.50f, 0.86f, 0.50f, w = st * 1.15f)

            GIcon.Trash -> {
                stroke(0.16f, 0.26f, 0.84f, 0.26f)
                stroke(0.36f, 0.26f, 0.40f, 0.14f, 0.60f, 0.14f, 0.64f, 0.26f)
                stroke(0.24f, 0.30f, 0.28f, 0.88f, 0.72f, 0.88f, 0.76f, 0.30f)
                stroke(0.42f, 0.42f, 0.44f, 0.76f, w = st * 0.8f)
                stroke(0.58f, 0.42f, 0.56f, 0.76f, w = st * 0.8f)
            }

            GIcon.Camera -> {
                rr(0.08f, 0.28f, 0.84f, 0.56f, 0.14f)
                stroke(0.32f, 0.28f, 0.38f, 0.16f, 0.62f, 0.16f, 0.68f, 0.28f)
                ring(0.50f, 0.56f, 0.16f, st)
            }

            GIcon.Flame -> {
                val p = Path().apply {
                    moveTo(P(0.50f, 0.08f).x, P(0.50f, 0.08f).y)
                    cubicTo(P(0.78f, 0.32f).x, P(0.78f, 0.32f).y, P(0.80f, 0.50f).x, P(0.80f, 0.50f).y, P(0.72f, 0.68f).x, P(0.72f, 0.68f).y)
                    cubicTo(P(0.66f, 0.86f).x, P(0.66f, 0.86f).y, P(0.34f, 0.86f).x, P(0.34f, 0.86f).y, P(0.28f, 0.68f).x, P(0.28f, 0.68f).y)
                    cubicTo(P(0.22f, 0.50f).x, P(0.22f, 0.50f).y, P(0.36f, 0.38f).x, P(0.36f, 0.38f).y, P(0.50f, 0.08f).x, P(0.50f, 0.08f).y)
                    close()
                }
                drawPath(p, col)
                val inner = Path().apply {
                    moveTo(P(0.50f, 0.46f).x, P(0.50f, 0.46f).y)
                    cubicTo(P(0.64f, 0.60f).x, P(0.64f, 0.60f).y, P(0.62f, 0.72f).x, P(0.62f, 0.72f).y, P(0.50f, 0.78f).x, P(0.50f, 0.78f).y)
                    cubicTo(P(0.38f, 0.72f).x, P(0.38f, 0.72f).y, P(0.37f, 0.60f).x, P(0.37f, 0.60f).y, P(0.50f, 0.46f).x, P(0.50f, 0.46f).y)
                    close()
                }
                drawPath(inner, Bg0)
            }

            GIcon.Trophy -> {
                stroke(0.28f, 0.16f, 0.72f, 0.16f, 0.68f, 0.46f, 0.50f, 0.58f, 0.32f, 0.46f, 0.28f, 0.16f, closed = true)
                stroke(0.28f, 0.22f, 0.14f, 0.26f, 0.20f, 0.44f, 0.34f, 0.42f)
                stroke(0.72f, 0.22f, 0.86f, 0.26f, 0.80f, 0.44f, 0.66f, 0.42f)
                stroke(0.50f, 0.58f, 0.50f, 0.72f)
                stroke(0.32f, 0.86f, 0.68f, 0.86f)
            }

            GIcon.Close -> stroke(0.20f, 0.20f, 0.80f, 0.80f, 0.80f, 0.20f, 0.20f, 0.80f, w = st * 1.15f)

            GIcon.Swap -> {
                stroke(0.16f, 0.34f, 0.78f, 0.34f)
                head(0.82f, 0.34f, 1f, 0f, 0.16f)
                stroke(0.84f, 0.66f, 0.22f, 0.66f)
                head(0.18f, 0.66f, -1f, 0f, 0.16f)
            }

            GIcon.Clock -> {
                ring(0.50f, 0.50f, 0.38f, st)
                stroke(0.50f, 0.50f, 0.50f, 0.28f, w = st * 0.95f)
                stroke(0.50f, 0.50f, 0.66f, 0.56f, w = st * 0.95f)
            }

            GIcon.Pencil -> {
                stroke(0.20f, 0.80f, 0.16f, 0.62f, 0.60f, 0.18f, 0.78f, 0.36f, 0.34f, 0.80f, closed = true)
                stroke(0.52f, 0.26f, 0.70f, 0.44f, w = st * 0.85f)
                stroke(0.16f, 0.62f, 0.34f, 0.80f, w = st * 0.85f)
            }

            GIcon.Info -> {
                ring(0.50f, 0.50f, 0.38f, st)
                stroke(0.50f, 0.44f, 0.50f, 0.68f, w = st * 1.1f)
                dot(0.50f, 0.31f, 0.055f)
            }

            GIcon.Image -> {
                rr(0.09f, 0.18f, 0.82f, 0.64f, 0.12f)
                dot(0.30f, 0.38f, 0.075f)
                stroke(0.16f, 0.74f, 0.38f, 0.50f, 0.54f, 0.66f, 0.66f, 0.54f, 0.84f, 0.74f)
            }

            GIcon.Target -> {
                ring(0.50f, 0.50f, 0.38f, st * 0.9f)
                ring(0.50f, 0.50f, 0.20f, st * 0.9f)
                dot(0.50f, 0.50f, 0.06f)
            }

            GIcon.ArrowR -> {
                stroke(0.16f, 0.50f, 0.82f, 0.50f)
                head(0.84f, 0.50f, 1f, 0f, 0.20f)
            }

            GIcon.ArrowL -> {
                stroke(0.84f, 0.50f, 0.18f, 0.50f)
                head(0.16f, 0.50f, -1f, 0f, 0.20f)
            }

            GIcon.ArrowU -> {
                stroke(0.50f, 0.84f, 0.50f, 0.18f)
                head(0.50f, 0.16f, 0f, -1f, 0.20f)
            }

            GIcon.ArrowD -> {
                stroke(0.50f, 0.16f, 0.50f, 0.82f)
                head(0.50f, 0.84f, 0f, 1f, 0.20f)
            }

            GIcon.Undo -> {
                drawArc(
                    col, 200f, 220f, false,
                    topLeft = P(0.16f, 0.22f),
                    size = Size(s * 0.68f, s * 0.68f),
                    style = Stroke(width = st, cap = StrokeCap.Round)
                )
                stroke(0.20f, 0.30f, 0.14f, 0.52f, 0.38f, 0.50f)
            }

            GIcon.Repeat -> {
                stroke(0.20f, 0.36f, 0.76f, 0.36f)
                head(0.80f, 0.36f, 1f, 0f, 0.15f)
                stroke(0.80f, 0.66f, 0.24f, 0.66f)
                head(0.20f, 0.66f, -1f, 0f, 0.15f)
            }
        }
    }
}

/** icon + label as one unit, for section headers that used to carry an emoji */
@Composable
fun IcoText(g: GIcon, text: String, tint: Color = Blue, fontSize: Int = 14, gap: Dp = 8.dp, bold: Boolean = true) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Ico(g, Modifier.size((fontSize + 6).dp), tint)
        Spacer(Modifier.width(gap))
        Text(text, color = tint, fontSize = fontSize.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
    }
}

/** icon centred in a soft tile, for row thumbnails and badges */
@Composable
fun IcoTile(g: GIcon, tint: Color = Blue, box: Dp = 34.dp, bg: Color = Bg2, pad: Dp = 7.dp) {
    Box(Modifier.size(box).clip(RoundedCornerShape(10.dp)).background(bg), Alignment.Center) {
        Ico(g, Modifier.size(box - pad * 2f), tint)
    }
}
