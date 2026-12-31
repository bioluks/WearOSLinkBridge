# Java bridge source and rebuild

The shipped `java-bridge.js` is extracted from the official frida-tools 14.13.2 wheel. Its SHA-256 is `b3e38898cfb44f0ceab6d6b6e03ac94620bcff3c7dfef73b0953bbc95ac0e4ee`.

A controlled rebuild from the pinned frida-tools 14.13.2 Git source archive and its frozen `bridges/package-lock.json` produced exactly the same bytes. This verifies the source relationship rather than only inferring it from a package version.

## Repeat the build

Use Node.js 26.12.1 and npm 11.20.0, then run:

```sh
./scripts/rebuild-java-bridge.sh
```

The script verifies the source archive checksum, installs the lockfile with lifecycle scripts disabled (`npm ci --ignore-scripts`), and executes the upstream Rollup configuration with an added reporting-only inventory plugin. It checks the output digest before retaining the rebuilt asset in `.dependencies/compliance/frida/java-rebuilt.js`. It does not silently change the shipped asset.

The upstream TypeScript plugin emits declaration warnings under this toolchain; the output still exactly matches the pinned official Java asset. Other bridge builds are not needed.

`scripts/java-bridge-build.json` records the toolchain, lock/output hashes and module inventory. Included modules are frida-java-bridge 7.0.13, @frida/buffer 7.0.4, @frida/base64-js 2.0.3 and @frida/ieee754 2.0.2. Their license/copyright files are in `licenses/frida-bundle/`; exact source URLs and digests are recorded in `scripts/frida-compliance.json`.

The companion distribution should include the pinned frida-tools source/build lockfile and frida-java-bridge sources from `.dependencies/compliance/frida`. Keep their upstream licenses. Compiler/build-only dependencies are not automatically runtime components; the emitted inventory distinguishes included modules from build tools. This Java evidence does not by itself resolve native Frida injector source or notice obligations.
