package com.smthsmoderation.voice;

import com.smthsmoderation.config.ActionsManager;
import com.smthsmoderation.config.ModConfig;
import com.smthsmoderation.util.PlayerLookup;
import com.smthsmoderation.voice.VoiceAnalyzer.Alert;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;

/** Collects voice frames from the audio threads and turns them into HUD data and chat alerts. */
public class VoiceMonitor {

    private static final long FORGET_AFTER_MS = 5 * 60_000;

    public record Talker(UUID id, String name, double level, boolean loud) {}

    private record Pending(UUID id, Alert alert, double level) {}

    private static final Map<UUID, VoiceAnalyzer> analyzers = new ConcurrentHashMap<>();
    private static final ConcurrentLinkedQueue<Pending> pending = new ConcurrentLinkedQueue<>();
    private static final Map<String, Long> lastAlert = new HashMap<>();
    private static List<Talker> talkers = List.of();
    private static final Map<UUID,Integer> colors = new HashMap<>();
    private static final Map<UUID,Integer> outlines = new HashMap<>();
    private static long nextCleanup;

    private static boolean active() {
        return ActionsManager.config.modEnabled && ActionsManager.config.voice.enabled;
    }

    /** Called from the voice chat's audio threads. */
    public static void push(UUID speaker, short[] pcm) {
        if (!active()) return;
        ModConfig.Voice cfg = ActionsManager.config.voice;
        long now = System.currentTimeMillis();
        VoiceAnalyzer analyzer = analyzers.computeIfAbsent(speaker, id -> new VoiceAnalyzer());
        for (Alert alert : analyzer.push(pcm, now, cfg.loudDb, cfg.loudSeconds)) {
            if (alert == Alert.MUSIC && !cfg.detectMusic || alert == Alert.REPEAT && !cfg.detectRepeats) continue;
            if (alert == Alert.MUSIC) alert = Alert.REPEAT;
            pending.add(new Pending(speaker, alert, analyzer.level(now)));
        }
    }

    public static void clear() {
        analyzers.clear();
        colors.clear();
        outlines.clear();
        pending.clear();
        lastAlert.clear();
        AlertToasts.clear();
        talkers = List.of();
    }

    /** Client thread, once per tick. */
    public static void tick(Minecraft client) {
        if (!active()) { clear(); return; }
        if (!ActionsManager.config.voice.toast) AlertToasts.clear();
        long now = System.currentTimeMillis();
        if (analyzers.isEmpty() && pending.isEmpty() && talkers.isEmpty()) return;
        if (now >= nextCleanup) {
            analyzers.values().removeIf(a -> now - a.lastFrameAt() > FORGET_AFTER_MS);
            lastAlert.values().removeIf(at -> now-at > FORGET_AFTER_MS);
            nextCleanup = now + 15000;
        }
        colors.clear();
        outlines.clear();

        List<Talker> current = new ArrayList<>();
        if (active()) {
            analyzers.forEach((id, a) -> {
                if (!a.isTalking(now)) return;
                String name = PlayerLookup.nameOf(id);
                if (name != null) current.add(new Talker(id, name, a.level(now), a.isLoud(now)));
            });
            // Loud first, then by name: sorting by level would make rows jump around.
            current.sort(Comparator.comparing((Talker t) -> !t.loud()).thenComparing(Talker::name));
        }
        talkers = current;
        for (Talker t : current) {
            int color = color(t);
            colors.put(t.id(), color);
            if (!ActionsManager.config.voice.glow || client.level == null || client.player == null) continue;
            var speaker = client.level.getEntity(t.id());
            if (speaker instanceof net.minecraft.world.entity.player.Player p && p != client.player
                    && !p.isInvisible() && client.player.hasLineOfSight(p)) outlines.put(t.id(), color);
        }

        for (Pending p; (p = pending.poll()) != null; ) alert(client, p, now);
    }

    public static List<Talker> talkers() {
        return talkers;
    }

    /** Outline colour (opaque ARGB) for a talking player, or 0. */
    public static int glowColor(UUID id) {
        return colors.getOrDefault(id,0);
    }

    public static int outline(UUID id) {
        return outlines.getOrDefault(id,0);
    }

    public static int color(Talker t) {
        return VoiceAnalyzer.meterColor(t.level(), ActionsManager.config.voice.loudDb);
    }

    /** "is shouting (-4 dB)" and so on, for chat and cards. */
    static MutableComponent describe(Alert alert, double level) {
        return switch (alert) {
            case LOUD -> Component.translatable("smthsmoderation.alert.loud", Math.round(level));
            case MUSIC -> Component.translatable("smthsmoderation.alert.music");
            case REPEAT -> Component.translatable("smthsmoderation.alert.repeat");
        };
    }

    private static void alert(Minecraft client, Pending p, long now) {
        String name = PlayerLookup.nameOf(p.id());
        if (name == null || client.player == null) return;

        String key = p.id() + ":" + p.alert();
        Long last = lastAlert.get(key);
        if (last != null && now - last < ActionsManager.config.voice.cooldownSeconds * 1000L) return;
        lastAlert.put(key, now);

        ModConfig.Voice cfg = ActionsManager.config.voice;
        if (cfg.toast) AlertToasts.add(name, p.alert(), p.level());
        if (cfg.chatAlert) client.player.sendSystemMessage(chatLine(name, p));
        if (ActionsManager.config.voice.alertSound) {
            client.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_PLING, 1.4F));
        }
    }

    private static Component chatLine(String name, Pending p) {
        MutableComponent line = Component.empty();
        PlayerInfo entry = PlayerLookup.byName(name);
        if (entry != null) line.append(Component.object(new net.minecraft.network.chat.contents.objects.PlayerSprite(
            net.minecraft.world.item.component.ResolvableProfile.createResolved(entry.getProfile()),true))).append(" ");
        return line.append(Component.literal(name).withStyle(ChatFormatting.WHITE)).append(" ")
            .append(describe(p.alert(), p.level()).withStyle(p.alert() == Alert.LOUD ? ChatFormatting.RED : ChatFormatting.LIGHT_PURPLE))
            .append(" ")
            .append(Component.translatable("smthsmoderation.alert.open").withStyle(s -> s
                .withColor(ChatFormatting.AQUA)
                .withClickEvent(new ClickEvent.RunCommand("/moderate " + name))
                .withHoverEvent(new HoverEvent.ShowText(Component.literal(name)))));
    }
}
