package com.kvpn.app;
import android.test.InstrumentationTestCase;
public final class VlessDirectoryDeviceTest extends InstrumentationTestCase {
 public void testFetchCountriesAndSingaporeKeys()throws Exception{
  var c=getInstrumentation().getTargetContext();var imported=new ProfileStore(c,"vless_import");String before=imported.exists()?imported.load():null;var countries=VlessDirectory.countries(c,true);assertFalse("Live country fetch required",countries.cached);assertTrue(countries.codes.contains("SG"));var keys=VlessDirectory.keys(c,"SG",true);assertFalse("Live key fetch required",keys.cached);assertFalse(keys.profiles.isEmpty());for(VlessProfile p:keys.profiles)VlessProfile.parse(p.key);assertEquals(before,imported.exists()?imported.load():null);
  assertTrue(VlessDirectory.keys(c,"SG",false).cached);android.os.Bundle b=new android.os.Bundle();b.putString("stream","Directory: "+countries.codes.size()+" countries, "+keys.profiles.size()+" compatible SG candidates\n");getInstrumentation().sendStatus(0,b);
 }
}
