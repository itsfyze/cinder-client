# Cinder 1.5.4 progress

## Scope

1.5.4 is the cross-platform compatibility release: support Windows, Linux, and macOS with one Fabric JAR; audit Windows-specific assumptions; check native libraries; and stability-test all three systems. Spotify, cosmetics, custom sky layers, profiler, command palette, and HUD presets remain unassigned ideas. Seed-mode parity is excluded. Major feature expansion is reserved for 1.6.0.

## Baseline and working copy

- Baseline: Cinder 1.5.3 source archive from `C:\Users\dominic\Documents\Cinder Client\Source Code\1.5.3\build\release-readback\Cinder.1.5.3.Source.zip`.
- Archive SHA-256: `3BF3827B2C6B4123E0DBFE48CF96BD84A13F69C4E6B5A3D695D7B742E57ADA42`, matching the recorded release handoff.
- Isolated working source: `C:\Users\dominic\Documents\Cinder Client\Source Code\1.5.4`.
- Updated release metadata and in-client title/fallback to 1.5.4. Minecraft 1.21.11, Fabric, and Java 21 remain the existing target.

## Initial compatibility audit

- **Native compatibility resolved at source level:** official LWJGL NanoVG 3.3.3 Linux/macOS x64 and ARM64 libraries are now bundled in the working copy at the resource paths LWJGL expects. Existing Windows x64 and ARM64 DLL hashes match the corresponding official artifacts byte-for-byte; native method-name inventories for shared Java binding classes match the official 3.3.3 source archive. This supports using the upstream binaries without the unavailable custom C/C++ source. Linux/macOS runtime behavior remains untested.
- Dominic confirmed no custom native source/build files are available. The source-compatible official native artifact path is selected and implemented.
- `CinderWindowIcon` is explicitly Windows-only and checks GLFW's runtime platform before calling `glfwSetWindowIcon`; this is an optional platform-specific feature, not a reason to fail startup on other OSes.
- Initial search found Java 21/Fabric 1.21.11 configuration and file-atomic-move code with a Windows fallback. A full filesystem behavior audit and platform validation remain open.

## 2026-12-30 implementation checkpoint

- Added official LWJGL NanoVG 3.3.3 Linux x64/ARM64 and macOS x64/ARM64 native libraries. The Windows x64/ARM64 DLLs in the 1.5.3 source match the corresponding official artifacts byte-for-byte. The shared Java bindings' native method name sets match the upstream 3.3.3 source archive.
- Added LWJGL's BSD license to the source tree and included it in the release JAR. Updated third-party notices and Windows/Linux/macOS build instructions.
- Added `PortableFileMoves` and routed config, profile tombstone/rollback, updater cache, dropdown favorites, and own-area history writes through atomic moves with a non-atomic fallback when the filesystem reports atomic moves unsupported. `OwnAreas` already had this fallback.
- Updated metadata and UI title/fallback to 1.5.4.
- Build: `gradlew.bat --no-daemon -PcinderRelease remapJar` succeeded after the platform move fallback was added to the Gradle staging task. Java and Kotlin compilation succeeded; tests were not run. Candidate: `C:\Users\dominic\Documents\Cinder Client\Source Code\1.5.4\build\cinder-release\libs\Cinder-Fabric-1.21.11-1.5.4.jar`, 16,163,985 bytes, SHA-256 `99025F60E5585C50C06BFAFE01D00AFAF9922CB50A3A09F2FA0D36155796A974`.
- Inspected the built JAR: 1.5.4 metadata, `PortableFileMoves.class`, six Windows/Linux/macOS x64/ARM64 native resources, and the packaged LWJGL license are present. Four added Linux/macOS natives match the official 3.3.3 source artifacts by SHA-256; the two pre-existing Windows natives were separately confirmed identical.

## Status and next steps

In progress. The local universal-JAR candidate builds, but this is not a release artifact. No runtime test was run; Linux and macOS have not been launched, and Windows runtime was not retested. Continue the source audit and validate startup/UI plus config/profile persistence on all three operating systems before calling 1.5.4 cross-platform-ready or publishing it.

## GitHub cross-platform CI (2026-12-30)

Added `.github/workflows/platform-ci.yml` with six GitHub-hosted standard public-repository runners: Windows/Linux/macOS x64 and ARM64. Each matrix job runs the full Gradle `check` suite, remaps the release JAR, and checks that all six NanoVG native resources and the bundled LWJGL license are present. Added `NanoVgNativeLoadCheck`, which initializes the LWJGL NanoVG binding to exercise OS-native extraction/loading without creating an OpenGL context; it is wired into Gradle `check`.

Local Windows x64 verification passed: `gradlew.bat --no-daemon -PcinderRelease check remapJar`; this included the full project check set and reported `NanoVG native load passed: os=Windows 11 arch=amd64 java=21.0.13.1`. The remapped candidate remains SHA-256 `99025F60E5585C50C06BFAFE01D00AFAF9922CB50A3A09F2FA0D36155796A974`.

GitHub-hosted results are pending: the connected `itsfyze/cinder-client` repository is public and currently only has its README, while the 1.5.4 working tree is a separate local source folder. Running CI there would require pushing the full 1.5.4 source to a public repository. The user previously described this dev source as private, so no source or workflow has been pushed. Ask whether to publish the 1.5.4 source to that public repository or use a private repository (whose runner usage may not be free/unlimited). No 1.5.4 release was published.
