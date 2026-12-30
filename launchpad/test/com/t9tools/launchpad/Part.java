package com.t9tools.launchpad;

import org.junit.runner.*;
import org.junit.runner.manipulation.Filter;

/** Runs part i of n of the tests, or only the named ones: "1/2" or "pttButton,backup". */
public final class Part {
    public static void main(String[] args) {
        String w = args.length == 0 ? "0/1" : args[0];
        java.util.List<String> all = new java.util.ArrayList<>();
        for (java.lang.reflect.Method m : LauncherTest.class.getMethods()) if (m.isAnnotationPresent(org.junit.Test.class)) all.add(m.getName());
        java.util.Collections.sort(all);
        java.util.Set<String> mine = new java.util.HashSet<>();
        if (w.contains("/")) { int i = Integer.parseInt(w.split("/")[0]), n = Integer.parseInt(w.split("/")[1]); for (int k = i; k < all.size(); k += n) mine.add(all.get(k)); }
        else for (String s : w.split(",")) { if (!all.contains(s)) throw new IllegalArgumentException("no test " + s); mine.add(s); }
        Request r = Request.aClass(LauncherTest.class).filterWith(new Filter() {
            @Override public boolean shouldRun(Description d) { return !d.isTest() || mine.contains(d.getMethodName().replaceAll("\\[.*", "")); }
            @Override public String describe() { return w; }
        });
        JUnitCore c = new JUnitCore(); c.addListener(new org.junit.internal.TextListener(System.out));
        Result res = c.run(r);
        System.out.println("part " + w + ": ran " + res.getRunCount() + " of " + all.size() + ", failed " + res.getFailureCount());
        System.exit(res.wasSuccessful() ? 0 : 1);
    }
}
