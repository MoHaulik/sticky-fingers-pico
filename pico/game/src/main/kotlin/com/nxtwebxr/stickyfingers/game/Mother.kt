package com.nxtwebxr.stickyfingers.game

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/*
 * HER, as far as the rules care: where each head is and what it is doing, where the tail is when it whips, where the coils lie.
 * The original rebuilds tubes of hide round these spines every frame; that is the renderer's job here. This keeps only the spines.
 */

internal typealias Voice = (name: String, pos: Vec3, pan: Float, strength: Float) -> Unit

/** Everything a head can be doing. The view folds the showy ones into the eight states the contract knows. */
internal enum class Mood(val view: HeadState) {
    SLEEP(HeadState.SLEEP), STIR(HeadState.STIR), WATCH(HeadState.WATCH), SETTLE(HeadState.SETTLE), DAZED(HeadState.SETTLE),
    ROAR(HeadState.YAWN), BLOWN(HeadState.YAWN), YAWN(HeadState.YAWN), STRIKE(HeadState.BITE), EAT(HeadState.BITE),
    RISE(HeadState.RISE), LOOM(HeadState.RISE), LAY(HeadState.LAY)
}

internal const val HEAD_SCALE = 1.22f // how big her head is, against the 12 cm it is modelled at

internal class Head(val index: Int, val side: Float) {
    var on = true
    var st = Mood.SLEEP; var t = 0f
    val rest = Vec3(side * .205f, .034f * HEAD_SCALE, -.085f)   // asleep: chin on the table beside the nest
    val up = Vec3(side * .085f, .27f, -.2f)                     // awake: reared over it
    val root = if (side < 0) Vec3(-.05f, .128f, -.388f) else Vec3(.055f, .12f, -.4f)
    val breathOffset = if (side > 0) .5f else 0f
    var pos = rest; var vel = Vec3.ZERO
    var lookAt = Vec3(0f, .3f, .4f)
    var lid = 0f
    var sus = 0f; var susAt = Vec3.ZERO
    var loomD = .5f; var loomJ = .1f
    private var flick = 1f; private var tongue = 0f
    // the strike
    var biteAt = Vec3.ZERO; var pos0 = Vec3.ZERO; var bit = false
    private var prey: Tracked? = null; private var onBite: (() -> Unit)? = null; private var onDone: (() -> Unit)? = null
    private val queue = ArrayList<Pair<Float, () -> Unit>>()

    val pan get() = clamp(pos.x * 2.6f, -1f, 1f)

    fun set(s: Mood): Head { st = s; t = 0f; queue.clear(); return this }

    fun strike(hand: Tracked, voice: Voice, onBite: () -> Unit, onDone: () -> Unit) {
        set(Mood.STRIKE); prey = hand; bit = false; this.onBite = onBite; this.onDone = onDone; pos0 = pos; biteAt = hand.tip; voice("screech", pos, pan, 1f)
    }

    fun update(dt: Float, time: Float, eye: Vec3, tailTip: Vec3, breath: Float, rnd: Random, voice: Voice) {
        t += dt
        while (queue.isNotEmpty() && t >= queue[0].first) queue.removeAt(0).second()
        var tp = root; var lk = eye; var k = 40f; var c = 10f; var lidT = 0f; var snap = false
        when (st) {
            Mood.SLEEP -> { tp = rest.up(sin((breath + breathOffset) % 1f * 2 * PI.toFloat()) * .003f); lk = Vec3(rest.x + side * .5f, rest.y - .012f, rest.z + 1); k = 30f }
            Mood.STIR -> { tp = Vec3(rest.x, rest.y + .05f, rest.z - .02f); lidT = .15f + .3f * abs(sin(time * 17)); k = 70f } // the third eye opens first
            Mood.WATCH -> {
                tp = Vec3(up.x + sin(time * 1.25f + side) * .06f, up.y + sin(time * 2.1f + side * 2) * .012f, up.z)
                if (sus > .25f) { tp = lerp(tp, susAt, .5f * sm(.25f, 1f, sus)); lk = susAt } // she leans toward the hand she does not trust
                if (sus > .45f && tongue <= 0 && rnd.nextFloat() < dt * 3) { tongue = .32f; voice("flick", pos, pan, 1f) }
                lidT = 1 - .4f * sm(.3f, 1f, sus); c = 9f
                flick -= dt; if (flick < 0) { flick = 1.2f + rnd.nextFloat() * 1.2f; tongue = .28f; voice("flick", pos, pan, 1f) }
                if (tongue > 0) tongue -= dt
            }
            Mood.SETTLE -> { tp = rest.up(.02f); lk = Vec3(rest.x + side * .5f, rest.y, rest.z + 1); lidT = .18f; k = 26f; c = 9f }
            Mood.ROAR -> { tp = Vec3(up.x, up.y + .03f, up.z + .08f); lidT = 1f; k = 90f }
            Mood.BLOWN -> { tp = Vec3(up.x + side * .1f, up.y + .05f, up.z - .2f); lk = tp + Vec3(side * .25f, .55f, .6f); lidT = 1f; k = 80f } // the burp has her
            Mood.DAZED -> { tp = Vec3(rest.x, rest.y, rest.z + .035f); lk = Vec3(rest.x + side * .6f, rest.y, rest.z + 1); lidT = .34f; k = 22f; c = 7f }
            Mood.STRIKE -> {
                prey?.let { if (it.seen) biteAt = it.tip }; lk = biteAt; lidT = 1f
                if (t < .13f) { tp = (pos0 + (pos0 - biteAt).norm() * .055f).up(.02f); k = 170f; c = 18f }      // she draws back
                else if (t < .23f) { snap = true; pos = lerp(pos0, biteAt, sm(.13f, .225f, t)); vel = Vec3.ZERO } // and comes
                else {
                    if (!bit) { bit = true; voice("snap", pos, pan, 1f); onBite?.invoke() }
                    tp = biteAt.up(.012f); k = 220f; c = 22f // jaws shut, a shake
                    if (t > .56f) { val done = onDone; set(Mood.EAT)
                        for (at in floatArrayOf(.14f, .36f, .58f)) queue += at to { voice("chomp", pos, pan, 1f) } // that was your finger
                        queue += 1f to { voice("hgulp", pos, pan, 1f) }; queue += 1.75f to { voice("hburp", pos, pan, 1f) }; queue += 2.4f to { done?.invoke(); Unit } }
                }
            }
            Mood.EAT -> { tp = Vec3(up.x, up.y + .02f, up.z - .04f); if (t > .7f && t < 1.5f) lk = tp + Vec3(side * .1f, .9f, .45f); lidT = if (t > 1.7f) .8f else 1f } // head back, down it goes
            Mood.RISE -> { tp = Vec3(up.x, up.y + .02f, up.z - .04f); lidT = sm(1.3f, 1.9f, t); k = 16f; c = 7f }
            Mood.LAY -> { tp = Vec3(side * .1f, .22f, -.36f); lk = tailTip; lidT = .55f; k = 30f; c = 9f }
            Mood.YAWN -> { tp = Vec3(rest.x, rest.y + .07f * sm(0f, .6f, t) * sm(2.6f, 1.8f, t) + .012f, rest.z + .02f); lk = Vec3(rest.x * .6f, .65f, rest.z + .35f); lidT = .45f * sm(1.4f, .6f, t) + .08f; k = 24f; c = 8f }
            Mood.LOOM -> { // coming for your face: slow, eyes on yours; then the lunge
                val dir = (Vec3(0f, .06f, -.14f) - eye).norm(); val close = loomD < .12f
                tp = eye + dir * loomD + Vec3(side * lerp(.035f, .09f, sm(.1f, .5f, loomD)), lerp(-.01f, .06f, sm(.1f, .5f, loomD)), 0f)
                lidT = 1f; k = if (close) 320f else 22f; c = if (close) 26f else 7.5f
            }
        }
        if (!snap) { // a spring pulls her head to where it wants to be: she overshoots, she is alive. Small steps keep the stiff ones stable
            val n = ceil(dt / .012f).toInt().coerceAtLeast(1); val h = dt / n
            repeat(n) { vel = (vel + (tp - pos) * (k * h)) * kotlin.math.exp(-c * h); pos += vel * h }
        }
        lookAt = lerp(lookAt, lk, ease(dt, 8f)); lid = lerp(lid, lidT, ease(dt, 18f))
    }
}

/** Her tail lies round the front of the nest with a rattle on the end. Now and then it rattles (the warning), then whips across the table. */
internal class Tail {
    enum class St { REST, LAY, RATTLE, WHIP, BACK }
    var st = St.REST; var t = 0f; private var layFor = 0f
    val c = Array(N) { Vec3.ZERO }; val r = FloatArray(N)
    val hit = BooleanArray(2)
    var end = Vec3(.1f, .02f, .05f); var dir = Vec3(0f, 0f, 1f)
    val tip get() = c[N - 1]

    fun lay(d: Float) { st = St.LAY; t = 0f; layFor = d } // she lifts the end of her tail over the nest and the eggs come out of it
    fun sweep(voice: Voice): Boolean { if (st != St.REST) return false; st = St.RATTLE; t = 0f; hit.fill(false); voice("rattle", tip, .55f, 1f); return true }
    fun hits(p: Vec3): Boolean {
        if (!(st == St.WHIP || st == St.BACK && t < .25f)) return false
        for (i in 7 until N) if (p.y < c[i].y + .05f && hypot(p.x - c[i].x, p.z - c[i].z) < r[i] + .034f) return true
        return false
    }

    fun update(dt: Float, voice: Voice) {
        t += dt; var k = K0; var lift = 0f
        when (st) {
            St.LAY -> { lift = sm(0f, .5f, t) * (1 - sm(layFor, layFor + .6f, t)) * 1.3f; if (t > layFor + .6f) st = St.REST }
            St.RATTLE -> { lift = sm(0f, .3f, t); if (t > 1) { st = St.WHIP; t = 0f; voice("whoosh", tip, .5f, 1f) } }
            St.WHIP -> { k = lerp(K0, K1, sm(0f, .16f, t)); lift = 1 - sm(0f, .1f, t); if (t > .2f) { st = St.BACK; t = 0f } }
            St.BACK -> { k = lerp(K1, K0, sm(.05f, .55f, t)); if (t > .6f) st = St.REST }
            St.REST -> {}
        }
        // a curl that tightens toward the tip; whipping is the curl opening out and closing again
        var x = .179f; var z = -.186f; var phi = 1.32f; val ds = .36f / (N - 1)
        for (i in 0 until N) { val u = i / (N - 1f); r[i] = lerp(.034f, .0075f, u.pow(.8f)); c[i] = Vec3(x, r[i] + lift * .07f * sm(.4f, 1f, u), z)
            phi += lerp(K0, k, sm(.1f, .45f, u)) * ds; x += cos(phi) * ds; z += sin(phi) * ds }
        dir = (c[N - 1] - c[N - 2]).norm(); end = c[N - 1] + dir * .03f
    }

    companion object { const val N = 24; const val K0 = 5.4f; const val K1 = 3.25f }
}

/** The heap: one long body, round the back of the nest twice. It never moves; in the third nest the eggs lie on it. */
internal object Body {
    private val BP = listOf(.179f to (.034f to -.186f), .212f to (.04f to -.262f), .236f to (.05f to -.36f), .215f to (.05f to -.47f), .12f to (.05f to -.565f), 0f to (.05f to -.59f), -.12f to (.05f to -.565f), -.215f to (.05f to -.47f),
        -.232f to (.05f to -.39f), -.17f to (.05f to -.335f), -.06f to (.05f to -.318f), .05f to (.052f to -.325f), .13f to (.07f to -.36f), .14f to (.095f to -.43f), .08f to (.1f to -.5f), 0f to (.1f to -.515f), -.09f to (.1f to -.49f),
        -.12f to (.105f to -.43f), -.085f to (.115f to -.39f), -.05f to (.128f to -.388f)).map { Vec3(it.first, it.second.first, it.second.second) }
    const val N = 112
    val c: List<Vec3> = catmullSpaced(BP, N)
    val r = FloatArray(N) { val s = it / (N - 1f); lerp(.034f, .052f, sm(0f, .12f, s)) - .008f * sm(.6f, 1f, s) }

    /** [n] places along the front coils where an egg can lie on her back, within reach (TABLE space). */
    fun coilSlots(n: Int): List<Vec3> {
        val ok = (2 until N - 2).filter { c[it].z > -.37f && abs(c[it].x) < .27f }
        return List(n) { k -> val i = ok[((k + .5f) / n * ok.size).toInt()]; c[i].up(r[i] + CFG.EGG_H - .007f) }
    }
}

/** The second set: what is left of the cow from the shadow story, a spine over the nest and ribs down to the table. Brush one and the whole cage clacks. */
object Cage {
    /** Each rib as a line of points, TABLE space. One of them (k = 4, right) is snapped half way. */
    val ribs: List<List<Vec3>> = buildList {
        val spineY = .21f
        for (k in 0 until 8) for (s in floatArrayOf(-1f, 1f)) {
            val x = -.21f + k * .06f; val br = (if (k == 4 && s > 0) .5f else 1f) * (.72f + .28f * sin((k + .5f) / 8 * PI.toFloat()))
            add(List(37) { i -> val th = i / 36f * 1.82f * br
                Vec3(x + th * .022f + sin(th * 2) * .006f * s, maxOf(.006f, .02f + (spineY - .02f) * cos(th)), s * (.2f + .02f * sin(k * 1.7f)) * sin(th) * (1 + .12f * sin(th * 1.6f))) + CFG.NEST })
        }
    }
    internal fun touches(p: Vec3, reach: Float) = ribs.any { rib -> rib.any { (it - p).let { d -> d.dot(d) } < reach * reach } }
}

internal class Mom {
    val heads = listOf(Head(0, -1f), Head(1, 1f)).also { it[1].on = false }
    val tail = Tail()
    var breath = 0f; var snore = true; var heave = 0f
    fun awake() = heads.filter { it.on }
    fun show(i: Int, on: Boolean) { heads[i].on = on }

    fun update(dt: Float, time: Float, eye: Vec3, rnd: Random, voice: Voice) {
        val b0 = breath; breath = (b0 + dt / 3.1f) % 1f; heave = maxOf(0f, heave - dt)
        tail.update(dt, voice)
        for (h in heads) { if (!h.on) continue
            val p0 = (b0 + h.breathOffset) % 1f; val p1 = (breath + h.breathOffset) % 1f
            if (h.st == Mood.SLEEP && snore) { if (p1 < p0) voice("snoreIn", h.pos, h.pan, 1f) else if (p0 < .46f && p1 >= .46f) voice("snoreOut", h.pos, h.pan, 1f) } // all of her voice comes out of her head, wherever it is
            h.update(dt, time, eye, tail.tip, breath, rnd, voice) }
    }
}
