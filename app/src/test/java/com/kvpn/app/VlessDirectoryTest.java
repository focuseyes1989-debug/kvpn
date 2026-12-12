package com.kvpn.app;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.io.IOException;
public final class VlessDirectoryTest {
 @Test public void onlyPositiveIsoCountriesAreAccepted()throws Exception{assertEquals(Arrays.asList("JP","SG"),VlessDirectory.parseCountries("{\"by_country\":{\"SG\":3,\"JP\":2,\"../x\":5,\"XX\":9,\"US\":0}}"));}
 @Test public void decodesMixedFeedAndDeduplicatesEndpoint()throws Exception{String key=VlessProfileTest.KEY;String feed=key+"\n"+key+"\nvmess://not-supported\n"+key.replace("type=tcp","type=ws");var result=VlessDirectory.parseKeys(Base64.getEncoder().encodeToString(feed.getBytes(StandardCharsets.UTF_8)));assertEquals(1,result.size());assertFalse(result.get(0).key.contains("#"));}
 @Test public void invalidAndOversizedFeedsAreRejected()throws Exception{for(String feed:new String[]{"not a subscription","vless://bad","x".repeat(4*1024*1024+1)}){try{VlessDirectory.parseKeys(feed);fail();}catch(IOException expected){}}}
 @Test public void capsNumberOfCandidateKeys()throws Exception{StringBuilder feed=new StringBuilder();for(int i=0;i<40;i++)feed.append(VlessProfileTest.KEY.replace("server.example","node"+i+".example")).append('\n');assertEquals(20,VlessDirectory.parseKeys(feed.toString()).size());}
}
