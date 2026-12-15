package dev.aquatv.launcher;

import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.nio.charset.StandardCharsets;
import java.security.*;

/** HTTP/1.1 endpoint dedicated to the bundled page. No files or path mapping. */
final class LanServer implements Closeable {
    interface App { String call(String path,String json) throws Exception; }
    private final ServerSocket server;
    private final ThreadPoolExecutor workers=new ThreadPoolExecutor(0,5,20,TimeUnit.SECONDS,new SynchronousQueue<Runnable>());
    private final Set<Socket> clients=Collections.newSetFromMap(new ConcurrentHashMap<Socket,Boolean>());
    private final String host,page,pinHash;
    private final App app;
    private final Map<String,Long> sessions=new LinkedHashMap<>();
    private int failures;
    private long blockedUntil;
    private volatile boolean closed;
    static String hex(byte[] data){
        StringBuilder out=new StringBuilder();
        for(byte b:data)out.append(String.format(Locale.US,"%02X",b&255));
        return out.toString();
    }
    static String hash(String secret)throws Exception{
        return hex(MessageDigest.getInstance("SHA-256").digest(secret.getBytes(StandardCharsets.UTF_8)));
    }
    static final int DEFAULT_PORT=8088;
    static int parsePort(String text){
        if(!text.matches("[0-9]{1,5}"))return -1;
        int n=Integer.parseInt(text);
        return n>=1024&&n<=65535?n:-1;
    }
    private static ServerSocket open(InetAddress addr,int port)throws IOException{
        ServerSocket socket=new ServerSocket();
        try{
            socket.setReuseAddress(true);
            socket.bind(new InetSocketAddress(addr,port),8);
            return socket;
        }catch(IOException|RuntimeException e){socket.close();throw e;}
    }
    // A preflight is advisory. The actual bind handles IP changes and races too.
    static void checkPort(InetAddress addr,int port)throws IOException{
        try(ServerSocket probe=open(addr,port)){
            if(probe.getLocalPort()!=port)throw new IOException("Unexpected port");
        }
    }
    static String bindError(Exception error,int port){
        String detail=String.valueOf(error.getMessage()).toLowerCase(Locale.US);
        if(detail.contains("eaddrinuse")||detail.contains("already in use"))
            return "Порт "+port+" занят. Выберите другой порт";
        if(detail.contains("eaddrnotavail")||detail.contains("cannot assign requested address"))
            return "IP-адрес недоступен. Проверьте подключение";
        if(detail.contains("eacces")||detail.contains("permission denied"))
            return "Нет доступа к порту "+port+". Выберите другой порт";
        return "Не удалось открыть порт "+port+" ("+error.getClass().getSimpleName()+")";
    }
    LanServer(InetAddress addr,int port,String html,String digest,App handler)throws IOException{
        app=handler;page=html;pinHash=digest;
        server=open(addr,port);
        host=addr.getHostAddress()+":"+localPort();
        new Thread(this::listen,"AquaTV HTTP").start();
    }
    private volatile String lastClient="Подключений с других устройств пока нет";
    String lastClient(){return lastClient;}
    int localPort(){return server.getLocalPort();}
    boolean alive(){return !closed;}
    private void listen(){
        try{
            while(!closed){
                Socket s=server.accept();
                clients.add(s);
                try{workers.execute(()->handle(s));}
                catch(RejectedExecutionException full){clients.remove(s);s.close();}
            }
        }catch(IOException ignored){}finally{close();}
    }
    @Override public void close(){
        closed=true;
        try{server.close();}catch(IOException ignored){}
        workers.shutdownNow();
        for(Socket s:clients)try{s.close();}catch(IOException ignored){}
    }
    private static String line(InputStream in)throws IOException{
        StringBuilder b=new StringBuilder();
        while(b.length()<4096){
            int c=in.read();
            if(c==13&&in.read()==10)return b.toString();
            if(c<32||c>126)throw new IOException();
            b.append((char)c);
        }
        throw new IOException();
    }
    private static void reply(Socket s,int status,String data)throws IOException{
        byte[] bytes=data.getBytes(StandardCharsets.UTF_8);
        String h="HTTP/1.1 "+status+(status==200?" OK":" Error")+"\r\nConnection: close\r\nContent-Type: "+
            (data.startsWith("<")?"text/html":"application/json")+"; charset=utf-8\r\nContent-Length: "+bytes.length+
            "\r\nCache-Control: no-store\r\nX-Content-Type-Options: nosniff\r\nReferrer-Policy: same-origin\r\n"+
            "Content-Security-Policy: default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; connect-src 'self'; base-uri 'none'; frame-ancestors 'none'; form-action 'none'\r\n\r\n";
        OutputStream out=s.getOutputStream();out.write(h.getBytes(StandardCharsets.US_ASCII));out.write(bytes);out.flush();
    }
    private synchronized boolean locked(){
        return blockedUntil!=0&&System.nanoTime()<blockedUntil;
    }
    private synchronized String login(String pin)throws Exception{
        long now=System.nanoTime();
        if(locked())return null;
        if(!MessageDigest.isEqual(hash(pin).getBytes(StandardCharsets.US_ASCII),pinHash.getBytes(StandardCharsets.US_ASCII))){
            if(++failures>=5){blockedUntil=now+TimeUnit.MINUTES.toNanos(2);failures=0;}
            return null;
        }
        failures=0;
        if(sessions.size()>=8)sessions.remove(sessions.keySet().iterator().next());
        byte[] bytes=new byte[32];new SecureRandom().nextBytes(bytes);
        String id="Bearer "+hex(bytes);
        sessions.put(id,now+TimeUnit.MINUTES.toNanos(30));
        return id;
    }
    private synchronized boolean authorized(String key,boolean logout){
        Long end=logout?sessions.remove(key):sessions.get(key);
        if(end==null)return false;
        if(end>System.nanoTime())return true;
        sessions.remove(key);return false;
    }
    private void handle(Socket client){
        try(Socket s=client){
            s.setSoTimeout(5000);
            boolean external=!s.getInetAddress().equals(s.getLocalAddress());
            String peer=s.getInetAddress().getHostAddress();
            if(external)lastClient=peer+" · TCP принят";
            long start=System.nanoTime();
            DataInputStream in=new DataInputStream(new BufferedInputStream(s.getInputStream()));
            String[] request=line(in).split(" ");
            if(request.length!=3||!request[2].equals("HTTP/1.1"))return;
            Map<String,String> headers=new HashMap<>();
            int total=0;
            while(true){
                String v=line(in);if(v.isEmpty())break;
                int i=v.indexOf(':');
                if(i<=0||(total+=v.length())>16384||headers.size()>=60)return;
                if(headers.put(v.substring(0,i).toLowerCase(Locale.US),v.substring(i+1).trim())!=null)return;
            }
            if(external)lastClient=peer+" · HTTP-запрос получен";
            String path=request[1];
            if(!host.equals(headers.get("host"))||headers.containsKey("transfer-encoding")){reply(s,403,"{}");return;}
            if(request[0].equals("GET")&&path.equals("/")){reply(s,200,page);if(external)lastClient=peer+" · страница отправлена";return;}
            if(!request[0].equals("POST")||!path.matches("/(login|logout|state|save|apply|play|cancel|testVlc|testBrowser)")){reply(s,404,"{}");return;}
            if(!("http://"+host).equals(headers.get("origin"))||!"application/json".equals(headers.get("content-type"))){
                reply(s,403,"{}");return;
            }
            int size=Integer.parseInt(headers.get("content-length"));
            if(size<1||size>32768){reply(s,413,"{}");return;}
            byte[] buf=new byte[size];in.readFully(buf);
            if(closed||System.nanoTime()-start>TimeUnit.SECONDS.toNanos(12))return;
            String data=new String(buf,StandardCharsets.UTF_8);
            if(path.equals("/login")){
                String id=data.matches("\"[0-9]{6}\"")?login(data.substring(1,7)):null;
                reply(s,id==null?(locked()?429:401):200,id==null?"{}":"{\"token\":\""+id+"\"}");return;
            }
            if(!authorized(headers.get("authorization"),path.equals("/logout"))){reply(s,401,"{}");return;}
            try{reply(s,200,path.equals("/logout")?"{}":app.call(path,data));}
            catch(Exception e){reply(s,400,"{\"error\":\"Проверьте параметры и обновите страницу\"}");}
        }catch(Exception ignored){}finally{clients.remove(client);}
    }
}
