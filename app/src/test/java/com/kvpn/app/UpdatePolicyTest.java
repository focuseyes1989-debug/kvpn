package com.kvpn.app;

import org.junit.Test;
import static org.junit.Assert.*;

public final class UpdatePolicyTest {
    @Test public void comparesNumericVersionsRatherThanText(){
        assertTrue(UpdatePolicy.compareVersions("v1.10.0","1.9.9")>0);
        assertTrue(UpdatePolicy.compareVersions("v2.0.0","1.99.99")>0);
        assertEquals(0,UpdatePolicy.compareVersions("v1.2.0","1.2"));
        assertTrue(UpdatePolicy.compareVersions("1.1.0","1.2.0")<0);
    }
    @Test(expected=IllegalArgumentException.class)public void rejectsUnexpectedVersionLabels(){UpdatePolicy.compareVersions("v1.2.0<script>","1.1.0");}
    @Test public void acceptsOnlyOfficialHttpsReleaseApks(){
        assertTrue(UpdatePolicy.validAssetUrl("https://github.com/focuseyes1989-debug/kvpn/releases/download/v1.2.0/K-VPN-1.2.0.apk"));
        assertFalse(UpdatePolicy.validAssetUrl("https://github.com/another/repo/releases/download/v1.2.0/K-VPN.apk"));
        assertFalse(UpdatePolicy.validAssetUrl("http://github.com/focuseyes1989-debug/kvpn/releases/download/v1.2.0/K-VPN.apk"));
        assertFalse(UpdatePolicy.validAssetUrl("https://github.com.evil.example/focuseyes1989-debug/kvpn/releases/download/v1.2.0/K-VPN.apk"));
    }
    @Test public void rejectsCredentialsPortsAndTraversalInDownloadUrls(){
        assertFalse(UpdatePolicy.validAssetUrl("https://user@github.com/focuseyes1989-debug/kvpn/releases/download/v1.2.0/K-VPN.apk"));
        assertFalse(UpdatePolicy.validAssetUrl("https://github.com:8443/focuseyes1989-debug/kvpn/releases/download/v1.2.0/K-VPN.apk"));
        assertFalse(UpdatePolicy.validAssetUrl("https://github.com/focuseyes1989-debug/kvpn/releases/download/../other/K-VPN.apk"));
        assertFalse(UpdatePolicy.validAssetUrl("https://github.com/focuseyes1989-debug/kvpn/releases/download/%2e%2e/other/K-VPN.apk"));
    }
    @Test public void requiresAFullSha256Digest(){
        assertTrue(UpdatePolicy.validDigest("sha256:"+"a".repeat(64)));
        assertFalse(UpdatePolicy.validDigest("sha256:"+"a".repeat(63)));
        assertFalse(UpdatePolicy.validDigest("md5:"+"a".repeat(32)));
        assertFalse(UpdatePolicy.validDigest("sha256:"+"z".repeat(64)));
        assertFalse(UpdatePolicy.validDigest(null));
    }
    @Test public void acceptsOnlyTheRequestedResumeRange(){
        assertTrue(UpdatePolicy.validContentRange("bytes 100-999/1000",100,1000));
        assertFalse(UpdatePolicy.validContentRange("bytes 0-999/1000",100,1000));
        assertFalse(UpdatePolicy.validContentRange("bytes 100-999/2000",100,1000));
        assertFalse(UpdatePolicy.validContentRange("bytes 100-500/1000",100,1000));
        assertFalse(UpdatePolicy.validContentRange("bytes 100-999/*",100,1000));
        assertFalse(UpdatePolicy.validContentRange(null,100,1000));
    }
}
