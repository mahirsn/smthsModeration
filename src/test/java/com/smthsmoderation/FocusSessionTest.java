package com.smthsmoderation;

import com.smthsmoderation.voice.FocusSession;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class FocusSessionTest {
    private final UUID atlas=UUID.randomUUID(), mira=UUID.randomUUID();
    private final FocusSession focus=new FocusSession(atlas,"Atlas",Set.of(atlas,mira));

    @Test void onlyOtherPlayersAreSilenced() {
        short[] input={-124,50,3000,22};
        assertSame(input,focus.filter(atlas,input,0));
        assertArrayEquals(new short[input.length],focus.filter(mira,input,0));
        assertEquals(-124,input[0]);
    }
    @Test void unlistedChannelsAndEndOfSpeechArePreserved() {
        short[] input={500};
        assertSame(input,focus.filter(UUID.randomUUID(),input,0));
        assertSame(input,focus.filter(null,input,0));
        assertNull(focus.filter(mira,null,0));
        short[] end={};
        assertSame(end,focus.filter(mira,end,0));
    }
    @Test void scalesPlaybackWithoutTouchingAnalysisOrTarget() {
        short[] audio={-30000,0,10000,200};
        assertArrayEquals(new short[]{-4500,0,1500,30},focus.filter(mira,audio,15));
        assertEquals(-30000,audio[0]);
        assertSame(audio,focus.filter(atlas,audio,15));
        assertSame(audio,focus.filter(mira,audio,100));
        assertSame(audio,focus.filter(mira,audio,150));
    }
    @Test void audioThreadSeesStableSnapshot() {
        var online=new HashSet<>(Set.of(atlas,mira));
        var snapshot=new FocusSession(atlas,"Atlas",online);
        online.clear();
        assertTrue(snapshot.suppress(mira));
    }
    @Test void groupPreservesVoicesAndRemovesOfflineMembers() {
        UUID other=UUID.randomUUID();
        var group=focus.toggle(mira,"Mira").refresh(Set.of(atlas,mira,other));
        short[] pcm={1000};
        assertSame(pcm,group.filter(mira,pcm,15));
        assertSame(pcm,group.filter(atlas,pcm,15));
        assertArrayEquals(new short[]{150},group.filter(other,pcm,15));
        assertEquals("Mira",group.name());
        assertEquals("Atlas",group.toggle(mira,"Mira").name());
        assertEquals("Mira",group.refresh(Set.of(mira)).name());
        assertNull(group.refresh(Set.of(other)));
        assertNull(focus.toggle(atlas,"Atlas"));
        assertTrue(focus.suppress(mira));
    }
}
