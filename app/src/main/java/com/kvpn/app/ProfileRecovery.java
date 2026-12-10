package com.kvpn.app;

import java.io.InterruptedIOException;
import java.util.List;

/** A replacement is committed only after its own tunnel is verified. */
public final class ProfileRecovery {
    public interface Steps {
        boolean active();
        boolean verify(String config) throws Exception;
        boolean beginRegistration();
        String register() throws Exception;
        void commit(String config) throws Exception;
    }
    private static void check(Steps steps)throws InterruptedIOException {
        if(!steps.active())throw new InterruptedIOException("Recovery canceled");
    }
    public static boolean recover(List<String> setupProfiles,Steps steps)throws Exception {
        for(String setup:setupProfiles){
            check(steps);
            if(!steps.verify(setup))continue;
            check(steps);
            if(!steps.beginRegistration())return false;
            String replacement=steps.register();
            check(steps);
            if(!steps.verify(replacement))return false;
            check(steps);
            steps.commit(replacement);
            return true;
        }
        return false;
    }
}
