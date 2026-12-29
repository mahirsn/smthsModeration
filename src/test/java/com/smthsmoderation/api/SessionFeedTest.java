package com.smthsmoderation.api;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class SessionFeedTest {
    @Test void separatesAuthorsAndRejectsMentions() {
        var feed = new SessionFeed();
        feed.system("<Mira> Atlas hello");
        feed.system("[server] <Atlas> text");
        feed.system("<Atlas> first");
        feed.add("ATLAS", "second");
        assertEquals(List.of("second","first"), feed.from("Atlas"));
        assertEquals(List.of("Atlas hello"), feed.from("Mira"));
    }

    @Test void capsAndClearsSession() {
        var feed = new SessionFeed();
        for(int i=0;i<=200;i++) feed.add("Atlas", Integer.toString(i));
        var lines=feed.from("Atlas");
        assertEquals(200, lines.size());
        assertEquals("200", lines.getFirst());
        assertEquals("1", lines.getLast());
        feed.clear();
        assertTrue(feed.from("Atlas").isEmpty());
    }

    @Test void followsCameraYaw() {
        assertEquals("front", SessionFeed.direction(0,1,0));
        assertEquals("left", SessionFeed.direction(1,0,0));
        assertEquals("right", SessionFeed.direction(-1,0,0));
        assertEquals("back", SessionFeed.direction(0,-1,0));
        assertEquals("front", SessionFeed.direction(-1,0,450));
        assertEquals("right", SessionFeed.direction(0,1,-90));
    }
}
