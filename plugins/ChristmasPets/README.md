# ChristmasPets 0.2.1-development

Target: Paper 1.21.11, Java 21, ItemsAdder 4.0.18, ProtocolLib 5.4.0.

## Features in current source
- ItemsAdder CustomEntity API spawning for five configured IDs.
- Player UUID ownership and one active pet per player.
- /펫 목록, /펫 소환 <type>, /펫 회수, admin /펫 지급 <player> <type>.
- Follow pathfinding for the WOLF base entity, with a catch-up teleport threshold.
- PDC owner/type tags, damage immunity and target prevention.
- YAML persistence of owned pets, active entity UUID, world and chunk coordinates.
- Chunk scan recovery when Bukkit cannot resolve the stored entity UUID.
- ItemsAdder load-event handling plus an initial registry check.
- Idle/walk animation switching; owner right-click requests the special animation.

## Model source validation
The repaired Blockbench v2 source ZIP contains five .bbmodel files. Static inspection confirmed:
- rudolph: 21 cubes, 7 groups, idle/walk/special, all animation targets resolve.
- snowman: 14 cubes, 5 groups, idle/walk/special, all animation targets resolve.
- penguin: 11 cubes, 7 groups, idle/walk/special, all animation targets resolve.
- santa: 19 cubes, 7 groups, idle/walk/special, all animation targets resolve.
- nutcracker: 20 cubes, 7 groups, idle/walk/special, all animation targets resolve.

These are Blockbench source models, not ItemsAdder-exported entity model assets. The official ItemsAdder Blockbench extension must convert each model to .iaentitymodel and Export it. The extension-generated entity YAML and model folders must be retained and checked; the current YAML in this repository is a registration draft only.

## ItemsAdder API inspection
The supplied ItemsAdder 4.0.18 JAR was inspected with javap. It contains:
- CustomEntity.isInRegistry(String)
- CustomEntity.spawn(String, Location)
- CustomEntity.byAlreadySpawned(Entity)
- CustomEntity.hasAnimation(String)
- CustomEntity.playAnimation(String)
- ItemsAdderLoadDataEvent

The supplied ProtocolLib JAR reports version 5.4.0. ItemsAdder itself declares ProtocolLib as a hard plugin dependency. ChristmasPets does not directly use ProtocolLib API, so it is not a direct Maven compile dependency.

## Build requirements
Install Java 21 and Maven on the build machine. Install the supplied ItemsAdder JAR into the local Maven repository (Windows PowerShell example):

    mvn install:install-file -Dfile="C:\path\ItemsAdder_4.0.18.jar" -DgroupId=dev.lone -DartifactId=itemsadder -Dversion=4.0.18 -Dpackaging=jar
    mvn -f plugins/ChristmasPets/pom.xml clean package

Paper API is resolved from the PaperMC Maven repository. ItemsAdder is a provided dependency and must be installed locally from the licensed JAR.

## Commands
    /펫 목록
    /펫 소환 rudolph
    /펫 소환 snowman
    /펫 소환 penguin
    /펫 소환 santa
    /펫 소환 nutcracker
    /펫 회수
    /펫 지급 <온라인플레이어> <종류>  (christmaspets.admin)

## Verification status and limitations
- ItemsAdder and ProtocolLib JAR metadata/API inspection: completed.
- Blockbench JSON structure and animation target static validation: completed.
- Maven compilation: not run in this environment (Maven is unavailable and external dependency repositories are not reachable).
- Paper 1.21.11 runtime test: not run.
- ItemsAdder extension conversion/export: not run; it requires desktop Blockbench and the official extension.
- Resource pack generation and in-game rendering: not verified.

Do not install this development build on the production server. Do not label this as a release until Maven build, ItemsAdder export, and isolated Paper runtime tests pass.

## Automated Java 21 build

A GitHub Actions workflow is available at `.github/workflows/christmaspets-build.yml`.
It compiles the plugin on GitHub-hosted Ubuntu using Java 21 and uploads a development JAR artifact when successful.

Because ItemsAdder is a licensed/private JAR and must not be committed to the repository, the workflow expects a repository Actions secret:
- Name: `ITEMSADDER_JAR_BASE64`
- Value: Base64 encoding of the licensed ItemsAdder 4.0.18 JAR.

The secret must be added by a repository administrator in GitHub:
Settings -> Secrets and variables -> Actions -> New repository secret.
The ProtocolLib JAR is not needed for compilation because the plugin does not compile against ProtocolLib classes; ItemsAdder declares it as a runtime hard dependency.

After the secret is configured, push to `feature/christmas-pets` or manually run the workflow. The resulting artifact is a development build, not a production release. The official Blockbench ItemsAdder conversion/export and isolated server runtime tests remain separate required gates.


## Automated Java 21 build

A GitHub Actions workflow is available at `.github/workflows/christmaspets-build.yml`. It compiles the plugin on GitHub-hosted Ubuntu using Java 21 and uploads a development JAR artifact after a successful build.

The repository contains minimal compile-time shims for the ItemsAdder 4.0.18 API signatures actually inspected from the supplied JAR. The Maven JAR plugin explicitly excludes `dev/lone/itemsadder/api/**`, so these shims must never be bundled. At runtime, the real ItemsAdder plugin supplies these classes; `plugin.yml` declares ItemsAdder as a hard dependency. The workflow also verifies that no shim classes entered the output JAR.

This avoids committing or storing the licensed ItemsAdder binary in GitHub. ProtocolLib is an ItemsAdder runtime dependency and is not referenced directly by ChristmasPets source.

After a successful workflow run, download the `ChristmasPets-development` artifact from the Actions run. This remains a development build until the official Blockbench ItemsAdder conversion/export and isolated Paper runtime tests pass.

## 0.2.2 source follow-up
- The owner-triggered special animation now updates the per-entity animation state cache. This prevents the follow loop from immediately treating the pet as idle and overriding the special animation on its next tick.
- CI build 10 completed successfully with Java 21 and the alternate Maven Central mirror. The resulting JAR was inspected: plugin.yml and config.yml are present, the main class is Java 21 bytecode (class version 65), and no ItemsAdder API shim classes are bundled.
- This CI artifact is a development JAR only. It does not contain ItemsAdder entity model exports or a generated resource pack. Paper runtime behavior and client-side animation rendering remain untested.

## Special animation playback hold
- Owner right-click triggers the configured `special-animation`.
- The follow loop temporarily suppresses idle/walk animation changes for `settings.special-animation-lock-ms` (default 1800 ms), allowing the authored special clip to play before movement state animation resumes.
- The lock is cleared when the pet is recalled or dies.
- This is source behavior; the visual duration and blend must still be verified in the ItemsAdder-exported model in-game.

## ItemsAdder 1.3.5 exporter path verification
The official extension source was inspected directly:
- Entity bone JSON files are exported to `resourcepack/assets/<namespace>/models/entity/<projectName>/`.
- Animation data is written as a `.metadata` file in the same model folder for non-player entity models.
- The extension synchronizes/creates the entity YAML in the project folder (it searches YAML files recursively there and creates `custom_entity_<projectName>.yml` only when no matching entity entry exists).
- The namespace folder must be the parent content folder under `ItemsAdder/contents/<namespace>`.

The export validator now checks these actual output paths, including the per-pet `.metadata` file. It no longer assumes the model folder is directly under `resourcepack/models` or that entity YAML must be only under `configs/entities`.
