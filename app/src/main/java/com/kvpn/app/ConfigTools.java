package com.kvpn.app;

import java.util.regex.Pattern;

public final class ConfigTools {
    private ConfigTools() {}
    public static String endpoint(String config) {
        var matcher = Pattern.compile("(?im)^\\s*Endpoint\\s*=\\s*([^\\r\\n#]+)").matcher(config);
        return matcher.find() ? matcher.group(1).trim() : "";
    }
    public static String withEndpoint(String config, String endpoint) {
        if (!validEndpoint(endpoint)) throw new IllegalArgumentException("Enter host:port, for example 188.114.98.205:4500");
        var matcher = Pattern.compile("(?im)^\\s*Endpoint\\s*=.*$").matcher(config);
        if (!matcher.find()) throw new IllegalArgumentException("Profile has no peer endpoint.");
        return matcher.replaceAll(java.util.regex.Matcher.quoteReplacement("Endpoint = " + endpoint));
    }
    public static boolean validEndpoint(String value) {
        if (value == null || !value.matches("(?:[A-Za-z0-9.-]+|\\[[0-9a-fA-F:]+\\]):[0-9]{1,5}")) return false;
        int port = Integer.parseInt(value.substring(value.lastIndexOf(':') + 1));
        return port > 0 && port <= 65535;
    }
    public static String normalize(String config) {
        if (config.length() > 65536) throw new IllegalArgumentException("Profile is too large.");
        // These sing-box extensions are not part of the standard WireGuard configuration format.
        return config.replace("\uFEFF", "").replaceAll("(?im)^\\s*(Jc|Jmin|Jmax|S1|S2|H1|H2|H3|H4)\\s*=.*(?:\\r?\\n|$)", "");
    }
    public static String wireguardConfig(String text){return text.replaceAll("(?im)^\\s*Reserved\\s*=.*(?:\\r?\\n|$)","");}
    public static byte[] reserved(String text){
        var matcher=Pattern.compile("(?im)^\\s*Reserved\\s*=\\s*([^\\r\\n#]+)").matcher(text);
        if(!matcher.find())return null;
        String[] values=matcher.group(1).trim().split("\\s*,\\s*");
        if(values.length!=3)throw new IllegalArgumentException("Reserved must contain three byte values.");
        byte[] result=new byte[3];for(int i=0;i<3;i++){int value=Integer.parseInt(values[i]);if(value<0||value>255)throw new IllegalArgumentException("Invalid reserved byte.");result[i]=(byte)value;}
        return result;
    }
}
