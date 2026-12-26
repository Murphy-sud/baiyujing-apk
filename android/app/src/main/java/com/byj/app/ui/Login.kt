package com.byj.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.painterResource
import com.byj.app.R
import com.byj.app.data.Appearance
import com.byj.app.data.Captcha
import com.byj.app.data.Repo
import com.byj.app.data.Session
import com.byj.app.data.SiteConfig
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val Ink = Color(0xFF111111)
private val FieldBg = Color(0xFFF2F3F5)
private val Hint = Color(0xFF8A8F99)
private val Brand = Color(0xFF161823)
private val Accent = Color(0xFFFE2C55)

@Composable
fun LoginScreen(site: SiteConfig?, onLogged: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var mode by remember { mutableIntStateOf(0) } // 0 密码登录 1 邮箱验证码登录
    var account by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var showPwd by rememberSaveable { mutableStateOf(false) }
    var code by rememberSaveable { mutableStateOf("") }
    var emailCode by rememberSaveable { mutableStateOf("") }
    var cap by remember { mutableStateOf<Captcha?>(null) }
    var capLoading by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var agreed by rememberSaveable { mutableStateOf(false) }
    var showServer by remember { mutableStateOf(false) }
    var serverInput by remember { mutableStateOf(Session.baseUrl) }
    var tick by remember { mutableIntStateOf(0) }
    var zoom by remember { mutableStateOf(false) }
    var cooldown by remember { mutableIntStateOf(0) }
    var sendingCode by remember { mutableStateOf(false) }

    LaunchedEffect(tick) {
        capLoading = true
        runCatching { Repo.captcha() }
            .onSuccess { cap = it }
            .onFailure { error = it.message }
        capLoading = false
    }
    LaunchedEffect(cooldown) {
        if (cooldown > 0) {
            delay(1000)
            cooldown -= 1
        }
    }

    val captchaBitmap = remember(cap?.imgBase64) {
        val b64 = cap?.imgBase64
        if (b64.isNullOrBlank()) null else runCatching {
            val pure = b64.substringAfter("base64,")
            val bytes = android.util.Base64.decode(pure, android.util.Base64.DEFAULT)
            android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
    }

    fun submit() {
        if (loading) return
        if (account.isBlank()) {
            error = "请输入账号"
            return
        }
        if (mode == 0 && password.isBlank()) {
            error = "请输入密码"
            return
        }
        if (mode == 1 && emailCode.isBlank()) {
            error = "请输入邮箱验证码"
            return
        }
        if (!agreed) {
            error = "请先阅读并同意用户协议和隐私政策"
            return
        }
        if (mode == 0 && cap?.enabled == true && code.isBlank()) {
            error = "请输入图形验证码"
            return
        }
        scope.launch {
            loading = true
            error = null
            try {
                if (mode == 0) {
                    Repo.login(account, password, code, cap?.uuid)
                } else {
                    Repo.loginByCode(account, emailCode)
                }
                Session.token?.let { onLogged(it) }
            } catch (e: Exception) {
                error = e.message ?: "登录失败"
                if (mode == 0) {
                    code = ""
                    tick++
                }
            } finally {
                loading = false
            }
        }
    }

    fun sendEmailCode() {
        if (sendingCode || cooldown > 0) return
        if (account.isBlank()) {
            error = "请先输入账号"
            return
        }
        scope.launch {
            sendingCode = true
            error = null
            runCatching { Repo.sendLoginEmailCode(account) }
                .onSuccess { cooldown = 60 }
                .onFailure { error = it.message }
            sendingCode = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                if (Appearance.bgPath != null) Brush.verticalGradient(
                    listOf(Color.Transparent, Color.Transparent)
                ) else Brush.verticalGradient(
                    listOf(Color(0xFFF4F5F7), Color.White, Color.White)
                )
            )
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 26.dp),
    ) {
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Text(
                "服务器",
                fontSize = 12.sp,
                color = Hint,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color(0x11000000))
                    .clickable {
                        serverInput = Session.baseUrl
                        showServer = true
                    }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
        Spacer(Modifier.height(26.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(
                painter = painterResource(id = R.drawable.site_logo),
                contentDescription = "白玉京 Logo",
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White)
                    .border(1.dp, Color(0xFFE3E6EB), RoundedCornerShape(14.dp)),
                contentScale = ContentScale.Crop,
            )
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    site?.siteName ?: "白玉京",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Ink,
                )
                Text(
                    "高效 · 稳定 · 专注学习服务",
                    fontSize = 11.sp,
                    color = Hint,
                )
            }
        }

        Spacer(Modifier.height(26.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            LoginTab("密码登录", mode == 0) { mode = 0; error = null }
            Spacer(Modifier.width(24.dp))
            LoginTab("验证码登录", mode == 1) { mode = 1; error = null }
        }
        Spacer(Modifier.height(18.dp))

        if (mode == 0) {
            DyField(
                value = account,
                onChange = { account = it },
                placeholder = "请输入手机号 / 账号",
                keyboard = KeyboardType.Text,
            )
            Spacer(Modifier.height(12.dp))
            DyField(
                value = password,
                onChange = { password = it },
                placeholder = "请输入登录密码",
                keyboard = KeyboardType.Password,
                visual = if (showPwd) VisualTransformation.None else PasswordVisualTransformation(),
                trailing = {
                    Text(
                        if (showPwd) "隐藏" else "显示",
                        fontSize = 12.sp,
                        color = Hint,
                        modifier = Modifier
                            .clickable { showPwd = !showPwd }
                            .padding(6.dp),
                    )
                },
            )
        } else {
            DyField(
                value = account,
                onChange = { account = it },
                placeholder = "请输入账号（用于接收邮箱验证码）",
                keyboard = KeyboardType.Text,
            )
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    DyField(
                        value = emailCode,
                        onChange = { emailCode = it },
                        placeholder = "请输入邮箱验证码",
                        keyboard = KeyboardType.Number,
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    when {
                        sendingCode -> "发送中…"
                        cooldown > 0 -> "${cooldown}s 后重发"
                        else -> "获取验证码"
                    },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (cooldown > 0) Hint else Accent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { sendEmailCode() }
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                )
            }
        }

        if (mode == 0 && cap?.enabled == true) {
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(0.6f)) {
                    DyField(
                        value = code,
                        onChange = { code = it },
                        placeholder = "请输入图形验证码",
                        keyboard = KeyboardType.Text,
                    )
                }
                Spacer(Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .weight(0.4f)
                        .height(54.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White)
                        .border(1.dp, Color(0xFFE3E6EB), RoundedCornerShape(12.dp))
                        .clickable { if (captchaBitmap != null) zoom = true else tick++ },
                    contentAlignment = Alignment.Center,
                ) {
                    if (captchaBitmap != null) {
                        Image(
                            bitmap = captchaBitmap.asImageBitmap(),
                            contentDescription = "图形验证码，点击放大",
                            modifier = Modifier.fillMaxSize().padding(2.dp),
                            contentScale = ContentScale.Fit,
                            filterQuality = FilterQuality.High,
                        )
                    } else if (capLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = Hint,
                        )
                    } else {
                        Text("加载失败", fontSize = 10.sp, color = Accent)
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "点击图片可放大，不区分大小写",
                    fontSize = 11.sp,
                    color = Hint,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "换一张",
                    fontSize = 11.sp,
                    color = Accent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { tick++ }
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        if (!error.isNullOrBlank()) {
            Text(
                error ?: "",
                fontSize = 12.sp,
                color = Accent,
                modifier = Modifier.padding(bottom = 6.dp),
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = agreed,
                onCheckedChange = { agreed = it },
                colors = CheckboxDefaults.colors(
                    checkedColor = Accent,
                    uncheckedColor = Color(0xFFB0B4BC),
                ),
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                "我已阅读并同意《用户协议》和《隐私政策》",
                fontSize = 11.sp,
                color = Hint,
            )
        }
        Spacer(Modifier.height(12.dp))

        Button(
            onClick = { submit() },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(
                containerColor = Ink,
                contentColor = Color.White,
                disabledContainerColor = Color(0xFF8A8F99),
            ),
            enabled = !loading,
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = Color.White,
                    strokeWidth = 2.dp,
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                if (loading) "登录中…" else "登 录",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }

        Spacer(Modifier.height(40.dp))
    }

    if (zoom && captchaBitmap != null) {
        AlertDialog(
            onDismissRequest = { zoom = false },
            title = { Text("图形验证码", fontSize = 17.sp, fontWeight = FontWeight.SemiBold) },
            text = {
                Column {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(FieldBg),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            bitmap = captchaBitmap.asImageBitmap(),
                            contentDescription = "图形验证码放大图",
                            modifier = Modifier.fillMaxSize().padding(8.dp),
                            contentScale = ContentScale.Fit,
                            filterQuality = FilterQuality.High,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "看不清可点击「换一张」重新获取",
                        fontSize = 12.sp,
                        color = Hint,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    tick++
                    zoom = false
                }) { Text("换一张", color = Accent) }
            },
            dismissButton = {
                TextButton(onClick = { zoom = false }) { Text("关闭", color = Ink) }
            },
        )
    }

    if (showServer) {
        AlertDialog(
            onDismissRequest = { showServer = false },
            title = { Text("接口服务器") },
            text = {
                Column {
                    Text("填站点根地址，不要带 /api", fontSize = 12.sp, color = Hint)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = serverInput,
                        onValueChange = { serverInput = it },
                        singleLine = true,
                        placeholder = { Text("http://13.14.52:0000") },
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    Session.saveBaseUrl(
                        if (serverInput.isBlank()) "http://13.14.52:0000" else serverInput
                    )
                    showServer = false
                    tick++
                }) { Text("保存并刷新") }
            },
            dismissButton = {
                TextButton(onClick = { showServer = false }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun LoginTab(text: String, selected: Boolean, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable { onClick() },
    ) {
        Text(
            text,
            fontSize = 15.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) Ink else Hint,
        )
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier
                .width(26.dp)
                .height(3.dp)
                .background(if (selected) Accent else Color.Transparent, RoundedCornerShape(2.dp))
        )
    }
}

@Composable
private fun DyField(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    keyboard: KeyboardType = KeyboardType.Text,
    visual: VisualTransformation = VisualTransformation.None,
    trailing: (@Composable () -> Unit)? = null,
) {
    BasicTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        visualTransformation = visual,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        cursorBrush = SolidColor(Ink),
        textStyle = TextStyle(fontSize = 15.sp, color = Ink),
        modifier = modifier.fillMaxWidth().height(54.dp),
        decorationBox = { inner ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(FieldBg, RoundedCornerShape(12.dp))
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty()) {
                        Text(placeholder, fontSize = 14.sp, color = Hint)
                    }
                    inner()
                }
                if (trailing != null) trailing()
            }
        },
    )
}
