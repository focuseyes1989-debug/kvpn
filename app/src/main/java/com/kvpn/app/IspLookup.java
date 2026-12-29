package com.kvpn.app;

import android.content.Context;
import android.net.*;
import android.os.*;
import java.net.Proxy;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;
import javax.net.ssl.HttpsURLConnection;

/** Process-local, foreground-only lookups. Never bind a request to an underlying link during VPN use. */
final class IspLookup {
    static final class Slot {
        Network network;
        long session,checked;
        IspInfo info;
        String type="";
        boolean loading;
        void clear(){network=null;session=checked=0;info=null;type="";loading=false;}
    }
    final Slot original=new Slot(),exit=new Slot();
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Handler main=new Handler(Looper.getMainLooper());
    private long next;
    String link="Network";
    boolean tunneled;
    void reset(){original.clear();exit.clear();next=0;}
    @SuppressWarnings("deprecation")
    private static String type(ConnectivityManager cm,Network network,NetworkCapabilities caps){
        if(caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI))return "Wi-Fi";
        if(caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))return "Ethernet";
        if(caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)){
            try{
                NetworkInfo info=cm.getNetworkInfo(network);
                int kind=info==null?0:info.getSubtype();
                if(kind==20)return "5G";
                if(kind==13||kind==19)return "4G";
            }catch(SecurityException ignored){}
            return "Mobile";
        }
        return "Network";
    }
    void update(Context context,VpnController vpn,boolean enabled,boolean force){
        long now=SystemClock.elapsedRealtime();
        if(!enabled||(!force&&now<next))return;
        next=now+2000;
        ConnectivityManager cm=context.getSystemService(ConnectivityManager.class);
        Network active=cm.getActiveNetwork();
        NetworkCapabilities caps=active==null?null:cm.getNetworkCapabilities(active);
        boolean up=vpn.status==VpnController.Status.CONNECTED;
        tunneled=up&&!vpn.dnsMode();
        if(!up||exit.session!=vpn.connectedAt)exit.clear();
        if(original.network!=null&&cm.getNetworkCapabilities(original.network)==null)original.clear();
        if(caps==null){link="Offline";return;}
        link=type(cm,active,caps);
        if(vpn.busy())return;
        if(tunneled){
            Network owned=vpn.ownedFreeNetwork();
            if(owned!=null)request(cm,vpn,exit,owned,vpn.connectedAt,"VPN",force);
        }else if(!up&&caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)&&!caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)){
            request(cm,vpn,original,active,0,link,force);
        }
    }
    private void request(ConnectivityManager cm,VpnController vpn,Slot slot,Network network,long session,String type,boolean force){
        long now=SystemClock.elapsedRealtime();
        if(network.equals(slot.network)&&session==slot.session){
            if(slot.loading||(!force&&now-slot.checked<(slot.info==null?90000:900000)))return;
        }
        slot.clear();slot.network=network;slot.session=session;slot.type=type;slot.loading=true;slot.checked=now;
        boolean viaVpn=slot==exit;
        worker.execute(()->{
            IspInfo result=null;
            try{
                Network current=cm.getActiveNetwork();
                if(viaVpn){
                    if(vpn.status!=VpnController.Status.CONNECTED||vpn.connectedAt!=session||!network.equals(vpn.ownedFreeNetwork()))return;
                }else if(!network.equals(current)||vpn.busy()||vpn.status==VpnController.Status.CONNECTED)return;
                result=fetch(viaVpn?network:null);
            }catch(Exception ignored){}
            finally{
                IspInfo done=result;
                main.post(()->{
                    if(slot.checked!=now||!network.equals(slot.network)||session!=slot.session)return;
                    slot.loading=false;
                    if(viaVpn?vpn.connectedAt==session:network.equals(cm.getActiveNetwork()))slot.info=done;
                });
            }
        });
    }
    private static IspInfo fetch(Network vpn)throws Exception{
        URL url=new URL("https://ipinfo.io/json");
        HttpsURLConnection c=(HttpsURLConnection)(vpn==null?url.openConnection():vpn.openConnection(url,Proxy.NO_PROXY));
        try{
            c.setConnectTimeout(5500);c.setReadTimeout(5500);c.setUseCaches(false);
            c.setInstanceFollowRedirects(false);c.setRequestProperty("Accept","application/json");
            long start=SystemClock.elapsedRealtime();
            if(c.getResponseCode()!=200)return null;
            long ms=SystemClock.elapsedRealtime()-start;
            try(var in=c.getInputStream()){
                return IspInfo.parse(new String(Streams.read(in,16384),StandardCharsets.UTF_8),ms);
            }
        }finally{c.disconnect();}
    }
}
