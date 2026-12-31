# Runtime license compatibility

Reviewed 2026-12-30 for libadb-android 3.1.1, spake2-android 2.2.1 and Conscrypt 2.5.3 in both APK flavors. This is a source-and-license assessment, not a legal opinion, security review or permission from the copyright holders. Frida's separate component obligations are outside this assessment.

## Resolution

**The evidence does not establish the alleged historical OpenSSL/SSLeay versus LGPL-3.0 incompatibility in this application.** It establishes two different native libraries, used by application-side libadb code:

```text
Wear OS Link Bridge / libadb (Apache-2.0 alternative, plus BSD/MIT portions)
  +-- SPAKE2 Java interface -> libspake2.so (LGPL and ISC/MIT portions)
  +-- Conscrypt Java provider -> libconscrypt_jni.so -> BoringSSL
                                                   (OpenSSL AND SSLeay,
                                                    ISC/MIT portions)
```

The SPAKE2 Library does not link to or import Conscrypt/BoringSSL in the reviewed source/build configuration. Application-side code uses both. LGPL-3.0 §4 expressly permits conveying such a **Combined Work under terms of one's choice**, subject to its library-modification, notice, source/recombination or qualifying shared-library, and conditional installation-information requirements. The ordinary GPL incompatibility of historical OpenSSL is therefore not, by itself, a prohibition on this LGPL arrangement. This conclusion uses the existing LGPL additional permissions; it does not invent an OpenSSL exception or relicense BoringSSL as Apache-2.0/GPL.

**This is not a finding that the whole APK is a mere aggregate, nor that notices alone clear distribution.** The Java application actually uses the LGPL Library and must meet the Combined Work conditions. The publication question is fulfillment of those conditions and each component's own terms, not a requirement to prove that unrelated SSL code is absent from the APK. No dependency or application-behavior change is indicated by the compatibility concern reviewed here.

## Source and linkage evidence

The SPAKE2/libadb archives are the exact commits and SHA-256 values pinned by [`prepare-corresponding-source.sh`](../../scripts/prepare-corresponding-source.sh). The archive members below were inspected without building or executing their code. Conscrypt's upstream 2.5.3 source archive was inspected as well (SHA-256 `845afbd07d4fdcf03273bcc35e46833a0302cfe6794d6a3f93098095b0a5f1ff`). Its version-tag build files are evidence of upstream linkage, not a byte-for-byte reproducible-build claim.

| Evidence | What it establishes |
| --- | --- |
| SPAKE2 Java commit `7615ddd680b990e14513ebb66eac4cb0dbf82464`, [`android/src/main/cpp/CMakeLists.txt`](https://github.com/MuntashirAkon/spake2-java/blob/7615ddd680b990e14513ebb66eac4cb0dbf82464/android/src/main/cpp/CMakeLists.txt) | `add_library(spake2 SHARED ...)` contains only `spake2-c/sha512.c`, `spake2-c/spake2.c` and `spake2_jni.cpp`. There is no `target_link_libraries` dependency on `ssl`, `crypto` or Conscrypt. |
| Same commit, [`android/build.gradle`](https://github.com/MuntashirAkon/spake2-java/blob/7615ddd680b990e14513ebb66eac4cb0dbf82464/android/build.gradle), [`Spake2Context.java`](https://github.com/MuntashirAkon/spake2-java/blob/7615ddd680b990e14513ebb66eac4cb0dbf82464/android/src/main/java/io/github/muntashirakon/crypto/spake2/Spake2Context.java) and [`spake2_jni.cpp`](https://github.com/MuntashirAkon/spake2-java/blob/7615ddd680b990e14513ebb66eac4cb0dbf82464/android/src/main/cpp/spake2_jni.cpp) | Production Java dependency is AndroidX annotations; the wrapper loads `spake2`. JNI includes standard/JNI headers and `spake2/spake2.h`, not Conscrypt/OpenSSL APIs. |
| SPAKE2 C commit `0d15933e5ba3e662cb01245a7ac0dc9fca3eac31`, [`spake2.c`](https://github.com/MuntashirAkon/spake2-c/blob/0d15933e5ba3e662cb01245a7ac0dc9fca3eac31/spake2.c), [`sha512.c`](https://github.com/MuntashirAkon/spake2-c/blob/0d15933e5ba3e662cb01245a7ac0dc9fca3eac31/sha512.c), `ed25519.h`, `curve25519_32.h` and public headers | Production includes resolve to the supplied SPAKE2/local headers and standard platform headers. Reviewed file notices are ISC/MIT and LGPL-2.1-or-later; this is not incorporation of the historical OpenSSL/SSLeay license merely because some code originated at Google or resembles code found in BoringSSL. |
| Conscrypt 2.5.3, [`android/CMakeLists.txt`](https://github.com/google/conscrypt/blob/2.5.3/android/CMakeLists.txt) and [`android/build.gradle`](https://github.com/google/conscrypt/blob/2.5.3/android/build.gradle) | `conscrypt_jni` links Android `log`, BoringSSL `ssl` and `crypto`, adding the BoringSSL source directory through `BORINGSSL_HOME`. It does not add/link SPAKE2. The Gradle native target is `conscrypt_jni`. |
| Conscrypt [`NativeCryptoJni.java`](https://github.com/google/conscrypt/blob/2.5.3/android/src/main/java/org/conscrypt/NativeCryptoJni.java) | Its app-distribution Java loader loads `conscrypt_jni` independently of SPAKE2's loader. |
| libadb commit `c849886ebc6d48e7b46d967e78a6bb65c90c3b74`, [`libadb/build.gradle`](https://github.com/MuntashirAkon/libadb-android/blob/c849886ebc6d48e7b46d967e78a6bb65c90c3b74/libadb/build.gradle), [`SslUtils.java`](https://github.com/MuntashirAkon/libadb-android/blob/c849886ebc6d48e7b46d967e78a6bb65c90c3b74/libadb/src/main/java/io/github/muntashirakon/adb/SslUtils.java), [`PairingConnectionCtx.java`](https://github.com/MuntashirAkon/libadb-android/blob/c849886ebc6d48e7b46d967e78a6bb65c90c3b74/libadb/src/main/java/io/github/muntashirakon/adb/PairingConnectionCtx.java), [`PairingAuthCtx.java`](https://github.com/MuntashirAkon/libadb-android/blob/c849886ebc6d48e7b46d967e78a6bb65c90c3b74/libadb/src/main/java/io/github/muntashirakon/adb/PairingAuthCtx.java) | libadb depends on the SPAKE2 wrapper. It also deliberately loads the optional `org.conscrypt.OpenSSLProvider` reflectively when available and invokes Conscrypt's exporter API. Application-side code passes the resulting bytes into the SPAKE2 interface. There is an application-level interaction, but no corresponding native library-to-library linkage. Reflection is not a license exemption. |
| Project [`app/build.gradle`](../../app/build.gradle) and earlier artifact observations in [`DEPENDENCIES.md`](../../DEPENDENCIES.md#locally-inspected-artifacts) | Both flavors declare libadb and Conscrypt. The inspected upstream AARs contain `libspake2.so` and `libconscrypt_jni.so` respectively, and libadb's AAR has no native library. The Conscrypt artifact properties identify BoringSSL commit `49f0329110a1d93a5febc2bceceedc655d995420`. |

These are concrete upstream source/build and recorded artifact observations, not a new final-APK ELF dependency audit. They are sufficient to identify the relevant licensing arrangement without requiring a linker map or byte-identical rebuild. A changed dependency/build configuration would require reassessment.

## What the official licenses actually say

### Historical OpenSSL is not automatically GPLv3-compatible

The [exact BoringSSL LICENSE](https://github.com/google/boringssl/blob/49f0329110a1d93a5febc2bceceedc655d995420/LICENSE), preserved in [`boringssl/LICENSE`](boringssl/LICENSE), says both historical OpenSSL and Original SSLeay conditions apply. OpenSSL clauses 3 and 6 require advertising/redistribution acknowledgments; clauses 4 and 5 constrain endorsement/product names. SSLeay clause 3 requires an advertising acknowledgment, and its final paragraph says its public distribution terms cannot simply be replaced, including by the GNU Public Licence. New ISC and fiat MIT portions do not replace the older portions' terms. OpenSSL 3.0's later move to Apache-2.0 does not retroactively change this pinned BoringSSL revision.

The FSF's official [license list, OpenSSL entry](https://www.gnu.org/licenses/license-list.html#OpenSSL), expressly classifies this conjunction as incompatible with the GNU GPL and points to its advertising clause. This assessment does **not** contradict that classification.

[GPLv3 §7](https://www.gnu.org/licenses/gpl-3.0.html#section7) distinguishes two things:

- **Additional permissions**, granted by those entitled to grant them, make exceptions to GPL conditions. A distributor cannot grant an exception covering someone else's copyright without authority.
- Certain **additional non-permissive terms** are allowed: reasonable legal notices/attribution in the material or Appropriate Legal Notices (§7(b)), origin/misrepresentation protections (§7(c)), limits on publicity use of licensors' names (§7(d)), and withholding trademark rights (§7(e)), among others. This is not an unrestricted authorization for acknowledgment requirements in all advertising. Other non-permissive terms remain further restrictions. The removal rule is not authority to strip conditions from separately licensed OpenSSL code that never granted that permission.

Consequently, saying “GPLv3 allows attribution and name restrictions, so all old OpenSSL terms are compatible” is unsound. The FSF [GPL FAQ, GPL-incompatible libraries](https://www.gnu.org/licenses/gpl-faq.html#GPLIncompatibleLibs), explains the need for an authorized linking permission when a GPL program uses an incompatible library outside the system-library exception. No such new permission is claimed here, and bundled Conscrypt is not treated as an exempt system library simply because Android also has a platform TLS provider.

### LGPLv3 already supplies the relevant additional permission

[LGPLv3 §0](https://www.gnu.org/licenses/lgpl-3.0.html#section0) distinguishes the Library, the Application using its interface, and their Combined Work. [LGPLv3 §4](https://www.gnu.org/licenses/lgpl-3.0.html#section4) permits conveying the Combined Work “under terms of your choice” subject to its enumerated conditions. The library portions remain LGPL; the application and separately licensed libraries do not all become plain-GPL code through use of the interface. The FSF's [License Compatibility and Relicensing](https://www.gnu.org/licenses/license-compatibility.html) explains that LGPLv3 is GPLv3 plus extra permissions. Removing those permissions to treat this as ordinary GPLv3 would change the analysis; this distribution relies on them instead.

SPAKE2's [`LICENSE`](spake2-java/LICENSE) supplies LGPLv3. Its native [`sha512.c` notice](spake2-native/headers/sha512.c.txt) expressly permits LGPL-2.1 **or any later version**, so an LGPLv3 route is available for that portion too; preserve the original notices and applicable texts. There is no identified old-OpenSSL component inside the reviewed SPAKE2 build to trigger a separate incompatible-license merger within the Library.

The historical OpenSSL/SSLeay terms on the application-side TLS component do not on their face prohibit modifying/relinking the separate LGPL SPAKE2 Library or reverse engineering to debug those modifications. Their own notices, acknowledgments, advertising and name conditions nevertheless remain enforceable conditions of the TLS component's redistribution; do not call the whole APK Apache-2.0-only.

### libadb's Apache alternative is real, not a POM inference

The pinned upstream [`COPYING`](https://github.com/MuntashirAkon/libadb-android/blob/c849886ebc6d48e7b46d967e78a6bb65c90c3b74/COPYING) expressly offers **GPL-3.0-or-later OR Apache-2.0**. Production `SslUtils`, `PairingConnectionCtx` and `PairingAuthCtx` headers confirm that alternative. BSD-derived ADB classes use `BSD-3-Clause AND (GPL-3.0-or-later OR Apache-2.0)`; `PRNGFixes` uses `MIT AND (GPL-3.0-or-later OR Apache-2.0)`.

This distribution uses the **Apache-2.0 alternative for the dual-licensed libadb material**, as already recorded in [`runtime-notices.json`](../../scripts/runtime-notices.json). BSD/MIT conditions remain additional obligations. The separate LGPL SPAKE2 dependency remains LGPL. This is a choice expressly offered by libadb's copyright holders, not a change to the project's license or an invented exception. Choosing libadb's GPL alternative instead would require a fresh analysis of its application-side linkage to historical OpenSSL.

## Aggregation, compliance and the remaining decision

[GPLv3 §5](https://www.gnu.org/licenses/gpl-3.0.html#section5) excludes genuine aggregates of separate independent works from automatic copyleft extension. A common APK/container alone proves neither aggregation nor a single derivative library. Here the actual interface use makes the app/SPAKE2 relationship a Combined Work; the safe basis is **LGPLv3 §4 compliance**, not “different `.so` names” or “same APK means every license must be GPL-compatible.”

For publication, retain and deliver the full component notices and satisfy LGPLv3 §4(a)–(c); preserve permission to modify the Library and reverse engineer for debugging those modifications. Use §4(d)(0)'s exact library source plus suitable Corresponding Application Code/build inputs and a usable recombination route, or substantiate §4(d)(1)'s genuinely replacement-compatible mechanism. An APK-embedded `.so` alone does not substantiate §4(d)(1). Provide installation information only to the extent §4(e)/GPLv3 §6 requires it. See [`REBUILDING.md`](../../REBUILDING.md) for this project's source/recombination route. This assessment does not certify completion or operation of that route, final packaged-notice delivery, installation rights, or advertising compliance.

**No actual incompatible linkage requiring a code fix was found in the reviewed arrangement.** If a future change moves historical-OpenSSL code/dependency into the LGPL Library itself, or substitutes a plain-GPL-only application component using Conscrypt without applicable permission, the narrow remedies are to restore the present library/application separation where legally sufficient, remove/replace that incompatible dependency, or obtain an explicit exception from all relevant copyright holders. Adding acknowledgments alone would not fix such a real incompatibility. None of those hypothetical code changes is needed to resolve the blanket concern assessed here.

Official GNU pages timed out on direct retrieval during this review; the cited FSF explanations were available through indexed excerpts, and the relevant GPLv3/LGPLv3 provisions were read in the verbatim upstream copies retained locally. This is a bounded, evidence-grounded compatibility conclusion, not lawyer clearance for either APK or a waiver of any distribution obligation.
