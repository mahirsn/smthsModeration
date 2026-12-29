package com.smths.tespecial;

import com.google.gson.*;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.*;

final class TeClient {
    enum Service {
        PANEL("https://panel.tesmp.net/api/mod/v1/"),
        SUPPORT("https://support.tesmp.net/api/v1/mod/");
        final String base;
        Service(String base) { this.base=base; }
    }
    interface Transport {
        CompletableFuture<JsonObject> send(Service service, String path, String token, String code);
    }
    static final String VERSION="1.10.0-26.3";
    static final Gson JSON=new Gson();
    static final class Failure extends RuntimeException {
        final String key;
        Failure(String key) { super(key); this.key=key; }
    }
    static boolean trusted(String server) {
        return server!=null && server.trim().matches("(?i)([a-z0-9-]+[.])*tesmp[.]net[.]?(:[0-9]{1,5})?");
    }
    static String field(JsonObject o,String key) {
        if(o==null || !o.has(key) || !o.get(key).isJsonPrimitive()) return "";
        return o.get(key).getAsString();
    }
    static String hello() {
        return JSON.toJson(Map.of("v",1,"type","hello","mod",VERSION));
    }
    private static final class Network {
        static final HttpClient HTTP=HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER)
            .connectTimeout(Duration.ofSeconds(8)).build();
    }
    static CompletableFuture<JsonObject> request(Service service,String path,String token,String code) {
        var builder=HttpRequest.newBuilder(URI.create(service.base+path)).timeout(Duration.ofSeconds(15))
            .header("User-Agent","TESpecial/"+VERSION).header("Accept","application/json");
        if(token!=null) builder.header("Authorization","Bearer "+token);
        if(code!=null) builder.header("Content-Type","application/json").POST(
            HttpRequest.BodyPublishers.ofString(JSON.toJson(Map.of("code",code,"mod",VERSION))));
        else if(path.equals("session")) builder.DELETE();
        return Network.HTTP.sendAsync(builder.build(),HttpResponse.BodyHandlers.limiting(
            HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8),4*1024*1024))
            .orTimeout(20,TimeUnit.SECONDS).thenApply(reply -> {
                if(reply.statusCode()==401) throw new Failure("expired");
                if(reply.statusCode()==403) throw new Failure("denied");
                if(reply.statusCode()/100!=2) throw new Failure("offline");
                if(code==null && path.equals("session")) return new JsonObject();
                return JsonParser.parseString(reply.body()).getAsJsonObject();
            });
    }

    // All state transitions including HTTP completions run on the client thread.
    private final Transport transport;
    private final Executor game;
    private String token;
    private long expires;
    private int visit;
    private CompletableFuture<Void> login;
    private boolean awaitingCode;

    TeClient(Transport transport,Executor game) { this.transport=transport; this.game=game; }

    CompletableFuture<Void> connect(Runnable greet) {
        if(token!=null && System.nanoTime()<expires) return CompletableFuture.completedFuture(null);
        if(login!=null) return login;
        if(token!=null) close();
        var pending=new CompletableFuture<Void>();
        login=pending;
        awaitingCode=true;
        CompletableFuture.delayedExecutor(6,TimeUnit.SECONDS,game).execute(()->{
            if(login==pending && awaitingCode) reject("timeout");
        });
        try { greet.run(); } catch(RuntimeException e) { reject("offline"); }
        return pending;
    }
    private void reject(String key) {
        var pending=login;
        login=null;
        awaitingCode=false;
        if(pending!=null) pending.completeExceptionally(new Failure(key));
    }
    void receive(String payload) {
        if(!awaitingCode || payload.length()>1024) return;
        JsonObject msg;
        try { msg=JsonParser.parseString(payload).getAsJsonObject(); }
        catch(RuntimeException e) { return; }
        if(!field(msg,"v").equals("1")) return;
        String type=field(msg,"type");
        if(type.equals("wait") || type.equals("failed")) { reject("wait"); return; }
        String code=field(msg,"code");
        if(!type.equals("code") || !code.matches("[a-zA-Z0-9-]{4,64}")) return;
        awaitingCode=false;
        var pending=login;
        transport.send(Service.PANEL,"session",null,code).whenCompleteAsync((answer,error)->{
            String issued=field(answer,"token");
            boolean valid=issued.matches("[!-~]{8,1024}");
            if(pending!=login) {
                if(valid) transport.send(Service.PANEL,"session",issued,null);
                return;
            }
            login=null;
            if(error!=null) { pending.completeExceptionally(error); return; }
            if(!valid) { pending.completeExceptionally(new Failure("denied")); return; }
            token=issued;
            long seconds;
            try { seconds=Long.parseLong(field(answer,"expires_in")); }
            catch(NumberFormatException e) { seconds=60; }
            expires=System.nanoTime()+TimeUnit.SECONDS.toNanos(Math.clamp(seconds,1,86400));
            pending.complete(null);
        },game);
    }
    CompletableFuture<JsonObject> get(Service service,String path) {
        if(token==null || System.nanoTime()>=expires) return CompletableFuture.failedFuture(new Failure("expired"));
        int current=visit;
        return transport.send(service,path,token,null).handleAsync((answer,error)->{
            if(current!=visit) throw new Failure("expired");
            if(error!=null) {
                Throwable cause=error instanceof CompletionException ? error.getCause():error;
                if(cause instanceof Failure f) {
                    if(f.key.equals("expired")) close();
                    throw f;
                }
                throw new Failure("offline");
            }
            return answer;
        },game);
    }
    void close() {
        ++visit;
        String old=token;
        token=null;
        reject("expired");
        if(old!=null) transport.send(Service.PANEL,"session",old,null);
    }
}
