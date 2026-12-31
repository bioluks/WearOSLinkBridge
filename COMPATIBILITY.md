# Compatibility and verification

## RC2 candidate: platform TLS

Bundled Conscrypt removed. On the controlled Android 16 source / Android 14 target setup, provider-free diagnostic authentication, target hooks, request/response delivery, verification-code display and Stop cleanup passed. Platform TLS 1.3 loopback handshakes passed on both devices; source authenticated ADB shell round trip passed. These probes do not establish full ADB STLS coverage or API30 device coverage. Diagnostic linking was intentionally not completed to avoid repeated account registration attempts; RC2 messaging and full pairing are not claimed. Root-mode verification for this candidate remains pending.

## Proven topology

- Source: OnePlus 9 Pro with system-wide microG Wear OS support, root, Vector, and secondary-account WhatsApp; watch paired to this phone.
- Target: x86_64 Android emulator running primary-account WhatsApp, Services/Wearable API, and the Wear OS companion app installed/opened.
- Watch: Wear OS WhatsApp; existing Wear OS pairing preserved throughout.

| Target method | Authenticated readiness | Watch linking | Messages while active | Stop cleanup | Messages after Stop |
| --- | --- | --- | --- | --- | --- |
| Vector | Observed | Observed request/response; owner confirmed completion | Owner confirmed | Observed | Owner confirmed |
| Root helper (target bridge Vector modules disabled) | Observed | Observed request/response; owner confirmed completion | Owner confirmed | Observed | Owner confirmed |

Each successful linking experiment counted one request and one response. This is interoperability evidence for that topology, not a security audit or comparative stability benchmark. 

## Version inventory

Latest signed RC verification (2026-12-31): package `com.askingmeric.wearoslinkbridge`, version `1.0.0-rc1` (code 1). Both target methods completed real linking and operator-confirmed messaging after Stop. Source: Android 16, microG `0.3.19.252432-wearos-test.6`, WhatsApp `2.26.49.97`, Vector 2.2 (3080), API 102. Target: Android 14 x86_64, Services `26.50.31 (190800-1043742057)`, WhatsApp `2.26.48.78`, Wear OS companion `2.66.107.587544675.gms`. Watch-side versions and root framework versions were not collected. The older unknown-version table below describes historical experiments.

Current signed RC callback regression: real Vector reply interception completed with no new `completion_failed` event. Explicit STOP propagation left both services Stopped without EOF diagnostics. Unexpected disconnections still fail. Inactive-target provisioning, unreachable-address timeout (approximately 10 seconds) and Stop during connection were exercised; no running bridge service remained. Inactive provisioning currently reports phase plus IOException rather than its actionable underlying message.

Exact installed versions were not preserved in the sanitized publication record. Do not substitute build-time dependency versions or today's installed versions for the versions used in the successful tests.

| Component | Recorded test information |
| --- | --- |
| Source Android build | Exact tested version not recorded |
| Source microG Wear OS fork | [bioluks/GmsCore releases](https://github.com/bioluks/GmsCore/releases); exact tested build not recorded |
| Source Vector / root framework | Exact tested versions not recorded |
| Phone and watch WhatsApp | Exact tested versions not recorded |
| Watch OS / model | Exact tested versions/model not recorded in publication evidence |
| Target Android system image | x86_64; exact tested image version not recorded |
| Target Services / Wear OS companion | Installed; exact tested versions not recorded |
| Root runtime build inputs | Pinned by scripts/prepare-dependencies.sh and app/src/main/assets/runtime-versions.json; build inputs are not app compatibility guarantees |

For future approved smoke tests, record these versions, the bridge package/version/signing fingerprint, target method, and each milestone above. No account numbers, linking codes, tokens, device serials, network endpoints, or message contents belong in this matrix.

## Known limits

- Source requires microG + root + Vector. Source root-only mode is not implemented; stock/GApps source compatibility is untested.
- ARM64 target injector is packaged but has not been device-tested.
- Multiwatch/multiclient operation and other Android/app/framework combinations are unverified.
- Historical Vector callback NullPointerException was addressed by matching the working synchronous callback contract; the signed RC real-response regression showed no new callback error. This is bounded evidence, not universal callback compatibility.
- Root helper is the default target method; prefer Vector if already installed to avoid per-session injector deployment. Comparative speed/stability has not been measured.
