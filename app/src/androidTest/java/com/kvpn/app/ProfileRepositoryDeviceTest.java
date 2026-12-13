package com.kvpn.app;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import android.test.InstrumentationTestCase;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** Exercises Android Keystore and persistent selection in an isolated, disposable test namespace. */
@SuppressWarnings("deprecation")
public final class ProfileRepositoryDeviceTest extends InstrumentationTestCase {
    private Context real,scoped;
    private File directory;
    private String prefix;
    @Override protected void setUp()throws Exception {
        super.setUp();real=getInstrumentation().getTargetContext();prefix="kvpn_test_"+UUID.randomUUID()+"_";
        directory=new File(real.getCacheDir(),prefix);assertTrue(directory.mkdir());
        scoped=new ContextWrapper(real){
            @Override public Context getApplicationContext(){return this;}
            @Override public File getNoBackupFilesDir(){return directory;}
            @Override public SharedPreferences getSharedPreferences(String name,int mode){return real.getSharedPreferences(prefix+name,mode);}
        };
    }
    @Override protected void tearDown()throws Exception {
        real.deleteSharedPreferences(prefix+"profiles");
        real.deleteSharedPreferences(prefix+"warp-recovery");
        File[] files=directory.listFiles();if(files!=null)for(File file:files)assertTrue(file.delete());
        assertTrue(directory.delete());super.tearDown();
    }
    public void testChangingSetupRouteNeverPromotesSharedKeys()throws Exception {
        ProfileRepository repository=new ProfileRepository(scoped);
        assertTrue(repository.exists());assertTrue(repository.usingDefault());assertTrue(repository.needsDeviceProfile());
        String initial=repository.load();assertTrue(initial.startsWith("# PUBLIC SETUP-ONLY PROFILE"));
        repository.save(ConfigTools.withEndpoint(initial,"162.159.192.1:500"));
        ProfileRepository reopened=new ProfileRepository(scoped);
        assertTrue(reopened.needsDeviceProfile());assertFalse(reopened.hasPersonalDefault());
        assertEquals("162.159.192.1:500",ConfigTools.endpoint(reopened.load()));
        assertFalse(new File(directory,"device.enc").exists());
    }
    public void testImportAndPersonalDefaultSurviveSwitchingSeparately()throws Exception {
        String personal="[Interface]\nPrivateKey = PERSONAL-TEST-MARKER\n[Peer]\nEndpoint = 188.114.98.1:500\n";
        String imported="[Interface]\nPrivateKey = IMPORTED-TEST-MARKER\n[Peer]\nEndpoint = 188.114.97.1:4500\n";
        ProfileRepository repository=new ProfileRepository(scoped);
        repository.savePersonalDefault(personal);assertFalse(repository.needsDeviceProfile());
        repository.saveImported(imported);assertFalse(repository.usingDefault());assertTrue(repository.hasImported());
        assertEquals(imported,new ProfileRepository(scoped).load());
        repository.useDefault();assertEquals(personal,new ProfileRepository(scoped).load());
        repository.save(ConfigTools.withEndpoint(personal,"188.114.99.1:500"));
        repository.saveImported(imported);assertEquals(imported,repository.load());
        repository.useDefault();assertEquals("188.114.99.1:500",ConfigTools.endpoint(repository.load()));
        try(InputStream input=new FileInputStream(new File(directory,"device.enc"))){
            String ciphertext=new String(Streams.read(input,65536),StandardCharsets.ISO_8859_1);
            assertFalse(ciphertext.contains("PERSONAL-TEST-MARKER"));
        }
    }
}
