package com.kvpn.app;

import org.junit.Test;
import static org.junit.Assert.*;
import com.google.zxing.*;
import com.google.zxing.common.*;
import com.google.zxing.qrcode.QRCodeWriter;

public class VipQrPayloadTest {
    private static final String KEY="kvip://203.0.113.10:8444/?token="+"a".repeat(43)+"&pin="+"0".repeat(64);
    @Test public void privateActivationQrDecodesExactly()throws Exception{
        BitMatrix qr=new QRCodeWriter().encode(KEY,BarcodeFormat.QR_CODE,480,480);int[] pixels=new int[480*480];for(int y=0;y<480;y++)for(int x=0;x<480;x++)pixels[y*480+x]=qr.get(x,y)?0xff000000:0xffffffff;
        String decoded=new MultiFormatReader().decode(new BinaryBitmap(new HybridBinarizer(new RGBLuminanceSource(480,480,pixels)))).getText();assertEquals(KEY,VipQrPayload.parse(decoded));
    }
    @Test public void scannerWhitespaceIsTrimmed()throws Exception{assertEquals(KEY,VipQrPayload.parse("\n "+KEY+" \n"));}
    @Test public void unrelatedAndMalformedQrCodesAreRejected(){for(String value:new String[]{"https://example.com/","vless://not-a-vip-key",KEY+"&token=duplicate",KEY.replace("&pin=","&pin=invalid"),"x".repeat(8193)})try{VipQrPayload.parse(value);fail("Untrusted payload accepted");}catch(Exception expected){}}
    @Test public void missingResultIsRejected(){try{VipQrPayload.parse(null);fail("Missing scan accepted");}catch(Exception expected){}}
}
