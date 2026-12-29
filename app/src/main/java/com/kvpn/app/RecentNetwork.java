package com.kvpn.app;
import java.util.*;
import org.json.*;

/** Recent selection references only: credentials remain in their existing encrypted profile slots. */
final class RecentNetwork {
 static final int LIMIT=6;
 enum Kind{WARP,AUTO,DNS,TOR,OPENVPN,VLESS,VLESS_IMPORTED,SHADOWSOCKS,VIP,LIGHTWAY,PSIPHON_MANAGED,PSIPHON_PROFILE,UDP_MANAGED,UDP_PROFILE,OUTLINE_PRIVATE,TROJAN_PRIVATE}
 static final String[] FLAGS={"auto_mode","free_vpn","dns_only","tor_mode","vless_mode","vless_public_mode","outline_mode","vip_mode","lightway_mode","psiphon_mode","psiphon_managed","private_openvpn","managed_openvpn","free_auto"};
 final Kind kind;final String country,server;final boolean importedWarp;
 RecentNetwork(Kind kind,String country,String server,boolean importedWarp){
  this.kind=Objects.requireNonNull(kind);boolean regional=kind==Kind.OPENVPN||kind==Kind.VLESS||kind==Kind.SHADOWSOCKS;String code=country==null?"AUTO":country.toUpperCase(Locale.ROOT);
  if(regional&&!code.equals("AUTO")&&!Arrays.asList(Locale.getISOCountries()).contains(code))throw new IllegalArgumentException("Invalid country");this.country=regional?code:"AUTO";
  if(kind==Kind.SHADOWSOCKS){String host=server==null?"AUTO":server;if(!host.equals("AUTO")&&(!host.matches("[A-Za-z0-9][A-Za-z0-9.-]{0,251}[A-Za-z0-9]")||host.equals("PRIVATE")||host.equals("TROJAN")))throw new IllegalArgumentException("Invalid public server reference");this.server=host;}else this.server=kind==Kind.OPENVPN?GateTransport.read(server).name():"";
  this.importedWarp=(kind==Kind.WARP||kind==Kind.AUTO)&&importedWarp;
 }
 String id(){return kind+"|"+country+"|"+server+"|"+importedWarp;}
 Map<String,Object> settings(){Map<String,Object> values=new LinkedHashMap<>();for(String key:FLAGS)values.put(key,false);
  switch(kind){
   case WARP:break;case AUTO:values.put("auto_mode",true);break;
   case DNS:values.put("free_vpn",true);values.put("dns_only",true);break;
   case TOR:values.put("free_vpn",true);values.put("tor_mode",true);break;
   case OPENVPN:values.put(GateTransport.KEY,server);values.put("free_vpn",true);values.put("free_auto",country.equals("AUTO"));if(!country.equals("AUTO"))values.put("free_country",country);break;
   case VLESS:case VLESS_IMPORTED:values.put("free_vpn",true);values.put("vless_mode",true);values.put("vless_public_mode",kind==Kind.VLESS);if(kind==Kind.VLESS)values.put("vless_country",country);break;
   case SHADOWSOCKS:case OUTLINE_PRIVATE:case TROJAN_PRIVATE:values.put("free_vpn",true);values.put("outline_mode",true);values.put("outline_server",kind==Kind.OUTLINE_PRIVATE?"PRIVATE":kind==Kind.TROJAN_PRIVATE?"TROJAN":server);if(kind==Kind.SHADOWSOCKS)values.put("outline_country",country);break;
   case VIP:case LIGHTWAY:values.put("free_vpn",true);values.put("vless_mode",true);values.put("vip_mode",true);values.put("lightway_mode",kind==Kind.LIGHTWAY);break;
   case PSIPHON_MANAGED:case PSIPHON_PROFILE:values.put("free_vpn",true);values.put("psiphon_mode",true);values.put("psiphon_managed",kind==Kind.PSIPHON_MANAGED);break;
   case UDP_MANAGED:case UDP_PROFILE:values.put("free_vpn",true);values.put("private_openvpn",true);values.put("managed_openvpn",kind==Kind.UDP_MANAGED);break;
  }return values;
 }
 JSONObject json()throws JSONException{return new JSONObject().put("kind",kind.name()).put("country",country).put("server",server).put("importedWarp",importedWarp);}
 static List<RecentNetwork> read(String raw){List<RecentNetwork> entries=new ArrayList<>();if(raw==null||raw.length()>16384)return entries;try{JSONArray array=new JSONArray(raw);Set<String> seen=new HashSet<>();for(int i=0;i<array.length()&&entries.size()<LIMIT;i++)try{JSONObject item=array.getJSONObject(i);RecentNetwork entry=new RecentNetwork(Kind.valueOf(item.getString("kind")),item.optString("country","AUTO"),item.optString("server",""),item.optBoolean("importedWarp"));if(seen.add(entry.id()))entries.add(entry);}catch(Exception invalid){}}catch(JSONException invalid){}return entries;}
 static String add(String raw,RecentNetwork latest){try{JSONArray out=new JSONArray().put(latest.json());for(RecentNetwork entry:read(raw))if(!entry.id().equals(latest.id())&&out.length()<LIMIT)out.put(entry.json());return out.toString();}catch(JSONException impossible){throw new IllegalStateException(impossible);}}
}
