# Release procedure

## Version policy

Published RC1 is frozen. Current development version is **1.0.0-rc2**, Android versionCode **2**, with dependency maintenance documented in DEPENDENCIES.md. RC2 has not been signed or released.

The first production release candidate is **1.0.0-rc1**, Android `versionCode` **1**. One universal APK uses package `com.askingmeric.wearoslinkbridge` and includes both root-helper and Vector target methods; there are no packaging flavors or version suffixes. A release candidate is intended for production evaluation, not a claim that every supported Android/app combination has been tested.

Use `1.0.0-rc2` for a subsequent candidate and `1.0.0` for the final release. Increment `versionCode` for EVERY distributed update, including promotion from RC to final. Never reuse a code or change the signing key for an update to the same package. Future tags should match the source version, e.g. `v1.0.0-rc1`; no tag or publication has been created by preparing these files.

## Build and quality gates

```sh
./scripts/prepare-dependencies.sh
./build.sh testDebugUnitTest assembleDebug assembleRelease lintDebug lintRelease
```

The release APK is unsigned until explicitly signed:

- `app/build/outputs/apk/release/app-release-unsigned.apk`

CI runs on standard GitHub-hosted Linux runners with read-only repository permissions. It tests/builds the universal APK, validates the Gradle wrapper, checks scripts, and does not upload APKs, sign, tag, or create releases. It needs no signing secrets. Real device hooking/pairing is a separate manual test; CI does not certify it.

Before distributing an APK:

1. Review the exact source export, commit author identity, and outgoing files. Never publish the surrounding research repository or its private history.
2. Complete dependency/license/source-offer obligations in THIRD_PARTY_NOTICES.md, including actual native/transitive components. Build packages full texts under `assets/third-party/`; ship a companion source bundle prepared by `scripts/bundle-release-source.sh`. REBUILDING.md documents the LGPL library replacement route. JAVA-BRIDGE.md records verified source reproduction; FRIDA-SOURCE.md records recursive native sources, notices and regeneration instructions. The native end-to-end rebuild is unexercised; do not label it tested. Deliver the full source bundle with APKs rather than shipping notices or upstream links alone.
3. Review current dependency advisories and updates; Dependabot helps with Gradle/Actions but does not cover the separately downloaded Frida runtime. Do not treat missing alerts as a clean audit.
4. Validate the actual signed release APKs on an authorized device topology: hook startup, authenticated readiness, both approved relinking modes, messaging, Stop cleanup, and messaging after Stop. The signed 1.0.0-rc1 has now passed both target methods' real linking and post-Stop messaging tests; see HANDOFF.md for exact hashes and failure-path results.
5. Update COMPATIBILITY.md with observed versions and results; preserve unknowns and known diagnostics.
6. Check package/version metadata, certificate fingerprints, packaged assets, and SHA-256 checksums. The universal APK must contain the helper, both supported injectors, and Vector module metadata.
7. Enable GitHub private vulnerability reporting and require the CI status check through branch rules after the repository exists. These settings cannot be enabled locally before repository creation.

## Signing locally

Create the production key yourself in a secure location OUTSIDE the repository. Do not send it or its passwords to an agent, issue, or CI job. For example, run interactively in your own terminal:

```sh
keytool -genkeypair -keystore /secure/location/wear-link-release.p12 \
  -storetype PKCS12 -alias wear-link-release -keyalg RSA -keysize 3072 -validity 10000
```

Use a strong password, record the alias, and keep encrypted offline backups of the key and recovery details. Losing the key prevents normal updates; leaking it lets someone sign impersonating updates. The example path is not a required location and has not been created here.

After building, sign the unsigned release APK with your durable key:

```sh
./scripts/sign-apk.sh \
  app/build/outputs/apk/release/app-release-unsigned.apk \
  /your/release-directory/wear-link-bridge-1.0.0-rc1.apk \
  /secure/location/wear-link-release.p12 wear-link-release
```

The output directory must exist; output files must not. The script uses build-tools 35.0.0 to align, sign interactively, verify the certificate/signature and alignment, and print SHA-256. It refuses already-signed inputs, including debug APKs. Passwords are not stored by the script. Do not enable shell tracing around signing.

Switching from development/debug signing to the release key cannot update an installed debug package normally. Removing the old bridge package discards its bridge preferences/ADB identity; record non-secret configuration and reauthorize its ADB client as needed. Do not clear WhatsApp, Services, or watch data to resolve a bridge signing mismatch. Restart scoped Services/WhatsApp to refresh loaded module code/signatures after an approved replacement.

## Release notes and rollback

State the version, supported/tested topology, source and target requirements (including target Wear OS companion app), known diagnostic, signing fingerprint, and artifact checksums. Mark an RC as a prerelease on GitHub. Do not include device IDs, account state, logs with payloads, or signing material.

If a session fails, Stop both ends and verify listener/process/session cleanup before retrying. Do not reset the watch or unlink other devices to troubleshoot. For a faulty distributed build, release a fixed build with a HIGHER versionCode and the same key. Android normally rejects installing an older versionCode over a newer one; a downgrade/uninstall is not a safe silent rollback and can remove bridge-local state.
