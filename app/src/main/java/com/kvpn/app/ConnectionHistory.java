package com.kvpn.app;
import java.util.*;
import java.text.SimpleDateFormat;
import java.util.function.LongSupplier;
import java.util.regex.*;

/** Bounded local status timeline. Raw engine text and addresses are never retained. */
final class ConnectionHistory {
 static final int LIMIT=80;
 private final ArrayDeque<Entry> entries=new ArrayDeque<>();private final LongSupplier clock;private String previous="",lastState="";private long revision,started=-1,elapsed=-1;private boolean successfulAttempt;
 private static final Set<String> PROTOCOLS=new HashSet<>(Arrays.asList("WARP","Auto","DNS only","Tor","VLESS + REALITY","Shadowsocks","OpenVPN","VIP","VIP Lightway","VIP Psiphon","VIP OpenVPN UDP","VIP Outline","VIP Trojan"));
 private static final Pattern ROUTE=Pattern.compile("(?i)\\broute\\s+(\\d{1,3})(?![\\d.])"),SETUP=Pattern.compile("(?i)first setup\\s*·\\s*([1-3])\\s*/\\s*3\\b"),PROFILE=Pattern.compile("(?i)\\bprofile\\s+([1-4])(?![\\d.])"),TOR=Pattern.compile("(?i)^connecting tor(?: via warp)?\\s*·\\s*(100|[0-9]{1,2})%"),SERVER=Pattern.compile("(?i)\\bserver\\s+(\\d{1,3})\\s*/\\s*(\\d{1,3})(?![\\d.])"),SS=Pattern.compile("(?i)^.*shadowsocks\\s*·.*·\\s*(\\d{1,3})\\s*/\\s*(\\d{1,3})\\s*$"),REALITY=Pattern.compile("(?i)^connecting reality\\s*·.*·\\s*(\\d{1,3})\\s*$");
 static final class Info {
  final int warpPort;final boolean warpRelay,reality,verified;final String selectedCountry;
  Info(int port,boolean relay,boolean reality,boolean verified,String country){warpPort=port>0&&port<=65535?port:0;warpRelay=relay;this.reality=reality;this.verified=verified;String code=country==null?"":country.toUpperCase(Locale.ROOT);selectedCountry=Arrays.asList(Locale.getISOCountries()).contains(code)?code:"";}
 }
 private static final Info EMPTY=new Info(0,false,false,false,"");
 private static final class Entry{final long at;final String text;Entry(long at,String text){this.at=at;this.text=text;}}
 ConnectionHistory(){this(()->System.nanoTime()/1_000_000);}
 ConnectionHistory(LongSupplier clock){this.clock=clock;}
 synchronized void observe(String state,String message,String protocol){observe(state,message,protocol,EMPTY);}
 synchronized void observe(String state,String message,String protocol,Info supplied){
  if(state==null)return;Info info=supplied==null?EMPTY:supplied;String mode=PROTOCOLS.contains(protocol)?protocol:"VPN",detail;long now=clock.getAsLong();
  if(state.equals("CONNECTING")&&!lastState.equals("CONNECTING")){started=now;elapsed=-1;successfulAttempt=false;}
  if((state.equals("CONNECTED")||state.equals("ERROR"))&&started>=0&&elapsed<0)elapsed=Math.max(0,now-started);
  if(state.equals("CONNECTED"))successfulAttempt=true;
  switch(state){case "CONNECTING":detail=progress(message);break;case "CONNECTED":detail="Connected";break;case "STOPPING":detail="Disconnecting";break;case "ERROR":detail=failure(message);break;case "IDLE":detail="Not connected";break;default:return;}
  lastState=state;String suffix="";
  if(state.equals("CONNECTING")||state.equals("CONNECTED")){
   if(mode.equals("Auto"))suffix+=" · transport "+(info.reality?"REALITY":"WARP");
   if(mode.equals("OpenVPN")&&message!=null){
    if(message.contains("OpenVPN UDP"))suffix+=" · UDP";
    else if(message.contains("OpenVPN TCP"))suffix+=" · TCP";
   }
   if(info.warpRelay)suffix+=" · via WARP relay";
   if(info.warpPort>0&&(mode.equals("WARP")||mode.equals("Auto")&&!info.reality))suffix+=" · UDP port "+info.warpPort;
   if(!info.selectedCountry.isEmpty()&&(mode.equals("OpenVPN")||mode.equals("VLESS + REALITY")||mode.equals("Shadowsocks")||mode.equals("Auto")&&info.reality))suffix+=" · selected "+new Locale("",info.selectedCountry).getDisplayCountry(Locale.ENGLISH);
   if(state.equals("CONNECTED")&&info.verified)suffix+=" · verification passed";
  }
  if((state.equals("CONNECTED")||state.equals("ERROR")&&!successfulAttempt)&&elapsed>=0)suffix+=String.format(Locale.US,state.equals("CONNECTED")?" · connected in %.1f s":" · failed after %.1f s",elapsed/1000d);
  String key=state+"|"+mode+"|"+detail+suffix;if(key.equals(previous))return;previous=key;String level=state.equals("ERROR")?"ERROR":detail.startsWith("Trying another")||detail.startsWith("Slow-network")||detail.startsWith("Recovery")?"RETRY":"INFO";
  entries.addLast(new Entry(System.currentTimeMillis(),"["+level+"] "+detail+" · "+mode+suffix));while(entries.size()>LIMIT)entries.removeFirst();revision++;
 }
 private static String number(Pattern pattern,String text){Matcher m=pattern.matcher(text);return m.find()?m.group(1):"";}
 private static String fraction(Pattern pattern,String text){Matcher m=pattern.matcher(text);if(!m.find())return "";int n=Integer.parseInt(m.group(1)),total=Integer.parseInt(m.group(2));return n>0&&n<=total?n+"/"+total:"";}
 private static String progress(String raw){String text=raw==null?"":raw.toLowerCase(Locale.ROOT);String route=number(ROUTE,text),profile=number(PROFILE,text),step=number(SETUP,text),percent=number(TOR,text),server=fraction(SERVER,text);if(server.isEmpty())server=fraction(SS,text);
  if(!percent.isEmpty())return "Building Tor circuit · "+percent+"%";
  if(text.contains("recover")){if(text.contains("creating"))return "Recovery · creating personal profile";if(text.contains("verif"))return "Recovery · verifying new profile";return "Recovery · checking setup routes";}
  if(text.contains("switching")||text.contains("fallback"))return "Trying another transport · WARP unavailable";
  if(!step.isEmpty())return "First setup "+step+"/3"+(text.contains("creating")?" · creating device profile":" · checking routes")+(profile.isEmpty()?"":" · profile "+profile)+(route.isEmpty()?"":" · route "+route);
  if(text.contains("creating")||text.contains("register"))return "Creating device profile";
  if(!server.isEmpty())return "Connecting server "+server;
  String reality=number(REALITY,text);if(!reality.isEmpty())return "Connecting REALITY · attempt "+reality;
  if(!route.isEmpty())return (text.contains("retry")?"Slow-network retry":"Trying connection route")+" · attempt "+route;
  if(text.contains("verif"))return "Verifying tunnel and internet access";
  if(text.contains("checking"))return "Checking connection";
  if(text.contains("refresh")||text.contains("getting"))return "Refreshing server information";
  if(text.contains("route"))return "Trying connection route";
  if(text.contains("bootstrap")||text.contains("circuit"))return "Building Tor circuit";
  if(text.contains("starting"))return "Starting VPN service";
  if(text.contains("prepar"))return "Preparing connection";
  return "Connecting";
 }
 private static String failure(String raw){String text=raw==null?"":raw.toLowerCase(Locale.ROOT);
  if(text.contains("not responding"))return "VPN service not responding";
  if(text.contains("check")&&text.contains("key")&&text.contains("certificate")&&text.contains("allowance"))return "Connection failed · check key, TLS or allowance";
  if(text.contains("first setup 1/3"))return "First setup 1/3 · no verified WARP route";
  if(text.contains("device registration")||text.contains("device profile")||text.contains("personal profile"))return "Device profile setup failed";
  if(text.contains("certificate")||text.contains("tls")||text.contains("ssl")||text.contains("handshake"))return "TLS or certificate negotiation failed";
  if(text.contains("expired"))return "Access expired · renew or import a valid key";
  if(text.contains("disabled")||text.contains("revoked"))return "Access disabled or revoked";
  if(text.contains("allowance")||text.contains("quota"))return "Data allowance unavailable";
  if(text.contains("device")||text.contains("activation")||text.contains("bound"))return "Device authorization failed";
  if(text.contains("resolve")||text.contains("dns")||text.contains("unknownhost"))return "DNS lookup failed";
  if(text.contains("timeout")||text.contains("timed out"))return "Connection timed out";
  if(text.contains("refused"))return "Server refused connection";
  if(text.contains("verif")||text.contains("expected private exit"))return "VPN exit verification failed";
  if(text.contains("network")||text.contains("unreachable")||text.contains("could not reach"))return "Network or server unreachable";
  if(text.contains("review")||text.contains("accept")||text.contains("consent"))return "Connection consent required";
  if(text.contains("unavailable"))return "Requested server or profile unavailable";
  return "Connection failed";
 }
 synchronized void setupMiss(int slot,int port,int budget,long elapsed){
  String reason=elapsed>=budget-100?"Timed out":"Not verified";
  entries.addLast(new Entry(System.currentTimeMillis(),"[RETRY] First setup 1/3 · profile "+(slot+1)+" · UDP "+port+" · "+reason+" ("+elapsed+"/"+budget+" ms)"));
  while(entries.size()>LIMIT)entries.removeFirst();
  revision++;
 }
 synchronized long revision(){return revision;}
 synchronized int size(){return entries.size();}
 synchronized void clear(){entries.clear();revision++;}
 synchronized String text(){if(entries.isEmpty())return "No connection events yet.";SimpleDateFormat format=new SimpleDateFormat("HH:mm:ss",Locale.US);StringBuilder out=new StringBuilder();for(Entry entry:entries){if(out.length()>0)out.append('\n');out.append(format.format(new Date(entry.at))).append("  ").append(entry.text);}return out.toString();}
}
