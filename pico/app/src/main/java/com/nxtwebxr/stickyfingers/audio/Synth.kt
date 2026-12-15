package com.nxtwebxr.stickyfingers.audio

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/*
 * The voices the WebXR original synthesises at run time (sfx.js: "two bricks (filtered noise, an oscillator), each with an
 * envelope, an optional flutter"). There is no WebAudio here, so the same recipes are rendered once, at first launch, into
 * small WAV files next to the recorded ones, and played like them.
 */
class Synth(private val sr: Int = 24000) {
    private var buf = FloatArray(sr); private var end = 0
    private val rnd = java.util.Random(7)
    private fun rand(a: Float, b: Float) = a + (b - a) * rnd.nextFloat()
    private fun room(n: Int) { if (n > buf.size) buf = buf.copyOf(max(n, buf.size * 2)); end = max(end, n) }
    /** WebAudio's envelope: up to v in a, hold, then die away exponentially by the end */
    private fun env(t: Float, d: Float, v: Float, a: Float, hold: Float): Float {
        val ta = min(a, d * .8f); if (t < ta) return v * t / ta
        val th = if (hold > 0) max(ta, d * hold) else ta; if (t < th) return v
        return (v * exp(ln(.0001 / v) * ((t - th) / (d - th)).toDouble())).toFloat()
    }
    private fun sweep(f: Float, f2: Float, u: Float) = if (f2 > 0) f * (f2 / f).pow(u) else f
    /** flutter: the flap in a snore, a growl, a burp. am = (rate, depth, rate at the end) */
    private fun am(am: FloatArray?, t: Float, d: Float, ph: FloatArray): Float { if (am == null) return 1f
        val f = if (am.size > 2 && am[2] > 0) am[0] + (am[2] - am[0]) * (t / d) else am[0]; ph[0] = (ph[0] + f / sr) % 1f; return 1 - am[1] * .5f + am[1] * .5f * (2 * ph[0] - 1) }

    /** filtered noise */
    fun n(d: Float = .1f, vol: Float = .2f, f: Float = 1000f, f2: Float = 0f, q: Float = 1f, type: Char = 'b', a: Float = .004f, hold: Float = 0f, at: Float = 0f, am: FloatArray? = null) {
        val s0 = (at * sr).toInt(); val n = (d * sr).toInt(); room(s0 + n); var x1 = 0f; var x2 = 0f; var y1 = 0f; var y2 = 0f; val ph = floatArrayOf(0f)
        var b0 = 0f; var b1 = 0f; var b2 = 0f; var a1 = 0f; var a2 = 0f
        for (i in 0 until n) { val t = i.toFloat() / sr
            if (i % 32 == 0) { val w = 2 * PI.toFloat() * min(sweep(f, f2, t / d), sr * .45f) / sr; val al = sin(w) / (2 * q.coerceAtLeast(.1f)); val c = cos(w); val a0 = 1 + al
                when (type) { 'h' -> { b0 = (1 + c) / 2 / a0; b1 = -(1 + c) / a0; b2 = b0 }; 'l' -> { b0 = (1 - c) / 2 / a0; b1 = (1 - c) / a0; b2 = b0 }; else -> { b0 = al / a0; b1 = 0f; b2 = -al / a0 } }
                a1 = -2 * c / a0; a2 = (1 - al) / a0 }
            val x = rnd.nextFloat() * 2 - 1; val y = b0 * x + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2; x2 = x1; x1 = x; y2 = y1; y1 = y
            buf[s0 + i] += y * env(t, d, vol, a, hold) * am(am, t, d, ph) }
    }
    /** an oscillator. fs: the pitch's way-points as (fraction of d, Hz); flt: a low-pass (Hz at start, Hz at end) over it */
    fun o(f: Float, f2: Float = 0f, d: Float = .1f, vol: Float = .1f, type: Char = 's', a: Float = .004f, hold: Float = 0f, at: Float = 0f, fs: List<Pair<Float, Float>>? = null, lp: Float = 0f, lp2: Float = 0f, am: FloatArray? = null) {
        val s0 = (at * sr).toInt(); val n = (d * sr).toInt(); room(s0 + n); var ph = 0f; var y1 = 0f; val aph = floatArrayOf(0f)
        for (i in 0 until n) { val t = i.toFloat() / sr; val u = t / d
            val fr = if (fs != null) { var pk = 0f; var pf = f; var out = fs.last().second; for ((k, v) in fs) { if (u <= k) { out = pf * (v / pf).pow(((u - pk) / (k - pk)).coerceIn(0f, 1f)); break }; pk = k; pf = v }; out } else sweep(f, f2, u)
            ph = (ph + fr / sr) % 1f
            var y = when (type) { 'w' -> 2 * ph - 1; 'q' -> if (ph < .5f) 1f else -1f; 't' -> 4 * kotlin.math.abs(ph - .5f) - 1; else -> sin(2 * PI.toFloat() * ph) }
            if (lp > 0) { val fc = sweep(lp, lp2, u); val k = 1 - exp(-2 * PI.toFloat() * fc / sr); y1 += (y - y1) * k; y = y1 }
            buf[s0 + i] += y * env(t, d, vol, a, hold) * am(am, t, d, aph) }
    }
    /** a burp is a reed: a low sawtooth flapping 20 to 45 times a second through a throat that closes as it runs out of air */
    fun belch(size: Float = .5f, muffled: Boolean = false, pitch: Float = 1f, vol: Float = 1f) {
        val d = (.26f + (1.7f - .26f) * size) * (if (muffled) .7f else 1f); val s1 = min(size, 1f); val f0 = (124 + (68 - 124) * s1) * pitch; val n = 3 + (size * 4).toInt()
        val fs = List(n) { i -> (i + 1f) / n to f0 * rand(.84f, 1.22f) * (1 - .25f * (i + 1) / n) }; val am = floatArrayOf(46 + (31 - 46) * s1, .92f, 31 + (17 - 31) * s1)
        o(f0 * 1.15f, d = d, vol = .34f * vol, type = 'w', a = .02f, hold = .7f, fs = fs, lp = if (muffled) 260f else 900f, lp2 = if (muffled) 180f else 420f, am = am)
        o(f0 * 2.3f, d = d * .9f, vol = (if (muffled) .02f else .1f) * vol, type = 'q', a = .02f, hold = .6f, fs = fs.map { it.first to it.second * 2 }, lp = 1600f, lp2 = 900f, am = am)
        n(d, (if (muffled) .04f else .13f) * vol, if (muffled) 300f else 540f, 170f, 2.4f, a = .03f, hold = .5f, am = am)
    }
    fun clear() { java.util.Arrays.fill(buf, 0, end, 0f); end = 0 }

    fun write(file: File, gain: Float = 1.7f) {
        val n = end; val bb = ByteBuffer.allocate(44 + n * 2).order(ByteOrder.LITTLE_ENDIAN)
        bb.put("RIFF".toByteArray()); bb.putInt(36 + n * 2); bb.put("WAVEfmt ".toByteArray()); bb.putInt(16); bb.putShort(1); bb.putShort(1); bb.putInt(sr); bb.putInt(sr * 2); bb.putShort(2); bb.putShort(16); bb.put("data".toByteArray()); bb.putInt(n * 2)
        for (i in 0 until n) bb.putShort((buf[i] * gain).coerceIn(-1f, 1f).times(32767).toInt().toShort())
        file.outputStream().use { it.write(bb.array()) }
    }

    companion object {
        const val VERSION = 3
        /** Every synthesised voice by name: the recipes of SFX in sfx.js. */
        val VOICES: Map<String, Synth.() -> Unit> = linkedMapOf(
            "pick" to { o(620f, 460f, .05f, .1f); n(.03f, .08f, 2300f, q = 2f) },
            "pickRotten" to { o(620f, 460f, .05f, .1f); n(.03f, .08f, 2300f, q = 2f); n(.16f, .12f, 380f, 900f, 2.5f, am = floatArrayOf(40f, .8f)) },
            "putBack" to { o(300f, 200f, .06f, .08f); n(.05f, .05f, 1200f) },
            "pop" to { o(520f, 170f, .08f, .2f); n(.05f, .12f, 900f, type = 'l') }, // in it goes
            "smack" to { n(.02f, .2f, 3200f, type = 'h'); o(900f, 1700f, .035f, .07f, at = .012f) },
            "stifled" to { belch(.64f, muffled = true); o(118f, 74f, .25f, .2f) }, // into your hand
            "hic" to { o(330f, 860f, .07f, .12f, 'q', lp = 1400f); n(.04f, .1f, 2000f, q = 2f); o(190f, 120f, .06f, .14f, at = .07f) },
            "gurgle" to { for (i in 0 until 7) { val f = rand(100f, 260f); o(f, f * rand(1.5f, 2.6f), rand(.05f, .12f), .11f, at = i * rand(.07f, .13f)) }; n(.7f, .035f, 240f, q = 3f, a = .2f, am = floatArrayOf(13f, .9f)) },
            "rumble" to { o(66f, 124f, 1.15f, .13f, 'w', a = .9f, lp = 340f, lp2 = 950f, am = floatArrayOf(16f, .9f, 30f)); for (i in 0 until 6) { val f = rand(120f, 300f); o(f, f * 2, .07f, .09f, at = i * 1.15f / 6 + rand(0f, .05f)) } }, // you feel one coming
            "retch" to { o(105f, d = .42f, vol = .26f, type = 'w', a = .12f, fs = listOf(.6f to 250f, 1f to 170f), lp = 900f, lp2 = 1500f, am = floatArrayOf(34f, .9f)); n(.4f, .14f, 700f, 2200f, 1.5f, a = .2f)
                n(.7f, .3f, 1300f, 260f, .8f, 'l', at = .4f); for (i in 0 until 9) o(rand(140f, 420f), rand(60f, 120f), .07f, .12f, at = .42f + i * .055f + rand(0f, .03f)) },
            "bling" to { floatArrayOf(1319f, 1760f, 2637f, 3520f).forEachIndexed { i, f -> o(f, d = .5f, vol = .06f, at = i * .055f) } },
            "combo" to { o(392f, d = .3f, vol = .12f, type = 't'); o(784f, d = .2f, vol = .05f) },
            "yelp" to { o(520f, d = .3f, vol = .16f, type = 't', fs = listOf(.3f to 880f, 1f to 300f)) }, // it bit your tongue
            "heart" to { o(124f, 72f, .09f, .13f); o(108f, 64f, .1f, .1f, at = .17f) },
            "splat" to { n(.04f, .32f, 2600f, type = 'h'); n(.28f, .26f, 800f, 240f, 1f, am = floatArrayOf(36f, .6f)); o(180f, 70f, .1f, .2f) },
            "crack" to { n(.03f, .26f, 3400f, type = 'h'); n(.05f, .16f, 1500f, q = 2f, at = .03f) },
            "peep" to { o(rand(1900f, 2300f), d = .09f, vol = .1f, fs = listOf(.5f to rand(2900f, 3400f), 1f to 2200f)) },
            "tap" to { n(.015f, .1f, 2600f, q = 4f) },
            "plop" to { o(210f, 70f, .13f, .26f); n(.16f, .16f, 900f, 260f, 1.2f, 'l'); o(520f, 940f, .05f, .08f, at = .1f) },
            "tick" to { n(.05f, .06f, 5200f, q = 3f); n(.05f, .05f, 4600f, q = 3f, at = .06f) }, // her tongue
            "eyes" to { n(.02f, .3f, 3000f, type = 'h'); n(.02f, .24f, 3600f, type = 'h', at = .07f) }, // eyes open
            "snap" to { n(.03f, .5f, 3200f, type = 'h'); o(190f, 55f, .08f, .25f, 'q', lp = 900f); n(.07f, .3f, 2400f, q = .8f, at = .02f); n(.12f, .22f, 700f, q = 1.2f, at = .03f); o(170f, 48f, .24f, .4f) },
            "chomp" to { n(.06f, .22f, 1800f, q = .8f); n(.12f, .18f, 500f, q = 1.2f); o(124f, 72f, .08f, .15f) }, // that was your finger
            "hgulp" to { o(230f, d = .26f, vol = .24f, fs = listOf(.45f to 100f, 1f to 180f)); n(.1f, .08f, 600f, type = 'l') },
            "whimper" to { o(700f, d = .7f, vol = .08f, type = 't', fs = listOf(.3f to 900f, 1f to 380f), am = floatArrayOf(9f, .6f)) },
            "rattle" to { var t = 0f; var i = 0; while (t < 1f && i++ < 70) { val k = t; n(.022f, .1f + .17f * k, rand(3200f, 5200f), q = 5f, at = t); t += (.075f + (.028f - .075f) * k) * rand(.85f, 1.15f) } }, // her tail, before it comes
            "whoosh" to { n(.24f, .24f, 400f, 1700f, 1f, a = .08f) },
            "thwack" to { o(190f, 56f, .14f, .4f); n(.04f, .4f, 2200f, type = 'h'); n(.1f, .2f, 600f) },
            "clear" to { floatArrayOf(523f, 659f, 784f, 1047f).forEachIndexed { i, f -> o(f, d = .3f, vol = .1f, type = 't', at = i * .09f) } },
            "over" to { floatArrayOf(392f, 330f, 262f, 196f).forEachIndexed { i, f -> o(f, d = .45f, vol = .1f, type = 't', at = i * .17f) } },
            "fanfare" to { floatArrayOf(523f, 659f, 784f, 1047f, 1319f).forEachIndexed { i, f -> o(f, d = if (i == 4) .7f else .2f, vol = .07f, type = 't', at = i * .095f) } },
            "slow" to { o(240f, 46f, 1.5f, .16f, a = .05f, hold = .3f); n(1.6f, .07f, 900f, 120f, .8f, a = .3f) }, // time runs thick
            "buzz" to { o(176f, d = 2f, vol = .12f, type = 'w', a = .05f, hold = .97f, lp = 2400f, am = floatArrayOf(37f, .7f)) }, // the flies on a bad egg
            "bubble" to { o(1000f, 1900f, .03f, .1f); n(.02f, .12f, 4000f, type = 'h') },
        )
        /** Render every voice into [dir] (once per app version) and return name → file. */
        fun renderAll(dir: File): Map<String, File> {
            dir.mkdirs(); val stamp = File(dir, "v$VERSION"); val out = LinkedHashMap<String, File>(); val fresh = !stamp.exists()
            val s = Synth()
            for ((name, recipe) in VOICES) { val f = File(dir, "$name.wav"); if (fresh || !f.exists()) { s.clear(); s.recipe(); s.write(f) }; out[name] = f }
            if (fresh) stamp.writeText("ok")
            return out
        }
    }
}
