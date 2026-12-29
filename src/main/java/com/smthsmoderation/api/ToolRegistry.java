package com.smthsmoderation.api;

import net.fabricmc.loader.api.FabricLoader;
import java.util.List;

public final class ToolRegistry {
    private ToolRegistry() {}
    private static final List<PlayerTools> TOOLS =
        FabricLoader.getInstance().getEntrypoints("smthsmoderation:tools",PlayerTools.class);
    public static PlayerTools tools() { return TOOLS.isEmpty() ? null : TOOLS.getFirst(); }
}
