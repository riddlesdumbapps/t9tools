package com.t9tools.podbooth;

import org.junit.runner.*;
import org.junit.runner.manipulation.Filter;
import org.junit.runner.notification.Failure;

/** Runs all tests, or only the ones named on the command line. */
public class Part {
    public static void main(String[] a) {
        final String only = a.length > 0 ? "," + a[0] + "," : ",,";
        Request r = Request.aClass(BoothTest.class); if (only.length() > 2) r = r.filterWith(new Filter() { public boolean shouldRun(Description d) { return d.getMethodName() == null || only.contains("," + d.getMethodName() + ","); } public String describe() { return only; } });
        JUnitCore core = new JUnitCore(); core.addListener(new org.junit.runner.notification.RunListener() { public void testFinished(Description d) { System.out.println("ran " + d.getMethodName()); } });
        Result x = core.run(r); for (Failure f : x.getFailures()) { System.out.println("FAILED " + f.getTestHeader()); String t = f.getTrace(); System.out.println(t.substring(0, Math.min(2500, t.length()))); }
        System.out.println(x.getRunCount() + " tests, " + x.getFailureCount() + " failed, " + x.getRunTime() / 1000 + " s"); System.exit(x.wasSuccessful() ? 0 : 1);
    }
}
