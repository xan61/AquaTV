package dev.aquatv.launcher;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;

final class HttpCheck {
    static void checkPage(InetAddress ip,int port)throws Exception{
        try(Socket socket=new Socket()){
            socket.connect(new InetSocketAddress(ip,port),2500);
            socket.setSoTimeout(3000);
            OutputStream out=socket.getOutputStream();
            out.write(("GET / HTTP/1.1\r\nHost: "+ip.getHostAddress()+":"+port+"\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
            out.flush();
            BufferedReader reader=new BufferedReader(new InputStreamReader(socket.getInputStream(),StandardCharsets.UTF_8));
            if(!"HTTP/1.1 200 OK".equals(reader.readLine()))throw new IOException("HTTP status");
            for(String line;(line=reader.readLine())!=null;){
                if(line.startsWith("<!doctype html>"))return;
            }
            throw new IOException("Empty page");
        }
    }
}
