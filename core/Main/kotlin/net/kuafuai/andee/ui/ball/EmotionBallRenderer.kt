package net.kuafuai.andee.ui.ball

import net.kuafuai.andee.ui.ball.gl.GLES20
import net.kuafuai.andee.ui.ball.gl.Matrix
import net.kuafuai.andee.ui.ball.gl.Capsule
import net.kuafuai.andee.ui.ball.gl.Ear
import net.kuafuai.andee.ui.ball.gl.Eye
import net.kuafuai.andee.ui.ball.gl.Horn
import net.kuafuai.andee.ui.ball.gl.IcoSphere
import net.kuafuai.andee.ui.ball.gl.Mesh
import net.kuafuai.andee.ui.ball.gl.PointsBuffer
import net.kuafuai.andee.ui.ball.gl.Puff
import net.kuafuai.andee.ui.ball.gl.Shader
import net.kuafuai.andee.ui.ball.gl.Torus
import net.kuafuai.andee.ui.ball.gl.UvSphere
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * The drawn scene is four passes: body, face, blush, rim. Animation state lives
 * in [EmotionState]; this class composes matrices, issues draw calls, and
 * decides which [Mood] is actually showing (see [resolveMood]).
 *
 * Draw order and depth are the whole trick here:
 *   1. Body — opaque sphere, writes depth. The ball's fill, and what stops
 *      the rim's far half and anything behind the ball from showing through.
 *   2. Face — opaque, writes depth, sits at z = [FACE_Z] so it is in front of
 *      the body's surface everywhere the features actually are.
 *   3. Blush, 4. Rim — additive, depth-tested, no depth write.
 *
 * The body is drawn at [BODY] and the rim at [RIM], and the body must stay the
 * *smaller* of the two: the rim is depth-tested but doesn't write depth, so a
 * body at a larger scale culls it in full and the ball loses its outline while
 * the eyes keep floating. That is how the ring-occlusion silhouette that used
 * to sit here killed the rim.
 *
 * The body used to be a *flat* near-black fill, and that was the second half of
 * why the ball read as an appliance rather than a character: a flat disc with a
 * glow around it and two white eyes is a face on a hole. It is now shaded —
 * top-lit gradient, one specular dot, a lift at the silhouette edge — which is
 * what makes it read as a solid, glossy *thing* instead of an absence. The
 * specular is aimed at the forehead rather than the front: a highlight landing
 * on the eyes eats half their contrast at exactly the size this is drawn.
 *
 * The core and ring passes below are built but not drawn; each is one line in
 * [onDrawFrame] away from coming back.
 */
class EmotionBallRenderer {

    // Public knobs (safe to write from UI thread)
    @Volatile
    var mood: Mood = Mood.CALM

    @Volatile
    var listening: Boolean = false

    /**
     * The face the model asked for, for the reply it is saying right now.
     *
     * A *separate* channel from [mood] rather than a value written into it, and
     * the separation is the whole trick. [mood] carries the voice pipeline's
     * state, and SPEAKING is what used to drive the mouth; swapping HAPPY in
     * there would have given the user a grinning ball with a shut mouth
     * halfway through its own sentence. So this layers on top: it supplies the
     * *face* while [EmotionState.tick]'s `talking` flag keeps supplying the
     * *mouth*.
     *
     * Only read while [mood] is SPEAKING. Null means the model said nothing
     * about how it felt, which is the overwhelmingly common case and must land
     * on exactly the behaviour that existed before this channel did.
     */
    @Volatile
    var emotion: Mood? = null

    /**
     * A task is running — set for its whole duration, not per tool call.
     *
     * [toolLeft] cannot express this: it decays [TOOL_SECONDS] after the last
     * call, and the stretches where the brain is thinking rather than tapping
     * make no calls at all. Those are exactly the stretches that used to drop
     * the ball back to a resting face while it was still working.
     */
    @Volatile
    var working: Boolean = false

    /**
     * The ball is holding up a signboard (CardUi.ask / alert) and is waiting
     * for the user's choice.
     *
     * While true — and nothing is being said aloud — the face is HOLDING:
     * steady eyes, lowered brows, closed mouth, slow breath. Waiting for a
     * decision is deliberately not the surprised LISTENING face.
     * Outranks the work faces (the ball has *paused* the task to ask), but not
     * the voice pipeline or the outcome flash — those are still mid-sentence.
     */
    @Volatile
    var holding: Boolean = false

    /**
     * The window is sitting at the ledge geometry — the perch slide (if any)
     * has finished.
     *
     * Separated from [working] because they start at different moments: a
     * task begins while the window is still travelling to the ledge, and the
     * cling (half-sunk body, paws, scissor) drawn against a window that is
     * *not yet at the edge* reads as the ball being chopped in half
     * mid-screen, then teleporting down — exactly the glitch the "帮我看看"
     * flow showed. The window owns this flag: it goes true when the perch
     * geometry is applied, false when the ball leaves the ledge or the
     * window is resized away from it.
     */
    @Volatile
    var atLedge: Boolean = false

    /**
     * Docked into the right screen edge (the phone's folded ball, issue #33):
     * the same cling as [atLedge] — paws on the edge, the slip and the haul —
     * with the whole picture turned a quarter so the ledge is the right edge,
     * the body leaning out [SIDE_RAISE] past it and the head turned back to a
     * [SIDE_TILT] lean, like peeking round a door frame. Both eyes stay on the
     * screen side; the window owns the timing, as with [atLedge].
     */
    @Volatile
    var sideLedge: Boolean = false

    /** GL thread: the view is turned for [sideLedge], kept until the cling has let go. */
    private var sideRoll = false

    /**
     * Written on the GL thread, read by the UI thread: the ball has dozed off.
     *
     * Exposed so [FloatingWindowUi] can keep the idle stroll from sleepwalking.
     * The doze is decided here, from [idleFor], and there is no way for the UI
     * side to derive it — it knows what it last asked for, not how long ago.
     */
    @Volatile
    var dozing: Boolean = false

    /** When true, cycles through all moods every ~5.5 s. Handy for testing. */
    @Volatile
    var demoCycle: Boolean = false

    // Requests posted from the UI thread and consumed once, at the top of the
    // next frame. A plain @Volatile rather than a queue: both are "the latest
    // one wins" signals, and the GL thread is the only reader.
    @Volatile
    private var toolRequest = false

    @Volatile
    private var outcomeRequest: Mood? = null

    @Volatile
    private var actionRequest: Action? = null

    /** A `screen.*` command just ran — see [pulseTool]. */
    private var toolLeft = 0f

    /** Transient SUCCESS / FAILED / WAVE face, outranking everything while it lasts. */
    private var overlayMood: Mood? = null
    private var overlayLeft = 0f

    /** Seconds spent with nothing to do at all, which is what puts it to sleep. */
    private var idleFor = 0f
    private var lastEffective = Mood.CALM

    // ---- Idle life, for a look with gestures; see the block in [resolveMood] ----
    private var idleFace = Mood.CALM
    private var lastIdleFace: Mood? = null

    /** How much longer the current idle face is held. */
    private var idleFaceLeft = 0f

    /** How long until the next one; counts down only while idle. */
    private var idleFaceIn = IDLE_FACE_FIRST_SECONDS

    /** How long this nap has lasted, and how long it will. */
    private var napFor = 0f
    private var napLen = NAP_MIN_SECONDS

    // ---- Idle fidgets ----
    /** Countdown to the next fidget; only ticks while calm, awake, unheld. */
    private var fidgetIn = FIDGET_AFTER_SECONDS
    /** Last fidget played, so the picker never repeats twice in a row. */
    private var lastFidget: Action? = null
    private val fidgetRandom = java.util.Random()

    /**
     * The agent ran a tool against the device. Shows as SEARCHING plus a nod,
     * and decays on its own after [TOOL_SECONDS] — so a burst of tool calls
     * reads as continuous work, and the last one lets go without anyone having
     * to remember to clear it.
     *
     * Deliberately not a boolean "working" flag mirroring the task lifecycle:
     * a task that is only thinking already has a face (THINKING), and a flag
     * held for the whole task would hide it.
     */
    fun pulseTool() {
        toolRequest = true
    }

    /** A task finished. Two seconds of face, and a pop or a flinch. */
    fun signalOutcome(ok: Boolean) {
        outcomeRequest = if (ok) Mood.SUCCESS else Mood.FAILED
    }

    /**
     * The ball is holding up a bubble it raised by itself: a wave and a hop, then back to whatever it was.
     * Rides the outcome flash because it is the same kind of thing — a moment of face that outranks the
     * rest and lets go on its own. A look without gestures shows WAVE as its plain face row.
     */
    fun greet() {
        outcomeRequest = Mood.WAVE
    }

    /** Play a one-shot gesture on the next frame. Safe from any thread. */
    fun request(action: Action) {
        actionRequest = action
    }

    // ---- Shaders ----
    private lateinit var shellShader: Shader
    private lateinit var hornShader: Shader
    private lateinit var rimShader: Shader
    private lateinit var coreShader: Shader
    private lateinit var flowShader: Shader
    private lateinit var pointsShader: Shader
    private lateinit var solidShader: Shader
    private lateinit var bubbleShader: Shader

    // ---- Meshes ----
    private lateinit var shell: Mesh
    private lateinit var rimSphere: Mesh
    private lateinit var core: Mesh
    private lateinit var ringMeshes: Array<Mesh>
    private lateinit var eyeArcMesh: Mesh

    /**
     * The look being drawn. Latched once per frame by [onDrawFrame]; see
     * [BallLooks] for why it must not be read live mid-frame.
     *
     * Shadowing the old top-level `LOOK` constant as a getter is what kept this
     * change to a handful of lines: the ~50 `LOOK.x` sites below did not have
     * to move, and none of them can accidentally cache a stale look.
     */
    private val LOOK: BallLook get() = BallLooks.active

    /**
     * The meshes whose *dimensions* come from the look, one set per look.
     *
     * Built for every look at surface creation rather than rebuilt on each
     * swipe, because [Mesh] allocates GL buffers and has no way to free them —
     * rebuilding on switch would leak a VBO pair per swipe, forever. Three
     * looks' worth of eye capsules and mouth tori is a few kilobytes, so the
     * trade is not close.
     *
     * The accessory meshes are null when the look has none, which is what
     * `hornH == 0f` etc. mean, and is also the test the draw calls use.
     */
    private class LookMeshes(look: BallLook) {
        /**
         * The eye, or the eye with its top sliced off flat when the look wants
         * a glare — see [BallLook.eyeCut]. Same two numbers either way: the cut
         * is a *shape*, not a size, so nothing else about the eye moves.
         *
         * Built here with everything else rather than swapped at draw time for
         * the same reason the horns are: [Mesh] allocates GL buffers and has no
         * way to free them, so a mesh built on a parameter change leaks a VBO
         * pair every frame the slider moves.
         */
        val eye: Mesh =
            if (look.eyeCut > 0f)
                Eye.build(look.eyeRadius, look.eyeCyl, look.eyeCut, 10, 48)
            else Capsule.build(look.eyeRadius, look.eyeCyl, 10, 48)
        val mouth: Mesh = Torus.build(look.mouthR, look.mouthTube, 10, 48, PI.toFloat())

        /**
         * The eye with its top sliced flat, for a look with [BallLook.gestures] —
         * swapped in while a mood asks for a lowered lid.
         *
         * **Never a shallower cut than the look's own [BallLook.eyeCut].** The lid
         * is only allowed to *add* narrowing. [IMP] ships a resting eye already cut
         * at 0.48, deeper than this constant, so handing it a fixed 0.38 would swap
         * in an eye that opens *wider* than its neutral one — an angry imp letting
         * its guard down, silently, in two moods. Every other gesture look has
         * `eyeCut = 0` and gets the 0.38 it always did.
         *
         * 0.38 is the value for those: the roll that sells the lid is
         * [EmotionState.lidCut]'s, and a cut deeper than this swallows the glint,
         * which sits at 0.4 of the eye's radius above centre.
         */
        val eyeCut: Mesh? =
            if (look.gestures)
                Eye.build(look.eyeRadius, look.eyeCyl, max(GESTURE_LID_CUT, look.eyeCut), 10, 48)
            else null
        val horn: Mesh? =
            if (look.hornH > 0f)
                Horn.build(
                    look.hornR, look.hornH, look.hornBend / DEG,
                    // A rounded profile packs its curvature into the last rings,
                    // so it needs more of them than the straight thorn does.
                    segs = if (look.hornTaper != 1f) 20 else 7,
                    radialSegs = 28,
                    taper = look.hornTaper,
                )
            else null
        val barb: Mesh? =
            if (look.barbH > 0f) Horn.build(look.barbR, look.barbH, 0f, 4, 10) else null
        val tooth: Mesh? =
            if (look.toothH > 0f) Horn.build(look.toothR, look.toothH, 0f, 3, 8) else null
        // A unit sphere scaled into the muzzle's ellipsoid at draw time — higher
        // subdivision than [handMesh], because the snout is a prominent facial
        // feature rather than a paw blob.
        val snout: Mesh? =
            if (look.snoutRx > 0f) IcoSphere.build(3) else null
        val ear: Mesh? =
            if (look.earH > 0f)
                Ear.build(
                    look.earW, look.earH, look.earThick, look.earBend / DEG,
                    // Rings scale with the taper: a sharp one does all its
                    // curving in the last fifth of the length, so at the pig's
                    // 6 rings that fifth is one flat step and the ear ends in a
                    // chisel. 14 puts four rings inside the rounding.
                    segs = if (look.earTaper > 3f) 14 else 6,
                    radialSegs = 10,
                    taper = look.earTaper,
                )
            else null
    }

    private lateinit var lookMeshes: List<LookMeshes>

    /** The current look's meshes. Same latching rules as [LOOK]. */
    private val meshes: LookMeshes get() = lookMeshes[BallLooks.index]

    /**
     * Z the pupil and glint are drawn at, relative to the face plane.
     *
     * Not cosmetic: the eye is a *capsule*, so it has a z-radius of
     * [BallLook.eyeRadius] and its front surface sits that far in front of the
     * face plane. A pupil left on the plane is behind the eye it belongs to and
     * is depth-culled away entirely.
     *
     * An instance getter rather than a `companion object` constant, which is
     * what it used to be: a companion value derived from the look is computed
     * once at class load, so it would freeze at whichever look happened to be
     * active then and bury the pupils of every look with a larger eye.
     */
    private val eyeFrontZ: Float get() = LOOK.eyeRadius + 0.025f

    /** One blob, instanced eight times into two paws. See [drawHands]. */
    private lateinit var handMesh: Mesh

    /** One blob per pupil and per glint — see [drawDot]. */
    private lateinit var dotMesh: Mesh

    // ---- Gesture props: built once, not per look ----
    private lateinit var starMesh: Mesh
    private lateinit var shieldMesh: Mesh
    private lateinit var dropMesh: Mesh
    private lateinit var heartMesh: Mesh

    private val propColor = FloatArray(3)
    private val rimColor = FloatArray(3)

    /** 鼻涕泡用的球体。subdiv 4：水滴靠轮廓圈出形状，边不能是折线。 */
    private lateinit var bubbleSphere: Mesh

    // ---- Dust ----
    private lateinit var heads: PointsBuffer
    private lateinit var tails: PointsBuffer

    /** Two point sprites, the cheeks. See [drawBlush]. */
    private lateinit var blush: PointsBuffer

    // ---- Matrices (scratch, reused every frame) ----
    private val proj = FloatArray(16)
    private val view = FloatArray(16)
    private val root = FloatArray(16)
    private val face = FloatArray(16)
    private val model = FloatArray(16)
    private val local = FloatArray(16)
    private val mv = FloatArray(16)
    private val mvp = FloatArray(16)

    // ---- State ----
    private val state = EmotionState()

    /** Scratch for [drawBody]'s mood tint — per-frame, so never allocated. */
    private val bodyColor = FloatArray(3)

    /** Scratch for the `^ ^` eye colour while it fades to [BallLook.sleepEyeColor]. */
    private val arcColor = FloatArray(3)

    /** Scratch for the pupil colour, which is a dark relative of the mood. */
    private val pupilColor = FloatArray(3)

    /** Scratch for the mouth colour, which is the mood coloured down on some looks. */
    private val mouthColor = FloatArray(3)

    /** Scratch for the dark outline colour — see [drawRim]. */
    private val outlineColor = FloatArray(3)

    /** `x, y, nx, ny` from [mouthPointAt]. Scratch, rewritten per tooth. */
    private val mouthPt = FloatArray(4)

    /** Filled per frame from [bodyColor] — see [BallLook.browShade]. */
    private val browColor = FloatArray(3)

    /** Filled per frame from [bodyColor] — see [BallLook.earShade]. */
    private val earColor = FloatArray(3)
    private val hornColor = FloatArray(3)

    /** Scratch for the nostril dots — a dark relative of [bodyColor]. */
    private val nostrilColor = FloatArray(3)

    /** Filled per frame from [bodyColor] — see [BallLook.snoutShade]. */
    private val snoutColor = FloatArray(3)

    // Demo cycling
    private var demoIndex = 0
    private var demoNext = 0f
    // The voice-pipeline moods are promises, not poses: LISTENING says "your
    // mic is open", SPEAKING says "sound is coming out". A silent demo cycle
    // that wears them lies to the user twice over. Cycled only when someone
    // explicitly drives the renderer with them.
    private val moods = arrayOf(
        Mood.CALM, Mood.HAPPY, Mood.CURIOUS, Mood.TENSE,
        Mood.ANXIOUS, Mood.CONCERNED, Mood.WINK, Mood.WAVE, Mood.PROTECT,
        Mood.CELEBRATE, Mood.REST, Mood.SEARCHING, Mood.SLEEPING,
    )

    // Point-size projection factor: viewport-height / (2 tan(fov/2))
    private var pointFactor = 400f

    // Viewport, needed by the ledge scissor.
    private var vw = 0
    private var vh = 0

    // Time
    private val start = System.nanoTime()
    private var last = start

    fun onSurfaceCreated() {
        GLES20.glClearColor(0f, 0f, 0f, 0f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_BLEND)

        shellShader = Shader(SHELL_VS, SHELL_FS)
        hornShader = Shader(HORN_VS, HORN_FS)
        rimShader = Shader(RIM_VS, RIM_FS)
        coreShader = Shader(CORE_VS, CORE_FS)
        flowShader = Shader(FLOW_VS, FLOW_FS)
        pointsShader = Shader(POINTS_VS, POINTS_FS)
        solidShader = Shader(SOLID_VS, SOLID_FS)
        bubbleShader = Shader(BUBBLE_VS, BUBBLE_FS)

        shell = IcoSphere.build(5)
        rimSphere = UvSphere.build(48, 32)
        core = IcoSphere.build(3)
        ringMeshes = Array(4) { i ->
            val r = RINGS[i]
            Torus.build(r.r, r.tube, 4, 160)
        }
        // The happy `^` eye. A partial torus spans [0, arc] starting at +X, so
        // its midpoint sits at arc/2 and it has to be rotated by (π/2 − arc/2)
        // to crown the eye instead of leaning off to one side — that rotation
        // is EYE_ARC_ROT_Z. I
