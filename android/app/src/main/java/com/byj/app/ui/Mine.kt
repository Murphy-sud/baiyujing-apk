package com.byj.app.ui

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.animation.Crossfade
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.byj.app.R
import com.byj.app.data.Appearance
import com.byj.app.data.Repo
import com.byj.app.data.Session
import com.byj.app.data.SiteConfig
import com.byj.app.data.SuperiorInfo
import com.byj.app.data.User
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val UpdateLogs = listOf(
    "v1.0.5" to listOf(
        "重要接口路径与参数名改为密文存放，运行时按需解密",
        "请求新增时间戳、随机数与 HMAC-SHA256 签名",
        "移除源码内注释提示",
    ),
    "v1.0.4" to listOf(
        "新增抽奖转盘：单抽 / 十连抽、实时奖池、中奖播报与我的记录",
        "首页服务中心与「我的」页新增抽奖转盘入口",
    ),
    "v1.0.3" to listOf(
        "修复下单页切换分类时误报 The coroutine scope left the composition",
        "修复下单页课程列表协程取消异常误显示为网络错误",
        "移除首页工作台标题、副标题与刷新按钮",
        "移除下单页标题与步骤说明文字",
        "移除订单页标题与订单总数文字",
        "「我的」页新增 Android 更新日志入口",
    ),
    "v1.0.2" to listOf(
        "修复切换页面时协程取消误报错误提示",
        "优化下单页加载稳定性",
    ),
    "v1.0.1" to listOf(
        "「关于作者」新增作者头像与简介轮播",
        "新增外观设置：软件背景、背景透明度、我的卡片背景",
        "新增拖动裁剪框裁剪图片功能",
        "订单操作与网页端对齐：工单、同步、补刷、更多菜单",
        "高级参数支持折叠/展开",
        "移除重复入口、多余按钮与底部版本文字",
        "新增版本号展示",
    ),
    "v1.0.0" to listOf(
        "首个原生 Android 版本正式发布",
        "支持登录、查课下单、订单管理、充值中心、工单、聊天大厅",
        "支持订单操作、图片上传、自定义外观等完整功能",
    ),
)

private val AboutQuotes = listOf(
    "我爱美女！！哎嘿嘿嘿嘿",
    "于高山之巅，方见大河奔涌；于群峰之上，便觉长风浩荡",
    "我与旧事归于尽，来年依旧迎花开",
    "失之东隅，收之桑榆",
    "愿你成为自己的太阳，无需借谁的光",
    "不为盛名而来，不为低谷而去",
    "追风赶月莫停留，平芜尽处是春山",
    "花会沿路盛开，你以后的路也是",
    "身处低谷，怎么走都是向上",
    "人生这条路很长，未来如星辰大海般璀璨，不必踟躇于过去的半亩方塘",
    "倘若南风知我意，莫将晚霞落黄昏",
)

@Composable
fun MineScreen(
    site: SiteConfig?,
    snack: (String) -> Unit,
    onGoPay: () -> Unit,
    onGoTickets: () -> Unit,
    onGoChat: () -> Unit,
    onGoWheel: () -> Unit,
    onLogout: () -> Unit,
) {
    var user by remember { mutableStateOf<User?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var confirmLogout by remember { mutableStateOf(false) }
    var showServer by remember { mutableStateOf(false) }
    var serverInput by remember { mutableStateOf(Session.baseUrl) }
    var showPwd by remember { mutableStateOf(false) }
    var oldPwd by remember { mutableStateOf("") }
    var newPwd by remember { mutableStateOf("") }
    var showEmail by remember { mutableStateOf(false) }
    var emailInput by remember { mutableStateOf("") }
    var emailCode by remember { mutableStateOf("") }
    var emailBusy by remember { mutableStateOf(false) }
    var showApi by remember { mutableStateOf(false) }
    var apiKey by remember { mutableStateOf("") }
    var apiBusy by remember { mutableStateOf(false) }
    var showSuperior by remember { mutableStateOf(false) }
    var superior by remember { mutableStateOf<SuperiorInfo?>(null) }
    var supLoading by remember { mutableStateOf(false) }
    var showNotice by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    var showChangelog by remember { mutableStateOf(false) }
    var showAppearance by remember { mutableStateOf(false) }
    var cropSource by remember { mutableStateOf<Bitmap?>(null) }
    var cropTarget by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    fun pickForCrop(target: String, uri: android.net.Uri?) {
        if (uri == null) return
        scope.launch {
            val bmp = decodeImageUri(context, uri)
            if (bmp != null) {
                cropTarget = target
                cropSource = bmp
            } else {
                snack("读取图片失败")
            }
        }
    }

    val bgPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        pickForCrop("bg", uri)
    }
    val cardPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        pickForCrop("card", uri)
    }

    LaunchedEffect(reload) {
        error = null
        runCatching { Repo.userCenter() }
            .onSuccess { user = it }
            .onFailure { error = it.message }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp),
    ) {
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            UserAvatar(
                url = user?.avatar,
                name = user?.name ?: user?.account,
                size = 52.dp,
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        user?.name ?: user?.account ?: "我的账户",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    if ((user?.vipStatus ?: 0) == 1) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "VIP",
                            fontSize = 10.sp,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .background(Color(0xFFB77912), RoundedCornerShape(4.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp),
                        )
                    }
                }
                Text(
                    "账号 ${user?.account ?: "—"}" + (user?.uid?.let { " · UID $it" } ?: ""),
                    fontSize = 11.sp,
                    color = Color(0xFF888888),
                )
            }
            OutlinedButton(
                onClick = { showChangelog = true },
                shape = RoundedCornerShape(50),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    horizontal = 10.dp, vertical = 4.dp
                ),
            ) {
                Text("更新日志", fontSize = 11.sp)
            }
        }

        Spacer(Modifier.height(10.dp))
        ErrorBar(error) { reload++ }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFFFE2C55), Color(0xFF8A2BE2), Color(0xFF2F6BFF))
                    )
                ),
        ) {
            val cardBmp = rememberLocalBitmap(Appearance.cardPath)
            if (cardBmp != null) {
                Image(
                    bitmap = cardBmp,
                    contentDescription = "我的卡片背景",
                    modifier = Modifier.matchParentSize(),
                    contentScale = ContentScale.Crop,
                )
                Box(
                    Modifier
                        .matchParentSize()
                        .background(Color.Black.copy(alpha = 0.28f))
                )
            }
            Column(Modifier.padding(16.dp)) {
                Text("可用余额（元）", fontSize = 12.sp, color = Color(0xFFEADDFF))
                Spacer(Modifier.height(4.dp))
                Text(
                    money(user?.money ?: 0.0),
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "累计充值 ¥${money(user?.totalRecharge ?: 0.0)}",
                    fontSize = 11.sp,
                    color = Color(0xFFEADDFF),
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onGoPay,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFFE2C55),
                            contentColor = Color.White,
                        ),
                    ) { Text("充值中心", fontSize = 12.sp) }
                    OutlinedButton(
                        onClick = onGoPay,
                        shape = RoundedCornerShape(50),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    ) { Text("卡密充值", fontSize = 12.sp) }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Panel {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                InfoCell("费率", user?.priceRate?.let { money(it) } ?: "—", Modifier.weight(1f))
                InfoCell("查询次数", user?.queryCount?.toString() ?: "—", Modifier.weight(1f))
                InfoCell("订单数", user?.orderCount?.toString() ?: "—", Modifier.weight(1f))
            }
        }

        Spacer(Modifier.height(12.dp))
        Panel {
            Text("账户信息", fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(6.dp))
            InfoRow("账号", user?.account ?: "—")
            InfoRow("UID", user?.uid ?: "—")
            InfoRow("邮箱", user?.email ?: "未绑定")
            InfoRow("邀请码", user?.inviteCode ?: "—")
            InfoRow("上级账号", user?.parentAccount ?: "—")
            InfoRow("对接 IP", user?.dockIp?.ifBlank { "未设置" } ?: "未设置")
            InfoRow("注册时间", user?.createTime ?: "—")
            InfoRow("最近登录", user?.lastLoginTime ?: "—")
            InfoRow("接口", Session.baseUrl)
            InfoRow("站点", site?.siteName ?: "白玉京")
        }

        Spacer(Modifier.height(12.dp))
        Panel {
            Text("常用功能", fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = onGoWheel,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(50),
            ) { Text("抽奖转盘", fontSize = 13.sp) }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onGoTickets, modifier = Modifier.weight(1f)) { Text("工单", fontSize = 12.sp) }
                OutlinedButton(
                    onClick = {
                        apiKey = ""
                        showApi = true
                    },
                    modifier = Modifier.weight(1f),
                ) { Text("密钥", fontSize = 12.sp) }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    oldPwd = ""
                    newPwd = ""
                    showPwd = true
                }, modifier = Modifier.weight(1f)) { Text("修改密码", fontSize = 12.sp) }
                OutlinedButton(onClick = {
                    emailInput = user?.email ?: ""
                    emailCode = ""
                    showEmail = true
                }, modifier = Modifier.weight(1f)) { Text("绑定邮箱", fontSize = 12.sp) }
                OutlinedButton(
                    onClick = {
                        showSuperior = true
                        supLoading = true
                        superior = null
                        scope.launch {
                            runCatching { Repo.superior() }
                                .onSuccess { superior = it }
                                .onFailure { snack(it.message ?: "加载失败") }
                            supLoading = false
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) { Text("联系上级", fontSize = 12.sp) }
            }
        }

        Spacer(Modifier.height(12.dp))
        Panel {
            Text("设置", fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(6.dp))
            OutlinedButton(
                onClick = { showAppearance = true },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("外观设置（背景 / 透明度 / 卡片）", fontSize = 13.sp) }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    serverInput = Session.baseUrl
                    showServer = true
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("切换接口服务器", fontSize = 13.sp) }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { showAbout = true },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("关于作者", fontSize = 13.sp) }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { confirmLogout = true },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("退出登录", fontSize = 13.sp, color = MaterialTheme.colorScheme.error) }
        }

        Spacer(Modifier.height(30.dp))
    }

    if (showServer) {
        AlertDialog(
            onDismissRequest = { showServer = false },
            title = { Text("接口服务器") },
            text = {
                Column {
                    Text("站点根地址，不要带 /api", fontSize = 12.sp, color = Color(0xFF777777))
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = serverInput,
                        onValueChange = { serverInput = it },
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    Session.saveBaseUrl(serverInput.ifBlank { "http://13.14.52:0000" })
                    showServer = false
                    reload++
                }) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { showServer = false }) { Text("取消") } },
        )
    }

    if (showPwd) {
        AlertDialog(
            onDismissRequest = { showPwd = false },
            title = { Text("修改密码") },
            text = {
                Column {
                    OutlinedTextField(
                        value = oldPwd,
                        onValueChange = { oldPwd = it },
                        singleLine = true,
                        label = { Text("原密码") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = newPwd,
                        onValueChange = { newPwd = it },
                        singleLine = true,
                        label = { Text("新密码") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (oldPwd.isBlank() || newPwd.isBlank()) {
                        snack("请填写原密码和新密码")
                    } else {
                        scope.launch {
                            runCatching { Repo.changePassword(oldPwd, newPwd) }
                                .onSuccess {
                                    snack(it)
                                    showPwd = false
                                }
                                .onFailure { snack(it.message ?: "修改失败") }
                        }
                    }
                }) { Text("确认修改") }
            },
            dismissButton = { TextButton(onClick = { showPwd = false }) { Text("取消") } },
        )
    }

    if (showEmail) {
        AlertDialog(
            onDismissRequest = { showEmail = false },
            title = { Text("绑定邮箱") },
            text = {
                Column {
                    OutlinedTextField(
                        value = emailInput,
                        onValueChange = { emailInput = it },
                        singleLine = true,
                        label = { Text("邮箱") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = emailCode,
                            onValueChange = { emailCode = it },
                            singleLine = true,
                            label = { Text("验证码") },
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        TextButton(
                            enabled = !emailBusy,
                            onClick = {
                                if (emailInput.isBlank()) {
                                    snack("请输入邮箱")
                                } else {
                                    scope.launch {
                                        emailBusy = true
                                        runCatching { Repo.sendBindEmailCode(emailInput) }
                                            .onSuccess { snack(it) }
                                            .onFailure { snack(it.message ?: "发送失败") }
                                        emailBusy = false
                                    }
                                }
                            },
                        ) { Text(if (emailBusy) "发送中…" else "发送验证码", fontSize = 12.sp) }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (emailInput.isBlank() || emailCode.isBlank()) {
                        snack("请填写邮箱和验证码")
                    } else {
                        scope.launch {
                            runCatching { Repo.bindEmail(emailInput, emailCode) }
                                .onSuccess {
                                    snack(it)
                                    showEmail = false
                                    reload++
                                }
                                .onFailure { snack(it.message ?: "绑定失败") }
                        }
                    }
                }) { Text("绑定") }
            },
            dismissButton = { TextButton(onClick = { showEmail = false }) { Text("取消") } },
        )
    }

    if (showApi) {
        AlertDialog(
            onDismissRequest = { showApi = false },
            title = { Text("API 密钥") },
            text = {
                Column {
                    Text(
                        if (user?.apiKeyOpened == true) "已开启 API 对接，可重置密钥。" else "尚未开启 API 对接，可生成新密钥。",
                        fontSize = 12.sp,
                        color = Color(0xFF777777),
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            enabled = !apiBusy,
                            onClick = {
                                scope.launch {
                                    apiBusy = true
                                    runCatching { Repo.apiKey(create = false) }
                                        .onSuccess { apiKey = it }
                                        .onFailure { snack(it.message ?: "重置失败") }
                                    apiBusy = false
                                }
                            },
                            modifier = Modifier.weight(1f),
                        ) { Text("重置密钥", fontSize = 12.sp) }
                        Button(
                            enabled = !apiBusy,
                            onClick = {
                                scope.launch {
                                    apiBusy = true
                                    runCatching { Repo.apiKey(create = true) }
                                        .onSuccess { apiKey = it }
                                        .onFailure { snack(it.message ?: "生成失败") }
                                    apiBusy = false
                                }
                            },
                            modifier = Modifier.weight(1f),
                        ) { Text("生成密钥", fontSize = 12.sp) }
                    }
                    if (apiKey.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Text("密钥", fontSize = 12.sp, color = Color(0xFF888888))
                        Spacer(Modifier.height(4.dp))
                        Text(apiKey, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showApi = false
                    reload++
                }) { Text("关闭") }
            },
        )
    }

    if (showSuperior) {
        AlertDialog(
            onDismissRequest = { showSuperior = false },
            title = { Text("联系上级") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    if (supLoading) {
                        LoadingRow("加载中…")
                    } else {
                        superior?.let { s ->
                            InfoRow("姓名", s.name ?: "—")
                            InfoRow("账号", s.account ?: "—")
                            InfoRow("邀请码", s.inviteCode ?: "—")
                            if (!s.notice.isNullOrBlank()) {
                                Spacer(Modifier.height(8.dp))
                                Text("上级公告", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                Spacer(Modifier.height(4.dp))
                                Text(s.notice ?: "", fontSize = 11.sp, color = Color(0xFF666666), lineHeight = 17.sp)
                            }
                            if (!s.myNotice.isNullOrBlank()) {
                                Spacer(Modifier.height(8.dp))
                                Text("我的公告", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                Spacer(Modifier.height(4.dp))
                                Text(s.myNotice ?: "", fontSize = 11.sp, color = Color(0xFF666666), lineHeight = 17.sp)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSuperior = false }) { Text("关闭") } },
        )
    }

    if (showNotice) {
        AlertDialog(
            onDismissRequest = { showNotice = false },
            title = { Text("站内通知") },
            text = { Text(user?.notice ?: "", fontSize = 13.sp, lineHeight = 19.sp) },
            confirmButton = { TextButton(onClick = { showNotice = false }) { Text("知道了") } },
        )
    }

    if (showAppearance) {
        AlertDialog(
            onDismissRequest = { showAppearance = false },
            title = { Text("外观设置") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text("软件背景", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { bgPicker.launch("image/*") },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(if (Appearance.bgPath != null) "更换背景" else "选择背景", fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = { Appearance.setBackground(null) },
                            modifier = Modifier.weight(1f),
                        ) { Text("清除背景", fontSize = 12.sp) }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "背景透明度：${(Appearance.bgAlpha * 100).toInt()}%",
                        fontSize = 12.sp,
                        color = Color(0xFF666666),
                    )
                    Slider(
                        value = Appearance.bgAlpha,
                        onValueChange = { Appearance.updateBgAlpha(it) },
                        valueRange = 0f..1f,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("我的卡片背景", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { cardPicker.launch("image/*") },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(if (Appearance.cardPath != null) "更换卡片图" else "选择卡片图", fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = { Appearance.setCardBackground(null) },
                            modifier = Modifier.weight(1f),
                        ) { Text("恢复默认", fontSize = 12.sp) }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "选择图片后可拖动、双指缩放自行裁剪；透明度 0% 为完全隐藏背景图。",
                        fontSize = 11.sp,
                        color = Color(0xFF888888),
                        lineHeight = 16.sp,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showAppearance = false }) { Text("完成") }
            },
        )
    }

    cropSource?.let { src ->
        ImageCropDialog(
            source = src,
            onDismiss = {
                cropSource = null
                cropTarget = null
            },
            onConfirm = { cropped ->
                when (cropTarget) {
                    "bg" -> {
                        val path = Appearance.saveBitmap(cropped, "app_bg.jpg")
                        Appearance.setBackground(path)
                        snack("软件背景已更新")
                    }
                    "card" -> {
                        val path = Appearance.saveBitmap(cropped, "mine_card.jpg")
                        Appearance.setCardBackground(path)
                        snack("卡片背景已更新")
                    }
                }
                cropSource = null
                cropTarget = null
                showAppearance = true
            },
        )
    }

    if (showChangelog) {
        AlertDialog(
            onDismissRequest = { showChangelog = false },
            title = { Text("Android 更新日志") },
            text = {
                Column(Modifier.height(420.dp).verticalScroll(rememberScrollState())) {
                    UpdateLogs.forEachIndexed { idx, (ver, items) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                ver,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFFE2C55),
                            )
                            if (idx == 0) {
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    "当前版本",
                                    fontSize = 10.sp,
                                    color = Color.White,
                                    modifier = Modifier
                                        .background(Color(0xFFFE2C55), RoundedCornerShape(4.dp))
                                        .padding(horizontal = 5.dp, vertical = 1.dp),
                                )
                            }
                        }
                        Spacer(Modifier.height(5.dp))
                        items.forEach { line ->
                            Row(Modifier.padding(vertical = 2.dp)) {
                                Text("·", fontSize = 12.sp, color = Color(0xFF888888))
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    line,
                                    fontSize = 12.sp,
                                    color = Color(0xFF444444),
                                    lineHeight = 18.sp,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        if (idx < UpdateLogs.lastIndex) {
                            Spacer(Modifier.height(10.dp))
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(Color(0xFFEDEFF3))
                            )
                            Spacer(Modifier.height(10.dp))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showChangelog = false }) { Text("知道了") }
            },
        )
    }

    if (showAbout) {
        var quoteIndex by remember { mutableStateOf(0) }
        LaunchedEffect(Unit) {
            while (true) {
                delay(3000)
                quoteIndex = (quoteIndex + 1) % AboutQuotes.size
            }
        }
        AlertDialog(
            onDismissRequest = { showAbout = false },
            title = { Text("关于作者") },
            text = {
                Column {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Image(
                            painter = painterResource(id = R.drawable.author_avatar),
                            contentDescription = "作者头像",
                            modifier = Modifier
                                .size(76.dp)
                                .clip(CircleShape),
                            contentScale = ContentScale.Crop,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    InfoRow("平台", "白玉京 / 安卓端")
                    InfoRow("作者", "Murphy-魔方")
                    InfoRow("版本", "v1.0.3")
                    InfoRow("站点", site?.siteName ?: "白玉京")
                    InfoRow("接口", Session.baseUrl)
                    Spacer(Modifier.height(10.dp))
                    Text("简介", fontSize = 12.sp, color = Color(0xFF888888))
                    Spacer(Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0x14FE2C55))
                            .padding(horizontal = 14.dp, vertical = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Crossfade(targetState = quoteIndex, label = "about_quote") { idx ->
                            Text(
                                AboutQuotes[idx],
                                fontSize = 13.sp,
                                color = Color(0xFF333333),
                                lineHeight = 20.sp,
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        AboutQuotes.indices.forEach { i ->
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 3.dp)
                                    .size(if (i == quoteIndex) 7.dp else 5.dp)
                                    .background(
                                        if (i == quoteIndex) Color(0xFFFE2C55)
                                        else Color(0xFFD0D3D9),
                                        CircleShape,
                                    )
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAbout = false }) { Text("知道了") }
            },
        )
    }

    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text("退出登录") },
            text = { Text("确定退出当前账号吗？", fontSize = 13.sp) },
            confirmButton = {
                TextButton(onClick = {
                    confirmLogout = false
                    scope.launch {
                        runCatching { Repo.logout() }
                        onLogout()
                    }
                }) { Text("退出") }
            },
            dismissButton = {
                TextButton(onClick = { confirmLogout = false }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, fontSize = 12.sp, color = Color(0xFF888888), modifier = Modifier.width(72.dp))
        Text(value, fontSize = 12.sp, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun InfoCell(title: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(title, fontSize = 11.sp, color = Color(0xFF888888))
        Text(value, fontSize = 17.sp, fontWeight = FontWeight.Bold)
    }
}
