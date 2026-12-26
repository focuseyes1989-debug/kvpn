package com.kvpn.app;

import java.io.IOException;
import java.util.function.BooleanSupplier;

final class AutoFallbackPolicy {
    interface Attempt { boolean run() throws Exception; }
    static void connect(Attempt warp, Runnable stopWarp, Attempt reality, BooleanSupplier canceled) throws Exception {
        check(canceled);
        boolean verified=false;
        try { verified=warp.run(); } catch(IOException unavailable) { /* Try the consented alternative. */ }
        check(canceled);
        if(verified)return;
        stopWarp.run();
        check(canceled);
        if(!reality.run())throw new IOException("Neither WARP nor REALITY could be verified. Your profiles were kept.");
        check(canceled);
    }
    private static void check(BooleanSupplier canceled)throws InterruptedException {
        if(canceled.getAsBoolean()||Thread.currentThread().isInterrupted())throw new InterruptedException("Connection canceled");
    }
}
