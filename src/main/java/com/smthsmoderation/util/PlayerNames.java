package com.smthsmoderation.util;

import java.util.regex.Pattern;

/** Keep the Floodgate prefix in lookups and command arguments. */
public final class PlayerNames {
    private PlayerNames() {}
    private static final Pattern NAME=Pattern.compile("[a-zA-Z0-9_]{3,16}|[.][a-zA-Z0-9_]{1,16}");
    public static boolean valid(String name) {
        return name!=null && NAME.matcher(name).matches();
    }
    private static final Pattern TOKEN=Pattern.compile("[.]?[a-zA-Z0-9_]+");
    public static String at(String text,int offset){
        var m=TOKEN.matcher(text);
        while(m.find()){
            if(m.start()>offset)break;
            if(offset<m.end() && valid(m.group()))return m.group();
        }
        return null;
    }
}
