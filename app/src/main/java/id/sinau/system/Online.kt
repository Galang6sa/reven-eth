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
