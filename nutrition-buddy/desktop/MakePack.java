package com.t9tools.nutrition;
import java.io.*;
public class MakePack {
    static double d(String s) { return s.isEmpty() ? Double.NaN : Double.parseDouble(s); }
    public static void main(String[] a) throws Exception {
        Pack.Writer w = new Pack.Writer(new File(a[0] + ".tmp"), 200000); int in = 0, ok = 0;
        BufferedReader r = new BufferedReader(new InputStreamReader(System.in, "UTF-8"));
        for (String l; (l = r.readLine()) != null; ) { String[] p = l.split("\t", -1); in++; boolean gen = p[0].isEmpty();
            if (w.add(gen ? -1 : Long.parseLong(p[0]), p[1], p[2], gen ? "" : p[3], gen && !p[13 - 0].isEmpty() ? Double.NaN : d(p[4]), p[5].equals("ml"), d(p[6]), d(p[7]), d(p[8]), d(p[9]), d(p[10]), d(p[11]), d(p[12]), p[13])) ok++; }
        w.finish(new File(a[0]), Integer.parseInt(a[1])); System.out.println(a[0] + ": kept " + ok + " of " + in);
    }
}
