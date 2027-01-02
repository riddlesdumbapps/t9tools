#!/usr/bin/env python3
"""Writes ../updates.txt, the list the T9Tools app reads, from what is published on GitHub.

Our own apps: every .apk in the releases of the repositories below. The newest version code of each app wins.
Pre-releases are betas: they go into ../betas.txt, which the app only reads for people who turned betas on.
What's new comes from the release's text, from a line like "- To-Do 1.8: lists can have colours".
Other makers' apps: the newest version tag on their own page that has the file.

Needs aapt and apksigner (from the Android SDK's build-tools, or apt), and GITHUB_TOKEN or the gh tool for the releases.
What it has already looked at is kept in seen.json, so only new files are downloaded.
"""
import datetime, glob, hashlib, json, os, re, shutil, subprocess, sys, tempfile, urllib.error, urllib.request

HERE = os.path.dirname(os.path.abspath(__file__)); OUT = os.path.join(HERE, "..", "updates.txt"); BETAS = os.path.join(HERE, "..", "betas.txt"); SEEN = os.path.join(HERE, "seen.json")
OURS = ["riddlesdumbapps/t9tools", "riddlesdumbapps/riddlesdumbapps"]
# The order here is the order in the app. An app of ours that isn't here yet still gets in, at the end, under its own name.
APPS = {
    "com.t9tools.updater": ("T9Tools", "Keeps the T9Tools apps up to date"),
    "com.t9tools.launchpad": ("Launchpad", "Home screen made for keypad phones"),
    "com.t9tools.pigeon": ("Pigeon", "Signal messages and calls with keys only"),
    "com.t9tools.sidekick": ("Sidekick", "Ask out loud, hear a short answer"),
    "com.t9tools.tapedeck": ("Tapedeck", "Music player with cassettes"),
    "com.t9tools.podbooth": ("Podbooth", "Podcasts in a cozy recording booth"),
    "com.t9tools.atlas": ("Atlas", "Offline maps and directions"),
    "com.t9tools.todo": ("To-Do", "Lists with reminders"),
    "com.t9tools.nutrition": ("Nutrition Buddy", "Food log, barcodes, fasting and keto"),
    "com.t9tools.weighin": ("Weigh-In", "Daily weight, trend chart and goal"),
    "com.t9tools.pocketbook": ("Pocketbook", "Spending, budgets and receipts"),
    "ca.riddlesdumbapps.dumbdigger": ("Dumb Mining", "Dig deep and haul the ore home"),
    "ca.riddlesdumbapps.dumbsnake": ("Dumb Snake", "Eat apples, mind your tail"),
    "ca.riddlesdumbapps.dumbbricks": ("Dumb Bricks", "Break every brick in 20 levels"),
}
# What there is to set up after installing one of ours for the first time.
TIPS = {
    "com.t9tools.launchpad": "Launchpad can be your home screen and show your notifications. Open it, and it helps you turn that on.",
}
OTHERS = [
    dict(pkg="io.github.sspanak.tt9", name="TT9 keyboard", about="Predictive T9 typing with the number keys", by="Dimo Karaivanov", repo="sspanak/tt9", file="tt9-v%s.apk",
         tip="Open TT9, turn it on as a keyboard and choose it. Then load your language there; it downloads once."),
    dict(pkg="org.schabi.parakeetype", name="Parakeetype", about="Voice typing that stays on the phone", by="Christian Schabesberger", repo="theScrabi/Parakeetype", file="parakeetype.apk",
         tip="Open Parakeetype and follow its three steps. It needs a voice model of about 630 MB, so use Wi-Fi."),
    # the file's name has the version code in it, which is in the source
    dict(pkg="at.bitfire.davdroid", name="DAVx5", about="Syncs your calendar and contacts", by="bitfire web engineering", repo="bitfireAT/davx5-ose", tag="v%s-ose", file="davx5-{code}-%s-ose-release.apk",
         code=("build-logic/src/main/kotlin/davx5/buildlogic/AppVersion.kt", r"CODE: Int = (\d+)"), tip="Open DAVx5 and add your calendar account. Your events then show up in the phone's own Calendar."),
    # only this version: the newer ones are for televisions
    dict(pkg="com.android.cts.io.github.virresh.matvt", name="MATVT", about="A mouse pointer moved with the arrows", by="Viresh Gupta", repo="virresh/matvt", tag="phone-v1.03", only="1.0.3", file="matvt-v%s-phone-app-release.apk",
         tip="Open MATVT and choose Setup permissions. Its page here shows each step, with both volume buttons as the shortcut."),
]

def trust():
    """The makers' keys, read from Trust.java so there is only one copy."""
    t = open(os.path.join(HERE, "core/com/t9tools/updater/Trust.java")).read(); t9 = re.search(r'T9 = "([0-9a-f]{64})"', t).group(1)
    return [(p, t9 if k == "T9" else k.strip('"')) for p, k in re.findall(r'\{"([\w.]+)", ("[0-9a-f]{64}"|T9),', t)]
def key(pkg):
    for p, k in TRUST:
        if pkg == p or p.endswith(".") and pkg.startswith(p): return k
TRUST = trust()

def tool(name):
    c = shutil.which(name) or next(iter(sorted(glob.glob(os.path.join(os.environ.get("ANDROID_HOME", "/opt/android"), "build-tools", "*", name)), reverse=True)), None)
    return c or sys.exit(name + " is missing")
def api(path):
    if not os.environ.get("GITHUB_TOKEN"): return json.loads(subprocess.check_output(["gh", "api", path]))
    return json.load(urllib.request.urlopen(urllib.request.Request("https://api.github.com/" + path, headers={"Authorization": "Bearer " + os.environ["GITHUB_TOKEN"], "User-Agent": "t9tools"}), timeout=60))

def look(url, digest=None):
    """What is inside the APK at this address."""
    s = seen.get(url)
    if s and (not digest or s["sha256"] == digest): return s
    print("looking at", url)
    with tempfile.NamedTemporaryFile(suffix=".apk") as f:
        with urllib.request.urlopen(urllib.request.Request(url, headers={"User-Agent": "t9tools"}), timeout=120) as r: shutil.copyfileobj(r, f)
        f.flush(); b = subprocess.run([tool("aapt"), "dump", "badging", f.name], capture_output=True, text=True).stdout
        m = re.search(r"package: name='([^']+)' versionCode='(\d+)' versionName='([^']*)'", b); sdk = re.search(r"sdkVersion:'(\d+)'", b); abi = re.search(r"^native-code:(.*)", b, re.M)
        # checked the way the phone does it, as Android 14
        v = subprocess.run([tool("apksigner"), "verify", "--min-sdk-version", "34", "--print-certs", f.name], capture_output=True, text=True); certs = re.findall(r"certificate SHA-256 digest: ([0-9a-f]{64})", v.stdout)
        if not m or v.returncode or len(set(certs)) != 1: raise SystemExit("not a sound, signed APK: " + url)
        h = hashlib.sha256(); f.seek(0)
        for c in iter(lambda: f.read(1 << 20), b""): h.update(c)
        s = dict(pkg=m[1], code=int(m[2]), own=m[3], sdk=int(sdk[1]) if sdk else 1, abi=" ".join(re.findall(r"'([^']+)'", abi[1])) if abi else "", size=f.tell(), sha256=h.hexdigest(), cert=certs[0])
    if digest and s["sha256"] != digest: raise SystemExit("GitHub says it has another file at " + url)
    if key(s["pkg"]) != s["cert"]: raise SystemExit("WRONG KEY: %s (%s) is signed with %s. Phones would refuse it." % (url, s["pkg"], s["cert"]))
    seen[url] = s; return s

def news(body, name):
    """The words after "- To-Do 1.8: " or inside "- To-Do 1.8 (...)"; lines starting with two spaces and a dash under it count too."""
    out, on = [], False
    for l in (body or "").replace("\r", "").split("\n"):
        m = re.match(r"[-*]\s+\**" + re.escape(name) + r"\**\s+v?[\d.]+\**\s*[:,(-]?\s*(.*)$", l)
        if m: on = True; l = m[1].strip(); l = l[:-1] if l.endswith(")") and "(" not in l else l
        elif on and re.match(r"\s+[-*]\s+", l): l = re.sub(r"^\s+[-*]\s+", "", l)
        else: on = False; continue
        l = re.sub(r"\[([^]]*)\]\([^)]*\)|[*`]", lambda q: q[1] or "", l).strip()
        if l: out.append(l[0].upper() + l[1:])
    return out

def ours():
    """Our apps and our betas, as two lists."""
    found, early = {}, {}
    for repo in OURS:
        for r in api("repos/%s/releases?per_page=100" % repo):
            if r["draft"]: continue
            for a in r["assets"]:
                if not a["name"].endswith(".apk") or a["state"] != "uploaded": continue
                s = look(a["browser_download_url"], (a.get("digest") or "").replace("sha256:", "") or None); v = re.search(r"-v?(\d[\w.]*)\.apk$", a["name"]); v = v[1] if v else s["own"]
                (early if r["prerelease"] else found).setdefault(s["pkg"], []).append((s["code"], r["published_at"][:10], v, a["browser_download_url"], r["body"], s))
    newest = {p: max(x[0] for x in vs) for p, vs in found.items()}; early = {p: vs + found.get(p, []) for p, vs in early.items() if max(x[0] for x in vs) > newest.get(p, 0)}      # a beta is over once a finished version has caught up
    return list(entries(found)), list(entries(early))
def entries(found):
    for pkg in [p for p in APPS if p in found] + sorted(p for p in found if p not in APPS):
        vs = sorted(found[pkg], key=lambda x: (x[0], x[1])); code, date, v, url, body, s = vs[-1]; name, about = APPS.get(pkg) or (re.sub(r"-v?\d.*", "", url.split("/")[-1]).replace("-", " "), "")
        yield dict(s, name=name, about=about, tip=TIPS.get(pkg, ""), version=v, url=url, date=date, new=news(body, name), was={c: w for c, _, w, *_ in vs if c < code})
def others():
    for o in OTHERS:
        tag = o.get("tag", "v%s"); tags = [o["only"]] if "only" in o else re.findall(r"refs/tags/" + re.escape(tag).replace("%s", r"(\d+(?:\.\d+)*)") + "$", subprocess.check_output(["git", "ls-remote", "--tags", "https://github.com/" + o["repo"]], text=True), re.M)
        for v in sorted(set(tags), key=lambda t: [int(x) for x in t.split(".")], reverse=True)[:3]:
            t = tag % v if "%s" in tag else tag; f = o["file"] % v if "%s" in o["file"] else o["file"]
            try:
                if "code" in o: f = f.replace("{code}", re.search(o["code"][1], urllib.request.urlopen("https://raw.githubusercontent.com/%s/%s/%s" % (o["repo"], t, o["code"][0]), timeout=60).read().decode())[1])
                url = "https://github.com/%s/releases/download/%s/%s" % (o["repo"], t, f); s = look(url)
            except urllib.error.HTTPError as e:
                if e.code == 404: continue       # tagged, but not out yet
                raise
            if s["pkg"] != o["pkg"]: raise SystemExit("unexpected app at " + url)
            yield dict(s, **{k: o[k] for k in ("name", "about", "by", "tip")}, version=v, url=url, date="", new=[], was={}); break
        else:      # their page looks different now: keep offering the newest one we know
            old = [(s["code"], u) for u, s in seen.items() if s["pkg"] == o["pkg"]]
            if old: u = max(old)[1]; print("NOTHING NEW FOUND for", o["name"]); yield dict(seen[u], **{k: o[k] for k in ("name", "about", "by", "tip")}, version=re.sub(r"[^\d.].*", "", seen[u]["own"]), url=u, date="", new=[], was={})

def store():
    """What the store shows of each app, from store/*.txt: the same words the app reads, and pictures that must be there."""
    out = {}
    for f in sorted(glob.glob(os.path.join(HERE, "store", "*.txt"))):
        ls = [l.rstrip() for l in open(f, encoding="utf-8") if l.strip() and not l.startswith("#")]; out[ls[0].split(" ", 1)[1]] = ls[1:]
        for l in ls:
            k, _, v = l.partition(" ")
            if k not in "app tag colors game icon line intro pic feat note".split(): raise SystemExit("%s: what is '%s'?" % (f, k))
            if k in ("icon", "pic"):
                n = v.split(" ")[0]; b = open(os.path.join(HERE, "store", n), "rb").read()
                if not re.fullmatch(r"[a-z0-9-]{1,60}-[0-9a-f]{8}\.webp", n) or hashlib.sha256(b).hexdigest()[:8] != n[-13:-5]: raise SystemExit("%s should have its checksum in its name: run store/name.py" % n)
    return out

def main():
    global seen
    seen = json.load(open(SEEN)) if os.path.exists(SEEN) else {}
    STORE = store(); apps, betas = ours()
    write(OUT, "The newest version of every app, for the T9Tools app.", apps + list(others()), STORE)
    write(BETAS, "Betas, for people who turned them on in the T9Tools app.", betas, STORE); json.dump(seen, open(SEEN, "w"), indent=1, sort_keys=True)
def write(out, what, apps, STORE):
    L = ["t9tools 1", "# " + what + " Written by updater/make-updates.py; don't edit it by hand."]
    for e in apps:
        L += ["", "app " + e["pkg"], "name " + e["name"], "version " + e["version"], "code %d" % e["code"], "sdk %d" % e["sdk"]] + (["abi " + e["abi"]] if e["abi"] else []) + ["size %d" % e["size"], "sha256 " + e["sha256"], "url " + e["url"]]
        for k in ("date", "about", "by", "tip"):
            if e.get(k): L.append(k + " " + e[k])
        L += STORE.get(e["pkg"], [])
        L += ["new " + n for n in e["new"]] + ["was %d %s" % w for w in sorted(e["was"].items())]
    t = "\n".join(L + ["", "end", ""]); old = open(out).read() if os.path.exists(out) else ""
    open(out, "w").write(t); print(os.path.basename(out), "is the same" if t == old else "changed", "-", t.count("\napp "), "apps")
if __name__ == "__main__": main()
