# Julia
![Minecraft](https://img.shields.io/badge/game-Minecraft-brightgreen)  
Client-side visual effects and customization for Minecraft 1.8.9, on Lunar Client, OneClient and Minecraft Forge.

Website: [lucas-lima.xyz](https://lucas-lima.xyz)  
Latest [github-actions](https://github.com/opZywl/JuliaVisuals/actions/workflows/build.yml?query=event%3Apush)  
Discord: [discord.gg/3XRFGeqEYD](https://discord.gg/3XRFGeqEYD)

## Setting up a Workspace
Install JDK 21 (recommended) or JDK 17, plus Python 3. Gradle 8.14.5 comes through the repository's wrapper and verifies its distribution checksum; do not install Gradle separately.

The build uses Unimined 1.4.1 for Forge 1.8.9 and Kotlin 2.4.21 for incremental Java/Kotlin development. Gradle runs on the modern JDK, while Java and Kotlin compile to Java 8 bytecode. The toolchain resolver downloads Java 8 automatically if it is missing. Minecraft and Lunar Client still run the Java 8-compatible mod. The Kotlin standard library is included in the production JAR, and the Forge mod entry point is `Julia.kt`.

1. Clone the repository using `git clone https://github.com/opZywl/JuliaVisuals.git`.
2. CD into the local repository folder.
3. Set `JAVA_HOME` to JDK 21 or 17.
4. On Windows, run `.\gradlew.bat --gradle-user-home .gradle-user-home clean build --no-daemon`. On Linux/macOS, run `./gradlew --gradle-user-home .gradle-user-home clean build --no-daemon`.

The first build downloads Minecraft, Forge, mappings and Java 8. No `setupCiWorkspace` task is needed. `build` includes the JUnit tests and `verifyArtifacts`, which checks metadata, Java 8 class versions, SRG reobfuscation and the Forge/Lunar/ZAVZ boundary. Reports are in `build/reports`; `build/libs/SHA256SUMS` contains the production JAR checksum.

Or run `build.cmd` in the repository root, which builds, verifies and copies the JAR to `%USERPROFILE%\.zywl\visuals\release.jar`. Use `build.cmd --no-install` to build without copying it to that folder.

The production JAR is `build/libs/julia-<version>.jar`. The version is `mod_version` in `gradle.properties`. A development JAR with MCP names is kept separately in `build/devlibs`; install only the production JAR.

`runClient` launches a Forge development client. `genSources` prepares Minecraft sources for the IDE. The Forge version and MCP stable 20 names are preserved: the `20-1.8.8` mappings artifact is the same one ForgeGradle previously selected for Minecraft 1.8.9.

### ZAVZ contract
ZAVZ and its loader DLL find Julia through two manifest entries set in `build.gradle`: `Zavz-Entry-Class`, the class the DLL starts (`xyz.zywl.visuals.injection.Loader`), and `Zywl-Payload-Class`, the bootstrap that class runs. Classes, packages and the mod name can change as long as these two name real classes in the same project package, which the DLL also uses to tell that Julia is already loaded. `verifyArtifacts` fails the build when they do not, and when the bridge in `src/zavz` names a class in a string that is no longer in the JAR. ZAVZ still accepts older JARs that lack these entries.

### Troubleshooting Workspace Errors
Keep `--gradle-user-home .gradle-user-home` on local commands to isolate project dependencies and toolchains from global Gradle customization. Java 8 should not be `JAVA_HOME` for running Gradle; the build selects it separately for compilation and tests. The first build needs internet access to the Gradle, Foojay, Mojang, Forge and Unimined repositories.

If Windows refuses to move the downloaded JDK during provisioning (`AccessDeniedException`), install a JDK 8 alongside the build JDK under `%USERPROFILE%\.jdks`. Gradle detects that location automatically. Keep `JAVA_HOME` pointing to JDK 21 or 17.

## Real-game smoke test
`tools/smoke` is a separate Gradle project that builds a small test mod with the same Unimined plugin and mappings. It compiles against `build/classes/java/main` and `build/classes/kotlin/main`, so build Julia first, then run `./gradlew --gradle-user-home .gradle-user-home -p tools/smoke build --no-daemon` (use `.\gradlew.bat` on Windows). Its production JAR is `tools/smoke/build/libs/julia-smoke-1.jar`.

`tools/smoke/run_smoke.py` then starts the real game in a sandbox with its own game folder and user profile, and writes `summary.json` in the sandbox folder. Package verification does not replace this real-game check.

It needs a Windows desktop with a GPU and an installed Forge 1.8.9 in `%APPDATA%\.minecraft`. It also expects Java 8 from the Microsoft Store Minecraft launcher. It is not part of CI. Run `python tools/smoke/run_smoke.py --help` for its options.

`tools/smoke/run_lunar.py` does the same on Lunar Client 1.8.9. It starts Lunar in a sandbox with no account, builds a test JAR and waits for a test build of ZAVZ to load it. Pass `--variant inworld` to load Julia with a world already open.

## CI
`.github/workflows/build.yml` builds pushes to `main`, `master` and `build/**`, plus every pull request. It checks the mod and smoke-test project on Ubuntu 24.04/JDK 21 and Windows/JDK 17. Both images already ship Java 8, so CI does not download it. The Ubuntu job uploads the production JAR as `julia-<version>-<commit>.jar`; [lucas-lima.xyz](https://lucas-lima.xyz/archives/julia-visuals) offers the newest one from `main`. `.github/workflows/release.yml` runs the same build when a `v*` or `b*` tag is pushed, checks that the tag matches `mod_version` and publishes a release with the JAR and `SHA256SUMS`.
