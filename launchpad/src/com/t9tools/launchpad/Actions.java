package com.t9tools.launchpad;

import android.Manifest;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.AlarmClock;
import android.provider.CallLog;
import android.provider.ContactsContract;
import android.provider.MediaStore;
import android.provider.Settings;
import android.provider.Telephony;
import android.view.KeyEvent;
import java.util.LinkedHashMap;
import java.util.Map;

/** Names, icons and behaviour of every slot type. */
final class Actions {
    static final class Def {
        final String name; final int icon;
        Def(String name, int icon) { this.name = name; this.icon = icon; }
    }
    /** Built-in actions, in the order the picker shows them. */
    static final Map<String, Def> ALL = new LinkedHashMap<>();
    private static void def(String id, String name, int icon) { ALL.put(id, new Def(name, icon)); }
    static {
        def("apps", "All Apps", R.drawable.ic_apps);
        def("notes", "Notifications", R.drawable.ic_notifications);
        def("dial", "Phone", R.drawable.ic_phone);
        def("messages", "Messages", R.drawable.ic_message);
        def("contacts", "Contacts", R.drawable.ic_person);
        def("calllog", "Call history", R.drawable.ic_history);
        def("voicemail", "Voicemail", R.drawable.ic_voicemail);
        def("camera", "Camera", R.drawable.ic_camera_alt);
        def("flash", "Flashlight", R.drawable.ic_flashlight_on);
        def("ringer", "Ring / vibrate", R.drawable.ic_vibration);
        def("alarm", "Alarms", R.drawable.ic_alarm);
        def("play", "Play / pause", R.drawable.ic_play_arrow);
        def("next", "Next track", R.drawable.ic_skip_next);
        def("prev", "Previous track", R.drawable.ic_skip_previous);
        def("quick", "Quick settings", R.drawable.ic_tune);
        def("wifi", "Wi-Fi", R.drawable.ic_wifi);
        def("bluetooth", "Bluetooth", R.drawable.ic_bluetooth);
        def("system", "Settings", R.drawable.ic_settings);
        def("theme", "Switch theme", R.drawable.ic_palette);
        def("launchpad", "Launchpad settings", R.drawable.ic_home);
        def("nothing", "Do nothing", R.drawable.ic_clear);
    }

    private final HomeActivity a;
    private String torchId;
    private boolean torchOn;
    private final CameraManager.TorchCallback torch = new CameraManager.TorchCallback() {
        @Override public void onTorchModeChanged(String id, boolean on) { if (id.equals(torchId)) { torchOn = on; if (a.started) a.valuesChanged(); } }
    };

    private boolean ready;

    Actions(HomeActivity a) {
        this.a = a;
        // Asking the camera service takes a while, so not before the home screen is up.
        Looper.myQueue().addIdleHandler(() -> { if (!a.isDestroyed()) findTorch(); return false; });
    }
    private void findTorch() {
        if (ready) return;
        ready = true;
        CameraManager cm = a.getSystemService(CameraManager.class);
        if (cm == null) return;
        try {
            for (String id : cm.getCameraIdList())
                if (Boolean.TRUE.equals(cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE))) { torchId = id; break; }
            cm.registerTorchCallback(torch, new Handler(Looper.getMainLooper()));
        } catch (CameraAccessException | RuntimeException e) { torchId = null; }
    }
    boolean torchOn() { findTorch(); return torchOn; }
    void release() {
        CameraManager cm = a.getSystemService(CameraManager.class);
        if (cm != null && ready) cm.unregisterTorchCallback(torch);
    }

    /** Null when the slot points at something that is gone, such as an uninstalled app. */
    String name(Slot s) {
        if (s == null) return null;
        switch (s.type) {
            case Slot.APP: { Apps.App x = a.apps.find(s.arg); return x == null ? null : x.label; }
            case Slot.ACTION: { Def d = ALL.get(s.arg); return d == null ? null : d.name; }
            case Slot.FOLDER: { Store.Folder f = a.store.look(s.arg); return f == null ? null : f.name; }
            default: return s.label.isEmpty() ? s.arg : s.label;
        }
    }
    Ic icon(Slot s) {
        switch (s.type) {
            case Slot.APP: { Apps.App x = a.apps.find(s.arg); return x == null ? Ic.glyph(R.drawable.ic_android) : x.icon(); }
            case Slot.ACTION: { Def d = ALL.get(s.arg); return Ic.glyph(d == null ? R.drawable.ic_android : d.icon); }
            case Slot.FOLDER: return Ic.glyph(R.drawable.ic_folder);
            case Slot.SMS: return Ic.glyph(R.drawable.ic_message);
            default: return Ic.glyph(R.drawable.ic_phone);
        }
    }

    void run(Slot s) {
        if (s == null) return;
        switch (s.type) {
            case Slot.APP: openApp(s.arg); break;
            case Slot.FOLDER:
                if (a.store.folder(s.arg) == null) a.toast("That folder was deleted");
                else a.push(new FolderScreen(a, s.arg));
                break;
            case Slot.CALL: call(s.arg); break;
            case Slot.SMS: start(new Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", s.arg, null))); break;
            default: action(s.arg);
        }
    }

    private void openApp(String component) {
        Apps.App x = a.apps.find(component);
        if (x == null) { a.toast("That app is not installed"); return; }
        start(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(android.content.ComponentName.unflattenFromString(x.component))
            .addFlags(Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED));
    }

    boolean start(Intent i) {
        try { a.leave(i); return true; }
        catch (RuntimeException e) { a.toast("This phone can't open that"); return false; }  // missing or not allowed
    }

    /** Calls straight away once allowed; until then, opens the dialer with the number filled in. */
    void call(String number) {
        Uri uri = "voicemail".equals(number) ? Uri.fromParts("voicemail", "", null) : Uri.fromParts("tel", number, null);
        a.withPermission(Manifest.permission.CALL_PHONE, ok ->
            // Emergency numbers are refused for ACTION_CALL by Android, so they always go through the dialer.
            start(new Intent(ok && !emergency(number) ? Intent.ACTION_CALL : Intent.ACTION_DIAL, uri)));
    }
    private boolean emergency(String n) {
        try { return android.telephony.PhoneNumberUtils.isEmergencyNumber(n) || (android.os.Build.VERSION.SDK_INT >= 29
            && a.getSystemService(android.telephony.TelephonyManager.class).isEmergencyNumber(n)); }
        catch (RuntimeException e) { return true; }
    }

    private void action(String id) {
        switch (id) {
            case "apps": a.push(new AppsScreen(a)); break;
            case "notes": a.push(new NotesScreen(a)); break;
            case "launchpad": a.push(SettingsScreens.main(a)); break;
            case "dial": start(new Intent(Intent.ACTION_DIAL)); break;
            case "messages": messages(); break;
            case "contacts": start(contacts()); break;
            case "calllog": start(new Intent(Intent.ACTION_VIEW).setType(CallLog.Calls.CONTENT_TYPE)); break;
            case "voicemail": call("voicemail"); break;
            case "camera": start(new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)); break;
            case "flash": flash(); break;
            case "ringer": ringer(); break;
            case "alarm": start(new Intent(AlarmClock.ACTION_SHOW_ALARMS)); break;
            case "play": media(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE); break;
            case "next": media(KeyEvent.KEYCODE_MEDIA_NEXT); break;
            case "prev": media(KeyEvent.KEYCODE_MEDIA_PREVIOUS); break;
            case "quick": if (!(a.top() instanceof QuickScreen)) a.push(new QuickScreen(a)); break;
            case "wifi": start(new Intent(Settings.ACTION_WIFI_SETTINGS)); break;
            case "bluetooth": start(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)); break;
            case "system": start(new Intent(Settings.ACTION_SETTINGS)); break;
            case "theme": {
                int i = java.util.Arrays.asList(Theme.ALL).indexOf(a.store.theme());
                a.setThemeId(Theme.ALL[(i + 1) % Theme.ALL.length]);
                break;
            }
        }
    }

    /** The list of contacts. Names its type, or Android starts the contacts' storage just to ask for it, and we wait. */
    static Intent contacts() { return new Intent(Intent.ACTION_VIEW).setDataAndType(ContactsContract.Contacts.CONTENT_URI, ContactsContract.Contacts.CONTENT_TYPE); }

    private void messages() {
        String pkg = Telephony.Sms.getDefaultSmsPackage(a);
        Intent i = pkg == null ? null : a.getPackageManager().getLaunchIntentForPackage(pkg);
        start(i != null ? i : Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MESSAGING));
    }

    private void flash() {
        findTorch();
        if (torchId == null) { a.toast("No flashlight found"); return; }
        try { a.getSystemService(CameraManager.class).setTorchMode(torchId, !torchOn); a.toast(torchOn ? "Flashlight off" : "Flashlight on"); }
        catch (CameraAccessException | RuntimeException e) { a.toast("The camera is using the flash"); }
    }

    private void ringer() {
        AudioManager am = a.getSystemService(AudioManager.class);
        boolean silentOk = a.getSystemService(NotificationManager.class).isNotificationPolicyAccessGranted();
        int now = am.getRingerMode();
        int next = now == AudioManager.RINGER_MODE_NORMAL ? AudioManager.RINGER_MODE_VIBRATE
            : now == AudioManager.RINGER_MODE_VIBRATE && silentOk ? AudioManager.RINGER_MODE_SILENT : AudioManager.RINGER_MODE_NORMAL;
        try {
            am.setRingerMode(next);
            a.toast(next == AudioManager.RINGER_MODE_NORMAL ? "Ringer on" : next == AudioManager.RINGER_MODE_VIBRATE ? "Vibrate" : "Silent");
        } catch (SecurityException e) {
            a.toast("Allow Launchpad to change Do Not Disturb first");
            start(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS));
        }
    }

    private void media(int code) {
        AudioManager am = a.getSystemService(AudioManager.class);
        am.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, code));
        am.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, code));
    }

    static boolean granted(Context c, String perm) { return c.checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED; }
}
