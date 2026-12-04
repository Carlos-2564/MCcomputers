"""Draws the mod's ore blocks and raw-ore items in the vanilla pixel style.

The stone / deepslate backgrounds are taken straight out of the Minecraft jar so the ores sit on the
exact vanilla base texture, and the ore blobs are small hand-placed clusters with a highlight pixel,
a body colour and a darker rim - the same idiom vanilla uses for iron and copper ore.
"""
import os
import zipfile

from PIL import Image, ImageDraw

JAR = os.environ.get("MCC_MINECRAFT_JAR", os.path.expanduser(
    "~/.gradle/caches/fabric-loom/26.3/minecraft-merged.jar"
))
TEX = os.path.join(ROOT, "assets", "mccomputer", "textures")
REF = os.path.join(ROOT, os.pardir, os.pardir, os.pardir, "run", "vanilla_ref")


def vanilla(name, kind="block"):
    path = os.path.join(REF, name + ".png")
    if os.path.exists(path):
        return Image.open(path).convert("RGBA")
    with zipfile.ZipFile(JAR) as z:
        data = z.read("assets/minecraft/textures/" + kind + "/" + name + ".png")
    os.makedirs(REF, exist_ok=True)
    with open(path, "wb") as f:
        f.write(data)
    return Image.open(path).convert("RGBA")


# cluster masks: wide, slightly broken streaks like vanilla iron/copper ore
MASK_A = ["###.", "####", ".##."]
MASK_B = ["####", ".###", "...."]
MASK_C = ["##..", "###.", ".###"]
MASK_D = ["###", ".##", "..#"]
MASK_E = [".###", "####", ".##."]
MASK_F = ["####", "###.", "...."]
MASK_G = ["###", "###", "..."]


def blob(img, x, y, mask, highlight, body, body2, shadow, rim):
    draw = ImageDraw.Draw(img)
    rows = []
    for cy, row in enumerate(mask):
        cells = [(x + cx, y + cy) for cx, ch in enumerate(row) if ch == "#"]
        if cells:
            rows.append(cells)
    if not rows:
        return
    last = len(rows) - 1
    for index, cells in enumerate(rows):
        ordered = sorted(cells)
        for position, (px, py) in enumerate(ordered):
            if not (0 <= px < 16 and 0 <= py < 16):
                continue
            if index == 0:
                color = highlight if position < 2 else body
            elif index == last:
                color = shadow
            else:
                color = body2 if position >= len(ordered) - 1 else body
            draw.point((px, py), fill=color)


# 12 clusters, deliberately uneven so the field does not read as a pattern
LAYOUT = [
    (1, 1, MASK_B), (7, 2, MASK_G, 1), (12, 1, MASK_D),
    (4, 4, MASK_C, 2), (10, 5, MASK_A, 1),
    (1, 7, MASK_F), (6, 8, MASK_B, 1), (12, 8, MASK_C),
    (3, 11, MASK_A, 1), (9, 12, MASK_D, 2), (13, 12, MASK_G),
    (1, 13, MASK_G, 1),
]


def transform(mask, variant=0):
    grid = [list(row) for row in mask]
    if variant in (1, 3):
        grid = [row[::-1] for row in grid]
    if variant in (2, 3):
        grid = grid[::-1]
    return ["".join(row) for row in grid]


def ore(base_name, out_name, highlight, body, body2, shadow, rim, speck=None, speck_count=0):
    base = vanilla(base_name)
    img = base.copy()
    for entry in LAYOUT:
        x, y, mask = entry[0], entry[1], entry[2]
        variant = entry[3] if len(entry) > 3 else 0
        blob(img, x, y, transform(mask, variant), highlight, body, body2, shadow, rim)
    # chew holes into the streaks so they stop looking like parallelograms
    ore_colors = {tuple(highlight), tuple(body), tuple(body2), tuple(shadow)}
    for py in range(16):
        for px in range(16):
            if img.getpixel((px, py))[:3] in ore_colors and (px * 7 + py * 11) % 6 == 0:
                img.putpixel((px, py), base.getpixel((px, py)))
    if speck:
        draw = ImageDraw.Draw(img)
        count = 0
        for entry in LAYOUT:
            x, y, mask = entry[0], entry[1], entry[2]
            for cy, row in enumerate(mask):
                for cx, ch in enumerate(row):
                    if ch == "#" and (x * 3 + y * 5 + cx + cy) % 4 == 0 and count < speck_count:
                        draw.point((x + cx, y + cy), fill=speck)
                        count += 1
    img.save(os.path.join(TEX, "block", out_name + ".png"))


def raw_item(out_name, highlight, body, body2, shadow, outline):
    """Chunky nugget clump: three overlapping lumps shaded from the top-left light."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    lumps = [(6.0, 5.6, 4.3), (10.0, 8.6, 3.2), (5.6, 9.8, 3.0)]
    for py in range(16):
        for px in range(16):
            inside = None
            for (cx, cy, r) in lumps:
                dx = px + 0.5 - cx
                dy = py + 0.5 - cy
                if dx * dx + dy * dy <= r * r:
                    inside = (dx, dy, r)
                    break
            if inside is None:
                continue
            dx, dy, r = inside
            light = (dx + dy) / (r * 1.4)
            if light < -0.45:
                color = highlight
            elif light < 0.25:
                color = body
            elif light < 0.7:
                color = body2
            else:
                color = shadow
            img.putpixel((px, py), color)
    draw = ImageDraw.Draw(img)
    rim = []
    for py in range(16):
        for px in range(16):
            if img.getpixel((px, py))[3] != 0:
                continue
            for (ox, oy) in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                nx, ny = px + ox, py + oy
                if 0 <= nx < 16 and 0 <= ny < 16 and img.getpixel((nx, ny))[3] != 0:
                    rim.append((px, py))
                    break
    for (px, py) in rim:
        draw.point((px, py), fill=outline)
    img.save(os.path.join(TEX, "item", out_name + ".png"))


def recolor(src_name, base_name, out_name, palette):
    """Keeps vanilla's own ore pixel layout and shading, only swaps the colours.

    Palette entries are (start percentile, rgb) from darkest to lightest. Every pixel that differs
    from the plain stone texture is ranked by brightness against all ore pixels and painted with the
    colour of its percentile band, so the result keeps the exact look of the vanilla ore it is based
    on while reading as a different metal.
    """
    src = vanilla(src_name).convert("RGBA")
    base = vanilla(base_name).convert("RGBA")
    out = base.copy()
    ore_pixels = []
    for py in range(16):
        for px in range(16):
            a = src.getpixel((px, py))
            b = base.getpixel((px, py))
            if abs(a[0] - b[0]) + abs(a[1] - b[1]) + abs(a[2] - b[2]) > 12:
                ore_pixels.append((a[0] * 299 + a[1] * 587 + a[2] * 114, px, py))
    if not ore_pixels:
        raise RuntimeError("no ore pixels found in " + src_name)
    ore_pixels.sort()
    total = len(ore_pixels)
    for index, (_lum, px, py) in enumerate(ore_pixels):
        pct = index / total
        chosen = palette[0][1]
        for threshold, color in palette:
            if pct >= threshold:
                chosen = color
        out.putpixel((px, py), tuple(chosen) + (255,))
    out.save(os.path.join(TEX, "block", out_name + ".png"))


def recolor_item(src_name, out_name, palette):
    """Same idea as recolor(), but for a transparent-background item sprite."""
    src = vanilla(src_name, "item").convert("RGBA")
    out = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    pixels = []
    for py in range(16):
        for px in range(16):
            a = src.getpixel((px, py))
            if a[3] > 8:
                pixels.append((a[0] * 299 + a[1] * 587 + a[2] * 114, px, py))
    if not pixels:
        raise RuntimeError("no pixels found in " + src_name)
    pixels.sort()
    total = len(pixels)
    for index, (_lum, px, py) in enumerate(pixels):
        pct = index / total
        chosen = palette[0][1]
        for threshold, color in palette:
            if pct >= threshold:
                chosen = color
        out.putpixel((px, py), tuple(chosen) + (255,))
    out.save(os.path.join(TEX, "item", out_name + ".png"))


if __name__ == "__main__":
    # tin: vanilla iron ore layout recoloured to cool silver
    TIN = [(0.00, (52, 60, 74)), (0.12, (116, 130, 148)), (0.45, (176, 190, 208)),
           (0.82, (214, 226, 240)), (0.94, (240, 246, 252))]
    recolor("iron_ore", "stone", "tin_ore", TIN)
    recolor("deepslate_iron_ore", "deepslate", "deepslate_tin_ore", TIN)

    # bauxite: vanilla gold ore layout recoloured to warm ochre with rust shadows
    BAUXITE = [(0.00, (104, 66, 42)), (0.10, (156, 112, 70)), (0.42, (204, 172, 124)),
               (0.80, (232, 208, 162)), (0.93, (250, 240, 210))]
    recolor("gold_ore", "stone", "bauxite_ore", BAUXITE)
    recolor("deepslate_gold_ore", "deepslate", "deepslate_bauxite_ore", BAUXITE)

    # raw chunks reuse the vanilla raw ore sprites, recoloured, so they keep a familiar silhouette
    recolor_item("raw_iron", "raw_tin",
                 [(0.00, (58, 66, 80)), (0.10, (108, 122, 140)), (0.38, (162, 176, 194)),
                  (0.72, (198, 210, 226)), (0.90, (232, 240, 250))])
    recolor_item("raw_copper", "raw_aluminum",
                 [(0.00, (96, 104, 120)), (0.10, (150, 160, 176)), (0.38, (196, 204, 218)),
                  (0.72, (226, 232, 242)), (0.90, (248, 251, 255))])
    print("ores drawn")
