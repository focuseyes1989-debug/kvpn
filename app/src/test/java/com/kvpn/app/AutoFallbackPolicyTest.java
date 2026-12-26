package com.kvpn.app;
import org.junit.Test;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import static org.junit.Assert.*;

public class AutoFallbackPolicyTest {
 @Test public void verifiedWarpNeverUsesReality()throws Exception {
  AutoFallbackPolicy.connect(()->true,()->fail("No teardown"),()->{fail("No fallback");return false;},()->false);
 }
 @Test public void failedWarpMustBeRemovedBeforeReality()throws Exception {
  List<String> events=new ArrayList<>();
  AutoFallbackPolicy.connect(()->{events.add("warp");throw new IOException();},()->events.add("stop"),()->{events.add("reality");return true;},()->false);
  assertEquals(List.of("warp","stop","reality"),events);
 }
 @Test public void cancellationDuringWarpNeverStartsFallback()throws Exception {
  AtomicBoolean canceled=new AtomicBoolean();
  try {AutoFallbackPolicy.connect(()->{canceled.set(true);return false;},()->{},()->{fail("Canceled fallback");return true;},canceled::get);fail();}
  catch(InterruptedException expected){}
 }
 @Test public void cancellationDuringTeardownNeverStartsFallback()throws Exception {
  AtomicBoolean canceled=new AtomicBoolean();
  try {AutoFallbackPolicy.connect(()->false,()->canceled.set(true),()->{fail("Canceled fallback");return true;},canceled::get);fail();}
  catch(InterruptedException expected){}
 }
 @Test public void bothProtocolsMustBeVerified()throws Exception {
  try {AutoFallbackPolicy.connect(()->false,()->{},()->false,()->false);fail();}
  catch(IOException expected){assertTrue(expected.getMessage().contains("verified"));}
 }
 @Test public void unexpectedErrorsDoNotSilentlySelectAnotherProvider()throws Exception {
  try {AutoFallbackPolicy.connect(()->{throw new IllegalStateException();},()->fail(),()->{fail();return true;},()->false);fail();}
  catch(IllegalStateException expected){}
 }
}
