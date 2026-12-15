package com.nxtwebxr.stickyfingers.input

import android.util.Log
import com.nxtwebxr.stickyfingers.game.Hand
import com.nxtwebxr.stickyfingers.gfx.*
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.sense.plane.PlaneAnchor
import com.pico.spatial.sense.plane.PlaneOrientation
import com.pico.spatial.sense.plane.PlaneTrackingManager
import com.pico.spatial.tracking.hand.HandJoint
import com.pico.spatial.tracking.hand.HandPinch
import com.pico.spatial.tracking.hand.HandPose
import com.pico.spatial.tracking.hand.HandTrackingProvider
import com.pico.spatial.tracking.hmd.HMDTrackingProvider
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Where things are. Three spaces:
 *   GLOBAL  what the headset reports head, hands and planes in ("global coordinate space" in the SDK docs)
 *   SCENE   the local space of our root entity inside the stage's SpatialView
 *   TABLE   the game's own space (see Api.kt): origin = middle of the player's table top, +Y up, -Z away from the player
 * GLOBAL → SCENE is asked of the SDK (Entity.convertPositionFrom(p, null)) and cached as a rigid transform; SCENE → TABLE is ours.
 */
class Space {
    // GLOBAL → SCENE: p' = o + x·p.x + y·p.y + z·p.z
    private var o = V.ZERO; private var ax = X_AXIS; private var ay = Y_AXIS; private var az = Z_AXIS; private var refreshT = 0f
    var sceneIsGlobal = true; private set
    fun refresh(root: Entity, dt: Float) {
        refreshT -= dt; if (refreshT > 0) return; refreshT = 1f
        try {
            fun c(v: V) = root.convertPositionFrom(v.sdk(), null).v()
            val no = c(V.ZERO); val nx = c(X_AXIS) - no; val ny = c(Y_AXIS) - no; val nz = c(Z_AXIS) - no
            val det = nx.dot(ny.cross(nz))
            if (no.finite() && nx.finite() && ny.finite() && nz.finite() && abs(det - 1f) < .05f) { // a rigid transform, or we do not believe it
                if (sceneIsGlobal && (no.len() > .001f || abs(nx.x - 1f) > .001f)) Log.i(TAG, "stage scene is offset from global tracking space by $no; converting")
                o = no; ax = nx; ay = ny; az = nz; sceneIsGlobal = no.len() < .001f && abs(nx.x - 1f) < .001f && abs(ny.y - 1f) < .001f
            } else Log.w(TAG, "global→scene conversion looks wrong (det=$det, origin=$no); treating scene space as global")
        } catch (e: Throwable) { Log.w(TAG, "global→scene conversion unavailable; treating scene space as global", e); refreshT = 30f }
    }
    fun scene(g: V) = o + ax * g.x + ay * g.y + az * g.z
    fun sceneDir(g: V) = ax * g.x + ay * g.y + az * g.z

    // SCENE → TABLE
    var origin = V.ZERO; private set
    var yaw = 0f; private set
    var placed = false; private set
    private var cy = 1f; private var sy = 0f
    fun place(origin: V, yaw: Float) { this.origin = origin; this.yaw = yaw; cy = cos(yaw); sy = sin(yaw); placed = true }
    fun lift(y: Float) { origin = V(origin.x, y, origin.z) }
    fun table(s: V): V { val d = s - origin; return V(cy * d.x - sy * d.z, d.y, sy * d.x + cy * d.z) }       // turn by -yaw about y
    fun tableDir(s: V) = V(cy * s.x - sy * s.z, s.y, sy * s.x + cy * s.z)
    val rotation get() = Q.axis(Y_AXIS, yaw)
    /** the yaw that makes the table's far side (-Z) lie along [forward] */
    fun yawFor(forward: V) = atan2(-forward.x, -forward.z)
}

/** One hand as the headset sees it this frame, in TABLE space. joints: the 26 of HandJoint.Index, in that order. */
class HandSample {
    var on = false; var tip = V(0f, .2f, .3f); var thumb = tip; var palm = tip; var pinch = 0f; var pinching = false
    val joints = Array(26) { V.ZERO }
    internal var still = 0f; internal var lastPalm = V.ZERO
    val grip get() = lerp(tip, thumb, .5f)
    fun toGame() = Hand(on, tip, thumb, palm, pinch, pinching)
}

class Tracking {
    private val hands = soft("hand tracking provider") { HandTrackingProvider() }
    private val hmd = soft("hmd tracking provider") { HMDTrackingProvider() }
    private var started = false; private var retry = 0f
    val left = HandSample(); val right = HandSample()
    var head = V(0f, 1.2f, 0f); private set          // SCENE space
    var headQ = Q.ID; private set
    var headSeen = false; private set
    /** the level table plane nearest below the player's hands and eyes, if the headset has found one: its height in SCENE space */
    @Volatile var planes: List<PlaneAnchor> = emptyList(); private set
    private var planeStarted = false

    fun start() {
        soft("start hmd tracking") { Log.i(TAG, "hmd tracking: ${hmd?.start()} support=${hmd?.supportState}") }
        soft("start hand tracking") { Log.i(TAG, "hand tracking: ${hands?.start()} support=${hands?.supportState}") }
        if (!planeStarted) soft("plane tracking") { PlaneTrackingManager.start(); planeStarted = true
            PlaneTrackingManager.subscribeAnchorUpdate { u: com.pico.spatial.sense.base.AnchorUpdate<PlaneAnchor> -> val a = u.anchor; planes = planes.filter { it.anchorUUID != a.anchorUUID } + a } }
        started = true
    }
    fun stop() { soft("stop tracking") { hands?.stop(); hmd?.stop() }; if (planeStarted) soft("stop planes") { PlaneTrackingManager.stop() }; planeStarted = false; started = false }

    /** Read the latest poses. Head stays in SCENE space (the table is placed from it); hands come out in TABLE space. */
    fun poll(dt: Float, space: Space) {
        if (!started) return
        retry -= dt; if (retry < 0) { retry = 2f; soft("tracking keep-alive") { // providers answer PENDING until the stage is fully up, and stop when it is left: ask again
            if (hmd?.state?.name != "STARTED") hmd?.start(); if (hands?.state?.name != "STARTED") hands?.start() } }
        soft("read head") { val p = hmd?.latestData?.hmdPose; if (p != null) { val g = p.position.v(); if (g.finite() && (g.len() > 1e-4f || headSeen)) { head = space.scene(g); val q = Q.of(p.rotation)
            // carry the rotation through GLOBAL → SCENE by its axes
            headQ = Q.basis(space.sceneDir(q.rot(X_AXIS)).norm(X_AXIS), space.sceneDir(q.rot(Y_AXIS)).norm(Y_AXIS), space.sceneDir(q.rot(Z_AXIS)).norm(Z_AXIS)); headSeen = true } } }
        val d = soft("read hands") { hands?.latestData }
        feed(left, d?.left, d?.leftPinch, dt, space); feed(right, d?.right, d?.rightPinch, dt, space)
    }

    private fun feed(h: HandSample, pose: HandPose?, pinch: HandPinch?, dt: Float, space: Space) {
        var ok = false
        if (pose != null) try {
            val js = pose.handJoints
            if (js.size >= 26) {
                val palmG = pose.joint(HandJoint.Index.PALM).position.v()
                if (palmG.finite() && palmG.len() > 1e-4f) {
                    // a hand that is being tracked is never perfectly still; one the headset has lost keeps its last pose to the bit
                    if (palmG.dist(h.lastPalm) < 1e-6f) h.still += dt else h.still = 0f; h.lastPalm = palmG
                    if (h.still < .25f) {
                        for (j in js) { val i = j.index.ordinal; if (i in 0..25) h.joints[i] = space.table(space.scene(j.position.v())) }
                        h.palm = h.joints[HandJoint.Index.PALM.ordinal]; h.tip = h.joints[HandJoint.Index.INDEX_TIP.ordinal]; h.thumb = h.joints[HandJoint.Index.THUMB_TIP.ordinal]; ok = h.tip.finite() && h.thumb.finite()
                    }
                }
            }
        } catch (e: Throwable) { ok = false }
        h.on = ok; if (!ok) { h.pinching = false; return }
        val v = soft("pinch") { pinch?.pinchValue } ?: -1f; val gap = h.tip.dist(h.thumb)
        h.pinch = if (v in 0f..1f && v.isFinite()) v else clamp(1 - (gap - .012f) / .05f, 0f, 1f)
        // the runtime's strength, with the gap between the fingertips as a second opinion; hysteresis so an egg is not dropped by a flicker
        h.pinching = if (h.pinching) !(h.pinch < .5f && gap > .032f) else (h.pinch > .8f || gap < .014f)
    }

    /** unit vector the head looks along, SCENE space, flattened onto the floor */
    fun headForwardFlat(): V { val f = headQ.rot(V(0f, 0f, -1f)); return V(f.x, 0f, f.z).norm(V(0f, 0f, -1f)) }
    fun headForward() = headQ.rot(V(0f, 0f, -1f))

    /** The height (SCENE y) of a level surface under [around] that could be the player's table, or null. */
    fun tableHeight(space: Space, around: V, eyeY: Float): Float? {
        var best: Float? = null; var bestScore = 1e9f
        for (a in planes) try {
            if (a.planeOrientation != PlaneOrientation.HORIZONTAL_UPWARD) continue
            val c = space.scene(a.transform.position.v()); val drop = eyeY - c.y; if (drop < .2f || drop > .85f) continue // a table top is 20 to 85 cm below a seated eye
            val size = a.boundingBoxSize; val reach = maxOf(size.x, size.y) * .5f + .15f; val dx = c.x - around.x; val dz = c.z - around.z; val dist = kotlin.math.sqrt(dx * dx + dz * dz); if (dist > reach) continue
            val score = dist + (if (a.semantics.name == "TABLE") -1f else 0f) + abs(drop - .45f)
            if (score < bestScore) { bestScore = score; best = c.y }
        } catch (e: Throwable) { }
        return best
    }
    @Suppress("unused") private fun keep(v: Vector3) = v
}
