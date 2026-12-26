package com.byj.app.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private data class CropGeom(
    val baseScale: Float,
    val imageLeft: Float,
    val imageTop: Float,
    val imageWidth: Float,
    val imageHeight: Float,
    val initial: Rect,
) {
    val imageBounds: Rect
        get() = Rect(imageLeft, imageTop, imageLeft + imageWidth, imageTop + imageHeight)
}

@Composable
fun ImageCropDialog(
    source: Bitmap,
    onDismiss: () -> Unit,
    onConfirm: (Bitmap) -> Unit,
) {
    val boxDp = 300.dp
    val boxPx = with(LocalDensity.current) { boxDp.toPx() }
    val geom = remember(source, boxPx) {
        val bs = min(boxPx / source.width, boxPx / source.height)
        val dw = source.width * bs
        val dh = source.height * bs
        val ox = (boxPx - dw) / 2f
        val oy = (boxPx - dh) / 2f
        val mx = dw * 0.12f
        val my = dh * 0.12f
        CropGeom(
            baseScale = bs,
            imageLeft = ox,
            imageTop = oy,
            imageWidth = dw,
            imageHeight = dh,
            initial = Rect(ox + mx, oy + my, ox + dw - mx, oy + dh - my),
        )
    }
    var crop by remember(source, geom) { mutableStateOf(geom.initial) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("裁剪图片", fontSize = 17.sp, fontWeight = FontWeight.SemiBold) },
        text = {
            Column {
                Box(
                    modifier = Modifier
                        .size(boxDp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black)
                        .pointerInput(source, geom) {
                            val minSize = 48.dp.toPx()
                            val touchRadius = 36.dp.toPx()
                            var dragMode = 0
                            detectDragGestures(
                                onDragStart = { pos ->
                                    val c = crop
                                    dragMode = when {
                                        (pos - c.topLeft).getDistance() <= touchRadius -> 1
                                        (pos - Offset(c.right, c.top)).getDistance() <= touchRadius -> 2
                                        (pos - Offset(c.left, c.bottom)).getDistance() <= touchRadius -> 3
                                        (pos - Offset(c.right, c.bottom)).getDistance() <= touchRadius -> 4
                                        c.contains(pos) -> 5
                                        else -> 0
                                    }
                                },
                                onDragEnd = { dragMode = 0 },
                                onDragCancel = { dragMode = 0 },
                                onDrag = { change, drag ->
                                    change.consume()
                                    val b = geom.imageBounds
                                    val c = crop
                                    var l = c.left
                                    var t = c.top
                                    var r = c.right
                                    var bt = c.bottom
                                    when (dragMode) {
                                        1 -> {
                                            l = (c.left + drag.x).coerceIn(b.left, r - minSize)
                                            t = (c.top + drag.y).coerceIn(b.top, bt - minSize)
                                        }
                                        2 -> {
                                            r = (c.right + drag.x).coerceIn(l + minSize, b.right)
                                            t = (c.top + drag.y).coerceIn(b.top, bt - minSize)
                                        }
                                        3 -> {
                                            l = (c.left + drag.x).coerceIn(b.left, r - minSize)
                                            bt = (c.bottom + drag.y).coerceIn(t + minSize, b.bottom)
                                        }
                                        4 -> {
                                            r = (c.right + drag.x).coerceIn(l + minSize, b.right)
                                            bt = (c.bottom + drag.y).coerceIn(t + minSize, b.bottom)
                                        }
                                        5 -> {
                                            val w = c.width
                                            val h = c.height
                                            val nl = (c.left + drag.x).coerceIn(b.left, b.right - w)
                                            val nt = (c.top + drag.y).coerceIn(b.top, b.bottom - h)
                                            l = nl
                                            t = nt
                                            r = nl + w
                                            bt = nt + h
                                        }
                                    }
                                    if (dragMode != 0) {
                                        crop = Rect(l, t, r, bt)
                                    }
                                },
                            )
                        },
                ) {
                    Image(
                        bitmap = source.asImageBitmap(),
                        contentDescription = "待裁剪图片",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit,
                    )
                    Canvas(Modifier.fillMaxSize()) {
                        val c = crop
                        val scrim = Color.Black.copy(alpha = 0.58f)
                        // 裁剪框外遮罩
                        drawRect(scrim, Offset(0f, 0f), Size(size.width, c.top))
                        drawRect(scrim, Offset(0f, c.bottom), Size(size.width, size.height - c.bottom))
                        drawRect(scrim, Offset(0f, c.top), Size(c.left, c.height))
                        drawRect(scrim, Offset(c.right, c.top), Size(size.width - c.right, c.height))
                        // 裁剪框边线
                        drawRect(
                            color = Color.White,
                            topLeft = c.topLeft,
                            size = c.size,
                            style = Stroke(width = 2.dp.toPx()),
                        )
                        // 三分辅助线
                        val grid = Color.White.copy(alpha = 0.45f)
                        val stroke = 1.dp.toPx()
                        drawLine(grid, Offset(c.left + c.width / 3f, c.top), Offset(c.left + c.width / 3f, c.bottom), stroke)
                        drawLine(grid, Offset(c.left + c.width * 2f / 3f, c.top), Offset(c.left + c.width * 2f / 3f, c.bottom), stroke)
                        drawLine(grid, Offset(c.left, c.top + c.height / 3f), Offset(c.right, c.top + c.height / 3f), stroke)
                        drawLine(grid, Offset(c.left, c.top + c.height * 2f / 3f), Offset(c.right, c.top + c.height * 2f / 3f), stroke)
                        // 四角拖动手柄
                        val handle = 7.dp.toPx()
                        listOf(
                            c.topLeft,
                            Offset(c.right, c.top),
                            Offset(c.left, c.bottom),
                            Offset(c.right, c.bottom),
                        ).forEach { p ->
                            drawCircle(Color.White, handle, p)
                            drawCircle(Color(0xFFFE2C55), handle * 0.55f, p)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "拖动裁剪框四角调整大小，拖动框内移动位置",
                    fontSize = 12.sp,
                    color = Color(0xFF777777),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val c = crop
                val left = ((c.left - geom.imageLeft) / geom.baseScale)
                    .roundToInt().coerceIn(0, (source.width - 1).coerceAtLeast(0))
                val top = ((c.top - geom.imageTop) / geom.baseScale)
                    .roundToInt().coerceIn(0, (source.height - 1).coerceAtLeast(0))
                val w = (c.width / geom.baseScale).roundToInt().coerceIn(1, source.width - left)
                val h = (c.height / geom.baseScale).roundToInt().coerceIn(1, source.height - top)
                var out = Bitmap.createBitmap(source, left, top, w, h)
                val maxOut = 1280
                if (max(out.width, out.height) > maxOut) {
                    val ratio = maxOut.toFloat() / max(out.width, out.height)
                    val nw = (out.width * ratio).roundToInt().coerceAtLeast(1)
                    val nh = (out.height * ratio).roundToInt().coerceAtLeast(1)
                    val scaled = Bitmap.createScaledBitmap(out, nw, nh, true)
                    if (scaled !== out) out.recycle()
                    out = scaled
                }
                onConfirm(out)
            }) { Text("完成") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}
