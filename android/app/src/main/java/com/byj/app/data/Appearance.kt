package com.byj.app.data

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import java.io.FileOutputStream

/** 外观设置：软件背景、背景透明度、我的卡片背景，持久化到私有目录与 SharedPreferences。 */
object Appearance {
    private const val PREF = "byj_appearance"
    private lateinit var sp: SharedPreferences
    private lateinit var filesDir: File

    var bgPath by mutableStateOf<String?>(null)
        private set
    var bgAlpha by mutableFloatStateOf(0.35f)
        private set
    var cardPath by mutableStateOf<String?>(null)
        private set

    fun init(ctx: Context) {
        sp = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        filesDir = ctx.filesDir
        val bg = sp.getString("bg_path", null)?.let { File(it) }?.takeIf { it.exists() }?.absolutePath
        val card = sp.getString("card_path", null)?.let { File(it) }?.takeIf { it.exists() }?.absolutePath
        bgPath = bg
        bgAlpha = sp.getFloat("bg_alpha", 0.35f).coerceIn(0f, 1f)
        cardPath = card
    }

    fun updateBgAlpha(alpha: Float) {
        bgAlpha = alpha.coerceIn(0f, 1f)
        if (::sp.isInitialized) sp.edit().putFloat("bg_alpha", bgAlpha).apply()
    }

    fun setBackground(path: String?) {
        bgPath = path
        if (::sp.isInitialized) sp.edit().putString("bg_path", path).apply()
    }

    fun setCardBackground(path: String?) {
        cardPath = path
        if (::sp.isInitialized) sp.edit().putString("card_path", path).apply()
    }

    fun saveBitmap(bitmap: Bitmap, name: String): String {
        val file = File(filesDir, name)
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
        }
        return file.absolutePath
    }
}
