package com.smthsmoderation;

import com.smthsmoderation.action.Undo;
import com.smthsmoderation.config.*;
import com.smthsmoderation.action.WheelOptions;
import com.google.gson.Gson;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class QuickToolsTest {
    @Test void undoIsOptionalScopedAndSingleUse(){
        Undo history=new Undo();
        history.record(".Atlas","ban","/unban %player%",10);
        assertNull(history.get("Atlas",20));
        var entry=history.get(".ATLAS",20);
        assertEquals("/unban .Atlas",entry.command());
        assertTrue(history.consume(entry,30));
        assertFalse(history.consume(entry,31));
        history.record(".Atlas","tp","",40);
        assertNull(history.get(".Atlas",41));
    }
    @Test void undoExpiresAndClears(){
        Undo history=new Undo();
        history.record("Atlas","mute","/unmute %player%",1);
        var old=history.get("Atlas",2);
        assertFalse(history.consume(old,60001));
        history.record("Atlas","ban","/unban %player%",62000);
        history.clear();
        assertNull(history.get("Atlas",62001));
        assertFalse(Undo.valid("/unban other"));
        assertFalse(Undo.valid("/unban %player%\n/op x"));
        assertFalse(Undo.valid("/unban %player% %unknown%"));
    }
    @Test void existingConfigAndLayout(){
        var cfg=new Gson().fromJson("{}",ModConfig.class);
        assertEquals(5,cfg.voice.focusOtherVolume);
        assertEquals(25,new Gson().fromJson("{\"voice\":{\"focusOtherVolume\":25}}",ModConfig.class).voice.focusOtherVolume);
        assertTrue(cfg.holdWheelWorld);
        assertTrue(cfg.holdWheelChat);
        var slot=cfg.hud.alerts;
        assertEquals(30,slot.top(300,122,1,30));
        slot.move(1000,1000,500,300,240,122);
        assertEquals(260,slot.left(500,240,1,0));
        assertEquals(78,slot.top(200,122,1,0));
        slot.percent=150;
        assertTrue(slot.scale(300,200,240,122)<=1.25);
    }
    @Test void customWheelDurations(){
        var a=new ModerationAction();
        a.variables.add(new CommandVariable("duration","",false));
        a.wheelDurations="15m, 1h, 1h, ";
        assertTrue(WheelOptions.actions(List.of(a)).isEmpty());
        a.wheel=true;
        assertEquals(List.of("15m","1h"),WheelOptions.options(a,"duration"));
        a.isVisible=false;
        assertTrue(WheelOptions.actions(List.of(a)).isEmpty());
    }
    private ModerationAction mute(){
        var a=new ModerationAction("mute","/mute %player% %duration% %reason%",0,"");
        a.variables.add(new CommandVariable("reason","spam, küfür",false));
        a.variables.add(new CommandVariable("duration","30m,1h",false));
        return a;
    }
    @Test void nestedMute(){
        var a=mute();
        var v=new java.util.LinkedHashMap<String,String>();
        assertEquals("duration",WheelOptions.next(a,v));
        v.put("duration",WheelOptions.options(a,"duration").getFirst());
        assertEquals("reason",WheelOptions.next(a,v));
        v.put("reason",WheelOptions.options(a,"reason").getLast());
        assertNull(WheelOptions.next(a,v));
        assertTrue(WheelOptions.complete(a,v));
        assertEquals("/mute .Atlas 30m küfür",com.smthsmoderation.action.CommandTemplate.fill(a.commandTemplate,".Atlas",v));
    }
    @Test void rightClickRequiresExplicitDuration(){
        var a=mute();
        assertFalse(WheelOptions.quick(a));
        a.quickDuration="15m";
        assertTrue(WheelOptions.quick(a));
        assertEquals("/mute Atlas 15m",com.smthsmoderation.action.CommandTemplate.fill(a.commandTemplate,"Atlas",java.util.Map.of("duration",a.quickDuration)));
        a.variables.getFirst().isRequired=true;
        assertFalse(WheelOptions.quick(a));
        assertFalse(WheelOptions.validTime("15m spam"));
        assertFalse(WheelOptions.validTime("0m"));
    }
}
