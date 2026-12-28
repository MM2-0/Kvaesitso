# Telos Launcher — Active Session & Prompt Tracker

> **COMPLETED ARCHITECTURE REFACTOR:**
> Unified UI, Theme & Responsive Architecture ([.artifacts/UI_UNIFICATION_PLAN.md](UI_UNIFICATION_PLAN.md)) — Phases 1–6 completed and enforced by `tools/validation/check-ui-contract.py`.

<!-- coderabbit-ai-generated:v1 -->

<!-- coderabbit-ai-generated-section:v1:df25bccb69bd990da41099560b38b79e8822259c66b29a3ba62f6b4964b72f06 -->

> **Purpose**: Active state tracking for AI agents. Historical completed tasks are archived in [.artifacts/SESSION_ARCHIVE.md](SESSION_ARCHIVE.md).

<!-- coderabbit-ai-generated:v1 -->

<!-- coderabbit-ai-generated-section:v1:f571a8e87b15658c8e5b7e337f67a6cbd93b5498d3669bb64b6e56b41a677d0b -->

<!-- coderabbit-ai-generated:v1 -->

<!-- coderabbit-ai-generated-section:v1:48c37037d46dfd01cdae8dbb1b1e67138d82dca331fe611ae1edec4c4f83b5ba -->

<!-- coderabbit-ai-generated:v1 -->

<!-- coderabbit-ai-generated-section:v1:1d8e34bc888ee1c42a0639107752f1897aff24d17244b4c13da89b9144d417bd -->

## Camera framing and capture options

Camera device verification (CPH2747): use the signed updated build and measure ten standard captures (tap to capture callback, tap to saved file), then repeat with flash, HDR and Pro. Compare matching tripod scenes with moving subjects, highlights, shadow detail and skin tones. Inspect saved JPEG/DNG dimensions, EXIF, exposure and focus. Test lens switching, unsupported feature visibility, LUT preview/export, repeated shots, rotation and backgrounding. Record `adb shell dumpsys meminfo com.dimitris.telos.release` before capture, during a bracket and after repeated captures. Installed baseline 1.46.162 had total PSS 345660 KiB at a single observation; the screen/activity was not controlled, so it is only a reference. New build measurements remain pending.

Camera upgrade research (working branch `camera/adaptive-capture`):

- RawLens (GPL-3.0-or-later) documents scene-referred RAW, HDR+/LK-R/MFSR fusion, learned demosaic, highlight recovery, AgX/ACES/OpenDRT, LUT preview and RAW video. Validate native dependencies, model and LUT licenses and memory budgets before porting.
- CustomCamera (MIT) documents CameraX manual controls, capability-discovered modes, ZSL, Ultra HDR, concurrent cameras, focus peaking, 35 mm-equivalent lens selection, burst and device-adaptive layouts. Its CameraX use-case separation is closest to Telos.
- eszdman/PhotonCamera (GPL-3.0-or-later) uses enhanced image processing and HDRX. Inspect shader, alignment, sensor calibration and device-specific tuning code before any integration.
- bjzhou/PhotonCamera (Apache-2.0 except separately licensed assets) documents RAW tuning, stacking and super-resolution, multiple LUT formats, motion photos, burst, depth bokeh and system-camera integration. Audit model and third-party asset licenses separately.
- Current implementation starts with device-supported HDR extensions, lower-latency standard capture, and resetting unsupported camera controls on rebind. Remaining work includes dedicated capability-aware Pro UI, physical lens binding with fallback, ZSL with compatible use cases, manual RAW, motion-aware burst fusion, sensor calibration, tone mapping and LUT processing, bounded asynchronous export, and physical-device latency/quality benchmarking. No upstream source has been imported in this stage.

<!-- coderabbit-ai-generated:v1 -->

<!-- coderabbit-ai-generated-section:v1:0a2a8332b279095ef189759c3f33ed0b366242863fa41d5c2fdaabbefe8033f8 -->

<!-- coderabbit-ai-generated:v1 -->

<!-- coderabbit-ai-generated-section:v1:54589e4fd24800f41c68ab27eb6e0f841e503fd845fc413fe03888d25bfc1748 -->

Check the full screen photo crop against the live preview on Android in portrait and landscape. Verify the watermark and retained JPEG metadata, unmodified RAW and PDF paths, and actual resolution, frame rate, aspect ratio and encoder for video. The native CameraX, encoder and sensor checks need physical hardware; browser Preview is for documentation and illustration. Verify Super Macro on a camera reporting macro autofocus and compare the saved Tilt-Shift band with the guide in portrait and landscape. On a device, verify portrait masks in both orientations, Nightscape shadow detail, exported durations and audio, and Hyperlapse stabilization across lens changes. Stop recording before leaving Camera to finish a creative export.

<!-- /coderabbit-ai-generated:v1 -->

<!-- /coderabbit-ai-generated:v1 -->

## Camera gallery follow-up

<!-- /coderabbit-ai-generated:v1 -->

Camera opens the Photos tab in the existing Viewer task, or asks Android for a gallery when Viewer is switched off. Viewer applies its configured app and tab locks. Verify Camera capture and gallery handoff, warm-task navigation, tab locks and cancellation, rotation, and accessibility at large font sizes on an Android device.

## Telos app handoffs

<!-- /coderabbit-ai-generated:v1 -->

Downloads uses its existing virtual task for share and internal links. Repeating a handoff uses a fresh navigation request; rotating preserves the existing navigation state. Media owns video launch intents shared by Files, Viewer and Screen Recorder. Verify same-link delivery to a warm Downloads task and recording playback with both process settings on an Android device.

## Weather dashboard follow-up

<!-- /coderabbit-ai-generated:v1 -->

<!-- coderabbit-ai-generated:v1 -->

<!-- coderabbit-ai-generated-section:v1:369481de2ec37037cc616f028da1c426f2fce0a833654bef418388cf875eeed6 -->

<!-- coderabbit-ai-generated:v1 -->

<!-- coderabbit-ai-generated-section:v1:7c6bd109275fbcd9e8f0f44f53f7105816c1472bae7aeab97c9acca8a7fa198f -->

Verify Weather on Android, including radar shortcut app lock, flat icons, photo loading and sharing, and daily notifications. Nearby Wikimedia photos, NOAA track plots, a widget radar shortcut and four additional public models are implemented. Compare a live NOAA storm track when one becomes active. Remaining product differences include an upload and weather-matching photo service, in-widget live radar, additional storm agencies and official map overlays, commercial forecast providers, and Wear OS and Android TV clients.

<!-- /coderabbit-ai-generated:v1 -->

<!-- /coderabbit-ai-generated:v1 -->

<!-- /coderabbit-ai-generated:v1 -->

---

<!-- coderabbit-ai-generated:v1 -->

<!-- coderabbit-ai-generated-section:v1:99dc9d345b5b25b77ec6c321e4022f2ace2731c202d2736823f29e8927b6b3f3 -->

## Shizuku multi-user and client removal follow-up

The embedded Aether client and its Amethyst build have been removed. Android desktop mode remains. Historical Aether private preferences stay excluded from Android backup; removed-only backup groups must not be interpreted as launcher data.

Device verification is still needed for Shizuku authorization, switching Android users and work profiles, and service continuity on supported OEMs. The GitHub alert gate returned HTTP 403 and the runtime blocked writes to PR #173 and rerunning its Actions; verify those checks when access is available. The existing mXparser pin requires a separate license review.

## Startup resilience, Context Profiles, Link Router and KeePassTL

<!-- /coderabbit-ai-generated:v1 -->

The feature branch is based on the latest fetched main. Core, Context Profiles,
KeePassTL and app-management unit tests, both UI manifest tasks, Koin validation
and the docs build passed. Full APK verification in cloud is blocked by HTTP 403
from JitPack while resolving the existing Tesseract4Android dependency. The
release security gate also needs GitHub integration access to the three alert
endpoints, which returned HTTP 403.

<!-- coderabbit-ai-generated:v1 -->

<!-- coderabbit-ai-generated-section:v1:f09670a055c32093e95c6609009461d6697f0d82e1cac12c3a9a3342ca95c54b -->

## 📍 Active State

### Virtual app design rollout

Shared Cyber-Tech chrome uses readable theme foregrounds for status, hub text, selected controls, and command badges. Notes and the Ermis reader use the existing width, height and font policy for two panes; compact layouts keep their normal editor and reader flows. When the command strip runs out of room, it lets users scroll instead of shrinking the buttons.

Physical Android verification is still open for standalone and embedded navigation, Back order, app locks, keyboard and draft interactions, wallpaper contrast, and camera or playback controls. Run the adaptive HUD instrumentation test on a device before marking the visual rollout complete.

<!-- /coderabbit-ai-generated:v1 -->

- **Date/Time**: `2026-12-03`
- **Current Branch**: `release` (synced with `main` at `146e4cef4`)
- **Active Release Tag**: `v1.46.36`
- **Security & Quality Gate**: PASS (0 open Code Scanning, Secret Scanning, or Dependabot alerts)
- **Active TODOs**: All core Nova Video Player, Shizuku, and Multi-Instance features shipped.

---

<!-- coderabbit-ai-generated:v1 -->

<!-- coderabbit-ai-generated-section:v1:b7388ec1d6f2ab488067ee54c743af0e38346005de3d1a8670e6e33efa3e39d0 -->

## ⏳ Open TODOs

- Phone and Messages: run the visual, font and theme matrix on Android, exercise call-log deletion and incoming calls, and test SMS/MMS send and receive with real carriers and dual SIM. Evaluate tellows partner terms and Greek API coverage; RCS needs a supported consumer client integration. See [communications evaluation](../docs/docs/developer-guide/communications-evaluation.md).

<!-- /coderabbit-ai-generated:v1 -->

<!-- coderabbit-ai-generated:v1 -->

<!-- coderabbit-ai-generated-section:v1:b3c616783233ce324d7d0948769d555ce00e6a1d19b705261876dd1237e68f6f -->

All active engineering TODOs from previous sessions have been completed and shipped in `v1.46.00` through `v1.46.36`.

### Virtual app audit follow-up

Verify Network consent and cancellation on Android, then check the remaining app entry points in portrait, landscape, tablet and resized windows at 0.85× to 2.0× text. Prioritize untranslated restore, removal and permission text in Backup, Media, Applications and Phone. Upgrade engine and vendored dependencies separately so their Android integration can be verified.

<!-- /coderabbit-ai-generated:v1 -->

---

<!-- coderabbit-ai-generated:v1 -->

<!-- coderabbit-ai-generated-section:v1:09783acac58e4a2f2dad5f50c573f79b44fb6d035ca08b675a7388bcf8085279 -->

## Shared video playback

Telos Video and Stremio use one thin-line HUD. The speed selector is shared. End-credit skipping respects chapter boundaries; the unmarked action is manual. Stremio follows resource-level ID prefix rules and reports a retry path for an empty source list. Browser-only add-on links remain browser-only.

## 📌 Active Pins & Compatibility Notes

<!-- /coderabbit-ai-generated:v1 -->

### Kotpass 0.13.0 Compatibility
Kotpass 0.13.0 embeds classes under `org.apache.commons.lang3`, including `ArrayUtils`, `ClassUtils`, `ObjectUtils` and `StringEscapeUtils` also present in Telos's `commons-lang3` dependency. The Android consumers use a separate Kotpass JAR that relocates the bundled Commons Lang classes and their bytecode references while preserving the original Kotpass API.

### Firestack 8134609734 Compatibility
The POM declares JAR packaging, but Maven Central publishes an AAR. Explicit `@aar` resolves the Android library. Network compilation with 8134609734 fails because DNS and proxy methods take Gostr and the VPN listener callbacks have changed. Keep `c4a33649be` until a dedicated engine migration preserves DNS, firewall, per-app proxy and Tor routing on a device.

---

## 🎯 Recent Completed Work (Releases v1.45.80 – v1.46.36)

- [x] **v1.46.36**: Fixed Wireless ADB Shizuku starter execution by detaching starter daemon process output to prevent adbd socket hangs.
- [x] **v1.46.35**: Refactored `AGENTS.md`, created `.artifacts/SUBSYSTEM_INVARIANTS.md`, and added automated `check_github_security_gate.py` CI release gate.
- [x] **v1.46.34**: Implemented automatic background pre-caching of all installed app icons in `IconService.kt` for zero drawer lag, updated top bars in Telos Music & Video with sub-titles, and applied high-contrast text rules for `TelosTechPill`s.
- [x] **v1.46.33**: Introduced Hybrid Multi-Instance (App Cloning) Engine (`MultiInstanceManager`, `OemCloneEngine`, `ShizukuCloneEngine`, `BlackBoxCloneEngine`) and `VirtualAppsManagerScreen`.
- [x] **v1.46.32**: Quintz 5GHz/6GHz band steering and BSSID pinning.
- [x] **v1.46.31**: ShizuWall chain3 zero-VPN OS kernel package firewall.
- [x] **v1.46.30**: WG Tunnel features & Local SOCKS5 / HTTP Proxy Mode.
- [x] **v1.46.29**: Shizuku Wi-Fi password store reading fix.
- [x] **v1.46.28**: Shizuku+ & Stellar features, Tasker/MacroDroid automation receiver.

> For older completed phases (Phases 1–23), see [.artifacts/SESSION_ARCHIVE.md](SESSION_ARCHIVE.md).
