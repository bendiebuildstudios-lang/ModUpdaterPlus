package dev.modupdaterplus.module;

import dev.modupdaterplus.api.ModUpdaterModule;
import dev.modupdaterplus.api.ModuleContext;
import org.slf4j.Logger;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.*;
import java.util.*;
import java.util.jar.Attributes;
import java.util.jar.JarFile;
import java.util.jar.Manifest;

public final class ModuleManager {
    private static final String META_PATH = "META-INF/modupdater.properties";
    private final Path root;
    private final Path updates;
    private final Path active;
    private final Path backups;
    private final Path config;
    private final Logger logger;
    private final Map<String, LoadedModule> loaded = new LinkedHashMap<>();

    public ModuleManager(Path root, Logger logger) {
        this.root = root;
        this.updates = root.resolve("updates");
        this.active = root.resolve("active");
        this.backups = root.resolve("backups");
        this.config = root.resolve("config");
        this.logger = logger;
    }

    public void prepareDirectories() {
        try {
            Files.createDirectories(updates);
            Files.createDirectories(active);
            Files.createDirectories(backups);
            Files.createDirectories(config);
        } catch (IOException e) {
            throw new IllegalStateException("Could not create updater directories at " + root, e);
        }
    }

    public synchronized List<String> listAvailable() throws IOException {
        prepareDirectories();
        try (var files = Files.list(updates)) {
            return files.filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".jar"))
                    .map(p -> p.getFileName().toString()).sorted().toList();
        }
    }

    public synchronized Collection<LoadedModule> loadedModules() {
        return List.copyOf(loaded.values());
    }

    public synchronized LoadedModule loaded(String id) {
        return loaded.get(id.toLowerCase(Locale.ROOT));
    }

    public synchronized String reloadFromUpdates(String requestedId) throws Exception {
        prepareDirectories();
        Path candidate = findCandidate(requestedId);
        ModuleDescriptor descriptor = inspect(candidate);
        if (loaded.containsKey(descriptor.id())) {
            unload(descriptor.id());
        }

        Path activeJar = active.resolve(descriptor.id() + ".jar");
        boolean hadPrevious = Files.exists(activeJar);
        Path backupJar = null;
        if (hadPrevious) {
            ModuleDescriptor previousDescriptor = inspect(activeJar);
            backupJar = backups.resolve(descriptor.id() + "-" + safeVersion(previousDescriptor.version())
                    + "-" + System.currentTimeMillis() + ".jar");
            Files.copy(activeJar, backupJar, StandardCopyOption.REPLACE_EXISTING);
        }

        try {
            // Copy before opening the candidate: URLClassLoader may hold its JAR open on Windows.
            Files.copy(candidate, activeJar, StandardCopyOption.REPLACE_EXISTING);
            LoadedModule module = load(activeJar, descriptor);
            loaded.put(module.id(), module);
            if ("bingo".equals(module.id()) || "partygames".equals(module.id())) {
                incrementBingoInstallCount();
            }
            logger.info("Loaded module {} version {}", module.id(), module.version());
            return "Loaded " + module.id() + " version " + module.version() + ".";
        } catch (Exception failure) {
            if (hadPrevious && backupJar != null && Files.exists(backupJar)) {
                Files.copy(backupJar, activeJar, StandardCopyOption.REPLACE_EXISTING);
                try {
                    ModuleDescriptor previous = inspect(activeJar);
                    LoadedModule restored = load(activeJar, previous);
                    loaded.put(restored.id(), restored);
                    logger.warn("Restored previous version {} of {}", restored.version(), restored.id());
                } catch (Exception restoreFailure) {
                    failure.addSuppressed(restoreFailure);
                }
            } else {
                Files.deleteIfExists(activeJar);
            }
            throw failure;
        }
    }

    public synchronized String rollback(String id) throws Exception {
        String normalized = id.toLowerCase(Locale.ROOT);
        Path current = active.resolve(normalized + ".jar");
        if (!Files.exists(current)) return "No active module named " + normalized + ".";
        Path previous = findLatestBackup(normalized);
        if (previous == null) return "No backup found for " + normalized + ".";
        unload(normalized);
        Path failed = backups.resolve(normalized + "-before-rollback-" + System.currentTimeMillis() + ".jar");
        Files.copy(current, failed, StandardCopyOption.REPLACE_EXISTING);
        Files.copy(previous, current, StandardCopyOption.REPLACE_EXISTING);
        ModuleDescriptor descriptor = inspect(current);
        LoadedModule restored = load(current, descriptor);
        loaded.put(normalized, restored);
        return "Rolled back " + normalized + " to version " + restored.version() + ".";
    }


    /** Counts only successful loads of the dedicated Bingo module (never failed loads or rollbacks). */
    private void incrementBingoInstallCount() {
        Path counter = root.resolve("bingo-install-count.txt");
        Path temporary = root.resolve("bingo-install-count.txt.tmp");
        try {
            int previous = 0;
            if (Files.isRegularFile(counter)) {
                try { previous = Math.max(0, Integer.parseInt(Files.readString(counter).trim())); }
                catch (NumberFormatException ignored) { previous = 0; }
            }
            Files.writeString(temporary, Integer.toString(previous + 1), StandardOpenOption.CREATE,
                    StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
            try {
                Files.move(temporary, counter, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temporary, counter, StandardCopyOption.REPLACE_EXISTING);
            }
            logger.info("Bingo successful hot-update count is now {}", previous + 1);
        } catch (IOException error) {
            logger.error("Bingo module loaded, but its successful-install counter could not be saved", error);
        }
    }

    private Path findCandidate(String id) throws Exception {
        String normalized = id.toLowerCase(Locale.ROOT);
        Path exact = updates.resolve(normalized + ".jar");
        if (Files.exists(exact)) {
            ModuleDescriptor descriptor = inspect(exact);
            if (!descriptor.id().equals(normalized)) {
                throw new IllegalArgumentException("The file " + exact.getFileName()
                        + " declares module id '" + descriptor.id() + "', not '" + normalized + "'.");
            }
            return exact;
        }
        try (var files = Files.list(updates)) {
            return files.filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".jar"))
                    .filter(p -> {
                        try { return inspect(p).id().equals(normalized); }
                        catch (Exception ignored) { return false; }
                    }).findFirst().orElseThrow(() -> new NoSuchFileException(
                            "No update JAR for module '" + normalized + "' in " + updates));
        }
    }

    private ModuleDescriptor inspect(Path jar) throws Exception {
        try (JarFile file = new JarFile(jar.toFile())) {
            var entry = file.getJarEntry(META_PATH);
            if (entry == null) throw new IllegalArgumentException("Missing " + META_PATH + " in " + jar.getFileName());
            Properties properties = new Properties();
            try (var input = file.getInputStream(entry)) { properties.load(input); }
            String id = required(properties, "id").toLowerCase(Locale.ROOT);
            String version = required(properties, "version");
            String entrypoint = required(properties, "entrypoint");
            if (!id.matches("[a-z0-9][a-z0-9_-]{1,63}")) {
                throw new IllegalArgumentException("Invalid module id: " + id);
            }
            return new ModuleDescriptor(id, version, entrypoint);
        }
    }

    private LoadedModule load(Path jar, ModuleDescriptor descriptor) throws Exception {
        URLClassLoader loader = new URLClassLoader(new URL[]{jar.toUri().toURL()},
                ModUpdaterModule.class.getClassLoader());
        ModUpdaterModule module = null;
        try {
            Class<?> type = Class.forName(descriptor.entrypoint(), true, loader);
            Object instance = type.getDeclaredConstructor().newInstance();
            if (!(instance instanceof ModUpdaterModule loadedModule)) {
                throw new IllegalArgumentException(descriptor.entrypoint() + " must implement ModUpdaterModule");
            }
            module = loadedModule;
            Path data = config.resolve(descriptor.id());
            Files.createDirectories(data);
            module.onLoad(new ModuleContext(descriptor.id(), data, logger));
            return new LoadedModule(descriptor.id(), descriptor.version(), jar, module, loader);
        } catch (Exception | LinkageError e) {
            if (module != null) {
                try { module.onUnload(); } catch (Exception cleanupError) { e.addSuppressed(cleanupError); }
            }
            try { loader.close(); } catch (IOException closeError) { e.addSuppressed(closeError); }
            throw e;
        }
    }

    private void unload(String id) throws Exception {
        LoadedModule old = loaded.remove(id);
        if (old == null) return;
        Exception failure = null;
        try { old.instance().onUnload(); }
        catch (Exception e) { failure = e; }
        try { old.classLoader().close(); }
        catch (IOException e) { if (failure == null) failure = e; else failure.addSuppressed(e); }
        if (failure != null) throw new IllegalStateException("Module " + id + " failed to unload cleanly", failure);
    }

    private Path findLatestBackup(String id) throws IOException {
        try (var files = Files.list(backups)) {
            return files.filter(p -> p.getFileName().toString().startsWith(id + "-"))
                    .filter(p -> p.getFileName().toString().endsWith(".jar"))
                    .max(Comparator.comparingLong(p -> p.toFile().lastModified())).orElse(null);
        }
    }

    private static String required(Properties properties, String key) {
        String value = properties.getProperty(key);
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Module metadata is missing '" + key + "'");
        return value.trim();
    }

    private static String safeVersion(String version) {
        return version.replaceAll("[^A-Za-z0-9._-]", "_");
    }

    private record ModuleDescriptor(String id, String version, String entrypoint) {}
}
