"""Erzeugt alle Texturen der Nutella-Tsunami-Mod prozedural (komplett eigene Grafiken)."""
import json
import os
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources")
ASSETS = os.path.join(ROOT, "assets/nutellatsunami")
rng = np.random.default_rng(20261205)


def out(rel):
    p = os.path.join(ASSETS, rel)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    return p


# ---------------------------------------------------------------- noise helpers (kachelbar)
def grad_noise(w, h, px, py, seed):
    """Periodisches Gradientenrauschen: px*py Zellen ueber das ganze Bild, nahtlos kachelbar."""
    r = np.random.default_rng(seed)
    ang = r.uniform(0, 2 * np.pi, (py, px))
    gx, gy = np.cos(ang), np.sin(ang)
    ys, xs = np.mgrid[0:h, 0:w].astype(np.float64)
    fx = xs / w * px
    fy = ys / h * py
    x0 = np.floor(fx).astype(int)
    y0 = np.floor(fy).astype(int)
    tx = fx - x0
    ty = fy - y0
    x1 = (x0 + 1) % px
    y1 = (y0 + 1) % py
    x0 %= px
    y0 %= py

    def dot(ix, iy, dx, dy):
        return gx[iy, ix] * dx + gy[iy, ix] * dy

    n00 = dot(x0, y0, tx, ty)
    n10 = dot(x1, y0, tx - 1, ty)
    n01 = dot(x0, y1, tx, ty - 1)
    n11 = dot(x1, y1, tx - 1, ty - 1)
    u = tx * tx * tx * (tx * (tx * 6 - 15) + 10)
    v = ty * ty * ty * (ty * (ty * 6 - 15) + 10)
    a = n00 + (n10 - n00) * u
    b = n01 + (n11 - n01) * u
    return (a + (b - a) * v) * 1.4


def sample_periodic(field, x, y):
    """Bilineares Abtasten eines kachelbaren Feldes an (Gleitkomma-)Pixelkoordinaten."""
    h, w = field.shape
    x = np.mod(x, w)
    y = np.mod(y, h)
    x0 = np.floor(x).astype(int)
    y0 = np.floor(y).astype(int)
    tx = x - x0
    ty = y - y0
    x1 = (x0 + 1) % w
    y1 = (y0 + 1) % h
    a = field[y0, x0] * (1 - tx) + field[y0, x1] * tx
    b = field[y1, x0] * (1 - tx) + field[y1, x1] * tx
    return a * (1 - ty) + b * ty


def fbm(w, h, px, py, octaves, seed, gain=0.5):
    total = np.zeros((h, w))
    amp = 1.0
    norm = 0.0
    for o in range(octaves):
        total += grad_noise(w, h, px * 2 ** o, py * 2 ** o, seed + o * 101) * amp
        norm += amp
        amp *= gain
    return total / norm


def ramp(v, stops):
    """Farbverlauf: stops = [(pos, (r,g,b)), ...] mit Werten 0..1."""
    v = np.clip(v, 0, 1)
    res = np.zeros(v.shape + (3,))
    for (p0, c0), (p1, c1) in zip(stops[:-1], stops[1:]):
        m = (v >= p0) & (v <= p1)
        t = ((v - p0) / max(p1 - p0, 1e-6))[m]
        t = t * t * (3 - 2 * t)
        for ch in range(3):
            res[..., ch][m] = c0[ch] + (c1[ch] - c0[ch]) * t
    return res


def hexc(s):
    s = s.lstrip("#")
    return tuple(int(s[i:i + 2], 16) / 255 for i in (0, 2, 4))


def save_rgb(arr, path, alpha=None):
    a = np.clip(arr * 255 + 0.5, 0, 255).astype(np.uint8)
    if alpha is not None:
        al = np.clip(alpha * 255 + 0.5, 0, 255).astype(np.uint8)
        img = Image.fromarray(np.dstack([a, al]), "RGBA")
    else:
        img = Image.fromarray(a, "RGB")
    img.save(path)
    return img


def norm01(x):
    return (x - x.min()) / (x.max() - x.min() + 1e-9)


# ---------------------------------------------------------------- Wellen-Textur (wird im Spiel mit der Schattierung multipliziert)
def wave_texture():
    """Cremige Nutella: breite, weiche Schlieren und Falten, wenig Kontrast (die Schattierung kommt vom Modell)."""
    S = 512
    ys, xs = np.mgrid[0:S, 0:S].astype(np.float64)
    w1 = fbm(S, S, 2, 2, 3, 11)
    w2 = fbm(S, S, 2, 2, 3, 12)
    wx = xs + w1 * 70
    wy = ys + w2 * 110
    broad = sample_periodic(fbm(S, S, 3, 2, 3, 13), wx, wy)            # grosse helle/dunkle Bereiche
    fold_src = fbm(S, S, 4, 3, 3, 14)
    fold = sample_periodic(fold_src, wx * 1.0, wy * 0.6)
    bands = np.sin(fold * 9.0)                                          # weiche, gefaltete Creme-Baender
    bands = np.sign(bands) * np.abs(bands) ** 0.6
    fine = sample_periodic(fbm(S, S, 10, 4, 2, 15), wx, wy)
    v = 0.55 + 0.16 * broad + 0.07 * bands + 0.03 * fine
    # helle Kanten entlang der Falten (glaenzender Rand)
    edge = np.exp(-(np.cos(fold * 9.0) ** 2) / 0.02) * 0.06
    v = np.clip(v + edge, 0, 1)
    stops = [(0.0, hexc("6d4229")), (0.4, hexc("a06e49")), (0.6, hexc("bd8b63")),
             (0.8, hexc("d6ab84")), (1.0, hexc("ecd0b0"))]
    col = ramp(v, stops)
    save_rgb(col, out("textures/entity/tsunami_wave.png"))

    # Glanz-Textur fuer den additiven Glanz-Pass (weisse Glanzstreifen auf Schwarz)
    G = 256
    g1 = fbm(G, G, 3, 3, 3, 21)
    g2 = fbm(G, G, 3, 3, 3, 22)
    ys, xs = np.mgrid[0:G, 0:G].astype(np.float64)
    gl_src = fbm(G, G, 14, 2, 3, 23)
    gl = sample_periodic(gl_src, xs + g1 * 30, ys + g2 * 50)
    gl = norm01(gl)
    gl = 0.15 + 0.85 * np.clip((gl - 0.4) / 0.45, 0, 1) ** 2.2
    blob = norm01(fbm(G, G, 4, 4, 3, 24))
    gl *= 0.75 + 0.25 * blob
    col = np.dstack([gl, gl * 0.95, gl * 0.88])
    save_rgb(col, out("textures/entity/tsunami_gloss.png"))


# ---------------------------------------------------------------- Fluessigkeit (animiert)
NUT = [(0.0, hexc("1f0d05")), (0.25, hexc("3b1a0a")), (0.5, hexc("5a2b13")), (0.72, hexc("764023")),
       (0.88, hexc("9a6038")), (1.0, hexc("d4a676"))]


def still_frames(S=32, N=32):
    frames = []
    a = fbm(S, S, 2, 2, 3, 31)
    b = fbm(S, S, 2, 2, 3, 32)
    base_src = fbm(S, S, 3, 3, 4, 33)
    hl_src = fbm(S, S, 2, 2, 3, 34)
    ys, xs = np.mgrid[0:S, 0:S].astype(np.float64)
    for k in range(N):
        t = 2 * np.pi * k / N
        wx = xs + a * 7 * np.cos(t) + 3 * np.sin(t + 1)
        wy = ys + b * 7 * np.sin(t) + 3 * np.cos(t + 2)
        v = sample_periodic(base_src, wx, wy)
        v = 0.55 + 0.35 * v
        hl = sample_periodic(hl_src, wx + 5 * np.cos(t), wy - 4 * np.sin(t))
        hl = np.clip((hl - 0.25) / 0.3, 0, 1) ** 2
        v = np.clip(v + hl * 0.32, 0, 1)
        frames.append(ramp(v, NUT))
    return frames


def flow_frames(S=64, N=32):
    ys, xs = np.mgrid[0:S, 0:S].astype(np.float64)
    warp = fbm(S, S, 2, 2, 3, 41)
    src = fbm(S, S, 10, 2, 3, 42)
    src2 = fbm(S, S, 3, 3, 3, 43)
    frames = []
    for k in range(N):
        shift = k * S / N
        v = sample_periodic(src, xs + warp * 6, ys - shift)
        v2 = sample_periodic(src2, xs, ys - shift)
        val = np.clip(0.55 + 0.28 * v + 0.2 * v2, 0, 1)
        hl = np.clip((v - 0.3) / 0.35, 0, 1) ** 2
        val = np.clip(val + hl * 0.25, 0, 1)
        frames.append(ramp(val, NUT))
    return frames


def fluid_textures():
    fr = still_frames()
    save_rgb(np.concatenate(fr, axis=0), out("textures/block/nutella_still.png"))
    json.dump({"animation": {"frametime": 3, "interpolate": True}},
              open(out("textures/block/nutella_still.png.mcmeta"), "w"), indent=2)
    ff = flow_frames()
    save_rgb(np.concatenate(ff, axis=0), out("textures/block/nutella_flow.png"))
    json.dump({"animation": {"frametime": 2, "interpolate": True}},
              open(out("textures/block/nutella_flow.png.mcmeta"), "w"), indent=2)
    save_rgb(fr[0] * 0.9, out("textures/block/nutella_overlay.png"))

    # Bildschirm-Overlay, wenn man in Nutella eintaucht
    S = 64
    v = norm01(fbm(S, S, 4, 4, 3, 51))
    col = ramp(0.25 + 0.5 * v, NUT)
    save_rgb(col, out("textures/misc/in_nutella.png"), alpha=np.full((S, S), 0.95))


# ---------------------------------------------------------------- Nutella-Schicht (Block)
def layer_texture():
    S = 32
    ys, xs = np.mgrid[0:S, 0:S].astype(np.float64)
    a = fbm(S, S, 2, 2, 3, 61)
    b = fbm(S, S, 2, 2, 3, 62)
    src = fbm(S, S, 3, 3, 4, 63)
    v = sample_periodic(src, xs + a * 6, ys + b * 6)
    v = 0.52 + 0.32 * v
    hl_src = fbm(S, S, 3, 3, 3, 64)
    hl = sample_periodic(hl_src, xs + b * 5, ys + a * 5)
    hl = np.clip((hl - 0.3) / 0.25, 0, 1) ** 2
    v = np.clip(v + hl * 0.3, 0, 1)
    col = ramp(v, NUT)
    save_rgb(col, out("textures/block/nutella_layer.png"))


# ---------------------------------------------------------------- Eimer (eigene Pixelgrafik)
def bucket_texture():
    """Eigener Holzeimer mit Metallbaendern, randvoll mit Nutella, ein Tropfen laeuft ueber den Rand."""
    P = {
        "h": hexc("55595e"),
        "o": hexc("3a2213"), "O": hexc("c08a52"),
        "n": hexc("3d1b0a"), "N": hexc("5e2d14"), "L": hexc("8a4d26"), "s": hexc("e7c19a"),
        "B": hexc("8d959c"), "b": hexc("d3d9de"),
        "W": hexc("b9844c"), "w": hexc("98673a"), "v": hexc("74492a"),
    }
    art = [
        "................",
        "....hhhhhhhh....",
        "...h........h...",
        "..oOOOOOOOOOOo..",
        ".oOnNLsNNLNNnOo.",
        ".oOnNnNNNNnNNOo.",
        "..obBBNBBBBBBo..",
        "..oWwWNwWwWwvo..",
        "..oWwWNWwWwwvo..",
        "...oWwnwWwWvo...",
        "...oWwWwWwwvo...",
        "...obBBBBBBBo...",
        "...oWwWwWwwvo...",
        "....oooooooo....",
        "................",
        "................",
    ]
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(art):
        assert len(row) == 16, row
        for x, ch in enumerate(row):
            c = P.get(ch)
            if c:
                img.putpixel((x, y), tuple(int(v * 255) for v in c) + (255,))
    img.save(out("textures/item/nutella_bucket.png"))


# ---------------------------------------------------------------- Partikel
def blob_particle(S, seed, kind):
    r = np.random.default_rng(seed)
    ys, xs = np.mgrid[0:S, 0:S].astype(np.float64)
    cx, cy = (S - 1) / 2, (S - 1) / 2
    n = grad_noise(S, S, 3, 3, seed)
    if kind == "drip":
        # Tropfenform: oben spitz, unten rund
        dy = (ys - cy * 1.1) / (S * 0.36)
        dx = (xs - cx) / (S * 0.30)
        top = np.clip(-dy, 0, None)
        dist = np.sqrt((dx * (1 + top * 1.6)) ** 2 + dy ** 2)
        dist += n * 0.10
        alpha = (dist < 0.95).astype(float)
    else:
        ang = r.uniform(0, 2 * np.pi, 5)
        dist = np.sqrt(((xs - cx) / (S * 0.33)) ** 2 + ((ys - cy) / (S * 0.30)) ** 2)
        dist += n * 0.35
        alpha = (dist < 0.9).astype(float)
        # kleine abgerissene Spritzer drumherum
        for a in ang:
            rad = r.uniform(0.32, 0.45) * S
            bx, by = cx + np.cos(a) * rad, cy + np.sin(a) * rad
            br = r.uniform(0.07, 0.12) * S
            alpha = np.maximum(alpha, (((xs - bx) ** 2 + (ys - by) ** 2) < br ** 2).astype(float))
    # Schattierung: Kugel-Licht von oben links + Glanzpunkt
    lx = (xs - cx) / S
    ly = (ys - cy) / S
    shade = 0.62 - 0.9 * (lx * 0.6 + ly * 0.8)
    shade += n * 0.08
    v = np.clip(shade, 0, 1)
    col = ramp(v * 0.85, NUT)
    spot = np.exp(-(((xs - cx + S * 0.14) ** 2 + (ys - cy + S * 0.12) ** 2) / (2 * (S * 0.07) ** 2)))
    col = col + spot[..., None] * np.array(hexc("f2dcc0")) * 0.9
    col = np.clip(col, 0, 1)
    return col, alpha


def mist_particle(S, seed):
    ys, xs = np.mgrid[0:S, 0:S].astype(np.float64)
    cx = cy = (S - 1) / 2
    d = np.sqrt((xs - cx) ** 2 + (ys - cy) ** 2) / (S * 0.5)
    n = fbm(S, S, 3, 3, 3, seed)
    a = np.clip(1 - d + n * 0.45, 0, 1)
    a = a ** 1.4
    v = 0.45 + 0.3 * norm01(fbm(S, S, 4, 4, 2, seed + 1)) - d * 0.15
    col = ramp(v, NUT)
    return col, a


def particles():
    meta = {}
    for name, kind, size in (("nutella_drip", "drip", 16), ("nutella_splash", "splash", 16), ("nutella_mist", "mist", 32)):
        tex = []
        for i in range(4):
            if kind == "mist":
                col, a = mist_particle(size, 700 + i)
            else:
                col, a = blob_particle(size, 500 + i * 7 + (0 if kind == "drip" else 100), kind)
            save_rgb(col, out(f"textures/particle/{name}_{i}.png"), alpha=a)
            tex.append(f"nutellatsunami:{name}_{i}")
        json.dump({"textures": tex}, open(out(f"particles/{name}.json"), "w"), indent=2)


# ---------------------------------------------------------------- Logo fuer die Mod-Liste
def logo():
    W = H = 256
    t = np.linspace(0, 1, H)[:, None, None]
    px = (1 - t) * np.array(hexc("1d1530")) + t * np.array(hexc("e98b55"))
    px = np.broadcast_to(px, (H, W, 3)).copy()
    ys, xs = np.mgrid[0:H, 0:W].astype(np.float64)
    sun = np.exp(-(((xs - 70) ** 2 + (ys - 190) ** 2) / (2 * 26.0 ** 2)))
    px += sun[..., None] * np.array([0.55, 0.38, 0.18])
    prof = [l for l in open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "wave_profile.txt")) if l.startswith("C 1.3")][0].split()[2:]
    pts = [tuple(map(float, p.split(","))) for p in prof]
    sc, ox, oy = 80, 150, 224
    poly = [(ox + x * sc, oy - y * sc) for x, y in pts]
    mask = Image.new("L", (W, H), 0)
    ImageDraw.Draw(mask).polygon([(-200, oy + 40)] + poly + [(ox, oy + 40)], fill=255)
    m = np.array(mask, dtype=np.float64)[..., None] / 255
    g = np.clip((oy - ys) / sc, 0, 1)[..., None]
    wave = (1 - g) * np.array(hexc("2a1207")) + g * np.array(hexc("7d4423"))
    swirl = norm01(fbm(W, H, 6, 3, 3, 90))[..., None]
    wave *= 0.85 + 0.3 * swirl
    px = px * (1 - m) + wave * m
    img = Image.fromarray((np.clip(px, 0, 1) * 255).astype(np.uint8))
    d = ImageDraw.Draw(img)
    d.line([(ox + x * sc, oy - y * sc + 2) for x, y in pts[70:125]], fill=(236, 198, 156), width=2)
    d.rectangle([0, oy, W, H], fill=(52, 24, 10))
    r = np.random.default_rng(3)
    for _ in range(14):
        a = r.uniform(-0.4, 1.2)
        bx, by = ox + (1.05 + r.uniform(0, 0.35)) * sc, oy - (0.15 + r.uniform(0, 0.45)) * sc
        rr = r.uniform(1.5, 3.5)
        d.ellipse([bx - rr, by - rr * 1.3, bx + rr, by + rr * 1.3], fill=(88, 44, 20))
    font = ImageFont.truetype("/usr/share/fonts/truetype/google-fonts/Poppins-Bold.ttf", 32)
    for text, y in (("NUTELLA", 10), ("TSUNAMI", 46)):
        tw = d.textlength(text, font=font)
        d.text(((W - tw) / 2 + 2, y + 3), text, font=font, fill=(25, 10, 4))
        d.text(((W - tw) / 2, y), text, font=font, fill=(247, 225, 196))
    img.save(os.path.join(ROOT, "logo.png"))


if __name__ == "__main__":
    wave_texture()
    fluid_textures()
    layer_texture()
    bucket_texture()
    particles()
    logo()
    print("done")
