package com.t9tools.nutrition;

import java.util.Locale;

/**
 * Working out a calorie goal from height, weight, age and activity. The Mifflin-St Jeor equation (Am J Clin Nutr 1990) gives the energy used at rest, and the
 * usual activity factors do the rest. Losing is at most 15% or 500 calories below that, never under what the body uses at rest, and never under 1,200.
 * It's an estimate for adults: under 18, or for someone who's already light, it won't suggest eating less.
 */
final class Need {
    static final double LB = 0.45359237;
    static final String[] SEX = {"Choose", "Female", "Male", "Rather not say"}, ACTIVE = {"Mostly sitting", "On my feet a bit", "Active most days", "Very active"}, WANT = {"Lose a little", "Stay about the same", "Gain a little"};
    private static final double[] FACTOR = {1.2, 1.375, 1.55, 1.725};
    static int age(Data d, int year) { return d.born <= 0 ? 0 : year - d.born; }
    /** The weight to use: the latest from Weigh-In, or the one typed here. */
    static double kg(Data d) { return d.link && !d.kilos.isEmpty() ? d.kilos.lastEntry().getValue() : d.kg; }
    static double bmi(Data d) { return d.height < 100 || kg(d) <= 0 ? 0 : kg(d) / (d.height * d.height / 10000.0); }
    static double rest(Data d, int year) { double b = 10 * kg(d) + 6.25 * d.height - 5 * age(d, year); return b + (d.sex == 1 ? -161 : d.sex == 2 ? 5 : -78); }
    /** What's still missing, or null. */
    static String missing(Data d, int year) { return kg(d) <= 0 ? "your weight" : d.height < 100 ? "your height" : age(d, year) <= 0 ? "your age" : d.sex == 0 ? "the sex to use" : null; }
    static double uses(Data d, int year) { return rest(d, year) * FACTOR[d.active]; }
    /** Losing isn't offered below a BMI of 20, where there's little to lose. */
    static boolean light(Data d) { return bmi(d) > 0 && bmi(d) < 20; }
    /** The goal, or 0 when there's something missing or it's not for this app to say. */
    static int goal(Data d, int year) {
        if (missing(d, year) != null || age(d, year) < 18) return 0; double u = uses(d, year), g = d.want < 0 && !light(d) ? Math.max(u - Math.min(500, u * .15), rest(d, year)) : d.want > 0 ? u + Math.min(400, u * .1) : u;
        return (int) Math.max(1200, Math.min(6000, Math.round(g / 50) * 50));
    }
    static String why(Data d, int year) {
        String m = missing(d, year); if (m != null) return "Fill in " + m + " and I'll work it out. All of this stays on your phone."; if (age(d, year) < 18) return "While you're growing, your body needs plenty, and an app shouldn't set a limit. A doctor or a parent can help with this one.";
        String r = "You use about " + Data.big(Math.round(uses(d, year) / 50) * 50) + " calories a day. "; if (d.want < 0 && light(d)) return r + "You're already light for your height, so I'd stay right around there. If you'd like to lose weight anyway, please talk to a doctor first.";
        return r + (d.want < 0 ? "A little less than that is a pace most people can keep. " : d.want > 0 ? "A little more than that, with enough protein, builds slowly. " : "") + "It's an estimate, so see how it goes for a few weeks. If you're pregnant, breastfeeding or have a health condition, ask your doctor.";
    }
    static String weight(Data d, double kg) { return String.format(Locale.US, "%.1f", d.metric ? kg : kg / LB) + (d.metric ? " kg" : " lb"); }
    static String height(Data d) { if (d.height < 100) return "Not set"; if (d.metric) return d.height + " cm"; int in = (int) Math.round(d.height / 2.54); return in / 12 + " ft " + in % 12 + " in"; }
    /** A height that was typed: centimetres, or feet and then inches, like 57 for 5 ft 7. 0 when it isn't one. */
    static int height(String t, boolean metric) {
        try { if (metric) { int c = Integer.parseInt(t); return c >= 100 && c <= 250 ? c : 0; } int f = t.charAt(0) - '0', in = t.length() > 1 ? Integer.parseInt(t.substring(1)) : 0; return f < 3 || f > 7 || in > 11 ? 0 : (int) Math.round((f * 12 + in) * 2.54); } catch (RuntimeException e) { return 0; }
    }
}
