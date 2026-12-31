# Development handoff

## Post-RC1 maintenance

Published RC1 assets remain untouched. Current development is RC2/code 2: test JSON and replacement compiler annotation updates, unused Java-XZ removal, Conscrypt 2.10.0 and refreshed native notices. DEPENDENCIES.md records verification and limits. Production source remains root + Vector; no signed RC2 installation/relink performed. Default branch is master. The authoritative public checkout is this standalone repository; do not accidentally publish the surrounding research history.

## Signed RC verification — 2026-12-31

The universal release-signed 1.0.0-rc1 completed real watch linking with both target methods. Each counted one request and one response; the operator confirmed messaging after Stop. Vector automatic provisioning succeeded. Vector's synchronous WhatsApp result callback produced no new completion_failed event during the real response. Source Stop propagated to target: both reported Stopped without EOF errors. Root testing disabled all target bridge modules and verified broker/injector/listener/current-session cleanup.

Signed APK SHA-256: `277de9de41234215ef463625227da1dd0255453f407bb4508b22d54c27ab4944`. Certificate SHA-256: `7ef61d0deb24c37abb8fbb7cbbefe3082996428e9a654b8a5222805e5f3d435f`. Owner created the production key; backup status is not independently verified.

Failure checks: inactive Vector target fails during provisioning and leaves no service; unreachable reserved test address fails with SocketTimeoutException in approximately 10 seconds; Stop during connection reports Stopped and removes the service. Error wording remains limited to phase/type (IOException for inactive provisioning), not the actionable nested exception message.

After an APK update source microG retained an obsolete module APK path. Refreshing Vector enable/scope registration and restarting source Services restored endpoint registration; retrying watch WhatsApp then linked. Never mistake network authentication for source hook readiness. Older unresolved-diagnostic/signing statements below are historical and superseded by this section.

Read AGENTS.md for architecture, safety rules, source map, and debugging. Read CONTRIBUTING.md for portable build commands. The owner will edit README.md before the first push; nothing should be pushed or published without explicit permission.

## Verified experiments

Controlled topology: microG source phone paired to a Wear OS watch, source WhatsApp as secondary phone, target Android emulator with primary WhatsApp account.

Both target methods completed a legitimate watch relink:
- Vector target: actual request/response counted, target pairing UI appeared, operator confirmed linking and messages.
- Root-helper target: both target bridge Vector modules disabled; current processes restarted; broker and injected peers reached readiness; actual request/response counted; operator confirmed linking and messages.
- Operator confirmed messaging continues after Stop for both methods.
- Stop cleanup observed: source stopped, no bridge service, target listener, broker/injectors, or current session directories.

Source remains root + Vector. Root helper is default target method; Vector preferred when already installed. Comparative stability has not been measured. Target Wear OS companion app must be installed/opened for API availability per operator report. Do not pair the watch directly to target.

## Current packaging

One universal APK (`com.askingmeric.wearoslinkbridge`) includes both root-helper and Vector target methods, with injector assets in `app/src/main/assets/injectors/`. Prepare dependencies, then use `./build.sh testDebugUnitTest assembleDebug assembleRelease lintDebug lintRelease`. The unsigned release output is `app/build/outputs/apk/release/app-release-unsigned.apk`; dependency reporting uses `releaseRuntimeClasspath`. Earlier flavor-specific verification below is historical, not verification of this packaging change.

## Repairs that matter

- Module provider discovery uses loaded module package, not host context package.
- Target listener dispatch is one-way Binder transaction 2, null reply, flag 1 in both methods.
- Root deployment sends compressed XZ, expands on target, and supplies broker config through private file/stdin redirection.
- ARM64 asset name is `arm64-v8a`; not device-tested.
- Failure phase/type survive cleanup; intentional Stop must not become a socket error.
- Staging removal runs independently of privileged cleanup and preserves failed exit status.
- The universal APK includes both root injectors and the helper JAR under main assets and retains Vector support. Verify actual ZIP entries; stale APK padding previously exaggerated size.

## TailMate-aligned native interface

Wear Link now uses TailMate's forest-green day/night palette, sans typography, outlined 16dp sections and sentence-case controls. The Frequency mark remains Wear Link's identity. `BridgeUi` handles safe system/keyboard insets and shared presentation; `MainActivity` retains its existing role/method mapping, validation, token generation/masking, preferences and Start/Stop behavior. Settings are grouped into session status, device setup, target connection, Vector authentication and session controls. Labels identify inputs for accessibility; selectors wrap long text. Source export includes editable `artwork/`.

Historical verification before packaging consolidation: both flavors' debug/release assembly and lint passed. These results do not verify the universal APK. Isolated Android 36.1 emulator rendered light/dark screens, a 320dp-wide layout at 130% font size, role dropdown, keyboard, validation dialog and both flavor method selections. Token generation/show-hide and Stop-without-session were exercised without starting a bridge. Primary/muted/accent text pairs passed 4.5:1 contrast calculations in both themes. No production devices, accounts or pairing state touched; no new real linking test or signed RC installation claimed. Existing Gradle deprecation warnings remain.

## Remaining limitations

A `completion_failed NullPointerException` metadata event occurred during successful Vector linking. Its cause has not been traced; do not suppress it or claim it fixed. Source root-only injection is not implemented. Multiwatch/multiclient behavior, other app/framework versions, ARM64 target deployment, production signing, and broad compatibility remain unverified.

## Binary notice/source preparation

Full runtime/native and conservative Frida bundle texts are recorded under licenses with URL/SHA-256 manifests. Gradle packages them, NOTICE and REBUILDING.md at assets/third-party. Exact LGPL wrapper/native and libadb source archives are checksum-pinned; scripts/rebuild-spake2.sh builds all four ABIs and -Pspake2Aar replaces the upstream transitive AAR. Historical recombination assembly/unit/release-lint checks passed before packaging consolidation; the universal build needs its own verification. scripts/bundle-release-source.sh includes application/build sources plus corresponding-source archives without history/account material.

Follow-up reproduced Java asset byte-for-byte and inventoried emitted modules; preserved root Frida/SDK recursive source archives and nested notices; resolved the alleged old-OpenSSL/LGPL clash against separate native linkage and LGPL Combined Work permissions. Gate 1 now has a recipient-facing source/notice/recombination route, not merely URLs. Native injector regeneration has not been built end-to-end: acquisition, assembly and SDK source preparation passed, but do not claim tested native regeneration. Review FRIDA-SOURCE.md and licenses/runtime/COMPATIBILITY.md. Deliver companion source with every APK release. No public binaries distributed and no crypto algorithm research required.

## Local publication preparation

Apache-2.0 selected for original code. Pinned upstream dependencies are downloaded and checksum-verified by scripts/prepare-dependencies.sh, not committed as binaries. Official libxposed API comes from Maven Central. THIRD_PARTY_NOTICES.md distinguishes upstream licenses and remaining binary-release obligations.

The original local Git history contains development machine paths, private network endpoints, and author email metadata. It has NOT been rewritten. Use the sanitized source export for a fresh first-publication repository, or explicitly approve a separate history-cleanup strategy. Do not push the existing development history blindly. No remote repository, push, release, or production signing key is created by these preparation steps. The owner selected release candidate 1.0.0-rc1. The wrapper, build-only GitHub Actions workflow, issue forms, dependency update configuration, local signing script, RELEASE.md, and COMPATIBILITY.md prepare a first production candidate without claiming broad compatibility or binary licensing clearance. Never change the owner's README voice; it is approved.
