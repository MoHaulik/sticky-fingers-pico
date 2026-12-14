# Sticky Fingers · PICO port

A hands-first mixed-reality heist: steal eggs from under a sleeping monster without waking her. Your own passthrough hands, no controllers needed.

Originally built in WebXR (Three.js) for [NXT/WebXR](https://nxtwebxr.com) on Quest 3. This repo is the port to **PICO 4 Ultra** for the PICO Space Program.

## Port plan
- [ ] Run as-is in PICO Browser (WebXR, hand tracking + passthrough)
- [ ] Controller support alongside hand tracking
- [ ] Package as an Android APK (WebXR wrapper) for PICO OS
- [ ] Tune passthrough, spatial anchors and performance for PICO 4 Ultra
- [ ] Gameplay video shot on device

## Run locally
Serve the folder over HTTPS (WebXR needs a secure context), e.g. `npx http-server -S` or a tunnel, then open it in the headset browser. `?sim` runs without a headset.

## License
Code: MIT, see [LICENSE](LICENSE). Bundled third-party assets keep their own licenses: Poly Haven twigs (CC0), WebXR generic hand models (MIT), Three.js (MIT), Geist (OFL) and Grenze Gotisch (OFL) fonts, and public-domain classical recordings in `snd/music`.

By [Morten Haulik](https://x.com/Haulik)
