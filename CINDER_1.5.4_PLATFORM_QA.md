# Cinder 1.5.4 platform QA

Status: planned. No runtime results are recorded yet.

## Candidate under test

- JAR: `build/cinder-release/libs/Cinder-Fabric-1.21.11-1.5.4.jar`
- SHA-256: `99025F60E5585C50C06BFAFE01D00AFAF9922CB50A3A09F2FA0D36155796A974`
- Target: Minecraft 1.21.11, Fabric, Java 21
- Native payloads: Windows x64/ARM64, Linux x64/ARM64, macOS x64/ARM64

Record the exact JAR hash and actual OS version, architecture, Java version, launcher, and Fabric Loader on every machine. Do not combine results from different JAR hashes.

## Required matrix

| OS | Architecture | Startup and NanoVG UI | Config/profile persistence | Stability | Result/evidence |
|---|---|---|---|---|---|
| Windows | x64 | Pending | Pending | Pending | |
| Windows | ARM64 | Pending | Pending | Pending | |
| Linux | x64 | Pending | Pending | Pending | |
| Linux | ARM64 | Pending | Pending | Pending | |
| macOS | x64 | Pending | Pending | Pending | |
| macOS | ARM64 | Pending | Pending | Pending | |

If a supported architecture cannot be tested, mark that row unsupported/unverified and decide the published support claim accordingly. A successful build or JAR entry check is not runtime evidence.

## Checks per machine

1. Install the exact candidate in a disposable Minecraft profile with Minecraft 1.21.11, Fabric Loader 0.18.2 or newer, Fabric API 0.141.6 or newer, and Java 21.
2. Start to the title screen. Check logs for `UnsatisfiedLinkError`, missing NanoVG symbols, native extraction failures, Cinder mixin errors, and fatal rendering errors.
3. Open the Cinder dropdown, render the interface, search modules, open settings, and view icons/tooltips. This exercises NanoVG native loading beyond startup.
4. Save a named config profile, change settings, reload the profile, close Minecraft, relaunch, and verify the saved state. Add/remove a favorite and confirm it persists.
5. Keep the client open for 30 minutes in a normal menu/world flow; check for crashes, repeated native errors, broken rendering, or config write failures.
6. Save the game log and a short result with exact environment and JAR hash. Do not publish personal paths, account names, tokens, or unrelated log data.

## Known platform behavior

- `CinderWindowIcon` intentionally sets the native window icon only on Windows. Fabric metadata already supplies the bundled mod icon on other systems.
- File writes prefer atomic moves and fall back to ordinary same-directory moves when the filesystem reports atomic moves unsupported.
- This table is a release gate, not evidence that any OS/architecture has passed.

## CI native-load check

- Added `src/test/java/dev/cinder/fabric/NanoVgNativeLoadCheck.java`; Gradle `check` runs it as `nanoVgNativeLoadCheck`. It initializes `NanoVGGL3` and therefore exercises LWJGL native extraction/load for the runner OS and architecture, without creating a graphics context.
- Local Windows x64: PASS, `Windows 11`, `amd64`, Java `21.0.13.1`, via `gradlew.bat --no-daemon -PcinderRelease check remapJar`.
- GitHub Actions workflow: `.github/workflows/platform-ci.yml`, matrix intended for Windows/Linux/macOS x64/ARM64. No remote jobs have run yet.
- This smoke check confirms only native load. It does not test Minecraft launch/UI rendering, config persistence, or stability.
