# Third-party components

Apache-2.0 covers original Wear OS Link Bridge code only. Upstream code and binaries retain their own terms. This is a sourced attribution inventory, **not legal clearance or a complete binary notice bundle**. See [DEPENDENCIES.md](DEPENDENCIES.md) for the resolved runtime graph, artifact observations, advisory results and outstanding distribution gates (reviewed 2026-12-30).

## Gradle runtime dependencies — universal APK

| Coordinate / version | License and specific source |
| --- | --- |
| `com.github.MuntashirAkon:libadb-android:3.1.1` | **GPL-3.0-or-later OR Apache-2.0**, plus file-specific BSD-3-Clause and MIT obligations. The pinned [COPYING](https://github.com/MuntashirAkon/libadb-android/blob/3.1.1/COPYING) states the alternatives; its [POM](https://jitpack.io/com/github/MuntashirAkon/libadb-android/3.1.1/libadb-android-3.1.1.pom) merely says “Other” and is not the license determination. |
| `com.github.MuntashirAkon.spake2-java:spake2-android:2.2.1` | **LGPL-3.0**: pinned [LICENSE](https://github.com/MuntashirAkon/spake2-java/blob/2.2.1/LICENSE), [Java wrapper copyright](https://github.com/MuntashirAkon/spake2-java/blob/2.2.1/android/src/main/java/io/github/muntashirakon/crypto/spake2/Spake2Context.java). Includes native code with additional notices below. This transitive dependency is included in the universal APK; both historical flavor runtime graphs contained it. |
| `org.bouncycastle:bcpkix-jdk15to18:1.87`, `bcutil-jdk15to18:1.87`, `bcprov-jdk15to18:1.87` | MIT / Bouncy Castle Licence; Copyright (c) 2000–2026 The Legion of the Bouncy Castle Inc. Preserve copyright, permission and warranty text in the pinned [1.87 license](https://github.com/bcgit/bc-java/blob/r1rv87/LICENSE.html). The direct version was updated from 1.81 after advisory review; all three resolve to 1.87. |
| `org.conscrypt:conscrypt-android:2.5.3` | Apache-2.0, [LICENSE](https://github.com/google/conscrypt/blob/2.5.3/LICENSE) and [NOTICE](https://github.com/google/conscrypt/blob/2.5.3/NOTICE); includes BoringSSL native code with separate notices below. |
| `org.tukaani:xz:1.10` | **0BSD**, not the license of the unrelated native XZ Utils project: pinned [COPYING](https://github.com/tukaani-project/xz-java/blob/v1.10/COPYING) and [POM](https://repo.maven.apache.org/maven2/org/tukaani/xz/1.10/xz-1.10.pom). Copyright (C) The XZ for Java authors and contributors. |
| `androidx.annotation:annotation:1.9.1`, `annotation-jvm:1.9.1` | Apache-2.0: pinned [annotation POM](https://dl.google.com/dl/android/maven2/androidx/annotation/annotation/1.9.1/annotation-1.9.1.pom), [JVM POM](https://dl.google.com/dl/android/maven2/androidx/annotation/annotation-jvm/1.9.1/annotation-jvm-1.9.1.pom); the JVM JAR contains `META-INF/androidx/annotation/annotation/LICENSE.txt`. |
| `org.jetbrains.kotlin:kotlin-stdlib:1.9.24` | Apache-2.0: pinned [POM](https://repo.maven.apache.org/maven2/org/jetbrains/kotlin/kotlin-stdlib/1.9.24/kotlin-stdlib-1.9.24.pom). |
| `org.jetbrains:annotations:13.0` | Apache-2.0: pinned [POM](https://repo.maven.apache.org/maven2/org/jetbrains/annotations/13.0/annotations-13.0.pom). |

### libadb and native SPAKE2 attribution

libadb's Apache alternative does not erase other licenses. Its [AdbConnection.java](https://github.com/MuntashirAkon/libadb-android/blob/3.1.1/libadb/src/main/java/io/github/muntashirakon/adb/AdbConnection.java), AdbProtocol, AdbStream and AdbAuthenticationFailedException carry `BSD-3-Clause AND (GPL-3.0-or-later OR Apache-2.0)`; ADB-derived code credits Copyright 2013 Cameron Gutman. [PRNGFixes.java](https://github.com/MuntashirAkon/libadb-android/blob/3.1.1/libadb/src/main/java/io/github/muntashirakon/adb/PRNGFixes.java) carries `MIT AND (GPL-3.0-or-later OR Apache-2.0)` and Copyright 2013 Google Inc. Preserve the applicable upstream [license texts](https://github.com/MuntashirAkon/libadb-android/tree/3.1.1/LICENSES), actual copyright notices and disclaimers. No upstream license alternative is selected or changed by this document.

The SPAKE2 Java wrapper credits Copyright (C) 2021 Muntashir Al-Islam. Its native build [CMakeLists.txt](https://github.com/MuntashirAkon/spake2-java/blob/2.2.1/android/src/main/cpp/CMakeLists.txt) compiles `spake2.c`, `sha512.c` and JNI code from the [pinned `spake2-c` submodule](https://github.com/MuntashirAkon/spake2-c/tree/0d15933e5ba3e662cb01245a7ac0dc9fca3eac31). Additional source notices include:

- [`sha512.c`](https://github.com/MuntashirAkon/spake2-c/blob/0d15933e5ba3e662cb01245a7ac0dc9fca3eac31/sha512.c): LGPL-2.1-or-later; Copyright (C) 2007–2015 Free Software Foundation, Inc.; Copyright (C) 2021 Muntashir Al-Islam.
- [`spake2.c`](https://github.com/MuntashirAkon/spake2-c/blob/0d15933e5ba3e662cb01245a7ac0dc9fca3eac31/spake2.c) and [`ed25519.h`](https://github.com/MuntashirAkon/spake2-c/blob/0d15933e5ba3e662cb01245a7ac0dc9fca3eac31/ed25519.h): ISC-style permission, copyright and disclaimer; Google Inc. (2020), with Muntashir Al-Islam (2021) additionally credited in `spake2.c`. `ed25519.h` identifies portions from public-domain SUPERCOP ref10.
- [`curve25519_32.h`](https://github.com/MuntashirAkon/spake2-c/blob/0d15933e5ba3e662cb01245a7ac0dc9fca3eac31/curve25519_32.h): MIT; Copyright (c) 2015–2020 the fiat-crypto authors.

LGPL-3.0 §4 requires prominent library-use notice, GNU GPL and LGPL texts, permission for modification/reverse engineering to debug library changes, and either suitable source/application code for recombination or a qualifying shared-library mechanism; installation information is conditional under §4(e). Merely shipping a `.so` inside an APK does **not establish** that the shared-library option is satisfied. Exact corresponding source, native inputs and a workable replacement/rebuild/install route remain binary-distribution gates for the **universal APK**. These requirements do not by themselves relicense original application source under the GPL.

### Conscrypt native attribution

Conscrypt's upstream NOTICE credits **Copyright 2016 The Android Open Source Project**, and identifies modified portions of **Netty** and **Apache Harmony**, both Apache-2.0. Preserve their [upstream license files](https://github.com/google/conscrypt/tree/2.5.3/licenses) and the full NOTICE in a binary distribution.

The inspected 2.5.3 AAR's `classes.jar!/org/conscrypt/conscrypt.properties` identifies BoringSSL commit `49f0329110a1d93a5febc2bceceedc655d995420`. Its [exact LICENSE](https://github.com/google/boringssl/blob/49f0329110a1d93a5febc2bceceedc655d995420/LICENSE) includes the historical **OpenSSL AND Original SSLeay** terms, ISC for new Google code, and MIT for compiled fiat-crypto portions. These are not all Apache-2.0. Preserve the full applicable native license/acknowledgment bundle; in particular:

> This product includes software developed by the OpenSSL Project for use in the OpenSSL Toolkit (http://www.openssl.org/)
>
> This product includes cryptographic software written by Eric Young (eay@cryptsoft.com).

The upstream license also contains Tim Hudson attribution and advertising/name conditions; these excerpts are not a substitute for its complete text. Native-component legal compatibility and complete notice assembly remain gates, including interaction with LGPL obligations elsewhere in the APK.

## Downloaded Frida runtime and Java bridge

| Component | Pinned provenance | License / notices |
| --- | --- | --- |
| Frida inject, Android arm64 and x86_64; universal APK assets | [Frida 17.31.0 release](https://github.com/frida/frida/releases/tag/17.31.0); exact local asset digests match `runtime-versions.json` | wxWindows Library Licence 3.1 / LGPL-2.0-or-later with exception: local `licenses/Frida-COPYING` and `licenses/Frida-core-COPYING`. Additional component notices still required. |
| Bundled Java bridge; shared main asset | `frida_tools/bridges/java.js` extracted from official [frida-tools 14.13.2 wheel](https://pypi.org/project/frida-tools/14.13.2/); byte-identical to the local asset | Wheel metadata: `LGPL-2.0-or-later WITH WxWindows-exception-3.1`; local `licenses/Frida-tools-COPYING`. The pinned [bridge lockfile](https://github.com/frida/frida-tools/blob/14.13.2/bridges/package-lock.json) resolves `frida-java-bridge` **7.0.13**, whose [manifest at npm's gitHead](https://github.com/frida-packages/frida-java-bridge/blob/6ab2a63e4b02ab881f11ea06632cebea4b1b435e/package.json) declares `LGPL-2.0 WITH WxWindows-exception-3.1`. This is source-build provenance, not an independently reproduced wheel build. |

The preparation script pins official URLs, archive digests and the extracted bridge digest. It extracts data without installing or executing downloaded code. Source exports exclude downloaded runtime files; the universal APK embeds both injectors and the Java bridge from main assets.

The wxWindows exception explicitly permits use, copying, linking, modification and distribution under one's own terms of **binary object-code works based on the library**. Do not treat it as plain LGPL without the exception, or claim blanket relinking obligations solely from its top-level label. It also does not grant a blanket exemption for unrelated bundled components or establish the terms for redistributing minified JavaScript source. Exact Java-bridge source availability and incorporated bundle notices still need review.

Frida 17.31.0 [pins](https://github.com/frida/frida/tree/17.31.0/subprojects) core `b9fcda74ace24d3b68a8841510f2f056cdc9f2bb` and gum `0041efde7cab741610a72338f98b39bd396901f4`. The pinned [gum COPYING](https://github.com/frida/frida-gum/blob/0041efde7cab741610a72338f98b39bd396901f4/COPYING) also contains Mozilla/source-map and Closure Compiler BSD-3-Clause notices, and Facebook/regenerator BSD notices. Those are not covered by the three local top-level COPYING files alone. Exact release-binary bundled/native dependency inventory and corresponding applicable notices/source obligations remain an APK distribution gate.

## Compile-only, tests and source tooling

| Component | Scope | License source |
| --- | --- | --- |
| `io.github.libxposed:api:102.0.0` | Compile-only; absent from the APK runtime graph | Apache-2.0, official [POM](https://repo.maven.apache.org/maven2/io/github/libxposed/api/102.0.0/api-102.0.0.pom). The obsolete locally assembled API JAR is not a publishable upstream artifact. |
| `junit:junit:4.13.2` | Tests only | EPL-1.0, pinned [POM](https://repo.maven.apache.org/maven2/junit/junit/4.13.2/junit-4.13.2.pom). |
| `org.json:json:20240303` | Tests only | Public Domain declaration, pinned [POM](https://repo.maven.apache.org/maven2/org/json/json/20240303/json-20240303.pom); do not assume older JSON.org licensing applies to this version. |
| Gradle wrapper 8.13, `gradlew`, `gradlew.bat`, `gradle-wrapper.jar` | Source distribution/build bootstrap, not APK runtime | Apache-2.0; original script copyright headers retained. [`licenses/Gradle-wrapper-LICENSE`](licenses/Gradle-wrapper-LICENSE) is copied verbatim from the wrapper JAR's `META-INF/LICENSE`. No separate NOTICE entry was present in that JAR. [Official release source](https://github.com/gradle/gradle/tree/v8.13.0). Downloaded Gradle distribution/dependencies have their own notices; this is not their full inventory. |

## Distribution status

Full collected license/NOTICE texts and source-header attributions are now under `licenses/runtime/` and `licenses/frida-bundle/`, with source URLs and SHA-256 in `scripts/runtime-notices.json` and `scripts/frida-compliance.json`. The universal APK packages these at `assets/third-party/`, together with the prominent project NOTICE and REBUILDING.md. The manifests distinguish exact evidence from conservative candidate components.

The LGPL source/recombination tooling is implemented: pinned source archives, `scripts/rebuild-spake2.sh`, and the `-Pspake2Aar` substitution. Historical verification before packaging consolidation rebuilt all four native ABIs and assembled both release variants with the replacement AAR; this does not verify the universal build. Ship a companion source bundle with APK releases; do not interpret this as byte-identical reproduction of upstream artifacts.

Follow-up resolved the blanket OpenSSL/LGPL concern against actual separate-library linkage (see `licenses/runtime/COMPATIBILITY.md`), reproduced the Java bridge byte-for-byte with an emitted module inventory (JAVA-BRIDGE.md), and preserved declared recursive Frida/SDK sources and notices (FRIDA-SOURCE.md). Exact linker maps and byte-identical native builds are not themselves license conditions. The native regeneration recipe remains unexercised end-to-end; source acquisition, assembly and source-builder preparation were verified. Deliver the companion source materials and notices with distributed APKs; these engineering records are not legal certification.

The implemented distribution route is the source/recombination option: include packaged notices and the generated companion source bundle, retain upstream terms, and permit library modification/debugging. Review the [release conditions](DEPENDENCIES.md#binary-distribution-gates) against the exact artifacts. Do not publish APKs alone or represent native rebuild validation as completed when it has not been run. New dependencies or build changes require renewed review.

No WhatsApp, Google Services, Wear OS, Vector, or microG application binaries are supplied by this project. Their names describe interoperability targets, not affiliation or permission to redistribute them.
