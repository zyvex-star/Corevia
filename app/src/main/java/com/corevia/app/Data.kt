package com.corevia.app

import android.app.ActivityManager
import android.app.AppOpsManager
import android.app.usage.StorageStatsManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.*
import android.os.storage.StorageManager
import java.io.File

data class Stats(
    val total: Long = 1, val free: Long = 0, val ramTotal: Long = 1, val ramFree: Long = 0,
    val temp: Float = 0f, val level: Int = 0, val volt: Float = 0f, val charging: Boolean = false,
    val health: String = "-", val cpu: Int? = null, val mhz: Int? = null
)

fun read(c: Context): Stats {
    val fs = StatFs(Environment.getDataDirectory().path)
    val mem = ActivityManager.MemoryInfo()
    (c.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(mem)
    val b = c.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    fun i(k: String) = b?.getIntExtra(k, 0) ?: 0
    fun khz(n: Int, f: String) = runCatching { File("/sys/devices/system/cpu/cpu$n/cpufreq/$f").readText().trim().toLong() }.getOrNull()
    val cores = (0 until Runtime.getRuntime().availableProcessors()).mapNotNull { n ->
        val cur = khz(n, "scaling_cur_freq"); val max = khz(n, "cpuinfo_max_freq")
        if (cur != null && max != null && max > 0) cur to max else null
    }
    return Stats(
        fs.totalBytes, fs.availableBytes, mem.totalMem, mem.availMem,
        i(BatteryManager.EXTRA_TEMPERATURE) / 10f,
        i(BatteryManager.EXTRA_LEVEL) * 100 / i(BatteryManager.EXTRA_SCALE).coerceAtLeast(1),
        i(BatteryManager.EXTRA_VOLTAGE) / 1000f,
        i(BatteryManager.EXTRA_STATUS) == BatteryManager.BATTERY_STATUS_CHARGING,
        when (i(BatteryManager.EXTRA_HEALTH)) { 2 -> "Baik"; 3 -> "Terlalu panas"; 4 -> "Rusak"; 5 -> "Tegangan berlebih"; 7 -> "Dingin"; else -> "Tidak diketahui" },
        if (cores.isEmpty()) null else (cores.sumOf { it.first } * 100 / cores.sumOf { it.second }).toInt(),
        cores.maxOfOrNull { it.first }?.let { (it / 1000).toInt() }
    )
}

fun hasUsageAccess(c: Context): Boolean {
    @Suppress("DEPRECATION")
    val mode = (c.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager)
        .checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.packageName)
    return mode == AppOpsManager.MODE_ALLOWED
}

/** Aplikasi, Foto & Video, Audio (byte). Butuh izin Akses Penggunaan. */
fun breakdown(c: Context): List<Long>? = if (!hasUsageAccess(c)) null else runCatching {
    val m = c.getSystemService(Context.STORAGE_STATS_SERVICE) as StorageStatsManager
    val a = m.queryStatsForUser(StorageManager.UUID_DEFAULT, Process.myUserHandle())
    val e = m.queryExternalStatsForUser(StorageManager.UUID_DEFAULT, Process.myUserHandle())
    listOf(a.appBytes + a.dataBytes, e.imageBytes + e.videoBytes, e.audioBytes)
}.getOrNull()
