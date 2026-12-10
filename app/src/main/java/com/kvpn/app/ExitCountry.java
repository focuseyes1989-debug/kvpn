package com.kvpn.app;

import java.util.Arrays;
import java.util.Locale;

/** Formats only recognized ISO country codes, with an offline Unicode flag. */
public final class ExitCountry {
    private ExitCountry() { }
    public static String label(String code) {
        if (code == null || !code.matches("[A-Za-z]{2}")) return "";
        code = code.toUpperCase(Locale.ROOT);
        if (!Arrays.asList(Locale.getISOCountries()).contains(code)) return "";
        String flag = new String(Character.toChars(0x1F1E6 + code.charAt(0) - 'A'))
                + new String(Character.toChars(0x1F1E6 + code.charAt(1) - 'A'));
        return flag + "  " + new Locale("",code).getDisplayCountry(Locale.ENGLISH);
    }
}
