"""Bakes the held (3D) item and block models' textures up to the level of detail of the worn gear.

    python3 tools/detail.py                # rewrites the models and textures listed in MODELS
    python3 tools/detail.py preview.png    # also renders every model before and after

The models were built from boxes that all sample a few flat swatches of one small texture, so every face of a
part looked the same. This gives each distinct face its own patch of a larger texture, at twice the texel density,
and works it over: the grain of the material, a lit and a shaded edge so the boxes read as solid parts, and a
slight fall-off down the sides. A model already baked (its texture is no longer 32 pixels) is left alone.
"""
import json
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw

ASSETS = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'megamountain')
# model files sharing one '#t' texture; the first of a group decides the layout
MODELS = [
    ['item/ice_axe_3d'], ['item/oxygen_canister_3d'], ['item/piton_3d'], ['item/snow_shovel_3d'], ['item/thermos_3d'],
    ['item/altimeter_3d_%d' % i for i in range(8)],
    ['block/piton'], ['block/radio'], ['block/stove'], ['block/tent'],
]
PX = 4  # texels per model unit after baking; the originals had 2


def noise(x, y, seed):
    n = (x * 374761393 + y * 668265263 + seed * 2147483647) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFF) / 65535.0


def default_uv(el, side):
    (x1, y1, z1), (x2, y2, z2) = el['from'], el['to']
    return {
        'north': [16 - x2, 16 - y2, 16 - x1, 16 - y1], 'south': [x1, 16 - y2, x2, 16 - y1],
        'west': [z1, 16 - y2, z2, 16 - y1], 'east': [16 - z2, 16 - y2, 16 - z1, 16 - y1],
        'up': [x1, z1, x2, z2], 'down': [x1, 16 - z2, x2, 16 - z1],
    }[side]


def load(name):
    with open(os.path.join(ASSETS, 'models', name + '.json')) as f:
        return json.load(f)


def texture_path(model):
    ref = model['textures']['t']
    return os.path.join(ASSETS, 'textures', ref.split(':')[1] + '.png')


def work(patch, side, seed):
    """One face: grain, a lit top-left and shaded bottom-right edge, and the sides darkening downwards."""
    a = np.asarray(patch, dtype=float)
    h, w = a.shape[:2]
    rgb = a[..., :3]
    lum = np.ones((h, w))
    for y in range(h):
        for x in range(w):
            lum[y, x] += (noise(x // 1, y // 1, seed) - 0.5) * 0.09
    if side not in ('up', 'down') and h >= 6:
        lum *= np.linspace(1.05, 0.93, h)[:, None]
    if w >= 4 and h >= 4:
        lum[0, :] *= 1.16
        lum[:, 0] *= 1.10
        lum[-1, :] *= 0.76
        lum[:, -1] *= 0.84
    elif w >= 3 or h >= 3:
        # a thin part: only a highlight along its lit side
        if h <= w:
            lum[0, :] *= 1.14
            lum[-1, :] *= 0.82
        else:
            lum[:, 0] *= 1.12
            lum[:, -1] *= 0.84
    out = a.copy()
    out[..., :3] = np.clip(rgb * lum[..., None], 0, 255)
    return Image.fromarray(out.astype(np.uint8), 'RGBA')


def bake(group):
    models = [load(n) for n in group]
    src = Image.open(texture_path(models[0])).convert('RGBA')
    if src.width != 32:
        return False
    unit = src.width / 16.0
    faces = {}
    for el in models[0]['elements']:
        for side, face in el['faces'].items():
            if face['texture'] != '#t':
                continue
            uv = face.get('uv') or default_uv(el, side)
            key = (tuple(round(v, 4) for v in uv), 'cap' if side in ('up', 'down') else 'side')
            faces.setdefault(key, side)
    # cut every distinct face out of the old texture, twice as fine
    patches = {}
    for (uv, kind), side in faces.items():
        u0, v0, u1, v1 = uv
        lo_u, hi_u, lo_v, hi_v = min(u0, u1), max(u0, u1), min(v0, v1), max(v0, v1)
        w, h = max(1, int(round((hi_u - lo_u) * PX))), max(1, int(round((hi_v - lo_v) * PX)))
        patch = Image.new('RGBA', (w, h))
        px = patch.load()
        for y in range(h):
            for x in range(w):
                sx = min(src.width - 1, max(0, int((lo_u + (x + 0.5) * (hi_u - lo_u) / w) * unit)))
                sy = min(src.height - 1, max(0, int((lo_v + (y + 0.5) * (hi_v - lo_v) / h) * unit)))
                px[x, y] = src.getpixel((sx, sy))
        patches[(uv, kind)] = work(patch, side, len(patches) * 31 + 7)
    # shelf-pack them, tallest first, with a gutter of repeated edge texels against bleeding
    order = sorted(patches, key=lambda k: (-patches[k].height, -patches[k].width))
    size = 64
    while True:
        spots, x, y, row = {}, 0, 0, 0
        for k in order:
            w, h = patches[k].width + 2, patches[k].height + 2
            if x + w > size:
                x, y, row = 0, y + row, 0
            spots[k] = (x + 1, y + 1)
            x, row = x + w, max(row, h)
        if y + row <= size and all(p.width + 2 <= size for p in patches.values()):
            break
        size *= 2
    out = Image.new('RGBA', (size, size))
    for k, (x, y) in spots.items():
        p = patches[k]
        out.paste(p.resize((p.width + 2, p.height + 2), Image.NEAREST), (x - 1, y - 1))
        out.paste(p, (x, y))
    out.save(texture_path(models[0]))
    scale = 16.0 / size
    for name, model in zip(group, models):
        for el in model['elements']:
            for side, face in el['faces'].items():
                if face['texture'] != '#t':
                    continue
                uv = face.get('uv') or default_uv(el, side)
                k = (tuple(round(v, 4) for v in uv), 'cap' if side in ('up', 'down') else 'side')
                x, y = spots[k]
                p = patches[k]
                us = [x * scale, (x + p.width) * scale]
                vs = [y * scale, (y + p.height) * scale]
                if uv[0] > uv[2]:
                    us.reverse()
                if uv[1] > uv[3]:
                    vs.reverse()
                face['uv'] = [round(us[0], 4), round(vs[0], 4), round(us[1], 4), round(vs[1], 4)]
        with open(os.path.join(ASSETS, 'models', name + '.json'), 'w') as f:
            json.dump(model, f, indent=2)
            f.write('\n')
    return True


def render(name, size=220, yaw=35.0, pitch=25.0):
    """A plain orthographic picture of a model, for looking at what the bake did."""
    model = load(name)
    tex = {}
    for key, ref in model.get('textures', {}).items():
        path = os.path.join(ASSETS, 'textures', ref.split(':')[1] + '.png')
        if os.path.exists(path):
            tex[key] = Image.open(path).convert('RGBA')
    cy, sy, cp, sp = math.cos(math.radians(yaw)), math.sin(math.radians(yaw)), math.cos(math.radians(pitch)), math.sin(math.radians(pitch))
    pts = np.array([c for el in model['elements'] for c in (el['from'], el['to'])], dtype=float)
    mid = (pts.min(axis=0) + pts.max(axis=0)) / 2
    span = max(4.0, float((pts.max(axis=0) - pts.min(axis=0)).max()))
    zoom = size * 0.62 / span

    def view(p):
        x, y, z = p - mid
        x, z = x * cy + z * sy, -x * sy + z * cy
        y, z = y * cp - z * sp, y * sp + z * cp
        return size / 2 + x * zoom, size / 2 - y * zoom, z

    quads = []
    for el in model['elements']:
        (x1, y1, z1), (x2, y2, z2) = el['from'], el['to']
        rot = el.get('rotation')

        def place(p, rot=rot):
            p = np.array(p, dtype=float)
            if rot:
                o = np.array(rot['origin'], dtype=float)
                a = math.radians(rot['angle'])
                i, j = {'x': (1, 2), 'y': (2, 0), 'z': (0, 1)}[rot['axis']]
                d = p - o
                d[i], d[j] = d[i] * math.cos(a) - d[j] * math.sin(a), d[i] * math.sin(a) + d[j] * math.cos(a)
                p = o + d
            return p

        # corners in the order: top-left, top-right, bottom-right, bottom-left of the face as textured
        corners = {
            'north': [(x2, y2, z1), (x1, y2, z1), (x1, y1, z1), (x2, y1, z1)], 'south': [(x1, y2, z2), (x2, y2, z2), (x2, y1, z2), (x1, y1, z2)],
            'west': [(x1, y2, z1), (x1, y2, z2), (x1, y1, z2), (x1, y1, z1)], 'east': [(x2, y2, z2), (x2, y2, z1), (x2, y1, z1), (x2, y1, z2)],
            'up': [(x1, y2, z1), (x2, y2, z1), (x2, y2, z2), (x1, y2, z2)], 'down': [(x1, y1, z2), (x2, y1, z2), (x2, y1, z1), (x1, y1, z1)],
        }
        light = {'up': 1.0, 'down': 0.5, 'north': 0.8, 'south': 0.8, 'west': 0.6, 'east': 0.6}
        for side, face in el['faces'].items():
            t = tex.get(face['texture'].lstrip('#'))
            if t is None:
                continue
            c = [place(p) for p in corners[side]]
            uv = face.get('uv') or default_uv(el, side)
            u0, v0, u1, v1 = [v * t.width / 16.0 for v in uv]
            nu, nv = max(1, int(round(abs(u1 - u0)))), max(1, int(round(abs(v1 - v0))))
            for iy in range(nv):
                for ix in range(nu):
                    col = t.getpixel((min(t.width - 1, int(u0 + (ix + 0.5) * (u1 - u0) / nu)), min(t.height - 1, int(v0 + (iy + 0.5) * (v1 - v0) / nv))))
                    if col[3] < 128:
                        continue
                    quad = []
                    for fx, fy in ((ix, iy), (ix + 1, iy), (ix + 1, iy + 1), (ix, iy + 1)):
                        a, b = fx / nu, fy / nv
                        quad.append(view(c[0] + (c[1] - c[0]) * a + (c[3] - c[0]) * b))
                    depth = sum(q[2] for q in quad) / 4
                    quads.append((depth, [(q[0], q[1]) for q in quad], tuple(int(v * light[side]) for v in col[:3])))
    im = Image.new('RGB', (size, size), (150, 170, 196))
    d = ImageDraw.Draw(im)
    for _, quad, col in sorted(quads, key=lambda q: -q[0]):
        d.polygon(quad, fill=col)
    return im


def main():
    names = [g[0] for g in MODELS]
    before = [render(n) for n in names] if len(sys.argv) > 1 else []
    done = [g[0] for g in MODELS if bake(g)]
    print('baked: ' + (', '.join(done) or 'nothing'))
    if before:
        sheet = Image.new('RGB', (220 * len(names), 440))
        for i, n in enumerate(names):
            sheet.paste(before[i], (220 * i, 0))
            sheet.paste(render(n), (220 * i, 220))
        sheet.save(sys.argv[1])


if __name__ == '__main__':
    main()
