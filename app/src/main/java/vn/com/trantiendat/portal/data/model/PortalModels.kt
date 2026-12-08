package vn.com.trantiendat.portal.data.model

import com.google.gson.JsonArray
import com.google.gson.JsonObject

data class PortalUser(
    val id: Int = 0,
    val name: String = "",
    val email: String = "",
    val dept: String = "",
    val title: String = "",
    val phone: String = "",
    val code: String = "",
    val avatar: String = "",
    val role: String = "",
    val roleLabel: String = ""
)

data class SyncBadges(
    val mail: Int = 0,
    val chat: Int = 0,
    val notice: Int = 0,
    val task: Int = 0
)

data class SyncRevision(
    val mail: String = "",
    val dm: String = "",
    val team: String = "",
    val notice: String = "",
    val task: String = "",
    val att: String = "",
    val it: String = "",
    val theme: String = ""
)

data class SyncResponse(
    val ok: Boolean = false,
    val now: String = "",
    val badges: SyncBadges = SyncBadges(),
    val rev: SyncRevision = SyncRevision(),
    val task_today: Int = 0
)

data class SduiScreen(
    val ok: Boolean = false,
    val title: String = "",
    val tabs: List<SduiTab> = emptyList(),
    val activeTab: String = "",
    val blocks: List<JsonObject> = emptyList()
)

data class SduiTab(
    val v: String,
    val label: String
)

fun JsonObject.parseSduiScreen(): SduiScreen {
    val ok = this.get("ok")?.asBoolean ?: false
    val title = this.get("title")?.asString.orEmpty()
    val tabsList = mutableListOf<SduiTab>()
    var active = ""
    if (this.has("tabs") && this.get("tabs").isJsonObject) {
        val tObj = this.getAsJsonObject("tabs")
        active = tObj.get("active")?.asString.orEmpty()
        val arr: JsonArray? = tObj.getAsJsonArray("tabs")
        arr?.forEach { el ->
            val o = el.asJsonObject
            tabsList.add(SduiTab(v = o.get("v")?.asString.orEmpty(), label = o.get("label")?.asString.orEmpty()))
        }
    }
    val blocksList = mutableListOf<JsonObject>()
    this.getAsJsonArray("blocks")?.forEach { el ->
        if (el.isJsonObject) blocksList.add(el.asJsonObject)
    }
    return SduiScreen(ok = ok, title = title, tabs = tabsList, activeTab = active, blocks = blocksList)
}
