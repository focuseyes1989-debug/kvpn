package com.kvpn.app;
import android.app.Application;
import android.content.*;
public final class KApplication extends Application {
 private VpnController controller;
 @Override public void onCreate(){super.onCreate();boolean nativeProcess;
  if(android.os.Build.VERSION.SDK_INT>=28)nativeProcess=Application.getProcessName().endsWith(":free");
  else{nativeProcess=false;try(java.io.InputStream in=new java.io.FileInputStream("/proc/self/cmdline")){nativeProcess=new String(Streams.read(in,256),java.nio.charset.StandardCharsets.UTF_8).contains(":free");}catch(java.io.IOException ignored){}}
  if(nativeProcess){Context scoped=new ContextWrapper(this){@Override public Context getApplicationContext(){return this;}@Override public SharedPreferences getSharedPreferences(String name,int mode){return super.getSharedPreferences(name.equals("settings")?"free-settings":name,mode);}};controller=new VpnController(scoped,true);}
  else{controller=new VpnController(this,false);NativeVpnIpc.register(this,controller);}
 }
 public VpnController controller(){return controller;}
}
