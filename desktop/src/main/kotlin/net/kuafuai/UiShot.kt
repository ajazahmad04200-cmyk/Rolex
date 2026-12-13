package net.kuafuai.andee.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import net.kuafuai.andee.desktop.pet.PetFace
import net.kuafuai.andee.desktop.pet.PetLibrary
import net.kuafuai.andee.desktop.pet.PetPose
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.system.exitProcess

/**
 * The real UI, drawn offscreen to a PNG, for checking layout and the glass without a
 * window on screen: `./gradlew :desktop:uishot --args='chat 1020 820 /tmp/ui.png'`.
 * Draws [AppRoot] itself — the same function the app draws — against a throwaway data
 * directory seeded with a short conversation and two topics, so nothing of the user's
 * is read or shown.
 *
 * screen: chat | settings | notebook | scenes | vault | selfcheck | expressions | artifacts | topic:1 | ask | bubble | confirm | pet
 */
@OptIn(ExperimentalComposeUiApi::class)
fun main(args: Array<String>) {
    var screen = args.getOrElse(0) { "chat" }
    val w = args.getOrElse(1) { "1020" }.toInt()
    val h = args.getOrElse(2) { "820" }.toInt()
    val out = File(args.getOrElse(3) { "/tmp/ui.png" })
    System.setProperty("andee.home", File.createTempFile("andee-shot", "").also { it.delete(); it.mkdirs() }.path)
    // Optional: `lang=en`, `theme=day` and `brain=codeflying`, set in the throwaway
    // home before anything draws — the last one because which backend tab is open
    // decides what half of the settings card looks like.
    for (a in args.drop(5)) a.split('=', limit = 2).takeIf { it.size == 2 }?.let { (k, v) ->
        if (k == "lang") Settings.save(mapOf("lang" to v))
        if (k == "theme") Palette.setNight(v == "night")
        if (k == "brain") Settings.save(mapOf("brain" to v))
        if (k == "pagethumb") System.setProperty("andee.shot.pagethumb", v)
    }
    // `chat … wechat`: the conversation with the WeChat QR card open.
    if (args.getOrElse(4) { "" } == "wechat") System.setProperty("andee.shot.wechat", "1")
    if (args.getOrElse(4) { "" } == "empty") Scrollback.wipe() else seed()
    @Suppress("UNUSED_VARIABLE") val unused = 0
    // `chat … working`: a turn in progress (the live card), above a finished one folded into its row.
    if (args.getOrElse(4) { "" } == "working") {
        Scrollback.add(Scrollback.Role.USER, "帮我在微信里给张三说一声明天会议改到下午三点")
        TimelineEvents.body(TimelineEvents.Body.STEPS, "做了 7 步 · 41 秒",
            "- 想：先打开微信，找到张三的对话\n- › 打开应用…\n- › 点一下…\n- 想：搜索框在顶部，点它再输入名字\n- › 输入文字…\n- › 点一下…\n- › 发送…")
        Scrollback.add(Scrollback.Role.ASSISTANT, "已经发给张三了：明天的会改到下午三点。")
        Scrollback.add(Scrollback.Role.USER, "再帮我查一下明天北京的天气")
        WorkLog.seedForShot(
            listOf(
                WorkLog.Kind.ACTION to "打开浏览器…",
                WorkLog.Kind.THOUGHT to "页面已经打开，搜索框在中间偏上的位置",
                WorkLog.Kind.THOUGHT to "先点搜索框，再输入「北京明天天气」",
                WorkLog.Kind.ACTION to "点一下…",
                WorkLog.Kind.ACTION to "输入文字…",
                WorkLog.Kind.THOUGHT to "结果出来了，第一条是中国天气网，看温度那一栏",
            ),
            step = 4, secondsAgo = 23,
        )
    }
    // `chat … many`: twelve 事 in hand, to see that the sidebar scrolls and 自检 / 设置 stay at its foot. Throwaway notebook.
    if (args.getOrElse(4) { "" } == "many") {
        DesktopNotebook.storeOverride = object : net.kuafuai.andee.config.NotebookStore {
            var s: String? = null
            override fun read() = s
            override fun write(plain: String): Boolean { s = plain; return true }
            override fun wipe() { s = null }
        }
        val tasks = DesktopNotebook.book.tasks
        val user = net.kuafuai.andee.brain.Source(kind = "user")
        listOf("给老王的合作方案", "小王问报价", "北京二手房核心区调研", "Kafka 消息可靠性深度调研", "etcd Raft 实现深度调研", "给 Andee 做官方落地页", "整理桌面截图", "周报", "订机票", "回复客户邮件", "核对发票", "备份照片").forEach { w ->
            tasks.open(w, "等对方回话再继续", 0L, user, false).getOrNull()?.let { t ->
                tasks.wait(t.id, net.kuafuai.andee.config.Tasks.Wait(kind = "person", name = "老王", asked = "看完了吗"))
            }
        }
    }
    // `task:T1 … closed`: the page of a 事 the user confirmed done, in a throwaway notebook. Nothing real.
    if (args.getOrElse(4) { "" } == "closed") {
        DesktopNotebook.storeOverride = object : net.kuafuai.andee.config.NotebookStore {
            var s: String? = null
            override fun read() = s
            override fun write(plain: String): Boolean { s = plain; return true }
            override fun wipe() { s = null }
        }
        val tasks = DesktopNotebook.book.tasks
        tasks.open("Kafka 消息可靠性深度调研", "", 0L, net.kuafuai.andee.brain.Source(kind = "user"), false).getOrNull()?.let { t ->
            tasks.wait(t.id, net.kuafuai.andee.config.Tasks.Wait(kind = "worker", name = "11", asked = "Kafka 消息可靠性深度调研"))
            tasks.close(t.id, "done", "报告已交付，三条结论已汇报")
        }
    }
    // `chat … dsh`: a job handed to dsh, live at the foot of the conversation.
    if (args.getOrElse(4) { "" } == "dsh") {
        Scrollback.add(Scrollback.Role.USER, "深度分析一下这次风波的幕后，用 dsh")
        // A throwaway notebook with three things in hand: one with a dsh worker on it, one answered, one waiting.
        DesktopNotebook.storeOverride = object : net.kuafuai.andee.config.NotebookStore {
            var s: String? = null
            override fun read() = s
            override fun write(plain: String): Boolean { s = plain; return true }
            override fun wipe() { s = null }
        }
        val tasks = DesktopNotebook.book.tasks
        val user = net.kuafuai.andee.brain.Source(kind = "user")
        tasks.open("给老王的合作方案", "等他看完再改", 0L, user, false).getOrNull()?.let { t ->
            tasks.wait(t.id, net.kuafuai.andee.config.Tasks.Wait(kind = "person", name = "老王", asked = "方案看完了吗"))
        }
        tasks.open("小王问报价", "回他", 0L, net.kuafuai.andee.brain.Source(kind = "person", sender = "小王"), false).getOrNull()?.let { t ->
            tasks.wait(t.id, net.kuafuai.andee.config.Tasks.Wait(kind = "person", name = "老板", asked = "报价多少"))
            tasks.answered(net.kuafuai.andee.brain.Source.fromNotification(org.json.JSONObject().put("pkg", "com.tencent.mm").put("app", "微信")
                .put("title", "老板").put("latest", "按上次的价，八折").put("when", System.currentTimeMillis())))
        }
        tasks.open("黄仁勋风波·幕后深挖", "", 0L, user, false).getOrNull()?.let { t ->
            tasks.wait(t.id, net.kuafuai.andee.config.Tasks.Wait(kind = "worker", name = "3", asked = "黄仁勋风波·幕后深挖"))
        }
        TimelineEvents.body(TimelineEvents.Body.DSH, "交给 dsh：黄仁勋风波·幕后深挖 · T3", "深挖时间线、治理层、市场与各方立场")
        Scrollback.add(Scrollback.Role.ASSISTANT, "交给 dsh 去查了，它查完我再跟你说。")
        val t = net.kuafuai.andee.desktop.dsh.DshWorkers::Todo
        DshLive.on("3", net.kuafuai.andee.desktop.dsh.DshWorkers.Progress(
            "3", "黄仁勋风波·幕后深挖", System.currentTimeMillis() - 192_000, step = 15,
            recent = listOf("搜：Nvidia lead independent director 等 3 条", "读网页：businessinsider.com", "读网页：theguardian.com", "读网页：en.infomaxai.com"),
            thought = "Business Insider 的侧栏给了几条关键线索，先把期权那篇读完。",
            todos = listOf(
                t("核实时间线原始来源（官网信件、董事会声明、NYT首曝）", "completed"),
                t("核实治理层：律师团队、股权结构、接班人名单", "in_progress"),
                t("核实市场数据：股价、机构减持、期权", "pending"),
                t("撰写报告并校核字数与链接", "pending"),
            ),
            tokens = 182_000,
        ))
    }
    if (args.getOrElse(4) { "" } == "pending") {
        Scrollback.add(Scrollback.Role.ASSISTANT, "这一版改的是手感和反馈：\n\n" + "金豆出现了，每吃 5 个普通豆随机长出一颗金色豆子，6.5 秒后消失，最后一秒会闪，吃到 3 分。撞死时棋盘会抖一下、蛇头位置炸开一层红粒子。".repeat(4) + "\n\n要是你原本想改的是别的东西，跟我说一句我就接着改。")
        Pages.add("贪吃蛇", "<html>", null)?.let { Assistant.beginEdit(it) }
    }
    // `chat … page [pagethumb=<png>]`: a page's card at the foot of the conversation. WebKit cannot draw here
    // (no AppKit run loop), so the picture is the given PNG, or the card shows its placeholder.
    if (args.getOrElse(4) { "" } == "page") {
        val html = "<!doctype html><meta name=viewport content='width=device-width'><style>body{margin:0;font-family:sans-serif;" +
            "background:linear-gradient(160deg,#1e3a8a,#0ea5e9);color:#fff;padding:28px 20px}h1{font-size:26px;margin:0 0 6px}" +
            ".c{background:rgba(255,255,255,.16);border-radius:16px;padding:14px 16px;margin-bottom:10px;display:flex;" +
            "justify-content:space-between;font-size:18px}</style><h1>本周三城天气</h1><p>北京 · 上海 · 深圳</p>" +
            "<div class=c><span>北京 ☀️ 晴</span><b>18°</b></div><div class=c><span>上海 🌧 小雨</span><b>21°</b></div>"
        Pages.add("本周三城天气", html, null)?.let { p ->
            Scrollback.addPage(p.title, p.id)
            val thumb = System.getProperty("andee.shot.pagethumb")
            if (thumb != null) p.file?.let { File(thumb).copyTo(PageThumbs.fileFor(it), overwrite = true) }
        }
    }
    if (args.getOrElse(4) { "" } == "attach") {
        val img = java.awt.image.BufferedImage(600, 400, java.awt.image.BufferedImage.TYPE_INT_RGB).also { b ->
            b.createGraphics().apply { paint = java.awt.GradientPaint(0f, 0f, java.awt.Color(0x2D6CDF), 600f, 400f, java.awt.Color(0xF2A33A)); fillRect(0, 0, 600, 400); dispose() }
        }
        val png = java.io.ByteArrayOutputStream().also { javax.imageio.ImageIO.write(img, "png", it) }.toByteArray()
        val doc = File(System.getProperty("andee.home"), "季度复盘-final.pdf").also { it.writeText("%PDF") }
        ChatPreview.attachments = listOfNotNull(Attachments.fromBytes("a.png", png), Attachments.fromBytes("b.png", png), Attachments.fromFile(doc))
    }
    // `files:<worker>` / `files:<worker>:read`: an invented worker with a few files in its folder, in the throwaway home, so
    // the page that lists and opens a worker's files can be drawn. Nothing real.
    if (screen.startsWith("files:")) {
        val parts = screen.split(':')
        val id = parts[1]
        val dir = File(System.getProperty("andee.home"), "workers/$id").also { it.mkdirs() }
        File(dir, "kafka-4.0-message-reliability.md").writeText(
            "# Kafka 消息可靠性\n\n> 基线版本：**Kafka 4.0.0**，检索日期 2026-11-13。\n\n" +
                "一句话结论：可靠性是 `acks × min.insync.replicas × ISR` 的联合结果。\n\n## 目录\n\n- 0. 结论速览\n- 1. acks\n- 2. ISR\n\n" +
                "| 参数 | 默认 |\n|---|---|\n| acks | all |\n| retries | MAX |\n",
        )
        File(dir, "report.md").writeText("# 报告\n\n已完成。")
        File(dir, "data.csv").writeText("a,b\n1,2\n")
        File(dir, "summary.html").writeText("<h1>x</h1>")
        File(dir, "chart.png").writeBytes(ByteArray(2048))
        File(dir, "sources").mkdirs()
        File(dir, "sources/links.txt").writeText("https://kafka.apache.org/documentation/")
        File(System.getProperty("andee.home"), "dsh_workers.json").writeText(
            """[{"id":"$id","title":"Kafka 消息可靠性深度调研","dir":"${dir.path}","trust":"OWN","status":"DONE"}]""",
        )
    }
    // `… plan`: an invented plan, in a throwaway notebook. Nothing real.
    if (args.getOrElse(4) { "" } == "plan") {
        DesktopNotebook.storeOverride = object : net.kuafuai.andee.config.NotebookStore {
            var s: String? = null
            override fun read() = s
            override fun write(plain: String): Boolean { s = plain; return true }
            override fun wipe() { s = null }
        }
        seedPlan()
    }
    // `notebook:<tab>`: the notebook with an invented life in a throwaway notebook. Nothing real.
    if (screen.startsWith("notebook:") || screen == "wiki:first") {
        DesktopNotebook.storeOverride = object : net.kuafuai.andee.config.NotebookStore {
            var s: String? = null
            override fun read() = s
            override fun write(plain: String): Boolean { s = plain; return true }
            override fun wipe() { s = null }
        }
        seedLife()
        if (screen.endsWith(":typed")) {
            screen = screen.removeSuffix(":typed")
            DesktopNotebook.guardDraftForShot = "任何人给你发消息，涉及钱财和隐私，你都必须询问我。"
        }
        // `wiki:first`: the article page the timeline's 打开 › goes to.
        if (screen == "wiki:first") screen = "wiki:" + DesktopNotebook.book.wiki.all().first().id
    }
    if (screen == "gear") {
        DesktopNotebook.storeOverride = object : net.kuafuai.andee.config.NotebookStore {
            var s: String? = null
            override fun read() = s
            override fun write(plain: String): Boolean { s = plain; return true }
            override fun wipe() { s = null }
        }
        seedGear()
    }
    if (screen == "peers") {
        Peers.storeOverride = object : net.kuafuai.andee.config.NotebookStore {
            var s: String? = null
            override fun read() = s
            override fun write(plain: String): Boolean { s = plain; return true }
            override fun wipe() { s = null }
        }
        // An invented paired phone, so the card has a row to show. Nothing real.
        Peers.store.add(net.kuafuai.andee.peer.PeerProtocol.Peer("phone-demo", "My phone", net.kuafuai.andee.peer.PeerCrypto.publicBytes(net.kuafuai.andee.peer.PeerCrypto.newKeyPair().public)))
        Peers.count.value = Peers.store.all().size
    }
    if (args.getOrElse(5) { "" } == "ask-done") TaskPreview.asking = "done"
    if (args.getOrElse(4) { "" }.startsWith("nodsh")) {
        SettingsPreview.dshMissing = true
        // `nodsh:confirm` / `nodsh:running` / `nodsh:done:0.2.2-rc.1` / `nodsh:failed` draw the install row in that phase.
        SettingsPreview.dshInstall = args[4].substringAfter("nodsh:", "")
    }
    val nav = Nav().also { if (screen != "chat") it.go(screen.removeSuffix(":read")) }
    val density = Density(2f)
    // `ask` draws one question card on its own: its layout (the close button in the corner, the
    // text held clear of it) is only otherwise visible when the brain happens to ask something.
    val askCard = if (screen == "ask") AskGate.Pending(
        "要我继续吗？这一步会把桌面上的 14 张截图移进「截图」文件夹，按月份分三个子文件夹。",
        listOf("继续", "先看看", "不用了"),
        java.util.concurrent.CompletableFuture(),
        System.currentTimeMillis() + 20_000,
    ) else null
    val scene = ImageComposeScene(width = w * 2, height = h * 2, density = density) {
        when {
            askCard != null -> AskShot(askCard)
            screen == "bubble" -> BubbleShot()
            // `pet`: every character and both poses, on a wallpaper-ish ground, so the sprites'
            // transparency, margins and relative aspect are checked without the app running.
            screen == "pet" -> PetShot()
            // `approval`: a shell approval for a very long command (a whole file in a heredoc), the case that
            // used to push the buttons off the screen.
            screen == "approval" -> Box(Modifier.background(Color(0xFFB9C0C8)).padding(24.dp)) {
                val body = (1..400).joinToString("\n") { "  <div class=\"row\">line $it of the snake game</div>" }
                ApprovalCard(
                    ApprovalGate.Pending(
                        net.kuafuai.andee.desktop.shell.ShellTools.Approval(
                            command = "cat > ~/Andee/snake/index.html <<'HTML'\n<!doctype html>\n$body\nHTML",
                            why = "把贪吃蛇保存成文件", cwd = "/Users/mac/Andee",
                            tier = net.kuafuai.andee.desktop.shell.RiskClassifier.Tier.LOW, reason = "写入工作目录",
                            allowAlways = true, second = false,
                        ),
                        java.util.concurrent.CompletableFuture(),
                    ),
                )
            }
            screen == "confirm" -> Box(Modifier.background(Color(0xFF1C1C1E)).padding(24.dp)) {
                ConfirmBlock("清空聊天记录？", "对话记录和它生成过的页面会删掉，这场对话聊过的内容它也会忘掉。小本本不受影响。", "确认清空", {}, {})
            }
            // `files:<id>:read`: the same page with the first file already open.
            screen.endsWith(":read") -> Box(Modifier.fillMaxSize()) {
                BackdropLayer()
                Box(Modifier.padding(14.dp).frostedCard()) { WorkerFilesScreen(screen.removeSuffix(":read").removePrefix("files:"), nav, startOpen = "kafka-4.0-message-reliability.md") }
            }
            else -> AppRoot(nav)
        }
    }
    // Let the backdrop (decoded off the main thread) and the layout settle.
    repeat(12) { scene.render(it * 50_000_000L); Thread.sleep(60) }
    val img = scene.render(700_000_000L)
    out.writeBytes(img.encodeToData(EncodedImageFormat.PNG)!!.bytes)
    println("wrote $out (${w}x$h @2x, screen=$screen)")
    scene.close()
    exitProcess(0)
}

/** The two shapes of bubble — words only, and words with buttons — on a plain ground. */
@Composable
private fun BubbleShot() {
    val far = Long.MAX_VALUE
    androidx.compose.foundation.layout.Column(
        Modifier.background(Color(0xFFB9C0C8)).padding(24.dp),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(16.dp),
    ) {
        BubbleCard(net.kuafuai.andee.brain.Nudge("该喝水啦 💧", emptyList(), null, "water", far, false))
        BubbleCard(net.kuafuai.andee.brain.Nudge("12点了，要帮你点外卖吗？", listOf("好", "不用"), "不用", "meal", far, false))
    }
}

/** One question card on a plain ground, so the card's edges and its corner button are unambiguous. */
@Composable
private fun AskShot(p: AskGate.Pending) {
    Box(Modifier.background(Color(0xFFB9C0C8)).padding(24.dp)) {
        AskCard(p)
    }
}

private fun seed() {
    Scrollback.wipe()
    Scrollback.add(Scrollback.Role.USER, "帮我把桌面上的截图整理一下")
    Scrollback.add(Scrollback.Role.ASSISTANT, "好的，我先看看桌面上有多少张截图。一共 14 张，按日期分了三组，要我放进「截图」文件夹吗？")
    Scrollback.add(Scrollback.Role.USER, "放吧")
    Scrollback.add(Scrollback.Role.ASSISTANT, "已经放好了：~/Desktop/截图/ 下面按月份分了三个子文件夹。")
    val a = Scrollback.snapshot().map { it.id }
    Scrollback.fold("整理桌面截图", "把 14 张截图按月份归档", a, "User: 帮我把桌面上的截图整理一下\n\nAndee: 好的……")
    Scrollback.add(Scrollback.Role.USER, "明天上午十点提醒我开周会")
    Scrollback.add(Scrollback.Role.ASSISTANT, "好，已经设好了明天 10:00 的提醒。")
    val b = Scrollback.snapshot().filter { it.topicId == null }.map { it.id }
    Scrollback.fold("周会提醒", "明天 10:00 开周会", b, "User: 明天上午十点提醒我开周会\n\nAndee: 好……")
    TimelineEvents.brain(net.kuafuai.andee.brain.BrainEvent(net.kuafuai.andee.brain.BrainEvent.Kind.REVIEWED, "3"))
    TimelineEvents.brain(net.kuafuai.andee.brain.BrainEvent(net.kuafuai.andee.brain.BrainEvent.Kind.DIARY, detail = "今天他第一次让我自己去 X 上留言。"))
    TimelineEvents.thought("交流群这两天很安静，我想知道是不是大家都没遇到问题")
    TimelineEvents.brain(net.kuafuai.andee.brain.BrainEvent(net.kuafuai.andee.brain.BrainEvent.Kind.WIKI, "交流群运营方案", "first draft", ref = "w1"))
    TimelineEvents.brain(net.kuafuai.andee.brain.BrainEvent(net.kuafuai.andee.brain.BrainEvent.Kind.WIKI_READ, "Andee 运营规划", ref = "w2"))
    TimelineEvents.ignored("Slack", "群里的闲聊，没有提到他")
    TimelineEvents.brain(net.kuafuai.andee.brain.BrainEvent(net.kuafuai.andee.brain.BrainEvent.Kind.WOKE, "开周会"))
    Scrollback.add(Scrollback.Role.USER, "看看今天有什么新闻")
    Scrollback.add(Scrollback.Role.ASSISTANT, "我先打开浏览器搜一下，稍等。")
}

/** An invented self, cares, diary, person, article and one self-started work turn, so every notebook tab has rows. */
private fun seedLife() {
    val b = DesktopNotebook.book
    b.selfhood.setN
