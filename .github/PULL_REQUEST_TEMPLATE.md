## Change and motivation

Describe the user-visible problem, the change, and relevant issue references.

## Verification

List the exact checks run and their outcomes, or clearly state what was not tested.
Separate build/unit-test results from authorized device observations and operator-confirmed linking/messaging. Do not claim broader compatibility than the evidence supports.

- [ ] Universal APK checks (`testDebugUnitTest`, `assembleDebug`, `assembleRelease`, `lintDebug`, `lintRelease`) were considered.
- [ ] Shell and JavaScript changes were syntax-checked where applicable.
- [ ] No tokens, linking codes, ADB identities, account data, raw logs/captures, signing keys, generated APKs, or downloaded binaries are included.
- [ ] Privacy, caller authentication, bounded cleanup, and third-party licensing implications were considered.
- [ ] User-facing documentation reflects changed behavior, if applicable.

## Compatibility and limitations

State affected source/target modes, sanitized versions if relevant, known limitations, and any behavior that still needs authorized device verification. Do not attach private screenshots or log dumps.
