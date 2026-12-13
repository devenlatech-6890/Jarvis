package com.deven.jarvis.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.deven.jarvis.ui.theme.Neon
import com.deven.jarvis.ui.theme.scoreColor

@Composable
fun HudBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Neon.Bg)
            .drawBehind {
                val step = 36.dp.toPx()
                var x = 0f
                while (x < size.width) {
                    drawLine(Neon.Cyan.copy(alpha = 0.035f), Offset(x, 0f), Offset(x, size.height), 1f)
                    x += step
                }
                var y = 0f
                while (y < size.height) {
                    drawLine(Neon.Cyan.copy(alpha = 0.035f), Offset(0f, y), Offset(size.width, y), 1f)
                    y += step
                }
                drawRect(
                    Brush.radialGradient(
                        listOf(Neon.Cyan.copy(alpha = 0.12f), Color.Transparent),
                        center = Offset(size.width * 0.9f, 0f),
                        radius = size.width * 0.9f
                    )
                )
                drawRect(
                    Brush.radialGradient(
                        listOf(Neon.Magenta.copy(alpha = 0.09f), Color.Transparent),
                        center = Offset(0f, size.height),
                        radius = size.width
                    )
                )
            },
        content = content
    )
}

@Composable
fun NeonCard(
    modifier: Modifier = Modifier,
    accent: Color = Neon.Cyan,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    val base = modifier
        .fillMaxWidth()
        .clip(shape)
        .background(Neon.Panel.copy(alpha = 0.88f))
        .border(
            1.dp,
            Brush.linearGradient(listOf(accent.copy(alpha = 0.85f), accent.copy(alpha = 0.15f), Neon.Magenta.copy(alpha = 0.35f))),
            shape
        )
    val clickable = if (onClick != null) base.clickable(onClick = onClick) else base
    Column(modifier = clickable.padding(14.dp), content = content)
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Row(modifier.padding(top = 18.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(width = 3.dp, height = 14.dp).background(Neon.Cyan))
        Text(
            text = text.uppercase(),
            modifier = Modifier.padding(start = 8.dp),
            color = Neon.Cyan,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            letterSpacing = 1.5.sp
        )
    }
}

@Composable
fun NeonChip(text: String, color: Color, modifier: Modifier = Modifier, filled: Boolean = false, onClick: (() -> Unit)? = null) {
    val shape = RoundedCornerShape(50)
    var m = modifier
        .clip(shape)
        .background(if (filled) color.copy(alpha = 0.25f) else color.copy(alpha = 0.08f))
        .border(1.dp, color.copy(alpha = 0.7f), shape)
    if (onClick != null) m = m.clickable(onClick = onClick)
    Text(
        text = text,
        modifier = m.padding(horizontal = 10.dp, vertical = 4.dp),
        color = color,
        fontFamily = FontFamily.Monospace,
        fontSize = 11.sp,
        maxLines = 1
    )
}

@Composable
fun NeonButton(text: String, modifier: Modifier = Modifier, color: Color = Neon.Cyan, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(color.copy(alpha = 0.28f), color.copy(alpha = 0.10f))))
            .border(1.dp, color, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = color, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 13.sp, textAlign = TextAlign.Center)
    }
}

@Composable
fun NeonBar(fraction: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 6.dp) {
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(50))
            .background(Color.White.copy(alpha = 0.07f))
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .drawBehind {
                    drawRect(color, size = Size(size.width * fraction.coerceIn(0f, 1f), size.height))
                }
        )
    }
}

/** Barre empilée (ex. appli / données / cache). */
@Composable
fun StackedBar(parts: List<Pair<Float, Color>>, modifier: Modifier = Modifier, height: Dp = 6.dp) {
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(50))
            .background(Color.White.copy(alpha = 0.07f))
            .drawBehind {
                var x = 0f
                for ((f, c) in parts) {
                    val w = size.width * f.coerceIn(0f, 1f)
                    drawRect(c, topLeft = Offset(x, 0f), size = Size(w, size.height))
                    x += w
                }
            }
    )
}

@Composable
fun ScoreRing(score: Int, modifier: Modifier = Modifier, label: String = "INDICE DE SÉCURITÉ") {
    val color = scoreColor(score)
    val anim by animateFloatAsState(score / 100f, tween(900), label = "score")
    Box(modifier.size(210.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().padding(10.dp)) {
            val stroke = 14.dp.toPx()
            val tl = Offset(stroke / 2, stroke / 2)
            val sz = Size(size.width - stroke, size.height - stroke)
            drawArc(Color.White.copy(alpha = 0.07f), 135f, 270f, false, tl, sz, style = Stroke(stroke, cap = StrokeCap.Round))
            drawArc(color.copy(alpha = 0.22f), 135f, 270f * anim, false, tl, sz, style = Stroke(stroke * 1.9f, cap = StrokeCap.Round))
            drawArc(color, 135f, 270f * anim, false, tl, sz, style = Stroke(stroke, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "$score",
                color = color,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 56.sp
            )
            Text(label, color = Neon.Dim, fontFamily = FontFamily.Monospace, fontSize = 9.sp, letterSpacing = 1.sp)
        }
    }
}

@Composable
fun Sparkline(values: List<Long>, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        if (values.size < 2) return@Canvas
        val max = (values.maxOrNull() ?: 1L).coerceAtLeast(1L).toFloat()
        val path = Path()
        values.forEachIndexed { i, v ->
            val x = size.width * i / (values.size - 1)
            val y = size.height - (v / max) * size.height * 0.92f - 2f
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color.copy(alpha = 0.25f), style = Stroke(6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(path, color, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun AppIcon(pkg: String, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    val ctx = LocalContext.current
    val bmp = remember(pkg) {
        try {
            ctx.packageManager.getApplicationIcon(pkg).toBitmap(96, 96).asImageBitmap()
        } catch (e: Exception) {
            null
        }
    }
    if (bmp != null) {
        Image(bitmap = bmp, contentDescription = null, modifier = modifier.size(size).clip(RoundedCornerShape(10.dp)))
    } else {
        Box(modifier.size(size).clip(CircleShape).background(Neon.Panel).border(1.dp, Neon.Dim, CircleShape))
    }
}

@Composable
fun StatTile(value: String, label: String, color: Color, modifier: Modifier = Modifier) {
    NeonCard(modifier = modifier, accent = color) {
        Text(value, color = color, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 24.sp)
        Text(label, color = Neon.Dim, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
fun Dim(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier = modifier, color = Neon.Dim, style = MaterialTheme.typography.bodySmall)
}
