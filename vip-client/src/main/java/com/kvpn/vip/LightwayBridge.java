package com.kvpn.vip;
import org.json.JSONObject;
import java.io.*;
import java.net.*;
import java.util.Set;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

/** Fixed native Lightway destination inside the device-certificate TLS gateway. */
public final class LightwayBridge implements AutoCloseable {
    private final ServerSocket listener;private final ExecutorService workers=Executors.newCachedThreadPool();
    private final Set<Socket> sockets=ConcurrentHashMap.newKeySet();private volatile boolean closed;
    private final AtomicLong up=new AtomicLong(),down=new AtomicLong();
    private final DeviceVip identity;private final JSONObject account;private final DeviceVip.Protect protect;
    public LightwayBridge(DeviceVip identity,JSONObject account,DeviceVip.Protect protect)throws Exception{
        if(!"lightway".equals(account.getJSONObject("license").optString("protocol"))||!"active".equals(account.getJSONObject("license").optString("status")))throw new IOException("Lightway device access is not active.");
        this.identity=identity;this.account=account;this.protect=protect;listener=new ServerSocket(0,4,InetAddress.getByName("127.0.0.1"));
        workers.execute(()->{while(!closed)try{Socket local=listener.accept();if(sockets.size()>=8){local.close();continue;}local.setTcpNoDelay(true);sockets.add(local);workers.execute(()->serve(local));}catch(IOException e){if(!closed)close();}});
    }
    public int port(){return listener.getLocalPort();}public long uploaded(){return up.get();}public long downloaded(){return down.get();}
    private void serve(Socket local){Socket remote=null;try{remote=identity.socket(account,account.getInt("data_port"),protect);remote.setSoTimeout(0);remote.setTcpNoDelay(true);sockets.add(remote);Socket target=remote;workers.execute(()->copy(target,local,down));copy(local,remote,up);}catch(Exception ignored){}finally{close(local);if(remote!=null)close(remote);}}
    private void copy(Socket source,Socket target,AtomicLong counter){try{byte[] buffer=new byte[32768];InputStream in=source.getInputStream();OutputStream out=target.getOutputStream();int n;while(!closed&&(n=in.read(buffer))>0){out.write(buffer,0,n);counter.addAndGet(n);}}catch(IOException ignored){}finally{close(source);close(target);}}
    private void close(Socket socket){sockets.remove(socket);try{socket.close();}catch(IOException ignored){}}
    public void close(){if(closed)return;closed=true;try{listener.close();}catch(IOException ignored){}for(Socket socket:sockets)close(socket);workers.shutdownNow();}
}
