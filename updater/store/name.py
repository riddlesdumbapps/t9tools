#!/usr/bin/env python3
"""After adding or changing a picture here: names every .webp after its contents and puts the new names in the .txt files.
A phone keeps a picture for good under its name, so a changed picture needs a new one. Screens are 480x854, icons 144x144, both WebP."""
import glob, hashlib, os, re
os.chdir(os.path.dirname(os.path.abspath(__file__)))
for f in glob.glob("*.webp"):
    n = "%s-%s.webp" % (re.sub(r"(-[0-9a-f]{8})?\.webp$", "", f), hashlib.sha256(open(f, "rb").read()).hexdigest()[:8])
    if n == f: continue
    os.rename(f, n); print(f, "->", n)
    for t in glob.glob("*.txt"):
        s = open(t, encoding="utf-8").read(); u = re.sub(r"(?m)^((?:icon|pic) )" + re.escape(f) + r"\b", lambda m: m[1] + n, s)
        if u != s: open(t, "w", encoding="utf-8").write(u)
