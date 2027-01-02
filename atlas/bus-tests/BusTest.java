package com.t9tools.atlas;
import java.io.*; import java.util.*;
public class BusTest {
  static ByteArrayOutputStream m(Object... kv) { try { ByteArrayOutputStream o=new ByteArrayOutputStream(); for(int i=0;i<kv.length;i+=2){int f=(Integer)kv[i];Object v=kv[i+1]; if(v instanceof Number){num(o,f<<3);num(o,((Number)v).longValue());}else{byte[] b=v instanceof String?((String)v).getBytes("UTF-8"):((ByteArrayOutputStream)v).toByteArray();num(o,f<<3|2);num(o,b.length);o.write(b);}} return o;}catch(IOException e){throw new RuntimeException(e);} }
  static void num(ByteArrayOutputStream o,long v){ while((v&~127L)!=0){o.write((int)(v&127|128));v>>>=7;}o.write((int)v);}
  static void ok(boolean b,String s){ System.out.println((b?"ok   ":"FAIL ")+s); if(!b) System.exitValue=1; }
  static class System { static int exitValue; static PrintStream out=java.lang.System.out; }
  static String hm(BusData d,long t){ long x=Math.floorMod(t+d.zone,86400L)/60; return x/60+":"+String.format("%02d",x%60); }
  public static void main(String[] a) throws Exception {
    File dir=new File(a[0]); long bytes=0;
    for (File f: dir.listFiles()) { long t0=java.lang.System.nanoTime(); BusData d=BusData.read(f); long t1=java.lang.System.nanoTime(); File o=new File("/tmp/bus/out/x.bus"); try(FileOutputStream s=new FileOutputStream(o)){d.write(s);} long t2=java.lang.System.nanoTime(); BusData e=BusData.open(o); long t3=java.lang.System.nanoTime();
      long now=d.base(d.firstDay+9)+8*3600; int boards=0; for(int i=0;i<d.stopId.length;i++){ if(d.boards(i))boards++; List<BusData.Bus> x=d.next(i,now,8,null),y=e.next(i,now,8,null); if(x.size()!=y.size()) throw new Error(); for(int k=0;k<x.size();k++) if(x.get(k).when!=y.get(k).when||x.get(k).row!=y.get(k).row) throw new Error(); for(int k=1;k<x.size();k++) if(x.get(k).when==x.get(k-1).when&&d.tripRoute[x.get(k).trip]==d.tripRoute[x.get(k-1).trip]&&d.head(x.get(k).row,x.get(k).trip).equals(d.head(x.get(k-1).row,x.get(k-1).trip))) bytes++; }
      System.out.println(f.getName()+" read "+(t1-t0)/1000000+"ms open "+(t3-t2)/1000000+"ms file "+o.length()/1024+"KB stops "+d.stopId.length+" boardable "+boards+" rows "+d.rowStop.length+" trips "+d.tripId.length); }
    System.out.println("twins (same route, sign and minute): "+bytes);
    BusData d=BusData.read(new File(dir,"48.zip")); int s=d.stop("100003"); long now=d.base(d.firstDay+1)+16*3600;
    for(BusData.Bus b:d.next(s,now,6,null)) System.out.println(hm(d,b.when)+" "+d.routeShort[d.tripRoute[b.trip]]+" "+d.head(b.row,b.trip)+" trip "+d.tripId[b.trip]);
    List<BusData.Bus> n=d.next(s,now,6,null); BusData.Bus b=n.get(0); String date=java.time.LocalDate.ofEpochDay(b.day).toString().replace("-",""); String id=d.tripId[b.trip]; int q=d.rowSeq[b.row];
    Object hdr=m(1,"2.0",3,now);
    java.util.function.Function<Object[],BusData.Bus> run=x->{ BusLive l=BusLive.read(m(1,hdr,2,m(1,"e",3,m(x))).toByteArray()); for(BusData.Bus k:d.next(s,now,40,l)) if(k.row==b.row&&k.day==b.day) return k; return null; };
    Object T=m(1,id,3,date);
    BusData.Bus r=run.apply(new Object[]{1,T,2,m(1,q,3,m(2,b.plan+300))}); ok(r.state==1&&r.late()==5,"exact time at the stop: 5 late");
    r=run.apply(new Object[]{1,T,2,m(1,Math.max(1,q-1),3,m(1,-120))}); ok(r==null||r.state==1&&r.late()==-2,"delay of an earlier stop carries on, and early works");
    r=run.apply(new Object[]{1,T,2,m(4,d.stopId[d.rowStop[b.row]],2,m(1,600))}); ok(r.state==1&&r.late()==10,"stop named by id only");
    r=run.apply(new Object[]{1,T,2,m(1,q,5,1)}); ok(r.state==3,"skipped stop");
    r=run.apply(new Object[]{1,T,2,m(1,q+1,3,m(1,600))}); ok(r==null,"news about later stops only: it has left");
    r=run.apply(new Object[]{1,m(1,id,3,date,4,3)}); ok(r.state==2,"cancelled");
    r=run.apply(new Object[]{1,m(1,id,3,"20200101",4,3)}); ok(r.state==0,"another day's cancellation is ignored");
    r=run.apply(new Object[]{1,m(1,id),2,m(1,q,3,m(1,60))}); ok(r.state==1&&r.late()==1,"no date");
    List<BusLive.Notice> w=BusLive.notices(m(1,hdr,2,m(1,"a",5,m(1,m(1,now-5,2,now+5),5,m(2,"4-VIC"),10,m(1,m(1,"Detour",2,"en")),11,m(1,m(1,"<p>Use stop B</p>"))))).toByteArray()); ok(w.size()==1&&w.get(0).title.equals("Detour")&&w.get(0).text.equals("Use stop B")&&w.get(0).routes.get(0).equals("4-VIC")&&w.get(0).now(now)&&!w.get(0).now(now+9),"notice");
    boolean threw=false; try{BusLive.read(new byte[]{10,99,1});}catch(RuntimeException x){threw=true;} ok(threw,"cut off feed is refused");
    // against a slow, separate reading done by python: see check.py
    try(PrintWriter p=new PrintWriter("/tmp/bus/out/java.txt")){ for(String f:new String[]{"48","21","13"}){ BusData e=BusData.read(new File(dir,f+".zip")); for(int h:new int[]{0,8,23}) { long t=e.base(e.firstDay+5)+h*3600+600; for(int i=0;i<e.stopId.length;i+=9) for(BusData.Bus k:e.next(i,t,5,null)) p.println(f+" "+h+" "+e.stopId[i]+" "+k.when+" "+e.routeId[e.tripRoute[k.trip]]+" "+e.head(k.row,k.trip)); } } }
    java.lang.System.exit(System.exitValue);
  }
}
