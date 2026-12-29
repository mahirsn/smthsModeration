package com.smthsmoderation.voice;

import java.util.Set;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.Collections;
import java.util.UUID;

/** One immutable snapshot for both the audio callback and client thread. */
public record FocusSession(java.util.SequencedMap<UUID,String> selected, Set<UUID> players) {
    public FocusSession {
        if(selected.isEmpty())throw new IllegalArgumentException("Empty focus");
        selected=Collections.unmodifiableSequencedMap(new LinkedHashMap<>(selected));
        players = Set.copyOf(players);
    }

    public FocusSession(UUID id,String name,Set<UUID> players){
        this(new LinkedHashMap<>(Map.of(id,name)),players);
    }

    public FocusSession toggle(UUID id,String name){
        var next=new LinkedHashMap<>(selected);
        if(next.remove(id)==null)next.put(id,name);
        return next.isEmpty()?null:new FocusSession(next,players);
    }

    public FocusSession refresh(Set<UUID> online){
        var next=new LinkedHashMap<>(selected);
        next.keySet().retainAll(online);
        return next.isEmpty()?null:new FocusSession(next,online);
    }

    public String name(){
        return selected.lastEntry().getValue();
    }

    public boolean suppress(UUID source) {
        return source != null && !selected.containsKey(source) && players.contains(source);
    }

    /** Scale playback only. Voice analysis always sees the original PCM. */
    public short[] filter(UUID source, short[] samples, int remainingPercent) {
        if (samples == null || samples.length == 0 || remainingPercent >= 100 || !suppress(source)) return samples;
        short[] output = new short[samples.length];
        if (remainingPercent <= 0) return output;
        float gain = remainingPercent / 100f;
        for (int i = 0; i < samples.length; i++) output[i] = (short)Math.round(samples[i] * gain);
        return output;
    }
}
