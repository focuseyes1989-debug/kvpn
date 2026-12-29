package com.kvpn.app;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
import static com.kvpn.app.GateTransport.*;

public class GateTransportTest {
    private final GateQuality.Result quality=new GateQuality.Result(Collections.emptyMap(),Collections.emptySet());
    private String row(String proto,String ip){
        String profile="dev tun\nproto "+proto+"\nremote "+ip+" 443\ncipher AES-128-CBC\nauth SHA1\n<ca>test</ca>\n<cert>test</cert>\n<key>test</key>";
        return "host,"+ip+",12,10,1,Japan,JP,0,0,0,0,2 Weeks,operator,message,"+Base64.getEncoder().encodeToString(profile.getBytes(java.nio.charset.StandardCharsets.UTF_8))+"\n";
    }
    @Test public void sameIpSupportsBoth()throws Exception{
        var servers=GateDirectory.parse(row("tcp","8.8.8.8")+row("udp","8.8.8.8"));
        assertEquals(2,servers.size());
        for(var p:new GateTransport[]{UDP,TCP}){
            var picked=p.attempts(servers,quality,null,5);
            assertEquals(1,picked.size());
            var endpoint=new org.json.JSONObject(picked.get(0).engineConfig()).getJSONArray("endpoints").getJSONObject(0);
            assertEquals(p.name().toLowerCase(Locale.ROOT),endpoint.getString("network"));
        }
    }
    @Test public void autoReservesTcp()throws Exception{
        var servers=GateDirectory.parse(row("tcp","8.8.8.8")+row("udp","1.1.1.1")+row("udp","9.9.9.9"));
        var picked=AUTO.attempts(servers,quality,"JP",2);
        assertEquals(UDP,picked.get(0).transport());
        assertEquals(TCP,picked.get(1).transport());
        assertEquals(3,AUTO.attempts(servers,quality,null,5).size());
        assertTrue(UDP.attempts(servers,quality,"US",5).isEmpty());
        assertTrue(UDP.attempts(TCP.filter(servers),quality,null,5).isEmpty());
        assertEquals(AUTO,read(""));
    }
    @Test public void verifiedServerMustRemainInCurrentProtocolAndCountry()throws Exception{
        var servers=GateDirectory.parse(row("tcp","8.8.8.8")+row("tcp","9.9.9.9")+row("udp","1.1.1.1"));
        var auto=AUTO.attempts(servers,quality,null,3,"","9.9.9.9");
        assertEquals(UDP,auto.get(0).transport());
        assertEquals("9.9.9.9",auto.get(1).ip);
        assertEquals("8.8.8.8",auto.get(2).ip);
        assertTrue(TCP.attempts(servers,quality,"US",3,"","9.9.9.9").isEmpty());
        assertEquals(2,TCP.attempts(servers,quality,null,3,"","1.1.1.1").size());
    }
}
