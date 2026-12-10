package com.kvpn.app;
import org.junit.Test;
import java.io.IOException;
import java.util.*;
import static org.junit.Assert.*;
public final class ProfileRecoveryTest {
    static class Fake implements ProfileRecovery.Steps {
        boolean active=true,allowed=true,registrationFails=false,newWorks=true,cancelOnRegister=false;
        int registrations,commits;String saved="old";List<String> seen=new ArrayList<>();
        public boolean active(){return active;}
        public boolean verify(String config){seen.add(config);return config.equals("setup-ok")||config.equals("new")&&newWorks;}
        public boolean beginRegistration(){return allowed;}
        public String register()throws Exception {registrations++;if(registrationFails)throw new IOException();if(cancelOnRegister)active=false;return "new";}
        public void commit(String config){commits++;saved=config;}
    }
    @Test public void replacesOnlyAfterBothTunnelsVerified()throws Exception {Fake f=new Fake();assertTrue(ProfileRecovery.recover(Arrays.asList("setup-bad","setup-ok"),f));assertEquals(Arrays.asList("setup-bad","setup-ok","new"),f.seen);assertEquals("new",f.saved);assertEquals(1,f.commits);}
    @Test public void blockedNetworkNeverRegistersOrReplaces()throws Exception {Fake f=new Fake();assertFalse(ProfileRecovery.recover(Arrays.asList("bad","also-bad"),f));assertEquals(0,f.registrations);assertEquals("old",f.saved);}
    @Test public void failedReplacementKeepsOldAndDoesNotLoopRegistration()throws Exception {Fake f=new Fake();f.newWorks=false;assertFalse(ProfileRecovery.recover(Arrays.asList("setup-ok","setup-ok"),f));assertEquals(1,f.registrations);assertEquals("old",f.saved);assertEquals(0,f.commits);}
    @Test public void cooldownPreventsRegistration()throws Exception {Fake f=new Fake();f.allowed=false;assertFalse(ProfileRecovery.recover(Arrays.asList("setup-ok"),f));assertEquals(0,f.registrations);assertEquals("old",f.saved);}
    @Test public void registrationFailurePreservesSavedProfile()throws Exception {Fake f=new Fake();f.registrationFails=true;try{ProfileRecovery.recover(Arrays.asList("setup-ok"),f);fail();}catch(IOException expected){}assertEquals("old",f.saved);assertEquals(0,f.commits);}
    @Test public void canceledRegistrationCannotCommit()throws Exception {Fake f=new Fake();f.cancelOnRegister=true;try{ProfileRecovery.recover(Arrays.asList("setup-ok"),f);fail();}catch(IOException expected){}assertEquals("old",f.saved);assertEquals(0,f.commits);assertEquals(Arrays.asList("setup-ok"),f.seen);}
    @Test public void cancellationBeforeStartDoesNoNetworkWork()throws Exception {Fake f=new Fake();f.active=false;try{ProfileRecovery.recover(Arrays.asList("setup-ok"),f);fail();}catch(IOException expected){}assertTrue(f.seen.isEmpty());assertEquals(0,f.registrations);}
}
