package com.byj.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.byj.app.data.Repo
import com.byj.app.data.WheelFeed
import com.byj.app.data.WheelLog
import com.byj.app.data.WheelPrize
import com.byj.app.data.WheelState
import com.byj.app.data.WheelTenResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private const val SPIN_MILLIS = 4200

private fun fmt2(v: Double): String = String.format(Locale.CHINA, "%.2f", v)

private fun signed2(v: Double): String = (if (v > 0) "+" else "") + fmt2(v)

@Composable
fun WheelScreen(snack: (String) -> Unit, onBack: () -> Unit) {
    var state by remember { mutableStateOf<WheelState?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var spinning by remember { mutableStateOf(false) }
    var spinMode by remember { mutableStateOf("") }
    var tenResult by remember { mutableStateOf<WheelTenResult?>(null) }
    val rotation = remember { Animatable(0f) }
    var rotationReady by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    BackHandler { onBack() }

    suspend fun loadWheel(showLoading: Boolean) {
        if (showLoading) loading = true
        error = null
        try {
            val fresh = Repo.wheel()
            state = fresh
            if (!rotationReady && fresh.prizes.isNotEmpty()) {
                rotation.snapTo(-(360f / fresh.prizes.size) / 2f)
                rotationReady = true
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "加载失败"
        } finally {
            loading = false
        }
    }

    LaunchedEffect(reload) { loadWheel(state == null) }

    fun doSpin(ten: Boolean) {
        val st = state ?: return
        if (spinning || !st.enabled) return
        if (st.prizes.isEmpty()) {
            snack("暂无可抽奖项")
            return
        }
        if (st.poolEmpty) {
            snack("今天的奖池已经抽完")
            return
        }
        scope.launch {
            spinning = true
            spinMode = if (ten) "ten" else "one"
            try {
                if (!ten) {
                    val r = Repo.wheelSpin()
                    state = state?.copy(balance = r.balance)
                    val count = state?.prizes?.size ?: st.prizes.size
                    spinTo(rotation, r.index, count)
                    val msg = if (r.amount > 0) {
                        "抽中${r.name}，${fmt2(r.amount)} 元已打进余额"
                    } else {
                        "抽中${r.name}"
                    }
                    snack(msg)
                } else {
                    val r = Repo.wheelSpinTen()
                    state = state?.copy(balance = r.balance)
                    val count = state?.prizes?.size ?: st.prizes.size
                    if (r.items.isNotEmpty()) {
                        spinTo(rotation, r.items.last().index, count)
                    }
                    tenResult = r
                }
                runCatching { Repo.wheel() }.onSuccess { fresh -> state = fresh }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                snack(e.message ?: "抽奖失败")
            } finally {
                spinning = false
                spinMode = ""
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 4.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
        }
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp)
                .padding(top = 2.dp),
        ) {
            ErrorBar(error) { reload++ }
            if (loading && state == null) LoadingRow("加载转盘…")

            state?.let { st ->
                WheelStatsCard(st)
                Spacer(Modifier.height(12.dp))
                WheelPanel(
                    st = st,
                    rotation = rotation.value,
                    spinning = spinning,
                    spinMode = spinMode,
                    onSpin = { ten -> doSpin(ten) },
                )
                Spacer(Modifier.height(12.dp))
                WheelTicker(st.feed)
                Spacer(Modifier.height(12.dp))
                WheelLogs(st.logs)
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    tenResult?.let { r ->
        WheelTenDialog(r) { tenResult = null }
    }
}

@Composable
private fun WheelStatsCard(st: WheelState) {
    val stats = st.stats
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFFFE2C55), Color(0xFF8A2BE2), Color(0xFF2F6BFF))
                )
            )
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text("可用余额（元）", fontSize = 12.sp, color = Color(0xFFEADDFF))
                Spacer(Modifier.height(2.dp))
                Text(
                    fmt2(st.balance),
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("单次费用", fontSize = 11.sp, color = Color(0xFFEADDFF))
                Text(
                    "${fmt2(st.price)} 元",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WheelStatCell(
                title = "今日抽奖",
                value = "${stats.todayCount} 次",
                sub = "昨日 ${stats.yesterdayCount} 次",
                modifier = Modifier.weight(1f),
            )
            WheelStatCell(
                title = "今日花费",
                value = fmt2(stats.todayCost),
                sub = "中奖 ${fmt2(stats.todayWin)} 元",
                modifier = Modifier.weight(1f),
            )
            WheelStatCell(
                title = "今日净收益",
                value = signed2(stats.todayIncome),
                sub = "昨日 ${signed2(stats.yesterdayIncome)} 元",
                modifier = Modifier.weight(1f),
                loss = stats.todayIncome < 0,
            )
        }
    }
}

@Composable
private fun WheelStatCell(
    title: String,
    value: String,
    sub: String,
    modifier: Modifier = Modifier,
    loss: Boolean = false,
) {
    Column(modifier) {
        Text(title, fontSize = 10.sp, color = Color(0xFFEADDFF))
        Spacer(Modifier.height(2.dp))
        Text(
            value,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = if (loss) Color(0xFFFFD166) else Color.White,
            maxLines = 1,
        )
        Text(sub, fontSize = 9.sp, color = Color(0xFFDDD6FE), maxLines = 1)
    }
}

@Composable
private fun WheelPanel(
    st: WheelState,
    rotation: Float,
    spinning: Boolean,
    spinMode: String,
    onSpin: (Boolean) -> Unit,
) {
    val prizeCount = st.prizes.size
    val ringAvailable = st.enabled && prizeCount > 0
    val blockReason = when {
        !st.enabled -> "转盘还没开放"
        prizeCount == 0 -> "暂无可抽奖项"
        st.poolEmpty -> "今天的奖池已经抽完"
        else -> null
    }
    val canSpin = ringAvailable && !spinning && !st.poolEmpty

    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "大转盘",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            if (st.enabled) {
                Text(
                    "每次 ${fmt2(st.price)} 元",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .background(
                            MaterialTheme.colorScheme.primaryContainer,
                            RoundedCornerShape(50),
                        )
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        if (ringAvailable) {
            WheelDisc(
                prizes = st.prizes,
                rotationDeg = rotation,
                spinning = spinning,
                canSpin = canSpin,
                onHubClick = { onSpin(false) },
            )
        } else {
            Box(
                Modifier.fillMaxWidth().height(180.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    blockReason ?: "暂无可抽奖项",
                    fontSize = 13.sp,
                    color = Color(0xFF999999),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            blockReason ?: "点击转盘中心或下方按钮开始抽奖",
            fontSize = 11.sp,
            color = if (blockReason != null) MaterialTheme.colorScheme.error else Color(0xFF999999),
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = { onSpin(false) },
                enabled = canSpin,
                shape = RoundedCornerShape(50),
                modifier = Modifier.weight(1f),
            ) {
                if (spinning && spinMode == "one") {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = Color.White,
                    )
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    if (spinning && spinMode == "one") "抽奖中…" else "抽一次",
                    fontSize = 13.sp,
                    maxLines = 1,
                )
            }
            OutlinedButton(
                onClick = { onSpin(true) },
                enabled = canSpin,
                shape = RoundedCornerShape(50),
                modifier = Modifier.weight(1f),
            ) {
                if (spinning && spinMode == "ten") {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    if (spinning && spinMode == "ten") "十连抽中…" else "十连抽 · ${fmt2(st.price * 10)} 元",
                    fontSize = 12.sp,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun WheelDisc(
    prizes: List<WheelPrize>,
    rotationDeg: Float,
    spinning: Boolean,
    canSpin: Boolean,
    onHubClick: () -> Unit,
) {
    val textMeasurer = rememberTextMeasurer()
    val sweep = 360f / prizes.size
    Box(
        modifier = Modifier.fillMaxWidth().aspectRatio(1f),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2f - 14.dp.toPx()
            val center = Offset(size.width / 2f, size.height / 2f)
            val discRect = Rect(
                center.x - radius,
                center.y - radius,
                center.x + radius,
                center.y + radius,
            )
            val discPath = Path().apply { addOval(discRect) }

            clipPath(discPath) {
                drawCircle(Color.White, radius = radius, center = center)
                prizes.forEachIndexed { i, _ ->
                    val start = -90f + rotationDeg + i * sweep
                    val color = if (i % 2 == 0) Color(0xFFFFE4EB) else Color(0xFFFFFFFF)
                    drawArc(
                        color = color,
                        startAngle = start,
                        sweepAngle = sweep + 0.6f,
                        useCenter = true,
                        topLeft = Offset(center.x - radius, center.y - radius),
                        size = Size(radius * 2f, radius * 2f),
                    )
                }
                prizes.indices.forEach { i ->
                    val ang = Math.toRadians((-90f + rotationDeg + i * sweep).toDouble())
                    drawLine(
                        color = Color(0x33FE2C55),
                        start = center,
                        end = Offset(
                            center.x + cos(ang).toFloat() * radius,
                            center.y + sin(ang).toFloat() * radius,
                        ),
                        strokeWidth = 1.dp.toPx(),
                    )
                }
            }

            drawCircle(
                color = Color(0xFFFE2C55),
                radius = radius,
                center = center,
                style = Stroke(width = 4.dp.toPx()),
            )
            drawCircle(
                color = Color(0xFFFFD166),
                radius = radius - 4.dp.toPx(),
                center = center,
                style = Stroke(width = 2.dp.toPx()),
            )

            prizes.indices.forEach { i ->
                val ang = Math.toRadians((-90f + rotationDeg + i * sweep).toDouble())
                val p = Offset(
                    center.x + cos(ang).toFloat() * radius,
                    center.y + sin(ang).toFloat() * radius,
                )
                drawCircle(Color.White, radius = 2.8.dp.toPx(), center = p)
                drawCircle(
                    Color(0xFFFFD166),
                    radius = 2.8.dp.toPx(),
                    center = p,
                    style = Stroke(width = 1.dp.toPx()),
                )
            }

            val labelRadius = radius * 0.63f
            val maxLabelWidth = (2f * labelRadius * sin(Math.toRadians(sweep / 2.0)).toFloat() * 0.88f)
                .coerceAtLeast(24.dp.toPx())
            val maxW = maxLabelWidth.roundToInt().coerceAtLeast(1)
            val amountStyle = TextStyle(
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFB3153A),
                textAlign = TextAlign.Center,
            )
            val nameStyle = TextStyle(
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                color = Color(0xFF6B2B3D),
                textAlign = TextAlign.Center,
            )
            val gap = 1.dp.toPx()
            prizes.forEachIndexed { i, prize ->
                val ang = Math.toRadians((-90f + rotationDeg + (i + 0.5f) * sweep).toDouble())
                val cx = center.x + cos(ang).toFloat() * labelRadius
                val cy = center.y + sin(ang).toFloat() * labelRadius
                val nameLayout = textMeasurer.measure(
                    text = prize.name,
                    style = nameStyle,
                    overflow = TextOverflow.Ellipsis,
                    maxLines = 1,
                    constraints = Constraints(maxWidth = maxW),
                )
                val amountLayout = if (prize.amount > 0.0) {
                    textMeasurer.measure(
                        text = fmt2(prize.amount),
                        style = amountStyle,
                        overflow = TextOverflow.Ellipsis,
                        maxLines = 1,
                        constraints = Constraints(maxWidth = maxW),
                    )
                } else {
                    null
                }
                if (amountLayout != null) {
                    val totalH = amountLayout.size.height + gap + nameLayout.size.height
                    val top = cy - totalH / 2f
                    drawText(
                        amountLayout,
                        topLeft = Offset(cx - amountLayout.size.width / 2f, top),
                    )
                    drawText(
                        nameLayout,
                        topLeft = Offset(cx - nameLayout.size.width / 2f, top + amountLayout.size.height + gap),
                    )
                } else {
                    drawText(
                        nameLayout,
                        topLeft = Offset(cx - nameLayout.size.width / 2f, cy - nameLayout.size.height / 2f),
                    )
                }
            }

            val tip = Offset(center.x, center.y - radius + 24.dp.toPx())
            val pointerLeft = Offset(center.x - 12.dp.toPx(), center.y - radius - 8.dp.toPx())
            val pointerRight = Offset(center.x + 12.dp.toPx(), center.y - radius - 8.dp.toPx())
            val pointer = Path().apply {
                moveTo(tip.x, tip.y)
                lineTo(pointerLeft.x, pointerLeft.y)
                lineTo(pointerRight.x, pointerRight.y)
                close()
            }
            drawPath(pointer, Color(0xFFFE2C55))
            drawPath(
                pointer,
                Color.White,
                style = Stroke(width = 2.dp.toPx(), join = StrokeJoin.Round),
            )
            drawCircle(
                Color.White,
                radius = 2.4.dp.toPx(),
                center = Offset(center.x, center.y - radius + 3.dp.toPx()),
            )
        }

        val hubBrush = if (canSpin) {
            Brush.linearGradient(listOf(Color(0xFFFE2C55), Color(0xFFD81E4A)))
        } else {
            Brush.linearGradient(listOf(Color(0xFFC3C8D2), Color(0xFF9AA0AC)))
        }
        Column(
            modifier = Modifier
                .size(76.dp)
                .shadow(6.dp, CircleShape)
                .clip(CircleShape)
                .background(hubBrush)
                .border(3.dp, Color.White, CircleShape)
                .clickable(enabled = canSpin) { onHubClick() },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                if (spinning) "转动中" else "抽奖",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                if (spinning) "请稍候" else "GO",
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 10.sp,
            )
        }
    }
}

@Composable
private fun WheelTicker(feed: List<WheelFeed>) {
    var index by remember { mutableIntStateOf(0) }
    LaunchedEffect(feed.size) {
        index = 0
        if (feed.size > 1) {
            while (true) {
                delay(3200)
                index = (index + 1) % feed.size
            }
        }
    }
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "中奖播报",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(6.dp))
                    .padding(horizontal = 7.dp, vertical = 3.dp),
            )
            Spacer(Modifier.width(10.dp))
            Box(Modifier.weight(1f)) {
                if (feed.isEmpty()) {
                    Text("暂时没有中奖", fontSize = 12.sp, color = Color(0xFF999999))
                } else {
                    val safeIndex = index % feed.size
                    Crossfade(targetState = safeIndex, label = "wheel-feed") { i ->
                        val f = feed.getOrNull(i) ?: feed.first()
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "${f.who} 抽中 ",
                                fontSize = 12.sp,
                                color = Color(0xFF555555),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Text(
                                f.name,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WheelLogs(logs: List<WheelLog>) {
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "我的记录",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Text(
                "最近 20 次",
                fontSize = 10.sp,
                color = Color(0xFF999999),
                modifier = Modifier
                    .background(Color(0xFFF2F3F5), RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
        Spacer(Modifier.height(8.dp))
        if (logs.isEmpty()) {
            Text(
                "还没抽过",
                fontSize = 12.sp,
                color = Color(0xFF999999),
                modifier = Modifier.padding(vertical = 8.dp),
            )
        } else {
            Row(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
                Text("奖项", fontSize = 10.sp, color = Color(0xFF999999), modifier = Modifier.weight(1f))
                Text(
                    "花费（元）",
                    fontSize = 10.sp,
                    color = Color(0xFF999999),
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(70.dp),
                )
                Text(
                    "奖金（元）",
                    fontSize = 10.sp,
                    color = Color(0xFF999999),
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(70.dp),
                )
            }
            logs.forEachIndexed { idx, log ->
                if (idx > 0) HorizontalDivider(color = Color(0x0F000000))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            log.name,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (log.time.isNotBlank()) {
                            Text(log.time, fontSize = 10.sp, color = Color(0xFF999999))
                        }
                    }
                    Text(
                        fmt2(log.price),
                        fontSize = 12.sp,
                        color = Color(0xFF555555),
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(70.dp),
                    )
                    Text(
                        signed2(log.amount),
                        fontSize = 12.sp,
                        fontWeight = if (log.amount > 0) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (log.amount > 0) MaterialTheme.colorScheme.primary else Color(0xFF999999),
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(70.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun WheelTenDialog(result: WheelTenResult, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = {
            Text(if (result.items.size < 10) "奖池已经抽完" else "十次抽奖结果")
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    WheelSummaryCell("花费", fmt2(result.totalPrice), Color(0xFF161823), Modifier.weight(1f))
                    WheelSummaryCell("奖金", fmt2(result.totalAmount), Color(0xFFFE2C55), Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                result.items.forEachIndexed { idx, item ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "第 ${idx + 1} 次",
                            fontSize = 12.sp,
                            color = Color(0xFF999999),
                            modifier = Modifier.width(54.dp),
                        )
                        Text(
                            item.name,
                            fontSize = 13.sp,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "+${fmt2(item.amount)}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (item.amount > 0) Color(0xFFFE2C55) else Color(0xFF999999),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onClose) { Text("知道了") }
        },
    )
}

@Composable
private fun WheelSummaryCell(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, fontSize = 11.sp, color = Color(0xFF999999))
        Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = color)
    }
}

private suspend fun spinTo(
    rotation: Animatable<Float, AnimationVector1D>,
    index: Int,
    count: Int,
) {
    if (count <= 0) return
    val sweep = 360f / count
    val safeIndex = index.coerceIn(0, count - 1)
    val targetBase = -(safeIndex + 0.5f) * sweep
    val targetMod = ((targetBase % 360f) + 360f) % 360f
    val current = rotation.value
    val currentMod = ((current % 360f) + 360f) % 360f
    val delta = ((targetMod - currentMod) % 360f + 360f) % 360f
    val target = current + delta + 360f * 6f
    rotation.animateTo(
        targetValue = target,
        animationSpec = tween(
            durationMillis = SPIN_MILLIS,
            easing = CubicBezierEasing(0.15f, 0.82f, 0.22f, 1f),
        ),
    )
    rotation.snapTo(((rotation.value % 360f) + 360f) % 360f)
}
