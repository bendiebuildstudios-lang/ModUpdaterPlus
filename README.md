# ModUpdaterPlus

A client-side Fabric host for **reloadable Java modules**. The long-term workflow is to keep the small Fabric bootstrap/host JAR in `.minecraft/mods`, place replacement module JARs in `.minecraft/FabricModUpdater/updates`, then run `/modupdater reload <id>` without restarting Minecraft.

> **Important limitation:** Fabric does not provide a supported way to unload an arbitrary already-loaded Fabric mod. This project therefore does not claim that any ordinary Fabric mod JAR can be hot-reloaded. A mod must be adapted so its reloadable functionality is packaged as a ModUpdaterPlus module and all registrations/resources are explicitly cleaned up in `onUnload()`. Mixins, access wideners, registry mutations and other startup-time integrations still require a full restart. The normal Fabric mod JAR in `mods` acts as the permanent bootstrap/host; the changing feature code lives in the external module JAR. This is the only honest way to preserve the requested folder workflow without pretending Java can unload arbitrary classes.

## Target

- Minecraft 26.2
- Fabric Loader 0.19.5+
- Java 25
- Fabric API 0.161.2+26.2

## Folder workflow

After launching once, the updater creates:

```
.minecraft/
├── mods/
│   └── ModUpdaterPlus-0.1.0.jar
└── FabricModUpdater/
    ├── updates/   # Drop compatible module JARs here
    ├── active/    # The currently selected module JAR
    ├── backups/   # Previous module versions
    └── config/    # Persistent per-module data
```

Commands:

- `/modupdater` — help
- `/modupdater list` — list update JARs
- `/modupdater status` — show loaded modules
- `/modupdater reload <id>` — load/reload a module from `updates`
- `/modupdater rollback <id>` — restore the most recent backup

The JAR in `updates` is opened for reading and copied into `active` before loading. You can replace the file in `updates` while Minecraft is running; Windows does not need to overwrite the JAR currently in use.

## Building a module

A module JAR contains `META-INF/modupdater.properties`:

```properties
id=bingo
version=1.0.1
entrypoint=com.example.bingo.BingoModule
```

The entrypoint must implement `dev.modupdaterplus.api.ModUpdaterModule`. Compile against the ModUpdaterPlus API (and the Minecraft/Fabric APIs your module needs), and use a parent-first classloader so the module shares the host's API and Minecraft classes.

For module IDs `bingo` or `partygames`, every successful `onLoad()` increments `.minecraft/FabricModUpdater/bingo-install-count.txt`. Failed loads and rollbacks do not increment it. Minecraft Party Games reads this file for `/bingoversion` and `/checkversion`. The Bingo feature package must still be built as a compatible `ModUpdaterModule`; placing a normal Fabric mod JAR in `updates` does not make the whole Fabric mod hot-reloadable.

Example:

```java
public final class BingoModule implements ModUpdaterModule {
    private final List<AutoCloseable> registrations = new ArrayList<>();

    @Override
    public void onLoad(ModuleContext context) {
        context.logger().info("Bingo module {} loaded", context.moduleId());
        // Register features and retain handles to every registration.
    }

    @Override
    public void onUnload() throws Exception {
        // Close/unregister every callback, event, task and resource created in onLoad.
    }
}
```

The repository includes a tiny example module. After building, its JAR is at `example-module/build/libs/example-greeting-module.jar`. Copy it to `.minecraft/FabricModUpdater/updates/example.jar`, launch Minecraft, and run `/modupdater reload example`. You should see its load message in the log and `/modupdater status` should report `example v1.0.0`.

For a real module, copy the built JAR to `FabricModUpdater/updates/<id>.jar`, then run `/modupdater reload <id>`.

## Development status

This is the first engine scaffold. It establishes the Fabric bootstrap, folder layout, command surface, module API, classloader lifecycle, backup path, and a minimal example module. It still needs automated runtime tests, robust rollback/reload failure tests, dependency/API compatibility checks, cleanup verification, and a real adapted mod (such as Bingo) before it should be treated as production-ready.

## Build

Use JDK 25 and Gradle 9.7.1 or newer:

```bash
gradle build
```

The built updater JAR is in `build/libs/`.
