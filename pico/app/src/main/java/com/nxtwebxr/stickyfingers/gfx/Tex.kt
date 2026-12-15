package com.nxtwebxr.stickyfingers.gfx

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import com.nxtwebxr.stickyfingers.game.EggKind
import com.pico.spatial.core.ecs.resource.TextureColorSpace
import com.pico.spatial.core.ecs.resource.TextureCreateOption
import com.pico.spatial.core.ecs.resource.TextureMipmapMode
import com.pico.spatial.core.ecs.resource.TextureResource
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Every surface is painted here at load, as in tex.js: her hide (colour, a normal map of the scales, how wet each one is),
 * five kinds of egg, her eyes, the matted floor of the nest, the tape on the table, old bone.
 * android.graphics.Canvas stands in for the browser's 2D canvas; the recipes are the same.
 */
object Tex {
    private fun bmp(w: Int, h: Int) = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    private fun argb(c: IntArray, a: Float = 1f) = Color.argb((clamp(a, 0f, 1f) * 255).toInt(), c[0].coerceIn(0, 255), c[1].coerceIn(0, 255), c[2].coerceIn(0, 255))
    private fun mix(a: IntArray, b: IntArray, t: Float) = IntArray(3) { (a[it] + (b[it] - a[it]) * t).toInt() }
    private fun fill(c: Canvas, color: Int) = c.drawColor(color)
    private val P = Paint(Paint.ANTI_ALIAS_FLAG)
    private fun fillP(color: Int) = P.apply { reset(); isAntiAlias = true; style = Paint.Style.FILL; this.color = color }
    private fun strokeP(color: Int, w: Float) = P.apply { reset(); isAntiAlias = true; style = Paint.Style.STROKE; strokeWidth = w; strokeCap = Paint.Cap.ROUND; this.color = color }
    /** a soft round dab: the colour at full strength in the middle, nothing at the edge */
    private fun soft(c: Canvas, x: Float, y: Float, r: Float, col: IntArray, a: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG); p.shader = RadialGradient(x, y, r, argb(col, a), argb(col, 0f), Shader.TileMode.CLAMP); c.drawRect(x - r, y - r, x + r, y + r, p)
    }
    private fun ell(c: Canvas, x: Float, y: Float, w: Float, h: Float, rot: Float, p: Paint) { c.save(); c.translate(x, y); c.rotate(rot * 57.29578f); c.drawOval(-w, -h, w, h, p); c.restore() }
    /** paint it again across the seam, so what wraps round an egg has no edge */
    private inline fun around(z: Int, x: Float, f: (Float) -> Unit) { f(0f); if (x < 40) f(z.toFloat()); if (x > z - 40) f(-z.toFloat()) }
    /** things that branch: veins on a bad egg, blood vessels round an embryo, gold in the cracks of the big one */
    private fun veins(cs: List<Pair<Canvas, Int>>, z: Int, n: Int, rnd: Rnd, x0: Float? = null, y0: Float? = null, w0: Float = 2.4f, len0: Float = 46f) {
        repeat(n) {
            val st = ArrayList<FloatArray>(); st.add(floatArrayOf(x0 ?: rnd.f(0f, z.toFloat()), y0 ?: rnd.f(0f, z.toFloat()), rnd.f(0f, TAU), w0, len0))
            while (st.isNotEmpty()) {
                val s = st.removeAt(st.size - 1); var x = s[0]; var y = s[1]; var a = s[2]; var w = s[3]; val len = s[4].toInt(); var i = 0
                while (i < len && w > .35f) {
                    a += rnd.f(-.45f, .45f); val nx = x + cos(a) * 4.5f; val ny = y + sin(a) * 4.5f
                    for ((c, col) in cs) around(z, x) { ox -> c.drawLine(x + ox, y, nx + ox, ny, strokeP(col, w)) }
                    x = nx; y = ny; w *= .965f
                    if (rnd.f() < .07f && st.size < 5) st.add(floatArrayOf(x, y, a + rnd.f(.5f, 1.1f) * (if (rnd.f() < .5f) -1 else 1), w * .7f, len * .5f))
                    i++
                }
            }
        }
    }
    private fun textP(color: Int, size: Float, bold: Boolean, mono: Boolean = false) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; textSize = size; textAlign = Paint.Align.CENTER; typeface = Typeface.create(if (mono) Typeface.MONOSPACE else Typeface.SANS_SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL) }

    private var serial = 0
    fun tex(b: Bitmap, name: String, data: Boolean = false): TextureResource {
        val o = TextureCreateOption(); o.name = "sf_${name}_${serial++}"; o.colorSpace = if (data) TextureColorSpace.RAW else TextureColorSpace.SRGB; o.mipmapMode = TextureMipmapMode.GENERATE_ALL
        return try { TextureResource.create(b, o) } catch (e: Throwable) { TextureResource.create(b) }
    }

    class EggMaps(val color: Bitmap, val rough: Bitmap? = null, val emissive: Bitmap? = null, val roughness: Float, val metallic: Float = 0f, val emissiveHex: Int = 0)

    /** eggs. u runs round the egg, v from the blunt end (bottom row) up */
    fun egg(kind: EggKind): EggMaps {
        val z = 256; val zf = z.toFloat(); val rnd = Rnd(77L + kind.ordinal); val col = bmp(z, z); val c = Canvas(col)
        when (kind) {
            EggKind.PLAIN -> { // the ones you want: warm cream, freckled toward the blunt end
                c.drawRect(0f, 0f, zf, zf, Paint().apply { shader = LinearGradient(0f, 0f, 0f, zf, 0xfff3ecd8.toInt(), 0xffdfcfa8.toInt(), Shader.TileMode.CLAMP) })
                repeat(150) { soft(c, rnd.f(0f, zf), rnd.f(0f, zf), rnd.f(8f, 30f), if (rnd.f() < .5f) intArrayOf(205, 186, 146) else intArrayOf(255, 251, 238), rnd.f(.05f, .14f)) }
                repeat(380) { val x = rnd.f(0f, zf); val y = zf * (1 - rnd.f().pow(1.9f) * .96f); val r = if (rnd.f() < .08f) rnd.f(2.5f, 5.5f) else rnd.f(.5f, 2.2f); val ro = rnd.f(0f, PI)
                    val p = fillP(argb(rnd.pick(listOf(intArrayOf(78, 52, 32), intArrayOf(104, 72, 44), intArrayOf(58, 40, 30))), rnd.f(.25f, .8f))); val k = rnd.f(1f, 1.7f)
                    around(z, x) { ox -> ell(c, x + ox, y, r * k, r, ro, p) } }
                return EggMaps(col, roughness = .3f)
            }
            EggKind.GOLD -> { // worth five. Gold leaf, a little hammered, and the maker's stamp where a farm would stamp its date
                val rg = bmp(z, z); val r = Canvas(rg); fill(c, 0xffe2ad3e.toInt()); fill(r, Color.rgb(62, 62, 62))
                repeat(900) { val x = rnd.f(0f, zf); val y = rnd.f(0f, zf); c.drawLine(x, y, x + rnd.f(-3f, 3f), y + rnd.f(8f, 30f), strokeP(if (rnd.f() < .5f) argb(intArrayOf(255, 236, 170), rnd.f(.05f, .16f)) else argb(intArrayOf(120, 74, 10), rnd.f(.05f, .14f)), rnd.f(.5f, 1.6f))) }
                repeat(260) { val x = rnd.f(0f, zf); val y = rnd.f(0f, zf); val s = rnd.f(4f, 10f); val v = rnd.f(30f, 130f).toInt(); soft(r, x, y, s, intArrayOf(v, v, v), .8f); soft(c, x, y, s, intArrayOf(255, 240, 190), .08f) }
                c.drawOval(zf / 2 - 44, zf / 2 - 23, zf / 2 + 44, zf / 2 + 23, strokeP(Color.argb(158, 70, 34, 6), 1.6f))
                c.drawText("NXT/WebXR", zf / 2, zf / 2 + 1, textP(Color.argb(178, 70, 34, 6), 13f, true)); c.drawText("24K  ·  № 002", zf / 2, zf / 2 + 12, textP(Color.argb(178, 70, 34, 6), 7f, false, true))
                return EggMaps(col, rough = rg, roughness = 1f, metallic = 1f)
            }
            EggKind.ROTTEN -> { // the ones you do not: bruise-dark, veined, weeping. The veins glow and the glow has a pulse
                val emi = bmp(z, z); val e = Canvas(emi); val rg = bmp(z, z); val r = Canvas(rg); fill(c, 0xff2a1930.toInt()); fill(e, Color.BLACK); fill(r, Color.rgb(196, 196, 196))
                repeat(70) { val x = rnd.f(0f, zf); val y = rnd.f(0f, zf); val s = rnd.f(10f, 34f); val p = rnd.pick(listOf(intArrayOf(66, 78, 30), intArrayOf(16, 10, 20), intArrayOf(84, 44, 92), intArrayOf(40, 52, 22))); around(z, x) { ox -> soft(c, x + ox, y, s, p, .4f) } }
                veins(listOf(c to Color.argb(204, 176, 206, 62), e to Color.rgb(150, 190, 40)), z, 15, rnd, w0 = 2.6f, len0 = 44f)
                repeat(6) { val x = rnd.f(10f, zf - 10); val w = rnd.f(7f, 15f); val len = rnd.f(50f, 170f) // slime, running down from the top
                    val drip = Path().apply { moveTo(x - w, 0f); lineTo(x - w * .8f, len * .7f); quadTo(x - w * .9f, len, x, len + w); quadTo(x + w * .9f, len, x + w * .8f, len * .7f); lineTo(x + w, 0f); close() }
                    c.drawPath(drip, fillP(Color.argb(107, 160, 186, 52))); r.drawPath(drip, fillP(Color.rgb(20, 20, 20))); c.drawLine(x - w * .45f, 6f, x - w * .4f, len * .8f, strokeP(Color.argb(102, 236, 250, 170), 1.2f)) }
                repeat(46) { val x = rnd.f(0f, zf); val y = rnd.f(0f, zf); val s = rnd.f(1.5f, 4f); c.drawCircle(x, y + 1, s + 1, fillP(Color.argb(153, 8, 4, 10))); c.drawCircle(x - .5f, y - .5f, s * .7f, fillP(Color.argb(178, 120, 96, 126))) } // warts
                return EggMaps(col, rough = rg, emissive = emi, roughness = 1f, emissiveHex = 0xb3b3b3)
            }
            EggKind.HATCHER -> { // held up to a candle: a warm shell, blood vessels, and something curled up in it that has an eye
                for (x in 0 until z) { val t = 1 - abs(x / zf - .5f) * 2; c.drawRect(x.toFloat(), 0f, x + 1f, zf, fillP(argb(mix(intArrayOf(126, 46, 26), intArrayOf(255, 196, 128), t.pow(1.4f))))) }
                c.drawRect(0f, 0f, zf, zf, Paint().apply { shader = LinearGradient(0f, 0f, 0f, zf, intArrayOf(Color.argb(153, 70, 20, 10), Color.argb(0, 70, 20, 10), Color.argb(0, 70, 20, 10), Color.argb(140, 70, 20, 10)), floatArrayOf(0f, .3f, .75f, 1f), Shader.TileMode.CLAMP) })
                veins(listOf(c to Color.argb(153, 150, 22, 10)), z, 13, rnd, zf / 2, zf * .54f, 2f, 30f)
                c.save(); c.translate(zf / 2, zf * .55f); c.rotate(-.35f * 57.29578f); val dark = Color.argb(237, 30, 8, 6)
                c.drawArc(-30f, -30f, 30f, 30f, .9f * 57.29578f, (5.2f - .9f) * 57.29578f, false, strokeP(dark, 30f)); c.drawOval(15f - 21, -28f - 19, 15f + 21, -28f + 19, fillP(dark)) // body curled round, head tucked in
                c.drawPath(Path().apply { moveTo(19f, 23f); quadTo(44f, 38f, 40f, 8f) }, strokeP(dark, 7f))
                for (a in floatArrayOf(-.5f, 0f, .5f)) c.drawLine(-8f, 2f, -8 + cos(a + .4f) * 13, 2 + sin(a + .4f) * 13, strokeP(dark, 3f)) // tail, claws
                c.drawCircle(20f, -30f, 7.5f, fillP(0xffffd23a.toInt())); c.drawOval(18f, -36.5f, 22f, -23.5f, fillP(0xff120400.toInt())); c.restore()
                repeat(240) { val x = rnd.f(0f, zf); val y = rnd.f(0f, zf); c.drawRect(x, y, x + 1.4f, y + 1.4f, fillP(argb(intArrayOf(255, 236, 210), rnd.f(.06f, .2f)))) }
                return EggMaps(col, emissive = col, roughness = .42f, emissiveHex = 0x66371b)
            }
            EggKind.BIG -> { // the big one: black as a wet stone, gold in every crack
                val emi = bmp(z, z); val e = Canvas(emi); fill(c, 0xff0b0b0e.toInt()); fill(e, Color.BLACK)
                repeat(2600) { val v = rnd.f(8f, 30f).toInt(); val x = rnd.f(0f, zf); val y = rnd.f(0f, zf); c.drawRect(x, y, x + 1.5f, y + 1.5f, fillP(Color.argb(128, v, v, v + 3))) }
                veins(listOf(c to Color.rgb(236, 184, 62), e to Color.rgb(170, 116, 22)), z, 20, rnd, w0 = 2.3f, len0 = 50f)
                c.drawText("NXT/WebXR", zf / 2, zf * .6f, textP(Color.argb(230, 236, 184, 62), 13f, true)); c.drawText("THE BIG ONE", zf / 2, zf * .6f + 11, textP(Color.argb(230, 236, 184, 62), 7f, false, true))
                return EggMaps(col, emissive = emi, roughness = .2f, metallic = .45f, emissiveHex = 0x808080)
            }
        }
    }

    class HideMaps(val color: Bitmap, val normal: Bitmap, val rough: Bitmap)

    /** her hide. Rows of keeled scales laid like roof tiles, wide plates along the belly. Painted twice: once in colour, once as height; the height becomes the normal map and the wetness */
    fun hide(cols: Int = 28, rows: Int = 36, belly: Boolean = true, z: Int = 512): HideMaps {
        val zf = z.toFloat(); val col = bmp(z, z); val hgt = bmp(z, z); val c = Canvas(col); val h = Canvas(hgt); val cw = zf / cols; val rh = zf / rows
        fun rr(i: Int, j: Int, s: Int = 0): Float { val v = sin((((i + cols) % cols) * 127.1 + ((j + rows) % rows) * 311.7 + s * 74.7)) * 43758.5453; return (v - floor(v)).toFloat() } // the same scale every time it is asked for: the pattern tiles
        fun tone(x: Float, y: Float): IntArray { val t = if (belly) abs(x / zf - .5f) * 2 else .6f
            var p = mix(intArrayOf(126, 118, 94), intArrayOf(40, 50, 44), sm(.2f, .48f, t)); p = mix(p, intArrayOf(15, 19, 18), sm(.58f, .95f, t)) // 0 along the belly line, 1 along the spine
            if (belly) { val b = (y / zf * 4) % 1; p = mix(p, intArrayOf(74, 86, 60), sm(.5f, .8f, t) * .85f * sm(0f, .14f, b) * sm(.56f, .4f, b)) }; return p } // pale saddles across her back
        fun kite(x: Float, y: Float, w: Float, hh: Float) = Path().apply { moveTo(x, y - hh); cubicTo(x + w * 1.2f, y - hh * .5f, x + w * 1.1f, y + hh * .45f, x, y + hh); cubicTo(x - w * 1.1f, y + hh * .45f, x - w * 1.2f, y - hh * .5f, x, y - hh); close() }
        fill(c, 0xff090b0a.toInt()); fill(h, Color.rgb(36, 36, 36))
        if (belly) for (j in 0 until rows / 2) { val y = j * rh * 2; val x0 = zf * .4f; val w = zf * .2f; val k = .85f + rr(3, j, 5) * .3f
            c.drawRect(x0, y, x0 + w, y + rh * 2, Paint().apply { shader = LinearGradient(0f, y, 0f, y + rh * 2, intArrayOf(argb(intArrayOf((70 * k).toInt(), (66 * k).toInt(), (52 * k).toInt())), argb(intArrayOf((148 * k).toInt(), (140 * k).toInt(), (112 * k).toInt())), Color.rgb(40, 38, 30)), floatArrayOf(0f, .75f, 1f), Shader.TileMode.CLAMP) })
            h.drawRect(x0, y, x0 + w, y + rh * 2, Paint().apply { shader = LinearGradient(0f, y, 0f, y + rh * 2, intArrayOf(Color.rgb(70, 70, 70), Color.rgb(230, 230, 230), Color.rgb(30, 30, 30)), floatArrayOf(0f, .8f, 1f), Shader.TileMode.CLAMP) }) }
        for (j in rows downTo -1) for (i in -1..cols) {
            val x = (i + (if (j and 1 != 0) .5f else 0f)) * cw + cw / 2; val y = j * rh + rh / 2; val t = if (belly) abs(x / zf - .5f) * 2 else 1f; if (belly && t < .19f) continue
            val k = .76f + rr(i, j) * .42f; val p0 = tone(((x % zf) + zf) % zf, ((y % zf) + zf) % zf); val p = IntArray(3) { (p0[it] * k).toInt() }; val w = cw * .58f; val hh = rh * 1.04f; val path = kite(x, y, w, hh)
            if (rr(i, j, 1) < .06f) { p[0] += 30; p[1] += 24; p[2] += 6 } // the odd scale gone the colour of old brass
            val gp = Paint(Paint.ANTI_ALIAS_FLAG); gp.shader = LinearGradient(0f, y - hh, 0f, y + hh, intArrayOf(argb(IntArray(3) { (p[it] * .4f).toInt() }), argb(p), argb(IntArray(3) { (p[it] * 1.3f + 9).toInt() })), floatArrayOf(0f, .6f, 1f), Shader.TileMode.CLAMP)
            c.drawPath(path, gp); c.drawPath(path, strokeP(Color.argb(153, 0, 0, 0), 1.1f)); c.drawLine(x, y - hh * .3f, x, y + hh * .85f, strokeP(Color.argb(20, 255, 255, 255), 1f)) // the keel down the middle
            val hp = Paint(Paint.ANTI_ALIAS_FLAG); hp.shader = RadialGradient(x, y + hh * .2f, w * 1.1f, intArrayOf(Color.argb(255, 255, 255, 255), Color.argb(178, 180, 180, 180), Color.argb(26, 30, 30, 30)), floatArrayOf(0f, .65f, 1f), Shader.TileMode.CLAMP)
            h.drawPath(path, hp); h.drawPath(path, strokeP(Color.argb(204, 0, 0, 0), 1.4f))
        }
        val d = IntArray(z * z); hgt.getPixels(d, 0, z, 0, 0, z, z); val ni = IntArray(z * z); val ri = IntArray(z * z)
        fun at(x: Int, y: Int) = (d[((y + z) % z) * z + (x + z) % z] shr 16 and 255)
        for (y in 0 until z) for (x in 0 until z) { val dx = (at(x - 1, y) - at(x + 1, y)) / 255f * 3.4f; val dy = (at(x, y - 1) - at(x, y + 1)) / 255f * 3.4f; val l = sqrt(dx * dx + dy * dy + 1); val v = at(x, y) / 255f
            ni[y * z + x] = Color.rgb(((dx / l * .5f + .5f) * 255).toInt(), ((-dy / l * .5f + .5f) * 255).toInt(), ((1 / l * .5f + .5f) * 255).toInt()) // green up, as glTF has it
            val g = ((.86f - v * .52f) * 255).toInt(); ri[y * z + x] = Color.rgb(g, g, g) } // a scale is polished where it stands proud, dull in the seams
        val nrm = bmp(z, z); nrm.setPixels(ni, 0, z, 0, 0, z, z); val rgh = bmp(z, z); rgh.setPixels(ri, 0, z, 0, 0, z, z)
        return HideMaps(col, nrm, rgh)
    }

    /** her eye, seen straight on: an amber iris combed toward a slit */
    fun iris(): Bitmap = irisBmp
    private val irisBmp: Bitmap by lazy { paintIris() }
    private fun paintIris(): Bitmap { val z = 512; val zf = z.toFloat(); val b = bmp(z, z); val c = Canvas(b); val m = zf / 2; val r = zf * .46f; val rnd = Rnd(5); fill(c, 0xff0c0a05.toInt())
        c.drawCircle(m, m, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = RadialGradient(m, m, r, intArrayOf(0xfffff6c0.toInt(), 0xfffff6c0.toInt(), 0xffffd54a.toInt(), 0xffe8920e.toInt(), 0xffa24a04.toInt(), 0xff401500.toInt(), 0xff0c0a05.toInt()), floatArrayOf(0f, .04f, .18f, .5f, .8f, .93f, 1f), Shader.TileMode.CLAMP) })
        repeat(900) { val a = rnd.f(0f, TAU); val r0 = rnd.f(.06f, .3f) * zf; val r1 = r0 + rnd.f(.04f, .16f) * zf; val w = rnd.f(-.05f, .05f) // fibres
            val p = strokeP(if (rnd.f() < .55f) argb(intArrayOf(70, 22, 0), rnd.f(.12f, .4f)) else argb(intArrayOf(255, 236, 150), rnd.f(.08f, .3f)), rnd.f(.6f, 2.2f))
            c.drawPath(Path().apply { moveTo(m + cos(a) * r0, m + sin(a) * r0); quadTo(m + cos(a + w) * (r0 + r1) / 2, m + sin(a + w) * (r0 + r1) / 2, m + cos(a + w * 2) * r1, m + sin(a + w * 2) * r1) }, p) }
        repeat(40) { val a = rnd.f(0f, TAU); val rr = rnd.f(.14f, .34f) * zf; ell(c, m + cos(a) * rr, m + sin(a) * rr, rnd.f(2f, 7f), rnd.f(5f, 12f), 0f, fillP(argb(intArrayOf(40, 10, 0), rnd.f(.2f, .45f)))) } // crypts
        c.drawCircle(m, m, r - zf * .012f, strokeP(Color.argb(217, 10, 6, 2), zf * .035f)) // the limbal ring
        c.drawOval(m - zf * .11f, m - zf * .39f, m + zf * .11f, m + zf * .39f, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = RadialGradient(m, m, zf * .39f, Color.argb(120, 0, 0, 0), Color.argb(0, 0, 0, 0), Shader.TileMode.CLAMP) })
        c.drawOval(m - zf * .075f, m - zf * .36f, m + zf * .075f, m + zf * .36f, fillP(Color.BLACK)) // the slit, with a soft shadow round it
        return b }
    /** the same eye when she is looking at you: lit from behind, red */
    fun irisGlow(): Bitmap { val src = iris(); val z = src.width; val px = IntArray(z * z); src.getPixels(px, 0, z, 0, 0, z, z)
        for (i in px.indices) { val r = px[i] shr 16 and 255; val g = px[i] shr 8 and 255; px[i] = Color.rgb(r, (g * .28f).toInt(), 0) }
        val b = bmp(z, z); b.setPixels(px, 0, z, 0, 0, z, z); return b }

    /** what the eggs lie on: dry grass trodden into a mat, down, bits of old shell, an old stain */
    fun nestFloor(): Bitmap { val z = 512; val zf = z.toFloat(); val b = bmp(z, z); val c = Canvas(b); val m = zf / 2; val rnd = Rnd(11); fill(c, 0xff17120c.toInt())
        val straw = listOf(intArrayOf(150, 126, 84), intArrayOf(186, 160, 108), intArrayOf(104, 84, 56), intArrayOf(72, 58, 40))
        repeat(3400) { val a = rnd.f(0f, TAU); val d = sqrt(rnd.f()) * m; val x = m + cos(a) * d; val y = m + sin(a) * d; val t = a + PI / 2 + rnd.f(-.9f, .9f); val l = rnd.f(10f, 46f); val k = rnd.f(.5f, 1.1f); val s = rnd.pick(straw)
            c.drawPath(Path().apply { moveTo(x, y); quadTo(x + cos(t) * l / 2 + rnd.f(-5f, 5f), y + sin(t) * l / 2 + rnd.f(-5f, 5f), x + cos(t) * l, y + sin(t) * l) }, strokeP(argb(IntArray(3) { (s[it] * k).toInt() }, rnd.f(.35f, .9f)), rnd.f(.7f, 2.2f))) }
        soft(c, m + 60, m - 40, 70f, intArrayOf(70, 6, 6), .5f); soft(c, m - 90, m + 50, 40f, intArrayOf(60, 6, 6), .4f)
        repeat(46) { val a = rnd.f(0f, TAU); val d = sqrt(rnd.f()) * m * .9f; soft(c, m + cos(a) * d, m + sin(a) * d, rnd.f(8f, 22f), intArrayOf(238, 236, 228), rnd.f(.25f, .6f)) } // down
        repeat(90) { val a = rnd.f(0f, TAU); val d = sqrt(rnd.f()) * m * .9f; val x = m + cos(a) * d; val y = m + sin(a) * d // shell
            c.drawPath(Path().apply { moveTo(x, y); lineTo(x + rnd.f(2f, 7f), y + rnd.f(-3f, 3f)); lineTo(x + rnd.f(-2f, 4f), y + rnd.f(3f, 8f)); close() }, fillP(argb(rnd.pick(listOf(intArrayOf(236, 228, 206), intArrayOf(214, 200, 168))), rnd.f(.6f, .95f)))) }
        c.drawRect(0f, 0f, zf, zf, Paint().apply { shader = RadialGradient(m, m, m, intArrayOf(Color.argb(77, 0, 0, 0), Color.argb(77, 0, 0, 0), Color.argb(0, 0, 0, 0), Color.argb(153, 0, 0, 0)), floatArrayOf(0f, .2f, .64f, 1f), Shader.TileMode.CLAMP) })
        return b }

    /** cloth tape across the table: your side of it is safe. The maker's print runs along it, to be read from where you sit */
    fun tape(): Bitmap { val w = 2048; val hh = 64; val b = bmp(w, hh); val c = Canvas(b); val rnd = Rnd(3); fill(c, 0xffe3e1d9.toInt())
        var x = 0; while (x < w) { c.drawRect(x.toFloat(), 0f, x + 1f, hh.toFloat(), fillP(Color.argb(10, 0, 0, 0))); x += 3 }
        var y = 0; while (y < hh) { c.drawRect(0f, y.toFloat(), w.toFloat(), y + 1f, fillP(Color.argb(41, 255, 255, 255))); y += 3 }
        repeat(500) { val px = rnd.f(0f, w.toFloat()); val py = rnd.f(0f, hh.toFloat()); c.drawRect(px, py, px + rnd.f(2f, 14f), py + 1, fillP(argb(intArrayOf(90, 88, 80), rnd.f(.04f, .16f)))) }
        c.drawRect(0f, 0f, w.toFloat(), 2f, fillP(Color.argb(36, 0, 0, 0))); c.drawRect(0f, hh - 2f, w.toFloat(), hh.toFloat(), fillP(Color.argb(36, 0, 0, 0)))
        for (k in 0 until 4) { val tx = 36f + k * 512; c.drawText("NXT/WebXR", tx, 43f, textP(Color.argb(204, 18, 18, 20), 27f, true).apply { textAlign = Paint.Align.LEFT }); c.drawText("STICKY FINGERS  ·  YOUR SIDE OF THE LINE", tx + 162, 39f, textP(Color.argb(204, 18, 18, 20), 13f, false, true).apply { textAlign = Paint.Align.LEFT }) }
        return b }

    /** old bone: cracks and old blood */
    fun bone(): Bitmap { val b = bmp(256, 256); val c = Canvas(b); val rnd = Rnd(9); fill(c, 0xffd6caa9.toInt())
        repeat(520) { ell(c, rnd.f(0f, 256f), rnd.f(0f, 256f), rnd.f(2f, 34f), rnd.f(1f, 6f), rnd.f(0f, 3f), fillP(argb(if (rnd.f() < .55f) intArrayOf(96, 64, 34) else intArrayOf(255, 250, 232), rnd.f(.03f, .13f)))) }
        repeat(50) { var x = rnd.f(0f, 256f); var y = rnd.f(0f, 256f); val p = Path(); p.moveTo(x, y); repeat(5) { x += rnd.f(-14f, 14f); y += rnd.f(-14f, 14f); p.lineTo(x, y) }; c.drawPath(p, strokeP(argb(intArrayOf(64, 34, 16), rnd.f(.15f, .4f)), rnd.f(.5f, 1.6f))) }
        return b }

    /** flayed meat for a finger she has taken: dark wet red, fibres running along it, a pale tendon */
    fun muscle(): Bitmap { val b = bmp(128, 128); val c = Canvas(b); val rnd = Rnd(21); fill(c, 0xff4a0609.toInt())
        repeat(350) { val x = rnd.f(0f, 128f); c.drawLine(x, rnd.f(-10f, 128f), x + rnd.f(-3f, 3f), rnd.f(0f, 138f), strokeP(if (rnd.f() < .5f) argb(intArrayOf(140, 24, 28), rnd.f(.25f, .6f)) else argb(intArrayOf(20, 0, 2), rnd.f(.25f, .6f)), rnd.f(.5f, 1.6f))) }
        repeat(2) { val x = rnd.f(15f, 110f); c.drawRect(x - 5, 0f, x + 5, 128f, Paint().apply { shader = LinearGradient(x - 5, 0f, x + 5, 0f, intArrayOf(Color.argb(0, 230, 200, 190), Color.argb(140, 230, 205, 195), Color.argb(0, 230, 200, 190)), null, Shader.TileMode.CLAMP) }) }
        return b }

    /** A strip of flat colours: every loose bit in the scene (shell, yolk, blood, gold) is one mesh that looks its colour up here. */
    val PALETTE = intArrayOf(0xe9dfc4, 0xe2ad3e, 0x3a2440, 0xe8a070, 0x141418, 0xffb400, 0xffc83a, 0x6a8a2a, 0xd94a20, 0xf2ecd0, 0x8a0008, 0xb00a10, 0xffd860, 0x6a5a48, 0x9aa83a, 0x4a2a5a)
    fun palette(): Bitmap { val b = bmp(PALETTE.size * 4, 4); val c = Canvas(b); for ((i, h) in PALETTE.withIndex()) c.drawRect(i * 4f, 0f, i * 4f + 4, 4f, fillP(h or (0xff shl 24))); return b }
    fun paletteU(i: Int) = (i + .5f) / PALETTE.size
}
