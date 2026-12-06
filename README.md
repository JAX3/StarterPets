# Starter Pets

A NeoForge mod for **Minecraft 26.1, 26.2 and 26.3**. Work in progress: the project is set up, but there's no gameplay yet.

## Building

Needs Java 25.

```bash
./gradlew build              # Minecraft 26.3 -> build/libs/starterpets-<version>-mc26.3.jar
./gradlew build -Pmc=26.2    # -> build/mc26.2/libs/
./gradlew build -Pmc=26.1    # -> build/mc26.1/libs/
```

`./gradlew runClient` starts a dev client and `./gradlew runGameTestServer` runs the GameTests (add `-Pmc=...` for
another version). Each version has its own `versions/<mc>.properties` (Minecraft and NeoForge versions) and a
`src/mc/<mc>/` folder for the few classes and files that differ between versions; everything else in `src/main` is shared.

## Layout

```
src/main/java/com/jax3/starterpets/StarterPets.java   the @Mod entry point
src/main/templates/META-INF/neoforge.mods.toml        mod metadata, filled in from gradle.properties
src/main/resources/assets/starterpets/                lang, textures, models
src/test/java/                                        unit tests (JUnit 5)
src/mc/<mc>/java                                      per-version code
versions/<mc>.properties                              per-version Minecraft and NeoForge versions
```

## License

MIT, see [LICENSE](LICENSE).
