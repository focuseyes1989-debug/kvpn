package com.kvpn.app;

/** Keep the active profile unchanged until the native service confirms teardown. */
final class PendingNetworkSelection {
    private Runnable pending;

    void choose(boolean connected, Runnable disconnect, Runnable apply) {
        if (pending != null) return;
        if (!connected) { apply.run(); return; }
        pending = apply;
        try { disconnect.run(); }
        catch (RuntimeException error) { pending = null; throw error; }
    }

    void complete(boolean disconnected) {
        if (!disconnected || pending == null) return;
        Runnable apply = pending;
        pending = null;
        apply.run();
    }

    void clear() { pending = null; }
}
