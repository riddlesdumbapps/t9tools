#!/usr/bin/env python3
"""Generator for assets/snd: the theme sounds, all synthesised here. Needs: pip install numpy"""
import os, wave
import numpy as np
R = 22050
out = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'assets', 'snd')
os.makedirs(out, exist_ok=True)
rng = np.random.default_rng(1)
def t(ms): return np.arange(int(R * ms / 1000)) / R
def soft(x, a=2, r=8):
    a, r = int(R * a / 1000), int(R * r / 1000)
    x = x.copy(); x[:a] *= np.linspace(0, 1, a); x[-r:] *= np.linspace(1, 0, r)
    return x
def save(name, x, level):
    x = x / np.abs(x).max() * level * 32767
    with wave.open(f'{out}/{name}.wav', 'wb') as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(R); w.writeframes(x.astype('<i2').tobytes())
# Nostalgic: the two tones of each number key, and one plain beep for every other key
rows, cols = (697, 770, 852, 941), (1209, 1336, 1477)
for i, k in enumerate(('1', '2', '3', '4', '5', '6', '7', '8', '9', 'star', '0', 'pound')):
    s = t(90); save('key_' + k, soft(np.sin(2*np.pi*rows[i//3]*s) + np.sin(2*np.pi*cols[i%3]*s)), .5)
s = t(45); save('beep', soft(np.sin(2*np.pi*1400*s) + .3*np.sin(2*np.pi*4200*s)), .45)
# Old PC: a mouse button, a lighter tick for the arrows, a window opening and closing, a bubble for messages
def click(ms, f, d):
    s = t(ms); return soft((rng.normal(size=s.size)*.5 + np.sin(2*np.pi*f*s)) * np.exp(-s*d), .2, 4)
save('click', np.concatenate([click(22, 2300, 260), np.zeros(int(R*.028)), click(20, 3100, 320)*.6]), .6)
save('tick', click(14, 3000, 420), .28)
def sweep(ms, a, b, shape):
    s = t(ms); f = a * (b/a) ** (s/s[-1]); n = np.convolve(rng.normal(size=s.size), np.ones(9)/9, 'same')
    return soft((np.sin(2*np.pi*np.cumsum(f)/R)*.6 + n*.7) * shape(s/s[-1]), 4, 30)
save('open', sweep(200, 330, 880, lambda x: np.sin(np.pi*x**.6)), .42)
save('close', sweep(160, 740, 300, lambda x: np.sin(np.pi*x**.5)), .36)
s = t(260); save('pop', soft(np.sin(2*np.pi*988*s)*np.exp(-s*14) + .7*np.sin(2*np.pi*1319*s)*np.exp(-s*11)*(s > .05), 2, 40), .4)
