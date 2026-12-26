# Slop project setup plan

This plan takes an empty repository to a working base for the Slop mods: build, shared core, tests, checks and a path to Modrinth. It stops where the first feature mod begins, and that mod gets its own plan.

The files in the appendix were built and run together on 2026-12-23. [What was tested](#what-was-tested) lists what was and wasn't covered.

## Decisions

| Topic | Choice | Reason |
|---|---|---|
| Loader | Fabric only | Supporting NeoForge too would add a lot of structure. |
| Minecraft | 1.21.1 | One version at a time, with everything version-specific in two places. |
| Language | Java 21 | Minecraft and Fabric are written in Java and their docs use it. Kotlin would add another mod every player and server has to install. |
| Code names | Mojang's official names | Fabric's older Yarn names ended with Minecraft 26.1, so starting on them would mean a full rename later. |
| Build tool | Gradle 9.9.4 with Loom 1.20.2, run on JDK 25 | This Loom version needs JDK 25 to run. The mods are still compiled for Java 21, which 1.21.1 uses. |
| Repository | One repo, many modules | All mods share versions and can be run together. |
| Where mods run | Server only by default | Players can join without installing anything. |
| Settings | JSON files, with an optional settings screen | The screen appears when Mod Menu and Cloth Config are both installed. Neither is required. |
| Balance numbers | Data packs | Drop rates and modifiers can change without new code. |
| Checks | `./gradlew build`, run locally before a push and again on GitHub | One command, so the two can't drift apart. |
| Publishing | Modrinth, dry run by default | Nothing is uploaded unless a live release is chosen. |

### To confirm before the first commit

These are hard to change once worlds or other mods depend on them.

1. **Package name:** `io.github.virtuouz.slop`, from the GitHub name. A domain you own would work too.
2. **Mod IDs:** `slop_core` for the core and `slop_<name>` for each mod. File names use a dash, as in `slop-core-0.1.0+1.21.1.jar`.
3. **License:** `All-Rights-Reserved` while the project is private. Pick a real license before publishing.

## Repository layout

```
slop/
├── build-logic/            shared build setup, used by every module
│   └── src/main/groovy/
│       ├── slop.mod.gradle       compile, test, format
│       └── slop.publish.gradle   bundle the core, publish to Modrinth
├── core/                   the shared library, slop_core
│   └── src/
│       ├── main/           code that runs on servers and in single player
│       ├── client/         settings screen only
│       ├── test/           unit tests
│       └── gametest/       in-game tests
├── mods/                   one folder per feature mod, empty for now
├── testbed/                runs the core and all mods together, never published
├── wiki/                  the wiki's texts and the script that builds it, needs only Node
├── gradle/libs.versions.toml     every version number
├── .githooks/pre-push      local checks before a push
└── .github/workflows/      the same checks on GitHub, plus releases and the wiki
```

Any folder in `mods/` that has a `build.gradle` joins the build automatically.

## Architecture

### How the pieces depend on each other

- A feature mod may depend on `core`. It never depends directly on another feature mod.
- `core` never depends on a feature mod.
- Each feature mod's jar contains the core, so a player or server installs one file. If several Slop mods are installed, Fabric loads one copy of the core, the newest.
- To work with another mod that may not be installed, check `FabricLoader.isModLoaded` first and keep that code in its own class.

### What belongs in the core

Code moves into the core when a second mod needs it, not before. It starts with:

- **`api.config`**: one settings file per mod, described by a codec.
- **`/slop reload`**: rereads every Slop settings file, for operators.
- **The settings screen pattern**: the core has one real setting, `debug_logging`, which mainly shows how a mod wires up its file and screen.
- **`api.memory`**: signals about what happened and the facts made of them. See [the core's README](core/README.md#the-worlds-memory).
- **`api.condition` and `api.gate`**: conditions on facts, and gates made of them. See [Gates](core/README.md#gates).
- **`api.combat` and `api.loot`**: how Slop Combat, Slop Weapons and Mob Affixes meet without depending on each other. See [the plan](docs/combat-and-weapons.md#3-the-shared-interface-in-the-core). Without anyone registered, every call does nothing.

Packages show what other mods may use: `api` is public and kept stable, and `impl` can change at any time. A breaking change to `api` raises the core's major version, or its minor version while it is still 0.x.

### Server side first

Every mod declares where it has to be installed, in the `custom` block of its `fabric.mod.json`:

- `"slop:side": "server"` means players don't need it. This is the default choice.
- `"slop:side": "both"` means players must install it too.

- `"slop:side": "client"` means only players who want it install it, such as Slop Tooltips. These
  mods alone set Fabric's `"environment"` to `"client"`.
- `"slop:side": "either"` means it does its part on each side alone, and more if both have it.
  Slop Titles is the only one. The three rules below hold for it too.

Keep Fabric's own `"environment"` field at `"*"` for all others. Setting it to `"server"` would stop the mod loading in single player.

A server-side mod must follow three rules:

1. **Add nothing to registries that are synced to players**, such as items, blocks, entity types and attributes. A test in `testbed` fails the build if one does.
2. **Send custom packets only after checking the player can receive them.**
3. **Give every translated message a fallback** with `Component.translatableWithFallback`, because players without the mod don't have its language file.

What this means for the kinds of mods planned:

| Content | Server side only? | How |
|---|---|---|
| Loot | Yes | Data packs and Fabric's loot events. |
| Structures | Yes | Data packs using existing blocks. |
| Biomes | Yes | Data packs. New blocks or custom client effects need more. |
| Mob changes | Yes | Attributes, names, equipment and events. |
| Enchantments | Yes | Data packs, since 1.21. |
| Weapons | Mostly | Existing items with changed components, plus a server resource pack for new looks. |
| New items, blocks, mobs | With help | [Polymer](https://modrinth.com/mod/polymer) shows players a stand-in for real new content. |
| New screens, key binds, rendering | No | Use `"both"`. |

Add Polymer only when the first mod needs it. Its 1.21.1 version is 0.9.19, and newer Minecraft versions are supported too.

### Settings, balance and data

- **Settings** are choices for whoever runs the game, such as turning a feature off. They live in `config/<mod_id>.json`.
- **Exception:** Mob Affixes keeps its balance numbers in its JSON config too, so `/affix reload` can
  change them while the server runs.
- **Balance** is anything you would tune or add entries to, such as weights and modifiers. It lives in data packs under `data/<mod_id>/`, loaded through Fabric's `DynamicRegistries.register`. Leave those registries unsynced, so players without the mod can join. Changes need a world restart.

The settings file has four behaviors that mods can rely on:

- A missing file is created with the defaults.
- New settings from an update are added to the existing file.
- A file with a mistake is never overwritten. The last good values stay in use, and the log says what's wrong.
- `get()` always returns the current values, so mods should read it each time instead of keeping a copy.

The settings screen edits the file on the player's own computer. That covers single player. A remote server is changed through its own file and `/slop reload`.

### Changing Minecraft's behavior

Use the first option that works:

1. A data pack.
2. A Fabric API event.
3. A small mixin, using MixinExtras, which comes with Fabric. Avoid `@Overwrite` and `@Redirect`, because they clash with other mods.

Mixins go in a `mixin` package with their own `<mod_id>.mixins.json`. Add that file only when a mod has its first mixin.

## Build steps

Do these in order, with a commit after each.

### 1. Repository and build

- Install JDK 25 and IntelliJ IDEA 2025.3 or later.
- Add the root files and `build-logic` from the appendix.
- Leave `include 'testbed'` out of `settings.gradle` until step 3, because Gradle refuses modules that don't exist yet.
- Create the Gradle wrapper with `gradle wrapper --gradle-version 9.9.4`, run in an empty folder, and copy in `gradlew`, `gradlew.bat` and `gradle/wrapper`. An older installed Gradle can't read this project directly.

**Done when:** `./gradlew --version` prints Gradle 9.9.4 on JVM 25.

### 2. Core

- Add `core` from the appendix with its unit and in-game tests.

**Done when:** `./gradlew :core:build` passes. It runs 4 unit tests and 1 in-game test.

### 3. Testbed

- Add `testbed` from the appendix, and its `include` line in `settings.gradle`.

**Done when:** `./gradlew :testbed:build` passes, and `./gradlew :testbed:runClient` opens the game with a working Slop Core settings screen in Mod Menu.

### 4. Local checks

- Add `.githooks/pre-push`.
- Turn it on once per clone with `git config core.hooksPath .githooks`.
- Write a short `README.md` with that command, the commands below and the steps for adding a mod.

**Done when:** a push with a failing test is stopped before it leaves the computer.

### 5. GitHub checks

- Add `.github/workflows/build.yml`. It runs `./gradlew build` on pull requests and on `main`, and keeps the jars and test reports.

**Done when:** the first push to `main` is green.

### 6. Release path

- Add `.github/workflows/release.yml`. It starts by hand, takes a mod name, and does a dry run unless "live" is ticked.
- Nothing else is needed until the first release. Then: create the Modrinth project, put its ID in the mod's `modrinth_id`, add a `MODRINTH_TOKEN` secret on GitHub, and choose a license.

**Done when:** the workflow file is in place. It can't be tried until a feature mod exists.

## Daily commands

| Command | What it does |
|---|---|
| `./gradlew build` | Everything: format check, compile, unit tests, in-game tests, jars |
| `./gradlew spotlessApply` | Fixes formatting |
| `./gradlew :testbed:runClient` | The game with all mods, Mod Menu and Cloth Config |
| `./gradlew :testbed:runServer` | A development server with all mods |
| `./gradlew :testbed:prodServer` | A real server with the finished jars, for use before a release |
| `./gradlew :mods:<name>:publishMods` | Release dry run |

The server commands stop the first time until you accept Minecraft's EULA in the `eula.txt` they create.

## Adding a feature mod

1. Create `mods/<name>/build.gradle` containing `plugins { id 'slop.publish' }`.
2. Add `gradle.properties` with `mod_id=slop_<name>`, `mod_version=0.1.0` and an empty `modrinth_id=`.
3. Add `CHANGELOG.md`, which becomes the release notes.
4. Add `src/main/resources/fabric.mod.json`. Copy the core's, change the IDs and entry points, set `slop:side`, and add `"slop_core": ">=0.1.0"` to `depends`.
5. For in-game tests, add `src/gametest/resources/fabric.mod.json` like the core's. Its presence turns them on.

## Moving to a newer Minecraft

`main` follows one Minecraft version. When moving on, create a branch such as `mc/1.21.1` first if the old version still needs fixes.

Move in three jumps, finishing each before the next:

1. **1.21.1 to 1.21.11.** Expect code changes from Minecraft itself. Client in-game tests become available from 1.21.4.
2. **1.21.11 to 26.1.** Mostly build changes, all in `slop.mod.gradle`, `slop.publish.gradle`, `testbed/build.gradle` and the versions file:
   - Plugin `net.fabricmc.fabric-loom-remap` becomes `net.fabricmc.fabric-loom`.
   - The `mappings` line goes away.
   - `modImplementation` becomes `implementation`, and the other `mod…` forms change the same way.
   - `remapJar` becomes `jar`, and the `namedElements` parts go away.
   - Java 21 becomes 25.
3. **26.1 to the current version.** Follow Fabric's guide for each release.

Fabric's [porting guide](https://docs.fabricmc.net/develop/porting/) covers each version from its version menu. Mod Menu, Cloth Config and Polymer all have versions for 26.4 already.

Supporting several Minecraft versions at once is possible with a tool such as Stonecutter, but it complicates every file. Leave it until people actually ask for it.

## What was tested

With the appendix files, on Linux with JDK 25:

- A clean copy builds, and all tests pass.
- A temporary feature mod joined the build on its own, and its jar contained the core.
- When that mod added a new item, the server-side test failed as intended.
- The finished jars started on a real 1.21.1 Fabric server running Java 21, and `/slop reload` worked.
- The pre-push hook stopped a push with a formatting mistake and let a clean one through.
- The Modrinth dry run picked the right file, version and dependencies.

Not tested:

- The settings screen compiles, but hasn't been opened in the game. Step 3 covers it.
- `prodServer` couldn't finish because a Mojang download site was blocked where this was tested. The real-server test above was set up by hand instead.
- The GitHub workflows haven't run. Step 5 covers the build one.
- Windows and macOS.

## Appendix: files

These are the starting versions. The files in the repository are now the current ones, and include
fixes made during setup to `ConfigFile.java`, its test and `slop.publish.gradle`.

Add an empty `mods/.gitkeep` as well, so the folder exists in git.

### `settings.gradle`

```groovy
pluginManagement {
    includeBuild 'build-logic'
    repositories {
        maven { name = 'Fabric'; url = 'https://maven.fabricmc.net/' }
        gradlePluginPortal()
        mavenCentral()
    }
}

rootProject.name = 'slop'

include 'core'
include 'testbed'

// Every folder in mods/ that has a build.gradle is a feature mod.
file('mods').listFiles()?.findAll { new File(it, 'build.gradle').exists() }?.sort()?.each {
    include "mods:${it.name}"
}
```

### `gradle.properties`

```properties
org.gradle.jvmargs=-Xmx3G
org.gradle.parallel=true
org.gradle.caching=true

maven_group=io.github.virtuouz.slop
```

### `gradle/libs.versions.toml`

```toml
[versions]
minecraft = "1.21.1"
java = "21"
fabric-loader = "0.20.1"
fabric-api = "0.116.19+1.21.1"
fabric-installer = "2.0.1"
loom = "1.20.2"
modmenu = "11.0.5"
cloth-config = "15.0.166"
spotless = "8.12.0"
google-java-format = "2.0.0"
mod-publish = "2.2.1"

[libraries]
minecraft = { module = "com.mojang:minecraft", version.ref = "minecraft" }
fabric-loader = { module = "net.fabricmc:fabric-loader", version.ref = "fabric-loader" }
fabric-loader-junit = { module = "net.fabricmc:fabric-loader-junit", version.ref = "fabric-loader" }
fabric-api = { module = "net.fabricmc.fabric-api:fabric-api", version.ref = "fabric-api" }
modmenu = { module = "com.terraformersmc:modmenu", version.ref = "modmenu" }
cloth-config = { module = "me.shedaniel.cloth:cloth-config-fabric", version.ref = "cloth-config" }

# Gradle plugins, used by build-logic
plugin-loom = { module = "net.fabricmc:fabric-loom", version.ref = "loom" }
plugin-spotless = { module = "com.diffplug.spotless:spotless-plugin-gradle", version.ref = "spotless" }
plugin-mod-publish = { module = "me.modmuss50.mod-publish-plugin:me.modmuss50.mod-publish-plugin.gradle.plugin", version.ref = "mod-publish" }
```

### `.gitattributes`

```
* text=auto eol=lf
*.bat text eol=crlf
*.jar binary
*.png binary
*.ogg binary
*.nbt binary
```

### `.gitignore`

```
# gradle

.gradle/
build/
out/
classes/

# eclipse

*.launch

# idea

.idea/
*.iml
*.ipr
*.iws

# vscode

.settings/
.vscode/
bin/
.classpath
.project

# macos

*.DS_Store

# fabric

run/

# java

hs_err_*.log
replay_*.log
*.hprof
*.jfr
```

### `.editorconfig`

```
root = true

[*]
charset = utf-8
end_of_line = lf
insert_final_newline = true
trim_trailing_whitespace = true
indent_style = space
indent_size = 4

[*.{json,yml,toml}]
indent_size = 2

[*.md]
trim_trailing_whitespace = false

[*.bat]
end_of_line = crlf
```

### `build-logic/build.gradle`

```groovy
plugins {
    id 'groovy-gradle-plugin'
}

repositories {
    maven { name = 'Fabric'; url = 'https://maven.fabricmc.net/' }
    gradlePluginPortal()
    mavenCentral()
}

dependencies {
    implementation libs.plugin.loom
    implementation libs.plugin.spotless
    implementation libs.plugin.mod.publish
}
```

### `build-logic/settings.gradle`

```groovy
dependencyResolutionManagement {
    versionCatalogs {
        libs { from(files('../gradle/libs.versions.toml')) }
    }
}

rootProject.name = 'build-logic'
```

### `build-logic/src/main/groovy/slop.mod.gradle`

```groovy
// Shared build setup for every Slop module. Anything that depends on the
// Minecraft version belongs here or in gradle/libs.versions.toml.
plugins {
    id 'java-library'
    id 'net.fabricmc.fabric-loom-remap'
    id 'com.diffplug.spotless'
}

def libs = rootProject.extensions.getByType(VersionCatalogsExtension).named('libs')
def lib = { String name -> libs.findLibrary(name).get() }
def ver = { String name -> libs.findVersion(name).get().requiredVersion }

def modId = project.property('mod_id') as String
def isCore = project.path == ':core'
def core = rootProject.project(':core')
if (!isCore) {
    evaluationDependsOn(':core')
}

group = project.property('maven_group')
version = "${project.property('mod_version')}+${ver('minecraft')}"
base { archivesName = modId.replace('_', '-') }

repositories {
    exclusiveContent {
        forRepository { maven { name = 'TerraformersMC'; url = 'https://maven.terraformersmc.com/' } }
        filter { includeGroup 'com.terraformersmc' }
    }
    exclusiveContent {
        forRepository { maven { name = 'Shedaniel'; url = 'https://maven.shedaniel.me/' } }
        filter { includeGroupByRegex 'me\\.shedaniel.*' }
    }
}

loom {
    splitEnvironmentSourceSets()

    mods {
        register(modId) {
            sourceSet sourceSets.main
            sourceSet sourceSets.client
        }
    }
}

// In-game tests are optional: a mod gets them by adding this file.
if (file('src/gametest/resources/fabric.mod.json').exists()) {
    fabricApi {
        configureTests {
            createSourceSet = true
            modId = "${project.property('mod_id')}_test"
            enableGameTests = true
            enableClientGameTests = false // needs Minecraft 1.21.4 or later
            eula = true
        }
    }
}

dependencies {
    minecraft lib('minecraft')
    mappings loom.officialMojangMappings()
    modImplementation lib('fabric-loader')
    modImplementation lib('fabric-api')

    // Optional at runtime: used only by the settings screens.
    modClientCompileOnly(lib('modmenu')) { transitive = false }
    modClientCompileOnly(lib('cloth-config')) { transitive = false }

    testImplementation lib('fabric-loader-junit')

    if (!isCore) {
        implementation project(path: ':core', configuration: 'namedElements')
        clientImplementation core.sourceSets.client.output
    }
}

java {
    withSourcesJar()
    sourceCompatibility = JavaVersion.toVersion(ver('java'))
    targetCompatibility = JavaVersion.toVersion(ver('java'))
}

tasks.withType(JavaCompile).configureEach {
    options.encoding = 'UTF-8'
    options.release = ver('java') as int
    options.compilerArgs.addAll(['-Xlint:all,-processing,-classfile', '-Werror'])
}

tasks.named('test') {
    useJUnitPlatform()
    // Keeps the config and logs that tests write out of the source folders.
    workingDir = layout.buildDirectory.dir('run/test').get().asFile
    doFirst { workingDir.mkdirs() }
}

tasks.withType(ProcessResources).configureEach {
    def values = [
        version  : project.version.toString(),
        minecraft: ver('minecraft'),
        loader   : ver('fabric-loader'),
        java     : ver('java'),
    ]
    inputs.properties values
    filesMatching('fabric.mod.json') { expand values }
}

spotless {
    java {
        googleJavaFormat(ver('google-java-format')).aosp()
        removeUnusedImports()
    }
    format 'misc', {
        target '*.gradle', 'src/**/*.json'
        trimTrailingWhitespace()
        endWithNewline()
    }
}
```

### `build-logic/src/main/groovy/slop.publish.gradle`

```groovy
// Adds Modrinth publishing to a feature mod. Dry run unless -Ppublish_live=true.
plugins {
    id 'slop.mod'
    id 'me.modmuss50.mod-publish-plugin'
}

def libs = rootProject.extensions.getByType(VersionCatalogsExtension).named('libs')

dependencies {
    // Ship the core inside this mod's jar.
    include project(':core')
}

publishMods {
    file = tasks.named('remapJar').flatMap { it.archiveFile }
    changelog = providers.fileContents(layout.projectDirectory.file('CHANGELOG.md')).asText
    type = STABLE
    modLoaders.add('fabric')
    dryRun = !providers.gradleProperty('publish_live').map { it.toBoolean() }.getOrElse(false)

    modrinth {
        accessToken = providers.environmentVariable('MODRINTH_TOKEN').orElse('')
        projectId = providers.gradleProperty('modrinth_id').orElse('')
        minecraftVersions.add(libs.findVersion('minecraft').get().requiredVersion)
        requires 'fabric-api'
        optional 'modmenu', 'cloth-config'
    }
}
```

### `core/build.gradle`

```groovy
plugins {
    id 'slop.mod'
}
```

### `core/gradle.properties`

```properties
mod_id=slop_core
mod_version=0.1.0
```

### `core/src/main/java/io/github/virtuouz/slop/core/CoreConfig.java`

```java
package io.github.virtuouz.slop.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;

/** Settings for the core itself, and the pattern for every mod's config record. */
public record CoreConfig(boolean debugLogging) {
    public static final CoreConfig DEFAULT = new CoreConfig(false);

    public static final Codec<CoreConfig> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting(
                                                    "debug_logging",
                                                    Codec.BOOL,
                                                    DEFAULT.debugLogging())
                                            .forGetter(CoreConfig::debugLogging))
                            .apply(i, CoreConfig::new));
}
```

### `core/src/main/java/io/github/virtuouz/slop/core/SlopCore.java`

```java
package io.github.virtuouz.slop.core;

import io.github.virtuouz.slop.core.api.config.ConfigFile;
import io.github.virtuouz.slop.core.impl.SlopCommand;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class SlopCore implements ModInitializer {
    public static final String MOD_ID = "slop_core";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    public static final ConfigFile<CoreConfig> CONFIG =
            ConfigFile.register(MOD_ID, CoreConfig.CODEC, CoreConfig.DEFAULT);

    @Override
    public void onInitialize() {
        CommandRegistrationCallback.EVENT.register(
                (dispatcher, access, environment) -> SlopCommand.register(dispatcher));
    }
}
```

### `core/src/main/java/io/github/virtuouz/slop/core/api/config/ConfigFile.java`

```java
package io.github.virtuouz.slop.core.api.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.core.SlopCore;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentSkipListMap;
import net.fabricmc.loader.api.FabricLoader;

/**
 * One JSON settings file in the config folder, described by a codec.
 *
 * <p>Missing settings use their defaults. A file that can't be read is left alone, and the last
 * good values stay in use.
 */
public final class ConfigFile<T> {
    private static final Gson GSON =
            new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Map<String, ConfigFile<?>> ALL = new ConcurrentSkipListMap<>();

    private final String modId;
    private final Path path;
    private final Codec<T> codec;
    private volatile T value;

    /** Not registered, so {@code /slop reload} won't see it. Use {@link #register} in mods. */
    public ConfigFile(String modId, Path path, Codec<T> codec, T defaults) {
        this.modId = modId;
        this.path = path;
        this.codec = codec;
        this.value = defaults;
    }

    /** Creates and loads {@code config/<modId>.json}, writing the defaults if it is missing. */
    public static <T> ConfigFile<T> register(String modId, Codec<T> codec, T defaults) {
        Path path = FabricLoader.getInstance().getConfigDir().resolve(modId + ".json");
        ConfigFile<T> file = new ConfigFile<>(modId, path, codec, defaults);
        if (ALL.putIfAbsent(modId, file) != null) {
            throw new IllegalStateException("Config already registered for " + modId);
        }
        file.load();
        return file;
    }

    public static Collection<ConfigFile<?>> all() {
        return Collections.unmodifiableCollection(ALL.values());
    }

    public String modId() {
        return modId;
    }

    /** The current values. Read this each time instead of keeping a copy, so reloads apply. */
    public T get() {
        return value;
    }

    /** Reads the file again. Returns false, and keeps the current values, if it can't be read. */
    public boolean load() {
        if (Files.notExists(path)) {
            return save(value);
        }
        try {
            JsonElement json = JsonParser.parseString(Files.readString(path));
            value = codec.parse(JsonOps.INSTANCE, json).getOrThrow(JsonParseException::new);
            if (addMissing(json, encode(value))) {
                write(json);
            }
            return true;
        } catch (IOException | JsonParseException e) {
            SlopCore.LOGGER.error("Could not read {}, keeping the current values", path, e);
            return false;
        }
    }

    /** Applies and writes new values. Returns false if they could not be written. */
    public boolean save(T newValue) {
        value = newValue;
        try {
            write(encode(newValue));
            return true;
        } catch (IOException | JsonParseException e) {
            SlopCore.LOGGER.error("Could not write {}", path, e);
            return false;
        }
    }

    private JsonElement encode(T toEncode) {
        return codec.encodeStart(JsonOps.INSTANCE, toEncode).getOrThrow(JsonParseException::new);
    }

    private void write(JsonElement json) throws IOException {
        Files.createDirectories(path.getParent());
        Path temp = path.resolveSibling(path.getFileName() + ".tmp");
        Files.writeString(temp, GSON.toJson(json) + "\n");
        Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
    }

    /** Adds settings that a mod update introduced, and keeps everything already in the file. */
    private static boolean addMissing(JsonElement file, JsonElement complete) {
        if (!file.isJsonObject() || !complete.isJsonObject()) {
            return false;
        }
        boolean changed = false;
        for (Map.Entry<String, JsonElement> entry : complete.getAsJsonObject().entrySet()) {
            JsonElement existing = file.getAsJsonObject().get(entry.getKey());
            if (existing == null) {
                file.getAsJsonObject().add(entry.getKey(), entry.getValue());
                changed = true;
            } else {
                changed |= addMissing(existing, entry.getValue());
            }
        }
        return changed;
    }
}
```

### `core/src/main/java/io/github/virtuouz/slop/core/api/config/Settings.java`

```java
package io.github.virtuouz.slop.core.api.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import java.util.Optional;

public final class Settings {
    private Settings() {}

    /**
     * One setting in a config codec. A missing setting uses the default, a wrong value is an error,
     * and the setting is always written so players can see it in the file.
     */
    public static <A> MapCodec<A> setting(String name, Codec<A> codec, A defaultValue) {
        return codec.optionalFieldOf(name).xmap(value -> value.orElse(defaultValue), Optional::of);
    }
}
```

### `core/src/main/java/io/github/virtuouz/slop/core/impl/SlopCommand.java`

```java
package io.github.virtuouz.slop.core.impl;

import com.mojang.brigadier.CommandDispatcher;
import io.github.virtuouz.slop.core.api.config.ConfigFile;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/** {@code /slop reload} reads every Slop config file again. */
public final class SlopCommand {
    private SlopCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
                Commands.literal("slop")
                        .requires(source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(
                                Commands.literal("reload")
                                        .executes(context -> reload(context.getSource()))));
    }

    private static int reload(CommandSourceStack source) {
        List<String> failed = new ArrayList<>();
        int loaded = 0;
        for (ConfigFile<?> file : ConfigFile.all()) {
            if (file.load()) {
                loaded++;
            } else {
                failed.add(file.modId());
            }
        }
        int count = loaded;
        // The fallback text is what players without the mod see.
        source.sendSuccess(
                () ->
                        Component.translatableWithFallback(
                                "commands.slop_core.reload", "Reloaded %s Slop configs", count),
                true);
        if (!failed.isEmpty()) {
            source.sendFailure(
                    Component.translatableWithFallback(
                            "commands.slop_core.reload.failed",
                            "Could not read: %s. See the server log.",
                            String.join(", ", failed)));
        }
        return loaded;
    }
}
```

### `core/src/main/resources/assets/slop_core/lang/en_us.json`

```json
{
  "commands.slop_core.reload": "Reloaded %s Slop configs",
  "commands.slop_core.reload.failed": "Could not read: %s. See the server log.",
  "config.slop_core.title": "Slop Core",
  "config.slop_core.general": "General",
  "config.slop_core.debug_logging": "Debug logging"
}
```

### `core/src/main/resources/fabric.mod.json`

```json
{
  "schemaVersion": 1,
  "id": "slop_core",
  "version": "${version}",
  "name": "Slop Core",
  "description": "Shared code for the Slop mods.",
  "authors": ["Virtuouz"],
  "license": "All-Rights-Reserved",
  "environment": "*",
  "entrypoints": {
    "main": ["io.github.virtuouz.slop.core.SlopCore"],
    "modmenu": ["io.github.virtuouz.slop.core.client.SlopCoreModMenu"]
  },
  "depends": {
    "fabricloader": ">=${loader}",
    "minecraft": "~${minecraft}",
    "java": ">=${java}",
    "fabric-api": "*"
  },
  "suggests": {
    "modmenu": "*",
    "cloth-config": "*"
  },
  "custom": {
    "slop:side": "server",
    "modmenu": { "badges": ["library"] }
  }
}
```

### `core/src/client/java/io/github/virtuouz/slop/core/client/CoreConfigScreen.java`

```java
package io.github.virtuouz.slop.core.client;

import io.github.virtuouz.slop.core.CoreConfig;
import io.github.virtuouz.slop.core.SlopCore;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class CoreConfigScreen {
    private CoreConfigScreen() {}

    static Screen create(Screen parent) {
        CoreConfig current = SlopCore.CONFIG.get();
        boolean[] debugLogging = {current.debugLogging()};

        ConfigBuilder builder =
                ConfigBuilder.create()
                        .setParentScreen(parent)
                        .setTitle(Component.translatable("config.slop_core.title"))
                        .setSavingRunnable(
                                () -> SlopCore.CONFIG.save(new CoreConfig(debugLogging[0])));
        builder.getOrCreateCategory(Component.translatable("config.slop_core.general"))
                .addEntry(
                        builder.entryBuilder()
                                .startBooleanToggle(
                                        Component.translatable("config.slop_core.debug_logging"),
                                        current.debugLogging())
                                .setDefaultValue(CoreConfig.DEFAULT.debugLogging())
                                .setSaveConsumer(value -> debugLogging[0] = value)
                                .build());
        return builder.build();
    }
}
```

### `core/src/client/java/io/github/virtuouz/slop/core/client/SlopCoreModMenu.java`

```java
package io.github.virtuouz.slop.core.client;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import net.fabricmc.loader.api.FabricLoader;

/** Only loaded when Mod Menu is installed. */
public final class SlopCoreModMenu implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        // The screen itself needs Cloth Config. Without it there is no settings button.
        return FabricLoader.getInstance().isModLoaded("cloth-config")
                ? CoreConfigScreen::create
                : parent -> null;
    }
}
```

### `core/src/test/java/io/github/virtuouz/slop/core/api/config/ConfigFileTest.java`

```java
package io.github.virtuouz.slop.core.api.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.core.CoreConfig;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfigFileTest {
    @TempDir Path dir;
    private Path path;
    private ConfigFile<CoreConfig> config;

    @BeforeEach
    void setUp() {
        path = dir.resolve("test.json");
        config = new ConfigFile<>("test", path, CoreConfig.CODEC, CoreConfig.DEFAULT);
    }

    @Test
    void writesDefaultsWhenMissing() throws IOException {
        assertTrue(config.load());
        assertTrue(Files.readString(path).contains("\"debug_logging\": false"));
        assertEquals(CoreConfig.DEFAULT, config.get());
    }

    @Test
    void savedValuesSurviveReload() {
        assertTrue(config.save(new CoreConfig(true)));
        assertTrue(config.load());
        assertTrue(config.get().debugLogging());
    }

    @Test
    void missingSettingsAreAddedToTheFile() throws IOException {
        Files.writeString(path, "{\"other\": 1}");
        assertTrue(config.load());
        assertEquals(CoreConfig.DEFAULT, config.get());
        assertTrue(Files.readString(path).contains("\"debug_logging\": false"));
        assertTrue(Files.readString(path).contains("\"other\": 1"));
    }

    @Test
    void brokenFileKeepsValuesAndIsNotOverwritten() throws IOException {
        config.save(new CoreConfig(true));
        for (String broken : new String[] {"{ oops", "{\"debug_logging\": \"maybe\"}"}) {
            Files.writeString(path, broken);
            assertFalse(config.load());
            assertTrue(config.get().debugLogging());
            assertEquals(broken, Files.readString(path));
        }
    }
}
```

### `core/src/gametest/java/io/github/virtuouz/slop/core/test/SlopCommandGameTest.java`

```java
package io.github.virtuouz.slop.core.test;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;

public final class SlopCommandGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE)
    public void reloadCommandReloadsConfigs(GameTestHelper helper) throws CommandSyntaxException {
        MinecraftServer server = helper.getLevel().getServer();
        int reloaded =
                server.getCommands()
                        .getDispatcher()
                        .execute("slop reload", server.createCommandSourceStack());
        helper.assertTrue(reloaded >= 1, "expected at least the core config to reload");
        helper.succeed();
    }
}
```

### `core/src/gametest/resources/fabric.mod.json`

```json
{
  "schemaVersion": 1,
  "id": "slop_core_test",
  "version": "1.0.0",
  "name": "Slop Core tests",
  "environment": "*",
  "entrypoints": {
    "fabric-gametest": ["io.github.virtuouz.slop.core.test.SlopCommandGameTest"]
  }
}
```

### `testbed/build.gradle`

```groovy
// Runs the core and every feature mod together. Never published.
plugins {
    id 'slop.mod'
}

dependencies {
    rootProject.subprojects.findAll { it.path.startsWith(':mods:') }.each { mod ->
        implementation project(path: mod.path, configuration: 'namedElements')
    }

    // Lets you open the settings screens with runClient.
    modLocalRuntime libs.modmenu
    modLocalRuntime libs.cloth.config
}

// A real server with the finished jars, as players would run it.
tasks.register('prodServer', net.fabricmc.loom.task.prod.ServerProductionRunTask) {
    installerVersion = libs.versions.fabric.installer.get()
    runDir = file('run/prod')
    mods.from rootProject.project(':core').tasks.named('remapJar')
    rootProject.subprojects.findAll { it.path.startsWith(':mods:') }.each { mod ->
        evaluationDependsOn(mod.path)
        mods.from mod.tasks.named('remapJar')
    }
}

dependencies {
    productionRuntimeMods libs.fabric.api
}
```

### `testbed/gradle.properties`

```properties
mod_id=slop_testbed
mod_version=0.0.0
```

### `testbed/src/gametest/java/io/github/virtuouz/slop/testbed/VanillaClientGameTest.java`

```java
package io.github.virtuouz.slop.testbed;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.event.registry.RegistryAttribute;
import net.fabricmc.fabric.api.event.registry.RegistryAttributeHolder;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.metadata.ModMetadata;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/**
 * Players without the mods don't know about entries that a mod adds to a synced registry, so they
 * break as soon as the server sends one. This fails when a mod marked {@code "slop:side": "server"}
 * adds any.
 */
public final class VanillaClientGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE)
    public void serverModsAddNothingToSyncedRegistries(GameTestHelper helper) {
        Set<String> serverMods =
                FabricLoader.getInstance().getAllMods().stream()
                        .map(mod -> mod.getMetadata())
                        .filter(VanillaClientGameTest::isServerSide)
                        .map(ModMetadata::getId)
                        .collect(Collectors.toSet());
        helper.assertTrue(serverMods.contains("slop_core"), "slop_core should be server side");

        List<String> synced =
                BuiltInRegistries.REGISTRY.stream()
                        .filter(VanillaClientGameTest::isSynced)
                        .flatMap(registry ->
                                registry.keySet().stream()
                                        .filter(id -> serverMods.contains(id.getNamespace()))
                                        .map(id -> registry.key().location() + " -> " + id))
                        .toList();
        helper.assertTrue(synced.isEmpty(), "Synced entries from server-side mods: " + synced);
        helper.succeed();
    }

    private static boolean isServerSide(ModMetadata mod) {
        return mod.containsCustomValue("slop:side")
                && mod.getCustomValue("slop:side").getAsString().equals("server");
    }

    private static boolean isSynced(Registry<?> registry) {
        return RegistryAttributeHolder.get(registry).hasAttribute(RegistryAttribute.SYNCED);
    }
}
```

### `testbed/src/gametest/resources/fabric.mod.json`

```json
{
  "schemaVersion": 1,
  "id": "slop_testbed_test",
  "version": "1.0.0",
  "name": "Slop Testbed tests",
  "environment": "*",
  "entrypoints": {
    "fabric-gametest": ["io.github.virtuouz.slop.testbed.VanillaClientGameTest"]
  }
}
```

### `testbed/src/main/resources/fabric.mod.json`

```json
{
  "schemaVersion": 1,
  "id": "slop_testbed",
  "version": "${version}",
  "name": "Slop Testbed",
  "environment": "*",
  "depends": {
    "slop_core": "*"
  }
}
```

### `.githooks/pre-push`

```
#!/bin/sh
# Runs the same checks as GitHub before anything leaves this computer.
exec ./gradlew build
```

Mark it executable with `git add --chmod=+x .githooks/pre-push`.

### `.github/workflows/build.yml`

```yaml
name: build

on:
  push:
    branches: [main]
  pull_request:

permissions:
  contents: read

concurrency:
  group: build-${{ github.ref }}
  cancel-in-progress: true

jobs:
  build:
    runs-on: ubuntu-24.04
    timeout-minutes: 30
    steps:
      - uses: actions/checkout@v7
      - uses: gradle/actions/wrapper-validation@v6
      - uses: actions/setup-java@v6
        with:
          distribution: temurin
          java-version: 25
          cache: gradle
      - run: ./gradlew build
      - uses: actions/upload-artifact@v7
        if: always()
        with:
          name: jars-and-reports
          path: |
            mods/*/build/libs/
            **/build/reports/
            **/build/test-results/
            **/build/run/**/logs/
```

### `.github/workflows/release.yml`

```yaml
name: release

on:
  workflow_dispatch:
    inputs:
      mod:
        description: Folder name in mods/
        required: true
      live:
        description: Upload to Modrinth (off means dry run)
        type: boolean
        default: false

permissions:
  contents: read

jobs:
  release:
    runs-on: ubuntu-24.04
    timeout-minutes: 30
    steps:
      - uses: actions/checkout@v7
      - uses: gradle/actions/wrapper-validation@v6
      - uses: actions/setup-java@v6
        with:
          distribution: temurin
          java-version: 25
          cache: gradle
      - run: ./gradlew build
      - run: ./gradlew ":mods:$MOD:publishMods" "-Ppublish_live=$LIVE"
        env:
          MOD: ${{ inputs.mod }}
          LIVE: ${{ inputs.live }}
          MODRINTH_TOKEN: ${{ secrets.MODRINTH_TOKEN }}
```

