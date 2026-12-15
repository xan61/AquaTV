package dev.aquatv.launcher;

import java.net.*;
import java.net.http.*;
import java.nio.file.*;
import java.time.Duration;

public final class HttpTest {
    private static final HttpClient client=HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
    private static String base;
    private static int checked;
    private static String send(String path,String json,String token,String origin,int expected) throws Exception {
        HttpRequest.Builder b=HttpRequest.newBuilder(URI.create(base+path)).timeout(Duration.ofSeconds(4))
            .header("Content-Type","application/json").header("Origin",origin);
        if(token!=null)b.header("Authorization",token);
        HttpResponse<String> reply=client.send(b.POST(HttpRequest.BodyPublishers.ofString(json)).build(),
            HttpResponse.BodyHandlers.ofString());
        if(reply.statusCode()!=expected)throw new AssertionError(path+" expected "+expected+", received "+reply.statusCode());
        checked++;
        return reply.body();
    }
    private static String login(String pin) throws Exception {
        String body=send("/login","\""+pin+"\"",null,base,200);
        String token=body.split("\"")[3];
        if(!token.matches("Bearer [0-9A-F]{64}"))throw new AssertionError("Invalid session");
        return token;
    }
    // The accept thread may still be unwinding when the listener is closed.
    private static void awaitPortRelease(InetAddress ip, int port) throws Exception {
        long start = System.nanoTime();
        long limit = Duration.ofSeconds(1).toNanos();
        while (true) {
            try {
                LanServer.checkPort(ip, port);
                return;
            } catch (BindException busy) {
                if (System.nanoTime() - start >= limit) throw busy;
                Thread.sleep(10);
            }
        }
    }
    public static void main(String[] args) throws Exception {
        InetAddress ip=InetAddress.getByName("127.0.0.1");
        String html=Files.readString(Path.of("app/src/main/assets/local.html"));
        if(LanServer.DEFAULT_PORT!=LanServer.parsePort("8088"))throw new AssertionError("Default port changed");
        for(String invalid:new String[]{"", "-1","0","1023","65536","999999","80x8","8088.0"})
            if(LanServer.parsePort(invalid)!=-1)throw new AssertionError(invalid);
        for(int valid:new int[]{1024,8088,18088,65535})
            if(LanServer.parsePort(Integer.toString(valid))!=valid)throw new AssertionError(valid);
        String old;
        int port;
        try(LanServer server=new LanServer(ip,0,html,LanServer.hash("012345"),(path,data)->"{}")){
            port=server.localPort();
            base="http://127.0.0.1:"+port;
            HttpCheck.checkPage(ip,port);
            try{
                LanServer.checkPort(ip,port);
                throw new AssertionError("Busy port accepted");
            }catch(BindException expected){
                if(!LanServer.bindError(expected,port).contains(Integer.toString(port)))throw new AssertionError();
            }
            send("/state","{}",null,base,401);
            send("/login","\"012345\"",null,"https://127.0.0.1:"+port,403);
            for(String bad:new String[]{"\"12345\"","\"01x345\"","\"1234567\"","123456","\"0123456789012345\""})
                send("/login",bad,null,base,401);
            String key=login("012345");
            for(String route:new String[]{"/state","/testBrowser","/testVlc","/save","/logout"})
                send(route,"{}",key,base,200);
            send("/state","{}",key,base,401);
            old=login("012345");
            for(int i=1;i<=5;i++)send("/login","\"100000\"",null,base,i==5?429:401);
            send("/login","\"012345\"",null,base,429);
        }
        awaitPortRelease(ip,port);
        try(LanServer next=new LanServer(ip,port,html,LanServer.hash("654321"),(path,data)->"{}")){
            HttpCheck.checkPage(ip,next.localPort());
            send("/state","{}",old,base,401);
            send("/login","\"012345\"",null,base,401);
            send("/state","{}",login("654321"),base,200);
        }
        System.out.println("PASS: default 8088, 12 port inputs, busy port rejected, released port accepted");
        System.out.println("PASS: "+checked+" HTTP requests + two page probes (PIN, Origin, lockout, logout, listener restart, PIN change)");
    }
}
