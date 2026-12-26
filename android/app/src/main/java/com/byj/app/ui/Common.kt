package com.byj.app.ui

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.byj.app.data.Appearance
import com.byj.app.data.ParamDef
import com.byj.app.data.Repo
import com.byj.app.data.Session
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Locale

fun money(v: Double): String {
    val r = kotlin.math.round(v * 100) / 100
    return if (r % 1.0 == 0.0) r.toInt().toString() else String.format(Locale.US, "%.2f", r)
}

@Composable
fun rememberLocalBitmap(path: String?): ImageBitmap? {
    val bmp by produceState<ImageBitmap?>(initialValue = null, path) {
        value = if (path.isNullOrBlank()) null else withContext(Dispatchers.IO) {
            runCatching {
                BitmapFactory.decodeFile(path)?.asImageBitmap()
            }.getOrNull()
        }
    }
    return bmp
}

@Composable
fun AppBackground() {
    val bmp = rememberLocalBitmap(Appearance.bgPath)
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        if (bmp != null && Appearance.bgAlpha > 0f) {
            Image(
                bitmap = bmp,
                contentDescription = "软件背景",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                alpha = Appearance.bgAlpha,
            )
        }
    }
}

suspend fun decodeImageUri(
    context: android.content.Context,
    uri: Uri,
    maxDim: Int = 1600,
): Bitmap? = withContext(Dispatchers.IO) {
    runCatching {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
    }.getOrNull()
}

private object AvatarCache {
    private val cache = android.util.LruCache<String, ImageBitmap>(80)
    fun get(key: String): ImageBitmap? = cache.get(key)
    fun put(key: String, bmp: ImageBitmap) {
        cache.put(key, bmp)
    }
}

private val avatarClient = OkHttpClient()

fun resolveMediaUrl(raw: String): String {
    val u = raw.trim()
    return when {
        u.startsWith("http://") || u.startsWith("https://") -> u
        u.startsWith("/") -> Session.baseUrl.trimEnd('/') + u
        else -> Session.baseUrl.trimEnd('/') + "/" + u
    }
}

@Composable
fun rememberRemoteBitmap(url: String?): ImageBitmap? {
    val resolved = url?.takeIf { it.isNotBlank() }?.let { resolveMediaUrl(it) }
    val bmp by produceState<ImageBitmap?>(
        initialValue = resolved?.let { AvatarCache.get(it) },
        resolved,
    ) {
        if (resolved == null) {
            value = null
            return@produceState
        }
        if (value != null) return@produceState
        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder().url(resolved).build()
                avatarClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val bytes = resp.body?.bytes() ?: return@use null
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                }
            }.getOrNull()
        }
        if (loaded != null) AvatarCache.put(resolved, loaded)
        value = loaded
    }
    return bmp
}

@Composable
fun RemoteImage(
    url: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
) {
    val bmp = rememberRemoteBitmap(url)
    Box(
        modifier = modifier.background(Color(0xFFF2F3F5), RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.Center,
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = "图片",
                modifier = Modifier.fillMaxSize(),
                contentScale = contentScale,
            )
        } else {
            Text("图片", fontSize = 10.sp, color = Color(0xFF999999))
        }
    }
}

@Composable
fun UserAvatar(
    url: String?,
    name: String?,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val bmp = rememberRemoteBitmap(url)
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Color(0xFF161823)),
        contentAlignment = Alignment.Center,
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = "头像",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Text(
                (name?.takeIf { it.isNotBlank() } ?: "白").take(1),
                color = Color.White,
                fontSize = (size.value * 0.4f).sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

private suspend fun uploadMediaUri(
    context: android.content.Context,
    uri: Uri,
    path: String,
): String {
    val resolver = context.contentResolver
    val mime = resolver.getType(uri) ?: "image/jpeg"
    if (mime !in listOf("image/png", "image/jpeg", "image/gif", "image/webp")) {
        throw IllegalStateException("只能上传 png、jpg、gif、webp 图片")
    }
    val ext = when {
        mime.contains("png") -> "png"
        mime.contains("gif") -> "gif"
        mime.contains("webp") -> "webp"
        else -> "jpg"
    }
    val bytes = withContext(Dispatchers.IO) {
        resolver.openInputStream(uri)?.use { it.readBytes() } ?: throw IllegalStateException("读取图片失败")
    }
    if (bytes.isEmpty()) throw IllegalStateException("图片为空")
    if (bytes.size > 5 * 1024 * 1024) throw IllegalStateException("图片不能超过 5MB")
    return Repo.uploadImage(path, bytes, "img_${System.currentTimeMillis()}.$ext", mime)
}

@Composable
fun TicketImageUploader(
    images: List<String>,
    onImagesChange: (List<String>) -> Unit,
    snack: (String) -> Unit,
    max: Int = 4,
    path: String = "/file/upload/ticket-image",
    buttonText: String = "上传图片",
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var uploading by remember { mutableStateOf(false) }

    val handleUri: (Uri?) -> Unit = { uri ->
        if (uri != null) {
            scope.launch {
                uploading = true
                runCatching { uploadMediaUri(context, uri, path) }
                    .onSuccess { url ->
                        if (images.size >= max) snack("最多上传 $max 张图片")
                        else {
                            onImagesChange(images + url)
                            snack("图片上传成功")
                        }
                    }
                    .onFailure { snack(it.message ?: "图片上传失败") }
                uploading = false
            }
        }
    }

    val fallbackLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        handleUri(uri)
    }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            handleUri(result.data?.data)
        }
    }

    val openGallery: () -> Unit = {
        val ok = runCatching {
            val intent = Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
            intent.type = "image/*"
            galleryLauncher.launch(intent)
            true
        }.getOrDefault(false)
        if (!ok) fallbackLauncher.launch("image/*")
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            openGallery()
        } else {
            snack("未授予相册权限，已切换为系统文件选择器")
            fallbackLauncher.launch("image/*")
        }
    }
    Column {
        if (images.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                images.forEachIndexed { idx, url ->
                    Box(Modifier.size(64.dp)) {
                        RemoteImage(
                            url = url,
                            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp)),
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(20.dp)
                                .background(Color(0xAA000000), CircleShape)
                                .clickable {
                                    onImagesChange(images.filterIndexed { i, _ -> i != idx })
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("×", color = Color.White, fontSize = 12.sp)
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
        }
        OutlinedButton(
            onClick = {
                if (images.size >= max) {
                    snack("最多上传 $max 张图片")
                } else if (Build.VERSION.SDK_INT >= 33) {
                    val perm = Manifest.permission.READ_MEDIA_IMAGES
                    if (ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED) {
                        openGallery()
                    } else {
                        permissionLauncher.launch(perm)
                    }
                } else {
                    val perm = Manifest.permission.READ_EXTERNAL_STORAGE
                    if (ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED) {
                        openGallery()
                    } else {
                        permissionLauncher.launch(perm)
                    }
                }
            },
            enabled = !uploading,
            shape = RoundedCornerShape(10.dp),
        ) {
            Text(
                if (uploading) "上传中…" else "+ $buttonText（${images.size}/$max）",
                fontSize = 12.sp,
            )
        }
    }
}

@Composable
fun Panel(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(color, RoundedCornerShape(16.dp))
            .padding(14.dp),
        content = content,
    )
}

@Composable
fun SectionHeader(text: String, extra: String? = null, onExtra: (() -> Unit)? = null) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        if (extra != null && onExtra != null) {
            TextButton(onClick = onExtra) { Text(extra, fontSize = 12.sp) }
        }
    }
}

@Composable
fun ErrorBar(msg: String?, onRetry: (() -> Unit)? = null) {
    if (msg.isNullOrBlank()) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .background(Color(0xFFFFE9E7), RoundedCornerShape(10.dp))
            .padding(start = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            msg,
            color = MaterialTheme.colorScheme.error,
            fontSize = 12.sp,
            modifier = Modifier.weight(1f),
        )
        if (onRetry != null) {
            TextButton(onClick = onRetry) { Text("重试", fontSize = 12.sp) }
        }
    }
}

@Composable
fun LoadingRow(text: String = "加载中…") {
    Row(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(modifier = Modifier.width(18.dp).height(18.dp), strokeWidth = 2.dp)
        Spacer(Modifier.width(10.dp))
        Text(text, fontSize = 13.sp, color = Color(0xFF666666))
    }
}

@Composable
fun LabeledField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    keyboard: KeyboardType = KeyboardType.Text,
    visual: androidx.compose.ui.text.input.VisualTransformation =
        androidx.compose.ui.text.input.VisualTransformation.None,
    trailing: (@Composable () -> Unit)? = null,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label, fontSize = 12.sp) },
        placeholder = placeholder?.let { { Text(it, fontSize = 13.sp) } },
        singleLine = singleLine,
        minLines = minLines,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        keyboardActions = keyboardActions,
        visualTransformation = visual,
        trailingIcon = trailing,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
fun StatusPill(status: String) {
    val (bg, fg) = when (status) {
        "已完成" -> Color(0xFFE2F6ED) to Color(0xFF23885D)
        "进行中", "补刷中", "已暂停" -> Color(0xFFFFF2DA) to Color(0xFFB77912)
        "异常", "异常中", "已退款", "已取消", "已停止" -> Color(0xFFFFE9E7) to Color(0xFFB3261E)
        else -> Color(0xFFE3EFFF) to Color(0xFF3D7EFF)
    }
    Text(
        status,
        color = fg,
        fontSize = 11.sp,
        modifier = Modifier
            .background(bg, RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

/** 单选 chip 行：options = label to value */
@Composable
fun SingleChips(
    options: List<Pair<String, String>>,
    current: String,
    onSelect: (String) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        options.forEach { (label, value) ->
            FilterChip(
                selected = current == value,
                onClick = { onSelect(value) },
                label = { Text(label, fontSize = 12.sp) },
            )
        }
    }
}

/** 多选 chip 行：值用 "&" 连接（与前端 seq 序列化一致） */
@Composable
fun MultiChips(
    options: List<Pair<String, String>>,
    current: String,
    onChange: (String) -> Unit,
) {
    val selected = current.split("&").filter { it.isNotBlank() }.toMutableSet()
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        options.forEach { (label, value) ->
            FilterChip(
                selected = selected.contains(value),
                onClick = {
                    if (selected.contains(value)) selected.remove(value) else selected.add(value)
                    onChange(selected.joinToString("&"))
                },
                label = { Text(label, fontSize = 12.sp) },
            )
        }
    }
}

/** 动态参数面板：switch / 下拉 / 多选 / 数字 / 区间 / 文本 */
@Composable
fun ParamEditor(
    defs: List<ParamDef>,
    values: Map<String, String>,
    onChange: (String, String) -> Unit,
) {
    defs.forEach { d ->
        val v = values[d.name] ?: d.default
        when {
            d.type == "switch" -> {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(d.title, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    Switch(
                        checked = v == "1",
                        onCheckedChange = { onChange(d.name, if (it) "1" else "0") },
                    )
                }
            }

            d.type == "seq" && d.options.isNotEmpty() -> {
                Text(d.title, fontSize = 12.sp, color = Color(0xFF666666), modifier = Modifier.padding(top = 6.dp))
                if (d.style == "select") {
                    SingleChips(d.options.map { it.label to it.value }, v) { onChange(d.name, it) }
                } else {
                    MultiChips(d.options.map { it.label to it.value }, v) { onChange(d.name, it) }
                }
            }

            else -> {
                val hint = when {
                    d.placeholder?.isNotBlank() == true -> d.placeholder
                    d.isRange -> "格式 ${d.defVal ?: "a~b"}"
                    d.type == "dual" -> "格式 ${d.defVal ?: "a-b"}"
                    d.isNumber -> "数字${d.unit?.let { "($it)" } ?: ""}"
                    else -> null
                }
                LabeledField(
                    label = d.title,
                    value = v,
                    onChange = { onChange(d.name, it) },
                    modifier = Modifier.padding(vertical = 4.dp),
                    placeholder = hint,
                    keyboard = if (d.isNumber) KeyboardType.Number else KeyboardType.Text,
                )
            }
        }
    }
}
