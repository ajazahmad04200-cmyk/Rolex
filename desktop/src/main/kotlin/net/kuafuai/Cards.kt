package net.kuafuai.andee.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The phone's cards, on the Mac: self-check (✓), the notebook (小本本) and
 * scenes (情景). Same Glass surfaces, same "the person browses and deletes, the
 * model writes" split.
 */

/** The readiness checklist — the phone's ✓ card, one row per thing that can silently break. */
@Composable
fun SelfCheckCard(onDone: () -> Unit, onOpenSettings: () -> Unit) {
    val zh = Strings.lang() == "zh"
    data class CheckRow(val id: String, val name: String, val ok: Boolean, val why: String, val fix: (() -> Unit)?, val red: Boolean = false, val quiet: Boolean = false)
    // Re-read on demand. Every row here is changed in *another* app — System
    // Settings for the three permissions, the settings card for the two keys —
    // and a card that computed its rows once would go on saying "cannot see the
    // screen" after the person had just allowed it. This is the same reason the
    // phone's card carries 重新检查: checking whether a fix took should not mean
    // closing this card and finding it again.
    var refresh by remember { mutableStateOf(0) }
    // The one row that asks the network, so it is read off the UI thread and starts as "checking".
    var version by remember { mutableStateOf<VersionCheck.Result?>(null) }
    LaunchedEffect(refresh) {
        version = null
        version = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { VersionCheck.probe() }
    }
    val rows = remember(refresh, version) { buildList {
        val ax = net.kuafuai.andee.desktop.mac.Bridge.axTrusted()
        add(CheckRow("ax", if (zh) "辅助功能" else "Accessibility", ax,
            if (ax) if (zh) "能读、能操作别的 app" else "Can read and drive other apps" else if (zh) "读不到屏幕，也无法操作" else "Cannot read or drive the screen",
            { openPane("Privacy_Accessibility") }))
        val rec = net.kuafuai.andee.desktop.mac.Bridge.screenCaptureAllowed()
        add(CheckRow("rec", if (zh) "录屏" else "Screen Recording", rec,
            if (rec) if (zh) "能看见屏幕" else "Can see the screen" else if (zh) "截图拿不到" else "Screenshots are blocked",
            { openPane("Privacy_ScreenCapture") }))
        val notif = net.kuafuai.andee.desktop.mac.MacNotifications.state
        if (notif == net.kuafuai.andee.desktop.mac.MacNotifications.State.NOT_FOUND) {
            // Not a permission row in disguise: no store at any known place. No button — Full Disk Access is
            // exactly the fix that does not work here, and a button to it is how this used to go wrong.
            add(CheckRow("fda", if (zh) "通知" else "Notifications", false,
                if (zh) "这台 Mac 上找不到通知数据库，不是权限问题，开完全磁盘访问也没用" else "No notification store found on this Mac — not a permission problem; Full Disk Access will not help",
                null))
        } else {
            val fda = notif != net.kuafuai.andee.desktop.mac.MacNotifications.State.NO_ACCESS
            add(CheckRow("fda", if (zh) "完全磁盘访问" else "Full Disk Access", fda,
                if (fda) if (zh) "能读通知" else "Can read notifications" else if (zh) "读不到通知数据库" else "Cannot read the notification store",
                { openPane("Privacy_AllFiles") }))
        }
        // Asked of the backend in force, not of one key's name: under CodeFlying the key is codeflying_key,
        // and the same key carries the voice. Reading llm_api_key there said "missing" for a Mac that worked.
        val cf = Assistant.config().mode == net.kuafuai.andee.config.BrainConfig.BRAIN_CODEFLYING
        val backend = Assistant.config().apiKey.isNotBlank()
        add(CheckRow("backend", if (zh) "大脑 Key" else "Model key", backend,
            if (backend) if (zh) (if (cf) "已配置（CodeFlying）" else "已配置") else (if (cf) "Configured (CodeFlying)" else "Configured")
            else if (cf) if (zh) "还没填 CodeFlying 密钥，回答不了" else "No CodeFlying key — Andee cannot answer"
            else if (zh) "还没配，回答不了" else "Missing — Andee cannot answer",
            { onOpenSettings() }))
        val voice = net.kuafuai.andee.desktop.voice.MacVoice.configured()
        add(CheckRow("voice", if (zh) "语音 Key" else "Voice key", voice,
            if (voice) if (zh) (if (cf) "能听能说（用同一个 CodeFlying 密钥）" else "能听能说") else (if (cf) "Can hear and speak (same CodeFlying key)" else "Can hear and speak")
            else if (cf) if (zh) "还没填 CodeFlying 密钥，说不了话" else "No CodeFlying key — Andee cannot speak"
            else if (zh) "还没配，说不了话" else "Missing — Andee cannot speak",
            { onOpenSettings() }))
        val v = VersionCheck.current()
        add(when (val r = version) {
            null -> CheckRow("version", if (zh) "版本" else "Version", true, if (zh) "检查中…（当前 $v）" else "Checking… (you are on $v)", null, quiet = true)
            is VersionCheck.Result.Current -> CheckRow("version", if (zh) "版本" else "Version", true, if (zh) "$v 已经是最新。" else "$v is the latest.", null)
            is VersionCheck.Result.Behind -> CheckRow("version", if (zh) "版本" else "Version", false, VersionCheck.behindText(r),
                { runCatching { net.kuafuai.andee.desktop.mac.Bridge.open(VersionCheck.upgradeUrl()) } }, red = true)
            // Could not be determined is never the user's fault: a quiet note that still names the build.
            is VersionCheck.Result.Unknown -> CheckRow("version", if (zh) "版本" else "Version", true,
                if (zh) "没能查到最新版本。当前 $v。" else "Could not check for updates. You are on $v.", null, quiet = true)
        })
        }
    }
    // Re-reading is instant and, more often than not, changes nothing — so a tap
    // that only recomputed would look like a tap that did nothing.
    var justChecked by remember { mutableStateOf(false) }
    LaunchedEffect(refresh) {
        if (refresh == 0) return@LaunchedEffect
        justChecked = true
        kotlinx.coroutines.delay(1_500)
        justChecked = false
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        GlassHeader(if (zh) "自检" else "Self-check", if (zh) "每一项都可能悄悄坏掉" else "Each of these can fail silently", onClose = onDone, trailing = { LangToggle() })
        for (r in rows) {
            Row(
                Modifier.fillMaxWidth().glassPanel(14).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(if (r.ok) AndeeIcon.CHECK_CIRCLE else AndeeIcon.ALERT_CIRCLE, if (r.ok) (if (r.quiet) Palette.secondary else Palette.ok) else if (r.red) Palette.danger else Palette.warn, 20.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(r.name, color = Palette.label, fontSize = 14.sp)
                    Text(r.why, color = if (r.red) Palette.danger else Palette.secondary, fontSize = 11.sp)
                }
                if (!r.ok && r.fix != null) {
                    Text(if (r.id == "version") (if (zh) "去升级" else "Upgrade") else if (zh) "去处理" else "Fix", color = Palette.accent, fontSize = 13.sp,
                        modifier = Modifier.clickable { r.fix?.invoke() }.padding(6.dp))
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (zh) "重新检测" else "Check again", color = Palette.accent, fontSize = 13.sp,
                modifier = Modifier.clickable {
                    // The one row whose answer is decided at launch, not on read.
                    net.kuafuai.andee.desktop.mac.MacNotifications.recheck()
                    refresh++
                }.padding(6.dp))
            if (justChecked) {
                Spacer(Modifier.width(8.dp))
                Text(if (zh) "已重新检测" else "Just checked", color = Palette.secondary, fontSize = 11.sp)
            }
        }
    }
}

private fun openPane(anchor: String) {
    runCatching { net.kuafuai.andee.desktop.mac.Bridge.open("x-apple.systempreferences:com.apple.preference.security?$anchor") }
}

/** 产物: the pages Andee has made, one per artifact with its versions. */
@Composable
fun ArtifactsCard(onDone: () -> Unit, onContinue: () -> Unit) {
    val zh = Strings.lang() == "zh"
    var refresh by remember { mutableStateOf(0) }
    val artifacts = Pages.artifacts()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        GlassHeader(if (zh) "产物" else "Artifacts", if (zh) "它做出来的页面" else "Pages it has built", onClose = onDone)
        if (artifacts.isEmpty()) {
            Text(if (zh) "还没有产物。让 Andee 用 show_html 画一页。" else "Nothing yet. Ask Andee to draw a page with show_html.", color = Palette.photoInk, fontSize = 13.sp)
        }
        for (a in artifacts) {
            var showVersions by remember { mutableStateOf(false) }
            Column(Modifier.fillMaxWidth().glassPanel(14).padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(a.title, color = Palette.label, fontSize = 14.sp)
                        Text("v${a.version} · ${LocalTime.format(a.ts)}", color = Palette.secondary, fontSize = 11.sp)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(if (zh) "打开" else "Open", color = Palette.accent, fontSize = 12.sp,
                        modifier = Modifier.clickable { runCatching { net.kuafuai.andee.desktop.mac.Bridge.open(a.file!!.absolutePath) } }.padding(vertical = 6.dp))
                    Text(if (zh) "继续" else "Edit", color = Palette.accent, fontSize = 12.sp,
                        modifier = Modifier.clickable {
                            Assistant.beginEdit(a)
                            onContinue()
                        }.padding(vertical = 6.dp))
                    Text(if (zh) "版本" else "Versions", color = Palette.secondary, fontSize = 12.sp,
                        modifier = Modifier.clickable { showVersions = !showVersions }.padding(vertical = 6.dp))
                }
                if (showVersions) {
                    for (v in Pages.versionsOf(a.groupId)) {
                        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("v${v.version}${if (v.file == null) "（没了）" else ""}", color = if (v.id == a.id) Palette.label else Palette.secondary, fontSize = 12.sp)
                            Spacer(Modifier.weight(1f))
                            if (v.id != a.id && v.file != null) {
                                Text(if (zh) "回退到这版" else "Roll back", color = Palette.accent, fontSize = 12.sp,
                                    modifier = Modifier.clickable {
                                        Pages.restoreVersion(v.id)
                                        TimelineEvents.body(TimelineEvents.Body.PAGE, if (zh) "把「${v.title}」回退到 v${v.version}" else "Rolled \"${v.title}\" back to v${v.version}")
                                        refresh++
                                    }.padding(vertical = 3.dp))
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

/** 保险箱: the user's own accounts, browsable and editable; the brain only fills, never reads a password. */
@Composable
fun VaultCard(onDone: () -> Unit) {
    val zh = Strings.lang() == "zh"
    var refresh by remember { mutableStateOf(0) }
    var adding by remember { mutableStateOf(false) }
    var label by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    val entries = net.kuafuai.andee.desktop.mac.MacVault.entries()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        GlassHeader(if (zh) "保险箱" else "Vault", if (zh) "你的账号，密码只用来填，从不读出来" else "Your accounts; passwords are filled, never read out", onClose = onDone,
            trailing = { Text("+ " + (if (zh) "添加" else "Add"), color = Palette.accent, fontSize = 13.sp, modifier = Modifier.clickable { adding = !adding }.padding(6.dp)) })
        if (adding) {
            Column(Modifier.fillMaxWidth().glassPanel(14).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassField(if (zh) "名称" else "Label", label, { label = it })
                GlassField(if (zh) "用户名" else "Username", username, { username = it })
                GlassField(if (zh) "密码" else "Password", password, { password = it }, secret = true)
                PrimaryButton(if (zh) "保存" else "Save") {
                    val all = entries.toMutableList()
                    all.removeAll { it.optString("label") == label }
                    all.add(org.json.JSONObject().put("label", label).put("username", username).put("phone", "").put("email", "").put("note", "").put("password", password))
                    net.kuafuai.andee.desktop.mac.MacVault.save(all)
                    adding = false; label = ""; username = ""; password = ""; refresh++
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        if (entries.isEmpty()) {
            Text(if (zh) "保险箱是空的。" else "The vault is empty.", color = Palette.photoInk, fontSize = 13.sp)
        }
        for (e in entries) {
            val l = e.optString("label")
            Row(Modifier.fillMaxWidth().glassPanel(14).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(l, color = Palette.label, fontSize = 14.sp)
                    val uname = e.optString("username").ifBlank { e.optString("email").ifBlank { e.optString("phone") } }
                    Text(if (uname.isBlank()) (if (zh) "无账号" else "no username") else uname, color = Palette.secondary, fontSize = 11.sp)
                }
                Text(if (zh) "删除" else "Delete", color = Palette.danger, fontSize = 12.sp,
                    modifier = Modifier.clickable {
                        val all = entries.toMutableList().also { it.removeAll { x -> x.optString("label") == l } }
                        net.kuafuai.andee.desktop.mac.MacVault.save(all); refresh++
                    }.padding(6.dp))
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

/** 小本本: what Andee remembers, browsable and deletable — plus the todos it owes. */
@Composable
fun NotebookCard(onDone: () -> Unit, startTab: Int = 0, startWiki: String? = null) {
    val zh = Strings.lang() == "zh"
    var selectedTab by remember { mutableStateOf(startTab) }
    var refresh by remember { mutableStateOf(0) }

    // 守卫 first, on both bodies: it is the one the user writes, and the card opens on it.
    val tabs = if (zh) listOf("守卫", "自己", "在意", "日记", "打算", "人", "维基", "记忆", "定时")
               else listOf("Guard", "Self", "Cares", "Diary", "Plan", "People", "Wiki", "Memories", "Timed")
    val guardTab = 0

    Column(Modifier.fillMaxSize().padding(start = 20.dp, top = 20.dp, end = 20.dp)) {
        GlassHeader(if (zh) "小本本" else "Notebook", if (zh) "它记得的事" else "What it remembers", onClose = onDone)

        // Tabs
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            tabs.forEachIndexed { index, label ->
                val selected = selectedTab == index
                Box {
                    Text(label,
                        color = if (selected) Palette.accent else Palette.secondary,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .clickable { selectedTab = index }
                            .background(
                                if (selected) Palette.accent.copy(alpha = 0.1f) else Color.Transparent,
                                RoundedCornerShape(8.dp)
                            )
                            .padding(10.dp, 6.dp))
                    if (index == guardTab && DesktopNotebook.guardEmpty.value) {
                        RedDot(Modifier.align(Alignment.TopEnd).padding(top = 3.dp, end = 3.dp))
                    }
                }
            }
        }

        Spacer(Modifier.padding(top = 10.dp).height(1.dp).fillMaxWidth().background(Palette.hairline))

        // Content
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 20.dp)) {
            when (selectedTab) {
                0 -> GuardTab(zh)
                1 -> SelfTab(zh, refresh) { refresh++ }
                2 -> CaresTab(zh, refresh) { refresh++ }
                3 -> DiaryTab(zh, refresh) { refresh++ }
                4 -> PlanTab(zh, refresh) { refresh++ }
                5 -> PeopleTab(zh, refresh) { refresh++ }
                6 -> WikiTab(zh, refresh, startWiki) { refresh++ }
                7 -> MemoriesTab(zh, refresh) { refresh++ }
                8 -> TodosTab(zh, refresh) { refresh++ }
            }
        }
    }
}

// ---- Tab implementations ----

@Composable
private fun SelfTab(zh: Boolean, refresh: Int, onRefresh: () -> Unit) {
    val narrative = DesktopNotebook.book.selfhood.narrative()
    
    if (narrative == null) {
        EmptyState(if (zh) "还没有自我描述" else "No self-description yet",
            if (zh) "跟 Andee 对话时，它会逐渐形成自我认知" else "Andee will develop self-awareness as you talk")
        return
    }
    
    Column(Modifier.fillMaxWidth().glassPanel(16).padding(16.dp)) {
        Text(if (zh) "我是谁" else "Who I am", color = Palette.label, fontSize = 15.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium)
        Spacer(Modifier.height(10.dp))
        Markdown(narrative.text, color = Palette.photoInk)
        Spacer(Modifier.height(8.dp))
        Text(if (zh) "更新于 ${LocalTime.format(narrative.updatedAt)}" else "Updated ${LocalTime.format(narrative.updatedAt)}", 
            color = Palette.secondary, fontSize = 11.sp)
    }
}

@Composable
private fun CaresTab(zh: Boolean, refresh: Int, onRefresh: () -> Unit) {
    val cares = DesktopNotebook.book.selfhood.cares().filter { it.status == "active" }
        .sortedByDescending { DesktopNotebook.book.selfhood.overdue(it) }
    
    if (cares.isEmpty()) {
        EmptyState(if (zh) "还没有在意的事" else "No cares yet",
            if (zh) "告诉 Andee 你在意什么，它会帮你留意" else "Tell Andee what you care about")
        return
    }
    
    for (care in cares) {
        CareCard(care, zh, onRefresh)
        Spacer(Modifier.height(10.dp))
   
