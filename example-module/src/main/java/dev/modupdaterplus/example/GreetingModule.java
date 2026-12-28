package dev.modupdaterplus.example;

import dev.modupdaterplus.api.ModUpdaterModule;
import dev.modupdaterplus.api.ModuleContext;

public final class GreetingModule implements ModUpdaterModule {
    @Override
    public void onLoad(ModuleContext context) {
        context.logger().info("[ModUpdaterPlus example] Module '{}' version 1.0.0 loaded from its external JAR.",
                context.moduleId());
    }

    @Override
    public void onUnload() {
        // A real module must unregister every event, command, callback and task it created.
        // This example only logs, so it has no external registrations to clean up.
    }
}
