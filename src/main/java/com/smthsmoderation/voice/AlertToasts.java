package com.smthsmoderation.voice;

import com.smthsmoderation.gui.ModerationScreen;
import com.smthsmoderation.gui.Ui;
import com.smthsmoderation.util.PlayerLookup;
import com.smthsmoderation.voice.VoiceAnalyzer.Alert;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.DeltaTracker;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;

/** Alert cards in the top right corner: head, name, what happened. Opened with a key or, in chat, a click. */
public class AlertToasts {

    private static final int WIDTH = 240, HEIGHT = 38, GAP = 4, MARGIN = 6;
    /** Leaves the first row of potion effects free. */
    private static final int TOP = 30;
    private static final int MAX = 3;
    private static final long SHOW_MS = 6000, SLIDE_MS = 220;

    private record Card(String name, Identifier skin, Alert alert, Component body, long from) {
        double slide(long now) {
            double in = Math.min(1, (now - from) / (double) SLIDE_MS);
            double out = Math.min(1, (from + SHOW_MS - now) / (double) SLIDE_MS);
            double open = Math.max(0, Math.min(in, out));
            return 1 - (1 - open) * (1 - open) * (1 - open);
        }
    }

    private static final List<Card> cards = new ArrayList<>();
    public static KeyMapping key;

    static void add(String name, Alert alert, double level) {
        cards.removeIf(c -> c.name.equals(name) && c.alert == alert);
        cards.addFirst(new Card(name, PlayerLookup.skin(name), alert, VoiceMonitor.describe(alert, level), System.currentTimeMillis()));
        while (cards.size() > MAX) cards.removeLast();
    }

    static void clear() {
        cards.clear();
    }

    public static void openNewest() {
        cards.removeIf(c -> System.currentTimeMillis()-c.from >= SHOW_MS);
        if (!cards.isEmpty()) open(cards.getFirst());
    }

    private static void open(Card card) {
        cards.remove(card);
        Minecraft.getInstance().gui.setScreen(new ModerationScreen(card.name, null));
    }

    public static boolean click(double x, double y) {
        if (Minecraft.getInstance().gui.hud.isHidden()) return false;
        cards.removeIf(c -> System.currentTimeMillis()-c.from >= SHOW_MS);
        int left = Minecraft.getInstance().getWindow().getGuiScaledWidth() - WIDTH - MARGIN;
        int index = (int) Math.floor((y - TOP) / (HEIGHT + GAP));
        if (x < left || x >= left + WIDTH || index < 0 || index >= cards.size() || (y - TOP) % (HEIGHT + GAP) >= HEIGHT) return false;
        open(cards.get(index));
        return true;
    }

    public static void render(GuiGraphicsExtractor ctx, DeltaTracker counter) {
        Minecraft client = Minecraft.getInstance();
        long now = System.currentTimeMillis();
        cards.removeIf(c -> now > c.from + SHOW_MS);
        if (client.gui.hud.isHidden()) return;

        int y = TOP;
        for (Card card : cards) {
            int x = ctx.guiWidth() - (int) ((WIDTH + MARGIN) * card.slide(now));
            int color = card.alert == Alert.LOUD ? Ui.RED : Ui.PURPLE;
            Ui.box(ctx, x, y, WIDTH, HEIGHT, Ui.BACKGROUND, Ui.OUTLINE);
            Ui.head(ctx, card.skin, x + 7, y + 7, 24);

            int right = x + WIDTH - 7;
            Ui.alertIcon(ctx, card.alert, right - 9, y + 7, color);
            Ui.text(ctx, Component.literal(card.name), x + 38, y + 9, WIDTH - 62, Ui.TEXT);

            int bodyWidth = WIDTH - 45;
            if (key != null && !key.isUnbound() && card == cards.getFirst()) {
                Component hint = key.getTranslatedKeyMessage();
                int w = client.font.width(hint) + 7;
                Ui.box(ctx, right - w, y + 20, w, 12, Ui.CARD_HOVER, Ui.OUTLINE_HOVER);
                ctx.text(client.font, hint, right - w + 4, y + 22, Ui.MUTED, false);
                bodyWidth -= w + 4;
            }
            Ui.text(ctx, card.body, x + 38, y + 22, bodyWidth, color);

            // Time left.
            int full = WIDTH - 4;
            int left = (int) (full * Math.max(0, 1 - (now - card.from) / (double) SHOW_MS));
            ctx.fill(x + 2, y + HEIGHT - 2, x + 2 + left, y + HEIGHT - 1, color);
            y += HEIGHT + GAP;
        }
    }
}
