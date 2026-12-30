package com.t9tools.launchpad;

import android.app.ActivityOptions;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.RemoteInput;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.os.Bundle;
import android.os.Parcelable;
import android.provider.Settings;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.util.LruCache;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Android's feed of notifications, and everything the launcher can do to them. */
public class NoteService extends NotificationListenerService {
    static NoteService live;             // set while Android has us connected
    static Runnable onChange;            // the launcher, while it is on screen

    @Override public void onListenerConnected() { live = this; Ptt.listen(this); changed(); }
    @Override public void onListenerDisconnected() { live = null; changed(); }
    @Override public void onDestroy() { if (live == this) live = null; super.onDestroy(); }
    @Override public void onNotificationPosted(StatusBarNotification n) { changed(); }
    @Override public void onNotificationRemoved(StatusBarNotification n) { changed(); }
    @Override public void onNotificationRankingUpdate(RankingMap m) { changed(); }
    private static void changed() { if (onChange != null) onChange.run(); }

    static boolean allowed(Context c) {
        String s = Settings.Secure.getString(c.getContentResolver(), "enabled_notification_listeners");
        if (s == null) return false;
        ComponentName me = new ComponentName(c, NoteService.class);
        for (String p : s.split(":")) if (me.equals(ComponentName.unflattenFromString(p))) return true;
        return false;
    }
    /** Android sometimes leaves a listener unbound after an update or crash. */
    static void ensure(Context c) {
        if (live == null && allowed(c)) try { requestRebind(new ComponentName(c, NoteService.class)); } catch (RuntimeException e) { /* tried again on next resume */ }
    }

    /** What the notification menu shows: Android's order, without group headers whose children are listed. */
    static List<StatusBarNotification> list() {
        if (live == null) return Collections.emptyList();
        StatusBarNotification[] all;
        try { all = live.getActiveNotifications(); } catch (RuntimeException e) { return Collections.emptyList(); }
        return all == null ? Collections.emptyList() : withoutHeaders(all);
    }
    static List<StatusBarNotification> withoutHeaders(StatusBarNotification[] all) {
        Set<String> groups = new HashSet<>();
        for (StatusBarNotification n : all) if (!isSummary(n)) groups.add(n.getGroupKey());
        List<StatusBarNotification> out = new ArrayList<>();
        for (StatusBarNotification n : all) if (!isSummary(n) || !groups.contains(n.getGroupKey())) out.add(n);
        return out;
    }
    private static boolean isSummary(StatusBarNotification n) { return (n.getNotification().flags & Notification.FLAG_GROUP_SUMMARY) != 0; }

    /**
     * Sorts out the ones that are not counted as news: silent ones, such as an app saying that it is connected, and the
     * controls of music players. They are still listed. What Android has no ranking for yet counts.
     * @param quiet gets those, which count nowhere
     * @param dotless gets those that should not put a dot on their app, by the phone's own setting for that
     */
    static void sort(List<StatusBarNotification> l, Set<String> quiet, Set<String> dotless) {
        for (StatusBarNotification n : l) if (n.getNotification().extras.containsKey(Notification.EXTRA_MEDIA_SESSION)) quiet.add(n.getKey());
        try {
            RankingMap m = live == null ? null : live.getCurrentRanking();
            Ranking r = new Ranking();
            if (m != null) for (StatusBarNotification n : l) if (m.getRanking(n.getKey(), r)) {
                if (silent(r.getImportance())) quiet.add(n.getKey());
                if (!r.canShowBadge()) dotless.add(n.getKey());
            }
        } catch (RuntimeException e) { /* disconnected just now */ }
    }
    /** Whether Android shows these without a sound or a buzz, as the app or the person has set it. */
    static boolean silent(int importance) { return importance > NotificationManager.IMPORTANCE_UNSPECIFIED && importance < NotificationManager.IMPORTANCE_DEFAULT; }
    /** Everything about these that can be seen on a page that counts or lists them. Apps often post the same again. */
    static String looks(List<StatusBarNotification> l) {
        StringBuilder b = new StringBuilder(live == null ? "-" : "+");
        for (StatusBarNotification n : l) {
            Icon i = n.getNotification().getSmallIcon();
            b.append('\n').append(n.getKey()).append(n.isClearable()).append(iconKey(n, i));
        }
        return b.toString();
    }

    // --- doing things
    static void dismiss(StatusBarNotification n) { if (live != null) live.cancelNotification(n.getKey()); }
    static void dismissAll() { if (live != null) live.cancelAllNotifications(); }
    static void snooze(StatusBarNotification n, long ms) { if (live != null) live.snoozeNotification(n.getKey(), ms); }

    static boolean open(Context c, StatusBarNotification n) {
        PendingIntent p = n.getNotification().contentIntent;
        if (p == null || !send(c, p, null)) return false;
        if ((n.getNotification().flags & Notification.FLAG_AUTO_CANCEL) != 0) dismiss(n);
        return true;
    }
    static boolean send(Context c, PendingIntent p, Intent fill) {
        try {
            Bundle o = null;
            if (Build.VERSION.SDK_INT >= 34)       // let the app's screen open from our tap
                o = ActivityOptions.makeBasic().setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED).toBundle();
            p.send(c, 0, fill, null, null, null, o);
            return true;
        } catch (PendingIntent.CanceledException e) { return false; }
    }
    static List<Notification.Action> actions(StatusBarNotification n) {
        List<Notification.Action> out = new ArrayList<>();
        if (n.getNotification().actions != null) for (Notification.Action x : n.getNotification().actions)
            if (x != null && x.title != null && x.title.length() > 0) out.add(x);
        return out;
    }
    /** The text field of a "Reply" action, or null for a plain button. */
    static RemoteInput input(Notification.Action x) {
        if (x.getRemoteInputs() != null) for (RemoteInput r : x.getRemoteInputs()) if (r.getAllowFreeFormInput()) return r;
        return null;
    }
    static boolean reply(Context c, Notification.Action x, String text) {
        Bundle b = new Bundle();
        b.putCharSequence(input(x).getResultKey(), text);
        Intent i = new Intent();
        RemoteInput.addResultsToIntent(x.getRemoteInputs(), i, b);
        if (Build.VERSION.SDK_INT >= 28) RemoteInput.setResultsSource(i, RemoteInput.SOURCE_FREE_FORM_INPUT);
        return send(c, x.actionIntent, i);
    }

    // --- reading them
    static String app(Context c, StatusBarNotification n) {
        PackageManager pm = c.getPackageManager();
        try { return pm.getApplicationLabel(pm.getApplicationInfo(n.getPackageName(), 0)).toString(); }
        catch (PackageManager.NameNotFoundException e) {
            ApplicationInfo ai = n.getNotification().extras.getParcelable("android.appInfo");
            return ai == null ? n.getPackageName() : pm.getApplicationLabel(ai).toString();
        }
    }
    static String title(Context c, StatusBarNotification n) {
        String t = str(n, Notification.EXTRA_CONVERSATION_TITLE);
        if (t.isEmpty()) t = str(n, Notification.EXTRA_TITLE);
        return t.isEmpty() ? app(c, n) : t;
    }
    static String text(StatusBarNotification n) {
        String t = str(n, Notification.EXTRA_TEXT);
        return t.isEmpty() ? str(n, Notification.EXTRA_BIG_TEXT) : t;
    }
    /** The whole message. A conversation is one part per message, oldest first. */
    static List<String> parts(StatusBarNotification n) {
        try { return paragraphs(n); }
        catch (RuntimeException e) { String s = text(n); return s.isEmpty() ? new ArrayList<>() : new ArrayList<>(Collections.singletonList(s)); }
    }
    private static List<String> paragraphs(StatusBarNotification n) {
        Bundle x = n.getNotification().extras;
        Parcelable[] msgs = x.getParcelableArray(Notification.EXTRA_MESSAGES);
        List<String> out = new ArrayList<>();
        if (msgs != null) for (Parcelable p : msgs) if (p instanceof Bundle) {
            CharSequence who = ((Bundle) p).getCharSequence("sender"), txt = ((Bundle) p).getCharSequence("text");
            if (txt == null) continue;
            boolean name = msgs.length > 1 || !str(n, Notification.EXTRA_CONVERSATION_TITLE).isEmpty();
            out.add((name ? (who == null ? "You" : who) + ": " : "") + txt);
        }
        if (!out.isEmpty()) return out;
        CharSequence[] lines = x.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);
        StringBuilder sb = new StringBuilder();
        if (lines != null) for (CharSequence l : lines) if (l != null) sb.append(sb.length() > 0 ? "\n" : "").append(l);
        // Usually the big text repeats the short one and goes on. Where it doesn't, the longer of the two says more.
        String big = str(n, Notification.EXTRA_BIG_TEXT), small = str(n, Notification.EXTRA_TEXT), all = sb.length() > 0 ? sb.toString() : big.length() >= small.length() ? big : small;
        if (!all.isEmpty()) out.add(all);
        return out;
    }
    /** What came in and from whom, newest first, in one line: "1 SMS from Nicole". What goes on for a while, such as a call or a timer, is left to its icon. */
    static String summary(HomeActivity a, List<StatusBarNotification> l, String sms) {
        StringBuilder b = new StringBuilder();
        int n = 0;
        for (StatusBarNotification x : l) {
            if (x.isOngoing()) continue;
            if (++n > 5) continue;
            String s;
            try { s = brief(a, x, sms); } catch (RuntimeException e) { s = app(a, x); }
            s = s.replaceAll("\\s+", " ").trim();
            b.append(n > 1 ? "  \u2022  " : "").append(s.length() > 60 ? s.substring(0, 60).trim() + "..." : s);
        }
        if (n > 5) b.append("  \u2022  ").append(n - 5).append(" more");
        return b.toString();
    }
    private static String brief(HomeActivity a, StatusBarNotification n, String sms) {
        Notification x = n.getNotification();
        String app = app(a, n), title = str(n, Notification.EXTRA_TITLE), chat = str(n, Notification.EXTRA_CONVERSATION_TITLE), text = str(n, Notification.EXTRA_TEXT), who = chat.isEmpty() ? title : chat;
        Parcelable[] said = x.extras.getParcelableArray(Notification.EXTRA_MESSAGES);
        boolean isSms = n.getPackageName().equals(sms), named = !who.isEmpty() && !who.equals(app);
        if (said != null || isSms || Notification.CATEGORY_MESSAGE.equals(x.category)) {
            if (said == null && title.toLowerCase(java.util.Locale.ROOT).matches(".*\\bmessages?\\b.*")) return title.contains(app) ? title : app + ": " + title;      // "2 new messages", not a name
            if (!named) return isSms ? "New SMS" : "New " + app + " message";
            int count = 0;                         // since the last one we wrote ourselves
            if (said != null) for (Parcelable p : said) if (p instanceof Bundle) count = ((Bundle) p).getCharSequence("sender") == null ? 0 : count + 1;
            count = Math.max(1, count);
            return count + " " + (isSms ? "SMS" : app + (count == 1 ? " message" : " messages")) + (x.extras.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION) ? " in " : " from ") + who;
        }
        if (n.getPackageName().equals("com.android.server.telecom") || n.getPackageName().equals(a.dialer())) return title.isEmpty() ? app : text.isEmpty() ? title : title + ": " + text;      // "Missed call: Sam"
        return named ? app + ": " + who : text.isEmpty() ? app : app + ": " + text;
    }
    /** Which ones there are and how many messages each holds, whatever else they say. */
    static String keys(List<StatusBarNotification> l) {
        StringBuilder b = new StringBuilder();
        for (StatusBarNotification n : l) {
            int count = 0;
            try { Parcelable[] m = n.getNotification().extras.getParcelableArray(Notification.EXTRA_MESSAGES); if (m != null) count = m.length; } catch (RuntimeException e) { /* damaged */ }
            b.append(n.getKey()).append(' ').append(count).append('\n');
        }
        return b.toString();
    }
    static String fullText(StatusBarNotification n) { return String.join("\n", parts(n)); }
    /** Another app wrote these: one that can't be read must not take the home screen down. */
    private static String str(StatusBarNotification n, String key) {
        CharSequence s;
        try { s = n.getNotification().extras.getCharSequence(key); } catch (RuntimeException e) { return ""; }
        return s == null ? "" : s.toString().trim();
    }
    private static final LruCache<String, Ic> icons = new LruCache<>(40);
    /** Icons drawn at run time have no lasting identity, so those are kept per notification. */
    private static String iconKey(StatusBarNotification n, Icon i) {
        return i != null && Build.VERSION.SDK_INT >= 28 && i.getType() == Icon.TYPE_RESOURCE ? i.getResPackage() + "/" + i.getResId() : n.getKey() + "@" + n.getPostTime();
    }
    static Ic icon(Context c, StatusBarNotification n) {
        Icon i = n.getNotification().getSmallIcon();
        String key = iconKey(n, i);
        Ic ic = icons.get(key);
        if (ic != null) return ic;
        Drawable d = null;
        try { if (i != null) d = i.loadDrawable(c); } catch (RuntimeException e) { /* generic bell instead */ }
        ic = Ic.shape(d, key);
        icons.put(key, ic);
        return ic;
    }
}
