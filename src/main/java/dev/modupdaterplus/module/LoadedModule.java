package dev.modupdaterplus.module;

import dev.modupdaterplus.api.ModUpdaterModule;

import java.net.URLClassLoader;
import java.nio.file.Path;

public record LoadedModule(String id, String version, Path jar, ModUpdaterModule instance,
                           URLClassLoader classLoader) {
}
