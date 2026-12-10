package com.kvpn.app;

import java.io.*;

final class Streams {
    private Streams() {}
    static byte[] read(InputStream in, int limit) throws IOException {
        ByteArrayOutputStream result = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096]; int count;
        while (result.size() < limit && (count = in.read(buffer, 0, Math.min(buffer.length, limit-result.size()))) != -1) {
            result.write(buffer, 0, count);
        }
        return result.toByteArray();
    }
}
