# Update Sinau v1.5 · Masa langganan per HP

Diterapkan otomatis oleh GitHub Actions (apply_update.py). Terapkan setelah v1.4.1 (dan update README).

**Langkah sekali di Supabase:** buka SQL Editor → New query, tempel isi `supabase/sinau-online-v1.5.sql`, lalu Run.
File ini tidak mengubah sandi pemilik maupun daftar HP. Jangan jalankan ulang `sinau-online.sql` (baris terakhirnya menimpa sandi pemilik).

Baru:
- Menu Pemilik: saat menyetujui atau memperpanjang, pilih 2 minggu, 1 bulan, Pilih tanggal…, atau Tanpa batas.
  Perpanjang menambah dari akhir masa yang masih berjalan. Masa berakhir pukul 23.59 WIB.
- Kartu HP menampilkan "Berlaku sampai … · habis dalam N hari"; bagian baru "Masa habis" untuk HP yang perlu diperpanjang.
- Notifikasi pemilik saat masa langganan sebuah HP habis hari itu.
- Di HP pengguna: app terkunci otomatis saat masa habis (juga saat offline, memakai jam server terakhir),
  layar "Masa langganan habis" dengan Kode HP, dan terbuka sendiri begitu diperpanjang.
- Pengingat di Beranda 3 hari sebelum habis; sisa masa terlihat di Pengaturan → Akses & versi.
- Izin dicek ulang tiap app dibuka lagi bila cek terakhir lebih dari 3 jam lalu.
- HP yang sudah disetujui sebelum v1.5 menjadi "tanpa batas" sampai pemilik mengatur masanya.

### `app/build.gradle.kts`
```kotlin
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp")
}

// Persetujuan online (Supabase): isi sinau-online.properties di akar repo. Kosong = tanpa gerbang izin.
val online = Properties().apply {
    rootProject.file("sinau-online.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
fun quoted(v: String?): String = "\"" + (v ?: "").trim().replace("\\", "\\\\").replace("\"", "\\\"") + "\""

android {
    signingConfigs {
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }
    namespace = "id.sinau"
    compileSdk = 35
    defaultConfig {
        applicationId = "id.sinau"
        minSdk = 26
        targetSdk = 35
        versionCode = 16
        versionName = "1.5"
        buildConfigField("String", "SUPABASE_URL", quoted(online.getProperty("SUPABASE_URL")))
        buildConfigField("String", "SUPABASE_KEY", quoted(online.getProperty("SUPABASE_ANON_KEY")))
        // Nomor build GitHub Actions (build-N di Releases) untuk pemberitahuan update; 0 = build lokal.
        buildConfigField("int", "BUILD_NUMBER", (System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 0).toString())
        buildConfigField("String", "REPO", "\"Galang6sa/reven-eth\"")
    }
    buildTypes { release { isMinifyEnabled = false } }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    // Ekstraksi teks PDF materi untuk AI (berjalan di HP)
    implementation("com.tom-roush:pdfbox-android:2.0.27.0")
}
```

### `app/src/main/java/id/sinau/system/Online.kt`
```kotlin
package id.sinau.system

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.util.Base64
import androidx.core.app.NotificationCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import id.sinau.BuildConfig
import id.sinau.R
import id.sinau.data.CryptoBox
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.security.SecureRandom
import java.util.UUID
import java.util.concurrent.TimeUnit

/** Satu HP di daftar pemilik. */
data class DeviceRow(
    val id: String,
    val name: String,
    val model: String,
    val version: String,
    val status: String,
    val note: String,
    val created: String,
    val lastSeen: String?,
    /** Akhir masa langganan (ISO), null = tanpa batas. */
    val until: String? = null,
)

/** Galat dari server izin: [network] = tidak terhubung (bukan ditolak). */
class OnlineError(message: String, val network: Boolean = false) : Exception(message)

/**
 * Persetujuan HP lain lewat Supabase. HP baru mengirim permintaan (nama + model), pemilik menyetujui dari menu Pemilik
 * sekaligus mengatur masa langganannya; setelah masa habis app terkunci ("habis") sampai diperpanjang.
 * Tanpa konfigurasi (sinau-online.properties kosong) semua fitur ini mati dan app terbuka seperti biasa.
 */
object Online {
    /** Status yang dipakai gerbang. */
    sealed interface Gate {
        data object Open : Gate
        data class Locked(val status: String, val note: String = "", val error: String? = null) : Gate
    }

    private const val GRACE_MS = 14L * 24 * 60 * 60_000
    private const val PREFS = "sinau_online"
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    val enabled: Boolean
        get() = BuildConfig.SUPABASE_URL.startsWith("https://") && BuildConfig.SUPABASE_KEY.isNotBlank()

    private val _gate = MutableStateFlow<Gate>(Gate.Open)
    val gate: StateFlow<Gate> = _gate

    private val _until = MutableStateFlow<Long?>(null)
    /** Akhir masa langganan HP ini (epoch ms), null = tanpa batas / belum diatur pemilik. */
    val until: StateFlow<Long?> = _until

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun deviceId(ctx: Context): String {
        val p = prefs(ctx)
        p.getString("id", null)?.let { return it }
        val id = UUID.randomUUID().toString()
        p.edit().putString("id", id).apply()
        return id
    }

    /** Rahasia perangkat (hanya HP ini yang tahu); server menyimpan hash-nya. */
    private fun deviceKey(ctx: Context): String {
        val p = prefs(ctx)
        p.getString("kunci", null)?.let { return it }
        val b = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val k = b.joinToString("") { "%02x".format(it) }
        p.edit().putString("kunci", k).apply()
        return k
    }

    fun shortCode(ctx: Context) = deviceId(ctx).replace("-", "").take(8).uppercase()
    fun deviceModel() = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}".take(60)
    fun savedName(ctx: Context): String = prefs(ctx).getString("nama", "").orEmpty()
    fun requested(ctx: Context): Boolean = prefs(ctx).getBoolean("diminta", false)

    // ---------- gerbang ----------

    /** Jam menurut server (jam HP + selisih yang dicatat saat cek izin terakhir), supaya jam HP yang meleset tidak mengubah masa. */
    fun nowMs(ctx: Context): Long = System.currentTimeMillis() + prefs(ctx).getLong("selisih", 0L)

    /** Hitung gerbang dari status terakhir yang tersimpan (tanpa internet). Dipanggil saat app mulai dan saat app dibuka lagi. */
    fun init(ctx: Context) {
        if (!enabled) {
            _gate.value = Gate.Open
            return
        }
        val p = prefs(ctx)
        val status = p.getString("status", null)
        val lastOk = p.getLong("ok", 0L)
        val until = p.getLong("sampai", 0L).takeIf { it > 0 }
        _until.value = until
        _gate.value = when {
            isOwner(ctx) -> Gate.Open
            status == "disetujui" && until != null && nowMs(ctx) >= until -> Gate.Locked("habis")
            status == "disetujui" && System.currentTimeMillis() - lastOk < GRACE_MS -> Gate.Open
            status == "disetujui" -> Gate.Locked("kedaluwarsa")
            else -> Gate.Locked(status ?: "baru", p.getString("catatan", "").orEmpty())
        }
    }

    private fun store(ctx: Context, status: String, note: String, until: Long? = null, serverNow: Long? = null) {
        val e = prefs(ctx).edit().putString("status", status).putString("catatan", note)
            .putLong("cek", System.currentTimeMillis())
        if (status == "disetujui") e.putLong("ok", System.currentTimeMillis())
        if (until != null) e.putLong("sampai", until) else e.remove("sampai")
        if (serverNow != null) e.putLong("selisih", serverNow - System.currentTimeMillis())
        e.apply()
        init(ctx)
    }

    /** Lapor ke server bila cek terakhir sudah lebih dari [maxAgeMs] lalu (dipanggil saat app dibuka lagi). */
    suspend fun refreshIfStale(ctx: Context, maxAgeMs: Long = 3 * 60 * 60_000L) {
        if (!enabled) return
        init(ctx)
        if (System.currentTimeMillis() - prefs(ctx).getLong("cek", 0L) >= maxAgeMs) refresh(ctx)
    }

    private fun isoMs(s: String?): Long? =
        s?.let { runCatching { java.time.OffsetDateTime.parse(it).toInstant().toEpochMilli() }.getOrNull() }

    /**
     * Kirim permintaan / lapor status ke server. [name] kosong = pakai nama yang tersimpan.
     * Gagal jaringan: gerbang tidak diubah (HP yang sudah disetujui tetap terbuka selama masa tenggang).
     */
    suspend fun refresh(ctx: Context, name: String? = null): Result<String> {
        if (!enabled) return Result.success("disetujui")
        val p = prefs(ctx)
        val nama = (name ?: savedName(ctx)).trim().take(60)
        if (name != null) p.edit().putString("nama", nama).putBoolean("diminta", true).apply()
        if (!requested(ctx) && !isOwner(ctx)) return Result.success(p.getString("status", "baru") ?: "baru")
        return runCatching {
            val r = rpc("sinau_daftar", buildJsonObject {
                put("p_id", deviceId(ctx))
                put("p_kunci", deviceKey(ctx))
                put("p_nama", nama)
                put("p_model", deviceModel())
                put("p_versi", "${appVersion(ctx)} b${BuildConfig.BUILD_NUMBER}")
            }) as? JsonObject ?: throw OnlineError("Jawaban server tidak dikenal")
            fun s(k: String) = (r[k] as? JsonPrimitive)?.contentOrNull
            val status = s("status") ?: "menunggu"
            store(ctx, status, s("catatan").orEmpty(), isoMs(s("sampai")), isoMs(s("sekarang")))
            status
        }.onFailure { e ->
            val cur = _gate.value
            if (cur is Gate.Locked) _gate.value = cur.copy(error = e.message ?: "Gagal terhubung")
        }
    }

    private fun appVersion(ctx: Context): String =
        runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "?"

    // ---------- pemilik ----------

    fun isOwner(ctx: Context): Boolean = prefs(ctx).getString("sandi", null) != null

    private fun ownerPass(ctx: Context): String? = prefs(ctx).getString("sandi", null)?.let { enc ->
        runCatching { String(CryptoBox.decrypt(Base64.decode(enc, Base64.NO_WRAP))) }.getOrNull()
    }

    /** Masuk sebagai pemilik: sandi dicek di server, lalu disimpan terenkripsi dan HP ini otomatis disetujui. */
    suspend fun ownerLogin(ctx: Context, pass: String): Result<Unit> = runCatching {
        val ok = rpc("sinau_cek_pemilik", buildJsonObject { put("p_sandi", pass) })
        if ((ok as? JsonPrimitive)?.booleanOrNull != true) throw OnlineError("Sandi pemilik salah (atau belum diganti di Supabase).")
        prefs(ctx).edit()
            .putString("sandi", Base64.encodeToString(CryptoBox.encrypt(pass.toByteArray()), Base64.NO_WRAP))
            .putBoolean("diminta", true)
            .apply { if (savedName(ctx).isBlank()) putString("nama", "Pemilik") }
            .apply()
        refresh(ctx)
        runCatching { rpc("sinau_atur", ownerBody(ctx, deviceId(ctx), "disetujui", "Pemilik")) }
        store(ctx, "disetujui", "Pemilik")
        OwnerWorker.schedule(ctx)
    }

    fun ownerLogout(ctx: Context) {
        prefs(ctx).edit().remove("sandi").apply()
        OwnerWorker.cancel(ctx)
        init(ctx)
    }

    private fun ownerBody(ctx: Context, id: String, status: String, note: String?) = buildJsonObject {
        put("p_sandi", ownerPass(ctx) ?: throw OnlineError("Belum masuk sebagai pemilik"))
        put("p_id", id)
        put("p_status", status)
        if (note != null) put("p_catatan", note) else put("p_catatan", JsonNull)
    }

    suspend fun devices(ctx: Context): List<DeviceRow> {
        val pass = ownerPass(ctx) ?: throw OnlineError("Belum masuk sebagai pemilik")
        val arr = rpc("sinau_daftar_perangkat", buildJsonObject { put("p_sandi", pass) }) as? JsonArray ?: return emptyList()
        return arr.mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            fun s(k: String) = (o[k] as? JsonPrimitive)?.contentOrNull
            DeviceRow(
                s("id") ?: return@mapNotNull null, s("nama").orEmpty(), s("model").orEmpty(), s("versi").orEmpty(),
                s("status") ?: "menunggu", s("catatan").orEmpty(), s("dibuat").orEmpty(), s("terakhir"), s("sampai"),
            )
        }
    }

    /** status: disetujui | ditolak | dicabut | menunggu | hapus (masa langganan tidak berubah; pakai [setPlan]). */
    suspend fun setStatus(ctx: Context, id: String, status: String, note: String? = null) {
        val ok = rpc("sinau_atur", ownerBody(ctx, id, status, note))
        if ((ok as? JsonPrimitive)?.booleanOrNull != true) throw OnlineError("Perangkat tidak ditemukan")
    }

    /**
     * Setujui HP sekaligus atur masa langganannya. [days] > 0 menambah dari akhir masa yang masih berjalan;
     * [date] (yyyy-MM-dd) = berlaku sampai akhir tanggal itu; keduanya kosong = tanpa batas. Masa berakhir 23.59 WIB.
     */
    suspend fun setPlan(ctx: Context, id: String, days: Int?, date: String?) {
        val ok = rpc("sinau_masa", buildJsonObject {
            put("p_sandi", ownerPass(ctx) ?: throw OnlineError("Belum masuk sebagai pemilik"))
            put("p_id", id)
            if (days != null && days > 0) put("p_hari", days) else put("p_hari", JsonNull)
            if (date != null) put("p_tanggal", date) else put("p_tanggal", JsonNull)
        })
        if ((ok as? JsonPrimitive)?.booleanOrNull != true) throw OnlineError("Perangkat tidak ditemukan")
    }

    // ---------- HTTP ----------

    private suspend fun rpc(fn: String, body: JsonObject): JsonElement = withContext(Dispatchers.IO) {
        val key = BuildConfig.SUPABASE_KEY.trim()
        val req = Request.Builder()
            .url(BuildConfig.SUPABASE_URL.trim().trimEnd('/') + "/rest/v1/rpc/" + fn)
            .header("apikey", key)
            .apply { if (key.startsWith("eyJ")) header("Authorization", "Bearer $key") }
            .header("Content-Type", "application/json")
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .build()
        try {
            http.newCall(req).execute().use { r ->
                val text = r.body?.string().orEmpty()
                if (!r.isSuccessful) {
                    val msg = runCatching { (json.parseToJsonElement(text) as? JsonObject)?.get("message")?.jsonPrimitive?.contentOrNull }
                        .getOrNull()
                    throw OnlineError(
                        when {
                            msg != null -> msg
                            r.code == 404 && fn == "sinau_masa" -> "Fitur masa langganan belum dipasang (jalankan supabase/sinau-online-v1.5.sql)."
                            r.code == 404 -> "Fungsi izin belum dipasang di Supabase (jalankan supabase/sinau-online.sql)."
                            r.code == 401 -> "Key Supabase ditolak."
                            else -> "Server izin error ${r.code}"
                        }
                    )
                }
                if (text.isBlank()) JsonNull else json.parseToJsonElement(text)
            }
        } catch (e: IOException) {
            throw OnlineError("Tidak bisa terhubung ke server izin. Cek internet.", network = true)
        }
    }
}

/** Di HP pemilik: cek permintaan baru tiap jam dan beri notifikasi. */
class OwnerWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    companion object {
        private const val WORK = "pemilik_cek"

        fun schedule(ctx: Context) {
            if (!Online.enabled || !Online.isOwner(ctx)) return
            WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(
                WORK, ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<OwnerWorker>(1, TimeUnit.HOURS)
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                    .build(),
            )
        }

        fun cancel(ctx: Context) = WorkManager.getInstance(ctx).cancelUniqueWork(WORK)
    }

    override suspend fun doWork(): Result {
        val ctx = applicationContext
        if (!Online.isOwner(ctx)) return Result.success()
        val list = runCatching { Online.devices(ctx) }.getOrElse { return Result.retry() }
        val pending = list.filter { it.status == "menunggu" }
        val p = ctx.getSharedPreferences("sinau_online", Context.MODE_PRIVATE)
        val seen = p.getStringSet("dilihat", emptySet()).orEmpty()
        val fresh = pending.filter { it.id !in seen }
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel("pemilik_v1") == null) {
            nm.createNotificationChannel(NotificationChannel("pemilik_v1", "Permintaan izin HP", NotificationManager.IMPORTANCE_DEFAULT))
        }
        // Masa langganan yang habis dalam 24 jam (sekali per HP per tanggal habis).
        val now = Online.nowMs(ctx)
        val warned = p.getStringSet("diingatkan", emptySet()).orEmpty()
        val ending = list.filter { d ->
            val end = d.until?.let { runCatching { java.time.OffsetDateTime.parse(it).toInstant().toEpochMilli() }.getOrNull() }
            d.status == "disetujui" && end != null && end - now in 0..24 * 60 * 60_000L && "${d.id}|${d.until}" !in warned
        }
        if (ending.isNotEmpty()) {
            val n = NotificationCompat.Builder(ctx, "pemilik_v1")
                .setSmallIcon(R.drawable.ic_stat_blek)
                .setContentTitle(if (ending.size == 1) "1 langganan habis hari ini" else "${ending.size} langganan habis hari ini")
                .setContentText(ending.joinToString(", ") { it.name.ifBlank { it.model } })
                .setAutoCancel(true)
                .setContentIntent(Launch.pending(ctx, "pemilik", 884_003))
                .build()
            runCatching { nm.notify(884_004, n) }
            p.edit().putStringSet("diingatkan", (warned + ending.map { "${it.id}|${it.until}" }).toList().takeLast(200).toSet()).apply()
        }
        if (fresh.isNotEmpty()) {
            val n = NotificationCompat.Builder(ctx, "pemilik_v1")
                .setSmallIcon(R.drawable.ic_stat_blek)
                .setContentTitle(if (fresh.size == 1) "1 HP minta izin memakai Sinau" else "${fresh.size} HP minta izin memakai Sinau")
                .setContentText(fresh.joinToString(", ") { it.name.ifBlank { it.model } })
                .setAutoCancel(true)
                .setContentIntent(Launch.pending(ctx, "pemilik", 884_001))
                .build()
            runCatching { nm.notify(884_002, n) }
            p.edit().putStringSet("dilihat", seen + fresh.map { it.id }).apply()
        }
        return Result.success()
    }
}

/** Pemberitahuan versi baru dari GitHub Releases (rilis "build-N" hasil GitHub Actions). */
object Updates {
    data class Release(val number: Int, val page: String, val apk: String?)

    private val _latest = MutableStateFlow<Release?>(null)
    val latest: StateFlow<Release?> = _latest
    private val _skipped = MutableStateFlow(0)
    /** Nomor build yang disembunyikan pengguna ("Nanti"). */
    val skipped: StateFlow<Int> = _skipped
    private val http = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(20, TimeUnit.SECONDS).build()
    private val json = Json { ignoreUnknownKeys = true }

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences("sinau_update", Context.MODE_PRIVATE)

    fun init(ctx: Context) {
        _skipped.value = prefs(ctx).getInt("lewati", 0)
    }

    /** Build lebih baru dari yang terpasang (null bila tidak ada / sudah disembunyikan / build lokal). */
    fun available(r: Release?, skipped: Int): Release? =
        r?.takeIf { BuildConfig.BUILD_NUMBER > 0 && it.number > BuildConfig.BUILD_NUMBER && it.number > skipped }

    fun dismiss(ctx: Context, r: Release) {
        prefs(ctx).edit().putInt("lewati", r.number).apply()
        _skipped.value = r.number
    }

    /** Cek paling sering tiap 12 jam (batas API GitHub tanpa login 60 permintaan/jam). */
    suspend fun check(ctx: Context, force: Boolean = false) {
        val p = prefs(ctx)
        val cached = p.getString("rilis", null)
        if (_latest.value == null && cached != null) {
            _latest.value = runCatching { parse(json.parseToJsonElement(cached).jsonObject) }.getOrNull()
        }
        if (!force && System.currentTimeMillis() - p.getLong("cek", 0L) < 12 * 60 * 60_000L) return
        withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url("https://api.github.com/repos/${BuildConfig.REPO}/releases/latest")
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "Sinau-Android")
                    .build()
                http.newCall(req).execute().use { r ->
                    if (!r.isSuccessful) return@use
                    val text = r.body?.string().orEmpty()
                    val rel = parse(json.parseToJsonElement(text).jsonObject) ?: return@use
                    p.edit().putString("rilis", text.take(20_000)).putLong("cek", System.currentTimeMillis()).apply()
                    _latest.value = rel
                }
            }
        }
    }

    private fun parse(o: JsonObject): Release? {
        val tag = (o["tag_name"] as? JsonPrimitive)?.contentOrNull ?: return null
        val n = tag.removePrefix("build-").toIntOrNull() ?: return null
        val page = (o["html_url"] as? JsonPrimitive)?.contentOrNull ?: "https://github.com/${BuildConfig.REPO}/releases/latest"
        val apk = (o["assets"] as? JsonArray)?.mapNotNull { a ->
            (a as? JsonObject)?.get("browser_download_url")?.jsonPrimitive?.contentOrNull
        }?.firstOrNull { it.endsWith(".apk") }
        return Release(n, page, apk)
    }
}
```

### `app/src/main/java/id/sinau/ui/AccessScreens.kt`
```kotlin
package id.sinau.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.system.DeviceRow
import id.sinau.system.Online
import id.sinau.system.Updates
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.OffsetDateTime
import java.time.ZonedDateTime

@Composable
private fun Box1(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    secret: Boolean = false,
) {
    BasicTextField(
        value = value, onValueChange = onChange, singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = Tok.Ink),
        cursorBrush = SolidColor(Tok.Ink),
        visualTransformation = if (secret) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = if (secret) KeyboardType.Password else KeyboardType.Text),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Tok.Surface).padding(16.dp),
        decorationBox = { inner ->
            Box {
                if (value.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = Tok.Ink3)
                inner()
            }
        },
    )
}

private fun codeOf(id: String) = id.replace("-", "").take(8).uppercase().let { "${it.take(4)}-${it.drop(4)}" }

private val dMMMy = java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy", idLocale)
private const val DAY_MS = 24L * 60 * 60_000

/** "20 Des 2026" (masa langganan selalu berakhir 23.59 WIB). */
private fun untilLabel(ms: Long): String = at(ms).format(dMMMy)

/** "habis hari ini" / "habis besok" / "habis dalam 5 hari" / "sudah habis". */
private fun endsIn(ms: Long, nowMs: Long): String {
    if (ms <= nowMs) return "sudah habis"
    return when (val days = java.time.temporal.ChronoUnit.DAYS.between(at(nowMs).toLocalDate(), at(ms).toLocalDate())) {
        0L -> "habis hari ini"
        1L -> "habis besok"
        else -> "habis dalam $days hari"
    }
}

// =====================================================================
// Gerbang izin (HP yang belum disetujui pemilik)
// =====================================================================

@Composable
fun GateScreen(g: Online.Gate.Locked) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by rememberSaveable { mutableStateOf(Online.savedName(ctx)) }
    var busy by remember { mutableStateOf(false) }
    var owner by remember { mutableStateOf(false) }
    val code = remember { codeOf(Online.deviceId(ctx)) }
    val until by Online.until.collectAsStateWithLifecycle()

    // Sambil menunggu, cek berkala; layar terbuka sendiri begitu disetujui / diperpanjang.
    LaunchedEffect(g.status) {
        if (g.status == "menunggu" || g.status == "kedaluwarsa" || g.status == "habis") {
            while (true) {
                Online.refresh(ctx)
                delay(if (g.status == "habis") 60_000 else 20_000)
            }
        }
    }
    if (owner) OwnerLoginDialog(onDismiss = { owner = false }, onDone = { owner = false })

    val (pose, title, body) = when (g.status) {
        "menunggu" -> Triple(
            Pose.Tidur, "Menunggu persetujuan",
            "Permintaan sudah terkirim ke pemilik. Halaman ini terbuka sendiri setelah HP ini disetujui.",
        )
        "ditolak" -> Triple(Pose.Panik, "Permintaan ditolak", "Pemilik belum mengizinkan HP ini. Hubungi pemilik kalau ini keliru.")
        "dicabut" -> Triple(Pose.Panik, "Akses HP ini dicabut", "Pemilik mencabut izin HP ini. Hubungi pemilik kalau ini keliru.")
        "habis" -> Triple(
            Pose.Mikir, "Masa langganan habis",
            "Masa langganan HP ini berakhir" + (until?.let { " ${untilLabel(it)}" } ?: "") +
                ". Perpanjang ke pemilik dan sebutkan Kode HP di bawah. Data kamu tetap aman di HP ini; " +
                "halaman ini terbuka sendiri setelah diperpanjang.",
        )
        "kedaluwarsa" -> Triple(
            Pose.Mikir, "Perlu cek izin lagi",
            "Sudah lebih dari 14 hari HP ini tidak mengecek izin. Sambungkan internet, lalu cek lagi.",
        )
        else -> Triple(
            Pose.Normal, "Minta izin pemilik",
            "Sinau dibagikan terbatas. Tulis namamu supaya pemilik mengenali HP ini, lalu kirim permintaan.",
        )
    }

    Column(
        Modifier.fillMaxSize().background(Tok.Paper).statusBarsPadding().navigationBarsPadding().imePadding()
            .verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(32.dp))
        Blek(pose, 132.dp)
        Spacer(Modifier.height(20.dp))
        Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(body, style = MaterialTheme.typography.bodyLarge, color = Tok.Ink2, textAlign = TextAlign.Center)
        if (g.note.isNotBlank() && g.status in setOf("ditolak", "dicabut")) {
            Spacer(Modifier.height(10.dp))
            Text("Catatan pemilik: ${g.note}", style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(20.dp))
        FlatCard {
            Text("Kode HP", style = MaterialTheme.typography.labelLarge, color = Tok.Ink3)
            Text(code, style = MaterialTheme.typography.headlineSmall)
            Text(Online.deviceModel(), style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
            Spacer(Modifier.height(6.dp))
            Text("Sebutkan kode ini ke pemilik supaya mudah dicari.", style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
        }
        Spacer(Modifier.height(16.dp))
        if (g.status == "baru") {
            Box1(name, { name = it.take(60) }, "Nama kamu, mis. Rina 1 D4 IT A")
            Spacer(Modifier.height(12.dp))
            PillButton(
                if (busy) "Mengirim…" else "Kirim permintaan", large = true, modifier = Modifier.fillMaxWidth(),
                onClick = {
                    if (!busy && name.isNotBlank()) scope.launch {
                        busy = true
                        Online.refresh(ctx, name)
                        busy = false
                    }
                },
            )
        } else {
            PillButton(
                if (busy) "Mengecek…" else "Cek lagi", icon = Icons.Rounded.Refresh, large = true, modifier = Modifier.fillMaxWidth(),
                onClick = {
                    if (!busy) scope.launch {
                        busy = true
                        Online.refresh(ctx)
                        busy = false
                    }
                },
            )
        }
        g.error?.let {
            Spacer(Modifier.height(10.dp))
            Text(it, style = MaterialTheme.typography.bodyMedium, color = Tok.PinkInk, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(24.dp))
        Text(
            "Aku pemilik app ini", style = MaterialTheme.typography.labelLarge, color = Tok.Ink2,
            modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { owner = true }.padding(10.dp),
        )
    }
}

@Composable
fun OwnerLoginDialog(onDismiss: () -> Unit, onDone: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var pass by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Tok.Paper,
        title = { Text("Masuk sebagai pemilik", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Pakai sandi pemilik yang kamu tulis di SQL Supabase.", style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
                Box1(pass, { pass = it }, "Sandi pemilik", secret = true)
                err?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Tok.PinkInk) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (!busy && pass.isNotBlank()) {
                    busy = true
                    scope.launch {
                        val res = Online.ownerLogin(ctx, pass)
                        if (res.isSuccess) onDone() else err = res.exceptionOrNull()?.message ?: "Gagal"
                        busy = false
                    }
                }
            }) { Text(if (busy) "Mengecek…" else "Masuk", color = Tok.Ink) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal", color = Tok.Ink2) } },
    )
}

// =====================================================================
// Menu Pemilik: kelola izin HP
// =====================================================================

private fun isoMs(s: String?): Long? = s?.let { runCatching { OffsetDateTime.parse(it).toInstant().toEpochMilli() }.getOrNull() }

@Composable
fun OwnerScreen(vm: AppViewModel, nav: Nav) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val now by vm.now.collectAsStateWithLifecycle()
    var list by remember { mutableStateOf<List<DeviceRow>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf<Pair<DeviceRow, String>?>(null) }
    /** HP yang sedang dipilihkan paketnya; true = perpanjang (lanjut dari masa yang berjalan). */
    var planFor by remember { mutableStateOf<Pair<DeviceRow, Boolean>?>(null) }
    var leave by remember { mutableStateOf(false) }
    val me = remember { Online.deviceId(ctx) }

    fun load() {
        scope.launch {
            busy = true
            runCatching { Online.devices(ctx) }.onSuccess {
                list = it
                error = null
            }.onFailure { error = it.message }
            busy = false
        }
    }
    fun act(d: DeviceRow, status: String) {
        scope.launch {
            runCatching { Online.setStatus(ctx, d.id, status) }
                .onSuccess {
                    vm.message.value = when (status) {
                        "disetujui" -> "${d.name.ifBlank { d.model }} disetujui."
                        "ditolak" -> "Permintaan ditolak."
                        "dicabut" -> "Izin dicabut."
                        else -> "Dihapus."
                    }
                }
                .onFailure { vm.message.value = it.message }
            load()
        }
    }
    fun plan(d: DeviceRow, days: Int?, date: java.time.LocalDate?) {
        scope.launch {
            runCatching { Online.setPlan(ctx, d.id, days, date?.toString()) }
                .onSuccess {
                    vm.message.value = "${d.name.ifBlank { d.model }}: " + when {
                        days != null -> "+$days hari."
                        date != null -> "berlaku sampai ${dateLabel(date)} ${date.year}."
                        else -> "tanpa batas."
                    }
                }
                .onFailure { vm.message.value = it.message }
            load()
        }
    }
    LaunchedEffect(Unit) { load() }
    val nowMs = remember(now) { Online.nowMs(ctx) }

    planFor?.let { (d, renew) ->
        PlanDialog(d, renew, nowMs, onDismiss = { planFor = null }) { days, date ->
            planFor = null
            plan(d, days, date)
        }
    }

    confirm?.let { (d, status) ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            containerColor = Tok.Paper,
            title = {
                Text(
                    when (status) {
                        "ditolak" -> "Tolak HP ini?"
                        "dicabut" -> "Cabut izin HP ini?"
                        else -> "Hapus dari daftar?"
                    },
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                Text(
                    "${d.name.ifBlank { "Tanpa nama" }} · ${d.model} · ${codeOf(d.id)}\n\n" + when (status) {
                        "dicabut" -> "App di HP itu terkunci saat berikutnya terhubung internet."
                        "hapus" -> "Kalau HP itu meminta lagi, ia muncul sebagai permintaan baru."
                        else -> "HP itu tidak bisa memakai Sinau."
                    },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    act(d, status)
                    confirm = null
                }) { Text("Ya", color = Tok.Ink) }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Batal", color = Tok.Ink2) } },
        )
    }
    if (leave) {
        AlertDialog(
            onDismissRequest = { leave = false },
            containerColor = Tok.Paper,
            title = { Text("Keluar dari mode pemilik?", style = MaterialTheme.typography.titleLarge) },
            text = { Text("Sandi pemilik dihapus dari HP ini. HP ini tetap bisa memakai Sinau selama izinnya masih disetujui.") },
            confirmButton = {
                TextButton(onClick = {
                    leave = false
                    Online.ownerLogout(ctx)
                    nav.pop()
                }) { Text("Keluar", color = Tok.Ink) }
            },
            dismissButton = { TextButton(onClick = { leave = false }) { Text("Batal", color = Tok.Ink2) } },
        )
    }

    val all = list.orEmpty()
    val pending = all.filter { it.status == "menunggu" }
    val approvedAll = all.filter { it.status == "disetujui" }
    val ended = approvedAll.filter { d -> isoMs(d.until)?.let { it <= nowMs } == true }
    // Yang paling dekat habis di atas; tanpa batas di bawah.
    val approved = (approvedAll - ended.toSet()).sortedBy { isoMs(it.until) ?: Long.MAX_VALUE }
    val blocked = all.filter { it.status == "ditolak" || it.status == "dicabut" }

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", nav.pop)
                Spacer(Modifier.weight(1f))
                CircleIconButton(Icons.Rounded.Refresh, "Muat ulang", { load() })
            }
        }
        item { ScreenTitle("Pemilik", "Izin & masa langganan HP lain") }
        error?.let { e -> item { MascotNote(e, Pose.Panik, Tok.PinkSoft) } }
        if (list == null && busy) item { Text("Memuat…", style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2) }
        if (list != null && all.isEmpty()) item { MascotNote("Belum ada HP yang meminta izin.", Pose.Tidur) }

        if (pending.isNotEmpty()) {
            item { SectionTitle("Menunggu", pending.size.toString()) }
            items(pending, key = { it.id }) { d ->
                DeviceCard(d, me, now, nowMs) {
                    PillButton("Setujui", onClick = { planFor = d to false })
                    PillButton("Tolak", container = Tok.Card, content = Tok.Ink, onClick = { confirm = d to "ditolak" })
                }
            }
        }
        if (ended.isNotEmpty()) {
            item { SectionTitle("Masa habis", ended.size.toString()) }
            items(ended, key = { it.id }) { d ->
                DeviceCard(d, me, now, nowMs) {
                    PillButton("Perpanjang", onClick = { planFor = d to true })
                    PillButton("Cabut izin", container = Tok.Card, content = Tok.Ink, onClick = { confirm = d to "dicabut" })
                }
            }
        }
        if (approved.isNotEmpty()) {
            item { SectionTitle("Disetujui", approved.size.toString()) }
            items(approved, key = { it.id }) { d ->
                DeviceCard(d, me, now, nowMs) {
                    if (d.id != me) {
                        PillButton("Perpanjang", onClick = { planFor = d to true })
                        PillButton("Cabut izin", container = Tok.Card, content = Tok.Ink, onClick = { confirm = d to "dicabut" })
                    }
                }
            }
        }
        if (blocked.isNotEmpty()) {
            item { SectionTitle("Ditolak & dicabut", blocked.size.toString()) }
            items(blocked, key = { it.id }) { d ->
                DeviceCard(d, me, now, nowMs) {
                    PillButton("Izinkan", onClick = { planFor = d to false })
                    PillButton("Hapus", container = Tok.Card, content = Tok.Ink, onClick = { confirm = d to "hapus" })
                }
            }
        }
        item {
            Spacer(Modifier.height(8.dp))
            Text(
                "Masa langganan berakhir pukul 23.59 WIB pada tanggalnya, lalu app di HP itu terkunci sampai diperpanjang. " +
                    "Perpanjang menambah dari akhir masa yang masih berjalan. Tanpa internet, HP yang disetujui tetap terbuka " +
                    "sampai 14 hari sejak cek izin terakhir (tetap terkunci begitu masanya habis).",
                style = MaterialTheme.typography.labelMedium, color = Tok.Ink3,
            )
        }
        item { PillButton("Keluar dari mode pemilik", container = Tok.Surface, content = Tok.Ink, onClick = { leave = true }) }
    }
}

@Composable
private fun DeviceCard(d: DeviceRow, me: String, now: ZonedDateTime, nowMs: Long, actions: @Composable RowScope.() -> Unit) {
    FlatCard(padding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(d.name.ifBlank { "Tanpa nama" }, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            if (d.id == me) Tag("HP ini", Tok.Green, Tok.Ink)
        }
        Text(
            listOf(d.model, codeOf(d.id), d.version).filter { it.isNotBlank() }.joinToString(" · "),
            style = MaterialTheme.typography.bodySmall, color = Tok.Ink2,
        )
        val last = isoMs(d.lastSeen)
        Text(
            listOfNotNull(
                isoMs(d.created)?.let { "minta ${agoText(it, now)}" },
                last?.let { "aktif ${agoText(it, now)}" },
            ).joinToString(" · "),
            style = MaterialTheme.typography.labelMedium, color = Tok.Ink3,
        )
        if (d.status == "disetujui" && d.id != me) {
            val end = isoMs(d.until)
            val soon = end != null && end - nowMs < 3 * DAY_MS
            Spacer(Modifier.height(6.dp))
            Text(
                when {
                    end == null -> "Tanpa batas"
                    end <= nowMs -> "Masa habis ${untilLabel(end)}"
                    else -> "Berlaku sampai ${untilLabel(end)} · ${endsIn(end, nowMs)}"
                },
                style = MaterialTheme.typography.labelLarge, color = if (soon) Tok.PinkInk else Tok.Ink,
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), content = actions)
    }
}

/** Pilih paket saat menyetujui / memperpanjang: 2 minggu, 1 bulan, tanggal tertentu, atau tanpa batas. */
@Composable
private fun PlanDialog(
    d: DeviceRow,
    renew: Boolean,
    nowMs: Long,
    onDismiss: () -> Unit,
    onPick: (days: Int?, date: java.time.LocalDate?) -> Unit,
) {
    val ctx = LocalContext.current
    // Perpanjang melanjutkan masa yang masih berjalan; selain itu mulai hari ini.
    val cur = isoMs(d.until)?.takeIf { renew && d.status == "disetujui" && it > nowMs }
    val baseDay = at(cur ?: nowMs).toLocalDate()
    fun preview(days: Long) = baseDay.plusDays(days).let { "${dateLabel(it)} ${it.year}" }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Tok.Paper,
        title = {
            Text(
                (if (renew) "Perpanjang " else "Setujui ") + d.name.ifBlank { d.model },
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (cur != null) "Masa sekarang sampai ${untilLabel(cur)}. Pilih tambahan:" else "Pilih masa langganan:",
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                )
                PlanRow("2 minggu", "sampai ${preview(14)}") { onPick(14, null) }
                PlanRow("1 bulan", "sampai ${preview(30)}") { onPick(30, null) }
                PlanRow("Pilih tanggal…", "berlaku sampai akhir tanggal yang dipilih") {
                    val start = baseDay.plusDays(1)
                    android.app.DatePickerDialog(
                        ctx, { _, y, m, dd -> onPick(null, java.time.LocalDate.of(y, m + 1, dd)) },
                        start.year, start.monthValue - 1, start.dayOfMonth,
                    ).apply { datePicker.minDate = nowMs }.show()
                }
                PlanRow("Tanpa batas", "untuk HP sendiri atau teman dekat") { onPick(null, null) }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal", color = Tok.Ink2) } },
    )
}

@Composable
private fun PlanRow(title: String, sub: String, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Tok.Surface).clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(sub, style = MaterialTheme.typography.bodySmall, color = Tok.Ink2)
    }
}

// =====================================================================
// Masa langganan di HP pengguna
// =====================================================================

/** True bila masa langganan HP ini habis dalam 3 hari (kartu pengingat di Beranda). */
fun subscriptionEndingSoon(ctx: android.content.Context, until: Long?): Boolean =
    until != null && Online.enabled && !Online.isOwner(ctx) && until - Online.nowMs(ctx) < 3 * DAY_MS

/** Kartu pengingat di Beranda: masa langganan hampir habis. */
@Composable
fun SubscriptionBanner(until: Long) {
    val ctx = LocalContext.current
    val nowMs = Online.nowMs(ctx)
    FlatCard(color = Tok.PinkSoft) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Langganan ${endsIn(until, nowMs)}", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Berlaku sampai ${untilLabel(until)} pukul 23.59. Perpanjang ke pemilik dengan menyebut Kode HP " +
                        "${codeOf(Online.deviceId(ctx))} supaya Sinau tidak terkunci.",
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                )
            }
            Spacer(Modifier.width(8.dp))
            Blek(Pose.Mikir, 64.dp)
        }
    }
}

// =====================================================================
// Pemberitahuan versi baru
// =====================================================================

/** Kartu "versi baru tersedia" (Beranda). Tidak tampil bila tidak ada update. */
@Composable
fun UpdateBanner() {
    val ctx = LocalContext.current
    val latest by Updates.latest.collectAsStateWithLifecycle()
    val skipped by Updates.skipped.collectAsStateWithLifecycle()
    val r = Updates.available(latest, skipped) ?: return
    FlatCard(color = Tok.Green) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Versi baru tersedia", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Build ${r.number} (kamu memakai build ${id.sinau.BuildConfig.BUILD_NUMBER}). Unduh APK-nya lalu pasang di atas yang lama; data tetap aman.",
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                )
            }
            Spacer(Modifier.width(8.dp))
            Blek(Pose.Senang, 64.dp)
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PillButton("Unduh", icon = Icons.Rounded.Download, onClick = { openUrl(ctx, r.apk ?: r.page) })
            PillButton("Nanti", container = Tok.Card, content = Tok.Ink, onClick = { Updates.dismiss(ctx, r) })
        }
    }
}

/** Kartu Pengaturan: status izin HP ini, mode pemilik, dan versi app. */
@Composable
fun AccessCard(vm: AppViewModel, nav: Nav) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var login by remember { mutableStateOf(false) }
    var isOwner by remember { mutableStateOf(Online.isOwner(ctx)) }
    var checking by remember { mutableStateOf(false) }
    val latest by Updates.latest.collectAsStateWithLifecycle()
    val until by Online.until.collectAsStateWithLifecycle()
    if (login) OwnerLoginDialog(onDismiss = { login = false }, onDone = {
        login = false
        isOwner = true
    })
    FlatCard {
        Text("Akses & versi", style = MaterialTheme.typography.titleMedium)
        val u = until
        Text(
            if (Online.enabled) {
                "Kode HP ini ${codeOf(Online.deviceId(ctx))} · " + when {
                    isOwner -> "pemilik"
                    u != null -> "langganan sampai ${untilLabel(u)} (${endsIn(u, Online.nowMs(ctx))})"
                    else -> "disetujui pemilik"
                }
            } else {
                "Persetujuan HP lain belum aktif. Isi sinau-online.properties di GitHub (lihat supabase/sinau-online.sql) untuk mengaktifkan."
            },
            style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
        )
        val build = id.sinau.BuildConfig.BUILD_NUMBER
        val newest = latest?.number
        Text(
            "Versi ${runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "?"}" +
                (if (build > 0) " · build $build" else " · build lokal") +
                (if (newest != null && build in 1 until newest) " · build $newest tersedia" else ""),
            style = MaterialTheme.typography.labelMedium, color = Tok.Ink3, modifier = Modifier.padding(top = 4.dp),
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (Online.enabled) {
                if (isOwner) PillButton("Kelola izin HP", onClick = { nav.owner() })
                else PillButton("Aku pemilik", container = Tok.Card, content = Tok.Ink, onClick = { login = true })
            }
            PillButton(if (checking) "Mengecek…" else "Cek update", container = Tok.Card, content = Tok.Ink, onClick = {
                if (!checking) scope.launch {
                    checking = true
                    Updates.check(ctx, force = true)
                    checking = false
                    val r = Updates.latest.value
                    vm.message.value = when {
                        r == null -> "Belum bisa mengecek rilis. Coba lagi nanti."
                        build <= 0 -> "Build lokal; rilis terbaru build ${r.number}."
                        r.number > build -> "Build ${r.number} tersedia. Lihat kartu di Beranda."
                        else -> "Sudah versi terbaru."
                    }
                }
            })
        }
    }
}
```

### `app/src/main/java/id/sinau/ui/Root.kt`
```kotlin
package id.sinau.ui

import android.widget.Toast
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import id.sinau.container
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow

sealed interface Route {
    data class CoursePage(val id: Int, val tab: CourseTab) : Route
    data class TaskDetail(val id: Int) : Route
    /** [original] = file asli bila [path] hasil konversi PPT/DOC; [page] mulai dari 0. */
    data class Pdf(val path: String, val title: String, val original: String? = null, val page: Int = 0, val courseId: Int? = null) : Route
    data object Notes : Route
    data object Notifs : Route
    data object Settings : Route
    /** [courseId] terisi = chat khusus matkul itu. */
    data class Ai(val prompt: String?, val courseId: Int? = null, val nonce: Long = System.nanoTime()) : Route
    data class Editor(val noteId: Long?, val courseId: Int?) : Route
    data class ExamPage(val id: Int) : Route
    data object Alarms : Route
    data object Kehadiran : Route
    data object Study : Route
    data object Search : Route
    data object Wrapped : Route
    data class Glossary(val courseId: Int?) : Route
    data class Prep(val examId: Int) : Route
    data class Recorder(val courseId: Int?) : Route
    data object AiLog : Route
    data object Memory : Route
    data object Owner : Route
}

class Nav(private val push: (Route) -> Unit, val pop: () -> Unit) {
    fun course(id: Int, tab: CourseTab = CourseTab.Ringkasan) = push(Route.CoursePage(id, tab))
    fun task(id: Int) = push(Route.TaskDetail(id))
    fun pdf(path: String, title: String, original: String? = null, page: Int = 0, courseId: Int? = null) =
        push(Route.Pdf(path, title, original, page, courseId))
    fun notes() = push(Route.Notes)
    fun notifs() = push(Route.Notifs)
    fun settings() = push(Route.Settings)
    fun ai(prompt: String?, courseId: Int? = null) = push(Route.Ai(prompt, courseId))
    fun editor(noteId: Long?, courseId: Int?) = push(Route.Editor(noteId, courseId))
    fun exam(id: Int) = push(Route.ExamPage(id))
    fun alarms() = push(Route.Alarms)
    fun kehadiran() = push(Route.Kehadiran)
    fun study() = push(Route.Study)
    fun search() = push(Route.Search)
    fun wrapped() = push(Route.Wrapped)
    fun glossary(courseId: Int?) = push(Route.Glossary(courseId))
    fun prep(examId: Int) = push(Route.Prep(examId))
    fun recorder(courseId: Int?) = push(Route.Recorder(courseId))
    fun aiLog() = push(Route.AiLog)
    fun memory() = push(Route.Memory)
    fun owner() = push(Route.Owner)
    /** Buka tab/tujuan lewat jalur deep link yang sama dengan notifikasi & widget ("tugas", "agenda", "materi", "home"). */
    fun open(target: String) { DeepLinks.target.value = target }
}

/** Teks/gambar yang dibagikan dari app lain, menunggu dibuka di chat. */
object SharedIn {
    class Payload(val text: String?, val uris: List<android.net.Uri>)
    val payload = MutableStateFlow<Payload?>(null)
    fun take(): Payload? = payload.value.also { payload.value = null }
}

/** Tujuan yang diminta dari luar app (widget, tile, notifikasi). Diisi oleh MainActivity. */
object DeepLinks {
    val target = MutableStateFlow<String?>(null)
}

@Composable
fun SinauRoot() {
    val ctx = LocalContext.current
    // Gerbang izin pemilik (hanya bila persetujuan online diaktifkan di sinau-online.properties).
    val gate by id.sinau.system.Online.gate.collectAsStateWithLifecycle()
    val onlineScope = rememberCoroutineScope()
    var firstCheck by remember { mutableStateOf(true) }
    // Cek izin saat app dibuka, lalu tiap kali app dibuka lagi bila cek terakhir lebih dari 3 jam lalu.
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        if (id.sinau.system.Online.enabled) {
            val force = firstCheck
            firstCheck = false
            onlineScope.launch {
                if (force) id.sinau.system.Online.refresh(ctx) else id.sinau.system.Online.refreshIfStale(ctx)
            }
        }
        onPauseOrDispose { }
    }
    // Kunci tepat saat masa langganan habis walau app sedang terbuka.
    val until by id.sinau.system.Online.until.collectAsStateWithLifecycle()
    LaunchedEffect(until) {
        val u = until
        if (u != null) {
            val wait = u - id.sinau.system.Online.nowMs(ctx)
            if (wait > 0) delay(wait + 1_000)
            id.sinau.system.Online.init(ctx)
        }
    }
    val g = gate
    if (g is id.sinau.system.Online.Gate.Locked) {
        GateScreen(g)
        return
    }
    val app = ctx.container
    var loggedIn by remember { mutableStateOf(app.cookies.hasSession()) }
    if (!loggedIn) {
        LoginScreen(onLoggedIn = { loggedIn = true })
    } else {
        MainShell(
            onSessionExpired = {
                app.cookies.clear(alsoWebView = false) // sesi CAS tetap ada → masuk ulang otomatis
                loggedIn = false
            },
            onLogout = {
                app.cookies.clear(alsoWebView = true)
                loggedIn = false
            },
        )
    }
}

@Composable
private fun MainShell(onSessionExpired: () -> Unit, onLogout: () -> Unit) {
    val ctx = LocalContext.current
    val vm: AppViewModel = viewModel { AppViewModel(ctx.container.repo, ctx.applicationContext) }
    var tab by rememberSaveable { mutableStateOf(Tab.Beranda) }
    val stack = remember { mutableStateListOf<Route>() }
    val nav = remember { Nav(push = { stack.add(it) }, pop = { if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex) }) }
    val expired by vm.expired.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val link by DeepLinks.target.collectAsStateWithLifecycle()
    val kontrak by vm.kontrakPrompt.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    LaunchedEffect(Unit) { vm.refreshIfStale() }
    // Cek versi baru di GitHub Releases (paling sering 2× sehari).
    LaunchedEffect(Unit) { id.sinau.system.Updates.check(ctx) }
    // Tur perkenalan bersama Blek: sekali setelah login (atau diputar ulang dari Pengaturan).
    LaunchedEffect(Unit) { Tour.checkFirst(ctx) }
    if (Tour.visible) TourDialog(onDone = { Tour.finish(ctx) })
    // Selama app terlihat: tiap 2 menit cek notif ETHOL (kuliah pengganti) dan presensi kuliah yang berjalan.
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                vm.pollNotifs()
                vm.checkPresensi()
                delay(120_000)
            }
        }
    }
    LaunchedEffect(expired) {
        if (expired) { vm.expired.value = false; onSessionExpired() }
    }
    LaunchedEffect(message) {
        message?.let { Toast.makeText(ctx, it, Toast.LENGTH_SHORT).show(); vm.message.value = null }
    }
    LaunchedEffect(link) {
        val l = link
        when {
            l == null -> {}
            l == "capture" -> nav.editor(null, vm.currentCourseId())
            l == "notif" -> nav.notifs()
            l == "ai" -> nav.ai(null)
            l == "home" || l == "presensi" -> { stack.clear(); tab = Tab.Beranda; vm.checkPresensi() }
            l == "tugas" -> { stack.clear(); tab = Tab.Tugas }
            l.startsWith("course:") -> l.substringAfter(':').toIntOrNull()?.let { nav.course(it) }
            l == "agenda" -> { stack.clear(); tab = Tab.Agenda }
            l == "materi" -> { stack.clear(); tab = Tab.Materi }
            l == "belajar" -> nav.study()
            l == "share" -> {
                stack.clear()
                SharedIn.take()?.let { p -> vm.fromShare(p.text, p.uris) }
                nav.ai(null)
            }
            l == "cari" -> nav.search()
            l == "rekam" -> nav.recorder(null)
            l == "pemilik" -> nav.owner()
            // Dari tombol "Presensi sekarang" di notifikasi: presensi_now:<courseId>:<key>
            l.startsWith("presensi_now:") -> {
                stack.clear(); tab = Tab.Beranda
                val parts = l.split(':')
                parts.getOrNull(1)?.toIntOrNull()?.let { id -> vm.submitPresensi(id, parts.getOrNull(2)?.ifBlank { null }) }
                vm.checkPresensi()
            }
            l.startsWith("task:") -> l.substringAfter(':').toIntOrNull()?.let { nav.task(it) }
            l.startsWith("exam:") -> l.substringAfter(':').toIntOrNull()?.let { nav.exam(it) }
            l == "alarms" -> nav.alarms()
            l == "kehadiran" -> nav.kehadiran()
        }
        if (l != null) DeepLinks.target.value = null
    }
    BackHandler(enabled = stack.isNotEmpty() && stack.last() !is Route.Editor) { nav.pop() }

    val reduced = rememberReducedMotion()
    Box(Modifier.fillMaxSize().background(Tok.Paper)) {
        // Layar baru meluncur dari kanan; kembali meluncur dari kiri. Kedalaman tumpukan menentukan arah.
        AnimatedContent(
            targetState = stack.lastOrNull() to stack.size,
            transitionSpec = {
                if (reduced) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    val dir = if (targetState.second > initialState.second) 1 else -1
                    (slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { w -> dir * w / 4 } + fadeIn(tween(220)))
                        .togetherWith(slideOutHorizontally(tween(300, easing = FastOutSlowInEasing)) { w -> -dir * w / 10 } + fadeOut(tween(160)))
                        .using(SizeTransform(clip = false))
                }
            },
            label = "layar",
        ) { (top, _) ->
            // Tiap layar mencatat kapan ia mulai tampil, untuk animasi "muncul bergantian".
            CompositionLocalProvider(LocalScreenStart provides remember { SystemClock.uptimeMillis() }) {
                Box(Modifier.fillMaxSize().background(Tok.Paper)) {
                    ShellContent(top, tab, { tab = it }, vm, nav, onLogout, reduced)
                }
            }
        }
        kontrak?.let { p -> KontrakDialog(p, onAgree = { vm.agreeKontrak() }, onDismiss = { vm.dismissKontrak() }) }
    }
}

@Composable
private fun BoxScope.ShellContent(
    top: Route?,
    tab: Tab,
    setTab: (Tab) -> Unit,
    vm: AppViewModel,
    nav: Nav,
    onLogout: () -> Unit,
    reduced: Boolean,
) {
    when (top) {
        null -> {
            // Ganti tab: memudar singkat, bilah navigasi tetap diam di tempat.
            AnimatedContent(
                targetState = tab,
                transitionSpec = {
                    if (reduced) EnterTransition.None togetherWith ExitTransition.None
                    else fadeIn(tween(220, delayMillis = 60)) togetherWith fadeOut(tween(120))
                },
                label = "tab",
            ) { t ->
                CompositionLocalProvider(LocalScreenStart provides remember { SystemClock.uptimeMillis() }) {
                when (t) {
                    Tab.Beranda -> HomeScreen(vm, nav, setTab)
                    Tab.Agenda -> AgendaScreen(vm, nav)
                    Tab.Tugas -> TugasScreen(vm, nav)
                    Tab.Materi -> MateriScreen(vm, nav)
                }
                }
            }
            FloatingNav(
                current = tab,
                onSelect = setTab,
                onAi = { nav.ai(null) },
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 12.dp),
            )
        }
        is Route.CoursePage -> key(top) { CourseScreen(vm, nav, top.id, top.tab) }
        is Route.TaskDetail -> key(top) { TaskDetailScreen(vm, nav, top.id) }
        is Route.Pdf -> key(top) { DocViewerScreen(vm, nav, top.path, top.title, top.original, top.page, top.courseId) }
        Route.Notes -> NotesScreen(vm, nav)
        Route.Notifs -> NotifScreen(vm, nav)
        Route.Settings -> SettingsScreen(vm, nav, onLogout)
        is Route.Ai -> key(top) { AiScreen(vm, nav, top.prompt, top.courseId) }
        is Route.Editor -> key(top) { NoteEditorScreen(vm, top.noteId, top.courseId, onClose = nav.pop) }
        is Route.ExamPage -> key(top) { ExamScreen(vm, nav, top.id) }
        Route.Alarms -> AlarmScreen(vm, nav)
        Route.Kehadiran -> KehadiranScreen(vm, nav)
        Route.Study -> StudyScreen(vm, nav)
        Route.Search -> SearchScreen(vm, nav)
        Route.Wrapped -> WrappedScreen(vm, nav)
        is Route.Glossary -> key(top) { GlossaryScreen(vm, nav, top.courseId) }
        is Route.Prep -> key(top) { PrepScreen(vm, nav, top.examId) }
        is Route.Recorder -> key(top) { RecorderScreen(vm, nav, top.courseId) }
        Route.AiLog -> AiLogScreen(vm, nav)
        Route.Memory -> MemoryScreen(vm, nav)
        Route.Owner -> OwnerScreen(vm, nav)
    }
}
```

### `app/src/main/java/id/sinau/ui/SettingsScreen.kt`
```kotlin
package id.sinau.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.ai.AiConfig
import id.sinau.ai.AiProvider
import id.sinau.system.CalendarSync
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(vm: AppViewModel, nav: Nav, onLogout: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val saved by vm.aiConfig.collectAsStateWithLifecycle()
    val calendarOn by vm.calendarOn.collectAsStateWithLifecycle()
    var provider by remember(saved) { mutableStateOf(AiProvider.entries.firstOrNull { it.name == saved.provider } ?: AiProvider.Gemini) }
    var baseUrl by remember(saved) { mutableStateOf(saved.baseUrl) }
    var key by remember(saved) { mutableStateOf(saved.apiKey) }
    var model by remember(saved) { mutableStateOf(saved.model) }
    var fallback by remember(saved) { mutableStateOf(saved.fallbackModel) }
    var saver by remember(saved) { mutableStateOf(saved.saver) }
    var models by remember { mutableStateOf<List<String>>(emptyList()) }
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val draft = AiConfig(provider.name, baseUrl.trim(), model.trim(), key.trim(), fallback.trim(), saver)
    val calPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        if (res.values.all { it }) vm.setCalendar(true) else status = "Izin kalender ditolak."
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.exportBackup(uri)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importBackup(uri)
    }
    var diag by remember { mutableStateOf<List<Pair<String, String>>?>(null) }
    val run: (String, suspend () -> String) -> Unit = { label, block ->
        if (!busy) {
            busy = true
            status = label
            scope.launch {
                status = runCatching { block() }.getOrElse { it.message ?: "Gagal" }
                busy = false
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", nav.pop) }
        item { ScreenTitle("Pengaturan") }

        item { SectionTitle("Asisten AI") }
        item {
            FlatCard {
                Text("Penyedia", style = MaterialTheme.typography.labelLarge, color = Tok.Ink2)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AiProvider.entries.forEach { p ->
                        ChoiceChip(p.label, provider == p) {
                            provider = p
                            if (p != AiProvider.Lainnya) baseUrl = p.baseUrl
                            model = p.defaultModel
                            fallback = ""
                            models = emptyList()
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                if (provider == AiProvider.Lainnya) {
                    Field("Base URL (format OpenAI)", baseUrl) { baseUrl = it }
                    Spacer(Modifier.height(12.dp))
                }
                Field("API key", key, secret = true) { key = it }
                if (provider.keyUrl.isNotBlank()) {
                    Text(
                        "Ambil API key ${provider.label} →", style = MaterialTheme.typography.labelLarge, color = Tok.BlueInk,
                        modifier = Modifier.padding(top = 8.dp).clickable { openUrl(ctx, provider.keyUrl) },
                    )
                }
                Spacer(Modifier.height(12.dp))
                Field("Model", model) { model = it }
                if (models.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        models.forEach { m -> ChoiceChip(m, m == model, Tok.Blue) { model = m } }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Field("Model cadangan (opsional)", fallback) { fallback = it }
                Text(
                    "Dipakai otomatis kalau model utama sibuk atau kena batas pemakaian.",
                    style = MaterialTheme.typography.labelMedium, color = Tok.Ink3, modifier = Modifier.padding(top = 4.dp),
                )
                if (models.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        models.filter { it != model }.forEach { m -> ChoiceChip(m, m == fallback, Tok.Green) { fallback = if (fallback == m) "" else m } }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Hemat kuota", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Jawaban lebih singkat, riwayat chat lebih cepat diringkas, hasil alat dipotong, tanpa judul chat dari AI.",
                            style = MaterialTheme.typography.bodySmall, color = Tok.Ink2,
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Switch(
                        checked = saver, onCheckedChange = { saver = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = Tok.OnInk, checkedTrackColor = Tok.Ink),
                    )
                }
                val (req, tok) = remember(status) { id.sinau.ai.AiUsage.today(ctx) }
                Text(
                    "Hari ini: $req permintaan" + if (tok > 0) " · ±${"%,d".format(tok).replace(',', '.')} token" else "",
                    style = MaterialTheme.typography.labelMedium, color = Tok.Ink3, modifier = Modifier.padding(top = 8.dp),
                )
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("Muat model", container = Tok.Card, content = Tok.Ink, onClick = {
                        run("Memuat daftar model…") {
                            val list = vm.loadModels(draft)
                            models = list.sortedByDescending { "flash" in it || ":free" in it }
                            "${list.size} model ditemukan. Ketuk salah satu untuk memilih."
                        }
                    })
                    PillButton("Tes", container = Tok.Card, content = Tok.Ink, onClick = {
                        run("Menghubungi AI…") { "Berhasil, AI menjawab: " + vm.testAi(draft) }
                    })
                }
                Spacer(Modifier.height(10.dp))
                PillButton(
                    "Simpan", onClick = { vm.saveAi(draft); status = "Tersimpan." },
                    modifier = Modifier.fillMaxWidth(), large = true,
                )
                status?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
                }
            }
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton("Memori Blek", container = Tok.Surface, content = Tok.Ink, onClick = { nav.memory() })
                PillButton("Riwayat aksi AI", container = Tok.Surface, content = Tok.Ink, onClick = { nav.aiLog() })
            }
        }
        item {
            FlatCard(color = Tok.PinkSoft) {
                Text("Soal privasi", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Saat kamu bertanya, Sinau hanya mengirim pertanyaanmu dan hasil alat yang relevan (jadwal, judul tugas, potongan catatan) ke penyedia AI. Cookie ETHOL dan password tidak pernah dikirim. Di paket gratis Gemini, data bisa dipakai Google untuk meningkatkan produknya, jadi hindari menulis data sensitif di catatan.",
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                )
            }
        }

        item { SectionTitle("Kalender HP") }
        item {
            FlatCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Sinkron ke kalender", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Kuliah 4 minggu ke depan, ujian, dan deadline masuk ke kalender \"Sinau\". Blok belajar dari AI juga di sini.",
                            style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(
                        checked = calendarOn,
                        onCheckedChange = { on ->
                            when {
                                !on -> vm.setCalendar(false)
                                CalendarSync.hasPermission(ctx) -> vm.setCalendar(true)
                                else -> calPerm.launch(arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR))
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Tok.OnInk, checkedTrackColor = Tok.Ink,
                            uncheckedThumbColor = Tok.Ink3, uncheckedTrackColor = Tok.CardMuted,
                            uncheckedBorderColor = Color.Transparent,
                        ),
                    )
                }
                if (calendarOn) {
                    Spacer(Modifier.height(12.dp))
                    PillButton("Sinkron sekarang", container = Tok.Card, content = Tok.Ink, onClick = { vm.syncCalendar() })
                }
            }
        }

        item { SectionTitle("Widget & Quick Settings") }
        item {
            FlatCard {
                Text("Widget layar utama", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Tekan lama layar utama → Widget → Sinau. Ada widget kuliah berikutnya (presensi & deadline terdekat) dan widget To-do yang bisa dicentang langsung.",
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                )
                Spacer(Modifier.height(12.dp))
                Text("Tile Quick Settings", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Tarik panel notifikasi → ketuk ikon edit → seret tile \"Catat\" dan \"Presensi\" ke panel.",
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                )
            }
        }

        item { SectionTitle("Tampilan") }
        item {
            FlatCard {
                Text("Tema", style = MaterialTheme.typography.titleMedium)
                Text(
                    "\"Ikuti HP\" berganti sendiri mengikuti mode gelap di setelan HP.",
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { m ->
                        ChoiceChip(m.label, Tok.mode == m) { Tok.save(ctx, m) }
                    }
                }
            }
        }

        item { AppIconCard() }
        item {
            val auto by vm.autoNote.collectAsStateWithLifecycle()
            FlatCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Catatan otomatis", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Saat kuliah mulai, Sinau membuat draf catatan (pertemuan ke-, jam, ruang, materi terbaru).",
                            style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Switch(
                        checked = auto, onCheckedChange = { vm.setAutoNote(it) },
                        colors = SwitchDefaults.colors(checkedThumbColor = Tok.OnInk, checkedTrackColor = Tok.Ink),
                    )
                }
            }
        }
        item {
            FlatCard(color = Tok.Pink, onClick = { nav.wrapped() }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Rekap semester", style = MaterialTheme.typography.titleMedium)
                        Text("Kehadiran, tugas, matkul paling rajin, dan belajar, dalam kartu yang bisa dibagikan.",
                            style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
                    }
                    Blek(Pose.Senang, 72.dp)
                }
            }
        }

        item { SectionTitle("Maskot") }
        item {
            FlatCard {
                Text("Warna Blek", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Badan hitam bermuka putih; badan berwarna bermuka hitam. Di mode gelap Blek hitam jadi terang, dan di kartu yang warnanya sama Blek otomatis jadi polos supaya tetap kelihatan.",
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BlekColor.choices.forEach { c ->
                        val sel = BlekStyle.color == c
                        Column(
                            Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).background(Tok.Card)
                                .then(if (sel) Modifier.border(2.dp, Tok.Ink, RoundedCornerShape(20.dp)) else Modifier)
                                .clickable { BlekStyle.save(ctx, c) }
                                .padding(vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Blek(if (sel) Pose.Senang else Pose.Normal, 56.dp, on = Tok.Card, tint = c, animate = sel, tappable = false)
                            Text(
                                if (c == BlekColor.Hitam && Tok.dark) "Hitam/terang" else c.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (sel) Tok.Ink else Tok.Ink3,
                            )
                        }
                    }
                }
            }
        }

        item { SectionTitle("Alarm") }
        item {
            FlatCard(onClick = { nav.alarms() }) {
                Text("Alarm kuliah, deadline & ujian", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Bunyi seperti alarm jam, tetap tepat waktu walau HP tidur. Atur di sini, atau minta AI: \"bangunin aku jam 5\".",
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                )
                Spacer(Modifier.height(12.dp))
                PillButton("Atur alarm", onClick = { nav.alarms() })
            }
        }

        item { SectionTitle("Rutinitas & libur") }
        item { RoutineCard(vm) }
        item { HolidayCard(vm) }

        item { SectionTitle("Cadangan") }
        item {
            FlatCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Catatan, chat AI, to-do & kartu belajar", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Simpan ke satu file JSON (mis. ke Drive), lalu pulihkan di HP baru. Info dosen & perubahan jadwal ikut tersimpan. Data ETHOL tidak perlu dicadangkan.",
                            style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Blek(Pose.Normal, 68.dp)
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("Ekspor", onClick = {
                        val stamp = java.time.LocalDate.now(id.sinau.WIB).toString()
                        exportLauncher.launch("sinau-cadangan-$stamp.json")
                    })
                    PillButton("Pulihkan", container = Tok.Card, content = Tok.Ink, onClick = {
                        importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
                    })
                }
            }
        }

        item { AutoBackupCard() }

        item { SectionTitle("Status sinkron") }
        item {
            FlatCard {
                Text("Diagnostik", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Kalau presensi tidak tersinkron, buka ini dan kirim tangkapan layarnya. Nilai cookie tidak ditampilkan.",
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                )
                Spacer(Modifier.height(12.dp))
                val rows = diag
                if (rows == null) {
                    PillButton("Tampilkan", container = Tok.Card, content = Tok.Ink, onClick = { diag = vm.diagnostics() })
                } else {
                    rows.forEach { (k, v) ->
                        Text(k, style = MaterialTheme.typography.labelLarge, color = Tok.Ink2)
                        Text(v, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(8.dp))
                    }
                    PillButton("Muat ulang", container = Tok.Card, content = Tok.Ink, onClick = { diag = vm.diagnostics() })
                }
            }
        }

        item { SectionTitle("Bantuan") }
        item { TourCard() }

        item { AccessCard(vm, nav) }

        item { SectionTitle("Akun") }
        item {
            FlatCard {
                Text(vm.userName.ifBlank { "Mahasiswa PENS" }, style = MaterialTheme.typography.titleMedium)
                Text("Masuk lewat SSO PENS", style = MaterialTheme.typography.bodyMedium, color = Tok.Ink3)
                Spacer(Modifier.height(12.dp))
                PillButton("Keluar", onClick = onLogout, container = Tok.Pink, content = Tok.Ink)
            }
        }
        item {
            Text(
                "Sinau v1.5 · bukan aplikasi resmi PENS", style = MaterialTheme.typography.labelMedium,
                color = Tok.Ink3, modifier = Modifier.padding(start = 4.dp),
            )
        }
    }
}

@Composable
private fun Field(label: String, value: String, secret: Boolean = false, onChange: (String) -> Unit) {
    Column {
        Text(label, style = MaterialTheme.typography.labelLarge, color = Tok.Ink2)
        Spacer(Modifier.height(6.dp))
        BasicTextField(
            value = value, onValueChange = onChange, singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = Tok.Ink),
            cursorBrush = SolidColor(Tok.Ink),
            visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Tok.Card)
                .padding(horizontal = 16.dp, vertical = 14.dp),
        )
    }
}
```

### `app/src/main/java/id/sinau/ui/TodayScreen.kt`
```kotlin
package id.sinau.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import id.sinau.system.Updates
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.WIB
import id.sinau.data.Exam
import id.sinau.data.PresensiStatus
import id.sinau.data.Session
import id.sinau.data.Task
import java.time.DayOfWeek
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters

private const val HOUR = 3_600_000L
private const val DAY = 24 * HOUR
private val weekLabels = listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min")

private data class HomeState(
    val brief: AnnotatedString,
    val current: ClassItem?,
    val next: ClassItem?,
    val pending: List<Task>,
    val weekDone: Int,
    val weekTotal: Int,
    val week: List<Float>,
    val todayIndex: Int,
    val missed: List<Session>,
    val exams: List<Exam>,
    val att: Attendance,
    /** Matkul dengan sisa jatah absen paling sedikit (nama, sisa). */
    val tightest: Pair<String, Int>?,
)

/*
 * Warna kartu Beranda, satu arti per warna:
 * biru = kuliah · hijau = presensi & kehadiran aman · pink = mendesak (pink muda = deadline belum mendesak)
 * · hitam = ringkasan AI · netral = statistik & daftar.
 */
private fun buildHome(d: AppData, now: ZonedDateTime, name: String): HomeState {
    val nowMs = now.toInstant().toEpochMilli()
    val today = now.toLocalDate()
    val todays = classesOn(today, d.slots, d.byId)
    val current = todays.firstOrNull { !now.isBefore(it.start.minusMinutes(5)) && now.isBefore(it.end) }
    val next = nextClass(d.slots, d.byId, now).first
    val leftToday = todays.count { it.end.isAfter(now) }
    val pending = d.tasks.filter { it.submittedAt == null && (it.deadline ?: 0L) > nowMs }.sortedBy { it.deadline }
    val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val ws = monday.atStartOfDay(WIB).toInstant().toEpochMilli()
    val we = monday.plusDays(7).atStartOfDay(WIB).toInstant().toEpochMilli()
    val weekTasks = d.tasks.filter { (it.deadline ?: -1L) in ws until we }
    val missed = d.sessions.filter { !it.attended && it.time in (nowMs - 7 * DAY)..(nowMs - 2 * HOUR) }
        .sortedByDescending { it.time }
    val exams = d.exams.filter { (it.end ?: it.start ?: 0L) > nowMs }.sortedBy { it.start }.take(3)

    val strong = SpanStyle(color = Tok.OnAnchor)
    val brief = buildAnnotatedString {
        append("Hai, ")
        withStyle(strong) { append(name.substringBefore(' ').ifBlank { "kamu" }) }
        append("! ")
        when {
            current != null -> {
                append("Sekarang ")
                withStyle(strong) { append(current.course.nama) }
                append(" sampai ${current.end.format(hm)}")
                current.slot.room?.let { append(" di "); withStyle(strong) { append(it) } }
                append(". ")
            }
            next != null && leftToday > 0 -> {
                append("Masih ada $leftToday kuliah hari ini, mulai ")
                withStyle(strong) { append(next.course.nama) }
                append(" jam ${next.start.format(hm)}. ")
            }
            next != null -> {
                append("Hari ini tidak ada kuliah lagi. Berikutnya ")
                withStyle(strong) { append(next.course.nama) }
                append(" ${whenText(next.start, now)}. ")
            }
            else -> append("Tidak ada kuliah terjadwal. ")
        }
        val first = pending.firstOrNull()
        if (first == null) {
            withStyle(strong) { append("Semua tugas beres. ") }
        } else {
            append("${pending.size} tugas belum dikumpulkan, terdekat ")
            withStyle(strong) { append(first.title) }
            append(" ${whenText(at(first.deadline ?: nowMs), now)}. ")
        }
        if (missed.isNotEmpty()) {
            withStyle(strong) { append("${missed.size} presensi tidak tercatat") }
            append(" minggu ini. ")
        }
        val e = exams.firstOrNull()
        val s = e?.start
        if (e != null && s != null && s - nowMs < 7 * DAY) {
            append(if (e.jenis == 2) "UAS berikutnya " else "UTS berikutnya ")
            withStyle(strong) { append(whenText(at(s), now)) }
            append(": ${d.byId[e.courseId]?.nama ?: "-"}.")
        }
    }
    return HomeState(
        brief, current, next, pending,
        weekTasks.count { it.submittedAt != null }, weekTasks.size,
        (0..6).map { loadOn(monday.plusDays(it.toLong()), d).toFloat() }, now.dayOfWeek.value - 1,
        missed, exams, attendanceOf(d.sessions),
        d.courses.mapNotNull { c ->
            val a = attendanceOf(d.sessionsByCourse[c.id].orEmpty())
            if (a.total == 0) null else c.nama to allowanceOf(a).left
        }.minByOrNull { it.second },
    )
}

@Composable
fun HomeScreen(vm: AppViewModel, nav: Nav, onTab: (Tab) -> Unit) {
    val d by vm.data.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    val syncing by vm.syncing.collectAsStateWithLifecycle()
    val lastSync by vm.lastSync.collectAsStateWithLifecycle()
    val presensi by vm.presensi.collectAsStateWithLifecycle()
    val pengganti by vm.pengganti.collectAsStateWithLifecycle()
    val notifs by vm.notifs.collectAsStateWithLifecycle()
    val materi by vm.materi.collectAsStateWithLifecycle()
    val s = remember(d, now, Tok.dark) { buildHome(d, now, vm.userName) }
    val newMateri = remember(materi) { latestMateri(materi, 3) }

    val latestRel by Updates.latest.collectAsStateWithLifecycle()
    val skippedRel by Updates.skipped.collectAsStateWithLifecycle()
    val subUntil by id.sinau.system.Online.until.collectAsStateWithLifecycle()
    val homeCtx = LocalContext.current
    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            HomeHeader(
                now, syncing, lastSync, notifs.count { it.unread },
                onRefresh = { vm.refresh(manual = true) }, onNotif = { nav.notifs() }, onSettings = { nav.settings() },
                onAlarm = { nav.alarms() },
            )
        }
        if (Updates.available(latestRel, skippedRel) != null) item { UpdateBanner() }
        subUntil?.let { u -> if (subscriptionEndingSoon(homeCtx, u)) item { SubscriptionBanner(u) } }
        // Pintu ke pencarian global.
        item {
            Row(
                Modifier.fillMaxWidth().clip(CircleShape).background(Tok.Surface).clickable { nav.search() }
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Search, null, tint = Tok.Ink3, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text("Cari tugas, materi, catatan, chat…", style = MaterialTheme.typography.bodyLarge, color = Tok.Ink3)
            }
        }
        item { SetupCard() }
        // Data pertama belum ada (baru login): kerangka berkilau, bukan layar kosong.
        if (d.courses.isEmpty() && syncing) {
            item { Skeleton(height = 132.dp) }
            item { Skeleton(height = 96.dp) }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Skeleton(Modifier.weight(1f), height = 190.dp)
                    Skeleton(Modifier.weight(1f), height = 190.dp)
                }
            }
            item { Skeleton(height = 150.dp) }
        }
        // Libur nasional hari ini.
        id.sinau.data.Holidays.name(now.toLocalDate())?.let { h ->
            item {
                FlatCard(color = Tok.GreenSoft) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Hari ini $h", style = MaterialTheme.typography.titleMedium)
                            Text(
                                if (id.sinau.data.Holidays.off(now.toLocalDate()) != null) "Kuliah, alarm, dan mode senyap hari ini dilewati."
                                else "Cuti bersama: jadwal kuliah tetap ditampilkan.",
                                style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                            )
                        }
                        Blek(Pose.Tidur, 72.dp)
                    }
                }
            }
        }
        item { BringCard(remember(d, now.toLocalDate()) { id.sinau.system.Routine.bring(d, now.toLocalDate()) }) }
        val cur = s.current
        if (cur != null) item { Appear(0) { PresensiCard(vm, cur, presensi?.takeIf { it.courseId == cur.course.id }, now) } }
        pengganti.forEach { p ->
            d.byId[p.courseId]?.let { c -> item(key = "pg${p.courseId}") { Appear(1) { PenggantiCard(vm, c, p.key) } } }
        }
        item { Appear(1) { BriefCard(s.brief) { nav.ai(null) } } }
        s.pending.firstOrNull()?.let { t ->
            val dl = t.deadline
            if (dl != null && dl - now.toInstant().toEpochMilli() < 3 * DAY) {
                item { Appear(2) { DeadlineCountdownCard(t, d, dl) { nav.task(t.id) } } }
            }
        }
        val nx = s.next
        if (cur == null && nx != null) item { Appear(3) { NextClassCard(nx, now) { nav.course(nx.course.id) } } }
        item { Appear(4) { StatsRow(s, onAtt = { nav.kehadiran() }) { onTab(Tab.Tugas) } } }
        item {
            val todos = remember(d, now) { todoItems(d, now) }
            Appear(5) { TodoCard(vm, nav, todos, max = 3) { onTab(Tab.Tugas) } }
        }
        item { Appear(6) { WeekLoadCard(s) { onTab(Tab.Agenda) } } }
        item {
            SectionTitle(
                "Belum dikumpulkan", s.pending.size.takeIf { it > 0 }?.toString(),
                action = if (s.pending.size > 4) "Semua" else null,
            ) { onTab(Tab.Tugas) }
        }
        item {
            Appear(6) {
                if (s.pending.isEmpty()) CelebrateCard("Semua tugas sudah dikumpulkan.")
                else TaskStack(s.pending.take(4), d, now) { nav.task(it.id) }
            }
        }
        if (s.missed.isNotEmpty()) {
            item { SectionTitle("Presensi tidak tercatat") }
            item { MissedCard(s.missed, d) { nav.course(it, CourseTab.Presensi) } }
        }
        if (newMateri.isNotEmpty()) {
            item { SectionTitle("Materi baru", action = "Semua") { onTab(Tab.Materi) } }
            item {
                ListCard {
                    newMateri.forEachIndexed { i, m ->
                        if (i > 0) RowDivider()
                        FileRow(m.title, d.byId[m.courseId]?.nama, m.url, "materi/${m.courseId}", vm, nav)
                    }
                }
            }
        }
        if (s.exams.isNotEmpty()) {
            item { SectionTitle("Ujian terdekat") }
            s.exams.forEach { e -> item(key = "exam${e.id}") { ExamCard(e, d, now) { nav.exam(e.id) } } }
        }
        if (s.att.total > 0) {
            item { SectionTitle("Kehadiran", action = "Detail") { nav.kehadiran() } }
            item { AttendanceByCourse(d) { nav.course(it, CourseTab.Presensi) } }
        }
    }
}

@Composable
private fun HomeHeader(
    now: ZonedDateTime,
    syncing: Boolean,
    lastSync: Long,
    unread: Int,
    onRefresh: () -> Unit,
    onNotif: () -> Unit,
    onSettings: () -> Unit,
    onAlarm: () -> Unit,
) {
    Column(Modifier.padding(top = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Hari ini", style = MaterialTheme.typography.displayLarge, modifier = Modifier.weight(1f))
            CircleIconButton(Icons.Outlined.Alarm, "Alarm", onAlarm)
            Spacer(Modifier.width(8.dp))
            CircleIconButton(Icons.Outlined.Notifications, "Notifikasi", onNotif, badge = unread)
            Spacer(Modifier.width(8.dp))
            CircleIconButton(Icons.Outlined.Settings, "Pengaturan", onSettings)
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(Tok.Pink))
            Spacer(Modifier.width(8.dp))
            Text("${dayName(now.toLocalDate())}, ${dateLabel(now.toLocalDate())}", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.width(8.dp))
            Text(
                when {
                    syncing -> "· menyinkronkan…"
                    lastSync == 0L -> "· belum disinkron"
                    else -> "· ${agoText(lastSync, now)}"
                },
                style = MaterialTheme.typography.bodyMedium, color = Tok.Ink3,
            )
            Spacer(Modifier.weight(1f))
            if (syncing) {
                CircularProgressIndicator(Modifier.size(18.dp), color = Tok.Ink, strokeWidth = 2.dp)
            } else {
                Icon(
                    Icons.Rounded.Refresh, "Sinkron ulang", tint = Tok.Ink2,
                    modifier = Modifier.size(40.dp).clip(CircleShape).clickable(onClick = onRefresh).padding(9.dp),
                )
            }
        }
    }
}

@Composable
private fun PresensiCard(vm: AppViewModel, cls: ClassItem, s: PresensiStatus?, now: ZonedDateTime) {
    val celebrateKey = "${cls.course.id}@${cls.start.toLocalDate()}"
    val ctx = LocalContext.current
    val time = "${cls.start.format(hm)}–${cls.end.format(hm)}" + (cls.slot.room?.let { " · $it" } ?: "")
    when {
        s != null && s.open && !s.attended -> FlatCard(color = Tok.Green, padding = PaddingValues(20.dp)) {
            SideEffect { Celebrate.arm(celebrateKey) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Tag("PRESENSI DIBUKA", Tok.Ink, Tok.OnInk)
                    Spacer(Modifier.height(12.dp))
                    Text(cls.course.nama, style = MaterialTheme.typography.headlineSmall)
                    Text(time, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
                }
                Blek(Pose.Normal, 88.dp)
            }
            Spacer(Modifier.height(16.dp))
            PresensiButton(vm, cls.course, s.key)
            Spacer(Modifier.height(8.dp))
            PillButton(
                "Buka di ETHOL", icon = Icons.Rounded.Language, container = Tok.Card, content = Tok.Ink,
                onClick = { openUrl(ctx, "https://ethol.pens.ac.id/mahasiswa/matakuliah/${cls.course.id}") },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        s != null && s.attended -> {
            val play = remember(celebrateKey) { Celebrate.consume(celebrateKey) }
            ConfettiBox(play) {
                FlatCard(color = Tok.Green) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Blek(Pose.Hadir, 84.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Presensi tercatat", style = MaterialTheme.typography.titleMedium)
                            Text("${cls.course.nama} · $time", style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
                        }
                        Icon(Icons.Rounded.CheckCircle, null, tint = Tok.Ink, modifier = Modifier.size(26.dp))
                    }
                }
            }
        }
        else -> FlatCard(color = Tok.Blue) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Tag("Sedang kuliah", Tok.Ink, Tok.OnInk)
                Spacer(Modifier.weight(1f))
                Text("selesai ${countdown(now, cls.end)}", style = MaterialTheme.typography.labelMedium, color = Tok.Ink2)
            }
            Spacer(Modifier.height(12.dp))
            Text(cls.course.nama, style = MaterialTheme.typography.headlineSmall)
            Text(time, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(Tok.Ink))
                Spacer(Modifier.width(8.dp))
                Text("Menunggu dosen membuka presensi · dicek tiap 2 menit", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** Hitung mundur detik demi detik untuk deadline terdekat (≤ 3 hari). */
@Composable
private fun DeadlineCountdownCard(t: Task, d: AppData, deadline: Long, onClick: () -> Unit) {
    val left = deadline - rememberTicker(1_000L)
    val urgent = left < DAY
    FlatCard(color = if (urgent) Tok.Pink else Tok.PinkSoft, onClick = onClick, padding = PaddingValues(20.dp)) {
        Tag("Deadline terdekat", Tok.Ink, Tok.OnInk)
        Spacer(Modifier.height(10.dp))
        Text(t.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(d.byId[t.courseId]?.nama.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text(countdownClock(left), style = MaterialTheme.typography.displayLarge)
                Text("sampai ${whenText(at(deadline), at(System.currentTimeMillis()))}", style = MaterialTheme.typography.labelMedium, color = Tok.Ink2)
            }
            Blek(if (urgent) Pose.Panik else Pose.Normal, 104.dp)
        }
    }
}

@Composable
private fun BriefCard(text: AnnotatedString, onAi: () -> Unit) {
    FlatCard(color = Tok.Anchor, padding = PaddingValues(22.dp)) {
        Text(text, style = MaterialTheme.typography.headlineSmall, color = Tok.OnAnchorMuted)
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Dirangkum dari ETHOL", style = MaterialTheme.typography.labelMedium,
                color = Tok.OnAnchorMuted, modifier = Modifier.weight(1f),
            )
            PillButton("Tanya AI", onClick = onAi, icon = Icons.Rounded.AutoAwesome, container = Tok.Pink, content = Tok.Ink)
        }
    }
}

@Composable
private fun NextClassCard(n: ClassItem, now: ZonedDateTime, onClick: () -> Unit) {
    FlatCard(color = Tok.Blue, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Tag("Kuliah berikutnya", Tok.Ink, Tok.OnInk)
            Spacer(Modifier.weight(1f))
            Text(countdown(now, n.start), style = MaterialTheme.typography.labelLarge)
        }
        Spacer(Modifier.height(14.dp))
        Text(n.course.nama, style = MaterialTheme.typography.headlineSmall)
        Text(
            "${dayLabel(n.start, now)} · ${n.start.format(hm)}–${n.end.format(hm)}",
            style = MaterialTheme.typography.bodyLarge, color = Tok.Ink2,
        )
        Spacer(Modifier.height(12.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            n.slot.room?.let { Tag(it, Tok.Card, Tok.Ink) }
            Tag(n.course.dosen, Tok.Card, Tok.Ink)
        }
    }
}

@Composable
private fun StatsRow(s: HomeState, onAtt: () -> Unit, onTasks: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        val pct = s.att.pct
        FlatCard(
            Modifier.weight(1f).fillMaxHeight(),
            color = if ((pct ?: 100) < MIN_ATTENDANCE) Tok.Pink else Tok.Green,
            onClick = onAtt,
        ) {
            Text("Kehadiran", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(12.dp))
            RingChart((pct ?: 0) / 100f, Tok.Ink, Tok.Card, diameter = 88.dp, stroke = 10.dp) {
                if (pct != null) CountUpText(pct, MaterialTheme.typography.titleMedium, suffix = "%")
                else Text("–", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.height(8.dp))
            Text(
                if (s.att.total == 0) "belum ada data" else "${s.att.attended}/${s.att.total} sesi",
                style = MaterialTheme.typography.labelMedium, color = Tok.Ink2,
            )
            s.tightest?.let { (name, left) ->
                Text(
                    if (left >= 0) "jatah absen $name: ${left}×" else "$name lewat batas",
                    style = MaterialTheme.typography.labelMedium, color = Tok.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        FlatCard(Modifier.weight(1f).fillMaxHeight(), onClick = onTasks) {
            Text("Tugas minggu ini", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(12.dp))
            if (s.weekTotal == 0) {
                Text("–", style = MaterialTheme.typography.displayLarge)
            } else {
                Row(verticalAlignment = Alignment.Bottom) {
                    CountUpText(s.weekDone, MaterialTheme.typography.displayLarge)
                    Text("/${s.weekTotal}", style = MaterialTheme.typography.displayLarge, color = Tok.Ink3)
                }
            }
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.height(8.dp))
            ProgressSegments(s.weekDone, s.weekTotal, Tok.Ink, Tok.Card)
            Spacer(Modifier.height(8.dp))
            val left = s.weekTotal - s.weekDone
            Text(
                when {
                    s.weekTotal == 0 -> "tidak ada deadline"
                    left == 0 -> "semua beres!"
                    else -> "$left lagi menuju beres"
                },
                style = MaterialTheme.typography.labelMedium, color = Tok.Ink2,
            )
        }
    }
}

@Composable
private fun WeekLoadCard(s: HomeState, onClick: () -> Unit) {
    FlatCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Beban minggu ini", style = MaterialTheme.typography.titleMedium)
                Text("kuliah + deadline + ujian per hari", style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
            }
            Tag("total ${s.week.sum().toInt()}", Tok.CardMuted, Tok.Ink)
        }
        Spacer(Modifier.height(16.dp))
        BarChart(
            values = s.week, labels = weekLabels, fill = Tok.Blue,
            highlight = s.todayIndex, colors = s.week.map { loadColor(it.toInt()) }, height = 120.dp,
        )
        Spacer(Modifier.height(12.dp))
        LoadLegend()
    }
}

@Composable
private fun MissedCard(list: List<Session>, d: AppData, onOpen: (Int) -> Unit) {
    FlatCard(color = Tok.Pink, padding = PaddingValues(vertical = 6.dp)) {
        Row(Modifier.padding(start = 18.dp, end = 18.dp, top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Blek(Pose.Panik, 68.dp)
            Spacer(Modifier.width(10.dp))
            Text("Cek lagi sesi ini, ya.", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
        }
        list.forEachIndexed { i, s ->
            if (i > 0) Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp).height(1.dp).background(Tok.Card.copy(alpha = 0.6f)))
            val t = at(s.time)
            Row(
                Modifier.fillMaxWidth().clickable { onOpen(s.courseId) }.padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(d.byId[s.courseId]?.nama ?: "-", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${dayName(t.toLocalDate())}, ${dateLabel(t.toLocalDate())} ${t.format(hm)}",
                        style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                    )
                }
                Tag("Cek", Tok.Ink, Tok.OnInk)
            }
        }
        Text(
            "Kalau sebenarnya hadir, hubungi dosen secepatnya.",
            style = MaterialTheme.typography.labelMedium, color = Tok.Ink2,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun ExamCard(e: Exam, d: AppData, now: ZonedDateTime, onOpen: () -> Unit) {
    val st = e.start?.let(::at)
    FlatCard(padding = PaddingValues(12.dp), onClick = onOpen) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(
                Modifier.size(68.dp).clip(RoundedCornerShape(22.dp)).background(Tok.Pink),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(st?.dayOfMonth?.toString() ?: "–", style = MaterialTheme.typography.titleLarge)
                Text(st?.let { dayName(it.toLocalDate(), short = true) }.orEmpty(), style = MaterialTheme.typography.labelMedium)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(if (e.jenis == 2) "UAS" else "UTS", style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
                Text(
                    d.byId[e.courseId]?.nama ?: "-", style = MaterialTheme.typography.titleMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOfNotNull(st?.format(hm), e.room, st?.let { shortLeft(now, it) + " lagi" }).joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                )
            }
            Spacer(Modifier.width(8.dp))
            PillButton("Buka", onClick = onOpen)
        }
    }
}

@Composable
private fun AttendanceByCourse(d: AppData, onOpen: (Int) -> Unit) {
    FlatCard {
        Text("Kehadiran per matkul", style = MaterialTheme.typography.titleMedium)
        Text("batas aman $MIN_ATTENDANCE% · angka kanan = sisa jatah absen", style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
        Spacer(Modifier.height(12.dp))
        d.courses.forEach { c ->
            val att = attendanceOf(d.sessionsByCourse[c.id].orEmpty())
            val pct = att.pct
            val left = allowanceOf(att).left
            if (pct != null) {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onOpen(c.id) }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        c.nama, style = MaterialTheme.typography.labelMedium, color = Tok.Ink2,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(112.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    HBar(pct / 100f, if (pct < MIN_ATTENDANCE) Tok.Pink else Tok.Green, Tok.CardMuted, Modifier.weight(1f))
                    Text("$pct%", style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.End, modifier = Modifier.width(48.dp))
                    Spacer(Modifier.width(6.dp))
                    Tag(
                        if (left >= 0) "${left}×" else "lewat", if (left <= 1) Tok.Pink else Tok.CardMuted, Tok.Ink,
                        Modifier.width(52.dp),
                    )
                }
            }
        }
    }
}

private fun notifGranted(ctx: Context) = Build.VERSION.SDK_INT < 33 ||
    ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

private fun batteryIgnored(ctx: Context) =
    ctx.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(ctx.packageName)

@Composable
private fun SetupCard() {
    val ctx = LocalContext.current
    var notifOk by remember { mutableStateOf(notifGranted(ctx)) }
    var batteryOk by remember { mutableStateOf(batteryIgnored(ctx)) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { notifOk = it }
    LifecycleResumeEffect(Unit) {
        notifOk = notifGranted(ctx)
        batteryOk = batteryIgnored(ctx)
        onPauseOrDispose { }
    }
    if (notifOk && batteryOk) return

    FlatCard {
        Text("Biar presensi & deadline tidak terlewat", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text("ColorOS sering menghentikan app di latar. Izinkan ini:", style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!notifOk) PillButton("Notifikasi", icon = Icons.Outlined.Notifications, onClick = {
                if (Build.VERSION.SDK_INT >= 33) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            })
            if (!batteryOk) PillButton("Baterai", icon = Icons.Outlined.BatteryChargingFull, container = Tok.CardMuted, content = Tok.Ink, onClick = {
                runCatching {
                    ctx.startActivity(
                        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${ctx.packageName}"))
                    )
                }
            })
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "Lalu di Setelan → Baterai → pengaturan per aplikasi → Sinau: izinkan aktivitas latar belakang & mulai otomatis.",
            style = MaterialTheme.typography.labelMedium, color = Tok.Ink3,
        )
    }
}
```

### `README.md`
```
# Sinau

Teman kuliah untuk mahasiswa PENS. Jadwal, tugas, materi, presensi, dan ujian dari ETHOL dalam satu app Android,
ditemani **Blek**, maskot sekaligus asisten AI-nya.

> **Bukan aplikasi resmi PENS atau ETHOL.** Sinau hanya membaca data dari akun ETHOL-mu sendiri lewat login SSO biasa.

- Android 8.0 ke atas (dioptimalkan untuk HP kelas menengah, termasuk ColorOS)
- Data tersimpan di HP; cookie login dan API key AI dienkripsi dengan Android Keystore
- Gratis. APK terbaru selalu ada di halaman **Releases** repo ini

---

## Daftar isi

- [Fitur](#fitur)
- [Pasang](#pasang)
- [Setelah pasang](#setelah-pasang)
- [Mengatur asisten AI](#mengatur-asisten-ai)
- [Persetujuan HP lain (opsional)](#persetujuan-hp-lain-opsional)
- [Privasi dan keamanan](#privasi-dan-keamanan)
- [Izin Android yang dipakai](#izin-android-yang-dipakai)
- [Cara repo ini dibangun](#cara-repo-ini-dibangun)
- [Struktur kode](#struktur-kode)
- [Masalah umum](#masalah-umum)
- [Riwayat versi](#riwayat-versi)

---

## Fitur

### Harian
- **Beranda**: kuliah berikutnya, tenggat tugas, to-do hari ini, ujian, dan materi terbaru.
- **Kuliah berlangsung**: notifikasi hitung mundur sampai kuliah selesai, dengan tombol Presensi dan Catatan.
  Presensi selalu kamu yang menekan.
- **Saran jam tidur** dan **checklist sebelum berangkat** (barang yang perlu dibawa per matkul).
- **Libur nasional otomatis** (SKB 2026–2027). Cuti bersama bisa ikut dihitung lewat Pengaturan.
- **Widget**: kuliah berikutnya, dan to-do yang bisa dicentang langsung dari layar utama.
- **Ekspor jadwal** jadi gambar, PDF, atau wallpaper layar kunci.
- **Mode senyap otomatis** saat kuliah dan **ringkasan mingguan** tiap Minggu malam.
- **Bagikan ke Sinau**: tempel pengumuman dari grup WA (teks atau foto), lalu Blek mengusulkan perubahan jadwal atau to-do.

### Kuliah dan tugas
- Jadwal, tugas, ujian, dan detail kehadiran per matkul (termasuk jatah absen).
- Halaman matkul dengan ringkasan, info dosen (WA, email, ruang, jam konsultasi), dan tampilan folder yang bisa diubah.
- To-do manual dan otomatis dari tugas, kalender dengan penanda hari ini, sinkron ke kalender HP.
- **Mode persiapan UTS/UAS**: hitung mundur, checklist materi yang sudah dibaca, rencana belajar dari AI,
  kuis campuran, glosarium, dan catatan matkul dalam satu layar.

### Materi dan belajar
- **Penampil dokumen**: PDF dibuka langsung; PPT/PPTX/DOC/DOCX dikonversi lewat ETHOL lalu disimpan untuk offline.
  Cubit atau ketuk dua kali untuk zoom (tetap tajam), layar penuh, putar mendatar, dan lompat ke halaman.
- **Stabilo** (pink, biru, hijau) dan **catatan per halaman**; semua catatan halaman bisa dijadikan satu catatan.
- **Tanya dari halaman**: gambar dan teks halaman dikirim ke Blek (jelaskan, ringkas, buat soal, terjemahkan).
- **Kartu belajar dan kuis** dari materi (sistem kotak Leitner), dan **glosarium otomatis** per matkul.
- **Catatan** dengan judul, tebal, miring, poin, checklist yang bisa dicentang, kode, kutipan, dan gambar.
- **Foto papan tulis jadi catatan**, **catatan otomatis**, dan **rekam kuliah jadi ringkasan**
  (transkripsi dan ringkasan lewat AI; minta izin dosen dulu sebelum merekam).
- **Pencarian global**: tugas, judul dan isi materi, catatan, glosarium, kartu, dan riwayat chat.
- **Rekap semester** ala "Wrapped".

### Asisten AI (Blek)
- Membaca jadwal, tugas, presensi, catatan, dan isi file materimu lewat alat lokal di HP, lalu menjawab.
- Jawaban muncul bertahap dan bisa dihentikan, dengan format rapi. Nama tugas, materi, dan kutipan halaman
  di jawaban bisa diketuk.
- **Semua perubahan hanya diusulkan.** Alarm, to-do, perubahan jadwal, catatan, kartu belajar, glosarium, dan memori
  baru terjadi setelah kamu menekan **Setujui**, dan bisa dibatalkan lagi dari Riwayat aksi AI.
- Lampirkan gambar atau dokumen, sebut tugas atau materi dengan @, chat khusus per matkul.
- Salin, bacakan dengan suara, bagikan, simpan ke catatan, ulangi jawaban, beri nilai 👍/👎.
- Memori pribadi, tanya cepat yang bisa diatur, judul chat otomatis, ringkas obrolan panjang otomatis,
  model cadangan, dan mode hemat kuota.

### Alarm
- Alarm Sinau berbunyi seperti jam alarm (layar penuh, getar), bisa juga dipasang di app Jam HP.
- Pengingat presensi, tenggat, dan alarm bangun dari saran jam tidur.

### Tampilan
- Mode terang dan gelap, ikon app alternatif (pink, biru, hijau, hitam).
- Blek yang bisa diketuk untuk info singkat, dan tur perkenalan saat pertama kali dibuka.

---

## Pasang

1. Buka halaman **Releases** repo ini dan unduh file `sinau-N.apk` terbaru (N = nomor build).
2. Buka file APK di HP. Bila diminta, izinkan pemasangan dari sumber ini.
3. Untuk update, pasang APK baru di atas yang lama. Data tetap aman.
   Sinau juga memberi tahu di Beranda bila ada build yang lebih baru.

Bila tombol Unduh dari dalam app tidak bisa dibuka (misalnya repo sedang private), unduh APK dari halaman Releases
dalam keadaan login GitHub.

---

## Setelah pasang

1. **Login** dengan akun SSO PENS di layar login Sinau.
2. Ikuti **tur perkenalan**. Di halaman terakhir, izinkan:
   - Notifikasi
   - Alarm tepat waktu
   - Alarm layar penuh
   - Baterai tanpa batasan
3. **Khusus ColorOS / HP OPPO, realme, OnePlus**: aktifkan juga *Mulai otomatis* untuk Sinau di Setelan HP.
   Tanpa ini, notifikasi dan alarm bisa telat atau tidak muncul.
4. Atur **asisten AI** (lihat bagian berikut) bila ingin memakai Blek.

---

## Mengatur asisten AI

Sinau memakai API dengan format OpenAI dari penyedia pilihanmu. API key-mu sendiri dipakai langsung dari HP
ke penyedia, tanpa server perantara.

| Penyedia | Ambil API key | Catatan |
|---|---|---|
| **Gemini** (bawaan) | aistudio.google.com/app/apikey | Ada kuota gratis. Mendukung gambar dan audio (rekam kuliah). |
| **Groq** | console.groq.com/keys | Cepat. Rekam kuliah memakai Whisper dari Groq. |
| **OpenRouter** | openrouter.ai/keys | Banyak pilihan model. |
| **Lainnya** | – | Isi sendiri Base URL dan model (format OpenAI). |

Langkah:

1. Buka **Pengaturan → Asisten AI**, pilih penyedia, lalu tempel API key.
2. Ketuk **Muat model** dan pilih model, atau biarkan model bawaan.
3. Opsional: isi **model cadangan** (dipakai otomatis saat model utama sibuk) dan nyalakan **Hemat kuota**.
4. Ketuk **Simpan**, lalu **Tes**.

Pemakaian hari ini (jumlah permintaan dan token) tampil di bawah pengaturan tersebut.

---

## Persetujuan HP lain (opsional)

Bila diaktifkan, HP baru harus diizinkan pemilik sebelum bisa memakai Sinau, dan tiap HP bisa diberi masa
langganan. Fitur ini **mati** selama
`sinau-online.properties` masih kosong.

1. Buat proyek gratis di [supabase.com](https://supabase.com).
2. Buka **SQL Editor → New query**, tempel isi [`supabase/sinau-online.sql`](supabase/sinau-online.sql),
   ganti `GANTI-SANDI-PEMILIK` di baris paling bawah dengan sandi pemilikmu (minimal 12 karakter), lalu **Run**.
3. Buka **Project Settings → API** dan salin *Project URL* serta *anon/publishable key*.
4. Edit [`sinau-online.properties`](sinau-online.properties) di repo ini:

   ~~~properties
   SUPABASE_URL=https://xxxx.supabase.co
   SUPABASE_ANON_KEY=isi-key-di-sini
   ~~~

   Commit, lalu tunggu GitHub Actions membangun APK baru.
5. Pasang APK baru, ketuk **Aku pemilik app ini**, lalu masukkan sandi pemilik. HP-mu langsung disetujui.

Setelah itu, kelola izin dari **Pengaturan → Akses & versi → Kelola izin HP** (setujui, perpanjang, tolak, cabut, hapus).
Pemilik mendapat notifikasi saat ada permintaan baru dan saat masa langganan sebuah HP habis hari itu.
HP yang sudah disetujui tetap bisa dipakai tanpa internet sampai 14 hari sejak cek izin terakhir.

**Masa langganan** (v1.5): saat menyetujui atau memperpanjang, pilih *2 minggu*, *1 bulan*, *Pilih tanggal…*, atau
*Tanpa batas*. Masa berakhir pukul 23.59 WIB; setelah itu app di HP tersebut terkunci (juga saat offline) sampai
diperpanjang, dan terbuka sendiri begitu diperpanjang. Perpanjang menambah dari akhir masa yang masih berjalan.
Pengguna melihat sisa masanya di Pengaturan dan mendapat pengingat di Beranda 3 hari sebelum habis.

**Sudah memasang Supabase sebelum v1.5?** Jalankan sekali
[`supabase/sinau-online-v1.5.sql`](supabase/sinau-online-v1.5.sql) di SQL Editor. File ini tidak mengubah sandi
pemilik maupun daftar HP; HP yang sudah disetujui menjadi *tanpa batas* sampai kamu atur masanya.
Jangan jalankan ulang `sinau-online.sql` karena baris terakhirnya menimpa sandi pemilik.

**Mengganti sandi pemilik**: jalankan di SQL Editor, lalu di HP pemilik pilih *Keluar dari mode pemilik*
dan masuk lagi dengan sandi baru.

~~~sql
update public.pemilik
set sandi_hash = public.sinau_hash('SANDI-BARU-KAMU')
where id = 1;
~~~

Catatan:
- Key Supabase memang dirancang untuk ditanam di app. Tabelnya dikunci (RLS tanpa policy) dan hanya bisa diakses
  lewat fungsi yang memeriksa kunci perangkat atau sandi pemilik.
- Sandi contoh dan sandi yang lebih pendek dari 12 karakter selalu ditolak.
- Gerbang ini membatasi pemakaian lewat APK biasa, bukan perlindungan dari orang yang memodifikasi APK.
- Proyek Supabase gratis dijeda bila 7 hari tidak dipakai.

---

## Privasi dan keamanan

- **Data kuliah** (jadwal, tugas, materi, catatan, chat) tersimpan di database lokal HP.
- **Cookie login ETHOL** dan **API key AI** dienkripsi dengan kunci Android Keystore.
- **Yang dikirim ke penyedia AI** hanya isi percakapan dan data yang dibaca Blek untuk menjawab
  (misalnya daftar tugas atau isi materi yang ditanyakan), memakai API key-mu sendiri.
- **Rekam kuliah**: audio disimpan di HP dan dikirim ke penyedia AI hanya saat kamu menekan *Transkripsi & ringkas*.
  Minta izin dosen sebelum merekam.
- **Cadangan** (manual dan mingguan) berisi catatan, chat, to-do, kartu belajar, glosarium, stabilo, info dosen,
  memori Blek, serta transkrip dan ringkasan rekaman. Audio dan gambar catatan tidak ikut. File disimpan di folder
  pilihanmu.
- **Persetujuan HP lain** hanya mengirim nama yang kamu ketik, model HP, kode HP acak, dan versi app ke Supabase
  milik pemilik.
- **Jangan commit file HAR** atau data hasil tangkapan ETHOL ke repo, karena berisi nama dan NRP mahasiswa lain.

---

## Izin Android yang dipakai

| Izin | Untuk |
|---|---|
| Internet | ETHOL, AI, cek izin, cek update |
| Notifikasi | Pengingat presensi, tenggat, kuliah berlangsung, ringkasan mingguan |
| Alarm tepat waktu, layar penuh, getar, mulai saat HP menyala | Alarm yang berbunyi tepat dan muncul di layar kunci |
| Abaikan optimasi baterai | Supaya pengingat tidak dihentikan sistem |
| Kalender (baca/tulis) | Sinkron jadwal, to-do, dan blok belajar ke kalender HP (opsional) |
| Akses Jangan Ganggu | Mode senyap otomatis saat kuliah (opsional) |
| Set alarm | Memasang alarm cadangan di app Jam HP (opsional) |
| Wallpaper | Ekspor jadwal jadi wallpaper layar kunci |
| Mikrofon | Rekam kuliah, hanya saat kamu menekan *Mulai merekam* |
| Layanan latar (pemutaran, mikrofon), wake lock | Bunyi alarm dan rekaman yang tetap jalan saat layar mati |

---

## Cara repo ini dibangun

Repo ini tidak dikembangkan dengan Android Studio lokal. Semua perubahan datang sebagai satu file `update.md`:

1. `update.md` berisi file-file lengkap. Setiap file ditulis sebagai judul berisi path di dalam backtick,
   diikuti blok kode berisi seluruh isi file itu.
2. Unggah `update.md` ke akar repo lalu commit.
3. GitHub Actions (`.github/workflows`) menjalankan [`apply_update.py`](apply_update.py): file-file ditulis ke repo,
   `update.md` dihapus, lalu dibuat commit **"Terapkan update"**.
4. Gradle 8.11.1 membangun APK debug, lalu APK diterbitkan ke **Releases** dengan tag `build-N`.

Aturan penting:
- Terapkan update **berurutan** (misalnya v1.4, lalu v1.4.1, lalu v1.5) dan tunggu build sebelumnya selesai.
- File di `.github/` tidak pernah diubah lewat `update.md`.
- Isi file di dalam `update.md` tidak boleh punya baris yang diawali tiga backtick. Untuk blok kode di dokumen
  seperti README ini, pakai `~~~`.
- [`build_project.py`](build_project.py) dan [`sinau.md`](sinau.md) hanya dipakai sekali untuk merakit proyek awal.

Build lokal (opsional):

~~~bash
gradle assembleDebug
# hasil: app/build/outputs/apk/debug/app-debug.apk
~~~

---

## Struktur kode

~~~text
app/src/main/java/id/sinau/
├── ai/       Klien AI (streaming, model cadangan), alat-alat Blek, aksi yang perlu persetujuan,
│             lampiran gambar/dokumen, transkripsi rekaman
├── data/     ETHOL API dan parser, database Room, penyimpanan JSON (to-do & perubahan jadwal,
│             kartu belajar, glosarium, anotasi, rekaman, memori AI), cadangan, libur nasional
├── system/   Alarm dan bunyinya, pengingat harian, widget, sinkron kalender, rutinitas,
│             rekam kuliah, cadangan mingguan, persetujuan online, cek update
└── ui/       Semua layar Jetpack Compose, tema, Blek (maskot), penampil dokumen, markdown
supabase/     SQL untuk persetujuan dan masa langganan HP lain
~~~

Teknologi: Kotlin, Jetpack Compose (Material 3), Room, OkHttp, kotlinx.serialization, WorkManager,
PdfRenderer dan PDFBox (teks dokumen), MediaRecorder (rekam kuliah). Min SDK 26, target SDK 35.

---

## Masalah umum

**Notifikasi atau alarm telat / tidak muncul**
Izinkan semua izin di tur perkenalan (bisa diputar lagi di Pengaturan → Bantuan), matikan optimasi baterai, dan
di ColorOS aktifkan *Mulai otomatis*. Pengingat yang memakai WorkManager bisa tetap telat sekitar 15 menit;
alarm Sinau tidak terpengaruh.

**AI menjawab "Gagal menghubungi AI"**
- `401/403`: API key salah atau kedaluwarsa.
- `429`: batas pemakaian tercapai. Tunggu sebentar, isi model cadangan, atau nyalakan Hemat kuota.
- `400` dengan *thought_signature*: perbarui ke v1.4.1 atau lebih baru.

**PPT/DOC tidak bisa dibuka di Sinau**
Pembukaan pertama butuh internet karena dikonversi lewat ETHOL (bisa sampai sekitar 1 menit). Bila gagal,
Sinau membukanya di app lain.

**Rekaman tidak bisa ditranskripsi**
Pastikan AI sudah diatur dan modelnya mendukung audio (misalnya Gemini Flash), atau pakai Groq.

**Bacakan jawaban memakai suara bahasa Inggris**
Pasang paket suara Bahasa Indonesia di setelan *Text-to-speech* HP.

**Kartu "Versi baru tersedia" tidak pernah muncul**
Pengecekan memakai API GitHub tanpa login, jadi tidak berjalan bila repo private. Build lokal juga tidak dicek.

---

## Riwayat versi

| Versi | Isi utama |
|---|---|
| **1.5** | Masa langganan per HP (2 minggu, 1 bulan, tanggal, tanpa batas), kunci otomatis saat habis, pengingat 3 hari sebelumnya |
| **1.4.1** | Perbaikan AI Gemini 3 (thought_signature hilang saat streaming) |
| **1.4** | Persetujuan HP lain (Supabase), pemberitahuan versi baru dari GitHub Releases |
| **1.3** | AI v2: streaming, format rapi, aksi per jawaban, bacakan, chat per matkul, memori, riwayat aksi + Batalkan, cek sebelum mengusulkan, cari di isi materi, kutipan halaman, model cadangan, hemat kuota, tanya cepat |
| **1.2** | Penampil dokumen baru (zoom, layar penuh, PPT/DOC), stabilo dan catatan halaman, tanya dari halaman, lampiran dokumen di chat, catatan kaya, glosarium, mode persiapan UTS/UAS, rekam kuliah |
| **1.1** | Bagikan dari WA, kuliah berlangsung, saran jam tidur, checklist berangkat, libur nasional, info dosen, ekspor jadwal, widget to-do, cadangan mingguan, ikon alternatif, ketuk Blek, tur perkenalan |
| **1.0** | Widget, ringkasan mingguan, kartu belajar dan kuis, pencarian global, mode gelap, sinkron kalender, mode senyap, foto papan tulis jadi catatan, Wrapped, AI dengan persetujuan aksi, detail kehadiran |

---

Blek adalah maskot orisinal Sinau. Font: Plus Jakarta Sans (SIL Open Font License).
```

### `supabase/sinau-online-v1.5.sql`
```
-- =====================================================================
-- Sinau v1.5 · masa langganan per HP. Jalankan SEKALI di Supabase → SQL Editor → New query → Run.
-- Hanya untuk database yang sudah memakai sinau-online.sql sebelumnya. Aman dijalankan ulang;
-- sandi pemilik dan daftar HP tidak berubah. HP yang sudah disetujui menjadi "tanpa batas" sampai kamu atur masanya.
-- =====================================================================

alter table public.perangkat add column if not exists berlaku_sampai timestamptz;

-- HP mendaftar / melapor. Mengembalikan {status, catatan, sampai, sekarang}.
-- Status 'habis' = disetujui tetapi masa langganan (berlaku_sampai) sudah lewat.
create or replace function public.sinau_daftar(p_id uuid, p_kunci text, p_nama text, p_model text, p_versi text)
returns json language plpgsql security definer set search_path = public as $$
declare
  r public.perangkat;
begin
  if length(coalesce(p_kunci, '')) < 32 then
    raise exception 'kunci tidak valid';
  end if;
  select * into r from public.perangkat where id = p_id;
  if not found then
    if (select count(*) from public.perangkat where status = 'menunggu') >= 50 then
      raise exception 'antrian penuh, coba lagi nanti';
    end if;
    insert into public.perangkat (id, kunci_hash, nama, model, versi, terakhir)
    values (p_id, sinau_hash(p_kunci), left(coalesce(p_nama, ''), 60), left(coalesce(p_model, ''), 60),
            left(coalesce(p_versi, ''), 20), now());
    return json_build_object('status', 'menunggu', 'catatan', '', 'sampai', null, 'sekarang', now());
  end if;
  if r.kunci_hash <> sinau_hash(p_kunci) then
    raise exception 'kunci perangkat salah';
  end if;
  update public.perangkat
     set terakhir = now(),
         versi = left(coalesce(p_versi, ''), 20),
         nama = case when coalesce(p_nama, '') <> '' then left(p_nama, 60) else nama end,
         model = case when coalesce(p_model, '') <> '' then left(p_model, 60) else model end
   where id = p_id;
  return json_build_object(
    'status', case when r.status = 'disetujui' and r.berlaku_sampai is not null and r.berlaku_sampai <= now()
                   then 'habis' else r.status end,
    'catatan', r.catatan, 'sampai', r.berlaku_sampai, 'sekarang', now());
end $$;

-- Daftar semua HP (khusus pemilik).
create or replace function public.sinau_daftar_perangkat(p_sandi text) returns json
language plpgsql security definer set search_path = public as $$
begin
  if not sinau_cek_pemilik(p_sandi) then
    raise exception 'sandi pemilik salah';
  end if;
  return coalesce((
    select json_agg(json_build_object(
      'id', id, 'nama', nama, 'model', model, 'versi', versi, 'status', status,
      'catatan', catatan, 'dibuat', dibuat, 'terakhir', terakhir, 'sampai', berlaku_sampai) order by dibuat desc)
    from public.perangkat), '[]'::json);
end $$;

-- Atur masa langganan (khusus pemilik) dan sekaligus setujui HP-nya.
--   p_hari > 0       : tambah p_hari hari dari akhir masa yang masih berjalan (atau dari hari ini bila sudah habis/belum ada).
--   p_tanggal terisi : berlaku sampai akhir tanggal itu.
--   keduanya kosong  : tanpa batas.
-- Masa selalu berakhir pukul 23.59.59 WIB.
create or replace function public.sinau_masa(p_sandi text, p_id uuid, p_hari int, p_tanggal date) returns boolean
language plpgsql security definer set search_path = public as $$
declare
  r public.perangkat;
  dasar timestamptz;
  baru timestamptz;
begin
  if not sinau_cek_pemilik(p_sandi) then
    raise exception 'sandi pemilik salah';
  end if;
  select * into r from public.perangkat where id = p_id;
  if not found then
    return false;
  end if;
  if coalesce(p_hari, 0) > 0 then
    if p_hari > 400 then
      raise exception 'masa terlalu panjang';
    end if;
    dasar := case when r.status = 'disetujui' and r.berlaku_sampai is not null and r.berlaku_sampai > now()
                  then r.berlaku_sampai else now() end;
    baru := (((dasar at time zone 'Asia/Jakarta')::date + p_hari + 1)::timestamp at time zone 'Asia/Jakarta') - interval '1 second';
  elsif p_tanggal is not null then
    baru := ((p_tanggal + 1)::timestamp at time zone 'Asia/Jakarta') - interval '1 second';
  else
    baru := null;
  end if;
  update public.perangkat
     set status = 'disetujui', berlaku_sampai = baru, diubah = now()
   where id = p_id;
  return true;
end $$;

grant execute on function public.sinau_masa(text, uuid, int, date) to anon, authenticated;

-- Minta Supabase memuat ulang daftar fungsi supaya sinau_masa langsung bisa dipanggil app.
notify pgrst, 'reload schema';
```

### `supabase/sinau-online.sql`
```
-- =====================================================================
-- Sinau · persetujuan & masa langganan HP lain. Jalankan SEKALI di Supabase → SQL Editor → New query → Run.
-- WAJIB: ganti 'GANTI-SANDI-PEMILIK' di bagian paling bawah dengan sandi pemilikmu (minimal 12 karakter).
-- Sandi ini dipakai di app (Pengaturan → Akses & versi → Aku pemilik). Jangan tulis sandi di repo.
-- Sudah pernah menjalankan file ini sebelum v1.5? Jangan jalankan ulang (sandi pemilik akan tertimpa);
-- cukup jalankan supabase/sinau-online-v1.5.sql.
-- =====================================================================

create table if not exists public.perangkat (
  id uuid primary key,
  kunci_hash text not null,
  nama text not null default '',
  model text not null default '',
  versi text not null default '',
  status text not null default 'menunggu'
    check (status in ('menunggu', 'disetujui', 'ditolak', 'dicabut')),
  catatan text not null default '',
  dibuat timestamptz not null default now(),
  diubah timestamptz not null default now(),
  terakhir timestamptz,
  berlaku_sampai timestamptz -- null = tanpa batas
);

create table if not exists public.pemilik (
  id int primary key default 1 check (id = 1),
  sandi_hash text not null
);

alter table public.perangkat add column if not exists berlaku_sampai timestamptz;

-- Tabel dikunci: tidak ada policy, jadi app tidak bisa membaca/mengubah langsung.
-- Semua akses lewat fungsi di bawah (security definer).
alter table public.perangkat enable row level security;
alter table public.pemilik enable row level security;
revoke all on public.perangkat from anon, authenticated;
revoke all on public.pemilik from anon, authenticated;

create or replace function public.sinau_hash(t text) returns text
language sql immutable set search_path = public as $$
  select encode(sha256(convert_to(coalesce(t, ''), 'UTF8')), 'hex')
$$;

-- HP mendaftar / melapor. Mengembalikan {status, catatan, sampai, sekarang}.
-- Status 'habis' = disetujui tetapi masa langganan (berlaku_sampai) sudah lewat.
create or replace function public.sinau_daftar(p_id uuid, p_kunci text, p_nama text, p_model text, p_versi text)
returns json language plpgsql security definer set search_path = public as $$
declare
  r public.perangkat;
begin
  if length(coalesce(p_kunci, '')) < 32 then
    raise exception 'kunci tidak valid';
  end if;
  select * into r from public.perangkat where id = p_id;
  if not found then
    if (select count(*) from public.perangkat where status = 'menunggu') >= 50 then
      raise exception 'antrian penuh, coba lagi nanti';
    end if;
    insert into public.perangkat (id, kunci_hash, nama, model, versi, terakhir)
    values (p_id, sinau_hash(p_kunci), left(coalesce(p_nama, ''), 60), left(coalesce(p_model, ''), 60),
            left(coalesce(p_versi, ''), 20), now());
    return json_build_object('status', 'menunggu', 'catatan', '', 'sampai', null, 'sekarang', now());
  end if;
  if r.kunci_hash <> sinau_hash(p_kunci) then
    raise exception 'kunci perangkat salah';
  end if;
  update public.perangkat
     set terakhir = now(),
         versi = left(coalesce(p_versi, ''), 20),
         nama = case when coalesce(p_nama, '') <> '' then left(p_nama, 60) else nama end,
         model = case when coalesce(p_model, '') <> '' then left(p_model, 60) else model end
   where id = p_id;
  return json_build_object(
    'status', case when r.status = 'disetujui' and r.berlaku_sampai is not null and r.berlaku_sampai <= now()
                   then 'habis' else r.status end,
    'catatan', r.catatan, 'sampai', r.berlaku_sampai, 'sekarang', now());
end $$;

create or replace function public.sinau_cek_pemilik(p_sandi text) returns boolean
language sql security definer set search_path = public as $$
  -- Sandi contoh dan sandi pendek selalu ditolak, jadi lupa mengganti sandi tidak membuka akses pemilik.
  select coalesce(p_sandi, '') <> 'GANTI-SANDI-PEMILIK' and length(coalesce(p_sandi, '')) >= 12
     and exists (select 1 from public.pemilik where sandi_hash = sinau_hash(p_sandi))
$$;

-- Daftar semua HP (khusus pemilik).
create or replace function public.sinau_daftar_perangkat(p_sandi text) returns json
language plpgsql security definer set search_path = public as $$
begin
  if not sinau_cek_pemilik(p_sandi) then
    raise exception 'sandi pemilik salah';
  end if;
  return coalesce((
    select json_agg(json_build_object(
      'id', id, 'nama', nama, 'model', model, 'versi', versi, 'status', status,
      'catatan', catatan, 'dibuat', dibuat, 'terakhir', terakhir, 'sampai', berlaku_sampai) order by dibuat desc)
    from public.perangkat), '[]'::json);
end $$;

-- Setujui / tolak / cabut / hapus (khusus pemilik). p_status: disetujui | ditolak | dicabut | menunggu | hapus
create or replace function public.sinau_atur(p_sandi text, p_id uuid, p_status text, p_catatan text) returns boolean
language plpgsql security definer set search_path = public as $$
begin
  if not sinau_cek_pemilik(p_sandi) then
    raise exception 'sandi pemilik salah';
  end if;
  if p_status = 'hapus' then
    delete from public.perangkat where id = p_id;
    return found;
  end if;
  update public.perangkat
     set status = p_status, catatan = coalesce(p_catatan, catatan), diubah = now()
   where id = p_id;
  return found;
end $$;

-- Atur masa langganan (khusus pemilik) dan sekaligus setujui HP-nya.
--   p_hari > 0       : tambah p_hari hari dari akhir masa yang masih berjalan (atau dari hari ini bila sudah habis/belum ada).
--   p_tanggal terisi : berlaku sampai akhir tanggal itu.
--   keduanya kosong  : tanpa batas.
-- Masa selalu berakhir pukul 23.59.59 WIB.
create or replace function public.sinau_masa(p_sandi text, p_id uuid, p_hari int, p_tanggal date) returns boolean
language plpgsql security definer set search_path = public as $$
declare
  r public.perangkat;
  dasar timestamptz;
  baru timestamptz;
begin
  if not sinau_cek_pemilik(p_sandi) then
    raise exception 'sandi pemilik salah';
  end if;
  select * into r from public.perangkat where id = p_id;
  if not found then
    return false;
  end if;
  if coalesce(p_hari, 0) > 0 then
    if p_hari > 400 then
      raise exception 'masa terlalu panjang';
    end if;
    dasar := case when r.status = 'disetujui' and r.berlaku_sampai is not null and r.berlaku_sampai > now()
                  then r.berlaku_sampai else now() end;
    baru := (((dasar at time zone 'Asia/Jakarta')::date + p_hari + 1)::timestamp at time zone 'Asia/Jakarta') - interval '1 second';
  elsif p_tanggal is not null then
    baru := ((p_tanggal + 1)::timestamp at time zone 'Asia/Jakarta') - interval '1 second';
  else
    baru := null;
  end if;
  update public.perangkat
     set status = 'disetujui', berlaku_sampai = baru, diubah = now()
   where id = p_id;
  return true;
end $$;

revoke all on function public.sinau_hash(text) from public, anon, authenticated;
grant execute on function public.sinau_daftar(uuid, text, text, text, text) to anon, authenticated;
grant execute on function public.sinau_cek_pemilik(text) to anon, authenticated;
grant execute on function public.sinau_daftar_perangkat(text) to anon, authenticated;
grant execute on function public.sinau_atur(text, uuid, text, text) to anon, authenticated;
grant execute on function public.sinau_masa(text, uuid, int, date) to anon, authenticated;

-- Sandi pemilik (GANTI dulu!). Menjalankan ulang baris ini = mengganti sandi.
insert into public.pemilik (id, sandi_hash)
values (1, public.sinau_hash('GANTI-SANDI-PEMILIK'))
on conflict (id) do update set sandi_hash = excluded.sandi_hash;
```
