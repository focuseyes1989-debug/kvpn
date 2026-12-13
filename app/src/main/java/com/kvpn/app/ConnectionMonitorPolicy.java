package com.kvpn.app;
/** UI telemetry cadence only; never changes tunnel or transport keepalive settings. */
final class ConnectionMonitorPolicy {
 static final long UI_LEASE_MS=10000,UI_RENEW_MS=5000;
 static boolean visible(long now,long visibleUntil,boolean screenOn){return screenOn&&now<visibleUntil;}
 static long delay(boolean changing,boolean visible){return changing?1000:visible?2000:30000;}
 static boolean publish(boolean visible,String previous,String current){return visible||!current.equals(previous);}
 private ConnectionMonitorPolicy(){}
}
