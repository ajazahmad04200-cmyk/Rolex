package net.kuafuai.andee.desktop

import androidx.compose.foundation.layout.Box

import androidx.compose.foundation.layout.heightIn

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import net.kuafuai.andee.config.BrainConfig
import net.kuafuai.andee.desktop.pet.Pet
import net.kuafuai.andee.desktop.pet.PetConfig
import net.kuafuai.andee.desktop.pet.PetFace
import net.kuafuai.andee.desktop.pet.PetLibrary
import net.kuafuai.andee.desktop.pet.PetPose
import net.kuafuai.andee.desktop.pet.pickCustomPet

/** A string from the phone's own resources (generated into strings_*.properties), so the wording is the phone's. */
private fun st(key: String, vararg a: Any): String = Strings.get("s_$key").let { if (a.isEmpty()) it else String.format(Strings.locale(), it, *a) }

/**
 * The settings card, laid out as the phone's: 后端 (with the voice provider inside it), 外观, 小本本,
 * 消息提醒, 保险箱, 单次任务最多步数, and a 高级 fold carrying 显示云端选项, 诊断 and the destructive
 * buttons. Wording comes from the phone's string resources, so a label cannot drift from its twin.
 *
 * What differs is only what the Mac is: a 命令行 and SSH keys section (the Mac has a shell), no wake
 * word, no typing-IME row (neither exists here), and no 形象与表情 / 自检 doors, which the sidebar
 * already is.
 */
@Composable
fun SettingsScreen(
    onDone: () -> Unit,
    onOpenGear: () -> Unit = {},
    onOpenVault: () -> Unit = {},
    onOpenExpressions: () -> Unit = {},
) {
    val zh = Strings.lang() == "zh"
    fun t(a: String, b: String) = if (zh) a else b
    val v = remember { mutableStateMapOf<String, String>().apply {
        putAll(Settings.all())
        // The key in effect is shown, typed or the build's; saving it back unchanged stores nothing (below).
        put("codeflying_key", Assistant.codeFlyingKey())
    } }
    // How the user wants notifications handled (NotifyRule): set by telling Andee, shown and editable here.
    var notifyRule by remember { mutableStateOf(DesktopNotebook.book.notifyRule.text()) }
    var fullOpenAsk by remember { mutableStateOf(false) }
    var advanced by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf("") }   // "", "chat", "notes", "factory"
    // The tab shown: nothing saved is CodeFlying, the default tab for a new install.
    val brain = v["brain"].orEmpty().ifEmpty { "codeflying" }.let { if (it == "hub" && v["show_hub"] != "on") "codeflying" else it }

    // The voice provider the card shows is the one in force: a saved pick, else by language.
    val provider = when (v["voice_provider"].orEmpty().trim().lowercase()) {
        "google" -> "google"
        "huoshan" -> "huoshan"
        else -> if (Strings.lang() == "en") "google" else "huoshan"
    }
    val en = Strings.lang() == "en"
    val llmModelHint = if (en) "gpt-4o-mini" else "deepseek-flash"
    val llmUrlHint = if (en) "https://api.openai.com/v1" else "https://api.deepseek.com"

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        GlassHeader(st("settings_title"), subtitle = t("所有设置都存在本机", "Everything stays on this Mac"), onClose = onDone, trailing = { LangToggle() })

        // ---- 后端 ----
        Section(st("settings_section_brain"), note = st("settings_brain_panel_note")) {
            SegmentedPicker(
                buildList {
                    add("codeflying" to st("settings_brain_codeflying"))
                    add("local" to st("settings_brain_local"))
                    if (v["show_hub"] == "on") add("hub" to st("settings_brain_cloud"))
                },
                brain,
            ) { v["brain"] = it }
            when (brain) {
                "hub" -> {
                    GlassField(st("settings_hub_url"), v["hub_url"].orEmpty(), { v["hub_url"] = it }, hint = st("settings_hub_url_hint"))
                    GlassField(st("settings_device_name"), v["device_name"].orEmpty(), { v["device_name"] = it }, hint = st("settings_device_name_hint"))
                    Note(st("settings_brain_cloud_note"))
                }
                // The server comes from the build (CodeFlyingBuild), as on the phone; only the key is typed here.
                "codeflying" -> {
                    val keyed = Assistant.codeFlyingKey().isNotEmpty()
                    // Same words and link whether or not a key is set; the key box below is the state.
                    Note(st("settings_brain_codeflying_note"))
                    Note(st("settings_codeflying_get_key"))
                    Text(
                        st("settings_codeflying_open_site"), color = Palette.accent, fontSize = 12.sp,
                        modifier = Modifier.padding(top = 6.dp).clickable {
                            runCatching { java.awt.Desktop.getDesktop().browse(java.net.URI(st("codeflying_url"))) }
                        },
                    )
                    // Always drawn, connected or not: it is where a key from the link above goes.
                    GlassField(
                        st("settings_codeflying_key"), v["codeflying_key"].orEmpty(), { v["codeflying_key"] = it },
                        secret = true, hint = "kft_…", copyValue = { Assistant.codeFlyingKey() },
                    )
                }
                else -> {
                    GlassField(st("settings_llm_api_key"), v["llm_api_key"].orEmpty(), { v["llm_api_key"] = it }, secret = true, hint = "sk-…")
                    NoKeyHint { v["brain"] = "codeflying" }
                    GlassField(st("settings_llm_model"), v["llm_model"].orEmpty(), { v["llm_model"] = it }, hint = llmModelHint)
                    GlassField(st("settings_llm_base_url"), v["llm_base_url"].orEmpty(), { v["llm_base_url"] = it }, hint = llmUrlHint)
                    Note(st("settings_brain_local_note"))
                }
            }

            // Shared by local and CodeFlying: where the backend lives does not
            // decide how much reasoning this task needs. A remote hub owns its own.
            if (brain != BrainConfig.BRAIN_HUB) {
                RowLabel(st("settings_llm_thinking"))
                val thinking = BrainConfig.normalizeThinking(v["llm_thinking"])
                SegmentedPicker(
                    listOf(
                        BrainConfig.THINKING_AUTO to st("common_auto"),
                        BrainConfig.THINKING_ENABLED to st("common_on"),
                        BrainConfig.THINKING_DISABLED to st("common_off"),
                    ),
                    thinking,
                ) { v["llm_thinking"] = it }
                if (thinking == BrainConfig.THINKING_ENABLED) {
                    RowLabel(st("settings_llm_effort"))
                    SegmentedPicker(
                        listOf(
                            BrainConfig.EFFORT_AUTO to st("common_auto"),
                            "high" to st("common_high"),
                            "medium" to st("common_medium"),
                            "low" to st("common_low"),
                        ),
                        BrainConfig.normalizeEffort(v["llm_reasoning_effort"]),
                    ) { v["llm_reasoning_effort"] = it }
                }
            }

            // ---- who hears and speaks (not drawn under CodeFlying, which brings its own voice) ----
            if (brain != "codeflying") {
                RowLabel(st("settings_voice_provider"))
                SegmentedPicker(
                    listOf("huoshan" to st("settings_voice_provider_huoshan"), "google" to st("settings_voice_provider_google")),
                    provider,
                ) { v["voice_provider"] = it }
                if (provider == "google") {
                    GlassField(st("settings_google_api_key"), v["google_api_key"].orEmpty(), { v["google_api_key"] = it }, secret = true, hint = st("settings_google_api_key_hint"))
                    NoKeyHint { v["brain"] = "codeflying" }
                    GlassField(st("settings_google_project"), v["google_project"].orEmpty(), { v["google_project"] = it }, hint = st("settings_google_project_hint"))
                    GlassField(st("settings_google_location"), v["google_location"].orEmpty(), { v["google_location"] = it }, hint = "asia-northeast1")
                    GlassField(st("settings_google_asr_model"), v["google_asr_model"].orEmpty(), { v["google_asr_model"] = it }, hint = "gemini-live-2.5-flash-preview-native-audio")
                    GlassField(st("settings_google_tts_model"), v["google_tts_model"].orEmpty(), { v["google_tts_model"] = it }, hint = "gemini-2.5-flash-preview-tts")
                    GlassField(st("settings_google_base_url"), v["google_base_url"].orEmpty(), { v["google_base_url"] = it }, hint = "https://aiplatform.googleapis.com")
                    GlassField(st("settings_google_language"), v["google_language"].orEmpty(), { v["google_language"] = it }, hint = st("settings_google_language_hint"))
                    Note(st("settings_voice_google_note"))
                } else {
                    GlassField(st("settings_voice_api_key"), v["api_key"].orEmpty(), { v["api_key"] = it }, secret = true, hint = st("settings_voice_api_key_hint"))
                    NoKeyHint { v["brain"] = "codeflying" }
                    GlassField(st("settings_voice_asr_endpoint"), v["asr_endpoint"].orEmpty(), { v["asr_endpoint"] = it }, hint = "wss://openspeech.bytedance.com/api/v3/sauc/bigmodel_async")
                    GlassField(st("settings_voice_asr_resource_id"), v["asr_resource_id"].orEmpty(), { v["asr_resource_id"] = it }, hint = "volc.bigasr.sauc.duration")
                    GlassField(st("settings_voice_tts_endpoint"), v["tts_endpoint"].orEmpty(), { v["tts_endpoint"] = it }, hint = "wss://openspeech.bytedance.com/api/v3/tts/bidirection")
                    GlassField(st("settings_voice_tts_resource_id"), v["tts_resource_id"].orEmpty(), { v["tts_resource_id"] = it }, hint = "seed-tts-2.0")
                    GlassField(st("settings_voice_tts_sample_rate"), v["tts_sample_rate"].orEmpty(), { v["tts_sample_rate"] = it }, hint = "24000")
                }
            }

        }
        // ---- 外观: eager, the redraw is the confirmation ----
        Section(st("settings_section_theme"), note = st("settings_theme_note")) {
            SegmentedPicker(
                listOf("day" to st("settings_theme_day"), "night" to st("settings_theme_night")),
                if (Palette.night) "night" else "day",
            ) { Palette.setNight(it == "night") }

        }
        // ---- 形象: what Andee is on the desktop. One section since 2026-11-05: the desk pet *is* Andee's body
        // when it is picked (the ball is not shown), so choosing between them and choosing the look are one
        // decision. 小球 keeps the ball and its door to 形象与表情. ----
        val bodyIsPet = v["pet"].orEmpty().ifEmpty { if (Pet.config.enabled) "on" else "off" } == "on"
        Section(
            t("形象", "Look"),
            note = t(
                "Andee 在桌面上的样子。桌宠：站在桌面上，点一下说话、双击打字、三下停下、长按打开窗口，拖得动、甩出去会掉下来，听、说、干活时换不同的姿势。小球：原来那个球。",
                "How Andee appears on your desktop. Desk pet: stands on the desktop — click to talk, double-click to type, " +
                    "triple-click to stop, long-press for the window; drag or throw her; she changes pose as she listens, " +
                    "speaks and works. Ball: the original ball.",
            ),
        ) {
            SegmentedPicker(
                listOf("off" to t("小球", "Ball"), "on" to t("桌宠", "Desk pet")),
                if (bodyIsPet) "on" else "off",
            ) { v["pet"] = it }
            if (!bodyIsPet) {
                // The ball's looks, picked right here like the pet's (a tap saves it, as swiping the ball does),
                // with the ball itself drawn beside them; every expression is one door further.
                RowLabel(t("样子", "Character"))
                var ballLook by remember { mutableStateOf(Settings.get("ball").ifEmpty { net.kuafuai.andee.ui.ball.BallLooks.active.name }) }
                Row(
                    Modifier.fillMaxWidth().padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    BallPreview(net.kuafuai.andee.ui.ball.Mood.CALM, 96.dp)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                        net.kuafuai.andee.ui.ball.BallLooks.ALL.chunked(3).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                for (look in row) {
                                    val on = look.name == ballLook
                                    Text(
                                        Strings.get("ball_look_${look.name}"),
                                        color = if (on) Palette.accent else Palette.label, fontSize = 13.sp, maxLines = 1,
                                        modifier = Modifier
                                            .background(if (on) Palette.accentSoft else Palette.panel, RoundedCornerShape(10.dp))
                                            .border(if (on) 2.dp else 1.dp, if (on) Palette.accent else Palette.hairline, RoundedCornerShape(10.dp))
                                            .clickable { MacBall.pickLook(look.name); ballLook = look.name; v["ball"] = look.name }
                                            .padding(horizontal = 12.dp, vertical = 7.dp),
                                    )
                                }
                            }
                        }
                    }
                }
                Row(Modifier.padding(top = 8.dp)) { Pill(t("看全部表情", "All expressions")) { onOpenExpressions() } }
            }
            if (bodyIsPet) {
            RowLabel(t("样子", "Character"))
            // A shelf, not a dropdown: each look is drawn as itself. "奶油金" and "钴蓝·短发" are names
            // for pictures, and a name is not a picture — and there is no girl/boy switch here,
            // because the pet is one Andee drawn several ways, not a cast.
            var petsChanged by remember { mutableStateOf(0) }
            val looks = remember(petsChanged) { PetLibrary.all() }
            val picked = net.kuafuai.andee.pet.PetCharacters.canonical(v["pet_character"].orEmpty().ifEmpty { PetLibrary.PRESETS.first().id })
            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                for (look in looks) {
                    val selected = look.id == picked
                    Column(
                        Modifier.width(66.dp).clickable { v["pet_character"] = look.id },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            Modifier.size(66.dp)
                                .background(if (selected) Palette.accentSoft else Palette.panel, RoundedCornerShape(14.dp))
                                .border(
                                    if (selected) 2.dp else 1.dp,
                                    if (selected) Palette.accent else Palette.hairline,
                                    RoundedCornerShape(14.dp),
                                ),
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            PetFace(height = 58.dp, look = look, pose = PetPose.IDLE)
                        }
                        Text(
                            t(look.zh, look.en),
                            color = if (selected) Palette.accent else Palette.secondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
                Column(
                    Modifier.width(66.dp).clickable {
                        pickCustomPet { look ->
                            if (look != null) {
                                v["pet_character"] = look.id
                                petsChanged++
                            }
                        }
                    },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier.size(66.dp)
                            .background(Palette.panel, RoundedCornerShape(14.dp))
                            .border(1.dp, Palette.hairline, RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("+", color = Palette.secondary, fontSize = 22.sp)
                    }
                    Text(
                        t("加图片", "Add"),
                        color = Palette.secondary,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
            val pickedLook = looks.firstOrNull { it.id == picked }
            if (pickedLook != null && pickedLook.custom) {
                Row(Modifier.padding(top = 8.dp)) {
                    Pill(t("移除这张", "Remove")) {
                        PetLibrary.removeCustom(pickedLook)
                        v["pet_character"] = PetLibrary.PRESETS.first().id
                        petsChanged++
                    }
                }
            }
            RowLabel(t("大小", "Size"))
            // A percentage of the character's own height, not a pixel size: 大 has to mean
            // "bigger than what I am looking at" for a preset and for a photo alike.
            SegmentedPicker(
                listOf("80" to t("小", "Small"), "100" to t("中", "Medium"), "125" to t("大", "Large")),
                v["pet_size"].orEmpty().ifEmpty { PetConfig.DEFAULT_SCALE.toString() },
            ) { v["pet_size"] = it }
            // The pick, drawn by the same function the desktop window uses. Without it the picker
            // is a word: two looks and a picture have to be seen to be chosen.
            Row(
                Modifier.fillMaxWidth().padding(top = 12.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                PetFace(height = 110.dp, look = PetLibrary.of(picked), pose = PetPose.IDLE)
                Note(
                    // Each look is a character: its voice and manner come with it, and the user is owed knowing that.
                    net.kuafuai.andee.pet.PetC
