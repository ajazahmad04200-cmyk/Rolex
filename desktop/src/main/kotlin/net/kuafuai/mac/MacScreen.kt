package net.kuafuai.andee.desktop.mac

import net.kuafuai.andee.desktop.DesktopBrainHost
import net.kuafuai.andee.screen.AimParts
import net.kuafuai.andee.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Font
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Base64
import javax.imageio.ImageIO

/**
 * The `screen.*` tools on a Mac, speaking the phone's protocol exactly: an
 * element outline with e-numbers, 0-1000 coordinates of the main display, an
 * 8x12 aim grid on every screenshot, zoom with a crosshair, and the same
 * guards (values outside 0-1000 are refused, the fourth tap on one spot within
 * five minutes is refused).
 *
 * What a tap does here: an e-number press uses the element's own Press action
 * when it has one (nothing can land on the wrong thing), and otherwise clicks
 * its centre. A coordinate tap is a real mouse click.
 */
class MacScreen(
    /** Hide our own windows for a gesture or a capture, and show them again after. */
    private val hideOwnWindows: (Boolean) -> Unit,
    /**
     * Called before any screen tool runs: gets the chat window off the screen, as the phone folds its
     * card. Otherwise it covers the app being driven and, when it is frontmost, takes the keystrokes.
     */
    private val yieldScreen: () -> Unit = {},
) : DesktopBrainHost.ToolProvider {

    private data class El(val eid: String, val cx: Double, val cy: Double, val press: Boolean, val editable: Boolean, val label: String)

    @Volatile private var index: Map<String, El> = emptyMap()
    @Volatile private var zoomRegion: IntArray? = null
    @Volatile private var zoomAt = 0L
    private val spots = HashMap<String, MutableList<Long>>()

    // tap_target only where a pointing model can answer it; DesktopBrainHost lists exactly what is handled.
    override fun handles(method: String) = method in METHODS && (method != "screen.tap_target" || locatorModel() != null)

    private fun locatorModel(): String? = net.kuafuai.andee.brain.Locator.modelFor(
        net.kuafuai.andee.desktop.Assistant.config(), net.kuafuai.andee.desktop.Settings.get("locator_model"),
    )

    override fun dispatch(method: String, p: JSONObject, callId: String, silent: Boolean, untrusted: Boolean): Any? {
        if (!Bridge.available) throw IllegalStateException("The Mac screen bridge did not load; screen tools cannot run here.")
        if (!Bridge.axTrusted()) throw IllegalStateException(PermissionHelp.ACCESSIBILITY)
        yieldScreen()
        return when (method) {
            "screen.ui_tree" -> uiTree(p.optBoolean("with_shot", false))
            "screen.tap_id" -> tapId(req(p, "eid"), long = false)
            "screen.long_press_id" -> tapId(req(p, "eid"), long = true)
            "screen.tap_target" -> tapTarget(req(p, "target"), p.optBoolean("long", false))
            "screen.tap" -> tapAim(p, long = false)
            "screen.long_press" -> tapAim(p, long = true)
            "screen.swipe" -> swipe(p)
            "screen.drag" -> drag(p)
            "screen.type" -> type(p.optString("text"))
            "screen.submit_input" -> submit()
            "screen.wait" -> waitFor(p.optDouble("seconds", 2.0))
            "screen.screenshot" -> screenshot(grid = true)
            "screen.look_region" -> lookRegion(p)
            "screen.global" -> global(req(p, "action"))
            else -> throw IllegalArgumentException("unknown method $method")
        }
    }

    // ---- geometry ----------------------------------------------------------

    private val display: JSONObject get() = Bridge.display()
    private fun dw() = display.getDouble("w")
    private fun dh() = display.getDouble("h")
    private fun toPx(nx: Int, ny: Int) = (nx / 1000.0 * dw()) to (ny / 1000.0 * dh())
    private fun toNorm(x: Double, y: Double) = (x / dw() * 1000).toInt().coerceIn(0, 1000) to (y / dh() * 1000).toInt().coerceIn(0, 1000)

    private fun requireNorm(v: Int, name: String) {
        require(v in 0..1000) { "$name=$v is outside 0-1000. Coordinates are relative to the screen, 0 to 1000; read them off the grid." }
    }

    // ---- the outline ---------------------------------------------------------

    private fun uiTree(withShot: Boolean): JSONObject {
        val raw = Bridge.axTree(1500)
        val lines = mutableListOf<String>()
        val idx = LinkedHashMap<String, El>()
        var total = 0
        var n = 0
        var covered = 0
        fun visit(o: JSONObject, depth: Int) {
            total++
            val f = o.optJSONArray("frame")
            val role = o.optString("role").removePrefix("AX")
            val label = listOf("title", "desc", "value", "placeholder", "help").map { o.optString(it) }.firstOrNull { it.isNotBlank() }
                ?: o.optString("id").takeIf { it.isNotBlank() }?.let { "#$it" } ?: ""
            val visible = f != null && f.getDouble(2) > 1 && f.getDouble(3) > 1 &&
                f.getDouble(0) < dw() && f.getDouble(1) < dh() && f.getDouble(0) + f.getDouble(2) > 0 && f.getDouble(1) + f.getDouble(3) > 0
            val press = o.optBoolean("press")
            val editable = o.optBoolean("editable") || role in setOf("TextField", "TextArea", "SearchField", "ComboBox")
            // Something else is what a click at its centre would reach (see `reachable` in AndeeMac.swift): a closed
            // menu's items, a row scrolled out of its panel. Listing it invites a tap that lands on whatever is there.
            val hidden = o.optBoolean("covered")
            if (hidden && visible) covered++
            val useful = visible && !hidden && !o.optBoolean("disabled") &&
                (press || editable || label.isNotBlank() || role in setOf("Button", "Link", "CheckBox", "RadioButton", "PopUpButton", "MenuButton", "Tab", "Cell", "Row"))
            val kids = o.optJSONArray("children")
            val decorative = role in setOf("Group", "ScrollArea", "SplitGroup", "Unknown", "LayoutArea", "") && label.isBlank() && !press
            var d = depth
            if (useful && !(decorative && kids != null)) {
                val eid = "e${n++}"
                val cx = f!!.getDouble(0) + f.getDouble(2) / 2
                val cy = f.getDouble(1) + f.getDouble(3) / 2
                val (nx, ny) = toNorm(cx, cy)
                idx[eid] = El(eid, cx, cy, press, editable, label)
                if (lines.size < MAX_LINES) {
                    lines += "  ".repeat(depth) + "$eid${if (press) "*" else ""}${if (editable) "✎" else ""}|$role|${label.take(80).replace('\n', ' ')}|[$nx,$ny]"
                }
                d = depth + 1
            }
            if (kids != null) for (i in 0 until kids.length()) visit(kids.getJSONObject(i), d)
        }
        raw.optJSONObject("tree")?.let { visit(it, 0) }
        index = idx
        val out = JSONObject().put("app", raw.optString("app")).put("bundle", raw.optString("bundle"))
            .put("window", raw.optString("window_title")).put("nodes_total", total).put("elements_listed", idx.size)
            .put("elements", lines.joinToString("\n"))
        if (idx.size > MAX_LINES) out.put("elements_dropped", idx.size - MAX_LINES)
        if (covered > 0) out.put("covered_not_listed", covered)
        val win = raw.optJSONObject("tree")?.optJSONArray("frame")
        val offMain = win != null && win.getDouble(2) > 1 && run {
            val l = maxOf(0.0, win.getDouble(0)); val t = maxOf(0.0, win.getDouble(1))
            val r = minOf(dw(), win.getDouble(0) + win.getDouble(2)); val b = minOf(dh(), win.getDouble(1) + win.getDouble(3))
            val inside = maxOf(0.0, r - l) * maxOf(0.0, b - t)
            inside < 0.5 * win.getDouble(2) * win.getDouble(3)
        }
        // A window of real size with nothing in it but its own title-bar buttons: the app draws its own UI and
        // tells accessibility nothing (Mac WeChat lists 4 elements — the window and three traffic lights).
        val blind = !offMain && idx.size <= 6 && total <= 16 && win != null && win.getDouble(2) * win.getDouble(3) > 200_000
        if (offMain) {
            out.put("other_display", true).put(
                "hint",
                "${raw.optString("app")}'s window is mostly on another display. Andee can only see and click the main display, " +
                    "so this list and any screenshot do not show it. Ask the user to move the window to the main screen; do not aim at it.",
            )
        } else if (idx.isEmpty() || blind) {
            out.put("empty", true).put("tree_withheld", blind).put(
                "hint",
                "This app gives the accessibility layer almost nothing (common for apps that draw their own UI, like " +
                    "WeChat for Mac). Work from the screenshot attached here: aim with the grid and tap_by_coordinates, " +
                    "checking each result. A keyboard shortcut or the app's menu bar is often more reliable than a click.",
            )
            if (Bridge.screenCaptureAllowed()) out.put("shot_auto", true).put("png_base64", shot(grid = true)) else out.put("screenshot_blocked", SCREEN_RECORDING_NOTE)
        } else if (withShot) {
            if (Bridge.screenCaptureAllowed()) out.put("png_base64", shot(grid = true)) else out.put("screenshot_blocked", SCREEN_RECORDING_NOTE)
        }
        out.put("aim_note", "Coordinates are [x,y] in 0-1000 of the main display. * = has a Press action; ✎ = editable.")
        return out
    }

    // ---- taps ---------------------------------------------------------------

    private fun tapId(eid: String, long: Boolean): JSONObject {
        val e = index[eid] ?: throw IllegalArgumentException(
            "unknown element $eid — the screen has changed or the number is from an older list. Re-dump with get_screen_element; do not guess.",
        )
        val (nx, ny) = toNorm(e.cx, e.cy)
        stillThere(e)
        // A Press action is not a pointer event and the hit test already skips our windows: nothing to step aside for.
        val before = probe()
        val pressed = !long && e.press && Bridge.axPressAt(e.cx, e.cy)
        if (!pressed) click(e.cx, e.cy, long)
        return afterTap(JSONObject().put("completed", true).put("eid", eid).put("label", e.label)
            .put("via", if (pressed) "press_action" else if (long) "right_click" else "click").put("x", nx).put("y", ny), nx, ny, before)
    }

    private fun tapAim(p: JSONObject, long: Boolean): JSONObject {
        val (nx, ny, label) = resolveAim(p)
        guardSpot(nx, ny)
        val (x, y) = toPx(nx, ny)
        val before = probe()
        click(x, y, long)
        return afterTap(JSONObject().put("completed", true).put("x", nx).put("y", ny).put("aimed_at", label)
            .put("via", if (long) "right_click" else "click"), nx, ny, before)
    }

    /**
     * The brain describes, a model trained to point locates, the device clicks — see `Locator`. The picture it
     * locates on is the plain screenshot (no grid: rulers are for an eye that counts cells), at the size the
     * brain's own screenshots have, so "0-1000 of the image" is 0-1000 of the main display.
     */
    private fun tapTarget(target: String, long: Boolean): JSONObject {
        val model = locatorModel() ?: throw IllegalStateException("No locating model is available on this backend. Use tap_screen_element or tap_by_coordinates (zoom first).")
        if (!Bridge.screenCaptureAllowed()) throw IllegalStateException(SCREEN_RECORDING_NOTE)
        val img = scale(capture(SHOT_MAX_SIDE), SHOT_MAX_SIDE)
        val loc = net.kuafuai.andee.brain.Locator(net.kuafuai.andee.desktop.Assistant.config(), model) { warn, msg ->
            if (warn) Log.w("Locator", msg) else Log.i("Locator", msg)
        }.locate(png(img), target)
        return when (loc) {
            is net.kuafuai.andee.brain.Locator.Result.Found -> {
                guardSpot(loc.x, loc.y)
                val (x, y) = toPx(loc.x, loc.y)
                val before = probe()
                click(x, y, long)
                afterTap(
                    JSONObject().put("completed", true).put("located", "${loc.x},${loc.y}").put("target", target).put("saw", loc.seen)
                        .put("via", if (long) "right_click" else "click"),
                    loc.x, loc.y, before,
                )
            }
            net.kuafuai.andee.brain.Locator.Result.Absent -> JSONObject().put("found", false).put("target", target).put(
                "note",
                "The locating model looked at the current screen and does not see this. Nothing was clicked. Look at the screen " +
                    "and describe it differently, or scroll — do not send the same words again.",
            )
            is net.kuafuai.andee.brain.Locator.Result.Failed -> JSONObject().put("found", false).put("target", target)
                .put("error", loc.why).put("note", "Nothing was clicked. Fall back to tap_by_coordinates with a zoom.")
        }
    }

    /**
     * The listed element is no longer what a click at its centre reaches — the list is older than the screen.
     * The phone re-finds the node live before every e-number tap; this is the Mac's version of that check: the
     * hit element or one of its containers must still carry the label the list showed.
     */
    private fun stillThere(e: El) {
        if (e.label.isBlank()) return
        val at = runCatching { Bridge.axAt(e.cx, e.cy) }.getOrNull() ?: return
        if (!at.optBoolean("found")) return
        val chain = at.optJSONArray("chain") ?: return
        val labels = (0 until chain.length()).map { chain.getJSONObject(it).optString("label") }
        val want = e.label.take(40)
        if (labels.none { it.isNotBlank() && (it.contains(want) || want.contains(it.take(40))) }) {
            throw IllegalStateException(
                "${e.eid} (\"${e.label.take(30)}\") is not what is at that spot any more — the screen changed since the list " +
                    "(now there: \"${labels.firstOrNull { it.isNotBlank() }?.take(30) ?: "unlabelled"}\"). Re-dump with get_screen_element and pick again.",
            )
        }
    }

    /** A tiny capture to tell, after a tap, whether anything on the screen moved. Null without the grant. */
    private fun probe(): BufferedImage? =
        if (Bridge.screenCaptureAllowed()) runCatching { capture(PROBE_SIDE) }.getOrNull() else null

    /** Share of probe pixels that differ noticeably — a tap that opened, closed or highlighted something. */
    private fun changed(a: BufferedImage, b: BufferedImage): Double {
        if (a.width != b.width || a.height != b.height) return 1.0
        var diff = 0
        var n = 0
        for (y in 0 until a.height step 2) for (x in 0 until a.width step 2) {
            val p = a.getRGB(x, y); val q = b.getRGB(x, y)
            val d = Math.abs((p shr 16 and 255) - (q shr 16 and 255)) + Math.abs((p shr 8 and 255) - (q shr 8 and 255)) + Math.abs((p and 255) - (q and 255))
            if (d > 48) diff++
            n++
        }
        return diff.toDouble() / n
    }

    /**
     * Taps are followed by a fresh picture, as on the phone, so the next step reads the result — and, as on the
     * phone, a fact about it: whether the screen changed at all, and a ring where the click landed. Without
     * those the model judged every click by eye, and in the traces it repeatedly took a menu for open that was
     * not. The wait is a poll (the page may take a moment to answer), not a fixed sleep.
     */
    private fun afterTap(o: JSONObject, nx: Int = -1, ny: Int = -1, before: BufferedImage? = null): JSONObject {
        var moved: Double? = null
        if (before != null) {
            val until = System.currentTimeMillis() + SETTLE_MAX_MS
            Thread.sleep(150)
            while (true) {
                val now = runCatching { capture(PROBE_SIDE) }.getOrNull() ?: break
                moved = changed(before, now)
                if (moved > CHANGED_SHARE || System.currentTimeMillis() >= until) break
                Thread.sleep(150)
            }
            // Something is moving: give it a beat to settle before the picture the model will read.
            if ((moved ?: 0.0) > CHANGED_SHARE) Thread.sleep(250)
        } else {
            Thread.sleep(400)
        }
        if (moved != null) {
            o.put("screen_changed", moved > CHANGED_SHARE)
            if (moved <= CHANGED_SHARE) o.put(
                "change_note",
                "Nothing on the screen changed after this click. It most likely missed (or hit something inert). Do not assume a menu " +
                    "or page opened — look at after_shot, and zoom in before aiming again.",
            )
        }
        if (Bridge.screenCaptureAllowed()) o.put("after_shot", JSONObject().put("png_base64", shot(grid = true, ringAt = if (nx >= 0) nx to ny else null)))
        o.put("front_app", Bridge.frontmost().optString("name"))
        return o
    }

    private fun resolveAim(p: JSONObject): Triple<Int, Int, String> {
        val on = p.optString("on").lowercase()
        val cell = p.optString("cell").trim()
        if (cell.isNotEmpty()) {
            val zoom = on == "zoom" || (on.isEmpty() && cell.first().isLowerCase())
            val (col, row) = parseCell(cell)
            val part = p.optString("part").trim().lowercase().replace('_', '-').replace(' ', '-')
            val (fx, fy) = if (part.isEmpty()) intArrayOf(1, AimParts.MID_ROW).let { it[0] to it[1] }
            else (AimParts.cellOf(part) ?: throw IllegalArgumentException("unknown part \"$part\" — one of ${AimParts.PARTS.joinToString()}")).let { it[0] to it[1] }
            val lx = ((col * AimParts.COLS + fx) * 2 + 1) * 1000 / (2 * GRID_COLS * AimParts.COLS)
            val ly = ((row * AimParts.ROWS + fy) * 2 + 1) * 1000 / (2 * GRID_ROWS * AimParts.ROWS)
            return if (zoom) zoomToScreen(lx, ly).let { Triple(it.first, it.second, "zoom cell $cell $part") }
            else Triple(lx, ly, "cell $cell $part")
        }
        val x = p.optInt("x", Int.MIN_VALUE)
        val y = p.optInt("y", Int.MIN_VALUE)
        require(x != Int.MIN_VALUE && y != Int.MIN_VALUE) { "give either cell (+ part) or x and y" }
        requireNorm(x, "x"); requireNorm(y, "y")
        return if (on == "zoom") zoomToScreen(x, y).let { Triple(it.first, it.second, "zoom $x,$y") } else Triple(x, y, "$x,$y")
    }

    private fun parseCell(cell: String): Pair<Int, Int> {
        val s = cell.uppercase()
        val col = s[0] - 'A'
        val row = s.substring(1).toIntOrNull()?.minus(1) ?: -1
        require(col in 0 until GRID_COLS && row in 0 until GRID_ROWS) {
            "bad grid cell '$cell' — a column letter A..H and a row number 1..12, exactly as labelled on the image"
        }
        return col to row
    }

    private fun zoomToScreen(lx: Int, ly: Int): Pair<Int, Int> {
        val r = zoomRegion ?: throw IllegalStateException("on=\"zoom\" needs a zoom first — call zoom_screen_region")
        if (System.currentTimeMillis() - zoomAt > 180_000) throw IllegalStateException("that zoom is over three minutes old; take a fresh one")
        return (r[0] + lx * (r[2] - r[0]) / 1000) to (r[1] + ly * (r[3] - r[1]) / 1000)
    }

    /**
     * The phone's stuck-loop guard: a fourth tap within [SPOT_RADIUS_PT] of a spot inside five minutes is refused.
     * The radius was 120 pt — about 240 Retina pixels — which refused aim corrections converging on a small target
     * (9 of 56 coordinate taps in the traces, 4 in one turn). The phone made the same cut for the same reason.
     */
    private fun guardSpot(nx: Int, ny: Int) {
        val (x, y) = toPx(nx, ny)
        val now = System.currentTimeMillis()
        synchronized(spots) {
            spots.values.forEach { it.removeAll { t -> now - t > 300_000 } }
            val key =
