package com.kvpn.app;
import org.junit.Test;import static org.junit.Assert.*;import org.json.*;
public class DnsOnlyConfigTest {
 @Test public void dnsOnlyDoesNotCreateDefaultRoutesOrVpnExit()throws Exception {
  JSONObject c=DnsOnlyConfig.build(),tun=c.getJSONArray("inbounds").getJSONObject(0);
  assertFalse(tun.getBoolean("auto_route"));assertFalse(tun.getBoolean("strict_route"));assertEquals("172.29.91.1/32",tun.getJSONArray("address").getString(0));assertEquals("fdfe:dcba:9911::1/128",tun.getJSONArray("address").getString(1));assertFalse(c.has("endpoints"));assertFalse(c.toString().contains("0.0.0.0/0"));
  JSONObject dns=c.getJSONObject("dns").getJSONArray("servers").getJSONObject(0);assertEquals("https",dns.getString("type"));assertEquals("1.1.1.1",dns.getString("server"));assertFalse(dns.has("detour"));assertEquals(1,c.getJSONObject("dns").getJSONArray("servers").length());
  JSONArray rules=c.getJSONObject("route").getJSONArray("rules");assertEquals(53,rules.getJSONObject(0).getInt("port"));assertEquals("hijack-dns",rules.getJSONObject(0).getString("action"));assertEquals("reject",rules.getJSONObject(1).getString("action"));
 }
}
