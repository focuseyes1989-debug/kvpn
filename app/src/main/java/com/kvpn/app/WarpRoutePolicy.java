package com.kvpn.app;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/** Port 500 first, short discovery probes, then a small slower-network retry. */
final class WarpRoutePolicy {
    static final int FAST_PROBE_MS=4000, SLOW_PROBE_MS=8000;
    static final int FAST_SEARCH_MS=60000, SEARCH_MS=80000;
    static List<String> candidates(String saved,boolean automatic) {
        LinkedHashSet<String> routes=new LinkedHashSet<>();
        if(!automatic){if(ConfigTools.validEndpoint(saved))routes.add(saved);return new ArrayList<>(routes);}
        if(ConfigTools.validEndpoint(saved))routes.add(saved.substring(0,saved.lastIndexOf(':')+1)+"500");
        routes.add("188.114.98.1:500");routes.add("188.114.96.1:500");
        routes.add("162.159.192.1:500");routes.add("188.114.97.1:500");
        routes.add("162.159.193.1:500");routes.add("162.159.195.1:500");routes.add("188.114.99.1:500");
        // Retain the exact saved endpoint and other transports when port 500 is blocked.
        if(ConfigTools.validEndpoint(saved))routes.add(saved);
        routes.add("188.114.98.205:4500");routes.add("162.159.195.88:2408");routes.add("188.114.98.29:2408");
        String[] hosts={"188.114.98.1","162.159.192.1","188.114.96.1","162.159.193.1","188.114.97.1","162.159.195.1","188.114.99.1"};
        for(int port:new int[]{4500,2408,1701})for(String host:hosts)routes.add(host+":"+port);
        routes.add("engage.cloudflareclient.com:2408");
        return new ArrayList<>(routes);
    }
    static int remaining(long deadline,long now,int maximum) {
        return (int)Math.max(0,Math.min(maximum,deadline-now));
    }
}
