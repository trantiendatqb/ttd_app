package vn.com.trantiendat.portal.data.repository

import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vn.com.trantiendat.portal.data.model.PortalUser
import vn.com.trantiendat.portal.data.model.SyncResponse
import vn.com.trantiendat.portal.data.network.RetrofitProvider
import vn.com.trantiendat.portal.data.network.SessionManager
import java.util.regex.Pattern

class PortalRepository(private val sessionManager: SessionManager) {
    private val gson = Gson()
    private val api get() = RetrofitProvider.getService(sessionManager)

    private fun extractCsrf(html: String): String {
        val p1 = Pattern.compile("name=[\"']csrf_token[\"'][^>]*value=[\"']([^\"']+)[\"']", Pattern.CASE_INSENSITIVE).matcher(html)
        if (p1.find()) return p1.group(1) ?: ""
        val p2 = Pattern.compile("value=[\"']([^\"']+)[\"'][^>]*name=[\"']csrf_token[\"']", Pattern.CASE_INSENSITIVE).matcher(html)
        if (p2.find()) return p2.group(1) ?: ""
        val p3 = Pattern.compile("csrfToken\s*[:=]\s*[\"']([^\"']+)[\"']", Pattern.CASE_INSENSITIVE).matcher(html)
        if (p3.find()) return p3.group(1) ?: ""
        val p4 = Pattern.compile("csrf\s*[:=]\s*[\"']([^\"']+)[\"']", Pattern.CASE_INSENSITIVE).matcher(html)
        if (p4.find()) return p4.group(1) ?: ""
        return ""
    }

    private fun extractMe(html: String): PortalUser {
        val nameM = Pattern.compile("\"name\"\s*:\s*\"([^\"]*)\"").matcher(html)
        val emailM = Pattern.compile("\"email\"\s*:\s*\"([^\"]*)\"").matcher(html)
        val deptM = Pattern.compile("\"dept\"\s*:\s*\"([^\"]*)\"").matcher(html)
        val titleM = Pattern.compile("\"title\"\s*:\s*\"([^\"]*)\"").matcher(html)
        val roleM = Pattern.compile("\"roleLabel\"\s*:\s*\"([^\"]*)\"").matcher(html)
        return PortalUser(
            name = if (nameM.find()) nameM.group(1) ?: "" else "",
            email = if (emailM.find()) emailM.group(1) ?: sessionManager.savedEmail else sessionManager.savedEmail,
            dept = if (deptM.find()) deptM.group(1) ?: "" else "",
            title = if (titleM.find()) titleM.group(1) ?: "" else "",
            roleLabel = if (roleM.find()) roleM.group(1) ?: "" else ""
        )
    }

    suspend fun login(email: String, password: String): Result<PortalUser> = withContext(Dispatchers.IO) {
        try {
            val loginPageResp = api.fetchLoginForm()
            val html1 = loginPageResp.body()?.string().orEmpty()
            val token = extractCsrf(html1)
            if (token.isNotEmpty()) {
                sessionManager.csrfToken = token
            }

            val postResp = api.submitLogin(token, email.trim(), password)
            val html2 = postResp.body()?.string().orEmpty()
            val nextToken = extractCsrf(html2)
            if (nextToken.isNotEmpty()) {
                sessionManager.csrfToken = nextToken
            }

            val mobileResp = api.fetchMobileSession()
            val mobileHtml = mobileResp.body()?.string().orEmpty()
            val mobileToken = extractCsrf(mobileHtml)
            if (mobileToken.isNotEmpty()) {
                sessionManager.csrfToken = mobileToken
            }

            val syncObj = api.syncState("sync")
            if (!syncObj.has("ok") || !syncObj.get("ok").asBoolean) {
                return@withContext Result.failure(Exception("Sai tài khoản/mật khẩu hoặc phiên chưa được kích hoạt."))
            }

            sessionManager.savedEmail = email.trim()
            sessionManager.isLoggedIn = true
            val user = extractMe(mobileHtml)
            Result.success(user)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sync(): Result<SyncResponse> = withContext(Dispatchers.IO) {
        try {
            val raw = api.syncState("sync")
            val parsed = gson.fromJson(raw, SyncResponse::class.java)
            if (!parsed.ok) Result.failure(Exception("Phiên đăng nhập hết hạn.")) else Result.success(parsed)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getHome(): Result<JsonObject> = withContext(Dispatchers.IO) {
        runCatching { api.getApi("home") }
    }

    suspend fun getMailList(box: String = "inbox", q: String = "", offset: Int = 0): Result<JsonObject> = withContext(Dispatchers.IO) {
        runCatching {
            val params = mutableMapOf("box" to box, "offset" to offset.toString(), "limit" to "25")
            if (q.isNotBlank()) params["q"] = q
            api.getApi("mail_list", params)
        }
    }

    suspend fun sendMail(toIds: List<Int>, subject: String, body: String): Result<JsonObject> = withContext(Dispatchers.IO) {
        runCatching {
            val obj = JsonObject().apply {
                addProperty("subject", subject)
                addProperty("body", body)
                val arr = JsonArray()
                toIds.forEach { arr.add(it) }
                add("to", arr)
            }
            api.postApi("mail_send", obj)
        }
    }

    suspend fun getAttendance(period: String = ""): Result<JsonObject> = withContext(Dispatchers.IO) {
        runCatching {
            val q = if (period.isNotBlank()) mapOf("period" to period) else emptyMap()
            api.getApi("att", q)
        }
    }

    suspend fun attendanceAction(action: String): Result<JsonObject> = withContext(Dispatchers.IO) {
        runCatching { api.postApi(action, JsonObject()) }
    }

    suspend fun getItTickets(): Result<JsonObject> = withContext(Dispatchers.IO) {
        runCatching { api.getApi("it_list") }
    }

    suspend fun createItTicket(category: String, priority: String, title: String, desc: String): Result<JsonObject> = withContext(Dispatchers.IO) {
        runCatching {
            val obj = JsonObject().apply {
                addProperty("category", category)
                addProperty("priority", priority)
                addProperty("title", title)
                addProperty("description", desc)
            }
            api.postApi("it_create", obj)
        }
    }

    suspend fun getTasksRange(from: String, to: String, scope: String = "mine"): Result<JsonObject> = withContext(Dispatchers.IO) {
        runCatching {
            api.getTasks("range", mapOf("from" to from, "to" to to, "scope" to scope))
        }
    }

    suspend fun updateTaskStatus(taskId: Int, status: String): Result<JsonObject> = withContext(Dispatchers.IO) {
        runCatching {
            val body = JsonObject().apply {
                addProperty("id", taskId)
                addProperty("status", status)
            }
            api.postTasks("status", body)
        }
    }

    suspend fun getModule(module: String, view: String = "home", params: Map<String, String> = emptyMap()): Result<JsonObject> = withContext(Dispatchers.IO) {
        runCatching { api.getModule(module, view, params) }
    }

    suspend fun postModule(module: String, action: String, payload: JsonObject): Result<JsonObject> = withContext(Dispatchers.IO) {
        runCatching { api.postModule(module, action, payload) }
    }

    suspend fun getTeams(): Result<JsonObject> = withContext(Dispatchers.IO) {
        runCatching { api.getTeamsApi(1, mapOf("act" to "list")) }
    }

    suspend fun getTeamMessages(teamId: Int): Result<JsonObject> = withContext(Dispatchers.IO) {
        runCatching { api.getApi("team_tail", mapOf("team_id" to teamId.toString())) }
    }

    suspend fun sendTeamMessage(teamId: Int, text: String): Result<JsonObject> = withContext(Dispatchers.IO) {
        runCatching {
            api.postTeamChatForm(
                1,
                mapOf(
                    "act" to "send",
                    "team_id" to teamId.toString(),
                    "body" to text,
                    "csrf_token" to sessionManager.csrfToken
                )
            )
        }
    }
}
