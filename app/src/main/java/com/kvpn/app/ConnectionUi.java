package com.kvpn.app;
/** Presentation only. No tunnel, profile or preference mutations. */
final class ConnectionUi {
 static String status(VpnController.Status state,boolean setup){return state==VpnController.Status.STOPPING?"Disconnecting…":setup||state==VpnController.Status.CONNECTING?"Connecting…":state==VpnController.Status.CONNECTED?"Connected":"Not connected";}
 static String error(String message,boolean privateServer){String text=message==null||message.trim().isEmpty()?"Could not connect. Check your network and try again.":message.trim();text=text.replaceAll("[\\p{Cntrl}&&[^\\n\\t]]","");if(privateServer)text=text.replaceAll("(?<![\\d.])(?:\\d{1,3}\\.){3}\\d{1,3}(?!\\d|\\.\\d)","[private server]");return text.length()>1200?text.substring(0,1200)+"…":text;}
}
/** One notice per failed attempt; hidden errors wait for the foreground activity. */
final class ConnectionErrorNotice {
 private boolean active,shown;private String message="";
 void observe(VpnController.Status state,String detail){if(state!=VpnController.Status.ERROR){active=shown=false;message="";}else if(!active){active=true;shown=false;message=detail;}}
 String take(boolean visible){if(!visible||!active||shown)return null;shown=true;return message;}
 void suppressCurrent(){if(active)shown=true;}
 boolean active(){return active;}boolean shown(){return shown;}String message(){return message;}
 void restore(boolean active,boolean shown,String message){this.active=active;this.shown=shown;this.message=message==null?"":message;}
}
