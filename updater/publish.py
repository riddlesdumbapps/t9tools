#!/usr/bin/env python3
"""Publishes a release through GitHub, without the website. It is public at once, so only run `send` when the owner has said yes to this release.

  publish.py send [--beta] <tag> <title> <notes.md> <file.apk>...   checks the files and sends them on a branch named publish/<tag>; .github/workflows/publish.yml does the rest
  publish.py check                                         checks what is in publish/ (the workflow runs this)

A file over 90 MB travels in parts, as Git on GitHub takes at most 100 MB, and the workflow puts it together again. The app's source should be on main already. Needs aapt and apksigner.
"""
import glob, importlib.util, os, re, shutil, subprocess, sys, tempfile
HERE = os.path.dirname(os.path.abspath(__file__)); ROOT = os.path.dirname(HERE)
m = importlib.util.spec_from_file_location("updates", os.path.join(HERE, "make-updates.py")); U = importlib.util.module_from_spec(m); m.loader.exec_module(U); U.seen = {}

def check(notes, files, beta):
    """Stops when a phone would refuse a file or the T9Tools app wouldn't offer it."""
    text = open(notes, encoding="utf-8").read(); now = {}; pkg = None
    for n in ("updates.txt", "betas.txt") if beta else ("updates.txt",):      # a finished version may be the very file that was the beta
        for l in open(os.path.join(ROOT, n), encoding="utf-8"):
            k, _, v = l.strip().partition(" ")
            if k == "app": pkg = v
            elif k == "code": now[pkg] = max(int(v), now.get(pkg, 0))
    if not files: sys.exit("no APK")
    for f in files:
        n = os.path.basename(f); v = re.fullmatch(r"[A-Za-z0-9-]+?-v?(\d[\w.]*)\.apk", n) or sys.exit("name it like To-Do-1.8.apk: " + n); s = U.look("file://" + os.path.abspath(f))      # also checks the signature and the key
        if s["size"] >= 400 << 20: sys.exit(n + " is too big: the T9Tools app takes files under 400 MB")
        if s["code"] <= now.get(s["pkg"], 0): sys.exit("%s has version code %d, and %d is already out" % (n, s["code"], now[s["pkg"]]))
        if s["own"] != v[1] and s["pkg"] != "com.t9tools.pigeon": sys.exit("%s says inside that it is %s" % (n, s["own"]))     # Pigeon carries Signal's version
        name = (U.APPS.get(s["pkg"]) or (re.sub(r"-v?\d.*", "", n).replace("-", " "),))[0]; new = U.news(text, name)
        if not new: sys.exit('the notes need a line like "- %s %s: what is new"' % (name, v[1]))
        print(name, v[1], "code", s["code"], s["sha256"], new)

PART = 90 * 1000 * 1000
def split(f, to):
    if os.path.getsize(f) <= PART: shutil.copy(f, to); return
    with open(f, "rb") as i:
        for n, b in enumerate(iter(lambda: i.read(PART), b"")): open(os.path.join(to, "%s.part%02d" % (os.path.basename(f), n)), "wb").write(b)
def join(d):
    for p in sorted(glob.glob(os.path.join(d, "*.apk.part[0-9][0-9]"))):
        with open(p[:-7], "wb" if p.endswith("00") else "ab") as o, open(p, "rb") as i: shutil.copyfileobj(i, o)
        os.remove(p)

def send(tag, title, notes, files, beta):
    if not re.fullmatch(r"[a-z0-9][a-z0-9.-]{0,60}", tag): sys.exit("the tag should look like to-do-1.8")
    git = lambda *a, cwd=ROOT: subprocess.run(["git", *a], cwd=cwd, check=True)
    git("fetch", "-q", "origin", "main"); d = tempfile.mkdtemp(); w = os.path.join(d, "w"); git("worktree", "add", "-q", "--detach", w, "origin/main")
    try:
        p = os.path.join(w, "publish"); os.mkdir(p); open(os.path.join(p, "title.txt"), "w", encoding="utf-8").write(title + "\n"); shutil.copy(notes, os.path.join(p, "notes.md"))
        if beta: open(os.path.join(p, "beta"), "w").close()      # publish.yml makes it a pre-release, which the app only offers to people who want betas
        for f in files: split(f, p)
        check(notes, files, beta); git("add", "-f", "publish", cwd=w); git("commit", "-q", "-m", "Publish " + title, cwd=w); git("push", "-q", "origin", "HEAD:refs/heads/publish/" + tag, cwd=w)
    finally: git("worktree", "remove", "--force", w); shutil.rmtree(d)
    print("sent; the release appears in a minute or two")

beta = "--beta" in sys.argv; sys.argv = [a for a in sys.argv if a != "--beta"]
if sys.argv[1:] == ["check"]: join(os.path.join(ROOT, "publish")); check(os.path.join(ROOT, "publish", "notes.md"), sorted(glob.glob(os.path.join(ROOT, "publish", "*.apk"))), os.path.exists(os.path.join(ROOT, "publish", "beta")))
elif len(sys.argv) > 5 and sys.argv[1] == "send": send(sys.argv[2], sys.argv[3], sys.argv[4], sys.argv[5:], beta)
else: sys.exit(__doc__)
