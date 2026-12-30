# X320 Starter Kit for Windows. Works with the Windows PowerShell 5.1 that comes with Windows 10 and 11.
# It never uninstalls anything and never clears an app's data.

$ErrorActionPreference = 'Continue'
$ProgressPreference = 'SilentlyContinue'
$Kit  = Split-Path -Parent $MyInvocation.MyCommand.Path
$Root = Split-Path -Parent $Kit
$Apps = Join-Path $Root 'apps'
$List = Join-Path $Kit 'apps.txt'
$LP = 'com.t9tools.launchpad'
$Poll = 2; if ($env:X320_POLL) { $Poll = [double]$env:X320_POLL }
$Tries = 300; if ($env:X320_TRIES) { $Tries = [int]$env:X320_TRIES }
$Data = $env:X320_DATA
if (-not $Data) { $Data = Join-Path $env:LOCALAPPDATA 'X320StarterKit' }
New-Item -ItemType Directory -Force -Path $Data | Out-Null
$Log = Join-Path $Data 'setup-log.txt'
Set-Content -LiteralPath $Log -Value '' -Encoding ASCII
$script:Adb = $null; $script:Ours = $false
$script:Good = 0; $script:Same = 0; $script:Newer = 0; $script:Bad = 0

function Say($t) { Write-Host $t; Add-Content -LiteralPath $Log -Value $t }
function Log($t) { Add-Content -LiteralPath $Log -Value "   > $t" }
function Finish($code) {
    if ($script:Ours) { $null = Adb kill-server }
    Write-Host ''
    $null = Read-Host 'Press Enter to close'
    exit $code
}
function Stop-Kit($why) {
    Say ''; Say "STOPPED: $why"
    Say 'Nothing on the phone was removed. It is safe to run this again.'
    Say "Details: $Log"
    Finish 1
}
function Yes($q) { return ((Read-Host $q) -notmatch '^\s*[Nn]') }

# --- the phone tools (adb) from Google
# Gives back plain text lines. $null is piped in so adb never reads our keyboard input.
function Adb {
    $lines = @($null | & $script:Adb @args 2>&1 | ForEach-Object { "$_".TrimEnd("`r") })
    return ($lines -join "`n")
}
function Test-Adb($path) {
    if (-not $path -or -not (Test-Path -LiteralPath $path)) { return $false }
    try { $v = $null | & $path version 2>&1 | Out-String } catch { return $false }
    return ($v -match 'Android Debug Bridge')
}
function Find-Adb {
    $inPath = Get-Command adb -CommandType Application -ErrorAction SilentlyContinue | Select-Object -First 1
    $places = @($env:X320_ADB, "$Root\platform-tools\adb.exe", "$Data\platform-tools\adb.exe")
    if ($inPath) { $places += $inPath.Path }
    if ($env:LOCALAPPDATA) { $places += "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" }
    foreach ($p in $places) {
        if (Test-Adb $p) {
            $script:Adb = $p
            $script:Ours = $p.StartsWith($Data) -or $p.StartsWith($Root)
            return $true
        }
    }
    return $false
}
function Get-Tools {
    Say ''
    Say "This computer needs Google's free phone tools (under 20 MB, downloaded once)."
    Say 'They come straight from Google, under its terms: https://developer.android.com/studio/terms'
    if (-not (Yes 'Press Enter to accept and download, or type N to stop')) { Stop-Kit 'The phone tools were not downloaded.' }
    Say 'Downloading...'
    $zip = Join-Path $Data 'tools.zip'
    try {
        [Net.ServicePointManager]::SecurityProtocol = [Net.ServicePointManager]::SecurityProtocol -bor [Net.SecurityProtocolType]::Tls12
        Invoke-WebRequest -UseBasicParsing -Uri 'https://dl.google.com/android/repository/platform-tools-latest-windows.zip' -OutFile $zip -ErrorAction Stop
    } catch { Log $_; Stop-Kit 'The download failed. Check the internet connection and run this again.' }
    try { Expand-Archive -LiteralPath $zip -DestinationPath $Data -Force -ErrorAction Stop }
    catch { Log $_; Stop-Kit 'The download could not be unpacked. Run this again.' }
    Remove-Item -LiteralPath $zip -ErrorAction SilentlyContinue
    if (-not (Find-Adb)) { Stop-Kit "Google's phone tools would not start on this computer." }
}
function Start-Server {
    # Started on its own: reading its output would wait for ever on the part that stays running.
    $o = @{ FilePath = $script:Adb; ArgumentList = 'start-server'; PassThru = $true }
    if ($env:OS -eq 'Windows_NT') { $o.WindowStyle = 'Hidden' }
    try { $p = Start-Process @o; $null = $p.WaitForExit(30000) } catch { Log $_ }
}

# --- finding the phone
function Show-Trouble {
    Say ''
    Say 'Still looking. Things to check:'
    Say '  1. The cable: many only charge. Try another one, or another USB port.'
    Say '  2. On the phone, USB debugging is on (see START HERE).'
    Say '  3. The phone is open, awake and unlocked. Unplug it and plug it back in.'
    Say '  4. If it asks what USB is for, choose File transfer.'
    Say '  5. Windows may need a driver. Open Settings, Windows Update, Advanced options, Optional updates,'
    Say '     and install anything there about Android, ADB or Sonim. Then plug the phone in again.'
}
function Wait-Phone {
    $env:ANDROID_SERIAL = $null
    $last = ''; $n = 0
    Say ''
    Say 'Looking for the phone...'
    while ($true) {
        $found = @((Adb devices) -split "`n" | Where-Object { $_ -match "`t" })
        if ($found.Count -eq 0) { $state = 'none' }
        elseif ($found.Count -gt 1) { $state = 'many' }
        else { $state = ($found[0] -split "`t")[1] }
        if ($state -ne $last) {
            Log "phone: $state"
            switch -Regex ($state) {
                '^device$'       { $env:ANDROID_SERIAL = ($found[0] -split "`t")[0]; return }
                '^none$'         { Say 'Plug the phone into this computer with a USB cable.'; break }
                '^many$'         { Say 'More than one phone is connected. Unplug the others, so only the Sonim is left.'; break }
                '^unauthorized$' {
                    Say 'Found it. Now look at the phone: it asks "Allow USB debugging?"'
                    Say 'Use the arrows to tick "Always allow", then move to Allow and press OK.'
                    Say '(No question on the screen? Unplug the phone and plug it back in.)'; break }
                '^(offline|connecting|authorizing)$' { Say 'Found the phone. Waiting for it to answer...'; break }
                default          { Say "The phone is in an unusual mode ($state). Restart it and plug it back in." }
            }
            $last = $state
        }
        $n++
        if ($n -eq 15) { Show-Trouble }
        if ($n -ge $Tries) { Stop-Kit "The phone wasn't found." }
        Start-Sleep -Milliseconds ([int]($Poll * 1000))
    }
}

# --- questions we ask the phone
function On-Phone($pkg) { return (((Adb shell pm list packages $pkg) -split "`n") -contains "package:$pkg") }
# Is this exact file what the phone has? Some apps don't carry the version in their file name.
function Same-File($pkg, $file) {
    if ((Adb shell pm path $pkg) -notmatch '(?m)^package:(\S+)') { return $false }
    if ((Adb shell sha256sum $Matches[1]) -match '^([0-9a-f]{64})\b') {
        return ($Matches[1] -eq (Get-FileHash -LiteralPath $file.FullName -Algorithm SHA256).Hash)
    }
    return ((Version-Of $pkg) -eq (File-Version $file))    # couldn't be read: go by the version
}
function Version-Of($pkg) {
    if ((Adb shell dumpsys package $pkg) -match '(?m)^\s*versionName=(.*)$') { return $Matches[1].Trim() }
    return ''
}
function Is-On($key) {
    if ($key -eq 'home')  { return ((Adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME) -match "(?m)^$([regex]::Escape($LP))/") }
    if ($key -eq 'notes') { return (Adb shell settings get secure enabled_notification_listeners).Contains("$LP/") }
    $pkg, $perm = $key -split ':'
    return (Adb shell dumpsys package $pkg).Contains("android.permission.${perm}: granted=true")
}
function Turn-On($key) {
    if ($key -eq 'home')      { Log (Adb shell cmd package set-home-activity --user 0 "$LP/.HomeActivity") }
    elseif ($key -eq 'notes') { Log (Adb shell cmd notification allow_listener "$LP/$LP.NoteService") }
    else { $pkg, $perm = $key -split ':'; Log (Adb shell pm grant $pkg "android.permission.$perm") }
    return (Is-On $key)
}
function Describe($s) {
    switch -Wildcard ($s.Key) {
        'home'                 { return 'Launchpad as the home screen' }
        'notes'                { return 'Launchpad: notification access, so it can show and clear notifications' }
        'com.t9tools.pigeon:POST_NOTIFICATIONS' { return "$($s.Name): allowed to show new messages" }
        '*:POST_NOTIFICATIONS' { return "$($s.Name): allowed to show reminders" }
        '*:READ_MEDIA_AUDIO'   { return "$($s.Name): allowed to read your music" }
        '*:READ_MEDIA_IMAGES'  { return "$($s.Name): allowed to read pictures, for album covers" }
    }
    return "$($s.Name): $(($s.Key -split ':')[1])"
}

# --- installing
function File-Version($file) {
    if ($file.Name -match '-v?([0-9][0-9.]*).*\.apk$') { return $Matches[1].TrimEnd('.') }
    return ''
}
function Sort-Number($file) {
    $p = @((File-Version $file) -split '\.') + @('0', '0', '0', '0')
    return (($p[0..3] | ForEach-Object { "$_".PadLeft(8, '0') }) -join '.')
}
function Install-App($app) {
    $name = $app.Name; $v = File-Version $app.File; $had = $false
    if ($app.Pkg -and (On-Phone $app.Pkg)) {
        $had = $true
        if (Same-File $app.Pkg $app.File) { Say ("  [ok]     $name $v".TrimEnd() + ' is already on the phone'); $script:Same++; return }
    }
    if ($app.File.Length -gt 21000000) { Say "           $name is bigger, this can take a minute..." }
    for ($try = 1; ; $try++) {
        $out = Adb install -r $app.File.FullName
        Log $out
        if ($out -match 'Success') {
            $new = $v; if (-not $new) { $new = 'the new version' }
            if ($had) { Say "  [ok]     $name updated to $new" }
            else { Say ("  [ok]     $name $v".TrimEnd() + ' installed') }
            $script:Good++; return
        }
        if ($out -match 'VERSION_DOWNGRADE') {
            Say "  [ok]     ${name}: the phone already has a newer version, so I kept that one"
            $script:Newer++; return
        }
        if ($out -match 'UPDATE_INCOMPATIBLE|INCONSISTENT_CERTIFICATES|signatures do not match') {
            $why = 'the copy on the phone was signed with a different key. I left it alone. Uninstalling it by hand first would work, but erases what is saved in it.'
        } elseif ($out -match 'INSUFFICIENT_STORAGE') { $why = 'the phone is out of space. Free some up and run this again.'
        } elseif ($out -match 'USER_RESTRICTED|VERIFICATION_FAILURE') { $why = "the phone refused it. Look for a question on the phone's screen, then run this again."
        } elseif ($out -match 'INVALID_APK|NOT_APK|PARSE_FAILED|NO_CERTIFICATES') { $why = 'the file is damaged. Copy it into the apps folder again.'
        } elseif ($out -match 'OLDER_SDK|NO_MATCHING_ABIS') { $why = "this app doesn't support this phone."
        } elseif ($out -match 'not found|no devices|offline|closed|protocol fault|unauthorized|cannot connect|EOF|reset') {
            if ($try -eq 1) { Say '           Lost the phone for a moment.'; Wait-Phone; continue }
            $why = 'the connection to the phone kept dropping. Try another cable.'
        } else { $why = 'the phone said: ' + (@($out -split "`n" | Where-Object { $_ -and $_ -notmatch 'Performing' }) | Select-Object -Last 1) }
        Say "  [FAILED] ${name}: $why"; $script:Bad++; return
    }
}

# ---------------------------------------------------------------- start
Say 'X320 STARTER KIT'
Say 'Puts Launchpad and the other apps on a Sonim XP3+ 5G (X320).'
if (-not (Test-Path -LiteralPath $List)) { Stop-Kit 'Part of the kit is missing. Unzip the whole kit first, then run it from there.' }
$files = @(Get-ChildItem -LiteralPath $Apps -ErrorAction SilentlyContinue | Where-Object { $_.Extension -eq '.apk' })
if ($files.Count -eq 0) { Stop-Kit 'There are no apps in the apps folder. Unzip the whole kit first, then run it from there.' }
if (-not (Find-Adb)) { Get-Tools }
Log "adb: $($script:Adb)"
Start-Server
Wait-Phone

$model = Adb shell getprop ro.product.model; $maker = Adb shell getprop ro.product.manufacturer
$sdk = Adb shell getprop ro.build.version.sdk; $android = Adb shell getprop ro.build.version.release
Say "Connected: $maker $model, Android $android"
if ($sdk -notmatch '^\d+$') { Stop-Kit "The phone isn't answering properly. Restart it and run this again." }
if ([int]$sdk -lt 26) { Stop-Kit 'These apps need Android 8 or newer.' }
if ("$maker $model" -notmatch 'Sonim|X320') {
    Say ''; Say "This doesn't look like a Sonim phone. The kit replaces the home screen, so be sure it's the right one."
    if ((Read-Host 'Type Y to go ahead, or press Enter to stop') -notmatch '^\s*[Yy]') { Stop-Kit 'Not the right phone.' }
}

# What to install: every app on the list that has a file, then any extra .apk files
$plan = @(); $known = @(); $fresh = @(); $older = @()
foreach ($line in Get-Content -LiteralPath $List) {
    if ($line -match '^#' -or $line -notmatch '\|') { continue }
    $name, $prefix, $pkg, $perms = $line.Trim() -split '\|'
    $mine = @($files | Where-Object { $_.Name -match ('^' + [regex]::Escape($prefix) + '(\.apk|-v?[0-9].*| \(.*|_.*)$') })
    if ($mine.Count -eq 0) { continue }
    $known += @($mine | ForEach-Object { $_.Name })
    $file = $mine | Sort-Object { Sort-Number $_ } | Select-Object -Last 1
    $plan += [pscustomobject]@{ Name = $name; File = $file; Pkg = $pkg }
    $needs = @()
    if ($pkg -eq $LP) { $needs += 'home', 'notes' }
    # Android 12 and older has no such permissions to turn on
    if ([int]$sdk -ge 33) { foreach ($p in @("$perms" -split ',' | Where-Object { $_ })) { $needs += "${pkg}:$p" } }
    $needs = @($needs | ForEach-Object { [pscustomobject]@{ Key = $_; Name = $name; Pkg = $pkg } })
    if (On-Phone $pkg) { $older += $needs } else { $fresh += $needs }
}
foreach ($f in $files) { if ($known -notcontains $f.Name) { $plan += [pscustomobject]@{ Name = $f.BaseName; File = $f; Pkg = '' } } }
$off = @($older | Where-Object { -not (Is-On $_.Key) })

Say ''
Say ('I will install or update: ' + (@($plan | ForEach-Object { $_.Name }) -join ', ') + '.')
Say 'Apps already on the phone keep everything saved in them.'
if ($fresh.Count) {
    Say ''
    Say 'I will also turn these on:'
    foreach ($s in $fresh) { Say "  - $(Describe $s)" }
}
Say ''
Say 'Camera, microphone, contacts and anything else: each app asks you itself, when it needs it.'
if (-not (Yes 'Press Enter to start, or type N to stop')) { Stop-Kit 'You chose to stop.' }
$todo = $fresh
if ($off.Count) {
    Say ''
    Say 'These apps were already on the phone, but these settings are off:'
    foreach ($s in $off) { Say "  - $(Describe $s)" }
    if (Yes 'Press Enter to turn them on, or type N to leave them off') { $todo += $off }
}

Say ''
Say 'Installing. Keep the phone plugged in.'
foreach ($app in $plan) { Install-App $app }

if ($todo.Count) {
    Say ''
    Say 'Settings'
    foreach ($s in $todo) {
        $what = Describe $s
        if (-not (On-Phone $s.Pkg)) { Say "  [skipped] $what (the app isn't on the phone)" }
        elseif (Turn-On $s.Key) { Say "  [ok]     $what" }
        else {
            $script:Bad++
            if ($s.Key -eq 'home' -or $s.Key -eq 'notes') { Say "  [FAILED] $what. Do it on the phone: open Launchpad, hold #, then pick `"Default home app`" or `"Notification access`"." }
            else { Say "  [FAILED] $what. The app will ask when you open it." }
        }
    }
}
if (Is-On 'home') { Log (Adb shell am start -a android.intent.action.MAIN -c android.intent.category.HOME) }

Say ''
if ($script:Bad -eq 0) { Say "ALL DONE. $($script:Good) installed or updated, $($script:Same + $script:Newer) already up to date." }
else {
    Say "FINISHED WITH $($script:Bad) PROBLEM(S), marked FAILED above. The rest worked. Fix them and run this again: it skips what is done."
    Say "Details: $Log"
}
if ($fresh.Count) { Say "On the phone, Launchpad's Welcome screen takes you through the rest." }
Say 'Then turn USB debugging off again (Settings, System, Developer options).'
if ($script:Bad -eq 0) { Finish 0 } else { Finish 1 }
