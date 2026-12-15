package dev.aquatv.launcher;

import javax.net.ssl.*;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.cert.*;
import java.util.Locale;

// Probe collects the fingerprint and aborts TLS before sending any application data.
// Every subsequent connection requires that exact leaf, even before the box sets its clock.
final class PanelClient implements X509TrustManager {
    private final String pin;
    private String seen;
    PanelClient(String pin){this.pin=pin;}
    public X509Certificate[] getAcceptedIssuers(){return new X509Certificate[0];}
    public void checkClientTrusted(X509Certificate[] chain,String auth)throws CertificateException{throw new CertificateException();}
    public void checkServerTrusted(X509Certificate[] chain,String auth)throws CertificateException{
        try{
            byte[] hash=MessageDigest.getInstance("SHA-256").digest(chain[0].getEncoded());
            StringBuilder hex=new StringBuilder();
            for(byte b:hash)hex.append(String.format(Locale.US,"%02X",b&255));
            seen=hex.toString();
            if(!seen.equals(pin))throw new CertificateException("Certificate mismatch");
        }catch(NoSuchAlgorithmException e){throw new CertificateException(e);}
    }
    static String address(String text){
        String[] parts=text.trim().split(":",-1);
        if(parts.length>2||!parts[0].matches("([0-9]{1,3}\\.){3}[0-9]{1,3}"))throw new IllegalArgumentException();
        for(String n:parts[0].split("\\."))if(Integer.parseInt(n)>255||!Integer.toString(Integer.parseInt(n)).equals(n))throw new IllegalArgumentException();
        int port=parts.length==2?Integer.parseInt(parts[1]):8443;
        if(port<1||port>65535)throw new IllegalArgumentException();
        return parts[0]+":"+port;
    }
    private HttpsURLConnection connect(String host,String path)throws Exception{
        SSLContext ssl=SSLContext.getInstance("TLS");
        ssl.init(null,new TrustManager[]{this},null);
        HttpsURLConnection c=(HttpsURLConnection)new URL("https://"+address(host)+path).openConnection(Proxy.NO_PROXY);
        c.setSSLSocketFactory(ssl.getSocketFactory());
        c.setInstanceFollowRedirects(false);
        c.setUseCaches(false);
        c.setConnectTimeout(5000);c.setReadTimeout(6000);
        c.setRequestProperty("Connection","close");
        return c;
    }
    static String probe(String host)throws Exception{
        PanelClient probe=new PanelClient("");
        HttpsURLConnection c=probe.connect(host,"/");
        try{c.connect();}catch(IOException e){if(probe.seen==null)throw e;}finally{c.disconnect();}
        if(probe.seen==null)throw new IOException();
        return probe.seen;
    }
    String post(String host,String path,String key,String body)throws Exception{
        HttpsURLConnection c=connect(host,path);
        try{
            c.setRequestMethod("POST");c.setDoOutput(true);
            c.setRequestProperty("Content-Type","application/json");
            if(!key.isEmpty())c.setRequestProperty("Authorization","Bearer "+key);
            byte[] bytes=body.getBytes(StandardCharsets.UTF_8);
            c.setFixedLengthStreamingMode(bytes.length);
            try(OutputStream out=c.getOutputStream()){out.write(bytes);}
            int code=c.getResponseCode();
            if(code==401)throw new SecurityException();
            if(code!=200)throw new IOException("HTTP "+code);
            try(InputStream in=c.getInputStream();ByteArrayOutputStream data=new ByteArrayOutputStream()){
                byte[] buf=new byte[2048];
                for(int n;(n=in.read(buf))!=-1;){
                    if(data.size()+n>65536)throw new IOException();
                    data.write(buf,0,n);
                }
                return data.toString("UTF-8");
            }
        }finally{c.disconnect();}
    }
}
