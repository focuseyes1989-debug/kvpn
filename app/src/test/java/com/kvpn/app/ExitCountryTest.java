package com.kvpn.app;
import org.junit.Test;
import static org.junit.Assert.*;
public final class ExitCountryTest {
    @Test public void formatsCountryAndFlag(){assertEquals("🇸🇬  Singapore",ExitCountry.label("sg"));assertEquals("🇺🇸  United States",ExitCountry.label("US"));}
    @Test public void rejectsMissingAndUnrecognizedCodes(){for(String code:new String[]{null,"","XX","USA","<x>","1A"})assertEquals("",ExitCountry.label(code));}
}
