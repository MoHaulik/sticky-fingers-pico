// STICKY FINGERS · her. A heap of coils behind the nest, a tail round the front of it, one neck (later two) that moves like something alive.
// The body, the necks and the tail are tubes rebuilt every frame round a moving spine: she breathes, a swallowed finger travels down her throat, her hood spreads when she is awake.
import { at, THREE, V, T, S, PI, TAU, ADD, add, mat, merge, moved, lathe, mergeBufferGeometries, clamp, lerp, rand, sm, head as eye, H, blood } from './core.js';
import { hideMaps, irisTex } from './tex.js';
import { SFX } from './sfx.js';

const Xv = new V(1, 0, 0), UP = new V(0, 1, 0), BACK = new V(0, 0, -1), Zv = new V(0, 0, 1), Yv = new V(0, 1, 0), _a = new V(), _b = new V(), _d = new V(), _tp = new V(), _lk = new V(), _fw = new V(), _m = new THREE.Matrix4(), _q = new THREE.Quaternion(), _qr = new THREE.Quaternion();
export const HS = 1.22; // how big her head is, against the 12 cm it is modelled at
const HM = hideMaps(), HH = hideMaps({ cols: 16, rows: 16, belly: false });
const hide = new THREE.MeshStandardMaterial({ ...HM, roughness: 1, normalScale: new THREE.Vector2(.9, .9) }), hideH = new THREE.MeshStandardMaterial({ ...HH, roughness: .92, normalScale: new THREE.Vector2(.8, .8) });
const horn = mat(0x191915, { roughness: .32 }), eyeM = mat(0xffffff, { map: irisTex(), roughness: .12, clearcoat: 1, clearcoatRoughness: .02, envMapIntensity: 1.5 }), _em = (eyeM.emissiveMap = eyeM.map), mouthM = new THREE.MeshPhysicalMaterial({ vertexColors: true, roughness: .5, clearcoat: .4, clearcoatRoughness: .35, envMapIntensity: .12, specularIntensity: .3, emissive: 0x262626, side: THREE.DoubleSide }); // wet
mouthM.onBeforeCompile = sh => { sh.fragmentShader = sh.fragmentShader.replace('#include <emissivemap_fragment>', '#include <emissivemap_fragment>\n totalEmissiveRadiance *= vColor;'); }; // the inside of her mouth lit faintly by its own colours: ridges, groove, gums and teeth read even in her shadow
const throatM = new THREE.MeshStandardMaterial({ vertexColors: true, roughness: .35, side: THREE.BackSide }), droolM = new THREE.MeshPhysicalMaterial({ color: 0xcfc6a8, roughness: .05, clearcoat: 1, transparent: true, opacity: .55 });
const throatG = (() => { const pts = []; for (let i = 0; i <= 14; i++) { const u = i / 14; pts.push(new THREE.Vector2((.017 - .011 * u) * (1 + .09 * Math.sin(u * 40)), u * .075)); } const g = new THREE.LatheGeometry(pts, 16).rotateX(-PI / 2), p = g.attributes.position, a = new Float32Array(p.count * 3), c0 = new THREE.Color(0x6a1418).convertSRGBToLinear();
  for (let i = 0; i < p.count; i++) { const k = Math.max(0, 1 + p.getZ(i) / .05); a[i * 3] = c0.r * k; a[i * 3 + 1] = c0.g * k; a[i * 3 + 2] = c0.b * k; } g.setAttribute('color', new THREE.BufferAttribute(a, 3)); return g; })(); // her gullet: ringed, red at the mouth and black where it goes down
const rimM = mat(0x070806, { roughness: .8, envMapIntensity: .2 }), bubbleM = new THREE.MeshStandardMaterial({ color: 0, roughness: .03, envMapIntensity: 3.5, ...ADD });

class Tube { // rings of vertices round a spine. c: the spine, r: its radius at each ring, w: how much wider than tall (a hood)
  constructor(n, m, material, tile = .36) { this.n = n; this.m = m; this.tile = tile; const k = n * (m + 1), idx = [];
    for (let i = 0; i < n - 1; i++) for (let j = 0; j < m; j++) { const a = i * (m + 1) + j, b = a + m + 1; idx.push(a, b, a + 1, b, b + 1, a + 1); }
    const g = this.geo = new THREE.BufferGeometry(); g.setAttribute('position', new THREE.BufferAttribute(new Float32Array(k * 3), 3)); g.setAttribute('normal', new THREE.BufferAttribute(new Float32Array(k * 3), 3)); g.setAttribute('uv', new THREE.BufferAttribute(new Float32Array(k * 2), 2)); g.setIndex(idx);
    this.mesh = add(g, material); this.mesh.frustumCulled = false; this.c = [...Array(n)].map(() => new V()); this.r = new Float32Array(n).fill(.03); this.w = new Float32Array(n).fill(1); this.N = [...Array(n)].map(() => new V()); this.B = [...Array(n)].map(() => new V()); }
  update(ref, carry = false) { // ref: where her back points. carry: hand the frame on from ring to ring, so a neck can point anywhere without twisting
    const { n, m, c, r, w, N, B } = this, P = this.geo.attributes.position.array, Q = this.geo.attributes.normal.array, U = this.geo.attributes.uv.array; let len = 0;
    for (let i = 0; i < n; i++) { const tn = _a.copy(c[Math.min(n - 1, i + 1)]).sub(c[Math.max(0, i - 1)]).normalize(), nn = N[i]; nn.copy(carry && i ? N[i - 1] : ref); nn.addScaledVector(tn, -nn.dot(tn)); if (nn.lengthSq() < .001) nn.copy(i ? N[i - 1] : UP); nn.normalize(); B[i].crossVectors(nn, tn);
      if (i) len += c[i].distanceTo(c[i - 1]); const ri = r[i], wi = w[i];
      for (let j = 0; j <= m; j++) { const a = j / m * TAU, cs = Math.cos(a), sn = Math.sin(a), o = (i * (m + 1) + j) * 3, o2 = (i * (m + 1) + j) * 2, bx = B[i].x, by = B[i].y, bz = B[i].z;
        P[o] = c[i].x + (nn.x * cs + bx * sn * wi) * ri; P[o + 1] = c[i].y + (nn.y * cs + by * sn * wi) * ri; P[o + 2] = c[i].z + (nn.z * cs + bz * sn * wi) * ri;
        const nx = nn.x * cs * wi + bx * sn, ny = nn.y * cs * wi + by * sn, nz = nn.z * cs * wi + bz * sn, l = 1 / Math.hypot(nx, ny, nz); Q[o] = nx * l; Q[o + 1] = ny * l; Q[o + 2] = nz * l; U[o2] = j / m; U[o2 + 1] = len / this.tile; } }
    this.geo.attributes.position.needsUpdate = this.geo.attributes.normal.needsUpdate = this.geo.attributes.uv.needsUpdate = true; }
}

// a horn: a tapered tube that sweeps back as it grows, with growth rings round it. Pointing +y from the origin
function hornG(L, r, curl = .5, m = 7, n = 12) { const P = [], N = [], U = [], I = [], c = new V(), t = new V(), a = new V(), b = new V(), o = new V();
  for (let i = 0; i <= n; i++) { const u = i / n; c.set(0, L * u * (1 - .3 * curl * u), -L * curl * u * u); t.set(0, L * (1 - .6 * curl * u), -2 * L * curl * u).normalize(); a.set(1, 0, 0); b.crossVectors(t, a).normalize();
    const rr = r * Math.pow(1 - u, .85) * (1 + .07 * Math.sin(u * 34) * (1 - u)) + r * .04;
    for (let j = 0; j <= m; j++) { const q = j / m * TAU, cs = Math.cos(q), sn = Math.sin(q); o.copy(a).multiplyScalar(cs * 1.12).addScaledVector(b, sn); P.push(c.x + o.x * rr, c.y + o.y * rr, c.z + o.z * rr); o.normalize(); N.push(o.x, o.y, o.z); U.push(j / m, u); } }
  for (let i = 0; i < n; i++) for (let j = 0; j < m; j++) { const p = i * (m + 1) + j, q = p + m + 1; I.push(p, q, p + 1, q, q + 1, p + 1); }
  const g = new THREE.BufferGeometry(); g.setAttribute('position', new THREE.Float32BufferAttribute(P, 3)); g.setAttribute('normal', new THREE.Float32BufferAttribute(N, 3)); g.setAttribute('uv', new THREE.Float32BufferAttribute(U, 2)); g.setIndex(I); return g; }

// ── the heap: one long body, round the back of the nest twice ──
const BP = [[.179, .034, -.186], [.212, .04, -.262], [.236, .05, -.36], [.215, .05, -.47], [.12, .05, -.565], [0, .05, -.59], [-.12, .05, -.565], [-.215, .05, -.47], [-.232, .05, -.39], [-.17, .05, -.335], [-.06, .05, -.318], [.05, .052, -.325], [.13, .07, -.36], [.14, .095, -.43], [.08, .1, -.5], [0, .1, -.515], [-.09, .1, -.49], [-.12, .105, -.43], [-.085, .115, -.39], [-.05, .128, -.388]];
const body = new Tube(112, 12, hide), bodyR = new Float32Array(112);
new THREE.CatmullRomCurve3(BP.map(p => new V(...p)), false, 'catmullrom', .5).getSpacedPoints(111).forEach((p, i) => { body.c[i].copy(p); const s = i / 111; bodyR[i] = body.r[i] = lerp(.034, .052, sm(0, .12, s)) - .008 * sm(.6, 1, s); });
body.update(UP);
add(merge([...Array(55)].map((_, k) => { const i = k * 2 + 1, s = i / 111, hgt = lerp(.012, .03, sm(.05, .45, s)) * (.7 + .6 * Math.abs(Math.sin(k * 12.9898))), g = hornG(hgt * 1.1, .0052, .55, 6, 8).translate(0, -.003, 0); // a ridge of hooked spines down her back
  g.applyMatrix4(_m.compose(_a.copy(body.c[i]).addScaledVector(body.N[i], body.r[i]), _q.setFromUnitVectors(Yv, _b.copy(body.N[i]).addScaledVector(_d.copy(body.c[i + 1]).sub(body.c[i]).normalize(), -.5).normalize()), _d.set(1, 1, 1))); return g; })), horn);

// ── a head ──
const sphereZ = (r, a, b) => new THREE.SphereGeometry(r, a, b).rotateY(-PI / 2); // the seam goes to the back of the skull
function planar(g) { const p = g.attributes.position, uv = g.attributes.uv; for (let i = 0; i < p.count; i++) uv.setXY(i, p.getX(i) / .05 + .5, p.getZ(i) / .05 + .5); return g; }
const EYES = [{ p: [-.0212, .0096, .03], d: [-.55, .25, .8], r: .0088 }, { p: [.0212, .0096, .03], d: [.55, .25, .8], r: .0088 }, { p: [0, .0262, .012], d: [0, .4, .92], r: .0108, third: true }]; // the third one stands up out of the top of her skull, on its own mound // sunk into the skull, under the brow
const skullG = (() => { const g = sphereZ(1, 28, 18), p = g.attributes.position;
  for (let i = 0; i < p.count; i++) { let x = p.getX(i), y = p.getY(i), z = p.getZ(i); const f = sm(0, 1, z), ax = Math.abs(x);
    if (y > 0) y += .36 * Math.exp(-((z - .13) ** 2 / .018 + x * x / .022)) + .12 * Math.exp(-((z - .2) ** 2 / .14 + (ax - .66) ** 2 / .025)) - .06 * Math.exp(-((z - .45) ** 2 / .08 + ax * ax / .05)) + .08 * Math.exp(-((z - .88) ** 2 / .006 + (ax - .28) ** 2 / .015)); // a long hard brow ridge over each eye, a groove down the snout between them, small nostrils
    p.setXYZ(i, x * .038 * (1 - .52 * f) * (1 + .1 * sm(-.2, -.9, z)) * (1 + .22 * Math.exp(-((z + .15) ** 2 / .06))), y > 0 ? y * .027 * (1 - .42 * sm(.15, 1, z)) : y * .007, z > 0 ? z * .08 : z * .044); }
  g.computeVertexNormals(); const parts = [g];
  for (const e of EYES) parts.push(new THREE.SphereGeometry(e.r * 1.01, 14, 7, 0, TAU, PI / 2, PI / 2).rotateX(.3).applyMatrix4(_m.compose(_a.set(...e.p), _q.setFromUnitVectors(Zv, _b.set(...e.d).normalize()), _d.set(1, 1, 1)))); // lower lids
  return planar(merge(parts)); })();
const crestG = merge([[0, .026, -.004, .016, -.5], [0, .025, -.02, .022, -.75], [0, .021, -.034, .018, -1], [-.024, .013, -.03, .034, -1.15, .5], [.024, .013, -.03, .034, -1.15, -.5], [-.03, .019, .02, .009, -.2, .7], [.03, .019, .02, .009, -.2, -.7]].map(([x, y, z, hgt, rx, rz = 0]) => moved(hornG(hgt * 1.25, hgt * .17, hgt > .03 ? .75 : .45), x, y, z, rx, 0, rz))); // crest, two horns, a spike over each eye
const jawG = (() => { const g = sphereZ(1, 22, 12), p = g.attributes.position; for (let i = 0; i < p.count; i++) { const x = p.getX(i), y = p.getY(i), z = p.getZ(i), f = sm(0, 1, z); p.setXYZ(i, x * .0335 * (1 - .5 * f), (y < 0 ? y * .0155 * (1 - .35 * f) : y * .0035) - .003, (z > 0 ? z * .076 : z * .034) + .02); } g.computeVertexNormals(); return planar(merge([g])); })();
const paint = (g, hex) => { g = g.index ? g.toNonIndexed() : g; const n = g.attributes.position.count, a = new Float32Array(n * 3), c = new THREE.Color(hex).convertSRGBToLinear(); for (let i = 0; i < n; i++) { a[i * 3] = c.r; a[i * 3 + 1] = c.g; a[i * 3 + 2] = c.b; } g.setAttribute('color', new THREE.BufferAttribute(a, 3)); return g; };
const toothG = (hgt, r, curl) => { const g = hornG(hgt, r, curl, 8, 6).toNonIndexed(), p = g.attributes.position, n = p.count, a = new Float32Array(n * 3), c0 = new THREE.Color(0x4a2a1c).convertSRGBToLinear(), c1 = new THREE.Color(0xe6dcc0).convertSRGBToLinear(), c = new THREE.Color(); for (let i = 0; i < n; i++) { c.copy(c0).lerp(c1, sm(0, .75, p.getY(i) / hgt)); a[i * 3] = c.r; a[i * 3 + 1] = c.g; a[i * 3 + 2] = c.b; } g.setAttribute('color', new THREE.BufferAttribute(a, 3)); return g; };
const tooth = (x, y, z, hgt, r, down, curl = .35) => moved(toothG(hgt, r, curl), x, y, z, 0, 0, down ? PI : 0), hw = (z, w = .038, l = .08) => w * (1 - .52 * sm(0, 1, z / l));
const outline = (w, l, back) => { const s = new THREE.Shape(), pts = []; for (let i = 0; i <= 14; i++) { const z = lerp(back, l * .97, i / 14); pts.push([hw(z, w, l) * .88 * (i === 14 ? .35 : 1), z]); } s.moveTo(-pts[0][0], pts[0][1]); pts.forEach(([x, z]) => s.lineTo(x, z)); pts.reverse().forEach(([x, z]) => s.lineTo(-x, z)); return new THREE.ShapeGeometry(s).rotateX(PI / 2); };
const gum = (w, l, y, z0, z1, k) => { const pts = [...Array(9)].map((_, i) => { const z = lerp(z1, z0, i / 8); return new V(-hw(z, w, l) * k, 0, z); }).concat([...Array(9)].map((_, i) => { const z = lerp(z0, z1, i / 8); return new V(hw(z, w, l) * k, 0, z); })); return paint(new THREE.TubeGeometry(new THREE.CatmullRomCurve3(pts, true), 64, .0021, 8, true).scale(1, .42, 1).translate(0, y, 0), 0x2c070b); }; // a low ridge of gum along each row of teeth, closed round the front
const SKW = zs => (.038 * (1 - .52 * sm(0, 1, zs)) * (1 + .1 * sm(-.2, -.9, zs)) * (1 + .22 * Math.exp(-((zs + .15) ** 2) / .06)));
const upP = (e, zs, out = .0004) => { const r = Math.sqrt(Math.max(0, 1 - zs * zs)); return new V(e * r * SKW(zs), -.007 * r * Math.sqrt(Math.max(0, 1 - e * e)) - out, zs > 0 ? zs * .08 : zs * .044); }; // a point on the underside of her skull: e 0 the middle, 1 her lip
const loP = (e, zs, out = .0007) => { const r = Math.sqrt(Math.max(0, 1 - zs * zs)); return new V(e * r * .0335 * (1 - .5 * sm(0, 1, zs)), .0035 * r * Math.sqrt(Math.max(0, 1 - e * e)) - .003 + out, (zs > 0 ? zs * .076 : zs * .034) + .02); }; // and on the top of her jaw
function lining(P, z0, z1, eM, up) { const NX = 18, NZ = 36, A = new THREE.Color(0x3c0810), B = new THREE.Color(0x7e2a34), K = new THREE.Color(0x14020a), c = new THREE.Color(), pos = [], col = [];
  for (let j = 0; j <= NZ; j++) for (let i = 0; i <= NX; i++) { const e = (i / NX * 2 - 1) * eM, ae = Math.abs(e), zs = lerp(z0, z1, j / NZ), p = P(ae, zs); p.x *= e < 0 ? -1 : 1;
    const rid = Math.max(0, Math.sin(p.z * 330)) ** 3 * (1 - ae / eM) * sm(z0, z0 + .3, zs) * (1 - sm(z1 - .3, z1, zs)), g = Math.exp(-(e * e) / .012); p.y += (up ? -.0006 : .0004) * rid + (up ? .0003 : -.0003) * g;
    c.copy(A).lerp(B, rid * .6 + .22 * (1 - ae / eM)).lerp(K, g * .5 + (ae / eM) ** 6 * .3); c.convertSRGBToLinear(); pos.push(p.x, p.y, p.z); col.push(c.r, c.g, c.b); }
  const g = new THREE.BufferGeometry(), idx = [], uv = []; for (let k = 0; k < pos.length / 3; k++) uv.push((k % (NX + 1)) / NX, Math.floor(k / (NX + 1)) / NZ);
  for (let j = 0; j < NZ; j++) for (let i = 0; i < NX; i++) { const q = j * (NX + 1) + i; idx.push(q, q + NX + 1, q + 1, q + 1, q + NX + 1, q + NX + 2); }
  g.setAttribute('position', new THREE.Float32BufferAttribute(pos, 3)); g.setAttribute('color', new THREE.Float32BufferAttribute(col, 3)); g.setAttribute('uv', new THREE.Float32BufferAttribute(uv, 2)); g.setIndex(idx); g.computeVertexNormals(); return g.toNonIndexed(); }
function gumLine(P, z0, z1, e, out) { const pts = []; for (let i = 0; i <= 12; i++) pts.push(P(e * (1 - .9 * sm(.85, 1, i / 12)), lerp(z0, z1, i / 12), out)); for (let i = 11; i >= 0; i--) { const p = P(e * (1 - .9 * sm(.85, 1, i / 12)), lerp(z0, z1, i / 12), out); p.x = -p.x; pts.push(p); }
  return paint(new THREE.TubeGeometry(new THREE.CatmullRomCurve3(pts), 90, .0015, 8, false), 0x5a1420); } // a ridge of gum along the lip line, round the front, the ends hidden at the back of her mouth
const IV = 0xf2e8cc, FL = 0x2a0508, mouthUpG = (() => { const ps = [lining(upP, -.6, .96, .84, true)];
  for (const s of [-1, 1]) { for (let i = 0; i < 11; i++) { const zs = lerp(-.4, .86, i / 10), r = Math.sqrt(1 - zs * zs), p = upP(.8, zs, .0006); ps.push(tooth(s * p.x, p.y, p.z, (.0062 + .0016 * Math.sin(i * 2.1)) * (.55 + .5 * r), .0024 * (.6 + .4 * r), true)); }
    { const p = upP(.58, .66, .0008); ps.push(tooth(s * p.x, p.y, p.z, .0105, .0028, true, .5)); } // a fang each side
    for (let i = 0; i < 6; i++) { const zs = lerp(-.25, .55, i / 5), p = upP(.42, zs, .0006); ps.push(tooth(s * p.x, p.y, p.z, .0042 + .001 * Math.sin(i * 2.7), .0017, true, .6)); } } // and the inner row, hooked back, as a snake has
  return mergeBufferGeometries(ps); })();
const mouthLoG = (() => { const ps = [lining(loP, -.5, .96, .84, false)];
  for (const s of [-1, 1]) for (let i = 0; i < 10; i++) { const zs = lerp(-.3, .86, i / 9), r = Math.sqrt(1 - zs * zs), p = loP(.8, zs, .0006); ps.push(tooth(s * p.x, p.y, p.z, (.0052 + .0014 * Math.sin(i * 1.7 + 1)) * (.55 + .5 * r), .0022 * (.6 + .4 * r), false)); }
  return mergeBufferGeometries(ps); })();
const palateG = (() => { const q = skullG.index ? skullG.toNonIndexed() : skullG.clone(), p = q.attributes.position, out = [];
  for (let i = 0; i < p.count; i += 3) { if (p.getY(i) > 1e-5 || p.getY(i + 1) > 1e-5 || p.getY(i + 2) > 1e-5) continue; for (let j = 0; j < 3; j++) out.push(p.getX(i + j), p.getY(i + j) - .00025, p.getZ(i + j)); }
  const g = new THREE.BufferGeometry(); g.setAttribute('position', new THREE.Float32BufferAttribute(out, 3)); g.computeVertexNormals(); return paint(g, FL); })(); // the roof of her mouth reaches right out to her lips
const tongueG = (() => { const grad = (g, c0, c1, y0, y1) => { g = g.index ? g.toNonIndexed() : g; const p = g.attributes.position, a = new Float32Array(p.count * 3), A = new THREE.Color(c0).convertSRGBToLinear(), B = new THREE.Color(c1).convertSRGBToLinear(), c = new THREE.Color(); for (let i = 0; i < p.count; i++) { c.copy(A).lerp(B, sm(y0, y1, p.getY(i))); a[i * 3] = c.r; a[i * 3 + 1] = c.g; a[i * 3 + 2] = c.b; } g.setAttribute('color', new THREE.BufferAttribute(a, 3)); return g; };
  const fl = g => g.scale(1, 1, .8).rotateX(PI / 2), body = grad(hornG(.07, .0036, .02, 12, 18), 0xd8708c, 0xb04866, .02, .068), tines = [-1, 1].map(s => grad(hornG(.021, .0016, .1, 8, 10).rotateZ(s * .34).translate(s * .001, .066, 0), 0xb04866, 0x6a1c34, .066, .09));
  return mergeBufferGeometries([fl(body), ...tines.map(fl), fl(paint(new THREE.SphereGeometry(.0048, 12, 8).scale(1, 1.6, .7), 0xc85a78))]); })(); // a snake's tongue: long, thin, dark, forked a third of the way from the tip
const ballG = r => { const g = new THREE.SphereGeometry(r, 16, 12), p = g.attributes.position, uv = g.attributes.uv; for (let i = 0; i < p.count; i++) uv.setXY(i, p.getX(i) / (r * 1.44) + .5, p.getY(i) / (r * 1.44) + .5); return g; };
const nocast = m => { m.castShadow = false; return m; };

function mkHead(side) { const g = new THREE.Group(); g.scale.setScalar(HS); T.add(g); add(skullG, hideH, 0, 0, 0, g); nocast(add(crestG, horn, 0, 0, 0, g)); nocast(add(mouthUpG, mouthM, 0, 0, 0, g)); nocast(add(palateG, mouthM, 0, 0, 0, g)); nocast(add(throatG, throatM, 0, -.0045, .004, g)); const drool = [-.011, .002, .013].map(x => { const m = nocast(add(new THREE.CylinderGeometry(1, 1, 1, 5), droolM, 0, 0, 0, g)); m.visible = false; return { m, x, z: .036 + Math.abs(x) * .6 }; });
  const jaw = new THREE.Group(); jaw.position.set(0, -.0075, -.02); g.add(jaw); add(jawG, hideH, 0, 0, 0, jaw); nocast(add(mouthLoG, mouthM, 0, 0, 0, jaw)); const tongue = nocast(add(tongueG, mouthM, 0, .0032, .045, jaw)); tongue.scale.z = .05;
  const eyes = EYES.map(e => { const socket = new THREE.Group(); socket.position.set(...e.p); socket.quaternion.setFromUnitVectors(Zv, _b.set(...e.d).normalize()); g.add(socket);
    return { socket, third: !!e.third, open: 0, ball: nocast(add(ballG(e.r), eyeM, 0, 0, 0, socket)), lid: (() => { const l = nocast(add(planar(new THREE.SphereGeometry(e.r * 1.01, 18, 8, 0, TAU, 0, PI / 2)), hideH, 0, 0, 0, socket)); nocast(add(new THREE.TorusGeometry(e.r * 1.0, e.r * .07, 6, 28).rotateX(PI / 2), rimM, 0, 0, 0, l)); return l; })() }; });
  const bubble = add(new THREE.SphereGeometry(1, 16, 12), bubbleM, side * .012, .006, .082, g); bubble.visible = false;
  const neck = new Tube(18, 10, hide, .22), h = { g, jaw, tongue, eyes, bubble, neck, drool, grow: 1, side, on: true, st: 'sleep', t: 0, q: [], pos: new V(), vel: new V(), p1: new V(), p2: new V(), hood: 0, bulge: -1, sus: 0, susAt: new V(), eye3: null, fl: 1, bl: 2, bt: .8, tf: 0, bo: side > 0 ? .5 : 0,
    rest: new V(side * .205, .034 * HS, -.085), up: new V(side * .085, .27, -.2), root: new V(side < 0 ? -.05 : .055, side < 0 ? .128 : .12, side < 0 ? -.388 : -.4), rootDir: new V(side * .15, 1, .35).normalize(), biteAt: new V(), pos0: new V(), prey: null, fk: 1, bit: false,
    get pan() { return clamp(this.pos.x * 2.6, -1, 1); },
    set(st) { if (this.st === 'sleep' && st !== 'sleep' && this.bubble.visible) { this.bubble.visible = false; SFX.bubble(); } this.st = st; this.t = 0; this.q.length = 0; if (st === 'sleep') this.bt = .8; return this; },
    mouth(out) { return out.set(0, -.004, .07).applyQuaternion(this.g.quaternion).multiplyScalar(HS).add(this.pos); },
    strike(hand, k, onBite, onDone) { this.set('strike'); this.prey = hand; this.fk = k; this.bit = false; this.onBite = onBite; this.onDone = onDone; this.pos0.copy(this.pos); this.biteAt.copy(hand.tips[k]); SFX.screech(this.pan); } };
  h.pos.copy(h.rest); h.p1.copy(h.root).addScaledVector(h.rootDir, .12); h.p2.copy(h.rest); g.position.copy(h.pos); return h; }

// ── her tail: round the front of the nest, a rattle on the end. Now and then it sweeps the table ──
const TN = 24, K0 = 5.4, K1 = 3.25, tube = new Tube(TN, 9, hide, .2), rattleM = mat(0x8a7a5c, { roughness: .5 });
const rattle = add(merge([0, 1, 2, 3, 4].map(i => moved(new THREE.SphereGeometry(.0085 - i * .0011, 10, 8), 0, 0, -.004 + i * .0068, 0, 0, 0, 1, 1, .95))), rattleM);
add(new THREE.SphereGeometry(.037, 18, 12), hide, .181, .034, -.19); // where the tail leaves the heap: no seam to see through
const tail = { st: 'rest', t: 0, d: 0, tip: rattle.position, end: new V(), dir: new V(), B: [], push() { this.B.push(.3); }, pts: tube.c, hit: [false, false], next: 9,
  lay(d) { this.st = 'lay'; this.t = 0; this.d = d; }, // she lifts the end of her tail over the nest and the eggs come out of it
  sweep() { if (this.st !== 'rest') return false; this.st = 'rattle'; this.t = 0; this.hit[0] = this.hit[1] = false; SFX.rattle(1, .55); return true; },
  hits(p) { if (!(this.st === 'whip' || this.st === 'back' && this.t < .25)) return false; for (let i = 7; i < TN; i++) if (p.y < tube.c[i].y + .05 && Math.hypot(p.x - tube.c[i].x, p.z - tube.c[i].z) < tube.r[i] + .034) return true; return false; },
  update(dt) { this.t += dt; for (let j = this.B.length - 1; j >= 0; j--) if ((this.B[j] += dt * .95) > 1.12) this.B.splice(j, 1); let k = K0, lift = 0, shake = 0; const t = this.t;
    if (this.st === 'lay') { lift = sm(0, .5, t) * (1 - sm(this.d, this.d + .6, t)) * 1.3; shake = .12; if (t > this.d + .6) this.st = 'rest'; }
    else if (this.st === 'rattle') { lift = sm(0, .3, t); shake = 1; if (t > 1) { this.st = 'whip'; this.t = 0; SFX.whoosh(.5); } }
    else if (this.st === 'whip') { k = lerp(K0, K1, sm(0, .16, t)); lift = 1 - sm(0, .1, t); if (t > .2) { this.st = 'back'; this.t = 0; } }
    else if (this.st === 'back') { k = lerp(K1, K0, sm(.05, .55, t)); if (t > .6) this.st = 'rest'; }
    let x = .179, z = -.186, phi = 1.32; const ds = .36 / (TN - 1);
    for (let i = 0; i < TN; i++) { const u = i / (TN - 1), r = tube.r[i] = lerp(.034, .0075, Math.pow(u, .8)) + this.B.reduce((a, b) => a + .016 * Math.exp(-(((u - b) / .055) ** 2)), 0); tube.c[i].set(x, r + lift * .07 * sm(.4, 1, u) + shake * Math.sin(S.t * 58 + u * 9) * .006 * sm(.5, 1, u) + Math.max(0, Math.sin(S.t * .7 + 2)) * .004 * sm(.8, 1, u), z); phi += lerp(K0, k, sm(.1, .45, u)) * ds; x += Math.cos(phi) * ds; z += Math.sin(phi) * ds; }
    tube.update(UP); rattle.position.copy(tube.c[TN - 1]); this.dir.copy(tube.c[TN - 1]).sub(tube.c[TN - 2]).normalize(); this.end.copy(this.dir).multiplyScalar(.03).add(tube.c[TN - 1]); rattle.lookAt(T.localToWorld(_a.copy(tube.c[TN - 1]).multiplyScalar(2).sub(tube.c[TN - 2]))); } };

const bez = (o, a, b, c, d, u) => { const v = 1 - u; return o.set(0, 0, 0).addScaledVector(a, v * v * v).addScaledVector(b, 3 * v * v * u).addScaledVector(c, 3 * v * u * u).addScaledVector(d, u * u * u); };
function upd(h, dt) { if (h.grow < 1) h.grow = Math.min(1, h.grow + dt / 1.7); h.g.scale.setScalar(HS * lerp(.22, 1, sm(0, 1, h.grow))); const t = S.t, br = (Mom.breath + h.bo) % 1, ex = sm(.46, .6, br) * sm(1, .8, br), tp = _tp, lk = _lk; h.t += dt; while (h.q.length && h.t >= h.q[0][0]) h.q.shift()[1]();
  let k = 55, c = 10, lid = 0, lid3 = -1, jaw = 0, hood = 0, tongue = 0, roll = 0, qr = 6, snap = false, spin = false;
  switch (h.st) {
    case 'sleep': tp.copy(h.rest); tp.y += Math.sin(br * TAU) * .003; lk.set(h.rest.x + h.side * .5, h.rest.y - .012, h.rest.z + 1); roll = h.side * .42; jaw = .04 * ex; k = 30; break; // asleep her mouth is shut: no teeth on show
    case 'stir': tp.copy(h.rest); tp.y += .05 + Math.sin(t * 31) * .003; tp.z -= .02; lk.copy(eye); lid = .15 + .3 * Math.abs(Math.sin(t * 17)); lid3 = .9; hood = .45; jaw = .14; roll = h.side * .18; k = 70; break; // the third eye opens first
    case 'watch': tp.copy(h.up); tp.x += Math.sin(t * 1.25 + h.side) * .06; tp.y += Math.sin(t * 2.1 + h.side * 2) * .012; if (h.sus > .25) tp.lerp(h.susAt, .5 * sm(.25, 1, h.sus)); if (h.sus > .45 && h.tf <= 0 && Math.random() < dt * 3) { h.tf = .32; SFX.flick(h.pan); } lk.copy(h.sus > .25 ? h.susAt : eye); lid = 1 - .4 * sm(.3, 1, h.sus); hood = 1; jaw = .1 + .3 * sm(.4, 1, h.sus); qr = 9; c = 9;
      if ((h.fl -= dt) < 0) { h.fl = rand(1.2, 2.4); h.tf = .28; SFX.flick(h.pan); } if (h.tf > 0) { h.tf -= dt; tongue = 1; jaw = Math.max(jaw, .2); } break;
    case 'settle': tp.copy(h.rest); tp.y += .02; lk.set(h.rest.x + h.side * .5, h.rest.y, h.rest.z + 1); lid = .18; hood = .12; roll = h.side * .3; k = 26; c = 9; break;
    case 'roar': tp.copy(h.up); tp.y += .03; tp.z += .08; tp.x += Math.sin(t * 43) * .004; lk.copy(eye); lid = 1; hood = 1; jaw = .92 + Math.sin(t * 50) * .06; k = 90; qr = 10; break;
    case 'blown': tp.copy(h.up); tp.y += .05 + Math.sin(t * 37) * .012; tp.z -= .2; tp.x += h.side * .1 + Math.sin(t * 29 + h.side) * .014; lk.copy(tp).add(_a.set(h.side * .25 + Math.sin(t * 23) * .1, .55, .6)); lid = 1; hood = 1; jaw = .75; tongue = 1; k = 80; qr = 12; break; // the burp has her
    case 'dazed': tp.copy(h.rest); tp.z += .035; lk.set(h.rest.x + h.side * .6, h.rest.y, h.rest.z + 1); roll = h.side * 1.3; lid = .34; jaw = .4; tongue = 1; k = 22; c = 7; spin = true; break;
    case 'strike': { const u = h.t, hd = h.prey; if (hd && hd.seen) h.biteAt.copy(hd.tips[h.fk]); lk.copy(h.biteAt); lid = 1; hood = 1; qr = 30; jaw = 1;
      if (u < .13) { tp.copy(h.pos0).addScaledVector(_a.copy(h.pos0).sub(h.biteAt).normalize(), .055); tp.y += .02; k = 170; c = 18; } // she draws back
      else if (u < .23) { snap = true; h.pos.lerpVectors(h.pos0, h.biteAt, sm(.13, .225, u)); h.vel.set(0, 0, 0); } // and comes
      else { if (!h.bit) { h.bit = true; SFX.snap(h.pan); if (h.onBite) h.onBite(h); } jaw = 0; tp.copy(h.biteAt); tp.y += .012; tp.x += Math.sin((u - .23) * 75) * .016 * sm(.6, .25, u); k = 220; c = 22; // jaws shut, a shake
        if (u > .56) { h.set('eat'); const p = () => h.pan; h.q.push([.14, () => SFX.chomp(p())], [.36, () => SFX.chomp(p())], [.58, () => SFX.chomp(p())], [1, () => { SFX.hgulp(p()); h.bulge = 1; }], [1.75, () => SFX.hburp(p())], [2.4, () => { if (h.onDone) h.onDone(h); }]); } } break; }
    case 'eat': { const u = h.t; tp.copy(h.up); tp.z -= .04; tp.y += .02; if (u > .7 && u < 1.5) lk.copy(tp).add(_a.set(h.side * .1, .9, .45)); else lk.copy(eye); lid = u > 1.7 ? .8 : 1; hood = .8; qr = 8; // head back, down it goes
      jaw = u < .75 ? Math.max(0, Math.sin(u * 14.3 - .4)) * .5 : u > 1.75 && u < 2.2 ? .6 : .06; if (u < 1.1 && Math.random() < dt * 22) blood(h.mouth(_a), 2, .25, { up: -.4, life: 12, size: .003 }); break; }
    // the intro: she comes up out of the dark, looks at you, lays over the nest, yawns, and goes to sleep
    case 'rise': { const u = h.t; tp.copy(h.up); tp.z -= .04; tp.y += .02 + Math.sin(t * 1.3) * .004; lk.copy(eye); lid3 = sm(.5, 1.1, u); lid = sm(1.3, 1.9, u); hood = sm(.9, 2.2, u); jaw = .04 + .08 * sm(2.2, 2.6, u) * sm(3.2, 2.7, u); k = 16; c = 7; qr = 3;
      if (u > 2.4 && u < 2.75) { tongue = 1; jaw = Math.max(jaw, .2); } break; }
    case 'lay': tp.set(h.side * .1, .22, -.36); lk.copy(Mom.tail.tip); lid = .55; hood = .5; jaw = .06; k = 30; c = 9; qr = 4; break;
    case 'yawn': { const u = h.t; tp.copy(h.rest); tp.y += .07 * sm(0, .6, u) * sm(2.6, 1.8, u) + .012; tp.z += .02; lk.set(h.rest.x * .6, .65, h.rest.z + .35); jaw = sm(.1, .9, u) * sm(2.3, 1.5, u); lid = .45 * sm(1.4, .6, u) + .08; lid3 = .3 * sm(1, .5, u); tongue = sm(.4, .9, u) * sm(1.9, 1.3, u); hood = .6 * sm(2.4, 1.2, u); roll = h.side * .3 * sm(1.6, 2.4, u); k = 24; c = 8; qr = 3; break; }
    case 'loom': { _a.set(0, .06, -.14).sub(eye).normalize(); const d = h.loomD ?? .5, close = d < .12; tp.copy(eye).addScaledVector(_a, d); tp.x += h.side * lerp(.035, .09, sm(.1, .5, d)); tp.y += lerp(-.01, .06, sm(.1, .5, d)); lk.copy(eye); lid = 1; lid3 = 1; hood = 1; jaw = h.loomJ ?? .1; k = close ? 320 : 22; c = close ? 26 : 7.5; qr = close ? 14 : 5;
      if ((h.fl -= dt) < 0) { h.fl = rand(.6, 1.2); h.tf = .3; } if (h.tf > 0) { h.tf -= dt; tongue = 1; } break; } // coming for your face: slow, eyes on yours, tongue tasting the air in front of you; then the lunge
    default: tp.copy(h.root); lk.copy(eye); k = 40; }
  if (!snap) { h.vel.addScaledVector(_d.copy(tp).sub(h.pos), k * dt); h.vel.multiplyScalar(Math.exp(-c * dt)); h.pos.addScaledVector(h.vel, dt); }
  _q.setFromRotationMatrix(_m.lookAt(lk, h.pos, UP)); if (roll) _q.multiply(_qr.setFromAxisAngle(Zv, roll)); h.g.quaternion.slerp(_q, 1 - Math.exp(-dt * qr)); h.g.position.copy(h.pos); h.g.updateMatrixWorld(true);
  h.jaw.rotation.x = lerp(h.jaw.rotation.x, jaw * .8, 1 - Math.exp(-dt * 24)); { const r = h.jaw.rotation.x; for (const d of h.drool) { const on = r > .1 && r < .75; d.m.visible = on; if (!on) continue; _a.set(d.x, -.0068, d.z); _b.set(d.x * .9, .001, d.z - .02).applyAxisAngle(Xv, r).add(h.jaw.position); _d.copy(_b).sub(_a); const L = _d.length(); d.m.position.copy(_a).add(_b).multiplyScalar(.5); d.m.quaternion.setFromUnitVectors(Yv, _d.divideScalar(L)); const w = .0007 * (1 - r) * (1 - r); d.m.scale.set(w, L, w); } } h.tongue.scale.z = lerp(h.tongue.scale.z, Math.max(.05, tongue * (spin ? 1 : .72 + .28 * Math.sin(t * 27))), 1 - Math.exp(-dt * 30)); h.tongue.rotation.x = (.05 + Math.sin(t * 52) * .15) * sm(.3, .9, h.tongue.scale.z); h.tongue.rotation.y = Math.sin(t * 19 + h.side) * .16 * sm(.3, .9, h.tongue.scale.z); h.hood = lerp(h.hood, hood, 1 - Math.exp(-dt * 9));
  if ((h.bl -= dt) < 0) h.bl = rand(1.8, 4.5); const blink = h.bl < .11 && h.st === 'watch' ? 0 : 1, gaze = T.localToWorld(_a.copy(lk)), g3 = T.localToWorld(_b.copy(eye)); // the third eye is always on you
  for (const e of h.eyes) { e.open = lerp(e.open, (e.third && lid3 >= 0 ? lid3 : lid) * blink, 1 - Math.exp(-dt * 22)); e.lid.rotation.x = lerp(.37, -1.15, e.open);
    if (spin) _d.set(Math.cos(t * 7 + (e.third ? 2 : 0)) * .5, Math.sin(t * 7 + (e.third ? 2 : 0)) * .5, .8); else { e.socket.worldToLocal(_d.copy(e.third ? g3 : gaze)); _d.normalize(); if (_d.z < .9) { const f = .44 / (Math.hypot(_d.x, _d.y) || 1); _d.x *= f; _d.y *= f; _d.z = .9; } }
    e.ball.quaternion.slerp(_qr.setFromUnitVectors(Zv, _d.normalize()), 1 - Math.exp(-dt * 18)); }
  if (h.st === 'sleep') { h.bt -= dt; h.bubble.visible = false; h.bubble.scale.setScalar(.004 + .011 * sm(0, 1, ex) + .001 * Math.sin(t * 9)); } else h.bubble.visible = false; // a bubble at her nostril, out with every breath
  // the neck: from the heap to the back of her skull, the middle of it a beat behind both ends
  _fw.set(0, 0, 1).applyQuaternion(h.g.quaternion); const P3 = _a.copy(h.pos).addScaledVector(_fw, -.012 * HS), len = h.root.distanceTo(P3), nk = h.neck, n = nk.n;
  h.p1.lerp(_b.copy(h.root).addScaledVector(h.rootDir, len * .42), 1 - Math.exp(-dt * 7)); h.p2.lerp(_d.copy(P3).addScaledVector(_fw, -len * .36), 1 - Math.exp(-dt * 11)); if (h.bulge > -.3) h.bulge -= dt * 1.7;
  for (let i = 0; i < n; i++) { const u = i / (n - 1), p = bez(nk.c[i], h.root, h.p1, h.p2, P3, u), r = lerp(.043, .031, u) * (1 + .04 * Math.sin(br * TAU - u * 3)) + .016 * Math.exp(-(((u - h.bulge) / .12) ** 2));
    p.x += Math.sin(u * 6 - t * 2.6 + h.side) * .007 * h.hood * Math.sin(u * PI); if (p.y < r * .85) p.y = r * .85; nk.r[i] = r * lerp(.4, 1, sm(0, 1, h.grow)); nk.w[i] = 1 + h.hood * .95 * Math.exp(-(((u - .8) / .13) ** 2)); }
  nk.update(BACK, true); }

const hatchM = hideH.clone(); hatchM.color = new THREE.Color(0xc89c8c); hatchM.roughness = .34;
const shellM = mat(0xe8a070, { roughness: .6, side: THREE.DoubleSide });
const shellG = (() => { const g = new THREE.SphereGeometry(.022, 12, 6, .4, TAU * .55, 0, 1.1), p = g.attributes.position; for (let i = 0; i < p.count; i++) { const y = p.getY(i); if (y < .02) p.setY(i, y + Math.abs(Math.sin(i * 7.31)) * .006); } g.computeVertexNormals(); return g; })();
export function mkHatchling() { const g = new THREE.Group(), root = new THREE.Group(); root.scale.setScalar(.72); g.add(root);
  const hg = new THREE.Group(); hg.scale.setScalar(.38); hg.position.set(0, .009, 0); root.add(hg); add(skullG, hatchM, 0, 0, 0, hg); nocast(add(mouthUpG, mouthM, 0, 0, 0, hg)); nocast(add(palateG, mouthM, 0, 0, 0, hg));
  const jaw = new THREE.Group(); jaw.position.set(0, -.0075, -.02); hg.add(jaw); add(jawG, hatchM, 0, 0, 0, jaw); nocast(add(mouthLoG, mouthM, 0, 0, 0, jaw));
  for (const e of EYES) { const s = new THREE.Group(); s.position.set(...e.p); s.quaternion.setFromUnitVectors(Zv, _b.set(...e.d).normalize()); hg.add(s); nocast(add(ballG(e.r * 1.55), eyeM, 0, 0, e.r * .55, s)); }
  const cap = nocast(add(shellG, shellM, .008, .012, -.03, hg)); cap.rotation.set(-.9, .4, .5);
  const tube = new Tube(14, 8, hatchM, .09); root.add(tube.mesh); const R = [...Array(14)].map((_, i) => lerp(.0072, .0012, sm(4, 13, i)) + .0034 * Math.exp(-((i - 4) ** 2) / 4));
  return { g, update(t) { const ph = t * 15; for (let i = 0; i < 14; i++) { const r = tube.r[i] = R[i]; tube.c[i].set(Math.sin(ph - i * .8) * .0075 * sm(0, 5, i), r, -.008 - i * .0052); }
    tube.update(UP); hg.rotation.y = Math.sin(ph + .9) * .22; hg.rotation.x = -.15 - Math.max(0, Math.sin(t * 7)) * .2; jaw.rotation.x = .1 + Math.max(0, Math.sin(t * 9)) * .45; } }; }
export const Mom = { heads: [mkHead(-1), mkHead(1)], tail, body, breath: 0, snore: true, heave: 0, mats: { hide, hideH, eye: eyeM },
  show(i, on) { const h = this.heads[i]; h.on = on; h.g.visible = h.neck.mesh.visible = on; },
  update(dt) { const b0 = this.breath, b1 = this.breath = (b0 + dt / 3.1) % 1; this.heave = Math.max(0, this.heave - dt);
    for (const h of this.heads) { if (!h.on) continue; const p0 = (b0 + h.bo) % 1, p1 = (b1 + h.bo) % 1; if (h.st === 'sleep' && this.snore) { at(h.pos, () => { if (p1 < p0) SFX.snoreIn(h.pan); else if (p0 < .46 && p1 >= .46) SFX.snoreOut(h.pan); }); } at(h.pos, () => upd(h, dt)); } // all of her voice comes out of her head, wherever it is
    const amp = .03 + .1 * sm(0, .5, this.heave) * Math.abs(Math.sin(this.heave * 9)); for (let i = 0; i < body.n; i++) body.r[i] = bodyR[i] * (1 + amp * Math.sin(b1 * TAU - i * .07) * sm(0, 12, i)); body.update(UP); tail.update(dt); } };
Mom.show(1, false);
