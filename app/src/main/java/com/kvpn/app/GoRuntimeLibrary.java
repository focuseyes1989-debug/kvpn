package com.kvpn.app;
/** Each native process loads exactly one ABI-compatible Go reference runtime. */
public final class GoRuntimeLibrary {
 public static String name(){String name="";if(android.os.Build.VERSION.SDK_INT>=28)name=android.app.Application.getProcessName();else try(java.io.InputStream in=new java.io.FileInputStream("/proc/self/cmdline")){name=new String(Streams.read(in,256),java.nio.charset.StandardCharsets.UTF_8);}catch(java.io.IOException ignored){}return name.endsWith(":psiphon")||name.contains(":psiphon\u0000")?"gojni":"kvpnengine";}
 private GoRuntimeLibrary(){}
}
