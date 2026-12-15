package com.nxtwebxr.stickyfingers.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Plays the game with synthetic hands at 60 frames a second. Everything the tests see comes through the public contract, except a few read-only peeks at the director. */
class StickyFingersGameTest {
    private val dt = 1 / 60f
    private val head = Vec3(0f, .45f, .4f)
    private val fwd = Vec3(0f, -.3f, -.95f)
    private val mouth = Vec3(0f, .37f, .37f)          // near enough to where the rules put it
    private val parked = Vec3(.2f, .05f, .25f)        // on your side of the tape: she never minds a hand here
    private val overNest = Vec3(.05f, .12f, -.1f)

    private inner class Sim(wave: Int = 0, seed: Long = 7) {
        val game = StickyFingersGame(seed, playIntro = false).also { if (wave != 0) it.restart(wave); it.ribCage = false }
        val heard = ArrayList<GameEvent>()
        var time = 0f
        var left = hand(Vec3(-.2f, .05f, .25f)); var right = hand(parked)

        fun hand(at: Vec3, pinch: Boolean = false, on: Boolean = true) = Hand(on, at, if (pinch) at else at + Vec3(-.04f, 0f, 0f), at + Vec3(0f, -.02f, .07f), if (pinch) 1f else 0f, pinch)
        fun step(n: Int = 1) = repeat(n) { time += dt; game.update(Frame(dt, time, head, fwd, left, right)); heard += game.drainEvents() }
        fun run(seconds: Float, until: () -> Boolean = { false }): Boolean { repeat((seconds / dt).toInt()) { if (until()) return true; step() }; return until() }
        fun names() = heard.map { it.name }
        val head0 get() = game.mom.heads[0].state

        /** Wait (hands parked) until she is sound asleep and there is room in your mouth, then pinch the egg and put it in. */
        fun eat(id: Int) {
            assertTrue("she never slept long enough", run(120f) { game.asleepFor > .8f && game.mouthful < CFG.STUFF && !game.burpComing })
            val at = game.eggs.first { it.id == id }.pos
            right = hand(at); step(); right = hand(at, pinch = true); step(2)
            assertEquals(EggState.HELD, game.eggs.first { it.id == id }.state)
            right = hand(mouth, pinch = true); step(2); right = hand(parked); step()
        }
        fun swallowAll() = assertTrue("still chewing", run(60f) { game.mouthful == 0 })
        fun plainIds() = game.eggs.filter { it.kind == EggKind.PLAIN && it.state == EggState.NEST }.map { it.id }
    }

    @Test fun grabAndEatScores() = Sim().run {
        assertEquals("🤏 🥚", game.hud.big)
        eat(plainIds().first()); swallowAll()
        assertEquals(1, game.hud.score)
        assertTrue(names().containsAll(listOf("pick", "pop", "crunch", "gulp")))
        assertEquals(1, game.eggs.count { it.state == EggState.EATEN })
    }

    @Test fun sheSleepsUntilTheFirstEggIsEaten() = Sim().run {
        run(30f); assertEquals(HeadState.SLEEP, head0); assertFalse("wake" in names())
        eat(plainIds().first())
        assertTrue(run(10f) { head0 == HeadState.WATCH })
    }

    @Test fun greedPaysMoreForEveryEggInOneSleep() = Sim().run {
        eat(plainIds().first()); swallowAll(); assertEquals(1, game.hud.score)
        assertTrue(run(60f) { game.asleepFor > 3f })
        val ids = plainIds(); eat(ids[0]); eat(ids[1]); swallowAll()
        assertEquals("1, then 1 and 2 in the same sleep", 4, game.hud.score); assertTrue("combo" in names())
    }

    @Test fun movingWhileSheWatchesCostsAFinger() = Sim().run {
        eat(plainIds().first())
        right = hand(overNest); assertTrue(run(10f) { game.watching })
        run(.3f) // the grace after her eyes open
        var x = 0f; run(2f) { x += .5f * dt; right = hand(overNest + Vec3(x, 0f, 0f)); game.fingersRight < 5 }
        assertEquals(4, game.fingersRight); assertEquals(5, game.fingersLeft); assertEquals(9, game.hud.fingers)
        assertTrue(names().containsAll(listOf("screech", "snap", "finger")))
        assertEquals(Side.RIGHT, heard.first { it.name == "finger" }.side)
    }

    @Test fun standingStillWhileSheWatchesIsSafe() = Sim().run {
        eat(plainIds().first())
        right = hand(overNest); left = hand(Vec3(-.08f, .1f, -.05f))
        var looks = 0; var was = false
        run(40f) { if (game.watching && !was) looks++; was = game.watching; false }
        assertTrue("she looked $looks times", looks >= 3)
        assertEquals(10, game.hud.fingers)
    }

    @Test fun aHandTheHeadsetLosesIsNotPunished() = Sim().run {
        eat(plainIds().first())
        right = hand(overNest); assertTrue(run(10f) { game.watching }); run(.3f)
        right = hand(overNest, on = false); step(20)                       // tracking drops out…
        right = hand(overNest + Vec3(.12f, .05f, 0f)); run(.2f)            // …and finds the hand somewhere else
        assertEquals(10, game.hud.fingers)
    }

    @Test fun handLostOnTheWayToTheMouthCountsAsEaten() = Sim().run {
        run(1f); val egg = game.eggs.first(); right = hand(egg.pos); step(); right = hand(egg.pos, pinch = true); step(2)
        val nearMouth = mouth + Vec3(.1f, -.12f, 0f)                        // not yet in, but well on its way
        right = hand(nearMouth, pinch = true); step(2); assertEquals(EggState.HELD, game.eggs.first { it.id == egg.id }.state)
        right = hand(nearMouth, pinch = true, on = false); run(.4f)
        assertTrue(game.eggs.first { it.id == egg.id }.state in listOf(EggState.IN_MOUTH, EggState.EATEN)); assertTrue("pop" in names())
    }

    @Test fun threePlainEggsMakeABurpThatWakesHer() = Sim().run {
        repeat(3) { eat(plainIds().first()); swallowAll() }
        assertEquals(3, game.hud.gas); assertTrue("rumble" in names())
        heard.clear(); run(CFG.WARN + .3f)
        assertTrue(heard.any { it.name == "burp" && it.strength >= .55f })
        assertFalse("stifled" in names())
        assertEquals(0, game.hud.gas)
        assertTrue(head0 == HeadState.STIR || head0 == HeadState.WATCH)
    }

    @Test fun coveringYourMouthHoldsTheBurpIn() = Sim().run {
        repeat(3) { eat(plainIds().first()); swallowAll() }
        val before = game.hud.score; heard.clear()
        right = hand(mouth + Vec3(0f, 0f, -.05f)); run(CFG.WARN + .3f)
        assertTrue("stifled" in names())
        assertFalse(heard.any { it.name == "burp" && it.strength >= .55f })
        assertEquals(before + 2, game.hud.score)
    }

    @Test fun aRottenEggComesBackUp() = Sim(wave = 1).run {
        val plain = plainIds().first(); eat(plain); swallowAll(); val before = game.hud.score
        assertTrue(run(60f) { game.asleepFor > 1.5f })
        eat(game.eggs.first { it.kind == EggKind.ROTTEN }.id); run(.2f)
        assertTrue("retch" in names()); assertEquals(0, game.mouthful); assertEquals(0, game.hud.gas); assertEquals(before, game.hud.score)
        assertTrue("the noise wakes her", head0 == HeadState.STIR || head0 == HeadState.WATCH)
    }

    @Test fun droppingAnEggOverTheTableSplatsAndWakesHer() = Sim().run {
        eat(plainIds().first()); swallowAll(); assertTrue(run(60f) { game.asleepFor > 2f })
        val egg = game.eggs.first { it.state == EggState.NEST }; right = hand(egg.pos); step(); right = hand(egg.pos, pinch = true); step(2)
        right = hand(Vec3(.25f, .3f, -.1f), pinch = true); step(3); right = hand(Vec3(.25f, .3f, -.1f)); run(1f)
        assertEquals(EggState.SPLAT, game.eggs.first { it.id == egg.id }.state); assertTrue("splat" in names())
        assertTrue(head0 == HeadState.STIR || head0 == HeadState.WATCH)
    }

    @Test fun clearingTheNestBringsTheNextWave() = Sim().run {
        while (plainIds().isNotEmpty()) eat(plainIds().first())
        assertTrue(run(30f) { game.hud.phase == Phase.BETWEEN_WAVES }); assertEquals(0, game.hud.wave)
        assertTrue(run(30f) { game.hud.phase == Phase.PLAY }); assertEquals(1, game.hud.wave)
        assertEquals(WAVES[1].eggCount, game.eggs.size)
        assertEquals(2, game.eggs.count { it.kind == EggKind.ROTTEN }); assertEquals(1, game.eggs.count { it.kind == EggKind.GOLD })
        assertTrue("levelUp" in names())
    }

    @Test fun theThirdNestIsLaidOnHerCoilsAndHasTwoHeads() = Sim(wave = 2).run {
        step(); assertEquals(2, game.mom.heads.size); assertFalse(game.nestVisible)
        assertTrue("on her back, outside the bowl", game.eggs.all { hypot(it.pos.x, it.pos.z - CFG.NZ) > .12f && it.pos.y > .05f && it.pos.z > -.4f })
    }

    @Test fun theBigEggTakesBothHandsAndWins() = Sim(wave = 3).run {
        assertTrue(run(20f) { game.hud.phase == Phase.BOSS })
        val egg = game.eggs.single(); assertEquals(EggKind.BIG, egg.kind)
        assertTrue(run(60f) { game.asleepFor > 2f })
        left = hand(egg.pos + Vec3(-.05f, 0f, 0f), pinch = true); right = hand(egg.pos + Vec3(.05f, 0f, 0f), pinch = true); step(3)
        assertEquals(EggState.HELD, game.eggs.single().state)
        left = hand(mouth + Vec3(-.05f, 0f, 0f), pinch = true); right = hand(mouth + Vec3(.05f, 0f, 0f), pinch = true); step(3)
        left = hand(Vec3(-.2f, .05f, .25f)); right = hand(parked)
        assertTrue(run(20f) { game.hud.phase == Phase.WON })
        assertEquals(EggKind.BIG.points + 10 * 5, game.hud.score); assertEquals(game.hud.score, game.hud.best)
        assertTrue("megaBurp" in names())
    }

    @Test fun gameOverAtZeroFingers() = Sim().run {
        eat(plainIds().first())
        var t = 0f
        val over = run(400f) { t += dt; val wag = Vec3(kotlin.math.sin(t * 9f) * .12f, 0f, 0f); right = hand(overNest + wag); left = hand(Vec3(-.08f, .1f, -.05f) + wag); game.hud.phase == Phase.OVER }
        assertTrue(over); assertEquals(0, game.hud.fingers); assertEquals(0, game.fingersLeft); assertEquals(0, game.fingersRight)
        run(3f); assertEquals("✋ 0", game.hud.big)
        assertTrue("over" in names()); assertEquals(10, heard.count { it.name == "finger" })
        game.restart(); step(); assertEquals(10, game.hud.fingers); assertEquals(Phase.PLAY, game.hud.phase); assertEquals(0, game.hud.score)
    }

    @Test fun theIntroLaysTheEggsAndHandsOver() {
        val game = StickyFingersGame(1); var t = 0f; val heard = ArrayList<String>()
        val still = Hand(true, parked, parked + Vec3(-.04f, 0f, 0f), parked, 0f, false)
        assertEquals(Phase.INTRO, game.hud.phase)
        repeat((14 / dt).toInt()) { t += dt; game.update(Frame(dt, t, head, fwd, still, still)); heard += game.drainEvents().map { it.name } }
        assertEquals(Phase.PLAY, game.hud.phase); assertEquals(6, game.eggs.size); assertEquals(6, heard.count { it == "plop" })
        assertTrue(game.eggs.all { it.state == EggState.NEST && it.born == 1f })
    }

    @Test fun drainEventsClears() = Sim().run {
        eat(plainIds().first()); game.update(Frame(dt, time + dt, head, fwd, left, right))
        heard.clear(); step(30)
        assertTrue(heard.isNotEmpty())
        assertTrue(game.drainEvents().isEmpty())
    }

    @Test fun soundsPanWithWhereTheyHappen() {
        assertEquals(1f, panOf(Vec3(.5f, 0f, 0f)), 0f); assertEquals(-.25f, panOf(Vec3(-.1f, 0f, 0f)), 1e-6f)
    }
}
