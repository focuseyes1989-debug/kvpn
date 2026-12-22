package com.kvpn.app;
import android.net.VpnService;
import lightway.EventHandlers;
import lightway.RustVpnConnection;
import lightway.RustLogger;
import java.lang.reflect.Proxy;
import java.io.IOException;
import org.json.JSONObject;

/** Official, checksum-pinned mobile Lightway; native secrets are never logged. */
final class LightwaySession implements AutoCloseable {
    final com.kvpn.vip.LightwayBridge bridge;private final VpnService service;private final Runnable ended;
    private volatile boolean online,closed,finished;private volatile String failure="";private Thread thread;
    LightwaySession(VpnService service,com.kvpn.vip.LightwayBridge bridge,Runnable ended){this.service=service;this.bridge=bridge;this.ended=ended;}
    static JSONObject config(JSONObject account,int port)throws Exception{
        JSONObject key=account.getJSONObject("license"),settings=account.getJSONObject("lightway");
        if(!"lightway".equals(key.optString("protocol"))||!"active".equals(key.optString("status")))throw new IOException("Lightway access is not active.");
        return new JSONObject().put("server","127.0.0.1:"+port).put("mode","tcp").put("server_dn",settings.getString("server_name")).put("ca_cert",settings.getString("ca_pem")).put("user",settings.getString("user")).put("password",settings.getString("password")).put("tun_local_ip","172.29.91.1").put("tun_peer_ip","172.29.91.2").put("tun_dns_ip","1.1.1.1").put("outside_mtu",1500).put("route_mode","noexec").put("dns_config_mode","noexec").put("keepalive_interval","10s").put("keepalive_timeout","30s").put("keepalive_continuous",true).put("enable_expresslane",false).put("enable_pmtud",false).put("keyshare",JSONObject.NULL).put("log_level","off");
    }
    void start(int tunFd,JSONObject account)throws Exception{
        final String config=config(account,bridge.port()).toString();
        EventHandlers events=(EventHandlers)Proxy.newProxyInstance(EventHandlers.class.getClassLoader(),new Class<?>[]{EventHandlers.class},(proxy,method,args)->{
            String name=method.getName();if(name.equals("hashCode"))return System.identityHashCode(proxy);if(name.equals("equals"))return proxy==args[0];if(name.equals("toString"))return "K VPN Lightway callbacks";
            if(name.startsWith("handleStatusChange")){int state=((Number)args[0]).intValue()&255;online=state==7;}
            else if(name.equals("createdOutsideFd")){if(!service.protect(((Number)args[0]).intValue())){failure="Could not protect the Lightway connection.";bridge.close();}}
            return null;
        });
        thread=new Thread(()->{RustVpnConnection nativeConnection=null;try{nativeConnection=new RustVpnConnection((RustLogger)null);nativeConnection.parallelConnect(events,tunFd,config);}catch(Throwable error){failure="Lightway native connection ended ("+error.getClass().getSimpleName()+").";}finally{online=false;finished=true;if(nativeConnection!=null)nativeConnection.close();if(!closed)ended.run();}},"KVPN-Lightway");thread.start();
    }
    boolean online(){return online&&!closed&&!finished;}boolean failed(){return finished||!failure.isEmpty();}
    String failure(){return failure.isEmpty()?"Lightway connection ended. Check expiry, allowance and network.":failure;}
    public void close(){closed=true;online=false;bridge.close();if(thread!=null&&thread!=Thread.currentThread())try{thread.join(3000);}catch(InterruptedException e){Thread.currentThread().interrupt();}}
}
