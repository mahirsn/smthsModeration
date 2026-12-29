package com.smthsmoderation.voice;

import com.smthsmoderation.config.ActionsManager;
import com.smthsmoderation.gui.ModerationScreen;
import com.smthsmoderation.gui.Ui;
import com.smthsmoderation.util.PlayerLookup;
import java.util.HashSet;
import java.util.UUID;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

public final class PlayerFocus {
    private static volatile FocusSession target;
    private static boolean connected;
    private static int refresh;
    public static KeyMapping key;

    private PlayerFocus() {}

    public static void clear() { target = null; }
    public static void connected(boolean value) { connected = value; }

    private static HashSet<UUID> online(Minecraft mc) {
        var ids = new HashSet<UUID>();
        for (var info : mc.getConnection().getOnlinePlayers()) ids.add(info.getProfile().id());
        return ids;
    }

    private static boolean eligible(Minecraft mc, Player p) {
        return p != mc.player && !p.isRemoved() && p.isAlive() && !p.isInvisibleTo(mc.player)
            && mc.getConnection().getPlayerInfo(p.getUUID()) != null;
    }

    /** Only ray-test on key press. Prefer a direct hit over nearby hitboxes. */
    public static Player aimed(Minecraft mc) {
        var eye = mc.player.getEyePosition();
        var end = eye.add(mc.player.getViewVector(1).scale(48));
        Player best = null;
        double score = Double.MAX_VALUE;
        for (Player p : mc.level.players()) {
            if (!eligible(mc,p)) continue;
            var box = p.getBoundingBox();
            var hit = box.clip(eye,end);
            double penalty = hit.isPresent() ? 0 : 2500;
            if (hit.isEmpty()) hit = box.inflate(0.22).clip(eye,end);
            if (hit.isEmpty()) continue;
            double cost = penalty + eye.distanceToSqr(hit.get());
            if (cost < score && mc.player.hasLineOfSight(p)) {
                best=p;
                score=cost;
            }
        }
        return best;
    }

    public static boolean selected(String name) {
        var focus=target;
        return focus!=null && focus.selected().values().stream().anyMatch(name::equalsIgnoreCase);
    }

    public static boolean select(Minecraft mc, String name) {
        return change(mc,name,false);
    }

    public static boolean change(Minecraft mc,String name,boolean fromChat) {
        if(mc.player==null || mc.level==null || mc.getConnection()==null || !ActionsManager.config.modEnabled)return false;
        var info=PlayerLookup.byName(name);
        if(info==null)return false;
        var profile=info.getProfile();
        if(profile.id().equals(mc.player.getUUID()))return false;
        var old=target;
        boolean removing=old!=null && old.selected().containsKey(profile.id());
        if(!removing && !fromChat && (!(mc.level.getEntity(profile.id()) instanceof Player p) || !eligible(mc,p)
                || !mc.player.hasLineOfSight(p) || mc.player.distanceToSqr(p)>48*48))return false;
        var ids=online(mc);
        var next=old==null?new FocusSession(profile.id(),profile.name(),ids)
            :old.toggle(profile.id(),profile.name());
        target=next!=null && old!=null?next.refresh(ids):next;
        refresh=0;
        return true;
    }

    public static void toggle(Minecraft mc) {
        if (target != null) { clear(); return; }
        if (mc.level == null || mc.player == null || mc.getConnection() == null || !ActionsManager.config.modEnabled) return;
        Player player = aimed(mc);
        if (player == null) {
            mc.gui.hud.setOverlayMessage(Component.translatable("smthsmoderation.focus.aim"), false);
            return;
        }
        target = new FocusSession(player.getUUID(),player.getGameProfile().name(),online(mc));
        refresh=0;
    }

    public static void tick(Minecraft mc) {
        var focus=target;
        if (focus==null) return;
        if (!ActionsManager.config.modEnabled || mc.level==null || mc.player==null || mc.getConnection()==null) {
            clear();
        } else if (++refresh>=10) {
            target=focus.refresh(online(mc));
            refresh=0;
        }
    }

    public static boolean open(Minecraft mc) {
        tick(mc);
        var focus=target;
        if(focus==null)return false;
        mc.gui.setScreen(new ModerationScreen(focus.name(),null));
        return true;
    }

    public static short[] filter(UUID speaker,short[] audio) {
        var focus=target;
        return focus!=null && ActionsManager.config.modEnabled && ActionsManager.config.voice.enabled
            && ActionsManager.config.voice.focusAudio ? focus.filter(speaker,audio,ActionsManager.config.voice.focusOtherVolume) : audio;
    }

    public static void draw(GuiGraphicsExtractor g,DeltaTracker delta) {
        var mc=Minecraft.getInstance();
        var focus=target;
        if(focus==null || mc.gui.hud.isHidden() || (mc.gui.screen()!=null && !(mc.gui.screen() instanceof net.minecraft.client.gui.screens.ChatScreen)))return;
        var cfg=ActionsManager.config.voice;
        String label=connected && cfg.enabled && cfg.focusAudio && cfg.focusOtherVolume==0 ? "solo" : "target";
        int count=focus.selected().size();
        int shown=Math.min(count,8);
        String title=Component.translatable("smthsmoderation.focus."+label).getString()
            +(count==1?"  "+focus.name():count>shown?"  +"+(count-shown):"");
        String hint=key.getTranslatedKeyMessage().getString()+"  ×";
        int width=mc.font.width(title)+mc.font.width(hint)+54+22*(shown-1);
        var slot=ActionsManager.config.hud.focus;
        float scale=slot.scale(g.guiWidth(),g.guiHeight(),width,26);
        int left=slot.left(g.guiWidth(),width,scale,(g.guiWidth()-Math.round(width*scale))/2);
        int top=slot.top(g.guiHeight(),26,scale,7);
        g.pose().pushMatrix();
        g.pose().translate(left,top).scale(scale,scale).translate(0,-7);
        int x=0;
        Ui.box(g,x,7,width,26,Ui.BACKGROUND,Ui.OUTLINE);
        g.fill(x,7,x+2,33,0xFF79B9FF);
        int offset=7;
        for(var id:focus.selected().keySet()){
            var info=mc.getConnection()==null?null:mc.getConnection().getPlayerInfo(id);
            if(info!=null){
                int tint=VoiceMonitor.glowColor(id);
                if(tint!=0)g.fill(offset-1,10,offset+19,30,tint);
                Ui.head(g,info.getSkin().body().texturePath(),offset,11,18);
            }
            offset+=22;
            if(offset>=7+shown*22)break;
        }
        g.text(mc.font,title,offset+2,16,Ui.TEXT,false);
        g.text(mc.font,hint,x+width-mc.font.width(hint)-8,16,0xFF94C8FF,false);
        g.pose().popMatrix();
    }
}
