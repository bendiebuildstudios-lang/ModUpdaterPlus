package dev.modupdaterplus.api;

import org.slf4j.Logger;

import java.nio.file.Path;

/** Services intentionally exposed to a reloadable module. */
public record ModuleContext(String moduleId, Path moduleDataDirectory, Logger logger) {
}
