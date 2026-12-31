# Rebuilding with a modified LGPL library

The bridge's original code remains Apache-2.0. The universal APK uses the LGPL-3.0 SPAKE2 library through libadb. You may modify that library and reverse engineer library-using portions to debug those modifications. No project policy restricts those rights. See the packaged license/notice texts for exact terms.

## Corresponding source

The release companion source bundle must accompany the APK distribution, not merely point to a moving upstream branch. Run `./scripts/bundle-release-source.sh NEW_DIRECTORY` to prepare the application sources/build tools plus checksum-pinned source archives:

- spake2-java tag 2.2.1: commit `7615ddd680b990e14513ebb66eac4cb0dbf82464`.
- Its native spake2-c submodule: `0d15933e5ba3e662cb01245a7ac0dc9fca3eac31`.
- libadb-android 3.1.1: `c849886ebc6d48e7b46d967e78a6bb65c90c3b74`.

The library's bundled SHA512 implementation retains LGPL-2.1-or-later terms; other source-file notices also remain applicable. Source archives are upstream code, not relicensed under the bridge's Apache license. Download checksums are in `scripts/prepare-corresponding-source.sh`.

## Build or replace SPAKE2

Install the JDK/SDK prerequisites from CONTRIBUTING.md plus Android NDK `28.2.13676358` and CMake `3.22.1` through SDK Manager. Extract the source archives into a working directory outside the checkout, and populate the native submodule:

```sh
mkdir -p /your/work/sources
cd /your/work/sources
tar -xzf /path/to/companion/corresponding-source/spake2-java.tar.gz
tar -xzf /path/to/companion/corresponding-source/spake2-c.tar.gz
cp -R spake2-c-0d15933e5ba3e662cb01245a7ac0dc9fca3eac31/. \
  spake2-java-7615ddd680b990e14513ebb66eac4cb0dbf82464/android/src/main/cpp/spake2-c/
```

Review or modify the library source. From the bridge checkout:

```sh
./scripts/prepare-dependencies.sh
./scripts/rebuild-spake2.sh /your/work/sources/spake2-java-7615ddd680b990e14513ebb66eac4cb0dbf82464
./build.sh -Pspake2Aar="$PWD/build/spake2-rebuilt/spake2-rebuilt.aar" \
  assembleRelease
```

The override excludes the upstream SPAKE2 AAR and substitutes the local one, retaining the other libadb dependencies. It is also usable with another interface-compatible AAR built using your own tools. These instructions provide a recombination route, not a claim of byte-identical reproduction of JitPack's original binaries.

## Sign and install your build

Follow RELEASE.md to generate your own key and sign your modified APK. The publisher's private signing key is not required or supplied. Android does not normally allow replacing a package with one signed by a different key: stop the bridge, uninstall only the old bridge package if necessary, and install your own signed build. This removes bridge-local settings and its ADB identity; reconfigure/re-authorize it and re-enable its Vector scopes as needed. Restart scoped Services/WhatsApp so loaded module signatures match the installed module.

Do not uninstall/reset WhatsApp, microG/Services, Wear OS, or the watch to replace the bridge. Preserve existing account/watch pairing. Do not assume installation will migrate bridge-local state across a signing-key change.

## Scope of this bundle

This route addresses rebuilding/recombining the LGPL library used by the bridge. For Frida's separately supplied recursive native sources/notices and verified Java rebuild, see FRIDA-SOURCE.md and JAVA-BRIDGE.md. The reviewed separate-library license arrangement is documented in licenses/runtime/COMPATIBILITY.md. Native injector regeneration has not been exercised end-to-end. Consult THIRD_PARTY_NOTICES.md and the generated compliance manifests before distributing APKs. No production APK distribution is authorized by running this script.
