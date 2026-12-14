package com.kvpn.app;

import java.io.IOException;

/** A scanned payload is only a candidate key; activation still needs an explicit Import. */
final class VipQrPayload {
    static String parse(String value)throws Exception{
        if(value==null||value.length()>8192)throw new IOException("Invalid VIP QR code.");
        String key=value.trim();com.kvpn.vip.DeviceVip.activation(key);return key;
    }
}
