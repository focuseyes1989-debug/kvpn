package com.kvpn.app;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
public class GateDirectoryTest {
 private String profile(){return "dev tun\nproto tcp\nremote 8.8.8.8 443\ncipher AES-128-CBC\nauth SHA1\n<ca>test</ca>\n<cert>test</cert>\n<key>test</key>";}
 private String row(String config){return "host,8.8.8.8,12,10,1,Japan,JP,0,0,0,0,2 Weeks,operator,message,"+Base64.getEncoder().encodeToString(config.getBytes(StandardCharsets.UTF_8));}
 @Test public void parsesDirectoryAndDeduplicates()throws Exception{String r=row(profile());assertEquals(1,GateDirectory.parse("*vpn_servers\n#header\n"+r+"\n"+r+"\n*").size());}
 @Test public void handlesQuotedCsv(){assertEquals(Arrays.asList("a","b,c","d\"e"),GateDirectory.csvRow("a,\"b,c\",\"d\"\"e\""));assertTrue(GateDirectory.csvRow("a,\"incomplete").isEmpty());}
 @Test public void rejectsUnsafeProfiles()throws Exception{for(String bad:new String[]{profile()+"\nup script",profile()+"\nplugin library",profile()+"\nremote 8.8.8.8 443",profile().replace("AES-128-CBC","NULL"),profile().replace("<ca>test</ca>","ca /local/file"),profile().replace("remote 8.8.8.8","remote 127.0.0.1")})assertTrue(GateDirectory.parse(row(bad)).isEmpty());}
 @Test public void rejectsPrivateAddresses(){for(String ip:new String[]{"127.0.0.1","10.0.0.1","169.254.1.1","172.16.0.1","192.168.0.1","100.64.0.1","224.0.0.1","256.1.1.1","localhost"})assertFalse(ip,GateDirectory.publicIp(ip));assertTrue(GateDirectory.publicIp("8.8.8.8"));}
 @Test public void rejectsInvalidCountry()throws Exception{assertTrue(GateDirectory.parse(row(profile()).replace(",JP,",",XX,")).isEmpty());}
 @Test public void tunnelConfigHasNoBypassOrPassword()throws Exception{GateDirectory.Server s=GateDirectory.parse(row(profile())).get(0);org.json.JSONObject json=new org.json.JSONObject(s.engineConfig());assertEquals("free-vpn",json.getJSONObject("route").getString("final"));assertEquals("ipv4_only",json.getJSONObject("dns").getString("strategy"));assertEquals("free-vpn",json.getJSONObject("dns").getJSONArray("servers").getJSONObject(0).getString("detour"));org.json.JSONObject endpoint=json.getJSONArray("endpoints").getJSONObject(0);assertTrue(endpoint.getBoolean("block_ipv6"));assertFalse(endpoint.has("username"));assertFalse(endpoint.has("password"));assertFalse(endpoint.has("certificate_path"));assertEquals("sniff",json.getJSONObject("route").getJSONArray("rules").getJSONObject(0).getString("action"));assertEquals("gvisor",json.getJSONArray("inbounds").getJSONObject(0).getString("stack"));}
 @Test public void diversifiesSameCountryCandidates(){List<GateDirectory.Server> servers=Arrays.asList(new GateDirectory.Server("8.8.8.1","JP",100,""),new GateDirectory.Server("8.8.8.2","JP",90,""),new GateDirectory.Server("9.9.9.1","JP",80,""),new GateDirectory.Server("1.1.1.1","US",200,""));var picked=GateDirectory.candidates(servers,"JP",2);assertEquals(2,picked.size());assertEquals("8.8.8.1",picked.get(0).ip);assertEquals("9.9.9.1",picked.get(1).ip);}
 @Test public void boundsDirectory()throws Exception{try{GateDirectory.parse("x".repeat(8*1024*1024+1));fail();}catch(java.io.IOException expected){}}
}
