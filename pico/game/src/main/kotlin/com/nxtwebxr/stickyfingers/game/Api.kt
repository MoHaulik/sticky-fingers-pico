package com.nxtwebxr.stickyfingers.game

/*
 * THE CONTRACT between the two halves of the native port.
 *
 *   :game  (pure Kotlin, this module)  owns the rules: the mother, the director, eggs, greed, burps, fingers, waves, score.
 *   :app   (PICO Spatial SDK)          owns everything you see, hear and touch: passthrough stage, meshes, hands, audio, HUD.
 *
 * Every frame the app builds a [Frame] from the headset (head pose + both hands, in TABLE space) and calls [Game.update].
 * Then it draws from the read-only views ([Game.eggs], [Game.mom], [Game.hud] …) and plays/consumes [Game.drainEvents].
 * The game never calls the SDK; the app never decides a rule. Change this file only by agreement of both halves.
 *
 * TABLE SPACE: metres, origin = middle of the player's table top, +Y up, -Z away from the player (toward the nest).
 * The nest sits at (0, 0, CFG.NZ) like the WebXR original (index.html / game.js in the repo root are the reference).
 */

data class Vec3(val x: Float = 0f, val y: Float = 0f, val z: Float = 0f) {
    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Float) = Vec3(x * s, y * s, z * s)
    fun dot(o: Vec3) = x * o.x + y * o.y + z * o.z
    fun len() = kotlin.math.sqrt(dot(this))
    fun dist(o: Vec3) = (this - o).len()
    companion object { val ZERO = Vec3() }
}

/** One tracked hand this frame. If [on] is false the headset lost it; the rest is the last known pose. */
data class Hand(
    val on: Boolean,
    val tip: Vec3,          // index fingertip
    val thumb: Vec3,        // thumb tip
    val palm: Vec3,         // palm centre
    val pinch: Float,       // 0..1 from the runtime (HandPinch.pinchValue)
    val pinching: Boolean,  // the runtime's own pinch decision, or the app's hysteresis on [pinch]
)

/** Everything the rules need from the world for one frame. */
data class Frame(
    val dt: Float,          // seconds since last frame, clamp to <= 0.1
    val time: Float,        // seconds since the game started
    val head: Vec3,         // centre eye
    val headForward: Vec3,  // unit vector the head looks along
    val left: Hand,
    val right: Hand,
)

enum class EggKind(val points: Int, val gas: Int) { PLAIN(1, 1), GOLD(5, 2), ROTTEN(0, 0), HATCHER(3, 1), BIG(25, 0) }
enum class EggState { NEST, HELD, FLYING, IN_MOUTH, EATEN, SPLAT, HATCHED }
enum class Side { LEFT, RIGHT }

/** Read-only view of one egg for drawing. [wobble] 0..1 = how hard a warm hatcher shakes; [crack] 0..1 = how far it has opened. */
data class EggView(val id: Int, val kind: EggKind, val state: EggState, val pos: Vec3, val heldBy: Side?, val wobble: Float, val crack: Float, val born: Float)

enum class HeadState { SLEEP, STIR, WATCH, SETTLE, RISE, LAY, YAWN, BITE }
/** One of the mother's heads (wave 3 has two). [eyesOpen] 0..1, [lookAt] where her gaze points (TABLE space), [suspicion] 0..1 builds while she watches you move. */
data class HeadView(val index: Int, val state: HeadState, val eyesOpen: Float, val lookAt: Vec3, val suspicion: Float, val pan: Float)
data class MomView(val visible: Boolean, val heads: List<HeadView>, val heave: Float, val breathing: Float)

enum class Phase { INTRO, PLAY, BETWEEN_WAVES, BOSS, WON, OVER }
/** What the slate/HUD shows. Emoji-first like the original: [big] is the headline, [small] the line under it. */
data class HudView(val big: String, val small: String, val score: Int, val best: Int, val fingers: Int, val gas: Int, val gasMax: Int, val wave: Int, val phase: Phase)

/** Something to hear or see once. [name] matches a sound in snd/ (see SFX in sfx.js) or a visual cue ("splat", "shards", "blood", "finger", "burp", "flash"). */
data class GameEvent(val name: String, val pos: Vec3 = Vec3.ZERO, val pan: Float = 0f, val strength: Float = 1f, val side: Side? = null, val kind: EggKind? = null)

interface Game {
    fun update(frame: Frame)
    val eggs: List<EggView>
    val mom: MomView
    val hud: HudView
    /** Fingers still on each hand (5 = whole). The app hides real passthrough fingers it no longer has, like the original. */
    val fingersLeft: Int
    val fingersRight: Int
    /** Returns and clears everything that happened since the last call. */
    fun drainEvents(): List<GameEvent>
    /** A pinch held over the slate restarts after win/over. */
    fun restart(wave: Int = 0)
}
