package com.byj.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.byj.app.data.ChatMessage
import com.byj.app.data.ChatState
import com.byj.app.data.Repo
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ChatHallScreen(snack: (String) -> Unit, onBack: () -> Unit) {
    var state by remember { mutableStateOf<ChatState?>(null) }
    var messages by remember { mutableStateOf<List<ChatMessage>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var input by remember { mutableStateOf("") }
    var images by remember { mutableStateOf<List<String>>(emptyList()) }
    var replyTo by remember { mutableStateOf<ChatMessage?>(null) }
    var sending by remember { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    BackHandler { onBack() }

    LaunchedEffect(reload) {
        loading = true
        error = null
        runCatching { Repo.chatState() }
            .onSuccess { state = it }
            .onFailure { error = it.message }
        runCatching { Repo.chatMessages() }
            .onSuccess { messages = it }
            .onFailure { error = error ?: it.message }
        loading = false
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(3000)
            val lastId = messages.lastOrNull()?.id
            runCatching { Repo.chatMessages(lastId) }.onSuccess { incoming ->
                if (incoming.isNotEmpty()) {
                    val ids = messages.map { it.id }.toSet()
                    val fresh = incoming.filter { it.id !in ids }
                    if (fresh.isNotEmpty()) messages = messages + fresh
                }
            }
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            runCatching { listState.animateScrollToItem(messages.size - 1) }
        }
    }

    fun send() {
        val text = input.trim()
        if ((text.isBlank() && images.isEmpty()) || sending) return
        if (state?.muted == true) {
            snack(state?.muteReason?.ifBlank { "你已被禁言" } ?: "你已被禁言")
            return
        }
        scope.launch {
            sending = true
            runCatching { Repo.chatSend(text, replyTo?.id, images) }
                .onSuccess {
                    input = ""
                    images = emptyList()
                    replyTo = null
                    runCatching { Repo.chatMessages() }.onSuccess { messages = it }
                }
                .onFailure { snack(it.message ?: "发送失败") }
            sending = false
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

        ErrorBar(error) { reload++ }
        val st = state
        if (st != null && (!st.enabled || !st.allowed)) {
            Panel(modifier = Modifier.padding(horizontal = 14.dp)) {
                Text(
                    if (!st.enabled) "聊天大厅暂未开启" else
                        "暂不可进入聊天大厅" + (if (st.lacks.isNotEmpty()) "：${st.lacks.joinToString("、")}" else ""),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.error,
                )
                if (!st.enabled && st.minMoney > 0) {
                    Spacer(Modifier.height(4.dp))
                    Text("进入条件：余额不低于 ¥${money(st.minMoney)}", fontSize = 11.sp, color = Color(0xFF888888))
                }
            }
        } else if (st?.muted == true) {
            Panel(modifier = Modifier.padding(horizontal = 14.dp), color = Color(0xFFFFEDF2)) {
                Text(
                    "你已被禁言" + st.muteReason.takeIf { it.isNotBlank() }?.let { "：$it" } .orEmpty(),
                    fontSize = 12.sp,
                    color = Color(0xFFB3261E),
                )
            }
        }

        if (loading && messages.isEmpty()) {
            LoadingRow("加载聊天记录…")
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (messages.isEmpty() && !loading) {
                item {
                    Text(
                        "还没有消息，来说两句吧",
                        fontSize = 13.sp,
                        color = Color(0xFF999999),
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                    )
                }
            }
            items(messages, key = { it.id }) { m ->
                ChatBubble(
                    m = m,
                    onReply = { replyTo = m },
                    onRecall = {
                        scope.launch {
                            runCatching { Repo.chatRecall(m.id) }
                                .onSuccess {
                                    snack(it)
                                    reload++
                                }
                                .onFailure { snack(it.message ?: "撤回失败") }
                        }
                    },
                )
            }
        }

        val canSend = st == null || (st.enabled && st.allowed && !st.muted)
        if (canSend) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(Color.White)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                replyTo?.let { r ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFFF2F3F5))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "回复 ${r.name}：${r.content.take(30)}",
                            fontSize = 11.sp,
                            color = Color(0xFF666666),
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            "取消",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable { replyTo = null }.padding(4.dp),
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                }
                TicketImageUploader(
                    images = images,
                    onImagesChange = { images = it },
                    snack = snack,
                    max = 4,
                    path = "/file/upload/chat-image",
                    buttonText = "图片",
                )
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        placeholder = { Text("说点什么…", fontSize = 13.sp) },
                        maxLines = 3,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { send() },
                        enabled = !sending && (input.isNotBlank() || images.isNotEmpty()),
                        shape = RoundedCornerShape(50),
                    ) {
                        Text(if (sending) "发送中" else "发送", fontSize = 13.sp)
                    }
                }
            }
        } else if (st?.muted == true) {
            Text(
                "禁言中，无法发言",
                fontSize = 12.sp,
                color = Color(0xFFB3261E),
                modifier = Modifier.fillMaxWidth().padding(12.dp),
            )
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun ChatBubble(
    m: ChatMessage,
    onReply: () -> Unit,
    onRecall: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (m.mine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top,
    ) {
        if (!m.mine) {
            UserAvatar(url = m.avatar, name = m.name, size = 34.dp)
            Spacer(Modifier.width(8.dp))
        }
        Column(
            horizontalAlignment = if (m.mine) Alignment.End else Alignment.Start,
            modifier = Modifier.widthIn(max = 280.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (m.admin) {
                    Text(
                        "管理员",
                        fontSize = 9.sp,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .background(Color(0xFFFE2C55), RoundedCornerShape(4.dp))
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    m.name + if (m.account.isNotBlank() && m.account != m.name) " · ${m.account}" else "",
                    fontSize = 10.sp,
                    color = Color(0xFF888888),
                )
                if (!m.recalled) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "回复",
                        fontSize = 10.sp,
                        color = Color(0xFF999999),
                        modifier = Modifier.clickable { onReply() }.padding(horizontal = 2.dp),
                    )
                }
                if (m.mine && !m.recalled) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "撤回",
                        fontSize = 10.sp,
                        color = Color(0xFF999999),
                        modifier = Modifier.clickable { onRecall() }.padding(horizontal = 2.dp),
                    )
                }
            }
            Spacer(Modifier.height(3.dp))
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (m.mine) Color(0xFF161823) else Color.White)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                m.reply?.let { r ->
                    if (!r.missing && !r.recalled) {
                        Text(
                            "${r.name}：${r.content.take(60)}",
                            fontSize = 10.sp,
                            color = if (m.mine) Color(0xFFB9BEC9) else Color(0xFF888888),
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (m.mine) Color(0xFF2B2F3A) else Color(0xFFF2F3F5),
                                    RoundedCornerShape(6.dp),
                                )
                                .padding(5.dp),
                        )
                        Spacer(Modifier.height(4.dp))
                    }
                }
                if (!m.recalled && m.type == "image") {
                    RemoteImage(
                        url = m.content,
                        modifier = Modifier
                            .width(180.dp)
                            .height(140.dp)
                            .clip(RoundedCornerShape(10.dp)),
                    )
                } else {
                    Text(
                        if (m.recalled) "该消息已撤回" else m.content,
                        fontSize = 13.sp,
                        color = when {
                            m.recalled -> if (m.mine) Color(0xFF8C92A0) else Color(0xFF999999)
                            m.mine -> Color.White
                            else -> Color(0xFF222222)
                        },
                        lineHeight = 19.sp,
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(m.createTime, fontSize = 9.sp, color = Color(0xFFAAAAAA))
        }
        if (m.mine) {
            Spacer(Modifier.width(8.dp))
            UserAvatar(url = m.avatar, name = m.name, size = 34.dp)
        }
    }
}
