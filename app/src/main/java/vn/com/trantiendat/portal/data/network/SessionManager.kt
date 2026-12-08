package vn.com.trantiendat.portal.data.network

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.Response

class SessionManager(context: Context) {
    private val masterKey = MasterKey.Builder(context)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    private val prefs = EncryptedSharedPreferences.create(
        context,
        "ttd_portal_secure_prefs",
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_GCM,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    var baseUrl: String
        get() = prefs.getString("base_url", "https://trantiendat.com.vn/") ?: "https://trantiendat.com.vn/"
        set(value) {
            val normalized = if (value.endsWith("/")) value else "$value/"
            prefs.edit().putString("base_url", normalized).apply()
        }

    var csrfToken: String
        get() = prefs.getString("csrf_token", "") ?: ""
        set(value) {
            prefs.edit().putString("csrf_token", value).apply()
        }

    var savedEmail: String
        get() = prefs.getString("saved_email", "") ?: ""
        set(value) {
            prefs.edit().putString("saved_email", value).apply()
        }

    var isLoggedIn: Boolean
        get() = prefs.getBoolean("is_logged_in", false)
        set(value) {
            prefs.edit().putBoolean("is_logged_in", value).apply()
        }

    fun clearSession() {
        prefs.edit()
            .putBoolean("is_logged_in", false)
            .remove("csrf_token")
            .remove("cookies_json")
            .apply()
    }

    fun saveCookies(cookies: List<Cookie>) {
        val serialized = cookies.joinToString(";;") { c ->
            "${c.name}|${c.value}|${c.domain}|${c.path}|${c.expiresAt}|${c.secure}|${c.httpOnly}"
        }
        prefs.edit().putString("cookies_json", serialized).apply()
    }

    fun loadCookies(): MutableList<Cookie> {
        val raw = prefs.getString("cookies_json", "") ?: ""
        if (raw.isEmpty()) return mutableListOf()
        val now = System.currentTimeMillis()
        return raw.split(";;").mapNotNull { part ->
            val tokens = part.split("|")
            if (tokens.size < 7) return@mapNotNull null
            val expiresAt = tokens[4].toLongOrNull() ?: (now + 86_400_000L)
            if (expiresAt < now) return@mapNotNull null
            Cookie.Builder()
                .name(tokens[0])
                .value(tokens[1])
                .domain(tokens[2])
                .path(tokens[3])
                .expiresAt(expiresAt)
                .apply {
                    if (tokens[5].toBoolean()) secure()
                    if (tokens[6].toBoolean()) httpOnly()
                }
                .build()
        }.toMutableList()
    }
}

class PersistentCookieJar(private val sessionManager: SessionManager) : CookieJar {
    private val cache = mutableMapOf<String, MutableList<Cookie>>()

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        val list = cache.getOrPut(url.host) { sessionManager.loadCookies() }
        cookies.forEach { newCookie ->
            list.removeAll { it.name == newCookie.name && it.domain == newCookie.domain }
            list.add(newCookie)
        }
        sessionManager.saveCookies(list)
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val list = cache.getOrPut(url.host) { sessionManager.loadCookies() }
        val now = System.currentTimeMillis()
        val valid = list.filter { it.expiresAt >= now }
        cache[url.host] = valid.toMutableList()
        return valid
    }

    fun clear() {
        cache.clear()
        sessionManager.clearSession()
    }
}

class PortalAuthInterceptor(private val sessionManager: SessionManager) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val req = chain.request()
        val builder = req.newBuilder()
            .header("Accept", "application/json, text/html, */*")
            .header("X-Requested-With", "XMLHttpRequest")
        if (req.method.equals("POST", ignoreCase = true) && sessionManager.csrfToken.isNotEmpty()) {
            builder.header("X-CSRF-Token", sessionManager.csrfToken)
        }
        return chain.proceed(builder.build())
    }
}
