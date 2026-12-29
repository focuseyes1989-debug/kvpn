package com.kvpn.app;

import java.util.*;
import static com.kvpn.app.GateDirectory.Server;

/** Use only the transport and port advertised by a validated VPN Gate profile. */
enum GateTransport {
    AUTO, UDP, TCP;
    static final String KEY="gate_transport";
    static GateTransport read(String value){
        return "UDP".equals(value)?UDP:"TCP".equals(value)?TCP:AUTO;
    }
    String label(){return this==AUTO?"Auto":name();}
    List<Server> filter(List<Server> all){
        List<Server> result=new ArrayList<>();
        for(Server s:all)if(this==AUTO||this==s.transport())result.add(s);
        return result;
    }
    List<Server> attempts(List<Server> all,GateQuality.Result quality,String country,int limit){
        return attempts(all,quality,country,limit,"","");
    }
    List<Server> attempts(List<Server> all,GateQuality.Result quality,String country,int limit,String lastUdp,String lastTcp){
        if(limit<1)return Collections.emptyList();
        if(this==TCP)return rank(quality,TCP.filter(all),country,limit,lastTcp);
        // UDP has no TCP latency sample, even when both transports share an IP.
        GateQuality.Result ranking=new GateQuality.Result(Collections.emptyMap(),Collections.emptySet());
        List<Server> udp=rank(ranking,UDP.filter(all),country,limit,lastUdp);
        if(this==UDP||(limit==1&&!udp.isEmpty()))return udp;
        List<Server> tcp=rank(quality,TCP.filter(all),country,limit,lastTcp);
        if(tcp.isEmpty())return udp;
        int first=Math.min(udp.size(),1);
        List<Server> out=new ArrayList<>(udp.subList(0,first));
        out.addAll(tcp.subList(0,Math.min(tcp.size(),limit-out.size())));
        out.addAll(udp.subList(first,Math.min(udp.size(),first+limit-out.size())));
        return out;
    }
    // Never dial a saved address directly. Only reorder the current validated directory.
    private static List<Server> rank(GateQuality.Result quality,List<Server> pool,String country,int limit,String last){
        for(Server server:pool){
            if(server.ip.equals(last)&&(country==null||country.equals(server.country))){
                List<Server> result=new ArrayList<>();
                result.add(server);
                if(limit>1){
                    List<Server> remaining=new ArrayList<>(pool);
                    remaining.remove(server);
                    result.addAll(quality.ordered(remaining,country,limit-1));
                }
                return result;
            }
        }
        return quality.ordered(pool,country,limit);
    }
}
