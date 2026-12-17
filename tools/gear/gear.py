"""Small toolkit for the worn expedition gear.

A piece of gear is a list of boxes hung on the humanoid model's parts. Every box gets its own area of the
texture and a painter that colours it texel by texel from the texel's position on the box, so geometry and
texture can never drift apart. From one description this writes the Java layer definition, the armor texture
and an offline preview render.
"""
import math

import numpy as np
from PIL import Image

PIVOT = {
    "head": (0, 0, 0),
    "body": (0, 0, 0),
    "right_arm": (-5, 2, 0),
    "left_arm": (5, 2, 0),
    "right_leg": (-1.9, 12, 0),
    "left_leg": (1.9, 12, 0),
}
PARTS = ["head", "body", "right_arm", "left_arm", "right_leg", "left_leg"]
# The bare body each part hangs on, in part space: x, y, z, w, h, d.
BODY = {
    "head": (-4, -8, -4, 8, 8, 8),
    "body": (-4, 0, -2, 8, 12, 4),
    "right_arm": (-3, -2, -2, 4, 12, 4),
    "left_arm": (-1, -2, -2, 4, 12, 4),
    "right_leg": (-2, 0, -2, 4, 12, 4),
    "left_leg": (-2, 0, -2, 4, 12, 4),
}


def h2(a, b, seed=0):
    """Deterministic per-texel noise in 0..1."""
    n = (int(a) * 374761393 + int(b) * 668265263 + seed * 2147483647) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFF) / 65535.0


def hexc(s):
    s = s.lstrip("#")
    return tuple(int(s[i : i + 2], 16) for i in (0, 2, 4))


class Ramp:
    """A hand-picked palette from dark to light; shading only ever picks one of its entries."""

    def __init__(self, *cols):
        self.c = [hexc(c) for c in cols]

    def at(self, t, texel=None):
        n = len(self.c) - 1
        f = max(0.0, min(1.0, t)) * n
        i = int(f)
        if texel is not None and i < n and f - i > 0.4 + 0.2 * h2(texel[0], texel[1], 7):
            i += 1
        return self.c[min(i, n)] + (255,)


class Texel:
    """What a painter sees: the face, and where on the box the texel sits (X across, Y down, Z front to back)."""

    __slots__ = ("face", "X", "Y", "Z", "w", "h", "d", "u", "v", "tu", "tv", "side")

    def light(self):
        return {"top": 0.12, "bottom": -0.22, "front": 0.0, "back": -0.05, "left": -0.08, "right": -0.08}[self.face]

    def edge(self):
        """Distance in texels to the nearest edge of this face."""
        fw, fh = face_size(self.face, self.w, self.h, self.d)
        return min(self.u, self.v, fw - 1 - self.u, fh - 1 - self.v)


def face_size(face, w, h, d):
    return {"top": (w, d), "bottom": (w, d), "front": (w, h), "back": (w, h), "left": (d, h), "right": (d, h)}[face]


class Box:
    def __init__(self, part, x, y, z, w, h, d, paint, inf=0.0, rot=None, pivot=None, share=None):
        self.part, self.x, self.y, self.z, self.w, self.h, self.d = part, x, y, z, w, h, d
        self.inf = (inf, inf, inf) if isinstance(inf, (int, float)) else tuple(inf)
        self.paint, self.rot, self.pivot, self.share = paint, rot, pivot, share
        self.flip = False
        self.uv = None

    def mirrored(self):
        """The same box on the other limb."""
        part = self.part.replace("right", "left") if "right" in self.part else self.part.replace("left", "right")
        b = Box(part, -(self.x + self.w), self.y, self.z, self.w, self.h, self.d, self.paint, self.inf, share=self.share)
        if self.rot:
            b.rot = (self.rot[0], -self.rot[1], -self.rot[2])
            b.pivot = (-self.pivot[0], self.pivot[1], self.pivot[2])
        b.flip = not self.flip
        return b

    def faces(self):
        """Face name, texture offset inside the box's area, and the two box axes the face spans."""
        w, h, d = self.w, self.h, self.d
        return [("top", d, 0), ("bottom", d + w, 0), ("right", 0, d), ("front", d, d), ("left", d + w, d), ("back", 2 * d + w, d)]

    def footprint(self):
        return 2 * (self.w + self.d), self.d + self.h


class Model:
    def __init__(self, name, width=64):
        self.name, self.width, self.boxes = name, width, []
        self.height = 0

    def add(self, *a, **k):
        b = Box(*a, **k)
        self.boxes.append(b)
        return b

    def both(self, *a, **k):
        """Add a box to a right limb and its mirror image to the left one."""
        b = self.add(*a, **k)
        self.boxes.append(b.mirrored())
        return b

    def pack(self):
        seen, order = {}, []
        for b in self.boxes:
            key = (b.share, b.footprint(), b.flip) if b.share else id(b)
            if key in seen:
                b.uv = seen[key]
                continue
            seen[key] = b
            order.append(b)
        order.sort(key=lambda b: (-b.footprint()[1], -b.footprint()[0]))
        x = y = row = 0
        for b in order:
            fw, fh = b.footprint()
            if x + fw > self.width:
                x, y, row = 0, y + row, 0
            b.uv = (x, y)
            x, row = x + fw, max(row, fh)
        need = y + row
        self.height = 32
        while self.height < need:
            self.height *= 2
        for b in self.boxes:
            if isinstance(b.uv, Box):
                b.uv = b.uv.uv
        return self

    def texture(self):
        img = Image.new("RGBA", (self.width, self.height), (0, 0, 0, 0))
        px = img.load()
        done = set()
        for b in self.boxes:
            if b.uv in done:
                continue
            done.add(b.uv)
            for face, ou, ov in b.faces():
                fw, fh = face_size(face, b.w, b.h, b.d)
                for v in range(fh):
                    for u in range(fw):
                        t = Texel()
                        t.face, t.w, t.h, t.d, t.u, t.v = face, b.w, b.h, b.d, u, v
                        t.tu, t.tv = b.uv[0] + ou + u, b.uv[1] + ov + v
                        t.side = -1 if b.flip else 1
                        if face == "top":
                            t.X, t.Y, t.Z = u, 0, b.d - 1 - v
                        elif face == "bottom":
                            t.X, t.Y, t.Z = u, b.h - 1, v
                        elif face == "front":
                            t.X, t.Y, t.Z = u, v, 0
                        elif face == "back":
                            t.X, t.Y, t.Z = b.w - 1 - u, v, b.d - 1
                        elif face == "right":
                            t.X, t.Y, t.Z = 0, v, b.d - 1 - u
                        else:
                            t.X, t.Y, t.Z = b.w - 1, v, u
                        if b.flip:
                            # Painters describe the right-hand limb; the left one is its mirror image.
                            t.X = b.w - 1 - t.X
                            t.face = {"left": "right", "right": "left"}.get(face, face)
                        c = b.paint(t)
                        if c is not None:
                            px[t.tu, t.tv] = tuple(c) if len(c) == 4 else tuple(c) + (255,)
        return img

    def java(self, method=None):
        out = [f"   public static LayerDefinition {method or self.name}() {{"]
        out.append("      MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);")
        out.append("      PartDefinition root = mesh.getRoot();")
        out.append('      root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);')
        f = lambda v: (f"{v:.3f}".rstrip("0").rstrip(".") if "." in f"{v:.3f}" else f"{v}") + "F"
        n = 0
        for part in PARTS:
            px, py, pz = PIVOT[part]
            mine = [b for b in self.boxes if b.part == part]
            var = part.replace("_", "")
            line = f'      PartDefinition {var} = root.addOrReplaceChild("{part}", CubeListBuilder.create()'
            for b in (b for b in mine if not b.rot):
                line += f"\n         .texOffs({b.uv[0]}, {b.uv[1]}).addBox({f(b.x)}, {f(b.y)}, {f(b.z)}, {f(b.w)}, {f(b.h)}, {f(b.d)}, new CubeDeformation({f(b.inf[0])}, {f(b.inf[1])}, {f(b.inf[2])}))"
            out.append(line + f", PartPose.offset({f(px)}, {f(py)}, {f(pz)}));")
            for b in (b for b in mine if b.rot):
                n += 1
                qx, qy, qz = b.pivot
                out.append(
                    f'      {var}.addOrReplaceChild("detail{n}", CubeListBuilder.create().texOffs({b.uv[0]}, {b.uv[1]})'
                    f".addBox({f(b.x - qx)}, {f(b.y - qy)}, {f(b.z - qz)}, {f(b.w)}, {f(b.h)}, {f(b.d)}, new CubeDeformation({f(b.inf[0])}, {f(b.inf[1])}, {f(b.inf[2])})),"
                    f" PartPose.offsetAndRotation({f(qx)}, {f(qy)}, {f(qz)}, {f(b.rot[0])}, {f(b.rot[1])}, {f(b.rot[2])}));"
                )
        out.append(f"      return LayerDefinition.create(mesh, {self.width}, {self.height});")
        out.append("   }")
        return "\n".join(out)


def rot_zyx(rx, ry, rz):
    cx, sx, cy, sy, cz, sz = math.cos(rx), math.sin(rx), math.cos(ry), math.sin(ry), math.cos(rz), math.sin(rz)
    mx = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])
    my = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
    mz = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]])
    return mz @ my @ mx


SKIN = {"head": (186, 140, 110), "body": (70, 110, 150), "right_arm": (176, 132, 104), "left_arm": (176, 132, 104), "right_leg": (60, 62, 96), "left_leg": (60, 62, 96)}


def render(layers, yaw=25, pitch=12, scale=14, size=(300, 560), pose=None, bg=(150, 170, 196), oy=0.3):
    """Orthographic software render of (model, texture) layers on a plain mannequin."""
    W, H = size
    col = np.zeros((H, W, 3), np.float32) + np.array(bg, np.float32)
    zbuf = np.full((H, W), 1e9, np.float32)
    view = rot_zyx(math.radians(pitch), 0, 0) @ rot_zyx(0, math.radians(yaw), 0)
    lit = {"top": 1.0, "front": 0.9, "left": 0.78, "right": 0.82, "back": 0.74, "bottom": 0.6}
    pose = pose or {"right_arm": (0, 0, 0.12), "left_arm": (0, 0, -0.12)}
    yy, xx = np.mgrid[0:H, 0:W]

    def quad(p0, pu, pv, sample, shade):
        a, b, c = view @ p0, view @ pu, view @ pv
        o = np.array([W / 2, H * oy])
        A = np.array([[b[0] - a[0], c[0] - a[0]], [b[1] - a[1], c[1] - a[1]]]) * scale
        if abs(np.linalg.det(A)) < 1e-6:
            return
        inv = np.linalg.inv(A)
        pts = np.array([a, b, c, b + c - a])[:, :2] * scale + o
        x0, y0 = np.maximum(np.floor(pts.min(0)).astype(int), 0)
        x1, y1 = np.minimum(np.ceil(pts.max(0)).astype(int) + 1, (W, H))
        if x0 >= x1 or y0 >= y1:
            return
        gx, gy = xx[y0:y1, x0:x1], yy[y0:y1, x0:x1]
        dx, dy = gx + 0.5 - (a[0] * scale + o[0]), gy + 0.5 - (a[1] * scale + o[1])
        s = inv[0, 0] * dx + inv[0, 1] * dy
        t = inv[1, 0] * dx + inv[1, 1] * dy
        z = a[2] + s * (b[2] - a[2]) + t * (c[2] - a[2])
        m = (s >= 0) & (s < 1) & (t >= 0) & (t < 1) & (z < zbuf[y0:y1, x0:x1])
        if not m.any():
            return
        rgba = sample(s[m], t[m])
        ok = rgba[:, 3] > 127
        idx = np.argwhere(m)[ok] + (y0, x0)
        col[idx[:, 0], idx[:, 1]] = rgba[ok, :3] * shade
        zbuf[idx[:, 0], idx[:, 1]] = z[m][ok]

    def box(part, x, y, z, w, h, d, inf, rot, pivot, faces):
        ix, iy, iz = inf
        x0, y0, z0, x1, y1, z1 = x - ix, y - iy, z - iz, x + w + ix, y + h + iy, z + d + iz
        base = np.array(PIVOT[part], float)
        pr = rot_zyx(*pose.get(part, (0, 0, 0)))

        def P(px, py, pz):
            p = np.array([px, py, pz], float)
            if rot:
                q = np.array(pivot, float)
                p = rot_zyx(*rot) @ (p - q) + q
            return pr @ p + base

        corners = {
            "top": (P(x0, y0, z1), P(x1, y0, z1), P(x0, y0, z0)),
            "bottom": (P(x0, y1, z0), P(x1, y1, z0), P(x0, y1, z1)),
            "front": (P(x0, y0, z0), P(x1, y0, z0), P(x0, y1, z0)),
            "back": (P(x1, y0, z1), P(x0, y0, z1), P(x1, y1, z1)),
            "right": (P(x0, y0, z1), P(x0, y0, z0), P(x0, y1, z1)),
            "left": (P(x1, y0, z0), P(x1, y0, z1), P(x1, y1, z0)),
        }
        for face, sample in faces.items():
            quad(*corners[face], sample, lit[face])

    for part, (x, y, z, w, h, d) in BODY.items():
        c = np.array(SKIN[part] + (255,), np.float32)
        box(part, x, y, z, w, h, d, (0, 0, 0), None, None, {f: (lambda s, t, c=c: np.tile(c, (len(s), 1))) for f in ("top", "bottom", "front", "back", "left", "right")})
    for model, img in layers:
        tex = np.asarray(img, np.float32)
        for b in model.boxes:
            faces = {}
            for face, ou, ov in b.faces():
                fw, fh = face_size(face, b.w, b.h, b.d)

                def sample(s, t, u0=b.uv[0] + ou, v0=b.uv[1] + ov, fw=fw, fh=fh):
                    return tex[v0 + np.minimum((t * fh).astype(int), fh - 1), u0 + np.minimum((s * fw).astype(int), fw - 1)]

                faces[face] = sample
            box(b.part, b.x, b.y, b.z, b.w, b.h, b.d, b.inf, b.rot, b.pivot, faces)
    return Image.fromarray(np.clip(col, 0, 255).astype(np.uint8))


def sheet(layers, path, views=((25, 10), (-35, 10), (155, 10), (205, 10)), **k):
    shots = [render(layers, yaw=y, pitch=p, **k) for y, p in views]
    out = Image.new("RGB", (sum(s.width for s in shots), shots[0].height))
    x = 0
    for s in shots:
        out.paste(s, (x, 0))
        x += s.width
    out.save(path)
