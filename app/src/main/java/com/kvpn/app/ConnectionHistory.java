package com.kvpn.app;
import java.util.*;
import java.text.SimpleDateFormat;

/** A bounded in-memory status timeline. Raw engine messages, keys and addresses are never retained. */
final class ConnectionHistory {
 static final int LIMIT=80;
 private final ArrayDeque<Entry> entries=new ArrayDeque<>();private String previous="";private long revision;
 private static final Set<String> PROTOCOLS=new HashSet<>(Arrays.asList("WARP","Auto","DNS only","Tor","VLESS + REALITY","Shadowsocks","OpenVPN","VIP","VIP Lightway","VIP Psiphon","VIP OpenVPN UDP","VIP Outline","VIP Trojan"));
 private static final class Entry{final long at;final String text;Entry(long at,String text){this.at=at;this.text=text;}}
 synchronized void observe(String state,String message,String protocol){
  String mode=PROTOCOLS.contains(protocol)?protocol:"VPN",detail;
  switch(state){case "CONNECTING":detail=progress(message);break;case "CONNECTED":detail="Connected";break;case "STOPPING":detail="Disconnecting";break;case "ERROR":detail=failure(message);break;case "IDLE":detail="Not connected";break;default:return;}
  String key=state+"|"+mode+"|"+detail;if(key.equals(previous))return;previous=key;entries.addLast(new Entry(System.currentTimeMillis(),detail+" · "+mode));while(entries.size()>LIMIT)entries.removeFirst();revision++;
 }
 private static String progress(String raw){String text=raw==null?"":raw.toLowerCase(Locale.ROOT);
  if(text.contains("recover"))return "Recovering connection profile";
  if(text.contains("switching")||text.contains("fallback"))return "Trying another transport";
  if(text.contains("creating")||text.contains("register"))return "Creating device profile";
  if(text.contains("first setup"))return "First setup · checking routes";
  if(text.contains("verif")||text.contains("checking"))return "Checking connection";
  if(text.contains("refresh")||text.contains("getting"))return "Refreshing server information";
  if(text.contains("route"))return "Trying connection route";
  if(text.contains("bootstrap")||text.contains("circuit"))return "Building Tor circuit";
  if(text.contains("starting"))return "Starting VPN service";
  if(text.contains("prepar"))return "Preparing connection";
  return "Connecting";
 }
 private static String failure(String raw){String text=raw==null?"":raw.toLowerCase(Locale.ROOT);if(text.contains("timeout")||text.contains("timed out"))return "Connection timed out";if(text.contains("expired")||text.contains("allowance")||text.contains("quota"))return "Access or allowance unavailable";if(text.contains("not responding"))return "VPN service not responding";return "Connection failed";}
 synchronized long revision(){return revision;}
 synchronized int size(){return entries.size();}
 synchronized void clear(){entries.clear();revision++;}
 synchronized String text(){if(entries.isEmpty())return "No connection events yet.";SimpleDateFormat format=new SimpleDateFormat("HH:mm:ss",Locale.US);StringBuilder out=new StringBuilder();for(Entry entry:entries){if(out.length()>0)out.append('\n');out.append(format.format(new Date(entry.at))).append("  ").append(entry.text);}return out.toString();}
}
