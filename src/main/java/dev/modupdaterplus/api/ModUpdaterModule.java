package dev.modupdaterplus.api;

/**
 * Implement this interface in a module JAR to make its functionality reloadable.
 *
 * The module must release every callback, listener, task, screen reference and other
 * object it registered during onLoad() from onUnload(). Fabric itself cannot unload
 * arbitrary registrations or mixins on behalf of a module.
 */
public interface ModUpdaterModule {
    void onLoad(ModuleContext context) throws Exception;

    void onUnload() throws Exception;
}
