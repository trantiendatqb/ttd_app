package vn.com.trantiendat.portal.data.network

import com.google.gson.JsonObject
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.*

interface TtdApiService {
    @GET("auth/login.php")
    suspend fun fetchLoginForm(): Response<ResponseBody>

    @FormUrlEncoded
    @POST("auth/login.php?next=m")
    suspend fun submitLogin(
        @Field("csrf_token") csrfToken: String,
        @Field("email") email: String,
        @Field("password") password: String
    ): Response<ResponseBody>

    @GET("m/index.php")
    suspend fun fetchMobileSession(): Response<ResponseBody>

    @GET("m/api.php")
    suspend fun syncState(@Query("a") a: String = "sync"): JsonObject

    @GET("m/api.php")
    suspend fun getApi(
        @Query("a") a: String,
        @QueryMap query: Map<String, String> = emptyMap()
    ): JsonObject

    @POST("m/api.php")
    suspend fun postApi(
        @Query("a") a: String,
        @Body body: JsonObject
    ): JsonObject

    @GET("m/mod.php")
    suspend fun getModule(
        @Query("m") module: String,
        @Query("v") view: String = "home",
        @QueryMap query: Map<String, String> = emptyMap()
    ): JsonObject

    @POST("m/mod.php")
    suspend fun postModule(
        @Query("m") module: String,
        @Query("a") action: String,
        @Body body: JsonObject
    ): JsonObject

    @GET("api/tasks.php")
    suspend fun getTasks(
        @Query("action") action: String,
        @QueryMap query: Map<String, String> = emptyMap()
    ): JsonObject

    @POST("api/tasks.php")
    suspend fun postTasks(
        @Query("action") action: String,
        @Body body: JsonObject
    ): JsonObject

    @GET("teams.php")
    suspend fun getTeamsApi(
        @Query("chat_api") chatApi: Int = 1,
        @QueryMap query: Map<String, String> = emptyMap()
    ): JsonObject

    @POST("teams.php")
    @FormUrlEncoded
    suspend fun postTeamChatForm(
        @Query("chat_api") chatApi: Int = 1,
        @FieldMap fields: Map<String, String>
    ): JsonObject

    @GET("api/dm_chat.php")
    suspend fun getDmApi(@QueryMap query: Map<String, String> = emptyMap()): JsonObject

    @POST("api/dm_chat.php")
    suspend fun postDmApi(@Body body: JsonObject): JsonObject
}
