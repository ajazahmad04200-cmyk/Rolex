package net.kuafuai.andee.ui.ball


/**
 * Everything that makes one ball a different *character* from another.
 *
 * Mostly that is how it is drawn — the material it is made of, the shape of its
 * face, the weight of its outline. Behaviour is not here: which mood is showing,
 * how it breathes, when it fidgets, when it clings to the ledge lives in
 * [EmotionState], [Mood] and [EmotionBallRenderer].res`.resolveMood`.
 *
 * The two exceptions are [voice] and [persona], at the bottom, and they are the
 * reason this KDoc no longer says "this file is only the surface". A look the
 * user can swipe to is a character they are choosing, and a character that looks
 * like an imp and then answers in the house voice with the house manner is a
 * costume. See those two fields for what each one can and cannot reach.
 *
 * It exists because the ball has several looks that are worth keeping, and
 * swapping between them used to mean editing constants in four files:
 *
 *  - [BAJIE] — a pink pig: muzzle and nostrils, floppy ears, small dark bead
 *    eyes. The first look that reads as an *animal* rather than a material, and
 *    the one that carries the grumbly-but-diligent manner and a man's voice.
 *  - [CREAM] — pale, glossy-but-soft, dark bead eyes with a wet catchlight, a
 *    pair of upright ears, and a hard dark outline instead of a glow. Reads as
 *    a mascot rather than an appliance, at the cost of being a different
 *    character from the one the window was designed for: a pale ball needs the
 *    outline to survive over a light app, which is why [rimDark] exists.
 *  - [IMP] — the same ball wearing horns, a tail, a row of teeth, slit pupils
 *    and a glare cut out of its own eyes. It is the first look that adds
 *    *geometry* rather than only numbers, and the fields that carry it
 *    ([hornH], [tailLen], [toothCount], [eyeCut], [eyeTilt], [tongueR],
 *    [pupilAspect]) are all zero-is-off so the other looks are untouched —
 *    [tongueR] included, which [IMP] itself leaves off. The glare is [eyeCut]
 *    and not [browW]: the flat top edge of the eye *is* the brow, which is one
 *    shape instead of two and cannot go invisible the way a mark can.
 *  - [RABBIT] — white, long swept ears, big eyes, two front teeth and a crooked
 *    mouth. The first look whose face is *asymmetric* ([mouthTilt]), which is
 *    where its whole 贱 read lives, and the first one to use a different
 *    accessory for a shape the renderer could nearly already draw ([buckW],
 *    against [toothCount] — see the field note for why two is not a row of two).
 *    It is also the one look whose numbers were set from a *reference picture*
 *    the user handed over rather than from the other looks, which is why its
 *    note argues with the earlier version of itself all the way down: every
 *    paragraph in it is a thing that was derived, shipped, looked at on the
 *    tablet, and found to read as some other animal.
 *
 * Which one is drawn is [BallLooks], not a constant in this file: the user picks
 * it by swiping the ball. The only thing that made that a runtime switch rather
 * than a build-time one is that the look-sized meshes are now built for *every*
 * look at surface creation — see `EmotionBallRenderer.LookMeshes`.
 *
 * The face numbers are the ones that decide whether the ball reads as a
 * character or as an appliance. [CREAM] and its predecessor converge on a chibi
 * face — large eyes, close together, low on the head, a big empty dome above.
 * [BAJIE] deliberately breaks that: small dark bead eyes set higher, and the
 * muzzle plus its two nostrils carrying the face. A pig is read by its nose,
 * not by big baby eyes, so the eyes shrink to make room for the snout.
 *
 * One hard constraint on all of them: every feature has to satisfy
 * `√(x² + y²) > √(bodyScale² − faceZ²)` or the body sphere pokes through the
 * face plane and swallows it. At these values that floor is about 0.126, and the
 * nearest point of an eye clears it by 0.03 — move the eyes inward or down much
 * further and the inner corner of each eye gets eaten.
 */
class BallLook(
    /** For log lines, and for whoever is reading the diff. */
    val name: String,

    // ---- Body material ----
    /** The fill with no mood mixed in. */
    val bodyBase: FloatArray,

    /** How much of [EmotionState.nowColor] the fill takes on. */
    val bodyTint: Float,
    val bodyAlbedo: Float,

    /** How far the vertical gradient darkens the underside. */
    val bodyGrad: Float,
    val bodyAmb: Float,
    val bodyDiff: Float,

    /**
     * Specular weight. Far below 1 on purpose: at 0.95 the highlight is a
     * blown-out white blob a third of the ball wide, sitting on top of the face.
     */
    val bodyGloss: Float,

    /**
     * Radius of the core sphere. Must stay below `RIM` in
     * [EmotionBallRenderer] — see the class KDoc there — and the gap between
     * the two is what the dark outline is drawn in when [rimDark].
     */
    val bodyScale: Float,

    // ---- Face geometry ----
    val faceZ: Float,
    val eyeX: Float,
    val eyeY: Float,
    val eyeRadius: Float,

    /** The eye's cylinder section; [eyeRadius] alone would make it a ball. */
    val eyeCyl: Float,

    val mouthR: Float,
    val mouthTube: Float,
    val mouthY: Float,

    /** Constant thickness added to the mouth, so a resting smile is not a hairline. */
    val mouthThick: Float,

    // ---- Face material ----
    val eyeColor: FloatArray,

    /**
     * Radius of the dark disc inside each eye, or 0 for a solid eye.
     *
     * Jelly wants one: white eyes are the character, and a pupil is what stops
     * them reading as a slot. Cream does not — on a pale ball a white eye has
     * nothing to contrast against, so its eye is the dark disc and [glintR]
     * carries the life instead.
     */
    val pupilR: Float,

    /** The white speck that makes an eye look wet. 0 for none. */
    val glintR: Float,

    /** Draw the mouth as a deep shade of the mood rather than the mood colour. */
    val mouthDeep: Boolean,

    // ---- Snot bubble ----
    //
    // Geometry lives here rather than in the mood table for the same reason the
    // eyes do: the renderer draws the bubble against the same face plane, and
    // where it sits relative to the eyes and mouth is a property of the face,
    // not of any one mood. *Whether* there is a bubble is the mood's business
    // ([Face.bubble]).
    val bubbleX: Float,
    val bubbleY: Float,

    /** Radius of the bubble at full inflation. It pulses between 0.3x and 1x. */
    val bubbleR: Float,

    /**
     * 水滴的颜色：轮廓那一圈，以及内部那层薄雾。
     *
     * 按 look 给，因为它决定的是"边比球体暗还是亮"。奶油球是浅色，水滴的边
     * 读作**折射**（暗）；果冻球本身就是近黑，暗边没有对手，只能反过来用亮边。
     */
    val bubbleColor: FloatArray,

    /** 边缘收紧程度。小 = 一圈宽晕，大 = 一条细线。 */
    val bubblePow: Float,

    /** 高光点的收紧程度。 */
    val bubbleShine: Float,

    /**
     * 内部那层很薄的雾，0 = 完全透明。
     *
     * 故意留一点点而不是 0：一个只有轮廓的水滴在缩略图尺寸下会读成一个圆环，
     * 而带一点厚度才读成"一颗"。0.10 大约等于球体亮度被压掉 1.7%。
     */
    val bubbleInner: Float,

    // ---- Cheeks ----
    val blushColor: FloatArray,
    val blushAlpha: Float,

    /**
     * Blend the cheeks normally instead of adding them.
     *
     * Additive over a near-black body is a warm patch; additive over a pale one
     * pushes the cheek to clipped white and the warmth disappears. Pale looks
     * want normal blending with a saturated pink.
     */
    val blushBlendNormal: Boolean,
    val blushSize: Float,
    val blushX: Float,
    val blushY: Float,

    // ---- Outline ----
    /**
     * Draw a tight dark edge instead of an additive glow.
     *
     * A pale ball has nothing to hold it apart from a pale app behind it, and
     * the glow is colour-additive so it does not survive a white background
     * either. The dark edge does, and it is what makes the ball read as a
     * sticker rather than as something illuminated.
     */
    val rimDark: Boolean,
    val rimGain: Float,

    /** Fresnel exponent: small is a soft halo, large is a crisp contour. */
    val rimPow: Float,

    // ---- Accessories ----
    //
    // Everything below is zero-is-off, which is what keeps [CREAM] literally
    // unchanged and keeps `tools/check_look_sync.py` — whose PARAMS list is
    // explicit — from having to know about any of it. They are also the
    // first fields here that add *geometry*: a look with horns needs a mesh
    // built for it, so [BallLooks.ALL] is what the renderer iterates at surface
    // creation rather than one look.


    /**
     * Horizontal squash on the pupil, 1 = round.
     *
     * A vertical slit is the cheapest predator signal there is — one multiply,
     * and it changes *what kind of thing* is looking at you. Only meaningful
     * with [pupilR] non-zero.
     */
    val pupilAspect: Float = 1f,

    /**
     * Colour of the `^ ^` closed eye, when it should not be [eyeColor]. Null = use
     * [eyeColor], which is every look but two.
     *
     * Exists because "white eyes" is two different things. Awake, a white eye is
     * a white *shape* with a dark pupil in it. Asleep the shape is gone and what
     * is left is the line — and a white line on a dark body is a harsh slash with
     * no pupil to give it a reason, which is what the rabbit and the bear were
     * drawing. A dark line there is a lid, not a mark.
     */
    val sleepEyeColor: FloatArray? = null,

    // ---- Eye cut ----
    //
    // The glare, taken out of the eye's own geometry instead of drawn next to
    // it. See `gl/Eye` for why that is the whole point: a mark *over* the eye
    // has to be invisible against the body and visible against the eye at the
    // same time, and those two jobs have different scales ([browShade] is the
    // record of getting that wrong). A cut has no colour to get wrong.

    /**
     * How much of the eye's upper half is sliced off flat — the brow, made out
     * of the eye's own top edge. 0 = the untouched capsule.
     *
     * A cut eye is a *shape* statement and it survives being drawn a thumb
     * wide, which is the same reason [browTilt] won the argument for the brow
     * bar. What it buys over the bar is that it cannot be invisible: the flat
     * edge always has the white of the eye under it and the body beside it.
     *
     * ## The ceiling is the pupil, and it is not obvious
     *
     * [Eye.MAX_TOP_CUT] (0.85) is only the mesh's own limit. The bite is much
     * earlier than that, because the pupil and the glint are **separate discs
     * drawn in front of the eye** — the cut slices the eye and nothing else, so
     * a cut below the pupil's top leaves a dark blob standing up out of a flat
     * lid. In eye-local units, before the lid scale:
     *
     *  * the eye's half-height is `eyeRadius + eyeCyl / 2`;
     *  * the pupil's top is `0.8 × pupilR` above the eye's centre — its drawn
     *    centre is `0.2 × pupilR` low (see `drawEyeContents`) and its own
     *    half-height is `pupilR`.
     *
     * So the rule is
     * `eyeCut < 1 − 0.8 × pupilR / (eyeRadius + eyeCyl / 2)`.
     * For [IMP] (`pupilR` 0.082 against a half-height of 0.1755) that ceiling is
     * **0.626**, and the value it ships with is 0.48 — which leaves a band of
     * white 0.0257 tall above the pupil. Cutting to 0.626 exactly makes the
     * pupil tangent to the lid, which reads as the eye having no white at all.
     *
     * `tools/eye_mesh_check.py` runs this arithmetic against the actual mesh
     * generator, so the numbers above are measured rather than derived twice.
     *
     * The box's `^` eye is unaffected: it is a different mesh and is drawn
     * instead of this one, not inside it.
     */
    val eyeCut: Float = 0f,

    /**
     * Resting roll of the whole eye, degrees, inner end **down** for positive
     * values. 0 = level eyes.
     *
     * Not decoration. A flat cut across a level eye is a *sleepy* eye; the same
     * cut rolled a few degrees is a glare, because the line now points down at
     * the nose the way a lowered brow does. This is the angle that does it, and
     * it is why the cut lives in the mesh but the tilt does not.
     *
     * It is also the reason the imp needed no brow mark at all for the read to
     * survive: this field plus [EmotionState.brow] (which rolls the eyes another
     * `0.4 rad` at full anger) compose, so the resting scowl deepens when the
     * mood turns — the same lever [browTilt] had, on a shape that cannot
     * disappear.
     *
     * Deliberately smaller than the bar it replaces ([IMP] had 24°). Rotating a
     * *brow* moves a thin stroke; rotating the *eye* also swings its lower edge
     * and turns the pupil, and at 24° the near-round eye stops looking rolled
     * and starts looking deranged.
     */
    val eyeTilt: Float = 0f,

    /**
     * Resting roll of the whole mouth, degrees, **counter-clockwise** — which on
     * screen lifts the ball's right corner and drops its left. 0 = level.
     *
     * The cheapest smirk there is, and the reason it is a *look* field rather
     * than a mood one is that a smirk is who the character is, not how it feels:
     * [EmotionState] already rolls the mouth by `skew * 2.2` for the moods that
     * want a crooked mouth for a moment, and this simply moves where that starts
     * from. The two add, so a mood can still deepen or straighten it.
     *
     * It is the one asymmetry on an otherwise mirrored face, and that is the
     * whole value: every other feature here is drawn twice about the centre
     * line, so a face wearing this is the only one that cannot read as a
     * *diagram* of a feeling. Keep it small — the mouth is an arc, so the corner
     * travels `mouthR × sin θ`, and past about 15° the lower corner dips below
     * the arc's own middle and the mouth stops reading as a mouth.
     *
     * Anything that rides the mouth — [buckH], [tongueR], [toothCount] — is
     * placed through `EmotionBallRenderer.mouthPointAt`, which applies the live
     * roll, so all of it tilts with the smirk for free.
     */
    val mouthTilt: Float = 0f,

    // ---- Horns ----
    //
    // Parented to the body, not the face: they are part of the silhouette and
    // have to lean with the head tilt, breathe with the body and sink with the
    // cling. Lit with the shell shader, because a flat-shaded horn is a hole
    // where it crosses the ball.
    /** Length along the curved axis. 0 = no horns, and the mesh isn't built. */
    val hornH: Float = 0f,
    val hornR: Float = 0f,

    /** Base position on the body, mirrored for the other side. */
    val hornX: Float = 0f,
    val hornY: Float = 0f,

    /**
     * Pushed forward of the body's own surface so the base is not half-buried.
     * The body is a sphere, so a horn planted at z = 0 enters it immediately.
     */
    val hornZ: Float = 0f,

    /** Outward lean of the whole horn, degrees. */
    val hornTilt: Float = 0f,

    /** Additional outward curve along the length, degrees. See `gl/Horn`. */
    val hornBend: Float = 0f,
    val hornColor: FloatArray = EMPTY,

    /**
     * Profile exponent handed to `Horn.build`. 1 = the straight thorn every look
     * had before this field; above 1 the horn holds its width and rounds off, a
     * blunt chunky horn instead of a spike.
     */
    val hornTaper: Float = 1f,

    /**
     * Colour the horn as this multiple of the *live* body colour, like [earShade],
     * instead of the fixed [hornColor]. 0 = use [hornColor].
     *
     * Exists for a horn that is part of the animal rather than bone: a fixed colour
     * is right for the imp's, whose horns do not follow the mood, and wrong for a
     * horn the same blue as the head, where it would drift out of match every time
     * the mood tint moved the body.
     */
    val hornShade: Float = 0f,

    /**
     * A second colour the horn fades into over its last stretch, and how much of it.
     * 0 = the horn is one colour, which is four of the six looks — only the two with
     * horns have a tip colour at all, and the other four have ears instead.
     *
     * Per-vertex rather than a second mesh: the fade is along the horn's own length
     * (the mesh's v coordinate), so it follows the curl and the sway for free. It is
     * the cheapest way to make a horn read as *soft* — a one-colour blue horn is a
     * piece of the body, a horn whose tip blushes is something with blood in it.
     */
    val hornTipColor: FloatArray = EMPTY,
    val hornTipMix: Float = 0f,

    /**
     * 0 = the horns are rigid. Above that they hang off the body on a spring, like
     * jelly: a wiggle or a turn of the head sends them swinging the other way and
     * they ring for a moment before they settle, and the mood sets where they rest
     * (see [Pose.hornLean] — perked up when curious, flopped when sad). The number
     * scales how hard the body's motion drives them; 1 is a visible but gentle sway.
     */
    val hornWobble: Float = 0f,

    // ---- Second catchlight ----
    /**
     * A second, smaller highlight low and to the right of the eye — the one that
     * makes a dark eye look like glass rather than paint. 0 = none, which is every
     * look but one. Only drawn on a look with no pupil: with a pupil the glint is
     * anchored to it and a second one has nowhere obvious to sit.
     */
    val glint2R: Float = 0f,
    val glint2Color: FloatArray = EMPTY,

    // ---- Gestures ----
    /**
     * Draw props and honour the per-mood [Pose]: a wink, eyes that look up, a lid
     * that comes down, an open mouth with a tongue in it, a body that squashes. It
     * is also the gate on [hornWobble] (see [EmotionState.tick]) and the switch for
     * the idle life — a look with this on wears its own expressions and naps while
     * nothing is happening.
     *
     * **On for every look.** It was one look's for a while, on the argument that the
     * others had been tuned without any of it and a star over a pig's head was never
     * part of the brief. That is overruled: the brief now covers the pig too, and a
     * look that is not alive standing next to one that is reads as the broken one.
     *
     * Kept as a flag rather than deleted for two reasons: "off means the whole pose
     * table is ignored, not partly applied" is still the honest description of what a
     * look without it does, and a seventh look may well want the plain face back.
     *
     * It used to also gate the raised-hand poses. Those are gone — see [Pose].
     */
    val gestures: Boolean = false,

    /**
     * Colour the rim is pulled toward, by [rimTintMix]. Empty/0 = the rim is the
     * mood colour, as it always was.
     *
     * The mood colour is the right answer when the mood is the only thing on the
     * rim, and the wrong one for a character whose own outline is part of what it
     * looks like: the reference is edged in coral whatever it is feeling. The mix is
     * partial rather than total so the work states still have their own hue.
     */
    val rimTint: FloatArray = EMPTY,
    val rimTintMix: Float = 0f,

    /**
     * Multiplier on the scan band swept across the rim sphere while thinking or
     * speaking. 1 = unchanged. The band is additive light laid across the *whole*
     * sphere, face included, which is a bright stripe over a dark ball and a white
     * stripe through the eyes on a bright one — so a look with big glossy eyes
     * turns it nearly off.
     */
    val scanGain: Float = 1f,

    /**
     * Size of the `^ ^` closed eye, as a multiple of the default, which was drawn
     * for eyes of radius ~0.12. A look with eyes half as big again would otherwise
     * close them into two small ticks.
     */
    val arcScale: Float = 1f,

    /**
     * The mouth line's colour, fixed, instead of a shade of the mood. Empty = the
     * old rule ([mouthDeep]).
     *
     * A fixed ink is what a drawn char
