package com.kvpn.app;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
public class GateRepositoryTest {
 private GateDirectory.Server server(){return new GateDirectory.Server("8.8.8.8","JP",1,"dev tun\nproto tcp\nremote 8.8.8.8 443\ncipher AES-128-CBC\nauth SHA1\n<ca>test</ca>\n<cert>test</cert>\n<key>test</key>");}
 @Test public void sharesValidatedDirectoryBetweenProcesses()throws Exception{String encoded=GateRepository.encode(Collections.singletonList(server()));var result=GateRepository.decode(encoded);assertEquals("JP",result.servers.get(0).country);assertTrue(result.source.startsWith("Cached directory"));}
 @Test public void rejectsUnsafeCachedProfiles()throws Exception{String encoded=GateRepository.encode(Collections.singletonList(server())).replace("8.8.8.8","127.0.0.1");try{GateRepository.decode(encoded);fail();}catch(java.io.IOException expected){}}
}
