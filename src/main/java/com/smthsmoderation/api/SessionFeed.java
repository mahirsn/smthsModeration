package com.smthsmoderation.api;

import java.util.*;
import java.util.regex.Pattern;

/** Ephemeral sender-indexed chat. Never infer a sender from a mention in the body. */
public final class SessionFeed {
    private record Message(String author, String text) {}
    private final ArrayDeque<Message> messages=new ArrayDeque<>();
    private static final Pattern VANILLA=Pattern.compile("^<([^> ]{1,17})> +(.+)$");
    public void add(String author,String message){
        if(author==null || message==null || message.isBlank())return;
        if(messages.size()==200)messages.removeLast();
        messages.addFirst(new Message(author,message));
    }
    public void system(String message){
        var match=VANILLA.matcher(message);
        if(match.matches() && com.smthsmoderation.util.PlayerNames.valid(match.group(1)))add(match.group(1),match.group(2));
    }
    public List<String> from(String author){
        return messages.stream().filter(m->m.author.equalsIgnoreCase(author)).map(Message::text).toList();
    }
    public void clear(){messages.clear();}
    public static String direction(double dx,double dz,float yaw){
        double relative=Math.atan2(-dx,dz)-Math.toRadians(yaw);
        int quadrant=Math.floorMod((int)Math.round(relative/(Math.PI/2)),4);
        return switch(quadrant){case 0->"front";case 1->"right";case 2->"back";default->"left";};
    }
}
