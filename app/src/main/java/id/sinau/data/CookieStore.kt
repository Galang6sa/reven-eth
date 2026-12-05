package id.sinau.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Enkripsi AES-GCM dengan kunci di Android Keystore (kunci tidak pernah keluar dari HP). */
object CryptoBox {
    private const val ALIAS = "sinau_cookies"

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
        )
        return gen.generateKey()
    }

    fun encrypt(plain: ByteArray): ByteArray {
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, key())
        return c.iv + c.doFinal(plain)
    }

    fun decrypt(data: ByteArray): ByteArray {
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, data, 0, 12))
        return c.doFinal(data, 12, data.size - 12)
    }
}

/** Cookie jar OkHttp yang persisten & terenkripsi, khusus cookie ETHOL. */
class CookieStore(context: Context) : CookieJar {
    private val file = File(context.filesDir, "cookies.bin")
    private val base = "https://ethol.pens.ac.id/".toHttpUrl()
    private val jar = linkedMapOf<String, Cookie>()

    init { load() }

    private fun Cookie.id() = "$domain|$path|$name"

    /**
     * Cookie dari server menggantikan cookie bernama sama di path mana pun.
     * Cookie hasil impor WebView semuanya ber-path "/", sedangkan server bisa mengirim ulang cookie refresh
     * dengan path khusus. Tanpa ini jar menyimpan dua cookie bernama sama, server membaca yang lama,
     * refresh gagal, dan sesi dianggap habis tiap ±15 menit.
     */
    @Synchronized
    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        cookies.forEach { c ->
            jar.entries.removeAll { (_, old) -> old.name == c.name && old.domain == c.domain }
            jar[c.id()] = c
        }
        persist()
    }

    /** Ringkasan untuk layar diagnostik: nama, path, dan masa berlaku. Nilai cookie tidak pernah ditampilkan. */
    @Synchronized
    fun summary(): List<String> = jar.values.map { c ->
        val exp = if (c.persistent) java.time.Instant.ofEpochMilli(c.expiresAt).toString().take(16).replace('T', ' ') else "sesi"
        "${c.name} · path ${c.path} · $exp"
    }

    @Synchronized
    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val now = System.currentTimeMillis()
        jar.values.removeAll { it.persistent && it.expiresAt < now }
        return jar.values.filter { it.matches(url) }
    }

    @Synchronized
    fun hasSession() = jar.isNotEmpty()

    /** Salin cookie ETHOL dari WebView setelah login CAS (cek beberapa path, cookie refresh bisa ber-path khusus). */
    @Synchronized
    fun importFromWebView() {
        val cm = android.webkit.CookieManager.getInstance()
        val found = linkedMapOf<String, String>()
        listOf("/", "/api/", "/api/auth/", "/api/auth/refresh").forEach { path ->
            cm.getCookie("https://ethol.pens.ac.id$path")?.split(";")?.forEach { part ->
                val i = part.indexOf('=')
                if (i > 0) found[part.substring(0, i).trim()] = part.substring(i + 1).trim()
            }
        }
        jar.clear()
        found.forEach { (name, value) ->
            val c = Cookie.Builder().name(name).value(value)
                .hostOnlyDomain("ethol.pens.ac.id").path("/").secure().httpOnly().build()
            jar[c.id()] = c
        }
        persist()
    }

    /** alsoWebView=false: sesi CAS tetap ada, jadi login ulang otomatis tanpa password. */
    @Synchronized
    fun clear(alsoWebView: Boolean) {
        jar.clear()
        file.delete()
        if (alsoWebView) android.webkit.CookieManager.getInstance().removeAllCookies(null)
    }

    private fun persist() {
        val text = jar.values.joinToString("\n") { it.toString() }
        file.writeBytes(CryptoBox.encrypt(text.toByteArray()))
    }

    private fun load() {
        if (!file.exists()) return
        runCatching {
            String(CryptoBox.decrypt(file.readBytes()))
                .lineSequence().filter { it.isNotBlank() }
                .mapNotNull { Cookie.parse(base, it) }
                .forEach { jar[it.id()] = it }
        }.onFailure { file.delete() }
    }
}
