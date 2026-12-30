package com.t9tools.nutrition;
/** Dark mode pictures of the fasting screens. */
public class Note { public static void main(String[] a) throws Exception { Sim.X320 = true; Sim.FRESH = false; Sim s = new Sim(480, 806, "#fasting,on,16,on,1200,660,set\n#soft,1,231,232,233,,\n#fastnote,on,on,3,on,360,1230,asked,2\n#dark,on\n"); s.app.s.hours(s.t - 1000, 900); s.app.resume(); s.keys("D OK"); s.shot(a[0] + "/d0.png"); s.keys("D OK"); s.shot(a[0] + "/d1.png"); s.keys("B D D D D OK D D D D"); s.shot(a[0] + "/d2.png"); } }
