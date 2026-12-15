package com.nxtwebxr.stickyfingers.demo

import com.nxtwebxr.stickyfingers.game.*
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A stand-in for the rules, kept for debugging the scene without them (set StickyFingersApp.USE_DEMO): six eggs in the nest,
 * the mother cycling sleep → stir → watch → settle, a pinch near an egg picks it up, bringing it to your mouth eats it.
 * It decides nothing that matters; the real game is com.nxtwebxr.stickyfingers.game.StickyFingersGame.
 */
class DemoGame : Game {
    private class E(val id: Int, val kind: EggKind, val slot: Vec3) { var pos = slot; var state = EggState.NEST; var by: Side? = null; var v = Vec3.ZERO }
    private var list = ArrayList<E>(); private val events = ArrayList<GameEvent>()
    private var t = 0f; private var cycle = 0f; private var score = 0; private var lid = 0f; private var look = Vec3(0f, .3f, .4f); private var breath = 0f; private val was = BooleanArray(2)
    init { restart(0) }

    override fun restart(wave: Int) { list = ArrayList(); score = 0; cycle = 0f
        val kinds = listOf(EggKind.PLAIN, EggKind.PLAIN, EggKind.GOLD, EggKind.PLAIN, EggKind.ROTTEN, EggKind.HATCHER)
        kinds.forEachIndexed { i, k -> val a = i * 2.4f + 1; val r = sqrt(i.toFloat()) * .027f; list.add(E(i, k, Vec3(cos(a) * r, floorY(r) + CFG.EGG_H, sin(a) * r) + CFG.NEST)) } }

    private fun headState() = when { cycle < 5f -> HeadState.SLEEP; cycle < 6f -> HeadState.STIR; cycle < 8f -> HeadState.WATCH; else -> HeadState.SETTLE }

    override fun update(frame: Frame) {
        val dt = frame.dt.coerceIn(0f, .1f); t += dt; cycle = (cycle + dt) % 8.6f; val b0 = breath; breath = (breath + dt / 3.1f) % 1f
        val st = headState(); val headPos = Vec3(-.205f, .04f, -.085f)
        if (st == HeadState.SLEEP) { if (breath < b0) events += GameEvent("snoreIn", headPos) else if (b0 < .46f && breath >= .46f) events += GameEvent("snoreOut", headPos) }
        if (st == HeadState.STIR && cycle - dt < 5f) events += GameEvent("wake", headPos); if (st == HeadState.WATCH && cycle - dt < 6f) events += GameEvent("stare", headPos); if (st == HeadState.SETTLE && cycle - dt < 8f) events += GameEvent("sigh", headPos)
        val want = when (st) { HeadState.WATCH -> 1f; HeadState.STIR -> .3f; HeadState.SETTLE -> .18f; else -> 0f }; lid += (want - lid) * (1 - kotlin.math.exp(-dt * 18)); look += (frame.head - look) * (1 - kotlin.math.exp(-dt * 8))
        val mouth = frame.head + frame.headForward * .03f + Vec3(0f, -.075f, 0f)
        listOf(frame.left, frame.right).forEachIndexed { i, h -> val side = Side.entries[i]; val grip = (h.tip + h.thumb) * .5f; val down = h.on && h.pinching && !was[i]; was[i] = h.on && h.pinching
            val held = list.firstOrNull { it.by == side }
            if (held == null && down) list.filter { it.state == EggState.NEST && it.pos.dist(grip) < CFG.GRAB }.minByOrNull { it.pos.dist(grip) }?.let { it.by = side; it.state = EggState.HELD; events += GameEvent("pick", it.pos, kind = it.kind) }
            if (held != null) { held.pos = grip
                if (grip.dist(mouth) < CFG.MOUTH) { held.state = EggState.EATEN; held.by = null; score += held.kind.points; events += GameEvent("pop", mouth); events += GameEvent("crunch", mouth, kind = held.kind); events += GameEvent("shards", mouth, 6f, kind = held.kind) }
                else if (!h.on || !h.pinching) { held.by = null; held.state = EggState.FLYING; held.v = Vec3.ZERO } } }
        for (e in list) if (e.state == EggState.FLYING) { e.v += Vec3(0f, -4f * dt, 0f); e.pos += e.v * dt
            val r = sqrt((e.pos.x - CFG.NEST.x) * (e.pos.x - CFG.NEST.x) + (e.pos.z - CFG.NEST.z) * (e.pos.z - CFG.NEST.z)); val fl = if (r < .118f) floorY(r) + CFG.EGG_H else CFG.EGG_H
            if (e.pos.y < fl) { if (r < .118f) { e.pos = e.slot; e.state = EggState.NEST; events += GameEvent("putBack", e.pos) } else { e.state = EggState.SPLAT; events += GameEvent("splat", e.pos, kind = e.kind) } } }
        if (list.all { it.state != EggState.NEST && it.state != EggState.HELD && it.state != EggState.FLYING }) restart(0)
    }
    override val eggs get() = list.map { EggView(it.id, it.kind, it.state, it.pos, it.by, if (it.kind == EggKind.HATCHER) .05f else 0f, 0f, 1f) }
    override val mom get() = MomView(true, listOf(HeadView(0, headState(), lid, look, 0f, -.5f)), 0f, breath)
    override val hud get() = HudView("$score", "demo", score, 0, 10, 0, CFG.GAS, 0, Phase.PLAY)
    override val fingersLeft = 5
    override val fingersRight = 5
    override fun drainEvents(): List<GameEvent> { val o = events.toList(); events.clear(); return o }
}
