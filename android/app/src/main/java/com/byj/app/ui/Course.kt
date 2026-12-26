package com.byj.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.byj.app.data.AccountQuery
import com.byj.app.data.Category
import com.byj.app.data.Course
import com.byj.app.data.CourseExpand
import com.byj.app.data.ParamDef
import com.byj.app.data.Repo
import com.byj.app.data.buildParams
import com.byj.app.data.defaultParamValues
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

private val ModeNames = listOf("查课下单", "继教下单", "免查下单")

@Composable
fun CourseScreen(snack: (String) -> Unit, mode: Int, onModeChange: (Int) -> Unit) {
    var cats by remember { mutableStateOf<List<Category>>(emptyList()) }
    var cat by remember { mutableStateOf("all") }
    var keyword by remember { mutableStateOf("") }
    var searchTick by remember { mutableIntStateOf(0) }
    var courses by remember { mutableStateOf<List<Course>>(emptyList()) }
    var hasMore by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var selected by remember { mutableStateOf<Course?>(null) }
    val scope = rememberCoroutineScope()

    suspend fun fetch(reset: Boolean) {
        if (!reset && loading) return
        loading = true
        error = null
        try {
            if (mode == 2) {
                courses = Repo.directCourses()
                hasMore = false
            } else {
                val page = Repo.courses(
                    category = cat,
                    keyword = keyword.trim().ifBlank { null },
                    offset = if (reset) 0 else courses.size,
                    limit = 50,
                    scope = if (mode == 1) "jijiao" else null,
                )
                courses = if (reset) page.rows else courses + page.rows
                hasMore = page.hasMore
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "加载失败"
        } finally {
            loading = false
        }
    }

    LaunchedEffect(mode) {
        selected = null
        cat = "all"
        keyword = ""
        courses = emptyList()
        cats = emptyList()
        if (mode != 2) {
            runCatching { Repo.categories(if (mode == 1) "jijiao" else null) }
                .onSuccess { cats = it }
        }
    }
    LaunchedEffect(mode, cat, searchTick) { fetch(true) }

    val current = selected
    if (current != null) {
        BackHandler { selected = null }
        CourseDetail(course = current, snack = snack, onBack = { selected = null })
        return
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ModeNames.forEachIndexed { idx, name ->
                val on = mode == idx
                Text(
                    name,
                    fontSize = 13.sp,
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (on) Color.White else Color(0xFF55585F),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (on) Color(0xFF161823) else Color(0xFFEDEFF3))
                        .clickable { if (!on) onModeChange(idx) }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        LabeledField(
            label = "搜索课程",
            value = keyword,
            onChange = { keyword = it },
            placeholder = "课程名称或 cid",
            trailing = {
                IconButton(onClick = { searchTick++ }) {
                    Icon(Icons.Filled.Search, contentDescription = "搜索")
                }
            },
        )
        if (mode != 2) {
            Spacer(Modifier.height(8.dp))
            SingleChips(
                listOf("全部" to "all", "收藏" to "collect") + cats.map {
                    (it.name + (it.badge?.let { b -> " · $b" } ?: "")) to it.value
                },
                cat,
            ) { cat = it }
        }
        Spacer(Modifier.height(8.dp))
        ErrorBar(error) { scope.launch { fetch(true) } }
        if (loading && courses.isEmpty()) LoadingRow("加载课程…")

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (!loading && courses.isEmpty() && error == null) {
                item {
                    Panel {
                        Text(
                            if (mode == 2) "暂无可免查课程" else "没有找到符合条件的课程",
                            fontSize = 13.sp,
                            color = Color(0xFF999999),
                        )
                    }
                }
            }
            items(courses) { c ->
                Panel(modifier = Modifier.clickable { selected = c }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                c.name,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                "cid ${c.cid}" +
                                    (if (c.collected) " · 已收藏" else "") +
                                    (if (c.noCheck) " · 免查" else "") +
                                    (c.school?.let { " · $it" } ?: ""),
                                fontSize = 11.sp,
                                color = Color(0xFF999999),
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "${c.priceLabel}${money(c.price)}",
                            fontSize = 15.sp,
                            color = Color(0xFFB77912),
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
            item {
                if (hasMore && mode != 2) {
                    OutlinedButton(
                        onClick = { scope.launch { fetch(false) } },
                        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                    ) {
                        Text(if (loading) "加载中…" else "加载更多", fontSize = 13.sp)
                    }
                } else if (courses.isNotEmpty() && mode != 2) {
                    Text(
                        "没有更多了",
                        fontSize = 11.sp,
                        color = Color(0xFFAAAAAA),
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                    )
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun CourseDetail(course: Course, snack: (String) -> Unit, onBack: () -> Unit) {
    var params by remember(course.cid) { mutableStateOf<List<ParamDef>>(emptyList()) }
    var values by remember(course.cid) { mutableStateOf<Map<String, String>>(emptyMap()) }
    var expand by remember(course.cid) { mutableStateOf<CourseExpand?>(null) }
    var remarks by remember(course.cid) { mutableStateOf<Set<String>>(emptySet()) }
    var city by remember(course.cid) { mutableStateOf("") }
    var configValues by remember(course.cid) { mutableStateOf<Map<String, String>>(emptyMap()) }
    var metaLoading by remember(course.cid) { mutableStateOf(true) }
    var metaError by remember(course.cid) { mutableStateOf<String?>(null) }
    var showFullContent by remember(course.cid) { mutableStateOf(false) }
    var advExpanded by remember(course.cid) { mutableStateOf(false) }
    var collected by remember(course.cid) { mutableStateOf(course.collected) }
    var showTip by remember(course.cid) {
        mutableStateOf(course.noticeType == "1" && !course.content.isNullOrBlank())
    }

    var accountsText by remember(course.cid) { mutableStateOf("") }
    var content by remember(course.cid) { mutableStateOf("") }
    var queries by remember(course.cid) { mutableStateOf(listOf<AccountQuery>()) }
    var querying by remember(course.cid) { mutableStateOf(false) }
    var queryProgress by remember(course.cid) { mutableIntStateOf(0) }
    var submitting by remember(course.cid) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(course.cid) {
        metaLoading = true
        metaError = null
        try {
            val ex = Repo.courseExpand(course.cid)
            expand = ex
            configValues = defaultParamValues(ex.config)
            val defs = Repo.courseParams(course.cid)
            params = defs
            values = defaultParamValues(defs)
        } catch (e: Exception) {
            metaError = e.message
        } finally {
            metaLoading = false
        }
    }

    fun parseAccounts(text: String): List<Triple<String, String, String>>? {
        val out = mutableListOf<Triple<String, String, String>>()
        text.split(Regex("\r\n|\r|\n")).forEachIndexed { i, raw ->
            val p = raw.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            if (p.isEmpty()) return@forEachIndexed
            if (p.size < 2) {
                snack("第 ${i + 1} 行格式错误：至少要有账号和密码")
                return null
            }
            out.add(
                if (p.size >= 3) Triple(p[0], p[1], p[2])
                else Triple("", p[0], p[1])
            )
        }
        if (out.isEmpty()) {
            snack("请填写下单信息")
            return null
        }
        if (out.size > 200) {
            snack("一次最多查询 200 个账号")
            return null
        }
        return out
    }

    fun doQuery() {
        if (querying) return
        val rows = parseAccounts(accountsText) ?: return
        scope.launch {
            querying = true
            queryProgress = 0
            val result = coroutineScope {
                rows.map { (school, account, password) ->
                    async {
                        val r = try {
                            Repo.queryAccount(course.cid, school, account, password)
                        } catch (e: Exception) {
                            AccountQuery(
                                school, account, password, false,
                                e.message ?: "查询失败", null, emptyList()
                            )
                        }
                        queryProgress += 1
                        r
                    }
                }.awaitAll()
            }
            queries = result
            querying = false
            val ok = result.count { it.success }
            snack("查询完成：成功 $ok / ${result.size}")
        }
    }

    fun doSubmit() {
        if (submitting) return
        val p = buildParams(params, values)
        val cfg = buildParams(expand?.config ?: emptyList(), configValues)
        val rem = remarks.toList()
        val c = city.ifBlank { null }

        if (course.noCheck) {
            if (content.isBlank()) {
                snack("请填写下单信息")
                return
            }
        } else if (queries.none { a -> a.subjects.any { it.checked } }) {
            snack("请先查询账号并勾选科目")
            return
        }
        if (course.noticeType == "1" && !course.content.isNullOrBlank() && !showTip) {
            showTip = true
            return
        }

        scope.launch {
            submitting = true
            try {
                val msg = if (course.noCheck) {
                    Repo.submitDirect(course.cid, content.trim(), p, rem, c, cfg)
                } else {
                    Repo.submit(course.cid, queries, p, rem, c, cfg)
                }
                snack(msg.ifBlank { "下单成功" })
                queries = emptyList()
                content = ""
            } catch (e: Exception) {
                snack(e.message ?: "下单失败")
            } finally {
                submitting = false
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Spacer(Modifier.weight(1f))
            Text(
                "${course.priceLabel}${money(course.price)}",
                fontSize = 16.sp,
                color = Color(0xFFB77912),
                fontWeight = FontWeight.Bold,
            )
        }

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp),
        ) {
            if (!course.content.isNullOrBlank()) {
                Panel {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "课程说明",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            "☆ 收藏",
                            fontSize = 12.sp,
                            color = if (collected) Color(0xFFB77912) else Color(0xFF777777),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable {
                                    scope.launch {
                                        runCatching { Repo.collect(course.cid) }
                                            .onSuccess {
                                                collected = it
                                                snack(if (it) "已收藏" else "已取消收藏")
                                            }
                                            .onFailure { snack(it.message ?: "操作失败") }
                                    }
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        course.content ?: "",
                        fontSize = 12.sp,
                        color = Color(0xFF555555),
                        lineHeight = 18.sp,
                        maxLines = if (showFullContent) Int.MAX_VALUE else 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if ((course.content ?: "").length > 60) {
                        Text(
                            if (showFullContent) "收起" else "展开全部",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clickable { showFullContent = !showFullContent }
                                .padding(top = 6.dp),
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Text(
                        if (collected) "★ 已收藏" else "☆ 收藏",
                        fontSize = 12.sp,
                        color = if (collected) Color(0xFFB77912) else Color(0xFF777777),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xFFF2F0F8))
                            .clickable {
                                scope.launch {
                                    runCatching { Repo.collect(course.cid) }
                                        .onSuccess {
                                            collected = it
                                            snack(if (it) "已收藏" else "已取消收藏")
                                        }
                                        .onFailure { snack(it.message ?: "操作失败") }
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
                Spacer(Modifier.height(8.dp))
            }

            ErrorBar(metaError)
            if (metaLoading) LoadingRow("加载附加参数…")

            if (params.isNotEmpty()) {
                Panel {
                    Text("下单参数", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(4.dp))
                    ParamEditor(params, values) { name, v -> values = values + (name to v) }
                }
                Spacer(Modifier.height(10.dp))
            }

            expand?.let { ex ->
                if (ex.remarks.isNotEmpty() || ex.cities.isNotEmpty() || ex.config.isNotEmpty()) {
                    val selectedCount = remarks.size + (if (city.isNotBlank()) 1 else 0) +
                        configValues.count { (k, v) -> v.isNotBlank() && v != defaultParamValues(ex.config)[k] }
                    Panel {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { advExpanded = !advExpanded },
                        ) {
                            Text(
                                "高级参数",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f),
                            )
                            if (selectedCount > 0) {
                                Text(
                                    "已选 $selectedCount 项",
                                    fontSize = 11.sp,
                                    color = Color(0xFF888888),
                                    modifier = Modifier.padding(end = 8.dp),
                                )
                            }
                            Text(
                                if (advExpanded) "收起 ▲" else "展开 ▼",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        if (advExpanded) {
                            if (ex.remarks.isNotEmpty()) {
                                Spacer(Modifier.height(6.dp))
                                Text("备注", fontSize = 12.sp, color = Color(0xFF888888))
                                MultiChips(ex.remarks.map { it to it }, remarks.joinToString("&")) { v ->
                                    remarks = v.split("&").filter { it.isNotBlank() }.toSet()
                                }
                            }
                            if (ex.cities.isNotEmpty()) {
                                Spacer(Modifier.height(4.dp))
                                Text("省份/地区", fontSize = 12.sp, color = Color(0xFF888888))
                                SingleChips(ex.cities.map { it to it }, city) { city = it }
                            }
                            if (ex.config.isNotEmpty()) {
                                Spacer(Modifier.height(4.dp))
                                Text("自定义配置", fontSize = 12.sp, color = Color(0xFF888888))
                                ParamEditor(ex.config, configValues) { name, v ->
                                    configValues = configValues + (name to v)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }
            }

            if (course.noCheck) {
                Panel {
                    Text("下单信息", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(6.dp))
                    LabeledField(
                        label = "一行一条账号信息，请务必保证课程名正确",
                        value = content,
                        onChange = { content = it },
                        singleLine = false,
                        minLines = 6,
                        placeholder = "格式1：学校 学号 密码 下单课程\n格式2：手机 密码 下单课程\n一行可以写多门课程，每门课程单独计费",
                    )
                }
            } else {
                Panel {
                    Text("账号信息", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(6.dp))
                    LabeledField(
                        label = "一行一个账号（学校 账号 密码；学校可空）",
                        value = accountsText,
                        onChange = { accountsText = it },
                        singleLine = false,
                        minLines = 5,
                        placeholder = "中南大学 18888888888 a123456\n18888888888 a123456",
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { doQuery() },
                            modifier = Modifier.weight(1f),
                            enabled = !querying,
                        ) {
                            Text(
                                if (querying) "查询中 $queryProgress 个" else "查询账号",
                                fontSize = 13.sp,
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                if (queries.isNotEmpty()) queries = emptyList()
                                accountsText = ""
                                content = ""
                            },
                            modifier = Modifier.weight(1f),
                        ) { Text("清空", fontSize = 13.sp) }
                    }
                }

                if (queries.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "查询结果（成功 ${queries.count { it.success }} 个 · 失败 ${queries.count { !it.success }} 个）",
                        fontSize = 12.sp,
                        color = Color(0xFF888888),
                    )
                    queries.forEachIndexed { idx, a ->
                        Spacer(Modifier.height(8.dp))
                        Column {
                            AccountCard(a) { subIdx ->
                                queries = queries.mapIndexed { i, item ->
                                    if (i != idx) item
                                    else item.copy(
                                        subjects = item.subjects.mapIndexed { j, s ->
                                            if (j == subIdx) s.copy(checked = !s.checked) else s
                                        }
                                    )
                                }
                            }
                            if (a.success && a.subjects.isNotEmpty()) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    TextButton(onClick = {
                                        val allOn = a.subjects.all { it.checked }
                                        queries = queries.mapIndexed { i, item ->
                                            if (i != idx) item
                                            else item.copy(subjects = item.subjects.map { s -> s.copy(checked = !allOn) })
                                        }
                                    }) {
                                        Text(
                                            if (a.subjects.all { it.checked }) "取消全选" else "全选科目",
                                            fontSize = 12.sp,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Button(
                onClick = { doSubmit() },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(14.dp),
                enabled = !submitting,
            ) {
                Text(
                    if (submitting) "提交中…"
                    else if (course.noCheck) "确认下单"
                    else "确认下单（已选 ${queries.sumOf { q -> q.subjects.count { it.checked } }} 个科目）",
                    fontSize = 14.sp,
                )
            }
            Spacer(Modifier.height(30.dp))
        }
    }

    if (showTip) {
        AlertDialog(
            onDismissRequest = { showTip = false },
            title = { Text("下单前提示") },
            text = {
                Text(
                    course.content ?: "",
                    fontSize = 13.sp,
                    modifier = Modifier.height(300.dp).verticalScroll(rememberScrollState()),
                )
            },
            confirmButton = {
                TextButton(onClick = { showTip = false }) { Text("我知道了") }
            },
        )
    }
}

@Composable
private fun AccountCard(a: AccountQuery, onToggle: (Int) -> Unit) {
    Panel(color = if (a.success) MaterialTheme.colorScheme.surface else Color(0xFFFFF6F5)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    a.account + if (a.studentName.isNullOrBlank()) "" else " · ${a.studentName}",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    a.school.ifBlank { "自动识别学校" },
                    fontSize = 11.sp,
                    color = Color(0xFF999999),
                )
            }
            Text(
                if (a.success) "查询成功" else "失败",
                fontSize = 11.sp,
                color = if (a.success) Color(0xFF23885D) else MaterialTheme.colorScheme.error,
            )
        }
        if (!a.success) {
            Spacer(Modifier.height(4.dp))
            Text(a.msg.ifBlank { "查询失败" }, fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
            return@Panel
        }
        Spacer(Modifier.height(6.dp))
        Column {
            a.subjects.forEachIndexed { i, s ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggle(i) }
                        .background(
                            if (s.checked) Color(0xFFEADDFF) else Color(0xFFF7F5FB),
                            RoundedCornerShape(8.dp),
                        )
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        if (s.checked) "✓" else "○",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        s.name + (s.teacherName?.takeIf { it.isNotBlank() }?.let { "（$it）" } ?: ""),
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}
