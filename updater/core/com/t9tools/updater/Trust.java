package com.t9tools.updater;

/**
 * Who may hand us which app. Each app is tied to its maker's signing key and download page here, inside the app, and not in the list on GitHub:
 * even someone who could change that list couldn't get anything else installed.
 */
final class Trust {
    private static final String T9 = "69ae0a8c4404505a9f852faabb4af073a0dfa37a1c63deb154b57414ed25625e", OURS = "https://github.com/riddlesdumbapps/";
    /** Package (a dot at the end means everything under it), SHA-256 of the signing certificate, where its files are. The first match counts. */
    private static final String[][] WHO = {
        {"com.t9tools.launchpad", "0bb94b9170e8166ecf405010fd6f06e5e7a2e042847d5c799da5ef4b89791f93", OURS},
        {"com.t9tools.", T9, OURS},
        {"ca.riddlesdumbapps.", "a4b635a3082bdd499c854f762fe528763b10a5e4d936676c4a3ae7a1c1b4ca63", OURS},
        {"io.github.sspanak.tt9", "57f09ab8dcfedbb63fa309362fedbbb0d8026cada8b2dc78ff00057f98c6020b", "https://github.com/sspanak/tt9/"},
        {"org.schabi.parakeetype", "2bbe35a932d87f8408bdb6e3ab86fc43f42d362c4093388825d82c81bb167bd6", "https://github.com/theScrabi/Parakeetype/"},
        {"at.bitfire.davdroid", "b39e7b77ec853483646b21b4a3e3ca540ba094ef8daa18e87e0be1fa4638d321", "https://github.com/bitfireAT/davx5-ose/"},
        {"com.android.cts.io.github.virresh.matvt", "3c89a9e9c6b9ae61b16a5710e54ae3521e4df8fc9a0251cb79356ddf52461c6c", "https://github.com/virresh/matvt/"},
    };
    private static String[] who(String pkg) { for (String[] w : WHO) if (w[0].endsWith(".") ? pkg.startsWith(w[0]) : pkg.equals(w[0])) return w; return null; }
    static boolean signed(String pkg, String cert) { String[] w = who(pkg); return w != null && w[1].equals(cert); }
    static boolean from(String pkg, String url) { String[] w = who(pkg); return w != null && url.startsWith(w[2]) && url.matches("https://github\\.com/[\\w-]+/[\\w-]+/releases/download/[\\w.+-]+/[\\w.+-]+\\.apk"); }
}
