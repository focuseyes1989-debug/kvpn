package com.kvpn.app;

import android.content.Context;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** Device-local encrypted storage for personal and imported profiles. */
public final class ProfileStore {
    private static final String ALIAS = "kvpn.profile.v1";
    private final File file;
    public ProfileStore(Context context) { this(context,"profile"); }
    public ProfileStore(Context context,String name) {
        if(!name.matches("[a-z_]+"))throw new IllegalArgumentException("Invalid profile slot");
        file = new File(context.getNoBackupFilesDir(), name+".enc");
    }
    private SecretKey key() throws Exception {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore"); store.load(null);
        if (store.containsAlias(ALIAS)) return (SecretKey)store.getKey(ALIAS, null);
        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
        return generator.generateKey();
    }
    public synchronized boolean exists() { return file.isFile(); }
    public synchronized void save(String config) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding"); cipher.init(Cipher.ENCRYPT_MODE, key());
        byte[] ciphertext = cipher.doFinal(config.getBytes(StandardCharsets.UTF_8));
        android.util.AtomicFile atomic = new android.util.AtomicFile(file);
        FileOutputStream out = atomic.startWrite();
        try {
            out.write(cipher.getIV().length); out.write(cipher.getIV()); out.write(ciphertext); atomic.finishWrite(out);
        } catch (Exception e) { atomic.failWrite(out); throw e; }
    }
    public synchronized String load() throws Exception {
        try (FileInputStream in = new FileInputStream(file)) {
            int length = in.read(); if (length != 12) throw new IOException("Profile storage is invalid. Import your profile again.");
            byte[] iv = Streams.read(in, length);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding"); cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(128, iv));
            return new String(cipher.doFinal(Streams.read(in, 131072)), StandardCharsets.UTF_8);
        }
    }
}
