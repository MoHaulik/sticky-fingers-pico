# Sticky Fingers · PICO port

A hands-first mixed-reality heist: steal eggs from under a sleeping monster without waking her. Your own passthrough hands, no controllers needed.

Originally built in WebXR (Three.js) for [NXT/WebXR](https://nxtwebxr.com) on Quest 3. This repo is the port to **PICO 4 Ultra** for the PICO Space Program.

## Port plan
- [ ] Run as-is in PICO Browser (WebXR, hand tracking + passthrough)
- [ ] Controller support alongside hand tracking
- [x] Package as an Android APK (offline WebXR wrapper) for PICO OS
- [ ] Tune passthrough, spatial anchors and performance for PICO 4 Ultra
- [ ] Gameplay video shot on device

## PICO app (APK)
`android/` is a thin native wrapper, about 120 lines of Java and no dependencies. The APK bundles the whole game and serves it from `http://localhost:8317`. Browsers treat localhost as a secure context, so WebXR, passthrough and hand tracking work with **no internet**. The wrapper then opens the game in PICO's built-in Chromium browser, which has full WebXR support. (Android's WebView has no WebXR, which is why it hands off to the browser.) The port never changes, so the trail-cam photos saved in the browser are still there next launch.

```sh
ANDROID_HOME=/path/to/sdk android/build.sh   # needs platforms;android-34 + build-tools;34.0.0, JDK 17+
adb install -r android/build/sticky-fingers-pico.apk
```
The APK is signed with a debug key unless `KEYSTORE`/`KS_PASS` are set. A prebuilt APK is attached to each GitHub release.

## Run locally
Serve the folder over HTTPS (WebXR needs a secure context), e.g. `npx http-server -S` or a tunnel, then open it in the headset browser. `?sim` runs without a headset.

## License
Code: MIT, see [LICENSE](LICENSE). Bundled third-party assets keep their own licenses: Poly Haven twigs (CC0), WebXR generic hand models (MIT), Three.js (MIT), Geist (OFL) and Grenze Gotisch (OFL) fonts, and public-domain classical recordings in `snd/music`.

By [Morten Haulik](https://x.com/Haulik)
