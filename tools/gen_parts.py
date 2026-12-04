"""Generates every 16x16 texture of the MC Computer parts (items + ore blocks).

Run:  python gen_parts.py
Output goes straight into src/main/resources/assets/mccomputer/textures/.
"""
from PIL import Image, ImageDraw
import os
import random

ROOT = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))),
                    "src", "main", "resources", "assets", "mccomputer", "textures")
ITEM_DIR = os.path.join(ROOT, "item")
BLOCK_DIR = os.path.join(ROOT, "block")


def out(img, sub, name):
    os.makedirs(sub, exist_ok=True)
    img.save(os.path.join(sub, name + ".png"))


def px(img, x, y, color):
    if 0 <= x < img.width and 0 <= y < img.height:
        img.putpixel((x, y), color)


def ingot(name, base, light, dark, edge):
    """A classic MC-style slanted ingot."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    rows = {5: (5, 11), 6: (4, 12), 7: (3, 13), 8: (3, 13), 9: (3, 13), 10: (3, 13), 11: (4, 12)}
    for y, (x0, x1) in rows.items():
        for x in range(x0, x1 + 1):
            px(img, x, y, base)
    # top face highlight
    for x in range(5, 12):
        px(img, x, 5, light)
    for x in range(4, 13):
        px(img, x, 6, light)
    # bottom shadow
    for x in range(4, 13):
        px(img, x, 11, dark)
    # outline
    for y, (x0, x1) in rows.items():
        px(img, x0 - 1, y, edge)
        px(img, x1 + 1, y, edge)
    for x in range(3, 14):
        px(img, x, 4, edge)
        px(img, x, 12, edge)
    out(img, ITEM_DIR, name)


def raw_chunk(name, base, light, dark, seed):
    rnd = random.Random(seed)
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    blobs = [((6, 6), 4.2), ((10, 8), 3.4), ((7, 11), 2.8)]
    for (cx, cy), r in blobs:
        for y in range(16):
            for x in range(16):
                d = ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5
                if d <= r:
                    c = base
                    if d > r - 1.2:
                        c = dark
                    elif y < cy - 1:
                        c = light
                    px(img, x, y, c)
    for _ in range(14):
        px(img, rnd.randint(4, 12), rnd.randint(4, 12), light if rnd.random() < 0.5 else dark)
    out(img, ITEM_DIR, name)


def dust(name, base, light, dark, seed):
    rnd = random.Random(seed)
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for _ in range(95):
        x, y = rnd.randint(2, 13), rnd.randint(5, 12)
        px(img, x, y, base if rnd.random() < 0.7 else (light if rnd.random() < 0.5 else dark))
    for x in range(3, 13):
        px(img, x, 13, dark)
    out(img, ITEM_DIR, name)


def wire(name):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y in (4, 8, 12):
        for x in range(2, 14):
            px(img, x, y, (193, 110, 53))
            px(img, x, y + 1, (232, 152, 92))
        for x in range(2, 14, 4):
            px(img, x, y - 1, (140, 74, 33))
            px(img, x, y + 2, (140, 74, 33))
    out(img, ITEM_DIR, name)


def sheet(name, base, light, dark):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.polygon([(3, 5), (12, 3), (13, 11), (4, 13)], fill=base, outline=dark)
    d.polygon([(4, 5), (12, 4), (12, 6), (4, 7)], fill=light)
    out(img, ITEM_DIR, name)


def pcb(name):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rectangle([2, 2, 13, 13], fill=(28, 92, 58), outline=(16, 58, 36))
    for y in (4, 7, 10):
        for x in range(3, 13):
            px(img, x, y, (196, 158, 74) if x % 3 else (120, 96, 44))
    for x, y in ((4, 5), (9, 5), (6, 8), (11, 8), (4, 11), (9, 11)):
        d.rectangle([x, y, x + 1, y + 1], fill=(198, 202, 208))
    out(img, ITEM_DIR, name)


def chip(name):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    for y in range(4, 12, 2):
        d.rectangle([1, y, 2, y + 1], fill=(190, 194, 200))
        d.rectangle([13, y, 14, y + 1], fill=(190, 194, 200))
    d.rectangle([3, 3, 12, 12], fill=(38, 40, 46), outline=(16, 17, 20))
    d.rectangle([4, 4, 11, 11], fill=(52, 55, 62))
    px(img, 5, 5, (170, 176, 186))
    px(img, 5, 6, (120, 126, 136))
    out(img, ITEM_DIR, name)


def wafer(name):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.ellipse([2, 2, 13, 13], fill=(96, 108, 168), outline=(44, 52, 96))
    d.ellipse([4, 4, 11, 11], fill=(126, 140, 196))
    for i in range(4, 12):
        px(img, i, i, (168, 182, 226))
    d.line([(2, 8), (13, 6)], fill=(200, 210, 240))
    px(img, 13, 12, (24, 28, 52))
    out(img, ITEM_DIR, name)


def heatsink(name):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rectangle([2, 4, 13, 12], fill=(176, 182, 190), outline=(96, 102, 110))
    for x in range(3, 13, 2):
        d.line([(x, 5), (x, 11)], fill=(120, 126, 134))
    d.line([(3, 5), (12, 5)], fill=(214, 220, 228))
    d.line([(3, 12), (12, 12)], fill=(84, 90, 98))
    out(img, ITEM_DIR, name)


def magnet(name):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.arc([3, 3, 12, 12], start=200, end=340, fill=(178, 46, 46), width=3)
    d.rectangle([3, 7, 4, 12], fill=(178, 46, 46))
    d.rectangle([11, 7, 12, 12], fill=(178, 46, 46))
    d.rectangle([3, 11, 4, 12], fill=(206, 208, 214))
    d.rectangle([11, 11, 12, 12], fill=(206, 208, 214))
    d.line([(6, 4), (9, 4)], fill=(226, 96, 96))
    out(img, ITEM_DIR, name)


def ore(name, stone, stone2, ore_col, ore_light, ore_dark, seed):
    rnd = random.Random(seed)
    img = Image.new("RGBA", (16, 16), stone)
    for y in range(16):
        for x in range(16):
            if rnd.random() < 0.35:
                px(img, x, y, stone2)
    for cx, cy in ((4, 4), (11, 5), (5, 11), (10, 11), (8, 8)):
        for y in range(cy - 1, cy + 2):
            for x in range(cx - 1, cx + 2):
                px(img, x, y, ore_col)
        px(img, cx, cy - 1, ore_light)
        px(img, cx + 1, cy + 1, ore_dark)
    out(img, BLOCK_DIR, name)


def part(name, accent, seed):
    """Advanced part: a dark board with a glowing accent, so it reads as "better than base"."""
    rnd = random.Random(seed)
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rectangle([2, 3, 13, 12], fill=(30, 32, 38), outline=accent)
    d.rectangle([3, 4, 12, 11], fill=(46, 49, 56))
    for x in range(4, 12, 2):
        d.line([(x, 5), (x, 10)], fill=(66, 70, 80))
    d.rectangle([6, 6, 9, 9], fill=accent)
    for _ in range(6):
        px(img, rnd.randint(4, 11), rnd.randint(4, 10), (208, 214, 224))
    out(img, ITEM_DIR, name)


if __name__ == "__main__":
    # metals
    ingot("tin_ingot", (198, 204, 212), (226, 231, 238), (146, 152, 160), (74, 78, 84))
    ingot("aluminum_ingot", (214, 219, 226), (240, 244, 248), (158, 164, 172), (78, 82, 88))
    raw_chunk("raw_tin", (186, 192, 200), (214, 220, 228), (128, 134, 142), 11)
    raw_chunk("raw_aluminum", (206, 194, 178), (232, 222, 208), (150, 138, 124), 12)
    dust("silica_sand", (222, 214, 188), (244, 238, 214), (178, 170, 146), 21)
    wire("copper_wire")
    sheet("plastic_sheet", (52, 56, 64), (78, 84, 94), (28, 30, 36))
    # electronics
    pcb("pcb")
    chip("chip")
    wafer("silicon_wafer")
    heatsink("heatsink")
    magnet("magnet")
    # ores
    ore("tin_ore", (126, 126, 126), (110, 110, 110), (198, 204, 212), (226, 231, 238), (146, 152, 160), 31)
    ore("deepslate_tin_ore", (82, 80, 84), (68, 66, 70), (198, 204, 212), (226, 231, 238), (146, 152, 160), 32)
    ore("bauxite_ore", (126, 126, 126), (110, 110, 110), (188, 148, 124), (214, 178, 156), (146, 112, 92), 33)
    ore("deepslate_bauxite_ore", (82, 80, 84), (68, 66, 70), (188, 148, 124), (214, 178, 156), (146, 112, 92), 34)
    # advanced (order-only) parts
    part("advanced_cpu", (232, 190, 84), 41)
    part("advanced_ram", (96, 208, 236), 42)
    part("advanced_gpu", (168, 236, 120), 43)
    part("advanced_motherboard", (200, 132, 232), 44)
    part("advanced_hdd", (236, 132, 132), 45)
    print("generated textures in", ROOT)
