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

The build writes `Cinder 1.5.4.jar` in the project directory. To also create platform-targeted packages, run `./gradlew --no-daemon -PcinderRelease platformJars`. Those JARs are written to `build/cinder-release/platform-jars/` with `-windows`, `-linux`, or `-macos` suffixes. Each includes both x64 and ARM64 native files for its selected OS. The unsuffixed JAR remains universal.

The Fabric target is Minecraft 1.21.11 and Java 21. OS-specific update links are selected from matching GitHub release asset names; if no matching platform asset exists, the updater opens the release page.
