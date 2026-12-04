#!/usr/bin/env python3
"""Generate Useful Hoe's mod menu icon: a diamond hoe swinging into a plot of
farmland two blocks by two, seen three-quarter from above the way a Minecraft
inventory block is drawn. The plot is worked as one: the far row stands in ripe
wheat, one near block has sprouted and the last is fresh-tilled, and round
the top edge runs the dotted gold outline the mod draws to show the area a
click will harvest.

The plot is rendered isometrically with a depth buffer: every face is a
vanilla texture at two icon pixels to a texture pixel, sheared to the view but
never resampled or smoothed, lit top, left and right like the game's own
block icons. Wheat stands as two crossed planes of the crop texture, half
the game's four so the rows stay legible. The hoe is the vanilla item
sprite at three to one. A dark rim keeps the silhouette against the sky
at 32px.

Pure stdlib PNG reader and writer (zlib + struct) so it runs without Pillow,
the same script generated art approach as the rest of the suite.
Deterministic: re-running produces identical bytes. Source pixels are read
straight out of the vanilla Minecraft jar.

Usage: python3 generate_icon.py [path/to/minecraft.jar]
"""

import glob
import os
import struct
import sys
import zipfile
import zlib

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "src/main/resources/assets/useful-hoe/icon.png")

_JAR = None


def minecraft_version():
    """The version this mod targets, so the icon is cut from the same jar the
    mod is built against rather than whatever happens to be cached."""
    path = os.path.join(HERE, "gradle.properties")
    if not os.path.exists(path):
        return None
    for line in open(path):
        key, sep, value = line.partition("=")
        if sep and key.strip() == "minecraft_version":
            return value.strip()
    return None


def find_jar():
    """Loom caches the remapped Minecraft jars after a build; that is where the
    vanilla art comes from. Override with an argument or $MINECRAFT_JAR."""
    global _JAR
    if _JAR:
        return _JAR
    if len(sys.argv) > 1:
        _JAR = sys.argv[1]
        return _JAR
    if os.environ.get("MINECRAFT_JAR"):
        _JAR = os.environ["MINECRAFT_JAR"]
        return _JAR
    cache = os.path.expanduser("~/.gradle/caches/fabric-loom")
    names = ("minecraft-merged.jar", "minecraft-client.jar")
    found = []
    version = minecraft_version()
    if version:
        for name in names:
            found += glob.glob(os.path.join(cache, version, name))
    if not found:
        for name in names:
            found += glob.glob(os.path.join(cache, "*", name))
    if not found:
        sys.exit("no cached Minecraft jar found: build the mod once, "
                 "or pass a jar path as the first argument")
    _JAR = max(found, key=os.path.getmtime)
    return _JAR


def vanilla(name):
    """Read assets/minecraft/textures/<name> out of the vanilla jar."""
    with zipfile.ZipFile(find_jar()) as jar:
        return decode_png(jar.read("assets/minecraft/textures/" + name))


def decode_png(data):
    """Minimal PNG reader: no interlacing, every colour type and bit depth
    vanilla actually ships. Returns rows of RGBA tuples."""
    pos = 8
    idat = b""
    width = height = depth = ctype = None
    palette = trns = None
    while pos < len(data):
        (length,) = struct.unpack(">I", data[pos:pos + 4])
        tag = data[pos + 4:pos + 8]
        body = data[pos + 8:pos + 8 + length]
        pos += 12 + length
        if tag == b"IHDR":
            width, height, depth, ctype, _, _, interlace = struct.unpack(">IIBBBBB", body)
            assert interlace == 0, "interlaced PNG not supported"
        elif tag == b"PLTE":
            palette = body
        elif tag == b"tRNS":
            trns = body
        elif tag == b"IDAT":
            idat += body
        elif tag == b"IEND":
            break

    channels = {0: 1, 2: 3, 3: 1, 4: 2, 6: 4}[ctype]
    stride = (width * channels * depth + 7) // 8
    step = max(1, (channels * depth) // 8)
    raw = zlib.decompress(idat)
    out = bytearray(stride * height)
    prev = bytearray(stride)
    p = 0
    for y in range(height):
        filt = raw[p]
        p += 1
        line = bytearray(raw[p:p + stride])
        p += stride
        if filt == 1:
            for i in range(step, stride):
                line[i] = (line[i] + line[i - step]) & 0xFF
        elif filt == 2:
            for i in range(stride):
                line[i] = (line[i] + prev[i]) & 0xFF
        elif filt == 3:
            for i in range(stride):
                a = line[i - step] if i >= step else 0
                line[i] = (line[i] + ((a + prev[i]) >> 1)) & 0xFF
        elif filt == 4:
            for i in range(stride):
                a = line[i - step] if i >= step else 0
                b = prev[i]
                c = prev[i - step] if i >= step else 0
                pa, pb, pc = abs(b - c), abs(a - c), abs(a + b - 2 * c)
                pr = a if (pa <= pb and pa <= pc) else (b if pb <= pc else c)
                line[i] = (line[i] + pr) & 0xFF
        out[y * stride:(y + 1) * stride] = line
        prev = line

    pixels = []
    if depth < 8:
        per = 8 // depth
        mask = (1 << depth) - 1
        for y in range(height):
            base = y * stride
            row = []
            for x in range(width):
                i = x * channels
                value = (out[base + i // per] >> (8 - depth * (i % per + 1))) & mask
                if ctype == 3:
                    r, g, b = palette[value * 3:value * 3 + 3]
                    a = trns[value] if trns and value < len(trns) else 255
                    row.append((r, g, b, a))
                else:
                    v = value * 255 // mask
                    row.append((v, v, v, 255))
            pixels.append(row)
        return pixels

    for y in range(height):
        base = y * stride
        row = []
        for x in range(width):
            i = base + x * channels
            if ctype == 6:
                row.append(tuple(out[i:i + 4]))
            elif ctype == 2:
                row.append((out[i], out[i + 1], out[i + 2], 255))
            elif ctype == 4:
                row.append((out[i], out[i], out[i], out[i + 1]))
            elif ctype == 0:
                row.append((out[i], out[i], out[i], 255))
            else:
                r, g, b = palette[out[i] * 3:out[i] * 3 + 3]
                a = trns[out[i]] if trns and out[i] < len(trns) else 255
                row.append((r, g, b, a))
        pixels.append(row)
    return pixels


def write_png(path, pixels):
    """pixels: rows of RGBA tuples."""
    height = len(pixels)
    width = len(pixels[0])
    raw = b"".join(b"\x00" + b"".join(bytes(px) for px in row) for row in pixels)

    def chunk(tag, body):
        c = tag + body
        return struct.pack(">I", len(body)) + c + struct.pack(">I", zlib.crc32(c))

    ihdr = struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)
    png = (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr)
           + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as f:
        f.write(png)
    print("wrote %s (%dx%d)" % (path, width, height))


def shade(px, factor):
    return (min(255, int(px[0] * factor)), min(255, int(px[1] * factor)),
            min(255, int(px[2] * factor)), px[3])


def tint(px, colour):
    return (px[0] * colour[0] // 255, px[1] * colour[1] // 255,
            px[2] * colour[2] // 255, px[3])


def add(a, b):
    return (a[0] + b[0], a[1] + b[1], a[2] + b[2])


def sub(a, b):
    return (a[0] - b[0], a[1] - b[1], a[2] - b[2])


def dot(a, b):
    return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]


def cross(a, b):
    return (a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2],
            a[0] * b[1] - a[1] * b[0])


SIZE = 128
TOP, LEFT, RIGHT = 1.0, 0.82, 0.62


class Scene:
    """A 128px square in the isometric view of a Minecraft inventory block:
    x runs down to the right, z down to the left, y up, so a point lands at
    (x - z, (x + z) / 2 - y) and x + y + z is its nearness. Faces are flat
    textured quads; each icon pixel is traced back onto every quad and the
    nearest opaque texel wins."""

    def __init__(self, ox, oy, ground):
        self.ox, self.oy = ox, oy
        self.px = [[ground] * SIZE for _ in range(SIZE)]
        self.depth = [[None] * SIZE for _ in range(SIZE)]
        self.quads = []

    def quad(self, o, a, b, tex, scale, light):
        """A face from corner o along edges a (texture u) and b (texture v),
        scale icon units to a texture pixel."""
        self.quads.append((o, a, b, tex, scale, light))

    def box(self, x0, y0, z0, w, h, d, side, top, scale):
        """The three faces of a box the view can see: its top, the face
        toward +z (left on screen) and the face toward +x (right)."""
        x1, y1, z1 = x0 + w, y0 + h, z0 + d
        self.quad((x0, y1, z0), (w, 0, 0), (0, 0, d), top, scale, TOP)
        self.quad((x0, y1, z1), (w, 0, 0), (0, -h, 0), side, scale, LEFT)
        self.quad((x1, y1, z1), (0, 0, -d), (0, -h, 0), side, scale, RIGHT)

    def render(self):
        for o, a, b, tex, scale, light in self.quads:
            corners = (o, add(o, a), add(o, b), add(add(o, a), b))
            xs = [p[0] - p[2] for p in corners]
            ys = [(p[0] + p[2]) / 2 - p[1] for p in corners]
            n = cross(a, b)
            dn = n[0] + n[1] + n[2]
            aa, ab, bb = dot(a, a), dot(a, b), dot(b, b)
            det = aa * bb - ab * ab
            la, lb = aa ** 0.5, bb ** 0.5
            th, tw = len(tex), len(tex[0])
            for sy in range(max(0, int(min(ys)) + self.oy - 1),
                            min(SIZE, int(max(ys)) + self.oy + 2)):
                for sx in range(max(0, int(min(xs)) + self.ox - 1),
                                min(SIZE, int(max(xs)) + self.ox + 2)):
                    X = sx - self.ox + 0.5
                    Y = sy - self.oy + 0.5
                    p0 = (X, X / 2 - Y, 0.0)
                    t = dot(n, sub(o, p0)) / dn
                    p = (p0[0] + t, p0[1] + t, p0[2] + t)
                    r = sub(p, o)
                    ra, rb = dot(r, a), dot(r, b)
                    u = (bb * ra - ab * rb) / det
                    v = (aa * rb - ab * ra) / det
                    if not (0 <= u < 1 and 0 <= v < 1):
                        continue
                    c = tex[int(v * lb / scale) % th][int(u * la / scale) % tw]
                    if c[3] < 128:
                        continue
                    near = p[0] + p[1] + p[2]
                    if self.depth[sy][sx] is None or near > self.depth[sy][sx] + 1e-6:
                        self.depth[sy][sx] = near
                        self.px[sy][sx] = shade(c, light)
        self.quads = []

    def rim(self, colour):
        """A 1px dark line round everything drawn so far."""
        edge = []
        for y in range(SIZE):
            for x in range(SIZE):
                if self.depth[y][x] is None and any(
                        0 <= x + dx < SIZE and 0 <= y + dy < SIZE
                        and self.depth[y + dy][x + dx] is not None
                        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                    edge.append((x, y))
        for x, y in edge:
            self.px[y][x] = colour
            self.depth[y][x] = float("-inf")

    def sprite(self, tex, x, y, scale, outline=None):
        """An item sprite laid flat over the scene at a whole-number scale,
        optionally with a 1-texel-wide dark outline."""
        h, w = len(tex), len(tex[0])
        solid = lambda u, v: 0 <= u < w and 0 <= v < h and tex[v][u][3] >= 128
        for v in range(-1, h + 1):
            for u in range(-1, w + 1):
                if solid(u, v):
                    c = tex[v][u]
                elif outline and any(solid(u + du, v + dv) for du, dv in
                                     ((1, 0), (-1, 0), (0, 1), (0, -1))):
                    c = outline
                else:
                    continue
                for j in range(scale):
                    for i in range(scale):
                        X, Y = x + u * scale + i, y + v * scale + j
                        if 0 <= X < SIZE and 0 <= Y < SIZE:
                            self.px[Y][X] = c

    def point(self, x, y, z):
        return (int(x - z) + self.ox, int((x + z) / 2 - y) + self.oy)


SKY = (0x8E, 0xB4, 0xEC, 0xFF)
RIM = (0x1A, 0x1A, 0x20, 0xFF)
GOLD = (0xFF, 0xC8, 0x2A, 0xFF)
S = 2            # icon pixels to a texture pixel
B = 16 * S       # one block
N = 2            # the plot is N by N blocks
# wheat growth stage on each block, far row first; None is bare farmland
STAGES = ((7, 7), (3, None))


def dust(scene, x, y, z, colour, n=3):
    """One of the mod's preview particles: a small square of colour with a
    darker edge, rounded at the corners."""
    sx, sy = scene.point(x, y, z)
    dark = shade(colour, 0.45)
    for j in range(-1, n + 1):
        for i in range(-1, n + 1):
            ex, ey = i in (-1, n), j in (-1, n)
            if ex and ey:
                continue
            X, Y = sx + i, sy + j
            if 0 <= X < SIZE and 0 <= Y < SIZE:
                scene.px[Y][X] = dark if ex or ey else colour


def build_icon():
    farmland = vanilla("block/farmland_moist.png")
    dirt = vanilla("block/dirt.png")
    wheat = [vanilla("block/wheat_stage%d.png" % i) for i in range(8)]
    hoe = [row[::-1] for row in vanilla("item/diamond_hoe.png")]

    scene = Scene(64, 34, SKY)
    for i in range(N):
        for j in range(N):
            scene.box(i * B, -B, j * B, B, B - S, B, dirt, farmland, S)
    scene.render()

    # crops stand as two crossed planes through the middle of the block,
    # standing on the farmland, a texture pixel below the block top
    for j, row in enumerate(STAGES):
        for i, stage in enumerate(row):
            if stage is None:
                continue
            x, z, top = i * B, j * B, B - S
            scene.quad((x, top, z + B // 2), (B, 0, 0), (0, -B, 0), wheat[stage], S, 0.95)
            scene.quad((x + B // 2, top, z + B), (0, 0, -B), (0, -B, 0), wheat[stage], S, 0.8)
    scene.render()
    scene.rim(RIM)

    # the area outline, dotted round the top edge of the plot
    side = N * B
    for t in range(0, side + 1, 8):
        for x, z in ((t, 0), (0, t), (t, side), (side, t)):
            dust(scene, x, 0, z, GOLD)

    scene.sprite(hoe, 2, 0, 3, outline=RIM)
    return scene.px


if __name__ == "__main__":
    write_png(OUT, build_icon())
