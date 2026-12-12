package com.kvpn.app;

import android.test.InstrumentationTestCase;
import org.json.*;
import com.kvpn.kvpnengine.Kvpnengine;

public final class VlessNativeDeviceTest extends InstrumentationTestCase {
 public void testRealityEngineStartsWithoutTunOrServerConnection()throws Exception{
  assertTrue("Native runtime must be isolated",android.app.Application.getProcessName().endsWith(":free"));
  String key="vless://11111111-2222-4333-8444-555555555555@server.example:443?security=reality&type=tcp&sni=www.example.com&pbk=jNXHt1yRo0vDuchQlIP6Z0ZvjT3KtzVI-T4E7RoLJS0&sid=0123456789abcdef&fp=chrome&flow=xtls-rprx-vision";
  JSONObject config=new JSONObject(VlessProfile.parse(key).engineConfig("8.8.8.8"));config.remove("inbounds");config.getJSONObject("route").put("auto_detect_interface",false);
  String interfaces=new JSONArray().put(new JSONObject().put("Name","lo").put("Index",1).put("MTU",65536).put("Addresses",new JSONArray().put("127.0.0.1/8"))).toString();
  var engine=Kvpnengine.start(config.toString(),-1,fd->true,interfaces,"lo");try{assertNotNull(engine);}finally{engine.close();}
 }
}
