# Development handoff

## Current RC2 acceptance — 2027-01-01

The provider-free, transport-fixed signed RC2 (`1de255979818aeb555eb7f6c40a5593265ff6d192646f29db37c1ce3629f02ee`) completed a fresh root-only watch relink: the operator confirmed codes and successful linking, and the source reported Connected with one request and one response. This supersedes older statements that root linking of this candidate was untested. Prior two independent readiness/Stop cycles passed complete cleanup. During Stop after this successful pairing test, the operator shut down the emulator; the source service exited but reported EOFException and could not confirm target cleanup. This is an interrupted teardown verification, not a demonstrated broker cleanup defect or a publication dependency on a running emulator. Post-Stop messaging for this final run has not been separately confirmed. No further pairing attempts are needed solely to assemble release files.

The companion-source rebuild encountered a checksum mismatch for a newly fetched Chromium simdutf archive. The exact previously preserved RC1 source archive matches the unchanged pinned SHA-256 and was restored to the source cache; no pin was weakened or changed. Publication must retain archive hash verification. Native Frida end-to-end rebuild remains unexercised as documented.

## Root startup transport repair — 2027-01-01

Root startup EOF was reproducible without broker/pairing traffic using short shell-v2 commands. Pinned libadb 3.1.1 AdbInputStream checks isClosed before draining buffered bytes and sign-extends single-byte reads; AdbStream can additionally wait after draining a pending remote close. Added AdbStreamInput, consuming the pinned library's existing incoming queue/close notification monitor without copying whole packets, preserving unsigned InputStream reads and draining queued bytes before EOF. Private-field contract is intentional and covered against the real dependency; upgrades must exercise these tests. No alternate stream reader may consume the same queue.

A separate CLOSE_STDIN race rejected a valid short-command exit if the control-frame writer encountered remote close. Only that final control-frame error is accepted when the stream is actually closed; valid shell exit frame/status remains mandatory, stdin data failures still propagate. No auth, TLS or pairing protocol checks were removed. Unit tests cover buffered remote close, queued remote close and high-bit bytes. Device probe passed 88 short shell commands (11 byte counts including 128/255 boundaries, eight repeats each), binary stdin roundtrip, nonzero exit rejection and bounded output rejection after repairs. Earlier unmodified/fix-partial probes failed on these paths. Libadb still prints Stream closed on probe connection teardown; not a command/startup failure. Source updated with locally production-signed candidate; no account/pairing attempt made. Root lifecycle results follow separately.

Signed candidate SHA-256 `1de255979818aeb555eb7f6c40a5593265ff6d192646f29db37c1ce3629f02ee` at `~/wear-link-releases/1.0.0-rc2-stream-fix-final-20270101-015206/` passed signature/alignment using the existing release certificate. Installed on source only. With all target bridge Vector modules disabled, two independent root deployment/start/Stop cycles reached Target: ready without retry, counters 0/0. Both cleaned the current-session staging/deployment directories and left no broker/injector/listener/source service after asynchronous teardown settled. No watch messages, unlink, relink or account-state changes were requested. Target installed APK is still the earlier provider-free diagnostic; it is not used for root deployment. Full pairing/code-display of this transport-fixed candidate is untested. No push or release performed.

## RC2 provider-free candidate promoted — 2027-01-01

Removed optional bundled Conscrypt from the authoritative RC2 checkout after the provider-free diagnostic displayed verification codes. Both devices counted 1 request/response and were stopped through the UI; no bridge services or target listener remained. Operator did not complete diagnostic pairing. Underlying Conscrypt failure mechanism remains unproven; do not claim full RC2 pairing/messaging passed. Platform TLS/ADB probe coverage is recorded below. Original RC1 release stays unchanged. Current candidate needs final build/signature verification and root-mode readiness; publication remains a separate action.

## Post-RC1 maintenance

Published RC1 assets remain untouched. Current development is RC2/code 2: test JSON and replacement compiler annotation updates, unused Java-XZ removal, Conscrypt 2.10.0 and refreshed native notices. DEPENDENCIES.md records build and transport verification, not successful RC2 linking. Production source remains root + Vector. Default branch is master. The authoritative public checkout is this standalone repository; do not accidentally publish the surrounding research history.

## RC2 smoke test blocked — 2027-01-01

Signed RC2/code 2 (SHA-256 `4c084e34173fa6855196c0df69f7af9a90307a79c58610af7fc625bcd4ac03d5`) was installed on both test devices. The operator repeatedly observed the target pairing UI without codes and a watch connection failure. This is a failed end-to-end test; do not publish RC2 or describe readiness/counters as a successful pairing.

Initial setup missed restarting target WhatsApp after enabling its Vector module. Earlier attempts therefore lacked its reply hook and logged `TARGET_NODE_NOT_CONNECTED`. The scoped WhatsApp process was subsequently restarted and `whatsapp_binder_hooked` plus `endpoint_registered` verified. Target Wear OS companion was also reopened and a live Services binding verified. Neither correction resolved the operator-visible failure.

The final clean Vector session counted two requests and two responses delivered, but the operator reported pairing still failed. Target WhatsApp's own log recorded `InstrumentationAuthActivity/onPairingStateChanged` with `Companion registration error registration_start_not_admitted` at 00:05:26 and 00:05:35. Earlier attempts recorded `set_primary_ephemeral_identity server error`. Only these static diagnostics were extracted; no payloads, codes, account identifiers or secrets were preserved. No explicit rate-limit marker was found in the bounded log slice: throttling remains a hypothesis, not an established cause.

Comparison against tag `v1.0.0-rc1` found no changes under `app/src/main`; the injection scripts, Java bridge asset and Vector entry metadata in the two signed APKs are identical. Differences include dependency/version metadata and generated DEX/helper output. This narrows the investigation but does not rule out a dependency/build regression or establish the reason for WhatsApp's registration rejection.

Both sessions were stopped and verified `Stopped`, retaining counters 2/2; no bridge service or target listener remained. No data was cleared and no further account unlinks performed. RC2 root-mode linking remains untested. Avoid repeated RC2 attempts or speculative dependency reversions; do not reset account state to manufacture success.

The operator approved an exact RC1 comparison using a data-preserving downgrade, explicitly requiring a stop if Android refused it. The OnePlus accepted `install -r -d` of the unchanged published RC1; the emulator refused with `INSTALL_FAILED_VERSION_DOWNGRADE`. No workaround or uninstall was attempted. Current installed state is source RC1/code 1, target RC2/code 2, both stopped with counters 2/2 and no service or target listener. The comparison has NOT been run. Refresh source Vector registration before any subsequent session because its APK path changed. A non-destructive all-RC1-input comparison on the emulator would require a new reference build with a higher versionCode and owner signing; that is a separate approved diagnostic build, not the exact published RC1 artifact. Do not relabel it or distribute it as RC2.

## RC1 control comparison succeeded — 2027-01-01

After the operator enabled emulator downgrades, the exact published RC1 was installed on both devices without clearing data. Vector registrations and both target scoped processes were refreshed; Wear OS companion was opened. Fresh source registration, target WhatsApp reply hook, listener readiness and automatic authentication were verified before the single control attempt.

The operator confirmed verification codes appeared and pairing succeeded on RC1, unlike repeated RC2 attempts. Both bridge apps counted one request and one response. Source Stop propagated to target; both reported Stopped with counters 1/1 and no running bridge service. Both devices are now on RC1/code 1. This successful control makes an RC2-associated regression the leading explanation; it does not identify a particular dependency or eliminate time-dependent server state. Do not repeat the earlier claim that prerequisite refresh fixed RC2.

Next isolation should vary one runtime input at a time. Conscrypt 2.5.3 to 2.10.0 is a candidate, not a proven cause; unused-XZ removal/build-output differences also remain candidates. Preserve the working installed reference and pairing until an explicitly approved diagnostic build is ready. No RC2 release is authorized by these results.

Prepared a separate local diagnostic export at `~/wear-link-releases/diagnostics/rc2-conscrypt-2.5.3`. Compared against current RC2, only the Conscrypt dependency pin changes to 2.5.3; source, assets, scripts and notice files are identical. Version remains RC2/code 2 to avoid introducing another compiled variable and to permit an update over installed RC1. Distinguish this artifact by path and checksum, not its displayed version. Unit tests, release assembly and release lint passed; dependency report resolves Conscrypt 2.5.3 without Java XZ, and all four packaged Conscrypt native libraries match the working RC1. Unsigned SHA-256: `209a00cfb61f194acfe53721847996f08b56b58884e9ec002b07ef0adbf9da6f`. Owner signing and device comparison remain pending; no installs performed for this build. Diagnostic notice records intentionally remain RC2 to preserve the single-input comparison: this is not a compliance-ready release artifact and must not be redistributed. No conclusion about Conscrypt causality until the comparison is run.

## Diagnostic comparison milestone correction — 2027-01-01

The operator clarified that the recent RC1 control and Conscrypt-2.5.3 diagnostic comparisons were intentionally stopped at visible verification codes, not completed linking. This supersedes the completed-pairing wording in the RC1 control section above. Do not infer completed linking or messaging from visible codes; earlier published-RC1 end-to-end successes remain separate historical results.

Installed the release-signed RC2/Conscrypt-2.5.3 diagnostic on both devices, refreshed scoped Vector processes, and verified source registration, target reply hook/listener readiness and automatic authentication. The operator observed verification codes this time; both apps counted one request and one response. Conscrypt is strongly implicated by the one-input comparison, but repeated pairing/server state and timing were not controlled enough to claim definitive causality. No full diagnostic linking or messaging test was performed.

At the operator's concern about repeated linking/unlinking, stopped both sessions. Both reported Stopped with counters 1/1 and no bridge services. The diagnostic remains installed on both devices; no further unlink/reset/rollback occurred. Avoid additional pairing attempts without a specifically agreed need. WhatsApp cooldown thresholds are unknown; do not invent a waiting period or claim an observed rate limit.

## Optional Conscrypt investigation — 2027-01-01

No concrete JNI collision or global-provider mutation was reproduced. Reviewed libadb 3.1.1 loads its optional Conscrypt provider only when an ADB peer requests STLS; its API29+ fallback already uses platform TLS 1.3. Bridge minimum SDK is 30. Application/host hooks do not globally insert Conscrypt or change default TLS providers. Process maps observed with the 2.5.3 diagnostic contained platform Conscrypt, not the bundled JNI library. This does not establish what was loaded in the earlier failed 2.10.0 session. Treat Conscrypt as the leading packaged-input hypothesis, not a proven cryptographic or classloader fault.

Prepared another isolated RC2 export at `~/wear-link-releases/diagnostics/rc2-platform-tls`, removing only the direct optional Conscrypt dependency. Main checkout's pin and application source remain unchanged. Unit tests, release assembly and release lint passed. Resolved release graph has no custom Conscrypt; inspected all 8,957 defined DEX classes and native ZIP entries to confirm no bundled org.conscrypt classes or JNI remain. Notices intentionally still match RC2 for input isolation: this diagnostic is not a compliance-ready public release.

An isolated app_process probe loaded this candidate without installing it or replacing either installed module. On Android 16 source and Android 14 emulator, actual libadb SslUtils selected AndroidOpenSSL, initialized TLS 1.3, and completed a loopback TLS 1.3 handshake. App identity reload and unchanged global provider order were verified without exporting identity data. Source also completed an authenticated ADB shell round trip to the emulator with the candidate's actual AdbTransport. This is not a full ADB STLS negotiation or a minimum-API30 test. A separate raw exec-channel assertion failed in the throwaway harness and was not resolved; no raw-channel success is claimed. Libadb printed a Socket closed stack during successful shell probe teardown. Earlier harness failures (missing main Looper, loopback address-family mismatch, standalone context) were corrected; those were probe errors, not application regressions. Phone ADB briefly went offline; connectivity returned without daemon/device restart. Exact cause was not established.

Signed automatically using the owner's existing private local signing helper; no password was read into agent context or printed. Signed candidate SHA-256 `14afac84f577627fdf981bf826a9046668cff98486317283b57b69c592aa3aaa`; valid production certificate and alignment verified. Candidate remains uninstalled. Both devices retain the 2.5.3 diagnostic and Stopped status with counters 1/1; no pairing attempts, account changes or app installs occurred during this investigation. Probe APK/JAR removed from both devices. Next optional test is readiness/cleanup using this provider-free candidate, not repeated pairing. Actual registration compatibility remains unverified. Do not advertise provider removal as a proven fix or publish RC2 based on these transport checks.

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
