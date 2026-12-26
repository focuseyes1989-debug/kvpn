package com.kvpn.app;
import org.junit.Test;
import java.io.IOException;
import org.json.*;
import static org.junit.Assert.*;

public class PrivateOpenVpnProfileTest {
 static String fixture(){String cert="-----BEGIN CERTIFICATE-----\nAAAA\n-----END CERTIFICATE-----";return "client\ndev tun\nproto udp\nremote 8.8.8.8 8443\nremote-cert-tls server\nverify-x509-name test-server name\ntls-version-min 1.2\ndata-ciphers AES-256-GCM:AES-128-GCM\ncipher AES-256-GCM\nauth SHA256\n<ca>\n"+cert+"\n</ca>\n<cert>\n"+cert+"\n</cert>\n<key>\n-----BEGIN PRIVATE KEY-----\nAAAA\n-----END PRIVATE KEY-----\n</key>\n<tls-crypt>\n-----BEGIN OpenVPN Static key V1-----\n"+"00".repeat(256)+"\n-----END OpenVPN Static key V1-----\n</tls-crypt>\n";}
 @Test public void privateUdpKeepsCertificateAndNameVerification()throws Exception {
  var p=PrivateOpenVpnProfile.parse(fixture());assertEquals(8443,p.port);
  var root=new JSONObject(p.engineConfig());var endpoint=root.getJSONArray("endpoints").getJSONObject(0);
  assertEquals("udp",endpoint.getString("network"));assertTrue(endpoint.getBoolean("block_ipv6"));assertTrue(endpoint.getBoolean("route_no_pull"));assertEquals("no",endpoint.getString("allow_compression"));
  assertEquals("server",endpoint.getJSONObject("tls").getString("remote_certificate_tls"));assertEquals("test-server",endpoint.getJSONObject("tls").getString("server_name"));assertEquals("tls_crypt",endpoint.getJSONObject("tls").getJSONObject("control_wrap").getString("type"));
  assertEquals("free-vpn",root.getJSONObject("route").getString("final"));assertEquals("free-vpn",root.getJSONObject("dns").getJSONArray("servers").getJSONObject(0).getString("detour"));assertEquals("warn",root.getJSONObject("log").getString("level"));
 }
 @Test public void perClientControlKeyIsSupported()throws Exception {
  String source=fixture().replace("tls-crypt>","tls-crypt-v2>").replace("OpenVPN Static key V1","OpenVPN tls-crypt-v2 client key");
  var endpoint=new JSONObject(PrivateOpenVpnProfile.parse(source).engineConfig()).getJSONArray("endpoints").getJSONObject(0);
  assertEquals("tls_crypt_v2",endpoint.getJSONObject("tls").getJSONObject("control_wrap").getString("type"));
  try{PrivateOpenVpnProfile.parse(source.replace("client key","server key"));fail("Server key accepted");}catch(IOException expected){}
 }
 @Test public void scriptsCompressionUnverifiedTlsAndTcpAreRejected()throws Exception {
  String source=fixture();for(String bad:new String[]{source+"up /tmp/run\n",source+"script-security 2\n",source+"plugin plugin.so\n",source+"comp-lzo\n",source+"auth-user-pass /tmp/password\n",source.replace("proto udp","proto tcp"),source.replace("remote-cert-tls server","remote-cert-tls client"),source.replace("tls-version-min 1.2","tls-version-min 1.0"),source.replace("8.8.8.8 8443","127.0.0.1 8443"),source.replace("8.8.8.8 8443","192.168.1.1 8443"),source.replace(" name\n"," subject\n"),source.replace("AES-256-GCM","AES-256-CBC"),source+"remote 9.9.9.9 8443\n",source.replace("<ca>","<ca>\nx\n</ca>\n<ca>"),source.replace("<tls-crypt>","<tls-auth>"),"x".repeat(65537)}){
   try{PrivateOpenVpnProfile.parse(bad);fail("Unsafe profile accepted");}catch(IOException expected){assertFalse(expected.getMessage().contains("AAAA"));}
  }
 }
}
