"""Runs the reader page out of the unpacked APK exactly as the app calls it: Phone.photo() in, Phone.done() out, offline."""
import sys, base64, glob, io, time, subprocess
from PIL import Image
from playwright.sync_api import sync_playwright
apk, d = sys.argv[1], sys.argv[2]; mode = sys.argv[3] if len(sys.argv) > 3 else ''; T = []; twice = 0
J = subprocess.Popen(['java', '-cp', 'out/cls', 'com.t9tools.pocketbook.Score', '-'], stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.DEVNULL, text=True)      # the app's own date finder
def dated(t): J.stdin.write(base64.b64encode(t.encode()).decode() + '\n'); J.stdin.flush(); return J.stdout.readline().strip() == 'true'
with sync_playwright() as p:
    b = p.chromium.launch(); 
    for i, f in enumerate(sorted(glob.glob(d + '/*.jpg'))):
        c = b.new_context(offline=True); g = c.new_page(); im = Image.open(f); o = io.BytesIO()
        if i % 4 == 1: ex = Image.Exif(); ex[0x112] = 6; im.rotate(90, expand=True).save(o, 'JPEG', quality=92, exif=ex)     # stored sideways, as phone cameras do
        else: im.save(o, 'JPEG', quality=92)
        got = []; g.expose_function('gotText', lambda t: got.append(t)); g.expose_function('isDated', dated); g.on('pageerror', lambda e: print('page error', e))
        g.add_init_script("window.Phone={photo:function(){return %r},done:function(t){gotText(t)},dated:function(t){return isDated(t)}}" % base64.b64encode(o.getvalue()).decode())
        t = time.time(); g.goto('file://' + apk + '/assets/ocr/index.html' + mode)
        while not got and time.time() - t < 60: g.wait_for_timeout(50)
        T.append(time.time() - t); twice += bool(got) and '@@' in got[0]; open(f[:-3] + 'txt', 'w').write(got[0] if got else ''); c.close()
print(twice, 'looked at twice;', len(T), 'read, average %.1f s, slowest %.1f s, start-up included' % (sum(T) / len(T), max(T)))
