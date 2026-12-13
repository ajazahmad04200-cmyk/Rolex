package net.kuafuai.andee.desktop.dsh

import net.kuafuai.andee.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * dsh workers: Andee is the router, a DeepSeek Harness session is the worker (`docs/design/dsh-integration.zh-CN.md`).
 *
 * Andee hands a job that wants a general agent — read a repository, research, run long commands, turn files into
 * other files — to a `dsh --profile sdk` session in a folder of its own (`~/Andee/workers/<id>`), and goes on
 * answering the user. The tool returns at once; the worker's report comes back later as a turn of its own,
 * fenced as another agent's words. What the job produced is read off the folder by the device, before and after,
 * never from the report's prose — the same rule dsh's own deliverables cards follow.
 *
 * Every job belongs to a 「事」 ([TaskLink]): the one the model names, the one the worker it continues was working
 * for, or one the device opens for it. The task waits on the worker, the report answers that wait and brings the
 * task's record into the turn, and 在办 shows which worker a thing is with — so a job handed off is a thing Andee
 * has taken on until it is delivered, not a fire-and-forget.
 *
 * Measured against the real runtime (0.2.2-rc.1) before this was written: `initialize` → `session/working-directory/set`
 * (or `session/resume` to continue) → `session/query` → `session/wait` returns once the agent is idle; the answer is
 * the last assistant text before `turn/end`. The default preset is `workspace-write`: writes outside the folder are
 * refused by its sandbox (`Operation not permitted`) and widening them is an `approval/request`, which this answers
 * — with a card on a turn the user started, with "no" on any other. The protocol has no cancel, so each job is its
 * own process and cancelling a job kills it. The sdk profile does not carry `dsh-workspace-changes`, so the folder
 * snapshot is ours.
 */
class DshWorkers(
    /** Where the index of workers lives (Andee's own data folder). */
    private val indexFile: File,
    /** The parent of every worker's folder; inside the user's `~/Andee`, which Andee's own shell may read. */
    private val home: File,
    /** Ask the user to allow a worker one wider action; true = allowed. Blocks up to the card's timeout. */
    private val ask: (String) -> Boolean,
    /** A finished (or failed) job: the turn text to wake the brain with. Not called for a cancelled job. */
    private val onFinished: (Worker, String) -> Unit,
    /** A row for the timeline: (text, detail, worker id). */
    private val onEvent: (String, String, String) -> Unit = { _, _, _ -> },
    /** The DeepSeek key to hand the worker when Andee itself talks to DeepSeek; empty = dsh's own credentials. */
    private val key: () -> String = { "" },
    /** The model the worker runs on. */
    private val model: () -> String = { DEFAULT_MODEL },
    /** How to find `dsh` (and the `node` it needs); null = not installed. Overridable for tests. */
    private val locate: () -> Bin? = { Bin.find() },
    /** The interface language, for the timeline rows and the approval card. */
    private val zh: () -> Boolean = { true },
    /** The 「事」 a job belongs to; null runs jobs unattached (tests). */
    private val tasks: TaskLink? = null,
    /** A job from a paired device ended: [Worker.origin] is who to tell. Not called for a cancelled job. */
    private val onRemoteFinished: (Worker, String, String) -> Unit = { _, _, _ -> },
    /** A running job's progress changed; null when it ended. For the live card — nobody should be blind to a job. */
    private val onProgress: (String, Progress?) -> Unit = { _, _ -> },
) {

    enum class Status { RUNNING, DONE, FAILED, CANCELLED, INTERRUPTED }

    data class Worker(
        val id: String,
        val title: String,
        val dir: String,
        val trust: DshPlan.Trust,
        val sessionId: String = "",
        val status: Status = Status.RUNNING,
        val createdAt: Long = System.currentTimeMillis(),
        val lastUsed: Long = System.currentTimeMillis(),
        val report: String = "",
        val files: List<String> = emptyList(),
        val tokens: Long = 0,
        val steps: Int = 0,
        val error: String = "",
        val pid: Long = 0,
        val jobs: Int = 0,
        /** The 「事」 its newest job is for; blank when none could be opened. */
        val task: String = "",
        /**
         * Blank when this Mac's own Andee started it. Otherwise the paired device that did (its id): the job belongs to
         * that device's Andee, which holds the 「事」 and hears the report — this Mac's notebook and brain are not involved.
         */
        val origin: String = "",
        )

    /** One item of the worker's own checklist (dsh's `todo_write`): `pending`, `in_progress` or `completed`. */
    data class Todo(val text: String, val status: String)

    /**
     * What a running job is doing, read off its session events as they arrive — the step, what it is on (searching,
     * reading a page, running a command, writing a file), its own checklist and the start of its latest thought.
     * In memory only: it describes a process that is alive.
     */
    data class Progress(
        val id: String,
        val title: String,
        val startedAt: Long,
        val step: Int = 0,
        /** The newest actions, oldest first, at most [RECENT]. */
        val recent: List<String> = emptyList(),
        val thought: String = "",
        val todos: List<Todo> = emptyList(),
        val tokens: Long = 0,
        val files: Int = 0,
    ) {
        /** The checklist item in hand, else the next one; null with no checklist. */
        val current: Todo? get() = todos.firstOrNull { it.status == "in_progress" } ?: todos.firstOrNull { it.status == "pending" }
        val done: Int get() = todos.count { it.status == "completed" }
    }

    /**
     * The worker's side of 「事」 (`config/Tasks.kt`). Which task a job is for, and what its record says, are the
     * device's facts: the model may name a task, but the wait is set and answered here.
     */
    interface TaskLink {
        /** Throws, with the reason the model reads, when [taskId] is not an open task. */
        fun check(taskId: String)
        /** The worker [taskId] handed work to last; null when none. */
        fun lastWorker(taskId: String): String?
        /** The open task worker [workerId] was last working for; null when none is still open. */
        fun ofWorker(workerId: String): String?
        /** Open a task for a job handed over without one; null when one cannot be opened (too many open). */
        fun open(title: String, trust: DshPlan.Trust): String?
        /** [taskId] now waits on worker [w]. */
        fun attach(taskId: String, w: Worker)
        /**
         * Worker [w] ended: its waits are answered with [summary]. [seen] when nobody needs to act on it (the user
         * stopped it). Returns the records of the tasks it answered, for the report's turn; blank when none.
         */
        fun answered(w: Worker, summary: String, seen: Boolean): String
    }

    /** Where `dsh` is and the PATH it needs (it is a node script: `#!/usr/bin/env node`). */
    data class Bin(val dsh: String, val path: String) {
        companion object {
            /**
             * A GUI app does not inherit the user's shell PATH, so `/usr/local/bin` (npm's default) and Homebrew
             * are not on it. Ask a login shell once, then fall back to the usual places.
             */
            fun find(): Bin? {
                val viaShell = runCatching {
                    val p = ProcessBuilder("/bin/zsh", "-lc", "command -v dsh; command -v node").redirectErrorStream(true).start()
                    if (!p.waitFor(5, TimeUnit.SECONDS)) { p.destroyForcibly(); null } else p.inputStream.bufferedReader().readLines().map { it.trim() }
                }.getOrNull().orEmpty()
                val dsh = viaShell.firstOrNull { it.endsWith("/dsh") && File(it).canExecute() }
                    // The first of these is where [DshInstaller] puts it: the user's own folder, which is on no GUI app's PATH.
                    ?: listOf(DshInstaller.PREFIX.path + "/bin/dsh", "/usr/local/bin/dsh", "/opt/homebrew/bin/dsh")
                        .firstOrNull { File(it).canExecute() }
                    ?: return null
                val node = viaShell.firstOrNull { it.endsWith("/node") && File(it).canExecute() }
                val dirs = listOfNotNull(File(dsh).parent, node?.let { File(it).parent }, "/usr/local/bin", "/opt/homebrew/bin", "/usr/bin", "/bin", "/usr/sbin", "/sbin")
                return Bin(dsh, dirs.distinct().joinToString(":"))
            }
        }
    }

    private fun t(z: String, e: String) = if (zh()) z else e

    private val lock = Any()
    private val workers = LinkedHashMap<String, Worker>()
    private val procs = ConcurrentHashMap<String, Process>()
    private val cancelled = ConcurrentHashMap.newKeySet<String>()
    private val live = ConcurrentHashMap<String, Progress>()
    @Volatile private var bin: Bin? = null
    @Volatile private var lookedAt = 0L

    init {
        load()
        reconcile()
    }

    /** Whether the tools are offered: `dsh` is installed here. Looked up again at most once a minute. */
    fun available(): Boolean {
        if (bin != null) return true
        val now = System.currentTimeMillis()
        if (now - lookedAt < 60_000) return false
        lookedAt = now
        bin = runCatching { locate() }.getOrNull()
        return bin != null
    }

    /** Look again at once, not after the minute [available] waits between looks: dsh was just installed. */
    fun forgetLookup() { lookedAt = 0L; bin = null }

    fun get(id: String): Worker? = synchronized(lock) { workers[id.trim().removePrefix("#")] }

    /** What running job [id] is doing now; null when it is not running. */
    fun progress(id: String): Progress? = live[id.trim().removePrefix("#")]

    private fun progressed(id: String, f: (Progress) -> Progress) {
        val next = live.computeIfPresent(id) { _, p -> f(p) } ?: return
        runCatching { onProgress(id, next) }
    }

    // ------------------------------------------------------------------
    // the tools
    // ------------------------------------------------------------------

    /**
     * Hand a job over. Returns at once; the report comes back through [onFinished] (or, for a job that came from a paired
     * device ([origin] set), through [onRemoteFinished] to that device). Such a job opens no 「事」 here and may not name
     * one: the task is the other device's, and so is its notebook.
     */
    fun delegate(p: JSONObject, trust: DshPlan.Trust, origin: String = ""): JSONObject {
        val request = p.optString("task").trim()
        require(request.isNotEmpty()) { "delegate_task needs task — what the worker should do, in full" }
        val b = bin ?: if (available()) bin!! else throw IllegalStateException(
            "DeepSeek Harness (dsh) is not installed on this Mac, so there is no worker to hand this to. Do it yourself, or " +
                "tell the user it can be installed with: npm install -g @deepseek-ai/dsh",
        )
        // The task first: a job for a 「事」 the model named continues the worker that task used last, unless told otherwise.
        val named = if (origin.isNotEmpty()) "" else p.optString("for_task").trim()
        if (named.isNotEmpty()) tasks?.check(named)
        val continueId = p.optString("continue").trim().removePrefix("#").ifEmpty { named.takeIf { it.isNotEmpty() }?.let { tasks?.lastWorker(it) }.orEmpty() }
        val running = synchronized(lock) { workers.values.count { it.status == Status.RUNNING } }
        val title = p.optString("title").trim().ifEmpty { request.lineSequence().first().take(40) }
        var seed: String? = null
        var resume = false
        val now = System.currentTimeMillis()
        val w0: Worker = synchronized(lock) {
            val prior = continueId.takeIf { it.isNotEmpty() }?.let {
                workers[it] ?: throw IllegalArgumentException("There is no worker #$it. Call delegate_status to see the workers there are; do not make an id up.")
            }
            if (prior != null) {
                when (val r = DshPlan.reuse(prior, trust, now)) {
                    is DshPlan.Reuse.Refuse -> throw IllegalStateException(r.why)
                    DshPlan.Reuse.Resume -> resume = true
                    is DshPlan.Reuse.Fresh -> { seed = prior.report; Log.i(TAG, "worker #${prior.id}: fresh session, ${r.why}") }
                }
            }
            if (running >= MAX_RUNNING) throw IllegalStateException(
                "$running dsh workers are already running, the most at once. Wait for one to report, or cancel one with delegate_cancel.",
            )
            val id = prior?.id ?: nextId()
            val dir = prior?.dir ?: File(home, id).path
            val session = if (resume) prior!!.sessionId else "andee-$id-$now"
            val next = (prior ?: Worker(id = id, title = title, dir = dir, trust = trust)).copy(
                title = if (prior != null && p.optString("title").isBlank()) prior.title else title,
                trust = trust, sessionId = session, status = Status.RUNNING, lastUsed = now, error = "", jobs = (prior?.jobs ?: 0) + 1,
                origin = origin,
                )
            workers[id] = next
            save()
            next
        }
        // Which 「事」 this is for: the one named, else the one the continued worker was on, else a new one.
        val task = if (origin.isNotEmpty()) "" else named.ifEmpty { tasks?.ofWorker(w0.id).orEmpty() }.ifEmpty { tasks?.open(w0.title, trust).orEmpty() }
        val w = if (task.isEmpty()) w0 else {
            runCatching { tasks?.attach(task, w0) }.onFailure { Log.w(TAG, "worker #${w0.id}: not attached to $task", it) }
            update(w0.id) { it.copy(task = task) } ?: w0
        }
        File(w.dir).mkdirs()
        // No row of its own for the hand-over any more: the answer that announces the job carries its card (HandedJobs), so
        // "Handed to dsh: …" above and Andee's words below read as two things about one (owner's call, 11-13).
        Thread({ runJob(w, request, resume, seed, b) }, "dsh-worker-${w.id}").apply { isDaemon = true }.start()
        return JSONObject().put("handed_over", true).put("worker", w.id).put("folder", w.dir).put("continued", resume)
            .apply { if (task.isNotEmpty()) put("task", task) }
            .put(
                "note",
                "The worker is on it in its own folder" + (if (task.isNotEmpty()) ", and $task waits on it" else "") +
                    ". Its report will come back as a later turn — do not wait for it or check on it in a loop; tell the user it " +
                    "is in hand and carry on.",
            )
    }

    /** One worker, or the newest few. */
    fun status(p: JSONObject): JSONObject = synchronized(lock) {
        val id = p.optString("id").trim().removePrefix("#")
        if (id.isNotEmpty()) {
            val w = workers[id] ?: throw IllegalArgumentException("There is no worker #$id.")
            return json(w, full = true)
        }
        val arr = JSONArray()
        workers.values.sortedByDescending { it.lastUsed }.take(12).forEach { arr.put(json(it, full = false)) }
        return JSONObject().put("workers", arr).put("installed", available())
    }

    /** Stop a running job: its process is killed, which is the protocol's only way to abandon a turn. */
    fun cancel(p: JSONObject): JSONObject {
        val id = p.optString("id").trim().removePrefix("#")
        val w = synchronized(lock) { workers[id] } ?: throw IllegalArgumentException("There is no worker #$id.")
        if (w.status != Status.RUNNING) return JSONObject().put("cancelled", false).put("note", "Worker #$id is not running.")
        kill(id)
        return JSONObject().put("cancelled", true).put("worker", id)
    }

    /** Every running job. Not called by a tap on the ball, on purpose (see `Assistant.stop`); kept for tests and teardown. */
    fun cancelAll() {
        val running = synchronized(lock) { workers.values.filter { it.status == Status.RUNNING }.map { it.id } }
        running.forEach { kill(it) }
    }

    /** Read one file a worker made, bounded. Only inside that worker's folder. */
    fun read(p: JSONObject): JSONObject {
        val w = worker(p)
        val rel = p.optString("path").trim()
        require(rel.isNotEmpty()) { "read_worker_file needs path, as listed in the worker's report" }
        val root = File(w.dir).canonicalFile
        val f = File(root, rel).canonicalFile
        require(f.path.startsWith(root.path + File.separator)) { "$rel is not inside worker #${w.id}'s folder." }
        require(f.isFile) { "There is no file $rel in worker #${w.id}'s folder." }
        val text = f.readBytes().let { bytes ->
            if (bytes.take(4096).any { it == 0.toByte() }) return JSONObject().put("path", rel).put("binary", true).put("size", f.length())
                .put("note", "Not a text file. open_worker_folder shows it to the user.")
            String(bytes, Charsets.UTF_8)
        }
        val from = p.optInt("offset", 0).coerceIn(0, text.length)
        val to = (from + READ_CHARS).coerceAtMost(text.length)
        return JSONObject().put("path", rel).put("text", text.substring(from, to)).put("offset", from)
            .put("next_offset", if (to < text.length) to else JSONObject.NULL).put("total_chars", text.length)
    }

    /** Show a worker's folder (or one file in it) in Finder. */
    fun open(p: JSONObject): JSONObject {
        val w = worker(p)
        val rel = p.optString("path").trim()
        val target = if (rel.isEmpty()) File(w.dir) else File(w.dir, rel)
        val args = if (target.isFile) listOf("open", "-R", target.path) else listOf("open", target.path)
        runCatching { ProcessBuilder(args).start() }.onFailure { throw IllegalStateException("Could not open ${target.path}: ${it.message}") }
        return JSONObject().put("opened", target.path)
    }

    /** Show worker [id]'s folder in Finder. For the timeline row's and the 在办 card's link. */
    fun openFolder(id: String) {
        val w = get(id) ?: return
        runCatching { ProcessBuilder("open", w.dir).start() }
    }

    private fun worker(p: JSONObject): Worker {
        val id = p.optString("id").trim().removePrefix("#")
        return synchronized(lock) { workers[id] } ?: throw IllegalArgumentException("There is no worker #$id. delegate_status lists them.")
    }

    // ------------------------------------------------------------------
    // one job
    // ------------------------------------------------------------------

    private fun runJob(w0: Worker, request: String, resume: Boolean, seed: String?, b: Bin) {
        val folder = File(w0.dir)
        val before = DshPlan.snapshot(folder)
        val assistant = mutableListOf<JSONObject>()
        var steps = 0
        var tokens = 0L
        var endKind = ""
        var error: String? = null
        // The session this job runs in: the worker's own, or a new one when that one is held elsewhere.
        var sessionNow = w0.sessionId
        val logs = File(home, ".logs").apply { mkdirs() }
        val pb = ProcessBuilder(b.dsh, "--profile", "sdk").directory(folder)
            .redirectError(ProcessBuilder.Redirect.appendTo(File(logs, "${w0.id}.log")))
        pb.environment()["PATH"] = b.path
        key().takeIf { it.isNotBlank() }?.let { pb.environment()["DEEPSEEK_API_KEY"] = it }
        val proc = try {
            pb.start()
        } catch (e: Exception) {
            finish(w0, before, folder, ok = false, error = "could not start dsh: ${e.message}", assistant, 0, 0)
            return
        }
    
