# Cinder Client 1.5.4 source

Cinder Client 1.5.4 is licensed under GPL-3.0-or-later. See `LICENSE`.
Third-party notices and license texts are included under `docs/` and `third-party/`.

## Build

Requirements: JDK 21 and network access for Gradle/Fabric dependencies. From this directory, run the matching wrapper command:

```powershell
.\gradlew.bat --no-daemon -PcinderRelease clean build stageCinder
```

```sh
sh ./gradlew --no-daemon -PcinderRelease clean build stageCinder
```

The first command is for Windows PowerShell. The second is for Linux and macOS. If the wrapper file has no executable bit, invoking it through `sh` works without changing permissions.

The build writes `Cinder 1.5.4.jar` in the project directory. The Fabric target is Minecraft 1.21.11 and Java 21. The JAR bundles LWJGL NanoVG natives for Windows, Linux, and macOS on x64 and ARM64; runtime support still needs testing on each operating system.
