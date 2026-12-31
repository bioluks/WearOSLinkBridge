# Contributing

Read `AGENTS.md` for architecture, trust boundaries, test runbook, and known limitations. Keep changes narrow and preserve unrelated device/account state.

## Build

Install JDK 17, Android SDK platform 35 and build-tools 35.0.0. The included checksum-pinned Gradle wrapper downloads Gradle 8.13; no global Gradle installation is required. Set `JAVA_HOME` and `ANDROID_HOME` (or `ANDROID_SDK_ROOT`) for your machine. Prepare the pinned root-injector dependencies with `./scripts/prepare-dependencies.sh` before building the universal APK.

```sh
./build.sh testDebugUnitTest assembleDebug assembleRelease lintDebug lintRelease
```

The debug APK is `app/build/outputs/apk/debug/app-debug.apk`; the unsigned release APK is `app/build/outputs/apk/release/app-release-unsigned.apk`. One package, `com.askingmeric.wearoslinkbridge`, includes both root-helper and Vector target methods. Debug builds are development artifacts, not production releases. See [RELEASE.md](RELEASE.md) for unsigned release builds, local signing, and release gates; [COMPATIBILITY.md](COMPATIBILITY.md) separates verified behavior from unknown versions.

## Verification

- Run checks after the last source edit. Test framing, bounds, path/direction validation, and genuine failure handling; do not replace actual results with fabricated success.
- For hook/lifecycle changes, verify real startup and Stop on explicitly authorized devices. Unit tests alone do not prove Android hook compatibility.
- A real relink ends the watch's existing WhatsApp session. Obtain specific operator approval before removing only that device entry. Never remove the source phone or Wear OS pairing.
- Distinguish registration, authenticated readiness, successful forwarding, completed linking, and ordinary messaging. Report tool-observed results separately from operator observations.
- Include only sanitized metadata in reports. Follow `SECURITY.md`.

## Rebuilding bundled LGPL code

See [REBUILDING.md](REBUILDING.md) for exact source acquisition, all-ABI native rebuilding, the `-Pspake2Aar` replacement option, and signing/installing a modified application. Release source bundles must accompany distributed APKs as described in RELEASE.md. Full third-party texts are packaged under `assets/third-party/` in the universal APK.

## Pull requests and licensing

Describe the problem, change, affected target method, checks run, and limitations. Do not commit generated APKs, SDK paths, signing keys, downloaded injectors, private captures, or device configuration. Contributions to original project code are under Apache-2.0; third-party components retain their own licenses. Do not claim ownership of bundled upstream code.
