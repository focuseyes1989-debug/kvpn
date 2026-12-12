package com.kvpn.app;

import android.test.InstrumentationTestCase;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/** Exercises encrypted import without connecting to any test or third-party server. */
public final class VlessImportDeviceTest extends InstrumentationTestCase {
 public void testEncryptedImportRoundTrip()throws Exception{
  var context=getInstrumentation().getTargetContext();File file=new File(context.getNoBackupFilesDir(),"vless_import.enc");byte[] before=file.exists()?Files.readAllBytes(file.toPath()):null;
  String key="vless://11111111-2222-4333-8444-555555555555@server.example:443?security=reality&type=tcp&sni=www.example.com&pbk=jNXHt1yRo0vDuchQlIP6Z0ZvjT3KtzVI-T4E7RoLJS0&sid=0123456789abcdef&fp=chrome&flow=xtls-rprx-vision";
  try{VlessProfile.parse(key);ProfileStore store=new ProfileStore(context,"vless_import");store.save(key);assertEquals(key,store.load());assertFalse(new String(Files.readAllBytes(file.toPath()),StandardCharsets.ISO_8859_1).contains("11111111-2222"));assertEquals("xtls-rprx-vision",VlessProfile.parse(store.load()).flow);}
  finally{if(before==null){if(file.exists()&&!file.delete())throw new java.io.IOException("Could not remove test import");}else Files.write(file.toPath(),before);}
 }
}
