#!/bin/sh
# X320 Starter Kit for Mac and Ubuntu. Plain sh, so it runs on the old bash that Macs ship with.
# It never uninstalls anything and never clears an app's data.

KIT=$(cd "$(dirname "$0")" && pwd)
ROOT=$(dirname "$KIT")
APPS="$ROOT/apps"
LIST="$KIT/apps.txt"
POLL=${X320_POLL:-2}
OS=$(uname -s)
case "$OS" in
    Darwin) DATA="$HOME/Library/Application Support/X320StarterKit"; ZIP=platform-tools-latest-darwin.zip ;;
    *)      DATA="${XDG_DATA_HOME:-$HOME/.local/share}/x320-starter-kit"; ZIP=platform-tools-latest-linux.zip ;;
esac
DATA=${X320_DATA:-$DATA}
mkdir -p "$DATA" || { echo "Could not write to $DATA"; exit 1; }
LOG="$DATA/setup-log.txt"
: > "$LOG"
TMP=$(mktemp -d "${TMPDIR:-/tmp}/x320.XXXXXX") || exit 1
OURS=no
ADB=
good=0; same=0; bad=0; newer=0

say()  { printf '%s\n' "$*"; printf '%s\n' "$*" >> "$LOG"; }
log()  { printf '   > %s\n' "$*" >> "$LOG"; }
finish() {
    trap - EXIT
    [ "$OURS" = yes ] && "$ADB" kill-server >/dev/null 2>&1 </dev/null
    rm -rf "$TMP"
    printf '\nPress Enter to close. '
    read -r _ || true
    echo
    exit "$1"
}
trap 'rm -rf "$TMP"' EXIT
trap 'echo; say "Stopped. It is safe to run this again whenever you like."; rm -rf "$TMP"; trap - EXIT; exit 130' INT TERM
stop() { say ""; say "STOPPED: $1"; say "Nothing on the phone was removed. It is safe to run this again."; say "Details: $LOG"; finish 1; }
yes_default() { printf '%s' "$1"; read -r a || a=n; case "$a" in [Nn]*) return 1 ;; *) return 0 ;; esac; }

# --- the phone tools (adb) from Google
adb_works() { [ -n "$1" ] && [ -x "$1" ] && "$1" version >/dev/null 2>&1 </dev/null; }
find_adb() {
    for c in "$X320_ADB" "$ROOT/platform-tools/adb" "$DATA/platform-tools/adb" "$(command -v adb 2>/dev/null)" \
             "$HOME/Library/Android/sdk/platform-tools/adb" "$HOME/Android/Sdk/platform-tools/adb"; do
        if adb_works "$c"; then
            ADB=$c
            case "$c" in "$DATA"/*|"$ROOT"/*) OURS=yes ;; esac
            return 0
        fi
    done
    return 1
}
fetch_adb() {
    url="https://dl.google.com/android/repository/$ZIP"
    say ""
    say "This computer needs Google's free phone tools (under 20 MB, downloaded once)."
    say "They come straight from Google, under its terms: https://developer.android.com/studio/terms"
    yes_default "Press Enter to accept and download, or type N to stop: " || stop "The phone tools were not downloaded."
    say "Downloading..."
    if command -v curl >/dev/null 2>&1; then curl -fsSL -o "$TMP/tools.zip" "$url" 2>>"$LOG"
    else wget -q -O "$TMP/tools.zip" "$url" 2>>"$LOG"; fi || stop "The download failed. Check the internet connection and run this again."
    rm -rf "$DATA/platform-tools"
    if command -v unzip >/dev/null 2>&1; then unzip -q -o "$TMP/tools.zip" -d "$DATA" >>"$LOG" 2>&1
    else python3 -m zipfile -e "$TMP/tools.zip" "$DATA" >>"$LOG" 2>&1; fi || stop "The download could not be unpacked. Run this again."
    chmod +x "$DATA/platform-tools/adb" 2>/dev/null
    find_adb || stop "Google's phone tools would not start on this computer. On Ubuntu, run: sudo apt install adb"
}
# Never let adb read our keyboard input.
phone() { "$ADB" "$@" </dev/null 2>&1 | tr -d '\r'; }
sh_() { phone shell "$@"; }

# --- finding the phone
USB_RULE='SUBSYSTEM=="usb", ENV{DEVTYPE}=="usb_device", ENV{ID_USB_INTERFACES}=="*:ff4201:*", TAG+="uaccess"'
fix_linux_usb() {
    say ""
    say "The phone is plugged in, but Ubuntu won't let this account talk to it yet."
    say "I can add one small Ubuntu setting that allows Android phones with USB debugging on."
    say "Ubuntu will ask for this computer's password."
    yes_default "Press Enter to add it, or type N to stop: " || stop "Ubuntu is still blocking the phone."
    printf '%s\n' "$USB_RULE" > "$TMP/rule"
    if sudo cp "$TMP/rule" /etc/udev/rules.d/70-x320-starter-kit.rules && sudo chmod 644 /etc/udev/rules.d/70-x320-starter-kit.rules \
        && sudo udevadm control --reload-rules; then
        phone kill-server >/dev/null
        say "Done. Now unplug the phone, wait a moment, and plug it back in."
    else stop "Ubuntu didn't accept the setting."; fi
}
trouble() {
    say ""
    say "Still looking. Things to check:"
    say "  1. The cable: many only charge. Try another one, or another USB port."
    say "  2. On the phone, USB debugging is on (see START HERE)."
    say "  3. The phone is open, awake and unlocked. Unplug it and plug it back in."
    say "  4. If it asks what USB is for, choose File transfer."
}
wait_for_phone() {
    unset ANDROID_SERIAL
    last=; fixed=no; n=0
    say ""
    say "Looking for the phone..."
    while :; do
        raw=$(phone devices)
        lines=$(printf '%s\n' "$raw" | grep "$(printf '\t')")
        if [ -z "$lines" ]; then count=0; else count=$(printf '%s\n' "$lines" | wc -l | tr -d ' '); fi
        if [ "$count" -eq 0 ]; then state=none
        elif [ "$count" -gt 1 ]; then state=many
        else
            state=$(printf '%s\n' "$lines" | cut -f2)
            case "$state" in *"no permissions"*) state=blocked ;; esac
        fi
        if [ "$state" != "$last" ]; then
            log "phone: $state"
            case "$state" in
                device)       ANDROID_SERIAL=$(printf '%s\n' "$lines" | cut -f1); export ANDROID_SERIAL; return 0 ;;
                none)         say "Plug the phone into this computer with a USB cable." ;;
                many)         say "More than one phone is connected. Unplug the others, so only the Sonim is left." ;;
                unauthorized) say "Found it. Now look at the phone: it asks \"Allow USB debugging?\""
                              say "Use the arrows to tick \"Always allow\", then move to Allow and press OK."
                              say "(No question on the screen? Unplug the phone and plug it back in.)" ;;
                offline|connecting|authorizing) say "Found the phone. Waiting for it to answer..." ;;
                blocked)      if [ "$OS" != Darwin ] && [ "$fixed" = no ]; then fixed=yes; fix_linux_usb
                              else say "This computer is blocking the phone. Unplug it and plug it back in."; fi ;;
                *)            say "The phone is in an unusual mode ($state). Restart it and plug it back in." ;;
            esac
            last=$state
        fi
        n=$((n + 1))
        if [ $n -eq 15 ]; then trouble; fi
        if [ $n -ge "${X320_TRIES:-300}" ]; then stop "The phone wasn't found."; fi
        sleep "$POLL"
    done
}

# --- questions we ask the phone
on_phone()  { sh_ pm list packages "$1" | grep -qx "package:$1"; }
# Is this exact file what the phone has? Some apps don't carry the version in their file name.
file_hash() { if command -v sha256sum >/dev/null 2>&1; then sha256sum < "$1"; else shasum -a 256 < "$1"; fi | cut -c1-64; }
same_file() {   # same_file <package> <file>
    path=$(sh_ pm path "$1" | sed -n 's/^package://p' | head -1)
    [ -n "$path" ] || return 1
    theirs=$(sh_ sha256sum "$path" | cut -c1-64)
    case "$theirs" in
        *[!0-9a-f]*|'') [ "$(version_of "$1")" = "$(file_version "$2")" ] ;;    # couldn't be read: go by the version
        *) [ "$theirs" = "$(file_hash "$2")" ] ;;
    esac
}
version_of() { sh_ dumpsys package "$1" | sed -n 's/^ *versionName=//p' | head -1; }
LP=com.t9tools.launchpad
is_on() {   # is_on home | notes | <package>:<permission>
    case "$1" in
        home)  sh_ cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME | grep -q "^$LP/" ;;
        notes) sh_ settings get secure enabled_notification_listeners | grep -q "$LP/" ;;
        *)     sh_ dumpsys package "${1%%:*}" | grep -q "android.permission.${1#*:}: granted=true" ;;
    esac
}
turn_on() {
    case "$1" in
        home)  log "$(sh_ cmd package set-home-activity --user 0 $LP/.HomeActivity)" ;;
        notes) log "$(sh_ cmd notification allow_listener $LP/$LP.NoteService)" ;;
        *)     log "$(sh_ pm grant "${1%%:*}" "android.permission.${1#*:}")" ;;
    esac
    is_on "$1"
}
describe() {
    case "$1" in
        home)  echo "Launchpad as the home screen" ;;
        notes) echo "Launchpad: notification access, so it can show and clear notifications" ;;
        com.t9tools.pigeon:POST_NOTIFICATIONS) echo "$2: allowed to show new messages" ;;
        *:POST_NOTIFICATIONS) echo "$2: allowed to show reminders" ;;
        *:READ_MEDIA_AUDIO)   echo "$2: allowed to read your music" ;;
        *:READ_MEDIA_IMAGES)  echo "$2: allowed to read pictures, for album covers" ;;
        *)     echo "$2: ${1#*:}" ;;
    esac
}

# --- installing
file_version() { basename "$1" | sed -n 's/^.*-v\{0,1\}\([0-9][0-9.]*\).*\.[Aa][Pp][Kk]$/\1/p' | sed 's/\.$//'; }
newest() {      # the newest version among the files given
    for f in "$@"; do printf '%s\t%s\n' "$(file_version "$f")" "$f"; done \
        | sort -t. -k1,1n -k2,2n -k3,3n -k4,4n | tail -1 | cut -f2-
}
install() {     # install <name> <file> <package or empty>
    name=$1; file=$2; pkg=$3
    v=$(file_version "$file")
    had=no
    if [ -n "$pkg" ] && on_phone "$pkg"; then
        had=yes
        if same_file "$pkg" "$file"; then say "  [ok]     $name ${v:+$v }is already on the phone"; same=$((same + 1)); return 0; fi
    fi
    big=$(($(wc -c < "$file") / 1000000))
    [ $big -gt 20 ] && say "           $name is bigger, this can take a minute..."
    try=1
    while :; do
        out=$(phone install -r "$file")
        log "$out"
        case "$out" in
            *Success*)
                if [ $had = yes ]; then say "  [ok]     $name updated to ${v:-the new version}"
                else say "  [ok]     $name ${v:+$v }installed"; fi
                good=$((good + 1)); return 0 ;;
            *VERSION_DOWNGRADE*)
                say "  [ok]     $name: the phone already has a newer version, so I kept that one"
                newer=$((newer + 1)); return 0 ;;
            *UPDATE_INCOMPATIBLE*|*INCONSISTENT_CERTIFICATES*|*"signatures do not match"*)
                why="the copy on the phone was signed with a different key. I left it alone. Uninstalling it by hand first would work, but erases what is saved in it." ;;
            *INSUFFICIENT_STORAGE*) why="the phone is out of space. Free some up and run this again." ;;
            *USER_RESTRICTED*|*VERIFICATION_FAILURE*) why="the phone refused it. Look for a question on the phone's screen, then run this again." ;;
            *INVALID_APK*|*NOT_APK*|*PARSE_FAILED*|*NO_CERTIFICATES*) why="the file is damaged. Copy it into the apps folder again." ;;
            *OLDER_SDK*|*NO_MATCHING_ABIS*) why="this app doesn't support this phone." ;;
            *"not found"*|*"no devices"*|*offline*|*closed*|*"protocol fault"*|*unauthorized*|*"cannot connect"*|*EOF*|*reset*)
                if [ $try -eq 1 ]; then try=2; say "           Lost the phone for a moment."; wait_for_phone; continue; fi
                why="the connection to the phone kept dropping. Try another cable." ;;
            *) why="the phone said: $(printf '%s' "$out" | grep -v 'Performing' | tail -1)" ;;
        esac
        say "  [FAILED] $name: $why"; bad=$((bad + 1)); return 1
    done
}

# ---------------------------------------------------------------- start
say "X320 STARTER KIT"
say "Puts Launchpad and the other apps on a Sonim XP3+ 5G (X320)."
[ -f "$LIST" ] || stop "Part of the kit is missing. Unzip the whole kit first, then run it from there."
found=no
for f in "$APPS"/*.apk; do [ -f "$f" ] && found=yes; done
[ $found = yes ] || stop "There are no apps in the apps folder. Unzip the whole kit first, then run it from there."
find_adb || fetch_adb
log "adb: $ADB"
phone start-server >> "$LOG"
wait_for_phone

model=$(sh_ getprop ro.product.model); maker=$(sh_ getprop ro.product.manufacturer)
sdk=$(sh_ getprop ro.build.version.sdk); android=$(sh_ getprop ro.build.version.release)
say "Connected: $maker $model, Android $android"
case "$sdk" in ''|*[!0-9]*) stop "The phone isn't answering properly. Restart it and run this again." ;; esac
[ "$sdk" -ge 26 ] || stop "These apps need Android 8 or newer."
case "$maker $model" in
    *[Ss][Oo][Nn][Ii][Mm]*|*X320*) ;;
    *) say ""; say "This doesn't look like a Sonim phone. The kit replaces the home screen, so be sure it's the right one."
       printf 'Type Y to go ahead, or press Enter to stop: '; read -r a || a=
       case "$a" in [Yy]*) ;; *) stop "Not the right phone." ;; esac ;;
esac

# What to install: every app on the list that has a file, then any extra .apk files
: > "$TMP/plan"; : > "$TMP/known"; : > "$TMP/fresh"; : > "$TMP/older"
TAB=$(printf '\t')
tr -d '\r' < "$LIST" | grep -v '^#' | grep '|' > "$TMP/list"
while IFS='|' read -r name prefix pkg perms <&3; do
    set --
    for f in "$APPS/$prefix"*.apk; do
        [ -f "$f" ] || continue
        rest=$(basename "$f"); rest=${rest#"$prefix"}
        case "$rest" in .apk|-[0-9]*|-v[0-9]*|" ("*|_*) set -- "$@" "$f"; printf '%s\n' "$f" >> "$TMP/known" ;; esac
    done
    [ $# -gt 0 ] || continue
    file=$(newest "$@")
    printf '%s\t%s\t%s\n' "$name" "$file" "$pkg" >> "$TMP/plan"
    dest=fresh; on_phone "$pkg" && dest=older
    [ "$pkg" = $LP ] && printf 'home\t%s\nnotes\t%s\n' "$name" "$name" >> "$TMP/$dest"
    for p in $(printf '%s' "$perms" | tr ',' ' '); do printf '%s:%s\t%s\n' "$pkg" "$p" "$name" >> "$TMP/$dest"; done
done 3< "$TMP/list"
for f in "$APPS"/*.apk; do
    grep -qxF "$f" "$TMP/known" || printf '%s\t%s\t\n' "$(basename "$f" .apk)" "$f" >> "$TMP/plan"
done

# Android 12 and older has no such permission to turn on
if [ "$sdk" -lt 33 ]; then for l in fresh older; do grep -vE ':(POST_NOTIFICATIONS|READ_MEDIA_)' "$TMP/$l" > "$TMP/x"; mv "$TMP/x" "$TMP/$l"; done; fi
: > "$TMP/off"
while IFS=$TAB read -r key name <&3; do is_on "$key" || printf '%s\t%s\n' "$key" "$name" >> "$TMP/off"; done 3< "$TMP/older"

say ""
say "I will install or update: $(cut -f1 "$TMP/plan" | tr '\n' ',' | sed 's/,$//; s/,/, /g')."
say "Apps already on the phone keep everything saved in them."
if [ -s "$TMP/fresh" ]; then
    say ""
    say "I will also turn these on:"
    while IFS=$TAB read -r key name <&3; do say "  - $(describe "$key" "$name")"; done 3< "$TMP/fresh"
fi
say ""
say "Camera, microphone, contacts and anything else: each app asks you itself, when it needs it."
yes_default "Press Enter to start, or type N to stop: " || stop "You chose to stop."
cp "$TMP/fresh" "$TMP/todo"
if [ -s "$TMP/off" ]; then
    say ""
    say "These apps were already on the phone, but these settings are off:"
    while IFS=$TAB read -r key name <&3; do say "  - $(describe "$key" "$name")"; done 3< "$TMP/off"
    if yes_default "Press Enter to turn them on, or type N to leave them off: "; then cat "$TMP/off" >> "$TMP/todo"; fi
fi

say ""
say "Installing. Keep the phone plugged in."
while IFS=$TAB read -r name file pkg <&3; do install "$name" "$file" "$pkg"; done 3< "$TMP/plan"

if [ -s "$TMP/todo" ]; then
    say ""
    say "Settings"
    while IFS=$TAB read -r key name <&3; do
        what=$(describe "$key" "$name")
        case "$key" in home|notes) p=$LP ;; *) p=${key%%:*} ;; esac
        if ! on_phone "$p"; then say "  [skipped] $what (the app isn't on the phone)"
        elif turn_on "$key"; then say "  [ok]     $what"
        else
            bad=$((bad + 1))
            case "$key" in
                home|notes) say "  [FAILED] $what. Do it on the phone: open Launchpad, hold #, then pick \"Default home app\" or \"Notification access\"." ;;
                *)          say "  [FAILED] $what. The app will ask when you open it." ;;
            esac
        fi
    done 3< "$TMP/todo"
fi
if is_on home; then sh_ am start -a android.intent.action.MAIN -c android.intent.category.HOME >> "$LOG"; fi

say ""
if [ $bad -eq 0 ]; then say "ALL DONE. $good installed or updated, $((same + newer)) already up to date."
else say "FINISHED WITH $bad PROBLEM(S), marked FAILED above. The rest worked. Fix them and run this again: it skips what is done."; say "Details: $LOG"; fi
if [ -s "$TMP/fresh" ]; then say "On the phone, Launchpad's Welcome screen takes you through the rest."; fi
say "Then turn USB debugging off again (Settings, System, Developer options)."
if [ $bad -eq 0 ]; then finish 0; else finish 1; fi
