package dev.aquatv.launcher;

import android.content.Context;
import android.net.*;
import java.net.Inet4Address;
import java.net.Inet6Address;

final class NetworkState {
    static boolean ready(Context c,String url) { return scan(c,url,null); }
    static String describe(Context c) { StringBuilder b=new StringBuilder(); scan(c,"",b); return b.length()==0?"Нет Wi-Fi/Ethernet с адресом":b.toString(); }
    private static boolean scan(Context c,String url,StringBuilder b) {
        ConnectivityManager cm=c.getSystemService(ConnectivityManager.class);
        if(cm==null) return false;
        boolean ready=false;
        boolean ipv4Only = false;
        try { String host=new java.net.URI(url).getHost(); ipv4Only=host!=null && host.matches("[0-9.]+"); } catch(Exception ignored){}
        for(Network n:cm.getAllNetworks()) {
            NetworkCapabilities cap=cm.getNetworkCapabilities(n);
            LinkProperties lp=cm.getLinkProperties(n);
            if(cap==null||lp==null)continue;
            boolean eth=cap.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET), wifi=cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI);
            if(!eth&&!wifi)continue;
            for(LinkAddress a:lp.getLinkAddresses()) {
                java.net.InetAddress ip=a.getAddress();
                if(ip.isLoopbackAddress()||ip.isAnyLocalAddress()||ip.isLinkLocalAddress())continue;
                if(ip instanceof Inet4Address || (!ipv4Only && ip instanceof Inet6Address))ready=true;
                if(b!=null) { if(b.length()>0)b.append('\n'); b.append(eth?"Ethernet ":"Wi-Fi ").append(lp.getInterfaceName()).append(": ").append(a); }
            }
        }
        return ready;
    }
}
