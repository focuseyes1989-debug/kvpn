package com.kvpn.app;
import org.json.JSONObject;import java.nio.charset.StandardCharsets;import java.util.Base64;
/** Private server entries only; public Psiphon discovery is disabled. */
final class PsiphonProfile {
 final String entry,host,name;
 private PsiphonProfile(String entry,String host,String name){this.entry=entry;this.host=host;this.name=name;}
 static PsiphonProfile parse(String input)throws Exception{
  if(input==null||input.length()>131072)throw new IllegalArgumentException("Invalid private Psiphon profile");String text=input.trim(),label="Private Psiphon";
  if(text.startsWith("psiphon://"))text=new String(Base64.getUrlDecoder().decode(text.substring(10)),StandardCharsets.UTF_8);
  if(text.startsWith("{")){JSONObject bundle=new JSONObject(text);text=bundle.getString("entry").trim();label=bundle.optString("name",label).replaceAll("[\\p{Cntrl}]","");if(label.length()>64)label=label.substring(0,64);}
  if(text.length()<40||text.length()>65536||(text.length()&1)!=0)throw new IllegalArgumentException("Invalid private Psiphon entry");byte[] raw=new byte[text.length()/2];for(int i=0;i<raw.length;i++){int a=Character.digit(text.charAt(i*2),16),b=Character.digit(text.charAt(i*2+1),16);if(a<0||b<0)throw new IllegalArgumentException("Invalid private Psiphon entry");raw[i]=(byte)((a<<4)|b);}
  String decoded=new String(raw,StandardCharsets.UTF_8);int json=decoded.indexOf('{');if(json<0)throw new IllegalArgumentException("Invalid private Psiphon entry");JSONObject fields=new JSONObject(decoded.substring(json));String host=fields.optString("ipAddress","");if(!GateDirectory.publicIp(host)||!(decoded.startsWith(host+" ")||decoded.substring(0,json).trim().equals("0 0 0 0")))throw new IllegalArgumentException("A public VPS address is required");if(fields.optString("sshHostKey","").isEmpty()||fields.optString("sshPassword","").isEmpty())throw new IllegalArgumentException("Missing private server authentication");return new PsiphonProfile(text,host,label.isEmpty()?"Private Psiphon":label);
 }
 String config(String directory)throws Exception{return new JSONObject().put("DataRootDirectory",directory).put("TargetServerEntry",entry).put("PropagationChannelId","0011223344556677").put("SponsorId","8899AABBCCDDEEFF").put("DisableRemoteServerListFetcher",true).put("TunnelPoolSize",1).put("EstablishTunnelTimeoutSeconds",35).put("LocalSocksProxyPort",0).put("LocalHttpProxyPort",0).put("EmitDiagnosticNotices",false).put("EmitBytesTransferred",false).put("LimitTunnelProtocols",new org.json.JSONArray().put("TLS-OSSH").put("OSSH")).toString();}
}
