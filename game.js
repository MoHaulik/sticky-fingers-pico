// STICKY FINGERS · she ate every hen in the valley and laid her own eggs in the nest. Eat them before they hatch.
// Grab while she sleeps, freeze when she looks, eat. Greed pays (every egg swallowed in one sleep is worth more than the last) and greed costs (three eggs make a burp, and burps wake her).
import { THREE, V, T, H, S, F, QS, PI, TAU, head, look, start, say, slateAt, hud, catcher, add, mat, merge, moved, lathe, rand, pick, clamp, lerp, sm, later, spray, blood, cloud, chop, nextFinger, resetFingers, best, squirt, rbox, viewFrom, viewBack, renderer, ADD } from './core.js';
import { eggMaps, barkTex, nestFloorTex, featherTex, tapeTex, tagTex, woodTex } from './tex.js';
import { SFX, loadSamples, musicStart, musicLevel } from './sfx.js';
import { Mom, mkHatchling } from './mother.js';
import { GLTFLoader } from 'three/addons/loaders/GLTFLoader.js';
import { Trail, printBest } from './photo.js';
import { handsUpd } from './hands.js';
window.__puff = p => { T.worldToLocal(p); cloud(p, 4, 0xd8d0c0, .06, 2.4, new V(0, .25, 0)); }; // the flash powder goes up in a puff of smoke
import { Shadow } from './shadow.js';
import { pain, muffle, beep, at as spot, ctex, hiss } from './core.js';

export const CFG = { NZ: -.14, line: .1,   // where the nest is and where the tape is, metres from the middle of your table
  shift: .04, speed: .24, grace: .16,      // while she watches: how far a hand may drift, how fast it may go, and how long after her eyes open before either counts
  mouth: .14, toss: .22, lost: .26,        // an egg this close to your mouth is eaten; let go of this close, it is tossed in; a hand the headset loses this close was on its way there
  grab: .055, chew: .26, gulp: .3,         // reach of a pinch; seconds between crunches; from the last crunch to the swallow
  gas: 3, warn: 1.15, cover: .15,          // eggs to a big burp; how long you feel it coming; how close a hand must be to your mouth to hold it in
  fuse: 5.5, stuff: 3 };                   // seconds a warmed hatcher gives you; how many eggs your mouth holds
const WAVES = [ // eggs: plain, golden, rotten, hatchers. sleep, watch: seconds [least, most]. stir: the warning. fake: how often she dozes off only to look again. tail: seconds between sweeps
  { name: 'The nest', eggs: [6, 0, 0, 0], sleep: [3.4, 4.8], watch: [1.3, 2], stir: .95, fake: 0, tail: 0 },
  { name: 'She laid more', eggs: [6, 1, 2, 1], sleep: [2.8, 4.2], watch: [1.4, 2.3], stir: .8, fake: .2, tail: [11, 15] },
  { name: 'Both heads', eggs: [6, 2, 2, 2], sleep: [2.6, 4], watch: [1.4, 2.4], stir: .7, fake: .35, tail: [7, 10] }];
const KIND = [{ id: 'plain', pts: 1, gas: 1, shell: 0xe9dfc4, yolk: [0xffb400, 0xffb400, 0xf2ecd0] }, { id: 'gold', pts: 5, gas: 2, shell: 0xe2ad3e, yolk: [0xffc83a, 0xfff0a0] }, { id: 'rotten', pts: 0, gas: 0, shell: 0x3a2440, yolk: [0x6a8a2a, 0x4a2a5a] },
  { id: 'hatch', pts: 3, gas: 1, shell: 0xe8a070, yolk: [0xd94a20, 0xffb070, 0x8a0008] }, { id: 'big', pts: 25, gas: 0, shell: 0x141418, yolk: [0xffc83a, 0xffb400, 0x1a1a1e] }];
const _v = new V(), _d = new V(), _e = new V(), dm = new THREE.Object3D(), col = new THREE.Color();

// ── the nest: three hundred twigs woven round a bowl, down and hen feathers trodden into it, what is left of the hens ──
const nest = new THREE.Group(); nest.position.set(0, 0, CFG.NZ); T.add(nest);
const floorY = r => .012 + (r / .122) ** 2 * .03;
{ const twig = (L, r) => { const g = new THREE.CylinderGeometry(r * .55, r, L, 5, 3), p = g.attributes.position, uv = g.attributes.uv, b1 = rand(-.18, .18) * L, b2 = rand(-.1, .1) * L, q = Math.random() * 4 | 0;
    for (let i = 0; i < p.count; i++) { const t = p.getY(i) / L + .5; p.setX(i, p.getX(i) + b1 * t * t); p.setZ(i, p.getZ(i) + b2 * Math.sin(t * PI)); uv.setXY(i, uv.getX(i) * .25 + q * .25, uv.getY(i) * L / .1); } return g; }, gs = [], TW = [], tw = (L, r, x, y, z, rx, ry, rz) => { TW.push([L, x, y, z, rx, ry, rz]); return moved(twig(L, r), x, y, z, rx, ry, rz); };
  for (let i = 0; i < 300; i++) { const a = rand(0, TAU), R = rand(.098, .168), hmax = Math.max(.006, .064 * (1 - ((R - .132) / .04) ** 2)); gs.push(tw(rand(.07, .16), rand(.0028, .0055), Math.cos(a) * R, rand(.004, hmax), Math.sin(a) * R, 0, -(a + PI / 2) + rand(-.45, .45), PI / 2 + rand(-.22, .22))); }
  for (let i = 0; i < 26; i++) { const a = rand(0, TAU), R = rand(.14, .178); gs.push(tw(rand(.09, .17), rand(.003, .005), Math.cos(a) * R, rand(.02, .05), Math.sin(a) * R, 0, -(a + PI / 2) + rand(-1, 1), PI / 2 + rand(-.6, .6))); } // the ones that stick out
  for (const [x, z, ry] of [[-.26, .12, .4], [.24, .13, -1.1], [-.31, -.02, 1.9], [.3, .02, .2], [-.2, .2, -.3], [.05, .22, 1.2], [.33, -.3, .7]]) gs.push(tw(rand(.08, .13), .004, x, .004, z, 0, ry, PI / 2)); // and the ones that fell off
  const old = add(merge(gs), mat(0xffffff, { map: barkTex(), roughness: 1 }), 0, 0, 0, nest); // drawn until the scanned twigs arrive
  new GLTFLoader().load('assets/twigs.glb', g => { const geos = [], q = new THREE.Quaternion(), e = new THREE.Euler(), p = new V(), s = new V(); let mt = null; g.scene.traverse(o => { if (!o.isMesh) return; mt = mt || o.material; o.updateWorldMatrix(true, false); const ge = o.geometry.clone().applyMatrix4(o.matrixWorld); ge.computeBoundingBox(); const b = ge.boundingBox, c = b.getCenter(new V()), sz = b.getSize(new V());
      const long = sz.x > sz.y && sz.x > sz.z ? 'x' : sz.y > sz.z ? 'y' : 'z'; ge.translate(-c.x, -c.y, -c.z); if (long === 'x') ge.rotateZ(PI / 2); else if (long === 'z') ge.rotateX(PI / 2); ge.computeBoundingBox(); const L = ge.boundingBox.max.y - ge.boundingBox.min.y; ge.scale(1 / L, 1 / L, 1 / L); geos.push(ge); });
    if (!geos.length) return; mt.color.setHex(0xb8a48c); mt.roughness = 1; mt.envMapIntensity = .6; // the scan is a pale dry branch. Hers have been sat on
    const sets = geos.map(() => []); TW.forEach((t, i) => { if (i < 300 && i % 3 === 2) return; sets[i % geos.length].push(t); });
    sets.forEach((list, k) => { const im = new THREE.InstancedMesh(geos[k], mt, list.length); im.castShadow = false; im.receiveShadow = true; list.forEach(([L, x, y, z, rx, ry, rz], i) => { const w = L * rand(.5, .75); im.setMatrixAt(i, new THREE.Matrix4().compose(p.set(x, y, z), q.setFromEuler(e.set(rx, ry, rz)), s.set(w, L * 1.15, w))); }); nestLook.add(im); });
    old.visible = false; old.geometry.dispose(); }, undefined, () => { });
  const fg = new THREE.RingGeometry(.001, .124, 40, 6).rotateX(-PI / 2), fp = fg.attributes.position; for (let i = 0; i < fp.count; i++) fp.setY(i, floorY(Math.hypot(fp.getX(i), fp.getZ(i)))); fg.computeVertexNormals(); add(fg, mat(0xffffff, { map: nestFloorTex(), roughness: 1 }), 0, 0, 0, nest);
  const fs = [], feather = q => { const g = new THREE.PlaneGeometry(.021, .048, 1, 3), p = g.attributes.position, uv = g.attributes.uv; for (let i = 0; i < p.count; i++) { p.setZ(i, (p.getY(i) / .048 + .5) ** 2 * .011); uv.setX(i, uv.getX(i) * .5 + q * .5); } g.computeVertexNormals(); return g; };
  for (let i = 0; i < 26; i++) { const a = rand(0, TAU), r = rand(.02, .135); fs.push(moved(feather(i % 3 ? 0 : 1), Math.cos(a) * r, floorY(Math.min(r, .12)) + rand(.004, .02) + (r > .1 ? .03 : 0), Math.sin(a) * r, -PI / 2 + rand(-.5, .5), rand(0, TAU), rand(-.4, .4))); }
  for (let i = 0; i < 9; i++) { const a = rand(0, TAU), r = rand(.19, .33); fs.push(moved(feather(i % 2), Math.cos(a) * r, .003, Math.sin(a) * r * .8 + .04, -PI / 2, rand(0, TAU), 0)); }
  // (no loose feathers: lying on twigs they floated)
  const bone = (L, r) => lathe([[.0001, -.5], [.8, -.495], [1.35, -.46], [1.5, -.41], [1.05, -.33], [.62, -.2], [.52, 0], [.58, .2], [.95, .34], [1.4, .43], [1.2, .48], [.6, .5], [.0001, .5]].map(([a, b]) => [a * r, b * L]), 10).scale(1, 1, .78), bs = []; // a hen's leg bone: flared, knuckled ends, not a cartoon dog bone
  for (const [x, y, z, ry, L] of [[.11, .058, .1, .4, .05], [-.13, .05, .06, 2, .042], [.02, .062, -.15, 1.1, .055], [-.33, .005, .1, .3, .05], [.36, .005, -.12, 1.7, .046], [.21, .005, .21, 2.6, .04], [-.1, .004, .23, .9, .036]]) bs.push(moved(bone(L, .0034), x, y, z, 0, ry, PI / 2 + rand(-.15, .15)));
  bs.push(moved(new THREE.TorusGeometry(.017, .0019, 5, 14, PI * 1.15), -.02, .062, .15, -PI / 2 + .2, 0, 2.4), moved(new THREE.TorusGeometry(.016, .0018, 5, 14, PI * 1.1), .29, .004, .12, -PI / 2, 0, .8)); // wishbones. Nobody got a wish
  bs.push(moved(new THREE.SphereGeometry(.012, 12, 8), -.3, .01, .18, 0, .5, 0, 1, .85, 1.25), moved(new THREE.ConeGeometry(.0052, .016, 6), -.289, .008, .199, PI / 2 + .25, .5, 0)); // a hen's skull
  add(merge(bs), mat(0xd8ccb0, { roughness: .62 }), 0, 0, 0, nest); }
const tape = add(new THREE.PlaneGeometry(.66, .0206).rotateX(-PI / 2), mat(0xffffff, { map: tapeTex(), roughness: .85 }), 0, .0012, CFG.line + .0103); tape.castShadow = false; // your side of it is safe
{ const tag = new THREE.Group(); tag.position.set(-.3, .0016, .05); tag.rotation.y = .35; T.add(tag); add(new THREE.PlaneGeometry(.08, .0467).rotateX(-PI / 2), mat(0xffffff, { map: tagTex(), roughness: .8 }), 0, 0, 0, tag).castShadow = false;
  add(new THREE.TubeGeometry(new THREE.CatmullRomCurve3([[-.033, .0006, 0], [-.05, .004, .004], [-.066, .006, -.006], [-.078, .0075, -.002], [-.07, .004, .008], [-.052, .003, -.002]].map(p => new V(...p))), 24, .0007, 5), mat(0xb9a57a, { roughness: 1 }), 0, 0, 0, tag); } // a tag on a string, tied to a twig that fell off
const tableTop = add(new THREE.CylinderGeometry(.8, .8, .04, 72), mat(0xffffff, { map: woodTex(), roughness: .88 }), 0, -.0201, -.2); tableTop.castShadow = false; catcher.visible = false; // a table of our own when you have not brought yours: on the landing page, on a desktop, in a headset without passthrough
hud.scale.setScalar(.62); slateAt(.31, .2, -.2, -.34, -.45);

// ── eggs ──
const eggG = lathe([...Array(17)].map((_, i) => { const a = i / 16 * PI; return [Math.max(.0001, Math.sin(a) * .0188 * (1 + .17 * Math.cos(a))), -Math.cos(a) * .0245]; }), 22), EM = KIND.map(k => mat(0xffffff, eggMaps(k.id))), EH = .0235;
const eggs = [], mouthQ = [], wp = (e, o) => o.copy(e.m.position).add(nest.position), holding = hd => eggs.find(e => e.held === hd);
const again = add(eggG, EM[0], 0, floorY(0) + EH, 0, nest); again.visible = false;
const bigE = { m: add(eggG, EM[4], 0, floorY(0) + .064, 0, nest), st: 'off', t: 0, v: new V(), open: 0 }; bigE.m.scale.setScalar(2.7);
const flies = new THREE.InstancedMesh(new THREE.SphereGeometry(.0017, 6, 4), mat(0x050505, { roughness: .4 }), 8); flies.frustumCulled = false; flies.castShadow = false; T.add(flies);
// shell: flat shards that tumble, land and lie there
const SN = 140, shM = new THREE.InstancedMesh(new THREE.TetrahedronGeometry(1).scale(1, .2, .8), new THREE.MeshStandardMaterial({ roughness: .45 }), SN), SH = [...Array(SN)].map(() => ({ life: 0, p: new V(), v: new V(), e: new THREE.Euler(), w: new V(), s: .004, rest: false })); let si = 0;
shM.frustumCulled = false; shM.castShadow = false; T.add(shM); for (let i = 0; i < SN; i++) { shM.setColorAt(i, col.setHex(0xffffff)); dm.scale.setScalar(0); dm.updateMatrix(); shM.setMatrixAt(i, dm.matrix); }
function shards(p, n, hex, speed = 1, dir = null, size = .0045) { for (let k = 0; k < n; k++) { const i = si++ % SN, q = SH[i]; q.life = rand(9, 16); q.p.copy(p); q.v.set(rand(-1, 1), rand(.1, 1.2), rand(-1, 1)).multiplyScalar(speed * rand(.2, .6)); if (dir) q.v.addScaledVector(dir, speed * rand(.5, 1.1)); q.e.set(rand(0, TAU), rand(0, TAU), rand(0, TAU)); q.w.set(rand(-14, 14), rand(-14, 14), rand(-14, 14)); q.s = size * rand(.5, 1.5); q.rest = false; shM.setColorAt(i, col.setHex(hex).multiplyScalar(rand(.75, 1.1))); } shM.instanceColor.needsUpdate = true; }
function shardsUpd(dt) { for (let i = 0; i < SN; i++) { const q = SH[i]; if (q.life <= 0) continue; q.life -= dt; if (!q.rest) { q.v.y -= 3.2 * dt; q.p.addScaledVector(q.v, dt); q.e.x += q.w.x * dt; q.e.y += q.w.y * dt; q.e.z += q.w.z * dt; if (q.p.y < .002) { q.p.y = .002; q.rest = true; q.e.x = q.e.z = 0; } }
  dm.position.copy(q.p); dm.rotation.copy(q.e); dm.scale.setScalar(q.life <= 0 ? 0 : q.s * Math.min(1, q.life * 2) * sm(.07, .3, q.p.distanceTo(head))); dm.updateMatrix(); shM.setMatrixAt(i, dm.matrix); } shM.instanceMatrix.needsUpdate = true; }
// what an egg is when it meets a table
const splats = [...Array(4)].map(() => { const g = new THREE.Group(); g.visible = false; T.add(g); const wg = new THREE.CircleGeometry(1, 22), p = wg.attributes.position; for (let i = 1; i < p.count; i++) { const k = 1 + .32 * Math.sin(i * 1.9) + .2 * Math.sin(i * 3.7 + 1); p.setXY(i, p.getX(i) * k, p.getY(i) * k); }
  const white = add(wg.rotateX(-PI / 2), mat(0xf4f0e2, { roughness: .07 }), 0, .0012, 0, g), yolk = add(new THREE.SphereGeometry(1, 16, 8, 0, TAU, 0, PI / 2), mat(0xffb000, { roughness: .08, clearcoat: 1 }), 0, .001, 0, g); white.castShadow = false; yolk.scale.set(.016, .009, .016); return { g, white, yolk, t: 0 }; }); let spi = 0;
function splat(p, k) { const s = splats[spi++ % 4]; s.g.position.set(p.x, 0, p.z); s.g.rotation.y = rand(0, TAU); s.g.visible = true; s.t = 16; s.white.scale.setScalar(.001); s.white.material.color.setHex(k === 2 ? 0x8a9a3a : k === 3 ? 0xf0c8b0 : 0xf4f0e2); s.yolk.material.color.setHex(KIND[k].yolk[0]);
  shards(_e.set(p.x, .02, p.z), 12, KIND[k].shell, .9); spray(_e, 14, .6, KIND[k].yolk, { size: .004, life: 14 }); SFX.splat(clamp(p.x * 2.5, -1, 1)); }
// a hatchling: mostly eye
const hatchlings = [0, 1].map(() => { const H = mkHatchling(); H.g.visible = false; T.add(H.g); return { g: H.g, hl: H, t: 9, from: new V() }; }); let hx = 0;
function hatchling(p) { const q = hatchlings[hx++ % 2]; q.from.copy(p); q.t = 0; q.g.visible = true; SFX.peep(4, clamp(p.x * 2.5, -1, 1)); }

// ── teaching without words: a hairline closes round the egg to take, and a trail of warm light runs from it to your mouth ──
const glowM = new THREE.MeshBasicMaterial({ color: 0xffe2a8, toneMapped: false, opacity: 0, ...ADD }), ring = add(new THREE.RingGeometry(.0262, .0282, 64), glowM, 0, 0, 0); ring.castShadow = false; ring.visible = false;
const trailM = new THREE.MeshBasicMaterial({ color: 0xffd890, toneMapped: false, ...ADD }), TRN = 22, trail = new THREE.InstancedMesh(new THREE.SphereGeometry(.0024, 8, 6), trailM, TRN); trail.frustumCulled = false; trail.castShadow = false; trail.visible = false; T.add(trail);
for (let i = 0; i < TRN; i++) trail.setColorAt(i, col.setHex(0xffffff));
const ghost = add(eggG, new THREE.MeshBasicMaterial({ color: 0xffd890, toneMapped: false, opacity: .0, ...ADD }), 0, 0, 0); ghost.castShadow = false; ghost.visible = false; ghost.scale.setScalar(.55);
const teach = { on: 0, egg: null, t: 0 }, _p0 = new V(), _p1 = new V(), _p2 = new V();
function teachUpd(dt) { // shown in the first nest until you have eaten one, and only while she sleeps
  if (again.visible) { ring.visible = true; trail.visible = ghost.visible = false; ring.position.copy(again.position).add(nest.position); ring.lookAt(_v.copy(head).applyMatrix4(T.matrixWorld)); const u = (S.t % 1.4) / 1.4; ring.scale.setScalar(lerp(2.4, 1, sm(0, .75, u))); glowM.opacity = sm(0, .3, u) * sm(1, .8, u) * .95; return; }
  const want = state === 'play' && wave === 0 && tut < 2 && D.st === 'sleep' && !cine.on; teach.on = lerp(teach.on, want ? 1 : 0, 1 - Math.exp(-dt * (want ? 2.5 : 8))); teach.t += dt;
  ring.visible = trail.visible = ghost.visible = teach.on > .02; if (!ring.visible) return;
  const held = eggs.find(e => e.held), e = held || (teach.egg && !teach.egg.done && teach.egg.st === 'nest' ? teach.egg : (teach.egg = eggs.filter(e => !e.done && e.st === 'nest' && e.k !== 2).sort((a, b) => b.m.position.z - a.m.position.z)[0])); if (!e) { ring.visible = trail.visible = ghost.visible = false; return; }
  wp(e, _p0); const u = (teach.t % 1.4) / 1.4; // the ring: closes on the egg like a pinch, once a beat and a half
  ring.position.copy(_p0); ring.lookAt(_v.copy(head).applyMatrix4(T.matrixWorld)); ring.scale.setScalar(held ? 1 : lerp(2.4, 1, sm(0, .75, u))); glowM.opacity = teach.on * (held ? 0 : sm(0, .3, u) * sm(1, .8, u) * .95);
  _p2.copy(mouth); _p1.lerpVectors(_p0, _p2, .5); _p1.y = Math.max(_p0.y, _p2.y) + .12; const k = held ? 1 : .35; // the trail: faint until the egg is in your fingers, then bright, always running toward your mouth
  for (let i = 0; i < TRN; i++) { const s = (i + 1) / (TRN + 1), a = 1 - s; _v.set(0, 0, 0).addScaledVector(_p0, a * a).addScaledVector(_p1, 2 * a * s).addScaledVector(_p2, s * s); const w = Math.pow(.5 + .5 * Math.cos((s - teach.t * .9 % 1) * TAU), 6);
    dm.position.copy(_v); dm.rotation.set(0, 0, 0); dm.scale.setScalar(teach.on * (.5 + .7 * w) * sm(1, .82, s) * (held ? 1.15 : .9)); dm.updateMatrix(); trail.setMatrixAt(i, dm.matrix); trail.setColorAt(i, col.setScalar(k * (.25 + .9 * w))); }
  trail.instanceMatrix.needsUpdate = true; trail.instanceColor.needsUpdate = true; // and once in a while a little egg of light makes the trip, to show what happens at the other end
  const g = (teach.t * .55) % 1; if (!held) { const s = sm(.1, .85, g) * .72, a = 1 - s; ghost.position.set(0, 0, 0).addScaledVector(_p0, a * a).addScaledVector(_p1, 2 * a * s).addScaledVector(_p2, s * s); ghost.rotation.set(s * 3, s * 5, 0); ghost.scale.setScalar(.55 * (1 - .5 * s)); ghost.material.opacity = teach.on * .75 * sm(.1, .25, g) * sm(.86, .7, g); if (g0 < .86 && g >= .86) { SFX.crunch(0, 0); shards(spit, 5, KIND[0].shell, .8, mdir, .003); } } else ghost.material.opacity = 0; g0 = g; }
let g0 = 0;

// ── the intro: the last hen goes down in the dark, she rises, looks at you, lays the eggs and goes to sleep. About twelve seconds, then it is yours ──
const fall = [].map(i => { const m = add(new THREE.PlaneGeometry(.021, .048), mat(0xffffff, { map: featherTex(), alphaTest: .5, side: THREE.DoubleSide, roughness: .9 }), 0, 0, 0); m.castShadow = false; m.visible = false; return { m, x: rand(-.08, .08), z: CFG.NZ + rand(-.06, .06), t0: .5 + i * .45, ph: rand(0, TAU) }; });
let played = false, expo = .95, eyeGlow = 0;
function startIntro() { state = 'intro'; st = st0 = -17.6; Shadow.play('story'); for (const e of eggs) nest.remove(e.m); eggs.length = 0; D.st = 'sleep'; D.t = 99; Mom.heads[0].set('sleep'); say('', ''); }
function introUpd(dt) { const h = Mom.heads[0];
  for (const f of fall) { const u = st - f.t0; f.m.visible = u > 0 && u < 9; if (!f.m.visible) continue; const y = Math.max(.035, .62 - u * .16); f.m.position.set(f.x + Math.sin(u * 2.4 + f.ph) * .05, y, f.z + Math.cos(u * 1.9 + f.ph) * .03); f.m.rotation.set(-PI / 2 + (y > .036 ? Math.sin(u * 3 + f.ph) * .7 : 0), u * .4 + f.ph, y > .036 ? Math.sin(u * 2.4 + f.ph) * .5 : 0); }
  expo = st < 1.4 ? .03 : st < 3.2 ? lerp(.03, .3, sm(1.4, 3.2, st)) : st < 9.6 ? lerp(.3, .62, sm(3.2, 6, st)) : lerp(.62, .95, sm(9.6, 11, st)); S.darkT = st < 9.6 ? .97 : lerp(.97, .55, sm(9.6, 11.4, st));
  if (st < -.5 && st > -16.8 && H.some(h => h.down)) { st = st0 = -.4; Shadow.stop(); } // a pinch skips the shadow story
  if (at(1.2)) { h.set('rise'); SFX.wake(1.6, h.pan); } if (at(4.4)) SFX.stare(h.pan); if (at(5.4)) SFX.flick(h.pan);
  if (at(6.2)) { h.set('lay'); Mom.heave = 2.4; SFX.heave(); Mom.tail.lay(4.3); } if (at(6.6)) lay(true); // the eggs come out of her tail, one plop at a time
  if (at(8.6)) { const e = eggs[0]; if (e) { e.fuse = 99; e.tap = 0; } SFX.peep(3, 0, .9); } // and one of them is already moving: these are more of her
  if (at(9.6)) { const e = eggs[0]; if (e) { delete e.fuse; e.m.rotation.z = e.rz; } h.set('yawn'); SFX.roar(2, h.pan, .3); later(900, () => SFX.sigh(h.pan)); } if (at(10.6)) say('Sticky Fingers', '');
  if (at(12)) { h.set('sleep'); } if (at(12.8)) { state = 'play'; played = true; toSleep(8); } }

// ── the sets: every nest she hides somewhere harder. Between nests the lights go down, her tail drags the old set into the dark and the new one comes out of it ──
const nestLook = new THREE.Group(); nest.add(nestLook); for (const ch of [...nest.children]) if (ch !== nestLook && ch !== again && ch !== bigE.m) nestLook.add(ch);
function boneTex() { const { ctx: c, tex } = ctex(256, 256); c.fillStyle = '#d6caa9'; c.fillRect(0, 0, 256, 256);
  for (let i = 0; i < 520; i++) { c.fillStyle = `rgba(${Math.random() < .55 ? '96,64,34' : '255,250,232'},${rand(.03, .13)})`; c.beginPath(); c.ellipse(rand(0, 256), rand(0, 256), rand(2, 34), rand(1, 6), rand(0, 3), 0, TAU); c.fill(); }
  for (let i = 0; i < 50; i++) { c.strokeStyle = `rgba(64,34,16,${rand(.15, .4)})`; c.lineWidth = rand(.5, 1.6); c.beginPath(); let x = rand(0, 256), y = rand(0, 256); c.moveTo(x, y); for (let k = 0; k < 5; k++) { x += rand(-14, 14); y += rand(-14, 14); c.lineTo(x, y); } c.stroke(); } // cracks and old blood
  tex.wrapS = tex.wrapT = THREE.RepeatWrapping; return tex; }
const boneM = mat(0xcbbb94, { map: boneTex(), roughness: .66 }), cage = new THREE.Group(); cage.visible = false; nest.add(cage); const RIBS = [];
{ const gs = [], SY = .21; // the cow from the shadow story, what is left of it: a spine over the nest, ribs down to the table on both sides, one of them snapped
  for (let k = 0; k < 13; k++) { const x = -.27 + k * .045, y = SY + Math.sin(k / 12 * PI) * .015; gs.push(moved(lathe([[.0001, -.011], [.012, -.011], [.014, -.007], [.008, -.004], [.008, .004], [.014, .007], [.012, .011], [.0001, .011]], 12), x, y, 0, 0, 0, PI / 2), moved(new THREE.ConeGeometry(.006, .034, 5), x, y + .03, 0, 0, 0, .3)); }
  for (let k = 0; k < 8; k++) for (const s of [-1, 1]) { const x = -.21 + k * .06, br = (k === 4 && s > 0 ? .5 : 1) * (.72 + .28 * Math.sin((k + .5) / 8 * PI)), pts = [];
    for (let i = 0; i <= 10; i++) { const th = i / 10 * 1.82 * br; pts.push(new V(x + th * .022 + Math.sin(th * 2) * .006 * s, Math.max(.006, .02 + (SY - .02) * Math.cos(th)), s * (.2 + .02 * Math.sin(k * 1.7)) * Math.sin(th) * (1 + .12 * Math.sin(th * 1.6)))); }
    gs.push(new THREE.TubeGeometry(new THREE.CatmullRomCurve3(pts), 20, .0056, 7), moved(new THREE.SphereGeometry(.009, 8, 6), pts[0].x, pts[0].y, pts[0].z)); RIBS.push(new THREE.CatmullRomCurve3(pts).getSpacedPoints(36)); }
  add(merge(gs), boneM, 0, 0, 0, cage); }
let setT = -1, setTo = 0, clack = 0, rub = 0;
function setLevel(w, now) { if (now) { nestLook.visible = w < 2; nestLook.position.z = 0; cage.visible = w === 1; cage.position.z = 0; setT = -1; return; } setT = 0; setTo = w; }
function setUpd(dt) { if (setT < 0) return; setT += dt; const w = setTo, out = sm(0, 1.4, setT), inn = 1 - sm(1.4, 2.8, setT);
  if (w === 1) { cage.visible = setT > 1.4; cage.position.z = -.55 * inn; }
  if (w === 2) { nestLook.position.z = cage.position.z = -.55 * out; if (out >= 1) nestLook.visible = cage.visible = false; }
  if (w === 0) { nestLook.visible = setT > 1.4; nestLook.position.z = -.55 * inn; cage.visible = false; }
  if (setT > 2.8) { setT = -1; nestLook.position.z = cage.position.z = 0; } }
function touchy(dt) { clack -= dt; rub -= dt; if (cage.visible && state === 'play' && clack < 0) for (const e of eggs) { if (!e.held || e.done) continue; const p0 = e.m.position; if (RIBS.some(pts => pts.some(p => p.distanceToSquared(p0) < .00042))) { const hd = e.held; drop(e, hd); e.v.set(0, -.2, 0); clack = .8; SFX.thwack(panOf(hd.tip)); cage.position.x = .004; later(70, () => cage.position.x = -.003); later(140, () => cage.position.x = 0); alarm(.5); flash('🦴', '👂', 1.4); break; } } if (state !== 'play' || D.st !== 'sleep' || cine.on) return;
  if (cage.visible && clack < 0) for (const hd of H) { if (!hd.on) continue; for (const tp of [hd.tip, hd.thumb]) { _e.copy(tp).sub(nest.position); for (const pts of RIBS) for (const p of pts) if (p.distanceToSquared(_e) < .00026) { clack = 1.3; SFX.thwack(panOf(tp)); cage.position.x = .004; later(70, () => cage.position.x = -.003); later(140, () => cage.position.x = 0); alarm(.55); flash('🦴', '👂', 1.4); return; } } } // brush a rib and the whole cage clacks
  if (wave === 2 && rub < 0) { const b = Mom.body; for (const hd of H) { if (!hd.on || hd.sp < .14) continue; for (let i = 0; i < b.n; i += 3) if (b.c[i].distanceToSquared(hd.tip) < (b.r[i] + .012) ** 2) { rub = 1.6; SFX.grumble(panOf(hd.tip)); alarm(.6); flash('🐍', '👂', 1.4); return; } } } } // grab roughly on her and she feels it
function coilSlots(n) { const b = Mom.body, ok = []; for (let i = 2; i < b.n - 2; i++) { const p = b.c[i]; if (p.z > -.37 && Math.abs(p.x) < .27) ok.push(i); } const out = []; for (let k = 0; k < n; k++) { const i = ok[Math.floor((k + .5) / n * ok.length)]; out.push(new V().copy(b.c[i]).add(_e.set(0, bodyR(i) + EH - .007, 0)).sub(nest.position)); } return out; }
const bodyR = i => Mom.body.r[i];

// ── the state of things ──
let wave = clamp(+QS.get('wave') || 0, 0, 3), W = WAVES[Math.min(wave, 2)], state = 'play', st = 0, st0 = 0, score = 0, combo = 0, gas = 0, belly = 0, burpT = -1, hics = 0, hicT = 0, chewT = 0, chewN = 0, flashT = 0, flashA = '', flashB = '', tut = 0, stirs = 0, hit = 0, sus = 0, striking = null, beat = 0, warm = 3, gurg = 6;
const D = { st: 'sleep', t: 5, who: [], faked: false, grace: 0, tailT: 12 }, mouth = new V(), mdir = new V(), spit = new V(), _s = new V(), pulses = [], at = t => st0 < t && st >= t, on = () => Mom.heads.filter(h => h.on), fingers = () => `${F.n} finger${F.n === 1 ? '' : 's'}`, panOf = p => clamp(p.x * 2.5, -1, 1);
const flash = (a, b = '', t = 1.5) => { flashA = a; flashB = b; flashT = t; };
function status() { if (flashT > 0) return say(flashA, flashB); if (state === 'won') return say(`🏆 ${score}`, `✋ ${F.n} · ★ ${hi} · 🤏 ↻`); if (state === 'over') return say('✋ 0', `${score} · ★ ${hi} · 🤏 ↻`); if (state !== 'play' && state !== 'boss') return;
  const g3 = Math.min(gas, CFG.gas), b = `✋ ${F.n}    💨 ${'●'.repeat(g3)}${'○'.repeat(CFG.gas - g3)}`;
  if (stirs < 3 && (D.st === 'stir' || D.st === 'watch')) say('👁 → ✋', '');
  else if (D.st === 'watch' && mouthQ.length) say('👁 → 🤐', '');
  else if (state === 'boss') say(bigE.st === 'held' ? '🥚 → 👄' : '🙌 🥚', b);
  else if (wave === 0 && tut === 0) say('🤏 🥚', '');
  else if (wave === 0 && tut === 1) say('🥚 → 👄', '');
  else say(`${score}`, b); }
function lay(pop = false) { W = WAVES[Math.min(wave, 2)]; for (const e of eggs) nest.remove(e.m); eggs.length = 0; const list = []; W.eggs.forEach((n, k) => { for (let i = 0; i < n; i++) list.push(k); }); list.sort(() => Math.random() - .5); const CS = wave === 2 ? coilSlots(list.length) : null; // the third time there is no nest: she lays them on herself
  list.forEach((k, i) => { const a = i * 2.4 + 1, r = Math.sqrt(i) * .027, x = CS ? CS[i].x : Math.cos(a) * r, z = CS ? CS[i].z : Math.sin(a) * r, y = CS ? CS[i].y : floorY(r) + EH, m = add(eggG, EM[k], x, y, z, nest); m.rotation.set(rand(-.3, .3), rand(0, TAU), rand(-.3, .3)); if (pop) m.scale.setScalar(.001);
    eggs.push({ m, k, i, st: 'nest', held: null, done: false, slot: new V(x, y, z), v: new V(), born: pop ? .9 + i * .42 : -1, pb: false, sq: false, q0: m.quaternion.clone(), cr: new V(), pop: 0, open: 0, tap: 0, rz: m.rotation.z }); }); }
function reset(w) { setLevel(w >= 3 ? 0 : w, true); Trail.reset(); again.visible = false; cineOff(); cine.n = 0; cine.done = null; resetFingers(); wave = w; score = combo = gas = belly = hics = 0; burpT = -1; mouthQ.length = 0; chewT = chewN = 0; flashT = 0; tut = stirs = 0; striking = null; sus = 0; pulses.length = 0; st = st0 = 0; bigE.st = 'off'; bigE.m.visible = false; D.faked = false; D.tailT = 12;
  for (const s of splats) s.g.visible = false; for (const q of SH) q.life = 0; Mom.show(1, wave >= 2); for (const h of Mom.heads) { h.set('sleep'); h.sus = 0; }
  if (wave === 3) { for (const e of eggs) nest.remove(e.m); eggs.length = 0; W = WAVES[2]; state = 'boss0'; st = st0 = 1; D.st = 'sleep'; D.t = 99; } else { lay(); state = 'play'; D.st = 'sleep'; D.t = wave ? 4 : 6; } status(); gs(); }

// ── the director: asleep → stirring (the warning) → watching → settling → asleep ──
function gs() { if (typeof F === "undefined") return; window.nxtGameState = { wave: wave + 1, score, fingers: F.n }; } // where the player is now: rides on every mark and the goodbye (gametrack.js)
const track = (e, d) => { gs(); try { window.nxtTrack && window.nxtTrack(e, d); } catch (x) { } }; // what happened, for the game's own numbers on nxtwebxr.com (public/gametrack.js)
function toSleep(t) { D.st = 'sleep'; D.t = t; for (const h of on()) if (h.st !== 'sleep') h.set('sleep'); }
function stir(t, who) { if (D.st === 'watch') { D.t = Math.max(D.t, 1.1); return; } if (D.st === 'bite') return; if (D.st === 'stir') { D.t = Math.min(D.t, t); return; }
  D.st = 'stir'; D.t = t; const hs = on(), r = Math.random(); D.who = who || (hs.length < 2 ? hs : r < .4 ? [hs[0]] : r < .8 ? [hs[1]] : hs); stirs++; for (const h of D.who) { h.set('stir'); SFX.wake(t, h.pan); } }
const alarm = t => stir(t, on()); // a noise: all of her wakes, and sooner
function watch() { D.st = 'watch'; D.t = rand(...W.watch); D.grace = CFG.grace; combo = 0; sus = 0; for (const h of D.who) { h.set('watch'); SFX.stare(h.pan); } }
function settle() { D.st = 'settle'; D.t = .6; for (const h of on()) if (h.st !== 'sleep') { h.set('settle'); SFX.sigh(h.pan); } }
function direct(dt) { if (D.st === 'bite') return; if (state === 'play' && wave === 0 && tut < 2 && D.st === 'sleep') return; D.t -= dt; if (D.t > 0) return;
  if (D.st === 'sleep') stir(W.stir); else if (D.st === 'stir') watch(); else if (D.st === 'watch') settle(); else { const fake = !D.faked && Math.random() < W.fake; D.faked = fake; toSleep(fake ? rand(.9, 1.4) : rand(...W.sleep)); } }
function judge(dt) { // she does not see a hand, she sees a hand move: how far it has drifted from where it froze, and how fast it is going
  if (D.st !== 'watch' || striking) { sus = Math.max(0, sus - dt * 3); for (const h of Mom.heads) h.sus = sus; return; } D.grace -= dt; let worst = 0, wh = null;
  for (const hd of H) { if (!hd.on || !hd.seen || hd.calm > 0 || hd.tip.z > CFG.line) { hd.anc = false; continue; } // out of her sight, on your side of the tape, or only just found again by the headset: not judged
    if (!hd.anc || D.grace > 0) { hd.anc = true; hd.av.copy(hd.sm); } const drift = hd.sm.distanceTo(hd.av); hd.av.lerp(hd.sm, 1 - Math.exp(-dt * .35)); // the spot it froze on creeps after it: slower than a centimetre a second goes unseen
    const s = D.grace > 0 ? 0 : Math.max(drift / CFG.shift, hd.sp / CFG.speed) * (wave === 0 && stirs <= 1 ? .55 : 1); if (s > worst) { worst = s; wh = hd; } }
  sus = worst > sus ? worst : lerp(sus, worst, 1 - Math.exp(-dt * 4)); for (const h of Mom.heads) { h.sus = h.st === 'watch' ? sus : 0; if (wh) h.susAt.copy(wh.tip); } if (worst >= 1 && wh) caught(wh); }
function caught(hd) { const h = on().filter(h => h.st === 'watch').sort((a, b) => a.pos.distanceTo(hd.tip) - b.pos.distanceTo(hd.tip))[0], k = nextFinger(hd); if (!h || k === undefined) return;
  striking = h; D.st = 'bite'; track('bite', { fingers: F.n - 1 }); combo = 0; const e = holding(hd); if (e) drop(e, hd); if (bigE.st === 'held') bigDrop();
  h.strike(hd, k, () => { hit = .07; pain.a = 1.25; pain.t = 0; muffle(2.6); beep(3900, 2.4, 'sine', .022); for (let i = 0; i < 9; i++) later(400 + i * 330, () => SFX.heart()); Trail.snap(F.n <= 1 ? 9 : 5, _v.copy(hd.tips[k])); const left = chop(hd, hd.tips[k], false); pulses.push({ hd, k, t: 0, n: 0 }); spot(hd.tips[k].clone(), () => { squirt(1.3); SFX.snap(); }); blood(h.mouth(_v), 20, .8, { life: 14 }); flash(`✋ ${F.n}`, '🩸', 2.2); cineStart(h, hd, k); }, null);
  cine.done = () => { striking = null; if (!F.n) { state = 'over'; st = st0 = 0; track('over', { score }); for (const h of on()) h.set('yawn'); later(2600, () => { if (state === 'over') for (const h of on()) h.set('sleep'); }); hi = best('stickyfingers', score); toSleep(99); SFX.over(); return; } D.st = 'watch'; D.who = [h]; D.t = .8; D.grace = .6; h.set('watch'); }; }

// ── eggs in hands ──
function drop(e, hd) { e.held = null; e.open = 0; e.st = 'fall'; e.v.copy(hd ? hd.vel : _v.set(0, 0, 0)).clampLength(0, 1).multiplyScalar(.4); e.soft = wp(e, _v).z > CFG.line; }
function eat(e) { e.done = true; e.held = null; e.st = 'gone'; e.m.visible = false; mouthQ.push({ k: e.k, fuse: e.fuse }); if (mouthQ.length === 1) chewT = chewN = 0; SFX.pop(); if (tut < 2) { tut = 2; if (wave === 0 && state === 'play') D.t = Math.min(D.t, 2.4); } }
function hatch(e) { e.done = true; e.held = null; e.st = 'gone'; e.m.visible = false; wp(e, _v); SFX.crack(); shards(_v, 12, KIND[3].shell, .8); spray(_v, 10, .6, KIND[3].yolk, { size: .003, life: 10 }); hatchling(_v); alarm(.4); flash('🐣', '👂'); }
function handsEggs(dt) { for (const hd of H) { hd.atMouth = S.sim ? hd.on && hd.tip.y > .3 : hd.gone < 2 && hd.tip.distanceTo(mouth) < CFG.cover; const e = holding(hd); // a hand at your mouth is at the edge of what the headset sees: where it was last seen is where it is
    if (e && !hd.seen && hd.gone > .12) { if (hd.tip.distanceTo(mouth) < CFG.lost || hd.tip.z > CFG.line - .04) { if (mouthQ.length < CFG.stuff) eat(e); } else if (!hd.on) { e.held = null; e.st = 'home'; } continue; } // lost on the way to your mouth: you meant to eat it. Lost over the nest: it goes back, quietly
    if (!hd.on) continue; _d.copy(hd.tip).lerp(hd.thumb, .5);
    if (hd.down && !e && bigE.st !== 'held') { let bestE = null, bd = CFG.grab; for (const g of eggs) { if (g.done || g.held || g.born >= 0 || g.st === 'fall') continue; const d = wp(g, _v).distanceTo(_d); if (d < bd) { bd = d; bestE = g; } } // one pinch, one egg: the nearest
      if (bestE) { bestE.held = hd; bestE.st = 'held'; bestE.open = 0; spot(_d.clone(), () => SFX.pick(bestE.k));  if (bestE.k === 3 && bestE.fuse === undefined) bestE.fuse = CFG.fuse; if (tut < 1) tut = 1; } continue; }
    if (!e) continue; e.m.position.copy(_d).sub(nest.position);
    if (_d.distanceTo(mouth) < CFG.mouth || S.sim && hd.tip.y > .3) { if (mouthQ.length < CFG.stuff) eat(e); else flash('👄 ⏳', '', .8); }
    else if (!hd.pinch) { if ((e.open += dt) > .12) { if (_d.distanceTo(mouth) < CFG.toss && mouthQ.length < CFG.stuff) eat(e); else drop(e, hd); } } else e.open = 0; } }
const _q = new THREE.Quaternion(), _up = new V(0, 1, 0);
function eggsUpd(dt) { let buzz = 0, fi = 0; for (const e of eggs) { const m = e.m;
    if (e.born >= 0) { m.visible = false; if (!e.pb && e.born < .72) { e.pb = true; Mom.tail.push(); } if ((e.born -= dt) < 0) { e.pop = .85; m.visible = true; SFX.lay(panOf(m.position)); } continue; }
    if (e.pop > 0) { e.pop -= dt; const k = clamp(1 - e.pop / .85, 0, 1), cw = sm(0, .55, k), dk = sm(.55, 1, k), dr = Mom.tail.dir;
      e.cr.copy(Mom.tail.end).sub(nest.position).addScaledVector(dr, -.024 + cw * .032); _q.setFromUnitVectors(_up, dr);
      if (k < .55) { const w = Math.sin(k * 38) * .035 * (1 - cw); m.position.copy(e.cr); m.quaternion.copy(_q); m.scale.set(.5 + cw * .45 + w, .55 + cw * .45 - w, .5 + cw * .45 + w); if (k > .48 && !e.sq) { e.sq = true; SFX.squelch(); } }
      else { m.position.lerpVectors(e.cr, e.slot, dk * dk); m.position.y += Math.sin(dk * PI) * .012; m.quaternion.copy(_q).slerp(e.q0, sm(0, .85, dk)); m.rotateX((1 - dk) * 2.5); m.scale.setScalar(1); }
      if (e.pop <= 0) { m.position.copy(e.slot); m.quaternion.copy(e.q0); m.scale.setScalar(1); SFX.plop(panOf(m.position)); } } if (e.done) continue;
    if (e.st === 'fall') { e.v.y -= 4 * dt; m.position.addScaledVector(e.v, dt); const inNest = Math.hypot(m.position.x, m.position.z) < .118, fl = inNest ? floorY(Math.hypot(m.position.x, m.position.z)) + EH : EH;
      if (m.position.y < fl) { m.position.y = fl; if (inNest) { e.st = 'home'; SFX.putBack(); } else if (e.soft || Math.abs(e.v.y) < .55) { e.st = 'table'; e.v.set(0, 0, 0); SFX.putBack(); } else { e.done = true; e.st = 'gone'; m.visible = false; splat(wp(e, _v), e.k); alarm(.6); flash('🍳', '👂'); } } } // an egg and a table
    else if (e.st === 'home') { m.position.lerp(e.slot, 1 - Math.exp(-dt * 10)); if (m.position.distanceTo(e.slot) < .002) e.st = 'nest'; }
    if (e.fuse !== undefined) { e.fuse -= dt; const k = 1 - clamp(e.fuse / CFG.fuse, 0, 1); m.rotation.z = e.rz + Math.sin(S.t * 34) * (.08 + .3 * k); if ((e.tap -= dt) < 0) { e.tap = lerp(.5, .09, k); SFX.tap(); } if (e.fuse <= 0) { hatch(e); continue; } } // you warmed it. Now it is in a hurry
    else if (e.k === 3) m.rotation.z = e.rz + Math.sin(S.t * 2.3 + e.i) * .05 + (Math.sin(S.t * .9 + e.i * 2) > .93 ? Math.sin(S.t * 40) * .12 : 0); // something turns over inside
    if (e.k === 2) { wp(e, _v); for (let j = 0; j < 2 && fi < 8; j++, fi++) { const a = S.t * (5 + j * 2.3) + e.i * 3 + j * 2; dm.position.set(_v.x + Math.cos(a) * .03, _v.y + .02 + Math.sin(a * 1.7) * .012, _v.z + Math.sin(a) * .03); dm.rotation.set(0, 0, 0); dm.scale.setScalar(1); dm.updateMatrix(); flies.setMatrixAt(fi, dm.matrix); }
      if (!S.poster) for (const hd of H) if (hd.on) buzz = Math.max(buzz, e.held === hd ? 1 : clamp(1 - hd.tip.distanceTo(_v) / .13, 0, .7)); } }
  for (; fi < 8; fi++) { dm.scale.setScalar(0); dm.updateMatrix(); flies.setMatrixAt(fi, dm.matrix); } flies.instanceMatrix.needsUpdate = true; SFX.buzz(buzz);
  EM[2].emissiveIntensity = .45 + .55 * Math.pow(Math.max(0, Math.sin(S.t * 3.4)), 3); EM[3].emissiveIntensity = .3 + .3 * Math.pow(Math.max(0, Math.sin(S.t * 4.6)), 2); EM[4].emissiveIntensity = .4 + .25 * Math.sin(S.t * 1.7);
  for (const s of splats) if (s.g.visible) { s.t -= dt; s.white.scale.setScalar(lerp(s.white.scale.x, .034, 1 - Math.exp(-dt * 6)) * (s.t < 1 ? Math.max(.001, s.t) : 1)); s.yolk.scale.set(.016, .009, .016).multiplyScalar(s.t < 1 ? Math.max(.001, s.t) : 1); if (s.t <= 0) s.g.visible = false; }
  for (const q of hatchlings) if (q.g.visible) { q.t += dt; q.hl.update(Math.max(0, q.t)); const k = clamp(q.t / 1.3, 0, 1); _v.copy(q.from).lerp(_e.set(0, .05, CFG.NZ - .13), k); _v.y = Math.max(lerp(q.from.y, .0, sm(0, .3, k)), 0) + Math.abs(Math.sin(q.t * 17)) * .004 + sm(.7, 1, k) * .06; q.g.position.copy(_v); q.g.rotation.y = Math.atan2(-q.from.x, CFG.NZ - .13 - q.from.z); q.g.scale.setScalar(1 - sm(.85, 1, k)); if (k >= 1) q.g.visible = false; } // back to mother, on the double
  for (let i = pulses.length - 1; i >= 0; i--) { const p = pulses[i]; p.t += dt; if (p.t > p.n * .42 + .25) { p.n++; if (p.hd.on) { blood(p.hd.tips[p.k], 10, .7, { dir: _v.set(0, .7, 0), life: 14, size: .003 }); spot(p.hd.tips[p.k], () => squirt(.45)); } if (p.n > 3) pulses.splice(i, 1); } } } // a stump keeps time with your heart for a while

// ── your mouth ──
const puff = (n, size) => cloud(_v.copy(spit).addScaledVector(mdir, .12), n, 0x9aa83a, size, 1.8, _d.copy(mdir).multiplyScalar(.4));
function crunchFx(k, stuffed, big = 0) { SFX.crunch(stuffed ? 1 : 0, big); shards(spit, 5 + (stuffed ? 3 : 0) + big * 5, KIND[k].shell, 1.1, mdir); spray(spit, 6 + (stuffed ? 4 : 0) + big * 8, 1, KIND[k].yolk, { dir: mdir, size: .004, life: 12, wide: .4 }); } // shell and yolk leave by the way they came in
function chew(dt) { const m = mouthQ[0]; if (!m) return; const n = m.k === 1 ? 4 : 3, stuffed = mouthQ.length > 1;
  if (m.fuse !== undefined && (m.fuse -= dt) <= 0) { mouthQ.shift(); chewT = chewN = 0; combo = 0; SFX.crack(); SFX.yelp(); blood(spit, 26, 1, { dir: mdir, life: 14, wide: .5 }); shards(spit, 8, KIND[3].shell, 1, mdir); hatchling(_e.copy(spit).addScaledVector(mdir, .12)); alarm(.4); flash('🐣 👅', '🩸', 2); return; } // you held it in your mouth too long
  if (D.st === 'watch') return; // she would hear it. The mouthful waits
  chewT += dt * (stuffed ? 1.25 : 1);
  if (chewN < n) { if (chewT > chewN * CFG.chew) { chewN++; crunchFx(m.k, stuffed); if (chewN > 1) SFX.squelch(); if (m.k === 3 && chewN === 1) { SFX.peep(1, 0, .8); flash('🐣', '', 1.2); } if (m.k === 2) retch(); } }
  else if (chewT > (n - 1) * CFG.chew + CFG.gulp) { mouthQ.shift(); chewT = chewN = 0; swallow(m.k); } }
function retch() { mouthQ.length = 0; chewT = chewN = 0; combo = 0; gas = 0; burpT = -1; SFX.retch(); alarm(.45); flash('🤢', '🤮', 2.2); // and everything else in your mouth with it
  later(400, () => { spray(spit, 64, 1.35, [0x7a8f2a, 0x4a2a5a, 0xc8b830, 0x5a6a1a, 0xf2ecd0], { dir: mdir, size: .0055, life: 16, wide: .5 }); cloud(_v.copy(spit).addScaledVector(mdir, .15), 5, 0x6a8a2a, .09, 2.5, _d.copy(mdir).multiplyScalar(.5)); }); }
function swallow(k) { const K = KIND[k]; belly++; combo++; const pts = K.pts * combo; score += pts; gas += K.gas; SFX.gulp(); if (combo > 1) SFX.combo(combo); if (k === 1) { SFX.bling(); shards(spit, 10, 0xffd860, 1, mdir, .003); }
  flash(`+${pts}`, combo > 1 ? `×${combo}` : k === 1 ? '✨' : k === 3 ? '🐣' : `🥚 ${score}`, 1.1);
  if (gas >= CFG.gas && burpT < 0) { burpT = CFG.warn; SFX.rumble(CFG.warn); } // three eggs down: here it comes
  else if (Math.random() < .4) later(380, () => { if (state === 'play' && burpT < 0) { SFX.burp(.1 + Math.min(belly, 20) * .012); puff(2, .05); } }); // a small one. She sleeps through those
  else if (Math.random() < .5) later(260, () => SFX.smack()); }
function burps(dt) { if (burpT > 0) { flash('💨 → 🤭', '', .2); if ((burpT -= dt) <= 0) { burpT = -1; gas = 0;
      if (H.some(h => h.atMouth)) { SFX.stifled(); score += 2; hics = 3; hicT = .8; flash('🤭 +2', '', 1.8); } // into your hand
      else { SFX.burp(clamp(.55 + belly * .025, .55, 1)); puff(6, .09); spray(spit, 8, .8, 0xf2ecd0, { dir: mdir, size: .0025, life: 6, wide: .4 }); alarm(.5); flash('💨', '👂', 1.8); } } } // the fuller you are, the bigger it is
  if (hics > 0 && (hicT -= dt) < 0) { hics--; hicT = rand(.9, 1.3); SFX.hic(); if (D.st === 'sleep') { D.t = Math.max(.3, D.t - .6); const h = on()[0]; SFX.grumble(h.pan); h.vel.y += .25; } } // each hiccup costs a little of her sleep
  if (gas >= CFG.gas - 1 && burpT < 0 && (gurg -= dt) < 0) { gurg = rand(4, 7); SFX.gurgle(.8); } }
function tails(dt) { const tl = Mom.tail; if (W.tail && D.st === 'sleep' && D.t > 1.7 && tl.st === 'rest' && (D.tailT -= dt) < 0) { D.tailT = rand(...W.tail); tl.sweep(); } // only in her sleep, and never just before she wakes
  for (const hd of H) if (hd.on && !tl.hit[hd.i] && tl.hits(hd.tip)) { tl.hit[hd.i] = true; SFX.thwack(panOf(hd.tip)); const e = holding(hd); if (e) { drop(e); e.v.set(rand(-.5, .5), .9, .5); e.soft = false; } bigDrop(); alarm(.55); flash('🐍 → 🙌', '', 1.8); } }

// ── the big one ──
function bigDrop() { if (bigE.st !== 'held') return; bigE.st = 'fall'; bigE.v.set(0, 0, 0); bigE.open = 0; }
function bigUpd(dt) { const b = bigE, m = b.m, y0 = floorY(0) + .064; if (b.st === 'off') return; b.t += dt; m.rotation.y += dt * .2;
  if (b.st === 'born') { const k = sm(0, .9, b.t); _e.copy(Mom.tail.end).sub(nest.position); m.position.lerpVectors(_e, _s.set(0, y0, 0), k); m.position.y += Math.sin(k * PI) * .09; m.scale.setScalar(Math.max(.001, 2.7 * (.3 + .7 * sm(0, .35, b.t)) * (1 + Math.sin(clamp(b.t / .35, 0, 1) * PI) * .18))); if (b.t > .95) { b.st = 'nest'; SFX.thwack(0); } return; } // out of the end of her tail, squeezed, and over into the nest
  const both = S.sim ? H[0].on && H[0].pinch : H.every(h => h.on && h.pinch), mid = _d; if (S.sim) mid.copy(H[0].tip); else mid.copy(H[0].tip).lerp(H[0].thumb, .5).add(_e.copy(H[1].tip).lerp(H[1].thumb, .5)).multiplyScalar(.5); wp(b, _v);
  if (b.st === 'nest') { if (state === 'boss' && both && (S.sim ? H[0].tip.distanceTo(_v) < .09 : H[0].tip.distanceTo(_v) < .13 && H[1].tip.distanceTo(_v) < .13)) { b.st = 'held'; b.open = 0; SFX.pick(4); Trail.snap(6, _v); } }
  else if (b.st === 'held') { m.position.copy(mid).sub(nest.position); m.position.y -= .02; const lostNear = H.some(h => !h.seen && h.gone > .12) && mid.distanceTo(mouth) < .32; // both hands at your mouth: the headset will lose one of them. You meant it
    if (mid.distanceTo(mouth) < .2 || lostNear || S.sim && H[0].tip.y > .3) { b.st = 'off'; m.visible = false; state = 'boss2'; st = st0 = 0; D.st = 'sleep'; D.t = 99; SFX.pop(); flashT = 0; return; }
    if (!both) { if ((b.open += dt) > (H.some(h => !h.seen) ? .6 : .2)) bigDrop(); } else b.open = 0; }
  else if (b.st === 'fall') { b.v.y -= 4 * dt; m.position.addScaledVector(b.v, dt); m.position.x = lerp(m.position.x, 0, 1 - Math.exp(-dt * 6)); m.position.z = lerp(m.position.z, 0, 1 - Math.exp(-dt * 6)); if (m.position.y < y0) { m.position.y = y0; b.st = 'nest'; SFX.thwack(0); alarm(.6); flash('🥚', '👂', 1.6); } } }

// ── the replay. When she takes a finger you are put beside her jaws, in the dark: once as it was, once slowly, and then you watch it go down her throat ──
const prop = new THREE.Group(), skinM = mat(0xa87a5e, { roughness: .62 }), nailM = mat(0xd9b3a6, { roughness: .25, clearcoat: 1 }); prop.visible = false; T.add(prop); // a hand to stand in for yours. It is not yours
const PF = [[-.05, .045, .6], [-.027, .07, 0], [-.009, .078, 0], [.009, .072, 0], [.027, .058, 0]].map(([x, L, a], k) => { const g = new THREE.Group(); g.position.set(x, 0, k ? -.04 : -.005); g.rotation.y = a; prop.add(g);
  add(moved(new THREE.CapsuleGeometry(.0088, L - .0176, 5, 12), 0, 0, -L / 2, PI / 2), skinM, 0, 0, 0, g); add(moved(new THREE.SphereGeometry(.0062, 10, 6), 0, .0064, -L + .0095, 0, 0, 0, .85, .3, 1.25), nailM, 0, 0, 0, g);
  return { g, tip: new V(x - Math.sin(a) * L, 0, (k ? -.04 : -.005) - Math.cos(a) * L) }; });
add(moved(new THREE.SphereGeometry(1, 18, 12), 0, -.001, .006, 0, 0, 0, .041, .0125, .05), skinM, 0, 0, 0, prop); add(moved(new THREE.CylinderGeometry(.027, .031, .24, 14), 0, -.002, .16, PI / 2, 0, 0, 1, 1, .75), skinM, 0, 0, 0, prop);
const stump = add(new THREE.SphereGeometry(.0092, 12, 8), mat(0x7a0008, { roughness: .1 }), 0, 0, 0, prop); stump.visible = false;
const handBones = null; // no model hands in the replay: you watch it happen to your own
const cine = { on: false, view: false, ph: '', t: 0, h: null, hd: null, k: 0, n: 0, drip: 0, at: new V(), p0: new V(), done: null };
function cineStart(h, hd, k) { Object.assign(cine, { on: true, ph: 'live', t: 0, h, hd, k }); cine.at.copy(h.biteAt); cine.p0.copy(h.pos0); }
function cineShot(slow) { const c = cine, h = c.h; h.pos.copy(c.p0); h.vel.set(0, 0, 0); h.set('strike'); h.prey = null; h.bit = false; h.pos0.copy(c.p0); h.biteAt.copy(c.at); h.g.position.copy(h.pos); c.ph = slow ? 'slow' : 'real'; c.t = 0; c.drip = .2; S.blink = .15;
  PF[c.k].g.visible = true; stump.visible = false; SFX.screech(h.pan); if (slow) SFX.slow();
  h.onBite = () => { PF[c.k].g.visible = false; stump.visible = true; blood(c.at, slow ? 70 : 34, 1.3, { life: 14, size: .0026 }); squirt(); }; h.onDone = slow ? cineEnd : null; }
function cineOff() { if (cine.view) { S.blink = .15; viewBack(); for (const hd of H) { hd.calm = .6; hd.anc = false; } } cine.on = cine.view = false; S.rate = 1; S.darkT = .55; prop.visible = false; } // the table is back where it was: where your hands turn up on it is not a movement they made
function cineEnd() { cineOff(); const d = cine.done; cine.done = null; if (d) d(); }
function cineUpd(dt) { const c = cine, h = c.h; if (!c.on) return; c.t += dt; if (handBones) PF.forEach((f, j) => handBones[j] && handBones[j].scale.setScalar(f.g.visible ? 1 : .02));
  if (c.ph === 'live') { if (c.t < .32) return; // her jaws have shut and shaken. Cut
    const m = c.hd.i === 0 ? -1 : 1, tip = PF[c.k].tip; prop.scale.x = m; prop.position.set(c.at.x - tip.x * m, c.at.y, c.at.z - tip.z); PF.forEach((f, j) => f.g.visible = !c.hd.off[j] || j === c.k); stump.position.copy(PF[c.k].g.position); prop.visible = false; prop.updateMatrix();
    _d.subVectors(c.at, c.p0).setY(0); if (_d.lengthSq() < 1e-4) _d.set(0, 0, 1); _d.normalize(); _e.set(-_d.z, 0, _d.x); if (_e.z < 0) _e.negate(); // beside the line she strikes along, on your side of it
    _s.lerpVectors(c.p0, c.at, .55); _v.copy(_s).addScaledVector(_e, .42); _v.y = Math.max(.12, _s.y + .05); S.darkT = .95; cineShot(c.n++ > 0); return; } // the first one you lose is shown twice. After that, only slowly
  if (c.ph === 'real') { S.rate = 1; if (h.st !== 'strike' || h.t > .5) cineShot(true); return; }
  const f = c.n > 2 ? 1.6 : 1; S.rate = Math.min(1.3, f * (h.st === 'strike' ? (h.t < .13 ? .5 : h.t < .235 ? .1 : h.t < .3 ? .06 : .4) : lerp(.4, 1.25, sm(0, .5, h.t))));
  if (h.bit && (c.drip -= dt * S.rate) < 0) { c.drip = .36; blood(_v.copy(stump.position).applyMatrix4(prop.matrix), 9, .7, { dir: _d.set(0, .7, 0), life: 14, size: .003 }); squirt(.4); } } // the stump keeps time

// ── a level up: a fanfare, the nest throws up gold, stars on the sign ──
function levelUp(n) { [523, 659, 784, 1047, 1319].forEach((f, i) => later(i * 95, () => beep(f, i === 4 ? .7 : .2, 'triangle', .07))); later(480, () => SFX.bling()); SFX.clear();
  const p = new V(0, .08, CFG.NZ); shards(p, 40, 0xffd860, 1.6, new V(0, 1, 0), .004); spray(p, 30, 1.4, [0xffd860, 0xffe9a0, 0xffb400], { size: .004, life: 6, up: .6 }); Trail.snap(4, p);
  flash(`${'★'.repeat(n)}${'☆'.repeat(Math.max(0, 3 - n))}`, `🥚 ${score}   ✋ ${F.n}`, 3.4); }

// ── what happens between the eating ──
let nw = 0, hi = 0;
function flow(dt) {
  if (state === 'play') { if (!mouthQ.length && burpT < 0 && !striking && eggs.length && eggs.every(e => e.done || e.k === 2)) { state = 'clear'; st = st0 = 0; nw = wave + 1; SFX.clear(); settle(); track('round_end', { label: 'nest ' + (wave + 1), score, fingers: F.n }); } }
  else if (state === 'clear') { if (at(.05)) flash(`✓ ${score}`, `✋ ${F.n}`, 1.5); if (at(1)) { if (nw < 3) { setLevel(nw); Mom.tail.sweep(); hiss(1.4, .06, 260, .8); later(900, () => SFX.thwack(0)); } else { setLevel(0); Shadow.play('boss'); } } // the scene change, in the dark
    if (nw < 3) { expo = st < .9 ? .95 : st < 4.2 ? lerp(.95, .1, sm(.9, 1.4, st)) : lerp(.1, .95, sm(4.2, 5, st)); S.darkT = st < .9 ? .55 : st < 4.2 ? .96 : lerp(.96, .55, sm(4.2, 5, st)); } if (at(.8)) toSleep(99);
    if (nw < 3) { if (at(5)) { for (const e of eggs) if (!e.done) { e.done = true; e.m.visible = false; } Mom.heave = 1.8; SFX.heave(); Mom.tail.lay(1.6 + WAVES[Math.min(nw, 2)].eggs.reduce((a, b) => a + b) * .42); flash('🥚 🥚 🥚', '', 2.2); } // she lays more in her sleep. You can hear every one
      if (at(5.6)) { wave = nw; gs(); lay(true); if (wave === 2) { Mom.show(1, true); const h = Mom.heads[1]; h.pos.copy(h.root); h.vel.set(0, 0, 0); h.grow = .01; h.set('rise'); SFX.heave(); later(250, () => SFX.squelch()); later(700, () => SFX.squelch()); later(1600, () => { h.set('roar'); SFX.roar(1.1, .5, .8); }); flash('🐍 🐍', '', 2.6); } }
      if (nw === 2 && at(8)) { Mom.heads[1].set('settle'); SFX.sigh(.5); }
      if (at(7.3 + W.eggs.reduce((a, b) => a + b) * .42)) { state = 'play'; toSleep(4); D.tailT = rand(6, 9); } }
    else if (at(4.8)) { state = 'boss0'; st = st0 = 1; for (const e of eggs) if (!e.done) { e.done = true; e.m.visible = false; } } }
  else if (state === 'boss0') { if (at(1.2)) { Mom.show(1, true); for (const h of Mom.heads) { h.set('roar'); SFX.roar(1.5, h.side * .5, h.side < 0 ? 1 : .8); } flash('👁 👁 👁', '', 2); } // the third wave goes properly wrong
    if (at(2.7)) { for (const h of Mom.heads) h.set('stir'); Mom.heave = 2; SFX.heave(); Mom.tail.lay(2.2); }
    if (at(3.5)) { bigE.st = 'born'; bigE.t = 0; bigE.m.visible = true; bigE.m.position.copy(Mom.tail.end).sub(nest.position); bigE.m.scale.setScalar(.001); SFX.plop(0); later(130, () => SFX.plop(0)); flash('🙌 🥚', '', 2.4); }
    if (at(4.3)) for (const h of Mom.heads) { h.set('settle'); SFX.sigh(h.pan); }
    if (at(5)) { state = 'boss'; wave = 3; gs(); W = WAVES[2]; toSleep(6); D.tailT = rand(7, 10); } }
  else if (state === 'boss2') { // the finale, from your own seat
    S.darkT = st < 9.2 ? lerp(.6, .94, sm(1, 6, st)) : lerp(.94, .6, sm(10.3, 12.3, st)); S.rate = st > 8.6 && st < 9.2 ? lerp(1, .3, sm(8.6, 8.95, st)) : 1; // the room closes in round you, and time thickens just before
    for (let i = 0; i < 7; i++) if (at(.05 + i * .3)) crunchFx(4, true, 1); // seven bites. She wakes on the fourth and there is nothing she can do
    if (at(1)) for (const h of on()) { h.set('stir'); SFX.wake(1.2, h.pan); } if (at(2.1)) SFX.gulp(1);
    if (at(2.3)) for (const h of on()) { h.loomD = .72; h.loomJ = .04; h.set('loom'); SFX.stare(h.pan); } // both heads up, high, and their eyes find yours
    if (st > 2.3 && st < 9.2) for (const h of on()) { const lag = h.side > 0 ? 1.1 : 0, u1 = sm(2.8 + lag, 6.4 + lag, st), u2 = sm(6.4 + lag * .4, 8.6, st); h.loomD = lerp(.72, .44, u1) - .14 * u2 + .012 * Math.sin(st * 1.7 + h.side); h.loomJ = lerp(.04, .3, u1) + .4 * u2 + .04 * Math.sin(st * 4 + h.side * 2);
      if (st > 8.75) { const k = sm(8.75, 9.12, st); h.loomD = lerp(h.loomD, h.side < 0 ? .17 : .26, k); h.loomJ = lerp(h.loomJ, 1.1, k); } } // slowly closer, mouths opening, and then the lunge
    if (at(3.2)) SFX.rumble(2.2); if (at(4.4)) for (const h of on()) SFX.flick(h.pan); if (at(5.6)) SFX.stare(Mom.heads[0].pan); if (at(6.5)) for (const h of on()) SFX.flick(h.pan); if (at(7.4)) SFX.rumble(1.6); if (at(7.9)) SFX.stare(Mom.heads[1].pan); if (at(8.75)) for (const h of on()) SFX.screech(h.pan);
    if (st > 2.3 && st < 8.5 && (beat -= dt) < 0) { beat = lerp(.95, .3, sm(2.3, 8.3, st)); SFX.heart(); } // your heart, faster and faster, and then nothing: the silence before
    if (st > 4.4 && st < 9.1 && Math.random() < dt * 2.5) for (const h of on()) cloud(h.mouth(_v), 1, 0xcfc8b8, .035, 1.1, _d.copy(head).sub(h.pos).normalize().multiplyScalar(.12)); // her breath, on your face
    if (at(9.2)) { later(260, () => Trail.snap(10, new V(0, .2, -.32))); SFX.megaBurp(2.9); for (const h of on()) h.set('blown'); flash('💨 💨 💨', '', 3); pain.a = .6; pain.t = 0; } // and the burp saves you
    if (st > 9.2 && st < 12) { nest.position.x = rand(-.003, .003); if (Math.random() < dt * 16) puff(1, .1); if (Math.random() < dt * 30) spray(spit, 3, 1.6, [0xf2ecd0, 0xffb400, 0x9aa83a], { dir: mdir, size: .003, life: 8, wide: .5 }); if (Math.random() < dt * 9) shards(_v.set(rand(-.12, .12), .06, CFG.NZ + rand(-.1, .1)), 2, 0x6a5a48, 1.2, _d.set(0, .3, -1), .006); }
    if (at(12)) { nest.position.x = 0; for (const h of on()) { h.set('dazed'); SFX.whimper(h.pan); } later(350, () => SFX.thwack(0)); }
    if (at(13.6)) { score += KIND[4].pts + F.n * 5; hi = best('stickyfingers', score); state = 'won'; st = st0 = 0; flashT = 0; SFX.clear(); cineOff(); track('won', { score, fingers: F.n }); } }
  else if (state === 'won' || state === 'over') { if (at(2.2)) printBest(); if (at(3.2)) { again.visible = true; SFX.plop(0); } if (again.visible) again.position.y = floorY(0) + EH + Math.abs(Math.sin(st * 2.2)) * .005; // the end: the trail cam prints its best frame, and one new egg turns up. Take it to go again
    if (again.visible && H.some(h => h.down && (S.sim || _d.copy(h.tip).lerp(h.thumb, .5).distanceTo(_e.copy(again.position).add(nest.position)) < .07))) reset(0); } } // over, or won: pinch and it starts again, without leaving the headset

for (const hd of H) { hd.av = new V(); hd.q0 = new V(); hd.sp = 0; }
function update(dt) {
  if (warm > 0 && --warm === 0) { Mom.show(1, false); bigE.m.visible = false; } // everything was on screen for the first frames: every shader built and every texture sent before anyone puts the headset on
  renderer.toneMappingExposure = !S.poster && (state === 'intro' || state === 'clear') ? expo : .95; setUpd(dt); touchy(dt); shardsUpd(dt * S.rate); if (S.poster) { Mom.snore = false; eggsUpd(dt); Mom.update(dt); return; }
  mouth.copy(head).addScaledVector(look, .03); mouth.y -= .075; _s.set(look.x, 0, look.z).normalize(); spit.copy(mouth).addScaledVector(_s, .1); spit.y -= .04; mdir.set(_s.x, .16, _s.z).normalize(); // what leaves your mouth leaves it forward and down onto the table, not up into your eyes
  for (const hd of H) { hd.sp = lerp(hd.sp, hd.sm.distanceTo(hd.q0) / Math.max(dt, .001), .35); hd.q0.copy(hd.sm); }
  st0 = st; st += dt; flashT -= dt; let mdt = dt; if (hit > 0) { hit -= dt; mdt = 0; } // the world holds still for a blink when her jaws close
  handsUpd(dt); Shadow.update(dt); Trail.update(dt); cineUpd(dt); if ((state === 'play' || state === 'boss') && !cine.on) { direct(dt); judge(dt); handsEggs(dt); chew(dt); burps(dt); tails(dt); }
  if (state === 'intro') introUpd(dt); teachUpd(dt); bigUpd(dt); eggsUpd(dt); flow(dt);
  { const ww = on().some(h => h.st === 'watch' || h.st === 'strike') ? .3 + .7 * clamp(sus, 0, 1) : on().some(h => h.st === 'stir') ? .2 : 0; eyeGlow = lerp(eyeGlow, ww, 1 - Math.exp(-dt * 10)); Mom.mats.eye.emissive.setRGB(eyeGlow * 1.6, eyeGlow * .12, eyeGlow * .02); // her eyes light when she looks: the one thing every player reads
    if ((state === 'play' || state === 'boss') && !cine.on) S.darkT = .55 + .25 * Math.min(1, eyeGlow * 2); }
  const w = on().filter(h => h.st === 'watch' || h.st === 'strike'); SFX.growl(state === 'over' || !w.length ? 0 : .3 + .7 * clamp(sus, 0, 1), w.length ? w[0].pan : 0, 1 + clamp(sus, 0, 1) * .25);
  if (D.st === 'watch' && (state === 'play' || state === 'boss') && (mouthQ.length || H.some(holding) || bigE.st === 'held') && (beat -= dt) < 0) { beat = .78 - .25 * clamp(sus, 0, 1); SFX.heart(); } // your own, when she is looking and your hands are full
  Mom.snore = D.st === 'sleep' && (state !== 'intro' || st > 12) && state !== 'over' && state !== 'won' && state !== 'boss2'; const near = H.find(h => h.on && h.tip.z < CFG.line); for (const h of Mom.heads) h.eye3 = near ? near.tip : null; // her third eye stays on your hand, whatever the other two are doing
  Mom.update(mdt * S.rate); status();
  musicLevel(state === 'intro' ? (st < 0 ? .5 : .16) : state === 'boss2' ? (st < 2 ? .1 : st < 9.2 ? 0 : st < 11.8 ? .05 : .3) : state === 'won' || state === 'over' ? .32 : state === 'clear' ? .3 : D.st === 'watch' || D.st === 'stir' || cine.on ? .07 : .2, state === 'boss2' && st > 2 && st < 9.2 ? .6 : 1.2); } // the music: full under the film, low under the game, almost gone when she looks at you, and gone for the finale: the silence before

{ const w0 = wave; wave = 1; lay(); wave = w0; W = WAVES[Math.min(wave, 2)]; Mom.show(1, true); bigE.m.visible = true; for (const s of splats) { s.g.visible = true; s.g.position.set(0, 0, -.45); s.t = 1.2; } hatchlings.forEach((q, i) => { q.from.set(i ? .34 : -.3, 0, .16); q.t = i * -.4; q.g.visible = true; }); say('Sticky Fingers', 'NXT/WebXR'); }
start(update, { ready() { Trail.warm(); document.getElementById('go').textContent = 'Play'; }, begin() { musicStart(); reset(clamp(+QS.get('wave') || 0, 0, 3)); if (!played && wave === 0 && !QS.has('skip')) startIntro(); catcher.visible = S.ar; tableTop.visible = !S.ar; S.darkT = .55; loadSamples(); },
  poster(cam) { const tall = cam.aspect < 1, a = Math.sin(S.t * .1) * .05; cam.position.set((tall ? .1 : .44) + a, tall ? 1.16 : 1.03, tall ? .34 : -.02 - a * .5); cam.lookAt(tall ? 0 : -.28, tall ? .74 : .83, tall ? -.62 : -.565); } });
window.__SF = { CFG, D, Mom, H, S, cine, babies: hatchlings, trail: Trail, eggs, nest, state: () => state, st: () => st, info: () => ({ state, wave, score, combo, gas, belly, fingers: F.n, d: D.st, t: +D.t.toFixed(2), eggs: eggs.filter(e => !e.done).length, mouth: mouthQ.length, big: bigE.st, tail: Mom.tail.st, heads: Mom.heads.map(h => h.on ? h.st : '-').join(',') }), // for testing from the console
  eat(k = 0) { const e = eggs.find(e => !e.done && e.k === k); if (e) eat(e); return !!e; }, wake: (t = .5) => alarm(t), sleep: (t = 60) => toSleep(t), jump: w => reset(w), tail: () => Mom.tail.sweep(), burp: () => { gas = CFG.gas; burpT = .3; },
  bite(i = 0) { D.st = 'watch'; D.who = on(); D.t = 2; for (const h of D.who) h.set('watch'); H[i].on = H[i].seen = true; caught(H[i]); }, clear() { for (const e of eggs) if (e.k !== 2 && !e.done) { e.done = true; e.m.visible = false; } },
  hatch() { const e = eggs.find(e => !e.done && e.k === 3); if (e) e.fuse = .4; }, drop() { const e = eggs.find(e => !e.done); if (e) { e.m.position.set(.1, .15, .2); e.st = 'fall'; e.v.set(0, 0, 0); e.soft = false; } }, big() { if (bigE.st === 'nest') { bigE.st = 'off'; bigE.m.visible = false; state = 'boss2'; st = st0 = 0; D.st = 'sleep'; D.t = 99; } } };

if (QS.has('trailer')) import('./trailer.js'); // the trailer: nothing of it loads in the game
