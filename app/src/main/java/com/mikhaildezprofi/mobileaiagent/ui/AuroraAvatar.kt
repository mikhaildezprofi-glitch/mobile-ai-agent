package com.mikhaildezprofi.mobileaiagent.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

private val AvatarMint = Color(0xFF58E1D2)
private val AvatarViolet = Color(0xFF9B83FF)
private val AvatarGold = Color(0xFFFFC36B)

@Composable
fun AuroraAvatar(style: String, isThinking: Boolean, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "aurora-avatar")
    val pulse by transition.animateFloat(
        initialValue = 0.96f,
        targetValue = if (isThinking) 1.045f else 1.015f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isThinking) 850 else 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "avatar-pulse"
    )
    Canvas(modifier = modifier) {
        val unit = size.minDimension
        val cx = size.width / 2f
        val cy = size.height / 2f
        val scale = pulse
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x663FDFD0), Color(0x333F78D8), Color.Transparent),
                center = Offset(cx, cy),
                radius = unit * .49f
            ),
            radius = unit * .49f,
            center = Offset(cx, cy)
        )
        drawCircle(
            brush = Brush.linearGradient(listOf(Color(0xFF182D4A), Color(0xFF28204C), Color(0xFF123B43))),
            radius = unit * .39f,
            center = Offset(cx, cy)
        )
        val headW = unit * .34f * scale
        val headH = unit * .42f * scale
        val headTop = cy - unit * .27f
        val headLeft = cx - headW / 2f

        if (style == "fox" || style == "cat") {
            val earPath = Path().apply {
                moveTo(cx - headW * .42f, headTop + headH * .18f)
                lineTo(cx - headW * .62f, headTop - unit * (if (style == "fox") .24f else .18f))
                lineTo(cx - headW * .12f, headTop + headH * .05f)
                close()
                moveTo(cx + headW * .42f, headTop + headH * .18f)
                lineTo(cx + headW * .62f, headTop - unit * if (style == "fox") .24f else .18f)
                lineTo(cx + headW * .12f, headTop + headH * .05f)
                close()
            }
            drawPath(
                earPath,
                brush = Brush.linearGradient(listOf(if (style == "fox") AvatarGold else AvatarViolet, Color(0xFF563D80)))
            )
            val innerEar = Path().apply {
                moveTo(cx - headW * .39f, headTop + headH * .08f)
                lineTo(cx - headW * .53f, headTop - unit * .12f)
                lineTo(cx - headW * .20f, headTop + headH * .06f)
                close()
                moveTo(cx + headW * .39f, headTop + headH * .08f)
                lineTo(cx + headW * .53f, headTop - unit * .12f)
                lineTo(cx + headW * .20f, headTop + headH * .06f)
                close()
            }
            drawPath(innerEar, color = Color(0xFFFFB3B9))
        }

        drawOval(
            brush = Brush.linearGradient(
                colors = if (style == "fox") listOf(Color(0xFFFFD08A), Color(0xFFB76B43), Color(0xFF633B59))
                else if (style == "cat") listOf(Color(0xFFC9B8FF), Color(0xFF8064C9), Color(0xFF40386F))
                else listOf(Color(0xFFFFD8C4), Color(0xFFB98291), Color(0xFF514A78)),
                start = Offset(headLeft, headTop),
                end = Offset(headLeft + headW, headTop + headH)
            ),
            topLeft = Offset(headLeft, headTop),
            size = Size(headW, headH)
        )

        if (style == "human") {
            drawOval(
                brush = Brush.linearGradient(listOf(Color(0xFF4B315E), Color(0xFF171D39))),
                topLeft = Offset(cx - headW * .56f, headTop - unit * .04f),
                size = Size(headW * 1.12f, headH * .34f)
            )
            drawOval(
                brush = Brush.linearGradient(listOf(Color(0xFF4F8F9C), Color(0xFF1A3854))),
                topLeft = Offset(cx - unit * .23f, cy + unit * .12f),
                size = Size(unit * .46f, unit * .28f)
            )
        } else {
            val muzzle = Path().apply {
                moveTo(cx - headW * .28f, headTop + headH * .58f)
                quadraticTo(cx, headTop + headH * 1.02f, cx + headW * .28f, headTop + headH * .58f)
                quadraticTo(cx, headTop + headH * .48f, cx - headW * .28f, headTop + headH * .58f)
                close()
            }
            drawPath(muzzle, color = Color(0xFFFFE6D7))
        }

        val eyeY = headTop + headH * .48f
        val eyeOffset = headW * .22f
        drawCircle(Color(0xFF172035), radius = unit * .018f, center = Offset(cx - eyeOffset, eyeY))
        drawCircle(Color(0xFF172035), radius = unit * .018f, center = Offset(cx + eyeOffset, eyeY))
        drawCircle(Color.White.copy(alpha = .8f), radius = unit * .006f, center = Offset(cx - eyeOffset - unit * .005f, eyeY - unit * .006f))
        drawCircle(Color.White.copy(alpha = .8f), radius = unit * .006f, center = Offset(cx + eyeOffset - unit * .005f, eyeY - unit * .006f))
        if (style == "human") {
            drawLine(AvatarGold, Offset(cx, eyeY + unit * .02f), Offset(cx - unit * .006f, eyeY + unit * .075f), strokeWidth = unit * .008f)
            drawLine(AvatarViolet, Offset(cx - unit * .035f, eyeY + unit * .105f), Offset(cx + unit * .035f, eyeY + unit * .105f), strokeWidth = unit * .009f)
        } else {
            drawCircle(Color(0xFF6D4050), radius = unit * .025f, center = Offset(cx, eyeY + unit * .07f))
            drawLine(Color(0xFF8B5360), Offset(cx, eyeY + unit * .09f), Offset(cx, eyeY + unit * .13f), strokeWidth = unit * .008f)
        }
        drawCircle(
            brush = Brush.radialGradient(listOf(Color.White.copy(alpha = .25f), Color.Transparent)),
            radius = unit * .12f,
            center = Offset(cx - unit * .12f, cy - unit * .18f)
        )
        drawCircle(
            color = if (isThinking) AvatarGold.copy(alpha = .85f) else AvatarMint.copy(alpha = .65f),
            radius = unit * .012f,
            center = Offset(cx + unit * .29f, cy + unit * .29f)
        )
        drawCircle(
            color = AvatarViolet.copy(alpha = .8f),
            radius = unit * .008f,
            center = Offset(cx - unit * .3f, cy + unit * .18f)
        )
        drawCircle(
            color = AvatarMint.copy(alpha = .4f),
            radius = unit * .39f,
            center = Offset(cx, cy),
            style = Stroke(width = unit * .006f)
        )
    }
}

@Composable
fun AuroraAvatarPicker(selected: String, onSelected: (String) -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(vertical = 4.dp)
    ) {
        listOf("human" to "Человек", "fox" to "Лиса", "cat" to "Кот").forEach { (id, label) ->
            FilterChip(
                selected = selected == id,
                onClick = { onSelected(id) },
                label = { Text(label) }
            )
        }
    }
}


@Composable
fun AuroraAvatarDisplay(
    style: String,
    imagePath: String?,
    isThinking: Boolean,
    modifier: Modifier = Modifier
) {
    val bitmap = remember(imagePath) {
        imagePath?.let { path ->
            runCatching {
                val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                android.graphics.BitmapFactory.decodeFile(path, bounds)
                var sample = 1
                while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1024) sample *= 2
                val options = android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
                android.graphics.BitmapFactory.decodeFile(path, options)
            }.getOrNull()
        }
    }
    if (bitmap != null) {
        androidx.compose.foundation.Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = "Аватар AURORA",
            modifier = modifier.clip(androidx.compose.foundation.shape.CircleShape),
            contentScale = androidx.compose.ui.layout.ContentScale.Crop
        )
    } else {
        AuroraAvatar(style = if (style == "custom") "human" else style, isThinking = isThinking, modifier = modifier)
    }
}
