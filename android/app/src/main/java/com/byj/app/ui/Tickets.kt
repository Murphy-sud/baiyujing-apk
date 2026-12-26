package com.byj.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.byj.app.data.Repo
import com.byj.app.data.WorkTicket
import kotlinx.coroutines.launch

private val TicketStatuses = listOf(
    "全部" to "",
    "待回复" to "待回复",
    "处理中" to "处理中",
    "已回复" to "已回复",
    "已关闭" to "已关闭",
    "已驳回" to "已驳回",
)

private val TicketTypes = listOf("订单问题", "课程问题", "退款问题", "账号问题", "其他")

@Composable
fun TicketsScreen(snack: (String) -> Unit, onBack: () -> Unit) {
    var status by remember { mutableStateOf("") }
    var rows by remember { mutableStateOf<List<WorkTicket>>(emptyList()) }
    var total by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var selectedGid by remember { mutableStateOf<String?>(null) }
    var showCreate by remember { mutableStateOf(false) }
    var newType by remember { mutableStateOf(TicketTypes.first()) }
    var newOid by remember { mutableStateOf("") }
    var newContent by remember { mutableStateOf("") }
    var newImages by remember { mutableStateOf<List<String>>(emptyList()) }
    var creating by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    BackHandler { onBack() }

    LaunchedEffect(status, reload) {
        loading = true
        error = null
        runCatching { Repo.works(1, 50, status.ifBlank { null }) }
            .onSuccess {
                rows = it.rows
                total = it.total
            }
            .onFailure { error = it.message }
        loading = false
    }

    val gid = selectedGid
    if (gid != null) {
        BackHandler { selectedGid = null }
        TicketDetail(
            gid = gid,
            snack = snack,
            onBack = { selectedGid = null },
            onChanged = { reload++ },
        )
        return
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
            TextButton(onClick = {
                newType = TicketTypes.first()
                newOid = ""
                newContent = ""
                newImages = emptyList()
                showCreate = true
            }) { Text("+ 新建工单", fontSize = 13.sp) }
        }

        Column(Modifier.padding(horizontal = 14.dp)) {
            SingleChips(TicketStatuses, status) { status = it }
            Spacer(Modifier.height(6.dp))
            ErrorBar(error) { reload++ }
            if (loading && rows.isEmpty()) LoadingRow("加载工单…")
        }

        LazyColumn(
            modifier = Modifier.weight(1f).padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(rows) { t ->
                Panel(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { selectedGid = t.gid },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "${t.type} · #${t.gid}",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            if (!t.courseName.isNullOrBlank()) {
                                Text(
                                    t.courseName ?: "",
                                    fontSize = 11.sp,
                                    color = Color(0xFF888888),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        StatusPill(t.status)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        t.content,
                        fontSize = 12.sp,
                        color = Color(0xFF555555),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (t.answer.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "客服回复：${t.answer}",
                            fontSize = 12.sp,
                            color = Color(0xFF2F6BFF),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            t.createTime ?: "",
                            fontSize = 10.sp,
                            color = Color(0xFF999999),
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            "查看详情 ›",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).padding(4.dp),
                        )
                    }
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(0.dp)
                        .clip(RoundedCornerShape(0.dp))
                )
            }
            item {
                if (rows.isEmpty() && !loading) {
                    Panel { Text("暂无工单，遇到问题可点击右上角新建工单", fontSize = 13.sp, color = Color(0xFF999999)) }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showCreate) {
        AlertDialog(
            onDismissRequest = { if (!creating) showCreate = false },
            title = { Text("新建工单") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text("工单类型", fontSize = 12.sp, color = Color(0xFF888888))
                    Spacer(Modifier.height(4.dp))
                    SingleChips(TicketTypes.map { it to it }, newType) { newType = it }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = newOid,
                        onValueChange = { newOid = it },
                        singleLine = true,
                        label = { Text("关联订单号（选填）", fontSize = 12.sp) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = newContent,
                        onValueChange = { newContent = it },
                        singleLine = false,
                        minLines = 4,
                        label = { Text("问题描述", fontSize = 12.sp) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("图片", fontSize = 12.sp, color = Color(0xFF888888))
                    Spacer(Modifier.height(4.dp))
                    TicketImageUploader(
                        images = newImages,
                        onImagesChange = { newImages = it },
                        snack = snack,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !creating,
                    onClick = {
                        if (newContent.isBlank()) {
                            snack("请填写问题描述")
                        } else {
                            scope.launch {
                                creating = true
                                runCatching {
                                    Repo.workCreate(newType, newOid, newContent.trim(), newImages)
                                }
                                    .onSuccess {
                                        snack(it)
                                        showCreate = false
                                        newImages = emptyList()
                                        reload++
                                    }
                                    .onFailure { snack(it.message ?: "提交失败") }
                                creating = false
                            }
                        }
                    },
                ) { Text(if (creating) "提交中…" else "提交") }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("取消") } },
        )
    }
}

@Composable
private fun TicketDetail(
    gid: String,
    snack: (String) -> Unit,
    onBack: () -> Unit,
    onChanged: () -> Unit,
) {
    var ticket by remember { mutableStateOf<WorkTicket?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var reply by remember { mutableStateOf("") }
    var replyImages by remember { mutableStateOf<List<String>>(emptyList()) }
    var sending by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(gid, reload) {
        loading = true
        error = null
        runCatching { Repo.work(gid) }
            .onSuccess { ticket = it }
            .onFailure { error = it.message }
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
            if (loading && ticket == null) LoadingRow("加载工单…")
            ticket?.let { t ->
                Panel {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${t.type} · #${t.gid}",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f),
                        )
                        StatusPill(t.status)
                    }
                    if (!t.courseName.isNullOrBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(t.courseName ?: "", fontSize = 12.sp, color = Color(0xFF555555))
                    }
                    if (!t.subjectName.isNullOrBlank()) {
                        Text(t.subjectName ?: "", fontSize = 11.sp, color = Color(0xFF888888))
                    }
                    if (!t.oid.isNullOrBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text("订单号：${t.oid}", fontSize = 11.sp, color = Color(0xFF888888))
                    }
                    t.orderAccount?.takeIf { it.isNotBlank() }?.let {
                        Text("下单账号：$it", fontSize = 11.sp, color = Color(0xFF888888))
                    }
                    Spacer(Modifier.height(2.dp))
                    Text("创建时间：${t.createTime ?: "—"}", fontSize = 11.sp, color = Color(0xFF888888))
                    Spacer(Modifier.height(8.dp))
                    Text(t.content, fontSize = 13.sp, lineHeight = 19.sp)
                }

                Spacer(Modifier.height(10.dp))
                val msgs = if (t.messages.isNotEmpty()) t.messages else buildList {
                    add(com.byj.app.data.WorkMessage(false, t.content, t.createTime))
                    if (t.answer.isNotBlank()) add(com.byj.app.data.WorkMessage(true, t.answer, null))
                }
                msgs.forEach { m ->
                    val admin = m.fromAdmin
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = if (admin) Arrangement.Start else Arrangement.End,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth(0.82f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (admin) Color.White else Color(0xFF161823))
                                .padding(10.dp),
                        ) {
                            Text(
                                if (admin) "客服" else "我",
                                fontSize = 10.sp,
                                color = if (admin) Color(0xFF888888) else Color(0xFFB9BEC9),
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                m.content,
                                fontSize = 13.sp,
                                color = if (admin) Color(0xFF222222) else Color.White,
                                lineHeight = 19.sp,
                            )
                            if (m.images.isNotEmpty()) {
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    m.images.take(4).forEach { img ->
                                        RemoteImage(
                                            url = img,
                                            modifier = Modifier
                                                .size(64.dp)
                                                .clip(RoundedCornerShape(8.dp)),
                                        )
                                    }
                                }
                            }
                            if (!m.time.isNullOrBlank()) {
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    m.time ?: "",
                                    fontSize = 10.sp,
                                    color = if (admin) Color(0xFFAAAAAA) else Color(0xFF8C92A0),
                                )
                            }
                        }
                    }
                }

                if (t.status != "已关闭" && t.status != "不做处理") {
                    Spacer(Modifier.height(12.dp))
                    Panel {
                        Text("追加回复", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(
                            value = reply,
                            onValueChange = { reply = it },
                            singleLine = false,
                            minLines = 3,
                            placeholder = { Text("描述补充信息或回复客服…") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(6.dp))
                        TicketImageUploader(
                            images = replyImages,
                            onImagesChange = { replyImages = it },
                            snack = snack,
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    if (reply.isBlank() && replyImages.isEmpty()) {
                                        snack("请输入回复内容或上传图片")
                                    } else if (!sending) {
                                        scope.launch {
                                            sending = true
                                            runCatching {
                                                Repo.workAnswer(gid, reply.trim(), replyImages)
                                            }
                                                .onSuccess {
                                                    snack(it)
                                                    reply = ""
                                                    replyImages = emptyList()
                                                    reload++
                                                    onChanged()
                                                }
                                                .onFailure { snack(it.message ?: "发送失败") }
                                            sending = false
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                enabled = !sending,
                            ) { Text(if (sending) "发送中…" else "发送回复", fontSize = 13.sp) }
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        runCatching { Repo.workClose(gid) }
                                            .onSuccess {
                                                snack(it)
                                                reload++
                                                onChanged()
                                            }
                                            .onFailure { snack(it.message ?: "关闭失败") }
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            ) { Text("关闭工单", fontSize = 13.sp) }
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
