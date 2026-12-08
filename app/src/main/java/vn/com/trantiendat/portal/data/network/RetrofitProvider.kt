package vn.com.trantiendat.portal.data.network

import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object RetrofitProvider {
    @Volatile
    private var currentBaseUrl: String = ""

    @Volatile
    private var serviceInstance: TtdApiService? = null

    fun getService(sessionManager: SessionManager): TtdApiService {
        val targetUrl = sessionManager.baseUrl
        val existing = serviceInstance
        if (existing != null && currentBaseUrl == targetUrl) {
            return existing
        }
        synchronized(this) {
            val recheck = serviceInstance
            if (recheck != null && currentBaseUrl == targetUrl) {
                return recheck
            }
            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }
            val client = OkHttpClient.Builder()
                .cookieJar(PersistentCookieJar(sessionManager))
                .addInterceptor(PortalAuthInterceptor(sessionManager))
                .addInterceptor(logging)
                .connectTimeout(25, TimeUnit.SECONDS)
                .readTimeout(25, TimeUnit.SECONDS)
                .writeTimeout(25, TimeUnit.SECONDS)
                .build()

            val retrofit = Retrofit.Builder()
                .baseUrl(targetUrl)
                .client(client)
                .addConverterFactory(GsonConverterFactory.create())
                .build()

            val created = retrofit.create(TtdApiService::class.java)
            currentBaseUrl = targetUrl
            serviceInstance = created
            return created
        }
    }
}
