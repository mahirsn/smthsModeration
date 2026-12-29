package com.smthsmoderation.voice;

import com.smthsmoderation.config.ModConfig;
import org.junit.jupiter.api.Test;
import java.util.Arrays;
import static com.smthsmoderation.voice.AlertWindow.Change.*;
import static org.junit.jupiter.api.Assertions.*;

class TierTest {
    final ModConfig.Voice cfg=new ModConfig.Voice();
    final VoiceAnalyzer analyzer=new VoiceAnalyzer();
    long now=1000;
    int play(int db,int frames){
        short[] pcm=new short[960];
        Arrays.fill(pcm,(short)Math.round(32767*Math.pow(10,db/20.0)));
        int alerts=0;
        for(int i=0;i<frames;i++)
            if(analyzer.push(pcm,now+=20,cfg).contains(VoiceAnalyzer.Alert.LOUD)) alerts++;
        return alerts;
    }
    @Test void defaultLevelsAndDurations(){
        int[] duration={75,20,10,5}, db={-17,-14,-9,-5};
        for(int i=0;i<4;i++){
            now+=1000;
            assertEquals(0,play(db[i],duration[i]-1));
            assertEquals(1,play(db[i],1));
            assertEquals(i+1,analyzer.tier(now));
        }
    }
    @Test void levelOneOnlyShowsOnMeterByDefault(){
        play(-17,80);
        assertEquals(1,analyzer.tier(now));
        assertEquals(SKIP,AlertWindow.decide(null,now,3000,1,cfg.minAlertLevel));
        assertEquals(NEW,AlertWindow.decide(null,now,3000,1,1));
    }
    @Test void escalationAndContinuousSpeech(){
        assertEquals(1,play(-14,20));
        var last=new AlertWindow(now,2);
        assertEquals(1,play(-5,5));
        assertEquals(UPGRADE,AlertWindow.decide(last,now,3000,analyzer.tier(now),2));
        assertEquals(0,play(-5,200));
        assertEquals(4,analyzer.tier(now));
        assertEquals(SKIP,AlertWindow.decide(last,last.start()+2500,3000,2,2));
        assertEquals(NEW,AlertWindow.decide(last,last.start()+3000,3000,2,2));
    }
    @Test void independentCustomThresholdAndDuration(){
        cfg.level3Db=-11;
        cfg.level3Seconds=0.16;
        assertEquals(0,play(-10,7));
        assertEquals(1,play(-10,1));
        assertEquals(3,analyzer.tier(now));
        assertEquals(0,analyzer.tier(now+300));
    }
    @Test void fallingBackDoesNotGenerateAnotherAlert(){
        assertEquals(1,play(-5,160));
        assertEquals(0,play(-14,60));
        assertEquals(2,analyzer.tier(now));
    }
    @Test void separatedPeaksDoNotCombine(){
        for(int i=0;i<10;i++){
            assertEquals(0,play(-4,4));
            now+=500;
        }
    }
}
