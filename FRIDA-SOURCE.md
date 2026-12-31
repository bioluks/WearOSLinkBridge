# Frida native source and recombination

## What accompanies our APKs

The universal APK contains the unmodified upstream Frida 17.31.0 Android arm64 and x86_64 injectors, identified by the hashes in scripts/frida-compliance.json. Their upstream wxWindows exception is retained. Independently incorporated components retain their own terms: notices, copyright texts and conservative dependency coverage are under licenses/frida-bundle, including recursive submodule notices. Conservative coverage does not assert that every SDK component is linked into every injector.

A linker map or byte-identical native rebuild is not itself a license requirement. For copyleft components, corresponding source and a workable modification/recombination route are the substantive requirements. The accompanying archives preserve the pinned Frida source and all declared recursive gitlinks (61 paths / 19 unique repository revisions), plus SDK source and declared recursive gitlinks (64 paths / 62 unique revisions). Inventories include paths, exact revisions, archive URLs, and SHA-256. Build-only tools are included conservatively, not represented as APK runtime components.

The native injector build described below has NOT been run end-to-end in this preparation. Archive acquisition, hashes, safe source assembly, and SDK source preparation were exercised. Do not describe this as a reproducible or device-tested native rebuild. Release validation must record any additional source/build inputs discovered before distributing binaries.

## Obtain and assemble sources

Use Python 3.12 or later. From the bridge checkout:

```sh
python3 scripts/prepare-frida-source.py /new/path/frida-corresponding-source
python3 scripts/assemble-frida-source.py \
  /new/path/frida-corresponding-source/root/source-inventory.json /new/path/frida-build
python3 scripts/assemble-frida-source.py \
  /new/path/frida-corresponding-source/sdk/source-inventory.json /new/path/frida-sdk-build
python3 scripts/prepare-frida-native-rebuild.py \
  /new/path/frida-build /new/path/frida-sdk-build \
  /new/path/frida-corresponding-source/sdk/source-inventory.json
```

All destinations must be new. The last step copies preserved SDK trees into Frida's `deps/src` and makes one documented builder adaptation: use a `.wearlink-source-revision` marker instead of `git rev-parse FETCH_HEAD` for archive trees. This does not change the compiled libraries' algorithms or license terms. Original upstream build scripts are preserved in the archives; the adaptation script is supplied as source.

`collect-frida-source.py` is the maintainer tool used to discover and freeze gitlinks. It needs authenticated GitHub CLI metadata access. Recipients use prepare-frida-source.py's frozen URLs/hashes and do not need GitHub authentication to download public archives. A source release must actually include these archives with the APKs, not depend solely on upstream links remaining available.

## Regenerate native dependencies and injector

Upstream Frida 17.31.0's pinned `releng/env_android.py` requires **Android NDK r29** (different from the NDK used to rebuild SPAKE2). Install its host prerequisites: Python 3.12+, Node/npm for generated agents, C/C++ host compiler and build utilities, and the build toolchain required by the supplied releng configuration. Consult the preserved Frida README, releng/README and per-component build files for platform prerequisites. Use the SDK source trees to modify a bundled library before rebuilding.

For an Android arm64 build, from the assembled Frida root:

```sh
export ANDROID_NDK_ROOT=/your/sdk/ndk/r29-directory
export FRIDA_VERSION=17.31.0
python3 releng/deps.py build --bundle sdk --host android-arm64
./configure --host=android-arm64 -Dinject=enabled
make
```

The SDK builder writes `deps/sdk-android-arm64.tar.xz`; configure finds the local bundle before downloading a prebuilt SDK. Use `android-x86_64` in a separate newly assembled tree for x86_64. Frida may also need its host SDK/toolchain. Preserve any additional build inputs and their notices with the source distribution. Do not use `roll`/upload/publish commands. Do not claim this is an offline build: the preserved build system may acquire compiler/toolchain inputs.

Find the resulting `frida-inject` under the build tree; the pinned Meson target is defined in `subprojects/frida-core/inject/meson.build`. To use an interface-compatible rebuilt injector, XZ-compress it and replace only the matching source asset (`app/src/main/assets/injectors/arm64-v8a.xz` or `x86_64.xz`). Build with ./build.sh directly after replacing; prepare-dependencies.sh intentionally restores official hashes. Record the new hashes/source modifications and update notices when redistributing a modified build. Sign/install your rebuilt bridge with your own key as described in RELEASE.md/REBUILDING.md; no publisher private signing key is required.

The Java asset has a separately verified byte-identical source build and emitted-module inventory: see JAVA-BRIDGE.md.

## License scope

The bridge source remains Apache-2.0; Frida, LGPL libraries and other upstream components keep their terms. Provide required source, notices, and modification/debugging permissions with the distribution. See licenses/runtime/COMPATIBILITY.md for why the application-side Conscrypt/independent LGPL library combination is not automatically an incompatible OpenSSL-to-LGPL library link. This is an engineering compliance record, not a lawyer's opinion or a claim that future dependency changes are pre-cleared.
