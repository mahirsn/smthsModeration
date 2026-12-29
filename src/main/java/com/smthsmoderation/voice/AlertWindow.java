package com.smthsmoderation.voice;

/** Per speaker and alert type. Escalation updates the card without another ping. */
public record AlertWindow(long start, int tier) {
    public enum Change { NEW, UPGRADE, SKIP }

    public static Change decide(AlertWindow previous,long now,long cooldown,int tier,int minimum){
        if(tier>0 && tier<minimum) return Change.SKIP;
        if(previous==null || now-previous.start>=cooldown) return Change.NEW;
        return tier>previous.tier ? Change.UPGRADE : Change.SKIP;
    }

    public static int color(int tier){
        return switch(tier){
            case 1 -> 0xFFFFFFFF;
            case 2 -> 0xFFFFDB57;
            case 3 -> 0xFFFF9843;
            case 4 -> 0xFFFF5353;
            default -> 0xFFCC94FF;
        };
    }
}
