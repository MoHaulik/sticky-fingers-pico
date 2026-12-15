package com.nxtwebxr.stickyfingers.scene

import android.content.Context
import android.util.Log
import com.nxtwebxr.stickyfingers.audio.Sfx
import com.nxtwebxr.stickyfingers.demo.DemoGame
import com.nxtwebxr.stickyfingers.game.*
import com.nxtwebxr.stickyfingers.gfx.*
import com.nxtwebxr.stickyfingers.input.Space
import com.nxtwebxr.stickyfingers.input.Tracking
import com.pico.spatial.core.ecs.DirectionalLightComponent
import com.pico.spatial.core.ecs.DynamicShadowComponent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.PointLightComponent
import kotlinx.coroutines.yield

/** How bright things are. The only numbers here not taken from the original: tune on the headset. */
object Look {
    const val SUN = 1400f           // the key light: from over your left shoulder, down onto the table. It throws the shadows that sit her on your real table
    const val LAMP = 2200f          // a warm light low over the nest, so the eggs glint
    const val LAMP_RADIUS = 1.2f
    const val SUN_COLOR = 0xfff4e4; const val LAMP_COLOR = 0xffd9a8
    /** A sheet on the table top that draws nothing but the shadows falling on it (DynamicShadowComponent.shadowOnly). Off by default: the system's ground shadows
     *  (Kit.GROUND_SHADOWS) do this job in passthrough. Turn on if no shadow lands on the real table; turn back off if it shows as a white sheet. */
    const val SHADOW_CATCHER = false
}

/**
 * The whole scene and the loop that runs it. Each frame: read the headset (head, both hands), put it into TABLE space,
 * hand it to the rules ([Game.update]), then draw what the rules say and play what they announce. Nothing here decides a rule.
 */
class World(private val ctx: Context, val root: Node) {
    val space = Space(); val tracking = Tracking()
    val table = Kit.group(root, "table")
    private lateinit var nest: NestView; private lateinit var eggs: EggsView; private lateinit var mother: MotherView; private lateinit var fx: FxView; private lateinit var hands: HandsView; private lateinit var sfx: Sfx
    lateinit var game: Game; private set
    private val real get() = game as? StickyFingersGame
    private val prefs = ctx.getSharedPreferences("stickyfingers", Context.MODE_PRIVATE)
    var ready = false; private set
    var hudEntity: Node? = null

    // what the panel shows
    @Volatile var hud: HudView = HudView("", "", 0, 0, 10, 0, CFG.GAS, 0, Phase.INTRO); private set
    @Volatile var hint: String = "…"; private set

    private var time = 0f; private var settle = 0f; private var waitHead = 0f; private var forwardSign = 1f; private var handsChecked = false; private var manual = false; private var planeT = 0f; private var firstPinch = false
    private var bothT = 0f; private var bothArmed = true; private var lastPhase = Phase.INTRO; private val wasPinch = BooleanArray(2)
    private var mouth = V(0f, .4f, .35f); private var spit = mouth; private var mdir = V(0f, 0f, -1f)
    val slateAt = V(.31f, .2f, -.2f)

    /** Build everything. Heavy (textures are painted, meshes sculpted), so it gives the frame back between the parts. */
    suspend fun build(useDemo: Boolean) {
        val t0 = System.nanoTime()
        game = if (useDemo) DemoGame() else StickyFingersGame(System.nanoTime(), playIntro = true).also { it.best = prefs.getInt("best", 0) }
        lights(); yield()
        nest = NestView(ctx, table); yield()
        eggs = EggsView(table); yield()
        mother = MotherView(table); yield()
        fx = FxView(table); hands = HandsView(table); yield()
        sfx = Sfx(ctx, table); sfx.load(); yield()
        hudEntity?.let { table.e.addChild(it.e); it.pos(slateAt).rot(Q.euler(-.34f, -.45f, 0f)) }
        tracking.start()
        table.show(false) // nothing is shown until we know where your table is
        ready = true
        Log.i(TAG, "scene built in ${(System.nanoTime() - t0) / 1_000_000} ms; rules: ${game.javaClass.simpleName}")
    }

    private fun lights() {
        soft("sun") { val e = Kit.group(table, "sun"); val d = V(.35f, -1f, -.3f).norm(); e.rot(Q.look(d * -1f)) // light leaves along the entity's -Z
            val l = DirectionalLightComponent(rgb(Look.SUN_COLOR), Look.SUN, true); l.castsShadowEnabled = true; e.e.components.set(l) }
        soft("lamp") { val e = Kit.group(table, "lamp").pos(V(-.1f, .42f, .05f)); e.e.components.set(PointLightComponent(rgb(Look.LAMP_COLOR), Look.LAMP, Look.LAMP_RADIUS)) }
        // your real table catches her shadow: a sheet that draws nothing but the shadows that fall on it
        if (Look.SHADOW_CATCHER) soft("shadow catcher") { val n = Kit.node(Geo.quad(1.5f, 1.3f).mesh("tableShadow"), Kit.pbr(0xffffff, rough = 1f), table, "tableShadow", shadow = false).pos(V(0f, .0004f, -.2f))
            val s = DynamicShadowComponent(false, true, true); s.castsShadowEnabled = false; s.receivesShadowEnabled = true; s.shadowOnlyEnabled = true; n.e.components.set(s) }
    }

    // ── where your table is ──
    private fun placeFromHead() {
        var f = tracking.headForwardFlat() * forwardSign
        val seen = listOf(tracking.left, tracking.right).filter { it.on }
        if (seen.isNotEmpty() && !handsChecked) { // your hands are in front of you: if the headset's "forward" points the other way, believe the hands
            var c = V.ZERO; for (h in seen) c += h.palm; c *= (1f / seen.size); val rel = c - tracking.head
            if (V(rel.x, 0f, rel.z).dot(f) < -.05f) { forwardSign = -forwardSign; f *= -1f; Log.i(TAG, "head forward flipped to agree with the hands") }; handsChecked = true }
        var origin = tracking.head + f * .21f; origin = V(origin.x, tracking.head.y - .45f, origin.z) // table top about 45 cm below a seated eye, nest about 35 cm in front
        tracking.tableHeight(space, origin, tracking.head.y)?.let { origin = V(origin.x, it, origin.z); Log.i(TAG, "table plane found at y=$it") }
        place(origin, space.yawFor(f))
    }
    private fun place(origin: V, yaw: Float) { space.place(origin, yaw); table.pos(origin).rot(space.rotation).show(true); for (h in listOf(tracking.left, tracking.right)) h.on = false; Log.i(TAG, "table placed at $origin yaw=$yaw") }

    private fun calibrate(dt: Float): Boolean {
        if (!tracking.headSeen) { waitHead += dt; hint = "👀"; if (waitHead < 4f) return false } // no head pose after four seconds: place it where a seated player usually is, rather than show nothing
        if (!space.placed) { settle += dt; hint = "🪑"; if (settle < .7f) return false; placeFromHead(); hint = ""; return false }
        val l = tracking.left; val r = tracking.right
        if (!handsChecked && (l.on || r.on)) { handsChecked = true; val ht = space.table(tracking.head); val p = if (l.on) l.palm else r.palm
            if (p.z - ht.z > .1f && !manual) { forwardSign = -forwardSign; Log.i(TAG, "hands are behind the table: turning it round"); placeFromHead(); return false } }
        // the headset may find the real table top a moment later: take its height until you have started playing
        if (!manual && !firstPinch) { planeT -= dt; if (planeT < 0) { planeT = 1f; val y = tracking.tableHeight(space, space.origin, tracking.head.y); if (y != null && kotlin.math.abs(y - space.origin.y) > .008f) place(V(space.origin.x, y, space.origin.z), space.yaw) } }
        // a long pinch with both hands on your side of the tape puts the table where your hands are
        val held = game.eggs.any { it.state == EggState.HELD }; val phase = game.hud.phase
        val both = l.on && r.on && l.pinching && r.pinching && !held && phase != Phase.BOSS && ((l.grip.z > CFG.LINE - .02f && r.grip.z > CFG.LINE - .02f) || phase == Phase.WON || phase == Phase.OVER) && l.grip.dist(r.grip) < .5f
        if (!both) { bothT = 0f; bothArmed = true } else if (bothArmed) { bothT += dt; hint = if (bothT > .4f) "🤏 🪑 🤏" else hint
            if (bothT > 1.5f) { bothArmed = false; bothT = 0f; manual = true; val mid = (l.grip + r.grip) * .5f; val low = minOf(l.grip.y, r.grip.y) - .012f
                val o = space.origin + space.rotation.rot(V(mid.x, low, mid.z)); place(o, space.yawFor(tracking.headForwardFlat() * forwardSign)); sfx.cue("plop", V.ZERO); hint = ""; return false } }
        else hint = ""
        if (bothT <= .4f) hint = ""
        return true
    }

    fun tick(dt: Float) {
        if (!ready) return
        space.refresh(root.e, dt); tracking.poll(dt, space)
        if (!calibrate(dt)) { sfx.update(dt, 0f, V.ZERO, 0f, V.ZERO, .16f); return }
        time += dt
        val l = tracking.left; val r = tracking.right; if (l.pinching || r.pinching) firstPinch = true
        val head = space.table(tracking.head); val fwd = space.tableDir(tracking.headForward() * forwardSign).norm(V(0f, 0f, -1f))
        game.update(Frame(dt, time, head, fwd, l.toGame(), r.toGame()))

        // your mouth: what leaves it leaves it forward and down onto the table, not up into your eyes
        mouth = real?.mouthPoint ?: (head + fwd * .03f).up(-.075f); val flat = V(fwd.x, 0f, fwd.z).norm(V(0f, 0f, -1f)); spit = (mouth + flat * .1f).up(-.04f); mdir = V(flat.x, .16f, flat.z).norm()

        val mom = game.mom; val hv = game.hud; val list = game.eggs
        for (ev in game.drainEvents()) event(ev, head)
        if ((lastPhase == Phase.WON || lastPhase == Phase.OVER) && hv.phase != lastPhase) fx.clearBits() // a new game: the table is wiped
        lastPhase = hv.phase

        val g = real; nest.update(dt, g?.nestVisible ?: true, g?.cageUp ?: false)
        eggs.update(dt, list); mother.update(dt, mom, head, hv.phase)
        val asleep = mom.heads.all { it.state == HeadState.SLEEP }
        fx.update(dt, head, mouth, list, hv.phase == Phase.PLAY && hv.wave == 0 && (g?.tutorialStep ?: 2) < 2 && asleep, list.firstOrNull { it.id == StickyFingersGame.AGAIN_ID })
        hands.update(listOf(l, r), intArrayOf(game.fingersLeft, game.fingersRight))

        // her growl rises with her suspicion; the flies on a bad egg get louder the nearer your hand
        val sus = mom.heads.maxByOrNull { it.suspicion }; var buzz = 0f; var buzzAt = V.ZERO
        for (e in list) if (e.kind == EggKind.ROTTEN && (e.state == EggState.NEST || e.state == EggState.HELD)) for (h in listOf(l, r)) if (h.on) { val b = if (e.state == EggState.HELD) 1f else clamp(1 - h.tip.dist(e.pos) / .13f, 0f, .7f); if (b > buzz) { buzz = b; buzzAt = e.pos } }
        val watching = mom.heads.any { it.state == HeadState.WATCH || it.state == HeadState.STIR || it.state == HeadState.BITE }
        val music = when (hv.phase) { Phase.INTRO -> .16f; Phase.WON, Phase.OVER -> .32f; Phase.BETWEEN_WAVES -> .3f; Phase.BOSS -> if (watching) 0f else .1f; else -> if (watching) .07f else .2f }
        sfx.update(dt, if (sus != null && sus.state == HeadState.WATCH) sus.suspicion else 0f, sus?.let { mother.headPos(it.index) } ?: V.ZERO, buzz, buzzAt, music)

        // a pinch on the slate starts again after the end
        for ((i, h) in listOf(l, r).withIndex()) { val down = h.on && h.pinching && !wasPinch[i]; wasPinch[i] = h.on && h.pinching
            if (down && (hv.phase == Phase.WON || hv.phase == Phase.OVER) && h.grip.dist(slateAt) < .1f) { game.restart(0); fx.clearBits() } }
        hud = hv
    }

    private fun event(ev: GameEvent, head: V) {
        sfx.event(ev, head); mother.event(ev)
        when (ev.name) {
            "splat" -> fx.splat(ev.pos, ev.kind)
            "shards" -> { val n = ev.strength.toInt().coerceIn(1, 40); if (ev.pos.dist(mouth) < .25f) fx.shellBits(spit, n, ev.kind, mdir) else fx.shellBits(ev.pos, n, ev.kind, null) }
            "blood" -> { if (ev.pos.dist(mouth) < .25f) fx.blood(spit, 26, 1f, mdir) else fx.blood(ev.pos, 20, .8f) }
            "finger" -> fx.blood(ev.pos, 34, 1.3f, size = .0026f)
            "puff" -> { val n = if (ev.strength > .3f) 6 else 2; fx.puff(ev.pos, n, ev.strength / n, mdir * .4f) }
            "megaBurp" -> { fx.puff(spit + mdir * .12f, 8, .1f, mdir * .6f); fx.spray(spit, 40, 1.6f, intArrayOf(9, 5, 14), mdir, .003f, 8f, .5f) }
            "spew" -> { fx.spew(spit, mdir); fx.puff(spit + mdir * .15f, 5, .09f, mdir * .5f) }
            "hatchling" -> fx.hatchling(ev.pos)
            "levelUp" -> fx.levelUp(ev.pos)
            "thwack" -> if (real?.cageUp == true) nest.clack()
            "best" -> real?.let { prefs.edit().putInt("best", it.best).apply() }
        }
    }

    fun pause() { if (ready) { sfx.pause(true); real?.let { prefs.edit().putInt("best", it.best).apply() } } }
    fun resume() { if (ready) { sfx.pause(false); tracking.start() } }
}
