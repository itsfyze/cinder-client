# Third-party source notices

## Kotlin standard library

Cinder bundles the Kotlin standard library 2.3.20 from the Gradle distribution.
Copyright JetBrains s.r.o. and respective authors and developers.
Apache License 2.0: META-INF/licenses/kotlin-stdlib/LICENSE.txt.
Upstream: https://github.com/JetBrains/kotlin/tree/v2.3.20/libraries/stdlib

## Meteor Rejects AimAssist

The Cinder implementation adapts target selection, filters, priority and camera controls
from AntiCope/Meteor Rejects, revision 6a56030ca7481daf9655ca67d3c0750b9fdf1f8b.
It integrates Cinder's own friends list, runtime and settings.

- [Original source](https://github.com/AntiCope/meteor-rejects/blob/6a56030ca7481daf9655ca67d3c0750b9fdf1f8b/src/main/java/anticope/rejects/modules/AimAssist.java)
- GNU GPL version 3, bundled at META-INF/licenses/meteor-rejects/GPL-3.0.txt
- Local copy at third-party/meteor-rejects/GPL-3.0.txt

## LWJGL NanoVG 3.3.3

Cinder includes the LWJGL NanoVG Java bindings and native libraries for Windows x64/ARM64, Linux x64/ARM64, and macOS x64/ARM64. The native artifacts are from `org.lwjgl:lwjgl-nanovg:3.3.3`; the existing Windows x64 and ARM64 binaries match the corresponding official artifacts byte-for-byte. The bindings and native libraries are distributed under the LWJGL BSD license. See `third-party/lwjgl/LICENSE.md`.

- Upstream: https://github.com/LWJGL/lwjgl3/tree/3.3.3
- Native artifacts: https://repo1.maven.org/maven2/org/lwjgl/lwjgl-nanovg/3.3.3/

## Other packaged material

The archive retains LICENSE and LICENSE_meteor-client. Roboto notices are in
META-INF/licenses/roboto-font. Geist and Ubuntu license files are in META-INF/licenses.
The Monocraft and Xuong licenses accompany the fonts in assets/cinder/dropdown/fonts.
The dropdown also includes LWJGL NanoVG bindings and NanoSVG support. LWJGL native binaries cover Windows, Linux, and macOS x64/ARM64. Keep source and third-party notices with the build.
