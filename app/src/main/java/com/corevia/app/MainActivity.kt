package com.corevia.app

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.*

val Bg = Color(0xFF000000); val CardC = Color(0xFF1C1C1E); val Purple = Color(0xFF7D5CFF)
val Muted = Color(0xFF8E8E93); val Green = Color(0xFF30D158); val Blue = Color(0xFF0A84FF)
val Red = Color(0xFFFF7A7A); val Yellow = Color(0xFFFFCC1F)

/** Klik tanpa ripple / highlight. */
fun Modifier.tap(f: () -> Unit) = clickable(interactionSource = null, indication = null, onClick = f)
fun gb(b: Long) = "%.1f GB".format(b / 1e9)

@Composable fun T(s: String, size: Int = 14, color: Color = Color.White, bold: Boolean = false, m: Modifier = Modifier, align: TextAlign? = null) =
    Text(s, m, color, size.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal, textAlign = align, lineHeight = (size * 1.35f).sp)

@Composable fun Box1(m: Modifier = Modifier, c: @Composable ColumnScope.() -> Unit) =
    Column(m.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(CardC).padding(16.dp), content = c)

@Composable fun Ic(i: ImageVector, c: Color = Purple, s: Int = 24) = Icon(i, null, Modifier.size(s.dp), c)

@Composable fun Line(i: ImageVector, k: String, v: String, f: () -> Unit = {}) = Column(Modifier.tap(f)) {
    Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)).background(listOf(Purple, Blue, Color(0xFFFF9F0A), Color(0xFF34A853))[Math.floorMod(k.hashCode(), 4)]), Alignment.Center) { Ic(i, Color.White, 19) }
        T(k, 15, m = Modifier.padding(start = 12.dp).weight(1f)); T(v, 14, Muted)
    }
    HorizontalDivider(Modifier.padding(start = 42.dp), 0.5.dp, Color(0xFF38383A))
}

@Composable fun Ring(pct: Int, size: Int, color: Color, label: String = "") = Box(Modifier.size(size.dp), Alignment.Center) {
    Canvas(Modifier.fillMaxSize().padding(8.dp)) {
        val s = Stroke(size.dp.toPx() / 14, cap = StrokeCap.Round)
        drawArc(CardC.copy(red = .2f), 0f, 360f, false, style = s)
        drawArc(color, -90f, pct * 3.6f, false, style = s)
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        T("$pct%", size / 6, bold = true)
        if (label.isNotEmpty()) T(label, 13, Muted, align = TextAlign.Center)
    }
}

@Composable fun Graph(v: List<Float>, color: Color, h: Int = 56) = Canvas(Modifier.fillMaxWidth().height(h.dp)) {
    if (v.size < 2) return@Canvas
    val lo = v.min() - 3; val hi = v.max() + 3
    val p = v.mapIndexed { i, x -> Offset(i * size.width / 39, size.height * (1 - (x - lo) / (hi - lo))) }
    val line = Path().apply {
        moveTo(p[0].x, p[0].y)
        p.zipWithNext { a, b -> val x = (a.x + b.x) / 2; cubicTo(x, a.y, x, b.y, b.x, b.y) }
    }
    val fill = Path().apply { addPath(line); lineTo(p.last().x, size.height); lineTo(0f, size.height); close() }
    drawPath(fill, Brush.verticalGradient(listOf(color.copy(.3f), Color.Transparent)))
    drawPath(line, color, style = Stroke(2.dp.toPx()))
}

@Composable fun Button1(s: String, f: () -> Unit) =
    Box(Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(14.dp)).background(Purple).tap(f), Alignment.Center) { T(s, 15, bold = true) }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pref = getPreferences(MODE_PRIVATE)
        setContent {
            var page by remember { mutableStateOf("splash") }
            var every by remember { mutableIntStateOf(pref.getInt("every", 1)) }
            var s by remember { mutableStateOf(read(this)) }
            var hist by remember { mutableStateOf(listOf<Stats>()) }
            var parts by remember { mutableStateOf<List<Long>?>(null) }
            LaunchedEffect(every) {
                repeatOnLifecycle(Lifecycle.State.STARTED) {
                    while (true) { s = read(this@MainActivity); hist = (hist + s).takeLast(40); delay(every * 1000L) }
                }
            }
            LaunchedEffect(page) {
                if (page == "splash") { delay(1500); page = if (pref.getBoolean("done", false)) "home" else "on1" }
                if (page == "storage") repeatOnLifecycle(Lifecycle.State.RESUMED) {
                    while (true) { parts = withContext(Dispatchers.IO) { breakdown(this@MainActivity) }; delay(5000) }
                }
            }
            BackHandler(page !in listOf("splash", "home", "on1")) { page = if (page == "on2") "on1" else "home" }
            val cpu = hist.map { (it.cpu ?: 0).toFloat() }
            val ram = hist.map { 100f - it.ramFree * 100f / it.ramTotal }
            val temp = hist.map { it.temp }
            val used = s.total - s.free
            val usedPct = (used * 100 / s.total).toInt()
            val ramPct = (100 - s.ramFree * 100 / s.ramTotal).toInt()
            val cpuText = s.cpu?.let { "$it%" } ?: "N/A"
            Box(Modifier.fillMaxSize().background(Bg).systemBarsPadding()) {
                when (page) {
                    "splash" -> Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
                        Image(painterResource(R.drawable.logo), null, Modifier.size(120.dp))
                        T("Corevia", 32, bold = true); T("Your Device, In Real Time.", color = Muted)
                        Spacer(Modifier.height(64.dp)); LinearProgressIndicator(color = Purple, trackColor = CardC)
                    }
                    "on1", "on2" -> {
                        val first = page == "on1"
                        val finish = { pref.edit().putBoolean("done", true).apply(); page = "home" }
                        Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            T(if (first) "Skip" else "", color = Muted, m = Modifier.align(Alignment.End).tap(finish))
                            Image(painterResource(if (first) R.drawable.onboard1 else R.drawable.onboard2), null,
                                Modifier.weight(1f).padding(vertical = 12.dp).aspectRatio(2f / 3f, true).clip(RoundedCornerShape(24.dp)), contentScale = ContentScale.Crop)
                            T(if (first) "Monitor Everything" else "Real-Time Insights", 22, bold = true)
                            T(if (first) "Pantau penyimpanan, suhu, CPU, RAM dan baterai secara real-time." else "Dapatkan informasi perangkat dengan pembaruan langsung.",
                                color = Muted, m = Modifier.padding(12.dp), align = TextAlign.Center)
                            Row(Modifier.padding(16.dp), Arrangement.spacedBy(8.dp)) {
                                repeat(2) { Box(Modifier.size(8.dp).clip(CircleShape).background(if ((it == 0) == first) Purple else CardC)) }
                            }
                            Button1(if (first) "Lanjut  →" else "Mulai Sekarang") { if (first) { page = "on2" } else { finish() } }
                        }
                    }
                    else -> Column(Modifier.fillMaxSize()) {
                        val title = mapOf("home" to "Corevia", "storage" to "Penyimpanan", "temp" to "Suhu & Baterai", "cpu" to "CPU & RAM",
                            "apps" to "Keamanan", "history" to "Riwayat", "device" to "Perangkat", "set" to "Setelan")[page]!!
                        Column(Modifier.padding(20.dp, 12.dp)) {
                            if (page in listOf("storage", "temp", "cpu")) T("‹ Kembali", 17, Purple, m = Modifier.tap { page = "home" })
                            T(title, 34, bold = true)
                        }
                        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
                            Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
                            when (page) {
                                "apps" -> Apps()
                                "home" -> {
                                    Box(Modifier.tap { page = "storage" }) { Ring(usedPct, 200, Purple, "Penyimpanan\nTerpakai") }
                                    Box1(Modifier.tap { page = "storage" }) { Line(Icons.Outlined.Storage, "${gb(used)} / ${gb(s.total)}", "›") { page = "storage" } }
                                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Box1(Modifier.weight(1f).tap { page = "temp" }) { Ic(Icons.Outlined.Thermostat, Red, 30); T("${s.temp}°C", 18, bold = true); T("Suhu", 12, Muted) }
                                        Box1(Modifier.weight(1f).tap { page = "temp" }) { Ic(Icons.Outlined.BatteryChargingFull, Green, 30); T("${s.level}%", 18, bold = true); T("Baterai", 12, Muted) }
                                    }
                                    Box1(Modifier.tap { page = "cpu" }) { Row { T("Penggunaan CPU", m = Modifier.weight(1f)); T(cpuText, bold = true) }; Graph(cpu, Purple) }
                                    Box1(Modifier.tap { page = "apps" }) { Line(Icons.Outlined.Security, "Periksa aplikasi", "›") { page = "apps" } }
                                    Box1 {
                                        T("Ringkasan", 20, bold = true)
                                        val up = android.os.SystemClock.elapsedRealtime() / 60000
                                        Line(Icons.Outlined.Timer, "Waktu aktif", "${up / 60} j ${up % 60} m")
                                        Line(Icons.Outlined.Memory, "RAM tersedia", gb(s.ramFree))
                                        Line(Icons.Outlined.PhoneAndroid, "Layar", resources.displayMetrics.let { "${it.widthPixels} × ${it.heightPixels}" })
                                        Line(Icons.Outlined.Speed, "Inti CPU", "${Runtime.getRuntime().availableProcessors()}")
                                        Line(Icons.Outlined.Android, "Patch keamanan", Build.VERSION.SECURITY_PATCH)
                                    }
                                }
                                "storage" -> {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Ring(usedPct, 160, Yellow)
                                        Column(Modifier.padding(start = 24.dp)) {
                                            listOf("Terpakai" to used, "Tersedia" to s.free, "Total" to s.total).forEach { T(it.first, 12, Muted); T(gb(it.second), 16, bold = true, m = Modifier.padding(bottom = 10.dp)) }
                                        }
                                    }
                                    T("Rincian Penyimpanan", 16, bold = true, m = Modifier.fillMaxWidth())
                                    val p = parts
                                    if (p == null) Button1("Izinkan akses penggunaan") { startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
                                    else Box1 {
                                        Line(Icons.Outlined.Apps, "Aplikasi", gb(p[0])); Line(Icons.Outlined.Image, "Foto & Video", gb(p[1]))
                                        Line(Icons.Outlined.MusicNote, "Audio", gb(p[2])); Line(Icons.Outlined.Folder, "Lainnya", gb((used - p.sum()).coerceAtLeast(0)))
                                    }
                                    Box1 { T(if (usedPct < 85) "Ruang penyimpanan masih cukup aman." else "Ruang penyimpanan hampir penuh.") }
                                }
                                "temp" -> {
                                    Box1 { Row { Ic(Icons.Outlined.Thermostat, Green, 40); Column(Modifier.padding(start = 12.dp)) { T("${s.temp}°C", 26, bold = true); T("Suhu Baterai", 12, Muted) } }; Graph(temp, Green, 80) }
                                    Box1 { Row(verticalAlignment = Alignment.CenterVertically) { Ring(s.level, 110, Green); Column(Modifier.padding(start = 20.dp)) { T("Status", color = Muted); T(if (s.charging) "⚡ Mengisi Daya" else "Tidak mengisi") } } }
                                    Box1 { T("Detail Baterai", 16, bold = true); Line(Icons.Outlined.Bolt, "Tegangan", "%.2f V".format(s.volt)); Line(Icons.Outlined.Thermostat, "Suhu", "${s.temp} °C"); Line(Icons.Outlined.FavoriteBorder, "Kesehatan", s.health) }
                                    Box1 { T(if (s.temp < 42) "✓ Suhu perangkat masih dalam batas normal." else "⚠ Suhu perangkat tinggi.", color = if (s.temp < 42) Green else Red) }
                                }
                                "cpu", "history" -> {
                                    Box1 { T(cpuText, 26, bold = true); T("Penggunaan CPU (perkiraan dari frekuensi)", 12, Muted); Graph(cpu, Purple, 80) }
                                    Box1 { T("$ramPct%", 26, bold = true); T("Penggunaan RAM", 12, Muted); Graph(ram, Blue, 80) }
                                    if (page == "history") Box1 { T("${s.temp}°C", 26, bold = true); T("Suhu Baterai", 12, Muted); Graph(temp, Green, 80) }
                                    else Box1 {
                                        T("Informasi Sistem", 16, bold = true)
                                        Line(Icons.Outlined.Memory, "Processor", if (Build.VERSION.SDK_INT >= 31) "${Build.SOC_MANUFACTURER} ${Build.SOC_MODEL}" else Build.HARDWARE)
                                        Line(Icons.Outlined.Speed, "Frekuensi", s.mhz?.let { "%.2f GHz".format(it / 1000f) } ?: "N/A")
                                        Line(Icons.Outlined.DeveloperBoard, "Arsitektur", Build.SUPPORTED_ABIS[0])
                                    }
                                }
                                "device" -> Box1 {
                                    listOf("Nama Perangkat" to "${Build.MANUFACTURER} ${Build.MODEL}", "Android Version" to Build.VERSION.RELEASE,
                                        "Kernel" to System.getProperty("os.version").orEmpty(), "Model" to Build.MODEL,
                                        "Arsitektur" to Build.SUPPORTED_ABIS[0], "Pabrikan" to Build.MANUFACTURER).forEach {
                                        Row(Modifier.padding(vertical = 10.dp)) { Ic(Icons.Outlined.PhoneAndroid, Muted); Column(Modifier.padding(start = 12.dp)) { T(it.first, 12, Muted); T(it.second) } }
                                    }
                                }
                                "set" -> {
                                    Box1 {
                                        Line(Icons.Outlined.DarkMode, "Tema", "Gelap")
                                        Line(Icons.Outlined.Sync, "Update Otomatis", "Setiap $every detik ›") { every = if (every == 1) 2 else if (every == 2) 5 else 1; pref.edit().putInt("every", every).apply() }
                                    }
                                    Box1 { Line(Icons.Outlined.Info, "Versi", "v2.0.0"); Line(Icons.Outlined.Balance, "Lisensi", "MIT License"); Line(Icons.Outlined.FavoriteBorder, "Tentang Corevia", "Monitor perangkat") }
                                    Button1("Keluar Aplikasi") { finishAffinity() }
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                        }
                        Row(Modifier.fillMaxWidth().background(Color(0xF2121214)).padding(vertical = 8.dp)) {
                            listOf(Triple("home", "Beranda", Icons.Outlined.Home), Triple("apps", "Keamanan", Icons.Outlined.Security), Triple("history", "Riwayat", Icons.Outlined.History),
                                Triple("device", "Perangkat", Icons.Outlined.PhoneAndroid), Triple("set", "Setelan", Icons.Outlined.Settings)).forEach { (id, name, icon) ->
                                val c = if (page == id) Purple else Muted
                                Column(Modifier.weight(1f).tap { page = id }, horizontalAlignment = Alignment.CenterHorizontally) { Ic(icon, c); T(name, 11, c) }
                            }
                        }
                    }
                }
            }
        }
    }
}
