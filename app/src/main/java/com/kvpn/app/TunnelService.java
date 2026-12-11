package com.kvpn.app;

import android.app.*;
import android.content.*;
import android.os.*;

public final class TunnelService extends Service {
    public static final String STOP = "com.kvpn.app.STOP";
    private final Handler handler = new Handler(Looper.getMainLooper());
    private PowerManager.WakeLock connectingWake;
    private VpnController controller;
    private final Runnable monitor = new Runnable() {
        @Override public void run() {
            if(controller.status!=VpnController.Status.CONNECTING && connectingWake.isHeld())connectingWake.release();
            if (controller.status == VpnController.Status.IDLE || controller.status == VpnController.Status.ERROR) { stopSelf(); return; }
            controller.updateStatistics();
            getSystemService(NotificationManager.class).notify(7, notification());
            handler.postDelayed(this, 2000);
        }
    };
    @Override public void onCreate() {
        super.onCreate(); connectingWake=getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"KVPN:connecting");connectingWake.setReferenceCounted(false); controller = ((KApplication)getApplication()).controller();
        NotificationChannel channel = new NotificationChannel("vpn", "VPN connection", NotificationManager.IMPORTANCE_LOW);
        getSystemService(NotificationManager.class).createNotificationChannel(channel);
    }
    private Notification notification() {
        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        PendingIntent stop = PendingIntent.getService(this, 1, new Intent(this, TunnelService.class).setAction(STOP), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        return new Notification.Builder(this, "vpn").setSmallIcon(R.drawable.ic_notification).setContentTitle("K VPN")
                .setColor(controller.status==VpnController.Status.CONNECTED?0xFF39E58C:0xFFC9F96C)
                .setContentText(controller.status == VpnController.Status.CONNECTED ? "WARP connected · tap to open" : controller.message)
                .setContentIntent(open).setOngoing(true).setCategory(Notification.CATEGORY_SERVICE)
                .addAction(new Notification.Action.Builder(null, "Disconnect", stop).build()).build();
    }
    @Override public int onStartCommand(Intent intent, int flags, int id) {
        if (intent != null && STOP.equals(intent.getAction())) { controller.disconnect(); }
        else {
            startForeground(7, notification());connectingWake.acquire(240000);
            // protect() is a UID-scoped public API and does not need an attached Service context.
            // Keep this coordinator a plain Service so Android cannot revoke it as a second VPN.
            controller.connect(new android.net.VpnService());
        }
        handler.removeCallbacks(monitor); handler.postDelayed(monitor, 1000);
        return START_NOT_STICKY;
    }
    @Override public void onDestroy() {
        handler.removeCallbacks(monitor);if(connectingWake.isHeld())connectingWake.release();
        if (!controller.freeMode() && controller.status != VpnController.Status.IDLE && controller.status != VpnController.Status.ERROR) controller.disconnect();
        stopForeground(STOP_FOREGROUND_REMOVE); super.onDestroy();
    }
    @Override public IBinder onBind(Intent intent) { return null; }
}
