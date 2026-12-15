package com.nxtwebxr.stickyfingers

import android.util.Log
import com.nxtwebxr.stickyfingers.gfx.TAG
import com.nxtwebxr.stickyfingers.scene.World
import com.pico.spatial.core.ecs.SceneUpdateContext
import com.pico.spatial.core.ecs.System

/**
 * The frame loop. The scene's own clock ([FrameSystem], an ECS System the engine calls once a frame) drives it; if on some
 * build that never calls, the Compose frame clock in HomeStage takes over. Either way [tick] runs once per frame on the main thread.
 */
object StickyFingersApp {
    /** true: run the scene on the little stand-in rules in demo/DemoGame.kt instead of the real game (for debugging the look only). */
    const val USE_DEMO = false

    @Volatile var world: World? = null
    private var last = 0L; private var lastSystem = 0L; private var frames = 0; private var fpsT = 0L; private var worst = 0f

    val systemAlive get() = java.lang.System.nanoTime() - lastSystem < 500_000_000L

    fun tick(fromSystem: Boolean) {
        if (android.os.Looper.myLooper() != android.os.Looper.getMainLooper()) return // the scene may only be touched from the main thread; if the engine calls from another, the Compose clock drives instead
        val now = java.lang.System.nanoTime()
        if (fromSystem) lastSystem = now else if (systemAlive) return
        if (last != 0L && now - last < 3_000_000L) return // a second scene asking in the same frame
        val dt = if (last == 0L) 1f / 72 else ((now - last) / 1e9f).coerceIn(.001f, .1f); last = now
        val w = world ?: return
        try { w.tick(dt) } catch (e: Throwable) { Log.e(TAG, "frame failed", e) }
        // 72 frames a second is the budget: say so in the log when it is missed
        frames++; if (dt > worst) worst = dt
        if (now - fpsT > 5_000_000_000L) { if (fpsT != 0L) Log.i(TAG, "fps ${"%.1f".format(frames / ((now - fpsT) / 1e9f))}, worst frame ${"%.1f".format(worst * 1000)} ms, loop: ${if (fromSystem) "ecs" else "compose"}"); fpsT = now; frames = 0; worst = 0f }
    }
}

class FrameSystem : System() {
    override fun update(context: SceneUpdateContext) = StickyFingersApp.tick(true)
}
