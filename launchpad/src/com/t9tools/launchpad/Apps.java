package com.t9tools.launchpad;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import java.text.Collator;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** The installed apps that can be opened. */
final class Apps {
    static final class App {
        final String component, label;
        int glyph;                                 // what kind of app it is, or 0
        final String plain;                        // the label without accents, for searching
        App(String component, String label) { this.component = component; this.label = label; plain = T9.plain(label); glyph = guess(component + " " + label); }
        String pkg() { return ComponentName.unflattenFromString(component).getPackageName(); }
        Slot slot() { return Slot.app(component); }
        Ic icon() { return Ic.app(component, glyph); }
    }

    private final Context c;
    private List<App> all;
    private final Map<String, App> byComponent = new HashMap<>(), byPackage = new HashMap<>();     // the first app of each package
    Apps(Context c) { this.c = c; }
    void invalidate() { all = null; Ic.clearCache(); }

    List<App> all() {
        if (all != null) return all;
        PackageManager pm = c.getPackageManager();
        List<App> out = new ArrayList<>();
        for (ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) {
            if (r.activityInfo.packageName.equals(c.getPackageName())) continue;
            String comp = new ComponentName(r.activityInfo.packageName, r.activityInfo.name).flattenToShortString();
            out.add(new App(comp, r.loadLabel(pm).toString().trim()));
        }
        kinds(pm, out);
        Collator col = Collator.getInstance();
        out.sort((a, b) -> col.compare(a.label, b.label));
        byComponent.clear(); byPackage.clear();
        for (App a : out) { byComponent.put(a.component, a); byPackage.putIfAbsent(a.pkg(), a); }
        return all = out;
    }

    /** Apps whose name says nothing are known by the job they do on this phone, whoever made them and in any language. */
    private static void kinds(PackageManager pm, List<App> apps) {
        Object[][] jobs = {
            { R.drawable.ic_music_note, main(Intent.CATEGORY_APP_MUSIC) }, { R.drawable.ic_event, main(Intent.CATEGORY_APP_CALENDAR) },
            // With its type, or Android starts the calendar to ask it, and we wait.
            { R.drawable.ic_event, new Intent(Intent.ACTION_VIEW).setDataAndType(android.net.Uri.parse("content://com.android.calendar/time/0"), "time/epoch") },
            { R.drawable.ic_calculate, main(Intent.CATEGORY_APP_CALCULATOR) }, { R.drawable.ic_photo, main(Intent.CATEGORY_APP_GALLERY) },
            { R.drawable.ic_mail, main(Intent.CATEGORY_APP_EMAIL) }, { R.drawable.ic_person, main(Intent.CATEGORY_APP_CONTACTS) },
            { R.drawable.ic_message, main(Intent.CATEGORY_APP_MESSAGING) }, { R.drawable.ic_place, main(Intent.CATEGORY_APP_MAPS) },
            { R.drawable.ic_public, main(Intent.CATEGORY_APP_BROWSER) }, { R.drawable.ic_store, main(Intent.CATEGORY_APP_MARKET) },
            { R.drawable.ic_schedule, new Intent(android.provider.AlarmClock.ACTION_SHOW_ALARMS) },
            { R.drawable.ic_camera_alt, new Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA) },
        };
        for (Object[] job : jobs) for (ResolveInfo r : pm.queryIntentActivities((Intent) job[1], 0)) {
            if (r.activityInfo == null) continue;
            String pkg = r.activityInfo.packageName, comp = new ComponentName(pkg, r.activityInfo.name).flattenToShortString();
            App only = null, same = null;
            int n = 0;
            for (App a : apps) if (a.pkg().equals(pkg)) { n++; only = a; if (a.component.equals(comp)) same = a; }
            App a = same != null ? same : n == 1 ? only : null;     // one package can hold several apps, such as phone and contacts
            if (a != null && a.glyph == 0) a.glyph = (Integer) job[0];
        }
    }
    private static Intent main(String category) { return new Intent(Intent.ACTION_MAIN).addCategory(category); }

    /** The app for a component; if an update renamed its activity, the package's first entry. */
    App find(String component) {
        all();
        App a = byComponent.get(component);
        if (a != null) return a;
        ComponentName cn = ComponentName.unflattenFromString(component);
        return cn == null ? null : byPackage.get(cn.getPackageName());
    }

    /** App that handles an intent, as a slot, or null. */
    Slot handler(Intent i) {
        PackageManager pm = c.getPackageManager();
        List<ResolveInfo> found = new ArrayList<>(pm.queryIntentActivities(i, PackageManager.MATCH_DEFAULT_ONLY));
        ResolveInfo preferred = pm.resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY);
        if (preferred != null) found.add(0, preferred);    // may be Android's own chooser, which is not in all()
        for (ResolveInfo r : found) for (App a : all())
            if (r.activityInfo != null && a.pkg().equals(r.activityInfo.packageName)) return a.slot();
        return null;
    }

    /** A glyph for well-known kinds of app, or 0. Used by the Nostalgic theme and the "simple" icon style. */
    static int guess(String text) {
        String s = text.toLowerCase(Locale.ROOT);
        Object[][] t = {
            { R.drawable.ic_cassette, "com.t9tools.tapedeck/" },       // our own player; other music apps keep the note
            { R.drawable.ic_pigeon, "com.t9tools.pigeon/" },           // our own Signal app
            { R.drawable.ic_music_note, "youtube.music", "youtube music" },
            { R.drawable.ic_calculate, "calculator" }, { R.drawable.ic_event, "calendar" },
            { R.drawable.ic_videocam, "video", "youtube", "movie" }, { R.drawable.ic_mic, "record", "podcast" },
            { R.drawable.ic_camera_alt, "camera" }, { R.drawable.ic_photo, "gallery", "photo" },
            { R.drawable.ic_flashlight_on, "flashlight", "torch" }, { R.drawable.ic_radio, "radio", ".fm", "ptt", "push to talk" },
            { R.drawable.ic_music_note, "music", "spotify", "audio" }, { R.drawable.ic_mail, "mail", "outlook" },
            { R.drawable.ic_schedule, "deskclock", "clock" }, { R.drawable.ic_person, "contacts" },
            { R.drawable.ic_chat, "whatsapp", "signal", "telegram", "messenger" },
            { R.drawable.ic_message, "messag", "mms", "sms" }, { R.drawable.ic_phone, "dialer", ".phone" },
            { R.drawable.ic_place, "maps", "navigation", "waze" }, { R.drawable.ic_public, "browser", "chrome", "firefox" },
            { R.drawable.ic_store, "vending", "store", "f-droid", "fdroid" }, { R.drawable.ic_wb_sunny, "weather" },
            { R.drawable.ic_sports_esports, "game", "dumbsnake", "dumbbricks", "snake" },
            { R.drawable.ic_directions_bus, "bus ", "transit" }, { R.drawable.ic_download, "download" },
            { R.drawable.ic_folder, "documentsui", "files", "filemanager" }, { R.drawable.ic_description, "notes", "notepad" },
            { R.drawable.ic_book, "ebook", "reader", "kindle", "bible" }, { R.drawable.ic_settings, "settings" },
        };
        for (Object[] row : t) for (int i = 1; i < row.length; i++) if (s.contains((String) row[i])) return (Integer) row[0];
        return 0;
    }
}
