# Dependency review

## RC2 platform TLS decision — 2027-01-01

Removed the optional bundled Conscrypt dependency. Android API 30+ supplies libadb's platform TLS 1.3 fallback. This supersedes the 2.10.0 runtime graph below; retained Conscrypt/BoringSSL records are historical review evidence, not a current packaged-library claim. Frida's independent native components retain their own inventory.

Controlled observations: RC2 with 2.10.0 failed to show linking codes; RC1 and RC2 with only Conscrypt reverted showed codes. A provider-free diagnostic also showed codes with one request/response, after authenticated ADB and platform TLS handshake checks. The exact failure mechanism is unproven. The operator intentionally did not complete these diagnostic links; do not claim full RC2 linking or messaging verified. Both diagnostic sessions stopped cleanly.

## RC2 dependency maintenance — 2026-12-31

Published RC1 remains immutable. Development is now 1.0.0-rc2 (versionCode 2).

- JSON-java 20261213 is test-only; PR #6 merged after green CI.
- Annotation-jvm 1.11.0 is used only by the optional replacement-library compiler; PR #8 merged after scoped Java compilation. All four native ABIs rebuilt and the replacement AAR assembled successfully. Fixed the rebuild script to package the actual app/build/spake2-rebuilt/classes directory instead of an empty root classes directory. Runtime annotations remain 1.9.1 through libadb.
- Removed unused org.tukaani:xz rather than upgrading it in PR #5. No Java callers exist; the resolved universal runtime graph contains no XZ dependency. Root deployment still uses target-side XZ/Magisk BusyBox; Frida's separate native XZ components and notices are retained. Historical Java-XZ notice evidence below does not imply the library is still shipped.
- Updated Conscrypt to 2.10.0, with pinned BoringSSL source and refreshed notices recorded in scripts/runtime-notices.json. Upstream release notes identify a TLS session-resumption isolation fix; exploitability in this app has not been established. Tests, debug/release assembly and lint passed. An isolated Android 16 process loaded the new ARM64 native provider, initialized TLS 1.3 and completed authorized classic ADB plus a shell round trip through the actual AdbTransport. Existing app identity was used in-process, never exported. The signed installed app was not replaced and no account/pairing state changed. This does not establish a TLS handshake or full signed-RC2 relink; the classic ADB path need not use TLS. Libadb printed Stream closed during transport teardown after both success markers.
- AGP 9.5.3 requires Gradle 9.6.0 and fails against wrapper 8.13. PR #7 is deferred to issue #10; Dependabot ignores AGP major-only proposals until the coordinated migration.

Runtime report now resolves libadb 3.1.1, SPAKE2 2.2.1, BC 1.87, Conscrypt 2.10.0 and unchanged annotation/Kotlin transitives. No RC2 binary release or signed-device compatibility claim is made. Earlier sections document RC1's reviewed artifacts.

Reviewed 2026-12-30. This is a scoped license/provenance and known-advisory review, not a legal opinion, exhaustive SBOM, cryptographic audit or certification of security/stability. No downloaded artifact contents were executed. No APK was built or signed for this review, and no device was accessed. Attribution and license sources are in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

## Resolved release runtime graph

Historical evidence before packaging consolidation: the following Gradle 8.13 reporting tasks completed successfully, individually, from the project directory using JDK 17 and the configured Android SDK:

```sh
./build.sh :app:dependencies --configuration fullReleaseRuntimeClasspath --console=plain
./build.sh :app:dependencies --configuration vectorReleaseRuntimeClasspath --console=plain
```

Both historical configurations resolved the **same graph**. For the current universal APK, use `./build.sh :app:dependencies --configuration releaseRuntimeClasspath --console=plain`; the historical reports do not establish verification of that new configuration. The reports were rerun after the direct Bouncy Castle dependency changed from 1.81 to 1.87 during release preparation:

```text
com.github.MuntashirAkon:libadb-android:3.1.1
+-- androidx.annotation:annotation:1.9.1
|   +-- androidx.annotation:annotation-jvm:1.9.1
|       +-- org.jetbrains.kotlin:kotlin-stdlib:1.9.24
|           +-- org.jetbrains:annotations:13.0
+-- org.bouncycastle:bcprov-jdk15to18:1.81 -> 1.87
+-- com.github.MuntashirAkon.spake2-java:spake2-android:2.2.1
    +-- androidx.annotation:annotation:1.9.1 (same subtree)
org.bouncycastle:bcpkix-jdk15to18:1.87
+-- org.bouncycastle:bcutil-jdk15to18:1.87
    +-- org.bouncycastle:bcprov-jdk15to18:1.87
org.conscrypt:conscrypt-android:2.5.3
org.tukaani:xz:1.10
```

There are 11 distinct resolved Maven coordinates, including AndroidX's metadata coordinate and JVM variant. libxposed API is compile-only; JUnit and JSON-java are tests only and absent from these runtime reports. Native libraries and JavaScript assets are not completely represented by a Gradle graph. Build-plugin, wrapper-distribution and test transitive graphs were not audited here. A dependency report resolves metadata, not necessarily every binary artifact or the final APK's contents.

## License findings that affect distribution

- **libadb is not simply GPL-only.** Version 3.1.1's pinned COPYING says `GPL-3.0-or-later OR Apache-2.0`; library source headers confirm that alternative, with BSD-3-Clause on ADB-derived classes and MIT on PRNGFixes in addition. Its POM says only “Other”. The Apache alternative does not remove the separately licensed transitive native library. This review does not select a different license for the project or dependency.
- **The universal APK includes LGPL SPAKE2 code.** spake2-android 2.2.1's POM and source LICENSE specify LGPL-3.0; its JNI build includes spake2-c commit `0d15933e5ba3e662cb01245a7ac0dc9fca3eac31`. Native `sha512.c` carries LGPL-2.1-or-later; other compiled source/header portions carry ISC/MIT notices. Selecting the Vector target method does not remove bundled native code or its redistribution obligations.
- **Conscrypt's Apache label is not its complete native license.** The AAR identifies BoringSSL `49f0329110a1d93a5febc2bceceedc655d995420`, whose LICENSE includes historical OpenSSL/SSLeay, ISC and MIT terms. Upstream Conscrypt NOTICE additionally identifies Netty and Harmony portions. Full texts and compatibility review are required rather than assigning Apache-2.0 to the whole AAR.
- **Frida's wxWindows exception matters.** It permits binary object-code works under one's own terms; plain-LGPL relinking conclusions based solely on the name are inappropriate. It does not waive licenses of independent bundled components. Minified JavaScript/source redistribution and the precise bundle need separate consideration.
- **XZ for Java 1.10 is 0BSD.** It is not native XZ Utils, and unrelated XZ Utils advisories/licenses cannot be mapped to this Maven artifact merely by name.

## Locally inspected artifacts

POM license fields were read for every resolved runtime coordinate. The cached libadb, SPAKE2 and Conscrypt AAR ZIPs and nested `classes.jar` entries were inspected as data. Neither those three AARs nor their nested class JARs supplied standalone license/NOTICE files; upstream notices must not be assumed to survive packaging automatically.

| Cached artifact | SHA-256 | Observations |
| --- | --- | --- |
| libadb-android 3.1.1 AAR | `e6fcb495a20a507ca4a125afc9c554e838a84b3a15fbcc29f7deafd0f88bbb58` | Java library, no native `.so` entries. |
| spake2-android 2.2.1 AAR | `8798fb6c04b5d53a6307ed9481e9afe563227abd4e8b9e917c8514fa850071bb` | `libspake2.so` for arm64-v8a, armeabi-v7a, x86 and x86_64. |
| conscrypt-android 2.5.3 AAR | `551ae4e301c571760d1791e647db6ed1dcb10d34dcae7aa12b67f220f2ce98d1` | `libconscrypt_jni.so` for the same four ABIs; nested properties supply the BoringSSL commit above. |

The original cached BC 1.81 JARs, XZ 1.10, AndroidX annotation-jvm 1.9.1, Kotlin stdlib 1.9.24 and JetBrains annotations 13.0 were inspected for notice entries. AndroidX includes its Apache license; BC 1.81 embeds license strings in `org/bouncycastle/LICENSE.class` rather than a standalone license text. BC 1.87 POMs and pinned source LICENSE were reviewed after the update; its new JAR bytes and final packaged notices were **not** inspected in this review. None of these local hashes establishes reproducibility or independent upstream authenticity.

### Frida/Java bridge provenance

All four local runtime digests matched the values pinned in `scripts/prepare-dependencies.sh` and `app/src/main/assets/runtime-versions.json`:

| Input | SHA-256 |
| --- | --- |
| Frida inject 17.31.0 Android arm64 XZ | `f5ecdc62b4574628a6bf9e0a3c567ff4deb2077f6e427043c36753da79d9ca37` |
| Frida inject 17.31.0 Android x86_64 XZ | `66160c91b642f05370074f9737045bd1c9c03e36cf3ac143e744f1837329181e` |
| Official frida-tools 14.13.2 wheel | `98c43665a08702c2d100bd942ab0356602481f99767fe9fa398aa423f5814db6` |
| Extracted `frida_tools/bridges/java.js` | `b3e38898cfb44f0ceab6d6b6e03ac94620bcff3c7dfef73b0953bbc95ac0e4ee` |

The wheel member is byte-identical to `app/src/main/assets/java-bridge.js`. Its dist-info declares `LGPL-2.0-or-later WITH WxWindows-exception-3.1` and supplies only the tools COPYING. Python wheel dependencies are **not installed or bundled** by the preparation script; extracting one member does not imply redistribution of colorama, prompt-toolkit, pygments or websockets.

The [frida-tools 14.13.2 bridge lockfile](https://github.com/frida/frida-tools/blob/14.13.2/bridges/package-lock.json) resolves `frida-java-bridge` 7.0.13. The [npm version metadata](https://registry.npmjs.org/frida-java-bridge/7.0.13) identifies gitHead `6ab2a63e4b02ab881f11ea06632cebea4b1b435e`, matching version/license declarations in that commit's manifest. Its npm tarball SHA-512 integrity matches the pinned lockfile. The tarball supplies no separate LICENSE/COPYING file. This establishes a **specific source-build provenance candidate**, not a reproducible proof that the wheel used exactly that lockfile or that every polyfill/embedded component is accounted for. The [Rollup config](https://github.com/frida/frida-tools/blob/14.13.2/bridges/rollup.config.ts) includes a polyfill plugin; the lockfile's build/dev packages cannot all be assumed either present or absent in the final JavaScript without bundle-level analysis.

Frida 17.31.0 pins core and gum commits recorded in THIRD_PARTY_NOTICES. Gum's COPYING includes additional BSD notices missing from the three local top-level COPYING files. The compressed injectors were hashed but not run or unpacked into an exhaustive native SBOM; their exact embedded dependency versions remain unestablished.

## Known-advisory review

Queries used the trusted [OSV batch API](https://google.github.io/osv.dev/post-v1-querybatch/) at `https://api.osv.dev/v1/querybatch`, with `{package: {ecosystem: "Maven", name: "group:artifact"}, version: "resolved-version"}` for each of the 11 runtime coordinates, followed by full records from `https://api.osv.dev/v1/vulns/ID`. Exact PyPI queries for `frida` 17.31.0 and `frida-tools` 14.13.2 and npm `frida-java-bridge` 7.0.13 were also made. Results are point-in-time database matches, not a guarantee of no vulnerabilities.

### Original BC 1.81 findings and remediation

The original graph resolved all three BC modules to 1.81. OSV returned six advisory candidates. Release preparation first selected 1.85, then advanced to **1.87** after the main release verification reported an upstream duplicate-class packaging problem in the 1.85 jdk15to18 artifacts. The final two runtime reports confirm bcpkix, bcutil and bcprov all select 1.87, overriding libadb's 1.81 request. Reporting-task success is not build/runtime compatibility verification.

| Advisory / CVE | Original module | Database severity | Published fix relevant to this artifact line |
| --- | --- | --- | --- |
| [GHSA-574f-3g2m-x479](https://osv.dev/vulnerability/GHSA-574f-3g2m-x479) / CVE-2025-14813 | bcprov | Critical | 1.81.1 backport / 1.84 later line; OSV's exact query returns 1.81 while full record explicitly lists 1.81.0, a version-normalization ambiguity retained rather than treated as clearance. |
| [GHSA-9pwp-9qqc-pr26](https://osv.dev/vulnerability/GHSA-9pwp-9qqc-pr26) / CVE-2026-8763 | bcprov | Critical | 1.85 |
| [GHSA-c3fc-8qff-9hwx](https://osv.dev/vulnerability/GHSA-c3fc-8qff-9hwx) / CVE-2026-0636 | bcprov | Moderate | 1.81.1 on the 1.81 branch; 1.84 on the later branch |
| [GHSA-cggx-vw4r-j93f](https://osv.dev/vulnerability/GHSA-cggx-vw4r-j93f) / CVE-2026-12860 | bcprov | High | 1.85 |
| [GHSA-qp49-qgx5-5m26](https://osv.dev/vulnerability/GHSA-qp49-qgx5-5m26) / CVE-2026-13506 | bcprov | High | 1.85 |
| [GHSA-wg6q-6289-32hp](https://osv.dev/vulnerability/GHSA-wg6q-6289-32hp) / CVE-2026-5588 | bcpkix | Moderate | 1.84 |

Fresh exact-version OSV queries for bcprov/bcpkix/bcutil **1.87 each returned no advisory records** (the interim 1.85 queries had also returned none). The original queries for the other eight Maven coordinates also returned none; so did the two Frida PyPI queries and Java-bridge npm query. JitPack coordinates and native code can be poorly indexed: an empty response is not evidence of comprehensive coverage. In particular, PyPI Frida results do not audit Android injector internals, and Maven Conscrypt results do not constitute a BoringSSL commit-level/native advisory scan.

### Applicability to application code

[`AdbIdentity.java`](app/src/main/java/com/askingmeric/wearoslinkbridge/AdbIdentity.java) generates a local 2048-bit RSA identity, signs its locally constructed self-signed certificate with `SHA256withRSA` through an explicit BC provider, and converts that generated certificate. On reload it parses its own app-private identity file and validates key pairing with a platform-default Signature provider. The reviewed path does not directly invoke GOST mode, LDAP certificate lookup, PKIX name-constraint validation or composite verification, and does not explicitly select BC for the reload signature check. This is limited source-level triage, **not a proof that every affected function is unreachable through providers or dependencies**. No exploit attempt, adversarial input test, cryptographic weakness research or whole-program reachability analysis was performed. Upgrade/build/runtime compatibility verification remains separate from advisory matching.

## Binary distribution gates

Follow-up implementation supplies the notices, corresponding-source acquisition/assembly, and library recombination route below. This is an engineering compliance record, not legal certification. Before publishing the universal APK, deliver these materials alongside the exact artifact and retain the stated native-build validation limit:

1. Assemble full license and copyright/NOTICE texts for the **exact packaged** Java/native/assets content, including libadb's BSD/MIT portions, SPAKE2, Conscrypt/BoringSSL, Kotlin/AndroidX and BC. Inventory links alone are not the required notice delivery. Inspect final APK notice entries; upstream AARs do not supply them automatically.
2. Use the implemented LGPL source/recombination route for SPAKE2: NOTICE and full GNU texts are packaged; pinned library/native source, application build inputs, replacement AAR option and signing/install instructions are supplied through REBUILDING.md and the companion source script. Historical verification before packaging consolidation rebuilt all four ABIs and assembled both flavor replacements; this does not verify the universal build. The separate-library Conscrypt/BoringSSL compatibility assessment is in licenses/runtime/COMPATIBILITY.md; this is not a claim that the whole APK is mere aggregation or Apache-only.
3. For the universal APK, ship the preserved Frida root/SDK recursive sources plus conservative nested notices and FRIDA-SOURCE.md. Inventories pin 61 root paths (19 unique revisions) and 64 SDK paths (62 unique revisions). Native source assembly and source-builder preparation were exercised; full injector compilation was not. JAVA-BRIDGE.md and scripts/java-bridge-build.json establish byte-identical Java asset regeneration and exact rendered modules. A linker map/native byte match is optional assurance, not an invented license condition. Source distributions must be actually delivered, not only referenced by upstream URLs.
4. Repeat advisory checks close to publication; decide any further findings explicitly rather than interpreting “no records” as approval. Historical release preparation before packaging consolidation passed both flavors' debug/unsigned-release assembly, unit tests and lint with BC 1.87, plus a standalone RSA certificate generation/conversion/self-signature check using the resolved JARs. These checks do not replace final signed-APK device/ADB verification or exact packaged-notice review.

Source-only exports excluding downloaded runtime/dependency binaries avoid redistributing those artifacts, but still retain the project license, wrapper license and relevant notices. If binaries are added later, a source-only release decision does not clear their redistribution.
