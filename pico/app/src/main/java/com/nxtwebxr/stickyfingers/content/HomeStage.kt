package com.nxtwebxr.stickyfingers.content

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.nxtwebxr.stickyfingers.FrameSystem
import com.nxtwebxr.stickyfingers.StickyFingersApp
import com.nxtwebxr.stickyfingers.game.CFG
import com.nxtwebxr.stickyfingers.game.HudView
import com.nxtwebxr.stickyfingers.game.Phase
import com.nxtwebxr.stickyfingers.gfx.Kit
import com.nxtwebxr.stickyfingers.gfx.soft
import com.nxtwebxr.stickyfingers.scene.World
import com.pico.spatial.core.ecs.AttachmentPanelComponent
import com.pico.spatial.core.ecs.System
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.foundation.content.panelSize
import com.pico.spatial.ui.foundation.material.backgroundMaterial
import com.pico.spatial.ui.platform.LengthUnit
import com.pico.spatial.ui.platform.LocalStageUpperLimbRenderModelManager
import com.pico.spatial.ui.platform.Material
import com.pico.spatial.ui.platform.ability.UpperLimbRenderMode

private const val SLATE = "slate"

/**
 * The stage: your room in passthrough, the nest on your table, and a small slate beside it.
 * Everything in 3D lives in one SpatialView; the slate is a SpatialUI panel attached to an entity in the same scene.
 */
@Composable
fun HomeStage() {
    val ctx = LocalContext.current.applicationContext
    var hud by remember { mutableStateOf(HudView("", "", 0, 0, 10, 0, CFG.GAS, 0, Phase.INTRO)) }
    var hint by remember { mutableStateOf("") }

    // your hands are your own: ask the system to keep your real hands visible in front of everything we draw
    val limbs = LocalStageUpperLimbRenderModelManager.current
    LaunchedEffect(limbs) { soft("upper limb mode") { limbs.setUpperLimbRenderMode(UpperLimbRenderMode.Visible) } }

    // leaving the stage (the system menu, taking the headset off) quietens it; coming back picks the tracking up again
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, ev -> when (ev) { Lifecycle.Event.ON_PAUSE -> StickyFingersApp.world?.pause(); Lifecycle.Event.ON_RESUME -> StickyFingersApp.world?.resume(); else -> {} } }
        owner.lifecycle.addObserver(obs); onDispose { owner.lifecycle.removeObserver(obs) }
    }
    DisposableEffect(Unit) {
        soft("register frame system") { System.register(FrameSystem::class.java) }
        onDispose { StickyFingersApp.world?.pause(); soft("unregister frame system") { System.unregister(FrameSystem::class.java) }; StickyFingersApp.world?.tracking?.stop(); StickyFingersApp.world = null }
    }
    // the frame clock of last resort, and the slate's text
    LaunchedEffect(Unit) {
        while (true) withFrameNanos {
            StickyFingersApp.tick(false)
            StickyFingersApp.world?.let { w -> if (w.hud != hud) hud = w.hud; if (w.hint != hint) hint = w.hint }
        }
    }

    val size = panelSize(24f, 11f, LengthUnit.Centimeters)
    SpatialView(
        attachments = { AttachmentPanel(SLATE, size, AttachmentPanelComponent.Alignment.CENTER) { Slate(hud, hint) } },
    ) { content, attachments ->
        val root = Kit.group(null, "stickyfingers"); content.addEntity(root.e)
        val world = World(ctx, root)
        world.hudEntity = soft("slate entity") { attachments.entity(SLATE)?.let { Kit.wrap(it) } }
        world.build(StickyFingersApp.USE_DEMO)
        StickyFingersApp.world = world
    }
}

/** The slate: emoji-first like the original. The headline, the line under it, and what you have: score, best, fingers, gas. */
@Composable
private fun Slate(h: HudView, hint: String) {
    Box(Modifier.fillMaxSize().backgroundMaterial(style = Material.Thick), contentAlignment = Alignment.Center) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(if (hint.isNotEmpty()) hint else h.big.ifEmpty { "Sticky Fingers" }, fontSize = 30.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, maxLines = 1, color = Color.White)
            if (h.small.isNotEmpty() && hint.isEmpty()) Text(h.small, fontSize = 16.sp, textAlign = TextAlign.Center, maxLines = 1, color = Color(0xFFE8E2D0))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                Text("🥚 ${h.score}", fontSize = 14.sp, color = Color.White)
                Text("★ ${h.best}", fontSize = 14.sp, color = Color(0xFFFFD860))
                Text("✋ ${h.fingers}", fontSize = 14.sp, color = if (h.fingers <= 3) Color(0xFFFF6A5A) else Color.White)
                Text("💨 " + "●".repeat(h.gas.coerceIn(0, h.gasMax)) + "○".repeat((h.gasMax - h.gas).coerceAtLeast(0)), fontSize = 14.sp, color = Color.White)
                Text(if (h.wave >= 3) "👑" else "${h.wave + 1}/3", fontSize = 14.sp, color = Color(0xFFB8B2A0))
            }
            if (h.phase == Phase.WON || h.phase == Phase.OVER) Text("🤏 ↻", fontSize = 14.sp, color = Color(0xFFFFE2A8))
        }
    }
}
