// STICKY FINGERS · every surface is painted here at load: her hide (colour, a normal map of the scales, how wet each one is), four kinds of egg, her eyes,
// bark for the twigs, the matted floor of the nest, feathers, the tape on the table, the tag tied to the nest.
import { THREE, ctex, rand, pick, PI, TAU, FONT, MONO, clamp, sm } from './core.js';

const rgb = (a, al) => al === undefined ? `rgb(${a[0] | 0},${a[1] | 0},${a[2] | 0})` : `rgba(${a[0] | 0},${a[1] | 0},${a[2] | 0},${al})`, mix = (a, b, t) => a.map((v, i) => v + (b[i] - v) * t);
const ell = (c, x, y, w, h, r = 0) => { c.beginPath(); c.ellipse(x, y, w, h, r, 0, TAU); }, rep = t => { t.wrapS = t.wrapT = THREE.RepeatWrapping; return t; };
const soft = (c, x, y, r, col, a) => { const g = c.createRadialGradient(x, y, 0, x, y, r); g.addColorStop(0, rgb(col, a)); g.addColorStop(1, rgb(col, 0)); c.fillStyle = g; c.fillRect(x - r, y - r, r * 2, r * 2); };
const around = (Z, x, f) => { f(0); if (x < 40) f(Z); if (x > Z - 40) f(-Z); }; // paint it again across the seam, so what wraps round an egg has no edge
function veins(cs, Z, n, o) { // things that branch: veins on a bad egg, blood vessels round an embryo, gold in the cracks of the big one. cs: [canvas, colour] pairs painted alike
  for (let v = 0; v < n; v++) { const st = [[o.x ?? rand(0, Z), o.y ?? rand(0, Z), rand(0, TAU), o.w || 2.4, o.len || 46]];
    while (st.length) { let [x, y, a, w, len] = st.pop(); for (let i = 0; i < len && w > .35; i++) { a += rand(-.45, .45); const nx = x + Math.cos(a) * 4.5, ny = y + Math.sin(a) * 4.5;
      for (const [c, col] of cs) { c.strokeStyle = col; c.lineWidth = w; c.lineCap = 'round'; around(Z, x, ox => { c.beginPath(); c.moveTo(x + ox, y); c.lineTo(nx + ox, ny); c.stroke(); }); }
      x = nx; y = ny; w *= .965; if (Math.random() < .07 && st.length < 5) st.push([x, y, a + rand(.5, 1.1) * (Math.random() < .5 ? -1 : 1), w * .7, len * .5]); } } } }

// ── her hide. Rows of keeled scales laid like roof tiles, wide plates along the belly. Painted twice: once in colour, once as height, and the height becomes the normal map and the wetness ──
export function hideMaps(o = {}) { const { cols = 28, rows = 36, belly = true, Z = 512 } = o, col = ctex(Z, Z), hgt = ctex(Z, Z, false), c = col.ctx, h = hgt.ctx, cw = Z / cols, rh = Z / rows;
  const R = (i, j, s = 0) => { const v = Math.sin(((i + cols) % cols) * 127.1 + ((j + rows) % rows) * 311.7 + s * 74.7) * 43758.5453; return v - Math.floor(v); }; // the same scale every time it is asked for: the pattern tiles
  const tone = (x, y) => { const t = belly ? Math.abs(x / Z - .5) * 2 : .6; let p = mix([126, 118, 94], [40, 50, 44], sm(.2, .48, t)); p = mix(p, [15, 19, 18], sm(.58, .95, t)); // 0 along the belly line, 1 along the spine
    if (belly) { const b = (y / Z * 4) % 1; p = mix(p, [74, 86, 60], sm(.5, .8, t) * .85 * sm(0, .14, b) * sm(.56, .4, b)); } return p; }; // pale saddles across her back
  const kite = (x, y, w, hh) => g => { g.beginPath(); g.moveTo(x, y - hh); g.bezierCurveTo(x + w * 1.2, y - hh * .5, x + w * 1.1, y + hh * .45, x, y + hh); g.bezierCurveTo(x - w * 1.1, y + hh * .45, x - w * 1.2, y - hh * .5, x, y - hh); g.closePath(); };
  c.fillStyle = '#090b0a'; c.fillRect(0, 0, Z, Z); h.fillStyle = 'rgb(36,36,36)'; h.fillRect(0, 0, Z, Z);
  if (belly) for (let j = 0; j < rows / 2; j++) { const y = j * rh * 2, x0 = Z * .4, w = Z * .2, k = .85 + R(3, j, 5) * .3, g = c.createLinearGradient(0, y, 0, y + rh * 2); g.addColorStop(0, rgb([70, 66, 52].map(v => v * k))); g.addColorStop(.75, rgb([148, 140, 112].map(v => v * k))); g.addColorStop(1, rgb([40, 38, 30])); c.fillStyle = g; c.fillRect(x0, y, w, rh * 2);
    const hg = h.createLinearGradient(0, y, 0, y + rh * 2); hg.addColorStop(0, 'rgb(70,70,70)'); hg.addColorStop(.8, 'rgb(230,230,230)'); hg.addColorStop(1, 'rgb(30,30,30)'); h.fillStyle = hg; h.fillRect(x0, y, w, rh * 2); }
  for (let j = rows; j >= -1; j--) for (let i = -1; i <= cols; i++) { const x = (i + (j & 1 ? .5 : 0)) * cw + cw / 2, y = j * rh + rh / 2, t = belly ? Math.abs(x / Z - .5) * 2 : 1; if (belly && t < .19) continue;
    const k = .76 + R(i, j) * .42, p = tone(((x % Z) + Z) % Z, ((y % Z) + Z) % Z).map(v => v * k), w = cw * .58, hh = rh * 1.04, path = kite(x, y, w, hh); if (R(i, j, 1) < .06) { p[0] += 30; p[1] += 24; p[2] += 6; } // the odd scale gone the colour of old brass
    const g = c.createLinearGradient(0, y - hh, 0, y + hh); g.addColorStop(0, rgb(p.map(v => v * .4))); g.addColorStop(.6, rgb(p)); g.addColorStop(1, rgb(p.map(v => v * 1.3 + 9)));
    c.fillStyle = g; path(c); c.fill(); c.strokeStyle = 'rgba(0,0,0,.6)'; c.lineWidth = 1.1; c.stroke(); c.strokeStyle = 'rgba(255,255,255,.08)'; c.lineWidth = 1; c.beginPath(); c.moveTo(x, y - hh * .3); c.lineTo(x, y + hh * .85); c.stroke(); // the keel down the middle
    const hg = h.createRadialGradient(x, y + hh * .3, 0, x, y + hh * .1, w * 1.1); hg.addColorStop(0, 'rgba(255,255,255,1)'); hg.addColorStop(.65, 'rgba(180,180,180,.7)'); hg.addColorStop(1, 'rgba(30,30,30,.1)'); h.fillStyle = hg; path(h); h.fill(); h.strokeStyle = 'rgba(0,0,0,.8)'; h.lineWidth = 1.4; h.stroke(); }
  const d = h.getImageData(0, 0, Z, Z).data, nrm = ctex(Z, Z, false), rgh = ctex(Z, Z, false), ni = nrm.ctx.createImageData(Z, Z), ri = rgh.ctx.createImageData(Z, Z), at = (x, y) => d[(((y + Z) % Z) * Z + (x + Z) % Z) * 4];
  for (let y = 0; y < Z; y++) for (let x = 0; x < Z; x++) { const dx = (at(x - 1, y) - at(x + 1, y)) / 255 * 3.4, dy = (at(x, y - 1) - at(x, y + 1)) / 255 * 3.4, l = Math.hypot(dx, dy, 1), i = (y * Z + x) * 4, v = at(x, y) / 255;
    ni.data[i] = (dx / l * .5 + .5) * 255; ni.data[i + 1] = (dy / l * .5 + .5) * 255; ni.data[i + 2] = (1 / l * .5 + .5) * 255; ni.data[i + 3] = 255; ri.data[i] = ri.data[i + 1] = ri.data[i + 2] = (.86 - v * .52) * 255; ri.data[i + 3] = 255; } // a scale is polished where it stands proud, dull in the seams
  nrm.ctx.putImageData(ni, 0, 0); rgh.ctx.putImageData(ri, 0, 0); return { map: rep(col.tex), normalMap: rep(nrm.tex), roughnessMap: rep(rgh.tex) }; }

// ── eggs. u runs round the egg, v from the blunt end up ──
export function eggMaps(kind) { const Z = 256, col = ctex(Z, Z), c = col.ctx;
  if (kind === 'plain') { // the ones you want: warm cream, freckled toward the blunt end, a pearl of clear coat over it
    const g = c.createLinearGradient(0, 0, 0, Z); g.addColorStop(0, '#f3ecd8'); g.addColorStop(1, '#dfcfa8'); c.fillStyle = g; c.fillRect(0, 0, Z, Z);
    for (let i = 0; i < 150; i++) soft(c, rand(0, Z), rand(0, Z), rand(8, 30), Math.random() < .5 ? [205, 186, 146] : [255, 251, 238], rand(.05, .14));
    for (let i = 0; i < 380; i++) { const x = rand(0, Z), y = Z * (1 - Math.pow(Math.random(), 1.9) * .96), r = Math.random() < .08 ? rand(2.5, 5.5) : rand(.5, 2.2), ro = rand(0, PI), a = rand(.25, .8); c.fillStyle = rgb(pick([[78, 52, 32], [104, 72, 44], [58, 40, 30]]), a); around(Z, x, ox => { ell(c, x + ox, y, r * rand(1, 1.7), r, ro); c.fill(); }); }
    return { map: col.tex, roughness: .36, clearcoat: .6, clearcoatRoughness: .25 }; }
  if (kind === 'gold') { // worth five. Gold leaf, a little hammered, and the maker's stamp where a farm would stamp its date
    const rg = ctex(Z, Z, false), r = rg.ctx; c.fillStyle = '#e2ad3e'; c.fillRect(0, 0, Z, Z); r.fillStyle = 'rgb(62,62,62)'; r.fillRect(0, 0, Z, Z);
    for (let i = 0; i < 900; i++) { const x = rand(0, Z), y = rand(0, Z); c.strokeStyle = Math.random() < .5 ? `rgba(255,236,170,${rand(.05, .16)})` : `rgba(120,74,10,${rand(.05, .14)})`; c.lineWidth = rand(.5, 1.6); c.beginPath(); c.moveTo(x, y); c.lineTo(x + rand(-3, 3), y + rand(8, 30)); c.stroke(); }
    for (let i = 0; i < 260; i++) { const x = rand(0, Z), y = rand(0, Z), s = rand(4, 10), v = rand(30, 130) | 0; soft(r, x, y, s, [v, v, v], .8); soft(c, x, y, s, [255, 240, 190], .08); }
    c.save(); c.translate(Z / 2, Z * .5); c.strokeStyle = 'rgba(70,34,6,.62)'; c.fillStyle = 'rgba(70,34,6,.7)'; c.lineWidth = 1.6; ell(c, 0, 0, 44, 23); c.stroke(); c.textAlign = 'center'; c.font = `600 13px ${FONT}`; c.fillText('NXT/WebXR', 0, 1); c.font = `500 7px ${MONO}`; c.fillText('24K  ·  № 002', 0, 12); c.restore();
    return { map: col.tex, roughnessMap: rg.tex, roughness: 1, metalness: 1 }; }
  if (kind === 'rotten') { // the ones you do not: bruise-dark, veined, weeping. The veins glow and the glow has a pulse
    const emi = ctex(Z, Z), rg = ctex(Z, Z, false), e = emi.ctx, r = rg.ctx; c.fillStyle = '#2a1930'; c.fillRect(0, 0, Z, Z); e.fillStyle = '#000'; e.fillRect(0, 0, Z, Z); r.fillStyle = 'rgb(196,196,196)'; r.fillRect(0, 0, Z, Z);
    for (let i = 0; i < 70; i++) { const x = rand(0, Z), y = rand(0, Z), s = rand(10, 34), p = pick([[66, 78, 30], [16, 10, 20], [84, 44, 92], [40, 52, 22]]); around(Z, x, ox => soft(c, x + ox, y, s, p, .4)); }
    veins([[c, 'rgba(176,206,62,.8)'], [e, 'rgb(150,190,40)']], Z, 15, { w: 2.6, len: 44 });
    for (let i = 0; i < 6; i++) { const x = rand(10, Z - 10), w = rand(7, 15), len = rand(50, 170), drip = g => { g.beginPath(); g.moveTo(x - w, 0); g.lineTo(x - w * .8, len * .7); g.quadraticCurveTo(x - w * .9, len, x, len + w); g.quadraticCurveTo(x + w * .9, len, x + w * .8, len * .7); g.lineTo(x + w, 0); g.closePath(); }; // slime, running down from the top
      c.fillStyle = 'rgba(160,186,52,.42)'; drip(c); c.fill(); r.fillStyle = 'rgb(20,20,20)'; drip(r); r.fill(); c.strokeStyle = 'rgba(236,250,170,.4)'; c.lineWidth = 1.2; c.beginPath(); c.moveTo(x - w * .45, 6); c.lineTo(x - w * .4, len * .8); c.stroke(); }
    for (let i = 0; i < 46; i++) { const x = rand(0, Z), y = rand(0, Z), s = rand(1.5, 4); c.fillStyle = 'rgba(8,4,10,.6)'; ell(c, x, y + 1, s + 1, s + 1); c.fill(); c.fillStyle = 'rgba(120,96,126,.7)'; ell(c, x - .5, y - .5, s * .7, s * .7); c.fill(); } // warts
    return { map: col.tex, emissiveMap: emi.tex, emissive: 0xffffff, emissiveIntensity: .7, roughnessMap: rg.tex, roughness: 1 }; }
  if (kind === 'hatch') { // held up to a candle: a warm shell, blood vessels, and something curled up in it that has an eye
    for (let x = 0; x < Z; x++) { const t = 1 - Math.abs(x / Z - .5) * 2; c.fillStyle = rgb(mix([126, 46, 26], [255, 196, 128], Math.pow(t, 1.4))); c.fillRect(x, 0, 1, Z); }
    const g = c.createLinearGradient(0, 0, 0, Z); g.addColorStop(0, 'rgba(70,20,10,.6)'); g.addColorStop(.3, 'rgba(70,20,10,0)'); g.addColorStop(.75, 'rgba(70,20,10,0)'); g.addColorStop(1, 'rgba(70,20,10,.55)'); c.fillStyle = g; c.fillRect(0, 0, Z, Z);
    veins([[c, 'rgba(150,22,10,.6)']], Z, 13, { x: Z / 2, y: Z * .54, w: 2, len: 30 });
    c.save(); c.translate(Z / 2, Z * .55); c.rotate(-.35); c.strokeStyle = c.fillStyle = 'rgba(30,8,6,.93)'; c.lineCap = 'round'; c.lineWidth = 30; c.beginPath(); c.arc(0, 0, 30, .9, 5.2); c.stroke(); ell(c, 15, -28, 21, 19); c.fill(); // body curled round, head tucked in
    c.lineWidth = 7; c.beginPath(); c.moveTo(19, 23); c.quadraticCurveTo(44, 38, 40, 8); c.stroke(); c.lineWidth = 3; for (const a of [-.5, 0, .5]) { c.beginPath(); c.moveTo(-8, 2); c.lineTo(-8 + Math.cos(a + .4) * 13, 2 + Math.sin(a + .4) * 13); c.stroke(); } // tail, claws
    c.fillStyle = '#ffd23a'; ell(c, 20, -30, 7.5, 7.5); c.fill(); c.fillStyle = '#120400'; ell(c, 20, -30, 2, 6.5); c.fill(); c.restore();
    for (let i = 0; i < 240; i++) { c.fillStyle = `rgba(255,236,210,${rand(.06, .2)})`; c.fillRect(rand(0, Z), rand(0, Z), 1.4, 1.4); }
    return { map: col.tex, emissiveMap: col.tex, emissive: 0xff8a44, emissiveIntensity: .4, roughness: .42 }; }
  const emi = ctex(Z, Z), e = emi.ctx; c.fillStyle = '#0b0b0e'; c.fillRect(0, 0, Z, Z); e.fillStyle = '#000'; e.fillRect(0, 0, Z, Z); // the big one: black as a wet stone, gold in every crack
  for (let i = 0; i < 2600; i++) { const v = rand(8, 30) | 0; c.fillStyle = `rgba(${v},${v},${v + 3},.5)`; c.fillRect(rand(0, Z), rand(0, Z), 1.5, 1.5); }
  veins([[c, 'rgb(236,184,62)'], [e, 'rgb(170,116,22)']], Z, 20, { w: 2.3, len: 50 });
  c.fillStyle = 'rgba(236,184,62,.9)'; c.textAlign = 'center'; c.font = `600 13px ${FONT}`; c.fillText('NXT/WebXR', Z / 2, Z * .6); c.font = `500 7px ${MONO}`; c.fillText('THE BIG ONE', Z / 2, Z * .6 + 11);
  return { map: col.tex, emissiveMap: emi.tex, emissive: 0xffffff, emissiveIntensity: .5, roughness: .2, metalness: .45, clearcoat: 1, clearcoatRoughness: .1 }; }

// ── her eye, seen straight on: an amber iris combed toward a slit ──
export function irisTex() { const Z = 512, { ctx: c, tex } = ctex(Z, Z), m = Z / 2, R = Z * .46; c.fillStyle = '#0c0a05'; c.fillRect(0, 0, Z, Z);
  const g = c.createRadialGradient(m, m, Z * .02, m, m, R); g.addColorStop(0, '#fff6c0'); g.addColorStop(.18, '#ffd54a'); g.addColorStop(.5, '#e8920e'); g.addColorStop(.8, '#a24a04'); g.addColorStop(.93, '#401500'); g.addColorStop(1, '#0c0a05'); c.fillStyle = g; ell(c, m, m, R, R); c.fill();
  for (let i = 0; i < 900; i++) { const a = rand(0, TAU), r0 = rand(.06, .3) * Z, r1 = r0 + rand(.04, .16) * Z, w = rand(-.05, .05); c.strokeStyle = Math.random() < .55 ? `rgba(70,22,0,${rand(.12, .4)})` : `rgba(255,236,150,${rand(.08, .3)})`; c.lineWidth = rand(.6, 2.2); c.beginPath(); c.moveTo(m + Math.cos(a) * r0, m + Math.sin(a) * r0); c.quadraticCurveTo(m + Math.cos(a + w) * (r0 + r1) / 2, m + Math.sin(a + w) * (r0 + r1) / 2, m + Math.cos(a + w * 2) * r1, m + Math.sin(a + w * 2) * r1); c.stroke(); } // fibres
  for (let i = 0; i < 40; i++) { const a = rand(0, TAU), r = rand(.14, .34) * Z; c.fillStyle = `rgba(40,10,0,${rand(.2, .45)})`; ell(c, m + Math.cos(a) * r, m + Math.sin(a) * r, rand(2, 7), rand(5, 12)); c.fill(); } // crypts
  c.strokeStyle = 'rgba(10,6,2,.85)'; c.lineWidth = Z * .035; ell(c, m, m, R - Z * .012, R - Z * .012); c.stroke(); // the limbal ring
  const p = c.createRadialGradient(m, m, 0, m, m, Z * .1); p.addColorStop(0, 'rgba(0,0,0,1)'); p.addColorStop(1, 'rgba(0,0,0,0)'); c.fillStyle = '#000'; ell(c, m, m, Z * .075, Z * .36); c.fill(); c.save(); c.globalAlpha = .55; c.scale(.5, 1); c.fillStyle = p; ell(c, m * 2, m, Z * .14, Z * .38); c.fill(); c.restore(); // the slit, with a soft shadow round it
  return tex; }

// ── the nest ──
export function barkTex() { const Z = 256, { ctx: c, tex } = ctex(Z, Z); // four twigs' worth of bark side by side; each twig is cut from one of them
  [[72, 56, 42], [96, 80, 64], [52, 42, 35], [116, 102, 84]].forEach((p, q) => { const x0 = q * 64; c.fillStyle = rgb(p); c.fillRect(x0, 0, 64, Z);
    for (let i = 0; i < 90; i++) { const x = x0 + rand(0, 64); c.strokeStyle = Math.random() < .55 ? `rgba(0,0,0,${rand(.1, .35)})` : `rgba(255,240,215,${rand(.05, .2)})`; c.lineWidth = rand(.6, 2.4); c.beginPath(); c.moveTo(x, rand(0, Z)); c.lineTo(x + rand(-3, 3), rand(0, Z)); c.stroke(); }
    for (let i = 0; i < 4; i++) { const x = x0 + rand(10, 54), y = rand(0, Z); c.fillStyle = 'rgba(20,12,8,.7)'; ell(c, x, y, 5, 3.4); c.fill(); c.strokeStyle = 'rgba(160,140,110,.35)'; c.lineWidth = 1; ell(c, x, y, 8, 5.5); c.stroke(); } // knots
    for (let i = 0; i < 16; i++) { c.fillStyle = `rgba(170,180,150,${rand(.2, .55)})`; ell(c, x0 + rand(2, 62), rand(0, Z), rand(1.2, 4), rand(1, 3), rand(0, PI)); c.fill(); } }); // lichen
  return rep(tex); }
export function nestFloorTex() { const Z = 512, { ctx: c, tex } = ctex(Z, Z), m = Z / 2; c.fillStyle = '#17120c'; c.fillRect(0, 0, Z, Z); // what the eggs lie on: dry grass trodden into a mat, down, bits of old shell, an old stain
  for (let i = 0; i < 3400; i++) { const a = rand(0, TAU), d = Math.sqrt(Math.random()) * m, x = m + Math.cos(a) * d, y = m + Math.sin(a) * d, t = a + PI / 2 + rand(-.9, .9), l = rand(10, 46), k = rand(.5, 1.1); c.strokeStyle = rgb(pick([[150, 126, 84], [186, 160, 108], [104, 84, 56], [72, 58, 40]]).map(v => v * k), rand(.35, .9)); c.lineWidth = rand(.7, 2.2); c.beginPath(); c.moveTo(x, y); c.quadraticCurveTo(x + Math.cos(t) * l / 2 + rand(-5, 5), y + Math.sin(t) * l / 2 + rand(-5, 5), x + Math.cos(t) * l, y + Math.sin(t) * l); c.stroke(); }
  soft(c, m + 60, m - 40, 70, [70, 6, 6], .5); soft(c, m - 90, m + 50, 40, [60, 6, 6], .4);
  for (let i = 0; i < 46; i++) { const a = rand(0, TAU), d = Math.sqrt(Math.random()) * m * .9; soft(c, m + Math.cos(a) * d, m + Math.sin(a) * d, rand(8, 22), [238, 236, 228], rand(.25, .6)); } // down
  for (let i = 0; i < 90; i++) { const a = rand(0, TAU), d = Math.sqrt(Math.random()) * m * .9, x = m + Math.cos(a) * d, y = m + Math.sin(a) * d; c.fillStyle = rgb(pick([[236, 228, 206], [214, 200, 168]]), rand(.6, .95)); c.beginPath(); c.moveTo(x, y); c.lineTo(x + rand(2, 7), y + rand(-3, 3)); c.lineTo(x + rand(-2, 4), y + rand(3, 8)); c.closePath(); c.fill(); } // shell
  const g = c.createRadialGradient(m, m, m * .2, m, m, m); g.addColorStop(0, 'rgba(0,0,0,.3)'); g.addColorStop(.55, 'rgba(0,0,0,0)'); g.addColorStop(1, 'rgba(0,0,0,.6)'); c.fillStyle = g; c.fillRect(0, 0, Z, Z); return tex; }
export function featherTex() { const { ctx: c, tex } = ctex(256, 256); c.clearRect(0, 0, 256, 256); // two hens she ate: left a barred one, right a red-brown one
  for (const [ox, base, tip, bar] of [[0, [214, 210, 200], [246, 244, 236], [34, 32, 30]], [128, [150, 84, 40], [214, 160, 104], [70, 36, 16]]]) { c.save(); const W = 128, cx = ox + 64;
    c.beginPath(); c.moveTo(cx, 8); c.bezierCurveTo(cx + 58, 58, cx + 52, 196, cx + 8, 240); c.lineTo(cx - 8, 240); c.bezierCurveTo(cx - 50, 190, cx - 60, 62, cx, 8); c.closePath();
    const g = c.createLinearGradient(0, 8, 0, 240); g.addColorStop(0, rgb(tip)); g.addColorStop(.3, rgb(base)); g.addColorStop(1, rgb(base.map(v => v * .7))); c.fillStyle = g; c.fill(); c.clip();
    if (ox === 0) for (let y = 30; y < 200; y += 22) { c.fillStyle = `rgba(${bar},.42)`; c.beginPath(); c.moveTo(ox, y); c.quadraticCurveTo(cx, y + 14, ox + W, y); c.lineTo(ox + W, y + 7); c.quadraticCurveTo(cx, y + 21, ox, y + 7); c.fill(); } // the bars
    else { c.fillStyle = `rgba(${bar},.35)`; c.beginPath(); c.moveTo(cx, 20); c.bezierCurveTo(cx + 24, 80, cx + 20, 170, cx, 230); c.bezierCurveTo(cx - 20, 170, cx - 24, 80, cx, 20); c.fill(); } // a dark heart down the middle
    for (let y = 8; y < 246; y += 1.6) { const s = rand(-.04, .04); c.strokeStyle = `rgba(${Math.random() < .5 ? '0,0,0' : '255,255,255'},${rand(.04, .14)})`; c.lineWidth = .8; c.beginPath(); c.moveTo(cx, y + 10); c.lineTo(ox + 2, y - 22 + s * 99); c.moveTo(cx, y + 10); c.lineTo(ox + W - 2, y - 22 - s * 99); c.stroke(); } // barbs
    c.globalCompositeOperation = 'destination-out'; for (let k = 0; k < 5; k++) { const y = rand(60, 210), sd = Math.random() < .5 ? -1 : 1; c.lineWidth = rand(1.2, 2.6); c.beginPath(); c.moveTo(cx + sd * 4, y + 6); c.lineTo(cx + sd * 64, y - 18); c.stroke(); } // the vane splits where it was handled
    c.globalCompositeOperation = 'source-over'; c.restore();
    for (let k = 0; k < 60; k++) { const y = rand(196, 246), a = rand(-1.2, 1.2), L = rand(10, 30); c.strokeStyle = `rgba(${tip.map(v => v * .95 | 0)},${rand(.25, .6)})`; c.lineWidth = rand(.6, 1.4); c.beginPath(); c.moveTo(cx, y); c.quadraticCurveTo(cx + Math.sin(a) * L * .6, y - L * .3, cx + Math.sin(a) * L, y - Math.cos(a) * L * .2); c.stroke(); } // down at the base
    c.strokeStyle = 'rgba(236,226,206,.95)'; c.lineWidth = 2.6; c.beginPath(); c.moveTo(cx, 10); c.quadraticCurveTo(cx + 2, 130, cx, 255); c.stroke(); } return tex; }

// ── the printed things ──
export function tapeTex() { const W = 2048, Hh = 64, { ctx: c, tex } = ctex(W, Hh); c.fillStyle = '#e3e1d9'; c.fillRect(0, 0, W, Hh); // cloth tape across the table: your side of it is safe. The maker's print runs along it, to be read from where you sit
  for (let x = 0; x < W; x += 3) { c.fillStyle = 'rgba(0,0,0,.04)'; c.fillRect(x, 0, 1, Hh); } for (let y = 0; y < Hh; y += 3) { c.fillStyle = 'rgba(255,255,255,.16)'; c.fillRect(0, y, W, 1); }
  for (let i = 0; i < 500; i++) { c.fillStyle = `rgba(90,88,80,${rand(.04, .16)})`; c.fillRect(rand(0, W), rand(0, Hh), rand(2, 14), 1); }
  c.fillStyle = 'rgba(0,0,0,.14)'; c.fillRect(0, 0, W, 2); c.fillRect(0, Hh - 2, W, 2); c.fillStyle = 'rgba(18,18,20,.8)'; c.textBaseline = 'middle'; c.textAlign = 'left';
  for (let k = 0; k < 4; k++) { const x = 36 + k * 512; c.font = `600 27px ${FONT}`; c.fillText('NXT/WebXR', x, 33); c.font = `500 13px ${MONO}`; c.fillText('STICKY FINGERS  ·  YOUR SIDE OF THE LINE', x + 162, 34); } return tex; }
export function tagTex() { const W = 384, Hh = 224, { ctx: c, tex } = ctex(W, Hh); c.fillStyle = '#d6c7a1'; c.fillRect(0, 0, W, Hh); // a manila tag on a string
  for (let i = 0; i < 2600; i++) { const g = rand(150, 235) | 0; c.fillStyle = `rgba(${g},${g - 12},${g - 50},${rand(.06, .22)})`; c.fillRect(rand(0, W), rand(0, Hh), rand(1, 4), 1); }
  c.fillStyle = '#b39f72'; ell(c, 34, Hh / 2, 17, 17); c.fill(); c.fillStyle = '#16120e'; ell(c, 34, Hh / 2, 7, 7); c.fill();
  c.fillStyle = '#17140f'; c.textAlign = 'left'; c.font = `600 34px ${FONT}`; c.fillText('NXT/WebXR', 70, 62); c.font = `500 13px ${MONO}`; c.fillText('STICKY FINGERS  ·  NEST № 002', 72, 86); c.fillStyle = 'rgba(23,20,15,.35)'; c.fillRect(70, 100, 284, 1.5);
  c.save(); c.translate(76, 170); c.rotate(-.05); c.transform(1, 0, -.18, 1, 0, 0); c.fillStyle = '#14141a'; c.font = `600 52px ${FONT}`; c.fillText('do not wake', 0, 0); c.restore(); c.strokeStyle = '#14141a'; c.lineWidth = 4; c.lineCap = 'round'; c.beginPath(); c.moveTo(78, 188); c.quadraticCurveTo(200, 198, 330, 182); c.stroke(); return tex; }
export function woodTex() { const Z = 1024, { ctx: c, tex } = ctex(Z, Z); c.fillStyle = '#12100e'; c.fillRect(0, 0, Z, Z); // the table you see when there is no room of your own behind it: black-stained oak
  for (let p = 0; p < 6; p++) { const y = p * Z / 6, k = rand(.8, 1.25); c.fillStyle = rgb([26, 23, 20].map(v => v * k)); c.fillRect(0, y, Z, Z / 6 - 2);
    for (let i = 0; i < 260; i++) { const yy = y + rand(2, Z / 6 - 4), x = rand(-200, Z); c.strokeStyle = Math.random() < .5 ? `rgba(0,0,0,${rand(.1, .4)})` : `rgba(120,108,92,${rand(.04, .14)})`; c.lineWidth = rand(.6, 2); c.beginPath(); c.moveTo(x, yy); c.bezierCurveTo(x + 150, yy + rand(-5, 5), x + 300, yy + rand(-5, 5), x + rand(380, 700), yy + rand(-3, 3)); c.stroke(); } }
  for (let i = 0; i < 9000; i++) { const g = rand(10, 60) | 0; c.fillStyle = `rgba(${g},${g},${g},.35)`; c.fillRect(rand(0, Z), rand(0, Z), rand(1, 3), 1); } return tex; }
