package com.kvpn.app;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;

/** Built-in per-device WARP and optional imported configuration are independent slots. */
public final class ProfileRepository {
    private final Context context;
    private final SharedPreferences preferences;
    private final SharedPreferences recoveryPreferences;
    private final ProfileStore personal, imported;
    public ProfileRepository(Context context) {
        this.context=context.getApplicationContext();
        preferences=context.getSharedPreferences("profiles",Context.MODE_PRIVATE);
        // Keep native recovery throttling separate from UI profile-selection writes.
        recoveryPreferences=context.getSharedPreferences("warp-recovery",Context.MODE_PRIVATE);
        if(!recoveryPreferences.contains("recovery_registration_at"))recoveryPreferences.edit().putLong("recovery_registration_at",preferences.getLong("recovery_registration_at",0)).commit();
        personal=new ProfileStore(context,"device");
        imported=new ProfileStore(context); // Retain imports from versions 1.0.x.
    }
    public boolean usingDefault(){return !preferences.getBoolean("use_imported",false);}
    public boolean hasImported(){return imported.exists();}
    public boolean hasPersonalDefault(){return personal.exists();}
    String personalTransportProfile()throws Exception{return personal.load();}
    public boolean needsDeviceProfile(){return usingDefault()&&!hasPersonalDefault();}
    public boolean exists(){return usingDefault()||hasImported();}
    public void useImported()throws IOException{if(!hasImported())throw new IOException("Imported profile unavailable");preferences.edit().putBoolean("use_imported",true).apply();}
    public void useDefault(){preferences.edit().putBoolean("use_imported",false).apply();}
    public synchronized String load()throws Exception {
        if(!usingDefault())return imported.load();
        if(personal.exists())return personal.load();
        int slot=preferences.getInt("bootstrap_slot",-1);
        if(slot<0){slot=new SecureRandom().nextInt(4);preferences.edit().putInt("bootstrap_slot",slot).apply();}
        String text;
        try(InputStream input=context.getAssets().open("warp-bootstrap-"+slot+".conf")){
            text=new String(Streams.read(input,65537),StandardCharsets.UTF_8);
        }
        String endpoint=preferences.getString("bootstrap_endpoint","");
        return ConfigTools.validEndpoint(endpoint)?ConfigTools.withEndpoint(text,endpoint):text;
    }
    /** Read a public setup identity without touching either saved profile slot. */
    public String setupProfile(int slot)throws Exception {
        try(InputStream input=context.getAssets().open("warp-bootstrap-"+slot+".conf")) {
            return new String(Streams.read(input,65537),StandardCharsets.UTF_8);
        }
    }
    int setupSlot(){int slot=preferences.getInt("bootstrap_slot",0);return slot>=0&&slot<4?slot:0;}
    public boolean recoveryAllowed() {
        long last=recoveryPreferences.getLong("recovery_registration_at",0), now=System.currentTimeMillis();
        return last==0 || now-last>=30*60*1000L;
    }
    public boolean beginRecoveryRegistration() {
        return recoveryAllowed() && recoveryPreferences.edit().putLong("recovery_registration_at",System.currentTimeMillis()).commit();
    }
    /** Update the selected slot. Editing an initial route must never promote a public bootstrap key. */
    public synchronized void save(String config)throws Exception {
        if(!usingDefault()){imported.save(config);return;}
        if(personal.exists()){personal.save(config);return;}
        preferences.edit().putString("bootstrap_endpoint",ConfigTools.endpoint(config)).apply();
    }
    public synchronized void savePersonalDefault(String config)throws Exception {personal.save(config);}
    public synchronized void saveImported(String config)throws Exception {
        imported.save(config);preferences.edit().putBoolean("use_imported",true).apply();
    }
}
