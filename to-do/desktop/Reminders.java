package com.t9tools.todo;
import java.util.*;
/** Reminders: choosing a time, typing one, keeping it, and what a notification does. */
public class Reminders { static int bad; static void ok(boolean b, String m) { if (!b) { bad++; System.out.println("FAIL " + m); } }
  static void eq(Object a, Object b) { ok(a.equals(b), a + " != " + b); }
  static Sim sim(boolean x) { Sim.X320 = x; Sim s = new Sim(480, 806); s.clock = When.millis(202612301420L); s.add("Milk", "Call the plumber"); return s; }
  static Store.Item it(Sim s) { return s.app.s.lists.get(s.app.s.open).find("Call the plumber"); }
  /** To the time screen for a day so many days ahead. */
  static Sim time(int days) { Sim s = sim(true); s.keys("s3 OK D D D D D OK"); ok(s.app.screen == App.DATE, "calendar " + s.app.screen); for (int i = 0; i < days; i++) s.keys("R"); s.keys("OK"); ok(s.app.screen == App.TIME, "time"); return s; }
  public static void main(String[] a) throws Exception {
    TimeZone.setDefault(TimeZone.getTimeZone("America/Los_Angeles"));
    long n = When.millis(202612301420L);
    eq(When.label(202612301500L, n, false), "Today, 3:00 PM"); eq(When.label(202612310005L, n, false), "Tomorrow, 12:05 AM"); eq(When.label(202612291200L, n, false), "Yesterday, 12:00 PM"); eq(When.label(202701050900L, n, true), "Tuesday, 9:00"); eq(When.label(202701060900L, n, false), "Jan 6 2027, 9:00 AM");
    ok(!When.real(202602300900L) && !When.real(5) && When.real(202612301500L), "real"); eq(When.daysAway(202703150000L, When.millis(202703132330L)), 2);   // across a clock change
    // quick choices, on a Wednesday afternoon
    Sim s = sim(true); s.keys("s3 OK OK"); eq(it(s).at, 202612301520L); ok(s.asked && s.app.screen == App.LIST && s.app.row == 1 && s.app.dlg == null, "in 1 hour");
    s.keys("0 OK D OK"); eq(it(s).at, 202612301800L); s.keys("0 OK D D OK"); eq(it(s).at, 202612310900L); s.keys("0 OK D D D OK"); eq(it(s).at, 202612311800L); s.keys("0 OK D D D D OK"); eq(it(s).at, 202701040900L); ok(it(s).id == 5, "new number each time " + it(s).id);
    String d = s.data; eq(Store.load(d).save(), d); ok(d.contains("R\t202701040900\t5"), "saved"); s.app = Sim.calm(new App(s)); eq(it(s).at, 202701040900L);
    s.keys("D 0 OK U U U U U U U D D D D D D OK"); eq(it(s).at, 0L); s.keys("0 OK OK"); ok(it(s).id == 6, "numbers aren't used again");
    s = sim(true); s.clock = When.millis(202612302330L); s.keys("0 OK D OK"); eq(it(s).at, 202612310900L);     // no "this evening" at night
    // any day and time
    s = time(0); s.keys("s2"); eq(it(s).at, 202612301500L); s = time(3); s.keys("OK"); eq(it(s).at, 202701020900L);
    s = time(2); s.keys("3 3 0 # OK"); eq(it(s).at, 202701011530L); s = time(2); s.keys("1 1 4 5 OK"); eq(it(s).at, 202701011145L); s = time(2); s.keys("1 3 0 s1 OK"); eq(it(s).at, 202701011330L); s = time(2); s.keys("1 2 0 5 OK"); eq(it(s).at, 202701010005L); s = time(2); s.keys("0 7 1 5 OK"); eq(it(s).at, 202701010715L); s = time(2); s.keys("8 7 OK"); eq(it(s).at, 202701010807L);
    s = time(2); s.keys("U R U U D R D OK"); eq(it(s).at, 202701012205L); Sim.H24 = true; s = time(2); s.keys("1 7 4 5 OK"); eq(it(s).at, 202701011745L); s = time(2); s.keys("2 5 5 OK"); eq(it(s).at, 202701010255L); s = time(2); s.keys("R R R 3 0 OK"); eq(it(s).at, 202701010930L); Sim.H24 = false;
    s = time(0); s.keys("2 0 0 # OK"); ok(s.app.dlg != null && it(s).at == 0 && s.app.screen == App.TIME, "gone by"); s.keys("OK s3"); ok(s.app.screen == App.DATE, "back to the day"); s.keys("L U *"); s.keys("OK OK"); ok(s.app.dlg != null, "never before today"); s.keys("OK B B"); ok(s.app.screen == App.REMIND, "back"); s.keys("B"); ok(s.app.screen == App.LIST && s.app.row == 1, "back to the item");
    s = sim(true); s.keys("0 OK D D D D D OK # # OK OK"); eq(it(s).at, 202702280900L); s.keys("0 OK D D D D D OK OK OK"); eq(it(s).at, 202702280900L);
    // the notification
    s = sim(true); s.keys("0 OK OK B D D OK"); long id = 1; s.clock += 3600000; s.app.openNotice(id); ok(s.app.s.open == 0 || s.app.cur().find("Call the plumber") != null, "right list"); ok(s.app.dlg != null && s.app.cur().items.get(s.app.row) == it(s), "right item"); s.keys("OK"); ok(it(s).done && s.app.dlg == null, "done"); s.app.resume(); s.keys("D OK"); ok(!it(s).done && it(s).at == 0, "brought back without the old reminder");
    s = sim(true); s.keys("0 OK OK"); s.clock += 3600000; s.app.openNotice(1); s.keys("s3"); eq(it(s).at, 202612301620L); eq(it(s).id, 2L); s.app.openNotice(1); ok(s.app.dlg == null, "an old notification"); s.app.fromNotice(2, false); eq(it(s).id, 3L); s.app.guide.tour(); s.app.fromNotice(3, true); s.app.guide.quit(); ok(it(s).done && s.data.contains("I\t1\t0\tCall the plumber"), "during the tour");
    s = sim(true); s.keys("0 OK OK *"); s.type("bre"); s.clock += 3600000; s.app.openNotice(1); ok(s.field == null && s.app.screen == App.LIST && s.app.dlg != null, "while typing"); s.keys("B"); s.app.noticesOff(); s.keys("s1"); ok(!s.opened, "not now"); s.app.noticesOff(); s.keys("OK"); ok(s.opened, "settings");
    s.keys("#"); ok(!Message.build(s.app.cur(), true, true).contains("3:20"), "not shared");
    // pictures
    if (a.length > 0) for (int look = 0; look < 4; look++) for (int z = 0; z < 2; z++) { Sim.X320 = z == 0; s = new Sim(z == 0 ? 480 : 240, z == 0 ? 806 : 296); s.clock = n; s.app.s.look = look; String p = a[0] + "/r" + look + (z == 0 ? "b" : "s");
      s.add("Milk", "Call the plumber", "Birthday card for Mom, the funny kind", "Coffee", "Water the plants"); List<Store.Item> l = s.app.cur().items; s.app.s.remind(l.get(1), 202612301500L); s.app.s.remind(l.get(2), 202701080900L); s.app.s.remind(l.get(4), 202612301200L); l.get(3).done = true; s.app.resume(); s.app.row = 1; s.shot(p + "0.png");
      s.keys("0"); s.shot(p + "1.png"); s.keys("OK"); s.shot(p + "2.png"); s.keys("D D D D D OK"); s.shot(p + "3.png"); s.keys("R R OK 9 3"); s.shot(p + "4.png"); s.keys("B B B"); s.app.openNotice(1); s.shot(p + "5.png"); s.keys("B B"); s.shot(p + "6.png"); s.keys("D D OK"); s.shot(p + "7.png"); s.keys("B U U OK *"); s.type("ba"); s.keys("D"); s.shot(p + "8.png"); s.keys("B #"); s.shot(p + "9.png"); }
    System.out.println("reminder failures: " + bad); } }
