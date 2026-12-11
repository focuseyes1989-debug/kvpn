package com.kvpn.app;

import java.net.URI;

/** Public release metadata is untrusted until its origin and format have been validated. */
public final class UpdatePolicy {
    private UpdatePolicy(){}
    public static int compareVersions(String a,String b){
        String[] left=versionParts(a),right=versionParts(b);
        for(int i=0;i<Math.max(left.length,right.length);i++){
            long x=i<left.length?Long.parseLong(left[i]):0,y=i<right.length?Long.parseLong(right[i]):0;
            if(x!=y)return Long.compare(x,y);
        }
        return 0;
    }
    private static String[] versionParts(String value){
        if(value==null||!value.matches("v?[0-9]{1,8}(\\.[0-9]{1,8}){1,3}"))throw new IllegalArgumentException("Invalid release version");
        return value.replaceFirst("^v","").split("\\.");
    }
    public static boolean validAssetUrl(String value){
        try{URI uri=new URI(value);return "https".equals(uri.getScheme())&&"github.com".equals(uri.getHost())&&uri.getPort()==-1&&uri.getUserInfo()==null&&uri.getRawQuery()==null&&uri.getFragment()==null&&uri.getPath().startsWith("/focuseyes1989-debug/kvpn/releases/download/")&&uri.getPath().endsWith(".apk")&&!uri.getPath().contains("/../");}catch(Exception e){return false;}
    }
    public static boolean validContentRange(String value,long offset,long size){
        if(value==null)return false;
        java.util.regex.Matcher match=java.util.regex.Pattern.compile("bytes ([0-9]+)-([0-9]+)/([0-9]+)").matcher(value);
        if(!match.matches())return false;
        try{return Long.parseLong(match.group(1))==offset&&Long.parseLong(match.group(2))==size-1&&Long.parseLong(match.group(3))==size;}catch(NumberFormatException error){return false;}
    }
    public static boolean validDigest(String value){return value!=null&&value.matches("sha256:[a-fA-F0-9]{64}");}
}
