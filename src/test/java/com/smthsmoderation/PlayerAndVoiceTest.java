package com.smthsmoderation;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.smthsmoderation.util.PlayerNames;
import com.smthsmoderation.action.CommandTemplate;
import com.smthsmoderation.api.SessionFeed;
import com.smthsmoderation.config.ModConfig;
import com.smthsmoderation.voice.VoiceAnalyzer;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class PlayerAndVoiceTest {
    @Test void bedrockNameSurvivesParsingAndCommands() throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        String name=".Bedrock_12345678";
        assertTrue(PlayerNames.valid(name));
        assertEquals(name,StringArgumentType.word().parse(new StringReader(name)));
        assertEquals("/warn "+name+" spam",CommandTemplate.fill("/warn %player% %reason%",name,Map.of("reason","spam")));
        assertTrue(PlayerNames.valid(".A"));
        assertTrue(PlayerNames.valid("Atlas"));
        for(String invalid:List.of(".","..Atlas","A.B",".Atlas test","@a","/ban","Atlas!","AB",name+"0"))
            assertFalse(PlayerNames.valid(invalid),invalid);
    }

    @Test void distinguishesPrefixedChat() {
        var feed=new SessionFeed();
        feed.system("<.Atlas> bedrock");
        feed.system("<Atlas> java");
        assertEquals(List.of("bedrock"),feed.from(".atlas"));
        assertEquals(List.of("java"),feed.from("Atlas"));
    }

    @Test void outlineIsIndependentOfAlerts() {
        var voice=new ModConfig.Voice();
        voice.loudDb=-5;
        assertTrue(voice.outlineAt(-39));
        voice.limitGlow=true;
        assertFalse(voice.outlineAt(-15.01));
        assertTrue(voice.outlineAt(-15));
        assertTrue(voice.outlineAt(-10));
        voice.glow=false;
        assertFalse(voice.outlineAt(-3));
    }

    @Test void defaultAlertIgnoresBriefPeak() {
        var voice=new ModConfig.Voice();
        var analyzer=new VoiceAnalyzer();
        short[] frame=new short[960];
        Arrays.fill(frame,(short)10000);
        for(int i=1;i<=20;i++)
            assertEquals(i==20,analyzer.push(frame,i*20,voice.loudDb,voice.loudSeconds).contains(VoiceAnalyzer.Alert.LOUD));
    }
}
