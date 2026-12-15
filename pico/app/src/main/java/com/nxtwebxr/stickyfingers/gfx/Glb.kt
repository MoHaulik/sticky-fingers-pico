package com.nxtwebxr.stickyfingers.gfx

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import org.json.JSONObject
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Just enough glTF-binary to read assets/twigs.glb (three scanned dry branches from Poly Haven, CC0, one material with
 * colour, normal and occlusion/roughness maps): positions, normals, uv, indices and the embedded images.
 * Reading it ourselves means the twigs can be straightened, cut to length and woven into one mesh, exactly as game.js does.
 */
class Glb(bytes: ByteArray) {
    class Mesh(val geo: Geo, val name: String)
    val meshes = ArrayList<Mesh>()
    var baseColor: Bitmap? = null; var normal: Bitmap? = null; var orm: Bitmap? = null

    init {
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        require(bb.getInt(0) == 0x46546C67) { "not a glb" }
        val jsonLen = bb.getInt(12); val json = JSONObject(String(bytes, 20, jsonLen, Charsets.UTF_8)); val bin = 20 + jsonLen + 8
        val views = json.getJSONArray("bufferViews"); val acc = json.getJSONArray("accessors")
        fun view(i: Int): Pair<Int, Int> { val v = views.getJSONObject(i); return (bin + v.optInt("byteOffset", 0)) to v.getInt("byteLength") }
        fun stride(i: Int, def: Int) = views.getJSONObject(i).optInt("byteStride", 0).let { if (it == 0) def else it }
        fun floats(a: Int, comps: Int): FloatArray { val o = acc.getJSONObject(a); val vi = o.getInt("bufferView"); val (off, _) = view(vi); val base = off + o.optInt("byteOffset", 0); val n = o.getInt("count"); val st = stride(vi, comps * 4)
            return FloatArray(n * comps) { bb.getFloat(base + (it / comps) * st + (it % comps) * 4) } }
        fun ints(a: Int): IntArray { val o = acc.getJSONObject(a); val vi = o.getInt("bufferView"); val (off, _) = view(vi); val base = off + o.optInt("byteOffset", 0); val n = o.getInt("count")
            return when (o.getInt("componentType")) { 5121 -> IntArray(n) { bb.get(base + it).toInt() and 0xff }; 5123 -> IntArray(n) { bb.getShort(base + it * 2).toInt() and 0xffff }; else -> IntArray(n) { bb.getInt(base + it * 4) } } }
        val nodes = json.getJSONArray("nodes"); val ms = json.getJSONArray("meshes")
        for (ni in 0 until nodes.length()) {
            val node = nodes.getJSONObject(ni); if (!node.has("mesh")) continue
            val prims = ms.getJSONObject(node.getInt("mesh")).getJSONArray("primitives")
            for (pi in 0 until prims.length()) {
                val pr = prims.getJSONObject(pi); val at = pr.getJSONObject("attributes"); val g = Geo()
                val p = floats(at.getInt("POSITION"), 3); val n = if (at.has("NORMAL")) floats(at.getInt("NORMAL"), 3) else null; val t = if (at.has("TEXCOORD_0")) floats(at.getInt("TEXCOORD_0"), 2) else null
                for (i in 0 until p.size / 3) g.v(p[i * 3], p[i * 3 + 1], p[i * 3 + 2], n?.get(i * 3) ?: 0f, n?.get(i * 3 + 1) ?: 1f, n?.get(i * 3 + 2) ?: 0f, t?.get(i * 2) ?: 0f, t?.get(i * 2 + 1) ?: 0f)
                if (pr.has("indices")) for (i in ints(pr.getInt("indices"))) g.idx.add(i) else for (i in 0 until g.count) g.idx.add(i)
                if (n == null) g.computeNormals()
                meshes.add(Mesh(g, node.optString("name")))
            }
        }
        fun image(texIndex: Int): Bitmap? { if (texIndex < 0) return null
            val img = json.getJSONArray("images").getJSONObject(json.getJSONArray("textures").getJSONObject(texIndex).getInt("source")); val (off, len) = view(img.getInt("bufferView"))
            return BitmapFactory.decodeByteArray(bytes, off, len) }
        val mat = json.optJSONArray("materials")?.optJSONObject(0)
        if (mat != null) {
            val pbr = mat.optJSONObject("pbrMetallicRoughness")
            baseColor = image(pbr?.optJSONObject("baseColorTexture")?.optInt("index", -1) ?: -1)
            orm = image(pbr?.optJSONObject("metallicRoughnessTexture")?.optInt("index", -1) ?: -1)
            normal = image(mat.optJSONObject("normalTexture")?.optInt("index", -1) ?: -1)
        }
    }
}
