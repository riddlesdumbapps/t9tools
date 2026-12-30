#!/usr/bin/env python3
"""Draws the ten wallpapers of the Modern theme from nothing but maths: no photos, no stock art.
Usage: python3 tools/make_wallpapers.py [out folder] [names...]   Needs numpy and Pillow."""
import sys, os
from multiprocessing import Pool
import numpy as np
from PIL import Image, ImageDraw

W, H = 1080, 1920                       # drawn large, saved at 720 x 1280
X, Y = np.meshgrid((np.arange(W, dtype=np.float32) + .5) / W, (np.arange(H, dtype=np.float32) + .5) / W)
END = H / W                             # Y runs from 0 to END, in the same unit as X

# --- helpers
def rgb(h): return np.array([int(h[i:i + 2], 16) / 255 for i in (0, 2, 4)], np.float32)
def step(a, b, x):
    t = np.clip((x - a) / (b - a), 0, 1); return t * t * (3 - 2 * t)
def mix(a, b, t):
    t = np.asarray(t, np.float32)
    return a + (b - a) * (t[..., None] if t.ndim == 2 else t)
def ramp(x, stops):
    at = [s[0] for s in stops]; c = np.array([rgb(s[1]) for s in stops])
    return np.stack([np.interp(x, at, c[:, i]) for i in range(3)], -1).astype(np.float32)
def noise(x, y, seed):
    """Smooth gradient noise, about -0.7 to 0.7."""
    r = np.random.RandomState(seed); p = r.permutation(256); p = np.concatenate([p, p]); an = r.rand(256) * 2 * np.pi
    gx, gy = np.cos(an).astype(np.float32), np.sin(an).astype(np.float32)
    xi, yi = np.floor(x).astype(int), np.floor(y).astype(int); xf, yf = x - xi, y - yi
    def g(i, j):
        k = p[p[(xi + i) & 255] + ((yi + j) & 255)]; return gx[k] * (xf - i) + gy[k] * (yf - j)
    u, v = xf ** 3 * (xf * (xf * 6 - 15) + 10), yf ** 3 * (yf * (yf * 6 - 15) + 10)
    a, b = g(0, 0) * (1 - u) + g(1, 0) * u, g(0, 1) * (1 - u) + g(1, 1) * u
    return (a * (1 - v) + b * v).astype(np.float32)
def fbm(x, y, seed, octaves=5, gain=.5):
    s, amp = 0, 1
    for i in range(octaves): s = s + amp * noise(x * 2 ** i + 17.3 * i, y * 2 ** i + 5.1 * i, seed + i); amp *= gain
    return s
def line(freq, seed, octaves=5, gain=.5):
    x = X[0] * freq + 40; return fbm(x, np.full_like(x, seed * 1.37 + .5), seed, octaves, gain)
def blur(a, sigma):
    """Gaussian, in pixels, with the edges stretched outwards."""
    n = int(sigma * 3) + 1; k = np.exp(-np.arange(-n, n + 1) ** 2 / (2 * sigma ** 2)); k /= k.sum()
    for ax in (0, 1):
        pad = [(0, 0), (0, 0)]; pad[ax] = (n, n); b = np.pad(a, pad, 'edge'); m = b.shape[ax]
        f = np.fft.irfft(np.fft.rfft(b, m + 2 * n, axis=ax) * np.fft.rfft(k, m + 2 * n).reshape((-1, 1) if ax == 0 else (1, -1)), m + 2 * n, axis=ax)
        a = np.take(f, range(2 * n, m), axis=ax).astype(np.float32)
    return a
def below(edge): return np.clip((Y - edge) * W + .5, 0, 1)
def screen(a, b): return 1 - (1 - np.clip(a, 0, 1)) * (1 - np.clip(b, 0, 1))
def stars(seed, n, limit=END):
    r = np.random.RandomState(seed); out = np.zeros((H, W, 3), np.float32)
    for _ in range(n):
        x, y = r.rand() * W, r.rand() * limit * W; b = r.rand() ** 5; s = .7 + 1.5 * b
        x0, y0 = int(x), int(y); q = int(6 * s)
        ys, xs = np.mgrid[max(0, y0 - q):min(H, y0 + q + 1), max(0, x0 - q):min(W, x0 + q + 1)]
        d = (xs - x) ** 2 + (ys - y) ** 2
        v = (.25 + .75 * b) * (np.exp(-d / (2 * s * s)) + .12 * b * np.exp(-d / (18 * s * s)))
        out[ys, xs] += v[..., None] * (rgb('cfe0ff') if r.rand() < .6 else rgb('fff0dc'))
    return np.clip(out, 0, 1)

# --- the pictures
def ridge():
    c = ramp(Y, [(0, '6f6bb0'), (.35, 'a98cc8'), (.62, 'eab2c0'), (.82, 'ffd9bd'), (1, 'ffe6cc')])
    d = np.hypot(X - .68, Y - .66)
    c = mix(c, rgb('fff3df'), .75 * np.exp(-(d / .22) ** 2)); c = mix(c, rgb('fffaf0'), step(.0735, .0715, d))
    n = 7
    for i in range(n):
        f = i / (n - 1); base = .80 + .80 * f ** 1.15
        edge = base - (.13 + .05 * f) * (1 - 2.0 * np.abs(line(1.5 + .5 * f, 50 + 7 * i, 6, .47))) + .07
        far = ramp(np.array([f]), [(0, 'e2b3c6'), (.35, 'a883b8'), (.7, '5a4c8c'), (1, '241f4a')])[0]
        haze = ramp(np.array([f]), [(0, 'ffdccb'), (.35, 'e0b4cc'), (.7, '9a83b9'), (1, '4a3f78')])[0]
        body = mix(far[None, None], haze, step(0, .30, Y - (.25 * edge + .75 * np.convolve(np.pad(edge, 150, 'edge'), np.ones(301) / 301, 'valid'))) * .85)
        c = mix(c, body, below(edge))
    return c

def dunes():
    c = ramp(Y, [(0, '3f7f9c'), (.35, '86b2b4'), (.62, 'f1d3a6'), (.8, 'ffdfae')])
    d = np.hypot(X - .27, Y - .60); c = mix(c, rgb('fff4d8'), .7 * np.exp(-(d / .2) ** 2)); c = mix(c, rgb('fffbee'), step(.0555, .0535, d))
    sets = [(.80, .030, 5.0, .3, .62, 'eebd86', 'cf9168'), (.90, .060, 3.7, 2.1, .25, 'f0ae6a', 'b96f4a'), (1.08, .095, 2.9, 4.2, .70, 'ee9a50', '9c4f38'), (1.34, .13, 2.5, .9, .33, 'e08440', '7a3430')]
    for i, (base, amp, fr, ph, peak, lit, dark) in enumerate(sets):
        x = X[0]; top = base - amp * (np.exp(-((x - peak) / (.30 + .04 * i)) ** 2) * 1.5 - .5) - amp * .25 * np.sin(fr * x + ph)
        k = Y - top
        crest = peak + .13 * np.sin(k * (7 - i) + ph) * step(0, .25, k) + k * (.55 if i % 2 else -.45)     # the sharp line where sun meets shade
        side = (X - crest) * (1 if i % 2 == 0 else -1)
        shade = step(-.004, .006 + .10 * np.clip(k, 0, 1), side)
        wind = np.sin((k * 95 + 9 * noise(X * 3, Y * 3, 31 + i) + X * 16 * (1 if i % 2 else -1)) * (1.5 - .22 * i)) * .5 + .5
        L, D = rgb(lit), rgb(dark)
        light = mix(L[None, None], np.minimum(L * 1.13 + .03, 1), np.exp(-np.clip(k, 0, 9) / .08)) * (1 - .05 * wind)[..., None]
        deep = mix(D[None, None], D * .72, step(0, .4, k)) * (1 - .035 * wind)[..., None]
        c = mix(c, mix(light, deep, shade), below(top))
    grain = np.random.RandomState(4).normal(0, .010, (H, W, 1)).astype(np.float32)
    return c + grain * step(.8, .95, Y)[..., None]

def aurora():
    lake = 1.40
    v = np.where(Y > lake, 2 * lake - Y, Y)                        # the lake mirrors what is above it
    c = ramp(Y, [(0, '030a1c'), (.6, '08233a'), (1.0, '0d3344'), (1.4, '1a5a60')]); c = screen(c, stars(5, 420, 1.1) * .9)
    glow = np.zeros((H, W, 3), np.float32)
    for i, (base, amp, tall, power) in enumerate([(.93, .13, .62, 1.05), (.62, .10, .45, .55), (1.10, .06, .26, .30)]):
        foot = base + amp * np.sin(X * 4.2 + i * 2 + 1.2 * np.sin(X * 2.3 + i)) - .22 * (X - .5) + .05 * noise(X * 4, Y * 0 + i, 60 + i)
        up = foot - Y
        ray = .62 + .55 * noise(X * 26 + 3 * i, Y * .55, 70 + i) + .35 * noise(X * 70, Y * .4, 80 + i)
        s = step(-.10 - .05 * i, .07, up) ** 1.5 * np.exp(-np.clip(up, 0, 9) / (tall * (.42 + .25 * noise(X * 7, Y * 0 + 3, 90 + i)))) * np.clip(ray, .08, 2) * power * (.75 + .7 * noise(X * 2.2, Y * 0 + 9, 95 + i))
        glow += np.clip(s, 0, 2)[..., None] * ramp(up, [(-.05, '7dffc0'), (.10, '3df0a0'), (.26, '1fb9a4'), (.45, '5a5fd6'), (.7, '8a3fb8')])
    for k in range(3): glow[..., k] = .72 * glow[..., k] + .45 * blur(glow[..., k], 26)
    c = screen(c, glow * .92)
    far = 1.27 - .34 * (.30 - np.abs(line(2.1, 14, 6, .5))); near = 1.375 - .13 * (.35 - np.abs(line(2.7, 23, 6, .52))) - .03 * line(9, 27, 5)
    c = mix(c, mix(rgb('123f4c')[None, None], rgb('0b2836'), step(0, .2, Y - far)), below(far)); c = mix(c, rgb('051420'), below(near))
    rows = np.clip((2 * lake - (np.arange(H) + .5) / W + .012 * noise(np.zeros(H, np.float32), np.arange(H, dtype=np.float32) * .16, 3)) * W, 0, H - 1).astype(int)
    m = c[rows]
    for k in range(3): m[..., k] = blur(m[..., k], 5)
    shore = lake + .004 * line(9, 5); w = below(shore)
    m = m * (.74 - .30 * step(lake, END, Y))[..., None] + rgb('02101a') * .4
    m += (.035 * np.clip(noise(X * 5, Y * 95, 8), 0, 1) * step(lake, lake + .1, Y))[..., None] * rgb('a5ffe0')
    return mix(c, m, w)

def moonlight():
    sea = 1.08; mx, my, r = .77, .33, .115
    c = ramp(Y, [(0, '0a1536'), (.45, '1c3a72'), (.85, '4a78b4'), (sea, '94b9de')])
    c = screen(c, stars(9, 200, .8) * .75); d = np.hypot(X - mx, Y - my)
    c = screen(c, (.55 * np.exp(-(d / .27) ** 1.4))[..., None] * rgb('b7d2ff'))
    face = .5 + .5 * np.clip(fbm((X - mx) * 9 + 5, (Y - my) * 9 + 5, 14, 5) * 1.7, -1, 1)
    disc = mix(rgb('d3def0')[None, None], rgb('fffdf6'), step(.1, .8, face) * .7 + .3) * (1 - .18 * (d / r) ** 3).clip(.7, 1)[..., None]
    c = mix(c, disc, step(r + .0012, r - .0012, d))
    cl = fbm(X * 1.6 + 3, Y * 6.5, 24, 6, .52); mask = step(.03, .5, cl + .16 * np.exp(-((Y - .72) / .20) ** 2) - .16) * step(.25, .50, Y)
    c = mix(c, mix(rgb('3f629c')[None, None], rgb('e8f1ff'), step(.1, .75, cl) * .6 + .4 * np.exp(-(d / .3) ** 2)), mask * .75)
    k = np.clip(Y - sea, 0, 1); depth = .035 + k
    wave = fbm(X * .9 / depth * .5 + 8, np.log(depth) * 17, 34, 4, .6)
    w = ramp(k, [(0, '7fa7d2'), (.08, '3f6ca6'), (.35, '1d3f78'), (.7, '0b1b42')]) * (1 + .38 * wave)[..., None]
    path = np.exp(-((X - mx) / (.045 + .30 * k)) ** 2); glint = step(.12, .42, wave + .30 * path - .12) * path
    w = screen(w, (glint * (1 - .45 * step(0, .7, k)))[..., None] * rgb('f2f6ff')); w = screen(w, (.22 * path)[..., None] * rgb('9cc0f5'))
    return mix(c, w, below(sea))

def silk():
    x, y = X * 1.0, Y * 1.0
    q = noise(x * 1.1 + 2, y * .9 + 1, 41); s = noise(x * 1.3 + 7, y * 1.0 + 4 + q, 42)
    t = (x * .85 + y * .62) * 3.3 + 1.9 * q + 1.1 * s
    h = np.sin(t * 3.0) * .5 + .20 * np.sin(t * 5.1 + 2.2 * s + 1)
    gy, gx = np.gradient(blur(h.astype(np.float32), 2), 1 / W); n = 1 / np.sqrt(gx * gx + gy * gy + 60); nx, ny, nz = -gx * n, -gy * n, 7.75 * n
    L = np.array([-.52, -.55, .65]); L = L / np.linalg.norm(L)
    lit = np.clip(nx * L[0] + ny * L[1] + nz * L[2], 0, 1); hv = L + np.array([0, 0, 1]); hv = hv / np.linalg.norm(hv)
    spec = np.clip(nx * hv[0] + ny * hv[1] + nz * hv[2], 0, 1) ** 38
    c = ramp(Y + .35 * X + .22 * q, [(0, 'ff9a76'), (.6, 'f76d7e'), (1.2, 'd8447f'), (2, '8f2d78')])
    c = c * (.62 + .50 * lit)[..., None]; c = mix(c, c * rgb('c878a8'), step(.70, .15, lit) * .55)
    return screen(c, (spec * .38)[..., None] * rgb('ffe3d6'))

def pines():
    c = ramp(Y, [(0, 'b9d3cb'), (.5, 'dce9de'), (.9, 'eef3e6'), (END, 'eef3e6')])
    c = mix(c, rgb('fdfbea'), .8 * np.exp(-(np.hypot(X - .3, Y - .42) / .33) ** 2))
    hill = .80 - .14 * (line(1.7, 13, 5) + .2); c = mix(c, mix(rgb('b4cdc4')[None, None], rgb('e3ece0'), step(0, .25, Y - hill)), below(hill))
    r = np.random.RandomState(12); n = 5
    for i in range(n):
        f = i / (n - 1); ground = .97 + .60 * f ** 1.1 + .09 * line(1.4, 30 + i, 3)
        im = Image.new('L', (W * 2, H * 2)); dr = ImageDraw.Draw(im); size = .20 + .42 * f ** 1.3; x = -.1
        while x < 1.1:
            g = float(np.interp(x, X[0], ground)); tall = size * (.6 + .6 * r.rand()); wide = tall * (.17 + .04 * r.rand()); tiers = int(22 + 14 * f)
            lean = (r.rand() - .5) * .012; L, R = [], []
            for k in range(tiers):                                 # drooping boughs, a little different on each side
                a = (k + 1) / tiers; y = g - tall * (1 - a)
                for side, pts in ((-1, L), (1, R)):
                    reach = wide * a ** .85 * (.66 + .45 * r.rand())
                    pts += [(x + lean * a + side * reach * .42, y - tall / tiers * .62), (x + lean * a + side * reach, y + tall / tiers * (.35 + .5 * r.rand()))]
            poly = [(x, g - tall * 1.06)] + R + [(x + wide * .2, g + .05), (x - wide * .2, g + .05)] + L[::-1]
            dr.polygon([(px * W * 2, py * W * 2) for px, py in poly], fill=255)
            x += size * (.13 + .20 * r.rand())
        m = np.asarray(im.resize((W, H), Image.BOX), np.float32) / 255; m = np.maximum(m, below(ground))
        if i < 2: m = blur(m, 1.6 - .7 * i)
        far = ramp(np.array([f]), [(0, 'a3c1b6'), (.3, '6f9b8c'), (.6, '3b6b5c'), (1, '0f3329')])[0]; haze = ramp(np.array([f]), [(0, 'dbe8dc'), (.3, 'bfd6ca'), (.6, '7fa999'), (1, '1d4a3c')])[0]
        fog = step(-size * .55, .10, Y - ground) * (.92 - .25 * f)
        c = mix(c, mix(far[None, None], haze, np.clip(fog + .16 * fbm(X * 2.2, Y * 5, 77 + i, 4), 0, 1)), m)
    return c

def paper():
    names = ['e9f6f1', 'c0e6df', '8ad1cd', '4fb4ba', '2592a3', '14718a', '0f526e', '0b3650']
    c = np.broadcast_to(rgb(names[0]), (H, W, 3)).copy(); r = np.random.RandomState(8)
    for i, name in enumerate(names[1:]):
        f = i / 6; edge = .30 + 1.30 * f - .16 * (X[0] - .5) * (1 if i % 2 else -1) + (.075 + .02 * np.sin(i)) * np.sin(X[0] * (4.6 + 1.1 * np.sin(i * 1.7)) + i * 2.1) + .022 * np.sin(X[0] * 10.5 + i * 1.3)
        m = below(edge); sh = blur(below(edge - .012), 20); near = blur(below(edge - .003), 5)
        c = c * (1 - .34 * sh - .16 * near)[..., None]
        k = Y - edge; body = rgb(name) * (1.05 - .10 * step(0, .30, k))[..., None]
        body = mix(body, np.minimum(rgb(name) * 1.18 + .05, 1), step(.0035, .0005, k) * .8)
        c = mix(c, body, m)
    fibre = blur(r.normal(0, 1, (H, W)).astype(np.float32), 1.1) * .018
    return c * (1 + fibre)[..., None]

def nebula():
    x, y = X * 1.7, Y * 1.7
    a, b = fbm(x + 1, y + 2, 101, 5), fbm(x + 6, y + 9, 102, 5); f = fbm(x + .55 * a + 3, y + .55 * b + 1, 103, 7, .5); g = fbm(x * .8 + .5 * b, y * .8 + .4 * f, 104, 6, .5)
    band = np.exp(-((X * .75 + Y * .55 - .86) / .42) ** 2)
    gas = np.clip(.52 + .85 * f, 0, 1.4) * (.22 + .95 * band)
    c = ramp(Y, [(0, '0a0820'), (1, '120a2e'), (END, '080618')])
    c = screen(c, ramp(gas, [(0, '000000'), (.25, '24104f'), (.5, '5f2a9c'), (.75, 'b14fc4'), (1, 'f39ac8'), (1.3, 'ffe6dc')]))
    c = screen(c, (np.clip(g * 1.3, 0, 1) * (.35 + .4 * (1 - band)))[..., None] * rgb('2f6fd8'))
    dust = step(.02, .55, fbm(x * 1.3 + .7 * a + 11, y * 1.3 + .7 * b, 105, 7, .54)) * band; c = c * (1 - .70 * dust)[..., None]
    return screen(c, stars(77, 520))

def citrus():
    wx, wy = X + .10 * noise(X * 1.6, Y * 1.6, 201), Y + .10 * noise(X * 1.6 + 5, Y * 1.6, 202)
    c = np.broadcast_to(rgb('ffd65c'), (H, W, 3)).copy()
    for px, py, r, col, p in [(.05, .15, .55, 'fff3b8', 1), (1.0, .35, .50, 'ffb23e', .95), (.15, .85, .48, 'ffa552', .85), (.95, 1.0, .46, 'ffe88a', .95), (.45, 1.45, .50, 'f7c52b', .9), (.0, 1.75, .45, 'c9dd6a', .95), (1.05, 1.65, .45, 'ff8f4a', .9)]:
        c = mix(c, rgb(col), p * np.exp(-(np.hypot(wx - px, wy - py) / r) ** 2.4))
    for cx, cy, r in [(.74, .62, .33), (.24, 1.24, .40)]:           # two discs of ribbed glass
        d = np.hypot(X - cx, Y - cy); m = step(r + .001, r - .001, d); u = (X - cx) / r; g = np.sqrt(np.clip(1 - (d / r) ** 2, 0, 1))
        inner = ramp(.5 + .5 * (u * .6 + (Y - cy) / r * .8), [(0, 'fff6cf'), (.5, 'ffc545'), (1, 'f58a3c')])
        c = c * (1 - .16 * blur(step(r + .02, r - .02, np.hypot(X - cx - .01, Y - cy - .035)), 26) * (1 - m))[..., None]
        c = mix(c, inner, m * (.80 + .15 * (1 - g))); c = screen(c, (m * .35 * step(.86, 1, d / r) * step(.4, -1, u + (Y - cy) / r))[..., None])
    return c + np.random.RandomState(3).normal(0, .012, (H, W, 1)).astype(np.float32)

def eclipse():
    cx, cy, r = .5, 1.98, 1.02; d = np.hypot(X - cx, Y - cy) - r; an = np.arctan2(X - cx, cy - Y)
    sun = np.exp(-((an - .22) / .34) ** 2)
    c = np.broadcast_to(rgb('07060b'), (H, W, 3)).copy(); c = screen(c, stars(31, 330, 1.2) * (.8 * step(.02, .35, d))[..., None])
    out = np.clip(d, 0, 9)
    c = screen(c, (np.exp(-out / .17) * (.10 + .62 * sun))[..., None] * rgb('c2401f')); c = screen(c, (np.exp(-out / .055) * (.15 + .9 * sun))[..., None] * rgb('ff7a2e'))
    c = screen(c, (np.exp(-out / .012) * (.25 + 1.0 * sun))[..., None] * rgb('ffd9a0'))
    sx, sy = cx + r * np.sin(.22), cy - r * np.cos(.22); s = np.hypot(X - sx, Y - sy); c = screen(c, (np.exp(-(s / .045) ** 1.3) + .4 * np.exp(-(s / .20) ** 1.1))[..., None] * rgb('ffe9c6'))
    k = np.clip(-d, 0, 9); land = fbm(X * 3.2 + 4, (Y - 1) * 5.5, 301, 7, .56)
    body = rgb('0b070c') + (np.exp(-k / .06) * (.10 + .75 * sun))[..., None] * rgb('b8431c') + (np.exp(-k / .26) * np.clip(.35 + land, 0, 1) * (.12 + .5 * sun))[..., None] * rgb('7a2a18')
    return mix(c, body, step(.001, -.001, d))

ALL = dict(ridge=ridge, dunes=dunes, aurora=aurora, moonlight=moonlight, silk=silk, pines=pines, paper=paper, nebula=nebula, citrus=citrus, eclipse=eclipse)

def make(job):
    name, folder = job
    a = np.clip(ALL[name](), 0, 1) * 255
    a = a.reshape(H // 1, W, 3); im = [Image.fromarray(a[..., k].astype(np.float32), 'F').resize((720, 1280), Image.LANCZOS) for k in range(3)]
    a = np.stack([np.asarray(i) for i in im], -1) + np.random.RandomState(1).normal(0, .6, (1280, 720, 1))      # hides the steps in smooth skies
    Image.fromarray(np.clip(a + .5, 0, 255).astype(np.uint8)).save(os.path.join(folder, 'paper_' + name + '.webp'), quality=88, method=6)
    return name

if __name__ == '__main__':
    out = sys.argv[1] if len(sys.argv) > 1 else os.path.join(os.path.dirname(os.path.abspath(__file__)), '../res/drawable-nodpi')
    os.makedirs(out, exist_ok=True)
    with Pool(3) as p:
        for n in p.imap_unordered(make, [(n, out) for n in (sys.argv[2:] or ALL)]): print(n, flush=True)
