# Minecraft Party Games — Build Test

This repository has been repurposed from ModUpdaterPlus as a clean GitHub Actions build test for the Minecraft Party Games / Bingo Fabric mod.

## Source

The complete mod source, resources, Bingo artwork, audio, and ongoing development remain in [bendiebuildstudios-lang/hfdgdgsfgsf](https://github.com/bendiebuildstudios-lang/hfdgdgsfgsf). This repository checks out that project during the workflow and builds it without maintaining a second, stale copy of its large asset library.

## Build

Open the **Actions** tab and run **Build Minecraft Party Games**, or push a change to this repository. A successful run uploads the playable `minecraft-party-games` JAR as a workflow artifact.

This is a build-test relay; it does not move or delete the original Minecraft Party Games repository.

## Requirements

- Minecraft 26.2
- Fabric Loader 0.19.5
- Java 25
- Gradle 9.7.1

