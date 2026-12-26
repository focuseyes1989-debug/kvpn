package com.kvpn.app;

import com.wireguard.crypto.KeyPair;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import javax.net.ssl.HttpsURLConnection;

/** Best-effort consumer WARP registration; the upstream endpoint is not a public stable API. */
public final class WarpRegistrationProbe {
    static String metadata="";
    public static String register(java.net.Proxy proxy) throws Exception {
        KeyPair keys = new KeyPair();
        JSONObject body = new JSONObject();
        body.put("key", keys.getPublicKey().toBase64());
        body.put("install_id", ""); body.put("fcm_token", ""); body.put("serial_number", "");
        body.put("locale", "en_US"); body.put("model", "K VPN Android"); body.put("type", "Android");
        body.put("key_type", "curve25519"); body.put("tunnel_type", "wireguard");
        body.put("os_version", "16.0.0"); body.put("tos", Instant.now().toString());
        HttpsURLConnection connection = (HttpsURLConnection)new URL("https://api.cloudflareclient.com/v0a5641/reg").openConnection(proxy);
        connection.setRequestMethod("POST"); connection.setConnectTimeout(12000); connection.setReadTimeout(15000);
        connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
        connection.setRequestProperty("User-Agent", "1.1.1.1/6.38.9-5641 (Android 16.0.0)");
        connection.setRequestProperty("CF-Client-Version", "a-6.38.9-5641"); connection.setDoOutput(true);
        try {
            try(OutputStream out = connection.getOutputStream()) { out.write(body.toString().getBytes(StandardCharsets.UTF_8)); }
            int code = connection.getResponseCode();
            if (code < 200 || code >= 300) throw new IOException("WARP registration returned HTTP " + code + ". Try another network or import a WARP .conf profile.");
            String response;
            try(InputStream in = connection.getInputStream()) { response = new String(Streams.read(in, 131072), StandardCharsets.UTF_8); }
            JSONObject root = new JSONObject(response);
            if (root.has("result")) root = root.getJSONObject("result");
            metadata="warp_enabled="+root.opt("warp_enabled")+" tunnel_type="+root.optString("tunnel_type")+" account_type="+(root.optJSONObject("account")==null?"unknown":root.optJSONObject("account").optString("account_type"));
            JSONObject config = root.getJSONObject("config");
            JSONObject addresses = config.getJSONObject("interface").getJSONObject("addresses");
            JSONObject peer = config.getJSONArray("peers").getJSONObject(0);
            String ipv4 = addresses.getString("v4"), ipv6 = addresses.optString("v6");
            byte[] clientId=android.util.Base64.decode(config.getString("client_id"),android.util.Base64.DEFAULT);
            if(clientId.length!=3)throw new IOException("Invalid WARP client ID. Import a compatible WARP profile.");
            return "[Interface]\nPrivateKey = " + keys.getPrivateKey().toBase64() + "\nAddress = " + ipv4 + "/32" +
                    (ipv6.isEmpty() ? "" : ", " + ipv6 + "/128") +
                    "\nDNS = 1.1.1.1, 1.0.0.1\nMTU = 1280\nReserved = "+(clientId[0]&255)+","+(clientId[1]&255)+","+(clientId[2]&255)+"\n\n[Peer]\nPublicKey = " + peer.getString("public_key") +
                    "\nAllowedIPs = 0.0.0.0/0, ::/0\nEndpoint = engage.cloudflareclient.com:2408\nPersistentKeepalive = 25\n";
        } finally { connection.disconnect(); }
    }
}
