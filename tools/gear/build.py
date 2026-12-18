"""Worn expedition gear: geometry, textures and previews.

Run from the repository root:  python tools/gear/build.py [preview-dir]
Rewrites ArmorModels.java and the armor textures; with a directory, also drops preview renders there.
"""
import os
import sys

sys.path.insert(0, os.path.dirname(__file__))
from gear import Model, Ramp, h2, sheet  # noqa: E402

ROOT = os.path.join(os.path.dirname(__file__), "..", "..")
TEX = os.path.join(ROOT, "src/main/resources/assets/megamountain/textures/models/armor")
JAVA = os.path.join(ROOT, "src/main/java/megamountain/client/ArmorModels.java")

RED = Ramp("#3f0a10", "#5e1114", "#821a17", "#a8261b", "#c93a22", "#e25732", "#f27f52")
BLACK = Ramp("#0b0c0f", "#14161a", "#1d2026", "#282c34", "#353a44", "#474d59")
YELLOW = Ramp("#5c4107", "#86640a", "#b48d10", "#d9b21b", "#f0d03f", "#fbe77c")
ORANGE = Ramp("#6e2c06", "#9c4209", "#cc5f0e", "#ee8219", "#ffa638", "#ffcb6e")
STEEL = Ramp("#2b3038", "#444b56", "#636d7a", "#8893a0", "#b0bac5", "#d8dfe7", "#f3f6f9")
WHITE = Ramp("#7b8592", "#a0aab6", "#c2c9d2", "#dde2e8", "#eef1f4", "#ffffff")
RUBBER = Ramp("#17191d", "#24272d", "#33373f", "#454a54", "#595f6a")
BLUE = Ramp("#0a2442", "#103a66", "#18558e", "#2575ba", "#4d9ddb", "#8cc4ee")
LENS = Ramp("#4c1600", "#8e3000", "#cf5a00", "#f58a12", "#ffbd4a", "#ffe9a8", "#fffbe6")
CLEAR = (0, 0, 0, 0)


def tone(ramp, base, grain=0.10):
    def f(t):
        return ramp.at(base + t.light() + (h2(t.tu, t.tv) - 0.5) * grain, (t.tu, t.tv))

    return f


def puff(ramp, base=0.55, grain=0.10):
    """A down baffle: lit along its top, shadowed into the seam below it."""

    def f(t):
        if t.face in ("top", "bottom"):
            return ramp.at(base + t.light() + 0.06, (t.tu, t.tv))
        k = t.Y / max(1, t.h - 1)
        v = base + 0.17 - 0.36 * k
        fw = t.w if t.face in ("front", "back") else t.d
        if t.u == 0 or t.u == fw - 1:
            v -= 0.07
        return ramp.at(v + t.light() + (h2(t.tu, t.tv) - 0.5) * grain, (t.tu, t.tv))

    return f


def over(base, *layers):
    """Paint with the last layer that has something to say about the texel."""

    def f(t):
        for layer in reversed(layers):
            c = layer(t)
            if c is not None:
                return c
        return base(t)

    return f


def where(test, paint):
    return lambda t: paint(t) if test(t) else None


def flat(ramp, v):
    return lambda t: ramp.at(v)


def zipper(col, pull_row=None):
    """Storm flap and teeth down the front."""

    def f(t):
        if t.face != "front":
            return None
        if t.X == col:
            if pull_row is not None and t.Y == pull_row:
                return YELLOW.at(0.8)
            return STEEL.at(0.45 if t.Y % 2 else 0.25)
        if t.X == col - 1:
            return BLACK.at(0.45)
        return None

    return f


# --------------------------------------------------------------------------------------------- down suit


def jacket():
    m = Model("down_jacket")
    seam = over(tone(RED, 0.1, 0.04), where(lambda t: t.face == "top" or t.Y == 0, tone(BLACK, 0.5, 0.04)))
    side = where(lambda t: t.face in ("left", "right") and 1 <= t.Z <= 2, puff(BLACK, 0.5))
    m.add("body", -4, 0, -2, 8, 12, 4, seam, inf=0.75)
    ring = (1.1, -0.18, 1.1)

    def logo(t):
        # A small white summit on the back of the yoke.
        if t.face == "back" and (t.X, t.Y) in ((3, 1), (4, 1), (2, 2), (3, 2), (4, 2), (5, 2)):
            return WHITE.at(0.9)
        if t.face == "front" and t.Y == 1 and t.X in (5, 6):
            return WHITE.at(0.8)
        return None

    m.add("body", -4, 0, -2, 8, 3, 4, over(puff(BLACK, 0.55), zipper(4, 1), logo), inf=ring)

    def pockets(t):
        if t.face == "front" and t.Y == 1 and t.X in (1, 2, 6):
            return BLACK.at(0.35)
        return None

    m.add("body", -4, 3, -2, 8, 3, 4, over(puff(RED), side, zipper(4), pockets), inf=ring)
    m.add("body", -4, 6, -2, 8, 3, 4, over(puff(RED, 0.52), side, zipper(4)), inf=ring)

    def hem(t):
        if t.face not in ("top", "bottom") and t.Y == 2:
            return BLACK.at(0.3 + 0.2 * (t.u % 2))
        return None

    m.add("body", -4, 9, -2, 8, 3, 4, over(puff(RED, 0.5), side, zipper(4), hem), inf=ring)
    # Chest pocket standing proud of the left breast.
    m.add("body", 0.9, 3.4, -4.1, 2, 2, 1, over(tone(BLACK, 0.55), where(lambda t: t.face == "front" and t.Y == 0, flat(STEEL, 0.5))), inf=(0.1, 0.0, -0.2))

    def hood(t):
        c = puff(RED, 0.5)(t)
        if t.face == "back" and t.Y == 0:
            return BLACK.at(0.5)
        if t.face == "top":
            return BLACK.at(0.6) if 1 <= t.X <= 5 and t.Z == 0 else RED.at(0.7, (t.tu, t.tv))
        return c

    # The hood, rolled down behind the neck.
    m.add("body", -4, -2.0, 3.2, 8, 3, 2, hood, inf=(0.2, 0.2, 0.3))

    sleeve = (0.95, -0.18, 0.95)
    m.both("right_arm", -3, -2, -2, 4, 10, 4, seam, inf=0.6)

    def patch(t):
        # Expedition patch on the outside of the shoulder.
        if t.face == "right" and 1 <= t.Z <= 2 and 1 <= t.Y <= 2:
            return (WHITE if t.Y == 1 else BLUE).at(0.75)
        return None

    m.both("right_arm", -3, -2, -2, 4, 3, 4, over(puff(BLACK, 0.55), patch), inf=sleeve)
    stripe = where(lambda t: t.face == "right" and 1 <= t.Z <= 2, puff(BLACK, 0.5))
    m.both("right_arm", -3, 1, -2, 4, 3, 4, over(puff(RED), stripe), inf=sleeve)
    m.both("right_arm", -3, 4, -2, 4, 3, 4, over(puff(RED, 0.5), stripe), inf=sleeve)

    def cuff(t):
        if t.face == "right" and t.Z in (1, 2):
            return ORANGE.at(0.65)
        return BLACK.at(0.3 + 0.18 * (t.u % 2))

    m.both("right_arm", -3, 7, -2, 4, 1, 4, cuff, inf=(0.75, 0.0, 0.75))

    def mitt(t):
        if t.face == "left":
            return tone(Ramp("#4a3520", "#6b4d2c", "#8a6739", "#a98349"), 0.5, 0.3)(t)  # leather palm
        if t.face == "bottom":
            return BLACK.at(0.25)
        c = puff(BLACK, 0.6)(t)
        if t.face == "right" and t.Y == 0 and 1 <= t.Z <= 2:
            return RED.at(0.7)
        if t.Y == 0 and t.face in ("front", "back"):
            return BLACK.at(0.75)
        return c

    m.both("right_arm", -3, 7.8, -2, 4, 3, 4, mitt, inf=(0.85, -0.25, 0.85))
    m.both("right_arm", -1.6, 8.0, -3.9, 1, 2, 1, tone(BLACK, 0.6), inf=(0.1, -0.1, 0.0))  # thumb
    return m.pack()


def trousers(o):
    """o: how far the harness has to stand off the body to clear what is worn under it."""
    m = Model("down_trousers")
    seam = tone(RED, 0.1, 0.04)

    def bib(t):
        brace = t.X in (1, 6)
        if t.face == "front":
            if t.Y >= 5:
                c = puff(RED, 0.5)(t) if t.Y < 10 else tone(RED, 0.42)(t)
                if t.Y == 5:
                    return BLACK.at(0.45)
                if t.X in (3, 4) and t.Y >= 6:
                    return (STEEL.at(0.3 + 0.2 * (t.Y % 2))) if t.X == 4 else BLACK.at(0.4)
                return RED.at(0.3 + 0.5 * (1 - ((t.Y - 5) % 3) / 2.0) * 0.6 + 0.1, (t.tu, t.tv))
            if brace:
                return STEEL.at(0.6) if t.Y == 4 else BLACK.at(0.5 - 0.1 * (t.Y % 2))
            return CLEAR
        if t.face == "back":
            if t.Y >= 7:
                return RED.at(0.3 + 0.5 * (1 - ((t.Y - 7) % 3) / 2.0) * 0.6, (t.tu, t.tv))
            # Braces cross between the shoulder blades.
            x = t.X if t.Y < 2 else (t.X + (1 if t.X < 4 else -1) * min(2, (t.Y - 1) // 2))
            if (t.Y < 2 and brace) or (t.Y >= 2 and x in (1, 6)):
                return BLACK.at(0.5 - 0.1 * (t.Y % 2))
            return CLEAR
        if t.face == "top":
            return BLACK.at(0.55) if brace else CLEAR
        if t.face in ("left", "right"):
            if t.Y >= 6:
                return (BLACK if 1 <= t.Z <= 2 else RED).at(0.3 + 0.5 * (1 - ((t.Y - 6) % 3) / 2.0) * 0.6, (t.tu, t.tv))
            return CLEAR
        return RED.at(0.2)

    m.add("body", -4, 0, -2, 8, 12, 4, bib, inf=0.4)

    def belt(t):
        if t.face in ("top", "bottom"):
            return BLUE.at(0.35)
        c = BLUE.at(0.62 - 0.22 * t.Y + (0.08 if t.u % 2 else 0))
        if t.face == "front" and t.X in (3, 4):
            return STEEL.at(0.8 if t.Y == 0 else 0.5)
        if t.face in ("left", "right") and t.Z in (1, 2) and t.Y == 1:
            return ORANGE.at(0.6)  # gear loops
        return c

    m.add("body", -4, 9.2, -2, 8, 2, 4, belt, inf=(o, -0.2, o))
    # Belay loop hanging from the buckle.
    m.add("body", -0.5, 10.6, -3.0 - o, 1, 2, 1, tone(ORANGE, 0.6), inf=(0.0, 0.0, -0.2))

    def ring(t):
        if t.face in ("left", "right"):
            inside = 0 < t.u < 2 and 0 < t.v < 3
            if inside:
                return CLEAR
            return STEEL.at(0.75 if (t.u == 0 or t.v == 0) else 0.45)
        return STEEL.at(0.6)

    # Carabiners clipped to the right gear loop, an ice screw on the left.
    m.add("body", -5.0 - o, 10.6, -1.6, 1, 4, 3, ring, inf=(-0.3, 0.0, 0.0))
    m.add("body", -5.0 - o, 10.9, -0.2, 1, 4, 3, over(ring, where(lambda t: t.face in ("left", "right") and t.v == 0, flat(ORANGE, 0.7))), inf=(-0.3, 0.0, 0.0), rot=(0.0, 0.5, 0.0), pivot=(-4.5 - o, 10.9, 1.0))

    def screw(t):
        if t.Y == 0:
            return ORANGE.at(0.65)
        return STEEL.at(0.75 if t.Y % 2 else 0.4)

    m.add("body", 4.1 + o, 10.6, -0.6, 1, 5, 1, screw, inf=(-0.15, 0.0, -0.15))

    leg = (0.72, -0.18, 0.72)
    m.both("right_leg", -2, 0, -2, 4, 12, 4, seam, inf=0.42)
    zipside = where(lambda t: t.face == "right" and 1 <= t.Z <= 2, puff(BLACK, 0.5))
    m.both("right_leg", -2, 0, -2, 4, 3, 4, over(puff(RED, 0.52), zipside), inf=leg)
    m.both("right_leg", -2, 3, -2, 4, 3, 4, over(puff(RED, 0.5), zipside), inf=leg)

    def knee(t):
        if t.face == "front" and 0 < t.Y:
            return BLACK.at(0.55 - 0.15 * t.Y + (0.1 if (t.X + t.Y) % 2 else 0))
        return None

    m.both("right_leg", -2, 6, -2, 4, 3, 4, over(puff(RED, 0.48), zipside, knee), inf=leg)
    m.both("right_leg", -2, 9, -2, 4, 3, 4, over(puff(BLACK, 0.5), where(lambda t: t.Y == 2 and t.face not in ("top", "bottom"), flat(BLACK, 0.2))), inf=leg)

    def loop(t):
        if t.face in ("top", "bottom"):
            return BLUE.at(0.3)
        return BLUE.at(0.55 + (0.1 if t.u % 2 else 0))

    m.both("right_leg", -2, 1.2, -2, 4, 1, 4, loop, inf=(0.95, -0.05, 0.95))
    return m.pack()


def boots():
    m = Model("crampon_boots")

    def gaiter(t):
        if t.face in ("top", "bottom"):
            return BLACK.at(0.3)
        if t.Y == 0:
            return BLACK.at(0.6 if t.u % 2 else 0.45)  # drawcord collar
        if t.Y == 1 and t.face == "right" and t.Z in (1, 2):
            return ORANGE.at(0.75)  # cord lock
        c = YELLOW.at(0.78 - 0.07 * t.Y + t.light() + (h2(t.tu, t.tv) - 0.5) * 0.1, (t.tu, t.tv))
        if t.face == "front":
            if t.X == 2:
                return STEEL.at(0.3 + 0.25 * (t.Y % 2))
            if t.X == 1:
                return BLACK.at(0.45)
        if t.face == "back" and t.X in (1, 2):
            return BLACK.at(0.45)
        if t.face == "right" and t.Y == 2 and t.Z in (1, 2):
            return BLACK.at(0.3)  # maker's mark
        return c

    m.both("right_leg", -2, 6.2, -2, 4, 4, 4, gaiter, inf=(0.85, 0.0, 0.85))

    def shell(t):
        if t.face in ("top",):
            return YELLOW.at(0.7)
        if t.face == "bottom":
            return BLACK.at(0.15)
        if t.Y == 2:
            return BLACK.at(0.3 + 0.1 * (t.u % 2))  # rubber rand
        if t.Y == 1:
            return BLACK.at(0.5) if t.face in ("back",) or (t.face in ("left", "right") and t.Z >= 2) else YELLOW.at(0.55 + t.light())
        return YELLOW.at(0.66 + t.light(), (t.tu, t.tv))

    m.both("right_leg", -2, 9.0, -2, 4, 3, 4, shell, inf=(1.0, 0.0, 1.0))

    def toe(t):
        if t.face == "top":
            return BLACK.at(0.5) if t.Z == 0 else YELLOW.at(0.75)
        if t.face == "bottom":
            return BLACK.at(0.15)
        return BLACK.at(0.45 if t.Y == 0 else 0.28)

    m.both("right_leg", -2, 10.0, -4.4, 4, 2, 2, toe, inf=(0.95, 0.0, 0.0))

    def crampon(t):
        if t.face in ("top", "bottom"):
            return CLEAR
        fw = t.w if t.face in ("front", "back") else t.d
        if t.Y == 0:
            return STEEL.at(0.82 if t.u % 3 else 0.55)
        return STEEL.at(0.62) if t.u % 2 == 0 or t.u == fw - 1 else CLEAR

    # Frame and down points, standing just proud of the sole all round.
    m.both("right_leg", -2, 10.55, -4.4, 4, 2, 7, crampon, inf=(1.3, -0.35, 0.25))
    point = tone(STEEL, 0.72, 0.2)
    for x in (-2.6, 0.6):
        m.both("right_leg", x, 11.0, -6.3, 1, 1, 2, point, inf=(-0.2, -0.25, 0.0), rot=(0.42, 0.0, 0.0), pivot=(x + 0.5, 11.5, -4.4))

    def strap(t):
        if t.face in ("top", "bottom"):
            return ORANGE.at(0.4)
        if t.face == "right" and t.Z in (1, 2):
            return STEEL.at(0.75 if t.Z == 1 else 0.5)  # buckle
        return ORANGE.at(0.68 + t.light() + (0.1 if t.u % 2 else 0))

    m.both("right_leg", -2, 8.7, -2, 4, 1, 4, strap, inf=(1.2, -0.15, 1.2))
    # Toe strap crossing the forefoot.
    m.both("right_leg", -2, 9.55, -4.0, 4, 1, 1, strap, inf=(1.1, -0.2, -0.1))
    return m.pack()


# ------------------------------------------------------------------------------------------------ headgear


def goggles(m):
    def band(t):
        if t.face in ("top", "bottom"):
            return BLACK.at(0.35)
        if t.face == "front":
            return BLACK.at(0.3)
        c = BLACK.at(0.55 if t.Y == 0 else 0.4)
        if t.face == "back" and t.X in (3, 4):
            return STEEL.at(0.55)  # adjuster
        if t.face in ("left", "right") and t.Z in (3, 4):
            return ORANGE.at(0.72 if t.Y == 0 else 0.55)
        return c

    m.add("head", -4, -6.0, -4, 8, 2, 8, band, inf=(0.35, -0.2, 0.35))

    def frame(t):
        if t.face == "front":
            if t.edge() == 0:
                # Rounded outer corners and the cut-out over the nose.
                if (t.u in (0, 7) and t.v in (0, 3)) or (t.v == 3 and t.u in (3, 4)):
                    return CLEAR
                return BLACK.at(0.45 if t.v else 0.6)
            if t.v == 2 and t.u in (3, 4):
                return BLACK.at(0.4)
            d = (t.u - 1) + (t.v - 1) * 2
            v = 0.72 - 0.11 * d
            if (t.u, t.v) in ((1, 1), (2, 1), (5, 1)):
                v = 0.95
            return LENS.at(v)
        if t.face == "top":
            return BLACK.at(0.25 if t.X % 2 else 0.55)  # vent foam
        if t.face in ("left", "right"):
            return ORANGE.at(0.65) if 1 <= t.Y <= 2 else BLACK.at(0.45)
        return BLACK.at(0.3)

    m.add("head", -4, -6.6, -5.35, 8, 4, 1, frame, inf=(0.25, -0.1, 0.0))


def mask(m, o):
    def cup(t):
        if t.face == "front":
            if t.edge() == 0 and (t.u in (0, 3)) and t.v == 0:
                return CLEAR
            return RUBBER.at(0.75 - 0.15 * t.v)
        if t.face == "top":
            return RUBBER.at(0.8)
        return RUBBER.at(0.5 - 0.1 * t.Y)

    m.add("head", -2, -3.2, -5.7, 4, 3, 2, cup, inf=(0.2, 0.0, -0.15))

    def valve(t):
        if t.face == "front":
            return STEEL.at(0.85 if t.v == 0 else 0.5)
        return BLACK.at(0.5)

    m.add("head", -1, -2.6, -6.5, 2, 2, 1, valve, inf=(-0.1, -0.1, 0.0))
    port = over(tone(YELLOW, 0.7), where(lambda t: t.face in ("left", "right"), flat(BLACK, 0.3)))
    m.add("head", -3.3, -2.3, -5.4, 1, 1, 1, port, inf=(0.0, 0.1, 0.0))
    m.add("head", 2.3, -2.3, -5.4, 1, 1, 1, port, inf=(0.0, 0.1, 0.0))

    def strap(t):
        if t.face in ("top", "bottom", "front"):
            return BLACK.at(0.3)
        return BLACK.at(0.5 + (0.1 if t.u % 2 else 0))

    m.add("head", -4, -2.6, -4, 8, 1, 8, strap, inf=(0.3, -0.1, 0.3))

    def hose(t):
        k = t.Y if t.face not in ("top", "bottom") else t.Z
        return RUBBER.at(0.85 if k % 2 == 0 else 0.3)

    def hose_z(t):
        k = t.Z if t.face not in ("front", "back") else t.Y
        return RUBBER.at(0.85 if k % 2 == 0 else 0.3)

    # Breathing hose: off the mask, down the chest, over the right shoulder to the regulator.
    m.add("head", -0.5, -1.0, -6.3, 1, 2, 1, hose, inf=(0.0, 0.0, 0.0), rot=(0.0, 0.0, 0.5), pivot=(0.0, -1.0, -5.8))
    m.add("body", -3.3, -0.4 - o * 0.4, -3.1 - o, 1, 4, 1, hose, inf=(0.0, 0.0, 0.0))
    m.add("body", -3.3, -1.2 - o, -2.6 - o, 1, 1, 6, hose_z, inf=(0.0, 0.0, o + 0.3))
    m.add("body", -3.3, -0.6 - o * 0.4, 2.4 + o, 1, 2, 1, hose, inf=(0.0, 0.0, 0.0))

    def rig(t):
        col = t.X in (1, 6)
        web = BLACK.at(0.5 - 0.12 * ((t.u + t.v) % 2))
        if t.face == "front":
            if col and t.Y <= 8:
                return STEEL.at(0.6) if t.Y == 8 else (ORANGE.at(0.65) if t.Y == 2 else web)
            if t.Y == 4 and 1 < t.X < 6:
                return STEEL.at(0.7) if t.X in (3, 4) else web  # sternum strap
            return CLEAR
        if t.face == "back":
            if col and t.Y <= 9:
                return web
            if t.Y in (3, 8) and 1 < t.X < 6:
                return web
            return CLEAR
        if t.face == "top":
            return web if col else CLEAR
        if t.face in ("left", "right"):
            return web if t.Y == 8 else CLEAR
        return CLEAR

    m.add("body", -4, 0, -2, 8, 12, 4, rig, inf=o + 0.12)

    def bottle(t):
        if t.face == "top":
            return YELLOW.at(0.9)
        if t.face == "bottom":
            return BLACK.at(0.2)
        edge = (t.u == 0 or t.u == 2)
        if t.Y >= 6:
            return BLACK.at((0.35 if edge else 0.55) - 0.05 * (t.Y - 6))  # carrier sleeve
        if t.Y in (1, 4):
            return BLACK.at(0.25 if edge else 0.4)
        if t.face == "back" and t.Y in (2, 3) and t.u == 1:
            return WHITE.at(0.9) if t.Y == 2 else BLUE.at(0.7)  # label
        return YELLOW.at(0.5 if edge else 0.85, (t.tu, t.tv))

    m.add("body", -1.5, 1.2, 2.25 + o, 3, 9, 3, bottle, inf=(0.0, 0.0, 0.0))
    m.add("body", -1.0, 0.2, 2.75 + o, 2, 1, 2, tone(STEEL, 0.6, 0.2), inf=(0.0, 0.0, 0.0))

    def regulator(t):
        if t.face == "back" and t.u == 1:
            return WHITE.at(0.95)  # pressure gauge
        if t.face == "top":
            return BLACK.at(0.6) if t.X != 1 else ORANGE.at(0.7)
        return BLACK.at(0.45)

    m.add("body", -1.5, -0.8, 2.6 + o, 3, 1, 2, regulator, inf=(0.0, 0.0, 0.1))


def helmet(m):
    stripe = lambda t: t.X in (3, 4)

    def shell(t):
        if t.face == "bottom":
            return BLACK.at(0.2)
        if t.face == "top":
            if stripe(t):
                return ORANGE.at(0.75)
            return WHITE.at(0.86, (t.tu, t.tv))
        if t.Y == 3:
            return ORANGE.at(0.45) if t.face in ("front", "back") and stripe(t) else WHITE.at(0.42 + t.light())  # rim
        if t.Y == 2:
            # Headlamp band and its clips.
            fw = t.w if t.face in ("front", "back") else t.d
            return ORANGE.at(0.7) if t.u in (1, fw - 2) and t.face in ("left", "right") else BLACK.at(0.45)
        if t.face in ("front", "back") and stripe(t):
            return ORANGE.at(0.7 - 0.08 * t.Y)
        if t.face in ("left", "right") and t.Y == 1 and t.Z in (2, 3, 5):
            return STEEL.at(0.15)  # vents
        return WHITE.at(0.82 - 0.1 * t.Y + t.light(), (t.tu, t.tv))

    m.add("head", -4, -8.3, -4, 8, 4, 8, shell, inf=(0.75, 0.3, 0.75))

    def crown(t):
        if t.face == "top":
            if t.X in (2, 3):
                return ORANGE.at(0.82)
            if t.X in (1, 4) and t.Z in (1, 2, 4):
                return STEEL.at(0.15)  # vent slots
            return WHITE.at(0.95)
        if t.face in ("front", "back") and t.X in (2, 3):
            return ORANGE.at(0.72)
        return WHITE.at(0.78 + t.light())

    m.add("head", -3, -10.0, -3, 6, 1, 6, crown, inf=(0.55, -0.1, 0.55))

    def lamp(t):
        if t.face == "front":
            if t.edge() == 0:
                return BLACK.at(0.5)
            return Ramp("#b8a44a", "#fff3a8", "#ffffff").at(0.4 + 0.5 * (t.u == 1))
        if t.face == "top":
            return BLACK.at(0.65)
        return BLACK.at(0.4)

    m.add("head", -2, -8.4, -5.9, 4, 3, 1, lamp, inf=(-0.25, -0.3, 0.15), rot=(0.12, 0.0, 0.0), pivot=(0.0, -7.0, -4.9))
    m.add("head", -1, -5.6, 4.6, 2, 1, 1, tone(BLACK, 0.5), inf=(0.1, 0.1, -0.2))  # fit dial
    web = lambda t: BLACK.at(0.5 if t.Y % 2 else 0.38)
    for x in (-4.75, 3.75):
        m.add("head", x, -4.2, -1.5, 1, 4, 1, web, inf=(-0.3, 0.1, 0.0), rot=(0.25, 0.0, 0.0), pivot=(x + 0.5, -4.2, -1.0))
    m.add("head", -4, -0.75, -2.55, 8, 1, 1, over(lambda t: BLACK.at(0.45), where(lambda t: t.face in ("front", "bottom") and t.X in (3, 4), flat(STEEL, 0.6))), inf=(0.45, -0.3, -0.1))


def build(name, o=0.0):
    if name == "down_jacket":
        return jacket()
    if name == "down_trousers":
        return trousers(0.75 + o)
    if name == "crampon_boots":
        return boots()
    m = Model(name)
    if name in ("climbing_helmet", "expedition_helmet"):
        helmet(m)
    goggles(m)
    if name in ("oxygen_mask", "expedition_helmet"):
        mask(m, 0.1 + o)
    return m.pack()


NAMES = ["down_jacket", "down_trousers", "crampon_boots", "glacier_goggles", "oxygen_mask", "climbing_helmet", "expedition_helmet"]
# Pieces with something strapped round the torso come in a second cut that clears the down jacket.
OVER = {"down_trousers": 0.5, "oxygen_mask": 1.1, "expedition_helmet": 1.1}

HEADER = """package megamountain.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Worn gear geometry. Generated by tools/gear/build.py together with the armor textures; edit the gear there,
 * not here.
 */
public final class ArmorModels {
   private ArmorModels() {
   }
"""


def main():
    preview = sys.argv[1] if len(sys.argv) > 1 else None
    java, built = [HEADER], {}
    for name in NAMES:
        m = build(name)
        img = m.texture()
        for layer in (1, 2):
            img.save(os.path.join(TEX, f"{name}_layer_{layer}.png"))
        java.append(m.java())
        built[name] = (m, img)
        if name in OVER:
            v = build(name, OVER[name])
            assert [b.uv for b in v.boxes] == [b.uv for b in m.boxes] and v.height == m.height
            java.append(v.java(name + "_over"))
            built[name + "_over"] = (v, img)
        print(name, m.width, m.height, len(m.boxes))
    with open(JAVA, "w") as f:
        f.write("\n\n".join(java) + "\n}\n")
    if preview:
        os.makedirs(preview, exist_ok=True)
        kit = [built[n] for n in ("down_jacket", "down_trousers_over", "crampon_boots", "expedition_helmet_over")]
        sheet(kit, os.path.join(preview, "kit.png"))
        sheet([built[n] for n in ("down_trousers", "crampon_boots", "oxygen_mask")], os.path.join(preview, "light.png"))
        sheet([built[n] for n in ("down_jacket", "down_trousers_over", "crampon_boots", "climbing_helmet")], os.path.join(preview, "helmet.png"))
        sheet([built["glacier_goggles"]], os.path.join(preview, "goggles.png"))
        head = dict(scale=26, size=(360, 400), oy=0.72, views=((25, 8), (-40, 8), (90, 5), (180, 8)))
        sheet([built["expedition_helmet_over"]], os.path.join(preview, "head.png"), **head)


if __name__ == "__main__":
    main()
