// STICKY FINGERS · the trail camera. Somebody was studying her: a camo trail cam strapped to a stake at the edge of the nest.
// It fires on the moments worth keeping (a bite, a burp she hears, the last egg) and takes them as night frames, grey and grainy, stamped like the real thing.
// At the end it prints the best one onto the table: you can pick it up. The frames wait on the page when you take the headset off.
import { THREE, V, T, S, H, PI, TAU, add, mat, rbox, moved, merge, lathe, ctex, renderer, scene, rand, clamp, lerp, sm, beep, hiss, head } from './core.js'; // a 1920s plate camera
import { handSkin } from './hands.js';

const _a = new V(), _b = new V();
// ── the camera itself: a moulded body in leaf camo, a hood over a dark lens, a grid of IR emitters, a strap round a stake driven into the table ──
const cam = new THREE.Group(); cam.position.set(-.37, 0, .03); cam.rotation.y = 1.9; T.add(cam); // on the left at the edge of the nest, looking across it at where your hands come in
const woodM = mat(0x4a2a16, { roughness: .45, clearcoat: .6, clearcoatRoughness: .3 }), leatherM = mat(0x16100c, { roughness: .7 }), brass = mat(0xc9a04a, { metalness: 1, roughness: .28 }), glassM = mat(0x07080a, { roughness: .02, clearcoat: 1, metalness: .2 }), irM = mat(0x2a2620, { metalness: .8, roughness: .5, emissive: 0x000000 });
{ for (let k = 0; k < 3; k++) { const a = k / 3 * TAU + .5, l = add(new THREE.CylinderGeometry(.0035, .005, .24, 7).translate(0, .12, 0), woodM, Math.cos(a) * .06, 0, Math.sin(a) * .06, cam); l.lookAt(T.localToWorld(cam.localToWorld(new V(0, .2, 0)))); l.rotateX(PI / 2); } // a wooden tripod
  add(new THREE.CylinderGeometry(.018, .02, .012, 16), brass, 0, .2, 0, cam); // the head
  const body = new THREE.Group(); body.position.set(0, .235, 0); body.rotation.x = .3; cam.add(body);
  add(rbox(.07, .07, .055, .004, 2), woodM, 0, 0, -.02, body); // the box, polished mahogany
  add(lathe([...Array(9)].map((_, i) => [.024 - i * .0012 + (i % 2) * .003, i * .005]), 4).rotateX(PI / 2).rotateZ(PI / 4), leatherM, 0, 0, .007, body); // the bellows
  add(rbox(.05, .05, .006, .002), woodM, 0, 0, .05, body); add(lathe([[.0001, 0], [.012, 0], [.012, .016], [.01, .018], [.0001, .018]], 24).rotateX(PI / 2), brass, 0, 0, .053, body); add(new THREE.CircleGeometry(.0088, 24), glassM, 0, 0, .0712, body); // lens board, brass barrel, glass
  add(new THREE.CylinderGeometry(.0015, .0015, .07, 6).translate(0, .035, 0), brass, .03, .02, -.01, body); add(rbox(.04, .004, .014, .001), irM, .03, .056, -.01, body); } // the flash pan on its rod: magnesium powder
const led = add(new THREE.SphereGeometry(.001, 4, 3), new THREE.MeshBasicMaterial({ color: 0x000000 }), 0, -1, 0, cam); led.visible = false;
const flashL = new THREE.PointLight(0xfff4e0, 0, 2, 2); flashL.position.set(.03, .3, .02); cam.add(flashL);

// ── taking one ──
const W = 640, Hh = 480, rt = new THREE.WebGLRenderTarget(W, Hh, { samples: 0 }), pcam = new THREE.PerspectiveCamera(58, W / Hh, .02, 8); pcam.layers.enable(1); T.add(pcam);
const px = new Uint8Array(W * Hh * 4), shot = ctex(W, Hh + 56, true);
let n = 0, flashT = 0, cool = 0; const runId = Date.now().toString(36).slice(-4).toUpperCase();
export const Trail = { photos: [], best: null, cam, print: null,
  snap(score = 1, look = null) { if (cool > 0 && score < 3) return; cool = .6; flashT = .12; hiss(.25, .12, 1800, .8); later2(60, () => hiss(.03, .06, 4200, 2)); if (window.__puff) window.__puff(cam.localToWorld(new V(.03, .31, -.01)));
    if (S.poster) return; try { handSkin(true); cam.updateMatrixWorld(true); cam.localToWorld(pcam.position.set(0, .26, .09)); T.worldToLocal(pcam.position); pcam.lookAt(T.localToWorld(_a.copy(look || _b.set(-.02, .06, -.12)))); pcam.updateMatrixWorld(true);
      const xr = renderer.xr.enabled, old = renderer.getRenderTarget(); renderer.xr.enabled = false; led.visible = false; renderer.setRenderTarget(rt); renderer.clear(); const au = renderer.shadowMap.autoUpdate; renderer.shadowMap.autoUpdate = false; renderer.render(scene, pcam); renderer.shadowMap.autoUpdate = au; const pend = readAsync(); renderer.setRenderTarget(old); renderer.xr.enabled = xr; led.visible = true; handSkin(false);
      pend(() => develop(px.slice(), url => { const p = { url, score, t: Date.now() }; this.photos.push(p); if (!this.best || score >= this.best.score) this.best = p; if (this.photos.length > 8) this.photos.splice(this.photos.indexOf(this.photos.filter(q => q !== this.best).sort((a, b) => a.score - b.score)[0]), 1); save(); })); } catch (e) { handSkin(false); console.warn('trail cam', e); } },
  warm() { try { handSkin(true); const o = renderer.getRenderTarget(); renderer.setRenderTarget(rt); renderer.clear(); renderer.render(scene, pcam); renderer.setRenderTarget(o); handSkin(false); } catch (e) { handSkin(false); } }, // one picture behind the start button, so the first real one costs nothing
  reset() { this.photos.length = 0; this.best = null; n = 0; if (this.print) this.print.g.visible = false; },
  update(dt) { cool -= dt; flashT -= dt; flashL.intensity = flashT > 0 ? 9 * flashT / .12 : 0; irM.emissive.setScalar(flashT > 0 ? 3 * flashT / .12 : 0); printUpd(dt); } };
const later2 = (ms, f) => setTimeout(f, ms);
function readAsync() { const gl = renderer.getContext(), buf = gl.createBuffer(); gl.bindBuffer(gl.PIXEL_PACK_BUFFER, buf); gl.bufferData(gl.PIXEL_PACK_BUFFER, px.byteLength, gl.STREAM_READ); gl.readPixels(0, 0, W, Hh, gl.RGBA, gl.UNSIGNED_BYTE, 0); gl.bindBuffer(gl.PIXEL_PACK_BUFFER, null); const sync = gl.fenceSync(gl.SYNC_GPU_COMMANDS_COMPLETE, 0); gl.flush();
  return cb => { const poll = () => { if (gl.clientWaitSync(sync, 0, 0) === gl.TIMEOUT_EXPIRED) return setTimeout(poll, 10); gl.deleteSync(sync); gl.bindBuffer(gl.PIXEL_PACK_BUFFER, buf); gl.getBufferSubData(gl.PIXEL_PACK_BUFFER, 0, px); gl.bindBuffer(gl.PIXEL_PACK_BUFFER, null); gl.deleteBuffer(buf); cb(); }; setTimeout(poll, 10); }; }
// the developing: linear light to grey, a toe and a shoulder, the hot centre an IR flash gives, grain, then the stamp along the bottom
function develop(px, done) { const c = shot.ctx, img = c.createImageData(W, Hh), d = img.data; n++; const id = n; let y0 = 0; // a few rows per frame, so taking a picture never costs a frame
  const step = () => { const y1 = Math.min(Hh, y0 + 48); for (let y = y0; y < y1; y++) for (let x = 0; x < W; x++) { const i = ((Hh - 1 - y) * W + x) * 4, o = (y * W + x) * 4, L = (px[i] * .3 + px[i + 1] * .59 + px[i + 2] * .11) / 255, dx = x / W - .5, dy = y / Hh - .48, r2 = dx * dx * 1.4 + dy * dy * 2;
    let v = 1 - Math.exp(-L * 3.4 * (1.25 - r2 * 1.3)); v = Math.pow(Math.max(0, v), 1 / 2.1) * 235 + 12 + (Math.random() - .5) * 26; v = v < 0 ? 0 : v > 255 ? 255 : v; d[o] = Math.min(255, v * 1.08 + 10); d[o + 1] = v * .9; d[o + 2] = v * .68; d[o + 3] = 255; } y0 = y1; if (y0 < Hh) return setTimeout(step, 16);
  c.fillStyle = '#efe5cf'; c.fillRect(0, 0, W, Hh + 56); c.putImageData(img, 0, 0);
  const t = new Date(), z = v => String(v).padStart(2, '0'); c.fillStyle = '#4a3420'; c.font = 'italic 24px Georgia, "Times New Roman", serif'; c.textBaseline = 'middle';
  c.fillText(`${z(t.getDate())}.${z(t.getMonth() + 1)}.${t.getFullYear()}`, 22, Hh + 28); c.textAlign = 'right'; c.fillText(`№ ${id}`, W - 22, Hh + 28); c.textAlign = 'left';
  setTimeout(() => done(shot.cv.toDataURL('image/jpeg', .86)), 16); }; step(); }
function save() { try { localStorage.setItem('sf-trail', JSON.stringify({ t: Date.now(), best: Trail.best && Trail.best.url, all: Trail.photos.map(p => p.url) })); } catch (e) { try { localStorage.setItem('sf-trail', JSON.stringify({ t: Date.now(), best: Trail.best && Trail.best.url, all: [] })); } catch (e2) { } } }

// ── the print: out of a slot in the top of the camera, onto the table in front of you. Pinch it up and look at it ──
const paperM = mat(0xf4f2ec, { roughness: .6 }), picM = new THREE.MeshStandardMaterial({ roughness: .35, color: 0xffffff });
export function printBest() { const p = Trail.best; if (!p) return; const im = new Image(); im.onload = () => { const tx = new THREE.Texture(im); tx.encoding = THREE.sRGBEncoding; tx.needsUpdate = true; if (picM.map) picM.map.dispose(); picM.map = tx; picM.needsUpdate = true; }; im.src = p.url;
  if (!Trail.print) { const g = new THREE.Group(); T.add(g); add(moved(rbox(.088, .0012, .078, .002), 0, 0, 0), paperM, 0, 0, 0, g); add(new THREE.PlaneGeometry(.08, .0644).rotateX(-PI / 2), picM, 0, .00075, -.0038, g).castShadow = false; Trail.print = { g, st: 'out', t: 0, v: new V(), held: null }; }
  const q = Trail.print; q.g.visible = true; q.st = 'out'; q.t = 0; q.held = null; later2(0, () => beep(190, .9, 'sawtooth', .025, 150)); hiss(.9, .05, 900, 1); }
const P0 = new V(), PEND = new V(-.2, .0012, .16);
function printUpd(dt) { const q = Trail.print; if (!q || !q.g.visible) return; q.t += dt; const g = q.g;
  if (q.st === 'out') { cam.localToWorld(P0.set(0, .255, .0)); T.worldToLocal(P0); const u = sm(0, 1, q.t); g.position.copy(P0); g.position.y += u * .045; g.rotation.set(-PI / 2 + .25, cam.rotation.y, 0); if (q.t > 1.05) { q.st = 'fall'; q.v.set(.15, .5, .25); } }
  else if (q.st === 'fall') { const k = 1 - Math.exp(-dt * 2.2); g.position.lerp(PEND, k); g.position.y = Math.max(.0012, g.position.y + Math.sin(q.t * 7) * .002); g.rotation.x = lerp(g.rotation.x, 0, k * 1.4); g.rotation.z = lerp(g.rotation.z, .2, k); g.rotation.y = lerp(g.rotation.y, .35, k); if (g.position.distanceTo(PEND) < .004) { q.st = 'rest'; hiss(.05, .04, 1400, 2); } }
  else if (q.st === 'rest') { for (const h of H) if (h.down && h.on) { _a.copy(h.tip).lerp(h.thumb, .5); if (_a.distanceTo(g.position) < .06) { q.st = 'held'; q.held = h; hiss(.04, .05, 3000, 2); } } }
  else if (q.st === 'held') { const h = q.held; if (!h.on || !h.pinch) { q.st = 'fall'; PEND.set(g.position.x, .0012, g.position.z); q.t = 0; return; } _a.copy(h.tip).lerp(h.thumb, .5); g.position.lerp(_a, 1 - Math.exp(-dt * 30)); g.lookAt(T.localToWorld(_b.copy(head))); g.rotateX(PI / 2); } }

window.__TRAIL = Trail; // for testing from the console
