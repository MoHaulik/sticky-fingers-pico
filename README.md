# Sticky Fingers · PICO port

A hands-first mixed-reality heist: steal eggs from under a sleeping monster without waking her. Your own passthrough hands, no controllers needed.

Originally built in WebXR (Three.js) for [NXT/WebXR](https://nxtwebxr.com). This repo is its **native port to PICO OS 6** (PICO Space Pro) for the PICO Space Program, built with the PICO Spatial SDK in Kotlin.

**Plan and status for the competition: [PICO.md](PICO.md).**

## Native PICO app (`pico/`)
A native Kotlin port built with the **PICO Spatial SDK 6.3** (Android track), not a web wrapper.

- `pico/game`: the rules in plain Kotlin (the mother's sleep → stir → watch cycle, "she sees a hand *move*", eggs, greed, burps, fingers, waves). Unit-tested on any JVM.
- `pico/app`: the PICO side: a Mixed (passthrough) Stage, hand tracking and pinch, the nest, eggs and mother as native meshes, spatial audio and a SpatialUI slate. Your real hands, never virtual ones.

```sh
cd pico
./gradlew :game:test            # rules
./gradlew :app:assembleDebug    # APK for the PICO emulator / PICO OS 6
```
Run it with the PICO CLI: `pico-cli emulator start`, then `pico-cli app install` / `pico-cli app launch`.

## Port plan
- [x] Native Spatial SDK project (Kotlin, Mixed Stage)
- [x] Game rules ported to Kotlin, with tests
- [x] Hand tracking, nest, eggs and mother rendered natively (compiles; emulator check pending)
- [ ] Verified in the PICO emulator, demo video under 3 minutes

## The WebXR original
The repo root is the original WebXR game, kept as the reference for the port and still playable on [NXT/WebXR](https://nxtwebxr.com).

## Run locally
Serve the folder over HTTPS (WebXR needs a secure context), e.g. `npx http-server -S` or a tunnel, then open it in the headset browser. `?sim` runs without a headset.

## License
Code: MIT, see [LICENSE](LICENSE). Bundled third-party assets keep their own licenses: Poly Haven twigs (CC0), WebXR generic hand models (MIT), Three.js (MIT), Geist (OFL) and Grenze Gotisch (OFL) fonts, and public-domain classical recordings in `snd/music`.

By [Morten Haulik](https://x.com/Haulik)
