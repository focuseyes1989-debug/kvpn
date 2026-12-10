package com.kvpn.app;

import org.junit.Test;
import static org.junit.Assert.*;
import java.io.*;
import java.nio.charset.StandardCharsets;

public class ConfigToolsTest {
    @Test public void validatesEndpointWithoutAllowingConfigInjection() {
        assertTrue(ConfigTools.validEndpoint("188.114.98.205:4500"));
        assertTrue(ConfigTools.validEndpoint("[2606:4700::1]:2408"));
        assertTrue(ConfigTools.validEndpoint("engage.cloudflareclient.com:2408"));
        assertFalse(ConfigTools.validEndpoint("1.1.1.1:0"));
        assertFalse(ConfigTools.validEndpoint("1.1.1.1:65536"));
        assertFalse(ConfigTools.validEndpoint("host:2408\nAllowedIPs = 10.0.0.0/8"));
        assertFalse(ConfigTools.validEndpoint("https://host:2408"));
    }
    @Test public void endpointReplacementPreservesKeysAndRoutes() {
        String config="[Interface]\nPrivateKey = test-key\nAddress = 172.16.0.2/32\n[Peer]\nEndpoint = old.example:2408\nAllowedIPs = 0.0.0.0/0, ::/0\n";
        String result=ConfigTools.withEndpoint(config,"[2606:4700::1]:500");
        assertEquals("[2606:4700::1]:500",ConfigTools.endpoint(result));
        assertTrue(result.contains("PrivateKey = test-key"));
        assertTrue(result.contains("AllowedIPs = 0.0.0.0/0, ::/0"));
    }
    @Test public void removesExtensionsWithoutRemovingStandardFields() {
        String result=ConfigTools.normalize("\uFEFF[Interface]\r\nPrivateKey = key\r\nReserved = 1,2,3\r\nMTU = 1280\r\n[Peer]\r\nEndpoint = a:2408\r\n");
        assertTrue(result.contains("Reserved")); assertFalse(result.contains("\uFEFF"));
        assertArrayEquals(new byte[]{1,2,3},ConfigTools.reserved(result));
        assertFalse(ConfigTools.wireguardConfig(result).contains("Reserved"));
        assertTrue(result.contains("MTU = 1280"));assertEquals("a:2408",ConfigTools.endpoint(result));
    }
    @Test public void boundsUntrustedFileReads() throws Exception {
        byte[] bytes=new byte[70000];
        assertEquals(65537,Streams.read(new ByteArrayInputStream(bytes),65537).length);
        assertEquals("small",new String(Streams.read(new ByteArrayInputStream("small".getBytes(StandardCharsets.UTF_8)),20),StandardCharsets.UTF_8));
    }
    @Test(expected=IllegalArgumentException.class) public void rejectsMissingEndpoint() {
        ConfigTools.withEndpoint("[Peer]\nPublicKey = x\n","a:2408");
    }
    @Test(expected=IllegalArgumentException.class) public void rejectsInvalidReservedByte() {ConfigTools.reserved("Reserved = 1,256,3\n");}
}
