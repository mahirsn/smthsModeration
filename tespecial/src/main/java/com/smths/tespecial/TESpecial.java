package com.smths.tespecial;

import com.google.gson.*;
import com.smthsmoderation.api.PlayerTools;
import com.smthsmoderation.config.ActionsManager;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import java.util.*;
import java.util.concurrent.*;
import static com.smths.tespecial.TeClient.Service.*;
import static com.smths.tespecial.TeClient.field;

public final class TESpecial implements PlayerTools, ClientModInitializer {
    private static final TeClient client=new TeClient(TeClient::request, task->Minecraft.getInstance().execute(task));
    private static boolean registered;
    private static int generation;
    private static List<Row> view=List.of();
    private static final int BLUE=0xFF77ADFA, GREY=0xFFB8C0CA;

    private static Component tr(String key){return Component.translatable("tespecial."+key);}
    private static Tab tab(String key){return new Tab(tr(key),tr("empty"));}
    private static final List<Tab> TABS=List.of(tab("reports"),tab("tickets"),tab("player"));
    @Override public List<Tab> tabs(){return TABS;}
    @Override public List<Row> rows(int tab,String selected){return view;}

    @Override public void onInitializeClient(){
        if(FabricLoader.getInstance().isModLoaded("tesmp-moderation")) return;
        PayloadTypeRegistry.serverboundPlay().register(StaffMessage.ID,StaffMessage.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(StaffMessage.ID,StaffMessage.CODEC);
        registered=ClientPlayNetworking.registerGlobalReceiver(StaffMessage.ID,(packet,context)->{
            if(allowed()) client.receive(packet.data());
        });
    }
    private static boolean allowed(){
        var mc=Minecraft.getInstance();
        var server=mc.getCurrentServer();
        return registered && mc.getConnection()!=null && server!=null && ActionsManager.config.modEnabled
            && TeClient.trusted(server.ip) && ClientPlayNetworking.canSend(StaffMessage.ID);
    }
    @Override public void disconnect(){
        generation++;
        view=List.of();
        client.close();
    }
    private static Row message(String key){return new Row(null,tr(key),GREY,"");}
    private static Row line(String text,String action){
        String clean=text.replaceAll("[§\\p{Cntrl}]"," ").strip();
        if(clean.length()>1200) clean=clean.substring(0,1200)+"…";
        return new Row(null,Component.literal(clean),action.isEmpty()?GREY:BLUE,action);
    }
    private static JsonArray list(JsonObject o,String name){
        return o.has(name) && o.get(name).isJsonArray()?o.getAsJsonArray(name):new JsonArray();
    }
    private static boolean yes(JsonObject o,String key){return "true".equals(field(o,key));}
    private static String person(JsonObject o,String key){
        return o.has(key) && o.get(key).isJsonObject()?field(o.getAsJsonObject(key),"name"):"";
    }
    private static void lines(List<Row> rows,JsonObject data,String key){
        for(var item:list(data,key)){
            var o=item.getAsJsonObject();
            rows.add(line(field(o,"server")+"  ·  "+field(o,"text"),""));
        }
    }

    @Override public void open(int tab,String player,String action){
        int current=++generation;
        if(!allowed()){
            disconnect();
            view=List.of(message(registered?"unavailable":"conflict"));
            return;
        }
        view=List.of(message("loading"));
        client.connect(()->ClientPlayNetworking.send(new StaffMessage(TeClient.hello())))
            .thenCompose(v->{
                if(current!=generation || !allowed()) throw new TeClient.Failure("expired");
                String choice=action==null?"":action;
                return switch(tab){
                    case 0 -> reports(choice);
                    case 1 -> tickets(choice);
                    default -> player(player,choice);
                };
            }).whenComplete((result,error)->{
                if(current!=generation) return;
                if(!allowed()){disconnect();return;}
                if(error==null){view=List.copyOf(result);return;}
                Throwable cause=error instanceof CompletionException?error.getCause():error;
                view=List.of(message(cause instanceof TeClient.Failure f?f.key:"offline"));
            });
    }

    private record Page(int index,String top) {
        static Page read(String action) {
            if(!action.startsWith("older/")) return new Page(1,"");
            String[] parts=action.split("/",3);
            return new Page(Integer.parseInt(parts[1]),parts[2]);
        }
        String query(){
            return "page="+index+(top.isEmpty()?"":"&top="+java.net.URLEncoder.encode(top,java.nio.charset.StandardCharsets.UTF_8));
        }
        void next(List<Row> rows,JsonObject data){
            JsonObject meta=data.has("pages") && data.get("pages").isJsonObject()?data.getAsJsonObject("pages"):null;
            if(yes(meta,"older") || yes(data,"more")){
                String anchor=field(meta,"top");
                rows.add(new Row(null,tr("more"),BLUE,"older/"+(index+1)+"/"+(anchor.isEmpty()?top:anchor)));
            }
        }
    }

    private static CompletableFuture<List<Row>> reports(String action){
        Page page=Page.read(action);
        boolean detail=action.matches("[0-9]+");
        String path=detail?"reports/"+action:"reports?list=waiting&"+page.query();
        return client.get(PANEL,path).thenApply(data->{
            List<Row> rows=new ArrayList<>();
            if(detail){
                rows.add(new Row(null,tr("return"),BLUE,"list"));
                var r=data.getAsJsonObject("report");
                rows.add(line("#"+action+"  "+person(r,"reporter")+" → "+person(r,"target"),""));
                rows.add(line(field(r,"reason_label")+"  "+field(r,"details"),""));
                lines(rows,data,"lines");
                lines(rows,data,"chat");
            }else for(var item:list(data,"reports")){
                var r=item.getAsJsonObject();
                String id=field(r,"id");
                if(id.matches("[0-9]+")) rows.add(line("#"+id+"  "+person(r,"target")+"  ·  "+field(r,"reason_label"),id));
            }
            page.next(rows,data);
            return rows;
        });
    }

    private static CompletableFuture<List<Row>> tickets(String action){
        Page page=Page.read(action);
        boolean detail=action.matches("[0-9]+");
        String path=detail?"tickets/"+action:"tickets?"+page.query();
        return client.get(SUPPORT,path).thenApply(data->{
            List<Row> rows=new ArrayList<>();
            if(detail){
                rows.add(new Row(null,tr("return"),BLUE,"list"));
                rows.add(line("#"+action+"  "+field(data.getAsJsonObject("ticket"),"title"),""));
                for(var item:list(data,"messages")){
                    var m=item.getAsJsonObject();
                    rows.add(line(field(m,"author")+"  ·  "+field(m,"body"),""));
                }
            }else for(var item:list(data,"tickets")){
                var t=item.getAsJsonObject();
                String id=field(t,"id");
                if(id.matches("[0-9]+")) rows.add(line("#"+id+"  "+field(t,"player")+"  ·  "+field(t,"title"),
                    yes(t,"readable")?id:""));
            }
            page.next(rows,data);
            return rows;
        });
    }

    private static CompletableFuture<List<Row>> player(String name,String action){
        Page page=Page.read(action);
        boolean chat=action.equals("chat") || page.index()>1;
        if(!com.smthsmoderation.util.PlayerNames.valid(name)) throw new TeClient.Failure("missing");
        return client.get(PANEL,"players?name="+name).thenCompose(data->{
            for(var item:list(data,"players")){
                var p=item.getAsJsonObject();
                String id=field(p,"id");
                if(!name.equalsIgnoreCase(field(p,"name")) || !id.matches("[A-Za-z0-9_-]{1,64}")) continue;
                if(chat) return client.get(PANEL,"me").thenCompose(me->{
                    if(!yes(me.getAsJsonObject("may"),"messages")) throw new TeClient.Failure("denied");
                    return client.get(PANEL,"players/"+id+"/chat?"+page.query());
                });
                return client.get(PANEL,"players/"+id);
            }
            throw new TeClient.Failure("missing");
        }).thenApply(data->{
            List<Row> rows=new ArrayList<>();
            if(chat){
                rows.add(new Row(null,tr("return"),BLUE,"card"));
                lines(rows,data,"lines");
            }else{
                rows.add(new Row(null,tr("chat"),BLUE,"chat"));
                rows.add(message(yes(data,"muted")?"muted":"clear"));
                for(var item:list(data,"punishments")){
                    var p=item.getAsJsonObject();
                    rows.add(line((yes(p,"active")?"● ":"")+field(p,"kind")+"  ·  "+field(p,"reason")+"  ·  "+field(p,"staff"),""));
                }
            }
            page.next(rows,data);
            return rows;
        });
    }
}
