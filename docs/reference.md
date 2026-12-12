# Reference

> Moved here from the README: the parts that matter once you are using it, not when you are deciding to.

### Key features

#### Hands — it uses your phone the way you do

**1. Any app, no integrations.**  
It reads the screen as a compact element outline — one indented line per element, with an id it can  
tap — and when the app draws its own pixels (mini-programs, WebViews, games) it falls back to the  
screenshot. General-purpose models are bad at computing coordinates and good at reading them, so it  
**never does the maths**: every screenshot it sees carries a faint labelled 8×12 grid, it taps by  
*cell + which part of it*, and for tight targets it zooms in and sees a magenta crosshair where the tap  
would land before committing. A per-location guard refuses the fourth tap on the same spot, so a  
confused model stops and asks instead of hammering.

**2. It types like a keyboard, without being one.**  
On Android 13+ it types through the accessibility service's own input channel — the same  
`commitText` path a keyboard uses, into the focused field, **while your own keyboard stays active**.  
Nothing to install, nothing to switch. Older devices fall back to ADBKeyboard.

**3. A few dozen tools, held to honest failure.**  
Screen, input, notifications, SMS, calls, contacts, calendar, location, camera, meetings, TTS/ASR,  
and the dog. Every one checks its runtime permission *before* acting and reports `denied("sms")` rather  
than working around a refusal. Tools return what they saw, not what was hoped for.

**4. It can log in as you without ever holding your password.**  
The vault (Keystore AES-GCM, on the device) stores your accounts; the brain can list them and have the  
password **typed** into the focused field, but no tool will ever return it — not even masked. You see  
every fill on the ball as it happens.


#### Mind — it gets to know you

**5. Scenes: ways of working, ready-made or learned with you.** *(new)*  
"Keep an eye on my messages", "book it for me when it opens" — a scene is a goal, a voice, rules and a  
routine it steps into for a while. Four are ready-made and sit under **Scenes → Ready-made scenes**,  
saved only when you tap Adopt. Beyond those it **learns** its own: after the same kind of session comes  
up a few times, it proposes one; nothing is saved until you say yes. Enter one by saying so, from the  
**Scenes** panel, on a schedule, or automatically when you open an app. A scene's own rules decide how  
much it does on its own — "answer my messages for me" really means it answers. While you are in one, a  
chip under the ball names it; its ✕ leaves it.

**6. It reads your notifications before they interrupt you.** *(new)*  
A cheap, tool-less model call (~500 tokens, against ~22,000 for a full turn) classifies each one:  
**act** on it, **tell** you in a single spoken sentence, or **ignore** it and log why. It is biased  
toward silence, and when it cannot decide it falls back to asking you. The text came from a stranger,  
so it is fenced as data — and a notification-driven turn is **mechanically barred** from the vault  
and from creating or entering a scene, whatever the model was talked into.

**7. Its own memory and its own schedule.**  
`config/Notebook.kt` is what it remembers about the person, and what it promised to do later. One  
test decides what gets written: *"next time I deal with them, would not knowing this make me get  
it wrong?"* The notebook is **private** — the tools are `localOnly` and filtered out of the hub  
payload, so habits and promises never leave the device. On top of it sits a real scheduler, under  
a hard rule: the moment it says "I'll remind you", the task must already be set and confirmed. And it  
is yours to read: the **notebook** has nine tabs — Guard · Self · Cares · Diary · Plan · People · Wiki ·
Memories · **In hand** — and every memory there is deletable. **In hand** is what it has taken on, not a
list of alarms: a thing with an end that can outlive the turn it started in (asked in group B, waiting on
someone in group C) shows up there, until it is delivered.
**Finished topics get put away, not deleted.** A conversation that has ended is the most expensive
thing in every later request and the least likely to be needed again, so the nightly review folds it
into a titled summary with a one-line marker left in its place — and the verbatim conversation is
archived beside it. The scrollback shows a card where those messages stood, offering **Continue**,
**Transcript** and **Made here**; it can read the full transcript back when you ask about a detail the
summary left out, rather than answering from the summary or saying it never happened.

**8. It behaves the same when nobody is watching.**  
After a conversation goes quiet the device sends a `(to yourself …)` turn — Andee reviewing the  
conversation alone, *"nobody is watching you, nobody is waiting for you to answer."* Two rules:  
make no sound, and do not touch the device. It closes out its own promises, notes which habits are  
worth turning into a scene next time, and ends empty-handed rather than inventing something to record.

**9. It has things of its own.** (new)
It keeps **who it is** (a short first-person account it rewrites as things happen), **what it cares about** (a
community you handed it, something it promised someone, a question it wants to work out — each with how often it
means to look), **the people it knows** (only the ones it has actually dealt with, never copied from your
contacts), and a **wiki** (the plans, research and reviews it writes, as Markdown files you can open and send on).
Every night it writes a **diary** page in its own voice — a status report is refused.
**It gets up by itself, with nobody asking**: while you are using the device it checks about every 20 minutes
whether something has waited too long, and if so works on it for a while — writing a plan, tidying the people it
knows, noting a thought, at most one bubble. It **does not touch the screen, speak, or send anything for you**
then, and the device enforces that. How overdue something is, and whether it got done, are counted by the device
from the record, not taken from the model. Settings → On its own turns it off.

#### Face — a character, not a theme

**9. Six looks, nineteen moods, and a face it chooses.**  
Cream, Pigsy, Rascal, Bear and Imp, drawn live in hand-written OpenGL  
ES. Nineteen moods (`ui/ball/Mood.kt`) arbitrate between what it feels, what the voice pipeline is  
doing, and what work is in flight, plus an idle fidget pool that never repeats the same gesture twice  
in a row, *"because a repeat reads as a stuck animation, not a personality."* The model now picks its  
own expression **mid-sentence** — `[happy] Found it, page three. [calm] Want me to open it?` — and the  
face changes in step with the audio. Swipe the ball to change who you are talking to: a look carries a  
`persona` (how it talks) and a `voice` (how it sounds).

**10. Character is delivery, never a licence.**  
§12 of the prompt subordinates the persona to everything above it: it may change wording, rhythm,  
and how it sounds about the task — never what it does, what it is willing to do, or what it tells  
the user is true. And when something is genuinely wrong, the mask comes off.

#### Show and tell

**11. Talk, type, or show it a photo.**  
Tap the ball, or say "Hey Andee" (fully offline wake word). Prefer typing? The typing field takes  
up to six photos — from the camera or the gallery — with or without words.

Tap the ball or use the wake word, then say "Exit Andee" or "Take a break" to stop the task and close Andee.
Automatic follow-up listening cannot trigger exit; exit is declined while a meeting is recording.
The microphone and wake listener stop. Tap the app icon to reopen; Android accessibility reconnection may also restart Andee.

**12. Answers you can keep.**  
Anything structured — a comparison, a plan, meeting minutes — comes back as a page it writes and  
puts on screen. The **Made for you** panel keeps one row per page and holds the revisions behind it —
up to twenty of each — so you can reopen it, delete it, or have it revised by just saying what should
change. **A revision is a new version of the same page, not a second page**, and any earlier version
can be made current again. Ask it to record a meeting and it holds the microphone
for the hour, writing a verbatim transcript to disk as it goes, then turns it into minutes.

#### Body

**13. A body, not a screen.**  
The device is what Andee wears. Camera as eyes, ASR plus an offline wake-word as ears, the  
accessibility service as hands, and — when one is attached — a robot dog as **a leg**. The prompt  
is explicit that it is not a pet on a remote: *"you have not gained a subordinate, you have gained  
a body part."* Bodies differ, so it checks rather than assumes.

**14. A robot dog counts as a leg.**  
The dog is not a smart-home accessory bolted onto a phone app. It runs through a USB OTG dongle  
(Arduino Nano + NRF24L01) on the same body, so a single request — *walk to the kitchen and tell me  
what is on the counter* — can move a physical object and look through a camera, in one task. Turns  
are closed-loop on the phone's own gyroscope, and a tilt past the fall threshold stops it on the  
device without waiting for the brain. Its own safety rules are not negotiable: the original remote  
must be off, the dog refuses to advance inside 20cm of an obstacle, and **if the dongle is unplugged  
mid-motion the body cannot send a stop** — the dog finishes its last action. That last one is a  
firmware limitation this app does not paper over. If you attach a dog, read  
[The robot dog](#the-robot-dog-usb-dongle) before the first move.

**15. The brain is detachable from the body.**  
It runs on the device itself (`brain = local`, the default, calling any OpenAI-compatible endpoint)  
or lives somewhere else and reaches the device over a WebSocket hub. The wire between the two is a  
plain tool-schema contract, so either half can be replaced without rewriting the other. That is what  
makes "any smart hardware as a body" a fact here rather than an aspiration.

#### Two bodies, and friends

**16. The same individual on the Mac.**  
The agent loop, the prompt, the notebook format, the scenes and the guard rails live in `core/` and are the
same code on both. What the Mac adds is its own hands: the accessibility tree of any app, real mouse and
keyboard events, screenshots through ScreenCaptureKit, and **a terminal** — every command classified by risk,
run in a sandbox that cannot read Andee's own data, deletions sent to a trash it can undo, and anything
destructive asked about first. The window looks and behaves like the phone's card: the ball on top, the
conversation underneath, the same gestures.

**17. Friends: Andees that ask each other for help.** *(new)*  
Pairing is a QR code: one device shows it, the other scans it. The code dies in two minutes or three wrong
tries, and the QR names the shower's key, so the scanner pins that key and no other; after that every link
is a signed, encrypted channel with forward secrecy. To the model a friend is like a tool on a shelf — each
says what its body is and can do (`list_friends`) — and `ask_friend` hands it a job. The answer comes back
later as its own turn; nothing waits.  
Two kinds, decided by whoever shows the code: **my device** (trusted like you, same conversation) and
**friend** (somebody else's). A friend's request puts a card in front of its owner — allow, always allow,
decline — and runs in a throwaway brain that has the screen and nothing of the owner's life: no memory, no
history, no vault, no contacts, no terminal, on an allow-list. A notification's turn cannot ask a friend,
and a request handed over cannot be handed on. Same Wi-Fi only, for now.

#### Engineering

**18. No DI framework, no coroutines on the phone, and nothing copied in.**  
On Android, deliberately no Compose either: overlays cannot host it, so all UI there is hand-written `View`
code; there is one service, so dependencies are constructor-injected by hand; concurrency is `Handler` plus
dedicated executors. The Mac is Compose Desktop, because it has real windows. All first-party code.

### Architecture

Three Gradle modules: **`core/`** (the brain, the prompt, the tool schemas, the friend link — plain JVM,
shared), **`app/`** (the Android body) and **`desktop/`** (the Mac body). Each body implements one interface,
`BrainHost`, and the brain never sees an Android or a desktop type.

On Android, one foreground service is the body and there is no main UI. A turn can begin five ways —  
the offline wake word, voice or typing, a notification, a timer, or a request over WebSocket — is  
logged to `ChatHistory`, and is handed to whichever backend is in effect (`brain = local` is the  
out-of-box default).

The agent loop **is** `LocalBrain`. It holds the system prompt constant and inlines the volatile  
parts (clock, notebook index, scenes, pages, photos) into the user message, so the provider's prefix  
cache still hits; it rebuilds the tool table every turn; and it calls the model in a **non-streaming**  
`for` loop of up to `maxSteps` steps. A reply carrying tool calls goes through `methodOf()` to the  
one `CommandDispatcher`; a reply without any ends the turn. The result comes back out through six  
channels — speech, text, a full-screen page, saved artifacts, long text, and physical motion.

![Andee architecture](../docs/architecture.svg)

Everything drawn here is in this repository, down to the guard rails — see  
[Why you can check this instead of trusting it](#why-you-can-check-this-instead-of-trusting-it).

### What it looks like

There is no home screen. What exists:

- **A floating ball.** On the phone the entire UI is `TYPE_APPLICATION_OVERLAY` layers added through  
  `WindowManager` (`ui/FloatingWindowUi`). Unfolded, it is a full-screen card: the ball's face on top
  with a speaker key beside it (answers read aloud, or not), the conversation underneath, an input pill at
  the foot — camera, album, words, send — and a control bar: **Made for you**, **Notebook**, **Scenes**,
  **Friends** (with a count), **✓** (self-check), **⚙** (settings). Looks, gear and the vault open from ⚙.
  When it starts working another app it folds into a ball in the corner and gets out of the way.
- **The ball's gestures are the same everywhere:** tap stops whatever it is doing and listens; double-tap
  stops and opens typing; swipe sideways to change character; long-press opens the card or window.
- **On the Mac,** a floating ball above every app and a chat window with the same doors down the side —
  Chat, Made for you, Notebook, Scenes, Friends, then Self-check and Settings — and the ball above the
  conversation.
- **The launcher icon opens two doors.** With the assistant running, it unfolds the card — exactly  
  what a long-press on the ball does. With accessibility off, it shows the self-check card instead,  
  because that is the one moment the phone has nothing else to tell you why it is doing nothing.
- **`ScreenBodyService`** (`AccessibilityService`) — the whole job. It builds the object graph and  
  starts both network paths.

A handful of transient activities (`PermissionRequestActivity`, `ScanActivity`, `LookActivity`,  
`HtmlActivity`, `TextInputActivity`) exist only to borrow a system capability for a moment. They are  
not pages.

### Permissions: why each one, and what happens if you refuse

This deserves its own section, because the honest version is uncomfortable to read: **the  
permission set this app asks for — accessibility, overlay, notification access, SMS, call log,  
contacts, and the installed-app list — is the same set Android banking trojans are detected by.**  
A security researcher will flag the manifest on sight. That is a reasonable first reaction, and it  
is worth answering rather than dodging.

**The design rule is per-call, not at-startup.** `device/DeviceCommsController.kt` calls  
`ensurePermission()` before *each* sensitive operation and **degrades gracefully when refused** —  
it returns `denied("sms")` and the job stops there. It does not ask for everything at install time  
and it does not lock you out if you say no. That is the opposite of the pattern most Android apps  
in this category use, and it is the single most important thing to understand about this codebase  
before judging the manifest.

Four capabilities are genuinely all-or-nothing, and each is worth stating plainly:

| Capability                                       | Buys you                                                              | If you refuse                                                                                          |
| ------------------------------------------------ | --------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------ |
| **Overlay** (`SYSTEM_ALERT_WINDOW`)              | The ball, subtitles, settings — the entire visible surface            | **Nothing is visible at all.** The only genuinely all-or-nothing grant                                 |
| **Accessibility service**                        | Every `screen.*` tool: tap, type, swipe, screenshot, read the UI tree | The hands are gone. The ball still appears and the dog still works, but it can no longer act on screen |
| **Microphone** (`RECORD_AUDIO`)                  | Streaming ASR and the wake word                                       | Tapping the ball does nothing. A conversation driven from the hub still works                          |
| **USB device** (per-device prompt, not a toggle) | The robot dog                                                         | It is treated as "no dog attached". It will not mention the absence                                    |

Everything else is on-demand and reversible: SMS, call log, contacts, calendar, location, activity  
recognition, camera, installed apps, battery-optimization exemption. Refuse any of them and that one  
capability disappears; nothing else changes. The full per-permission table, mapped to the exact tool  
that needs it, is in **[docs/permissions.md](../docs/permissions.md)**  
([Chinese](../docs/permissions.zh-CN.md)), and the copy for each prompt already exists in  
`device/PermissionsController.kt`.

#### Switching each one on

**Overlay.**

*Why:* the entire UI — ball, subtitles, settings panel — is a `TYPE_APPLICATION_OVERLAY` layer added  
through `WindowManager`. There is no Activity home screen for it to live in instead.

*How:* Settings → Apps → Andee → Permissions → Display over other apps. Or Settings → Apps &  
notifications → Special access → Display over other apps → Andee → on. The first launch usually  
raises a prompt, and tapping "go to settings" from it is the quickest route.

*Verify:* restart the app once the grant is in — the ball should be there immediately.

**Accessibility service.**

*Why:* every screen action — `get_screen_element` / `tap_screen_element` / `swipe_by_coordinates` /  
`type_text` / `submit_input` / `take_screenshot` / `system_action` — goes through the  
`AccessibilityService`. On a non-rooted device it is the only route to real touch events, to reading  
any app's UI tree, and to the system screenshot API.

What the manifest declares (`res/xml/accessibility_service_config.xml`):

- `canPerformGestures` — dispatch touch gestures
- `canRetrieveWindowContent` — read the whole UI tree
- `canTakeScreenshot` — system screenshots (API 30+)

*How:* Settings → Accessibility → Downloaded services / Installed services → **Andee** → on. Android  
then shows the large red warning that the service can view everything you do; confirm it. Some vendor  
ROMs (Xiaomi / Huawei / HONOR) additionally want "allow background p
