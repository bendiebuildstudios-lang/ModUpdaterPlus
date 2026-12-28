package dev.modupdaterplus;

import dev.modupdaterplus.command.UpdaterCommands;
import dev.modupdaterplus.module.ModuleManager;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;

public final class ModUpdaterPlus implements ClientModInitializer {
    public static final String MOD_ID = "modupdaterplus";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    private static ModuleManager moduleManager;

    @Override
    public void onInitializeClient() {
        Path gameDirectory = FabricLoader.getInstance().getGameDir();
        moduleManager = new ModuleManager(gameDirectory.resolve("FabricModUpdater"), LOGGER);
        moduleManager.prepareDirectories();
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                UpdaterCommands.register(dispatcher, moduleManager));
        LOGGER.info("ModUpdaterPlus ready. Drop compatible module JARs into FabricModUpdater/updates.");
    }

    public static ModuleManager modules() {
        return moduleManager;
    }
}
