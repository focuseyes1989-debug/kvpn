package com.kvpn.app;
import android.content.Context;
import com.kvpn.vip.DeviceVip;
import org.json.*;
import java.io.IOException;
import java.util.concurrent.*;
/** Fresh, memory-only UDP credentials leased through the non-exportable device identity. */
final class ManagedUdpSession implements AutoCloseable {
 final DeviceVip identity;final JSONObject account,lease;final PrivateOpenVpnProfile profile;final DeviceVip.Protect protect;
 private final ScheduledExecutorService timer=Executors.newSingleThreadScheduledExecutor();private volatile boolean closed;private volatile long lastOk=android.os.SystemClock.elapsedRealtime();
 ManagedUdpSession(Context context,DeviceVip.Protect protect)throws Exception{
  this.protect=protect;identity=new DeviceVip(context,"device-openvpn");account=identity.refresh(protect);
  if(!"openvpn_udp".equals(account.getJSONObject("license").optString("protocol"))||!"active".equals(account.getJSONObject("license").optString("status")))throw new IOException("OpenVPN UDP access is not active.");
  lease=identity.request(account,"POST","/v1/openvpn/session",new JSONObject(),protect);profile=PrivateOpenVpnProfile.parse(lease.getString("profile"));
  if(!profile.host.equals(account.getString("host")))throw new IOException("Unexpected private UDP server.");
 }
 JSONObject config()throws Exception{JSONObject root=new JSONObject(profile.engineConfig());root.getJSONArray("endpoints").getJSONObject(0).put("username",lease.getString("username")).put("password",lease.getString("password"));return root;}
 void monitor(Runnable rejected){timer.scheduleWithFixedDelay(()->{if(closed)return;boolean failed=false;try{identity.request(account,"POST","/v1/openvpn/keepalive",new JSONObject().put("session",lease.getString("session")),protect);lastOk=android.os.SystemClock.elapsedRealtime();}catch(DeviceVip.ApiException e){failed=e.status==403;}catch(Exception e){failed=android.os.SystemClock.elapsedRealtime()-lastOk>90000;}if(failed&&!closed)rejected.run();},30,30,TimeUnit.SECONDS);}
 public void close(){closed=true;timer.shutdownNow();}
}
