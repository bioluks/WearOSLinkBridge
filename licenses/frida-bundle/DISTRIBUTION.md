# Frida distribution materials

These notices accompany Wear OS Link Bridge's unchanged Frida runtime assets. They do not change the licenses of Frida, its dependencies, or this application. This is a bounded, conservative inventory, not an exact binary SBOM or a legal opinion.

## Supplied artifacts

The Android assets come from [Frida 17.31.0's official release](https://github.com/frida/frida/releases/tag/17.31.0):

| Packaged asset | Upstream asset | SHA-256 of compressed asset |
| --- | --- | --- |
| `app/src/main/assets/injectors/arm64-v8a.xz` | `frida-inject-17.31.0-android-arm64.xz` | `f5ecdc62b4574628a6bf9e0a3c567ff4deb2077f6e427043c36753da79d9ca37` |
| `app/src/main/assets/injectors/x86_64.xz` | `frida-inject-17.31.0-android-x86_64.xz` | `66160c91b642f05370074f9737045bd1c9c03e36cf3ac143e744f1837329181e` |

The Java bridge is `frida_tools/bridges/java.js` from frida-tools 14.13.2, SHA-256 `b3e38898cfb44f0ceab6d6b6e03ac94620bcff3c7dfef73b0953bbc95ac0e4ee`. Its wheel SHA-256 is `98c43665a08702c2d100bd942ab0356602481f99767fe9fa398aa423f5814db6`. The separate `scripts/java-bridge-build.json` records a controlled byte-identical rebuild and the emitted modules. It supersedes the earlier candidate-only Java build discussion retained in `scripts/frida-compliance.json`.

## Pinned upstream sources

- [Frida 17.31.0](https://github.com/frida/frida/tree/17.31.0).
- [frida-core b9fcda74ace24d3b68a8841510f2f056cdc9f2bb](https://github.com/frida/frida-core/tree/b9fcda74ace24d3b68a8841510f2f056cdc9f2bb).
- [frida-gum 0041efde7cab741610a72338f98b39bd396901f4](https://github.com/frida/frida-gum/tree/0041efde7cab741610a72338f98b39bd396901f4).
- [releng c710aeeba3a6d4e00864acb354760f9ea2f7d991](https://github.com/frida/releng/tree/c710aeeba3a6d4e00864acb354760f9ea2f7d991), SDK `20261203`, bootstrap `20250801`.
- [frida-tools 14.13.2](https://github.com/frida/frida-tools/tree/14.13.2) and [frida-java-bridge 6ab2a63e4b02ab881f11ea06632cebea4b1b435e](https://github.com/frida/frida-java-bridge/tree/6ab2a63e4b02ab881f11ea06632cebea4b1b435e), npm version 7.0.13.

Archive URLs, digests and cache paths are recorded in `scripts/frida-compliance.json` and `evidence/sdk-source-archives.json`. Sources are cached under `.dependencies/compliance/frida`; source archives and executable binaries are deliberately not stored in this licenses directory. A GitHub source archive does **not** include Git submodules. A local cache or an upstream URL is not, on its own, a recipient-facing corresponding-source delivery arrangement.

## Notices and inclusion scope

`Frida-COPYING`, `Frida-core-COPYING`, `Frida-gum-COPYING`, and `Frida-tools-COPYING` preserve upstream license texts. Gum's COPYING also includes source-map/Closure Compiler and regenerator notices. `components/frida-core/SOURCE-HEADERS.txt` and `components/frida-gum/SOURCE-HEADERS.txt` preserve opening source copyright/license notices conservatively, excluding test/tool sources and Windows-only dbghelp/symsrv. They do not claim every listed file is compiled into either Android injector. Pinned Meson and runtime-generator inputs are retained in `evidence/`.

The SDK list in `evidence/releng-deps.toml` is intentionally broader than an injector's actual dependencies. `components/` includes SDK candidate notices, including tools and non-Android components. A GPL license for a build tool or a component's command-line utilities does not establish that the distributed injector contains that code. Conversely, Frida's license does not replace an independently included dependency's license. Per-file terms, build options and upstream exceptions must be considered together.

All 38 pinned SDK candidate archives were cached without executing downloaded code. `evidence/sdk-notice-files.json` records 162 archive-derived notice files, including nested vendor notices and resolved license symlinks. In particular, GLib's `COPYING` points to `LICENSES/LGPL-2.1-or-later.txt`; the referenced full text is supplied too. `components/frida/COPYING.LIB` supplies the incorporated GNU Library GPL version 2 text from pinned pkg-config's vendored GLib. SQLite's embedded disclaimer is retained in `components/sqlite/COPYRIGHT-DECLARATION.txt`; `PUBLIC-DOMAIN.txt` preserves its opening amalgamation header, not a separate grant. Git-submodule notices are supplied separately by the completed recursive inventories described below. Components whose only attribution is embedded within individual source files may need additional notices once inclusion is resolved; this collection does not assert exhaustive attribution for unknown nested source inputs.

For the Java bridge, the controlled build's rendered third-party packages are **frida-java-bridge 7.0.13**, **@frida/buffer 7.0.4**, **@frida/base64-js 2.0.3**, and **@frida/ieee754 2.0.2**. Exact scoped package notices are under `components/npm/@frida/`; unscoped originals are not substitutes. The other npm notices are conservative candidates, not claims of emitted inclusion. JavaScript remains source distribution even when minified: do not apply a native binary-object exception to it without an independent basis.

The complete declared Frida root Git-submodule traversal is additionally recorded in `evidence/root-recursive-notices.json`: 19 unique repository/commit archives and 22 full notice files, retained under `components/recursive/`. The SDK traversal is recorded in `evidence/sdk-recursive-notices.json`: 62 unique repository/commit archives and 170 full notice files under `components/recursive-sdk/`, including pinned Chromium Gitiles sources. Repeated submodule mounts share a repository/commit notice set. These traversals include language bindings, build tools and non-Android conservative candidates; they do not imply that every listed component is incorporated in the injectors. Both declared Git-submodule traversals completed; this is not a claim to have executed the native build or resolved every possible build-time network input.

## Required obligations versus optional assurance

Frida's wxWindows Library Licence 3.1 incorporates the GNU Library GPL and, in exception paragraph 2, permits use, copying, linking, modification and distribution of **binary object code versions** under one's own terms. Paragraph 3 limits that exception for added GPL/Library-GPL code. Read the exact supplied exception; it is not a blanket waiver for separately licensed SDK libraries.

Preserve and ship applicable copyright, permission, license and disclaimer notices. For Apache-licensed material preserve applicable NOTICE attribution and license terms as required. Honor independently included LGPL/GPL/MPL components' actual source and other conditions; do not infer that notices alone satisfy copyleft.

For example, LGPL 2.1 section 6(a) provides a route using complete corresponding library source, changes and the work using the library in a form permitting modification and relinking, together with applicable build utilities. Complete corresponding source and working regeneration/recombination instructions can establish such a route without reproducing the original build byte-for-byte. A bag of top-level archives is not equivalent to complete source/build inputs. Alternative routes must meet their own conditions (including an actually suitable shared-library mechanism where that route is used). Restrictions on reverse engineering for debugging library modifications must not defeat the LGPL permission.

**An exact linker map, an exact binary SBOM and a byte-identical native rebuild are not themselves requirements stated in the reviewed licenses.** They are optional assurance methods for establishing what is included and whether the delivered source/build route corresponds. An untested native build recipe must be described as untested, not as a demonstrated relink or successful rebuild. The Java byte match is useful provenance evidence, not a general legal requirement.

## Release condition

The machine-readable inventory deliberately leaves `legal_clearance` false: no automated record supplies legal certification. Do not conflate that with a requirement to obtain lawyer certification. The practical remaining native condition is delivery of any applicable complete source/recombination materials and all included third-party notices, or grounded evidence that a particular candidate is excluded or covered by a suitable upstream exception. The declared root and SDK Git-submodule sources and conservative notice inventories have been collected. Conditional practical closure therefore rests on supplying those materials to recipients with the source-acquisition/assembly and native build/recombination instructions, together with any required toolchain materials and component-specific conditions. The native regeneration/recombination route has not been built or exercised here: do not describe it as a demonstrated rebuild. Refer to the separate source-assembly/build guide for delivery and validation status. There is no independent release condition requiring a native linker map or byte-identical native build.
