package com.kvpn.app;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.BooleanSupplier;

/** Small direct TCP reachability sample, never a throughput or verified-VPN claim. */
final class GateQuality {
 interface Protector {boolean protect(Socket socket);}
 interface Probe {long measure(GateDirectory.Server server)throws Exception;}
 static final class Result {
  final Map<String,Long> latency;final Set<String> tested;final long checkedAt=System.currentTimeMillis();
  Result(Map<String,Long> latency,Set<String> tested){this.latency=Collections.unmodifiableMap(new HashMap<>(latency));this.tested=Collections.unmodifiableSet(new HashSet<>(tested));}
  long best(String country,List<GateDirectory.Server> all){long best=Long.MAX_VALUE;for(GateDirectory.Server server:all)if(server.country.equals(country)){Long ms=latency.get(server.ip);if(ms!=null)best=Math.min(best,ms);}return best;}
  String label(String country,List<GateDirectory.Server> all){long ms=best(country,all);if(ms!=Long.MAX_VALUE)return "TCP "+ms+" ms";for(GateDirectory.Server s:all)if(s.country.equals(country)&&tested.contains(s.ip))return "TCP unreachable";return "Not tested";}
  List<GateDirectory.Server> ordered(List<GateDirectory.Server> all,String country,int limit){
   List<GateDirectory.Server> sorted=new ArrayList<>();for(GateDirectory.Server s:all)if(country==null||s.country.equals(country))sorted.add(s);
   sorted.sort((a,b)->{int speed=Long.compare(latency.getOrDefault(a.ip,Long.MAX_VALUE),latency.getOrDefault(b.ip,Long.MAX_VALUE));return speed!=0?speed:Long.compare(b.score,a.score);});
   List<GateDirectory.Server> out=new ArrayList<>();Set<String> groups=new HashSet<>();for(GateDirectory.Server s:sorted){String group=country==null?s.country:s.ip.substring(0,s.ip.lastIndexOf('.'));if(groups.add(group))out.add(s);if(out.size()==limit)return out;}
   for(GateDirectory.Server s:sorted){if(!out.contains(s))out.add(s);if(out.size()==limit)break;}return out;
  }
 }
 static Result scan(List<GateDirectory.Server> all,String country,Protector protector,BooleanSupplier canceled)throws InterruptedException {
  return scanWithProbe(all,country,server->{Map<String,String> options=server.options();if(!"tcp".equals(options.get("proto")))return -2;int port=Integer.parseInt(options.get("remote").split("\\s+")[1]);try(Socket socket=new Socket()){if(protector!=null&&!protector.protect(socket))return -1;long start=System.nanoTime();socket.connect(new InetSocketAddress(server.ip,port),1200);return Math.max(1,TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-start));}},canceled);
 }
 static Result scanWithProbe(List<GateDirectory.Server> all,String country,Probe probe,BooleanSupplier canceled)throws InterruptedException {
  List<GateDirectory.Server> sorted=new ArrayList<>(all);sorted.sort((a,b)->Long.compare(b.score,a.score));Set<String> countries=new LinkedHashSet<>();for(GateDirectory.Server s:sorted)if(country==null||country.equals(s.country)){countries.add(s.country);if(countries.size()==20)break;}
  List<GateDirectory.Server> sample=new ArrayList<>();for(String code:countries)sample.addAll(GateDirectory.candidates(all,code,country==null?2:5));
  ExecutorService pool=Executors.newFixedThreadPool(6,r->{Thread t=new Thread(r,"vpn-quality");t.setDaemon(true);return t;});Map<String,Long> ms=new ConcurrentHashMap<>();Set<String> tested=ConcurrentHashMap.newKeySet();List<Future<?>> jobs=new ArrayList<>();
  try{for(GateDirectory.Server s:sample)jobs.add(pool.submit(()->{if(canceled.getAsBoolean()||Thread.currentThread().isInterrupted())return;try{long value=probe.measure(s);if(value!=-2)tested.add(s.ip);if(value>=0)ms.put(s.ip,value);}catch(Exception ignored){tested.add(s.ip);}}));
   long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(8);for(Future<?> job:jobs){if(canceled.getAsBoolean())break;long remaining=deadline-System.nanoTime();if(remaining<=0)break;try{job.get(remaining,TimeUnit.NANOSECONDS);}catch(ExecutionException|TimeoutException ignored){}}
  }finally{for(Future<?> job:jobs)job.cancel(true);pool.shutdownNow();}
  return new Result(ms,tested);
 }
}
