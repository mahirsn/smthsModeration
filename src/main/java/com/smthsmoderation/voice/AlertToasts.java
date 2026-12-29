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

    private record Card(String name, Identifier skin, Alert alert, Component body, int tier, long db, long from) {
        double slide(long now) {
            double in = Math.min(1, (now - from) / (double) SLIDE_MS);
            double out = Math.min(1, (from + SHOW_MS - now) / (double) SLIDE_MS);
            double open = Math.max(0, Math.min(in, out));
            return 1 - (1 - open) * (1 - open) * (1 - open);
        }
    }

    private static final List<Card> cards = new ArrayList<>();
    public static KeyMapping key;

    static void add(String name, Alert alert, double level,int tier,boolean upgrade) {
        long now=System.currentTimeMillis();
        Component body=alert==Alert.LOUD?Component.translatable("smthsmoderation.alert.loud")
            :VoiceMonitor.describe(alert,level,tier);
        for(int i=0;i<cards.size();i++){
            Card old=cards.get(i);
            if(!old.name.equals(name) || old.alert!=alert) continue;
            if(upgrade && now-old.from<SHOW_MS){
                cards.set(i,new Card(name,old.skin,alert,body,tier,Math.round(level),Math.max(old.from,now-SLIDE_MS)));
                return;
            }
            cards.remove(i);
            break;
        }
        cards.addFirst(new Card(name, PlayerLookup.skin(name), alert,body,tier,Math.round(level),now));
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
        Minecraft.getInstance().gui.setScreen(new ModerationScreen(card.name,null));
    }

    private static final int STACK=(HEIGHT+GAP)*MAX-GAP;
    private record Position(int x,int y,float scale){}
    private static Position position(int width,int height){
        var slot=com.smthsmoderation.config.ActionsManager.config.hud.alerts;
        float scale=slot.scale(width,height,WIDTH,STACK);
        return new Position(slot.left(width,WIDTH,scale,width-Math.round(WIDTH*scale)-MARGIN),
            slot.top(height,STACK,scale,TOP),scale);
    }
    public static boolean click(double x, double y) {
        if (Minecraft.getInstance().gui.hud.isHidden()) return false;
        cards.removeIf(c -> System.currentTimeMillis()-c.from >= SHOW_MS);
        var window=Minecraft.getInstance().getWindow();
        var pos=position(window.getGuiScaledWidth(),window.getGuiScaledHeight());
        double localY=(y-pos.y)/pos.scale;
        int index=(int)Math.floor(localY/(HEIGHT+GAP));
        if(index<0 || index>=cards.size() || localY%(HEIGHT+GAP)>=HEIGHT)return false;
        double localX=(x-pos.x)/pos.scale-slideOffset(cards.get(index),System.currentTimeMillis());
        if(localX<0 || localX>=WIDTH)return false;
        open(cards.get(index));
        return true;
    }

    private static int slideOffset(Card card,long now){
        return (int)Math.round(16*(1-card.slide(now)));
    }

    public static void render(GuiGraphicsExtractor ctx, DeltaTracker counter) {
        Minecraft client = Minecraft.getInstance();
        long now = System.currentTimeMillis();
        cards.removeIf(c -> now > c.from + SHOW_MS);
        if (client.gui.hud.isHidden()) return;

        if(cards.isEmpty()) return;
        var pos=position(ctx.guiWidth(),ctx.guiHeight());
        ctx.pose().pushMatrix();
        ctx.pose().translate(pos.x,pos.y).scale(pos.scale,pos.scale);
        int y = 0;
        for (Card card : cards) {
            int x = slideOffset(card,now);
            int color = AlertWindow.color(card.tier);
            Ui.box(ctx, x, y, WIDTH, HEIGHT, Ui.BACKGROUND, Ui.OUTLINE);
            Ui.head(ctx, card.skin, x + 7, y + 7, 24);

            int right = x + WIDTH - 7;
            if(card.tier>0){
                String lvl="LVL "+card.tier;
                ctx.text(client.font,lvl,right-client.font.width(lvl),y+9,color,false);
            } else Ui.alertIcon(ctx,card.alert,right-9,y+7,color);
            Ui.text(ctx, Component.literal(card.name), x + 38, y + 9, WIDTH - 84, Ui.TEXT);

            int bodyWidth = WIDTH - 45;
            if (key != null && !key.isUnbound() && card == cards.getFirst()) {
                Component hint = key.getTranslatedKeyMessage();
                int w = client.font.width(hint) + 7;
                Ui.box(ctx, right - w, y + 20, w, 12, Ui.CARD_HOVER, Ui.OUTLINE_HOVER);
                ctx.text(client.font, hint, right - w + 4, y + 22, Ui.MUTED, false);
                bodyWidth -= w + 4;
            }
            if(card.tier>0){
                String db=card.db+" dB";
                bodyWidth-=client.font.width(db);
                ctx.text(client.font,db,x+38+bodyWidth,y+22,Ui.MUTED,false);
                bodyWidth-=6;
            }
            Ui.text(ctx, card.body, x + 38, y + 22, bodyWidth, color);

            // Time left.
            int full = WIDTH - 4;
            int left = (int) (full * Math.max(0, 1 - (now - card.from) / (double) SHOW_MS));
            ctx.fill(x + 2, y + HEIGHT - 2, x + 2 + left, y + HEIGHT - 1, color);
            y += HEIGHT + GAP;
        }
        ctx.pose().popMatrix();
    }
}
