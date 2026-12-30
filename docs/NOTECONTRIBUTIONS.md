# Julia
![Minecraft](https://img.shields.io/badge/game-Minecraft-brightgreen)  
Client-side visual effects and customization for Minecraft 1.8.9, on Lunar Client, OneClient and Minecraft Forge.

Website: [lucas-lima.xyz](https://lucas-lima.xyz)  
Latest [github-actions](https://github.com/opZywl/JuliaVisuals/actions/workflows/build.yml?query=event%3Apush)  
Discord: [discord.gg/3XRFGeqEYD](https://discord.gg/3XRFGeqEYD)


# Below is all the information you'll need to contribute to Julia
## Setting up a Workspace
[Click for instructions](WORKSPACE.md)

## Additional Libraries
### JUnit
JUnit 4 runs the tests in `src/test/kotlin` and `src/test/java`.

## Contributions
We welcome contributions, but you have to follow the following rules in order for us to merge your pull request.

You can make a pull request [here](https://github.com/opZywl/JuliaVisuals/pulls).

### Ownership
Julia belongs to Zywl, with all rights reserved. By sending a contribution you accept section 3 of the [license](../LICENSE): you stay its author, and Zywl can use, change and publish it as part of Julia.

### Language and Code Quality
Julia targets Java 8 bytecode; Gradle runs on JDK 21 or 17 and provisions the Java 8 toolchain automatically. Kotlin 2.4.21 is enabled, and its standard library is packaged into the production JAR. Run `gradlew --gradle-user-home .gradle-user-home clean build --no-daemon` (`./gradlew` on Linux/macOS). This includes the JUnit tests and production JAR verification. See [workspace setup](WORKSPACE.md) for the full requirements.

### Useless Features
Useless features are features only you think are useful, and/or features that can be added with a value change. For example, a new effect that only changes a color belongs in the settings of an existing section.
