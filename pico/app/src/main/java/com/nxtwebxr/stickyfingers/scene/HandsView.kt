package com.nxtwebxr.stickyfingers.scene

import com.nxtwebxr.stickyfingers.gfx.*
import com.nxtwebxr.stickyfingers.input.HandSample
import kotlin.math.cos
import kotlin.math.sin

/*
 * Your hands are your own: in passthrough you see your REAL hands, never a model of them (the stage asks the system to keep
 * them visible in front of everything we draw). What she does to them is painted on top, shaped to them, as in hands.js:
 * a finger she has bitten is flayed (wet muscle over every joint of it) with the white end of the bone where the tip was.
 * The little fingers go first, the thumb last, so you can still pinch.
 */
class HandsView(table: Node) {
    private val muscle = Kit.pbr(rough = .18f, map = Kit.texture(Tex.muscle(), "muscle"), repeat = true)
    private val boneM = Kit.pbr(0xe8e0cc, rough = .4f)
    private class Side(val dyn: DynMesh, val node: Node, val bone: List<Node>) { var lost = 0 }
    private val sides = List(2) { i -> val d = DynMesh("flayed$i", Geo()); val n = Kit.node(d.mesh, muscle, table, "flayed$i", shadow = false); n.show(false)
        Side(d, n, List(5) { Kit.node(boneG, boneM, table, shadow = false).also { it.show(false) } }) }
    private val geo = Geo()
    // joints of each finger in HandJoint.Index order: thumb 2..5, index 6..10, middle 11..15, ring 16..20, little 21..25 (metacarpal first, tip last)
    private val chain = arrayOf(intArrayOf(3, 4, 5), intArrayOf(7, 8, 9, 10), intArrayOf(12, 13, 14, 15), intArrayOf(17, 18, 19, 20), intArrayOf(22, 23, 24, 25))
    private val radius = floatArrayOf(.0112f, .0098f, .0098f, .0092f, .0082f)

    /** [fingers]: how many each hand still has (5 = whole). */
    fun update(hands: List<HandSample>, fingers: IntArray) {
        for (s in 0 until 2) { val side = sides[s]; val h = hands[s]; val lost = (5 - fingers[s]).coerceIn(0, 5)
            if (lost == 0 || !h.on) { side.node.show(false); side.bone.forEach { it.show(false) }; continue }
            geo.p.clear(); geo.nrm.clear(); geo.uv.clear(); geo.idx.clear()
            for (f in 0 until 5) { val gone = f >= 5 - lost; side.bone[f].show(gone); if (!gone) continue
                val pts = chain[f].map { h.joints[it] }; val stump = lerp(pts[pts.size - 2], pts[pts.size - 1], .35f) // she took the tip: the finger ends short of where it did
                val line = pts.dropLast(1) + stump; val r0 = radius[f]
                geo.add(Geo.tube(line, { u -> r0 * (1.04f - .16f * u) * (1 + .05f * sin(u * 40)) }, 8))
                // a torn ring of skin where she bit
                val dir = (stump - pts[pts.size - 2]).norm(); val ring = Geo.tube(List(9) { k -> val a = k / 8f * TAU; val o = Q.fromTo(Y_AXIS, dir); stump + o.rot(V(cos(a), 0f, sin(a))) * (r0 * .86f) }, { .0016f }, 5); geo.add(ring)
                side.bone[f].pos(stump + dir * .003f).rot(Q.fromTo(Y_AXIS, dir)) }
            side.node.show(true); side.dyn.update(geo, side.node)
        }
    }
    private companion object { val boneG by lazy { Geo.lathe(listOf(.0001f to -.004f, .0026f to -.004f, .0024f to .001f, .0034f to .0032f, .0026f to .0052f, .0001f to .0056f), 8).mesh("fingerBone") } }
}
