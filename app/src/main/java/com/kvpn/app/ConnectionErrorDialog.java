package com.kvpn.app;
import android.app.*;import android.view.ContextThemeWrapper;
final class ConnectionErrorDialog {
 static AlertDialog create(Activity owner,boolean dark,String message){AlertDialog dialog=new AlertDialog.Builder(new ContextThemeWrapper(owner,dark?R.style.AppThemeDark:R.style.AppTheme)).setTitle("Couldn't connect").setIcon(R.drawable.ic_connection_error).setMessage(message).setPositiveButton("OK",null).create();dialog.setOnShowListener(d->{float density=owner.getResources().getDisplayMetrics().density;SoftGlassDrawable.dialog(dialog,dark,density);dialog.getWindow().setLayout(Math.min((int)(360*density),owner.getResources().getDisplayMetrics().widthPixels-(int)(32*density)),android.view.WindowManager.LayoutParams.WRAP_CONTENT);});return dialog;}
}
