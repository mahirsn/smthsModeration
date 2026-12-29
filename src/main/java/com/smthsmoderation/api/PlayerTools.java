package com.smthsmoderation.api;

import net.minecraft.network.chat.Component;
import java.util.List;
import java.util.UUID;

/** Optional tools for the existing player screen. All callbacks run on the client thread. */
public interface PlayerTools {
    record Row(String player, Component text, int color, String action) {
        public Row(String player, Component text, int color) { this(player,text,color,null); }
    }
    default void open(int tab, String player, String action) {}
    record Tab(Component title, Component empty) {}
    List<Tab> tabs();
    List<Row> rows(int tab, String selected);
    default void alert(UUID player, String name, Component reason) {}
    default void disconnect() {}
}
