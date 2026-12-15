package com.nxtwebxr.stickyfingers.audio

import android.content.Context
import android.util.Log
import com.nxtwebxr.stickyfingers.game.EggKind
import com.nxtwebxr.stickyfingers.game.GameEvent
import com.nxtwebxr.stickyfingers.gfx.*
import com.pico.spatial.core.ecs.ChannelAudioComponent
import com.pico.spatial.core.ecs.LoadType
import com.pico.spatial.core.ecs.ObjectAudioComponent
import com.pico.spatial.core.ecs.audio.AudioPlayerController
import com.pico.spatial.core.ecs.audio.DistanceAttenuationMode
import com.pico.spatial.core.ecs.resource.AudioResource
import org.json.JSONObject
import java.io.File
import kotlin.math.pow

/*
 * Every sound, placed where it happens. A port of the SFX table in sfx.js: each event name the rules send is a voice;
 * a voice is one or more recordings from assets/snd (snd/index.json lists them by voice) and/or synthesised bricks (Synth).
 * Sounds are spatial (ObjectAudioComponent) at the event's position on the table; her voice comes out of her head.
 */
class Sfx(private val ctx: Context, private val table: Node) {
    private val groups = HashMap<String, List<AudioResource>>()
    private class Emitter(val node: Node) { var ctl: AudioPlayerController? = null; var until = 0f }
    private val emitters = ArrayList<Emitter>(); private var ei = 0
    private val rnd = Rnd(99); private var time = 0f
    private val later = ArrayList<Pair<Float, () -> Unit>>()
    private var bed: AudioPlayerController? = null; private var bedNode: Node? = null; private var bedLevel = -1f
    private var music: AudioPlayerController? = null; private var musicLevel = -1f
    private var buzz: AudioPlayerController? = null; private var buzzNode: Node? = null; private var buzzLevel = -1f
    var ready = false; private set

    /** Load everything. Recordings come from assets, synthesised voices from files rendered into the cache at first launch. */
    fun load() {
        try {
            val index = JSONObject(ctx.assets.open("snd/index.json").bufferedReader().use { it.readText() })
            for (name in index.keys()) { val arr = index.getJSONArray(name); val list = ArrayList<AudioResource>()
                for (i in 0 until arr.length()) { val f = arr.getString(i); soft("sound $f") { list.add(AudioResource.load("$name$i", "snd/$f", LoadType.FROM_ASSETS)) } }
                if (list.isNotEmpty()) groups[name] = list }
        } catch (e: Throwable) { Log.w(TAG, "snd/index.json could not be read", e) }
        soft("synth voices") { for ((name, file) in Synth.renderAll(File(ctx.cacheDir, "synth"))) soft("synth $name") { groups["syn:$name"] = listOf(AudioResource.load("syn_$name", file.absolutePath, LoadType.FROM_STORAGE)) } }
        repeat(12) { val n = Kit.group(table, "sfx$it"); soft("object audio") { val c = ObjectAudioComponent(); c.distanceAttenuationMode = DistanceAttenuationMode.FIXED; c.volume = 1f; n.e.components.set(c) }; emitters.add(Emitter(n)) }
        // the score: Gounod's Funeral March of a Marionette, the San Francisco Symphony under Alfred Hertz on an old 78 (public domain). It loops under the whole game
        soft("music") { val n = Kit.group(table, "music"); n.e.components.set(ChannelAudioComponent()); val c = n.e.playAudio(AudioResource.load("music", "snd/music/marionette.mp3", LoadType.FROM_ASSETS)); c.setLoop(true); c.setVolume(0f); music = c }
        // two voices that never stop, only fade: her growl while she watches, the flies on a bad egg
        soft("growl bed") { val g = groups["bed"]?.firstOrNull(); if (g != null) { val n = Kit.group(table, "growl"); val oc = ObjectAudioComponent(); oc.distanceAttenuationMode = DistanceAttenuationMode.FIXED; n.e.components.set(oc); val c = n.e.playAudio(g); c.setLoop(true); c.setVolume(0f); bed = c; bedNode = n } }
        soft("buzz") { val g = groups["syn:buzz"]?.firstOrNull(); if (g != null) { val n = Kit.group(table, "buzz"); val oc = ObjectAudioComponent(); oc.distanceAttenuationMode = DistanceAttenuationMode.FIXED; n.e.components.set(oc); val c = n.e.playAudio(g); c.setLoop(true); c.setVolume(0f); buzz = c; buzzNode = n } }
        ready = true
        Log.i(TAG, "sounds: ${groups.size} voices, ${groups.values.sumOf { it.size }} files")
    }

    private fun rand(a: Float, b: Float) = rnd.f(a, b)
    /** one recording of a voice, at a place. Returns false when the voice has none (the caller may then use a synthesised one). */
    private fun p(name: String, pos: V, vol: Float = .8f, rate: Float = 1f, at: Float = 0f, jitter: Boolean = true): Boolean {
        val list = groups[name] ?: return false
        if (at > 0f) { later.add(time + at to { p(name, pos, vol, rate, 0f, jitter) }); return true }
        val res = list[rnd.i(list.size)]; var e = emitters[ei++ % emitters.size]
        for (k in 0 until emitters.size) { if (e.until <= time) break; e = emitters[ei++ % emitters.size] } // one that has finished, if there is one
        soft("stop old") { e.ctl?.let { it.stop(); it.close() } }; e.ctl = null
        e.node.pos(pos)
        soft("play $name") { val c = e.node.e.playAudio(res); c.setVolume(clamp(vol, 0f, 1f)); val r = rate * (if (jitter) rand(.94f, 1.07f) else 1f); if (kotlin.math.abs(r - 1f) > .01f) c.setPlaybackSpeed(r); e.ctl = c
            e.until = time + (soft("duration") { c.getDuration() / 1000f / r } ?: 1f).coerceIn(.05f, 6f) }
        return true
    }
    private fun s(name: String, pos: V, vol: Float = 1f, rate: Float = 1f, at: Float = 0f) = p("syn:$name", pos, vol, rate, at, false)

    /** The rules said something happened. [head]: where your ears are (TABLE space), for the sounds that are your own. */
    fun event(ev: GameEvent, head: V) {
        if (!ready) return
        val at = if (ev.pos.dist(V.ZERO) < 1e-5f) head.up(-.1f) else ev.pos; val k = ev.strength
        when (ev.name) {
            // ── you ──
            "pick" -> s(if (ev.kind == EggKind.ROTTEN) "pickRotten" else "pick", at)
            "putBack" -> s("putBack", at)
            "pop" -> s("pop", at)
            "crunch" -> { p("chew", at, .4f + (if (k > 1.2f) .2f else 0f), rand(.9f, 1.1f)); p("crunch", at, .8f + (if (k > 1.2f) .2f else 0f), if (k < .9f) .9f else 1f) } // shell breaking between your teeth, then what was inside it
            "squelch" -> p("chew", at, .6f)
            "gulp" -> p("gulp", at, .8f, 1 - (if (k > 1.5f) .2f else 0f))
            "smack" -> s("smack", at)
            "burp" -> p("burp", at, .45f + k * .5f, 1.3f - k * .4f)
            "stifled" -> s("stifled", at)
            "megaBurp" -> { p("megaburp", at, 1f, .97f); p("rumble", at, 1f, .78f) }
            "hic" -> s("hic", at)
            "gurgle" -> s("gurgle", at, k.coerceIn(.3f, 1f))
            "rumble" -> s("rumble", at, 1f, (1.15f / k.coerceIn(.6f, 3f)).coerceIn(.5f, 1.6f))
            "retch" -> s("retch", at)
            "bling" -> s("bling", at)
            "combo" -> s("combo", at, 1f, 2f.pow(intArrayOf(0, 3, 5, 7, 10, 12, 15)[(k.toInt() - 1).coerceIn(0, 6)] / 12f))
            "yelp" -> s("yelp", at)
            "heart" -> s("heart", at)
            "clear" -> s("clear", at)
            "over" -> s("over", at)
            "levelUp" -> { s("fanfare", at); s("bling", at, at = .48f) }
            "slow" -> s("slow", at)
            // ── the eggs ──
            "splat" -> s("splat", at)
            "crack" -> s("crack", at)
            "peep" -> { val n = k.toInt().coerceIn(1, 5); for (i in 0 until n) s("peep", at, 1f, rand(.92f, 1.1f), i * .12f) }
            "tap" -> s("tap", at)
            "lay" -> p("lay", at, .85f, rand(.88f, 1.08f))
            "plop" -> s("plop", at)
            "bubble" -> s("bubble", at)
            // ── her ──
            "snoreIn" -> p("snoreIn", at, .6f * k.coerceIn(.2f, 1f), rand(.92f, 1.05f))
            "snoreOut" -> { p("snoreOut", at, .45f * k.coerceIn(.2f, 1f), rand(.9f, 1.05f)); if (rnd.f() < .35f) p("snort", at, .3f, rand(.8f, 1f)) }
            "grumble" -> p("growl", at, .3f, rand(.6f, .7f)) // something reached her in her sleep
            "wake" -> { p("hiss", at, .75f, rand(.8f, .9f)); p("growl", at, .95f, rand(.7f, .8f), .12f); p("rumble", at, .55f, 1f, .05f) } // the warning: the snore chokes off and a growl climbs out of it
            "stare" -> { s("eyes", at); p("growl", at, .9f, rand(.72f, .88f)) } // eyes open
            "sigh" -> p("breath", at, .6f, rand(.82f, .95f)) // the all-clear
            "flick" -> { if (rnd.f() < .5f) p("hiss", at, .22f, rand(1.2f, 1.45f)); s("tick", at) } // her tongue
            "screech" -> { p("roarx", at, .95f, rand(1.15f, 1.35f)); p("hiss", at, .7f, 1.05f) }
            "snap" -> s("snap", at)
            "chomp" -> s("chomp", at) // that was your finger
            "hgulp" -> s("hgulp", at)
            "hburp" -> p("burp", at, .95f, .6f)
            "roar" -> { p("roarx", at, k.coerceIn(.3f, 1f), rand(.85f, 1f)); p("rumble", at, .7f * k.coerceIn(.3f, 1f)) }
            "whimper" -> s("whimper", at)
            "heave" -> { p("breath", at, .5f, .62f); p("rumble", at, .35f, 1.1f) } // laying
            "rattle" -> s("rattle", at)
            "whoosh" -> s("whoosh", at)
            "thwack" -> s("thwack", at)
        }
    }
    /** a sound of the app's own (placing the table) */
    fun cue(name: String, pos: V) { if (ready) s(name, pos) }

    /** Every frame: the growl that rises with her suspicion, the flies, the music under it all. */
    fun update(dt: Float, growl: Float, growlAt: V, buzzLevel: Float, buzzAt: V, music: Float) {
        time += dt
        if (later.isNotEmpty()) { val due = later.filter { it.first <= time }; if (due.isNotEmpty()) { later.removeAll(due); for (d in due) d.second() } }
        if (kotlin.math.abs(growl - bedLevel) > .02f) { bedLevel = growl; soft("growl") { bed?.setVolume(clamp(growl * .55f, 0f, 1f)); bed?.setPlaybackSpeed(.8f + growl * .2f) } }
        if (growl > .02f) bedNode?.pos(growlAt)
        if (kotlin.math.abs(buzzLevel - this.buzzLevel) > .03f) { this.buzzLevel = buzzLevel; soft("buzz") { buzz?.setVolume(clamp(buzzLevel * .5f, 0f, 1f)) } }
        if (buzzLevel > .02f) buzzNode?.pos(buzzAt)
        val m = lerp(if (musicLevel < 0) 0f else musicLevel, music, ease(dt, 1.2f)); if (kotlin.math.abs(m - musicLevel) > .004f) { musicLevel = m; soft("music level") { this.music?.setVolume(clamp(m, 0f, 1f)) } }
    }
    fun pause(on: Boolean) { soft("pause audio") { if (on) { music?.pause(); bed?.pause(); buzz?.pause() } else { music?.resume(); bed?.resume(); buzz?.resume() } } }
}
