package com.byj.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.byj.app.data.CourseExpand
import com.byj.app.data.OrderRow
import com.byj.app.data.Repo
import com.byj.app.data.str
import com.byj.app.data.toCourseExpand
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

private val STATUSES = listOf(
    "全部" to "",
    "待处理" to "待处理",
    "进行中" to "进行中",
    "已完成" to "已完成",
    "补刷中" to "补刷中",
    "异常" to "异常",
    "异常中" to "异常中",
    "已暂停" to "已暂停",
    "已停止" to "已停止",
    "已取消" to "已取消",
    "已退款" to "已退款",
)

@Composable
fun OrdersScreen(snack: (String) -> Unit) {
    var status by remember { mutableStateOf("") }
    var keyword by remember { mutableStateOf("") }
    var searchTick by remember { mutableIntStateOf(0) }
    var rows by remember { mutableStateOf<List<OrderRow>>(emptyList()) }
    var total by remember { mutableStateOf(0) }
    var page by remember { mutableIntStateOf(1) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var acting by remember { mutableStateOf<String?>(null) }
    var detailOid by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()

    suspend fun load(reset: Boolean) {
        if (loading) return
        loading = true
        error = null
        try {
            val target = if (reset) 1 else page + 1
            val p = Repo.orders(target, 20, status.ifBlank { null }, keyword)
            rows = if (reset) p.rows else rows + p.rows
            total = p.total
            page = target
        } catch (e: Exception) {
            error = e.message
        } finally {
            loading = false
        }
    }

    LaunchedEffect(status, searchTick, reload) { load(true) }

    val oid = detailOid
    if (oid != null) {
        BackHandler { detailOid = null }
        OrderDetailScreen(
            oid = oid,
            snack = snack,
            onBack = { detailOid = null },
            onChanged = { reload++ },
        )
        return
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
        Spacer(Modifier.height(12.dp))
        LabeledField(
            label = "搜索",
            value = keyword,
            onChange = { keyword = it },
            placeholder = "订单号 / 账号 / 课程名",
            keyboardActions = KeyboardActions(onSearch = { searchTick++ }),
            trailing = {
                IconButton(onClick = { searchTick++ }) {
                    Icon(Icons.Filled.Search, contentDescription = "搜索")
                }
            },
        )
        Spacer(Modifier.height(8.dp))
        SingleChips(STATUSES, status) { status = it }
        Spacer(Modifier.height(6.dp))
        ErrorBar(error) { scope.launch { load(true) } }
        if (loading && rows.isEmpty()) LoadingRow("加载订单…")

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(rows) { o ->
                OrderCard(
                    o = o,
                    busy = acting == o.oid,
                    onRefresh = {
                        scope.launch {
                            acting = o.oid
                            try {
                                snack(Repo.refresh(listOf(o.oid)))
                                reload++
                            } catch (e: Exception) {
                                snack(e.message ?: "刷新失败")
                            } finally {
                                acting = null
                            }
                        }
                    },
                    onRetry = {
                        scope.launch {
                            acting = o.oid
                            try {
                                snack(Repo.retry(listOf(o.oid)))
                                reload++
                            } catch (e: Exception) {
                                snack(e.message ?: "提交失败")
                            } finally {
                                acting = null
                            }
                        }
                    },
                    onDetail = { detailOid = o.oid },
                )
            }
            item {
                if (rows.size < total) {
                    OutlinedButton(
                        onClick = { scope.launch { load(false) } },
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    ) { Text(if (loading) "加载中…" else "加载更多", fontSize = 13.sp) }
                } else if (rows.isNotEmpty()) {
                    Text(
                        "已经到底了",
                        fontSize = 11.sp,
                        color = Color(0xFFAAAAAA),
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                    )
                } else if (!loading) {
                    Text(
                        "没有符合条件的订单",
                        fontSize = 13.sp,
                        color = Color(0xFF999999),
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                    )
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun OrderCard(
    o: OrderRow,
    busy: Boolean,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onDetail: () -> Unit,
) {
    Panel(modifier = Modifier.clickable { onDetail() }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    o.courseName,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    o.subjectName,
                    fontSize = 12.sp,
                    color = Color(0xFF777777),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            StatusPill(o.status)
        }
        Spacer(Modifier.height(4.dp))
        Row {
            Text(
                o.school + if (o.studentName.isNotBlank()) " · ${o.studentName}" else "",
                fontSize = 11.sp,
                color = Color(0xFF999999),
                modifier = Modifier.weight(1f),
            )
            Text(o.account, fontSize = 11.sp, color = Color(0xFF999999))
        }
        if (o.process.isNotBlank()) {
            Spacer(Modifier.height(5.dp))
            LinearProgressIndicator(
                progress = { o.progress },
                modifier = Modifier.fillMaxWidth().height(5.dp),
                color = if (o.status == "已完成") Color(0xFF22C55E) else MaterialTheme.colorScheme.primary,
                trackColor = Color(0xFFEDEFF3),
            )
            Spacer(Modifier.height(2.dp))
            Text("进度 ${o.process}", fontSize = 11.sp, color = Color(0xFF999999))
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "订单号 ${o.oid}",
                fontSize = 10.sp,
                color = Color(0xFFAAAAAA),
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text("¥${money(o.fee)}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(2.dp))
        Text(o.createTime, fontSize = 10.sp, color = Color(0xFFAAAAAA))
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick = onRefresh, enabled = !busy, shape = RoundedCornerShape(10.dp)) {
                Text("刷新状态", fontSize = 11.sp)
            }
            OutlinedButton(onClick = onRetry, enabled = !busy, shape = RoundedCornerShape(10.dp)) {
                Text("提交补学", fontSize = 11.sp)
            }
            Button(onClick = onDetail, shape = RoundedCornerShape(10.dp)) {
                Text("详情", fontSize = 11.sp)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OrderDetailScreen(
    oid: String,
    snack: (String) -> Unit,
    onBack: () -> Unit,
    onChanged: () -> Unit,
) {
    var detail by remember { mutableStateOf<JsonObject?>(null) }
    var logs by remember { mutableStateOf<List<kotlinx.serialization.json.JsonElement>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var acting by remember { mutableStateOf(false) }
    var pendingAction by remember { mutableStateOf<String?>(null) }
    var showPassword by remember { mutableStateOf(false) }
    var pwdInput by remember { mutableStateOf("") }
    var remarkText by remember { mutableStateOf("") }
    var showTicket by remember { mutableStateOf(false) }
    var ticketType by remember { mutableStateOf("订单问题") }
    var ticketContent by remember { mutableStateOf("") }
    var ticketImages by remember { mutableStateOf<List<String>>(emptyList()) }
    var ticketBusy by remember { mutableStateOf(false) }
    var showMore by remember { mutableStateOf(false) }
    var showExpand by remember { mutableStateOf(false) }
    var expandLoading by remember { mutableStateOf(false) }
    var expandSaving by remember { mutableStateOf(false) }
    var expandDef by remember { mutableStateOf<CourseExpand?>(null) }
    var expandRemarks by remember { mutableStateOf<Set<String>>(emptySet()) }
    var expandCity by remember { mutableStateOf("") }
    var expandConfig by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()

    LaunchedEffect(oid, reload) {
        loading = true
        error = null
        runCatching { Repo.order(oid) }
            .onSuccess {
                detail = it
                remarkText = it.str("remarks") ?: ""
            }
            .onFailure { error = it.message }
        runCatching { Repo.orderLogs(oid) }.onSuccess { logs = it }.onFailure { logs = emptyList() }
        loading = false
    }

    fun runAction(label: String, block: suspend () -> String) {
        if (acting) return
        scope.launch {
            acting = true
            try {
                snack(block().ifBlank { "${label}成功" })
                reload++
                onChanged()
            } catch (e: Exception) {
                snack(e.message ?: "${label}失败")
            } finally {
                acting = false
            }
        }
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
                .verticalScroll(scrollState)
                .padding(horizontal = 14.dp),
        ) {
            ErrorBar(error) { reload++ }
            if (loading && detail == null) {
                LoadingRow("加载订单详情…")
            }
            val d = detail
            if (d != null) {
                val row = d.toOrderSummary()
                Panel {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(row.courseName, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Text(row.subjectName, fontSize = 12.sp, color = Color(0xFF666666))
                        }
                        StatusPill(row.status)
                    }
                    Spacer(Modifier.height(8.dp))
                    if (row.process.isNotBlank()) {
                        LinearProgressIndicator(
                            progress = { row.progress },
                            modifier = Modifier.fillMaxWidth().height(6.dp),
                            color = if (row.status == "已完成") Color(0xFF22C55E) else MaterialTheme.colorScheme.primary,
                            trackColor = Color(0xFFEDEFF3),
                        )
                        Spacer(Modifier.height(3.dp))
                        Text("进度 ${row.process}", fontSize = 11.sp, color = Color(0xFF888888))
                        Spacer(Modifier.height(6.dp))
                    }
                    InfoLine("费用", "¥${money(row.fee)}")
                    InfoLine("学校", row.school)
                    InfoLine("学生", row.studentName.ifBlank { "—" })
                    InfoLine("账号", row.account)
                    InfoLine("密码", row.password.ifBlank { "—" })
                    InfoLine("下单时间", row.createTime)
                    if (row.updateTime.isNotBlank()) InfoLine("更新时间", row.updateTime)
                    if (row.remarks.isNotBlank()) InfoLine("备注", row.remarks)
                    InfoLine("cid", row.cid.toString())
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ActionButton("工单", acting) {
                        ticketType = "订单问题"
                        ticketContent = ""
                        ticketImages = emptyList()
                        showTicket = true
                    }
                    ActionButton("同步", acting) { runAction("同步") { Repo.orderDock(oid) } }
                    ActionButton("补刷", acting) { runAction("补刷") { Repo.orderFastFlush(oid) } }
                    ActionButton(if (showMore) "收起" else "更多", acting) { showMore = !showMore }
                }

                if (showMore) {
                    Spacer(Modifier.height(8.dp))
                    Panel {
                        MoreMenuRow("修改密码") {
                            showMore = false
                            pwdInput = ""
                            showPassword = true
                        }
                        MoreMenuRow("暂停订单") {
                            showMore = false
                            runAction("暂停订单") { Repo.orderStop(oid) }
                        }
                        MoreMenuRow("修改参数") {
                            showMore = false
                            showExpand = true
                            expandLoading = true
                            expandDef = null
                            scope.launch {
                                runCatching { Repo.orderExpandRaw(oid) }
                                    .onSuccess { data ->
                                        val def = data["def"]?.toCourseExpand()
                                            ?: CourseExpand(emptyList(), emptyList(), emptyList())
                                        expandDef = def
                                        val remEl = data["remarks"] as? JsonArray
                                        expandRemarks = remEl
                                            ?.mapNotNull { (it as? JsonPrimitive)?.content }
                                            ?.filter { it.isNotBlank() }
                                            ?.toSet()
                                            ?: emptySet()
                                        expandCity = data.str("city") ?: ""
                                        val cfg = data["config"] as? JsonObject
                                        expandConfig = cfg?.mapValues { pretty(it.value) } ?: emptyMap()
                                    }
                                    .onFailure { snack(it.message ?: "加载参数失败") }
                                expandLoading = false
                            }
                        }
                        MoreMenuRow("查看日志") {
                            showMore = false
                            scope.launch { scrollState.animateScrollTo(scrollState.maxValue) }
                        }
                        MoreMenuRow("刷新状态") {
                            showMore = false
                            runAction("刷新状态") { Repo.refresh(listOf(oid)) }
                        }
                        MoreMenuRow("提交补学") {
                            showMore = false
                            runAction("提交补学") { Repo.retry(listOf(oid)) }
                        }
                        MoreMenuRow("查看详情") {
                            showMore = false
                            scope.launch { scrollState.animateScrollTo(0) }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                Panel {
                    Text("处理日志", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(6.dp))
                    if (logs.isEmpty()) {
                        Text("暂无日志", fontSize = 12.sp, color = Color(0xFF999999))
                    } else {
                        logs.forEach { l ->
                            val o = l as? JsonObject
                            if (o == null) {
                                Text(pretty(l), fontSize = 11.sp, color = Color(0xFF666666))
                            } else {
                                val t = o.str("time") ?: o.str("createTime") ?: ""
                                val c = o.str("content") ?: o.str("message") ?: o.str("msg") ?: pretty(l)
                                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                                    Text(
                                        t,
                                        fontSize = 10.sp,
                                        color = Color(0xFF999999),
                                        modifier = Modifier.width(120.dp),
                                    )
                                    Text(c, fontSize = 11.sp, color = Color(0xFF555555), modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showPassword) {
        AlertDialog(
            onDismissRequest = { showPassword = false },
            title = { Text("补充密码") },
            text = {
                OutlinedTextField(
                    value = pwdInput,
                    onValueChange = { pwdInput = it },
                    singleLine = true,
                    placeholder = { Text("输入新的账号密码") },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (pwdInput.isBlank()) {
                        snack("请输入密码")
                    } else {
                        showPassword = false
                        runAction("补密码") { Repo.orderPassword(oid, pwdInput.trim()) }
                        pwdInput = ""
                    }
                }) { Text("提交") }
            },
            dismissButton = { TextButton(onClick = { showPassword = false }) { Text("取消") } },
        )
    }

    if (showExpand) {
        val def = expandDef
        AlertDialog(
            onDismissRequest = { if (!expandSaving) showExpand = false },
            title = { Text("修改参数", fontSize = 17.sp, fontWeight = FontWeight.SemiBold) },
            text = {
                Column(Modifier.height(380.dp).verticalScroll(rememberScrollState())) {
                    if (expandLoading) {
                        LoadingRow("加载参数…")
                    } else if (def == null) {
                        Text("暂无可修改参数", fontSize = 13.sp, color = Color(0xFF999999))
                    } else {
                        if (def.remarks.isNotEmpty()) {
                            Text("备注", fontSize = 12.sp, color = Color(0xFF888888))
                            MultiChips(
                                def.remarks.map { it to it },
                                expandRemarks.joinToString("&"),
                            ) { v ->
                                expandRemarks = v.split("&").filter { it.isNotBlank() }.toSet()
                            }
                        }
                        if (def.cities.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Text("省份/地区", fontSize = 12.sp, color = Color(0xFF888888))
                            SingleChips(def.cities.map { it to it }, expandCity) { expandCity = it }
                        }
                        if (def.config.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Text("自定义配置", fontSize = 12.sp, color = Color(0xFF888888))
                            ParamEditor(def.config, expandConfig) { name, v ->
                                expandConfig = expandConfig + (name to v)
                            }
                        }
                        if (def.remarks.isEmpty() && def.cities.isEmpty() && def.config.isEmpty()) {
                            Text("该订单没有可修改的高级参数", fontSize = 12.sp, color = Color(0xFF999999))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !expandLoading && !expandSaving && def != null,
                    onClick = {
                        scope.launch {
                            expandSaving = true
                            runCatching {
                                Repo.orderExpandUpdate(
                                    oid = oid,
                                    remarks = expandRemarks.toList(),
                                    city = expandCity,
                                    config = expandConfig.filterValues { it.isNotBlank() },
                                )
                            }.onSuccess {
                                snack(it.ifBlank { "修改成功" })
                                showExpand = false
                                reload++
                                onChanged()
                            }.onFailure {
                                snack(it.message ?: "修改失败")
                            }
                            expandSaving = false
                        }
                    },
                ) { Text(if (expandSaving) "保存中…" else "保存修改") }
            },
            dismissButton = {
                TextButton(onClick = { showExpand = false }) { Text("取消") }
            },
        )
    }

    if (showTicket) {
        AlertDialog(
            onDismissRequest = { if (!ticketBusy) showTicket = false },
            title = { Text("工单反馈") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text("关联订单：$oid", fontSize = 11.sp, color = Color(0xFF888888))
                    Spacer(Modifier.height(8.dp))
                    Text("工单类型", fontSize = 12.sp, color = Color(0xFF888888))
                    Spacer(Modifier.height(4.dp))
                    SingleChips(
                        listOf("订单问题", "课程问题", "退款问题", "账号问题", "其他").map { it to it },
                        ticketType,
                    ) { ticketType = it }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = ticketContent,
                        onValueChange = { ticketContent = it },
                        singleLine = false,
                        minLines = 4,
                        label = { Text("问题描述", fontSize = 12.sp) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("图片", fontSize = 12.sp, color = Color(0xFF888888))
                    Spacer(Modifier.height(4.dp))
                    TicketImageUploader(
                        images = ticketImages,
                        onImagesChange = { ticketImages = it },
                        snack = snack,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !ticketBusy,
                    onClick = {
                        if (ticketContent.isBlank()) {
                            snack("请填写问题描述")
                        } else {
                            scope.launch {
                                ticketBusy = true
                                runCatching {
                                    Repo.workCreate(ticketType, oid, ticketContent.trim(), ticketImages)
                                }.onSuccess {
                                    snack(it.ifBlank { "工单已提交" })
                                    showTicket = false
                                    ticketImages = emptyList()
                                    onChanged()
                                }.onFailure {
                                    snack(it.message ?: "提交失败")
                                }
                                ticketBusy = false
                            }
                        }
                    },
                ) { Text(if (ticketBusy) "提交中…" else "提交工单") }
            },
            dismissButton = { TextButton(onClick = { showTicket = false }) { Text("取消") } },
        )
    }

    pendingAction?.let { act ->
        AlertDialog(
            onDismissRequest = { pendingAction = null },
            title = { Text("确认$act") },
            text = { Text("确定要对订单 $oid 执行「$act」操作吗？", fontSize = 13.sp) },
            confirmButton = {
                TextButton(onClick = {
                    pendingAction = null
                    when (act) {
                        "停止" -> runAction("停止") { Repo.orderStop(oid) }
                        "取消" -> runAction("取消") { Repo.cancelOrders(listOf(oid)) }
                        "退款" -> runAction("退款") { Repo.refundOrders(listOf(oid)) }
                        "删除" -> runAction("删除") { Repo.deleteOrders(listOf(oid)) }
                    }
                }) { Text("确定", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { pendingAction = null }) { Text("取消") } },
        )
    }
}

@Composable
private fun MoreMenuRow(text: String, onClick: () -> Unit) {
    Text(
        text,
        fontSize = 14.sp,
        color = Color(0xFF333333),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 4.dp, vertical = 11.dp),
    )
}

@Composable
private fun ActionButton(text: String, busy: Boolean, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        enabled = !busy,
        shape = RoundedCornerShape(50),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 4.dp),
    ) {
        Text(text, fontSize = 12.sp)
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(label, fontSize = 12.sp, color = Color(0xFF888888), modifier = Modifier.width(76.dp))
        Text(value, fontSize = 12.sp, modifier = Modifier.weight(1f))
    }
}

private fun JsonObject.toOrderSummary(): OrderRow = OrderRow(
    oid = this["oid"]?.let { pretty(it) } ?: "",
    courseName = this["courseName"]?.let { pretty(it) } ?: "课程订单",
    subjectName = this["subjectName"]?.let { pretty(it) } ?: "未填写科目",
    school = this["school"]?.let { pretty(it) } ?: "自动识别",
    account = this["account"]?.let { pretty(it) } ?: "",
    status = this["status"]?.let { pretty(it) } ?: "",
    process = this["process"]?.let { pretty(it) } ?: "",
    createTime = this["createTime"]?.let { pretty(it) } ?: "",
    fee = this["fee"]?.let { pretty(it).toDoubleOrNull() } ?: 0.0,
    password = this["password"]?.let { pretty(it) } ?: "",
    studentName = this["studentName"]?.let { pretty(it) } ?: "",
    updateTime = this["updateTime"]?.let { pretty(it) } ?: "",
    remarks = this["remarks"]?.let { pretty(it) } ?: "",
    cid = this["cid"]?.let { pretty(it).toLongOrNull() } ?: 0L,
)

private fun pretty(el: kotlinx.serialization.json.JsonElement?): String = when (el) {
    null, JsonNull -> ""
    is JsonPrimitive -> el.content
    else -> el.toString()
}
