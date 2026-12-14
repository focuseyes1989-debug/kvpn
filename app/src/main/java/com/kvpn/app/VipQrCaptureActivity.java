package com.kvpn.app;

import android.os.Bundle;
import android.view.WindowManager;
import com.journeyapps.barcodescanner.CaptureActivity;

/** Camera decoding stays on the device. No frame/key is logged, saved or uploaded. */
public final class VipQrCaptureActivity extends CaptureActivity {
    @Override public void onCreate(Bundle state){
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        super.onCreate(state);
    }
}
