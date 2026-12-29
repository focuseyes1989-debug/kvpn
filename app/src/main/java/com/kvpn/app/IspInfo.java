package com.kvpn.app;

import org.json.JSONObject;
import java.io.IOException;
import java.util.regex.*;

final class IspInfo {
    final String provider,asn,location,ip;
    final long ms;
    private IspInfo(String provider,String asn,String location,String ip,long ms){
        this.provider=provider;this.asn=asn;this.location=location;this.ip=ip;this.ms=ms;
    }
    private static String clean(String text){
        String value=text.replaceAll("[\\p{Cc}\\p{Cf}]+"," ").trim();
        return value.length()>120?value.substring(0,120):value;
    }
    static IspInfo parse(String body,long ms)throws Exception{
        JSONObject obj=new JSONObject(body);
        String address=obj.optString("ip","");
        if(!address.matches("[0-9a-fA-F:.]{3,45}")||obj.has("error"))throw new IOException("ISP unavailable");
        String city=clean(obj.optString("city","")),country=ExitCountry.label(obj.optString("country",""));
        if(!country.isEmpty()&&!city.isEmpty())country=country.substring(0,4)+" "+obj.optString("country","").toUpperCase(java.util.Locale.ROOT);
        String location=country.isEmpty()?city:city.isEmpty()?country:country+" · "+city;
        String org=clean(obj.optString("org",""));
        Matcher match=Pattern.compile("^(AS[0-9]{1,10})(?: +|$)").matcher(org);
        String asn=match.find()?match.group(1):"";
        String name=asn.isEmpty()?org:org.substring(match.end()).trim();
        return new IspInfo(name.isEmpty()?"Unknown provider":name,asn,location,address,ms);
    }
    String addressLabel(boolean hideIp){return "IP  "+(hideIp?"Hidden":ip);}
}
