package com.corevia.app

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

private class App(val info: PackageInfo, val name: String, val sensitive: List<String>, val store: Boolean)

private fun load(c: Context): List<App> {
    val pm = c.packageManager
    val watch = listOf("SMS", "CONTACTS", "CALL_LOG", "CAMERA", "RECORD_AUDIO", "LOCATION", "PHONE")
    val stores = listOf("com.android.vending", "com.heytap.market", "com.oppo.market", "com.xiaomi.mipicks", "com.sec.android.app.samsungapps", "com.vivo.appstore")
    return pm.getInstalledPackages(PackageManager.GET_PERMISSIONS).mapNotNull { p ->
        val a = p.applicationInfo ?: return@mapNotNull null
        if (a.flags and ApplicationInfo.FLAG_SYSTEM != 0) return@mapNotNull null
        val granted = p.requestedPermissions.orEmpty().filterIndexed { i, n ->
            (p.requestedPermissionsFlags?.get(i) ?: 0) and PackageInfo.REQUESTED_PERMISSION_GRANTED != 0 && watch.any { n.contains(it) }
        }.map { it.substringAfterLast('.') }
        val from = runCatching {
            @Suppress("DEPRECATION")
            if (Build.VERSION.SDK_INT >= 30) pm.getInstallSourceInfo(p.packageName).installingPackageName else pm.getInstallerPackageName(p.packageName)
        }.getOrNull()
        App(p, a.loadLabel(pm).toString(), granted, from in stores)
    }.sortedWith(compareBy<App> { it.store }.thenByDescending { it.sensitive.size })
}

private fun sha256(path: String): String {
    val md = MessageDigest.getInstance("SHA-256")
    File(path).inputStream().use { f ->
        val buf = ByteArray(65536)
        while (true) { val n = f.read(buf); if (n < 0) break; md.update(buf, 0, n) }
    }
    return md.digest().joinToString("") { "%02x".format(it) }
}

@Composable fun Apps() {
    val c = LocalContext.current
    var list by remember { mutableStateOf<List<App>?>(null) }
    var query by remember { mutableStateOf("") }
    var open by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { list = withContext(Dispatchers.IO) { load(c) } }
    val all = list ?: run { T("Memindai aplikasi…", color = Muted); return }
    Box1 {
        T("${all.size} aplikasi terpasang", 20, bold = true)
        T("${all.count { !it.store }} dari luar toko resmi. Ketuk aplikasi, lalu cek filenya di VirusTotal.", 13, Muted)
    }
    BasicTextField(query, { query = it }, singleLine = true, textStyle = TextStyle(Color.White, 16.sp), cursorBrush = SolidColor(Purple),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(CardC).padding(14.dp),
        decorationBox = { field -> Box { if (query.isEmpty()) T("Cari aplikasi", 16, Muted); field() } })
    all.filter { it.name.contains(query, true) }.forEach { app ->
        key(app.info.packageName) {
            val icon = remember { c.packageManager.getApplicationIcon(app.info.packageName).toBitmap(96, 96).asImageBitmap() }
            val warn = !app.store && app.sensitive.size >= 2
            Box1(Modifier.tap { open = if (open == app.info.packageName) null else app.info.packageName }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(icon, null, Modifier.size(44.dp))
                    Column(Modifier.padding(start = 12.dp).weight(1f)) {
                        T(app.name, 16, bold = true)
                        T("${app.sensitive.size} izin sensitif • ${if (app.store) "Toko resmi" else "Sumber lain"}", 12, Muted)
                    }
                    T(if (warn) "Periksa" else "›", 14, if (warn) Red else Muted)
                }
                if (open == app.info.packageName) {
                    var hash by remember { mutableStateOf<String?>(null) }
                    LaunchedEffect(Unit) { hash = withContext(Dispatchers.IO) { runCatching { sha256(app.info.applicationInfo!!.sourceDir) }.getOrNull() } }
                    T("Versi ${app.info.versionName}\n${app.info.packageName}\nIzin: ${app.sensitive.joinToString().ifEmpty { "tidak ada" }}", 12, Muted, m = Modifier.padding(vertical = 10.dp))
                    T("SHA-256: ${hash ?: "menghitung…"}", 11, Muted, m = Modifier.padding(bottom = 10.dp))
                    hash?.let { h -> Button1("Cek virus di VirusTotal") { c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.virustotal.com/gui/file/$h"))) } }
                }
            }
        }
    }
}
