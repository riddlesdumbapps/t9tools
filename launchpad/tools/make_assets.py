#!/usr/bin/env python3
"""One-off generator for res/drawable, the pixel font and the launcher icon.

Only needed when adding an icon. Needs: pip install fonttools brotli pillow, and
the unpacked npm packages @material-design-icons/svg and @fontsource/jersey-10.
Usage: make_assets.py <material-svg-dir> <jersey10.woff2>
"""
import re, sys, os
from fontTools.ttLib import TTFont
from PIL import Image, ImageDraw
svg, font = sys.argv[1:3]
root = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')
ICONS = '''phone message person camera_alt photo event music_note settings public calculate mail place
flashlight_on folder notifications apps mic radio volume_up volume_off vibration wifi wifi_1_bar wifi_2_bar bluetooth voicemail alarm
play_arrow skip_next skip_previous palette description videocam add star store check dialpad search sports_esports
wb_sunny airplanemode_active tune call_missed keyboard info home reply snooze clear clear_all history delete
android lock cloud book text_fields chat chevron_right schedule arrow_upward arrow_downward edit open_in_new directions_bus download do_not_disturb_on signal_cellular_alt battery_saver'''.split()
def circle(m):
    a = dict(re.findall(r'(\w+)="([^"]*)"', m)); cx, cy, r = (float(a.get(k, 0)) for k in ('cx', 'cy', 'r'))
    return f'M{cx-r},{cy}a{r},{r} 0 1,0 {2*r},0a{r},{r} 0 1,0 {-2*r},0z'
for n in ICONS:
    s = open(f'{svg}/{n}.svg').read()
    paths = [m for m in re.findall(r'<path[^>]*>', s) if 'fill="none"' not in m]
    d = [re.search(r' d="([^"]*)"', p).group(1) for p in paths] + [circle(c) for c in re.findall(r'<circle[^>]*>', s)]
    assert d and '<rect' not in s.replace('<rect fill="none"', '') and '<polygon' not in s, n
    body = ''.join(f'\n    <path android:fillColor="#FFFFFFFF" android:pathData="{p}"/>' for p in d)
    open(f'{root}/res/drawable/ic_{n}.xml', 'w').write(
        '<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="24dp" android:height="24dp"\n'
        f'    android:viewportWidth="24" android:viewportHeight="24">{body}\n</vector>\n')
f = TTFont(font); f.flavor = None; f.save(f'{root}/assets/pixel.ttf')
im = Image.new('RGBA', (192, 192)); d = ImageDraw.Draw(im)
d.rounded_rectangle((8, 8, 183, 183), 36, fill=(16, 16, 16, 255))
for r in range(3):
    for c in range(3):
        x, y = 40 + c*42, 40 + r*42
        d.rounded_rectangle((x, y, x+28, y+28), 5, fill=(155, 188, 60, 255) if (r, c) == (1, 1) else (255, 255, 255, 255))
im.save(f'{root}/res/mipmap-xxhdpi/icon.png')
