package dev.aquatv.launcher;

import android.content.Context;
import android.net.*;
import java.net.*;
import java.util.*;

final class LanInfo {
    final Map<InetAddress,String> addresses=new LinkedHashMap<>();
    private boolean wifi,eth;
    static LanInfo read(Context context){
        LanInfo info=new LanInfo();
        ConnectivityManager manager=context.getSystemService(ConnectivityManager.class);
        if(manager==null)return info;
        for(Network network:manager.getAllNetworks()){
            NetworkCapabilities cap=manager.getNetworkCapabilities(network);
            LinkProperties props=manager.getLinkProperties(network);
            if(cap==null||cap.hasTransport(NetworkCapabilities.TRANSPORT_VPN))continue;
            boolean ethernet=cap.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET);
            boolean wireless=cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI);
            if(!ethernet&&!wireless)continue;
            info.eth|=ethernet;info.wifi|=wireless;
            if(props!=null)for(LinkAddress link:props.getLinkAddresses()){
                InetAddress ip=link.getAddress();
                if(ip instanceof Inet4Address&&!ip.isLoopbackAddress()&&!ip.isAnyLocalAddress())
                    info.addresses.put(ip,ethernet?"Ethernet":"Wi-Fi");
            }
        }
        return info;
    }
    String describe(){
        StringBuilder text=new StringBuilder("Wi-Fi ").append(wifi?"подключён":"отключён")
            .append("   •   Ethernet ").append(eth?"подключён":"отключён");
        if(addresses.isEmpty())return text.append("\nIPv4 пока не получен").toString();
        for(Map.Entry<InetAddress,String> e:addresses.entrySet())
            text.append("\nIP ").append(e.getValue()).append("   ").append(e.getKey().getHostAddress());
        return text.toString();
    }
}
