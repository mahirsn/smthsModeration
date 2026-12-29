package com.smthsmoderation.api;

import com.smthsmoderation.config.ActionsManager;
import com.smthsmoderation.voice.VoiceMonitor;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import java.util.*;

public final class LocalTools implements PlayerTools {
    public static final LocalTools INSTANCE = new LocalTools();
    private LocalTools() {}
    private static final SessionFeed CHAT=new SessionFeed();
    private record Entry(String key,long start,Row row) {}
    private static final ArrayDeque<Entry> ALERTS=new ArrayDeque<>();

    public void register(){
        ClientReceiveMessageEvents.CHAT.register((message,signed,sender,params,time)->{
            if(sender!=null && ActionsManager.config.modEnabled)
                CHAT.add(sender.name(),signed==null?message.getString():signed.signedContent());
        });
        ClientReceiveMessageEvents.GAME.register((message,overlay)->{
            if(!overlay && ActionsManager.config.modEnabled) CHAT.system(message.getString());
        });
    }

    private static Component tr(String key){return Component.translatable("smthsmoderation.info."+key);}
    private static Tab tab(String key){return new Tab(tr(key),tr(key+".empty"));}
    private static final List<Tab> TABS=List.of(tab("chat"),tab("speakers"),tab("alerts"));
    @Override public List<Tab> tabs(){return TABS;}

    @Override public void disconnect(){CHAT.clear();ALERTS.clear();}

    public void recordAlert(String key,long start,String name,Component reason,int color){
        ALERTS.removeIf(entry->entry.start==start && entry.key.equals(key));
        if(ALERTS.size()>=50)ALERTS.removeLast();
        ALERTS.addFirst(new Entry(key,start,new Row(name,Component.literal(name+"   ·   ").append(reason),color)));
    }

    @Override public List<Row> rows(int tab,String selected){
        if(tab==0)return CHAT.from(selected).stream()
            .map(line->new Row(selected,Component.literal(line),0xFF77ADFA)).toList();
        if(tab==2)return ALERTS.stream().map(Entry::row).toList();
        var mc=Minecraft.getInstance();
        if(mc.level==null || mc.player==null)return List.of();
        List<Row> result=new ArrayList<>();
        for(var t:VoiceMonitor.talkers()){
            var label=Component.literal(t.name()+"    "+Math.round(t.level())+" dB");
            if(t.tier()>0) label.append("  LVL "+t.tier());
            if(mc.level.getEntity(t.id()) instanceof Player p && !p.isInvisibleTo(mc.player)
                    && mc.player.hasLineOfSight(p)){
                String side=SessionFeed.direction(p.getX()-mc.player.getX(),p.getZ()-mc.player.getZ(),mc.player.getYRot());
                label.append("    "+Math.round(mc.player.distanceTo(p))+" m   ").append(tr(side));
            }
            result.add(new Row(t.name(),label,VoiceMonitor.color(t)));
        }
        return List.copyOf(result);
    }
}
