package com.kvpn.app;
import android.app.*;import android.content.DialogInterface;import android.view.*;import java.util.function.Consumer;
/** Page lifecycle adapter for existing picker callbacks; never opens a second window. */
final class InlinePage extends Dialog {
 private final Activity activity;private final Consumer<InlinePage> close;private View content;private boolean visible;private DialogInterface.OnDismissListener dismissed;
 InlinePage(Activity owner,int theme,Consumer<InlinePage> close){super(owner,theme);activity=owner;this.close=close;}
 @Override public void setContentView(View view){content=view;}
 @Override public Window getWindow(){return activity==null?super.getWindow():activity.getWindow();}
 @Override public void show(){visible=true;activity.setContentView(content);content.requestApplyInsets();}
 @Override public boolean isShowing(){return visible;}
 @Override public void setOnDismissListener(DialogInterface.OnDismissListener listener){dismissed=listener;}
 void retire(){if(!visible)return;visible=false;if(dismissed!=null)dismissed.onDismiss(this);}
 @Override public void dismiss(){if(!visible)return;retire();close.accept(this);}
 @Override public void cancel(){dismiss();}
}
