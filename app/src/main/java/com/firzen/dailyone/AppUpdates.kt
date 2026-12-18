package com.firzen.dailyone

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

internal fun newerVersion(remote: String, current: String): Boolean {
    fun parts(value: String): List<Int>? {
        val clean = value.removePrefix("v")
        if (!Regex("[0-9]+(\\.[0-9]+)*").matches(clean)) return null
        return clean.split('.').map { it.toIntOrNull() ?: return null }
    }
    val next = parts(remote) ?: return false
    val installed = parts(current) ?: return false
    for (i in 0 until maxOf(next.size, installed.size)) {
        val difference = (next.getOrElse(i) { 0 }).compareTo(installed.getOrElse(i) { 0 })
        if (difference != 0) return difference > 0
    }
    return false
}

private data class AppRelease(val version: String, val notes: String)
private val updateClient = OkHttpClient.Builder().callTimeout(15, TimeUnit.SECONDS).build()
private suspend fun latestAppRelease(): AppRelease? = withContext(Dispatchers.IO) {
    val request = Request.Builder().url("https://api.github.com/repos/firzen/dailyone/releases/latest")
        .header("Accept", "application/vnd.github+json").build()
    updateClient.newCall(request).execute().use { response ->
        if (response.code == 404) return@withContext null
        check(response.isSuccessful) { "检查更新失败" }
        val json = JSONObject(response.body.string())
        if (json.optBoolean("draft") || json.optBoolean("prerelease")) return@withContext null
        val assets = json.optJSONArray("assets") ?: return@withContext null
        if ((0 until assets.length()).none { assets.getJSONObject(it).optString("name").endsWith(".apk", true) }) return@withContext null
        val version = json.getString("tag_name")
        if (newerVersion(version, BuildConfig.VERSION_NAME)) AppRelease(version, json.optString("body").take(3000)) else null
    }
}

@Composable internal fun AppUpdateCheck(manual: Boolean = false) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var checked by rememberSaveable { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    var release by remember { mutableStateOf<AppRelease?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    suspend fun checkUpdate(showResult: Boolean) {
        if (checking) return
        checking = true
        try {
            release = latestAppRelease()
            if (showResult && release == null) message = "当前没有可用的新版本"
        } catch (cancelled: CancellationException) { throw cancelled
        } catch (_: Exception) {
            if (showResult) message = "暂时无法检查更新，请稍后重试"
        } finally { checking = false }
    }
    if (manual) {
        OutlinedButton(onClick = { scope.launch { checkUpdate(true) } }, enabled = !checking) {
            Text(if (checking) "正在检查更新…" else "检查更新 · ${BuildConfig.VERSION_NAME}")
        }
    } else {
        LaunchedEffect(Unit) { if (!checked) { checked = true; checkUpdate(false) } }
    }
    release?.let { latest ->
        AlertDialog(onDismissRequest = { release = null }, title = { Text("发现新版本 ${latest.version}") },
            text = { Text(latest.notes.ifBlank { "新版本已发布，是否前往下载更新？" }, Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = { TextButton(onClick = {
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/firzen/dailyone/releases/latest")))
                    release = null
                } catch (_: android.content.ActivityNotFoundException) { message = "未找到可打开更新页面的浏览器" }
            }) { Text("更新") } },
            dismissButton = { TextButton(onClick = { release = null }) { Text("稍后再说") } })
    }
    message?.let { text ->
        AlertDialog(onDismissRequest = { message = null }, title = { Text("检查更新") }, text = { Text(text) },
            confirmButton = { TextButton(onClick = { message = null }) { Text("知道了") } })
    }
}
