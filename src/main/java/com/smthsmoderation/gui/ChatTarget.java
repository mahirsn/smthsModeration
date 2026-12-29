package com.smthsmoderation.gui;

import com.smthsmoderation.util.PlayerLookup;
import com.smthsmoderation.util.PlayerNames;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.gui.TextAlignment;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.*;
import net.minecraft.util.FormattedCharSequence;

/** Reuse vanilla's scaled/scrolled hit testing, without sending a synthetic click. */
public final class ChatTarget extends ActiveTextCollector.ClickableStyleFinder {
    private String token;
    private ChatTarget(Minecraft mc,int x,int y){
        super(mc.font,x,y);
        includeInsertions(true);
    }
    @Override public void accept(TextAlignment align,int x,int y,ActiveTextCollector.Parameters params,FormattedCharSequence text){
        if(result()!=null)return;
        StringBuilder line=new StringBuilder();
        text.accept((i,style,cp)->{line.appendCodePoint(cp);return true;});
        // Decorate the transient hit-test sequence only, leaving chat and its links intact.
        super.accept(align,x,y,params,sink->{
            int[] pos={0};
            return text.accept((i,style,cp)->{
                int index=pos[0];
                pos[0]+=Character.charCount(cp);
                return sink.accept(i,style.withInsertion(Integer.toString(index)),cp);
            });
        });
        var style=result();
        if(style!=null && style.getInsertion()!=null){
            try{token=PlayerNames.at(line.toString(),Integer.parseInt(style.getInsertion()));}
            catch(NumberFormatException ignored){}
        }
    }
    public static String at(Minecraft mc,int x,int y){
        var finder=new ChatTarget(mc,x,y);
        var hud=mc.gui.hud;
        hud.getChat().captureClickableText(finder,mc.getWindow().getGuiScaledHeight(),hud.getGuiTicks(),
            ChatComponent.DisplayMode.FOREGROUND);
        Style style=finder.result();
        if(style==null)return null;
        if(style.getHoverEvent() instanceof HoverEvent.ShowEntity h){
            String n=PlayerLookup.nameOf(h.entity().uuid);
            if(n!=null)return n;
        }
        if(finder.token!=null){
            String n=PlayerLookup.onlineName(finder.token);
            if(n!=null)return n;
        }
        if(style.getHoverEvent() instanceof HoverEvent.ShowText h)
            return PlayerLookup.onlineName(h.value().getString().trim());
        String command=style.getClickEvent() instanceof ClickEvent.SuggestCommand c ? c.command()
            :style.getClickEvent() instanceof ClickEvent.RunCommand run ? run.command():"";
        String[] parts=command.trim().split(" +");
        return parts.length>1?PlayerLookup.onlineName(parts[1]):null;
    }
}
