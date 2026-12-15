// STICKY FINGERS · core. The NXT lab skeleton (web/lab.js, v3) taken into this game's own folder on 21 Nov 2026 and grown from there:
// the landing page is the live scene, sound goes through one compressed bus, a hand the headset loses for a moment is not a hand that moved, the slate can turn to face you.
import * as THREE from 'three';
import { mergeBufferGeometries, mergeVertices } from 'three/addons/utils/BufferGeometryUtils.js';
export { THREE, mergeBufferGeometries };
export const V = THREE.Vector3, C = THREE.Color, QS = new URLSearchParams(location.search), $ = id => document.getElementById(id), PI = Math.PI, TAU = PI * 2;
export const clamp = THREE.MathUtils.clamp, lerp = THREE.MathUtils.lerp, rand = (a, b) => a + Math.random() * (b - a), pick = a => a[Math.random() * a.length | 0], later = (ms, f) => setTimeout(f, ms);
export const sm = (a, b, x) => { x = clamp((x - a) / (b - a), 0, 1); return x * x * (3 - 2 * x); };
export const scene = new THREE.Scene(), camera = new THREE.PerspectiveCamera(50, innerWidth / innerHeight, .02, 60);
export const renderer = new THREE.WebGLRenderer({ antialias: true, alpha: true, powerPreference: 'high-performance' }); renderer.debug.checkShaderErrors = QS.has('debug'); // reading each shader's log makes the GPU finish compiling it there and then
renderer.setPixelRatio(Math.min(devicePixelRatio, 2)); renderer.setSize(innerWidth, innerHeight); renderer.setClearColor(0x000000, 0);
renderer.xr.enabled = true; renderer.xr.setReferenceSpaceType('local-floor'); renderer.xr.setFramebufferScaleFactor(1); renderer.xr.setFoveation(1); // Backbeat's numbers: scale 1, full foveation, 72 Hz held
renderer.outputEncoding = THREE.sRGBEncoding; renderer.toneMapping = THREE.ACESFilmicToneMapping; renderer.toneMappingExposure = .95;
export const QUEST = /OculusBrowser|Quest|Pico/i.test(navigator.userAgent);
renderer.shadowMap.enabled = true; renderer.shadowMap.type = QUEST ? THREE.PCFShadowMap : THREE.PCFSoftShadowMap; document.body.prepend(renderer.domElement);
export const T = new THREE.Group(); scene.add(T);      // table space: origin on the table top in front of you, -z away from you, +x your right, metres
export const S = { sim: QS.has('sim'), poster: true, ar: false, eye: 1.2, t: 0, floor: 0, sink: 4, rate: 1, dark: 0, darkT: 0, blink: 0 }, M = { x: 0, y: 0, down: false, h: .06 };
export const head = new V(0, .45, .42), look = new V(0, -.5, -.86); // the player's eyes and where they point, in table space
export const ADD = { transparent: true, depthWrite: false, blending: THREE.AdditiveBlending };
const dummy = new THREE.Object3D(), _a = new V(), _b = new V(), _c = new C(), _q = new THREE.Quaternion();

// ── geometry and paint ──
export const lathe = (pts, s = 48) => new THREE.LatheGeometry(pts.map(p => new THREE.Vector2(p[0], p[1])), s); // bottom → top on the outside and the faces look out
export function rbox(w, h, d, r = .004, seg = 2) { // a box with every edge eased: nothing manufactured has a knife edge
  r = Math.min(r, Math.min(w, d) / 3.5); const b = Math.min(r, h / 2) * .7, x = w / 2 - b - r, z = d / 2 - b - r, s = new THREE.Shape();
  s.absarc(x, z, r, 0, PI / 2); s.absarc(-x, z, r, PI / 2, PI); s.absarc(-x, -z, r, PI, 1.5 * PI); s.absarc(x, -z, r, 1.5 * PI, TAU);
  const g = new THREE.ExtrudeGeometry(s, { depth: h - 2 * b, bevelEnabled: true, bevelThickness: b, bevelSize: b, bevelSegments: seg, curveSegments: seg + 2 });
  g.translate(0, 0, -(h - 2 * b) / 2); g.rotateX(-PI / 2); g.clearGroups(); return mergeVertices(g); }
export const merge = geos => mergeBufferGeometries(geos.map(g => { g = g.index ? g : mergeVertices(g); for (const k in g.attributes) if (!['position', 'normal', 'uv'].includes(k)) g.deleteAttribute(k); return g; }));
export const moved = (g, x = 0, y = 0, z = 0, rx = 0, ry = 0, rz = 0, sx = 1, sy = sx, sz = sx) => g.applyMatrix4(new THREE.Matrix4().compose(new V(x, y, z), new THREE.Quaternion().setFromEuler(new THREE.Euler(rx, ry, rz)), new V(sx, sy, sz)));
export function ctex(w, h, srgb = true) { const cv = document.createElement('canvas'); cv.width = w; cv.height = h; const tex = new THREE.CanvasTexture(cv); if (srgb) tex.encoding = THREE.sRGBEncoding; tex.anisotropy = 8; return { cv, ctx: cv.getContext('2d'), tex }; }
export const wrap = (t, x = 1, y = x) => { t.wrapS = t.wrapT = THREE.RepeatWrapping; t.repeat.set(x, y); return t; };
export function warm() { const hid = []; scene.traverse(o => { if (!o.visible) { hid.push(o); o.visible = true; } if (o.material) for (const m of [].concat(o.material)) for (const k of ['map', 'normalMap', 'roughnessMap', 'emissiveMap', 'alphaMap', 'aoMap', 'bumpMap', 'clearcoatNormalMap']) if (m[k] && m[k].isTexture && m[k].image) renderer.initTexture(m[k]); }); // every shader and texture goes to the GPU behind the start button, not the first time something shows up mid-game
  try { renderer.compile(scene, camera); const rt = new THREE.WebGLRenderTarget(4, 4), old = renderer.getRenderTarget(); renderer.setRenderTarget(rt); renderer.compile(scene, camera); renderer.setRenderTarget(old); rt.dispose(); } catch (e) { console.warn(e); } for (const o of hid) o.visible = false; } // and again as the trail camera sees it: drawn into a picture, every material is a different shader
export const up = t => { t.needsUpdate = true; renderer.initTexture(t); }; // sent to the GPU now, not in the middle of a frame
export function radialTex(stops, size = 128) { const { ctx, tex } = ctex(size, size), g = ctx.createRadialGradient(size / 2, size / 2, 0, size / 2, size / 2, size / 2); stops.forEach(([o, c]) => g.addColorStop(o, c)); ctx.fillStyle = g; ctx.fillRect(0, 0, size, size); return tex; }
export const glowTex = radialTex([[0, 'rgba(255,255,255,1)'], [.3, 'rgba(255,255,255,.55)'], [1, 'rgba(255,255,255,0)']]);
export const FONT = 'Geist, "Helvetica Neue", Helvetica, Arial, system-ui, sans-serif', MONO = '"Geist Mono", ui-monospace, Menlo, monospace';
export const mat = (color, o = {}) => new (o.clearcoat || o.transmission ? THREE.MeshPhysicalMaterial : THREE.MeshStandardMaterial)({ color, roughness: .55, ...o });
export const add = (geo, m, x = 0, y = 0, z = 0, parent = T) => { const o = new THREE.Mesh(geo, m); o.position.set(x, y, z); o.castShadow = o.receiveShadow = !m.transparent && !m.isMeshBasicMaterial && !m.isSpriteMaterial; parent.add(o); return o; };
export const best = (key, n) => { try { const b = Math.max(n, +localStorage.getItem(key) || 0); localStorage.setItem(key, b); return b; } catch (e) { return n; } };
export const MAT = { black: mat(0x060607, { roughness: .32, clearcoat: 1, clearcoatRoughness: .08 }), chrome: mat(0xf2f2f2, { metalness: 1, roughness: .07 }), brass: mat(0xd2a13c, { metalness: 1, roughness: .22 }), rubber: mat(0x0b0b0c, { roughness: .9 }) };

// ── the studio, turned right down: softboxes, strips and flats are a glimmer, the small hard lamps still find every wet edge. Rendered once to a cube map.
// The light itself is one hard lamp from the right and a cold edge from behind her. Everything else is dark ──
(function makeEnv() { const e = new THREE.Scene(), card = (w, h, col, pos) => { const m = new THREE.Mesh(new THREE.PlaneGeometry(w, h), new THREE.MeshBasicMaterial({ color: col.multiplyScalar(w < .2 ? .5 : .15), side: THREE.DoubleSide })); m.position.set(...pos); m.lookAt(0, 0, 0); e.add(m); };
  const g = ctex(8, 256), c = g.ctx, gr = c.createLinearGradient(0, 0, 0, 256); [[0, 26], [.4, 44], [.49, 96], [.53, 70], [.62, 30], [1, 12]].forEach(([o, v]) => gr.addColorStop(o, `rgb(${v},${v},${v + 3})`)); c.fillStyle = gr; c.fillRect(0, 0, 8, 256);
  e.add(new THREE.Mesh(new THREE.SphereGeometry(9, 32, 24), new THREE.MeshBasicMaterial({ map: g.tex, color: 0x383838, side: THREE.BackSide })));
  for (let k = 1; k < 12; k += 2) { const a = k / 12 * TAU + .3; card(.34, 2.3, new C(2.3, 2.3, 2.45), [Math.sin(a) * 4.4, .15, Math.cos(a) * 4.4]); }
  card(1.9, 1.25, new C(8.6, 8.6, 9.2), [.2, 3, -1.1]); card(1.1, .8, new C(4.2, 4.2, 4.4), [-.8, 2.9, 1.5]); card(.5, 2.5, new C(7, 7.3, 8.2), [-3.3, .7, -1.1]); card(.5, 2.5, new C(5.6, 5.3, 4.6), [3.4, .6, .9]); card(.8, 1.5, new C(5.6, 5.6, 5.6), [1, 1.1, -3.7]); card(9, 9, new C(.5, .5, .52), [0, -.85, 0]);
  for (const p of [[-2, 2.6, -2.4], [2.2, 2.7, -1.8], [1.6, 2.9, 1.6], [-1.9, 2.8, 1.4], [0, 2.2, -3.2]]) card(.13, .13, new C(55, 55, 58), p);
  const rt = new THREE.WebGLCubeRenderTarget(256, { type: THREE.HalfFloatType }), cc = new THREE.CubeCamera(.1, 30, rt), pm = new THREE.PMREMGenerator(renderer); cc.update(renderer, e); scene.environment = pm.fromCubemap(rt.texture).texture; rt.dispose(); pm.dispose(); })();
export const key = new THREE.SpotLight(0xfff1dc, 3.4, 4.5, .4, .6, 1.2); key.position.set(.7, 1.05, .28); key.target.position.set(0, .02, -.2); T.add(key, key.target); key.castShadow = true; key.shadow.mapSize.setScalar(QUEST ? 1024 : 2048);
Object.assign(key.shadow.camera, { near: .5, far: 2.6 }); key.shadow.bias = -.0005; key.shadow.normalBias = .006; key.shadow.radius = 3;
export const rim = new THREE.SpotLight(0xb4c8ff, 1.6, 3, .6, .7, 1.2); rim.position.set(-.7, .5, -1.05); rim.target.position.set(0, .1, -.3); T.add(rim, rim.target);
// the dark: in passthrough your own room is dimmed behind everything, and for a replay it goes out. blink: a few black frames to hide a cut
const dark = new THREE.Mesh(new THREE.SphereGeometry(4, 24, 16), new THREE.MeshBasicMaterial({ color: 0, side: THREE.BackSide, transparent: true, opacity: 0, depthWrite: false })); dark.renderOrder = -10; dark.frustumCulled = false; dark.visible = false; scene.add(dark);
export const pain = { a: 0, t: 0 }; // a red edge closing round your sight, beating with your heart
const painM = new THREE.ShaderMaterial({ uniforms: { a: { value: 0 }, f: { value: new V(0, 0, -1) } }, transparent: true, depthTest: false, depthWrite: false, side: THREE.BackSide,
  vertexShader: 'varying vec3 d; void main(){ d = normalize(position); gl_Position = projectionMatrix * modelViewMatrix * vec4(position, 1.); }',
  fragmentShader: 'uniform float a; uniform vec3 f; varying vec3 d; void main(){ float k = dot(normalize(d), f); float e = smoothstep(.93, .35, k); gl_FragColor = vec4(.32, 0., .01, a * e * (.55 + .45 * e)); }' });
const painS = new THREE.Mesh(new THREE.SphereGeometry(.1, 24, 16), painM); painS.renderOrder = 998; painS.frustumCulled = false; painS.visible = false; scene.add(painS);
const blinkM = new THREE.Mesh(new THREE.SphereGeometry(.12, 12, 8), new THREE.MeshBasicMaterial({ color: 0, side: THREE.BackSide, transparent: true, opacity: 0, depthTest: false, depthWrite: false })); blinkM.renderOrder = 999; blinkM.frustumCulled = false; blinkM.visible = false; scene.add(blinkM);
// the replay camera: you are put at p looking at target (both in table space) by moving the table, not you. Your head is still yours to turn
const view = { on: false, p: new THREE.Vector3(), ry: 0, cp: new THREE.Vector3(), cq: new THREE.Quaternion() };
export function viewFrom(p, target) { const xr = renderer.xr.isPresenting; if (!view.on) { view.on = true; view.p.copy(T.position); view.ry = T.rotation.y; view.cp.copy(camera.position); view.cq.copy(camera.quaternion); }
  if (!xr) { T.updateMatrixWorld(true); camera.position.copy(T.localToWorld(_a.copy(p))); camera.lookAt(T.localToWorld(_b.copy(target))); return; }
  camera.getWorldPosition(_a); camera.getWorldDirection(_b); const ry = Math.atan2(-_b.x, -_b.z) - Math.atan2(-(target.x - p.x), -(target.z - p.z)), s = Math.sin(ry), c = Math.cos(ry);
  T.rotation.y = ry; T.position.set(_a.x - (p.x * c + p.z * s), _a.y - p.y, _a.z - (-p.x * s + p.z * c)); T.updateMatrixWorld(true); }
export function viewBack() { if (!view.on) return; view.on = false; T.position.copy(view.p); T.rotation.y = view.ry; T.updateMatrixWorld(true); if (!renderer.xr.isPresenting) { camera.position.copy(view.cp); camera.quaternion.copy(view.cq); } }
export const catcher = add(new THREE.PlaneGeometry(1.6, 1.6).rotateX(-PI / 2), new THREE.ShadowMaterial({ opacity: .4 }), 0, .0006, 0); catcher.receiveShadow = true; // the shadow everything throws on your own table

// ── sound: everything is synthesised, and everything leaves through one compressed bus so a burp on top of a crunch does not clip ──
let ac = null, nb = null, bus = null, lp = null;
export function muffle(d = 2.5) { if (!ac || !lp) return; const t = ac.currentTime, f = lp.frequency; f.cancelScheduledValues(t); f.setValueAtTime(f.value, t); f.exponentialRampToValueAtTime(420, t + .05); f.setValueAtTime(420, t + d * .45); f.exponentialRampToValueAtTime(20000, t + d); } // the shock: the world goes to cotton wool for a moment
const audio = () => { if (!ac) { ac = new (window.AudioContext || window.webkitAudioContext)(); const c = ac.createDynamicsCompressor(); c.threshold.value = -16; c.knee.value = 12; c.ratio.value = 5; c.attack.value = .003; c.release.value = .2; bus = ac.createGain(); bus.gain.value = 1; lp = ac.createBiquadFilter(); lp.type = 'lowpass'; lp.frequency.value = 20000; bus.connect(lp).connect(c).connect(ac.destination); } if (ac.state === 'suspended') ac.resume(); return ac; };
export const SPOT = { p: null }; const _sp = new V(), _sf = new V(), _su = new V();
export const OUT = () => { if (!SPOT.p || !ac) return bus; const p = ac.createPanner(); p.panningModel = 'HRTF'; p.distanceModel = 'inverse'; p.refDistance = .25; p.rolloffFactor = 1.1; T.localToWorld(_sp.copy(SPOT.p)); // a sound with a place: an HRTF voice at that spot in the room
  if (p.positionX) { p.positionX.value = _sp.x; p.positionY.value = _sp.y; p.positionZ.value = _sp.z; } else p.setPosition(_sp.x, _sp.y, _sp.z); p.connect(bus); return p; };
export function at(p, f) { const was = SPOT.p; SPOT.p = p; try { f(); } finally { SPOT.p = was; } } // at(where in table space, () => sounds): everything played inside comes from there
function listen() { if (!ac) return; const L = ac.listener; camera.getWorldPosition(_sp); camera.getWorldDirection(_sf); _su.set(0, 1, 0).applyQuaternion(camera.getWorldQuaternion(_q));
  if (L.positionX) { const t = ac.currentTime; L.positionX.setTargetAtTime(_sp.x, t, .01); L.positionY.setTargetAtTime(_sp.y, t, .01); L.positionZ.setTargetAtTime(_sp.z, t, .01); L.forwardX.setTargetAtTime(_sf.x, t, .01); L.forwardY.setTargetAtTime(_sf.y, t, .01); L.forwardZ.setTargetAtTime(_sf.z, t, .01); L.upX.setTargetAtTime(_su.x, t, .01); L.upY.setTargetAtTime(_su.y, t, .01); L.upZ.setTargetAtTime(_su.z, t, .01); }
  else { L.setPosition(_sp.x, _sp.y, _sp.z); L.setOrientation(_sf.x, _sf.y, _sf.z, _su.x, _su.y, _su.z); } }
export const AC = () => ac;
export function useAC(c) { ac = c; const k = c.createDynamicsCompressor(); k.threshold.value = -16; k.knee.value = 12; k.ratio.value = 5; k.attack.value = .003; k.release.value = .2; bus = c.createGain(); lp = c.createBiquadFilter(); lp.type = 'lowpass'; lp.frequency.value = 20000; bus.connect(lp).connect(k).connect(c.destination); } // the trailer renders its sound offline, in a context of its own
export const noise = () => { if (!nb) { nb = ac.createBuffer(1, ac.sampleRate * 2, ac.sampleRate); const a = nb.getChannelData(0); for (let i = 0; i < a.length; i++) a[i] = Math.random() * 2 - 1; } return nb; };
export function beep(f = 440, d = .12, type = 'sine', vol = .12, f2 = 0) { if (!ac) return; const o = ac.createOscillator(), g = ac.createGain(), t = ac.currentTime; o.type = type; o.frequency.setValueAtTime(f, t); if (f2) o.frequency.exponentialRampToValueAtTime(f2, t + d); g.gain.setValueAtTime(vol, t); g.gain.exponentialRampToValueAtTime(.0001, t + d); o.connect(g).connect(OUT()); o.start(t); o.stop(t + d + .02); }
export function hiss(d = .15, vol = .2, f = 1200, q = 1, f2 = 0, type = 'bandpass') { if (!ac) return; const s = ac.createBufferSource(), fl = ac.createBiquadFilter(), g = ac.createGain(), t = ac.currentTime; s.buffer = noise(); s.loop = true; fl.type = type; fl.frequency.setValueAtTime(f, t); if (f2) fl.frequency.exponentialRampToValueAtTime(f2, t + d); fl.Q.value = q; g.gain.setValueAtTime(vol, t); g.gain.exponentialRampToValueAtTime(.0001, t + d); s.connect(fl).connect(g).connect(OUT()); s.start(t, Math.random() * 1.8); s.stop(t + d + .02); }
export const squirt = (v = 1) => { hiss(.28, .28 * v, 900, 2, 280); beep(190, .14, 'sine', .22 * v, 60); };
export const ouch = () => { beep(420, .22, 'square', .1, 180); };

// ── bits: wet drops that fly, land and stay; and clouds that hang ──
const PN = 520, pm = new THREE.InstancedMesh(new THREE.SphereGeometry(1, 10, 8), new THREE.MeshStandardMaterial({ roughness: .08 }), PN), PS = [...Array(PN)].map(() => ({ life: 0, p: new V(), v: new V(), c: new C(), s: .004, g: 3, d: 0 })); let pi = 0;
pm.frustumCulled = false; T.add(pm); for (let i = 0; i < PN; i++) { pm.setColorAt(i, _c.setHex(0x6e0006)); dummy.scale.setScalar(0); dummy.updateMatrix(); pm.setMatrixAt(i, dummy.matrix); }
export function spray(p, n = 20, speed = 1, color = 0x8a0008, o = {}) { // o: up (least upward share), grav, drag, size, life, dir (a push all of them share), wide (how far they fan out)
  const w = o.wide ?? 1; for (let k = 0; k < n; k++) { const i = pi++ % PN, q = PS[i]; q.life = (o.life || 5) * rand(.6, 1); q.p.copy(p); q.v.set(rand(-1, 1) * w, rand(o.up ?? .2, 1.4) * w, rand(-1, 1) * w).multiplyScalar(speed * rand(.25, 1)); if (o.dir) q.v.addScaledVector(o.dir, speed * rand(.6, 1.15)); q.s = (o.size || .0035) * rand(.5, 1.8); q.g = o.grav ?? 3; q.d = o.drag || 0; pm.setColorAt(i, q.c.setHex(Array.isArray(color) ? pick(color) : color).convertSRGBToLinear()); } pm.instanceColor.needsUpdate = true; }
export const blood = (p, n = 30, speed = 1.2, o = {}) => spray(p, n, speed, [0x5a0508, 0x420306, 0x6e0a0e], o); // real blood: dark, near black where it pools
const CL = [...Array(44)].map(() => { const s = new THREE.Sprite(new THREE.SpriteMaterial({ map: glowTex, transparent: true, opacity: 0, depthWrite: false })); s.visible = false; T.add(s); return { s, life: 0, max: 1, v: new V(), size: .05 }; }); let ci = 0;
export function cloud(p, n = 6, color = 0x7a0006, size = .07, life = 7, push = null) { for (let k = 0; k < n; k++) { const q = CL[ci++ % CL.length]; q.max = q.life = life * rand(.6, 1); q.size = size * rand(.6, 1.4); q.s.position.copy(p).add(_a.set(rand(-1, 1), rand(-1, 1), rand(-1, 1)).multiplyScalar(size * .3)); q.v.set(rand(-1, 1), rand(-.6, .4), rand(-1, 1)).multiplyScalar(.012); if (push) q.v.addScaledVector(push, rand(.5, 1)); q.s.material.color.setHex(color); q.s.visible = true; } }
// a drop that lands is a stain, and stains stay: by the third nest the table is a mess. One painted splat, turned and stretched a different way each time
const splatTex = (() => { const { ctx: c, tex } = ctex(128, 128); c.clearRect(0, 0, 128, 128); c.fillStyle = c.strokeStyle = '#fff'; c.lineCap = 'round';
  for (let i = 0; i < 24; i++) { const a = rand(0, TAU), d = rand(0, 24); c.beginPath(); c.arc(64 + Math.cos(a) * d, 64 + Math.sin(a) * d, rand(9, 19), 0, TAU); c.fill(); }
  for (let i = 0; i < 10; i++) { const a = rand(0, TAU), d = rand(40, 58), r = rand(1.5, 5); c.beginPath(); c.arc(64 + Math.cos(a) * d, 64 + Math.sin(a) * d, r, 0, TAU); c.fill(); c.lineWidth = r * .9; c.beginPath(); c.moveTo(64 + Math.cos(a) * 24, 64 + Math.sin(a) * 24); c.lineTo(64 + Math.cos(a) * d, 64 + Math.sin(a) * d); c.stroke(); } return tex; })();
const STN = 380, stM = new THREE.InstancedMesh(new THREE.PlaneGeometry(1, 1).rotateX(-PI / 2), new THREE.MeshStandardMaterial({ map: splatTex, alphaTest: .5, roughness: .05, polygonOffset: true, polygonOffsetFactor: -2, polygonOffsetUnits: -2 }), STN); let sti = 0;
stM.frustumCulled = false; stM.receiveShadow = true; T.add(stM); for (let i = 0; i < STN; i++) { stM.setColorAt(i, _c.setHex(0x6e0006)); dummy.scale.setScalar(0); dummy.updateMatrix(); stM.setMatrixAt(i, dummy.matrix); }
function stain(p, s, col) { if (Math.hypot(p.x, p.z + .2) > .78) return; const i = sti++ % STN; dummy.position.set(p.x, S.floor + .0016 + (i % 40) * .00003, p.z); dummy.rotation.set(0, rand(0, TAU), 0); dummy.scale.set(s * rand(.7, 1.4), 1, s * rand(.7, 1.4)); dummy.updateMatrix(); stM.setMatrixAt(i, dummy.matrix); stM.setColorAt(i, _c.copy(col).multiplyScalar(.8)); stM.instanceMatrix.needsUpdate = stM.instanceColor.needsUpdate = true; }
const Yv = new V(0, 1, 0);
function bits(dt) { for (let i = 0; i < PN; i++) { const q = PS[i]; if (q.life <= 0) continue; q.life -= dt; q.v.y -= q.g * dt; if (q.d) q.v.multiplyScalar(Math.exp(-q.d * dt)); q.p.addScaledVector(q.v, dt);
  if (q.p.y < S.floor + .001) { stain(q.p, q.s * rand(5, 9), q.c); q.life = 0; }
  const sp = q.v.length(), k = q.life <= 0 ? 0 : q.s * Math.min(1, q.life * 3) * sm(.07, .3, q.p.distanceTo(head)); // a drop in flight is drawn out along the way it is going, and nothing is big in your face
  dummy.position.copy(q.p); if (sp > .01) dummy.quaternion.setFromUnitVectors(Yv, _a.copy(q.v).divideScalar(sp)); dummy.scale.set(k, k * (1 + Math.min(sp * .9, 1.6)), k); dummy.updateMatrix(); pm.setMatrixAt(i, dummy.matrix); } pm.instanceMatrix.needsUpdate = true;
  for (const q of CL) { if (q.life <= 0) continue; q.life -= dt; const k = 1 - q.life / q.max; q.v.multiplyScalar(Math.exp(-dt * 1.6)); q.s.position.addScaledVector(q.v, dt); q.s.scale.setScalar(q.size * (.35 + k * 1.3)); q.s.material.opacity = q.life <= 0 ? 0 : .6 * Math.min(1, k * 8) * (1 - k) ** .7 * sm(.12, .4, q.s.position.distanceTo(head)); if (q.life <= 0) q.s.visible = false; } }
export const wipe = () => { for (const q of PS) q.life = Math.min(q.life, .01); for (const q of CL) q.life = Math.min(q.life, .01); dummy.scale.setScalar(0); dummy.updateMatrix(); for (let i = 0; i < STN; i++) stM.setMatrixAt(i, dummy.matrix); stM.instanceMatrix.needsUpdate = true; };

// ── hands: five fingertips, wrist, first knuckle and palm of each hand, in table space ──
const TIPS = ['thumb-tip', 'index-finger-tip', 'middle-finger-tip', 'ring-finger-tip', 'pinky-finger-tip'], J = { wrist: 'wrist', knuck: 'index-finger-phalanx-proximal', palm: 'middle-finger-metacarpal' };
export const H = [0, 1].map(i => { const h = { i, on: false, seen: false, gone: 9, calm: 0, pinch: false, down: false, up: false, speed: 0, shake: 0, stun: 0, tips: TIPS.map(() => new V(0, .2, .3)), off: [false, false, false, false, false], wrist: new V(), knuck: new V(), palm: new V(), vel: new V(), sm: new V(0, .2, .3), _p: new V(), _v: new V() }; h.thumb = h.tips[0]; h.tip = h.tips[1]; return h; });
const xh = [0, 1].map(i => { const h = renderer.xr.getHand(i); scene.add(h); return h; });
const dots = H.map(() => add(new THREE.SphereGeometry(.006, 10, 8), new THREE.MeshBasicMaterial({ color: 0xffffff, transparent: true, opacity: .7 })));
const wet = mat(0x7a0008, { roughness: .12 }), stumps = H.map(() => TIPS.map(() => { const m = add(new THREE.SphereGeometry(.0105, 12, 8), wet); m.visible = false; m.castShadow = false; return m; }));
const ray = new THREE.Raycaster(), plane = new THREE.Plane();
function hands(dt) {
  for (const h of H) {
    const src = xh[h.i], jt = src.joints && src.joints[TIPS[1]], was = h.on; let seen = false; h.down = h.up = false; h.stun -= dt; h.calm -= dt;
    const th = window.__TH && window.__TH[h.i]; if (th) { if (th.on) { TIPS.forEach((n, k) => h.tips[k].copy(th.J[[4, 9, 14, 19, 24][k]])); h.wrist.copy(th.J[0]); h.knuck.copy(th.J[6]); h.palm.copy(th.J[10]); if (th.pinch) h.thumb.copy(h.tip); seen = true; } }
    else if (S.sim) { if (h.i === 0) { ray.setFromCamera(M, camera); plane.set(_a.set(0, 1, 0), -(T.position.y + M.h)); if (ray.ray.intersectPlane(plane, _b)) { T.worldToLocal(_b); h.tips.forEach((t, k) => t.copy(_b).setX(_b.x + (k - 1) * .016)); h.palm.copy(_b); h.knuck.copy(_b); h.wrist.copy(_b).add(_a.set(0, 0, .08)); if (M.down) h.thumb.copy(h.tip); else h.thumb.x -= .04; seen = true; } } }
    else if (jt && jt.visible && src.visible) { TIPS.forEach((n, k) => { const j = src.joints[n]; if (j) T.worldToLocal(h.tips[k].copy(j.position)); }); for (const k in J) { const j = src.joints[J[k]]; if (j) T.worldToLocal(h[k].copy(j.position)); } seen = true; }
    if (seen) { const p = h.tip.distanceTo(h.thumb) < (h.pinch ? .042 : .024); h.down = p && !h.pinch; h.up = !p && h.pinch; h.pinch = p;
      if (h.gone > .05 || !was) { h._p.copy(h.tip); h.sm.copy(h.tip); h.calm = .25; } // back from a gap in tracking: where it turns up is not a movement it made
      h.gone = 0; h.on = true; }
    else { h.gone += dt; if (h.gone > .5 && h.on) { h.on = false; if (h.pinch) { h.pinch = false; h.up = true; } } } // humans before sensors: a hand the headset loses keeps its place and its pinch for half a second
    h.seen = seen; h.vel.copy(h.tip).sub(h._p).divideScalar(Math.max(dt, .001)); h._p.copy(h.tip); h.speed = lerp(h.speed, Math.min(h.vel.length(), 3), .35); h.sm.lerp(h.tip, 1 - Math.exp(-dt * 14));
    h._v.lerp(h.vel, .12); h.shake = lerp(h.shake, Math.min(_a.copy(h.vel).sub(h._v).length(), 2), .2); // shake: how far the hand's motion is from its own average. A steady reach is 0, a tremble is not
    dots[h.i].visible = S.sim && !window.__TH && h.on; dots[h.i].position.copy(h.tip); // in the headset you have your own hands to look at
    stumps[h.i].forEach((m, k) => { m.visible = S.sim && !window.__TH && h.on && h.off[k]; m.position.copy(h.tips[k]); });
  }
}
// ── fingers: ten of them, and games may take them ──
export const F = { n: 10 }; const loose = [], skin = mat(0xe6dccf, { roughness: .5 }), nail = mat(0xf3d9d2, { roughness: .2, clearcoat: 1 }), bone = mat(0xf4f0e4, { roughness: .6 });
const fgeo = new THREE.CapsuleGeometry(.0085, .03, 5, 12), ngeo = moved(new THREE.SphereGeometry(.006, 10, 6), 0, .017, .0062, 0, 0, 0, .85, 1.15, .28);
export const nextFinger = h => [4, 3, 2, 1, 0].find(k => !h.off[k]); // the little ones go first, so you can still pinch
export function chop(h, at, fly = true) { // a finger comes off. Returns how many you have left. fly: the finger itself tumbles away (false when something swallowed it)
  const k = nextFinger(h); if (k === undefined) return F.n; h.off[k] = true; F.n--; const p = at || h.tips[k];
  if (fly) { const g = new THREE.Group(); add(fgeo, skin, 0, 0, 0, g); add(ngeo, nail, 0, 0, 0, g); add(new THREE.CylinderGeometry(.0032, .0032, .009, 8), bone, 0, -.026, 0, g); add(new THREE.TorusGeometry(.0058, .003, 6, 12).rotateX(PI / 2), wet, 0, -.02, 0, g); g.position.copy(p); T.add(g);
    loose.push({ g, v: new V(rand(-.4, .4), rand(.6, 1.3), rand(-.4, .4)), spin: new V(rand(-9, 9), 0, rand(-9, 9)), rest: false }); }
  blood(p, 46, 1.5, { life: 14 }); squirt(); ouch(); return F.n; }
export function resetFingers() { F.n = 10; for (const h of H) h.off.fill(false); for (const l of loose) T.remove(l.g); loose.length = 0; wipe(); }
function fingers(dt) { for (const l of loose) { if (l.rest) continue; l.v.y -= S.sink * dt; l.g.position.addScaledVector(l.v, dt); l.g.rotation.x += l.spin.x * dt; l.g.rotation.z += l.spin.z * dt; if (l.g.position.y < S.floor + .009) { l.g.position.y = S.floor + .009; l.g.rotation.set(PI / 2, 0, l.g.rotation.z); if (Math.abs(l.v.y) < .5) l.rest = true; else { l.v.y *= -.3; l.v.x *= .5; l.v.z *= .5; } } } }

addEventListener('pointermove', e => { M.x = e.clientX / innerWidth * 2 - 1; M.y = -(e.clientY / innerHeight) * 2 + 1; });
addEventListener('pointerdown', () => { M.down = true; }); addEventListener('pointerup', () => { M.down = false; });
addEventListener('wheel', e => { if (!S.poster) M.h = clamp(M.h - e.deltaY * .0004, 0, .45); });
addEventListener('resize', () => { if (renderer.xr.isPresenting) return; camera.aspect = innerWidth / innerHeight; camera.updateProjectionMatrix(); renderer.setSize(innerWidth, innerHeight); });

// ── the slate: a slim black display on a chrome post. Everything a game has to say is said here, on glass. Nothing floats ──
const sl = ctex(990, 282); sl.tex.generateMipmaps = false; sl.tex.minFilter = THREE.LinearFilter;
export const hud = new THREE.Group(); hud.rotation.order = 'YXZ'; T.add(hud); add(moved(rbox(.42, .013, .125, .006), 0, 0, 0, PI / 2), MAT.black, 0, 0, 0, hud); add(new THREE.PlaneGeometry(.4, .114), new THREE.MeshBasicMaterial({ map: sl.tex, toneMapped: false, ...ADD }), 0, 0, .0072, hud);
const post = add(new THREE.CylinderGeometry(.005, .005, 1, 12).translate(0, -.5, 0), MAT.chrome, 0, -.05, -.008, hud), foot = add(new THREE.CylinderGeometry(.045, .05, .008, 32), MAT.black, 0, 0, -.008, hud);
export function slateAt(x, y, z, tilt = -.12, yaw = 0) { const s = hud.scale.x; hud.position.set(x, y, z); hud.rotation.set(tilt, yaw, 0); post.scale.y = Math.max(.01, y / s - .05); foot.position.y = -y / s + .004; post.rotation.x = foot.rotation.x = -tilt; } slateAt(0, .3, -.34);
// the slate speaks in pictures: many players do not read English. A pictogram is an emoji drawn in greyscale, so it sits on the black glass like print, not like a sticker
const PICT = /(\p{Extended_Pictographic}️?)/u, pcache = {};
function pict(ch, px) { const k = ch + px; if (pcache[k]) return pcache[k]; const cv = document.createElement('canvas'), s = Math.ceil(px * 1.25); cv.width = cv.height = s; const x = cv.getContext('2d'); x.font = `${px}px "Noto Color Emoji","Apple Color Emoji","Segoe UI Emoji",sans-serif`; x.textAlign = 'center'; x.textBaseline = 'middle'; x.fillText(ch, s / 2, s / 2 + px * .06);
  try { const d = x.getImageData(0, 0, s, s), p = d.data; for (let i = 0; i < p.length; i += 4) { const l = Math.min(255, (p[i] * .3 + p[i + 1] * .55 + p[i + 2] * .15) * 1.12 + 26); p[i] = p[i + 1] = l; p[i + 2] = l * .97; } x.putImageData(d, 0, 0); } catch (e) { }
  return pcache[k] = cv; }
function rich(c, str, y, px, font, color, maxW) { const parts = str.split(PICT).filter(s => s !== ''), gap = px * .18; c.font = font; c.fillStyle = color;
  const ws = parts.map(s => PICT.test(s) ? px * 1.45 : c.measureText(s).width); let w = ws.reduce((a, b) => a + b, 0) + gap * (parts.length - 1), k = Math.min(1, maxW / Math.max(1, w)), x = 495 - w * k / 2;
  parts.forEach((s, i) => { const ww = ws[i] * k; if (PICT.test(s)) { const cv = pict(s, px), d = px * 1.62 * k; c.drawImage(cv, x + ww / 2 - d / 2, y - d / 2 - px * .05, d, d); } else { c.save(); c.translate(x, y + px * .36); c.scale(k, 1); c.textAlign = 'left'; c.fillText(s, 0, 0); c.restore(); } x += ww + gap * k; }); }
let last = '', lastA = ['', '']; export function say(a = '', b = '') { if (a + '|' + b === last) return; last = a + '|' + b; lastA = [a, b]; const c = sl.ctx; c.clearRect(0, 0, 990, 282); c.fillStyle = '#000'; c.fillRect(0, 0, 990, 282);
  rich(c, a, b ? 112 : 141, 104, `600 104px ${FONT}`, '#f3f2ee', 930); if (b) { c.fillStyle = 'rgba(243,242,238,.2)'; c.fillRect(60, 188, 870, 2); rich(c, b, 236, 34, `500 34px ${MONO}`, 'rgba(243,242,238,.62)', 900); } up(sl.tex); }
if (document.fonts) document.fonts.ready.then(() => { last = ''; say(...lastA); });

// ── the session and the loop. Until the button is pressed the page is a poster: the same scene, alive, seen from the side ──
export function start(update, o = {}) {
  const clock = new THREE.Clock(); let placed = false, wait = 0;
  const desk = () => { T.position.set(0, .78, -.45); T.rotation.set(0, 0, 0); T.updateMatrixWorld(true); T.visible = true; }; desk();
  const begin = () => { S.poster = false; $('ov').classList.add('hide'); scrollTo(0, 0); if (o.begin) o.begin(); };
  const sim = () => { S.sim = true; desk(); placed = true; if (QS.has('eye')) { camera.fov = 72; camera.updateProjectionMatrix(); camera.position.set(0, 1.2, -.02); camera.lookAt(0, .82, -.62); } else if (QS.has('cam')) { const c = QS.get('cam').split(',').map(Number); camera.fov = c[6] || 40; camera.updateProjectionMatrix(); T.updateMatrixWorld(true); camera.position.set(c[0], c[1], c[2]).applyMatrix4(T.matrixWorld); camera.lookAt(new V(c[3], c[4], c[5]).applyMatrix4(T.matrixWorld)); } else { camera.position.set(0, 1.3, .22); camera.lookAt(0, .9, -.5); } begin(); }; // ?eye: from where a seated player's eyes are
  const tick = (fixed) => {
    const dt = fixed || Math.min(clock.getDelta(), .05);
    if (S.poster) { if (o.poster) o.poster(camera, dt); }
    else if (renderer.xr.isPresenting && !placed && (wait += dt) > .8) { camera.getWorldPosition(_a); camera.getWorldDirection(_b).setY(0); // the table goes where you are, facing the way you were looking
      if (_a.y > .3 && _b.lengthSq() > .01) { _b.normalize(); S.eye = _a.y; T.position.copy(_a).addScaledVector(_b, o.reach || .42); T.position.y = _a.y - (o.drop || .45); T.rotation.y = Math.atan2(-_b.x, -_b.z); T.updateMatrixWorld(true); T.visible = placed = true; } }
    if (placed || S.poster) { S.t += dt; camera.getWorldPosition(_a); T.worldToLocal(head.copy(_a)); camera.getWorldDirection(_b); look.copy(_b).applyQuaternion(_q.copy(T.quaternion).invert()); if (!S.poster) hands(dt); update(dt); fingers(dt * S.rate); bits(dt * S.rate); }
    S.dark = lerp(S.dark, S.ar || S.film ? S.darkT : 0, 1 - Math.exp(-dt * 6)); dark.visible = S.dark > .01; dark.material.opacity = S.dark; S.blink = Math.max(0, S.blink - dt); blinkM.visible = S.blink > 0; blinkM.material.opacity = Math.min(1, S.blink / .06); camera.getWorldPosition(_a); dark.position.copy(_a); blinkM.position.copy(_a); painS.position.copy(_a); pain.t += dt; pain.a = Math.max(0, pain.a - dt * .28); painS.visible = pain.a > .01; if (painS.visible) { camera.getWorldDirection(painM.uniforms.f.value); painM.uniforms.a.value = Math.min(1, pain.a) * (.7 + .3 * Math.pow(Math.max(0, Math.sin(pain.t * 9.4)), 4)); }
    listen(); renderer.render(scene, camera);
  };
  if (QS.has('cap')) { window.__tick = (n = 1) => { for (let i = 0; i < n; i++) tick(1 / 30); }; } else renderer.setAnimationLoop(() => tick()); // ?cap: frame-exact capture for previews and trailers, one 30 fps frame per call
  $('go').onclick = async () => {
    audio(); if (S.sim || !navigator.xr) return sim();
    try { const ar = await navigator.xr.isSessionSupported('immersive-ar'), vr = ar || await navigator.xr.isSessionSupported('immersive-vr'); if (!vr) return sim();
      S.ar = ar && !QS.has('vr'); const s = await navigator.xr.requestSession(S.ar ? 'immersive-ar' : 'immersive-vr', { requiredFeatures: ['local-floor'], optionalFeatures: ['hand-tracking'] });
      s.addEventListener('end', () => location.reload()); T.visible = false; placed = false; wait = 0; await renderer.xr.setSession(s); if (s.updateTargetFrameRate) s.updateTargetFrameRate(72).catch(() => { }); begin(); }
    catch (e) { $('msg').textContent = 'Could not start · ' + e.message; }
  };
  warm(); $('go').disabled = false; if (o.ready) o.ready();
}
