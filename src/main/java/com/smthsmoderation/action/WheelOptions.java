package com.smthsmoderation.action;
import com.smthsmoderation.config.ModerationAction;
import java.util.*;
public final class WheelOptions {
    public static List<ModerationAction> actions(List<ModerationAction> all){
        return all.stream().filter(a->a.isVisible && a.wheel).toList();
    }

    /** Four editable positions per page. Old configurations use action order. */
    public static List<ModerationAction> layout(List<ModerationAction> all){
        var visible=actions(all);
        var slots=new ArrayList<ModerationAction>(Collections.nCopies(Math.max(1,visible.size())*4,null));
        var pending=new ArrayList<ModerationAction>();
        for(var a:visible){
            if(a.wheelSlot<0 || a.wheelSlot>=slots.size() || slots.get(a.wheelSlot)!=null)pending.add(a);
            else slots.set(a.wheelSlot,a);
        }
        int index=0;
        for(var a:pending){
            while(slots.get(index)!=null)index++;
            slots.set(index++,a);
        }
        return compact(slots);
    }

    private static List<ModerationAction> compact(List<ModerationAction> slots){
        var result=new ArrayList<ModerationAction>();
        for(int i=0;i<slots.size();i+=4){
            var page=slots.subList(i,i+4);
            if(page.stream().anyMatch(Objects::nonNull))result.addAll(page);
        }
        if(result.isEmpty())result.addAll(Collections.nCopies(4,null));
        return result;
    }

    public static void assign(List<ModerationAction> all,int position,ModerationAction next){
        var slots=layout(all);
        if(position<0 || position>=slots.size()+4 || (next!=null && (!next.isVisible || !all.contains(next))))
            throw new IllegalArgumentException("Invalid wheel assignment");
        if(position>=slots.size())slots.addAll(Collections.nCopies(4,null));
        int original=next==null?-1:slots.indexOf(next);
        var previous=slots.set(position,next);
        if(original>=0 && original!=position)slots.set(original,previous);
        else if(previous!=null && previous!=next){
            previous.wheel=false;
            previous.wheelSlot=-1;
        }
        var saved=compact(slots);
        for(int i=0;i<saved.size();i++){
            var a=saved.get(i);
            if(a!=null){a.wheel=true;a.wheelSlot=i;}
        }
    }

    public static boolean validTime(String value){
        return value!=null && value.matches("(?i)([1-9][0-9]*[smhdwy])+");
    }

    public static List<String> options(ModerationAction action,String key){
        if(key.equals("duration") && !action.wheelDurations.isBlank())
            return Arrays.stream(action.wheelDurations.split(",")).map(String::trim)
                .filter(v->!v.isEmpty()).distinct().toList();
        return action.variables.stream().filter(v->key.equals(v.name))
            .flatMap(v->v.getPresetList().stream()).distinct().toList();
    }

    public static String next(ModerationAction action,Map<String,String> values){
        for(String key:List.of("duration","reason"))
            if(action.commandTemplate.contains("%"+key+"%") && !values.containsKey(key)
                && (key.equals("duration") || !options(action,key).isEmpty()))return key;
        return null;
    }

    public static boolean complete(ModerationAction action,Map<String,String> values){
        return action.variables.stream().noneMatch(v->v.isRequired && values.getOrDefault(v.name,"").isBlank())
            && (!action.commandTemplate.contains("%duration%") || !values.getOrDefault("duration","").isBlank());
    }

    public static boolean quick(ModerationAction action){
        return action.commandTemplate.contains("%duration%") && validTime(action.quickDuration)
            && complete(action,Map.of("duration",action.quickDuration));
    }
}
