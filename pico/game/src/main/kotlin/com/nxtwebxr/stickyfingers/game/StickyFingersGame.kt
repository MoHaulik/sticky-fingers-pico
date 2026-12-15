package com.nxtwebxr.stickyfingers.game

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/*
 * STICKY FINGERS · she ate every hen in the valley and laid her own eggs in the nest. Eat them before they hatch.
 * Grab while she sleeps, freeze when she looks, eat. Greed pays (every egg swallowed in one sleep is worth more than the last)
 * and greed costs (three eggs make a burp, and burps wake her).
 *
 * A faithful port of the rules in game.js. What you see and hear is the app's: it draws from the views and plays the events.
 */

/** One of your hands, as the rules see it. Humans before sensors: a hand the headset loses keeps its place and its pinch for half a second. */
internal class Tracked(val side: Side) {
    val i get() = side.ordinal
    var on = false; var seen = false; var gone = 9f; var calm = 0f
    var pinch = false; var down = false; var up = false
    var tip = Vec3(0f, .2f, .3f); var thumb = tip; var palm = tip
    var vel = Vec3.ZERO; var smooth = tip; var speed = 0f
    private var prev = tip; private var smoothPrev = tip
    var anchored = false; var anchor = Vec3.ZERO   // where it froze when her eyes opened
    var atMouth = false
    val off = BooleanArray(5)                      // thumb, index, middle, ring, little
    val fingers get() = off.count { !it }
    val grip get() = lerp(tip, thumb, .5f)         // where a pinched egg sits
    fun nextFinger(): Int? = (4 downTo 0).firstOrNull { !off[it] } // the little ones go first, so you can still pinch

    fun feed(h: Hand, dt: Float) {
        val was = on; down = false; up = false; calm -= dt
        if (h.on) { tip = h.tip; thumb = h.thumb; palm = h.palm
            val p = h.pinching; down = p && !pinch; up = !p && pinch; pinch = p
            if (gone > .05f || !was) { prev = tip; smooth = tip; smoothPrev = tip; calm = .25f } // back from a gap in tracking: where it turns up is not a movement it made
            gone = 0f; on = true }
        else { gone += dt; if (gone > .5f && on) { on = false; if (pinch) { pinch = false; up = true } } }
        seen = h.on; vel = (tip - prev) * (1 / max(dt, .001f)); prev = tip
        smooth = lerp(smooth, tip, ease(dt, 14f)); speed = lerp(speed, smooth.dist(smoothPrev) / max(dt, .001f), .35f); smoothPrev = smooth
    }
    fun reset() { off.fill(false); anchored = false; calm = .25f }
}

internal class Egg(val id: Int, val kind: EggKind, val i: Int, var pos: Vec3, val slot: Vec3) {
    enum class St(val view: EggState) { NEST(EggState.NEST), HOME(EggState.NEST), TABLE(EggState.NEST), HELD(EggState.HELD), FALL(EggState.FLYING), MOUTH(EggState.IN_MOUTH), EATEN(EggState.EATEN), SPLAT(EggState.SPLAT), HATCHED(EggState.HATCHED) }
    var st = St.NEST; var held: Tracked? = null; var done = false
    var v = Vec3.ZERO; var soft = false; var open = 0f
    var born = -1f; var pop = 0f; var squelched = false   // still inside her; on its way out of her tail
    var fuse: Float? = null; var tap = 0f                 // a warmed hatcher is in a hurry
}

class StickyFingersGame(seed: Long = System.nanoTime(), playIntro: Boolean = true) : Game {
    private enum class State(val phase: Phase) { INTRO(Phase.INTRO), PLAY(Phase.PLAY), CLEAR(Phase.BETWEEN_WAVES), BOSS0(Phase.BETWEEN_WAVES), BOSS(Phase.BOSS), BOSS2(Phase.BOSS), WON(Phase.WON), OVER(Phase.OVER) }
    private enum class Dir { SLEEP, STIR, WATCH, SETTLE, BITE }
    private class Mouthful(val egg: Egg, var fuse: Float?)
    private enum class BigSt { OFF, BORN, NEST, HELD, FALL, MOUTH }
    private class Big { var st = BigSt.OFF; var t = 0f; var pos = Vec3.ZERO; var v = Vec3.ZERO; var open = 0f } 

    private val rnd = Random(seed)
    private val her = Mom()
    private val hands = listOf(Tracked(Side.LEFT), Tracked(Side.RIGHT))
    private val eggList = ArrayList<Egg>(); private val mouthQ = ArrayList<Mouthful>(); private val big = Big()
    private val events = ArrayList<GameEvent>(); private val timers = ArrayList<Pair<Float, () -> Unit>>()
    private var nextId = 0

    // ── the state of things ──
    private var wave = 0; private var w = WAVES[0]; private var state = State.PLAY
    private var st = 0f; private var st0 = 0f; private var clock = 0f
    private var score = 0; private var combo = 0; private var gas = 0; private var belly = 0
    private var burpT = -1f; private var hics = 0; private var hicT = 0f; private var gurg = 6f
    private var chewT = 0f; private var chewN = 0
    private var flashT = 0f; private var flashA = ""; private var flashB = ""; private var bigText = ""; private var smallText = ""
    private var tut = 0; private var stirs = 0; private var sus = 0f; private var beat = 0f
    private var striking: Head? = null; private var replay = false   // from the bite until she has swallowed, the rules hold their breath
    private var again = false; private var nw = 0; private var clack = 0f; private var rub = 0f
    // the director: asleep → stirring (the warning) → watching → settling → asleep
    private var dSt = Dir.SLEEP; private var dT = 5f; private var dWho: List<Head> = emptyList(); private var dFaked = false; private var dGrace = 0f; private var dTailT = 12f
    // you
    private var head = Vec3(0f, .45f, .4f); private var mouth = head; private var spit = head; private var mdir = Vec3(0f, 0f, -1f)

    /** Best score so far. The app may set it from storage at start and save it when a "best" event arrives. */
    var best = 0
    /** The second nest sits under a cage of ribs ([Cage.ribs]) that clacks when touched. Turn off if the app does not draw it: nobody should be punished by something they cannot see. */
    var ribCage = true
    /** True while the rib cage stands over the nest (second nest only). */
    val cageUp get() = ribCage && wave == 1 && (state == State.PLAY || state == State.CLEAR && nw == 1 && st > 2.4f || state == State.CLEAR && nw == 2 && st < 1.4f)
    /** False in the third nest: there is none, she lays them on herself. */
    val nestVisible get() = wave < 2 || wave == 3
    /** 0 = pinch an egg, 1 = bring it to your mouth, 2 = taught. The app may draw the hairline ring and the trail of light until then. */
    val tutorialStep get() = tut
    /** Where the rules think your mouth is (TABLE space): useful for drawing the teaching trail. */
    val mouthPoint get() = mouth

    init { reset(0); if (playIntro) startIntro() }

    // ── what the app reads ──
    override val eggs: List<EggView> get() = buildList {
        for (e in eggList) { val f = e.fuse; val k = if (f != null) 1 - clamp(f / CFG.FUSE, 0f, 1f) else 0f
            add(EggView(e.id, e.kind, e.st.view.let { if (e.pop > 0 && e.born < 0) EggState.FLYING else it }, if (e.st == Egg.St.MOUTH) mouth else e.pos, e.held?.side,
                wobble = if (f != null) .2f + .8f * k else if (e.kind == EggKind.HATCHER) .05f else 0f, crack = k,
                born = if (e.born >= 0) 0f else if (e.pop > 0) clamp(1 - e.pop / POP, 0f, 1f) else 1f)) }
        if (big.st != BigSt.OFF) add(EggView(BIG_ID, EggKind.BIG, when (big.st) { BigSt.NEST -> EggState.NEST; BigSt.HELD -> EggState.HELD; BigSt.MOUTH -> EggState.IN_MOUTH; else -> EggState.FLYING },
            if (big.st == BigSt.MOUTH) mouth else big.pos, null, 0f, 0f, if (big.st == BigSt.BORN) sm(0f, .35f, big.t) else 1f))
        if (again) add(EggView(AGAIN_ID, EggKind.PLAIN, EggState.NEST, againPos(), null, 0f, 0f, 1f))
    }
    override val mom: MomView get() = MomView(true, her.awake().map { HeadView(it.index, it.st.view, it.lid, it.lookAt, clamp(it.sus, 0f, 1f), it.pan) }, her.heave, her.breath)
    override val hud: HudView get() = HudView(bigText, smallText, score, best, fingers, min(gas, CFG.GAS), CFG.GAS, wave, state.phase)
    override val fingersLeft get() = hands[0].fingers
    override val fingersRight get() = hands[1].fingers
    override fun drainEvents(): List<GameEvent> { val out = events.toList(); events.clear(); return out }
    override fun restart(wave: Int) = reset(wave.coerceIn(0, 3))

    private val fingers get() = hands.sumOf { it.fingers }

    // ── telling the app ──
    private fun fx(name: String, pos: Vec3 = spit, strength: Float = 1f, pan: Float = panOf(pos), side: Side? = null, kind: EggKind? = null) { events += GameEvent(name, pos, pan, strength, side, kind) }
    private val voice: Voice = { name, pos, pan, strength -> events += GameEvent(name, pos, pan, strength) }
    private fun Head.say(name: String, strength: Float = 1f) = fx(name, pos, strength, pan)
    private fun me(name: String, strength: Float = 1f, kind: EggKind? = null) = fx(name, spit, strength, 0f, kind = kind) // your own noises are in the middle of your head
    private fun later(ms: Int, f: () -> Unit) { timers += (clock + ms / 1000f) to f }
    private fun at(t: Float) = st0 < t && st >= t
    private fun rand(a: Float, b: Float) = a + rnd.nextFloat() * (b - a)
    private fun rand(r: ClosedFloatingPointRange<Float>) = rand(r.start, r.endInclusive)
    private fun flash(a: String, b: String = "", t: Float = 1.5f) { flashA = a; flashB = b; flashT = t }
    private fun say(a: String, b: String) { bigText = a; smallText = b }
    private fun snapshot(worth: Int, pos: Vec3) = fx("flash", pos, worth.toFloat()) // the trail cam fires on the moments worth keeping

    private fun status() {
        if (flashT > 0) return say(flashA, flashB)
        when (state) {
            State.WON -> say("🏆 $score", "✋ $fingers · ★ $best · 🤏 ↻")
            State.OVER -> say("✋ 0", "$score · ★ $best · 🤏 ↻")
            State.PLAY, State.BOSS -> { val g3 = min(gas, CFG.GAS); val b = "✋ $fingers    💨 ${"●".repeat(g3)}${"○".repeat(CFG.GAS - g3)}"
                if (stirs < 3 && (dSt == Dir.STIR || dSt == Dir.WATCH)) say("👁 → ✋", "")
                else if (dSt == Dir.WATCH && mouthQ.isNotEmpty()) say("👁 → 🤐", "")
                else if (state == State.BOSS) say(if (big.st == BigSt.HELD) "🥚 → 👄" else "🙌 🥚", b)
                else if (wave == 0 && tut == 0) say("🤏 🥚", "")
                else if (wave == 0 && tut == 1) say("🥚 → 👄", "")
                else say("$score", b) }
            else -> {}
        }
    }

    // ── laying ──
    private fun lay(pop: Boolean = false) {
        w = WAVES[min(wave, 2)]; eggList.clear()
        val kinds = ArrayList<EggKind>(); w.eggs.forEachIndexed { k, n -> repeat(n) { kinds += EggKind.entries[k] } }; kinds.shuffle(rnd)
        val coil = if (wave == 2) Body.coilSlots(kinds.size) else null // the third time there is no nest: she lays them on herself
        kinds.forEachIndexed { i, kind -> val a = i * 2.4f + 1; val r = sqrt(i.toFloat()) * .027f
            val slot = coil?.get(i) ?: (Vec3(cos(a) * r, floorY(r) + CFG.EGG_H, sin(a) * r) + CFG.NEST)
            eggList += Egg(nextId++, kind, i, slot, slot).also { if (pop) it.born = .9f + i * .42f } }
    }

    private fun reset(wv: Int) {
        timers.clear(); again = false; replay = false; striking = null
        for (h in hands) h.reset()
        wave = wv; score = 0; combo = 0; gas = 0; belly = 0; hics = 0; burpT = -1f; mouthQ.clear(); chewT = 0f; chewN = 0; flashT = 0f; tut = 0; stirs = 0; sus = 0f
        st = 0f; st0 = 0f; big.st = BigSt.OFF; dFaked = false; dTailT = 12f; clack = 0f; rub = 0f
        her.show(1, wave >= 2); her.tail.st = Tail.St.REST; for (h in her.heads) { h.set(Mood.SLEEP); h.sus = 0f; h.pos = h.rest; h.vel = Vec3.ZERO }
        if (wave == 3) { eggList.clear(); w = WAVES[2]; state = State.BOSS0; st = 1f; st0 = 1f; dSt = Dir.SLEEP; dT = 99f }
        else { lay(); state = State.PLAY; dSt = Dir.SLEEP; dT = if (wave > 0) 4f else 6f }
        fx("set", CFG.NEST, wave.toFloat()); status()
    }

    // ── the intro: she rises, looks at you, lays the eggs and goes to sleep. About twelve seconds, then it is yours.
    // (The shadow story that plays before it in the original is a film, and the app's to show or not.)
    private fun startIntro() { state = State.INTRO; st = 0f; st0 = 0f; eggList.clear(); dSt = Dir.SLEEP; dT = 99f; her.heads[0].set(Mood.SLEEP); say("", ""); fx("intro", CFG.NEST) }
    private fun introUpd() { val h = her.heads[0]
        if (at(1.2f)) { h.set(Mood.RISE); h.say("wake", 1.6f) }
        if (at(4.4f)) h.say("stare")
        if (at(5.4f)) h.say("flick")
        if (at(6.2f)) { h.set(Mood.LAY); her.heave = 2.4f; fx("heave", CFG.NEST); her.tail.lay(4.3f) }
        if (at(6.6f)) lay(true) // the eggs come out of her tail, one plop at a time
        if (at(8.6f)) { eggList.firstOrNull()?.let { it.fuse = 99f; it.tap = 0f }; fx("peep", CFG.NEST, 3f) } // and one of them is already moving: these are more of her
        if (at(9.6f)) { eggList.firstOrNull()?.fuse = null; h.set(Mood.YAWN); h.say("roar", .3f); later(900) { h.say("sigh") } }
        if (at(10.6f)) say("Sticky Fingers", "")
        if (at(12f)) h.set(Mood.SLEEP)
        if (at(12.8f)) { state = State.PLAY; toSleep(8f) }
    }

    // ── the director ──
    private fun toSleep(t: Float) { dSt = Dir.SLEEP; dT = t; for (h in her.awake()) if (h.st != Mood.SLEEP) h.set(Mood.SLEEP) }
    private fun stir(t: Float, who: List<Head>? = null) {
        if (dSt == Dir.WATCH) { dT = max(dT, 1.1f); return }
        if (dSt == Dir.BITE) return
        if (dSt == Dir.STIR) { dT = min(dT, t); return }
        dSt = Dir.STIR; dT = t; val hs = her.awake(); val r = rnd.nextFloat()
        dWho = who ?: if (hs.size < 2) hs else if (r < .4f) listOf(hs[0]) else if (r < .8f) listOf(hs[1]) else hs
        stirs++; for (h in dWho) { h.set(Mood.STIR); h.say("wake", t) }
    }
    private fun alarm(t: Float) = stir(t, her.awake()) // a noise: all of her wakes, and sooner
    private fun watch() { dSt = Dir.WATCH; dT = rand(w.watch); dGrace = CFG.GRACE; combo = 0; sus = 0f; for (h in dWho) { h.set(Mood.WATCH); h.say("stare") } }
    private fun settle() { dSt = Dir.SETTLE; dT = .6f; for (h in her.awake()) if (h.st != Mood.SLEEP) { h.set(Mood.SETTLE); h.say("sigh") } }
    private fun direct(dt: Float) {
        if (dSt == Dir.BITE) return
        if (state == State.PLAY && wave == 0 && tut < 2 && dSt == Dir.SLEEP) return // the first nest: she does not wake until you have eaten one
        dT -= dt; if (dT > 0) return
        when (dSt) {
            Dir.SLEEP -> stir(w.stir)
            Dir.STIR -> watch()
            Dir.WATCH -> settle()
            else -> { val fake = !dFaked && rnd.nextFloat() < w.fake; dFaked = fake; toSleep(if (fake) rand(.9f, 1.4f) else rand(w.sleep)) } // now and then she dozes off only to look again
        }
    }

    /** She does not see a hand, she sees a hand MOVE: how far it has drifted from where it froze, and how fast it is going. */
    private fun judge(dt: Float) {
        if (dSt != Dir.WATCH || striking != null) { sus = max(0f, sus - dt * 3); for (h in her.heads) h.sus = sus; return }
        dGrace -= dt; var worst = 0f; var wh: Tracked? = null
        for (hd in hands) {
            if (!hd.on || !hd.seen || hd.calm > 0 || hd.tip.z > CFG.LINE) { hd.anchored = false; continue } // out of her sight, on your side of the tape, or only just found again by the headset: not judged
            if (!hd.anchored || dGrace > 0) { hd.anchored = true; hd.anchor = hd.smooth }
            val drift = hd.smooth.dist(hd.anchor); hd.anchor = lerp(hd.anchor, hd.smooth, ease(dt, .35f)) // the spot it froze on creeps after it: slower than a centimetre a second goes unseen
            val s = if (dGrace > 0) 0f else max(drift / CFG.SHIFT, hd.speed / CFG.SPEED) * (if (wave == 0 && stirs <= 1) .55f else 1f) // the first time she looks, she is kind
            if (s > worst) { worst = s; wh = hd }
        }
        sus = if (worst > sus) worst else lerp(sus, worst, ease(dt, 4f))
        for (h in her.heads) { h.sus = if (h.st == Mood.WATCH) sus else 0f; wh?.let { h.susAt = it.tip } }
        if (worst >= 1 && wh != null) caught(wh)
    }

    private fun caught(hd: Tracked) {
        val h = her.awake().filter { it.st == Mood.WATCH }.minByOrNull { it.pos.dist(hd.tip) } ?: return
        val k = hd.nextFinger() ?: return
        striking = h; dSt = Dir.BITE; combo = 0; holding(hd)?.let { drop(it, hd) }; if (big.st == BigSt.HELD) bigDrop()
        h.strike(hd, voice, onBite = {
            hd.off[k] = true; replay = true
            fx("finger", h.biteAt, k.toFloat(), side = hd.side); fx("blood", h.biteAt, 1f, side = hd.side); snapshot(if (fingers <= 1) 9 else 5, h.biteAt)
            for (i in 0 until 9) later(400 + i * 330) { me("heart") }
            flash("✋ $fingers", "🩸", 2.2f)
        }, onDone = {
            striking = null; replay = false
            for (x in hands) { x.calm = .6f; x.anchored = false } // where your hands are after that is not a movement they made
            if (fingers == 0) { state = State.OVER; st = 0f; st0 = 0f; flashT = 0f; for (x in her.awake()) x.set(Mood.YAWN)
                later(2600) { if (state == State.OVER) for (x in her.awake()) x.set(Mood.SLEEP) }; newBest(); dSt = Dir.SLEEP; dT = 99f; me("over") }
            else { dSt = Dir.WATCH; dWho = listOf(h); dT = .8f; dGrace = .6f; h.set(Mood.WATCH) }
        })
    }
    private fun newBest() { if (score > best) { best = score; fx("best", CFG.NEST, score.toFloat()) } }

    // ── eggs in hands ──
    private fun holding(hd: Tracked) = eggList.firstOrNull { it.held === hd }
    private fun drop(e: Egg, hd: Tracked?) { e.held = null; e.open = 0f; e.st = Egg.St.FALL; e.v = (hd?.vel ?: Vec3.ZERO).clampLen(1f) * .4f; e.soft = e.pos.z > CFG.LINE } // on your side of the tape you put it down; over there it falls
    private fun eat(e: Egg) {
        e.done = true; e.held = null; e.st = Egg.St.MOUTH; mouthQ += Mouthful(e, e.fuse); if (mouthQ.size == 1) { chewT = 0f; chewN = 0 }
        me("pop", kind = e.kind) // in it goes
        if (tut < 2) { tut = 2; if (wave == 0 && state == State.PLAY) dT = min(dT, 2.4f) }
    }
    private fun hatchling(p: Vec3) { fx("hatchling", p); fx("peep", p, 4f) } // mostly eye, and back to mother on the double
    private fun hatch(e: Egg) { e.done = true; e.held = null; e.st = Egg.St.HATCHED; fx("crack", e.pos); fx("shards", e.pos, 12f, kind = e.kind); hatchling(e.pos); alarm(.4f); flash("🐣", "👂") }

    private fun handsEggs(dt: Float) {
        for (hd in hands) {
            hd.atMouth = hd.gone < 2 && min(hd.tip.dist(mouth), hd.palm.dist(mouth)) < CFG.COVER // a hand at your mouth is at the edge of what the headset sees: where it was last seen is where it is
            val e = holding(hd)
            if (e != null && !hd.seen && hd.gone > .12f) { // lost on the way to your mouth: you meant to eat it. Lost over the nest: it goes back, quietly
                if (hd.tip.dist(mouth) < CFG.LOST || hd.tip.z > CFG.LINE - .04f) { if (mouthQ.size < CFG.STUFF) eat(e) } else if (!hd.on) { e.held = null; e.st = Egg.St.HOME }
                continue }
            if (!hd.on) continue
            val grip = hd.grip
            if (hd.down && e == null && big.st != BigSt.HELD) { // one pinch, one egg: the nearest
                val pickd = eggList.filter { !it.done && it.held == null && it.born < 0 && it.st != Egg.St.FALL && it.pos.dist(grip) < CFG.GRAB }.minByOrNull { it.pos.dist(grip) }
                if (pickd != null) { pickd.held = hd; pickd.st = Egg.St.HELD; pickd.open = 0f; fx("pick", grip, side = hd.side, kind = pickd.kind)
                    if (pickd.kind == EggKind.HATCHER && pickd.fuse == null) pickd.fuse = CFG.FUSE // you warmed it
                    if (tut < 1) tut = 1 }
                continue }
            if (e == null) continue
            e.pos = grip
            if (grip.dist(mouth) < CFG.MOUTH) { if (mouthQ.size < CFG.STUFF) eat(e) else flash("👄 ⏳", "", .8f) }
            else if (!hd.pinch) { e.open += dt; if (e.open > .12f) { if (grip.dist(mouth) < CFG.TOSS && mouthQ.size < CFG.STUFF) eat(e) else drop(e, hd) } }
            else e.open = 0f
        }
    }

    private fun eggsUpd(dt: Float) {
        for (e in eggList) {
            if (e.born >= 0) { e.born -= dt; if (e.born < 0) { e.pop = POP; e.pos = her.tail.end; fx("lay", e.slot, kind = e.kind) }; continue }
            if (e.pop > 0 && e.st != Egg.St.NEST) e.pop = 0f // picked up on its way in
            if (e.pop > 0) { // squeezed out of the end of her tail, then a small hop to its place
                e.pop -= dt; val k = clamp(1 - e.pop / POP, 0f, 1f); val out = her.tail.end + her.tail.dir * (-.024f + sm(0f, .55f, k) * .032f)
                if (k < .55f) { e.pos = out; if (k > .48f && !e.squelched) { e.squelched = true; fx("squelch", out) } }
                else { val dk = sm(.55f, 1f, k); e.pos = lerp(out, e.slot, dk * dk).up(sin(dk * PI.toFloat()) * .012f) }
                if (e.pop <= 0 && e.st == Egg.St.NEST) { e.pos = e.slot; fx("plop", e.slot, kind = e.kind) } }
            if (e.done) continue
            if (e.st == Egg.St.FALL) {
                e.v = e.v.up(-4 * dt); e.pos += e.v * dt; val r = hypot(e.pos.x - CFG.NEST.x, e.pos.z - CFG.NEST.z); val inNest = r < .118f; val floor = if (inNest) floorY(r) + CFG.EGG_H else CFG.EGG_H
                if (e.pos.y < floor) { e.pos = Vec3(e.pos.x, floor, e.pos.z)
                    if (inNest) { e.st = Egg.St.HOME; fx("putBack", e.pos) }
                    else if (e.soft || abs(e.v.y) < .55f) { e.st = Egg.St.TABLE; e.v = Vec3.ZERO; fx("putBack", e.pos) }
                    else { e.done = true; e.st = Egg.St.SPLAT; fx("splat", e.pos, kind = e.kind); alarm(.6f); flash("🍳", "👂") } } // an egg and a table
            } else if (e.st == Egg.St.HOME) { e.pos = lerp(e.pos, e.slot, ease(dt, 10f)); if (e.pos.dist(e.slot) < .002f) { e.pos = e.slot; e.st = Egg.St.NEST } }
            e.fuse?.let { f -> val left = f - dt; e.fuse = left; val k = 1 - clamp(left / CFG.FUSE, 0f, 1f) // you warmed it. Now it is in a hurry
                e.tap -= dt; if (e.tap < 0) { e.tap = lerp(.5f, .09f, k); fx("tap", e.pos, k) }
                if (left <= 0) hatch(e) }
        }
    }

    // ── your mouth ──
    private fun puff(n: Int, size: Float) = fx("puff", spit + mdir * .12f, size * n)
    private fun crunchFx(kind: EggKind, stuffed: Boolean, bigBite: Boolean = false) { me("crunch", if (bigBite) 1.5f else if (stuffed) .8f else 1f, kind); fx("shards", spit, (5 + (if (stuffed) 3 else 0) + (if (bigBite) 5 else 0)).toFloat(), 0f, kind = kind) } // shell and yolk leave by the way they came in
    private fun chew(dt: Float) {
        val m = mouthQ.firstOrNull() ?: return; val kind = m.egg.kind; val n = if (kind == EggKind.GOLD) 4 else 3; val stuffed = mouthQ.size > 1
        m.fuse?.let { f -> m.fuse = f - dt; if (f - dt <= 0) { // you held it in your mouth too long
            mouthQ.removeAt(0); m.egg.st = Egg.St.HATCHED; chewT = 0f; chewN = 0; combo = 0; me("crack"); me("yelp"); fx("blood", spit, 1f); fx("shards", spit, 8f, 0f, kind = kind)
            hatchling(spit + mdir * .12f); alarm(.4f); flash("🐣 👅", "🩸", 2f); return } }
        if (dSt == Dir.WATCH) return // she would hear it. The mouthful waits
        chewT += dt * (if (stuffed) 1.25f else 1f)
        if (chewN < n) { if (chewT > chewN * CFG.CHEW) { chewN++; crunchFx(kind, stuffed); if (chewN > 1) me("squelch")
            if (kind == EggKind.HATCHER && chewN == 1) { me("peep", 1f); flash("🐣", "", 1.2f) }
            if (kind == EggKind.ROTTEN) retch() } }
        else if (chewT > (n - 1) * CFG.CHEW + CFG.GULP) { mouthQ.removeAt(0); m.egg.st = Egg.St.EATEN; chewT = 0f; chewN = 0; swallow(kind) }
    }
    private fun retch() { // a bad one: up it comes, and everything else in your mouth with it. The greed you had built is gone too
        for (m in mouthQ) m.egg.st = Egg.St.EATEN; mouthQ.clear(); chewT = 0f; chewN = 0; combo = 0; gas = 0; burpT = -1f; me("retch"); alarm(.45f); flash("🤢", "🤮", 2.2f)
        later(400) { fx("spew", spit, 1f, 0f, kind = EggKind.ROTTEN) }
    }
    private fun swallow(kind: EggKind) {
        belly++; combo++; val pts = kind.points * combo; score += pts; gas += kind.gas; me("gulp", kind = kind)
        if (combo > 1) me("combo", combo.toFloat()); if (kind == EggKind.GOLD) me("bling")
        flash("+$pts", if (combo > 1) "×$combo" else if (kind == EggKind.GOLD) "✨" else if (kind == EggKind.HATCHER) "🐣" else "🥚 $score", 1.1f)
        if (gas >= CFG.GAS && burpT < 0) { burpT = CFG.WARN; me("rumble", CFG.WARN) } // three eggs down: here it comes
        else if (rnd.nextFloat() < .4f) later(380) { if (state == State.PLAY && burpT < 0) { me("burp", .1f + min(belly, 20) * .012f); puff(2, .05f) } } // a small one. She sleeps through those
        else if (rnd.nextFloat() < .5f) later(260) { me("smack") }
    }
    private fun burps(dt: Float) {
        if (burpT > 0) { flash("💨 → 🤭", "", .2f); burpT -= dt
            if (burpT <= 0) { burpT = -1f; gas = 0
                if (hands.any { it.atMouth }) { me("stifled"); score += 2; hics = 3; hicT = .8f; flash("🤭 +2", "", 1.8f) } // into your hand
                else { me("burp", clamp(.55f + belly * .025f, .55f, 1f)); puff(6, .09f); alarm(.5f); flash("💨", "👂", 1.8f) } } } // the fuller you are, the bigger it is
        if (hics > 0) { hicT -= dt; if (hicT < 0) { hics--; hicT = rand(.9f, 1.3f); me("hic") // each hiccup costs a little of her sleep
            if (dSt == Dir.SLEEP) { dT = max(.3f, dT - .6f); her.awake().firstOrNull()?.let { it.say("grumble"); it.vel = it.vel.up(.25f) } } } }
        if (gas >= CFG.GAS - 1 && burpT < 0) { gurg -= dt; if (gurg < 0) { gurg = rand(4f, 7f); me("gurgle", .8f) } }
    }

    private fun tails(dt: Float) { val tl = her.tail; val every = w.tail
        if (every != null && dSt == Dir.SLEEP && dT > 1.7f && tl.st == Tail.St.REST) { dTailT -= dt; if (dTailT < 0) { dTailT = rand(every); tl.sweep(voice) } } // only in her sleep, and never just before she wakes
        for (hd in hands) if (hd.on && !tl.hit[hd.i] && tl.hits(hd.tip)) { tl.hit[hd.i] = true; fx("thwack", hd.tip, side = hd.side)
            holding(hd)?.let { drop(it, null); it.v = Vec3(rand(-.5f, .5f), .9f, .5f); it.soft = false }; bigDrop(); alarm(.55f); flash("🐍 → 🙌", "", 1.8f) }
    }

    /** The things around the nest that make a noise when you are careless: the rib cage in the second nest, her own coils in the third. */
    private fun touchy(dt: Float) { clack -= dt; rub -= dt
        if (cageUp && state == State.PLAY && clack < 0) for (e in eggList) { val hd = e.held ?: continue; if (e.done) continue
            if (Cage.touches(e.pos, .0205f)) { drop(e, hd); e.v = Vec3(0f, -.2f, 0f); clack = .8f; fx("thwack", hd.tip, side = hd.side); alarm(.5f); flash("🦴", "👂", 1.4f); break } }
        if (state != State.PLAY || dSt != Dir.SLEEP || replay) return
        if (cageUp && clack < 0) for (hd in hands) { if (!hd.on) continue
            val p = listOf(hd.tip, hd.thumb).firstOrNull { Cage.touches(it, .0161f) } ?: continue // brush a rib and the whole cage clacks
            clack = 1.3f; fx("thwack", p, side = hd.side); alarm(.55f); flash("🦴", "👂", 1.4f); return }
        if (wave == 2 && rub < 0) for (hd in hands) { if (!hd.on || hd.speed < .14f) continue // reach gently and she sleeps on. Grab roughly on her and she feels it
            for (i in 0 until Body.N step 3) { val reach = Body.r[i] + .012f; if (Body.c[i].dist(hd.tip) < reach) { rub = 1.6f; fx("grumble", hd.tip, side = hd.side); alarm(.6f); flash("🐍", "👂", 1.4f); return } } }
    }

    // ── the big one: it takes both hands ──
    private val bigHome get() = Vec3(0f, floorY(0f) + .064f, 0f) + CFG.NEST
    private fun bigDrop() { if (big.st != BigSt.HELD) return; big.st = BigSt.FALL; big.v = Vec3.ZERO; big.open = 0f }
    private fun bigUpd(dt: Float) { val b = big; if (b.st == BigSt.OFF || b.st == BigSt.MOUTH) return; b.t += dt
        if (b.st == BigSt.BORN) { val k = sm(0f, .9f, b.t); b.pos = lerp(her.tail.end, bigHome, k).up(sin(k * PI.toFloat()) * .09f); if (b.t > .95f) { b.st = BigSt.NEST; b.pos = bigHome; fx("thwack", b.pos) }; return } // out of the end of her tail, squeezed, and over into the nest
        val both = hands.all { it.on && it.pinch }; val mid = (hands[0].grip + hands[1].grip) * .5f
        when (b.st) {
            BigSt.NEST -> if (state == State.BOSS && both && hands.all { it.tip.dist(b.pos) < .13f }) { b.st = BigSt.HELD; b.open = 0f; fx("pick", b.pos, kind = EggKind.BIG); snapshot(6, b.pos) }
            BigSt.HELD -> { b.pos = mid.up(-.02f)
                val lostNear = hands.any { !it.seen && it.gone > .12f } && mid.dist(mouth) < .32f // both hands at your mouth: the headset will lose one of them. You meant it
                if (mid.dist(mouth) < .2f || lostNear) { b.st = BigSt.MOUTH; state = State.BOSS2; st = 0f; st0 = 0f; dSt = Dir.SLEEP; dT = 99f; me("pop", kind = EggKind.BIG); flashT = 0f; return }
                if (!both) { b.open += dt; if (b.open > (if (hands.any { !it.seen }) .6f else .2f)) bigDrop() } else b.open = 0f }
            BigSt.FALL -> { b.v = b.v.up(-4 * dt); val p = b.pos + b.v * dt; val k = ease(dt, 6f); b.pos = Vec3(lerp(p.x, bigHome.x, k), p.y, lerp(p.z, bigHome.z, k))
                if (b.pos.y < bigHome.y) { b.pos = Vec3(b.pos.x, bigHome.y, b.pos.z); b.st = BigSt.NEST; fx("thwack", b.pos); alarm(.6f); flash("🥚", "👂", 1.6f) } }
            else -> {}
        }
    }

    // ── a level up: a fanfare, the nest throws up gold ──
    private fun againPos() = Vec3(0f, floorY(0f) + CFG.EGG_H + abs(sin(st * 2.2f)) * .005f, 0f) + CFG.NEST

    // ── what happens between the eating ──
    private fun flow(dt: Float) {
        when (state) {
            State.PLAY -> if (mouthQ.isEmpty() && burpT < 0 && striking == null && eggList.isNotEmpty() && eggList.all { it.done || it.kind == EggKind.ROTTEN }) { // the bad ones may stay
                state = State.CLEAR; st = 0f; st0 = 0f; nw = wave + 1; me("clear"); settle(); fx("levelUp", CFG.NEST.up(.08f), nw.toFloat()) }
            State.CLEAR -> { val next = WAVES[min(nw, 2)]
                if (at(.05f)) flash("✓ $score", "✋ $fingers", 1.5f)
                if (at(.8f)) toSleep(99f)
                if (at(1f)) { fx("set", CFG.NEST, nw.toFloat()); if (nw < 3) { her.tail.sweep(voice); later(900) { fx("thwack", CFG.NEST) } } } // the scene change, in the dark: her tail drags the old set away
                if (nw < 3) {
                    if (at(5f)) { eggList.clear(); her.heave = 1.8f; fx("heave", CFG.NEST); her.tail.lay(1.6f + next.eggCount * .42f); flash("🥚 🥚 🥚", "", 2.2f) } // she lays more in her sleep. You can hear every one
                    if (at(5.6f)) { wave = nw; lay(true)
                        if (wave == 2) { her.show(1, true); val h = her.heads[1]; h.pos = h.root; h.vel = Vec3.ZERO; h.set(Mood.RISE); fx("heave", h.pos); fx("secondHead", h.pos) // the second head grows out of the heap
                            later(250) { h.say("squelch") }; later(700) { h.say("squelch") }; later(1600) { h.set(Mood.ROAR); h.say("roar", .8f) }; flash("🐍 🐍", "", 2.6f) } }
                    if (nw == 2 && at(8f)) { her.heads[1].set(Mood.SETTLE); her.heads[1].say("sigh") }
                    if (at(7.3f + next.eggCount * .42f)) { state = State.PLAY; toSleep(4f); dTailT = rand(6f, 9f) }
                } else if (at(4.8f)) { state = State.BOSS0; st = 1f; st0 = 1f; eggList.clear() } }
            State.BOSS0 -> { // the third wave goes properly wrong
                if (at(1.2f)) { her.show(1, true); for (h in her.heads) { h.set(Mood.ROAR); h.say("roar", if (h.side < 0) 1f else .8f) }; flash("👁 👁 👁", "", 2f) }
                if (at(2.7f)) { for (h in her.heads) h.set(Mood.STIR); her.heave = 2f; fx("heave", CFG.NEST); her.tail.lay(2.2f) }
                if (at(3.5f)) { big.st = BigSt.BORN; big.t = 0f; big.pos = her.tail.end; fx("plop", big.pos, kind = EggKind.BIG); later(130) { fx("plop", big.pos, kind = EggKind.BIG) }; flash("🙌 🥚", "", 2.4f) }
                if (at(4.3f)) for (h in her.heads) { h.set(Mood.SETTLE); h.say("sigh") }
                if (at(5f)) { state = State.BOSS; wave = 3; w = WAVES[2]; toSleep(6f); dTailT = rand(7f, 10f) } }
            State.BOSS2 -> { val hs = her.awake() // the finale, from your own seat
                for (i in 0 until 7) if (at(.05f + i * .3f)) crunchFx(EggKind.BIG, stuffed = true, bigBite = true) // seven bites. She wakes on the fourth and there is nothing she can do
                if (at(1f)) for (h in hs) { h.set(Mood.STIR); h.say("wake", 1.2f) }
                if (at(2.1f)) { me("gulp", 2f, EggKind.BIG); big.st = BigSt.OFF }
                if (at(2.3f)) for (h in hs) { h.loomD = .72f; h.loomJ = .04f; h.set(Mood.LOOM); h.say("stare") } // both heads up, high, and their eyes find yours
                if (st > 2.3f && st < 9.2f) for (h in hs) { val lag = if (h.side > 0) 1.1f else 0f; val u1 = sm(2.8f + lag, 6.4f + lag, st); val u2 = sm(6.4f + lag * .4f, 8.6f, st)
                    h.loomD = lerp(.72f, .44f, u1) - .14f * u2; h.loomJ = lerp(.04f, .3f, u1) + .4f * u2
                    if (st > 8.75f) { val k = sm(8.75f, 9.12f, st); h.loomD = lerp(h.loomD, if (h.side < 0) .17f else .26f, k); h.loomJ = lerp(h.loomJ, 1.1f, k) } } // slowly closer, mouths opening, and then the lunge
                if (at(3.2f)) me("rumble", 2.2f); if (at(4.4f)) for (h in hs) h.say("flick"); if (at(5.6f)) her.heads[0].say("stare"); if (at(6.5f)) for (h in hs) h.say("flick")
                if (at(7.4f)) me("rumble", 1.6f); if (at(7.9f)) her.heads[1].say("stare"); if (at(8.75f)) for (h in hs) h.say("screech")
                if (st > 2.3f && st < 8.5f) { beat -= dt; if (beat < 0) { beat = lerp(.95f, .3f, sm(2.3f, 8.3f, st)); me("heart") } } // your heart, faster and faster, and then nothing: the silence before
                if (at(9.2f)) { later(260) { snapshot(10, Vec3(0f, .2f, -.32f)) }; me("megaBurp", 2.9f); for (h in hs) h.set(Mood.BLOWN); flash("💨 💨 💨", "", 3f) } // and the burp saves you
                if (st > 9.2f && st < 12f && rnd.nextFloat() < dt * 16) puff(1, .1f)
                if (at(12f)) { for (h in hs) { h.set(Mood.DAZED); h.say("whimper") }; later(350) { fx("thwack", CFG.NEST) } }
                if (at(13.6f)) { score += EggKind.BIG.points + fingers * 5; newBest(); state = State.WON; st = 0f; st0 = 0f; flashT = 0f; me("clear") } }
            State.WON, State.OVER -> { // the end: the trail cam prints its best frame, and one new egg turns up. Take it to go again
                if (at(2.2f)) fx("print", CFG.NEST)
                if (at(3.2f)) { again = true; fx("plop", againPos()) }
                if (again && hands.any { it.down && it.grip.dist(againPos()) < .07f }) reset(0) }
            State.INTRO, State.BOSS -> {}
        }
    }

    override fun update(frame: Frame) {
        val dt = frame.dt.coerceIn(0f, .1f); if (dt <= 0f) return
        clock += dt
        head = frame.head; val look = frame.headForward.norm()
        mouth = (head + look * .03f).up(-.075f); val flat = Vec3(look.x, 0f, look.z).norm()
        spit = (mouth + flat * .1f).up(-.04f); mdir = Vec3(flat.x, .16f, flat.z).norm() // what leaves your mouth leaves it forward and down onto the table, not up into your eyes
        hands[0].feed(frame.left, dt); hands[1].feed(frame.right, dt)
        if (timers.isNotEmpty()) { val due = timers.filter { it.first <= clock }; timers.removeAll(due); for (d in due) d.second() }
        st0 = st; st += dt; flashT -= dt
        touchy(dt)
        if ((state == State.PLAY || state == State.BOSS) && !replay) { direct(dt); judge(dt); handsEggs(dt); chew(dt); burps(dt); tails(dt) }
        if (state == State.INTRO) introUpd()
        bigUpd(dt); eggsUpd(dt); flow(dt)
        if (dSt == Dir.WATCH && (state == State.PLAY || state == State.BOSS) && (mouthQ.isNotEmpty() || hands.any { holding(it) != null } || big.st == BigSt.HELD)) { beat -= dt; if (beat < 0) { beat = .78f - .25f * clamp(sus, 0f, 1f); me("heart") } } // your own, when she is looking and your hands are full
        her.snore = dSt == Dir.SLEEP && (state != State.INTRO || st > 12) && state != State.OVER && state != State.WON && state != State.BOSS2
        her.update(dt, clock, head, rnd, voice); status()
    }

    // ── for the tests ──
    internal val watching get() = dSt == Dir.WATCH
    internal val asleepFor get() = if (dSt == Dir.SLEEP) dT else 0f
    internal val mouthful get() = mouthQ.size
    internal val burpComing get() = burpT > 0

    companion object { const val BIG_ID = 9999; const val AGAIN_ID = -1; private const val POP = .85f }
}
