// STICKY FINGERS · your hands are your own. As in die Hände and Still Water: in passthrough the WebXR hand mesh (webxr-input-profiles, MIT) is drawn depth only,
// a cut-out the shape of your hand, so it is your REAL hand you see. What she does to it is painted on top, shaped to it:
// · blood soaks into your hand: a second copy of the hand mesh, on the same skeleton, carries a wet blood texture that spreads with every bite
// · a finger she has bitten is flayed: wet muscle over every joint of it, a torn ring of skin where she bit, the white end of the bone where the tip was
// · strings of sinew hang off it and swing, and it pumps on the beat of your heart for twelve seconds, then drips
import { THREE, V, T, H, S, renderer, mat, blood, rand, ctex } from './core.js';
import { GLTFLoader } from 'three/addons/loaders/GLTFLoader.js';
import { clone as skClone } from 'three/addons/utils/SkeletonUtils.js';

const JN = ['wrist', 'thumb-metacarpal', 'thumb-phalanx-proximal', 'thumb-phalanx-distal', 'thumb-tip', ...['index', 'middle', 'ring', 'pinky'].flatMap(f => ['metacarpal', 'phalanx-proximal', 'phalanx-intermediate', 'phalanx-distal', 'tip'].map(s => `${f}-finger-${s}`))];
const TIP = [4, 9, 14, 19, 24], BASE = [2, 6, 11, 16, 21], fingerOf = j => j < 5 ? 0 : 1 + ((j - 5) / 5 | 0), cutAt = f => f ? (f - 1) * 5 + 7 : 2;
const RAD = JN.map((_, j) => j === 0 ? .019 : j < 5 ? [.012, .0105, .0095, .008][j - 1] : [.0115, .0098, .0086, .0076, .0066][(j - 5) % 5] * (j > 19 ? .88 : 1));
const lin = h => new THREE.Color(h).convertSRGBToLinear();

// ── textures, painted once ──
function muscleTex() { const { ctx: c, tex } = ctex(256, 256); c.fillStyle = '#4a0609'; c.fillRect(0, 0, 256, 256); // flayed meat: dark wet red, fibres running along the finger, a pale tendon, fat
  for (let i = 0; i < 700; i++) { const x = rand(0, 256), w = rand(.6, 2.2); c.strokeStyle = Math.random() < .5 ? `rgba(140,24,28,${rand(.25, .6)})` : `rgba(20,0,2,${rand(.25, .6)})`; c.lineWidth = w; c.beginPath(); c.moveTo(x, rand(-20, 256)); c.lineTo(x + rand(-6, 6), rand(0, 276)); c.stroke(); }
  for (let k = 0; k < 2; k++) { const x = rand(30, 220), g = c.createLinearGradient(x - 10, 0, x + 10, 0); g.addColorStop(0, 'rgba(230,200,190,0)'); g.addColorStop(.5, 'rgba(230,205,195,.55)'); g.addColorStop(1, 'rgba(230,200,190,0)'); c.fillStyle = g; c.fillRect(x - 10, 0, 20, 256); }
  for (let i = 0; i < 40; i++) { c.fillStyle = `rgba(235,200,120,${rand(.25, .55)})`; c.beginPath(); c.ellipse(rand(0, 256), rand(0, 256), rand(1, 4), rand(2, 7), 0, 0, 6.3); c.fill(); }
  tex.wrapS = tex.wrapT = THREE.RepeatWrapping; return tex; }
const bloodC = ctex(512, 512); bloodC.tex.wrapS = bloodC.tex.wrapT = THREE.RepeatWrapping;
function blot(c, x, y, r, col) { const p = [rand(0, 6), rand(0, 6), rand(0, 6)], N = 40; c.fillStyle = col; c.beginPath(); // a stain with an organic edge: three slow waves round its rim, no spikes
  for (let k = 0; k <= N; k++) { const a = k / N * 6.2832, rr = r * (1 + .2 * Math.sin(a * 3 + p[0]) + .12 * Math.sin(a * 5 + p[1]) + .06 * Math.sin(a * 11 + p[2])); k ? c.lineTo(x + Math.cos(a) * rr, y + Math.sin(a) * rr) : c.moveTo(x + Math.cos(a) * rr, y + Math.sin(a) * rr); } c.closePath(); c.fill(); }
function soak(n) { const c = bloodC.ctx; // blood on skin: wet in the middle, darker where it has started to dry at the rim, spattered round about, smeared thin in places
  for (let i = 0; i < n; i++) { const x = rand(24, 488), y = rand(24, 488), r = rand(12, 38);
    blot(c, x, y, r * 1.1, 'rgba(46,2,5,.5)'); blot(c, x, y, r, 'rgba(98,5,11,.6)'); blot(c, x + r * .12, y - r * .1, r * .5, 'rgba(132,12,18,.32)');
    for (let k = 0; k < 24; k++) { const a = rand(0, 6.28), d = r * rand(1.05, 2.6), s = Math.max(.6, rand(.8, 3) * (1.7 - d / (r * 2))); c.fillStyle = `rgba(84,4,9,${rand(.45, .85)})`; c.beginPath(); c.ellipse(x + Math.cos(a) * d, y + Math.sin(a) * d, s, s * rand(.6, 1.5), a, 0, 6.28); c.fill(); } }
  for (let i = 0; i < n; i++) { c.save(); c.translate(rand(0, 512), rand(0, 512)); c.rotate(rand(0, 3.14)); const g = c.createRadialGradient(0, 0, 0, 0, 0, 1); g.addColorStop(0, 'rgba(92,6,10,.22)'); g.addColorStop(1, 'rgba(92,6,10,0)'); c.scale(rand(30, 70), rand(8, 16)); c.fillStyle = g; c.beginPath(); c.arc(0, 0, 1, 0, 6.28); c.fill(); c.restore(); }
  bloodC.tex.needsUpdate = true; }
function clearSoak() { bloodC.ctx.clearRect(0, 0, 512, 512); bloodC.tex.needsUpdate = true; }
clearSoak();

const occ = new THREE.MeshBasicMaterial({ colorWrite: false }); export const skinM = mat(0xd8b29b, { roughness: .58 });
const bloodM = new THREE.MeshPhysicalMaterial({ map: bloodC.tex, transparent: true, roughness: .18, clearcoat: 1, clearcoatRoughness: .08, envMapIntensity: .8, emissive: 0xffffff, emissiveMap: bloodC.tex, emissiveIntensity: .55, depthWrite: false, polygonOffset: true, polygonOffsetFactor: -4, polygonOffsetUnits: -4 });
const meatM = new THREE.MeshPhysicalMaterial({ map: muscleTex(), roughness: .22, clearcoat: 1, clearcoatRoughness: .08, envMapIntensity: 1.1, emissive: 0xffffff, emissiveIntensity: .45 }); meatM.emissiveMap = meatM.map; // the wound carries some of its own light: held up to your face, out of her lamp, it is still red and not black
const skinEdge = new THREE.MeshStandardMaterial({ color: lin(0xb88268), emissive: lin(0x3a2219), roughness: .5 }), boneM = new THREE.MeshStandardMaterial({ color: lin(0xe9dfc8), emissive: lin(0x4a463e), roughness: .35 }), sinewM = new THREE.MeshPhysicalMaterial({ color: lin(0x7a1a1c), emissive: lin(0x3a0709), roughness: .18, clearcoat: 1 });
const RIG = {}; for (const hd of ['left', 'right']) new GLTFLoader().load(`assets/hand-${hd}.glb`, g => { if (JN.every(n => g.scene.getObjectByName(n))) RIG[hd] = g.scene; }, undefined, e => console.warn('hand mesh', e));
const xh = [0, 1].map(i => renderer.xr.getHand(i)), HD = ['right', 'left']; xh.forEach((g, i) => g.addEventListener('connected', e => { const hd = e.data && e.data.handedness; if (hd === 'left' || hd === 'right') HD[i] = hd; }));
const ST = [0, 1].map(() => ({ J: JN.map(() => new V()), Q: JN.map(() => new THREE.Quaternion()), R: RAD.slice(), rig: {}, age: [0, 0, 0, 0, 0], sq: [0, 0, 0, 0, 0], was: [false, false, false, false, false], S: [], soaked: 0 }));
const _tqi = new THREE.Quaternion(), _a = new V(), _b = new V(), _d = new V(), _q = new THREE.Quaternion(), _m = new THREE.Matrix4(), _s = new V(), UP = new V(0, 1, 0), ZERO = new THREE.Matrix4().makeScale(0, 0, 0);
const lumpy = (g, k) => { const p = g.attributes.position; for (let i = 0; i < p.count; i++) { const f = 1 + k * (Math.sin(p.getX(i) * 37 + p.getZ(i) * 23) * .5 + Math.sin(p.getY(i) * 41 + p.getX(i) * 13) * .5); p.setXYZ(i, p.getX(i) * f, p.getY(i), p.getZ(i) * f); } g.computeVertexNormals(); return g; };
const meat = new THREE.InstancedMesh(lumpy(new THREE.CylinderGeometry(1, 1, 1, 12, 4, true), .1), meatM, 40); // one per bone of every flayed finger
const knob = new THREE.InstancedMesh(lumpy(new THREE.SphereGeometry(1, 12, 8), .12), meatM, 40); // the joints between them
const collar = new THREE.InstancedMesh(lumpy(new THREE.TorusGeometry(1, .34, 6, 18).rotateX(Math.PI / 2), .3), skinEdge, 10); // the torn ring of your skin where her teeth went in
const bone = new THREE.InstancedMesh(new THREE.CylinderGeometry(.55, .75, 1, 8).translate(0, .5, 0), boneM, 10); // the end of the bone, sticking out where the tip was
const sinew = new THREE.InstancedMesh(new THREE.CylinderGeometry(1, .7, 1, 5), sinewM, 120);
for (const m of [meat, knob, collar, bone, sinew]) { m.frustumCulled = false; m.castShadow = true; for (let i = 0; i < m.count; i++) m.setMatrixAt(i, ZERO); T.add(m); }
let skin = false; const SIMR = new THREE.Quaternion().setFromEuler(new THREE.Euler(-.35, Math.PI / 2, 0, 'XYZ'));
const look = () => skin || !S.ar ? skinM : occ;
function rig(i) { const hd = HD[i], src = RIG[hd]; if (!src) return null; const st = ST[i]; let o = st.rig[hd];
  if (!o) { const root = skClone(src), sk = root.getObjectByProperty('type', 'SkinnedMesh'); sk.material = look(); sk.frustumCulled = false; sk.renderOrder = -200; sk.castShadow = true;
    const bl = new THREE.SkinnedMesh(sk.geometry, bloodM); bl.bind(sk.skeleton, sk.bindMatrix); bl.frustumCulled = false; bl.renderOrder = 5; bl.visible = false; sk.parent.add(bl); // the blood, on the same bones
    T.add(root); o = st.rig[hd] = { root, sk, bl, bones: JN.map(n => root.getObjectByName(n)) }; } return o; }
export function handSkin(on) { skin = on; for (const st of ST) for (const k in st.rig) st.rig[k].sk.material = look(); } // the trail cam sees your hands as skin; you see your own
function cut(st, f) { soak(st.soaked ? 7 : 12); st.soaked++; // the moment it goes: blood all over the hand, and strings left hanging from the wound
  for (let k = 0; k < 3; k++) st.S.push({ f, L: rand(.006, .011), o: new V(rand(-1, 1), 0, rand(-1, 1)).multiplyScalar(.003), p: [0, 1, 2, 3, 4].map(() => new V()), v: [0, 1, 2, 3, 4].map(() => new V()), init: false, k: Math.random() < .4 }); }
let mi = 0, ki = 0;
function seg(a, b, r0, r1) { _a.copy(b).sub(a); const L = _a.length() || 1e-5; meat.setMatrixAt(mi++, _m.compose(_b.copy(a).add(b).multiplyScalar(.5), _q.setFromUnitVectors(UP, _a.divideScalar(L)), _s.set((r0 + r1) * .5 * 1.12, L, (r0 + r1) * .5 * 1.12))); knob.setMatrixAt(ki++, _m.compose(a, _q, _s.setScalar(r0 * 1.14))); }
export function handsUpd(dt) { T.getWorldQuaternion(_tqi).invert(); let n = 0, si = 0; mi = 0; ki = 0;
  for (let i = 0; i < 2; i++) { const h = H[i], st = ST[i], src = xh[i], J = src.joints; let seen = false;
    if (!S.sim && renderer.xr.isPresenting && J && src.visible && J['index-finger-tip'] && J['index-finger-tip'].visible) { seen = true;
      for (let j = 0; j < 25; j++) { const q = J[JN[j]]; if (!q) { seen = false; break; } T.worldToLocal(st.J[j].copy(q.position)); st.Q[j].copy(_tqi).multiply(q.quaternion); const r = q.jointRadius; if (r > .003 && r < .03) st.R[j] = r; } }
    else if (window.__TH && window.__TH[i] && window.__TH[i].on && RIG[HD[i]]) { seen = true; const th = window.__TH[i]; for (let j = 0; j < 25; j++) { st.J[j].copy(th.J[j]); st.Q[j].copy(th.Q[j]); } }
    else if (S.sim && window.__goreHand && i === 0 && RIG[HD[0]]) { seen = true; const src0 = RIG[HD[0]], p0 = window.__goreHand; src0.updateMatrixWorld(true); JN.forEach((nm, j) => { const b = src0.getObjectByName(nm); b.getWorldPosition(st.J[j]).applyQuaternion(SIMR).add(p0); st.Q[j].copy(SIMR).multiply(b.getWorldQuaternion(_q)); }); }
    for (let f = 0; f < 5; f++) { if (h.off[f] && !st.was[f]) cut(st, f); st.was[f] = h.off[f]; }
    if (!h.off.some(Boolean)) { st.S.length = 0; if (st.soaked) { st.soaked = 0; if (!ST.some(s => s.soaked)) clearSoak(); } }
    const o = seen ? rig(i) : null; for (const k in st.rig) { const r = st.rig[k]; r.root.visible = r === o; if (r === o) { r.sk.material = look(); r.bl.visible = st.soaked > 0; } }
    if (o) for (let j = 0; j < 25; j++) { const b = o.bones[j]; b.position.copy(st.J[j]); b.quaternion.copy(st.Q[j]); b.scale.setScalar(1); } // the cut-out keeps the whole finger: your real one is there, and the meat is drawn over it
    for (let f = 0; f < 5; f++, n++) { if (!seen || !h.off[f]) { collar.setMatrixAt(n, ZERO); bone.setMatrixAt(n, ZERO); if (!h.off[f]) st.age[f] = 0; continue; }
      const cj = cutAt(f), tp = TIP[f]; for (let j = cj; j < tp; j++) seg(st.J[j], st.J[j + 1], st.R[j], st.R[j + 1]); // flayed from where she bit to the tip
      _d.copy(st.J[cj + 1]).sub(st.J[cj]).normalize(); collar.setMatrixAt(n, _m.compose(st.J[cj], _q.setFromUnitVectors(UP, _d), _s.set(st.R[cj] * 1.25, st.R[cj] * 1.6, st.R[cj] * 1.25)));
      _d.copy(st.J[tp]).sub(st.J[tp - 1]).normalize(); bone.setMatrixAt(n, _m.compose(_a.copy(st.J[tp]).addScaledVector(_d, -st.R[tp] * .6), _q.setFromUnitVectors(UP, _d), _s.set(st.R[tp] * .7, st.R[tp] * 1.9, st.R[tp] * .7)));
      const end = st.J[tp], age = st.age[f] += dt, beat = Math.max(0, Math.sin(age * 9)) ** 2;
      if ((st.sq[f] -= dt) < 0) { if (age < 12) { st.sq[f] = .05; if (beat > .15) blood(end, 3, (.45 + beat * 1.3) * (1 - age / 15), { dir: _d, size: .0024, life: 16 }); } else { st.sq[f] = rand(.3, 1); blood(end, 1, .05, { size: .0024, life: 14, up: -.5 }); } } }
    for (const s of st.S) { if (si + 4 > 120) break; const end = st.J[TIP[s.f]]; _d.copy(end).sub(st.J[TIP[s.f] - 1]).normalize(); _a.copy(end).add(s.o);
      if (!s.init) { s.p.forEach((p, k) => p.copy(_a).addScaledVector(_d, k * s.L * .6)); s.init = true; }
      s.p[0].copy(_a); for (let k = 1; k < 5; k++) { const p = s.p[k], v = s.v[k], q0 = _s.copy(p); v.y -= 2.6 * dt; v.multiplyScalar(Math.exp(-dt * 3)); p.addScaledVector(v, dt); _b.copy(p).sub(s.p[k - 1]); const L = _b.length() || 1e-5; p.copy(s.p[k - 1]).addScaledVector(_b, s.L / L); v.copy(p).sub(q0).divideScalar(Math.max(dt, .001)).multiplyScalar(.9); }
      for (let k = 0; k < 4; k++, si++) { const a = s.p[k], b = s.p[k + 1]; _b.copy(b).sub(a); const L = _b.length() || 1e-5, w = .0009 * (s.k ? .7 : 1) * (1 - k * .15); sinew.setMatrixAt(si, seen ? _m.compose(_s.copy(a).add(b).multiplyScalar(.5), _q.setFromUnitVectors(UP, _b.divideScalar(L)), _a.set(w, L, w)) : ZERO); }
      if (seen && Math.random() < dt * .7) blood(s.p[4], 1, .02, { size: .002, life: 12, up: -.6 }); } }
  for (let k = mi; k < 40; k++) meat.setMatrixAt(k, ZERO); for (let k = ki; k < 40; k++) knob.setMatrixAt(k, ZERO); for (; si < 120; si++) sinew.setMatrixAt(si, ZERO); for (; n < 10; n++) { collar.setMatrixAt(n, ZERO); bone.setMatrixAt(n, ZERO); }
  for (const m of [meat, knob, collar, bone, sinew]) m.instanceMatrix.needsUpdate = true; }
