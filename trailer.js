// STICKY FINGERS · the trailer (index.html?sim&cap&trailer). A real living room at night (Poly Haven "Fireplace", CC0) the way it stands in passthrough,
// the old film of what she did to the valley, the eggs coming out of her tail, then a pair of hands: one egg taken and eaten while she snores,
// a second reach, her eye opening, the bite, the hand held up in front of your face. Her tail, and black. 45 seconds. Nothing here is loaded by the game.
// tools/trailer/render.mjs steps it frame by frame: frames from __T.shot(eye), sound from __T.audio() (every voice call replayed offline, sample-exact).
import { THREE, V, T, S, scene, camera, renderer, useAC, at as spot, clamp, lerp, sm } from './core.js';
import { SFX, SREC, resetVoices } from './sfx.js';
import { Mom } from './mother.js';
import { skinM } from './hands.js';
import { GLTFLoader } from 'three/addons/loaders/GLTFLoader.js';

const SF = window.__SF, FPS = 30, LEN = 45;
// the cut: [video from, video to, sim time at its start]. Between them the game runs on without a camera
const SEG = [[0, 45, 23.9]]; // one take, from the laying on: no film in the feed trailer
const simAt = vt => { for (const [a, b, s] of SEG) if (vt < b + 1e-6) return s + Math.max(0, vt - a); return SEG[SEG.length - 1][2] + vt - SEG[SEG.length - 1][0]; };
const segOf = ts => { for (const [a, b, s] of SEG) if (ts >= s - 1e-6 && ts <= s + (b - a) + 1e-6) return a + (ts - s); return -1; };

// ── the hand: the game's own hand mesh (webxr-input-profiles, MIT), posed joint by joint in the WebXR skeleton, in skin, with a dark knit sleeve ──
const JN = ['wrist', 'thumb-metacarpal', 'thumb-phalanx-proximal', 'thumb-phalanx-distal', 'thumb-tip', ...['index', 'middle', 'ring', 'pinky'].flatMap(f => ['metacarpal', 'phalanx-proximal', 'phalanx-intermediate', 'phalanx-distal', 'tip'].map(s => `${f}-finger-${s}`))];
const CH = [[1, 2, 3, 4], [5, 6, 7, 8, 9], [10, 11, 12, 13, 14], [15, 16, 17, 18, 19], [20, 21, 22, 23, 24]];
const BEND = [[-.25, -.55, -.6], [0, -1.05, -1.25, -.75], [0, -1.05, -1.25, -.75], [0, -1.05, -1.25, -.75], [0, -1.05, -1.25, -.75]], REL = [[-.1, -.1, -.08], [0, -.12, -.25, -.12], [0, -.14, -.28, -.14], [0, -.16, -.3, -.15], [0, -.18, -.32, -.16]];
const XA = new V(1, 0, 0), _q = new THREE.Quaternion(), _q2 = new THREE.Quaternion(), _v = new V(), _w = new V();
let R = null; const TH = [{ on: false, pinch: false, J: JN.map(() => new V()), Q: JN.map(() => new THREE.Quaternion()) }, { on: false, pinch: false, J: JN.map(() => new V()), Q: JN.map(() => new THREE.Quaternion()) }];
async function rig() { const g = await new GLTFLoader().loadAsync('assets/hand-right.glb'), root = g.scene; root.updateMatrixWorld(true); const B = JN.map(n => root.getObjectByName(n)), wp = B[0].getWorldPosition(new V()), wqi = B[0].getWorldQuaternion(new THREE.Quaternion()).invert();
  R = { P0: B.map(b => b.getWorldPosition(new V()).sub(wp).applyQuaternion(wqi)), Q0: B.map(b => wqi.clone().multiply(b.getWorldQuaternion(new THREE.Quaternion()))), P: B.map(() => new V()), Q: B.map(() => new THREE.Quaternion()) }; }
function pose(curl) { const { P0, Q0, P, Q } = R; P[0].set(0, 0, 0); Q[0].identity(); // curl: how far each finger is bent, 0 open to 1 a fist
  CH.forEach((c, f) => { for (let i = 0; i < c.length; i++) { const j = c[i];
      if (i === 0) { P[j].copy(P0[j]); Q[j].copy(Q0[j]); } else { const p = c[i - 1], o = _v.copy(P0[j]).sub(P0[p]).applyQuaternion(_q.copy(Q0[p]).invert()); P[j].copy(P[p]).add(o.applyQuaternion(Q[p])); Q[j].copy(Q[p]).multiply(_q.copy(Q0[p]).invert().multiply(Q0[j])); }
      if (j !== c[c.length - 1]) Q[j].multiply(_q2.setFromAxisAngle(XA, (REL[f][i] || 0) + (BEND[f][i] || 0) * curl[f])); } }); }
// put the hand so the point between thumb and first finger (or the wrist) is at p, turned by q, in table space
function place(th, p, q, curl, byPinch = true) { pose(curl); const { P, Q } = R; _w.copy(P[4]).add(P[9]).multiplyScalar(byPinch ? .5 : 0).applyQuaternion(q); const w = _v.copy(p).sub(_w);
  for (let j = 0; j < 25; j++) { th.J[j].copy(P[j]).applyQuaternion(q).add(w); th.Q[j].copy(q).multiply(Q[j]); }
  const d = _w.set(0, 0, 1).applyQuaternion(q); sleeve.position.copy(th.J[0]).addScaledVector(d, .094); sleeve.quaternion.copy(q).multiply(RX); sleeve.visible = th.on; }
const RX = new THREE.Quaternion().setFromAxisAngle(XA, Math.PI / 2), fadeT = (() => { const c = document.createElement('canvas'); c.width = 4; c.height = 64; const x = c.getContext('2d'), g = x.createLinearGradient(0, 0, 0, 64); g.addColorStop(0, '#000'); g.addColorStop(.6, '#fff'); g.addColorStop(1, '#fff'); x.fillStyle = g; x.fillRect(0, 0, 4, 64); return new THREE.CanvasTexture(c); })();
const UPv = new V(0, 1, 0), knit = (() => { const c = document.createElement('canvas'); c.width = 64; c.height = 256; const x = c.getContext('2d'); x.fillStyle = '#121214'; x.fillRect(0, 0, 64, 256);
  for (let i = 0; i < 64; i += 8) { const g = x.createLinearGradient(i, 0, i + 8, 0); g.addColorStop(0, '#08080a'); g.addColorStop(.5, '#26262b'); g.addColorStop(1, '#08080a'); x.fillStyle = g; x.fillRect(i, 0, 8, 256); }
  for (let y = 0; y < 256; y += 4) { x.fillStyle = 'rgba(0,0,0,.25)'; x.fillRect(0, y, 64, 1); } const t = new THREE.CanvasTexture(c); t.wrapS = t.wrapT = THREE.RepeatWrapping; t.repeat.set(6, 3); return t; })();
const sleeve = new THREE.Mesh(new THREE.LatheGeometry([[.0235, -.1], [.025, -.08], [.027, -.04], [.029, .02], [.031, .1]].map(([r, y]) => new THREE.Vector2(r, y)), 24).scale(1.25, 1, .82),
  skinM.clone()); sleeve.material.transparent = true; sleeve.material.alphaMap = fadeT; sleeve.material.depthWrite = false; sleeve.visible = false; sleeve.castShadow = true; T.add(sleeve); // a dark knit sleeve, so it is an arm and not a hand cut off at the wrist
const hq = (yaw, pitch, roll = 0) => new THREE.Quaternion().setFromEuler(new THREE.Euler(pitch, yaw, roll, 'YXZ'));

// ── the room: an equirect photo, its lower half laid on the floor so the table stands in it and the walls keep their distance ──
async function backdrop() { const tex = await new THREE.TextureLoader().loadAsync('assets/trailer/room.jpg'); tex.encoding = THREE.sRGBEncoding; tex.anisotropy = 8;
  const m = new THREE.Mesh(new THREE.IcosahedronGeometry(1, 16), new THREE.ShaderMaterial({ uniforms: { map: { value: tex }, height: { value: 1.3 }, radius: { value: 2.7 }, rot: { value: 1.2 }, gain: { value: .85 } }, side: THREE.BackSide, depthWrite: false, depthTest: false, toneMapped: false,
    vertexShader: `varying vec3 vW; void main(){ vW = (modelMatrix * vec4(position, 1.)).xyz; gl_Position = projectionMatrix * modelViewMatrix * vec4(position, 1.); }`,
    fragmentShader: `varying vec3 vW; uniform sampler2D map; uniform float height, radius, rot, gain;
      #include <common>
      void main(){ vec3 rd = normalize(vW - cameraPosition), ro = cameraPosition - vec3(0., height, 0.); float b = dot(ro, rd), c = dot(ro, ro) - radius * radius, t = -b + sqrt(max(b * b - c, 0.));
        if (rd.y < 0.) t = min(t, -(ro.y + height) / rd.y); vec3 d = normalize(ro + rd * t); float cs = cos(rot), sn = sin(rot); d.xz = mat2(cs, sn, -sn, cs) * d.xz;
        gl_FragColor = vec4(texture2D(map, equirectUv(d)).rgb * gain, 1.);
        #include <encodings_fragment>
      }` }));
  m.scale.setScalar(40); m.renderOrder = -1000; m.frustumCulled = false; scene.add(m); return m; }

// ── the camera: keys in table space, eased between ──
const TW = new V(0, .78, -.45), POV = new V(0, .42, .42);
function keys(K, t) { let i = 0; while (i + 1 < K.length && K[i + 1][0] <= t) i++; const a = K[i], b = K[i + 1] || a, u = b[0] > a[0] ? sm(0, 1, (t - a[0]) / (b[0] - a[0])) : 0;
  return [new V().lerpVectors(new V(...a[1]), new V(...b[1]), u), new V().lerpVectors(new V(...a[2]), new V(...b[2]), u), lerp(a[3] || 50, b[3] || 50, u)]; }
const CAM = [ // [sim time, position, looking at, fov], table space
  [0, [0, .47, .66], [0, .17, -.3], 52], [7.4, [0, .46, .6], [0, .18, -.3], 50],
  [23.9, [.27, .26, .43], [-.02, .07, -.08], 40], [24.7, [.25, .25, .4], [-.02, .07, -.08], 40], [27.9, [.22, .24, .36], [-.03, .06, -.09], 38],
  [31, [0, .43, .44], [0, .05, -.08], 52], [33, [0, .43, .43], [.03, .04, -.1], 50], [35.6, [0, .42, .42], [.02, .12, -.02], 54], [37.6, [0, .42, .42], [.01, .26, .2], 58], [39, [0, .42, .42], [0, .08, -.06], 52],
  [41.6, [0, .42, .42], [-.01, .07, -.09], 50], [43, [0, .41, .4], [-.03, .12, -.12], 48], [46, [0, .38, .34], [-.04, .17, -.15], 44]];
let cineEnd = -1, raiseCam = null;
function shoot(ts) { let [p, l, f] = keys(CAM, ts);
  if (cineEnd > 0) { const u = sm(0, 1.2, ts - cineEnd), e = sm(0, 3, ts - cineEnd - 5.6); p = new V().lerpVectors(POV, new V(-.03, .38, .32), e); l = new V().lerpVectors(new V(.025, .31, .1), SF.Mom.heads[0].g.position.clone().add(new V(0, -.01, 0)), e).lerp(l, 1 - u); f = lerp(f, lerp(56, 40, e), u); }
  else if (SF.cine.on) { p = POV.clone(); l = E2 ? eggAt(E2).add(new V(0, .05, .04)) : new V(0, .1, -.06); f = 40; }
  if (camera.aspect < .8) f = Math.min(100, f * 1.55); // the same shot in a vertical frame
  if (SF.cine.on) { camera.position.copy(p).add(TW); camera.lookAt(_v.copy(l).add(TW)); } else { T.updateMatrixWorld(true); camera.position.copy(T.localToWorld(p.clone())); camera.lookAt(T.localToWorld(l.clone())); } camera.fov = f; camera.updateProjectionMatrix(); }

// ── the hand's part, in sim time ──
let E1 = null, E2 = null, done = {};
function stare() { const h = SF.Mom.heads[0]; SF.D.st = 'watch'; SF.D.who = [h]; SF.D.t = 30; SF.D.grace = 99; h.set('watch'); SFX.stare(h.pan); }
const once = (k, ts, t, f) => { if (!done[k] && ts >= t) { done[k] = true; f(); } };
const eggAt = e => e.m.position.clone().add(SF.nest.position);
function act(ts) { const th = TH[0], open = [.15, .12, .14, .16, .18], pinch = [.95, .62, .7, .75, .8], half = [.5, .35, .4, .45, .5];
  once('sleep', ts, 30.6, () => SF.sleep(60));
  if (ts < 31) { th.on = false; sleeve.visible = false; return; }
  if (!E1) { const eg = SF.eggs.filter(e => !e.done && e.st === 'nest'); eg.sort((a, b) => b.m.position.z - a.m.position.z); E1 = eg[0]; E2 = eg.filter(e => e !== E1).sort((a, b) => a.m.position.x - b.m.position.x)[0]; }
  th.on = true; const u = ts - 31, e1 = eggAt(E1), tre = new V(Math.sin(ts * 23) * .0012, Math.sin(ts * 17 + 1) * .001, Math.sin(ts * 29 + 2) * .0008);
  let p, q, c, nest = SF.nest.position;
  if (u < 7.2) { const K = [[0, [.24, .08, .4]], [1.6, [e1.x + .01, e1.y + .1, e1.z + .07]], [3.0, [e1.x, e1.y + .018, e1.z + .004]], [3.3, [e1.x, e1.y + .016, e1.z + .004]], [5.0, [e1.x + .01, e1.y + .14, e1.z + .09]], [6.5, [.035, .27, .34]], [7.2, [.04, .26, .35]]];
    p = keys(K.map(k => [k[0], k[1], k[1]]), u)[0]; q = hq(.25 - sm(4.6, 6.4, u) * .25, -.55 + sm(4.6, 6.5, u) * 1.25, -.1); c = open.map((o, i) => lerp(lerp(o, pinch[i], sm(2.6, 3.3, u)), half[i], sm(6.6, 7.2, u))); th.pinch = u > 3.2 && u < 6.8; }
  else { const e2 = eggAt(E2), w = ts - 41.6, K = [[7.2, [.04, .26, .35]], [8.2, [.24, .08, .4]], [10.6, [e2.x + .015, e2.y + .1, e2.z + .07]], [12.2, [e2.x + .01, e2.y + .05, e2.z + .04]], [99, [e2.x + .01, e2.y + .05, e2.z + .04]]];
    p = keys(K.map(k => [k[0], k[1], k[1]]), u)[0]; q = hq(.3, -.6 + sm(7.2, 8.4, u) * .1); c = open; th.pinch = false;
    once('wake', ts, 42.5, () => SF.wake(.45));
    if (done.wake && !done.bite) { SF.D.grace = 9; if (SF.D.st === 'watch') SF.D.t = Math.max(SF.D.t, 1); } // she keeps looking, and waits
    if (w > .9 && cineEnd < 0) p.add(tre.multiplyScalar(1 + 2 * sm(1, 4, w))); // she is looking. The hand will not stay still
    once('bite', ts, 46.2, () => { SF.bite(0); });
    if (done.bite && !SF.cine.on && cineEnd < 0 && ts > 47) cineEnd = ts;
    if (cineEnd > 0) { once('rattle', ts, cineEnd + 8.6, () => SF.tail()); once('rise', ts, cineEnd + 9.3, stare); }
    if (cineEnd > 0) { const r = ts - cineEnd, up = sm(.2, 1.6, r) * (1 - sm(5.2, 6.4, r)), sh = 1 + 1.5 * (1 - sm(0, 3, r));
      SF.D.grace = 9; // she watches it go. She has what she wanted
      p.lerp(new V(.03, .315, .11).add(tre.multiplyScalar(sh * 1.6)), up); if (r > 5.6) p.lerp(new V(.16, .05, .42), sm(5.6, 6.8, r)); q.slerp(hq(-.15, 1.3, .1), up); c = open.map(o => o + .1 * (1 - up)); }
  }
  place(th, p, q, c); }

// ── the darkness of the room: the film's, the night's, the bite's ──
function dim(ts) { if (SF.cine.on) return; S.darkT = ts < 18 ? .3 : ts < 30 ? .22 : cineEnd > 0 ? lerp(.4, .3, sm(0, 2, ts - cineEnd)) : ts > 42.5 ? .34 : .2; }

let TS = 0, staged = false, bg = null;
function tick() { const vt = segOf(TS); SREC.on = vt >= 0; SREC.t = vt; dim(TS); act(TS); shoot(TS); window.__tick(1); TS += 1 / FPS; }
async function stage() { if (staged) return; bg = await backdrop(); await rig(); window.__TH = TH; S.film = true; skinM.color.set('#c39078').convertSRGBToLinear(); skinM.emissive = new THREE.Color('#2a0f08').convertSRGBToLinear(); skinM.roughness = .5; sleeve.material.color.copy(skinM.color); sleeve.material.emissive.copy(skinM.emissive); sleeve.material.roughness = .5;
  document.getElementById('go').click(); await new Promise(r => setTimeout(r, 1500)); staged = true; TS = 0; }
window.__T = { LEN, FPS, T: () => TS,
  async capture(w, h) { await stage(); renderer.setPixelRatio(1); renderer.setSize(w, h, false); camera.aspect = w / h; camera.updateProjectionMatrix(); return true; },
  goto(vt) { const ts = simAt(vt); while (TS < ts - 1e-6) tick(); return TS; }, // the game runs on, frame by frame, to where the film needs it
  info: () => JSON.stringify({ TS: +TS.toFixed(2), cineEnd, ...SF.info() }),
  shot(eye = 0, ipd = .066, conv = .62) { // 6.6 cm between the eyes: measured, 8 cm gave a 155 px depth budget here (the feed rule: never under 6.4, about 100-130 px like HoloRange)
    const c = renderer.domElement, f = c.height / 2 / Math.tan(camera.fov * Math.PI / 360);
    if (eye) { camera.translateX(eye * ipd / 2); camera.setViewOffset(c.width, c.height, -eye * f * ipd / 2 / conv, 0, c.width, c.height); } camera.updateMatrixWorld(); renderer.render(scene, camera);
    if (eye) { camera.translateX(-eye * ipd / 2); camera.clearViewOffset(); } return c.toDataURL('image/jpeg', .93); },
  async audio() { const sr = 48000, oc = new OfflineAudioContext(2, sr * LEN, sr); resetVoices(); SREC.on = false;
    const L = oc.listener, P = POV.clone().add(TW); if (L.positionX) { L.positionX.value = P.x; L.positionY.value = P.y; L.positionZ.value = P.z; L.forwardX.value = 0; L.forwardY.value = -.35; L.forwardZ.value = -1; L.upX.value = 0; L.upY.value = 1; L.upZ.value = 0; }
    const ev = SREC.log.filter(e => e[1] !== 'growl' || e[0] >= 0), by = new Map(); for (const e of ev) { const q = Math.round(e[0] * sr / 128) * 128 / sr; if (q >= LEN - .05) continue; if (!by.has(q)) by.set(q, []); by.get(q).push(e); }
    let NOW = 0; const px = new Proxy(oc, { get(o, k) { if (k === 'currentTime') return NOW; const v = Reflect.get(o, k); return typeof v === 'function' ? v.bind(o) : v; } }); useAC(px); // every voice is scheduled at its own time before a single sample is rendered
    const G = [...by].sort((a, b) => a[0] - b[0]); console.warn('audio events', ev.length);
    for (const [t, list] of G) { NOW = Math.max(0, t); for (const [, k, a, p] of list) { try { if (p) spot(p, () => SFX[k](...a)); else SFX[k](...a); } catch (e) { console.warn('replay', k, e.message); } } }
    const buf = await oc.startRendering(), Lc = buf.getChannelData(0), Rc = buf.getChannelData(1), nS = Lc.length, dv = new DataView(new ArrayBuffer(44 + nS * 4)), w = (o, s) => { for (let i = 0; i < s.length; i++) dv.setUint8(o + i, s.charCodeAt(i)); };
    w(0, 'RIFF'); dv.setUint32(4, 36 + nS * 4, true); w(8, 'WAVEfmt '); dv.setUint32(16, 16, true); dv.setUint16(20, 1, true); dv.setUint16(22, 2, true); dv.setUint32(24, sr, true); dv.setUint32(28, sr * 4, true); dv.setUint16(32, 4, true); dv.setUint16(34, 16, true); w(36, 'data'); dv.setUint32(40, nS * 4, true);
    let pk = 0; for (let i = 0; i < nS; i++) pk = Math.max(pk, Math.abs(Lc[i]), Math.abs(Rc[i])); const gn = pk > .98 ? .98 / pk : 1; for (let i = 0; i < nS; i++) { dv.setInt16(44 + i * 4, Lc[i] * gn * 32767, true); dv.setInt16(46 + i * 4, Rc[i] * gn * 32767, true); }
    const u8 = new Uint8Array(dv.buffer); let s = ''; for (let i = 0; i < u8.length; i += 32768) s += String.fromCharCode.apply(null, u8.subarray(i, i + 32768)); return { peak: pk, events: ev.length, wav: btoa(s) }; } };
