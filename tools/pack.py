"""Paints the Hiking Backpack: the worn model's texture and the inventory icon. Run: python3 tools/pack.py"""
import os

from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "assets", "megamountain", "textures")

CANVAS = [(196, 92, 44), (176, 78, 38), (150, 62, 32), (120, 48, 28)]  # orange pack cloth, light to dark
MAT = [(92, 132, 150), (76, 112, 130), (60, 92, 110)]  # rolled sleeping mat
STRAP = [(70, 66, 62), (52, 49, 47), (38, 36, 35)]
BUCKLE = (212, 204, 180)


def noise(x, y, seed=0):
    h = (x * 374761393 + y * 668265263 + seed * 2147483647) & 0xFFFFFFFF
    h = (h ^ (h >> 13)) * 1274126177 & 0xFFFFFFFF
    return ((h ^ (h >> 16)) & 0xFF) / 255.0


def faces(u, v, w, h, d):
    """The six face rectangles of a box unwrapped at (u, v), as Minecraft lays them out."""
    return {
        "top": (u + d, v, w, d),
        "bottom": (u + d + w, v, w, d),
        "east": (u, v + d, d, h),
        "north": (u + d, v + d, w, h),
        "west": (u + d + w, v + d, d, h),
        "south": (u + d + w + d, v + d, w, h),
    }


def fill(img, rect, ramp, seed, edge=True):
    x0, y0, w, h = rect
    for y in range(h):
        for x in range(w):
            n = noise(x0 + x, y0 + y, seed)
            i = 1 if n < 0.7 else 0
            if n < 0.12:
                i = 2
            if edge and (x in (0, w - 1) or y in (0, h - 1)) and min(w, h) > 2:
                i = min(len(ramp) - 1, i + 1)
            img.putpixel((x0 + x, y0 + y), ramp[i] + (255,))


def model():
    img = Image.new("RGBA", (64, 32), (0, 0, 0, 0))
    sack = faces(0, 0, 7, 10, 4)
    for r in sack.values():
        fill(img, r, CANVAS, 1)
    # The back of the sack (south, away from the climber): a seam and two compression straps with buckles.
    sx, sy, sw, sh = sack["south"]
    for y in (2, 5):
        for x in range(sw):
            img.putpixel((sx + x, sy + y), STRAP[1] + (255,))
        img.putpixel((sx + sw // 2, sy + y), BUCKLE + (255,))
    for r in faces(0, 14, 8, 3, 3).values():
        fill(img, r, MAT, 2)
    mat = faces(0, 14, 8, 3, 3)
    for name in ("top", "south", "north", "bottom"):
        x0, y0, w, h = mat[name]
        for x in (1, w - 2):
            for y in range(h):
                img.putpixel((x0 + x, y0 + y), STRAP[1] + (255,))
    pocket = faces(22, 0, 5, 5, 1)
    for r in pocket.values():
        fill(img, r, CANVAS[1:], 3)
    px, py, pw, ph = pocket["south"]
    for x in range(pw):
        img.putpixel((px + x, py + 1), CANVAS[3] + (255,))
    img.putpixel((px + pw // 2, py + 1), BUCKLE + (255,))
    for u in (22, 28):
        for r in faces(u, 6, 1, 4, 2).values():
            fill(img, r, CANVAS[1:], 4)
    for u, v, w, h, d in ((34, 0, 1, 9, 1), (38, 0, 1, 9, 1), (22, 12, 1, 1, 6), (36, 12, 1, 1, 6)):
        for r in faces(u, v, w, h, d).values():
            fill(img, r, STRAP, 5, edge=False)
    for u in (34, 38):
        x0, y0, w, h = faces(u, 0, 1, 9, 1)["north"]
        img.putpixel((x0, y0 + 6), BUCKLE + (255,))
    path = os.path.join(ROOT, "models", "hiking_backpack.png")
    img.save(path)
    return path


ICON = [
    "................",
    ".....mmmmmm.....",
    "....mMMMMMMm....",
    "....mmmmmmmm....",
    "....sOOOOOOs....",
    "...sOooooooOs...",
    "...sOoKKKKoOs...",
    "...sOoooboodDs..",
    "..dsOooooooodD..",
    "..dDOoKKKKoodD..",
    "..dDOodddbodDD..",
    "..dDOoddddodDD..",
    "..dDOoooooodDD..",
    "...dDOoooooDd...",
    "....dDDDDDDd....",
    "................",
]
KEY = {
    "m": MAT[2], "M": MAT[0], "s": STRAP[1], "K": STRAP[1], "b": BUCKLE,
    "O": CANVAS[0], "o": CANVAS[1], "d": CANVAS[2], "D": CANVAS[3],
}


def icon():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(ICON):
        for x, ch in enumerate(row):
            if ch != ".":
                img.putpixel((x, y), KEY[ch] + (255,))
    path = os.path.join(ROOT, "item", "hiking_backpack.png")
    img.save(path)
    return path


if __name__ == "__main__":
    print(model())
    print(icon())
