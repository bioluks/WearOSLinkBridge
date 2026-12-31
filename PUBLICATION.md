# Publication preparation

## Current signed RC status — 2026-12-31

Production signing and real signed-RC smoke tests are complete for both target methods, including Vector automatic authentication, real linking, callback regression check, Stop cleanup, and operator-confirmed post-Stop messaging. Bounded inactive-target, unreachable-address and connection-cancellation checks passed. The inactive-target error is phase/type-only rather than fully actionable. See HANDOFF.md for artifact/certificate hashes and COMPATIBILITY.md for the tested version inventory. Earlier statements below about no production key or pending signed testing describe prior preparation, not current state. No push/publication is authorized. Final export/source-bundle inspection, owner key-backup confirmation and GitHub-side CI/settings remain publication steps.

No GitHub repository, remote, push, release, or signing setup has been created by this preparation. The owner reserves final README edits before first push.

## Completed locally

- Original-code license selected by owner: Apache-2.0 (`LICENSE`).
- Portable build launcher and checksum-pinned Gradle 8.13 wrapper; official Maven Central libxposed API 102.0.0 replaces locally assembled API JAR.
- Version set to 1.0.0-rc1. RELEASE.md documents signing, versionCode progression, manual validation, and binary release gates. COMPATIBILITY.md records evidence without inventing missing version numbers.
- Build-only GitHub Actions CI, issue forms, PR template, and Dependabot configuration prepared locally. No signing secrets or APK uploads; no remote settings changed.
- Pinned/checksummed Frida injector and Java bridge acquisition script.
- Upstream Frida COPYING texts and third-party inventory; security/contributor guidance.
- Sanitized AGENTS and HANDOFF; old private handoff preserved outside the publication tree.
- Bounded audit of both original commits and historical blobs: no private-key blocks or credential assignments identified by checked patterns. Historical machine paths, LAN endpoints, and author email metadata remain in original Git history. This is not a guarantee that every possible secret is absent.
- Historical verification before packaging consolidation: a fresh source export of 1.0.0-rc1 passed both variants' unit tests, debug and unsigned-release assembly, and debug/release lint. ShellCheck, shell/JS syntax, actionlint, issue-form YAML, release metadata/packaging, and export guards passed. Official wrapper JAR matches upstream checksum. Gradle reports deprecation warnings; not a warning-free build.
- Signing helper passed a disposable-key sign/verify/alignment test and refusal cases; disposable key/artifacts were removed. No production signing key exists.
- Bouncy Castle upgraded to 1.87 after advisory review; both historical flavor runtime graphs resolved all BC components to 1.87; the current reporting configuration is `releaseRuntimeClasspath`. A standalone RSA certificate generation/conversion/self-signature interoperability check passed. Device/ADB compatibility with the updated release artifacts still needs verification. See DEPENDENCIES.md for point-in-time advisory coverage and remaining native/license obligations.
- Export rejects existing/in-tree/missing destinations. Documentation local links and audited local identifiers checked. The checksum-pinned wrapper supplies Gradle; JDK and Android SDK remain operator prerequisites.

## Final owner workflow

1. Edit README.md in this project as desired.
2. Create a fresh source export with `./scripts/export-source.sh /absolute/new/destination`. Never use a destination inside this repository. Export excludes Git history, build outputs, downloaded runtime binaries, and the surrounding research workspace; the official Gradle wrapper JAR is included.
3. Inspect the exact export before publication. Configure a new repository with an intentional public author identity and GitHub destination. No repository/account name has been assumed here.
4. Prepare dependencies and repeat the documented checks if edits affect source/build behavior.
5. Commit/push only after explicit approval. Do NOT push the existing development repository history blindly. No original commits or history were rewritten or deleted.

## Gates before binary releases

- Gate 1 engineering materials now include packaged full/recursive notices, byte-identical Java bridge rebuild evidence, LGPL replacement tooling and frozen Frida/SDK source delivery. The separate-library OpenSSL/LGPL concern was resolved against reviewed linkage; see licenses/runtime/COMPATIBILITY.md. Ship the companion bundle with each APK release. Native injector full regeneration remains unexercised, not claimed tested.
- Inventory actual Gradle transitives and native library notices; review dependency vulnerabilities and version compatibility.
- Owner creates and backs up a durable signing key outside the repository; no production key has been generated. Follow RELEASE.md for local interactive signing and validate the actual release-signed builds before distribution.
- Enable private vulnerability reporting and require CI through GitHub branch rules once the repository exists. Standard public-repository hosted Linux runner compute is free; artifact/cache storage has separate allowances. This workflow uploads no artifacts and configures no caches.
- Preserve the unresolved successful-link callback diagnostic and limited tested topology; do not market this as audited or universally compatible.

Source publication and APK distribution are different decisions. Preparing source locally does not authorize publishing APKs or private captures.
