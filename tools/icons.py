"""Inventory icons for the expedition gear, drawn as shaded shapes and reduced to 32x32 pixel art.

    python3 tools/icons.py            # writes src/main/resources/assets/megamountain/textures/item/*.png
    python3 tools/icons.py sheet.png  # also writes a contact sheet to look at

Every icon is a function that paints flat or graded shapes on a 32-unit canvas, back to front, at eight times
the final size. The canvas is then averaged down, cut to hard-edged pixels and given the dark rim the rest of the
game's items have, lighter where the light comes from (top left).
"""
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw

N = 32
SS = 8
M = N * SS
OUT = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'megamountain', 'textures', 'item')

STEEL = ['#f6f8fb', '#cdd5de', '#98a3b2', '#646f7e', '#3c4450']
DARK = ['#5a5f6b', '#3a3e48', '#24272f', '#15171c']
ORANGE = ['#ffc06a', '#f79a2e', '#e2711a', '#b34e12', '#7c3410']
RED = ['#ff7a66', '#e8402f', '#c22820', '#8f1a1a', '#5e1216']
YELLOW = ['#fff3a0', '#f7d648', '#e0a926', '#a8741a', '#6e4a14']
BLUE = ['#a9d4ff', '#5aa2ea', '#2f73c4', '#1f4f94', '#163665']
GREEN = ['#9fe08a', '#55b54e', '#2f8a3a', '#1f6230', '#144226']
WHITE = ['#ffffff', '#eef0f3', '#cfd5dd', '#a3acb9', '#78818f']
BROWN = ['#c98d58', '#9c6238', '#754325', '#532d19', '#361c10']
PURPLE = ['#c79bff', '#9257e6', '#6a35bd', '#48228a', '#2e1560']
BRASS = ['#ffe9a8', '#eec064', '#c98f34', '#93601f', '#5e3b14']
CREAM = ['#fffdf2', '#f3eeda', '#d9d1b6', '#b3aa8c']
RUBBER = ['#4a4d57', '#2d3038', '#1b1d23', '#101115']


def rgb(h):
    h = h.lstrip('#')
    return np.array([int(h[i:i + 2], 16) for i in (0, 2, 4)], dtype=float)


class Icon:
    def __init__(self):
        self.rgb = np.zeros((M, M, 3))
        self.a = np.zeros((M, M))
        ys, xs = np.mgrid[0:M, 0:M]
        self.x = (xs + 0.5) / SS
        self.y = (ys + 0.5) / SS

    def _mask(self, fn):
        im = Image.new('L', (M, M), 0)
        fn(ImageDraw.Draw(im))
        return np.asarray(im, dtype=float) / 255.0

    def _colour(self, mask, col):
        """A flat '#hex', or (ramp, dx, dy): the ramp runs across the shape along that direction, first colour first."""
        if isinstance(col, str):
            return rgb(col)[None, None, :] * np.ones((M, M, 1))
        ramp, dx, dy = col[:3]
        inside = mask > 0.5
        proj = self.x * dx + self.y * dy
        if not inside.any():
            return np.zeros((M, M, 3))
        lo, hi = proj[inside].min(), proj[inside].max()
        t = np.clip((proj - lo) / max(1e-6, hi - lo), 0, 1) * (len(ramp) - 1)
        cols = np.array([rgb(c) for c in ramp])
        i = np.clip(t.astype(int), 0, len(ramp) - 2)
        f = (t - i)[..., None]
        return cols[i] * (1 - f) + cols[i + 1] * f

    def put(self, mask, col, alpha=1.0):
        c = self._colour(mask, col)
        m = (mask * alpha)[..., None]
        self.rgb = self.rgb * (1 - m) + c * m
        self.a = self.a + mask * alpha * (1 - self.a)

    def P(self, pts, col, alpha=1.0):
        self.put(self._mask(lambda d: d.polygon([(x * SS, y * SS) for x, y in pts], fill=255)), col, alpha)

    def E(self, cx, cy, rx, ry, col, alpha=1.0):
        self.put(self._mask(lambda d: d.ellipse([(cx - rx) * SS, (cy - ry) * SS, (cx + rx) * SS, (cy + ry) * SS], fill=255)), col, alpha)

    def B(self, x0, y0, x1, y1, col, r=0.0, alpha=1.0):
        self.put(self._mask(lambda d: d.rounded_rectangle([x0 * SS, y0 * SS, x1 * SS, y1 * SS], radius=r * SS, fill=255)), col, alpha)

    def L(self, pts, w, col, alpha=1.0):
        def fn(d):
            p = [(x * SS, y * SS) for x, y in pts]
            d.line(p, fill=255, width=max(1, int(round(w * SS))), joint='curve')
            r = w * SS / 2
            for x, y in p:
                d.ellipse([x - r, y - r, x + r, y + r], fill=255)
        self.put(self._mask(fn), col, alpha)

    def ring(self, cx, cy, rx, ry, w, col, alpha=1.0):
        def fn(d):
            d.ellipse([(cx - rx) * SS, (cy - ry) * SS, (cx + rx) * SS, (cy + ry) * SS], fill=255)
            d.ellipse([(cx - rx + w) * SS, (cy - ry + w) * SS, (cx + rx - w) * SS, (cy + ry - w) * SS], fill=0)
        self.put(self._mask(fn), col, alpha)

    def arc(self, cx, cy, rx, ry, a0, a1, w, col, alpha=1.0):
        n = max(6, int(abs(a1 - a0) / 8))
        pts = [(cx + rx * math.cos(math.radians(a0 + (a1 - a0) * i / n)), cy + ry * math.sin(math.radians(a0 + (a1 - a0) * i / n))) for i in range(n + 1)]
        self.L(pts, w, col, alpha)

    def hole(self, cx, cy, rx, ry):
        m = self._mask(lambda d: d.ellipse([(cx - rx) * SS, (cy - ry) * SS, (cx + rx) * SS, (cy + ry) * SS], fill=255))
        self.a = self.a * (1 - m)

    def cut(self, pts):
        m = self._mask(lambda d: d.polygon([(x * SS, y * SS) for x, y in pts], fill=255))
        self.a = self.a * (1 - m)

    def finish(self):
        a = self.a.reshape(N, SS, N, SS).mean(axis=(1, 3))
        c = (self.rgb * self.a[..., None]).reshape(N, SS, N, SS, 3).mean(axis=(1, 3)) / np.maximum(a, 1e-6)[..., None]
        solid = a > 0.42
        pad = np.pad(solid, 1)
        up, down, left, right = pad[:-2, 1:-1], pad[2:, 1:-1], pad[1:-1, :-2], pad[1:-1, 2:]
        lit = solid & (~up | ~left)
        shade = solid & (~down | ~right)
        rim = np.array([24.0, 20.0, 30.0])
        k = np.where(shade, 0.62, np.where(lit, 0.42, 0.0))[..., None]
        c = c * (1 - k) + rim * k
        out = np.zeros((N, N, 4), dtype=np.uint8)
        out[..., :3] = np.clip(np.round(c), 0, 255)
        out[..., 3] = np.where(solid, 255, 0)
        out[~solid] = 0
        return Image.fromarray(out, 'RGBA')


def lit(ramp, dx=1.0, dy=1.0):
    return (ramp, dx, dy)


def ice_axe():
    i = Icon()
    # shaft, bottom left to top right
    i.L([(8.5, 28.5), (20.5, 8.0)], 2.6, lit(ORANGE[:4], 1, 0.6))
    i.L([(8.5, 28.5), (13.2, 20.5)], 3.0, lit(RUBBER[:3], 1, 0.6))
    for t in (0.2, 0.45, 0.7):
        x, y = 8.5 + 4.7 * t, 28.5 - 8.0 * t
        i.L([(x - 1.1, y - 0.7), (x + 1.1, y + 0.7)], 0.5, RUBBER[3])
    i.P([(6.2, 31.2), (7.6, 27.6), (9.9, 29.0)], lit(STEEL, 1, 1))
    # head: a drooping pick to the left with teeth, an adze to the right
    i.P([(22.0, 4.6), (14.5, 2.6), (7.5, 4.8), (2.8, 11.8), (4.4, 12.4), (8.8, 8.2), (14.8, 7.0), (19.6, 9.4), (22.6, 8.6)], lit(STEEL, 0.3, 1))
    for x, y in ((5.6, 10.4), (7.4, 8.8), (9.6, 7.6)):
        i.cut([(x - 0.7, y + 0.2), (x + 0.5, y - 0.5), (x + 0.6, y + 1.3)])
    i.P([(21.0, 4.4), (26.0, 4.4), (29.6, 8.8), (27.6, 10.0), (24.8, 8.0), (21.4, 9.2)], lit(STEEL, 0.3, 1))
    i.L([(8.4, 5.4), (14.6, 3.8), (21.0, 5.4)], 0.6, STEEL[0])
    i.E(21.2, 6.9, 0.9, 0.9, STEEL[4])
    # leash
    i.arc(15.5, 19.0, 3.4, 4.6, -40, 170, 0.8, RED[1])
    return i


def climbing_rope():
    i = Icon()
    # carabiner behind the coil
    i.ring(25.0, 25.5, 3.6, 4.6, 1.3, lit(STEEL, 1, 1))
    for k, (rx, ry, ramp) in enumerate(((12.5, 11.0, PURPLE[1:]), (10.4, 9.0, PURPLE), (8.3, 7.0, PURPLE[1:]))):
        i.ring(15.0, 14.5, rx, ry, 2.6, lit(ramp, 1, 1))
    # sheath pattern
    for k in range(28):
        ang = math.radians(k * 360 / 28 + 4)
        for r, ry in ((11.4, 9.9), (9.2, 7.8), (7.2, 5.9)):
            if (k + int(r)) % 2 == 0:
                x, y = 15.0 + r * math.cos(ang), 14.5 + ry * math.sin(ang)
                i.E(x, y, 0.55, 0.55, YELLOW[1])
    # the wraps that hold the coil together
    i.B(12.2, 2.4, 17.8, 9.6, lit(PURPLE[2:], 1, 0), r=1.0)
    for y in (4.0, 5.8, 7.6):
        i.L([(12.4, y), (17.6, y + 0.5)], 0.6, PURPLE[0])
    i.L([(16.8, 9.2), (19.5, 12.5), (18.6, 15.4)], 1.6, lit(PURPLE, 1, 1))
    return i


def fixed_rope():
    i = Icon()
    # a flat coil: the turns stand apart, with the dark of the gaps between them
    i.E(14.0, 14.6, 12.6, 12.0, ORANGE[4])
    for r, ramp in ((12.6, ORANGE), (9.3, ORANGE[:4]), (6.0, ORANGE)):
        i.ring(14.0, 14.6, r, r * 0.95, 2.5, lit(ramp, 1, 1))
    i.hole(14.0, 14.6, 2.6, 2.5)
    for k in range(30):
        ang = math.radians(k * 12)
        for r in (11.4, 8.1, 4.8):
            if (k + int(r)) % 3 == 0:
                x, y = 14.0 + r * math.cos(ang), 14.6 + r * 0.95 * math.sin(ang)
                i.L([(x - 0.5 * math.cos(ang), y - 0.5 * math.sin(ang)), (x + 0.5 * math.cos(ang), y + 0.5 * math.sin(ang))], 0.5, ORANGE[4])
    # the loose end with its maillon
    i.L([(22.0, 22.0), (25.4, 24.4), (26.2, 27.0)], 2.2, lit(ORANGE, 1, 0))
    i.ring(26.6, 28.2, 3.0, 3.0, 1.2, lit(STEEL, 1, 1))
    return i


def piton():
    i = Icon()
    # blade
    i.P([(2.0, 30.4), (15.4, 9.0), (22.4, 14.6), (5.0, 30.8)], lit(STEEL, 1, 1))
    i.L([(6.0, 26.4), (16.6, 12.4)], 0.8, STEEL[0])
    i.L([(8.6, 27.4), (20.0, 15.0)], 0.6, STEEL[4])
    # eye
    i.P([(14.4, 8.4), (19.6, 2.4), (27.6, 4.0), (29.0, 12.0), (23.0, 16.6)], lit(STEEL[1:], 1, 1))
    i.hole(22.6, 8.8, 2.7, 2.7)
    i.ring(22.6, 8.8, 3.8, 3.8, 1.1, STEEL[3])
    # carabiner through it
    i.ring(24.8, 17.6, 4.8, 7.6, 1.8, lit(ORANGE, 1, 1))
    i.L([(20.9, 15.0), (21.2, 21.0)], 0.7, ORANGE[0])
    i.B(27.6, 15.0, 29.8, 19.6, lit(STEEL, 1, 0), r=0.5)
    return i


def crampon_boots():
    i = Icon()
    # crampon frame and points
    for x in (5.0, 9.0, 13.0, 18.5, 22.5, 26.5):
        i.P([(x - 1.2, 25.5), (x + 1.2, 25.5), (x, 30.6)], lit(STEEL, 1, 0.2))
    i.P([(27.5, 24.0), (31.0, 25.0), (28.0, 26.6)], lit(STEEL, 1, 0.2))
    i.B(3.0, 24.4, 29.0, 26.4, lit(STEEL[1:], 0, 1), r=0.6)
    # boot
    i.P([(6.0, 3.0), (16.0, 3.0), (16.6, 13.0), (27.0, 17.0), (29.4, 21.0), (29.0, 24.4), (4.0, 24.4), (4.6, 14.0)], lit(YELLOW[:4], 0.6, 1))
    i.B(5.4, 2.2, 16.6, 5.4, lit(DARK, 0, 1), r=1.2)
    i.P([(4.0, 21.8), (29.4, 21.8), (29.0, 24.4), (4.0, 24.4)], lit(RUBBER, 0, 1))
    i.P([(21.0, 15.0), (27.0, 17.0), (29.4, 21.0), (29.3, 21.8), (22.0, 21.8)], lit(DARK[:3], 1, 1))
    # tongue and laces
    i.P([(11.5, 5.4), (16.2, 5.4), (16.6, 13.0), (21.5, 15.0), (19.5, 18.0), (12.5, 14.0)], lit(ORANGE[1:], 1, 1))
    for k in range(5):
        y = 6.6 + k * 2.2
        x = 12.0 + k * 0.5 + max(0, k - 2) * 1.8
        i.L([(x, y), (x + 4.2, y + 1.0 + max(0, k - 2) * 0.6)], 0.7, RED[2])
    # crampon straps
    i.L([(6.0, 24.6), (9.5, 17.5), (15.0, 15.8)], 0.9, RUBBER[1])
    i.L([(24.0, 24.6), (20.0, 17.2)], 0.9, RUBBER[1])
    i.E(9.5, 17.5, 0.9, 0.9, STEEL[1])
    return i


def down_jacket():
    i = Icon()
    # sleeves
    i.P([(7.5, 5.5), (2.2, 10.0), (1.4, 25.0), (6.6, 25.6), (8.6, 12.0)], lit(RED, 1, 0.4))
    i.P([(24.5, 5.5), (29.8, 10.0), (30.6, 25.0), (25.4, 25.6), (23.4, 12.0)], lit(RED[1:], 1, 0.4))
    for y in (13.0, 17.0, 21.0):
        i.L([(2.0, y), (7.2, y + 0.6)], 0.6, RED[3])
        i.L([(24.8, y + 0.6), (30.0, y)], 0.6, RED[4])
    i.B(1.2, 24.4, 6.8, 27.4, lit(DARK, 0, 1), r=0.8)
    i.B(25.2, 24.4, 30.8, 27.4, lit(DARK, 0, 1), r=0.8)
    # body
    i.P([(8.0, 4.6), (24.0, 4.6), (25.4, 12.0), (24.6, 29.6), (7.4, 29.6), (6.6, 12.0)], lit(RED, 1, 0.3))
    for y in (9.5, 13.5, 17.5, 21.5, 25.5):
        i.L([(7.2, y), (24.8, y)], 0.7, RED[3])
        i.L([(7.6, y + 0.9), (15.0, y + 0.9)], 0.5, RED[0], alpha=0.55)
    # yoke and collar
    i.P([(8.0, 4.6), (24.0, 4.6), (25.0, 9.2), (16.0, 7.6), (7.0, 9.2)], lit(DARK[:3], 1, 1))
    i.P([(11.0, 1.6), (21.0, 1.6), (22.4, 5.6), (16.0, 7.4), (9.6, 5.6)], lit(RED[1:], 1, 1))
    i.P([(13.0, 2.4), (19.0, 2.4), (16.0, 6.6)], RED[4])
    # zip
    i.B(15.2, 6.8, 16.8, 29.6, lit(ORANGE[:3], 1, 0))
    for y in range(8, 29, 2):
        i.B(15.6, y, 16.4, y + 0.7, ORANGE[4])
    # chest pocket and badge
    i.L([(19.0, 13.4), (23.0, 14.2)], 0.7, DARK[2])
    i.B(9.2, 11.0, 12.0, 12.6, WHITE[0], r=0.3)
    i.B(7.4, 27.6, 24.6, 29.6, lit(DARK[:3], 0, 1))
    return i


def down_trousers():
    i = Icon()
    # braces
    i.L([(11.0, 5.0), (12.0, 1.4)], 1.4, DARK[1])
    i.L([(21.0, 5.0), (20.0, 1.4)], 1.4, DARK[1])
    # legs
    i.P([(7.0, 4.4), (16.4, 4.4), (16.0, 12.0), (14.6, 29.0), (6.0, 29.0)], lit(RED, 1, 0.3))
    i.P([(15.6, 4.4), (25.0, 4.4), (26.0, 29.0), (17.4, 29.0), (16.0, 12.0)], lit(RED[1:], 1, 0.3))
    for y in (10.0, 14.0, 22.5, 26.0):
        i.L([(6.4, y), (14.8, y)], 0.7, RED[3])
        i.L([(17.2, y), (25.6, y)], 0.7, RED[4])
    # knee patches
    i.B(7.2, 15.4, 14.2, 20.6, lit(DARK, 1, 1), r=1.0)
    i.B(17.8, 15.4, 24.8, 20.6, lit(DARK[1:], 1, 1), r=1.0)
    # waistband, buckle, cuffs
    i.B(6.6, 3.6, 25.4, 6.6, lit(DARK, 0, 1), r=0.6)
    i.B(14.4, 3.8, 17.6, 6.4, lit(BRASS, 1, 1), r=0.4)
    i.B(5.6, 27.6, 15.0, 30.4, lit(DARK, 0, 1), r=0.6)
    i.B(17.0, 27.6, 26.4, 30.4, lit(DARK, 0, 1), r=0.6)
    i.L([(16.0, 7.0), (16.0, 12.0)], 0.6, RED[4])
    # side zip
    i.L([(24.6, 8.0), (25.2, 14.0)], 0.6, ORANGE[1])
    return i


def _shell(i, y=0.0):
    """The white climbing helmet, seen from the front left."""
    i.P([(4.0, 17.0 + y), (4.6, 10.0 + y), (9.0, 4.6 + y), (16.0, 2.6 + y), (23.0, 4.6 + y), (27.4, 10.0 + y), (28.0, 17.0 + y)], lit(WHITE, 1, 1))
    i.P([(13.6, 2.9 + y), (18.4, 2.9 + y), (19.6, 17.0 + y), (12.4, 17.0 + y)], lit(ORANGE, 1, 0.5))
    for x in (8.6, 23.4):
        i.B(x - 1.0, 7.8 + y, x + 1.0, 12.4 + y, lit(DARK, 1, 1), r=0.9)
    i.L([(6.4, 8.4 + y), (9.6, 5.4 + y), (12.4, 4.0 + y)], 0.7, '#ffffff')
    i.B(2.8, 15.8 + y, 29.2, 18.8 + y, lit(WHITE[1:], 0, 1), r=1.2)
    i.L([(3.6, 17.2 + y), (28.4, 17.2 + y)], 0.5, WHITE[4])


def _goggles(i, y, strap=True):
    if strap:
        i.B(2.0, y + 1.4, 30.0, y + 5.0, lit(RUBBER, 0, 1), r=1.0)
    i.B(4.6, y, 27.4, y + 7.4, lit(DARK, 0, 1), r=3.2)
    i.B(6.0, y + 1.2, 15.0, y + 6.2, lit(['#ffe08a', '#ffa93a', '#f26a1b', '#b8400f'], 1, 1), r=2.2)
    i.B(17.0, y + 1.2, 26.0, y + 6.2, lit(['#ffe08a', '#ffa93a', '#f26a1b', '#b8400f'], 1, 1), r=2.2)
    i.L([(7.6, y + 2.6), (10.0, y + 2.0)], 0.7, '#fff6d8')
    i.L([(18.6, y + 2.6), (21.0, y + 2.0)], 0.7, '#fff6d8')
    i.B(15.0, y + 2.4, 17.0, y + 4.6, DARK[1])


def climbing_helmet():
    i = Icon()
    # chin strap
    i.L([(7.0, 19.0), (10.0, 27.0), (16.0, 29.4), (22.0, 27.0), (25.0, 19.0)], 1.3, RUBBER[1])
    i.B(14.4, 28.0, 17.6, 30.6, lit(DARK, 1, 1), r=0.5)
    _shell(i, 3.0)
    # headlamp clips
    for x in (5.6, 26.4):
        i.B(x - 0.8, 16.4, x + 0.8, 19.4, ORANGE[2], r=0.3)
    return i


def expedition_helmet():
    i = Icon()
    _shell(i, 0.0)
    # mask
    i.P([(9.0, 22.0), (23.0, 22.0), (22.0, 28.4), (16.0, 31.0), (10.0, 28.4)], lit(STEEL[1:], 1, 1))
    i.E(16.0, 26.6, 2.6, 2.6, lit(DARK, 1, 1))
    i.E(16.0, 26.6, 1.2, 1.2, STEEL[2])
    i.E(22.6, 27.2, 1.8, 1.8, lit(YELLOW, 1, 1))
    i.L([(10.0, 25.0), (5.0, 22.0)], 1.0, RUBBER[1])
    i.L([(22.0, 25.0), (27.0, 22.0)], 1.0, RUBBER[1])
    _goggles(i, 16.6)
    return i


def glacier_goggles():
    i = Icon()
    i.B(1.0, 12.0, 31.0, 19.0, lit(RUBBER, 0, 1), r=1.4)
    for x in (2.4, 27.2):
        i.B(x, 12.6, x + 2.4, 18.4, lit(ORANGE[1:], 0, 1), r=0.4)
    i.B(4.0, 8.0, 28.0, 23.0, lit(DARK, 0, 1), r=6.0)
    lens = ['#fff0b0', '#ffbb45', '#f57a1c', '#c24a10', '#8a2e0c']
    i.B(5.6, 9.8, 15.2, 21.2, lit(lens, 1, 1), r=4.2)
    i.B(16.8, 9.8, 26.4, 21.2, lit(lens, 1, 1), r=4.2)
    i.L([(7.6, 13.4), (10.6, 11.4)], 1.0, '#fff8de')
    i.L([(18.8, 13.4), (21.8, 11.4)], 1.0, '#fff8de')
    i.L([(11.4, 18.6), (13.4, 16.8)], 0.6, '#ffd27a')
    i.L([(22.6, 18.6), (24.6, 16.8)], 0.6, '#ffd27a')
    i.B(15.0, 13.0, 17.0, 17.6, DARK[1], r=0.6)
    # vents along the top of the frame
    for x in (8.0, 10.6, 13.2, 18.8, 21.4, 24.0):
        i.B(x - 0.5, 8.5, x + 0.5, 9.3, DARK[3])
    return i


def oxygen_mask():
    i = Icon()
    # hose down to the regulator
    i.L([(16.0, 24.0), (17.0, 28.0), (22.0, 29.6), (27.0, 28.0)], 2.2, lit(RUBBER, 0, 1))
    for x, y in ((17.6, 28.6), (20.0, 29.4), (22.6, 29.4), (25.0, 28.8)):
        i.L([(x, y - 1.0), (x, y + 1.0)], 0.4, DARK[0])
    i.E(28.2, 26.4, 2.6, 2.6, lit(YELLOW, 1, 1))
    i.E(28.2, 26.4, 1.0, 1.0, YELLOW[4])
    # straps
    i.L([(8.0, 15.0), (2.0, 10.0)], 1.4, RUBBER[1])
    i.L([(24.0, 15.0), (30.0, 10.0)], 1.4, RUBBER[1])
    i.L([(8.6, 20.0), (2.6, 21.0)], 1.2, RUBBER[1])
    i.L([(23.4, 20.0), (29.4, 21.0)], 1.2, RUBBER[1])
    # mask body
    i.P([(11.6, 6.0), (20.4, 6.0), (25.0, 14.0), (23.6, 21.6), (16.0, 25.6), (8.4, 21.6), (7.0, 14.0)], lit(STEEL[1:], 1, 1))
    i.P([(12.6, 7.4), (19.4, 7.4), (21.4, 11.6), (10.6, 11.6)], lit(STEEL[:3], 1, 1))
    i.L([(8.6, 14.4), (23.4, 14.4)], 0.6, STEEL[4])
    i.E(16.0, 18.8, 3.8, 3.8, lit(DARK, 1, 1))
    i.E(16.0, 18.8, 2.2, 2.2, lit(STEEL[1:4], 1, 1))
    for d in (-1.0, 0.0, 1.0):
        i.L([(14.6, 18.8 + d), (17.4, 18.8 + d)], 0.4, DARK[2])
    for x in (10.6, 21.4):
        i.E(x, 18.0, 1.3, 1.3, lit(BLUE, 1, 1))
    return i


def oxygen_canister():
    i = Icon()
    # valve and gauge
    i.B(14.6, 1.0, 17.4, 5.0, lit(STEEL, 1, 0), r=0.4)
    i.B(12.4, 3.2, 19.6, 5.4, lit(STEEL[1:], 0, 1), r=0.6)
    i.L([(19.0, 4.2), (22.4, 4.2)], 1.2, STEEL[2])
    i.E(23.6, 4.6, 2.4, 2.4, lit(BRASS, 1, 1))
    i.E(23.6, 4.6, 1.3, 1.3, CREAM[0])
    i.L([(23.6, 4.6), (24.4, 3.8)], 0.4, RED[2])
    # bottle
    body = ['#ffe894', '#f7c23c', '#e58f1c', '#a95e12', '#6e3a0e']
    i.B(9.0, 5.2, 23.0, 30.4, lit(body, 1, 0), r=4.0)
    i.B(9.0, 5.2, 23.0, 9.2, lit(body[1:], 1, 0), r=3.2)
    i.L([(11.6, 9.0), (11.6, 27.0)], 0.9, '#fff6c8', alpha=0.8)
    # label
    i.B(9.0, 13.0, 23.0, 21.6, lit(WHITE[:4], 1, 0))
    i.B(9.0, 13.0, 23.0, 15.4, lit(BLUE[1:], 1, 0))
    i.L([(12.0, 17.4), (20.0, 17.4)], 0.7, BLUE[3])
    i.L([(12.0, 19.4), (17.0, 19.4)], 0.7, DARK[1])
    i.B(9.0, 25.2, 23.0, 26.4, body[4])
    return i


def thermos():
    i = Icon()
    # handle
    i.arc(22.0, 17.0, 5.4, 6.4, -80, 80, 1.6, lit(STEEL[1:], 1, 0))
    # cup
    i.B(10.6, 1.4, 21.4, 7.6, lit(STEEL, 1, 0), r=1.6)
    i.L([(10.8, 5.4), (21.2, 5.4)], 0.5, STEEL[4])
    i.B(9.8, 6.8, 22.2, 9.4, lit(DARK, 1, 0), r=0.6)
    # flask
    i.B(9.0, 9.0, 23.0, 30.4, lit(GREEN, 1, 0), r=2.4)
    i.L([(11.6, 11.0), (11.6, 28.0)], 0.9, '#d9ffc8', alpha=0.75)
    i.B(9.0, 14.0, 23.0, 15.2, GREEN[4])
    i.B(9.0, 24.6, 23.0, 25.8, GREEN[4])
    i.B(12.6, 17.2, 19.4, 22.6, lit(CREAM, 1, 1), r=0.6)
    i.P([(13.6, 21.6), (16.0, 18.2), (18.4, 21.6)], GREEN[3])
    i.B(9.0, 28.2, 23.0, 30.4, lit(STEEL[1:], 1, 0), r=1.4)
    return i


def altimeter(step):
    i = Icon()
    # bow and crown
    i.ring(16.0, 3.6, 3.0, 3.0, 1.1, lit(BRASS, 1, 1))
    i.B(14.4, 5.0, 17.6, 7.6, lit(BRASS[1:], 1, 0), r=0.4)
    # case and dial
    i.E(16.0, 18.0, 12.6, 12.6, lit(BRASS, 1, 1))
    i.E(16.0, 18.0, 10.8, 10.8, lit(BRASS[2:], 1, 1))
    i.E(16.0, 18.0, 9.8, 9.8, lit(CREAM, 1, 1))
    for k in range(12):
        ang = math.radians(k * 30)
        r0, r1 = (7.0, 9.0) if k % 3 == 0 else (8.0, 9.0)
        i.L([(16.0 + r0 * math.sin(ang), 18.0 - r0 * math.cos(ang)), (16.0 + r1 * math.sin(ang), 18.0 - r1 * math.cos(ang))], 0.9 if k % 3 == 0 else 0.5, DARK[1])
    # the scale window
    i.B(12.6, 22.0, 19.4, 24.6, lit(BLUE[1:4], 0, 1), r=0.5)
    i.L([(13.6, 23.3), (18.4, 23.3)], 0.4, BLUE[0])
    # needle: from half past seven round to half past four
    ang = math.radians(-135 + step * 270.0 / 7.0)
    tip = (16.0 + 7.6 * math.sin(ang), 18.0 - 7.6 * math.cos(ang))
    tail = (16.0 - 2.2 * math.sin(ang), 18.0 + 2.2 * math.cos(ang))
    i.L([tail, tip], 1.3, RED[2])
    i.L([(16.0, 18.0), tip], 0.5, RED[0])
    i.E(16.0, 18.0, 1.6, 1.6, lit(DARK, 1, 1))
    # glass
    i.arc(16.0, 18.0, 8.6, 8.6, 200, 260, 0.7, '#ffffff', alpha=0.7)
    return i


def radio():
    i = Icon()
    # aerial
    i.L([(24.0, 8.0), (27.6, 1.4)], 1.0, lit(STEEL, 1, 0))
    i.E(27.6, 1.6, 1.0, 1.0, RED[1])
    # handle
    i.arc(13.0, 8.4, 6.0, 3.6, 180, 360, 1.2, RUBBER[1])
    # case
    i.B(2.0, 8.0, 30.0, 29.6, lit(['#9aa3ae', '#7d8793', '#5e6773', '#444b55'], 0.4, 1), r=1.8)
    i.B(2.0, 8.0, 30.0, 10.6, lit(['#b9c1cb', '#8d96a2'], 0, 1), r=1.4)
    i.B(2.0, 26.6, 30.0, 29.6, lit(DARK, 0, 1), r=1.4)
    # speaker
    i.B(4.0, 12.6, 15.0, 24.6, lit(DARK[1:], 1, 1), r=1.0)
    for y in (14.4, 16.6, 18.8, 21.0, 23.0):
        i.L([(5.4, y), (13.6, y)], 0.6, DARK[0])
    # display
    i.B(17.0, 12.6, 28.0, 17.6, lit(['#c8ff9a', '#7be052', '#3f9a34'], 1, 1), r=0.6)
    i.L([(18.4, 14.4), (23.0, 14.4)], 0.6, GREEN[4])
    i.L([(18.4, 16.0), (26.0, 16.0)], 0.5, GREEN[3])
    # knobs and lamps
    i.E(19.6, 22.0, 2.3, 2.3, lit(DARK, 1, 1))
    i.L([(19.6, 22.0), (20.8, 20.6)], 0.5, WHITE[0])
    i.E(25.4, 21.0, 1.2, 1.2, lit(RED[:3], 1, 1))
    i.E(25.4, 24.2, 1.2, 1.2, lit(YELLOW[:3], 1, 1))
    return i


def snow_shovel():
    i = Icon()
    # shaft
    i.L([(9.0, 23.0), (20.0, 12.0)], 2.2, lit(ORANGE[:4], 1, 1))
    i.L([(13.0, 19.0), (15.0, 17.0)], 2.6, lit(RUBBER[:3], 1, 1))
    # D grip
    i.P([(3.0, 25.0), (7.0, 21.0), (11.0, 25.0), (7.0, 29.0)], lit(DARK, 1, 1))
    i.cut([(5.0, 25.0), (7.0, 23.0), (9.0, 25.0), (7.0, 27.0)])
    # blade
    i.P([(17.0, 9.4), (22.6, 2.4), (30.2, 5.0), (29.6, 9.4), (27.0, 12.0), (22.6, 15.0)], lit(BLUE, 1, 1))
    i.P([(18.6, 9.8), (22.6, 4.8), (25.6, 5.8), (21.4, 12.6)], lit(BLUE[:3], 1, 1), alpha=0.7)
    i.L([(21.6, 9.0), (26.6, 6.0)], 0.6, BLUE[4])
    i.L([(23.2, 10.6), (28.2, 7.6)], 0.6, BLUE[4])
    i.L([(18.0, 9.6), (22.8, 3.6), (29.4, 5.8)], 0.6, BLUE[0])
    i.E(20.2, 11.8, 0.8, 0.8, STEEL[0])
    return i


def stove():
    i = Icon()
    # flame
    i.P([(16.0, 1.0), (19.4, 5.6), (18.2, 8.6), (13.8, 8.6), (12.6, 5.6)], lit(['#bfe6ff', '#58a8f5', '#2f6fd0'], 0, 1))
    i.P([(16.0, 4.2), (17.4, 6.4), (16.8, 8.4), (15.2, 8.4), (14.6, 6.4)], '#e9f7ff')
    # pot supports and burner
    for x0, x1 in ((6.0, 10.0), (26.0, 22.0)):
        i.L([(x0, 7.6), (x1, 11.6)], 1.2, lit(STEEL, 0, 1))
    i.B(11.0, 8.4, 21.0, 11.6, lit(STEEL, 1, 0), r=0.8)
    for x in (12.6, 14.8, 17.0, 19.2):
        i.B(x - 0.4, 9.2, x + 0.4, 10.8, STEEL[4])
    i.B(14.2, 11.4, 17.8, 14.4, lit(BRASS, 1, 0))
    i.L([(18.0, 13.0), (22.6, 13.0)], 1.0, STEEL[2])
    i.E(23.4, 13.0, 1.4, 1.4, lit(RED[:3], 1, 1))
    # canister
    can = ['#b8dcff', '#62a6ee', '#2f72c6', '#1e4d92', '#143464']
    i.B(11.6, 13.8, 20.4, 16.8, lit(can[1:], 1, 0), r=1.4)
    i.B(6.4, 15.6, 25.6, 30.6, lit(can, 1, 0), r=3.6)
    i.L([(9.0, 18.4), (9.0, 27.6)], 0.9, '#e4f3ff', alpha=0.8)
    i.B(6.4, 20.0, 25.6, 25.6, lit(WHITE[:4], 1, 0))
    i.P([(13.0, 24.8), (16.0, 20.8), (19.0, 24.8)], lit(RED[1:3], 1, 1))
    i.B(6.4, 28.0, 25.6, 29.0, can[4])
    return i


def summit_flag():
    i = Icon()
    # cloth, in two waves
    i.P([(7.6, 4.0), (14.0, 2.6), (21.0, 5.0), (29.6, 3.4), (28.6, 16.6), (21.0, 18.4), (14.0, 15.8), (7.6, 17.4)], lit(RED, 1, 0.5))
    i.P([(13.0, 2.8), (17.0, 3.6), (17.0, 16.8), (13.0, 15.9)], RED[3], alpha=0.45)
    i.P([(22.6, 4.6), (26.0, 4.0), (25.6, 17.2), (22.4, 18.0)], RED[0], alpha=0.35)
    # the mountain on it
    i.P([(11.0, 14.0), (16.0, 6.4), (19.0, 10.4), (21.4, 8.0), (25.6, 14.6)], WHITE[0])
    i.P([(16.0, 6.4), (19.0, 10.4), (17.4, 11.4), (16.2, 9.6), (14.6, 11.2), (13.6, 10.0)], WHITE[2])
    i.L([(8.0, 17.4), (14.0, 15.8), (21.0, 18.4), (28.6, 16.6)], 0.7, RED[4])
    # pole
    i.L([(6.4, 3.0), (6.4, 30.4)], 2.0, lit(STEEL, 1, 0))
    i.E(6.4, 2.4, 1.7, 1.7, lit(BRASS, 1, 1))
    for y in (5.0, 16.0):
        i.B(5.2, y, 8.6, y + 1.2, DARK[1])
    i.P([(5.2, 29.0), (7.6, 29.0), (6.4, 31.4)], STEEL[3])
    return i


def tent():
    i = Icon()
    # guy lines and pegs
    i.L([(5.0, 13.0), (1.4, 27.0)], 0.5, CREAM[2])
    i.L([(27.0, 13.0), (30.6, 27.0)], 0.5, CREAM[2])
    # groundsheet
    i.P([(1.6, 26.4), (30.4, 26.4), (28.0, 30.0), (4.0, 30.0)], lit(BLUE[1:], 0, 1))
    # the fly: the lit end wall and the long side running back
    i.P([(11.0, 5.0), (27.0, 8.6), (30.2, 27.0), (20.4, 27.0)], lit(ORANGE[1:], 1, 0.4))
    i.P([(11.0, 5.0), (20.4, 27.0), (1.8, 27.0)], lit(ORANGE[:4], 0.4, 1))
    for t in (0.33, 0.66):
        x0, y0 = 11.0 + 16.0 * t, 5.0 + 3.6 * t
        x1 = 20.4 + 9.8 * t
        i.L([(x0, y0), (x1, 27.0)], 0.6, ORANGE[4])
    # door
    i.P([(11.0, 10.4), (15.2, 27.0), (6.8, 27.0)], lit(DARK[1:], 0, 1))
    i.P([(11.0, 10.4), (13.2, 19.0), (9.6, 23.0), (6.8, 27.0)], lit(ORANGE[2:], 1, 0))
    i.L([(11.0, 10.4), (9.6, 23.0)], 0.5, YELLOW[1])
    # ridge and vent
    i.L([(11.0, 5.0), (27.0, 8.6)], 0.9, YELLOW[1])
    i.L([(11.0, 5.0), (11.0, 2.4)], 0.8, STEEL[1])
    i.P([(11.0, 2.4), (15.0, 3.2), (11.0, 4.4)], RED[1])
    for x in (1.2, 30.8):
        i.L([(x, 26.0), (x, 28.6)], 0.9, STEEL[2])
    return i


def hiking_backpack():
    i = Icon()
    # rolled mat on top
    i.B(5.6, 1.6, 26.4, 8.4, lit(['#b7c7d6', '#7f95aa', '#566c82', '#3a4c60'], 0, 1), r=3.2)
    i.E(7.6, 5.0, 2.0, 3.2, lit(['#93a8bc', '#56708a', '#33475c'], 1, 1))
    i.arc(7.6, 5.0, 1.0, 1.7, 0, 300, 0.4, '#c7d5e2')
    for x in (12.4, 20.6):
        i.B(x - 0.8, 1.4, x + 0.8, 8.6, RUBBER[1])
    # shoulder straps showing at the sides
    i.L([(6.6, 10.0), (4.0, 17.0), (5.6, 26.0)], 1.6, RUBBER[1])
    i.L([(25.4, 10.0), (28.0, 17.0), (26.4, 26.0)], 1.6, RUBBER[2])
    # sack
    cloth = ['#f2a45e', '#d9742e', '#b3531d', '#863a16', '#5a2610']
    i.B(6.0, 7.8, 26.0, 30.4, lit(cloth, 1, 0.5), r=3.4)
    # lid
    i.P([(6.2, 11.0), (8.6, 7.8), (23.4, 7.8), (25.8, 11.0), (25.8, 14.0), (6.2, 14.0)], lit(cloth[:4], 1, 1))
    i.L([(6.4, 14.0), (25.6, 14.0)], 0.7, cloth[4])
    # compression straps and buckles
    for x in (11.0, 21.0):
        i.B(x - 0.8, 11.0, x + 0.8, 22.0, RUBBER[1])
        i.B(x - 1.5, 15.2, x + 1.5, 17.4, lit(STEEL, 1, 1), r=0.3)
    # front pocket
    i.B(9.2, 19.4, 22.8, 28.0, lit(cloth[1:], 1, 1), r=1.6)
    i.L([(10.2, 21.4), (21.8, 21.4)], 0.7, cloth[4])
    i.L([(15.0, 21.4), (17.6, 21.4)], 1.0, BRASS[1])
    # ice-axe loop and stitching
    i.arc(16.0, 28.6, 2.6, 1.8, 20, 160, 0.7, YELLOW[1])
    i.L([(7.6, 16.0), (7.6, 27.0)], 0.4, cloth[0], alpha=0.7)
    return i


def expedition_log():
    i = Icon()
    # pages
    i.B(6.0, 4.4, 27.6, 29.6, lit(CREAM, 0, 1), r=1.0)
    for y in (26.2, 27.4, 28.6):
        i.L([(8.0, y), (27.2, y)], 0.4, CREAM[3])
    # cover
    i.B(4.4, 2.4, 26.0, 27.0, lit(BROWN, 1, 1), r=1.4)
    i.B(4.4, 2.4, 8.4, 27.0, lit(BROWN[2:], 1, 0), r=1.2)
    i.L([(8.6, 3.0), (8.6, 26.4)], 0.5, BROWN[0])
    # corners and tooling
    for (x, y), (sx, sy) in (((26.0, 2.4), (-1, 1)), ((26.0, 27.0), (-1, -1))):
        i.P([(x, y), (x + 3.6 * sx, y), (x, y + 3.6 * sy)], lit(BRASS, 1, 1))
    i.B(11.0, 5.6, 23.6, 6.4, BRASS[2])
    i.B(11.0, 22.6, 23.6, 23.4, BRASS[2])
    # the mountain
    i.P([(10.8, 20.4), (16.0, 10.0), (18.6, 14.4), (20.6, 12.0), (24.0, 20.4)], lit(BRASS[:4], 1, 1))
    i.P([(16.0, 10.0), (18.0, 13.4), (16.8, 14.6), (15.8, 13.2), (14.6, 14.6), (14.0, 13.8)], CREAM[0])
    # bookmark and strap
    i.P([(19.6, 26.6), (22.4, 26.6), (22.4, 31.4), (21.0, 29.8), (19.6, 31.4)], lit(RED, 1, 0))
    i.B(4.0, 15.0, 9.2, 17.6, lit(DARK, 0, 1), r=0.4)
    return i


def crevasse_ladder():
    i = Icon()
    rail = ['#ffffff', '#dfe5ec', '#aab4c1', '#727d8c']
    # far rail, rungs, near rail
    i.L([(12.6, 30.0), (29.0, 4.0)], 2.6, lit(rail[1:], 1, 1))
    for k in range(5):
        t = (k + 0.5) / 5.0
        x, y = 4.2 + 16.4 * t, 28.0 - 26.0 * t
        i.L([(x, y), (x + 8.4, y + 2.0)], 1.9, lit(rail, 0, 1))
        i.L([(x + 1.0, y - 0.5), (x + 7.4, y + 1.1)], 0.5, '#ffffff')
    i.L([(4.2, 28.0), (20.6, 2.0)], 2.8, lit(rail, 1, 1))
    i.L([(4.6, 26.0), (19.8, 2.4)], 0.6, '#ffffff')
    for x, y in ((4.0, 28.6), (12.6, 30.2)):
        i.E(x, y, 1.8, 1.6, RUBBER[1])
    # the rope lashing it down
    i.L([(19.6, 3.0), (29.6, 5.0)], 1.0, ORANGE[1])
    i.L([(29.4, 5.0), (31.0, 9.4)], 0.9, ORANGE[2])
    return i


ICONS = {
    'ice_axe': ice_axe, 'climbing_rope': climbing_rope, 'fixed_rope': fixed_rope, 'piton': piton,
    'crampon_boots': crampon_boots, 'down_jacket': down_jacket, 'down_trousers': down_trousers,
    'climbing_helmet': climbing_helmet, 'expedition_helmet': expedition_helmet, 'glacier_goggles': glacier_goggles,
    'oxygen_mask': oxygen_mask, 'oxygen_canister': oxygen_canister, 'thermos': thermos, 'radio': radio,
    'snow_shovel': snow_shovel, 'stove': stove, 'summit_flag': summit_flag, 'tent': tent,
    'hiking_backpack': hiking_backpack, 'expedition_log': expedition_log, 'crevasse_ladder': crevasse_ladder,
}
for _step in range(8):
    ICONS['altimeter_%d' % _step] = (lambda s: lambda: altimeter(s))(_step)


def main():
    made = {}
    for name, fn in ICONS.items():
        made[name] = fn().finish()
        made[name].save(os.path.join(OUT, name + '.png'))
    if len(sys.argv) > 1:
        names = [n for n in made if not n.startswith('altimeter_') or n == 'altimeter_2']
        cols, k = 6, 5
        cell = N * k + 12
        sheet = Image.new('RGBA', (cols * cell, ((len(names) + cols - 1) // cols) * cell), (139, 139, 139, 255))
        for n, name in enumerate(names):
            big = made[name].resize((N * k, N * k), Image.NEAREST)
            sheet.alpha_composite(big, ((n % cols) * cell + 6, (n // cols) * cell + 6))
        sheet.save(sys.argv[1])
    print('%d icons' % len(made))


if __name__ == '__main__':
    main()
