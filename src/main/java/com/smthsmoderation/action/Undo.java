package com.smthsmoderation.action;

import com.smthsmoderation.util.PlayerNames;
import java.util.*;

/** One short-lived command preview per target. Server acceptance cannot be inferred. */
public final class Undo {
    public static final Undo SESSION=new Undo();
    public record Entry(String name,String action,String command,long until){}
    private final Map<String,Entry> recent=new HashMap<>();

    public static boolean valid(String template) {
        return template!=null && template.contains("%player%") && !template.contains("\n")
            && !template.contains("\r") && !template.replace("%player%","").contains("%")
            && template.trim().matches("/?[a-zA-Z0-9_:.-]+ +.+");
    }
    public void record(String name,String action,String template,long now){
        recent.values().removeIf(e->e.until()<=now);
        if(!PlayerNames.valid(name)) return;
        String key=name.toLowerCase(Locale.ROOT);
        recent.remove(key);
        if(!valid(template))return;
        String cmd=CommandTemplate.fill(template,name,Map.of());
        recent.put(key,new Entry(name,action,cmd,now+60000));
    }
    public Entry get(String name,long now){
        var e=recent.get(name.toLowerCase(Locale.ROOT));
        return e!=null && now<e.until()?e:null;
    }
    public boolean consume(Entry entry,long now){
        if(entry==null || get(entry.name(),now)!=entry)return false;
        recent.remove(entry.name().toLowerCase(Locale.ROOT));
        return true;
    }
    public void clear(){recent.clear();}
}
