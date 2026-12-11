# Changelog

Notable changes to Andee. The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## Versioning policy

- `versionCode` / `versionName` live in `app/build.gradle` and are currently **`33` / `"0.17.0"`**. The
  Mac's product version is read from that same `versionName`, so both bodies carry one number.
- Releases are tagged `vMAJOR.MINOR.PATCH`, `versionName` mirrors the tag without the leading `v`,
  and `versionCode` increases by one per release. `versionCode` must increase **monotonically** or
  Android refuses the upgrade; the same number must never be reused for two different builds.
- MAJOR for a change that breaks the wire protocol or an existing configuration; MINOR for a new
  capability; PATCH for fixes.

**The project starts at `0.x`, and that is the accurate number rather than a modest one.** Nothing is
frozen. The tool-schema contract a hub brain speaks has been rewritten repeatedly
(`net/ToolSchemas.kt` has been rewritten in most releases — it read "in every release so far" until
a release did not touch it, which is why the count is not written down here), the `local.properties`
build flags that decide the first-install language, the thinking default and whether CodeFlying is
compiled in have all been added since, and a saved scene is a shape that only appeared in `0.2.0`. Each of those is something a user or a second implementation would have to rebuild against,
so `0.x` is being honest that MINOR may break. The release that moves off `0` should be the one where
the wire contract is written down well enough that a second implementation could be built from it.

**A version number identifies a release, not a build.** `versionCode` now moves with each release,
so the installed app can say which *release* it came from — but nothing in it moves when `main`
does. A build made from a commit between two tags reports the older release's number, so for
anything not built at a tag, identify it by the short commit hash it was built from. (Embedding that
hash into `versionName` at build time would close this hole; it is not implemented yet.)

## [Unreleased]

## [0.17.0] - 2026-11-28

**Thinking is a property of the work now, not of what triggered the turn — and the phone's voice input is
press-to-talk.**

Plus two things that were making it hard to trust it: a direct question could be answered silently, and a
wait that had gone stale looked exactly like one that was still live.

### Added

- **Thinking is `auto` / `on` / `off`, and it belongs to the work rather than to the trigger.** `llm_thinking`
  and `llm_reasoning_effort` are shared by local and CodeFlying on both bodies (a hub owns its own
  settings); **unset or unreadable is `auto`**, while an old explicit `enabled` / `disabled` still survives
  an upgrade.
  - **`auto` omits both fields** — there is no portable `thinking.type=auto` — so the selected model or
    backend applies its own default. `on` sends `enabled` with an optional high / medium / low; `off` sends
    `disabled`.
  - **Reviews, harvests and heartbeat work turns use that same setting.** The old `noThinking = internal`
    let **the trigger, rather than the task, decide** — which is the thing this release is about. The narrow
    low-latency paths (the one-shot tool-less heartbeat verdict, `PlanMind`, `Locator`, notification triage)
    stay **explicitly disabled because those tasks are lightweight**, not because a notification or a
    heartbeat triggered them.
  - **A thinking reply's `reasoning_content` stays on the assistant message for replay.** Current DeepSeek's
    tool-using thinking contract requires earlier reasoning and returns **400** when it is absent; the old
    `sanitizeAssistant` discarded it, **which is why silent turns had been forced non-thinking in the first
    place**. On a 400 that explicitly names `reasoning_content` — and only with tools and a non-disabled
    setting — `LlmClient` retries **that one request** with thinking disabled, the identical messages and
    tools, and no effort field. It **never invents reasoning, rewrites those words as a user utterance, drops
    history, or changes the saved setting**; `Reply.thinkingFallback` makes `LocalBrain` log the degradation,
    and the next request tries the saved choice again.
- **The phone's voice input is press-to-talk.** A held input-strip button is deliberately **not** a toggle:
  the typing Activity stays up until you release, and a second press cannot switch off a session this press
  did not start. The transcript still goes through the one `onTranscript` path, so **exit commands and both
  brains behave exactly as they do for a ball-initiated voice turn**. A cancel gesture ends it without
  sending.
- **Waits that have gone stale are marked, and the nightly review may tidy the notebook.** A wait older than
  **48 hours** is shown as `(stale)` in the task line the model reads, and the person card shows the age in
  days for 「在等他」 entries. The review rules gain an item that makes tidying **its own judgement rather
  than a rule**: a memory about something now finished, or a preference that has changed, is forgotten or
  overwritten under the same name; **a wait marked stale gets the question "does this still matter?"**, and
  the task is closed only if the answer is no. **The device supplies the facts — the markers and the age —
  and the model makes the judgement.**

### Fixed

- **A direct question is answered audibly, mechanically — not merely asked to be.** `submit(...,
  allowQuiet = false)` is now the default; the phone and the Mac pass `true` **only when the user's own
  explicit 「别出声」 / "do it quietly"** is recognised. Otherwise `quietAllowed` refuses to latch the quiet
  state, **so even a model-written `[quiet]` is stripped** while narration, the spoken answer and the
  follow-up mic all carry on. A ball that says nothing to a direct question looks broken.
  - **The constant system prompt is not rewritten per turn** — that would throw away the prefix cache — so
    the turn-specific rule rides on the user message instead.
  - Device-initiated turns still choose quiet by judgement: when the result is already where it will be seen
    (stage, page, notebook), late at night, or when the user has said they are busy. The two default todos
    (`MORNING_TODO`, `NIGHTLY_PICTURE`) remain the exception that is **not** left to judgement — their text
    tells the model to open with `[quiet]`.

## [0.16.1] - 2026-11-24

**Mac: a message folded into an existing notification is seen now, and a task that drove another app no
longer hides the next one from Andee.**

Both are the same story from two ends: Andee reads notifications from macOS's own store, and two things
were making records invisible to it.

### Fixed

- **A notification that updates in place is no longer missed.** **Feishu** (and others) **fold a new
  message into the previous notification** — bumping `delivered_date` **without creating a new `rec_id`**.
  The incremental query was `rec_id > lastId`, so those folds were **never seen at all**: a second message
  arriving minutes after the first produced **no timeline row**, and the read that would have followed it
  never happened. `delivered_date` is now tracked as **a second incremental key**
  (`rec_id > ? or delivered_date > ?`), seeded from the store's own maximum alongside `lastId`. The raw
  `delivered_date` rides in each row as `d` so the caller can keep the boundary.
  - The timestamp conversion is stated where it happens: the store keeps **Cocoa epoch seconds**
  (`2001-01-01`), so the offset is added back explicitly rather than assumed.
- **A task that drove another app no longer leaves Andee behind it — a new 干完回到前台 switch.** The
  screen tools **yield Andee's own window first** and **nothing put it back**, so after a task that drove
  another app, that app stayed frontmost. **A frontmost WeChat posts no system notification** — so the next
  message was invisible to the reader above. The switch (Settings → 干完回到前台, **off by default**) brings
  Andee's window back **after every turn, without changing which page it is on**.

## [0.16.0] - 2026-11-18

### Added

- **The README is one short page now, English above and Chinese below.** Four demo videos sit at the
  hero in place of the two that were there, one paragraph each so each becomes its own player, and the long
  reference material moved into `docs/` (`reference`, `build-and-provision`, `permissions`,
  `acceptable-use`, each with a `.zh-CN` counterpart). `README.zh-CN.md` is gone: the language switch is an
  in-page anchor, not a second file. The cover's bottom row now shows the desk pet's five characters.

- **Recorded flows — the scenes' hands.** Recorded runs the device plays back step by step, locally,
  with no model call per step: `record_flow_start` arms recording, `wait_for_user` marks a step only
  the user can do, `save_flow` stores it in the notebook (same consent rule as scenes), and
  `run_flow` / `resume_flow` replay it. Every step is verified before it runs — the element must
  still be there, the app must match, and the screen must react — and a failure stops the flow with
  a structured `failed_at` instead of guessing, so the model can fix the screen and resume from that
  step. Human steps speak their note and wait for the user's own hand. Flows are local-only like
  scenes, never reach a hub, and are listed on the user messages next to the scenes.
- **脚本 tab on the 情景 card.** The scenes card now has two tabs — 情景 / 脚本 — so a flow can be
  run straight from the card (no model involved), its steps inspected before it runs, and deleted
  with the same two-tap confirm. Reported: 蔡·鱼儿's token spend on repetitive chores, #43.
- **A recording pill under the status bar.** While `record_flow_start` is armed, a small
  「● 录制中 · N 步」 pill sits at the top of the screen counting steps — the one indicator that
  survives the card folding, which is exactly when recording happens. Hidden for gestures and
  captures like the glow.
- **A stopped flow heals itself instead of ending the conversation.** Reported: *「某一步卡住了，
  就得从头来，或者从头开始重新录」*. A replay now returns a **report**, not a boolean: the step trace,
  `current_screen` (app + visible lines), `resume_from` and a hint; a completed run returns
  `final_screen` with `need_review`, because every tap landing is not the same as the job succeeding.
  `refit_flow` re-anchors one stale step to the element where it is today and **saves the repair into
  the flow**, so an app update no longer kills a script — `mode:done` also prevents a tap the brain
  already performed by hand from firing twice. `flow_status` re-reads the last report.
  A run started from the card's 运行 button now **wakes the brain on a stop** with that report (nobody
  has to say 「修」 first), and a model-driven turn that tries to end with a stopped flow gets one
  device reminder to finish the repair. Three takeovers on the same stuck step within two minutes
  stop the loop and give the user an honest report. §11 tells the brain the whole loop — repair one
  step, resume from it, check the final screen, write the fix back, report — and forbids restarting
  from step 1 or suggesting a re-record. Verified end-to-end on the tablet: forced stop → brain woken
  → 8 tool calls → `done:true`, flow unchanged and replayable.
- **A flow can be repaired by ADDING a step, not only removing one.** After the end-to-end tablet test,
  the one thing the brain could not fix was a script that never opens its own app: `edit_flow` had only
  `drop` / `retype`, so the model reached for `record_flow_start` — the re-record the user forbade.
  `edit_flow` now takes `insert` (`[{"before":1,"kind":"launch","pkg":"com.android.settings"}]`), and
  `FlowStep` has a **`launch` kind** replayed through the same `device.launch` path the brain uses.
  `device.launch` is noted while recording too, so a new flow keeps its opening step. Insert kinds:
  launch / wait / human / type / tap; every selector uses the original `get_flow` numbering, even
  combined in one call. §11 now spells out the fourth failure case and forbids re-recording as a
  repair. Verified on the tablet: a broken one-step flow was fixed by the brain with `edit_flow insert`,
  then ran `done:true` three times in a row from the home screen, with no re-record.
- **A flow can hand a step back to the brain on purpose.** Some jobs are not recordable gestures —
  reading a CAPTCHA, judging a dialog that appears only sometimes, checking an upload really finished.
  A new **`ai` step** (`handoff_to_ai` while recording, or `edit_flow` `insert` with `kind:"ai"`) performs
  no gesture: replay returns `paused:true` with `instruction`, `current_screen` and `resume_from`, NOT a
  failure. The brain does the job with its own tools and `resume_flow`s the tail. A pause is excluded
  from the run statistics, carries no repair flag, and does not consume the self-heal budget; a card run
  wakes the brain with the **instruction** rather than a failure report, so it knows what to do (the
  「修啥」 problem). `FLOW_HANDOFF_REMINDER` stops a model-driven turn ending with the tail unrun.
  `wait_for_user` stays the user's own hand — the two kinds of pause are kept deliberately separate.
  Verified on the tablet: pause on step 2 → brain read the screen → `resume_flow(3)` → `done:true`;
  three hand-offs in one flow all resumed; a hand-off as the LAST step finishes cleanly; card-run
  wake-up, failure-path regression and the two-wake-ups-in-two-minutes loop guard all passed.

- **dsh as a worker: a job handed over comes back as a task.** `delegate_task` hands a job to a DeepSeek
  Harness session (`dsh --profile sdk`) in its own folder and returns at once; the report comes back as a
  **fenced, untrusted turn**. **What a job produced is read off the folder by the device**, not from the
  report's prose. Every job is a task: the device sets a worker wait and answers it on the report
  (`Tasks.workerAnswered`). `continue=<id>` resumes the worker's session; if another dsh window holds its
  write lock, the job goes on in a **new session in the same folder**, told the old report and the files
  already there. **A tap on the ball, a new request and clearing the chat no longer cancel a worker** —
  only `delegate_cancel` does. Live progress (step, time, tokens, its own checklist, newest actions) rides
  in `DshLive`. There is deliberately **no link into dsh's web window**: `dsh web` reads a running session
  as a dead turn and then holds its write lock.
- **在办 (what it is carrying) is now a first-class door on both bodies.** The Mac gets a sidebar list
  above 话题 (answered first, then running, six at most) and one page per task with 接着办 / 说点要求再办 /
  办完了 / 放下; 全部 lists the rest and what was finished in the last seven days. The phone gets a 在办
  key on the top bar (with a count, and a red dot when a task is delivered or answered) opening the same
  list and pages. **The notebook's last tab is now 定时 and keeps only the alarms**, because tasks have
  left it.
- **A phone can use the computer's agent as if it were its own.** When a paired computer offers its agent,
  the phone lists the same tools the Mac lists for its own dsh — `delegate_task`, `delegate_status`,
  `delegate_cancel`, `read_worker_file` — plus `list_worker_files` and `fetch_worker_file`. Calls go over
  the authenticated link; a file is fetched in chunks to disk and **a half-file is never kept**. A worker's
  report arrives as a turn of its own, fenced as another agent's words. **The path to the Mac's folder is
  left out of it.**
  - **The owner's switch is per own device and off by default**, on the friends page. A friend's Andee
    never gets it, and filing a device as a friend takes it away. The Mac does not judge the call — **the
    other Andee already decided**.
  - **A job started this way belongs to that device** (`Worker.origin`): no task is opened on the Mac, the
    report goes back to that device and not to this Mac's brain, and the device sees and reads only its own
    workers, **inside their folders** (links that leave a folder are outside it).
  - `about` now says whether a device offers its agent, and is re-sent when the switch changes.
- **A job handed to the computer's agent is a task on the phone too, with live progress.** The phone opens
  a 「事」 that waits on the worker the computer returned; the report answers that wait and rides on the
  report's turn with the task's record, and **a job that never started leaves no task behind**. The
  computer sends step, time, checklist and newest actions to the phone that started it at most every two
  seconds. **The agent is described to the phone's model as a capability of its own**, in a paragraph of
  its own — not as something a friend can do.
- **A worker's files are listed and opened in the app on both bodies.** The phone's 工作文件 card reads
  text **in the card** (Markdown drawn as Markdown) instead of handing it to the system, which had
  resolved `text/markdown` to a music app that opened and closed at once; other types go through a
  chooser, and a phone with no viewer says so. The Mac gets a page that lists the worker's folder and opens
  a file from there. **Nothing leaves the worker's folder**, and a link that would counts as outside.
- **A task with a worker running offers 停止 dsh, and closing it asks about the worker first.** Carrying on
  or adding a requirement does nothing for a running worker — dsh takes no word mid-run, it can only be
  stopped — and 放下 / 办完了 used to close the 事 while **leaving the worker running on the user's quota
  with nobody to take its report**. While a worker runs, both bodies show 停止 dsh / 办完了 / 放下, and
  **办完了 and 放下 ask first**: stop it and close, leave it running and close, or cancel.

### Fixed

- **A tap that changes nothing is no longer reported as a miss.** `screen_changed:false` on a refresh,
  toggle or submit used to come back as *「the screen did NOT react to this tap」*, sending the brain into
  a re-aim loop while the replay engine counted the same step as `done`. The hint now says the tap WAS
  delivered, alongside `tap_delivered:true` and `screen_changed_meaning`; `relocated:true` carries an
  `anchor_note` so it is not mistaken for a mis-aim.
- **The per-step app gate stopped trusting a stale cache.** `ScreenController.currentPkg()` is only the
  last tree dump's package — null, or still 「home」 after an app has already come forward. The gate now
  reads the live window first, and a `launch` step double-checks with a tree dump before declaring
  failure. Without this a flow started from the home screen either ran its taps on the launcher or
  reported a launch that had succeeded as stopped.
- **A background launch now opens through our own invisible stage, and Xiaomi's guard is tapped through.**
  HyperOS aborts ANY Activity start from a background app — even Andee's own — unless the launcher is
  the foreground app, and it measures the abort window in seconds after HOME. `device.launch` /
  `open_url` / `set_alarm` / a flow's `launch` step now go home via `GLOBAL_ACTION_HOME` (the one route
  the ROM executes as the system and never aborts), settle past the window, open through a new
  transparent `LaunchPadActivity` that hands the intent on from the foreground and vanishes, then VERIFY
  the target actually reached the foreground — retrying once from the launcher before reporting. For
  apps Xiaomi guards (TikTok measured), the chained-launch confirmation dialog is tapped by Andee
  itself — the launch was the user's request, so its 「允许」 is the user's standing permission — and
  only a dialog that could not be tapped becomes an error that names it. `launch_app` returning success
  while nothing opened is gone; so is the minutes-long loop of retry-dialog-retry.
- **A failure report now names the KIND of stop.** `failure_class` — launch_blocked / wrong_screen /
  stale_anchor / screen_frozen / user_absent / b
