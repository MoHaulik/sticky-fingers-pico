// STICKY FINGERS · every sound, synthesised. Two bricks (filtered noise, an oscillator), each with an envelope, an optional flutter and a place between your ears.
// Written for a headset's small speakers: nothing here lives below 100 Hz alone, every low voice carries harmonics you can hear.
import { AC, OUT, SPOT, noise, clamp, lerp, rand } from './core.js';

const shape = (p, t, d, v, a = .004, hold = 0) => { const ta = Math.min(a, d * .8); p.setValueAtTime(.0001, t); p.linearRampToValueAtTime(v, t + ta); if (hold) p.setValueAtTime(v, t + Math.max(ta, d * hold)); p.exponentialRampToValueAtTime(.0001, t + d); };
function tail(n, o, t, d) { const ac = AC();
  if (o.am) { const m = ac.createGain(), l = ac.createOscillator(), lg = ac.createGain(), [f, depth, f2] = o.am; m.gain.value = 1 - depth * .5; l.type = 'sawtooth'; l.frequency.setValueAtTime(f, t); if (f2) l.frequency.linearRampToValueAtTime(f2, t + d); lg.gain.value = depth * .5; l.connect(lg).connect(m.gain); l.start(t); l.stop(t + d + .05); n.connect(m); n = m; } // flutter: the flap in a snore, a growl, a burp
  if (o.pan && !SPOT.p) { const p = ac.createStereoPanner(); p.pan.value = clamp(o.pan, -1, 1); n.connect(p); n = p; }
  n.connect(o.to || OUT()); }
function N(o) { const ac = AC(); if (!ac) return; const t = ac.currentTime + (o.at || 0), d = o.d || .1, s = ac.createBufferSource(), f = ac.createBiquadFilter(), g = ac.createGain(); s.buffer = noise(); s.loop = true;
  f.type = o.type || 'bandpass'; f.frequency.setValueAtTime(o.f || 1000, t); if (o.f2) f.frequency.exponentialRampToValueAtTime(o.f2, t + d); f.Q.value = o.q ?? 1;
  shape(g.gain, t, d, o.vol ?? .2, o.a, o.hold); s.connect(f).connect(g); tail(g, o, t, d); s.start(t, Math.random() * 1.8); s.stop(t + d + .05); }
function O(o) { const ac = AC(); if (!ac) return; const t = ac.currentTime + (o.at || 0), d = o.d || .1, s = ac.createOscillator(), g = ac.createGain(); s.type = o.type || 'sine'; s.frequency.setValueAtTime(o.f, t);
  if (o.fs) for (const [k, f] of o.fs) s.frequency.exponentialRampToValueAtTime(f, t + d * k); else if (o.f2) s.frequency.exponentialRampToValueAtTime(o.f2, t + d);
  let n = s; if (o.flt) { const [type, f, f2, q] = o.flt, fl = ac.createBiquadFilter(); fl.type = type; fl.frequency.setValueAtTime(f, t); if (f2) fl.frequency.exponentialRampToValueAtTime(f2, t + d); fl.Q.value = q ?? .7; n.connect(fl); n = fl; }
  shape(g.gain, t, d, o.vol ?? .1, o.a, o.hold); n.connect(g); tail(g, o, t, d); s.start(t); s.stop(t + d + .05); }

// recordings. snd/index.json lists them by voice ({"crunch":["crunch1.mp3","crunch2.mp3"],…}). Where a voice has recordings one of them is played; where it has none, the synthesised voice below stands in
const SMP = {}; let asked = false;
export function loadSamples() { const ac = AC(); if (asked || !ac) return; asked = true; fetch('snd/index.json').then(r => r.json()).then(ix => { for (const n in ix) { SMP[n] = []; for (const f of ix[n]) fetch('snd/' + f).then(r => r.arrayBuffer()).then(b => ac.decodeAudioData(b, buf => SMP[n].push(buf), () => { })).catch(() => { }); } }).catch(() => { }); }
function P(name, o = {}) { const a = SMP[name], ac = AC(); if (!a || !a.length || !ac) return false; const s = ac.createBufferSource(), g = ac.createGain(); s.buffer = a[Math.random() * a.length | 0]; s.playbackRate.value = (o.rate || 1) * rand(.94, 1.07); g.gain.value = o.vol ?? .8; s.connect(g); tail(g, o, ac.currentTime, 0); s.start(ac.currentTime + (o.at || 0)); return true; }

// a burp is a reed: a low sawtooth flapping 20 to 45 times a second through a throat that closes as it runs out of air
function belch({ size = .5, muffled = false, pitch = 1, pan = 0, vol = 1, d = 0, to } = {}) {
  d = d || lerp(.26, 1.7, size) * (muffled ? .7 : 1); const f0 = lerp(124, 68, Math.min(size, 1)) * pitch, n = 3 + (size * 4 | 0), fs = [], am = [lerp(46, 31, Math.min(size, 1)), .92, lerp(31, 17, Math.min(size, 1))];
  for (let i = 1; i <= n; i++) fs.push([i / n, f0 * rand(.84, 1.22) * (1 - .25 * i / n)]);
  O({ type: 'sawtooth', f: f0 * 1.15, fs, d, vol: .34 * vol, a: .02, hold: .7, flt: ['bandpass', muffled ? 240 : 640, muffled ? 180 : 330, muffled ? 1.2 : 2.2], am, pan, to });
  O({ type: 'square', f: f0 * 2.3, fs: fs.map(([k, f]) => [k, f * 2]), d: d * .9, vol: (muffled ? .02 : .1) * vol, a: .02, hold: .6, flt: ['bandpass', 1250, 820, 3], am, pan, to });
  N({ d, vol: (muffled ? .04 : .13) * vol, f: muffled ? 300 : 540, f2: 170, q: 2.4, a: .03, hold: .5, am, pan, to }); }
let E = null; const echo = () => { const ac = AC(); if (!E && ac) { const i = ac.createGain(), dl = ac.createDelay(.6), fb = ac.createGain(), lp = ac.createBiquadFilter(); dl.delayTime.value = .21; fb.gain.value = .5; lp.type = 'lowpass'; lp.frequency.value = 1500; i.connect(dl); dl.connect(lp); lp.connect(fb); fb.connect(dl); lp.connect(OUT()); E = i; } return E; };

// two voices that never stop, only fade: her growl while she watches, the flies on a bad egg
let G = null, B = null;
function growlNodes() { const ac = AC(); if (G || !ac) return G; const o1 = ac.createOscillator(), o2 = ac.createOscillator(), lp = ac.createBiquadFilter(), m = ac.createGain(), l = ac.createOscillator(), lg = ac.createGain(), g = ac.createGain(), p = ac.createStereoPanner();
  o1.type = o2.type = 'sawtooth'; o1.frequency.value = 62; o2.frequency.value = 93.6; lp.type = 'lowpass'; lp.frequency.value = 500; lp.Q.value = 1.4; m.gain.value = .55; l.type = 'sawtooth'; l.frequency.value = 27; lg.gain.value = .45; g.gain.value = 0;
  l.connect(lg).connect(m.gain); o1.connect(lp); o2.connect(lp); lp.connect(m).connect(g).connect(p).connect(OUT()); o1.start(); o2.start(); l.start(); return G = { o1, o2, lp, l, g, p }; }
let GB = null; function bedNodes() { const ac = AC(); if (GB || !ac || !SMP.bed || !SMP.bed.length) return GB; const s = ac.createBufferSource(), lp = ac.createBiquadFilter(), g = ac.createGain(), p = ac.createStereoPanner(); s.buffer = SMP.bed[0]; s.loop = true; lp.type = 'lowpass'; lp.frequency.value = 600; g.gain.value = 0; s.connect(lp).connect(g).connect(p).connect(OUT()); s.start(); return GB = { s, lp, g, p }; }
function buzzNodes() { const ac = AC(); if (B || !ac) return B; const o = ac.createOscillator(), v = ac.createOscillator(), vg = ac.createGain(), f = ac.createBiquadFilter(), g = ac.createGain(); o.type = 'sawtooth'; o.frequency.value = 176; v.frequency.value = 37; vg.gain.value = 16; v.connect(vg).connect(o.frequency);
  f.type = 'bandpass'; f.frequency.value = 1500; f.Q.value = 1.6; g.gain.value = 0; o.connect(f).connect(g).connect(OUT()); o.start(); v.start(); return B = { o, g }; }

export const SFX = {
  // ── you ──
  pick(k) { O({ f: 620, f2: 460, d: .05, vol: .1 }); N({ d: .03, vol: .08, f: 2300, q: 2 }); if (k === 2) N({ d: .16, vol: .12, f: 380, f2: 900, q: 2.5, am: [40, .8] }); },
  putBack() { O({ f: 300, f2: 200, d: .06, vol: .08 }); N({ d: .05, vol: .05, f: 1200, q: 1 }); },
  pop() { O({ f: 520, f2: 170, d: .08, vol: .2 }); N({ d: .05, vol: .12, f: 900, type: 'lowpass' }); }, // in it goes
  crunch(stuffed = 0, big = 0) { P('chew', { vol: .4 + big * .2, rate: rand(.9, 1.1) }); if (P('crunch', { vol: .8 + big * .2, rate: stuffed ? .9 : 1 })) return; const v = 1 + big * .5, hi = stuffed ? .55 : 1; // shell breaking between your teeth, then what was inside it
    N({ d: .05, vol: .34 * v * hi, f: 2800, type: 'highpass' }); N({ d: .1, vol: .26 * v, f: 760, q: 1.1 }); for (let i = 0; i < 3; i++) N({ d: .025, vol: .2 * hi, f: rand(1800, 4200), q: 3, at: rand(.02, .13) });
    N({ d: .2, vol: .2 * v, f: 520, f2: 190, q: 1.4, at: .05, am: [52, .8] }); O({ f: 150, f2: 80, d: .09, vol: .16 * v }); },
  squelch() { if (P('chew', { vol: .6 })) return; N({ d: .16, vol: .16, f: 340, f2: 900, q: 2.2, am: [44, .85] }); N({ d: .1, vol: .1, f: 1300, f2: 500, q: 3, at: .07 }); },
  gulp(deep = 0) { if (P('gulp', { rate: 1 - deep * .2 })) return; const k = 1 - deep * .35; O({ f: 330 * k, fs: [[.42, 120 * k], [.6, 105 * k], [1, 250 * k]], d: .24 + deep * .12, vol: .26 }); N({ d: .03, vol: .12, f: 1500, q: 2, at: .1 }); },
  smack() { N({ d: .02, vol: .2, f: 3200, type: 'highpass' }); O({ f: 900, f2: 1700, d: .035, vol: .07, at: .012 }); },
  ahh() { N({ d: .5, vol: .05, f: 1500, f2: 700, q: 1.5, a: .08 }); },
  burp(size = .3) { if (P('burp', { vol: .45 + size * .5, rate: 1.3 - size * .4 })) return; belch({ size }); },
  stifled(size = .8) { belch({ size: size * .8, muffled: true }); O({ f: 118, f2: 74, d: .25, vol: .2 }); }, // into your hand
  megaBurp(d = 2.9) { if (P('megaburp', { vol: 2.2, rate: .97 })) { P('rumble', { vol: 1.1, rate: .78 }); return; } belch({ size: 1.25, d, vol: 1.15 }); belch({ size: 1.25, d, vol: .6, pitch: 1.5, to: echo() }); O({ type: 'sawtooth', f: 96, f2: 52, d, vol: .16, hold: .7, flt: ['lowpass', 420] }); N({ d, vol: .1, f: 2400, f2: 700, q: .8, a: .1, hold: .6 }); },
  hic() { O({ type: 'square', f: 330, f2: 860, d: .07, vol: .12, flt: ['bandpass', 1100, 0, 2] }); N({ d: .04, vol: .1, f: 2000, q: 2 }); O({ f: 190, f2: 120, d: .06, vol: .14, at: .07 }); },
  gurgle(v = 1) { for (let i = 0; i < 7; i++) { const f = rand(100, 260); O({ f, f2: f * rand(1.5, 2.6), d: rand(.05, .12), vol: .11 * v, at: i * rand(.07, .13) }); } N({ d: .7, vol: .035 * v, f: 240, q: 3, a: .2, am: [13, .9] }); },
  rumble(d = 1.1) { O({ type: 'sawtooth', f: 66, f2: 124, d, vol: .13, a: d * .8, flt: ['lowpass', 340, 950], am: [16, .9, 30] }); for (let i = 0; i < 6; i++) { const f = rand(120, 300); O({ f, f2: f * 2, d: .07, vol: .09, at: i * d / 6 + rand(0, .05) }); } }, // you feel one coming
  retch() { if (P('retch', { vol: .9 })) return; O({ type: 'sawtooth', f: 105, fs: [[.6, 250], [1, 170]], d: .42, vol: .26, a: .12, flt: ['bandpass', 500, 1300, 2], am: [34, .9] }); N({ d: .4, vol: .14, f: 700, f2: 2200, q: 1.5, a: .2 });
    N({ d: .7, vol: .3, f: 1300, f2: 260, q: .8, at: .4, type: 'lowpass' }); for (let i = 0; i < 9; i++) O({ f: rand(140, 420), f2: rand(60, 120), d: .07, vol: .12, at: .42 + i * .055 + rand(0, .03) }); },
  bling() { [1319, 1760, 2637, 3520].forEach((f, i) => O({ f, d: .5, vol: .06, at: i * .055 })); },
  combo(n) { const f = 392 * Math.pow(2, [0, 3, 5, 7, 10, 12, 15][Math.min(n - 1, 6)] / 12); O({ type: 'triangle', f, d: .3, vol: .12 }); O({ f: f * 2, d: .2, vol: .05 }); },
  yelp() { O({ type: 'triangle', f: 520, fs: [[.3, 880], [1, 300]], d: .3, vol: .16 }); }, // it bit your tongue
  heart() { O({ f: 124, f2: 72, d: .09, vol: .13 }); O({ f: 108, f2: 64, d: .1, vol: .1, at: .17 }); },
  // ── the eggs ──
  splat(pan = 0) { if (P('splat', { pan })) return; N({ d: .04, vol: .32, f: 2600, type: 'highpass', pan }); N({ d: .28, vol: .26, f: 800, f2: 240, q: 1, pan, am: [36, .6] }); O({ f: 180, f2: 70, d: .1, vol: .2, pan }); },
  crack() { N({ d: .03, vol: .26, f: 3400, type: 'highpass' }); N({ d: .05, vol: .16, f: 1500, q: 2, at: .03 }); },
  peep(n = 3, pan = 0, v = 1) { for (let i = 0; i < n; i++) O({ f: rand(1900, 2300), fs: [[.5, rand(2900, 3400)], [1, 2200]], d: .09, vol: .1 * v, at: i * .12, pan }); },
  tap() { N({ d: .015, vol: .1, f: 2600, q: 4 }); },
  lay(pan = 0) { P('lay', { pan, vol: .85, rate: rand(.88, 1.08) }); },
  plop(pan = 0) { O({ f: 210, f2: 70, d: .13, vol: .26, pan }); N({ d: .16, vol: .16, f: 900, f2: 260, q: 1.2, pan, type: 'lowpass' }); O({ f: 520, f2: 940, d: .05, vol: .08, at: .1, pan }); },
  bubble() { O({ f: 1000, f2: 1900, d: .03, vol: .1 }); N({ d: .02, vol: .12, f: 4000, type: 'highpass' }); },
  buzz(level) { const n = buzzNodes(); if (n) n.g.gain.setTargetAtTime(level * .05, AC().currentTime, .08); },
  // ── her ──
  snoreIn(pan = 0, v = 1) { if (P('snoreIn', { pan, vol: .6 * v, rate: rand(.92, 1.05) })) return; N({ d: 1.25, vol: .13 * v, f: 280, f2: 620, q: 1.6, a: .7, hold: .75, am: [24, .95, 33], pan }); O({ type: 'sawtooth', f: 78, f2: 96, d: 1.2, vol: .07 * v, a: .6, hold: .7, flt: ['lowpass', 520], am: [24, .95, 33], pan }); },
  snoreOut(pan = 0, v = 1) { if (P('snoreOut', { pan, vol: .45 * v, rate: rand(.9, 1.05) })) return; if (Math.random() < .35) P('snort', { pan, vol: .3 * v, rate: rand(.8, 1) }); N({ d: 1.3, vol: .06 * v, f: 1500, f2: 820, q: 7, a: .2, pan }); N({ d: 1, vol: .05 * v, f: 520, f2: 240, q: .9, a: .15, pan }); O({ f: 1180, f2: 760, d: 1.1, vol: .012 * v, a: .25, pan }); },
  grumble(pan = 0) { if (P('growl', { pan, vol: .3, rate: rand(.6, .7) })) return; N({ d: .3, vol: .2, f: 380, f2: 620, q: 1.4, am: [30, .95], pan }); O({ type: 'sawtooth', f: 92, f2: 120, d: .3, vol: .1, flt: ['lowpass', 600], am: [30, .9], pan }); }, // something reached her in her sleep
  wake(d = .8, pan = 0) { if (P('hiss', { pan, vol: .75, rate: rand(.8, .9) })) { P('growl', { pan, vol: .95, rate: rand(.7, .8), at: .12 }); P('rumble', { pan, vol: .55, at: .05 }); return; } // the warning: the snore chokes off in three snorts and a growl climbs out of it. Nothing else in the game rises like this
    [420, 540, 680].forEach((f, i) => N({ d: .09, vol: .34, f, q: 1.3, at: i * .095, pan }));
    O({ type: 'sawtooth', f: 70, f2: 168, d, vol: .26, a: d * .75, flt: ['lowpass', 520, 1700], am: [21, .85, 42], pan }); O({ type: 'square', f: 140, f2: 336, d, vol: .07, a: d * .8, flt: ['bandpass', 900, 1900, 2], am: [21, .85, 42], pan }); N({ d, vol: .12, f: 500, f2: 2000, q: 1.2, a: d * .85, pan }); },
  stare(pan = 0) { N({ d: .02, vol: .3, f: 3000, type: 'highpass', pan }); N({ d: .02, vol: .24, f: 3600, type: 'highpass', at: .07, pan }); if (P('growl', { pan, vol: .9, rate: rand(.72, .88) })) return; O({ type: 'sawtooth', f: 150, f2: 96, d: .3, vol: .14, flt: ['lowpass', 800], am: [30, .8], pan }); }, // eyes open
  growl(level, pan = 0, pitch = 1) { const b = bedNodes(); if (b) { const t = AC().currentTime; if (G) G.g.gain.setTargetAtTime(0, t, .05); b.g.gain.setTargetAtTime(level * .55, t, .06); b.s.playbackRate.setTargetAtTime(.8 * pitch + level * .2, t, .1); b.lp.frequency.setTargetAtTime(420 + level * 2600, t, .08); b.p.pan.setTargetAtTime(clamp(pan, -1, 1), t, .1); return; } const n = growlNodes(); if (!n) return; const t = AC().currentTime; n.g.gain.setTargetAtTime(level * .2, t, .06); n.o1.frequency.setTargetAtTime(62 * pitch, t, .08); n.o2.frequency.setTargetAtTime(93.6 * pitch, t, .08); n.l.frequency.setTargetAtTime(24 + level * 14, t, .1); n.lp.frequency.setTargetAtTime(380 + level * 1000, t, .08); n.p.pan.setTargetAtTime(clamp(pan, -1, 1), t, .1); },
  sigh(pan = 0) { if (P('breath', { pan, vol: .6, rate: rand(.82, .95) })) return; N({ d: .9, vol: .13, f: 1100, f2: 300, q: 1.2, a: .12, pan }); O({ type: 'sawtooth', f: 124, f2: 66, d: .8, vol: .08, a: .1, flt: ['lowpass', 420], pan }); }, // the all-clear
  flick(pan = 0) { if (Math.random() < .5) P('hiss', { pan, vol: .22, rate: rand(1.2, 1.45) }); N({ d: .05, vol: .06, f: 5200, q: 3, pan }); N({ d: .05, vol: .05, f: 4600, q: 3, at: .06, pan }); }, // her tongue
  screech(pan = 0) { if (P('roarx', { pan, vol: .95, rate: rand(1.15, 1.35) })) { P('hiss', { pan, vol: .7, rate: 1.05 }); return; } N({ d: .3, vol: .3, f: 2400, f2: 5200, q: 2.5, pan }); O({ type: 'sawtooth', f: 340, fs: [[.35, 1250], [1, 420]], d: .32, vol: .16, am: [70, .8], pan }); N({ d: .16, vol: .22, f: 300, f2: 1900, q: .8, at: .1, pan }); },
  snap(pan = 0) { N({ d: .03, vol: .5, f: 3200, type: 'highpass', pan }); O({ type: 'square', f: 190, f2: 55, d: .08, vol: .25, flt: ['lowpass', 900], pan }); N({ d: .07, vol: .3, f: 2400, q: .8, at: .02, pan }); N({ d: .12, vol: .22, f: 700, q: 1.2, at: .03, pan }); O({ f: 170, f2: 48, d: .24, vol: .4, pan }); },
  chomp(pan = 0) { if (P('chomp', { pan, vol: .7 })) return; N({ d: .06, vol: .22, f: 1800, q: .8, pan }); N({ d: .12, vol: .18, f: 500, q: 1.2, pan }); O({ f: 124, f2: 72, d: .08, vol: .15, pan }); }, // that was your finger
  hgulp(pan = 0) { O({ f: 230, fs: [[.45, 100], [1, 180]], d: .26, vol: .24, pan }); N({ d: .1, vol: .08, f: 600, type: 'lowpass', pan }); },
  hburp(pan = 0) { if (P('burp', { pan, vol: .95, rate: .6 })) return; belch({ size: .55, pitch: .82, pan, vol: .8 }); },
  roar(d = 1.3, pan = 0, v = 1) { if (P('roarx', { pan, vol: v, rate: rand(.85, 1) })) { P('rumble', { pan, vol: .7 * v }); return; } O({ type: 'sawtooth', f: 150, fs: [[.25, 232], [1, 94]], d, vol: .3 * v, a: .08, hold: .6, flt: ['lowpass', 900, 2400], am: [26, .9, 19], pan }); O({ type: 'square', f: 76, fs: [[.25, 116], [1, 47]], d, vol: .14 * v, a: .08, hold: .6, flt: ['lowpass', 700], am: [26, .9, 19], pan }); N({ d, vol: .24 * v, f: 900, f2: 500, q: .7, a: .1, hold: .55, am: [26, .7], pan }); },
  slow() { O({ f: 240, f2: 46, d: 1.5, vol: .16, a: .05, hold: .3 }); N({ d: 1.6, vol: .07, f: 900, f2: 120, q: .8, a: .3 }); }, // time runs thick
  whimper(pan = 0) { O({ type: 'triangle', f: 700, fs: [[.3, 900], [1, 380]], d: .7, vol: .08, am: [9, .6], pan }); },
  heave() { if (P('breath', { vol: .5, rate: .62 })) { P('rumble', { vol: .35, rate: 1.1 }); return; } O({ type: 'sawtooth', f: 84, fs: [[.5, 132], [1, 70]], d: .9, vol: .16, a: .3, flt: ['lowpass', 520], am: [18, .8] }); N({ d: .9, vol: .07, f: 420, q: 1, a: .3 }); }, // laying
  rattle(d = 1, pan = .5, v = 1) { let t = 0, i = 0; while (t < d && i++ < 70) { const k = t / d; N({ d: .022, vol: (.1 + .17 * k) * v, f: rand(3200, 5200), q: 5, at: t, pan }); t += lerp(.075, .028, k) * rand(.85, 1.15); } }, // her tail, before it comes
  whoosh(pan = .4) { N({ d: .24, vol: .24, f: 400, f2: 1700, q: 1, a: .08, pan }); },
  thwack(pan = .4) { O({ f: 190, f2: 56, d: .14, vol: .4, pan }); N({ d: .04, vol: .4, f: 2200, type: 'highpass', pan }); N({ d: .1, vol: .2, f: 600, q: 1, pan }); },
  // ── the slate ──
  clear() { [523, 659, 784, 1047].forEach((f, i) => O({ type: 'triangle', f, d: .3, vol: .1, at: i * .09 })); },
  over() { [392, 330, 262, 196].forEach((f, i) => O({ type: 'triangle', f, d: .45, vol: .1, at: i * .17 })); },
};

// the score: Gounod's Funeral March of a Marionette, the San Francisco Symphony under Alfred Hertz on an old 78 (public domain). It loops under the whole game
let mus = null, musG = null, musV = -1;
export function musicStart() { const ac = AC(); if (!ac || musG) return; musG = ac.createGain(); musG.gain.value = 0; musG.connect(OUT());
  fetch('snd/music/marionette.mp3').then(r => r.arrayBuffer()).then(b => ac.decodeAudioData(b)).then(buf => { mus = ac.createBufferSource(); mus.buffer = buf; mus.loop = true; mus.connect(musG); mus.start(); }).catch(() => { }); }
export function musicLevel(v, secs = 1) { if (!musG || Math.abs(v - musV) < .005) return; musV = v; const ac = AC(); musG.gain.cancelScheduledValues(ac.currentTime); musG.gain.setTargetAtTime(v, ac.currentTime, secs / 3); }

// ── for the trailer: every voice call, when and where, so the film's sound can be rendered again offline, sample-exact ──
export const SREC = { on: false, t: 0, log: [], d: 0 };
for (const k of Object.keys(SFX)) { const f = SFX[k]; if (typeof f !== 'function') continue; SFX[k] = function (...a) { if (SREC.on && !SREC.d) SREC.log.push([SREC.t, k, a.map(x => x && x.isVector3 ? x.clone() : x), SPOT.p ? SPOT.p.clone() : null]); SREC.d++; try { return f.apply(this, a); } finally { SREC.d--; } }; }
export function resetVoices() { E = G = B = GB = mus = musG = null; musV = -1; }
