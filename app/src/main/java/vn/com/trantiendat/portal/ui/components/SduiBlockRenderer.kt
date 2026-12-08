package vn.com.trantiendat.portal.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.google.gson.JsonArray
import com.google.gson.JsonObject

@Composable
fun SduiBlockRenderer(
    block: JsonObject,
    onNavigateView: (module: String?, view: String, params: Map<String, String>) -> Unit,
    onPostAction: (action: String, payload: JsonObject, confirmMsg: String?) -> Unit,
    onDownloadFile: (path: String, fileName: String) -> Unit
) {
    val type = block.get("t")?.asString ?: return
    val title = block.get("title")?.asString.orEmpty()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        if (title.isNotEmpty()) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }

        when (type) {
            "stats" -> RenderStatsBlock(block.getAsJsonArray("items"))
            "list" -> RenderListBlock(
                items = block.getAsJsonArray("items"),
                emptyText = block.get("empty")?.asString ?: "Chưa có dữ liệu.",
                onNavigateView = onNavigateView
            )
            "table" -> RenderTableBlock(block)
            "kv" -> RenderKvBlock(block.getAsJsonArray("items"))
            "text" -> RenderTextBlock(block)
            "actions" -> RenderActionsBlock(block.getAsJsonArray("items"), onNavigateView, onPostAction, onDownloadFile)
            "form" -> RenderFormBlock(block, onNavigateView, onPostAction)
        }
    }
}

@Composable
private fun RenderStatsBlock(items: JsonArray?) {
    if (items == null) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items.forEach { el ->
            val obj = el.asJsonObject
            val label = obj.get("l")?.asString.orEmpty()
            val value = obj.get("v")?.asString.orEmpty()
            val colorCode = obj.get("c")?.asString.orEmpty()
            val accent = when (colorCode) {
                "good" -> Color(0xFF0F9D58)
                "bad" -> Color(0xFFD92D20)
                "warn" -> Color(0xFFC77700)
                "info" -> Color(0xFF1D6FD8)
                else -> MaterialTheme.colorScheme.primary
            }
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.widthIn(min = 140.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(label, style = MaterialTheme.typography.labelMedium, color = Color.Gray)
                    Spacer(Modifier.height(4.dp))
                    Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = accent)
                }
            }
        }
    }
}

@Composable
private fun RenderListBlock(
    items: JsonArray?,
    emptyText: String,
    onNavigateView: (String?, String, Map<String, String>) -> Unit
) {
    if (items == null || items.size() == 0) {
        Text(emptyText, style = MaterialTheme.typography.bodyMedium, color = Color.Gray)
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { el ->
            val item = el.asJsonObject
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = item.has("open") && item.get("open").isJsonObject) {
                        val openObj = item.getAsJsonObject("open")
                        val v = openObj.get("v")?.asString ?: "home"
                        val m = if (openObj.has("m") && !openObj.get("m").isJsonNull) openObj.get("m").asString else null
                        val p = parseParams(openObj.getAsJsonObject("p"))
                        onNavigateView(m, v, p)
                    },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = item.get("title")?.asString.orEmpty(),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        if (item.has("badge") && !item.get("badge").isJsonNull) {
                            val badge = item.get("badge").asString
                            if (badge.isNotEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = badge,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                    if (item.has("sub") && !item.get("sub").isJsonNull) {
                        val sub = item.get("sub").asString
                        if (sub.isNotEmpty()) {
                            Spacer(Modifier.height(4.dp))
                            Text(sub, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (item.has("meta") && !item.get("meta").isJsonNull) {
                        val meta = item.get("meta").asString
                        if (meta.isNotEmpty()) {
                            Spacer(Modifier.height(4.dp))
                            Text(meta, style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RenderTableBlock(block: JsonObject) {
    val cols = block.getAsJsonArray("cols") ?: return
    val rows = block.getAsJsonArray("rows") ?: return
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(12.dp)
        ) {
            Row(modifier = Modifier.background(MaterialTheme.colorScheme.surfaceVariant).padding(8.dp)) {
                cols.forEach { col ->
                    Text(
                        text = if (col.isJsonNull) "" else col.asString,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.width(135.dp).padding(end = 8.dp)
                    )
                }
            }
            rows.forEach { rowEl ->
                if (rowEl.isJsonArray) {
                    val row = rowEl.asJsonArray
                    Row(modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp)) {
                        row.forEach { cell ->
                            Text(
                                text = if (cell.isJsonNull) "" else cell.asString,
                                modifier = Modifier.width(135.dp).padding(end = 8.dp),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun RenderKvBlock(items: JsonArray?) {
    if (items == null) return
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items.forEach { el ->
                val obj = el.asJsonObject
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(obj.get("k")?.asString.orEmpty(), color = Color.Gray, style = MaterialTheme.typography.bodyMedium)
                    Text(obj.get("v")?.asString.orEmpty(), fontWeight = FontWeight.Medium, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun RenderTextBlock(block: JsonObject) {
    Text(
        text = block.get("text")?.asString.orEmpty(),
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.padding(vertical = 4.dp)
    )
}

@Composable
private fun RenderActionsBlock(
    items: JsonArray?,
    onNavigateView: (String?, String, Map<String, String>) -> Unit,
    onPostAction: (String, JsonObject, String?) -> Unit,
    onDownloadFile: (path: String, fileName: String) -> Unit
) {
    if (items == null) return
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.forEach { el ->
            val act = el.asJsonObject
            val label = act.get("label")?.asString.orEmpty()
            val kind = act.get("kind")?.asString.orEmpty()
            Button(onClick = {
                when (kind) {
                    "view" -> onNavigateView(
                        if (act.has("m") && !act.get("m").isJsonNull) act.get("m").asString else null,
                        act.get("v")?.asString ?: "home",
                        parseParams(if (act.has("p") && act.get("p").isJsonObject) act.getAsJsonObject("p") else null)
                    )
                    "post" -> onPostAction(
                        act.get("a")?.asString.orEmpty(),
                        if (act.has("p") && act.get("p").isJsonObject) act.getAsJsonObject("p") else JsonObject(),
                        if (act.has("confirm") && !act.get("confirm").isJsonNull) act.get("confirm").asString else null
                    )
                    "file" -> onDownloadFile(
                        act.get("path")?.asString.orEmpty(),
                        act.get("name")?.asString ?: "export.xlsx"
                    )
                }
            }) {
                Text(label)
            }
        }
    }
}

@Composable
private fun RenderFormBlock(
    block: JsonObject,
    onNavigateView: (String?, String, Map<String, String>) -> Unit,
    onPostAction: (String, JsonObject, String?) -> Unit
) {
    val fields = block.getAsJsonArray("fields") ?: return
    val submit = block.getAsJsonObject("submit") ?: return
    val formState = remember(block) {
        mutableStateMapOf<String, String>().apply {
            fields.forEach { f ->
                val obj = f.asJsonObject
                val k = obj.get("k")?.asString.orEmpty()
                val v = if (obj.has("value") && !obj.get("value").isJsonNull) obj.get("value").asString else ""
                put(k, v)
            }
        }
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            fields.forEach { f ->
                val obj = f.asJsonObject
                val k = obj.get("k")?.asString.orEmpty()
                val label = obj.get("label")?.asString.orEmpty()
                val fieldType = obj.get("type")?.asString ?: "text"

                OutlinedTextField(
                    value = formState[k].orEmpty(),
                    onValueChange = { formState[k] = it },
                    label = { Text(label) },
                    visualTransformation = if (fieldType == "password") PasswordVisualTransformation() else VisualTransformation.None,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Button(
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val kind = submit.get("kind")?.asString.orEmpty()
                    val confirm = if (submit.has("confirm") && !submit.get("confirm").isJsonNull) submit.get("confirm").asString else null
                    if (kind == "view") {
                        val merged = parseParams(if (submit.has("p") && submit.get("p").isJsonObject) submit.getAsJsonObject("p") else null).toMutableMap()
                        merged.putAll(formState)
                        onNavigateView(
                            if (submit.has("m") && !submit.get("m").isJsonNull) submit.get("m").asString else null,
                            submit.get("v")?.asString ?: "home",
                            merged
                        )
                    } else if (kind == "post") {
                        val payload = (if (submit.has("p") && submit.get("p").isJsonObject) submit.getAsJsonObject("p") else JsonObject()).deepCopy()
                        formState.forEach { (k, v) -> payload.addProperty(k, v) }
                        onPostAction(submit.get("a")?.asString.orEmpty(), payload, confirm)
                    }
                }
            ) {
                Text(submit.get("label")?.asString ?: "Gửi")
            }
        }
    }
}

private fun parseParams(obj: JsonObject?): Map<String, String> {
    if (obj == null) return emptyMap()
    return obj.entrySet().associate { it.key to (if (it.value.isJsonNull) "" else it.value.asString) }
}
