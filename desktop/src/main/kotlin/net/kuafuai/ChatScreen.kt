package net.kuafuai.andee.desktop



import androidx.compose.ui.graphics.graphicsLayer

import androidx.compose.ui.draw.drawWithContent

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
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
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The phone's `Glass` palette, both of them — day (dark ink on a white card) and night — so the two
 * apps read as one product. Every name is a getter over [night], which is Compose state: whatever
 * reads a colour is subscribed, so flipping the theme redraws the whole window at once with no call
 * site told.
 */
object Palette {
    private val nightState = androidx.compose.runtime.mutableStateOf(Settings.get("theme") == "night")

    /** Night is the default, as it was before the light theme existed; only an explicit `day` is light. */
    val night: Boolean get() = nightState.value
    fun setNight(on: Boolean) {
        // The cached backdrop carries the old veil colour; drop it before anything redraws from it.
        Settings.save(mapOf("theme" to if (on) "night" else "day"))
        Backdrop.reset()
        nightState.value = on
    }

    private fun pick(day: Long, nightV: Long) = Color(if (night) nightV else day)

    val base get() = pick(0xFFFFFFFF, 0xFF000000)
    val cardSolid get() = pick(0xFFFFFFFF, 0xF2060608)
    val cardFrosted get() = pick(0xF2FFFFFF, 0x99000000)
    val panel get() = pick(0x0A000000, 0x0FFFFFFF)
    val panelEdge get() = pick(0x14000000, 0x17FFFFFF)
    val glass get() = pick(0x0F000000, 0x1FFFFFFF)
    val glassEdge get() = pick(0x24000000, 0x38FFFFFF)
    val well get() = pick(0x0D000000, 0x59000000)
    val wellEdge get() = pick(0x1A000000, 0x1AFFFFFF)
    val thumb get() = pick(0xFFFFFFFF, 0x2EFFFFFF)
    val thumbEdge get() = pick(0x2E000000, 0x40FFFFFF)
    val hairline get() = pick(0x24000000, 0x2BFFFFFF)
    val title get() = pick(0xFF0E1116, 0xFFFFFFFF)
    val label get() = pick(0xFF2B313B, 0xFFDCE1EA)
    val secondary get() = pick(0xFF5A6270, 0xFF8F97A6)
    val muted get() = pick(0xFF7D8592, 0xFF5F6775)
    /** Text sitting directly on the photograph. [muted] is chosen against a card and has no ground to stand on here. */
    val photoInk get() = pick(0xFF252A33, 0xFF98A0AE)
    val accent get() = pick(0xFF3B62E0, 0xFF7FA5FF)
    val tint get() = pick(0xFF3B62E0, 0xFF4C6FFF)
    val danger get() = pick(0xFFDC2626, 0xFFFF6B6B)
    val ok get() = pick(0xFF16A34A, 0xFF4ADE80)
    val warn get() = pick(0xFFD97706, 0xFFFBBF24)

    // kept for existing call sites
    val text get() = title
    val accentSoft get() = pick(0x263B62E0, 0x267FA5FF)
    val user get() = accent
    val error get() = danger
    val card get() = cardSolid
}

/** The project's public home, opened from the gesture line under the composer. */
private const val GITHUB_URL = "https://github.com/kuafuai/andee"
private const val DISCORD_URL = "https://discord.gg/PYujCQyqu"

private fun openLink(url: String) {
    runCatching { net.kuafuai.andee.desktop.mac.Bridge.open(url) }
}

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun ChatScreen(onOpenArtifacts: () -> Unit, onOpenTopic: (Long) -> Unit = {}, onContinueTopic: (Scrollback.Topic) -> Unit = {}, onOpenSettings: () -> Unit = {}, onOpenWiki: (String) -> Unit = {}) {
    var rows by remember { mutableStateOf(Scrollback.snapshot()) }
    var progress by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var input by remember { mutableStateOf("") }
    var voice by remember { mutableStateOf(net.kuafuai.andee.desktop.voice.MacVoice.State.IDLE) }
    var heard by remember { mutableStateOf("") }
    var pending by remember { mutableStateOf(Assistant.pending) }
    val attached = remember { androidx.compose.runtime.mutableStateListOf<Attachment>().apply { addAll(ChatPreview.attachments) } }
    var dropping by remember { mutableStateOf(false) }
    var wechat by remember { mutableStateOf(System.getProperty("andee.shot.wechat") == "1") }
    var muted by remember { mutableStateOf(Assistant.muted) }
    var recording by remember { mutableStateOf(Meeting.isActive()) }
    // A folded stretch is one card standing where its messages stood — the phone's rule, so the
    // conversation still reads top to bottom. The sidebar's topic list is only another way in.
    // 全部 shows what happened as well as what was said; 只看对话 hides the event rows. Remembered across launches.
    // A preference in Settings now (it was a key in the header); read here so returning from Settings shows it.
    val showEvents = Settings.get("timeline_events") != "off"
    val items = remember(rows, showEvents) { chatItems(if (showEvents) rows else rows.filter { it.role != Scrollback.Role.EVENT }) }
    // The list is created already standing on the newest message. Opening the page used to start at the top
    // and then animate down through the whole conversation, which read as the chat scrolling itself on every
    // visit. (An item that is taller than the viewport is shown from its start, so a long last reply is read
    // from its first line.)
    val list = rememberLazyListState(initialFirstVisibleItemIndex = (items.size - 1).coerceAtLeast(0))

    // Registered on enter, removed on leave: the sidebar remounts this screen on every
    // navigation, and a listener left behind per visit is a leak that grows all day.
    androidx.compose.runtime.DisposableEffect(Unit) {
        val l: () -> Unit = { rows = Scrollback.snapshot() }
        Scrollback.addListener(l)
        onDispose { Scrollback.removeListener(l) }
    }
    LaunchedEffect(Unit) {
        rows = Scrollback.snapshot()
        Meeting.onRecordingChanged = { recording = it }
        Assistant.onProgress = { progress = it }
        Assistant.onFinal = { progress = "" }
        Assistant.onBusy = { b -> busy = b; if (!b) progress = "" }
        Assistant.onPendingChanged = { pending = Assistant.pending }
        Assistant.onMuteChanged = { muted = Assistant.muted }
        net.kuafuai.andee.desktop.voice.MacVoice.onState = { voice = it }
        net.kuafuai.andee.desktop.voice.MacVoice.onPartial = { heard = it }
        net.kuafuai.andee.desktop.voice.MacVoice.onFinal = { said ->
            heard = ""
            Thread { Assistant.say(said) }.start()
        }
        net.kuafuai.andee.desktop.voice.MacVoice.onError = { msg ->
            // The phone's `svc_voice_error_line` row: a red bubble in the scrollback, so a
            // refused handshake (a dead key, a closed service) is said instead of swallowed.
            Scrollback.add(Scrollback.Role.ERROR, (if (Strings.lang() == "zh") "语音：" else "Voice: ") + msg)
        }
    }
    LaunchedEffect(Unit) { pending = Assistant.pending }
    // A message that arrives while the page is open scrolls into view smoothly. The first run is skipped: the
    // list already stands on the newest one (above), and animating there would replay the slide.
    var shown by remember { mutableStateOf(items.size) }
    LaunchedEffect(items.size) {
        if (items.isNotEmpty() && items.size != shown) list.animateScrollToItem(items.size - 1)
        shown = items.size
    }

    // The microphone does exactly what a tap on the floating ball does (tapToTalk): it stops whatever was
    // running, listens, and a second tap says "done".
    fun toggleMic() = tapToTalk { askToOpenSettings(onOpenSettings) }

    /** Pictures and files from any door — the clip button, a paste, a drop — end up on the same strip. */
    fun attach(items: List<Attachment>) {
        for (a in items) if (attached.size < Attachments.MAX) attached += a
    }
    fun attachFiles(files: List<java.io.File>) {
        Thread {
            val got = files.mapNotNull { Attachments.fromFile(it) }
            javax.swing.SwingUtilities.invokeLater { attach(got) }
        }.start()
    }
    fun choose() {
        Thread {
            val files = Attachments.choose()
            if (files.isNotEmpty()) attachFiles(files)
        }.start()
    }
    /** ⌘V: a picture or copied files are taken; plain text is left for the field to paste. True if handled. */
    fun pasteAttachment(): Boolean {
        val files = Attachments.filesFromClipboard()
        if (files.isNotEmpty()) { attachFiles(files); return true }
        val pic = Attachments.fromClipboard() ?: return false
        attach(listOf(pic)); return true
    }

    fun send() {
        val t = input.trim()
        // Busy blocks a new message, but not the answer to a question the brain is waiting on.
        val answering = AskGate.isWaiting
        if ((t.isEmpty() && attached.isEmpty()) || (busy && !answering)) return
        val sending = attached.toList()
        input = ""
        attached.clear()
        Thread { Assistant.say(t, attachments = sending) }.start()
    }

    // Compose moved drag-and-drop into androidx.compose.ui.draganddrop (1.7+). The
    // files themselves come from the AWT transferable, whose javaFileListFlavor is
    // the one source of truth on the desktop — no need for Compose's own drag data.
    Box(
        Modifier.fillMaxSize().dragAndDropTarget(
            shouldStartDragAndDrop = { true },
            target = remember {
                object : DragAndDropTarget {
                    override fun onStarted(event: DragAndDropEvent) { dropping = true }
                    override fun onExited(event: DragAndDropEvent) { dropping = false }
                    override fun onEnded(event: DragAndDropEvent) { dropping = false }
                    override fun onDrop(event: DragAndDropEvent): Boolean {
                        dropping = false
                        val drop = event.nativeEvent as? java.awt.dnd.DropTargetDropEvent ?: return false
                        val flavor = java.awt.datatransfer.DataFlavor.javaFileListFlavor
                        if (!drop.transferable.isDataFlavorSupported(flavor)) return false
                        @Suppress("UNCHECKED_CAST")
                        val files = runCatching { drop.transferable.getTransferData(flavor) as List<java.io.File> }
                            .getOrNull() ?: return false
                        attachFiles(files)
                        return true
                    }
                }
            },
        ),
    ) {
    Column(Modifier.fillMaxSize()) {
        Header(
            muted = muted, onToggleMute = { Assistant.setMuted(!muted) },
            live = recording || voice == net.kuafuai.andee.desktop.voice.MacVoice.State.LISTENING,
            status = when {
                recording -> if (Strings.lang() == "zh") "正在录音" else "Recording"
                voice == net.kuafuai.andee.desktop.voice.MacVoice.State.LISTENING -> if (Strings.lang() == "zh") "正在听" else "Listening"
                busy -> if (Strings.lang() == "zh") "思考中…" else "Thinking…"
                voice == net.kuafuai.andee.desktop.voice.MacVoice.State.SPEAKING -> if (Strings.lang() == "zh") "正在说" else "Speaking"
                else -> null
            },
        )

        Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp)) {
            LazyColumn(
                state = list, modifier = Modifier.weight(1f).fillMaxWidth().fadeTop(36.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 4.dp, bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (items.isEmpty()) {
                    item {
                        Box(Modifier.fillMaxWidth().padding(top = 24.dp), contentAlignment = Alignment.Center) {
                            SceneOffer { p ->
                                ScenePresets.adoptIfMissing(p.name)
                                Thread { Assistant.say("进入「${p.title}」情景。${p.example}") }.start()
                            }
                        }
                    }
                }
                items(items, key = { it.key }) { it ->
                    when (it) {
                        is ChatItem.Message -> when {
                            it.row.role == Scrollback.Role.EVENT -> EventRow(it.row, onOpenWiki)
                            it.row.kind == Scrollback.KIND_PAGE -> PageCard(it.row)
                            else -> Bubble(it.row)
                        }
                        is ChatItem.Folded -> TopicCard(it.topic, it.count, onOpen = { onOpenTopic(it.topic.id) }, onContinue = { onContinueTopic(it.topic) })
                    }
                }
            }
        }

        if (heard.isNotEmpty()) {
            Row(Modifier.padding(horizontal = 16.dp).padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(AndeeIcon.MIC, Palette.accent, 14.dp)
                Spacer(Modifier.width(6.dp))
                Text(heard, color = Palette.text, fontSize = 13.sp)
            }
        }
        if (WorkLog.active) {
            WorkCard(Modifier.padding(horizontal = 16.dp).padding(bottom = 6.dp))
        } else if (progress.isNotEmpty()) {
            Text(progress, color = Palette.secondary, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 4.dp))
        }

        pending?.let { p ->
            val zh = Strings.lang() == "zh"
            Row(
                Modifier.padding(horizontal = 16.dp).padding(top = 4.dp, bottom = 8.dp).fillMaxWidth().glassSurface(12).padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(AndeeIcon.DOCUMENT, Palette.accent, 16.dp)
                Spacer(Modifier.width(8.dp))
                Text(
                    when (p) {
                        is Assistant.Pending.Edit -> if (zh) "修改「${p.page.title}」：说说想怎么改" else "Revising “${p.page.title}”: say what to change"
                        is Assistant.Pending.Topic -> if (zh) "继续「${p.topic.title}」：想从哪接着聊" else "Continuing “${p.topic.title}”: where to take it"
                        is Assistant.Pending.Task -> if (zh) "关于「${p.what}」：想让它怎么办" else "About “${p.what}”: how to go on"
                    },
                    color = Palette.label, fontSize = 13.sp, modifier = Modifier.weight(1f),
                )
                Box(Modifier.clickable { Assistant.cancelPending() }.padding(4.dp)) { Icon(AndeeIcon.CLOSE, Palette.secondary, 14.dp) }
            }
        }
        InputBar(
            input = input,
            onInput = { input = it },
            listening = voice == net.kuafuai.andee.desktop.voice.MacVoice.State.LISTENING,
            canSend = (input.isNotBlank() || attached.isNotEmpty()) && (!busy || AskGate.isWaiting),
            attached = attached,
            onRemove = { attached.remove(it) },
            onAttach = { choose() },
            onPaste = { pasteAttachment() },
            onMic = { toggleMic() },
            onSend = { send() },
        )
        // The ball's whole vocabulary, pinned where the eye ends up — the phone's line under its card.
        // GitHub and Discord sit after it, the same place the phone puts them: the project's home.
        Row(
            Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                if (Strings.lang() == "zh") "点小球说话 · 双击打字 · 设置里切换性格"
                else "Tap the ball to talk · double-tap to type · switch character in Settings",
                color = Palette.photoInk, fontSize = 11.sp,
            )
            Box(Modifier.clickable { openLink(GITHUB_URL) }.padding(horizontal = 5.dp, vertical = 2.dp)) { Icon(AndeeIcon.GITHUB, Palette.photoInk, 13.dp) }
            Box(Modifier.clickable { openLink(DISCORD_URL) }.padding(horizontal = 5.dp, vertical = 2.dp)) { Icon(AndeeIcon.DISCORD, Palette.photoInk, 13.dp) }
            // WeChat is not a link: it shows Andee's QR code, to add it as a friend.
            Box(Modifier.clickable { wechat = true }.padding(horizontal = 5.dp, vertical = 2.dp)) { Icon(AndeeIcon.WECHAT, Palette.photoInk, 13.dp) }
        }
    }
    if (wechat) WeChatQr(onDone = { wechat = false })
    if (dropping) {
        Box(
            Modifier.fillMaxSize().padding(10.dp)
                .background(Palette.accent.copy(alpha = 0.14f), RoundedCornerShape(18.dp))
                .border(2.dp, Palette.accent, RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text(if (Strings.lang() == "zh") "松开，加到这条消息里" else "Drop to add to this message", color = Palette.title, fontSize = 16.sp)
        }
    }
    }
}

/** Title, or a one-line status when something is live. Stop is with the input box, where the hand already is. */
@Composable
private fun Header(status: String?, live: Boolean, muted: Boolean, onToggleMute: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (live) {
            Box(Modifier.size(8.dp).background(Palette.accent, CircleShape))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            status ?: (if (Strings.lang() == "zh") "动态" else "Timeline"),
            color = if (live) Palette.accent else Palette.title,
            fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.weight(1f))
        val zh = Strings.lang() == "zh"
        Row(
            Modifier.clip(Rounde
