package com.byj.app.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.byj.app.data.CardRecord
import com.byj.app.data.RechargeConfig
import com.byj.app.data.RechargeRecord
import com.byj.app.data.Repo
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

private val PayPresets = listOf(10, 50, 100, 200, 300, 500, 1000)

@Composable
fun PayScreen(snack: (String) -> Unit, onBack: () -> Unit) {
    var config by remember { mutableStateOf<RechargeConfig?>(null) }
    var records by remember { mutableStateOf<List<RechargeRecord>>(emptyList()) }
    var cardRecords by remember { mutableStateOf<List<CardRecord>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }

    var method by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var paying by remember { mutableStateOf(false) }
    var payResult by remember { mutableStateOf<JsonObject?>(null) }
    var cardText by remember { mutableStateOf("") }
    var cardBusy by remember { mutableStateOf(false) }
    var tab by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    BackHandler { onBack() }

    LaunchedEffect(reload) {
        loading = true
        error = null
        runCatching { Repo.rechargeConfig() }
            .onSuccess { cfg ->
                config = cfg
                if (method.isBlank()) method = cfg.methods.firstOrNull()?.value ?: "alipay"
            }
            .onFailure { error = it.message }
        runCatching { Repo.rechargeRecords() }.onSuccess { records = it }
        runCatching { Repo.cardRecords() }.onSuccess { cardRecords = it }
        loading = false
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { reload++ }) { Text("刷新", fontSize = 12.sp) }
        }

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp),
        ) {
            ErrorBar(error) { reload++ }
            if (loading && config == null) LoadingRow("加载充值配置…")

            config?.let { cfg ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFFFE2C55), Color(0xFF8A2BE2), Color(0xFF2F6BFF))
                            )
                        )
                        .padding(16.dp),
                ) {
                    Text("当前余额（元）", fontSize = 12.sp, color = Color(0xFFB9BEC9))
                    Spacer(Modifier.height(4.dp))
                    Text(
                        money(cfg.balance),
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "累计充值 ¥${money(cfg.totalRecharge)}",
                        fontSize = 11.sp,
                        color = Color(0xFFB9BEC9),
                    )
                }

                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("在线充值", "卡密充值", "充值记录").forEachIndexed { i, t ->
                        val on = tab == i
                        Text(
                            t,
                            fontSize = 13.sp,
                            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (on) Color.White else Color(0xFF55585F),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(50))
                                .background(if (on) Color(0xFF161823) else Color(0xFFEDEFF3))
                                .clickable { tab = i }
                                .padding(vertical = 8.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))

                when (tab) {
                    0 -> {
                        Panel {
                            Text("支付方式", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                cfg.methods.forEach { m ->
                                    val on = method == m.value
                                    Text(
                                        m.label,
                                        fontSize = 13.sp,
                                        color = if (on) Color.White else Color(0xFF55585F),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (on) Color(0xFF2F6BFF) else Color(0xFFEDEFF3))
                                            .clickable { method = m.value }
                                            .padding(horizontal = 16.dp, vertical = 8.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            Text("充值金额", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                PayPresets.forEach { p ->
                                    val on = amountText == p.toString()
                                    Text(
                                        "¥$p",
                                        fontSize = 13.sp,
                                        color = if (on) Color.White else Color(0xFF55585F),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (on) Color(0xFFFE2C55) else Color(0xFFEDEFF3))
                                            .clickable { amountText = p.toString() }
                                            .padding(horizontal = 14.dp, vertical = 8.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = amountText,
                                onValueChange = { amountText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                                singleLine = true,
                                placeholder = { Text("自定义金额（最低 ¥${money(cfg.minAmount)}）") },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            val amt = amountText.toDoubleOrNull()
                            val gift = cfg.giftRules.firstOrNull { it.amount <= (amt ?: 0.0) }
                            if (gift != null) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "满 ${money(gift.amount)} 赠送 ${"%.0f".format(gift.ratio * 100)}%",
                                    fontSize = 11.sp,
                                    color = Color(0xFFFE2C55),
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = {
                                    val m = amt
                                    if (m == null || m < cfg.minAmount) {
                                        snack("最低充值 ¥${money(cfg.minAmount)}")
                                    } else if (!cfg.onlineAllowed) {
                                        snack("在线充值暂未开放")
                                    } else if (paying) {
                                        Unit
                                    } else {
                                        scope.launch {
                                            paying = true
                                            runCatching { Repo.rechargePay(m, method) }
                                                .onSuccess { payResult = it }
                                                .onFailure { snack(it.message ?: "创建订单失败") }
                                            paying = false
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(46.dp),
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFFFE2C55),
                                    contentColor = Color.White,
                                ),
                                enabled = !paying,
                            ) {
                                if (paying) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        color = Color.White,
                                        strokeWidth = 2.dp,
                                    )
                                    Spacer(Modifier.width(8.dp))
                                }
                                Text(if (paying) "创建支付中…" else "立即充值", fontSize = 14.sp)
                            }
                            if (!cfg.notice.isNullOrBlank()) {
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    "充值须知" + (cfg.noticeFrom?.let { "（$it）" } ?: ""),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(cfg.notice ?: "", fontSize = 11.sp, color = Color(0xFF777777), lineHeight = 17.sp)
                            }
                        }
                    }

                    1 -> {
                        Panel {
                            Text("卡密充值", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(
                                value = cardText,
                                onValueChange = { cardText = it },
                                singleLine = false,
                                minLines = 3,
                                placeholder = { Text("一行一个卡密") },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        if (cardText.isBlank()) {
                                            snack("请输入卡密")
                                        } else if (!cardBusy) {
                                            scope.launch {
                                                cardBusy = true
                                                runCatching { Repo.cardUse(cardText.trim()) }
                                                    .onSuccess {
                                                        snack(it.ifBlank { "充值成功" })
                                                        cardText = ""
                                                        reload++
                                                    }
                                                    .onFailure { snack(it.message ?: "充值失败") }
                                                cardBusy = false
                                            }
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(50),
                                    enabled = !cardBusy,
                                ) { Text(if (cardBusy) "提交中…" else "使用卡密", fontSize = 13.sp) }
                                OutlinedButton(
                                    onClick = {
                                        if (cardText.isBlank()) {
                                            snack("请输入卡密")
                                        } else {
                                            scope.launch {
                                                runCatching { Repo.cardQuery(cardText.trim()) }
                                                    .onSuccess { snack("卡密查询：$it") }
                                                    .onFailure { snack(it.message ?: "查询失败") }
                                            }
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(50),
                                ) { Text("查询卡密", fontSize = 13.sp) }
                            }
                        }
                        if (cardRecords.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            Panel {
                                Text("卡密记录", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                Spacer(Modifier.height(6.dp))
                                cardRecords.forEach { r ->
                                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                                        Column(Modifier.weight(1f)) {
                                            Text(r.content, fontSize = 12.sp)
                                            Text(r.createTime ?: "", fontSize = 10.sp, color = Color(0xFF999999))
                                        }
                                        Text("¥${money(r.money)}", fontSize = 12.sp, color = Color(0xFF23885D))
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        Panel {
                            Text("充值记录", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Spacer(Modifier.height(6.dp))
                            if (records.isEmpty()) {
                                Text("暂无充值记录", fontSize = 12.sp, color = Color(0xFF999999))
                            }
                            records.forEach { r ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            "¥${money(r.money)} · ${r.type}" +
                                                " · " + when (r.status) {
                                                    1 -> "已支付"
                                                    0 -> "待支付"
                                                    2 -> "已关闭"
                                                    else -> "状态${r.status}"
                                                },
                                            fontSize = 12.sp,
                                        )
                                        Text(
                                            (r.paidTime ?: r.createTime ?: "") + "  " + r.outTradeNo,
                                            fontSize = 10.sp,
                                            color = Color(0xFF999999),
                                        )
                                    }
                                    Text(
                                        if (r.status == 1) "成功" else if (r.status == 0) "待支付" else "关闭",
                                        fontSize = 11.sp,
                                        color = if (r.status == 1) Color(0xFF23885D) else Color(0xFF999999),
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    fun paymentLinks(data: JsonObject): Triple<String?, String?, String?> {
        val app = data.strAny("appUrl", "payUrl", "url")
        val qrRaw = data.strAny("qrCode", "qrcode")
        val web = data.strAny("submitUrl")
            ?: qrRaw?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
        val payLink = app ?: web
        return Triple(app, web, payLink)
    }

    LaunchedEffect(payResult) {
        val data = payResult ?: return@LaunchedEffect
        val (app, web, _) = paymentLinks(data)
        if (!app.isNullOrBlank()) {
            if (!openExternal(context, app) && !web.isNullOrBlank()) {
                openExternal(context, web)
            }
        } else if (!web.isNullOrBlank()) {
            openExternal(context, web)
        }
    }

    payResult?.let { data ->
        val (appUrl, webUrl, _) = paymentLinks(data)
        val outTradeNo = data.strAny("outTradeNo", "orderNo", "oid")
        val qrRaw = data.strAny("qrCode", "qrcode")
        val payMoney = data.strAny("payMoney", "money")
        AlertDialog(
            onDismissRequest = { payResult = null },
            title = { Text("收银台") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    if (!outTradeNo.isNullOrBlank()) {
                        Text("订单号：$outTradeNo", fontSize = 11.sp, color = Color(0xFF777777))
                        Spacer(Modifier.height(4.dp))
                    }
                    if (!payMoney.isNullOrBlank()) {
                        Text("应付金额：¥$payMoney", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                    }
                    val qrBitmap = remember(qrRaw) {
                        if (qrRaw?.startsWith("data:image") == true || (qrRaw != null && !qrRaw.startsWith("http") && qrRaw.length > 200))
                            decodeBase64Bitmap(qrRaw) else null
                    }
                    if (qrBitmap != null) {
                        Box(
                            modifier = Modifier.fillMaxWidth().height(220.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                bitmap = qrBitmap.asImageBitmap(),
                                contentDescription = "支付二维码",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Fit,
                                filterQuality = FilterQuality.High,
                            )
                        }
                    } else if (qrRaw?.startsWith("http") == true) {
                        Text("二维码链接：$qrRaw", fontSize = 11.sp, color = Color(0xFF555555))
                        Spacer(Modifier.height(8.dp))
                    }
                    if (!appUrl.isNullOrBlank()) {
                        Button(
                            onClick = {
                                if (!openExternal(context, appUrl)) {
                                    if (!webUrl.isNullOrBlank()) openExternal(context, webUrl)
                                    else snack("未安装支付宝，且没有可用的网页支付链接")
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF1677FF),
                                contentColor = Color.White,
                            ),
                        ) { Text("打开支付宝支付", fontSize = 13.sp) }
                        Spacer(Modifier.height(8.dp))
                    }
                    if (!webUrl.isNullOrBlank()) {
                        OutlinedButton(
                            onClick = {
                                if (!openExternal(context, webUrl)) snack("无法打开浏览器")
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(50),
                        ) { Text("浏览器打开支付页面", fontSize = 13.sp) }
                    }
                    if (appUrl.isNullOrBlank() && webUrl.isNullOrBlank()) {
                        Text("未获取到支付链接，请稍后重试", fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "支付完成后返回本页点击「我已完成支付」刷新余额",
                        fontSize = 11.sp,
                        color = Color(0xFF888888),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    payResult = null
                    reload++
                }) { Text("我已完成支付") }
            },
            dismissButton = { TextButton(onClick = { payResult = null }) { Text("关闭") } },
        )
    }
}

private fun openExternal(ctx: Context, url: String): Boolean {
    return runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(intent)
        true
    }.getOrDefault(false)
}

private fun JsonObject.strAny(vararg keys: String): String? {
    keys.forEach { k ->
        val v = this[k]
        if (v is JsonPrimitive) {
            val s = v.content
            if (s.isNotBlank() && s != "null") return s
        }
    }
    return null
}

private fun decodeBase64Bitmap(raw: String?): android.graphics.Bitmap? {
    if (raw.isNullOrBlank()) return null
    return runCatching {
        val b64 = raw.substringAfter("base64,")
        val bytes = android.util.Base64.decode(b64, android.util.Base64.DEFAULT)
        android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }.getOrNull()
}
