package com.byj.app.ui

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.byj.app.data.HomeStats
import com.byj.app.data.HomeTodo
import com.byj.app.data.Notice
import com.byj.app.data.RankItem
import com.byj.app.data.Repo
import com.byj.app.data.SiteConfig
import com.byj.app.data.User
import com.byj.app.data.WorkPage

@Composable
fun HomeScreen(
    site: SiteConfig?,
    snack: (String) -> Unit,
    onGoCourse: (Int) -> Unit,
    onGoOrders: () -> Unit,
    onGoPay: () -> Unit,
    onGoTickets: () -> Unit,
    onGoChat: () -> Unit,
    onGoWheel: () -> Unit,
    onGoMine: () -> Unit,
) {
    var stats by remember { mutableStateOf<HomeStats?>(null) }
    var todo by remember { mutableStateOf(HomeTodo()) }
    var rank by remember { mutableStateOf<List<RankItem>>(emptyList()) }
    var notices by remember { mutableStateOf<List<Notice>>(emptyList()) }
    var works by remember { mutableStateOf<WorkPage?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var reading by remember { mutableStateOf<Notice?>(null) }

    LaunchedEffect(reload) {
        loading = true
        error = null
        runCatching { Repo.homeStats() }.onSuccess { stats = it }.onFailure { error = error ?: it.message }
        runCatching { Repo.todo() }.onSuccess { todo = it }
        runCatching { Repo.rank() }.onSuccess { rank = it }
        runCatching { Repo.notices(1, 5) }.onSuccess { notices = it }
        runCatching { Repo.works(1, 3) }.onSuccess { works = it }
        loading = false
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Spacer(Modifier.height(10.dp))
        }

        item {
            Panel {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatCell(
                        "本月订单",
                        stats?.thisMonth?.toString() ?: "—",
                        "今日 ${stats?.today ?: 0} 单",
                        Modifier.weight(1f),
                    )
                    StatCell(
                        "进行中",
                        (todo.inProgress.takeIf { it > 0 } ?: stats?.inProgress ?: 0).toString(),
                        "待处理 ${todo.pendingSubmit}",
                        Modifier.weight(1f),
                    )
                    StatCell(
                        "待办工单",
                        todo.pendingTickets.toString(),
                        "失败 ${todo.submitFailed}",
                        Modifier.weight(1f),
                    )
                }
            }
        }

        item {
            Panel {
                Text("服务中心", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        QuickAction("聊天大厅", "全站用户交流", Color(0xFFEAF2FF), Color(0xFF2F6BFF), Modifier.weight(1f)) { onGoChat() }
                        QuickAction("卡密充值", "输入卡密到账", Color(0xFFFFF2E6), Color(0xFFC46A12), Modifier.weight(1f)) { onGoPay() }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        QuickAction("抽奖转盘", "单抽 / 十连抽", Color(0xFFFFEBF0), Color(0xFFD81E4A), Modifier.weight(1f)) { onGoWheel() }
                        QuickAction("我的工单", "售后与客服", Color(0xFFEAF7F8), Color(0xFF1B8791), Modifier.weight(1f)) { onGoTickets() }
                    }
                }
            }
        }

        if (todo.total > 0) {
            item {
                Panel(color = Color(0xFFFFF7E8)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("待办提醒", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF9A6410))
                            Text(
                                "待提交 ${todo.pendingSubmit} · 提交失败 ${todo.submitFailed} · " +
                                    "进行中 ${todo.inProgress} · 待处理工单 ${todo.pendingTickets}",
                                fontSize = 11.sp,
                                color = Color(0xFF9A6410),
                            )
                        }
                        TextButton(onClick = onGoTickets) { Text("去处理", fontSize = 12.sp) }
                    }
                }
            }
        }

        item { SectionHeader("站点公告") }
        if (notices.isEmpty() && !loading) {
            item { Panel { Text("暂时没有新公告", fontSize = 13.sp, color = Color(0xFF999999)) } }
        }
        items(notices) { n ->
            Panel(modifier = Modifier.clickable { reading = n }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (n.top) {
                        Text(
                            "置顶",
                            fontSize = 10.sp,
                            color = Color.White,
                            modifier = Modifier
                                .background(Color(0xFFFE2C55), RoundedCornerShape(4.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        n.title,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(4.dp))
                if (!n.content.isNullOrBlank()) {
                    Text(
                        n.content.replace(Regex("<[^>]+>"), "").trim(),
                        fontSize = 12.sp,
                        color = Color(0xFF666666),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!n.time.isNullOrBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(n.time ?: "", fontSize = 11.sp, color = Color(0xFF999999))
                }
            }
        }

        works?.let { page ->
            if (page.rows.isNotEmpty()) {
                item { SectionHeader("最新工单", "全部工单", onGoTickets) }
                items(page.rows) { t ->
                    Panel(modifier = Modifier.clickable { onGoTickets() }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "${t.type} · ${t.status}",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    t.content,
                                    fontSize = 12.sp,
                                    color = Color(0xFF666666),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(t.createTime ?: "", fontSize = 10.sp, color = Color(0xFF999999))
                        }
                    }
                }
            }
        }

        item { SectionHeader("热门课程", "去下单") { onGoCourse(0) } }
        if (rank.isEmpty()) {
            item { Panel { Text("暂无热门课程", fontSize = 13.sp, color = Color(0xFF999999)) } }
        }
        items(rank.take(10)) { r ->
            Panel(modifier = Modifier.clickable { onGoCourse(0) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        r.rank.toString(),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (r.rank <= 3) Color(0xFFFE2C55) else Color(0xFF999999),
                        modifier = Modifier.width(26.dp),
                    )
                    Text(
                        r.name,
                        fontSize = 14.sp,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text("cid ${r.cid}", fontSize = 10.sp, color = Color(0xFF999999))
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    reading?.let { n ->
        AlertDialog(
            onDismissRequest = { reading = null },
            title = { Text(n.title) },
            text = {
                Column {
                    if (!n.time.isNullOrBlank()) {
                        Text(n.time ?: "", fontSize = 11.sp, color = Color(0xFF999999))
                        Spacer(Modifier.height(8.dp))
                    }
                    Text(
                        n.content?.replace(Regex("<[^>]+>"), "")?.trim()
                            .orEmpty()
                            .ifBlank { "暂无正文" },
                        fontSize = 13.sp,
                    )
                }
            },
            confirmButton = { TextButton(onClick = { reading = null }) { Text("知道了") } },
        )
    }
}

@Composable
private fun StatCell(title: String, big: String, sub: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(title, fontSize = 11.sp, color = Color(0xFF888888))
        Text(big, fontSize = 21.sp, fontWeight = FontWeight.Bold)
        Text(sub, fontSize = 10.sp, color = Color(0xFF999999))
    }
}

@Composable
private fun QuickAction(
    title: String,
    sub: String,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 10.dp),
    ) {
        Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = fg)
        Spacer(Modifier.height(2.dp))
        Text(sub, fontSize = 10.sp, color = fg.copy(alpha = 0.75f))
    }
}
