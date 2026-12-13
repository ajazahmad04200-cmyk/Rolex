package net.kuafuai.andee.desktop

import net.kuafuai.andee.brain.LocalBrain
import net.kuafuai.andee.config.BrainConfig
import net.kuafuai.andee.util.Log
import org.json.JSONObject

/**
 * The running assistant: one brain, the providers it can use, and the
 * settings it was built from. Rebuilt only when *who answers* changes —
 * a different key or endpoint — never for how it is asked (model, thinking),
 * which [LocalBrain.retune] applies with the conversation intact.
 */
object Assistant {

    private const val TAG = "Assistant"

    /** Progress lines and final answers, for the window. Called off the UI thread. */
    @Volatile var onProgress: (String) -> Unit = {}
    @Volatile var onFinal: (String) -> Unit = {}
    @Volatile var onBusy: (Boolean) -> Unit = {}
    @Volatile var onSceneChanged: (String?) -> Unit = {}

    /**
     * Answers are read aloud however the question came in — the phone does the same, and a voice that
     * goes quiet when you start typing reads as broken rather than polite. Quiet is the user's call:
     * the speaker button in the chat header, remembered across launches.
     */
    @Volatile var muted: Boolean = Settings.get("mute") == "1"
        private set
    @Volatile var onMuteChanged: () -> Unit = {}

    fun setMuted(m: Boolean) {
        muted = m
        Settings.save(mapOf("mute" to if (m) "1" else "0"))
        // Muting means now, not after the sentence it was already saying.
        if (m) net.kuafuai.andee.desktop.voice.MacVoice.stopSpeaking()
        onMuteChanged()
    }

    /**
     * Shows a command for approval and returns the button pressed. Set by the
     * window; until it is, everything that needs asking is declined.
     */
    @Volatile var askApproval: (net.kuafuai.andee.desktop.shell.ShellTools.Approval) ->
        net.kuafuai.andee.desktop.shell.ShellTools.Answer = { net.kuafuai.andee.desktop.shell.ShellTools.Answer.DENY }

    /** The terminal hand; one per app so running jobs survive a brain rebuild. */
    val shell: net.kuafuai.andee.desktop.shell.ShellTools by lazy {
        net.kuafuai.andee.desktop.shell.ShellTools(
            ask = { askApproval(it) },
            secrets = { secrets() },
            record = { line -> TimelineEvents.body(TimelineEvents.Body.SHELL, line) },
        )
    }

    /**
     * dsh workers (`dsh/DshWorkers`): Andee routes, a DeepSeek Harness session works. One per app, like [shell], so a
     * job in flight survives a brain rebuild. A report comes back as a turn fenced as another agent's words — the
     * worker may have read anything — so it is woken `untrusted`, like a friend's report.
     */
    val dsh: net.kuafuai.andee.desktop.dsh.DshWorkers by lazy {
        net.kuafuai.andee.desktop.dsh.DshWorkers(
            indexFile = AppDirs.file("dsh_workers.json"),
            home = java.io.File(System.getProperty("user.home"), "Andee/workers"),
            ask = { q ->
                val zh = Strings.lang() == "zh"
                val yes = if (zh) "允许一次" else "Allow once"
                runCatching { ProcessBuilder("afplay", "/System/Library/Sounds/Glass.aiff").start() }
                AskGate.ask(q, listOf(yes, if (zh) "不允许" else "Don't allow"), DSH_ASK_MS).button == yes
            },
            onFinished = { _, turn ->
                whenQuiet("dsh-report") {
                    if (brain?.isBusy() != true) busy(true)
                    ensure().wake(turn, untrusted = true)
                }
            },
            onEvent = { text, detail, id -> Scrollback.event(TimelineEvents.Body.DSH.name, text, detail, id) },
            // The user's own DeepSeek key, when Andee itself talks to DeepSeek; otherwise dsh's own credentials.
            key = { config().let { c -> if ("api.deepseek.com" in c.baseUrl) c.apiKey else "" } },
            model = { Settings.get("dsh_model").ifEmpty { net.kuafuai.andee.desktop.dsh.DshWorkers.DEFAULT_MODEL } },
            zh = { Strings.lang() == "zh" },
            tasks = net.kuafuai.andee.desktop.dsh.DshTaskLink { DesktopNotebook.book.tasks },
            // A job a paired phone started: its report goes to the phone's Andee, not to this Mac's brain.
            onRemoteFinished = { w, turn, summary -> Peers.remoteFinished(w.origin, w.id, turn, w.title, summary) },
            onProgress = { id, p ->
                // A job a paired phone started is drawn on that phone, not in this window.
                val origin = dsh.get(id)?.origin.orEmpty()
                if (origin.isEmpty()) DshLive.on(id, p) else Peers.remoteProgress(origin, id, p)
            },
        )
    }

    /** `delegate_task` and friends. Listed only while dsh is installed and not switched off (`dsh` = off). */
    private val dshTools by lazy { dsh.provider { Settings.get("dsh") != "off" } }

    /** How long a worker's request to go wider waits on the user. */
    private const val DSH_ASK_MS = 300_000L

    /** Hides Andee's own windows for the instant of a click; set by the window. */
    @Volatile var hideWindows: (Boolean) -> Unit = {}

    /** Gets the chat window out of the way before a screen tool runs; set by the window. */
    @Volatile var yieldScreen: () -> Unit = {}

    /** The screen hand: accessibility tree, clicks, keys and screenshots. */
    val screen: net.kuafuai.andee.desktop.mac.MacScreen by lazy {
        net.kuafuai.andee.desktop.mac.MacScreen({ hide -> hideWindows(hide) }, { yieldScreen() })
    }

    /** What is installed and what each thing is for: the shelf the brain checks before doing a job by hand. */
    val gear: net.kuafuai.andee.desktop.mac.MacGear by lazy { net.kuafuai.andee.desktop.mac.MacGear() }

    /** Apps, calendar, reminders, contacts, volume, battery and the vault. */
    val device: net.kuafuai.andee.desktop.mac.MacDevice by lazy {
        net.kuafuai.andee.desktop.mac.MacVault.entries()
        net.kuafuai.andee.desktop.mac.MacDevice()
    }

    /** Values that must never reach the model or a log: Andee's own keys, then the vault. */
    private fun secrets(): List<Pair<String, String>> = buildList {
        Settings.get("llm_api_key").takeIf { it.length >= 8 }?.let { add("Andee's model key" to it) }
        Settings.get("api_key").takeIf { it.length >= 8 }?.let { add("Andee's voice key" to it) }
        codeFlyingKey().takeIf { it.length >= 8 }?.let { add("Andee's CodeFlying key" to it) }
        addAll(VaultSecrets.values())
    }

    private var brain: LocalBrain? = null
    private var builtFor: BrainConfig? = null

    /** Where CodeFlying is: the build's address (null only if the build was packaged without one). */
    fun codeFlyingEndpoint() =
        net.kuafuai.andee.config.CodeFlyingEndpoint.parse(CodeFlyingBuild.domain, CodeFlyingBuild.ssl)

    /** The key in effect: one typed in settings, else the build's. */
    fun codeFlyingKey(): String = Settings.get("codeflying_key").ifEmpty { CodeFlyingBuild.key }

    /**
     * The backend in force. Unset is CodeFlying, key or not — the phone's rule.
     */
    fun brainMode(): String = when (Settings.get("brain").trim().lowercase()) {
        BrainConfig.BRAIN_CODEFLYING -> BrainConfig.BRAIN_CODEFLYING
        BrainConfig.BRAIN_HUB -> BrainConfig.BRAIN_HUB
        BrainConfig.BRAIN_LOCAL -> BrainConfig.BRAIN_LOCAL
        "" -> BrainConfig.BRAIN_CODEFLYING
        else -> BrainConfig.BRAIN_LOCAL
    }

    fun config(): BrainConfig {
        val zh = Strings.lang() == "zh"
        val cf = codeFlyingEndpoint()
        val thinking = BrainConfig.normalizeThinking(Settings.get("llm_thinking"))
        val effort = BrainConfig.normalizeEffort(Settings.get("llm_reasoning_effort"))
        if (brainMode() == BrainConfig.BRAIN_CODEFLYING && cf != null) {
            return BrainConfig(
                mode = BrainConfig.BRAIN_CODEFLYING,
                apiKey = codeFlyingKey(),
                baseUrl = cf.llmBaseUrl,
                model = Settings.get("llm_model").ifEmpty { "deepseek-flash" },
                thinking = thinking,
                reasoningEffort = effort,
            )
        }
        return BrainConfig(
            mode = BrainConfig.BRAIN_LOCAL,
            apiKey = Settings.get("llm_api_key"),
            baseUrl = Settings.get("llm_base_url").trimEnd('/').ifEmpty {
                if (zh) "https://api.deepseek.com" else "https://api.openai.com/v1"
            },
            model = Settings.get("llm_model").ifEmpty { if (zh) "deepseek-flash" else "gpt-4o-mini" },
            // Unset is auto; the same saved three-state setting applies to local and CodeFlying.
            thinking = thinking,
            reasoningEffort = effort,
        )
    }

    private fun providers(): List<DesktopBrainHost.ToolProvider> {
        val notes = NotebookTools { name ->
            onSceneChanged(name)
            // Entering and leaving a scene is a row in the timeline, as on the phone.
            TimelineEvents.scene(name?.let { DesktopNotebook.book.scene(it)?.title ?: it })
        }
        return listOf(
            UiTools(),
            MeetingTools(),
            object : DesktopBrainHost.ToolProvider {
                override fun handles(method: String) = notes.handles(method)
                override fun dispatch(method: String, p: JSONObject, callId: String, silent: Boolean, untrusted: Boolean) =
                    notes.dispatchCall(method, p, callId, silent, untrusted)
            },
            shell,
            screen,
            device,
            gear,
            peerTools,
            marketTools(),
            dshTools,
        )
    }

    /**
     * The CodeFlying market (`market_search` / `market_call`), the phone's [net.kuafuai.andee.market.MarketTools].
     * Built from the config the brain is built from, so it is inert — no tools listed, nothing claimed — on any
     * other backend, and a key or backend change rebuilds the brain and this with it.
     */
    private fun marketTools(): DesktopBrainHost.ToolProvider {
        val cfg = config()
        val market = net.kuafuai.andee.market.MarketTools(
            baseUrl = codeFlyingEndpoint()?.marketBaseUrl.orEmpty(),
            apiKey = cfg.apiKey,
            enabled = cfg.mode == BrainConfig.BRAIN_CODEFLYING,
        )
        return object : DesktopBrainHost.ToolProvider {
            override fun handles(method: String) = market.tools().length() > 0 && market.hasMethod(method)
            override fun dispatch(method: String, p: JSONObject, callId: String, silent: Boolean, untrusted: Boolean): Any =
                market.call(method, p)
            override fun extraTools() = market.tools()
            override fun methodOfExtra(toolName: String) = toolName.takeIf(::handles)
        }
    }

    /**
     * `list_devices` / `ask_device`. Listed only while some device is paired: a tool that can only ever answer
     * "nothing is paired" is a promise the model would make to every user who never set this up.
     */
    private val peerTools = object : DesktopBrainHost.ToolProvider {
        override fun handles(method: String) = method.startsWith("peer.")
        override fun dispatch(method: String, p: JSONObject, callId: String, silent: Boolean, untrusted: Boolean): Any =
            Peers.tasks.dispatch(method, p)
        override fun extraTools() =
            if (Peers.store.all().isNotEmpty()) net.kuafuai.andee.peer.PeerTasks.TOOLS else org.json.JSONArray()
        override fun methodOfExtra(toolName: String) = net.kuafuai.andee.peer.PeerTasks.methodOf(toolName)
    }

    /**
     * The other half of [peerTools]: requests from friends, and reports coming back.
     *
     * One of the user's own devices is the user: its request runs in this conversation, like a todo. A friend is
     * somebody else: the user is asked first (unless they chose "always" for that friend), and the work runs in a
     * brain of its own over [net.kuafuai.andee.brain.GuestHost] — no memory, no history, no vault, no terminal —
     * which is dropped when it answers, so one friend's request never sees another's.
     */
    private val peerBrain = object : net.kuafuai.andee.peer.PeerTasks.Brain {
        override fun run(
            from: net.kuafuai.andee.peer.PeerProtocol.Peer, trust: net.kuafuai.andee.peer.PeerStore.Trust, text: String,
            reply: (String?) -> Unit, decline: (String) -> Unit,
        ): Boolean {
            if (config().apiKey.isEmpty()) return false
            val zh = Strings.lang() == "zh"
            if (trust == net.kuafuai.andee.peer.PeerStore.Trust.OWN) {
                // In the scrollback as the user's words, because they are — said on another device. The tag is
                // what tells the person in front of the Mac why Andee just started working on its own.
                Scrollback.add(Scrollback.Role.USER, (if (zh) "（${from.name} 交来的任务）" else "(task from ${from.name}) ") + text)
                whenQuiet("peer-task") {
                    if (brain?.isBusy() != true) busy(true)
                    ensure().peerTask(net.kuafuai.andee.peer.PeerTasks.ownTaskText(from, Peers.tasks.platformOf(from.id), text), reply)
                }
                return true
            }
            Scrollback.add(Scrollback.Role.USER, (if (zh) "（朋友 ${from.name} 请求）" else "(${from.name}, a friend, asks) ") + text)
            whenQuiet("friend-ask") {
                if (!Peers.store.autoAccept(from.id)) {
                    val yes = if (zh) "允许" else "Allow"
                    val always = if (zh) "总是允许" else "Always allow"
                    val no = if (zh) "拒绝" else "Decline"
                    val q = (if (zh) "朋友 ${from.name} 的 Andee 想请我做：" else "${from.name}, a friend's Andee, asks me to: ") + text.take(300)
                    // The card sits beside the ball, which may be on a screen the user is not looking at — and
                    // nobody here asked for anything, so nothing else says a question is waiting. A sound and a
                    // wave are the knock on the door. (Measured: the first friend request timed out unseen.)
                    runCatching { ProcessBuilder("afplay", "/System/Library/Sounds/Glass.aiff").start() }
                    MacBall.onAnswer("[wave]")
                    val a = AskGate.ask(q, listOf(yes, always, no), FRIEND_ASK_MS)
                    when (a.button) {
                        always -> Peers.setAutoAccept(from.id, true)
                        yes -> Unit
                        else -> {
                            Scrollback.add(Scrollback.Role.ASSISTANT, if (zh) "没有替 ${from.name} 做。" else "Did not do it for ${from.name}.")
                            return@whenQuiet decline(
                                if (a.button == no) "Its owner declined this request." else "Its owner did not answer, so it was not done.",
                            )
                        }
                    }
                }
                runAsGuest(from, text, reply)
            }
            return true
        }

        override fun answered(
            from: net.kuafuai.andee.peer.PeerProtocol.Peer, trust: net.kuafuai.andee.peer.PeerStore.Trust,
            task: String, report: String, done: Boolean,
        ) {
            if (config().apiKey.isEmpty()) {
                Scrollback.add(Scrollback.Role.ASSISTANT, report)
                return
            }
            // A task waiting on this friend gets its answer, and its record rides on the turn (Tasks.friendAnswered).
            val book = DesktopNotebook.book
            val ready = runCatching { book.tasks.friendAnswered(from.name, report) }.getOrDefault(emptyList())
            val extra = ready.joinToString("") { "\n\nThis report answers something you are in the middle of:\n" + book.tasks.forPrompt(it) }
            whenQuiet("peer-report") {
                if (brain?.isBusy() != true) busy(true)
                // A friend's report is somebody else's words, and is run as such: no vault, no commands from it.
                ensure().wake(
                    net.kuafuai.andee.peer.PeerTasks.answerText(from, trust, task, report, done) + extra,
                    untrusted = trust != net.kuafuai.andee.peer.PeerStore.Trust.OWN,
                )
            }
        }
    }

    /** The friend's request running now, if any. One at a time: two brains driving one screen is chaos. */
    @Volatile private var guest: LocalBrain? = null

    private fun runAsGuest(from: net.kuafuai.andee.peer.PeerProtocol.Peer, text: String, reply: (String?) -> Unit) {
        // The owner's own turn goes first, and so does a friend's request already running.
        while (brain?.isBusy() == true || guest != null) Thread.sleep(500)
        val zh = Strings.lang() == "zh"
        val g = LocalBrain(
            cfg = config(),
            host = net.kuafuai.andee.brain.GuestHost(DesktopBrainHost(providers(), MacPrompt.Capabilities(shell = false, screen = true, voice = false))),
            onProgress = { BallCaption.push(it); onProgress(it) },
            onFinal = { answer ->
                val clean = net.kuafuai.andee.brain.SpeechMood.parse(answer).text.replace("[END]", "").trim()
                Scrollback.add(Scrollback.Role.ASSISTANT, (if (zh) "（回复 ${from.name}）" else "(to ${from.name}) ") + clean)
                BallCaption.clear()
            },
        )
        guest = g
        busy(true)
        g.peerTask(net.kuafuai.andee.peer.PeerTasks.friendTaskText(from, text)) { answer ->
            reply(answer)
            guest = null
            busy(false)
            frontAfterTask()
            // Not from inside its own loop thread: stop() shuts that thread down.
            Thread { g.stop() }.apply { isDaemon = true }.start()
        }
    }

    /** Long enough to come back to the desk. Nothing else waits on it but the friend, who was told it may take a while. */
    private const val FRIEND_ASK_MS = 300_000L

    @Synchronized
    fun ensure(): LocalBrain {
        val cfg = config()
        brain?.let { b ->
            val old = builtFor
            if (old != null && old.sameBackend(cfg)) {
                if (old != cfg) b.retune(cfg)
                builtFor = cfg
                return b
            }
            b.stop()
        }
        Log.i(TAG, "building the brain (${cfg.mode}, ${cfg.model})")
        val b = LocalBrain(
            cfg = cfg,
            host = DesktopBrainHost(providers(), MacPrompt.Capabilities(shell = true, screen = true, voice = true)),
            onProgress = { BallCaption.push(it); onProgress(it) },
            onFinal = { text ->
                val clean = net.kuafuai.andee.brain.SpeechMood.parse(text).text.replace("[END]", "").trim()
                // The jobs this turn handed to dsh hang under the words that announce them, as one piece.
                Scrollback.add(Scrollback.Role.ASSISTANT, clean, net.kuafuai.andee.peer.HandedJobs.take())
                MacBall.onAnswer(text)
                BallCaption.clear()
                onFinal(clean)
                busy(false)
                if (!muted) net.kuafuai.andee.desktop.voice.MacVoice.speak(text)
            },
            onTurnEnd = { busy(false); frontAfterTask() },
            onSweepSpent = { Sweep.spent(it) },
            // `[quiet]`: the answer is already a timeline row; only rest.
            onQuietFinal = { BallCaption.clear(); busy(false) },
            // The live card and the ball's caption; the folded 「做了 N 步」 row when it ends.
            onStep = { WorkLog.on(it) },
        )
        brain = b
        builtFor = cfg
        return b
    }

    /**
     * 新对话. Puts the stretch on screen away as a topic (no model call: the title is the
     * first thing the user said, the text is the verbatim exchange) and gives the brain a
     * clean context. Same fold the quiet-hour review makes, started by the user instead.
     * Does nothing to a conversation too short to be worth keeping; never touches a turn
     * that is still running — that one is stopp
