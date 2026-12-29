package com.smths.tespecial;

import com.google.gson.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TeClientTest {
    static JsonObject json(String data){return JsonParser.parseString(data).getAsJsonObject();}
    static final String CODE="{\"v\":1,\"type\":\"code\",\"code\":\"TEST-123\"}";
    static final JsonObject SESSION=json("{\"token\":\"test-only\",\"expires_in\":3600}");
    final List<String> calls=new ArrayList<>();
    final CompletableFuture<JsonObject> auth=new CompletableFuture<>();
    final CompletableFuture<JsonObject> reply=new CompletableFuture<>();
    final TeClient client=new TeClient((service,path,token,code)->{
        calls.add(service+" "+path);
        if(code!=null) return auth;
        if(path.equals("session")) return CompletableFuture.completedFuture(new JsonObject());
        assertEquals("test-only",token);
        return reply;
    },Runnable::run);

    @Test void trustsOnlyServerDomain(){
        assertTrue(TeClient.trusted("PLAY.TESMP.NET:25565"));
        assertTrue(TeClient.trusted("tesmp.net"));
        for(String host:List.of("not-tesmp.net","tesmp.net.invalid","tesmp.net/foo","evil@tesmp.net","localhost"))
            assertFalse(TeClient.trusted(host));
    }
    @Test void singleLoginAndSignOut(){
        client.receive(CODE);
        assertTrue(calls.isEmpty());
        var future=client.connect(()->{});
        assertSame(future,client.connect(()->fail("duplicate hello")));
        client.receive(CODE.replace("TEST-123","!"));
        assertTrue(calls.isEmpty());
        client.receive(CODE);
        client.receive(CODE);
        auth.complete(SESSION);
        future.join();
        client.connect(()->fail("cached login")).join();
        var rows=client.get(TeClient.Service.SUPPORT,"tickets?page=1");
        reply.complete(json("{\"tickets\":[]}"));
        assertTrue(rows.join().has("tickets"));
        client.close();
        assertEquals(List.of("PANEL session","SUPPORT tickets?page=1","PANEL session"),calls);
    }
    @Test void rejectsLateSignInAndRevokesToken(){
        var login=client.connect(()->client.receive(CODE));
        client.close();
        auth.complete(SESSION);
        assertTrue(login.isCompletedExceptionally());
        assertEquals(2,calls.size());
        assertTrue(client.get(TeClient.Service.PANEL,"me").isCompletedExceptionally());
    }
    @Test void discardsLateReports(){
        client.connect(()->client.receive(CODE));
        auth.complete(SESSION);
        var request=client.get(TeClient.Service.PANEL,"reports?list=waiting&page=1");
        client.close();
        reply.complete(new JsonObject());
        assertTrue(request.isCompletedExceptionally());
    }
    @Test void deniedLoginHasNoSession(){
        var login=client.connect(()->client.receive(CODE));
        auth.completeExceptionally(new TeClient.Failure("denied"));
        assertTrue(login.isCompletedExceptionally());
        assertTrue(client.get(TeClient.Service.PANEL,"me").isCompletedExceptionally());
        assertEquals(1,calls.size());
    }
}
