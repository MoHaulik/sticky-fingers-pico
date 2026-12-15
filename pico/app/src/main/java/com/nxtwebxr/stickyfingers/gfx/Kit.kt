package com.nxtwebxr.stickyfingers.gfx

import android.graphics.Bitmap
import android.util.Log
import com.pico.spatial.core.ecs.DynamicShadowComponent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.GroundShadowComponent
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.resource.BlendingMode
import com.pico.spatial.core.ecs.resource.Material
import com.pico.spatial.core.ecs.resource.MaterialCullingMode
import com.pico.spatial.core.ecs.resource.MaterialTextureParameter
import com.pico.spatial.core.ecs.resource.MaterialTextureSampler
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.PhysicallyBasedMaterial
import com.pico.spatial.core.ecs.resource.SamplerWrapMode
import com.pico.spatial.core.ecs.resource.TextureResource
import com.pico.spatial.core.ecs.resource.UnlitMaterial

const val TAG = "StickyFingers"

/** Run a piece of scene set-up; if this SDK build does not like it, say so in the log and carry on with the rest. */
inline fun <T> soft(what: String, f: () -> T): T? = try { f() } catch (e: Throwable) { Log.w(TAG, "skipped: $what", e); null }

/** One drawn thing: an entity, its transform (kept so that moving it is one call), its model. */
class Node(val e: Entity, private val tc: TransformComponent, val model: ModelComponent?) {
    private var px = Float.NaN; private var py = 0f; private var pz = 0f; private var sx = Float.NaN; private var sy = 0f; private var sz = 0f
    private var q: Q? = null; private var on = true
    fun pos(v: V): Node { if (v.x != px || v.y != py || v.z != pz) { px = v.x; py = v.y; pz = v.z; tc.setPosition(v.sdk()) }; return this }
    fun rot(r: Q): Node { val o = q; if (o == null || o.x != r.x || o.y != r.y || o.z != r.z || o.w != r.w) { q = r; tc.setQuaternion(r.sdk()) }; return this }
    fun scale(v: V): Node { if (v.x != sx || v.y != sy || v.z != sz) { sx = v.x; sy = v.y; sz = v.z; tc.setScaleVector(v.sdk()) }; return this }
    fun scale(s: Float) = scale(V(s, s, s))
    /** Hidden things are switched off whole: no draw call, no shadow pass. */
    fun show(v: Boolean): Node { if (v != on) { on = v; e.enabled = v }; return this }
    val shown get() = on
    fun add(child: Node): Node { e.addChild(child.e); return child }
}

object Kit {
    /** Ask the system to ground everything solid on the real surface under it (a soft shadow on your actual table). */
    const val GROUND_SHADOWS = true

    fun group(parent: Node? = null, name: String = ""): Node {
        val e = Entity(); if (name.isNotEmpty()) soft("name") { e.setName(name) }
        val tc = TransformComponent(); e.components.set(tc); parent?.e?.addChild(e); return Node(e, tc, null)
    }
    fun node(mesh: MeshResource, mat: Material, parent: Node?, name: String = "", shadow: Boolean = true): Node {
        val e = Entity(); if (name.isNotEmpty()) soft("name") { e.setName(name) }
        val tc = TransformComponent(); e.components.set(tc); val mc = ModelComponent(mesh, mat); e.components.set(mc)
        if (shadow) { soft("shadow caster") { val s = DynamicShadowComponent(true, true, false); s.castsShadowEnabled = true; s.receivesShadowEnabled = true; s.shadowOnlyEnabled = false; e.components.set(s) }
            if (GROUND_SHADOWS) soft("ground shadow") { val s = GroundShadowComponent(true, false); s.castsShadowEnabled = true; s.receivesShadowEnabled = false; e.components.set(s) } } // the shadow she throws on your real table
        parent?.e?.addChild(e); return Node(e, tc, mc)
    }
    fun wrap(e: Entity): Node { val tc = e.components.get(TransformComponent::class.java) ?: TransformComponent().also { e.components.set(it) }; return Node(e, tc, e.components.get(ModelComponent::class.java)) }

    private fun param(t: TextureResource, repeat: Boolean): MaterialTextureParameter { val s = MaterialTextureSampler(); val m = if (repeat) SamplerWrapMode.REPEAT else SamplerWrapMode.CLAMP_TO_EDGE; s.sWrapMode = m; s.tWrapMode = m; return MaterialTextureParameter(t, s, 0) }

    /** A lit surface. Colours are 0xRRGGBB as written in the original. */
    fun pbr(color: Int = 0xffffff, rough: Float = 1f, metal: Float = 0f, map: TextureResource? = null, roughMap: TextureResource? = null, normalMap: TextureResource? = null, emissive: Int = 0, emissiveMap: TextureResource? = null,
            repeat: Boolean = false, doubleSided: Boolean = false, blend: BlendingMode = BlendingMode.OPAQUE, opacity: Float = 1f, normalScale: Float = 1f): PhysicallyBasedMaterial {
        val m = PhysicallyBasedMaterial.create(blend)
        m.setBaseColor(rgb(color, opacity)); m.setRoughness(rough); m.setMetallic(metal)
        if (map != null) soft("base map") { m.setBaseColorTextureParameter(param(map, repeat)) }
        if (roughMap != null) soft("roughness map") { m.setRoughnessTextureParameter(param(roughMap, repeat)) }
        if (normalMap != null) soft("normal map") { m.setNormalTextureParameter(param(normalMap, repeat)); m.setNormalScale(normalScale) }
        if (emissive != 0) soft("emissive") { m.setEmissiveColor(rgb(emissive)) }
        if (emissiveMap != null) soft("emissive map") { m.setEmissiveTextureParameter(param(emissiveMap, repeat)) }
        if (doubleSided) soft("culling") { m.setCullingMode(MaterialCullingMode.NONE) }
        if (opacity < 1f) soft("opacity") { m.setOpacity(opacity) }
        return m
    }
    /** Light itself: the teaching ring, the trail, a glowing eye. Added to what is behind it. */
    fun glow(color: Int, add: Boolean = true, map: TextureResource? = null): UnlitMaterial {
        val m = UnlitMaterial.create(if (add) BlendingMode.ADD else BlendingMode.OPAQUE); m.setBaseColor(rgb(color))
        if (map != null) soft("glow map") { m.setBaseColorTexture(map) }
        if (add) { soft("depth write") { m.setDepthWrite(false) }; soft("culling") { m.setCullingMode(MaterialCullingMode.NONE) } }
        return m
    }
    fun texture(b: Bitmap, name: String, data: Boolean = false) = Tex.tex(b, name, data)
}

/**
 * A mesh that changes shape (her necks, her tail, the loose bits). The SDK swaps the vertex data in place where it can;
 * where it cannot, a new mesh is made and handed to the model.
 */
class DynMesh(private val name: String, first: Geo, private val tangents: Boolean = false) {
    var mesh: MeshResource = first.mesh(name, tangents); private set
    private var inPlace = true
    fun update(g: Geo, node: Node) {
        if (inPlace) { val ok = try { mesh.replaceWithMeshModel(g.model(tangents), g.bounds()) } catch (e: Throwable) { Log.w(TAG, "replaceWithMeshModel($name) failed, rebuilding meshes instead", e); false }
            if (ok) return; inPlace = false }
        val old = mesh; mesh = g.mesh(name, tangents); node.model?.mesh = mesh; soft("close mesh") { old.close() }
    }
}
