package dev.modupdaterplus.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import dev.modupdaterplus.module.LoadedModule;
import dev.modupdaterplus.module.ModuleManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.network.chat.Component;

import java.util.stream.Collectors;

public final class UpdaterCommands {
    private UpdaterCommands() {}

    public static void register(CommandDispatcher<FabricClientCommandSource> dispatcher, ModuleManager manager) {
        dispatcher.register(ClientCommandManager.literal("modupdater")
                .executes(context -> {
                    feedback(context.getSource(), "ModUpdaterPlus: /modupdater list | reload <id> | status | rollback <id>");
                    return 1;
                })
                .then(ClientCommandManager.literal("list").executes(context -> {
                    try {
                        var files = manager.listAvailable();
                        feedback(context.getSource(), files.isEmpty()
                                ? "No update JARs found in .minecraft/FabricModUpdater/updates."
                                : "Update files: " + String.join(", ", files));
                    } catch (Exception e) { error(context.getSource(), e); }
                    return 1;
                }))
                .then(ClientCommandManager.literal("status").executes(context -> {
                    var modules = manager.loadedModules();
                    String status = modules.isEmpty() ? "No hot modules currently loaded."
                            : modules.stream().map(m -> m.id() + " v" + m.version()).collect(Collectors.joining(", "));
                    feedback(context.getSource(), status);
                    return 1;
                }))
                .then(ClientCommandManager.literal("reload")
                        .then(ClientCommandManager.argument("id", StringArgumentType.word()).executes(context -> {
                            String id = StringArgumentType.getString(context, "id");
                            try { feedback(context.getSource(), manager.reloadFromUpdates(id)); }
                            catch (Exception e) { error(context.getSource(), e); }
                            return 1;
                        })))
                .then(ClientCommandManager.literal("rollback")
                        .then(ClientCommandManager.argument("id", StringArgumentType.word()).executes(context -> {
                            String id = StringArgumentType.getString(context, "id");
                            try { feedback(context.getSource(), manager.rollback(id)); }
                            catch (Exception e) { error(context.getSource(), e); }
                            return 1;
                        }))));
    }

    private static void feedback(FabricClientCommandSource source, String message) {
        source.sendFeedback(Component.literal("[ModUpdaterPlus] " + message));
    }

    private static void error(FabricClientCommandSource source, Exception error) {
        source.sendFeedback(Component.literal("[ModUpdaterPlus] Update failed: " + error.getMessage()));
    }
}
