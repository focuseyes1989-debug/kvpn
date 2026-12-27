package com.kvpn.vip;

import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.*;
import java.util.concurrent.*;
import javax.net.ssl.SSLSocket;

/** Authenticated loopback CONNECT detour. The signing key remains inside Android Keystore. */
public final class VipBridge implements AutoCloseable {
    private final ServerSocket listener;
    private final ExecutorService workers=Executors.newCachedThreadPool();
    private final Set<Socket> sockets=ConcurrentHashMap.newKeySet();
    private final String password;private final int expectedPort;
    private volatile boolean closed;
    private final DeviceVip identity;private final JSONObject config;private final DeviceVip.Protect protect;
    public VipBridge(DeviceVip identity,JSONObject config,DeviceVip.Protect protect)throws Exception{
        this(identity,config,protect,443);
    }
    public VipBridge(DeviceVip identity,JSONObject config,DeviceVip.Protect protect,int expectedPort)throws Exception{
        if(expectedPort<1||expectedPort>65535)throw new IOException("Invalid private destination");this.expectedPort=expectedPort;this.identity=identity;this.config=config;this.protect=protect;byte[] random=new byte[24];new SecureRandom().nextBytes(random);password=Base64.getUrlEncoder().withoutPadding().encodeToString(random);
        listener=new ServerSocket(0,32,InetAddress.getByName("127.0.0.1"));workers.execute(()->{while(!closed)try{Socket s=listener.accept();sockets.add(s);workers.execute(()->serve(s));}catch(IOException e){if(!closed)close();}});
    }
    public String proxyUrl(){return "socks5://vip:"+password+"@127.0.0.1:"+listener.getLocalPort();}
    public void attach(JSONObject engine)throws Exception{
        JSONArray out=engine.getJSONArray("outbounds");boolean found=false;
        for(int n=0;n<out.length();n++){JSONObject item=out.getJSONObject(n);if("vless".equals(item.optString("type"))){item.put("detour","device-bridge");found=true;}}
        if(!found)throw new IOException("Missing private VIP outbound.");
        out.put(new JSONObject().put("type","socks").put("tag","device-bridge").put("server","127.0.0.1").put("server_port",listener.getLocalPort()).put("version","5").put("username","vip").put("password",password));
    }
    private static byte[] read(InputStream in,int n)throws IOException{byte[] b=new byte[n];int p=0;while(p<n){int got=in.read(b,p,n-p);if(got<0)throw new EOFException();p+=got;}return b;}
    private void serve(Socket local){SSLSocket remote=null;try{
        local.setSoTimeout(10000);InputStream in=local.getInputStream();OutputStream out=local.getOutputStream();
        if(in.read()!=5)throw new IOException();int count=in.read();if(count<1||count>32)throw new IOException();byte[] methods=read(in,count);boolean auth=false;for(byte m:methods)if(m==2)auth=true;
        out.write(new byte[]{5,(byte)(auth?2:255)});out.flush();if(!auth)return;
        if(in.read()!=1)throw new IOException();String user=new String(read(in,in.read()),StandardCharsets.UTF_8),pass=new String(read(in,in.read()),StandardCharsets.UTF_8);
        if(!"vip".equals(user)||!java.security.MessageDigest.isEqual(password.getBytes(StandardCharsets.US_ASCII),pass.getBytes(StandardCharsets.UTF_8))){out.write(new byte[]{1,1});return;}out.write(new byte[]{1,0});out.flush();
        byte[] head=read(in,4);if(head[0]!=5||head[1]!=1||head[2]!=0)throw new IOException();String host;
        if(head[3]==1)host=InetAddress.getByAddress(read(in,4)).getHostAddress();else if(head[3]==3)host=new String(read(in,in.read()),StandardCharsets.US_ASCII);else throw new IOException();
        byte[] port=read(in,2);int number=(port[0]&255)*256+(port[1]&255);
        // Only the private VLESS destination may pass through this bridge.
        if(!host.equals(config.getString("host"))||number!=expectedPort)throw new IOException("Unexpected VIP destination.");
        remote=identity.socket(config,config.getInt("data_port"),protect);sockets.add(remote);
        out.write(new byte[]{5,0,0,1,127,0,0,1,0,0});out.flush();local.setSoTimeout(0);remote.setSoTimeout(0);
        Socket target=remote;workers.execute(()->copy(target,local));copy(local,remote);
    }catch(Exception ignored){}finally{try{local.close();}catch(Exception ignored){}sockets.remove(local);if(remote!=null){try{remote.close();}catch(Exception ignored){}sockets.remove(remote);}}}
    private void copy(Socket from,Socket to){try{byte[] b=new byte[32768];int n;InputStream in=from.getInputStream();OutputStream out=to.getOutputStream();while(!closed&&(n=in.read(b))>=0){out.write(b,0,n);out.flush();}}catch(IOException ignored){}finally{try{from.close();to.close();}catch(IOException ignored){}}}
    public void close(){closed=true;try{listener.close();}catch(IOException ignored){}for(Socket s:sockets)try{s.close();}catch(IOException ignored){}sockets.clear();workers.shutdownNow();}
}
