package com.smthsmoderation.config;

import com.smthsmoderation.action.WheelOptions;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WheelDefaultsTest {
    @Test void quickDurationsAndConfirmations() {
        var wheel = WheelOptions.actions(ActionsManager.createDefaults());
        assertEquals(List.of("warn","mute","ban","ipban"),wheel.stream().map(a->a.type).toList());
        assertEquals(List.of("","15m","1d","1d"),wheel.stream().map(a->a.quickDuration).toList());
        assertEquals(List.of(false,true,true,true),wheel.stream().map(WheelOptions::quick).toList());
        assertEquals(List.of(false,false,true,true),wheel.stream().map(a->a.requiresConfirmation).toList());
    }
    @Test void removeAndReplaceKeepsOtherSlotsAndCommands(){
        var all=ActionsManager.createDefaults();
        var mute=all.get(1);
        WheelOptions.assign(all,1,null);
        var slots=WheelOptions.layout(all);
        assertNull(slots.get(1));
        assertSame(all.get(2),slots.get(2));
        assertTrue(mute.isVisible);
        assertFalse(mute.wheel);
        assertEquals("15m",mute.quickDuration);
        WheelOptions.assign(all,1,all.get(4));
        assertSame(all.get(4),WheelOptions.layout(all).get(1));
        assertSame(mute,all.get(1));
    }
    @Test void swapAndPageRoundTrip(){
        var all=ActionsManager.createDefaults();
        WheelOptions.assign(all,0,all.get(3));
        WheelOptions.assign(all,7,all.get(4));
        var gson=new com.google.gson.Gson();
        var restored=List.of(gson.fromJson(gson.toJson(all),ModerationAction[].class));
        var slots=WheelOptions.layout(restored);
        assertEquals("ipban",slots.get(0).type);
        assertEquals("warn",slots.get(3).type);
        assertEquals("tp",slots.get(7).type);
        WheelOptions.assign(restored,7,null);
        assertEquals(4,WheelOptions.layout(restored).size());
    }
    @Test void hiddenActionsAreNotSelectable(){
        var all=ActionsManager.createDefaults();
        all.get(0).isVisible=false;
        assertFalse(WheelOptions.layout(all).contains(all.get(0)));
        assertThrows(IllegalArgumentException.class,()->WheelOptions.assign(all,1,all.get(0)));
    }
}
