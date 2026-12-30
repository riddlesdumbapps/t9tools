package com.t9tools.pocketbook;

/** Calendar maths on "epoch days" (days since 1970-01-01), so there are no time zone surprises. */
final class Dates {
    static final String[] MON = {"Jan","Feb","Mar","Apr","May","Jun","Jul","Aug","Sep","Oct","Nov","Dec"};
    static final String[] DOW = {"Sun","Mon","Tue","Wed","Thu","Fri","Sat"};

    static int mod(int a, int b) { int r = a % b; return r < 0 ? r + b : r; }
    private static int div(int a, int b) { return (a - mod(a, b)) / b; }

    static int of(int y, int m, int d) {
        y -= m <= 2 ? 1 : 0;
        int era = div(y, 400), yoe = y - era * 400;
        int doy = (153 * (m + (m > 2 ? -3 : 9)) + 2) / 5 + d - 1;
        int doe = yoe * 365 + yoe / 4 - yoe / 100 + doy;
        return era * 146097 + doe - 719468;
    }
    /** {year, month 1-12, day} */
    static int[] parts(int z) {
        z += 719468;
        int era = div(z, 146097), doe = z - era * 146097;
        int yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365;
        int doy = doe - (365 * yoe + yoe / 4 - yoe / 100), mp = (5 * doy + 2) / 153;
        int d = doy - (153 * mp + 2) / 5 + 1, m = mp + (mp < 10 ? 3 : -9);
        return new int[]{yoe + era * 400 + (m <= 2 ? 1 : 0), m, d};
    }
    static int dow(int day) { return mod(day + 4, 7); }
    static String iso(int day) {
        int[] p = parts(day);
        return p[0] + (p[1] < 10 ? "-0" : "-") + p[1] + (p[2] < 10 ? "-0" : "-") + p[2];
    }
    static String md(int day) { int[] p = parts(day); return MON[p[1] - 1] + " " + p[2]; }
    /** "Mar 4", with the year added when it is far enough away to be unclear. */
    static String nice(int day, int today) {
        return Math.abs(day - today) < 300 ? md(day) : md(day) + ", " + parts(day)[0];
    }
    static boolean valid(int y, int m, int d) {
        if (y < 1900 || y > 2200 || m < 1 || m > 12 || d < 1 || d > 31) return false;
        int[] p = parts(of(y, m, d));
        return p[1] == m && p[2] == d;
    }
}
