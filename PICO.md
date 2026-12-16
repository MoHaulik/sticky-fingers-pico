# PICO Space Program entry: the one plan

**Every Claude session and MiMo reads this first and updates it when something changes. No side plans, no prompts in other files.**
Last checked against the official rules: 16 Dec 2026 (rules last updated 11 Dec 2026).
Rules: https://pico-space-program.devpost.com/rules · Deadline: **1 Feb 2027, 12:00 Pacific (21:00 Copenhagen)**

## What we are entering
- **Sticky Fingers, native port** (`pico/`), Kotlin + PICO Spatial SDK 6.3.4. This puts it in the **Android track** (1st place $10k).
- **Award categories:** Best XR App Port (an existing XR app ported to PICO) and Best Use of Agentic Workflow (built with Claude Code + PICO CLI).
- **Why it qualifies:** the rules allow a project that existed before the competition if it was *ported to the PICO Platform from another XR platform, with the port built after the start* (18 Nov 2026). The port began 15 Dec 2026.

## Decided: do not reopen
- **No WebXR wrapper.** PICO's team said so by mail (Zoho, 1 Dec, "WebXR entry for the PICO Space Program?"): *a WebXR game wrapped as an APK doesn't count*. The wrapper was deleted in commit fe34e92.
- **Real passthrough hands, no hand models.** Lost fingers use the flayed overlay, because the SDK can't hide real fingers.
- **The WebXR game in the repo root is the reference only.** It is not part of the entry.

## Required by the rules: status
| Requirement | Status |
|---|---|
| Devpost registration | ✅ registered |
| PICO developer account | ❌ not created. Morten has to sign up and accept the terms himself (developer.picoxr.com → Developer Console, region "Other regions") |
| PICO Developer Discord, joined before submitting | ❌ not joined |
| Runs on the PICO Platform or **official PICO emulator** | ❌ **never run yet.** Needs Morten's Mac (the emulator doesn't run on the Linux cloud box) |
| GitHub repo with source, assets, build + run instructions | 🟡 repo public; README has build steps |
| Installable APK as a GitHub **release**, unchanged until winners are announced | ❌ make it only after the emulator pass |
| Text description: inspiration, how it was built (AI tools/models used and how), track, categories, future plans, **what the port added** | ❌ |
| Demo video under 3 min, **real emulator footage**, public on YouTube, no third-party trademarks or copyrighted music | ❌ |
| Third-party asset licences | 🟡 twigs CC0, music public domain, SFX synthesised; check the app's `assets/snd` before submitting |

## Next steps, in order (one owner at a time; write your name and date when you take one)
1. **Emulator pass on the Mac** (biggest risk). `pico-cli emulator start` → install `pico/app` debug APK → check `adb logcat -s StickyFingers`:
   - hand-tracking `support=` must be SUPPORTED; if it says WITHOUT_PERMISSION, find the manifest permission (ask in the Discord's Dev Help)
   - check that the head and hand positions line up with the scene
   - check the winding/UV flags (`Geo.FLIP_WINDING`, `Geo.FLIP_V`), lighting, shadows and slate size
   - the full list is in the app worker's notes below
2. Fix whatever step 1 finds, and repeat until one full run (intro → wave 0 → wave 1 → boss) plays in the emulator.
3. PICO account + Discord (Morten, ~5 min).
4. Screen-record the emulator run (QuickTime), cut to under 3 min, upload to YouTube.
5. Release APK v1.0 on GitHub, write the Devpost description, submit. Aim for **mid-January**, not the deadline.

## Where things are
- Rules in Kotlin: `pico/game` (18 tests). The contract with the app is `pico/game/.../Api.kt`.
- PICO app: `pico/app` (5 tests). Builds with `cd pico && ./gradlew :app:assembleDebug`. A Maven Central mirror may be needed on cloud boxes.
- PICO CLI: `npm i -g @picoxr/pico-cli` (v1.0.0). Official setup prompt: https://picospaceprogram.com/setup/native-kotlin.md
- PICO's porting session (Dec 16): https://luma.com/sensai-wib5

## Open questions from the app worker (check in the emulator)
Tracking-space vs scene offset · head forward −Z · mesh winding/UV · `replaceWithMeshModel` per frame · shadow catcher off · light intensities · AudioResource loading of .ogg/.wav · slate size and facing · whether `System.update` runs on the main thread · start-up time (~150k twig vertices built at launch).
