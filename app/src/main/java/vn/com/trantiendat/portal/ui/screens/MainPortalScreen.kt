package vn.com.trantiendat.portal.ui.screens

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.google.gson.JsonObject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import vn.com.trantiendat.portal.data.model.PortalUser
import vn.com.trantiendat.portal.data.model.parseSduiScreen
import vn.com.trantiendat.portal.data.network.SessionManager
import vn.com.trantiendat.portal.data.repository.PortalRepository
import vn.com.trantiendat.portal.data.sync.SyncEngine
import vn.com.trantiendat.portal.ui.components.SduiBlockRenderer

private enum class PortalDestination(val route: String, val label: String) {
    HOME("home", "Trang chủ"),
    MAIL("mail", "Thư"),
    TASKS("tasks", "Công việc"),
    CHAT("chat", "Chat"),
    ATT_IT("att_it", "Công & CNTT"),
    MODULE("module", "Phân hệ")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainPortalScreen(
    initialUser: PortalUser,
    sessionManager: SessionManager,
    repository: PortalRepository,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val syncEngine = remember { SyncEngine(repository, scope, 5000L) }
    val syncData by syncEngine.syncState.collectAsState()

    var currentDest by remember { mutableStateOf(PortalDestination.HOME) }
    var activeModule by remember { mutableStateOf("exec") }
    var activeView by remember { mutableStateOf("home") }
    var moduleParams by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var snackbarMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        syncEngine.start()
    }
    DisposableEffect(Unit) {
        onDispose { syncEngine.stop() }
    }

    val drawerModules = listOf(
        Triple("exec", "home", "Ban Điều Hành"),
        Triple("hr", "home", "Nhân sự (HR)"),
        Triple("acct", "home", "Kế toán"),
        Triple("media", "home", "Truyền thông"),
        Triple("cal", "home", "Lịch biểu"),
        Triple("lookup", "home", "Tra cứu công khai"),
        Triple("dangbo", "home", "Đảng bộ"),
        Triple("admin", "users", "Quản trị hệ thống"),
        Triple("profile", "home", "Hồ sơ cá nhân")
    )

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                Spacer(Modifier.height(16.dp))
                Text(
                    text = initialUser.name.ifBlank { sessionManager.savedEmail },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                Text(
                    text = "${initialUser.dept} ${if (initialUser.title.isNotBlank()) "· ${initialUser.title}" else ""}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                drawerModules.forEach { (modKey, viewKey, modLabel) ->
                    NavigationDrawerItem(
                        label = { Text(modLabel) },
                        selected = currentDest == PortalDestination.MODULE && activeModule == modKey,
                        onClick = {
                            activeModule = modKey
                            activeView = viewKey
                            moduleParams = emptyMap()
                            currentDest = PortalDestination.MODULE
                            scope.launch { drawerState.close() }
                        },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                NavigationDrawerItem(
                    label = { Text("Đăng xuất") },
                    selected = false,
                    onClick = {
                        syncEngine.stop()
                        sessionManager.clearSession()
                        onLogout()
                    },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }
        }
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(currentDest.label) },
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(Icons.Default.Menu, contentDescription = "Menu")
                        }
                    },
                    actions = {
                        Text(
                            text = "Sync 5s",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(end = 12.dp)
                        )
                    }
                )
            },
            bottomBar = {
                NavigationBar {
                    NavigationBarItem(
                        selected = currentDest == PortalDestination.HOME,
                        onClick = { currentDest = PortalDestination.HOME },
                        icon = { Icon(Icons.Default.Home, contentDescription = null) },
                        label = { Text("Trang chủ") }
                    )
                    NavigationBarItem(
                        selected = currentDest == PortalDestination.MAIL,
                        onClick = { currentDest = PortalDestination.MAIL },
                        icon = {
                            BadgedBox(badge = {
                                if (syncData.badges.mail > 0) Badge { Text(syncData.badges.mail.toString()) }
                            }) {
                                Icon(Icons.Default.Email, contentDescription = null)
                            }
                        },
                        label = { Text("Thư") }
                    )
                    NavigationBarItem(
                        selected = currentDest == PortalDestination.TASKS,
                        onClick = { currentDest = PortalDestination.TASKS },
                        icon = {
                            BadgedBox(badge = {
                                if (syncData.badges.task > 0) Badge { Text(syncData.badges.task.toString()) }
                            }) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null)
                            }
                        },
                        label = { Text("Việc") }
                    )
                    NavigationBarItem(
                        selected = currentDest == PortalDestination.CHAT,
                        onClick = { currentDest = PortalDestination.CHAT },
                        icon = {
                            BadgedBox(badge = {
                                if (syncData.badges.chat > 0) Badge { Text(syncData.badges.chat.toString()) }
                            }) {
                                Icon(Icons.Default.Chat, contentDescription = null)
                            }
                        },
                        label = { Text("Chat") }
                    )
                    NavigationBarItem(
                        selected = currentDest == PortalDestination.ATT_IT,
                        onClick = { currentDest = PortalDestination.ATT_IT },
                        icon = { Icon(Icons.Default.Fingerprint, contentDescription = null) },
                        label = { Text("Công/IT") }
                    )
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when (currentDest) {
                    PortalDestination.HOME -> HomeTabContent(repository, syncData.rev.task + syncData.rev.mail + syncData.rev.notice)
                    PortalDestination.MAIL -> MailTabContent(repository, syncData.rev.mail) { snackbarMessage = it }
                    PortalDestination.TASKS -> TasksTabContent(repository, syncData.rev.task) { snackbarMessage = it }
                    PortalDestination.CHAT -> ChatTabContent(repository, syncData.rev.dm + syncData.rev.team) { snackbarMessage = it }
                    PortalDestination.ATT_IT -> AttendanceItTabContent(repository, syncData.rev.att + syncData.rev.it) { snackbarMessage = it }
                    PortalDestination.MODULE -> DynamicSduiModuleTab(
                        context = context,
                        scope = scope,
                        sessionManager = sessionManager,
                        repository = repository,
                        module = activeModule,
                        view = activeView,
                        params = moduleParams,
                        onNavigateView = { targetMod, targetView, newParams ->
                            if (!targetMod.isNullOrBlank()) activeModule = targetMod
                            activeView = targetView
                            moduleParams = newParams
                        },
                        onMessage = { snackbarMessage = it }
                    )
                }

                if (snackbarMessage != null) {
                    AlertDialog(
                        onDismissRequest = { snackbarMessage = null },
                        confirmButton = {
                            TextButton(onClick = { snackbarMessage = null }) { Text("Đóng") }
                        },
                        title = { Text("Thông báo hệ thống") },
                        text = { Text(snackbarMessage.orEmpty()) }
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeTabContent(repository: PortalRepository, revKey: String) {
    var data by remember { mutableStateOf<JsonObject?>(null) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(revKey) {
        loading = true
        repository.getHome().onSuccess { data = it }
        loading = false
    }

    if (loading && data == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val tasks = data?.getAsJsonArray("tasks")
    val mails = data?.getAsJsonArray("mails")
    val notices = data?.getAsJsonArray("notices")

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Công việc hôm nay (${tasks?.size() ?: 0})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        if (tasks != null && tasks.size() > 0) {
            items(tasks.toList()) { el ->
                val t = el.asJsonObject
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text(t.get("title")?.asString.orEmpty(), fontWeight = FontWeight.SemiBold)
                        Text("Hạn: ${t.get("due_date")?.asString ?: "—"} · ${t.get("status")?.asString ?: ""}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        } else {
            item { Text("Không có công việc nào hôm nay.", style = MaterialTheme.typography.bodyMedium) }
        }

        item {
            Text("Thư nội bộ mới nhất", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        if (mails != null && mails.size() > 0) {
            items(mails.toList()) { el ->
                val m = el.asJsonObject
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text(m.get("subject")?.asString.orEmpty(), fontWeight = FontWeight.SemiBold)
                        Text("Từ: ${m.get("sender_name")?.asString ?: ""}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        item {
            Text("Thông báo hệ thống", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        if (notices != null && notices.size() > 0) {
            items(notices.toList()) { el ->
                val n = el.asJsonObject
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text(n.get("title")?.asString.orEmpty(), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun MailTabContent(repository: PortalRepository, revKey: String, onMessage: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var box by remember { mutableStateOf("inbox") }
    var itemsList by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var showCompose by remember { mutableStateOf(false) }
    var toIdsRaw by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }

    LaunchedEffect(box, revKey) {
        repository.getMailList(box).onSuccess { obj ->
            val arr = obj.getAsJsonArray("items")
            itemsList = arr?.map { it.asJsonObject } ?: emptyList()
        }
    }

    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("inbox" to "Hộp thư đến", "sent" to "Đã gửi", "drafts" to "Nháp").forEach { (key, label) ->
                FilterChip(selected = box == key, onClick = { box = key }, label = { Text(label) })
            }
            Button(onClick = { showCompose = !showCompose }) {
                Text(if (showCompose) "Đóng" else "Soạn thư")
            }
        }

        if (showCompose) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = toIdsRaw, onValueChange = { toIdsRaw = it }, label = { Text("ID người nhận (vd: 1,2)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Tiêu đề") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Nội dung") }, modifier = Modifier.fillMaxWidth())
                    Button(onClick = {
                        val ids = toIdsRaw.split(",").mapNotNull { it.trim().toIntOrNull() }
                        scope.launch {
                            repository.sendMail(ids, subject, body).onSuccess {
                                showCompose = false
                                subject = ""
                                body = ""
                                onMessage("Đã gửi thư nội bộ thành công.")
                            }.onFailure { onMessage(it.message ?: "Gửi thư thất bại.") }
                        }
                    }) { Text("Gửi thư") }
                }
            }
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(itemsList) { m ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text(m.get("subject")?.asString.orEmpty(), fontWeight = FontWeight.SemiBold)
                        Text(m.get("preview")?.asString.orEmpty(), style = MaterialTheme.typography.bodySmall)
                        Text("${m.get("sender_name")?.asString ?: ""} · ${m.get("created_at")?.asString ?: ""}", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun TasksTabContent(repository: PortalRepository, revKey: String, onMessage: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var tasks by remember { mutableStateOf<List<JsonObject>>(emptyList()) }

    LaunchedEffect(revKey) {
        repository.getTasksRange("2026-01-01", "2026-12-31", "mine").onSuccess { res ->
            val arr = res.getAsJsonArray("items")
            tasks = arr?.map { it.asJsonObject } ?: emptyList()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(tasks) { t ->
            val id = t.get("id")?.asInt ?: 0
            val title = t.get("title")?.asString.orEmpty()
            val status = t.get("status")?.asString.orEmpty()
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text(title, fontWeight = FontWeight.SemiBold)
                        Text("Trạng thái: $status · Hạn: ${t.get("due_date")?.asString ?: ""}", style = MaterialTheme.typography.bodySmall)
                    }
                    if (status != "completed" && id > 0) {
                        Button(onClick = {
                            scope.launch {
                                repository.updateTaskStatus(id, "completed").onSuccess {
                                    onMessage("Đã hoàn thành công việc.")
                                }.onFailure { onMessage(it.message ?: "Không thể cập nhật.") }
                            }
                        }) { Text("Xong") }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatTabContent(repository: PortalRepository, revKey: String, onMessage: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var teams by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var selectedTeamId by remember { mutableStateOf<Int?>(null) }
    var messages by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var draft by remember { mutableStateOf("") }

    LaunchedEffect(revKey) {
        repository.getTeams().onSuccess { res ->
            val arr = res.getAsJsonArray("teams") ?: res.getAsJsonArray("items")
            teams = arr?.map { it.asJsonObject } ?: emptyList()
        }
        selectedTeamId?.let { tid ->
            repository.getTeamMessages(tid).onSuccess { res ->
                val arr = res.getAsJsonArray("messages")
                messages = arr?.map { it.asJsonObject } ?: emptyList()
            }
        }
    }

    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Nhóm chat Portal", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            teams.forEach { tm ->
                val tid = tm.get("id")?.asInt ?: 0
                val name = tm.get("name")?.asString.orEmpty()
                FilterChip(
                    selected = selectedTeamId == tid,
                    onClick = {
                        selectedTeamId = tid
                        scope.launch {
                            repository.getTeamMessages(tid).onSuccess { res ->
                                messages = res.getAsJsonArray("messages")?.map { it.asJsonObject } ?: emptyList()
                            }
                        }
                    },
                    label = { Text(name) }
                )
            }
        }

        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(messages) { msg ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(10.dp)) {
                        Text(msg.get("sender_name")?.asString ?: "Thành viên", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        Text(msg.get("body")?.asString.orEmpty(), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        if (selectedTeamId != null) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = { Text("Nhập tin nhắn...") },
                    modifier = Modifier.weight(1f)
                )
                Button(onClick = {
                    val tid = selectedTeamId ?: return@Button
                    val txt = draft.trim()
                    if (txt.isNotEmpty()) {
                        scope.launch {
                            repository.sendTeamMessage(tid, txt).onSuccess {
                                draft = ""
                                repository.getTeamMessages(tid).onSuccess { res ->
                                    messages = res.getAsJsonArray("messages")?.map { it.asJsonObject } ?: emptyList()
                                }
                            }.onFailure { onMessage(it.message ?: "Gửi tin nhắn thất bại.") }
                        }
                    }
                }) { Text("Gửi") }
            }
        }
    }
}

@Composable
private fun AttendanceItTabContent(repository: PortalRepository, revKey: String, onMessage: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var attData by remember { mutableStateOf<JsonObject?>(null) }
    var tickets by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var ticketTitle by remember { mutableStateOf("") }
    var ticketDesc by remember { mutableStateOf("") }

    LaunchedEffect(revKey) {
        repository.getAttendance().onSuccess { attData = it }
        repository.getItTickets().onSuccess { res ->
            tickets = res.getAsJsonArray("items")?.map { it.asJsonObject } ?: emptyList()
        }
    }

    val today = attData?.getAsJsonObject("today")
    val checkIn = today?.get("in")?.takeIf { !it.isJsonNull }?.asString ?: "Chưa vào ca"
    val checkOut = today?.get("out")?.takeIf { !it.isJsonNull }?.asString ?: "Chưa ra ca"

    LazyColumn(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Chấm công hôm nay", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Vào ca: $checkIn · Ra ca: $checkOut")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            scope.launch {
                                repository.attendanceAction("att_in").onSuccess {
                                    onMessage(it.get("message")?.asString ?: "Đã vào ca.")
                                    repository.getAttendance().onSuccess { d -> attData = d }
                                }.onFailure { onMessage(it.message ?: "Lỗi chấm công vào ca.") }
                            }
                        }) { Text("Vào ca") }

                        Button(onClick = {
                            scope.launch {
                                repository.attendanceAction("att_out").onSuccess {
                                    onMessage(it.get("message")?.asString ?: "Đã ra ca.")
                                    repository.getAttendance().onSuccess { d -> attData = d }
                                }.onFailure { onMessage(it.message ?: "Lỗi chấm công ra ca.") }
                            }
                        }) { Text("Ra ca") }
                    }
                }
            }
        }

        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Gửi yêu cầu hỗ trợ CNTT", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = ticketTitle, onValueChange = { ticketTitle = it }, label = { Text("Tiêu đề sự cố") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = ticketDesc, onValueChange = { ticketDesc = it }, label = { Text("Mô tả chi tiết") }, modifier = Modifier.fillMaxWidth())
                    Button(onClick = {
                        scope.launch {
                            repository.createItTicket("support", "normal", ticketTitle, ticketDesc).onSuccess {
                                ticketTitle = ""
                                ticketDesc = ""
                                onMessage(it.get("message")?.asString ?: "Đã gửi ticket CNTT.")
                            }.onFailure { onMessage(it.message ?: "Lỗi gửi ticket.") }
                        }
                    }) { Text("Gửi yêu cầu CNTT") }
                }
            }
        }

        item {
            Text("Yêu cầu CNTT của bạn (${tickets.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        items(tickets) { tk ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text(tk.get("title")?.asString.orEmpty(), fontWeight = FontWeight.SemiBold)
                    Text("Trạng thái: ${tk.get("status_label")?.asString ?: tk.get("status")?.asString ?: ""}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun DynamicSduiModuleTab(
    context: Context,
    scope: CoroutineScope,
    sessionManager: SessionManager,
    repository: PortalRepository,
    module: String,
    view: String,
    params: Map<String, String>,
    onNavigateView: (String?, String, Map<String, String>) -> Unit,
    onMessage: (String) -> Unit
) {
    var screenJson by remember { mutableStateOf<JsonObject?>(null) }
    var loading by remember { mutableStateOf(true) }
    var reloadTrigger by remember { mutableIntStateOf(0) }

    LaunchedEffect(module, view, params, reloadTrigger) {
        loading = true
        repository.getModule(module, view, params)
            .onSuccess { screenJson = it }
            .onFailure { onMessage(it.message ?: "Không tải được phân hệ $module.") }
        loading = false
    }

    val screen = remember(screenJson) { screenJson?.parseSduiScreen() }

    if (loading && screen == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    if (screen == null) return

    Column(Modifier.fillMaxSize().padding(12.dp)) {
        Text(screen.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))

        if (screen.tabs.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                screen.tabs.forEach { tab ->
                    FilterChip(
                        selected = tab.v == screen.activeTab,
                        onClick = { onNavigateView(module, tab.v, params) },
                        label = { Text(tab.label) }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(screen.blocks) { block ->
                SduiBlockRenderer(
                    block = block,
                    onNavigateView = onNavigateView,
                    onPostAction = { actName, payload, _ ->
                        scope.launch {
                            repository.postModule(module, actName, payload).onSuccess { res ->
                                val msg = res.get("msg")?.asString ?: "Thao tác thành công."
                                onMessage(msg)
                                if (res.get("reload")?.asBoolean == true) {
                                    reloadTrigger++
                                }
                            }.onFailure { err ->
                                onMessage(err.message ?: "Thao tác thất bại.")
                            }
                        }
                    },
                    onDownloadFile = { relPath, fileName ->
                        val fullUrl = sessionManager.baseUrl.trimEnd('/') + "/" + relPath.trimStart('/')
                        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                        val req = DownloadManager.Request(Uri.parse(fullUrl))
                            .setTitle(fileName)
                            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                        dm.enqueue(req)
                        onMessage("Đang tải tệp $fileName vào thư mục Downloads.")
                    }
                )
            }
        }
    }
}
