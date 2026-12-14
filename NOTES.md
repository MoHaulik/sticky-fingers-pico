# Sticky Fingers · work log for the NXT Friday drop (4 Dec 2026)

2 Dec (Claude, scheduled session):
- Intro (12 s, first run only; ?skip skips): game.js introUpd/startIntro, mother.js head states rise/lay/yawn.
- Wordless teaching: pictogram slate (core.js say() renders emoji as greyscale pictograms), pinch ring + light trail to the mouth (teachUpd), red-glowing eyes when she looks, she sleeps until the first egg is eaten, first look forgives more.
- Ending: photo.js trail cam (snaps on grabs, bites, drops, big egg, mega-burp), prints the best frame onto the table (pinchable), restart egg with ring; frames saved to localStorage 'sf-trail' and shown on index.html after the session (#trail).
- Look: nest twigs = Poly Haven Dry Branches Medium 01 (CC0), decimated in Blender (tools/twigs.py) to assets/twigs.glb; new hen feathers; bird leg bones; head reshaped (flush lids, brow ridge, viper wedge) with curved ringed horns + back spines (hornG); replay hand = WebXR generic hand glb (MIT).
- Landing: copy updated, og/twitter image assets/og.jpg (production path nxtwebxr.com/stickyfingers/).
- Test helpers: ?sim, ?eye (seated eye view), ?cam=x,y,z,tx,ty,tz,fov, ?cap (frame-exact: window.__tick(n)), ?wave=n, ?skip, window.__SF, window.__TRAIL.
- One-off patch scripts in tools/*.py (already applied; do not re-run).
Open for Thu: hatchlings still spheres; feather/bubble polish; headset pass on hand-tracking feel of the teaching trail and print pickup; real recorded sounds (all SFX are still synthesized).
