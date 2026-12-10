package com.kvpn.app;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Code-native K branding and a large accessible touch target. */
public final class PowerView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private boolean connected, busy, dark;
    private float phase;
    private RadialGradient glow;
    private boolean glowConnected, glowBusy;
    private float glowRadius;
    private final Matrix rotation=new Matrix();
    private SweepGradient spinner;
    private float spinnerRadius;
    private static final int GREEN=0xFF39E58C;
    public PowerView(Context context) { super(context); setLayerType(View.LAYER_TYPE_SOFTWARE, null); setFocusable(true); setClickable(true); }
    public void theme(boolean dark){this.dark=dark;glow=null;spinner=null;invalidate();}
    public void state(boolean connected, boolean busy) {
        this.connected = connected; this.busy = busy;
        setContentDescription(busy ? "Connecting. Tap to cancel" : connected ? "Disconnect VPN" : "Connect VPN"); invalidate();
    }
    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float cx = getWidth()/2f, cy = getHeight()/2f, r = Math.min(getWidth(), getHeight()) * .33f;
        int accent = busy?(dark?0xFF7DB8FF:0xFF2563EB):connected?(dark?GREEN:0xFF087A45):(dark?Color.rgb(201,249,108):0xFF176B4A);
        paint.setStyle(Paint.Style.FILL);
        if (glow == null || glowConnected != connected || glowBusy != busy || glowRadius != r) updateGlow(cx,cy,r);
        paint.setShader(glow);
        canvas.drawCircle(cx, cy, r*1.6f, paint); paint.setShader(null);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStyle(Paint.Style.FILL); paint.setColor(dark?(connected ? 0xFF102D21 : 0xFF18251F):(connected?0xFFE3F4E9:0xFFEEF4F0));
        canvas.drawCircle(cx, cy, r, paint);
        paint.setStyle(Paint.Style.STROKE); paint.setColor(connected ? accent : (dark?0xFF91AE70:0xFF78A58A));
        paint.setStrokeWidth((busy?3f:1.2f)*getResources().getDisplayMetrics().density);
        // The loading ring follows the button's own edge; no separate outer rings.
        if(busy){
            if(spinner==null||spinnerRadius!=r)updateSpinner(cx,cy,r);
            rotation.setRotate(phase,cx,cy);spinner.setLocalMatrix(rotation);paint.setShader(spinner);
        }
        canvas.drawCircle(cx, cy, r, paint);paint.setShader(null);
        paint.setColor(accent); paint.setStrokeWidth(r*.075f);
        canvas.drawArc(cx-r*.29f,cy-r*.29f,cx+r*.29f,cy+r*.29f,-48,276,false,paint);
        canvas.drawLine(cx,cy-r*.42f,cx,cy-r*.04f,paint);
        paint.setStyle(Paint.Style.FILL); paint.setColor(accent);
        paint.setTextSize(r*.135f); paint.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL)); paint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText(busy ? "PLEASE WAIT" : connected ? "DISCONNECT" : "CONNECT",cx,cy+r*.56f,paint);
        if (busy) { phase = (phase+3)%360; postInvalidateDelayed(24); }
    }
    private void updateGlow(float cx,float cy,float r) {
        glow=new RadialGradient(cx,cy,r*1.6f,busy?0x202563EB:(dark?(connected?0x3539E58C:0x16C9F96C):0x18087A45),busy?0x002563EB:(dark?(connected?0x0039E58C:0x00C9F96C):0x00087A45),Shader.TileMode.CLAMP);
        glowConnected=connected;glowBusy=busy;glowRadius=r;
    }
    private void updateSpinner(float cx,float cy,float r){spinner=new SweepGradient(cx,cy,dark?new int[]{0xFF243955,0xFF477DB8,0xFF7DB8FF,0xFF243955}:new int[]{0xFFCADAF4,0xFF83A6EF,0xFF2563EB,0xFFCADAF4},null);spinnerRadius=r;}
}
