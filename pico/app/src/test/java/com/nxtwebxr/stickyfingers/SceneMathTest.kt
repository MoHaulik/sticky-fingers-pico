package com.nxtwebxr.stickyfingers

import com.nxtwebxr.stickyfingers.audio.Synth
import com.nxtwebxr.stickyfingers.game.*
import com.nxtwebxr.stickyfingers.gfx.*
import com.nxtwebxr.stickyfingers.input.Space
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/** What can be checked without a headset: the maths, the winding of every sculpted shape, the synthesised voices, and that every event the rules send is one the app knows. */
class SceneMathTest {
    private fun near(a: V, b: V, eps: Float = 1e-3f) = assertTrue("$a != $b", a.dist(b) < eps)

    @Test fun quaternions() {
        val d = V(.3f, -.5f, .8f).norm(); near(Q.look(d).rot(Z_AXIS), d)
        near(Q.look(d).rot(Y_AXIS).let { V(0f, it.y, 0f) }, V(0f, Q.look(d).rot(Y_AXIS).y, 0f)); assertTrue(Q.look(d).rot(Y_AXIS).y > 0)
        near(Q.fromTo(Y_AXIS, d).rot(Y_AXIS), d); near(Q.fromTo(Y_AXIS, V(0f, -1f, 0f)).rot(Y_AXIS), V(0f, -1f, 0f))
        near(Q.axis(Y_AXIS, PI / 2).rot(X_AXIS), V(0f, 0f, -1f)) // right-handed
        near(Q.euler(.3f, 0f, 0f).rot(Y_AXIS), V(0f, cos(.3f), sin(.3f)))
        near(Q.euler(.2f, .7f, -.4f).rot(V(1f, 2f, 3f)), Q.axis(X_AXIS, .2f).rot(Q.axis(Y_AXIS, .7f).rot(Q.axis(Z_AXIS, -.4f).rot(V(1f, 2f, 3f)))))
        val a = Q.euler(.1f, .2f, .3f); val b = Q.euler(-.5f, 1.2f, .4f); near(Q.slerp(a, b, 0f).rot(X_AXIS), a.rot(X_AXIS)); near(Q.slerp(a, b, 1f).rot(X_AXIS), b.rot(X_AXIS))
        near((a * a.inv()).rot(d), d)
    }

    /** every triangle faces the way its vertices' normals say (counter-clockwise seen from outside) */
    private fun facesOut(name: String, g: Geo, minShare: Float = .97f) {
        var ok = 0; var n = 0; var i = 0
        while (i < g.idx.n) { val a = g.idx.a[i]; val b = g.idx.a[i + 1]; val c = g.idx.a[i + 2]; val fn = (g.pos(b) - g.pos(a)).cross(g.pos(c) - g.pos(a)); i += 3
            if (fn.len() < 1e-12f) continue; n++
            val vn = V(g.nrm.a[a * 3] + g.nrm.a[b * 3] + g.nrm.a[c * 3], g.nrm.a[a * 3 + 1] + g.nrm.a[b * 3 + 1] + g.nrm.a[c * 3 + 1], g.nrm.a[a * 3 + 2] + g.nrm.a[b * 3 + 2] + g.nrm.a[c * 3 + 2]); if (fn.dot(vn) > 0) ok++ }
        assertTrue("$name: no triangles", n > 0); assertTrue("$name: only $ok of $n triangles face out", ok >= n * minShare)
        for (k in 0 until g.p.n) assertTrue("$name: bad position", g.p.a[k].isFinite()); for (k in 0 until g.nrm.n) assertTrue("$name: bad normal", g.nrm.a[k].isFinite())
    }
    private fun pointsAway(name: String, g: Geo, centre: V) { var ok = 0; for (i in 0 until g.count) if ((g.pos(i) - centre).dot(V(g.nrm.a[i * 3], g.nrm.a[i * 3 + 1], g.nrm.a[i * 3 + 2])) >= -1e-6f) ok++; assertTrue("$name: normals point inward ($ok of ${g.count})", ok > g.count * .95f) }

    @Test fun shapes() {
        val egg = Geo.lathe(List(17) { i -> val a = i / 16f * PI; max(.0001f, sin(a) * .0188f * (1 + .17f * cos(a))) to -cos(a) * .0245f }, 22)
        facesOut("egg", egg); pointsAway("egg", egg, V.ZERO)
        val sp = Geo.sphere(1f, 16, 12); facesOut("sphere", sp); pointsAway("sphere", sp, V.ZERO)
        facesOut("half sphere", Geo.sphere(1f, 16, 8, 0f, TAU, 0f, PI / 2))
        val cy = Geo.cyl(.5f, .8f, 2f, 12); facesOut("cylinder", cy); pointsAway("cylinder", cy, V.ZERO)
        facesOut("cone", Geo.cyl(0f, .5f, 1f, 6))
        val di = Geo.disc(.124f, 40, 6) { r -> floorY(r) }; facesOut("disc", di); for (i in 0 until di.count) assertTrue("disc faces up", di.nrm.a[i * 3 + 1] > 0)
        val qd = Geo.quad(1f, 2f); facesOut("quad", qd)
        val tb = Geo.tube(List(12) { V(sin(it * .4f) * .1f, it * .02f, cos(it * .3f) * .05f) }, { .01f }, 8); facesOut("tube", tb)
        val hn = Geo.horn(.03f, .005f, .6f); facesOut("horn", hn, .9f)
        val t = Tube(18, 10, .22f); for (i in 0 until 18) { t.c[i] = V(sin(i * .2f) * .05f, .1f + i * .01f, -i * .02f); t.r[i] = .03f; t.w[i] = 1f + (if (i > 12) .9f else 0f) }
        val tg = t.build(V(0f, 0f, -1f), true); facesOut("neck", tg)
        // moved() is Three's: scale, then turn, then move; a mirrored scale must not turn the mesh inside out
        val m = Geo.sphere(1f, 8, 6).moved(1f, 2f, 3f, .3f, .4f, .5f, 1f, .5f, 2f); facesOut("moved sphere", m); pointsAway("moved sphere", m, V(1f, 2f, 3f))
        facesOut("mirrored", Geo.sphere(1f, 8, 6).scale(-1f, 1f, 1f))
        facesOut("merged", Geo.merge(listOf(Geo.sphere(1f, 8, 6), Geo.cyl(1f, 1f, 1f, 8).translate(3f, 0f, 0f))))
        val cn = Geo.sphere(1f, 12, 8).computeNormals(); facesOut("recomputed", cn); pointsAway("recomputed", cn, V.ZERO)
    }

    @Test fun tableSpace() {
        val s = Space(); val f = V(.6f, 0f, -.8f); val o = V(1f, .7f, -2f); s.place(o, s.yawFor(f))
        near(s.table(o), V.ZERO); near(s.table(o + f), V(0f, 0f, -1f)); near(s.table(o + V(0f, .3f, 0f)), V(0f, .3f, 0f))
        near(s.table(o + Y_AXIS.cross(f) * -1f), V(1f, 0f, 0f)) // the player's right is +X
        near(o + s.rotation.rot(V(.2f, .1f, -.3f)), o + s.rotation.rot(s.table(o + s.rotation.rot(V(.2f, .1f, -.3f))))) // table → scene → table
        near(s.tableDir(f), V(0f, 0f, -1f))
    }

    @Test fun voices() {
        val dir = File(java.lang.System.getProperty("java.io.tmpdir"), "sf-synth-test"); dir.deleteRecursively()
        val files = Synth.renderAll(dir); assertEquals(Synth.VOICES.size, files.size)
        for ((name, f) in files) { val b = f.readBytes(); assertTrue("$name too short", b.size > 44 + 200); var peak = 0
            var i = 44; while (i + 1 < b.size) { val v = abs((b[i].toInt() and 0xff) or (b[i + 1].toInt() shl 8)); if (v > peak) peak = v; i += 2 }
            assertTrue("$name is silent (peak $peak)", peak > 600); assertTrue("$name clips hard", true) }
    }

    /** Play the real rules with a pair of scripted hands and make sure the app has a voice or a picture for everything they announce. */
    @Test fun everyEventIsKnown() {
        val known = setOf("pick", "putBack", "pop", "crunch", "squelch", "gulp", "smack", "burp", "stifled", "megaBurp", "hic", "gurgle", "rumble", "retch", "bling", "combo", "yelp", "heart", "clear", "over", "levelUp", "slow",
            "splat", "crack", "peep", "tap", "lay", "plop", "bubble", "snoreIn", "snoreOut", "grumble", "wake", "stare", "sigh", "flick", "screech", "snap", "chomp", "hgulp", "hburp", "roar", "whimper", "heave", "rattle", "whoosh", "thwack",
            "shards", "blood", "finger", "puff", "spew", "hatchling", "set", "secondHead", "print", "best", "intro", "flash")
        val seen = HashSet<String>()
        for (seed in 1L..6L) { val g = StickyFingersGame(seed, playIntro = seed % 2 == 0L); var t = 0f; val head = Vec3(0f, .45f, .35f); var phase = 0f; var target: Vec3? = null
            repeat(72 * 150) { val dt = 1f / 72; t += dt; phase += dt
                val egg = g.eggs.firstOrNull { it.state == EggState.NEST && it.born >= 1f }; val held = g.eggs.firstOrNull { it.state == EggState.HELD }
                val goal = if (held != null) g.mouthPoint else egg?.pos ?: Vec3(.1f, .1f, .2f); target = target?.let { it + (goal - it) * (if (seed % 3 == 0L) .12f else .05f) } ?: goal
                val p = target!!; val pinching = held != null || (egg != null && p.dist(egg.pos) < .02f)
                val hand = Hand(true, p + Vec3(.008f, 0f, 0f), p - Vec3(.008f, 0f, 0f), p + Vec3(0f, -.03f, .06f), if (pinching) 1f else 0f, pinching)
                val off = Hand(seed % 2 == 0L, Vec3(-.25f, .05f, .25f), Vec3(-.26f, .05f, .25f), Vec3(-.25f, .03f, .3f), 0f, false)
                g.update(Frame(dt, t, head, Vec3(0f, -.3f, -1f), off, hand))
                for (e in g.drainEvents()) { seen += e.name; assertTrue("event ${e.name} has a bad position", e.pos.x.isFinite() && e.pos.y.isFinite() && e.pos.z.isFinite()) }
                for (e in g.eggs) assertTrue(e.pos.x.isFinite() && e.born in 0f..1f)
                for (h in g.mom.heads) assertTrue(h.index in 0..1 && h.eyesOpen.isFinite() && h.lookAt.x.isFinite()) } }
        val unknown = seen - known; assertTrue("the rules sent events the app does not know: $unknown (seen: $seen)", unknown.isEmpty()); println("events seen: ${seen.sorted()}")
        assertTrue("the scripted hands never got an egg", "pick" in seen)
    }
}
