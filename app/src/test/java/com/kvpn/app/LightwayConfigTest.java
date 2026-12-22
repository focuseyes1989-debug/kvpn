package com.kvpn.app;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;
public final class LightwayConfigTest {
    JSONObject account(String state,String protocol)throws Exception{return new JSONObject().put("license",new JSONObject().put("status",state).put("protocol",protocol)).put("lightway",new JSONObject().put("server_name","test.example").put("ca_pem","test-ca").put("user","test").put("password","test-password"));}
    @Test public void managedUsesOnlyLocalTcpAndExplicitTlsIdentity()throws Exception{JSONObject config=LightwaySession.config(account("active","lightway"),32000);assertEquals("127.0.0.1:32000",config.getString("server"));assertEquals("tcp",config.getString("mode"));assertEquals("test-ca",config.getString("ca_cert"));assertEquals("test.example",config.getString("server_dn"));assertFalse(config.has("insecure"));assertEquals("172.29.91.1",config.getString("tun_local_ip"));assertEquals(1500,config.getInt("outside_mtu"));}
    @Test public void wrongProtocolAndExhaustedKeyAreRejected()throws Exception{for(String[] values:new String[][]{{"active","vless"},{"expired","lightway"},{"quota_reached","lightway"}}){try{LightwaySession.config(account(values[0],values[1]),32000);fail("Inactive/wrong key accepted");}catch(java.io.IOException expected){}}}
}
