package com.smthsmoderation.voice;

import com.smthsmoderation.config.ActionsManager;
import com.smthsmoderation.gui.Ui;
import com.smthsmoderation.util.PlayerLookup;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.DeltaTracker;
import net.minecraft.network.chat.Component;

import java.util.List;

/** Small list of everyone talking nearby, on the left edge above the chat. */
public class VoiceHud {

    private static final int WIDTH = 160, ROW = 22, MAX_ROWS = 6;

    public static void render(GuiGraphicsExtractor ctx, DeltaTracker counter) {
        Minecraft client = Minecraft.getInstance();
        if (!ActionsManager.config.voice.showHud || client.gui.hud.isHidden()) return;
        List<VoiceMonitor.Talker> talkers = VoiceMonitor.talkers();
        if (talkers.isEmpty()) return;
        int rows = Math.min(MAX_ROWS, talkers.size());
        var slot=ActionsManager.config.hud.speakers;
        float scale=slot.scale(ctx.guiWidth(),ctx.guiHeight(),WIDTH,MAX_ROWS*ROW);
        int left=slot.left(ctx.guiWidth(),WIDTH,scale,5);
        int top=slot.top(ctx.guiHeight(),MAX_ROWS*ROW,scale,Math.max(5,ctx.guiHeight()/2-40-Math.round(rows*ROW*scale/2)));
        ctx.pose().pushMatrix();
        ctx.pose().translate(left,top).scale(scale,scale);
        int x=0,y=0;

        for (VoiceMonitor.Talker t : talkers.subList(0, rows)) {
            int color = VoiceMonitor.color(t);
            Ui.box(ctx, x, y, WIDTH, ROW - 2, (t.tier()>0 ? 0x3A1A1C : 0x16171A) | 0xD8000000, t.tier()>0 ? color : Ui.OUTLINE);
            Ui.head(ctx, PlayerLookup.skin(t.name()), x + 4, y + 4, 12);

            String db = (t.tier()>0?"LVL "+t.tier()+"  ":"")+Math.round(t.level()) + " dB";
            int dbWidth = client.font.width(db);
            Ui.text(ctx, Component.literal(t.name()), x + 21, y + 4, WIDTH - 32 - dbWidth, Ui.TEXT);
            ctx.text(client.font, db, x + WIDTH - dbWidth - 6, y + 4, t.tier()>0?AlertWindow.color(t.tier()):color, false);

            int full = WIDTH - 27;
            double part = Math.max(0, Math.min(1, (t.level() + 50) / 50));
            ctx.fill(x + 21, y + 14, x + 21 + full, y + 16, 0x30FFFFFF);
            for (int i=0; i<16; i++) {
                int start=x+21+i*full/16, end=x+21+(i+1)*full/16-1;
                double dbAtSegment=-50+50.0*(i+1)/16;
                int tint=i<Math.ceil(part*16) ? VoiceAnalyzer.meterColor(dbAtSegment, ActionsManager.config.voice.loudDb) : 0xFF35363C;
                ctx.fill(start,y+14,end,y+17,tint);
            }
            y += ROW;
        }
        ctx.pose().popMatrix();
    }
}
