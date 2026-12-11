<p align="center">  
  <img src="images/cover.png" width="100%"  
       alt="Andee — it becomes the soul of the device. A phone, a tablet, or anything with a body.">  
</p>

<p align="center">  
  <a href="https://www.codeflying.app/andee">Build online</a> ·  
  <a href="#install">Install</a> ·  
  <a href="docs/getting-started.md">Getting started</a> ·
  <a href="#what-it-does">What it does</a> ·  
  <a href="#why-it-is-not-a-phone-assistant">Why it is different</a> ·  
  <a href="docs/build-and-provision.md">Build from source</a> ·  
  <a href="docs/reference.md">Reference</a> ·  
  <a href="docs/permissions.md">Permissions</a> ·  
  <a href="SECURITY.md">Security</a> ·  
  <a href="DISCLAIMER.md">Disclaimer</a> ·  
  <a href="LICENSE">License</a>  
</p>

<p align="center">  
  <a href="#中文">中文</a> ·  
  <a href="#安装">安装</a> ·  
  <a href="docs/getting-started.zh-CN.md">入门指南</a> ·  
  <a href="docs/reference.zh-CN.md">参考</a> ·  
  <a href="docs/permissions.zh-CN.md">权限</a> ·  
  <a href="DISCLAIMER.zh-CN.md">免责声明</a>  
</p>

<p align="center">  
  <a href="https://www.codeflying.app/andee"><img alt="Build online" src="https://img.shields.io/badge/build%20online-no%20token%20setup-12b76a"></a>  
  <a href="LICENSE"><img alt="License" src="https://img.shields.io/badge/license-Apache--2.0%20%2B%20conditions-155eef"></a>  
  <a href="app/build.gradle"><img alt="Platform" src="https://img.shields.io/badge/platform-Android%2011%2B%20(API%2030)-3ddc84"></a>  
  <a href="desktop/build.gradle"><img alt="macOS" src="https://img.shields.io/badge/platform-macOS%2014%2B%20(arm64%20%2F%20x64)-555555"></a>  
  <a href="app/build.gradle"><img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-2.1.21-7f52ff"></a>  
  <a href="docs/permissions.md"><img alt="No content telemetry" src="https://img.shields.io/badge/telemetry-no%20content-0f6e56"></a>  
  <a href="CONTRIBUTING.md"><img alt="PRs welcome" src="https://img.shields.io/badge/PRs-welcome-fdb062"></a>  
</p>

<p align="center">  
  <a href="#english"><img alt="English" src="https://img.shields.io/badge/English-d9d9d9"></a>  
  <a href="#中文"><img alt="中文" src="https://img.shields.io/badge/中文-d9d9d9"></a>  
</p>

<p align="center">
  <a href="https://trendshift.io/repositories/304932?utm_source=trendshift-badge&amp;utm_medium=badge&amp;utm_campaign=badge-trendshift-304932" target="_blank" rel="noopener noreferrer"><img src="https://trendshift.io/api/badge/trendshift/repositories/304932/daily?language=Kotlin" alt="kuafuai%2Fandee | Trendshift" width="250" height="55"/></a>
</p>

<h1 align="center">Andee</h1>

<h3 align="center">Anything you can do, it can — and it becomes the soul of the device.</h3>

<p align="center">  
  <b>Not the assistant that helps you operate your phone — not a tool, not a companion.  
  
  What moves in is not an app on the phone.</b>  
  
  A phone, a Mac, a tablet — each is a body it lives in. And the Andees on different devices can be **friends**.  
  
  No root. No custom ROM. <b>One APK on Android, one app on the Mac.</b>  
</p>

<table>
  <tr>
    <td><video src="https://github.com/user-attachments/assets/b092ec8d-d9ad-4f6b-9f5f-4312f5f1cedf" controls></video></td>
    <td><video src="https://github.com/user-attachments/assets/c54d8148-7ba9-4e5a-b5c9-de51839655ec" controls></video></td>
    <td><video src="https://github.com/user-attachments/assets/e79d05c3-5521-4679-8981-b6ba761be23a" controls></video></td>
    <td><video src="https://github.com/user-attachments/assets/71031c67-d53e-4b48-8c42-60417106fada" controls></video></td>
  </tr>
</table>

<a id="english"></a>

## Andee is a personal agent

Tell it what you want. It does it on your phone and on your Mac, the way you would: it opens the app, taps, types,
reads the screen. When a job is long, it hands it to a helper and keeps talking to you. It remembers you, and it
keeps working when you are not asking.

This is the shape DeepSeek calls a [Super Agent](https://github.com/deepseek-ai/dsh-superagent-prototype): one agent
that talks to you and keeps track of everything, and helpers that go off and do the long work. DeepSeek built theirs for a
team's GitHub repository and says it is a research prototype. Andee is the same idea for one person, on the
devices they already use.

| | **Andee** | OpenClaw | ChatGPT dots | Gemini on the phone |
| --- | --- | --- | --- | --- |
| Runs on | your own phone and Mac | your own Mac, Windows or Linux | OpenAI's cloud, each with its own cloud computer | Google's cloud |
| Works in any phone app, without the app doing anything | **Yes** | not stated | not stated | only supported apps, a few phones, US and Korea, beta |
| Works your computer | **Yes** | files, shell, browser | can link one computer | no |
| Remembers you between chats | **Yes**, in a notebook that stays on your device | yes | yes | not stated |
| Acts when you have not asked | **Yes**, with an off switch | not stated | not stated | recurring tasks |
| Hands long jobs to a helper while you keep talking | **Yes** (works from the Mac; phone to Mac not yet tested on a device) | not stated | not stated | not stated |
| Open source | Yes | Yes | No | No |

"Not stated" means their own pages do not say. It does not mean they cannot. The other columns come from
[OpenClaw's page](https://github.com/openclaw/openclaw),
[a comparison of nine assistants](https://resources.rework.com/tools/ai-agents/best-personal-ai-agents-2026) and
[a report on Gemini and Siri](https://blog.rottenwifi.com/gemini-leads-siri-in-android-app-automation-for-now/),
read in November 2026. Products change; check theirs.

## What it does

- **Any app, nothing to set up in the app.** It looks at the screen and taps like you do. On the Mac it also uses
  windows and a terminal, and asks you first before anything risky. If you can do it with your thumb, it can.
- **Long jobs go to a helper.** Research, a code repository, a pile of files, a command that runs for an hour. Andee
  gives it to an agent on your Mac ([DeepSeek Harness](https://github.com/deepseek-ai/deepseek-harness)) and
  keeps talking to you. When it is done, the files show up in the app and you open them there. Your phone can
  use the Mac's agent too.
- **It keeps track of what it took on.** Who it is waiting for, whether they answered, what it delivered. A job stays
  on the list until you say it is done, not when Andee says so.
- **It reads your notifications first.** It handles the ones you asked it to, tells you about the ones that matter in
  one sentence, and drops the rest.
- **It logs in for you without knowing your password.** The vault types it into the box. No tool can read it back.

## Why it is not a phone assistant

A phone assistant waits for you to ask. Andee does not wait.

- **It has its own notebook.** Who it is, what it cares about, the people it knows, a diary. It stays on your device.
  You can read every entry and delete any of them.
- **It works when you are not asking.** When a conversation goes quiet it looks back over it and finishes what it
  promised. It checks for things that have waited too long and works on them, with the same tools it has when you
  ask, but quietly: it does not speak, and what it did shows up in your timeline. You can turn this off in
  Settings, and one tap on the ball stops everything it is doing. What it may send to people, spend or delete is
  limited by rules, not by a lock. [SECURITY.md](SECURITY.md) says where those rules stop being enough.
- **It stays quiet by default.** A notification is either handled, mentioned in one line, or dropped with a note
  saying why. A message from a stranger cannot open your vault, no matter what it says. That check is in the code, not
  in the prompt.
- **It has its own face and voice.** Six looks and nineteen moods, and the model chooses the face as it speaks.
- **It has friends.** The Andees on your own devices can ask each other for help. So can someone else's, if its owner
  agrees, and then the job runs where it cannot see your memory.

It lives in two places today, an Android phone or tablet and a Mac, and it can drive a small robot dog. It is the
same Andee on both.

## Install

**Easiest: build it on [CodeFlying](https://www.codeflying.app/andee).** Open the page, tap build, scan the code to
download. The package already has the model and voice keys in it, so it can talk as soon as it is installed. New
accounts get a free allowance, then you pay for tokens. (中文：[codeflying.net/andee](https://www.codeflying.net/andee).)
CodeFlying is a separate service with its own terms, prices and data handling.

**Or download a release** from [GitHub](https://github.com/kuafuai/andee/releases/latest):

| Device | File | After installing |
| --- | --- | --- |
| Android phone or tablet (Android 8.1+) | `andee-<version>-en-android-arm64-v8a.apk` (nearly every device) | turn on Overlay, then Accessibility |
| Mac, Apple silicon (macOS 14+) | `andee-<version>-en-mac-arm64.dmg` | drag Andee to Applications; allow Accessibility and Screen Recording when asked |
| Mac, Intel | `andee-<version>-en-mac-x64.dmg` | same |

Release files have no keys in them. Put your CodeFlying key in ⚙ → **Backend**, or switch to On-device and enter your
own model and voice keys. Then tap the ball and talk. [Permissions](docs/permissions.md) explains why each one is
needed and what happens if you say no. [Getting started](docs/getting-started.md) is the short first-run guide.

## You can check all of this

There is no analytics SDK and no tracking of what you say. The only thing that reaches the maintainers is the update
check: the version number, phone model and brand, system version, interface language and a random install ID. The
whole agent loop is in this repository, including the parts that stop it from doing harm: the vault, the turns that
cannot touch it, the commands that need your yes. Where it falls short is written down in [SECURITY.md](SECURITY.md)
and the [disclaimer](DISCLAIMER.md).

[Build it yourself](docs/build-and-provision.md) ·
[Everything it can do, how it is built, the wake word, the robot dog](docs/reference.md) ·
[Changelog](CHANGELOG.md) · [Contributing](CONTRIBUTING.md) · [Report a vulnerability, privately](SECURITY.md)

## Showcase

**Built something with it? Show us.** The ones worth collecting are usually the ones nobody planned
— the odd workaround, the thing it turned out to be able to do, the one that made you laugh. It does
not have to be useful.

Post it in **[Show and tell](https://github.com/kuafuai/andee/discussions/categories/show-and-tell)**,
one case per post, so each one can be discussed on its own. Three things make a post useful to the
next person:

- **What it ran on** — device, Android version, ROM. This app talks to Android at a level where ROMs
  disagree, so "worked on my phone" tells a reader almost nothing.
- **What you asked for, and what it actually did** — the sentence you really said is more
  interesting than a summary of it.
- **A link, if you have one** — YouTube, Bilibili, X, your own blog, anything public. GitHub cannot
  play a video inside a README, so it will be a clickable link rather than a player. On YouTube you
  can make it a thumbnail that looks like one:

[![Watch it](https://img.youtube.com/vi/VIDEO_ID/hqdefault.jpg)](https://www.youtube.com/watch?v=VIDEO_ID)

(substitute the id from the video's URL — `youtube.com/watch?v=VIDEO_ID`)

**One thing here is not a formality: this app reads the screen.** A screenshot or a recording is a
picture of your messages, your notifications, and whatever else happened to be open at the time.
Blur or avoid anything private — yours or anyone else's — before it goes up.

## Contributing

- **Code** — read [CONTRIBUTING.md](CONTRIBUTING.md) ([Chinese](CONTRIBUTING.zh-CN.md)) first. It covers
  the code style, and the rules for the three different kinds of Chinese in this codebase (only one
  of them is translated). Changing a persona or a mood has its own section there; that is not
  ordinary copy.
- **Bugs** — the issue tracker wants your **device, Android version, ROM and logcat**. This app
  talks to Android at a level where ROMs disagree: a call that works on AOSP can fail silently on
  MagicOS. Without that, most reports cannot be reproduced.
- **Personas and looks** — a new look writes tone and nothing else; capabilities belong to the
  rulebook, not to a character.
- **Docs and translations** — welcome. Both READMEs are now self-contained, so either one can be
  corrected on its own; the Chinese one is the one that has to stay accurate for provisioning, since
  it is the one most installers will read.


### Contributors

<!-- Replace with a real contributors image once the project has a public home.
     GitHub: <img alt="Contributors" src="https://contrib.rocks/image?repo=kuafuai/andee" /> -->

<!-- Demo GIF, demo video and stills — the three assets this README still needs.
     Capture all of them on a real device; an emulator makes this app look like nothing.
       1. images/demo.gif                       10–15s loop: the ball reacting while a task runs
       2. a full demo video                     30–60s, GitHub attachment link (drag-drop upload), goes at the top
       3. images/shot-{ball,phone,dog}.png      three stills, including the dog mid-motion
     Shot list for the video, in order: wake it by voice → it opens an app and taps through it →
     the ball's face changes as it works → a page it wrote appears → the dog moving. The dog is the
     clearest single proof that this is a body and not a UI, so do not cut it for time. -->

## Community & contact

| Channel | Use it for |
|---|---|
| Issue tracker | Reproducible bugs, engineering work |
| Show and tell | What you built with it, fun or not — see [Showcase](#showcase) |
| Security | Vulnerabilities — privately, never in a public issue. See [SECURITY.md](SECURITY.md) |
| Product / online | Trying Andee without building it yourself — [codeflying.app](https://www.codeflying.app/andee) · [codeflying.net](https://www.codeflying.net/andee) |
| WeChat | Add Andee as a friend — scan the code below, or tap the WeChat icon at the foot of the chat |

<p align="center"><img src="images/wechat-qr.jpg" width="220" alt="Scan with WeChat to add Andee as a friend"></p>

## Security disclosure

Please do not open a public issue for a security problem. The private reporting channel and the
process are in **[SECURITY.md](SECURITY.md)**.

That document also lists the **known limitations** you should read before deploying this, including
one that matters on any network you do not control: the debug WebSocket server binds `0.0.0.0:9008`
and does not authenticate its clients. [docs/permissions.md](docs/permissions.md)
([Chinese](docs/permissions.zh-CN.md)) explains each permission against a concrete tool, and
[SECURITY.md](SECURITY.md) is honest about what is not fixed yet.

## Disclaimer and acceptable use

Two documents, and both are conditions of use rather than formalities. Each has a Chinese
counterpart (`*.zh-CN.md`), linked from the top of the file:

- **[DISCLAIMER.md](DISCLAIMER.md)** ([Chinese](DISCLAIMER.zh-CN.md)) — what this software is
  (experimental, no SLA, no warranty), **exactly where your data goes**, what it is actually
  capable of, and who bears the consequences.
- **[docs/acceptable-use.md](docs/acceptable-use.md)** ([Chinese](docs/acceptable-use.zh-CN.md)) —
  the prohibited uses. Violating them exceeds the licence and terminates it automatically.

The four points worth reading even if you read nothing else:

- **It can spend money.** There is no payment tool, and there does not need to be — it taps. The only
  thing blocking a completed transfer is Android's own `FLAG_SECURE`; **this project has no guardrail
  on that path.** Keep a human present for anything financial, and treat *"the AI did it"* as no
  defence, because it is not one.
- **What it sends is yours.** Messages, posts, calls and orders go out under your name.
- **Your data leaves the device.** There is no analytics SDK in this repo — but speech goes to
  whichever speech provider you select (Volcengine by default, Google if you pick it), the conversation
  plus every tool result goes to whichever brain endpoint you configure,
  and the version check goes to a server the maintainers run. Local mode changes the destination, not
  the fact.
- **It can be steered by what is on screen.** Anyone who can get you to open a page can influence it.

## License

[Apache-2.0 **with additional conditions**](LICENSE) — no multi-tenant SaaS, no white-labelling
that removes the branding, and no embedding it in another product without written authorisation.
GitHub reports this as `NOASSERTION`; that is expected, not a misconfiguration.

Bundled third-party components are inventoried in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
Read it before redistributing: **the ML Kit barcode SDK and the `play-services-*` stubs are not
open-source**, and the barcode model is fetched from Google at runtime.

See [CHANGELOG.md](CHANGELOG.md) for what changed and for the versioning policy. The latest release is
**`v0.17.0`** — pre-1.0 on purpose, because the wire contract and the build flags are still moving.

## Related documents

- [docs/getting-started.md](docs/getting-started.md) ([Chinese](docs/getting-started.zh-CN.md)) — the short first-run path from installation to a basic interaction
- [docs/permissions.md](docs/permissions.md) ([Chinese](docs/permissions.zh-CN.md)) — why it asks for
  the permissions it asks for, each one against a concrete tool
- [docs/architecture.svg](docs/architecture.svg) ([Chinese](docs/architecture.zh-CN.svg)) — the whole
  thing on one page: a turn in, the agent loop, six ways out
- [DISCLAIMER.md](DISCLAIMER.md) — where your data goes, what it can do, who bears the consequences
- [docs/acceptable-use.md](docs/acceptable-use.md) ([Chinese](docs/acceptable-use.zh-CN.md)) — the
  prohibited uses
- [SECURITY.md](SECURITY.md) — threat model, known limitations, vulnerability reporting
- [CONTRIBUTING.md](CONTRIBUTING.md) ([Chinese](CONTRIBUTING.zh-CN.md)) — contribution guide, including
  the rules for changing a persona
- [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) — dependency licence inventory
- [CHANGELOG.md](CHANGELOG.md) — what changed
- [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md) — community conduct
- [CLAUDE.md](CLAUDE.md) — architecture tour


---

<a id="中文"></a>

<p align="center">
  <img src="images/cover.zh-CN.png" width="100%"
       alt="Andee —— 他会成为这台设备的主人：手机、平板，或任何有身体的设备。">
</p>

<h1 align="center">Andee</h1>

<h3 align="center">任何你能做的事情它都能，它会成为这台设备的主人。</h3>

<p align="center">
  <b>他不是那种帮你操作手机的助手，也不是工具或伙伴 ——<br>
  住进来的不是一个 App，是一个灵魂。</b><br>
  手机、Mac、平板，都是他住进去的身体；不同设备上的 Andee，还能成为<b>朋友</b>。<br>
  不用 root，不用刷机，不用插着电脑。<b>Android 上一个 APK，Mac 上一个 App。</b>
</p>

## Andee 是你的 Personal Agent

你跟它说想要什么，它就在你的手机和 Mac 上去做，跟你自己做一样：打开 App、点、打字、看屏幕。活儿太长，它就交给
帮手去干，自己继续跟你说话。它记得你，你没叫它的时候，它也在干活。

这就是 DeepSeek 说的 [Super Agent](https://github.com/deepseek-ai/dsh-superagent-prototype)：一个对着你、替你记账的
agent，加一群去干长活的帮手。DeepSeek 做的那个是给团队的 GitHub 仓库用的，他们自己说只是研究原型。Andee 是同一个
思路，给一个人用，装在他每天用的设备上。

| | **Andee** | OpenClaw（小龙虾） | WorkBuddy | 豆包手机 |
| --- | --- | --- | --- | --- |
| 跑在哪 | 你自己的手机和 Mac | 你自己的 Mac、Windows、Linux | 腾讯说操作在本地电脑完成 | 字节和中兴做的手机，助手在系统里 |
| 能在手机任何 App 里操作，App 不用做任何适配 | **能** | 没说 | 没说；手机端用来远程指挥电脑 | 第一代能；据晚点报道，新一代对头部 App 改成谈合作 |
| 能操作你的电脑 | **能** | 文件、命令行、浏览器 | 文件、PPT、浏览器 | 不适用 |
| 跨对话记得你 | **能**，记在你设备上的小本本里 | 能 | 没说 | 没说 |
| 你没开口它也行动 | **能**，可以关 | 没说 | 能，可设定时任务 | 没说 |
| 长活交给帮手，自己继续陪你 | **能**（Mac 上能用；手机连 Mac 还没在真机上测过） | 没说 | 没说 | 没说 |
| 开源 | 是 | 是 | 否 | 否 |

「没说」是指它们自己的页面没讲，不等于做不到。其余几列来自
[OpenClaw 的页面](https://github.com/openclaw/openclaw)、
[WorkBuddy 的腾讯云介绍](https://cloud.tencent.com/act/solution-ai-application1-17582)和
[媒体对豆包手机的报道](https://www.cnblogs.com/htai/p/21609949)（转述晚点 LatePost 7 月 17 日的消息），
2026 年 11 月读的。产品每个月都在变，请以它们自己为准。

## 它能替你做什么

- **任何 A
