package com.kvpn.app;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import android.view.MotionEvent;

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
    private LinearGradient surfaceShader;
    private boolean surfaceBusy,surfaceConnected;
    private float surfaceRadius;
    private static final int GREEN=0xFF39E58C;
    public PowerView(Context context) { super(context); setLayerType(View.LAYER_TYPE_SOFTWARE, null); setFocusable(true); setClickable(true); }
    public void theme(boolean dark){this.dark=dark;glow=null;spinner=null;surfaceShader=null;invalidate();}
    public void state(boolean connected, boolean busy) {
        this.connected = connected; this.busy = busy;
        setContentDescription(busy ? "Connecting. Tap to cancel" : connected ? "Disconnect VPN" : "Connect VPN"); invalidate();
    }
    @Override protected void onSizeChanged(int w,int h,int oldw,int oldh){super.onSizeChanged(w,h,oldw,oldh);glow=null;spinner=null;surfaceShader=null;}
    private float buttonRadius(){return PowerButtonGeometry.radius(getWidth(),getResources().getDisplayMetrics().density);}
    private boolean inside(float x,float y){return PowerButtonGeometry.contains(x-getWidth()/2f,y-getHeight()/2f,buttonRadius());}
    @Override public boolean onTouchEvent(MotionEvent event){
        if(event.getActionMasked()==MotionEvent.ACTION_DOWN && !inside(event.getX(),event.getY()))return false;
        if((event.getActionMasked()==MotionEvent.ACTION_MOVE || event.getActionMasked()==MotionEvent.ACTION_UP)
                && !inside(event.getX(),event.getY())){
            MotionEvent cancel=MotionEvent.obtain(event);cancel.setAction(MotionEvent.ACTION_CANCEL);
            super.onTouchEvent(cancel);cancel.recycle();return true;
        }
        return super.onTouchEvent(event);
    }
    @Override public boolean performClick(){return super.performClick();}
    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float cx = getWidth()/2f, cy = getHeight()/2f, r = buttonRadius();
        int accent = busy?(dark?0xFF7DB8FF:0xFF2563EB):connected?(dark?GREEN:0xFF087A45):(dark?0xFFFFA0A8:0xFFB54752);
        paint.setStyle(Paint.Style.FILL);
        if (glow == null || glowConnected != connected || glowBusy != busy || glowRadius != r) updateGlow(cx,cy,r);
        paint.setShader(glow);
        canvas.drawCircle(cx, cy, r*1.6f, paint); paint.setShader(null);
        paint.setStrokeCap(Paint.Cap.ROUND);
        // Raised surface: soft contact shadow, directional shading and a fine upper highlight.
        float density=getResources().getDisplayMetrics().density;
        if(surfaceShader==null || surfaceBusy!=busy || surfaceConnected!=connected || surfaceRadius!=r){
            int[] surface=dark
                    ? busy?new int[]{0xFF254465,0xFF14253E,0xFF0C1829}:connected?new int[]{0xFF1D5139,0xFF102D21,0xFF091A14}:new int[]{0xFF54313C,0xFF321D26,0xFF211219}
                    : busy?new int[]{0xFFF4F8FF,0xFFE0EAFF,0xFFB6CDF5}:connected?new int[]{0xFFF1FFF5,0xFFDDF3E6,0xFFA5CDB7}:new int[]{0xFFFFF5F6,0xFFFFE3E8,0xFFE6B7C1};
            surfaceShader=new LinearGradient(cx,cy-r,cx,cy+r,surface,new float[]{0,.48f,1},Shader.TileMode.CLAMP);
            surfaceBusy=busy;surfaceConnected=connected;surfaceRadius=r;
        }
        paint.setStyle(Paint.Style.FILL);paint.setColor(dark?0xFF14202B:0xFFE4E9EF);
        paint.setShadowLayer(9*density,0,6*density,dark?0x90000000:0x40344050);
        canvas.drawCircle(cx,cy,r,paint);paint.clearShadowLayer();
        paint.setShader(surfaceShader);canvas.drawCircle(cx,cy,r,paint);paint.setShader(null);
        paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(1.5f*density);paint.setColor(dark?0x55FFFFFF:0xD9FFFFFF);
        float inset=3*density;
        canvas.drawArc(cx-r+inset,cy-r+inset,cx+r-inset,cy+r-inset,205,130,false,paint);
        paint.setStyle(Paint.Style.STROKE); paint.setColor(accent);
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
        glow=new RadialGradient(cx,cy,r*1.6f,busy?0x202563EB:(connected?(dark?0x3539E58C:0x18087A45):0x20E97885),busy?0x002563EB:(connected?0x00087A45:0x00E97885),Shader.TileMode.CLAMP);
        glowConnected=connected;glowBusy=busy;glowRadius=r;
    }
    private void updateSpinner(float cx,float cy,float r){spinner=new SweepGradient(cx,cy,dark?new int[]{0xFF243955,0xFF477DB8,0xFF7DB8FF,0xFF243955}:new int[]{0xFFCADAF4,0xFF83A6EF,0xFF2563EB,0xFFCADAF4},null);spinnerRadius=r;}
}
