package com.t9tools.nutrition;

import java.util.*;

/** One food. Nutrition is per 100 g (or 100 ml). NaN means the label didn't say. */
final class Food {
    long code;                  // barcode as a number, 0 when it has none
    String name = "", brand = "";
    boolean ml, own, american;
    float kcal, protein, carbs, fat, fiber = Float.NaN, sugar = Float.NaN, sodium = Float.NaN; // sodium in mg
    final List<String> portion = new ArrayList<String>();
    final List<Float> grams = new ArrayList<Float>();

    String title() { return brand.isEmpty() || name.toLowerCase(Locale.US).contains(brand.toLowerCase(Locale.US)) ? name : name + ", " + brand; }
    void portion(String d, float g) { if (g > 0 && g < 5000) { portion.add(d); grams.add(g); } }
}
