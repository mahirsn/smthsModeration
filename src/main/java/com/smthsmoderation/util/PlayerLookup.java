package com.smthsmoderation.util;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.resources.Identifier;

import java.util.UUID;

/** Tab list lookups. Client thread only. */
public class PlayerLookup {

    private static final Identifier FALLBACK_SKIN = Identifier.withDefaultNamespace("textures/entity/player/wide/steve.png");

    public static boolean isValidName(String name) {
        return name != null && name.matches("[a-zA-Z0-9_]{3,16}");
    }

    /** The exact name of an online player, or null. */
    public static String onlineName(String name) {
        PlayerInfo entry = byName(name);
        return entry == null ? null : entry.getProfile().name();
    }

    public static String nameOf(UUID id) {
        var handler = Minecraft.getInstance().getConnection();
        PlayerInfo entry = handler == null ? null : handler.getPlayerInfo(id);
        return entry == null ? null : entry.getProfile().name();
    }

    public static Identifier skin(String name) {
        PlayerInfo entry = byName(name);
        return entry == null ? FALLBACK_SKIN : entry.getSkin().body().texturePath();
    }

    /** Ping in ms, or -1 when offline. */
    public static int ping(String name) {
        PlayerInfo entry = byName(name);
        return entry == null ? -1 : entry.getLatency();
    }

    public static PlayerInfo byName(String name) {
        var handler = Minecraft.getInstance().getConnection();
        if (handler == null || !isValidName(name)) return null;
        for (PlayerInfo entry : handler.getOnlinePlayers()) {
            if (entry.getProfile().name().equalsIgnoreCase(name)) return entry;
        }
        return null;
    }
}
