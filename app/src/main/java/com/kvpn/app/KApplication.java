package com.kvpn.app;

import android.app.Application;

public final class KApplication extends Application {
    private VpnController controller;
    @Override public void onCreate() { super.onCreate(); controller = new VpnController(this); }
    public VpnController controller() { return controller; }
}
